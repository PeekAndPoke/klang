/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.ignitor

import io.peekandpoke.klang.audio_be.AudioBuffer
import io.peekandpoke.klang.audio_bridge.constants.CRACKLE_C
import io.peekandpoke.klang.audio_bridge.constants.CRACKLE_CHAOS_MAX
import io.peekandpoke.klang.audio_bridge.constants.CRACKLE_DC_POLE
import io.peekandpoke.klang.audio_bridge.constants.NOISE_COEFF_REFERENCE_RATE
import io.peekandpoke.klang.audio_bridge.constants.NOISE_TILT_LP_COEF
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.random.Random

/**
 * The five audio noises' laws, ONE home for both hosts (KLANG-00497): the voice's noise ignitors (`Ignitors.whiteNoise`,
 * `pinkNoise`, `brownNoise`, `dust`, `crackle`) and the chain's source stage (`KatalystNoiseEffect`) each hold a core
 * and hand it a block. A core is the noise's state and its per-sample loop; it draws from the [Random] it is given (the
 * voice's own stream, or one stream per side of a chain's source).
 *
 * **The knobs arrive in a holder** ([render]'s `knobs`, a `DoubleArray` the host owns: [KNOB_A] to [KNOB_C] and
 * [SAMPLE_RATE]), read once per block as the voice always read them. A holder, not double arguments: on V8 a double
 * handed to a call that is not inlined is a heap number (`audio/ref/performance.md`), and this call is a virtual one;
 * an array element is never boxed. Each kind reads only the knobs it has; their coercions are part of the law and
 * live here (a `color` outside -1..1 is its bound, a negative `leak` or `tail` is 0, `density` is held to 0..1, `chaos`
 * to 0..[CRACKLE_CHAOS_MAX]); a non-finite knob is the host's to substitute before it fills the holder, as the
 * voice's slot does and the chain's writer does.
 *
 * Moved here from the five private ignitor classes operation for operation, so the voice renders the same bits as
 * before (`NoiseLawSpec`, an oracle written out in the test, green on the old classes and on these).
 *
 * The rate: white's tilt and brown's leak are given at 48 kHz and keep their corner at every rate; pink's and
 * crackle's per-sample coefficients follow the rate, by decision (KLANG-00430, audit finding L3-10). A core inside an
 * oversampling region is run at the base rate by its host (a source stays at 1x, maintainer 2026-10-31), so a region
 * moves none of them.
 */
internal sealed class NoiseCore {

    /**
     * Writes `buffer[from until to]` with this noise, one block: the knobs from [knobs] (see the class KDoc), read once.
     * Allocates nothing and throws nothing.
     */
    abstract fun render(buffer: AudioBuffer, from: Int, to: Int, knobs: DoubleArray)

    /**
     * Clears the noise's own state (its filters, its map) for a host that starts a fresh life on the same stream: the
     * chain's source stage on a reset. Draws nothing, except [Crackle], whose map is seeded off its fixed point by two
     * draws, as at its construction. The voice never resets a core (a core lives one note).
     */
    abstract fun reset()

    /**
     * White noise, `nextDouble() * 2 - 1` per sample, with an optional first-order tilt ([KNOB_A], `color`, -1..1): 0
     * is flat (the filter bypassed, the plain draw loop), below 0 crossfades toward a one-pole lowpass, above 0 toward
     * its complementary highpass. The one-pole's coefficient [NOISE_TILT_LP_COEF] is given at 48 kHz and scaled to the
     * rate, `1 - (1 - g)^(48000 / fs)`, the same corner at every rate.
     */
    class White(private val rng: Random) : NoiseCore() {
        private var lp = 0.0 // the tilt's one-pole lowpass, across blocks

        /** The tilt's three per-block numbers, [renderTilted]'s: an array, so no double crosses its call (V8). */
        private val tilt = DoubleArray(3)

        override fun render(buffer: AudioBuffer, from: Int, to: Int, knobs: DoubleArray) {
            val c = knobs[KNOB_A].coerceIn(-1.0, 1.0)

            if (c == 0.0) {
                for (i in from until to) {
                    buffer[i] = (rng.nextDouble() * 2.0 - 1.0)
                }

                return
            }

            tilt[0] = if (c < 0.0) -c else 0.0 // crossfade white -> lp
            tilt[1] = if (c > 0.0) c else 0.0 // crossfade white -> hp
            // The 48 kHz coefficient at this rate: the pole `1 - g` to the power `48000 / fs`, the same corner.
            tilt[2] = 1.0 - (1.0 - NOISE_TILT_LP_COEF).pow(NOISE_COEFF_REFERENCE_RATE / knobs[SAMPLE_RATE])
            renderTilted(buffer = buffer, from = from, to = to)
        }

