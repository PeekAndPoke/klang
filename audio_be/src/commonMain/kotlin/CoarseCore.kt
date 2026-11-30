/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be

import io.peekandpoke.klang.audio_be.ignitor.timesLaw
import io.peekandpoke.klang.audio_be.utils.finiteOrZero
import io.peekandpoke.klang.audio_be.utils.isFiniteInline

/**
 * THE coarse law, the sample-and-hold, ONE home for both hosts (KLANG-00503): the voice's `coarse` node
 * (`CoarseIgnitor`, one channel) and the chain's `coarse` stage (`KatalystCoarseEffect`, two channels) each hold a
 * core and hand it a block. Moved here from `CoarseIgnitor`'s loop operation for operation, so the voice renders the
 * same bits as before (`CoarseLawSpec`, an oracle written in the test, green on the old node and on this core).
 *
 * **The law.** A hold clock starts at 1 ("take a sample NOW", ledger W1: the first hold is as long as every later
 * one). Per sample: when the clock has reached 1 the input is taken (a non-finite one as 0, audit L4-07: a store never
 * plays a bad sample again) and 1 is subtracted; the held sample is written; the clock advances by `1 / max(factor, 1)`.
 * So a fractional factor holds alternately `ceil` and `floor` samples (7.5 holds 8, 7, 8, ...), and a factor in (0, 1]
 * takes every sample with the clock running (ledger W3: contiguity through a modulated crossing of 1).
 *
 * **The bypass.** A factor that is not a positive finite number ([prepare] answers false) is the identity for that
 * block: the host copies its input, and the clock and the held samples stay as they stand, so on the voice the hold
 * HEALS when the factor returns (a NaN would poison the clock, a negative increment walk it down, an infinity hold for
 * ever). The chain's stage (`KatalystCoarseEffect`) resets the core there instead ([reset]): the chain starts fresh
 * (the maintainer, 2026-11-30).
 *
 * **Inside an oversampling region** the hold counts the region's samples, so the factor is taken times the region's
 * rate ratio, `2^regionStages`, and holds the same time: `coarse(4)` holds four BASE-rate periods, its edges made at
 * the region's rate (the maintainer's decision 2 of KLANG-00503). [holdFactor] is that rule's one home. Its multiply is
 * the Ignitor's `times` law ([timesLaw]: NaN is 0, a magnitude past `SAFE_MAX` is `SAFE_MAX`), the operation the
 * voice's build made before the move, so the voice keeps its bits: a NON-LEAF `+Infinity` on a voice inside a region
 * holds its first sample for 1e15 samples, where outside a region it is the bypass (a leaf is gated off before it
 * gets here). The chain reads a non-finite knob as unset before it fills the holder, so it never meets that edge.
 *
 * **One clock for every channel.** A block's channels each run from the clock as it stood at the block's start
 * ([hold]) and the clock is committed once after the last ([advance]), so left and right are taken at the same
 * instants; each channel keeps a held sample of its own.
 *
 * **The knob arrives in a holder** ([prepare]'s `knobs`, a `DoubleArray` the host owns, [FACTOR]), and the clock's
 * numbers live in an array: on V8 a double handed to a call that is not inlined is a heap number
 * (`audio/ref/performance.md`), an array element never is. [prepare], [hold] and [advance] allocate nothing and throw
 * nothing.
 */
internal class CoarseCore(
    /** How many channels hold through this core: 1 on a voice, 2 on a chain stage. */
    channels: Int,
    /** The region's 2x steps above the base rate the host runs at: 0 outside a region. Fixed with the host. */
    private val regionStages: Int,
) {

    /** [CLOCK] where the clock stands at the block's start, [CLOCK_AFTER] where the block leaves it, [INCREMENT]. */
    private val clock = DoubleArray(3).also {
        it[CLOCK] = 1.0
        it[CLOCK_AFTER] = 1.0
    }

    /** The held sample of each channel. */
    private val held = DoubleArray(channels)

    /**
     * Reads this block's factor from `knobs[FACTOR]` and prepares the clock's increment. True when the hold runs; false
     * for a factor that is not a positive finite number after [holdFactor] (the bypass: the host copies its input and
     * calls neither [hold] nor [advance]).
     */
    fun prepare(knobs: DoubleArray): Boolean {
        val factor = holdFactor(factor = knobs[FACTOR], regionStages = regionStages)

        // NaN-guard: the `factor > 0` form is what catches a NaN; an infinity would hold for ever.
        if (!(factor > 0.0 && factor.isFiniteInline())) {
            return false
        }

        // coerceAtLeast(1.0): factors in (0, 1] take every sample; without the floor the clock would grow without bound.
        clock[INCREMENT] = 1.0 / factor.coerceAtLeast(1.0)

        return true
    }

    /**
     * One channel's block: `output[from until to]` holds `input[from until to]` by the law, from the clock as it stood
     * at the block's start. [input] and [output] may be the same buffer. Call after a [prepare] that answered true.
     */
    fun hold(channel: Int, input: AudioBuffer, output: AudioBuffer, from: Int, to: Int) {
        // Loop-carried, seeded from arrays: `* 1.0` keeps V8 from boxing the seeds (audio/ref/performance.md).
        val increment = clock[INCREMENT] * 1.0
        var c = clock[CLOCK] * 1.0
        var h = held[channel] * 1.0

        for (i in from until to) {
            if (c >= 1.0) {
                // A non-finite input is held as 0, never as itself (audit L4-07). Per take, not per output sample.
                h = input[i].finiteOrZero()
                c -= 1.0
            }

            output[i] = h
            c += increment
        }

        held[channel] = h
        clock[CLOCK_AFTER] = c
    }

    /** Commits the clock after every channel of the block ran ([hold]): the next block starts where this one ended. */
    fun advance() {
        clock[CLOCK] = clock[CLOCK_AFTER]
    }

    /** A fresh life: the clock at 1 ("take NOW"), the held samples 0. */
    fun reset() {
        clock[CLOCK] = 1.0
        clock[CLOCK_AFTER] = 1.0
        held.fill(0.0)
    }

    companion object {
        /** The factor's index in the knobs holder [prepare] reads. */
        const val FACTOR: Int = 0

        /** The size of the knobs holder. */
        const val KNOBS: Int = 1

        private const val CLOCK = 0
        private const val CLOCK_AFTER = 1
        private const val INCREMENT = 2

        /**
         * The hold factor in the samples of a host [regionStages] 2x steps above the base rate: [factor] outside a
         * region, `timesLaw(factor, 2^regionStages)` inside one, so a hold lasts [factor] BASE-rate periods (the class
         * KDoc). The one home of the region rule, the voice's and the chain's.
         */
        @Suppress("NOTHING_TO_INLINE")
        inline fun holdFactor(factor: Double, regionStages: Int): Double =
            if (regionStages > 0) {
                timesLaw(a = factor, b = (1 shl regionStages).toDouble())
            } else {
                factor
            }
    }
}
