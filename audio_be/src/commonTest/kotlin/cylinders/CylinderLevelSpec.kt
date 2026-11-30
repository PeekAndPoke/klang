/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.cylinders

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.peekandpoke.klang.audio_be.AudioBuffer
import io.peekandpoke.klang.audio_be.BackendClock
import io.peekandpoke.klang.audio_be.PlaybackEngine
import io.peekandpoke.klang.audio_be.PlaybackEngineDispatcher
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.ignitor.DustOracle
import io.peekandpoke.klang.audio_be.ignitor.ScratchBuffers
import io.peekandpoke.klang.audio_be.ignitor.WhiteNoiseOracle
import io.peekandpoke.klang.audio_be.katalyst.KATALYST_MASTER_NOISE_HOST
import io.peekandpoke.klang.audio_be.katalyst.KatalystRegistry
import io.peekandpoke.klang.audio_be.katalyst.katalystSourceSeed
import io.peekandpoke.klang.audio_be.voices.TestIgnitors
import io.peekandpoke.klang.audio_be.voices.Voice
import io.peekandpoke.klang.audio_be.voices.VoiceTestHelpers
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.ScheduledVoice
import io.peekandpoke.klang.audio_bridge.VoiceData
import io.peekandpoke.klang.audio_bridge.constants.SILENCE_FLOOR
import io.peekandpoke.klang.audio_bridge.infra.KlangCommLink
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.max
import io.peekandpoke.klang.audio_bridge.times
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.random.Random

/**
 * A source on a real cylinder and on a real engine (KLANG-00497, the maintainer's redesign of 2026-11-29): a noise
 * written without `level` is STEADY and keeps its cylinder alive; one multiplied by `Kat.level()` follows its notes,
 * also under a solo, and lets its cylinder go once they and the level are gone.
 *
 * The oracles are written here: the white noise is `WhiteNoiseOracle` on the cylinder's first stream (host = the
 * cylinder's id), bit for bit; the level is the decision's follower over the block peaks of the cylinder's own bus,
 * measured from a twin engine whose chain is empty (`y += c * (peak - y)`, `c = 1 - exp(-128 / (t * 48000))`, the
 * attack 5 ms while the peak is above, else the release 250 ms).
 */
/** The plain chain's deactivation block in [CylinderLevelSpec], measured with the source grace in place (KLANG-00497). */
private const val PLAIN_CHAIN_OFF_BLOCK: Int = 39

