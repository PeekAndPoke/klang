/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.katalyst

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.audio_be.AudioBuffer
import io.peekandpoke.klang.audio_be.Oversampler
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.ignitor.ScratchBuffers
import io.peekandpoke.klang.audio_be.probes.ProbeOutput
import io.peekandpoke.klang.audio_be.probes.ProbeSignal
import io.peekandpoke.klang.audio_be.probes.ignitorProbeStage
import io.peekandpoke.klang.audio_be.probes.katalystProbeStage
import io.peekandpoke.klang.audio_be.roundTrip
import io.peekandpoke.klang.audio_be.warehouse.ReverbUnits
import io.peekandpoke.klang.audio_be.warehouse.SizedBuffers
import io.peekandpoke.klang.audio_bridge.IgnitorDsl
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystBuilder
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.coarse
import io.peekandpoke.klang.audio_bridge.crush
import io.peekandpoke.klang.audio_bridge.ign
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.oversampleBy
import io.peekandpoke.klang.audio_bridge.range
import io.peekandpoke.klang.audio_bridge.times
import io.peekandpoke.klang.common.infra.KlangMap
import io.peekandpoke.klang.common.infra.klangMapOf
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/**
 * The chain's `crush(bits)` and `coarse(factor)` (KLANG-00503): the voice's two lo-fi laws at the bus position, built
 * through the production chain builder.
 *
 * **The oracles are written here from the decision and the law**, never the engine's cores:
 *  - crush: `floor(x * h) / h` with `h = 2^bits / 2`, clamped to `[-1, 1]`, a NaN sample out as 0; below 1 bit, and
 *    for a knob that is not a finite number (unset on a chain), the input as it is;
 *  - coarse: a clock that starts at 1, takes the input (a non-finite one as 0) and subtracts 1 when it has reached 1,
 *    and advances by `1 / max(factor, 1)` per sample; ONE clock for both sides, a held sample per side; a factor that
 *    is not a positive finite number leaves the block as it is and starts the hold fresh (the clock at 1, the held
 *    samples 0: the chain starts fresh, the maintainer 2026-11-30; the voice carries its clock through, `CoarseLawSpec`);
 *    inside a region of `n` 2x steps the factor counts `2^n` region samples per base-rate period.
 *
 * Each law is also rendered by the voice for the same input (`ignitorProbeStage`, the production voice build), so the
 * chain and the voice are one law; left and right get different inputs.
 */
