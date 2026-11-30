/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.katalyst

import io.peekandpoke.klang.audio_be.Oversampler
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.ignitor.NoiseCore

/**
 * A SOURCE stage (KLANG-00497): `KatalystStageDsl.WhiteNoise`, `PinkNoise`, `BrownNoise`, `Dust` and `Crackle`, the
 * voice's audio noises on a chain. It REPLACES the bus with its noise; the stages after it shape it, and `k.plus(...)`
 * or `k.superimpose(...)` sums such a chain with the bus as it is.
 *
 * **The law is the voice's**, [NoiseCore], one home: [left] and [right] are two cores of the stage's kind, each drawing
 * from a stream of its own (seeded by the chain builder from the host, the source's position and the side,
 * `katalystSourceSeed`), so the two sides differ and every render of a chain on its host is the same. The knobs arrive
 * in a holder ([configureFrom], from `KatalystNoiseWriter`), read once per block as on a voice, no glide.
 *
 * **Steady** (the maintainer's redesign of 2026-11-29): the stage renders its noise every block its chain processes,
 * with no gate of its own. A noise that should go with the notes is the author's to write, with `Kat.level()` (the
 * loudness of what enters the path, `KatalystKnobDsl.Level`): `k.superimpose(b => Kat.whitenoise().mul(Kat.level()))`. A
 * steady source keeps its cylinder alive while the playback runs: through the cylinder's silence scan while its noise
 * is over the floor, and through `Cylinder.SOURCE_SILENCE_GRACE_SECONDS` of silence for a sparse one
 * (`KatalystChain.holdsSource`). A swap's leaving chain holding one is cut where the swap's fade ends
 * ([soundsOnSilence], as an offset is: the fade ramps the chain's input, which a source ignores, so its noise then
 * leaves under the cut's raised cosine). It holds no tail ([hasTail] false) and is no endless tail
 * (`KatalystChain.sustainsItself` leaves it out): a noise times a level that has fallen lets the cylinder go.
 *
 * **At a stop it fades out** (the maintainer, 2026-11-29: "noise fades out at stop"): from the block the host's
 * [KatalystContext.stopped] says so, the output falls linearly to an exact 0 over [SOURCE_STOP_FADE_SECONDS] at the
 * stage's own rate (a region's inside one), then the stage writes exact zeros and draws nothing, so the cylinder and the
 * engine end by the rules they always had. A resume (a stopped playback scheduled again) fades it in the same way from
 * where it stands. A source whose first block after its build or a [reset] is a stopped one (a chain that lands in a
 * stopped engine) starts silent. While the playback runs and the fade is at 1 the noise is the noise, bit for bit, no multiply.
 *
 * **Inside an oversampling region** ([steps] above 0) it renders at the BASE rate and is converted up by an
 * [Oversampler] of its own over all the region's steps from the base rate, as a voice's source inside a region is
 * (`LiftedSourceIgnitor`, maintainer 2026-10-31: sources stay at 1x). So every law keeps its sound in seconds and Hz
 * (dust's density per second, brown's leak, white's tilt, pink's poles, crackle's map) and its level after the region
 * is its level outside it: the round trip is flat to 20 kHz.
 *
 * **Allocation:** the cores, the holders, the base-rate buffers and the converters, here at build; [process] allocates
 * nothing and throws nothing.
 */