        /**
         * The tilted loop, a method of its own: inside [render] V8 left the stream's `nextDouble` out of the loop and
         * boxed its result, a heap number per sample (the JS cost probe's allocation mode read 4 KB per block on a
         * tilted source, KLANG-00497). The one-pole's state is a local for the block, written back once; seeded from a
         * field it is loop-carried, so `* 1.0` (audio/ref/performance.md: a field seed of a loop-carried double).
         */
        private fun renderTilted(buffer: AudioBuffer, from: Int, to: Int) {
            val darken = tilt[0]
            val brighten = tilt[1]
            val g = tilt[2]
            var state = lp * 1.0

            for (i in from until to) {
                val white = rng.nextDouble() * 2.0 - 1.0

                state += g * (white - state)

                val hp = white - state

                buffer[i] = white + darken * (state - white) + brighten * (hp - white)
            }

            lp = state
        }

        override fun reset() {
            lp = 0.0
        }
    }

    /**
     * Pink noise, a 1/f spectrum by Paul Kellet's seven-pole cascade. No knob. Kellet's coefficients are per sample,
     * fitted at 44.1 kHz, so the 1/f band follows the device's rate (kept and documented, the maintainer 2026-11-11; a
     * fixed band would need the poles refitted per rate, KLANG-00430).
     */
    class Pink(private val rng: Random) : NoiseCore() {
        private var b0: Double = 0.0
        private var b1: Double = 0.0
        private var b2: Double = 0.0
        private var b3: Double = 0.0
        private var b4: Double = 0.0
        private var b5: Double = 0.0
        private var b6: Double = 0.0

        override fun render(buffer: AudioBuffer, from: Int, to: Int, knobs: DoubleArray) {
            for (i in from until to) {
                val white = rng.nextDouble() * 2.0 - 1.0

                b0 = 0.99886 * b0 + white * 0.0555179
                b1 = 0.99332 * b1 + white * 0.0750759
                b2 = 0.96900 * b2 + white * 0.1538520
                b3 = 0.86650 * b3 + white * 0.3104856
                b4 = 0.55000 * b4 + white * 0.5329522
                b5 = -0.7616 * b5 - white * 0.0168980

                val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362

                b6 = white * 0.115926
                buffer[i] = (pink * 0.11)
            }
        }

        override fun reset() {
            b0 = 0.0
            b1 = 0.0
            b2 = 0.0
            b3 = 0.0
            b4 = 0.0
            b5 = 0.0
            b6 = 0.0
        }
    }

    /**
     * Brown (random-walk) noise. [KNOB_A] is the white leak `k` in `out = (out + k * white) / (1 + k)` per sample at
     * 48 kHz, scaled to the rate so the corner is the one it has at 48 kHz: the pole `1 / (1 + k)` to the power
     * `48000 / fs`, the leak `(1 + k)^(48000 / fs) - 1` (KLANG-00430, audit finding L3-10). At 48 kHz the walk is the
     * original `/ 1.02` one up to the rounding of the leak.
     */
    class Brown(private val rng: Random) : NoiseCore() {
        private var out: Double = 0.0

        override fun render(buffer: AudioBuffer, from: Int, to: Int, knobs: DoubleArray) {
            val k = knobs[KNOB_A].coerceAtLeast(0.0)
            // The 48 kHz leak at this rate: the pole `1 / (1 + k)` to the power `48000 / fs`, the same corner.
            val denom = (1.0 + k).pow(NOISE_COEFF_REFERENCE_RATE / knobs[SAMPLE_RATE])
            val kRate = denom - 1.0

            for (i in from until to) {
                val white = rng.nextDouble() * 2.0 - 1.0

                out = (out + kRate * white) / denom
                buffer[i] = out
            }
        }

        override fun reset() {
            out = 0.0
        }
    }

    /**
     * Dust, sparse random impulses: [KNOB_A] the density, 0..1 of [DUST_MAX_RATE_HZ] impulses per second (a chance per
     * sample of `rate / fs`, so the rate holds in seconds at every sample rate); [KNOB_B] the tail, the amplitude
     * exponent (`amp^tail`, 1 uniform, above 1 mostly tiny and rarely loud); [KNOB_C] bipolar, a random sign above
     * 0.5. At tail 1 and unipolar the loop is the original dust's. No state of its own.
     */
    class Dust(private val rng: Random) : NoiseCore() {

        /** The chance per sample and the tail, [renderPlain]'s and [renderShaped]'s: an array, no double crosses (V8). */
        private val block = DoubleArray(2)

