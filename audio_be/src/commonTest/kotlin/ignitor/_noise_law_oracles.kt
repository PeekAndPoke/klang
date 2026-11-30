/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.ignitor

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.random.Random

// ═══════════════════════════════════════════════════════════════════════════════
// The five noise laws, written out here as the ORACLE of both hosts' law specs (KLANG-00497)
// ═══════════════════════════════════════════════════════════════════════════════
//
// The laws as the voice's noise ignitors ran them before KLANG-00497 moved them into `NoiseCore` (one home for the
// voice and the chain's source stage), copied operation for operation, so a bit-exact compare is possible: every
// literal is the production constant's value written out (0.15, 48000, Kellet's coefficients, 200 Hz, 0.05, 0.995,
// 2.0), never the production symbol, so a changed constant turns these specs red. Each oracle owns its draws, the
// same `Random` a host is handed, and keeps its state across blocks; one call is one block with the knobs that block
// read. `NoiseLawSpec` holds the voice to them, `KatalystNoiseEffectSpec` the chain's source stage.

/** White noise with the one-pole tilt (`color`), the pole given at 48 kHz and scaled to the rate. */
internal class WhiteNoiseOracle(private val rng: Random) {
    private var lp = 0.0

    fun block(frames: Int, color: Double, sampleRate: Double): DoubleArray {
        val out = DoubleArray(frames)
        val c = color.coerceIn(-1.0, 1.0)

        if (c == 0.0) {
            for (i in 0 until frames) {
                out[i] = rng.nextDouble() * 2.0 - 1.0
            }

            return out
        }

        val darken = if (c < 0.0) -c else 0.0
        val brighten = if (c > 0.0) c else 0.0
        val g = 1.0 - (1.0 - 0.15).pow(48000.0 / sampleRate)

        for (i in 0 until frames) {
            val white = rng.nextDouble() * 2.0 - 1.0

            lp += g * (white - lp)

            val hp = white - lp

            out[i] = white + darken * (lp - white) + brighten * (hp - white)
        }

        return out
    }
}

/** Pink noise, Paul Kellet's seven-pole cascade, per sample (its band follows the rate, by decision). */
internal class PinkNoiseOracle(private val rng: Random) {
    private val b = DoubleArray(7)

    fun block(frames: Int): DoubleArray {
        val out = DoubleArray(frames)

        for (i in 0 until frames) {
            val white = rng.nextDouble() * 2.0 - 1.0

            b[0] = 0.99886 * b[0] + white * 0.0555179
            b[1] = 0.99332 * b[1] + white * 0.0750759
            b[2] = 0.96900 * b[2] + white * 0.1538520
            b[3] = 0.86650 * b[3] + white * 0.3104856
            b[4] = 0.55000 * b[4] + white * 0.5329522
            b[5] = -0.7616 * b[5] - white * 0.0168980

            val pink = b[0] + b[1] + b[2] + b[3] + b[4] + b[5] + b[6] + white * 0.5362

            b[6] = white * 0.115926
            out[i] = pink * 0.11
        }

        return out
    }
}

/** Brown noise, the leaky walk, the leak given at 48 kHz and scaled to the rate. */
internal class BrownNoiseOracle(private val rng: Random) {
    private var out = 0.0

    fun block(frames: Int, leak: Double, sampleRate: Double): DoubleArray {
        val result = DoubleArray(frames)
        val k = leak.coerceAtLeast(0.0)
        val denom = (1.0 + k).pow(48000.0 / sampleRate)
        val kRate = denom - 1.0

        for (i in 0 until frames) {
            val white = rng.nextDouble() * 2.0 - 1.0

            out = (out + kRate * white) / denom
            result[i] = out
        }

        return result
    }
}

/** Dust, sparse impulses: `density` times 200 per second, `tail` the amplitude exponent, `bipolar` above 0.5. */
internal class DustOracle(private val rng: Random) {

    fun block(frames: Int, density: Double, tail: Double, bipolar: Double, sampleRate: Double): DoubleArray {
        val out = DoubleArray(frames)
        val d = density.coerceIn(0.0, 1.0)
        val p = (d * 200.0 / sampleRate).coerceIn(0.0, 1.0)
        val k = tail.coerceAtLeast(0.0)
        val bip = bipolar > 0.5

        for (i in 0 until frames) {
            out[i] = if (rng.nextDouble() < p) {
                if (bip) {
                    val a = rng.nextDouble() * 2.0 - 1.0

                    if (k == 1.0) a else sign(a) * abs(a).pow(k)
                } else {
                    val a = rng.nextDouble()

                    if (k == 1.0) a else a.pow(k)
                }
            } else {
                0.0
            }
        }

        return out
    }
}

/** Crackle, SuperCollider's map `|chaos y1 - y2 - 0.05|`, DC-blocked at the pole 0.995; seeded by two draws. */
internal class CrackleOracle(rng: Random) {
    private var y1 = 0.3 + rng.nextDouble() * 0.3
    private var y2 = 0.3 + rng.nextDouble() * 0.3
    private var dcX = 0.0
    private var dcY = 0.0

    fun block(frames: Int, chaos: Double): DoubleArray {
        val out = DoubleArray(frames)
        val a = chaos.coerceIn(0.0, 2.0)

        for (i in 0 until frames) {
            var y0 = abs(a * y1 - y2 - 0.05)

            if (y0 != y0) { // NaN-guard, as the law's
                y0 = 0.5
            }

            y2 = y1
            y1 = y0
            dcY = y0 - dcX + 0.995 * dcY
            dcX = y0
            out[i] = dcY
        }

        return out
    }
}