class KatalystNoiseEffect internal constructor(
    /** The rate of the chain the stage runs in: the cylinder's, or inside an oversampling region the region's. */
    sampleRate: Int,
    /** The frames of one block of the chain the stage runs in. */
    blockFrames: Int,
    /** The 2x steps above the base rate the chain runs at: 0 on a cylinder or the output, the region's inside one. */
    private val steps: Int,
    /** The left side's core. */
    private val left: NoiseCore,
    /** The right side's core, the same kind on a stream of its own. */
    private val right: NoiseCore,
) : KatalystEffect {

    /** The stop's fade, 0 to 1 ([SOURCE_STOP_FADE_SECONDS]): an array element, which never boxes on V8. */
    private val fade = doubleArrayOf(1.0)

    /**
     * True until the first block after the build or a [reset]: a source whose first block is a STOPPED one (a chain that
     * lands in a stopped engine, a parked swap) starts silent, at 0, not at 1; in a running block it starts at 1.
     */
    private var fresh: Boolean = true

    /** The fade's move per sample at the stage's rate: 1 in [SOURCE_STOP_FADE_SECONDS]. */
    private val fadeStep: Double = 1.0 / (SOURCE_STOP_FADE_SECONDS * sampleRate)

    /** What the cores read: the knobs [configureFrom] hands over, and the base rate. */
    private val knobs = DoubleArray(NoiseCore.KNOBS).also { it[NoiseCore.SAMPLE_RATE] = (sampleRate shr steps).toDouble() }

    /** The frames of one block at the base rate, what the cores render inside a region. */
    private val baseFrames: Int = blockFrames shr steps

    // Inside a region: the base-rate blocks and their conversion up, one per side. Empty and unused at the base rate.
    private val baseLeft = DoubleArray(if (steps > 0) baseFrames else 0)
    private val baseRight = DoubleArray(if (steps > 0) baseFrames else 0)
    private val upLeft = Oversampler(stages = steps)
    private val upRight = Oversampler(stages = steps)

    /**
     * Takes the knobs from [holder] (`KatalystNoiseWriter`, already substituted: a non-finite slot is its default):
     * [NoiseCore.KNOB_A] to [NoiseCore.KNOB_C]. A holder, not doubles (a double crossing a call boxes on V8,
     * `audio/ref/performance.md`).
     */
    internal fun configureFrom(holder: DoubleArray) {
        knobs[NoiseCore.KNOB_A] = holder[NoiseCore.KNOB_A]
        knobs[NoiseCore.KNOB_B] = holder[NoiseCore.KNOB_B]
        knobs[NoiseCore.KNOB_C] = holder[NoiseCore.KNOB_C]
    }

    override fun process(ctx: KatalystContext) {
        val mix = ctx.mixBuffer
        val n = ctx.blockFrames
        val stopped = ctx.stopped

        if (fresh) {
            fresh = false

            if (stopped) {
                fade[0] = 0.0
            }
        }

        val level = fade[0]

        // Stopped and faded out: exact silence, no draw (the class KDoc).
        if (stopped && level == 0.0) {
            mix.left.fill(0.0, fromIndex = 0, toIndex = n)
            mix.right.fill(0.0, fromIndex = 0, toIndex = n)

            return
        }

        render(mix = mix, n = n)

        // Running at full level: the noise as it is. Otherwise the fade moves towards its target, per sample.
        if (!stopped && level == 1.0) {
            return
        }

        applyFade(mix = mix, frames = n, stopped = stopped)
    }

    /** One block of the cores into [mix], lifted inside a region (the class KDoc). */
    private fun render(mix: StereoBuffer, n: Int) {
        if (steps == 0) {
            left.render(buffer = mix.left, from = 0, to = n, knobs = knobs)
            right.render(buffer = mix.right, from = 0, to = n, knobs = knobs)
        } else {
            left.render(buffer = baseLeft, from = 0, to = baseFrames, knobs = knobs)
            right.render(buffer = baseRight, from = 0, to = baseFrames, knobs = knobs)
            upLeft.upsample(source = baseLeft, offset = 0, length = baseFrames, work = mix.left)
            upRight.upsample(source = baseRight, offset = 0, length = baseFrames, work = mix.right)
        }
    }

    /** The stop's fade over the block: down to an exact 0 while [stopped], up to an exact 1 when not. */
    private fun applyFade(mix: StereoBuffer, frames: Int, stopped: Boolean) {
        val l = mix.left
        val r = mix.right
        val step = if (stopped) -fadeStep else fadeStep
        // Loop-carried, seeded from an array: `* 1.0` keeps V8 from boxing the seed (audio/ref/performance.md).
        var g = fade[0] * 1.0

        for (i in 0 until frames) {
            g += step

            if (g < 0.0) {
                g = 0.0
            } else if (g > 1.0) {
                g = 1.0
            }

            l[i] *= g
            r[i] *= g
        }

        fade[0] = g
    }

    /** Never: a source holds nothing that rings after it (the class KDoc); its sound is the mix's, every block. */
    override fun hasTail(): Boolean = false

    /**
     * Always: the stage turns a silent bus into sound, as an authored offset does (`KatalystArithmeticEffect`): the
     * answer `KatalystChain.soundsOnSilence` gives a swap (the class KDoc). Not `sustainsItself`: a source fades at a stop.
     */
    fun soundsOnSilence(): Boolean = true

    /** The cores' filters and maps cleared, the converters too, the fade back at 1; the streams run on. */
    override fun reset() {
        left.reset()
        right.reset()
        upLeft.reset()
        upRight.reset()
        fade[0] = 1.0
        fresh = true
    }

    /** Rents nothing, so retiring is the clean slate. */
    override fun retire() {
        reset()
    }

    internal companion object {
        /** How long a source fades out at a stop (and in again at a resume), in seconds (KLANG-00497, about 50 ms). */
        const val SOURCE_STOP_FADE_SECONDS: Double = 0.05
    }
}
