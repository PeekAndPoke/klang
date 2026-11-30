/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.katalyst

import io.peekandpoke.klang.audio_be.CrushCore
import io.peekandpoke.klang.audio_bridge.constants.SLOT_UNSET

/**
 * The bus bit crusher, an insert: the voice's `crush` at the bus position (`KatalystStageDsl.Crush`, KLANG-00503). The
 * law is [CrushCore], one home with the voice's node: the asymmetric `floor` quantizer at `2^bits` levels, clamped to
 * `[-1, 1]`, a NaN sample out as 0, left and right each through it on its own (the core holds no state, so a side needs
 * no instance of its own).
 *
 * **The knob** (`bits`) arrives once per block through [configureFrom] (`KatalystOneKnobWriter`, a non-finite value
 * already unset) and is used for the whole block, as on a voice: no glide, a moved depth steps the grid at the block's
 * edge. Below 1 bit and unset the law's [CrushCore.halfLevels] is [CrushCore.BYPASS] and the bus passes bit for bit:
 * a value of the knob, not an off state, so the stage never switches and never fades (`audio/ref/off-values.md`); a
 * move across it is a step of the grid with its DC, at once (the maintainer, 2026-11-30: "Leave it raw"). From a
 * finite 1024 bits on the law writes silence (`2^bits` is infinite).
 *
 * **The rate** is the rate it runs at: inside an oversampling region the region's, so it quantizes every sample there
 * and the region's down converter filters what the staircase makes above the base rate's Nyquist (the maintainer's
 * decision 2 of KLANG-00503). Nothing to scale: a bit depth has no time in it.
 *
 * No latency, no tail (memoryless: the output of a silent block is silence), nothing rented; [process] allocates
 * nothing and throws nothing. A decaying input is not silence: the floor maps any small negative sample a whole grid
 * step down, so behind a reverb or a delay the stage holds the tail at one step (0.125 at 4 bits, 1.0 at 1 bit) until
 * the input is exactly 0 or positive, about 4 times longer than the tail alone, and then stops in one sample
 * (`audio/ref/katalyst.md`, "Crush and coarse on a chain"). The scans see that step as sound.
 */
internal class KatalystCrushEffect : KatalystEffect, KatalystOneKnobStage {

    /** The bit depth for the next block, an array element (V8). Unset until a writer configures it: the identity. */
    private val knobs = doubleArrayOf(SLOT_UNSET)

    override fun configureFrom(holder: DoubleArray) {
        knobs[0] = holder[0]
    }

    /** One block in place: both channels quantized, or passed when the depth is below 1 bit or unset. */
    override fun process(ctx: KatalystContext) {
        val halfLevels = CrushCore.halfLevels(knobs[0])

        if (halfLevels == CrushCore.BYPASS) {
            return
        }

        val n = ctx.blockFrames
        val mix = ctx.mixBuffer

        CrushCore.quantize(input = mix.left, output = mix.left, from = 0, to = n, halfLevels = halfLevels)
        CrushCore.quantize(input = mix.right, output = mix.right, from = 0, to = n, halfLevels = halfLevels)
    }

    /** Never: the quantizer is memoryless. */
    override fun hasTail(): Boolean = false

    /** Nothing to clear: the depth is the writer's, and the quantizer holds no state. */
    override fun reset() {}

    /** Rents nothing. */
    override fun retire() {}
}