class KatalystCrushCoarseSpec : StringSpec({

    val sampleRate = 48000
    val blockFrames = 128
    val blocks = 24
    val frames = blocks * blockFrames

    /** Two partials and a slow rise, no value repeated, so every held output names the sample it holds. */
    fun inputL(k: Int): Double = 0.6 * sin(2 * PI * 220.0 * k / sampleRate) + 0.25 * sin(2 * PI * 3170.0 * k / sampleRate) + 1e-7 * k

    /** Another signal on the right, so a stage that crossed or shared the sides would show it. */
    fun inputR(k: Int): Double = 0.7 * sin(2 * PI * 331.0 * k / sampleRate + 0.9) - 0.2 * sin(2 * PI * 1999.0 * k / sampleRate) - 1e-7 * k

    val signal = ProbeSignal(
        name = "two partials",
        left = DoubleArray(frames) { inputL(it) },
        right = DoubleArray(frames) { inputR(it) },
        inputEndFrame = frames,
    )

    fun chain(dsl: KatalystDsl, input: ProbeSignal = signal) =
        katalystProbeStage(dsl = dsl, sampleRate = sampleRate, blockFrames = blockFrames).render(input)

    fun voice(tree: IgnitorDsl, input: ProbeSignal = signal): DoubleArray =
        ignitorProbeStage(tree = tree, sampleRate = sampleRate, blockFrames = blockFrames).render(input).left

    fun build(dsl: KatalystDsl): KatalystChain = KatalystChainBuilder.build(
        dsl = dsl,
        sampleRate = sampleRate,
        blockFrames = blockFrames,
        rings = SizedBuffers.forRings(sampleRate),
        reverbs = ReverbUnits(sampleRate),
    )

    // ── The oracles ─────────────────────────────────────────────────────────────────────────────────────────────────

    fun crushSample(x: Double, bits: Double): Double {
        if (!(bits >= 1.0) || bits == Double.POSITIVE_INFINITY) {
            return x
        }

        val h = 2.0.pow(bits) / 2.0
        val q = (floor(x * h) / h).coerceIn(-1.0, 1.0)

        return if (q.isNaN()) 0.0 else q
    }

    fun crushOracle(input: DoubleArray, bitsPerBlock: (Int) -> Double): DoubleArray =
        DoubleArray(input.size) { crushSample(input[it], bitsPerBlock(it / blockFrames)) }

    /** The hold over both sides on one clock; [factorPerBlock] already counts the samples of the rate it runs at. */
    class HoldOracle(left: DoubleArray, right: DoubleArray, frames: Int, factorPerBlock: (Int) -> Double) {
        val outL = left.copyOf()
        val outR = right.copyOf()

        init {
            var clock = 1.0
            var heldL = 0.0
            var heldR = 0.0
            var b = 0

            while (b * frames < left.size) {
                val f = factorPerBlock(b)

                if (f > 0.0 && f != Double.POSITIVE_INFINITY) {
                    val step = 1.0 / maxOf(f, 1.0)

                    for (i in b * frames until (b + 1) * frames) {
                        if (clock >= 1.0) {
                            heldL = left[i].takeIf { it.isFinite() } ?: 0.0
                            heldR = right[i].takeIf { it.isFinite() } ?: 0.0
                            clock -= 1.0
                        }

                        outL[i] = heldL
                        outR[i] = heldR
                        clock += step
                    }
                } else {
                    // The chain starts fresh (the maintainer, 2026-11-30): a bypass block resets the clock and the
                    // held samples, so the return block takes its own first sample at once.
                    clock = 1.0
                    heldL = 0.0
                    heldR = 0.0
                }

                b++
            }
        }
    }

    fun firstMismatch(actual: DoubleArray, expected: DoubleArray, tolerance: Double = 0.0): Int? =
        actual.indices.firstOrNull { k ->
            if (tolerance == 0.0) {
                actual[k].toRawBits() != expected[k].toRawBits()
            } else {
                !(abs(actual[k] - expected[k]) <= tolerance)
            }
        }

    fun shouldMatch(label: String, actual: DoubleArray, expected: DoubleArray, tolerance: Double = 0.0) {
        withClue("$label: first mismatching frame") {
            firstMismatch(actual, expected, tolerance) shouldBe null
        }
    }

    // ── crush ───────────────────────────────────────────────────────────────────────────────────────────────────────

    "crush: the floor law on each side, and the voice's samples for the same input" {
        for (bits in listOf(1.0, 3.5, 4.0, 8.0)) {
            val out = chain(Kat { it.crush(bits.kat) })

            shouldMatch("crush($bits) left", out.left, crushOracle(signal.left) { bits })
            shouldMatch("crush($bits) right", out.right!!, crushOracle(signal.right) { bits })
            shouldMatch("crush($bits) left against the voice", out.left, voice(IgnitorDsl.Sample.crush(bits.ign)))
        }

        // Engaged: 4 bits really moves the signal.
        val moved = chain(Kat { it.crush(4.kat) }).left
        signal.left.indices.maxOf { abs(moved[it] - signal.left[it]) } shouldBeGreaterThan 0.05
    }

    "crush: below 1 bit, and a knob that is not finite (unset on a chain), the bus passes bit for bit" {
        for (bits in listOf(0.999, 0.0, -4.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val out = chain(Kat { it.crush(bits.kat) })

            shouldMatch("crush($bits) left", out.left, signal.left)
            shouldMatch("crush($bits) right", out.right!!, signal.right)
        }

        // A slot that reads +Infinity is unset too (the voice's slot reads its default there, 0: off).
        val slot = build(Kat { it.crush(Kat.param("b", 4.0)) })
        val out = renderWritten(slot, { klangMapOf("b" to Double.POSITIVE_INFINITY) }, signal)
        shouldMatch("crush(slot +Infinity) left", out.left, signal.left)
    }

    "crush: a NaN sample comes out as 0, an infinity as the clamp's rail, on its own side only" {
        val poisoned = signal.left.copyOf().also {
            it[300] = Double.NaN
            it[301] = Double.POSITIVE_INFINITY
            it[302] = Double.NEGATIVE_INFINITY
        }
        val out = chain(Kat { it.crush(4.kat) }, ProbeSignal("poison", poisoned, signal.right, frames))

        out.left[300] shouldBe 0.0
        out.left[301] shouldBe 1.0
        out.left[302] shouldBe -1.0
        shouldMatch("crush(4) right untouched by the left's poison", out.right!!, crushOracle(signal.right) { 4.0 })
    }

    "crush: a Kat.param written per block is read once per block, no glide (the moved depth steps at the edge)" {
        val perBlock = listOf(4.0, 4.0, 8.0, 0.0, 2.5, Double.NaN, 1.0, 6.0)
        val bitsOf = { b: Int -> perBlock[b % perBlock.size] }
        val out = renderWritten(build(Kat { it.crush(Kat.param("b", 4.0)) }), { b -> klangMapOf("b" to bitsOf(b)) }, signal)

        shouldMatch("left", out.left, crushOracle(signal.left, bitsOf))
        shouldMatch("right", out.right!!, crushOracle(signal.right, bitsOf))
    }

    "crush: a Kat expression is the knob it computes (Kat.param times 2)" {
        val out = chain(Kat { it.crush(Kat.param("b", 2.0).times(2.kat)) })

        shouldMatch("crush(2 * 2) left", out.left, crushOracle(signal.left) { 4.0 })
    }

    // ── coarse ──────────────────────────────────────────────────────────────────────────────────────────────────────

    "coarse: the hold law on both sides, one clock, a held sample per side, and the voice's samples" {
        for (factor in listOf(2.0, 4.0, 2.7, 7.5, 1000.0)) {
            val out = chain(Kat { it.coarse(factor.kat) })
            val want = HoldOracle(signal.left, signal.right, blockFrames) { factor }

            shouldMatch("coarse($factor) left", out.left, want.outL)
            shouldMatch("coarse($factor) right", out.right!!, want.outR)
            shouldMatch("coarse($factor) left against the voice", out.left, voice(IgnitorDsl.Sample.coarse(factor.ign)))
        }
    }

    "coarse: left and right are taken at the same instants (one clock), at a factor that does not divide the block" {
        val out = chain(Kat { it.coarse(2.7.kat) })
        val takesL = (1 until frames).filter { out.left[it] != out.left[it - 1] }
        val right = out.right!!
        val takesR = (1 until frames).filter { right[it] != right[it - 1] }

        withClue("the first takes: left ${takesL.take(8)}, right ${takesR.take(8)}") {
            takesL shouldBe takesR
            (abs(takesL.size - frames / 2.7) < 2.0) shouldBe true
        }
    }

    "coarse: at or below 1, and a knob that is not finite (unset on a chain), the bus passes bit for bit" {
        for (factor in listOf(1.0, 0.5, 0.0, -2.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val out = chain(Kat { it.coarse(factor.kat) })

            shouldMatch("coarse($factor) left", out.left, signal.left)
            shouldMatch("coarse($factor) right", out.right!!, signal.right)
        }
    }

    "coarse: a Kat.param written per block is read once per block: the clock carries on, a bypass block starts it fresh" {
        // 4, then a bypass (0), then 3, then (0, 1] (every sample, clock running), then a non-finite (unset: bypass), ...
        val perBlock = listOf(4.0, 4.0, 0.0, 3.0, 0.5, 6.5, Double.NaN, 2.0, 5.0, -1.0, 4.0, 1.0)
        val factorOf = { b: Int -> perBlock[b % perBlock.size].let { if (it.isFinite()) it else Double.NaN } }
        val built = build(Kat { it.coarse(Kat.param("f", 4.0)) })
        val out = renderWritten(built, { b -> klangMapOf("f" to perBlock[b % perBlock.size]) }, signal)
        val want = HoldOracle(signal.left, signal.right, blockFrames, factorOf)

        shouldMatch("left", out.left, want.outL)
        shouldMatch("right", out.right!!, want.outR)
    }

    // ── The chain starts fresh after a bypass (the maintainer, 2026-11-30) ──────────────────────────────────────────

    /** A 110 Hz sine at 0.5 on the left, a 170 Hz sine at 0.4 on the right: the reviewer's case, a side each. */
    val tone = ProbeSignal(
        name = "tones",
        left = DoubleArray(40 * blockFrames + 40 * blockFrames) { 0.5 * sin(2 * PI * 110.0 * it / sampleRate) },
        right = DoubleArray(40 * blockFrames + 40 * blockFrames) { 0.4 * sin(2 * PI * 170.0 * it / sampleRate + 0.7) },
        inputEndFrame = 80 * blockFrames,
    )

    /** The largest |y[n] - y[n-1]| of [y] over `[from, to)`, the step at `from` included. */
    fun largestStep(y: DoubleArray, from: Int, to: Int): Double = (from until to).maxOf { abs(y[it] - y[it - 1]) }

    "coarse: a return from a bypass takes the live signal at once, no sample of before the pause (factors not dividing 128)" {
        // 31 blocks engaged before the pause (3968 samples, a multiple of none of these factors), so that without the
        // fresh start every factor would replay samples of before the pause (1, 2, 4, 4, 32 at 3, 5, 7.3, 12, 100).
        for (factor in listOf(3.0, 5.0, 6.0, 7.3, 12.0, 100.0)) {
            for (pause in listOf(1, 37)) {
                for (off in listOf(0.0, Double.NaN)) {
                    val back = 31 + pause
                    val factorOf = { b: Int -> if (b in 31 until back) off else factor }
                    val built = build(Kat { it.coarse(Kat.param("f", factor)) })
                    val out = renderWritten(built, { b -> klangMapOf("f" to factorOf(b)) }, tone, blocksToRun = back + 10)
                    val at = back * blockFrames
                    val label = "coarse($factor), $pause block(s) at $off"

                    withClue("$label: the return block's first sample is its own input") {
                        out.left[at] shouldBe tone.left[at]
                        out.right!![at] shouldBe tone.right[at]
                    }

                    // The steady hold's largest step, from the law: a sine of amplitude a and frequency f held for at most
                    // ceil(factor) + 1 samples moves by at most 2 a sin(pi f (ceil(factor) + 1) / fs) between two holds. The
                    // + 1 is the law's "give or take one": the clock sums 1 / factor in floats, and at 6, 7, 10, 13 ... it
                    // falls one ulp short of 1, so the first hold after a fresh start is one sample longer.
                    for ((side, y, wave) in listOf(Triple("left", out.left, 0.5 to 110.0), Triple("right", out.right!!, 0.4 to 170.0))) {
                        val steady = 2.0 * wave.first * sin(PI * wave.second * (ceil(factor) + 1.0) / sampleRate) + 1e-12
                        val onReturn = largestStep(y, from = at, to = at + blockFrames)

                        withClue("$label, $side: the largest step on the return $onReturn, steady at most $steady") {
                            (onReturn <= steady) shouldBe true
                        }
                    }
                }
            }
        }
    }

    "coarse: a Kat expression and a modulator are read once per block" {
        val doubled = chain(Kat { it.coarse(Kat.param("f", 2.0).times(2.kat)) })
        val want = HoldOracle(signal.left, signal.right, blockFrames) { 4.0 }

        shouldMatch("coarse(2 * 2) left", doubled.left, want.outL)

        // A slow square between 2 and 6: its value is the block's factor, from the knob's own clock (a knob built alone,
        // ticked once per block as the chain ticks it).
        val node = Kat.square(20.kat).range(from = 2.kat, to = 6.kat)
        val knob = testKnob(node = node, noises = KatalystNoiseOrdinals())
        val values = DoubleArray(blocks) {
            knob.tick()
            knob.value
        }
        val modulated = chain(Kat { it.coarse(node) })
        val wantModulated = HoldOracle(signal.left, signal.right, blockFrames) { values[it] }

        withClue("the square moves within the render: ${values.toList()}") {
            (values.toSet().size >= 2) shouldBe true
        }

        shouldMatch("coarse(square) left", modulated.left, wantModulated.outL)
        shouldMatch("coarse(square) right", modulated.right!!, wantModulated.outR)
    }

    "coarse: a non-finite input sample is held as 0 for its whole hold, on its own side only" {
        val poisoned = signal.left.copyOf().also { it[400] = Double.NaN }
        val input = ProbeSignal("poison", poisoned, signal.right, frames)
        val out = chain(Kat { it.coarse(4.kat) }, input)
        val want = HoldOracle(poisoned, signal.right, blockFrames) { 4.0 }

        (400 until 404).map { out.left[it] } shouldBe List(4) { 0.0 }
        shouldMatch("left", out.left, want.outL)
        shouldMatch("right", out.right!!, want.outR)
    }

    "coarse: reset starts a fresh life, the clock at 1 and the held samples 0, as a new chain" {
        val built = build(Kat { it.coarse(3.3.kat) })
        val first = renderWritten(built, { null }, signal, blocksToRun = 7)

        built.reset()

        val again = renderWritten(built, { null }, signal)
        val fresh = renderWritten(build(Kat { it.coarse(3.3.kat) }), { null }, signal)

        first.left.size shouldBe frames
        shouldMatch("after reset, left", again.left, fresh.left)
        shouldMatch("after reset, right", again.right!!, fresh.right!!)
    }

    "a chain that nothing configured runs both stages from its first sample (KLANG-00468), and again after a reset" {
        val built = build(Kat { it.crush(4.kat).coarse(3.kat) })
        val ctx = KatalystContext(blockFrames = blockFrames, mixBuffer = StereoBuffer(blockFrames))
        val crushed = crushOracle(signal.left) { 4.0 }
        val crushedR = crushOracle(signal.right) { 4.0 }
        val want = HoldOracle(crushed, crushedR, blockFrames) { 3.0 }

        for (life in 0 until 2) {
            for (b in 0 until 3) {
                val from = b * blockFrames

                signal.left.copyInto(ctx.mixBuffer.left, destinationOffset = 0, startIndex = from, endIndex = from + blockFrames)
                signal.right.copyInto(ctx.mixBuffer.right, destinationOffset = 0, startIndex = from, endIndex = from + blockFrames)
                built.process(ctx)

                withClue("life $life, block $b") {
                    (0 until blockFrames).map { ctx.mixBuffer.left[it] } shouldBe (0 until blockFrames).map { want.outL[from + it] }
                    (0 until blockFrames).map { ctx.mixBuffer.right[it] } shouldBe (0 until blockFrames).map { want.outR[from + it] }
                }
            }

            built.reset()
        }
    }

    "neither stage reports a tail or a latency" {
        val chain = build(Kat { it.crush(4.kat).coarse(4.kat) })

        chain.applyParams(null)
        chain.hasTail() shouldBe false
        chain.declaresTail shouldBe false
        chain.latencyFrames shouldBe 0
    }

    // ── Inside a region ─────────────────────────────────────────────────────────────────────────────────────────────

    /** [input] up by [stages] 2x steps, [shape] at the region's rate on both sides with one state, down. */
    fun regionOracle(
        stages: Int,
        shape: (left: DoubleArray, right: DoubleArray) -> Pair<DoubleArray, DoubleArray>,
    ): Pair<DoubleArray, DoubleArray> {
        // Up first, the whole render at the region's rate, then the law over it, then down: the law sees the region's
        // samples in order, as the stage does block by block.
        val upL = DoubleArray(frames shl stages)
        val upR = DoubleArray(frames shl stages)
        val osL = Oversampler(stages)
        val osR = Oversampler(stages)
        val scratch = ScratchBuffers(blockFrames)

        for (b in 0 until blocks) {
            val inL = AudioBuffer(blockFrames) { signal.left[b * blockFrames + it] }
            val inR = AudioBuffer(blockFrames) { signal.right[b * blockFrames + it] }

            osL.roundTrip(buffer = inL, offset = 0, length = blockFrames, scratch = scratch) { work, count ->
                for (i in 0 until count) {
                    upL[(b * blockFrames shl stages) + i] = work[i]
                }
            }
            osR.roundTrip(buffer = inR, offset = 0, length = blockFrames, scratch = scratch) { work, count ->
                for (i in 0 until count) {
                    upR[(b * blockFrames shl stages) + i] = work[i]
                }
            }
        }

        val (shapedL, shapedR) = shape(upL, upR)
        val downL = DoubleArray(frames)
        val downR = DoubleArray(frames)
        val dL = Oversampler(stages)
        val dR = Oversampler(stages)

        for (b in 0 until blocks) {
            val blockL = AudioBuffer(blockFrames) { signal.left[b * blockFrames + it] }
            val blockR = AudioBuffer(blockFrames) { signal.right[b * blockFrames + it] }
            val base = b * blockFrames shl stages

            dL.roundTrip(buffer = blockL, offset = 0, length = blockFrames, scratch = scratch) { work, count ->
                for (i in 0 until count) {
                    work[i] = shapedL[base + i]
                }
            }
            dR.roundTrip(buffer = blockR, offset = 0, length = blockFrames, scratch = scratch) { work, count ->
                for (i in 0 until count) {
                    work[i] = shapedR[base + i]
                }
            }

            for (i in 0 until blockFrames) {
                downL[b * blockFrames + i] = blockL[i]
                downR[b * blockFrames + i] = blockR[i]
            }
        }

        return downL to downR
    }

    "inside oversampleBy(4): coarse(4) holds 16 region samples, four base periods, then the down converter" {
        val out = chain(Kat { it.oversampleBy(4) { r -> r.coarse(4.kat) } })
        val (wantL, wantR) = regionOracle(stages = 2) { l, r ->
            val hold = HoldOracle(l, r, blockFrames shl 2) { 16.0 }
            hold.outL to hold.outR
        }

        shouldMatch("left", out.left, wantL, tolerance = 1e-12)
        shouldMatch("right", out.right!!, wantR, tolerance = 1e-12)
        shouldMatch(
            "left against the voice's region",
            out.left,
            voice(IgnitorDsl.Sample.oversampleBy(4.ign) { it.coarse(4.ign) }),
            tolerance = 1e-12,
        )

        // Not the 1x hold of 4 converted: the region made its edges at its own rate, and the converter filtered them.
        val atBase = chain(Kat { it.coarse(4.kat) }).left
        signal.left.indices.drop(256).maxOf { abs(out.left[it] - atBase[it]) } shouldBeGreaterThan 0.01
    }

    "inside oversampleBy(4): a non-finite knob is unset, the identity of the region (the voice holds at +Infinity there)" {
        val trip = chain(Kat { it.oversampleBy(4) { r -> r.gain(1.kat) } })

        for (value in listOf(Double.POSITIVE_INFINITY, Double.NaN)) {
            shouldMatch("region coarse($value) left", chain(Kat { it.oversampleBy(4) { r -> r.coarse(value.kat) } }).left, trip.left)
            shouldMatch("region crush($value) left", chain(Kat { it.oversampleBy(4) { r -> r.crush(value.kat) } }).left, trip.left)
        }
    }

    "inside oversampleBy(4): coarse(0.5) and coarse(1) hold 2 and 4 region samples; 0.25, 0.1 and 0 are the identity" {
        for ((factor, hold) in listOf(0.5 to 2.0, 1.0 to 4.0)) {
            val out = chain(Kat { it.oversampleBy(4) { r -> r.coarse(factor.kat) } })
            val (wantL, wantR) = regionOracle(stages = 2) { l, r ->
                val held = HoldOracle(l, r, blockFrames shl 2) { hold }
                held.outL to held.outR
            }

            shouldMatch("region coarse($factor) left", out.left, wantL, tolerance = 1e-12)
            shouldMatch("region coarse($factor) right", out.right!!, wantR, tolerance = 1e-12)
        }

        val trip = chain(Kat { it.oversampleBy(4) { r -> r.gain(1.kat) } })

        for (factor in listOf(0.25, 0.1, 0.0)) {
            val out = chain(Kat { it.oversampleBy(4) { r -> r.coarse(factor.kat) } })

            shouldMatch("region coarse($factor) left, the identity", out.left, trip.left)
            shouldMatch("region coarse($factor) right, the identity", out.right!!, trip.right!!)
        }
    }

    "inside oversampleBy(4): crush(4) quantizes every region sample, 4 bits still, then the down converter" {
        val out = chain(Kat { it.oversampleBy(4) { r -> r.crush(4.kat) } })
        val (wantL, wantR) = regionOracle(stages = 2) { l, r ->
            DoubleArray(l.size) { crushSample(l[it], 4.0) } to DoubleArray(r.size) { crushSample(r[it], 4.0) }
        }

        shouldMatch("left", out.left, wantL, tolerance = 1e-12)
        shouldMatch("right", out.right!!, wantR, tolerance = 1e-12)
        shouldMatch(
            "left against the voice's region",
            out.left,
            voice(IgnitorDsl.Sample.oversampleBy(4.ign) { it.crush(4.ign) }),
            tolerance = 1e-12,
        )
    }

    /** Every coarse stage of [chain], at any depth: in region bodies and in parallel branches. */
    fun coarseStages(chain: KatalystChain): List<KatalystCoarseEffect> = chain.pipeline.flatMap { fx ->
        when (fx) {
            is KatalystCoarseEffect -> listOf(fx)
            is KatalystRegionEffect -> coarseStages(fx.body)
            is KatalystParallelEffect -> fx.branches.flatMap { coarseStages(it) }
            else -> emptyList()
        }
    }

    /** The hold runs of [fx] over a ramp, driven alone at [regionFrames] per block after [chain]'s writers applied. */
    fun runLengths(chain: KatalystChain, fx: KatalystCoarseEffect, regionFrames: Int): List<Int> {
        chain.applyParams(null)

        val ctx = KatalystContext(blockFrames = regionFrames, mixBuffer = StereoBuffer(regionFrames))
        val out = DoubleArray(4 * regionFrames)

        for (b in 0 until 4) {
            for (i in 0 until regionFrames) {
                ctx.mixBuffer.left[i] = (b * regionFrames + i + 1).toDouble()
                ctx.mixBuffer.right[i] = -(b * regionFrames + i + 1).toDouble()
            }

            fx.process(ctx)
            ctx.mixBuffer.left.copyInto(out, destinationOffset = b * regionFrames, startIndex = 0, endIndex = regionFrames)
        }

        val runs = mutableListOf<Int>()
        var run = 1

        for (i in 1 until out.size) {
            if (out[i] == out[i - 1]) {
                run++
            } else {
                runs.add(run)
                run = 1
            }
        }

        return runs
    }

    "at any depth the hold counts base-rate periods: coarse(4) holds 4 times the region's ratio at the region's rate" {
        val cases: List<Triple<String, (KatalystBuilder) -> KatalystBuilder, Int>> = listOf(
            Triple("no region", { k -> k.coarse(4.kat) }, 4),
            Triple("oversampleBy(2)", { k -> k.oversampleBy(2) { r -> r.coarse(4.kat) } }, 8),
            Triple("oversampleBy(4)", { k -> k.oversampleBy(4) { r -> r.coarse(4.kat) } }, 16),
            Triple("oversampleBy(8)", { k -> k.oversampleBy(8) { r -> r.coarse(4.kat) } }, 32),
            Triple("a region in a region, 2x in 2x", { k -> k.oversampleBy(2) { r -> r.oversampleBy(2) { s -> s.coarse(4.kat) } } }, 16),
            Triple(
                "oversampleAtLeast(4) inside 4x, stepless",
                { k -> k.oversampleBy(4) { r -> r.oversampleAtLeast(4) { s -> s.coarse(4.kat) } } },
                16,
            ),
            Triple("a branch in a region", { k -> k.oversampleBy(4) { r -> r.parallel({ a -> a.coarse(4.kat) }, { b -> b }) } }, 16),
            Triple("a region in a branch", { k -> k.parallel({ a -> a.oversampleBy(4) { r -> r.coarse(4.kat) } }, { b -> b }) }, 16),
        )

        for ((name, door, hold) in cases) {
            val chain = build(Kat { door(it) })
            val fx = coarseStages(chain).single()
            val runs = runLengths(chain, fx, regionFrames = blockFrames * hold / 4)

            withClue("$name: the runs ${runs.take(6)}") {
                runs.dropLast(1).toSet() shouldBe setOf(hold)
            }
        }
    }

    "coarse inside oversampleBy(4): the stage built there starts fresh after a bypass too, at the region's rate" {
        // The region's coarse stage driven alone at the region's block (512 frames), its knob from the production chain's
        // writers, over a ramp that never repeats: the return block's first region sample is that block's own input.
        val regionFrames = blockFrames shl 2

        // 4 lead blocks of 512 (2048 region samples), aligned with none of the holds (12, 29.2, 48, 400 region samples),
        // so that without the fresh start each would replay samples of before the pause (4, 26, 16, 353).
        for (factor in listOf(3.0, 7.3, 12.0, 100.0)) {
            for (pause in listOf(1, 37)) {
                val back = 4 + pause
                val chain = build(Kat { it.oversampleBy(4) { r -> r.coarse(Kat.param("f", factor)) } })
                val fx = coarseStages(chain).single()
                val ctx = KatalystContext(blockFrames = regionFrames, mixBuffer = StereoBuffer(regionFrames))

                for (b in 0..back) {
                    chain.applyParams(klangMapOf("f" to (if (b in 4 until back) 0.0 else factor)))

                    for (i in 0 until regionFrames) {
                        ctx.mixBuffer.left[i] = 1e-4 * (b * regionFrames + i + 1)
                        ctx.mixBuffer.right[i] = -1e-4 * (b * regionFrames + i + 1)
                    }

                    fx.process(ctx)
                }

                withClue("region coarse($factor), $pause block(s) at 0: the return block's first sample is its own input") {
                    ctx.mixBuffer.left[0] shouldBe 1e-4 * (back * regionFrames + 1)
                    ctx.mixBuffer.right[0] shouldBe -1e-4 * (back * regionFrames + 1)
                }
            }
        }
    }
})

/**
 * [chain] over [input] block by block, its owner's map written before every block from [paramsOf] (null for none), as a
 * cylinder's owner commits a pattern's `katp`; [blocksToRun] blocks from the start.
 */
private fun renderWritten(
    chain: KatalystChain,
    paramsOf: (Int) -> KlangMap<Double>?,
    input: ProbeSignal,
    blockFrames: Int = 128,
    blocksToRun: Int = input.frames / blockFrames,
): ProbeOutput {
    val ctx = KatalystContext(blockFrames = blockFrames, mixBuffer = StereoBuffer(blockFrames))
    val left = DoubleArray(input.frames)
    val right = DoubleArray(input.frames)

    for (b in 0 until blocksToRun) {
        val at = b * blockFrames

        input.left.copyInto(destination = ctx.mixBuffer.left, destinationOffset = 0, startIndex = at, endIndex = at + blockFrames)
        input.right.copyInto(destination = ctx.mixBuffer.right, destinationOffset = 0, startIndex = at, endIndex = at + blockFrames)
        chain.applyParams(paramsOf(b))
        chain.process(ctx)
        ctx.mixBuffer.left.copyInto(destination = left, destinationOffset = at, startIndex = 0, endIndex = blockFrames)
        ctx.mixBuffer.right.copyInto(destination = right, destinationOffset = at, startIndex = 0, endIndex = blockFrames)
    }

    return ProbeOutput(left = left, right = right)
}