class CylinderLevelSpec : StringSpec({

    val sampleRate = 48000
    val blockFrames = 128

    // ── A cylinder rig: real Cylinders, real (silent) voices, block by block as the engine runs them ────────────────

    /** [chain] on cylinder [id]; [others] more cylinders rented, each with its chain (a plain one, or a source). */
    class Rig(
        sampleRate: Int,
        val blockFrames: Int,
        chain: KatalystDsl,
        grace: Int = 0,
        val id: Int = 0,
        others: Map<Int, KatalystDsl> = emptyMap(),
    ) {
        val registry = KatalystRegistry()
        val cylinders = Cylinders(
            blockFrames = blockFrames,
            sampleRate = sampleRate,
            silentBlocksBeforeTailCheck = grace,
            katalysts = registry,
        )
        val ctx = Voice.RenderContext(
            cylinders = cylinders,
            sampleRate = sampleRate,
            blockFrames = blockFrames,
            voiceBuffer = AudioBuffer(blockFrames),
            scratchBuffers = ScratchBuffers(blockFrames),
        )
        private val out = StereoBuffer(blockFrames)
        val left = ArrayList<Double>()

        init {
            registry.register("chain", chain)
            cylinders.requestChain(cylinder = id, name = "chain")

            for ((other, dsl) in others) {
                registry.register("chain$other", dsl)
                cylinders.requestChain(cylinder = other, name = "chain$other")
            }
        }

        val cylinder: Cylinder get() = cylinders.cylinders.first { it.id == id }

        fun cylinder(id: Int): Cylinder = cylinders.cylinders.first { it.id == id }

        fun block(block: Int, voices: List<Voice>) {
            val blockStart = (block * blockFrames).toDouble()

            ctx.blockStart = blockStart
            cylinders.clearAll()

            for (voice in voices) {
                voice.render(ctx)
            }

            out.clear()
            cylinders.processAndMix(out, blockStart)
            out.left.forEach { left.add(it) }
        }
    }

    fun silentVoice(block: Int, cylinderId: Int = 0): Voice = VoiceTestHelpers.createSynthVoice(
        startFrame = block * blockFrames + 5.0,
        gateEndFrame = block * blockFrames + 5.0 + 30 * blockFrames,
        endFrame = block * blockFrames + 5.0 + 30 * blockFrames,
        cylinderId = cylinderId,
        sampleRate = sampleRate,
        blockFrames = blockFrames,
        signal = TestIgnitors.silence,
    )

    val steady = Kat { it.superimpose({ Kat.whitenoise().mul(0.1.kat) }) }

    /** The steady chain's noise on cylinder [host]'s first stream, [blocks] blocks from its first. */
    fun steadyNoise(blocks: Int, host: Int = 0): DoubleArray {
        val o = WhiteNoiseOracle(Random(katalystSourceSeed(host = host, ordinal = 0, side = 0)))
        val out = DoubleArray(blocks * blockFrames)

        for (b in 0 until blocks) {
            val n = o.block(frames = blockFrames, color = 0.0, sampleRate = 48000.0)

            for (f in 0 until blockFrames) {
                out[b * blockFrames + f] = 0.0 + n[f] * 0.1
            }
        }

        return out
    }

    "a steady noise keeps its cylinder alive long after the last voice, and is the stream, bit for bit, from its first block" {
        val r = Rig(sampleRate = sampleRate, blockFrames = blockFrames, chain = steady)
        val voice = silentVoice(block = 50)

        for (block in 0 until 50 + 2000) {
            r.block(block = block, voices = if (block in 50 until 80) listOf(voice) else emptyList())
        }

        withClue("nothing before the first note: the cylinder is not running") {
            (0 until 50 * blockFrames).all { r.left[it] == 0.0 } shouldBe true
        }

        val want = steadyNoise(2000)

        withClue("a late first note has the noise from its first block, at full level, to the bit, and it never stops") {
            (0 until 2000 * blockFrames).all { r.left[50 * blockFrames + it].toBits() == want[it].toBits() } shouldBe true
        }
        withClue("still active 5.3 s after its last voice (grace 0)") { r.cylinder.isActive shouldBe true }
    }

    // ── A real engine: the dispatcher, the scheduler, its solo ───────────────────────────────────────────────────

    /**
     * One playback on a dispatcher at 48 kHz. [chainA] (null: none) is cylinder 1's chain, where source "a" plays its
     * [notes] (start, gate end, in seconds; a sine at 440 Hz, gain 0.5); source "b" plays one silent note on cylinder 2
     * from [soloFrom] to [soloUntil] at solo [solo] (null: no note). [master] is the output's chain.
     */
    class Engine(
        chainA: KatalystDsl?,
        notes: List<Pair<Double, Double>>,
        solo: Double? = null,
        soloFrom: Double = 0.0,
        soloUntil: Double = 0.0,
        master: KatalystDsl? = null,
    ) {
        val d = PlaybackEngineDispatcher.create(
            sampleRate = 48000,
            blockFrames = 128,
            commLink = KlangCommLink(capacity = 4096).backend,
            performanceTimeMs = { 0.0 },
        ).also { it.setBackendStartTime(0.0) }

        private val clock = d.clockForTest as BackendClock
        private val buf = StereoBuffer(128)
        val left = ArrayList<Double>()
        val right = ArrayList<Double>()
        var blocks = 0

        init {
            val voices = ArrayList<ScheduledVoice>()

            if (chainA != null) {
                d.handle(KlangCommLink.Cmd.RegisterKatalyst(playbackId = "song", name = "a", dsl = chainA))
            }

            if (master != null) {
                d.handle(KlangCommLink.Cmd.RegisterKatalyst(playbackId = "song", name = "out", dsl = master))
                voices.add(
                    ScheduledVoice(
                        playbackId = "song",
                        startTime = 0.0,
                        gateEndTime = 0.01,
                        data = VoiceData.empty.copy(master = "out", control = true),
                        playbackStartTime = 0.0,
                    ),
                )
            }

            for ((start, end) in notes) {
                val a = VoiceData.empty.copy(
                    sound = "sine",
                    freqHz = 440.0,
                    gain = 0.5,
                    sourceId = "a",
                    cylinder = 1,
                    katalyst = if (chainA != null) "a" else null,
                )

                voices.add(
                    ScheduledVoice(playbackId = "song", startTime = start, gateEndTime = end, data = a, playbackStartTime = 0.0),
                )
            }

            if (solo != null) {
                val b = VoiceData.empty.copy(sound = "sine", freqHz = 330.0, gain = 0.0, sourceId = "b", solo = solo, cylinder = 2)

                voices.add(
                    ScheduledVoice(playbackId = "song", startTime = soloFrom, gateEndTime = soloUntil, data = b, playbackStartTime = 0.0),
                )
            }

            d.handle(KlangCommLink.Cmd.ScheduleVoices(playbackId = "song", voices = voices))
        }

        val engine: PlaybackEngine? get() = d.engine("song")

        /**
         * One block, its output recorded: the engine alone (its own bus, no house stage, which is not linear: the
         * twins are compared sample by sample), or through the dispatcher ([viaDispatcher]: render, house stage, the
         * disposal sweep) for the stop.
         */
        fun block(viaDispatcher: Boolean = false) {
            clock.cursorFrame = blocks * 128.0
            buf.clear()

            if (viaDispatcher) {
                d.renderBlock(cursorFrame = blocks * 128.0, out = buf)
            } else {
                engine?.renderInto(buf, blocks * 128.0)
                clock.cursorFrame = (blocks + 1) * 128.0
            }

            buf.left.forEach { left.add(it) }
            buf.right.forEach { right.add(it) }
            blocks++
        }

        fun render(n: Int) = repeat(n) { block() }
    }

    val levelNoise = Kat { it.superimpose({ Kat.whitenoise().mul(Kat.level()) }) }
    val steadyNoise = Kat { it.superimpose({ Kat.whitenoise() }) }
    val dry = Kat { it }

    /** The decision's follower over the block peaks of [bus] (both sides, the larger), from 0. */
    fun follower(left: List<Double>, right: List<Double>, blocks: Int): DoubleArray {
        val out = DoubleArray(blocks)
        var y = 0.0

        for (b in 0 until blocks) {
            var peak = 0.0

            for (f in 0 until blockFrames) {
                peak = maxOf(peak, abs(left[b * blockFrames + f]), abs(right[b * blockFrames + f]))
            }

            val t = if (peak > y) 0.005 else 0.25

            y += (1.0 - exp(-blockFrames / (t * sampleRate))) * (peak - y)
            out[b] = y
        }

        return out
    }

    /**
     * The level the noise was given per block, measured: (with level - dry) over (steady - dry) at the block's last
     * frame whose noise is not near 0, and that frame within the block (-1 where none is). The noise's stage glides the
     * level over the block, so frame f of block k is `y[k] - (y[k] - y[k-1]) / 128 * (127 - f)`.
     */
    fun measuredLevel(withLevel: Engine, steadyOne: Engine, dryOne: Engine, blocks: Int): Pair<DoubleArray, IntArray> {
        val level = DoubleArray(blocks) { Double.NaN }
        val frame = IntArray(blocks) { -1 }

        for (b in 0 until blocks) {
            val i = (b * blockFrames until (b + 1) * blockFrames).lastOrNull { abs(steadyOne.left[it] - dryOne.left[it]) > 1e-3 }

            if (i != null) {
                level[b] = (withLevel.left[i] - dryOne.left[i]) / (steadyOne.left[i] - dryOne.left[i])
                frame[b] = i - b * blockFrames
            }
        }

        return level to frame
    }

    fun underSolo(notes: List<Pair<Double, Double>>, label: String) {
        val blocks = 750
        val rigs = listOf(levelNoise, steadyNoise, dry).map {
            Engine(chainA = it, notes = notes, solo = 1.0, soloFrom = 0.5, soloUntil = 1.5)
        }

        rigs.forEach { it.render(blocks) }

        val want = follower(rigs[2].left, rigs[2].right, blocks)
        val (got, frames) = measuredLevel(rigs[0], rigs[1], rigs[2], blocks)

        for (ms in listOf(400, 500, 700, 750, 900, 1025, 1200, 1300, 1400, 1500, 1550, 1700, 1900)) {
            val b = ms * 48 / 128
            var peak = 0.0

            for (f in 0 until blockFrames) {
                peak = maxOf(peak, abs(rigs[2].left[b * blockFrames + f]))
            }

            println("$label: $ms ms (block $b): the notes' peak $peak, their level ${want[b]}, the noise's level ${got[b]}")
        }

        for (b in 1 until blocks) {
            if (!got[b].isNaN()) {
                val glided = want[b] - (want[b] - want[b - 1]) / blockFrames * (blockFrames - 1 - frames[b])

                withClue("$label, block $b, frame ${frames[b]}: the noise's level against the follower over the notes") {
                    got[b] shouldBe (glided plusOrMinus 1e-9)
                }
            }
        }
    }

    "under a solo, a noise times Kat.level() follows a held note's level: the follower over the notes, block by block" {
        // "a" holds a note on cylinder 1 from 0 to 3 s, "b" is soloed on cylinder 2 from 0.5 to 1.5 s.
        underSolo(notes = listOf(0.0 to 3.0), label = "held note")
    }

    "under a solo, a line of 8 notes a second: the noise follows the line, its gaps only the release's own fall" {
        underSolo(notes = (0 until 24).map { it * 0.125 to it * 0.125 + 0.0625 }, label = "8 notes a second")
    }

    "a noise times Kat.level() lets its cylinder go about 5 s after the level has fallen; a steady one does not" {
        val gated = Engine(chainA = levelNoise, notes = listOf(0.0 to 0.5))
        val held = Engine(chainA = steadyNoise, notes = listOf(0.0 to 0.5))
        var voicesGone = -1
        var gatedOff = -1

        for (b in 0 until 5000) {
            gated.block()
            held.block()

            val engine = gated.engine ?: break

            if (voicesGone < 0 && engine.scheduler.getActiveVoiceCount() == 0) {
                voicesGone = b
            }

            val cylinder = engine.cylinders.cylinders.firstOrNull { it.id == 1 }

            if (voicesGone >= 0 && gatedOff < 0 && cylinder != null && !cylinder.isActive) {
                gatedOff = b
            }
        }

        val seconds = (gatedOff - voicesGone) * blockFrames / 48000.0

        println("deactivation: last voice gone at block $voicesGone, the level-gated cylinder off at block $gatedOff, $seconds s later")

        // The level falls under the silence floor about 2.6 s after the notes (the 250 ms release from 0.35), then the
        // cylinder waits Cylinder.SOURCE_SILENCE_GRACE_SECONDS of silence.
        withClue("the gated cylinder went, about 5 s after its last sound ($seconds s after the last voice)") {
            seconds shouldBeGreaterThan 7.0
            seconds shouldBeLessThan 8.5
        }
        withClue("the steady one is still running") {
            held.engine!!.cylinders.cylinders.first { it.id == 1 }.isActive shouldBe true
        }
    }

    // ── The source grace (KLANG-00497, the maintainer 2026-11-29: "5 s of full silence", for any number rented) ──────

    /** A SOUNDING voice (the test ignitor's constant) on [cylinderId] from block [from] for [blocks] blocks. */
    fun soundingVoice(from: Int, blocks: Int = 30, cylinderId: Int = 0): Voice = VoiceTestHelpers.createSynthVoice(
        startFrame = from * blockFrames + 5.0,
        gateEndFrame = (from + blocks) * blockFrames.toDouble(),
        endFrame = (from + blocks) * blockFrames.toDouble(),
        cylinderId = cylinderId,
        sampleRate = sampleRate,
        blockFrames = blockFrames,
        gain = 0.3,
    )

    /**
     * What a dust run on cylinder 0 did: the block it went off (-1: it ran to the end), the gap since its last sound
     * then, [lateBlocks] counted where 5 s and a round of visits had passed and it still ran, the impulses.
     */
    class DustRun(val off: Int, val gapAtOff: Int, val lateBlocks: Int, val mismatches: Int, val impulses: Int, val blocks: Int)

    /**
     * `superimpose(dust(density))` on cylinder 0 of a [Cylinders] with [rented] cylinders rented (the others a plain
     * chain, no voice), a sounding voice for its first 30 blocks, [seconds] long. The expectation is the decision's, from
     * the dust's own streams (`DustOracle` on host 0, both sides): the cylinder keeps running while its last sound (the voice, or an
     * impulse over the silence floor) is under 5 s old, and goes within a round of visits after that. The output is the
     * stream to the bit from block 40 while the cylinder runs (no allocation of the whole run: compared block by block).
     */
    fun dustRun(density: Double, rented: Int, seconds: Double, silentFirstVoice: Boolean = false): DustRun {
        val registry = KatalystRegistry()
        val cylinders = Cylinders(
            blockFrames = blockFrames,
            sampleRate = sampleRate,
            silentBlocksBeforeTailCheck = 10,
            katalysts = registry,
        )
        val ctx = Voice.RenderContext(
            cylinders = cylinders,
            sampleRate = sampleRate,
            blockFrames = blockFrames,
            voiceBuffer = AudioBuffer(blockFrames),
            scratchBuffers = ScratchBuffers(blockFrames),
        )

        registry.register("dust", Kat { it.superimpose({ Kat.dust(density = density.kat) }) })
        registry.register("plain", Kat { it.gain(1.0.kat) })
        cylinders.requestChain(cylinder = 0, name = "dust")

        for (id in 1 until rented) {
            cylinders.requestChain(cylinder = id, name = "plain")
        }

        val voice = if (silentFirstVoice) silentVoice(block = 0) else soundingVoice(from = 0)
        val oracle = DustOracle(Random(katalystSourceSeed(host = 0, ordinal = 0, side = 0)))
        // The right side is a stream of its own: its impulses are sound on the cylinder's bus too.
        val oracleRight = DustOracle(Random(katalystSourceSeed(host = 0, ordinal = 0, side = 1)))
        val out = StereoBuffer(blockFrames)
        val blocks = (seconds * sampleRate / blockFrames).toInt()
        val graceBlocks = (5.0 * sampleRate / blockFrames).toInt()
        var lastSound = 29
        var gapAtOff = -1
        var lateBlocks = 0
        var off = -1
        var mismatches = 0
        var impulses = 0

        for (b in 0 until blocks) {
            ctx.blockStart = (b * blockFrames).toDouble()
            cylinders.clearAll()

            if (b < 30) {
                voice.render(ctx)
            }

            out.clear()
            cylinders.processAndMix(out, ctx.blockStart)

            val want = oracle.block(frames = blockFrames, density = density, tail = 1.0, bipolar = 0.0, sampleRate = 48000.0)
            val wantRight = oracleRight.block(frames = blockFrames, density = density, tail = 1.0, bipolar = 0.0, sampleRate = 48000.0)
            val sounds = want.any { it > SILENCE_FLOOR || it < -SILENCE_FLOOR } || wantRight.any { it > SILENCE_FLOOR }

            if (b >= 30 && sounds) {
                lastSound = b
                impulses++
            }

            val cylinder = cylinders.cylinders.first { it.id == 0 }

            if (!cylinder.isActive) {
                off = b
                gapAtOff = b - lastSound
                break
            }

            // 5 s of silence and a round of visits (one cylinder a block, the visits' grace long met): it must be off.
            if (b - lastSound > graceBlocks + rented + 12) {
                lateBlocks++
            }

            if (b >= 40 && (0 until blockFrames).any { out.left[it].toBits() != (0.0 + want[it]).toBits() }) {
                mismatches++
            }
        }

        return DustRun(
            off = off,
            gapAtOff = gapAtOff,
            lateBlocks = lateBlocks,
            mismatches = mismatches,
            impulses = impulses,
            blocks = blocks,
        )
    }

    fun checkDust(label: String, run: DustRun) {
        println("$label: off at block ${run.off} (${run.gapAtOff} blocks after its last sound), ${run.impulses} impulses")

        withClue("$label: its output the dust's stream to the bit while it ran") { run.mismatches shouldBe 0 }
        withClue("$label: never past 5 s of silence and a round of visits while still running") { run.lateBlocks shouldBe 0 }

        if (run.off >= 0) {
            withClue("$label: it went no earlier than 5 s after its last sound (${run.gapAtOff} blocks, 5 s is 1875)") {
                run.gapAtOff shouldBeGreaterThan 1874
            }
        }
    }

    "dust is steady for any number of cylinders rented: dust(0.02) and dust(0.005) at 8 and 16, for minutes" {
        // The old stamp (one block in N, the silence visits) was expected to fail after 147 s at 8 and 22 s at 16.
        for ((density, rented, seconds) in listOf(
            Triple(0.02, 8, 300.0),
            Triple(0.005, 8, 300.0),
            Triple(0.02, 16, 120.0),
            Triple(0.005, 16, 120.0),
        )) {
            checkDust("dust($density), $rented rented, $seconds s", dustRun(density = density, rented = rented, seconds = seconds))
        }
    }

    "dust(0.0001), one impulse every 50 s: the cylinder goes 5 s after its last sound, and the dust waits for the next note" {
        val run = dustRun(density = 0.0001, rented = 1, seconds = 60.0)

        checkDust("dust(0.0001)", run)

        withClue("it went 5 s after its voice (no impulse came): block ${run.off}") { run.off shouldBeGreaterThan 0 }
    }

    "a SILENT first voice counts as sound by its check-in: dust(0.0001) goes 5 s after it, dust(0.02) stays (8 rented)" {
        val sparse = dustRun(density = 0.0001, rented = 8, seconds = 30.0, silentFirstVoice = true)
        val dense = dustRun(density = 0.02, rented = 8, seconds = 30.0, silentFirstVoice = true)

        checkDust("dust(0.0001) after a silent voice", sparse)
        checkDust("dust(0.02) after a silent voice", dense)

        withClue("dust(0.0001): it went, 5 s after the silent voice") { sparse.off shouldBeGreaterThan 0 }
        withClue("dust(0.02): it stays") { dense.off shouldBe -1 }
    }

    "a source inside oversampleBy(4) on a real cylinder keeps it, as one outside does" {
        val r = Rig(
            sampleRate = sampleRate,
            blockFrames = blockFrames,
            chain = Kat { it.oversampleBy(4) { o -> o.superimpose({ Kat.dust() }) } },
            grace = 10,
        )
        val voice = soundingVoice(from = 0)

        for (block in 0 until 30 + 3750) {
            r.block(block = block, voices = if (block < 30) listOf(voice) else emptyList())
        }

        withClue("10 s after its voice, the region's dust still keeps its cylinder") { r.cylinder.isActive shouldBe true }
    }

    "a chain without a source deactivates as before, to the block, after a SOUNDING voice" {
        // The seconds grace is a chain with a source's alone: a plain chain goes after its visits' grace (10), the
        // block pinned here (the voice's blocks 0 to 29, a one-block check-in grace, ten silent visits).
        val r = Rig(sampleRate = sampleRate, blockFrames = blockFrames, chain = Kat { it.gain(1.0.kat) }, grace = 10)
        val voice = soundingVoice(from = 0)
        var off = -1

        for (block in 0 until 400) {
            r.block(block = block, voices = if (block < 30) listOf(voice) else emptyList())

            if (off < 0 && !r.cylinder.isActive) {
                off = block
            }
        }

        println("a plain chain after a sounding voice: the cylinder off at block $off")

        withClue("the voice sounded") { (0 until 30 * blockFrames).any { r.left[it] != 0.0 } shouldBe true }
        withClue("the plain chain's cylinder goes at block $off") { off shouldBe PLAIN_CHAIN_OFF_BLOCK }
    }

    "a chain that lands is read at once: dust, then a plain chain, then dust again" {
        val r = Rig(sampleRate = sampleRate, blockFrames = blockFrames, chain = Kat { it.superimpose({ Kat.dust() }) }, grace = 10)

        r.registry.register("plain", Kat { it.gain(1.0.kat) })
        r.registry.register("dust", Kat { it.superimpose({ Kat.dust() }) })

        val first = soundingVoice(from = 0)
        var offAfterPlain = -1

        for (block in 0 until 1000) {
            if (block == 1000 - 970) {
                r.cylinders.requestChain(cylinder = 0, name = "plain")
            }

            r.block(block = block, voices = if (block < 40) listOf(first) else emptyList())

            if (block > 40 && offAfterPlain < 0 && !r.cylinder.isActive) {
                offAfterPlain = block
            }
        }

        withClue("the plain chain that landed lets the cylinder go by its visits (block $offAfterPlain)") {
            offAfterPlain shouldBeGreaterThan 40
            offAfterPlain shouldBeLessThan 200
        }

        val second = soundingVoice(from = 1000)

        r.cylinders.requestChain(cylinder = 0, name = "dust")

        for (block in 1000 until 1000 + 30 + 3750) {
            r.block(block = block, voices = if (block < 1030) listOf(second) else emptyList())
        }

        withClue("dust again: 10 s after its voice it keeps its cylinder") { r.cylinder.isActive shouldBe true }
    }

    "the production builders seed a source by its host: cylinder 1 plays host 1's stream, two cylinders differ" {
        val one = Rig(sampleRate = sampleRate, blockFrames = blockFrames, chain = steady, grace = 1000, id = 1)
        val zero = Rig(sampleRate = sampleRate, blockFrames = blockFrames, chain = steady, grace = 1000, id = 0)

        for (block in 0 until 40) {
            one.block(block = block, voices = listOf(silentVoice(block = 0, cylinderId = 1)))
            zero.block(block = block, voices = listOf(silentVoice(block = 0, cylinderId = 0)))
        }

        val want = steadyNoise(blocks = 40, host = 1)

        withClue("cylinder 1: host 1's stream, bit for bit") {
            want.indices.all { one.left[it].toBits() == want[it].toBits() } shouldBe true
        }
        withClue("cylinder 0 against cylinder 1: two hisses") { one.left shouldNotBe zero.left }
    }

    "the output's source plays the master host's stream" {
        // The engine's note sounds on the output too: its noise is the output less a dry twin's (the master chain empty).
        val e = Engine(chainA = null, notes = listOf(0.0 to 0.05), master = steady)
        val twin = Engine(chainA = null, notes = listOf(0.0 to 0.05), master = dry)

        e.render(200)
        twin.render(200)

        val o = WhiteNoiseOracle(Random(katalystSourceSeed(host = KATALYST_MASTER_NOISE_HOST, ordinal = 0, side = 0)))
        val want = DoubleArray(200 * blockFrames)

        for (b in 0 until 200) {
            val n = o.block(frames = blockFrames, color = 0.0, sampleRate = 48000.0)

            for (f in 0 until blockFrames) {
                want[b * blockFrames + f] = n[f] * 0.1
            }
        }

        // Past the master's arriving fade (60 ms): the stream itself, from the chain's first block.
        val from = 30 * blockFrames

        withClue("the master host's stream") {
            (from until want.size).all { abs((e.left[it] - twin.left[it]) - want[it]) < 1e-12 } shouldBe true
        }
    }

    "a steady noise at the output sounds while the playback runs, long after its notes" {
        val e = Engine(chainA = null, notes = listOf(0.0 to 0.05), master = Kat { it.superimpose({ Kat.pinknoise().mul(0.1.kat) }) })

        e.render(1000)

        val peak = (990 * blockFrames until 1000 * blockFrames).maxOf { abs(e.left[it]) }

        withClue("2.7 s on, no voice playing, the output still hisses ($peak)") {
            e.engine!!.scheduler.getActiveVoiceCount() shouldBe 0
            peak shouldBeGreaterThan 0.005
        }
    }

    "gate-like through a real engine: the noise's factor is min(1, 50 y) of the follower over the notes" {
        val gateLike = Kat { it.superimpose({ Kat.whitenoise().mul(Kat.level().times(50.kat).max(1.kat)) }) }
        val notes = listOf(0.0105 to 0.3, 0.6 to 0.9)
        val rigs = listOf(gateLike, steadyNoise, dry).map { Engine(chainA = it, notes = notes) }

        rigs.forEach { it.render(500) }

        val y = follower(rigs[2].left, rigs[2].right, 500)
        val factor = DoubleArray(500) { minOf(1.0, 50.0 * y[it]) }
        val (got, frames) = measuredLevel(rigs[0], rigs[1], rigs[2], 500)

        for (b in 1 until 500) {
            if (!got[b].isNaN()) {
                val glided = factor[b] - (factor[b] - factor[b - 1]) / blockFrames * (blockFrames - 1 - frames[b])

                withClue("block $b, frame ${frames[b]}") { got[b] shouldBe (glided plusOrMinus 1e-9) }
            }
        }

        // The first block of the cylinder's life snaps (the knob glide's first value): the note starts at frame 504
        // (block 3, frame 120), and the noise has that block's factor from the block's first frame, no glide from 0.
        val firstFrame = 3 * blockFrames
        val n = rigs[1].left[firstFrame] - rigs[2].left[firstFrame]

        println("gate-like: the first block's factor ${factor[3]}, the note from frame 120 of block 3")

        withClue("block 3, frame 0: the first block's factor already, 120 frames before the note") {
            (rigs[0].left[firstFrame] - rigs[2].left[firstFrame]) / n shouldBe (factor[3] plusOrMinus 1e-9)
            factor[3] shouldBeGreaterThan 0.0
        }
    }

    "Kat.level() on the output's chain follows the whole playback's bus" {
        val outputLevel = Kat { it.superimpose({ Kat.whitenoise().mul(Kat.level()) }) }
        val notes = listOf(0.0 to 0.5)
        val rigs = listOf(outputLevel, steadyNoise, dry).map { Engine(chainA = null, notes = notes, master = it) }

        rigs.forEach { it.render(400) }

        val y = follower(rigs[2].left, rigs[2].right, 400)
        val (got, frames) = measuredLevel(rigs[0], rigs[1], rigs[2], 400)
        var compared = 0

        for (b in 40 until 400) {
            if (!got[b].isNaN()) {
                val glided = y[b] - (y[b] - y[b - 1]) / blockFrames * (blockFrames - 1 - frames[b])

                withClue("block $b") { got[b] shouldBe (glided plusOrMinus 1e-9) }
                compared++
            }
        }

        withClue("blocks compared") { compared shouldBeGreaterThan 300 }
    }

    "a swap between two chains with steady sources: the two noises overlap, up to about +3 dB, for about 210 ms" {
        val streams = 8
        val power = DoubleArray(160 * blockFrames)

        for (host in 0 until streams) {
            val r = Rig(sampleRate = sampleRate, blockFrames = blockFrames, chain = steady, grace = 1000, id = host)

            r.registry.register("other", Kat { it.superimpose({ Kat.whitenoise().mul(0.1.kat) }).gain(1.0.kat) })

            for (block in 0 until 160) {
                if (block == 60) {
                    r.cylinders.requestChain(cylinder = host, name = "other")
                }

                r.block(block = block, voices = listOf(silentVoice(block = 0, cylinderId = host)))
            }

            for (i in power.indices) {
                power[i] += r.left[i] * r.left[i] / streams
            }
        }

        fun db(from: Int, until: Int): Double = 10.0 * log10((from until until).sumOf { power[it] } / (until - from))

        val steadyDb = db(20 * blockFrames, 60 * blockFrames)
        val windows = (60 * blockFrames until 160 * blockFrames - 480 step 120).map { it to db(it, it + 480) - steadyDb }
        val loudest = windows.maxOf { it.second }
        val over = windows.filter { it.second > 1.0 }
        val overMs = if (over.isEmpty()) 0.0 else (over.last().first - over.first().first + 480) * 1000.0 / sampleRate

        println("swap with two steady noises: loudest 10 ms ${loudest} dB over the steady noise, over +1 dB for $overMs ms")

        withClue("the overlap is the two noises' sum, up to +3 dB ($loudest)") {
            loudest shouldBeGreaterThan 2.0
            loudest shouldBeLessThan 3.6
        }
        withClue("it lasts the fade and the cut, about 210 ms ($overMs ms)") { overMs shouldBeLessThan 260.0 }
        withClue("then the arriving noise alone") { abs(db(140 * blockFrames, 160 * blockFrames) - steadyDb) shouldBeLessThan 0.7 }
    }
})
