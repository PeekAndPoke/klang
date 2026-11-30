/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.katalyst

import io.peekandpoke.klang.audio_be.CoarseCore
import io.peekandpoke.klang.audio_bridge.constants.SLOT_UNSET

/**
 * The bus sample-rate reducer, an insert: the voice's `coarse` at the bus position (`KatalystStageDsl.Coarse`,
 * KLANG-00503). The law is [CoarseCore], one home with the voice's node: each taken sample held for `factor` sample
 * periods, the clock starting at "take NOW", a non-finite input sample held as 0. Left and right run through ONE core
 * of two channels: one clock, so both sides are taken at the same instants, each side with a held sample of its own.
 *
 * **The knob** (`factor`) arrives once per block through [configureFrom] (`KatalystOneKnobWriter`, a non-finite value
 * already unset) and is used for the whole block, as on a voice: no glide, a moved factor changes the clock's step at
 * the block's edge and the clock and the held samples carry on (ledger W3's contiguity). Outside a region a factor in
 * (0, 1] takes every sample with the clock running (inside one it holds `factor * ratio` region samples, below).
 *
 * **At or below 0 and unset** the bus passes bit for bit, and the chain STARTS FRESH there (the maintainer,
 * 2026-11-30, KLANG-00503): a bypass block resets the hold clock and the held samples, so the block the factor returns
 * in takes its own first input sample at once. The voice keeps its clock and its held sample through a bypass block
 * ([CoarseCore]'s law, unchanged), and on its return may hold the sample of before the pause until the clock reaches
 * a take; the chain departs from the voice only there (a recorded asymmetry; measured before the change: up to 92
 * stale samples at factor 100, a step 40 times the steady one at factor 3). Values of the knob, not an off state: the
 * stage never switches and never fades (`audio/ref/off-values.md`).
 *
 * **Inside an oversampling region** ([regionStages] above 0, the chain builder's `stages` of the chain the stage is
 * built in, at any depth) the core takes the factor times the region's rate ratio ([CoarseCore.holdFactor], the
 * voice's rule from the same place), so `coarse(4)` holds four BASE-rate periods with its edges at the region's rate
 * (the maintainer's decision 2).
 *
 * No latency. No tail: the sample it holds IS its output, so every scan sees it (a held value under the floor is
 * silence, and the next take reads the silent input). [reset] and [retire] start a fresh life (the clock at 1, the held
 * samples 0). [process] allocates nothing and throws nothing.
 */
internal class KatalystCoarseEffect(
    /** The region's 2x steps above the base rate the stage runs at: 0 on a cylinder or the output. */
    regionStages: Int = 0,
) : KatalystEffect, KatalystOneKnobStage {

    private val core = CoarseCore(channels = 2, regionStages = regionStages)

    /** The factor for the next block, [CoarseCore]'s holder (V8). Unset until a writer configures it: the identity. */
    private val knobs = DoubleArray(CoarseCore.KNOBS).also { it[CoarseCore.FACTOR] = SLOT_UNSET }

    override fun configureFrom(holder: DoubleArray) {
        knobs[CoarseCore.FACTOR] = holder[0]
    }

    /**
     * One block in place: both channels held on one clock, or passed when the factor is not a positive number, which
     * also starts the hold afresh for the block the factor returns in (the class KDoc: the chain starts fresh).
     */
    override fun process(ctx: KatalystContext) {
        if (!core.prepare(knobs)) {
            core.reset()

            return
        }

        val n = ctx.blockFrames
        val mix = ctx.mixBuffer

        core.hold(channel = 0, input = mix.left, output = mix.left, from = 0, to = n)
        core.hold(channel = 1, input = mix.right, output = mix.right, from = 0, to = n)
        core.advance()
    }

    /** Never: the held sample is the stage's output, seen by every scan (the class KDoc). */
    override fun hasTail(): Boolean = false

    /** A fresh life: the clock at 1 ("take NOW"), the held samples 0. */
    override fun reset() {
        core.reset()
    }

    /** Rents nothing, so retiring is the clean slate. */
    override fun retire() {
        reset()
    }
}
