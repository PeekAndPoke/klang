/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.cylinders

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.audio_be.BackendClock
import io.peekandpoke.klang.audio_be.PlaybackEngine
import io.peekandpoke.klang.audio_be.PlaybackEngineDispatcher
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.ignitor.WhiteNoiseOracle
import io.peekandpoke.klang.audio_be.katalyst.katalystSourceSeed
import io.peekandpoke.klang.audio_be.releaseStarted
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.ScheduledVoice
import io.peekandpoke.klang.audio_bridge.VoiceData
import io.peekandpoke.klang.audio_bridge.infra.KlangCommLink
import io.peekandpoke.klang.audio_bridge.kat
import kotlin.math.abs
import kotlin.math.log10
import kotlin.random.Random

/**
 * At a stop every source fades out and stays silent (KLANG-00497, the maintainer 2026-11-29: "noise fades out at stop");
 * everything else ends by the rules the engine always had. Through the dispatcher: a note from 0 to 0.5 s (unless a row
 * says otherwise), the stop at 1.0 s (block 375). Each case against its TWIN, the same playback without the noise: the
 * noise is the output less the twin's, exact 0 from about 50 ms after the stop; the engine goes when the twin's goes
 * (within the noise cylinder's own silence visits), and what rings beside it is the twin's, to the bit.
 */
