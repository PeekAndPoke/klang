/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.ignitor

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.audio_be.AudioBuffer
import io.peekandpoke.klang.audio_be.Oversampler
import io.peekandpoke.klang.audio_be.roundTrip
import io.peekandpoke.klang.audio_bridge.Ign
import io.peekandpoke.klang.audio_bridge.IgnitorDsl
import io.peekandpoke.klang.audio_bridge.coarse
import io.peekandpoke.klang.audio_bridge.ign
import io.peekandpoke.klang.audio_bridge.mul
import io.peekandpoke.klang.audio_bridge.oversampleBy
import io.peekandpoke.klang.audio_bridge.plus
import io.peekandpoke.klang.audio_bridge.range
import kotlin.math.abs
import kotlin.random.Random

/**
 * **The coarse law (the sample-and-hold the voice's `CoarseIgnitor` runs), against an oracle written here** (test
 * consolidation gap, 2026-09-28). The law's home is `CoarseCore` since KLANG-00503 (shared with the chain's `coarse`
 * stage; it lived in the node's loop before, and these rows were green on that code first); before this spec only the
 * baseline's whole-voice rows pinned it in exact bits (`ModulationClockSpec` pins the grid's anchoring and the
 * bypass arms at integer factors).
 *
 * The documented law: a hold clock that starts at 1 ("take a sample NOW", ledger W1), takes the input and subtracts 1
 * whenever it has reached 1, and advances by `1 / max(factor, 1)` per sample. A FRACTIONAL factor therefore holds
 * alternately `ceil(factor)` and `floor(factor)` samples (7.5 holds 8, 7, 8, 7, ...); a factor in (0, 1] takes
 * every sample.
 */