        override fun render(buffer: AudioBuffer, from: Int, to: Int, knobs: DoubleArray) {
            val d = knobs[KNOB_A].coerceIn(0.0, 1.0)
            val rateHz = d * DUST_MAX_RATE_HZ
            val k = knobs[KNOB_B].coerceAtLeast(0.0)
            val bip = knobs[KNOB_C] > 0.5

            block[0] = (rateHz / knobs[SAMPLE_RATE]).coerceIn(0.0, 1.0)
            block[1] = k

            if (!bip && k == 1.0) {
                renderPlain(buffer = buffer, from = from, to = to)
            } else {
                renderShaped(buffer = buffer, from = from, to = to, bipolar = bip)
            }
        }

        /**
         * The original dust's loop (tail 1, unipolar), the same draws and values. Its own method, and the value set by a
         * statement, not an `if` expression: inside one larger method V8 boxed a draw per sample (the JS cost probe's
         * allocation mode read 2 KB per block on the voice's dust, KLANG-00497; `/code-style` 19).
         */
        private fun renderPlain(buffer: AudioBuffer, from: Int, to: Int) {
            val p = block[0]

            for (i in from until to) {
                var v = 0.0

                if (rng.nextDouble() < p) {
                    v = rng.nextDouble()
                }

                buffer[i] = v
            }
        }

        /** The shaped loop: a tail other than 1 (`amp^tail`), or a random sign; written as [renderPlain] is. */
        private fun renderShaped(buffer: AudioBuffer, from: Int, to: Int, bipolar: Boolean) {
            val p = block[0]
            val k = block[1]

            for (i in from until to) {
                var v = 0.0

                if (rng.nextDouble() < p) {
                    if (bipolar) {
                        val a = rng.nextDouble() * 2.0 - 1.0 // [-1,1)

                        v = a

                        if (k != 1.0) {
                            v = sign(a) * abs(a).pow(k) // shape the magnitude, keep the sign
                        }
                    } else {
                        val a = rng.nextDouble() // [0,1)

                        v = a

                        if (k != 1.0) {
                            v = a.pow(k)
                        }
                    }
                }

                buffer[i] = v
            }
        }

        /** Nothing to clear: dust has no memory. */
        override fun reset() {}
    }

    /**
     * Crackle, a chaotic recurrence (SuperCollider's Crackle map), DC-blocked to bipolar pops:
     * `y[n] = |chaos * y[n-1] - y[n-2] - CRACKLE_C|`, [KNOB_A] the chaos (about 1.0 sparse, 2.0 dense). No draw per
     * sample: [rng] only seeds the map away from its fixed point (0, 0), two draws at construction and at [reset]. The map
     * and its DC pole are per sample, so the pops' rate and colour follow the device's rate (kept and documented,
     * KLANG-00430).
     */
    class Crackle(private val rng: Random) : NoiseCore() {
        // the map's state, seeded away from the (0, 0) fixed point so it starts oscillating
        private var y1 = 0.3 + rng.nextDouble() * 0.3
        private var y2 = 0.3 + rng.nextDouble() * 0.3

        // the one-pole DC blocker: the map's output is unipolar (abs), this recentres it to bipolar pops
        private var dcX = 0.0
        private var dcY = 0.0

        override fun render(buffer: AudioBuffer, from: Int, to: Int, knobs: DoubleArray) {
            val a = knobs[KNOB_A].coerceIn(0.0, CRACKLE_CHAOS_MAX)

            for (i in from until to) {
                var y0 = abs(a * y1 - y2 - CRACKLE_C)

                if (y0 != y0) { // NaN-guard: re-seed if the map ever diverges
                    y0 = 0.5
                }

                y2 = y1
                y1 = y0
                dcY = y0 - dcX + CRACKLE_DC_POLE * dcY
                dcX = y0
                buffer[i] = dcY
            }
        }

        override fun reset() {
            y1 = 0.3 + rng.nextDouble() * 0.3
            y2 = 0.3 + rng.nextDouble() * 0.3
            dcX = 0.0
            dcY = 0.0
        }
    }

    companion object {
        /** The first knob of a noise: white's `color`, brown's `leak`, dust's `density`, crackle's `chaos`. */
        const val KNOB_A: Int = 0

        /** The second knob: dust's `tail`. */
        const val KNOB_B: Int = 1

        /** The third knob: dust's `bipolar`. */
        const val KNOB_C: Int = 2

        /** The rate the core renders at, in Hz (a voice's context's, a chain's base rate). */
        const val SAMPLE_RATE: Int = 3

        /** The size of a knob holder. */
        const val KNOBS: Int = 4

        /** Dust's impulse rate at density 1, per second. */
        const val DUST_MAX_RATE_HZ: Double = 200.0
    }
}