class SourceStopSpec : StringSpec({

    val blockFrames = 128
    val stopBlock = 375

    /** One playback: [chains] per cylinder id (null: none), [notes] as (cylinder, start, gate end, gain), [master]. */
    class Playback(chains: Map<Int, KatalystDsl?>, notes: List<List<Double>>, master: KatalystDsl? = null) {
        val d = PlaybackEngineDispatcher.create(
            sampleRate = 48000,
            blockFrames = 128,
            commLink = KlangCommLink(capacity = 4096).backend,
            performanceTimeMs = { 0.0 },
        ).also { it.setBackendStartTime(0.0) }

        private val clock = d.clockForTest as BackendClock
        private val buf = StereoBuffer(128)
        val left = ArrayList<Double>()
        var blocks = 0

        init {
            val voices = ArrayList<ScheduledVoice>()

            for ((id, dsl) in chains) {
                if (dsl != null) {
                    d.handle(KlangCommLink.Cmd.RegisterKatalyst(playbackId = "song", name = "c$id", dsl = dsl))
                }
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

            for (n in notes) {
                val id = n[0].toInt()
                val data = VoiceData.empty.copy(
                    sound = "sine",
                    freqHz = 440.0,
                    gain = n[3],
                    cylinder = id,
                    katalyst = if (chains[id] != null) "c$id" else null,
                )

                voices.add(
                    ScheduledVoice(playbackId = "song", startTime = n[1], gateEndTime = n[2], data = data, playbackStartTime = 0.0),
                )
            }

            d.handle(KlangCommLink.Cmd.ScheduleVoices(playbackId = "song", voices = voices))
        }

        val engine: PlaybackEngine? get() = d.engine("song")

        /** One block of the engine alone (its own bus, no house stage, so two twins compare sample by sample). */
        fun direct() {
            clock.cursorFrame = blocks * 128.0
            buf.clear()
            engine?.renderInto(buf, blocks * 128.0)
            clock.cursorFrame = (blocks + 1) * 128.0
            buf.left.forEach { left.add(it) }
            blocks++
        }

        /** One block through the dispatcher (the house stage and the disposal sweep): for when the engine goes. */
        fun dispatched() {
            clock.cursorFrame = blocks * 128.0
            buf.clear()
            d.renderBlock(cursorFrame = blocks * 128.0, out = buf)
            blocks++
        }

        fun stop() = d.handle(KlangCommLink.Cmd.Cleanup(playbackId = "song"))
    }

    /** What a stopped playback did: its left output, when the engine went and whether it was released. */
    class Ended(val left: List<Double>, val goneAt: Int, val released: Boolean)

    /** [make] played to [stopAt] and stopped, rendered alone for [blocks] blocks, and again through the dispatcher. */
    fun ended(make: () -> Playback, stopAt: Int = stopBlock, blocks: Int = 4000): Ended {
        val direct = make()

        repeat(stopAt) { direct.direct() }
        direct.stop()
        repeat(blocks - stopAt) { direct.direct() }

        val dispatched = make()
        var goneAt = -1
        var released = false

        repeat(stopAt) { dispatched.dispatched() }
        dispatched.stop()

        for (b in stopAt until 20000) {
            dispatched.dispatched()

            val engine = dispatched.engine

            if (engine == null) {
                goneAt = b
                break
            }

            released = released || engine.releaseStarted
        }

        return Ended(left = direct.left, goneAt = goneAt, released = released)
    }

    /** The first frame from which [a] and [b] agree to the bit to the end (the noise is the difference). */
    fun quietFrom(a: List<Double>, b: List<Double>): Int {
        var i = a.size

        while (i > 0 && a[i - 1].toBits() == b[i - 1].toBits()) {
            i--
        }

        return i
    }

    fun ms(frames: Int): Double = frames * 1000.0 / 48000

    val noise = Kat { it.superimpose({ Kat.whitenoise().mul(0.1.kat) }) }
    val dry = Kat { it }
    val note = listOf(1.0, 0.0, 0.5, 0.5)

    /** The stop table row: [withNoise] against [twin]; prints and returns (noise exact 0 from, gone, twin gone). */
    fun row(label: String, withNoise: () -> Playback, twin: () -> Playback): Triple<Int, Ended, Ended> {
        val a = ended(withNoise)
        val b = ended(twin)
        val quiet = quietFrom(a.left, b.left)

        println(
            "stop table, $label: noise exact 0 from ${ms(quiet - stopBlock * blockFrames)} ms after the stop; " +
                "engine gone at block ${a.goneAt} (twin ${b.goneAt}), released ${a.released} (twin ${b.released})",
        )

        return Triple(quiet, a, b)
    }

    fun checkRow(label: String, r: Triple<Int, Ended, Ended>, slackBlocks: Int = 40) {
        val (quiet, a, b) = r

        withClue("$label: the noise exact 0 within 50 ms and a block of the stop") {
            quiet shouldBeLessThan stopBlock * blockFrames + 2400 + blockFrames + 1
            quiet shouldBeGreaterThan stopBlock * blockFrames
        }
        withClue("$label: the engine went, unreleased, close to its twin (${a.goneAt} against ${b.goneAt})") {
            a.released shouldBe b.released
            a.goneAt shouldBeGreaterThan b.goneAt - 1
            a.goneAt shouldBeLessThan b.goneAt + slackBlocks
        }
    }

    "(a) a steady noise on a cylinder fades at the stop; the engine goes as a plain chain's" {
        val r = row("(a) noise on a cylinder", { Playback(mapOf(1 to noise), listOf(note)) }, { Playback(mapOf(1 to dry), listOf(note)) })

        checkRow("a", r)
    }

    "(b) a steady noise at the output fades at the stop; the engine goes as without it" {
        checkRow(
            "b",
            row("(b) noise at the output", { Playback(mapOf(1 to null), listOf(note), master = noise) }, {
                Playback(mapOf(1 to null), listOf(note), master = dry)
            }),
        )
    }

    "(i) a noise on a cylinder under a master limiter: gone at the stop, the engine as its twin's" {
        val limiter = Kat { it.limiter() }
        val r = row("(i) under master(limiter())", { Playback(mapOf(1 to noise), listOf(note), master = limiter) }, {
            Playback(mapOf(1 to dry), listOf(note), master = limiter)
        })

        checkRow("i", r)
    }

    "(j) a noise on a cylinder under a master reverb: the noise gone at the stop, its own tail rings in the master" {
        val room = Kat { it.reverb(wet = 0.5.kat, size = 0.9.kat) }
        val (_, a, b) = row("(j) under master(reverb(0.5, 0.9))", { Playback(mapOf(1 to noise), listOf(note), master = room) }, {
            Playback(mapOf(1 to dry), listOf(note), master = room)
        })

        // Behind a reverb the noise's own tail rings out in the master, so the difference is not exact 0 at 50 ms; the
        // engine goes when that tail has rung out.
        withClue("(j): the engine went (${a.goneAt} against ${b.goneAt}), unreleased") {
            a.released shouldBe false
            a.goneAt shouldBeGreaterThan 0
            a.goneAt shouldBeLessThan b.goneAt + 400
        }
    }

    "(c, c2) a noise cylinder beside a reverb or a delay cylinder: the noise gone at the stop, the other tail its twin's to the bit" {
        val room = Kat { it.reverb(wet = 0.5.kat, size = 0.9.kat) }
        val echo = Kat { it.delay(wet = 0.5.kat, time = 0.25.kat, feedback = 0.6.kat) }

        for ((label, other) in listOf("(c) beside a reverb" to room, "(c2) beside a delay" to echo)) {
            val silent = listOf(1.0, 0.0, 0.5, 0.0)
            val sounding = listOf(2.0, 0.0, 0.5, 0.5)
            val r = row(label, { Playback(mapOf(1 to noise, 2 to other), listOf(silent, sounding)) }, {
                Playback(mapOf(1 to dry, 2 to other), listOf(silent, sounding))
            })

            checkRow(label, r, slackBlocks = 60)
        }
    }

    "(n) a note held at the stop on a noise cylinder: its own release is its twin's, the noise fades" {
        val held = listOf(1.0, 0.0, 3.0, 0.5)

        val r = row("(n) a note held at the stop", { Playback(mapOf(1 to noise), listOf(held)) }, {
            Playback(mapOf(1 to dry), listOf(held))
        })

        checkRow("n", r)
    }

    "(d) plus(white * 0.1) and a level-gated noise into a reverb on one cylinder: the room rings out from its input's end" {
        for ((label, dsl) in listOf(
            "(d) plus(white * 0.1).reverb(0.5, 8)" to Kat {
                it.plus(Kat.whitenoise().mul(0.1.kat)).reverb(wet = 0.5.kat, size = 8.kat)
            },
            "(d2) superimpose(white * 0.01 * level).reverb(0.5, 8)" to Kat {
                it.superimpose({ Kat.whitenoise().mul(0.01.kat).mul(Kat.level()) }).reverb(wet = 0.5.kat, size = 8.kat)
            },
        )) {
            val a = ended({ Playback(mapOf(1 to dsl), listOf(note)) }, blocks = 2000)

            fun db(fromBlock: Int): Double {
                val from = fromBlock * blockFrames
                val s = (from until from + 2400).sumOf { a.left[it] * a.left[it] } / 2400

                return 10.0 * log10(s + 1e-30)
            }

            val at1 = db(stopBlock + 375)
            val at2 = db(stopBlock + 750)

            println("stop table, $label: room 1 s after the stop $at1 dB, 2 s $at2 dB; gone ${a.goneAt}, released ${a.released}")

            withClue("$label: no release, the room rings and the engine goes after its tail") {
                a.released shouldBe false
                a.goneAt shouldBeGreaterThan stopBlock + 750
            }
            withClue("$label: still ringing 2 s after the stop ($at2 dB)") { at2 shouldBeGreaterThan -90.0 }
        }
    }

    "a stop long after the last note: no release, the noise fades and the engine goes (no 20 s hold is counted for it)" {
        val late = ended({ Playback(mapOf(1 to noise), listOf(note)) }, stopAt = 8000, blocks = 8400)

        println("stop table, a stop at 21.3 s: gone at block ${late.goneAt}, released ${late.released}")

        withClue("the engine is not released: the noise faded, nothing else rang") { late.released shouldBe false }
        withClue("and it went soon after the stop") { late.goneAt shouldBeLessThan 8000 + 200 }
        withClue("the noise is exact 0 from 50 ms after the stop") {
            (8000 * blockFrames + 2400 + blockFrames until late.left.size).all { late.left[it] == 0.0 } shouldBe true
        }
        withClue("it sounded before the stop") {
            (7990 * blockFrames until 8000 * blockFrames).maxOf { abs(late.left[it]) } shouldBeGreaterThan 0.01
        }
    }

    // ── Round 6: a chain landing after the stop, the release, a swap's leaving run, a resume ──────────────────────────

    /** A note: on [cylinder] from [start] to [end] s at [gain], requesting the chain [katalyst] (null: none). */
    data class Note(val cylinder: Int, val start: Double, val end: Double, val gain: Double, val katalyst: String? = null)

    /**
     * A playback of named [chains], [notes] and output chain requests [masters] (time to name), rendered alone (the
     * engine's own bus); [stopAt] the stop's block, [resumeAt] a block that schedules [resumeNotes] again (a resume).
     */
    class Show(
        val chains: Map<String, KatalystDsl>,
        val notes: List<Note>,
        val masters: List<Pair<Double, String>> = emptyList(),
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
        var blocks = 0

        init {
            for ((name, dsl) in chains) {
                d.handle(KlangCommLink.Cmd.RegisterKatalyst(playbackId = "song", name = name, dsl = dsl))
            }

            schedule(notes)
        }

        fun schedule(these: List<Note>) {
            val voices = ArrayList<ScheduledVoice>()

            for ((time, name) in masters) {
                voices.add(
                    ScheduledVoice(
                        playbackId = "song",
                        startTime = time,
                        gateEndTime = time + 0.01,
                        data = VoiceData.empty.copy(master = name, control = true),
                        playbackStartTime = 0.0,
                    ),
                )
            }

            for (n in these) {
                val data = VoiceData.empty.copy(
                    sound = "sine",
                    freqHz = 440.0,
                    gain = n.gain,
                    cylinder = n.cylinder,
                    katalyst = n.katalyst,
                )

                voices.add(
                    ScheduledVoice(playbackId = "song", startTime = n.start, gateEndTime = n.end, data = data, playbackStartTime = 0.0),
                )
            }

            d.handle(KlangCommLink.Cmd.ScheduleVoices(playbackId = "song", voices = voices))
        }

        val engine: PlaybackEngine? get() = d.engine("song")

        fun direct() {
            clock.cursorFrame = blocks * 128.0
            buf.clear()
            engine?.renderInto(buf, blocks * 128.0)
            clock.cursorFrame = (blocks + 1) * 128.0
            buf.left.forEach { left.add(it) }
            blocks++
        }

        fun dispatched() {
            clock.cursorFrame = blocks * 128.0
            buf.clear()
            d.renderBlock(cursorFrame = blocks * 128.0, out = buf)
            blocks++
        }

        fun stop() = d.handle(KlangCommLink.Cmd.Cleanup(playbackId = "song"))
    }

    /** [make] stopped at [stopAt], rendered alone for [blocks] blocks; then through the dispatcher for when it goes. */
    fun stopped(make: () -> Show, stopAt: Int, blocks: Int): Ended {
        val direct = make()

        repeat(stopAt) { direct.direct() }
        direct.stop()
        repeat(blocks - stopAt) { direct.direct() }

        val dispatched = make()
        var goneAt = -1
        var released = false

        repeat(stopAt) { dispatched.dispatched() }
        dispatched.stop()

        for (b in stopAt until blocks + 4000) {
            dispatched.dispatched()

            val engine = dispatched.engine

            if (engine == null) {
                goneAt = b
                break
            }

            released = released || engine.releaseStarted
        }

        return Ended(left = direct.left, goneAt = goneAt, released = released)
    }

    /** The stop's block in the landing rows: 0.85 s, after the hiss was requested and before it lands. */
    val landingStop = (0.85 * 48000 / blockFrames).toInt()

    "a chain with a source that lands after the stop starts silent: on a cylinder" {
        // Cylinder 1 on a reverb; a note at 0.6 s requests gain(0.5) (the reverb drains behind it); a note at 0.8 s
        // requests the hiss, parked behind the running swap; the stop at 0.85 s; the hiss lands later, in the stopped
        // engine. The twin requests the same chain with its noise times 0.
        fun cylinderShow(gain: Double) = Show(
            chains = mapOf(
                "rev" to Kat { it.reverb(wet = 0.5.kat, size = 8.kat) },
                "half" to Kat { it.gain(0.5.kat) },
                "hiss" to Kat { it.superimpose({ Kat.whitenoise().mul(gain.kat) }) },
            ),
            notes = listOf(
                Note(cylinder = 1, start = 0.0, end = 0.1, gain = 0.5, katalyst = "rev"),
                Note(cylinder = 1, start = 0.6, end = 0.7, gain = 0.5, katalyst = "half"),
                Note(cylinder = 1, start = 0.8, end = 0.82, gain = 0.5, katalyst = "hiss"),
            ),
        )

        val a = stopped({ cylinderShow(0.1) }, stopAt = landingStop, blocks = 3000)
        val b = stopped({ cylinderShow(0.0) }, stopAt = landingStop, blocks = 3000)

        withClue("on a cylinder: after the stop the output is the twin's, to the bit (no 50 ms of noise where it lands)") {
            (landingStop * blockFrames until a.left.size).all { a.left[it].toBits() == b.left[it].toBits() } shouldBe true
        }
    }

    "a chain with a source that lands after the stop starts silent: at the output" {
        // The same requests on the output's chain, parked there behind its running swap in the same way.
        fun outputShow(gain: Double) = Show(
            chains = mapOf(
                "rev" to Kat { it.reverb(wet = 0.5.kat, size = 8.kat) },
                "half" to Kat { it.gain(0.5.kat) },
                "hiss" to Kat { it.superimpose({ Kat.whitenoise().mul(gain.kat) }) },
            ),
            notes = listOf(Note(cylinder = 1, start = 0.0, end = 0.1, gain = 0.5)),
            masters = listOf(0.0 to "rev", 0.6 to "half", 0.8 to "hiss"),
        )

        val c = stopped({ outputShow(0.1) }, stopAt = landingStop, blocks = 3000)
        val e = stopped({ outputShow(0.0) }, stopAt = landingStop, blocks = 3000)

        withClue("at the output: after the stop the output is the twin's, to the bit") {
            (landingStop * blockFrames until c.left.size).all { c.left[it].toBits() == e.left[it].toBits() } shouldBe true
        }
    }

    "a cached chain's SECOND life that lands after the stop starts silent too: its reset makes it fresh again (output)" {
        // At the output (on a cylinder the noise-times-0 twin is not exact before the landing): the hiss in service
        // from 0 s, a reverb at 0.3 s, gain(0.5) at 0.9 s, the hiss again at 1.1 s, parked behind the running swap
        // (it lands at block 469 when never stopped); the stop at block 413, before it lands. The cached hiss chain
        // is reset where it lands, which must make it fresh again.
        fun show(gain: Double) = Show(
            chains = mapOf(
                "rev" to Kat { it.reverb(wet = 0.5.kat, size = 8.kat) },
                "half" to Kat { it.gain(0.5.kat) },
                "hiss" to Kat { it.superimpose({ Kat.whitenoise().mul(gain.kat) }) },
            ),
            notes = listOf(
                Note(cylinder = 1, start = 0.0, end = 0.1, gain = 0.5),
                Note(cylinder = 1, start = 0.3, end = 0.4, gain = 0.5),
            ),
            masters = listOf(0.0 to "hiss", 0.3 to "rev", 0.9 to "half", 1.1 to "hiss"),
        )
        val secondStop = 413

        val a = stopped({ show(0.1) }, stopAt = secondStop, blocks = 3000)
        val b = stopped({ show(0.0) }, stopAt = secondStop, blocks = 3000)

        withClue("the second life: after the stop the output is the twin's, to the bit") {
            (secondStop * blockFrames until a.left.size).all { a.left[it].toBits() == b.left[it].toBits() } shouldBe true
        }
    }

    "in the release (an endless delay beside it) the stopped noise stays silent: bit-equal to its twin to the end" {
        // Cylinder 1 with a delay at feedback 1 (an endless tail, released 20 s after the note), the noise at the output.
        fun show(gain: Double) = Show(
            chains = mapOf(
                "echo" to Kat { it.delay(wet = 0.5.kat, time = 0.25.kat, feedback = 1.0.kat) },
                "hiss" to Kat { it.superimpose({ Kat.whitenoise().mul(gain.kat) }) },
            ),
            notes = listOf(Note(cylinder = 1, start = 0.0, end = 0.5, gain = 0.5, katalyst = "echo")),
            masters = listOf(0.0 to "hiss"),
        )

        val a = stopped({ show(0.1) }, stopAt = stopBlock, blocks = 10000)
        val b = stopped({ show(0.0) }, stopAt = stopBlock, blocks = 10000)

        println("release with a stopped noise: gone at ${a.goneAt} (twin ${b.goneAt}), released ${a.released} (twin ${b.released})")

        withClue("from 50 ms and a block after the stop to the end, the twin's to the bit (through the release)") {
            val from = stopBlock * blockFrames + 2400 + blockFrames

            (from until a.left.size).all { a.left[it].toBits() == b.left[it].toBits() } shouldBe true
        }
        withClue("released and gone as its twin") {
            a.released shouldBe true
            b.released shouldBe true
            a.goneAt shouldBe b.goneAt
        }
    }

    "a swap's leaving run hears the stop: a noise chain leaving 20 ms before the stop fades with it" {
        fun show(first: KatalystDsl) = Show(
            chains = mapOf("first" to first, "plain" to Kat { it.gain(1.0.kat) }),
            notes = listOf(
                Note(cylinder = 1, start = 0.0, end = 0.5, gain = 0.5, katalyst = "first"),
                Note(cylinder = 1, start = 0.98, end = 0.99, gain = 0.0, katalyst = "plain"),
            ),
        )

        val a = stopped({ show(noise) }, stopAt = stopBlock, blocks = 1500)
        val b = stopped({ show(dry) }, stopAt = stopBlock, blocks = 1500)
        val quiet = quietFrom(a.left, b.left)

        println("a noise chain leaving 20 ms before the stop: exact 0 from ${ms(quiet - stopBlock * blockFrames)} ms after the stop")

        withClue("the difference exact 0 from 50 ms and a block after the stop") {
            quiet shouldBeLessThan stopBlock * blockFrames + 2400 + blockFrames + 1
        }
    }

    "a resume: after the cylinder went while stopped, a new note has the noise at full level from its block, the stream on" {
        fun show(gain: Double) = Show(
            chains = mapOf("hiss" to Kat { it.superimpose({ Kat.whitenoise().mul(gain.kat) }) }),
            notes = listOf(Note(cylinder = 1, start = 0.0, end = 0.5, gain = 0.0, katalyst = "hiss")),
        )
        // The stop at 1.0 s, the noise faded and the cylinder gone by about 1.2 s; a resume at 2.0 s with a note at 2.5 s.
        val noteBlock = (2.5 * 48000 / blockFrames).toInt()

        fun run(gain: Double): List<Double> {
            val s = show(gain)

            repeat(stopBlock) { s.direct() }
            s.stop()
            repeat(750 - stopBlock) { s.direct() }

            withClue("the cylinder went while stopped") {
                s.engine!!.cylinders.cylinders.first { it.id == 1 }.isActive shouldBe false
            }

            // A resume anchors the playback's time anew at "now" (2.0 s): the note at 0.5 s of it is at 2.5 s.
            s.schedule(listOf(Note(cylinder = 1, start = 0.5, end = 1.0, gain = 0.0, katalyst = "hiss")))
            repeat(noteBlock + 40 - 750) { s.direct() }

            return s.left
        }

        val a = run(0.1)
        val b = run(0.0)
        val noise = DoubleArray(a.size) { a[it] - b[it] }
        val o = WhiteNoiseOracle(Random(katalystSourceSeed(host = 1, ordinal = 0, side = 0)))
        val stream = DoubleArray(600 * blockFrames)

        for (k in 0 until 600) {
            o.block(frames = blockFrames, color = 0.0, sampleRate = 48000.0)
                .copyInto(destination = stream, destinationOffset = k * blockFrames)
        }

        val first = noteBlock * blockFrames
        val at = (0 until stream.size - blockFrames).firstOrNull { k ->
            (0 until blockFrames).all { abs(noise[first + it] - stream[k + it] * 0.1) < 1e-15 }
        }

        println("resume: the note's block carries the stream from sample $at")

        withClue("the note's block is the stream at full level, from its first frame") { (at != null) shouldBe true }
        withClue("and the stream continued, no restart from its first sample") { (at ?: 0) shouldBeGreaterThan 0 }
    }

    "a resume 10 blocks after the stop: the noise rises from where the fade stood, no snap and no restart" {
        fun run(gain: Double): List<Double> {
            val s = Show(
                chains = mapOf("hiss" to Kat { it.superimpose({ Kat.whitenoise().mul(gain.kat) }) }),
                notes = listOf(Note(cylinder = 1, start = 0.0, end = 5.0, gain = 0.0, katalyst = "hiss")),
            )

            repeat(stopBlock) { s.direct() }
            s.stop()
            repeat(10) { s.direct() }
            s.schedule(listOf(Note(cylinder = 1, start = 0.2, end = 5.0, gain = 0.0, katalyst = "hiss")))
            repeat(100) { s.direct() }

            return s.left
        }

        val a = run(0.1)
        val b = run(0.0)
        val noise = DoubleArray(a.size) { a[it] - b[it] }

        fun power(block: Int): Double = (block * blockFrames until (block + 1) * blockFrames).sumOf { noise[it] * noise[it] } / blockFrames

        val steady = (300 until 370).map { power(it) }.average()
        val resumeBlock = stopBlock + 10
        // The fade stood at 1 - 10 * 128 / 2400 after ten stopped blocks; the resume block ramps it up by 1 / 2400 a
        // sample: its mean square g^2 over the block, the expectation.
        val g0 = 1.0 - 10.0 * blockFrames / 2400.0
        val want = (1..blockFrames).sumOf { val g = g0 + it / 2400.0; g * g } / blockFrames
        val got = power(resumeBlock) / steady

        println("resume 10 blocks after the stop: the resume block's power ${got} of the steady noise's (the ramp: ${want})")

        withClue("between 0.12 and 0.40 of the steady noise's, and the ramp's within 40 percent ($got against $want)") {
            got shouldBeGreaterThan 0.12
            got shouldBeLessThan 0.40
            abs(got - want) shouldBeLessThan 0.4 * want
        }
        withClue("back at full level 50 ms later") { power(resumeBlock + 25) / steady shouldBeGreaterThan 0.5 }
    }
})