class CoarseLawSpec : StringSpec({

    val sampleRate = 48000

    /** A ramp with no repeated value, so every output sample names the input sample it holds. */
    fun ramp(n: Int): DoubleArray = DoubleArray(n) { i -> 0.001 * (i + 1) }

    fun oracle(input: DoubleArray, factor: Double): DoubleArray {
        val increment = 1.0 / maxOf(factor, 1.0)
        val out = DoubleArray(input.size)
        var clock = 1.0
        var held = 0.0

        for (i in input.indices) {
            if (clock >= 1.0) {
                held = input[i]
                clock -= 1.0
            }

            out[i] = held
            clock += increment
        }

        return out
    }

    "the hold law, bit for bit, at integer and fractional factors, over blocks and ragged windows" {
        val total = 1024
        val input = ramp(total)
        val framings = listOf(List(8) { 128 }, listOf(37, 91, 128, 5, 251, 128, 384))

        for (factor in listOf(0.5, 1.0, 2.0, 3.0, 7.5, 2.7)) {
            val expected = oracle(input, factor)

            for (windows in framings) {
                val out = renderNodeWindows(ArrayIgnitor(input).coarse(ParamIgnitor("factor", factor)), windows, sampleRate)

                withClue("factor $factor, windows $windows: first mismatching frame") {
                    input.indices.firstOrNull { out[it].toRawBits() != expected[it].toRawBits() } shouldBe null
                }
            }
        }
    }

    "a fractional factor holds 7 or 8 samples, 7.5 on average (200 takes in 1500 samples), not a steady 7" {
        // The oracle row above covers this in bits; this row states the audible consequence of `1 / factor` (not
        // `1 / floor(factor)`) in the terms of the law. The clock accumulates `1 / 7.5` in floats, so a hold lands a
        // sample early or late now and then (the KDoc's "give or take one"); the count of takes is the invariant.
        val n = 1500
        val input = ramp(n)
        val out = renderNodeWindows(ArrayIgnitor(input).coarse(ParamIgnitor("factor", 7.5)), List(12) { 125 }, sampleRate)
        val holds = mutableListOf<Int>()
        var run = 1

        for (i in 1 until n) {
            if (out[i] == out[i - 1]) {
                run++
            } else {
                holds.add(run)
                run = 1
            }
        }

        holds.add(run)

        withClue("holds $holds") {
            holds.toSet() shouldBe setOf(7, 8)
            holds.size shouldBeInRange 200..201
        }
    }

    "a non-finite input is held as 0 for its whole hold, never as itself (audit L4-07)" {
        // One +Inf (and in the second run one NaN, and one -Inf) on a take: the held value is 0 for the factor's frames,
        // then the next take holds the ramp again. With `nanGuard` the infinity was held for `factor` frames.
        val factor = 4.0
        val n = 64

        for (bad in listOf(Double.POSITIVE_INFINITY, Double.NaN, Double.NEGATIVE_INFINITY)) {
            val input = ramp(n).also { it[8] = bad }
            val expected = oracle(input.copyOf().also { it[8] = 0.0 }, factor)
            val out = renderNodeWindows(ArrayIgnitor(input).coarse(ParamIgnitor("factor", factor)), listOf(5, 59), sampleRate)

            withClue("input $bad at frame 8 (a take): first mismatching frame") {
                input.indices.firstOrNull { out[it].toRawBits() != expected[it].toRawBits() } shouldBe null
            }

            withClue("input $bad: the hold of frames 8 to 11 is exactly 0") {
                (8 until 12).map { out[it] } shouldBe List(4) { 0.0 }
            }
        }
    }

    // ── The whole voice through the DSL build (KLANG-00503: the law moved into `CoarseCore`) ───────────────────────────
    //
    // Written and run green on the code BEFORE the move (the law in `CoarseIgnitor`, the region rule an Ignitor multiply
    // in the runtime's `Coarse` arm), and kept: the voice renders the same bits after it. The factor is read once per
    // block; a factor that is not a positive finite number is a bypass for that block with the clock and the held sample
    // left as they stand; inside a region the factor is multiplied by the region's rate ratio through the Ignitor's
    // `times` law (`safeOut`: NaN to 0, beyond 1e15 to 1e15), so it holds the same time.

    val blockFrames = 128
    val blocks = 24
    val noteHz = 220.0

    fun renderVoice(dsl: IgnitorDsl): DoubleArray {
        val ctx = IgniteContext(
            sampleRate = sampleRate,
            voiceDurationFrames = sampleRate,
            gateEndFrame = sampleRate,
            scratchBuffers = ScratchBuffers(blockFrames),
            random = Random(7),
        )
        val ignitor = dsl.buildExciter(random = ctx.random, freqHz = noteHz, sampleRate = sampleRate).ignitor
        val buffer = AudioBuffer(blockFrames)
        val out = DoubleArray(blocks * blockFrames)

        for (b in 0 until blocks) {
            ctx.updateOffsetAndLength(offset = 0, length = blockFrames)
            ignitor.generate(buffer, noteHz, ctx)

            for (i in 0 until blockFrames) {
                out[b * blockFrames + i] = buffer[i]
            }

            ctx.voiceElapsedFrames += blockFrames
        }

        return out
    }

    /** The Ignitor's `times` law on the factor and the ratio, written out: NaN is 0, the magnitude at most 1e15. */
    fun timesWrittenOut(a: Double, b: Double): Double {
        val v = a * b

        return when {
            v.isNaN() -> 0.0
            v > 1e15 -> 1e15
            v < -1e15 -> -1e15
            else -> v
        }
    }

    /** One hold state, carried across blocks: the clock and the held sample. */
    class Hold {
        var clock = 1.0
        var held = 0.0
    }

    /** One block of the law at [factor] (already the effective one) over `work[0 until count]`, in place. */
    fun holdBlock(work: DoubleArray, count: Int, factor: Double, state: Hold) {
        if (!(factor > 0.0) || factor == Double.POSITIVE_INFINITY) {
            return
        }

        val increment = 1.0 / maxOf(factor, 1.0)

        for (i in 0 until count) {
            if (state.clock >= 1.0) {
                val x = work[i]
                state.held = if (x.isNaN() || x.isInfinite()) 0.0 else x
                state.clock -= 1.0
            }

            work[i] = state.held
            state.clock += increment
        }
    }

    /** The law over a whole render at 1x: [factors] one per block. */
    fun oracleOutside(input: DoubleArray, factors: DoubleArray): DoubleArray {
        val out = input.copyOf()
        val state = Hold()

        for (b in 0 until blocks) {
            val block = DoubleArray(blockFrames) { out[b * blockFrames + it] }

            holdBlock(block, blockFrames, factors[b], state)
            block.copyInto(out, destinationOffset = b * blockFrames)
        }

        return out
    }

    /** The law inside an oversampling region of [stages] 2x steps: the input up, the hold at the region's rate, down. */
    fun oracleInside(input: DoubleArray, factors: DoubleArray, stages: Int): DoubleArray {
        val out = input.copyOf()
        val state = Hold()
        val os = Oversampler(stages)
        val scratch = ScratchBuffers(blockFrames)
        val ratio = (1 shl stages).toDouble()

        for (b in 0 until blocks) {
            val block = AudioBuffer(blockFrames) { out[b * blockFrames + it] }

            os.roundTrip(buffer = block, offset = 0, length = blockFrames, scratch = scratch) { work, count ->
                val copy = DoubleArray(count) { work[it] }

                holdBlock(copy, count, timesWrittenOut(factors[b], ratio), state)

                for (i in 0 until count) {
                    work[i] = copy[i]
                }
            }

            block.copyInto(destination = out, destinationOffset = b * blockFrames)
        }

        return out
    }

    fun firstMismatch(actual: DoubleArray, expected: DoubleArray, tolerance: Double): Int? =
        actual.indices.firstOrNull { k ->
            if (tolerance == 0.0) {
                actual[k].toRawBits() != expected[k].toRawBits()
            } else {
                !(abs(actual[k] - expected[k]) <= tolerance)
            }
        }

    val saw = IgnitorDsl.Saw()

    "the voice: a number, a slot and the bypass values outside a region, bit for bit (the old code and the core alike)" {
        val dry = renderVoice(saw)

        for (factor in listOf(4.0, 2.7, 7.5, 1.0, 0.5, 0.0, -3.0, Double.NaN, Double.POSITIVE_INFINITY, 1e300)) {
            val expected = oracleOutside(dry, DoubleArray(blocks) { factor })

            withClue("voice coarse($factor): first mismatching frame") {
                firstMismatch(renderVoice(saw.coarse(IgnitorDsl.Constant(factor))), expected, tolerance = 0.0) shouldBe null
            }

            withClue("voice coarse(Param f = $factor): first mismatching frame") {
                firstMismatch(renderVoice(saw.coarse(IgnitorDsl.Param("f", factor))), expected, tolerance = 0.0) shouldBe null
            }
        }
    }

    "the voice: a moving factor is read once per block, its bypass blocks freeze the clock, bit for bit" {
        // A sine from -2 to 9 at 37 Hz: blocks at or below 0 bypass, blocks in (0, 1] take every sample, the rest hold.
        val lfo = Ign.sine(37.ign).range(from = (-2).ign, to = 9.ign)
        val dry = renderVoice(saw)
        val lfoRender = renderVoice(lfo)
        val factors = DoubleArray(blocks) { lfoRender[it * blockFrames] }

        withClue("the LFO crosses the bypass: ${factors.toList()}") {
            factors.any { it <= 0.0 } shouldBe true
            factors.any { it > 2.0 } shouldBe true
        }

        withClue("voice coarse(lfo): first mismatching frame") {
            firstMismatch(renderVoice(saw.coarse(lfo)), oracleOutside(dry, factors), tolerance = 0.0) shouldBe null
        }
    }

    "the voice inside a region holds the factor times the rate ratio, at the region's rate (2x, 4x, 8x)" {
        val dry = renderVoice(saw)

        for ((factor, stages) in listOf(4.0 to 1, 4.0 to 2, 3.0 to 2, 2.5 to 3, 1.5 to 2)) {
            val expected = oracleInside(dry, DoubleArray(blocks) { factor }, stages)
            val inside = renderVoice(saw.oversampleBy((1 shl stages).ign) { it.coarse(IgnitorDsl.Param("f", factor)) })

            withClue("voice oversampleBy(${1 shl stages}) { coarse($factor) }: first mismatching frame") {
                firstMismatch(inside, expected, tolerance = 1e-12) shouldBe null
            }
        }
    }

    "the voice inside a region: a leaf factor at or below 1 is not built (the gate), the plain round trip" {
        // The gate reads the raw leaf, so inside a region a factor in (0, 1] is no stage on a voice, where a moving
        // factor there holds `factor * ratio` region samples (the two rows after this one). Recorded, kept by the move.
        val dry = renderVoice(saw)
        val trip = oracleInside(dry, DoubleArray(blocks) { 0.0 }, 2)

        for (factor in listOf(1.0, 0.5, 0.0, -2.0, Double.NaN)) {
            withClue("voice oversampleBy(4) { coarse($factor) }: first mismatching frame") {
                val inside = renderVoice(saw.oversampleBy(4.ign) { it.coarse(IgnitorDsl.Param("f", factor)) })

                firstMismatch(inside, trip, tolerance = 1e-12) shouldBe null
            }
        }
    }

    "the voice inside a region: a non-leaf factor in (0, 1] holds factor times the ratio, 0.5 in 4x two region samples" {
        // A leaf 0.5 is gated (the row above); `plus(0)` keeps the value and builds the stage.
        val dry = renderVoice(saw)

        for (factor in listOf(0.5, 0.3, 0.9)) {
            val inside = renderVoice(saw.oversampleBy(4.ign) { it.coarse(factor.ign.plus(0.ign)) })

            withClue("voice oversampleBy(4) { coarse($factor + 0) }: first mismatching frame") {
                firstMismatch(inside, oracleInside(dry, DoubleArray(blocks) { factor }, 2), tolerance = 1e-12) shouldBe null
            }
        }
    }

    "the voice inside a region: a moving factor in (1/4, 1) is read per block at the region's rate, times the ratio" {
        // The note clock (seconds since the onset, per sample at the region's rate inside it) is no lifted source, so its
        // first sample of a block is known here exactly: block b of 512 region frames reads b * 512 / 192000 s. The
        // factor 0.3 + 10 s runs from 0.3 to 0.91 over the render. (An oscillator there would be a source lifted from
        // 1x, whose first region sample the test cannot rebuild bit for bit.)
        val dry = renderVoice(saw)
        val factors = DoubleArray(blocks) { b -> (b * 512).toDouble() / (4 * sampleRate).toDouble() * 10.0 + 0.3 }
        val moving = Ign.elapsed().mul(10.ign).plus(0.3.ign)
        val inside = renderVoice(saw.oversampleBy(4.ign) { it.coarse(moving) })

        withClue("voice oversampleBy(4) { coarse(0.3 + 10 * elapsed) }: first mismatching frame") {
            firstMismatch(inside, oracleInside(dry, factors, 2), tolerance = 1e-12) shouldBe null
        }
    }

    "the voice outside a region: a non-leaf +Infinity reaches the law, and the law reads it as the bypass" {
        // A leaf +Infinity is gated before the build; `plus(0)` keeps the value and builds the stage.
        val dry = renderVoice(saw)

        withClue("first mismatching frame") {
            firstMismatch(renderVoice(saw.coarse(Double.POSITIVE_INFINITY.ign.plus(0.ign))), dry, tolerance = 0.0) shouldBe null
        }
    }

    "the voice inside a region: +Infinity becomes the times law's 1e15, a hold of the first sample (kept as it was)" {
        // Outside a region +Infinity is a bypass; inside, the region rule's multiply clamps it to 1e15 first. Recorded,
        // not changed by the move (KLANG-00503): the chain reads a non-finite knob as unset, the identity, in and out.
        // A leaf +Infinity is gated (not built); `plus(0)` makes it a non-leaf with the same value, which is built.
        val dry = renderVoice(saw)
        val expected = oracleInside(dry, DoubleArray(blocks) { Double.POSITIVE_INFINITY }, 2)
        val inside = renderVoice(saw.oversampleBy(4.ign) { it.coarse(Double.POSITIVE_INFINITY.ign.plus(0.ign)) })

        withClue("first mismatching frame") {
            firstMismatch(inside, expected, tolerance = 1e-12) shouldBe null
        }
    }
})
