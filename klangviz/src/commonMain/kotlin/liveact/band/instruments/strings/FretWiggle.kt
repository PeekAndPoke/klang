/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.peekandpoke.klang.viz.liveact.song.Wobble
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The fretting hand's vibrato (KLANG-00485): while a note with a vibrato or a tremolo is held, the hand rocks a little
 * along the string at its fret, as a player's hand does. Plain arithmetic, so it has a spec.
 *
 * How much ([size]): the note's vibrato depth plus a smaller share of its tremolo depth ([TREMOLO_SHARE]), up to
 * [MOST] at [FULL] and more. The songs' vibratos are small (a few hundredths to a few tenths of a semitone), so the
 * size grows with the square root of the depth: a small vibrato is still seen, a large one is not wild. A note with
 * neither does not rock.
 *
 * How fast ([rate]): the vibrato's rate where the note has one, else the tremolo's, else [USUAL]; held between
 * [SLOWEST] and [FASTEST], where a real hand rocks (some 4 to 7 Hz) and a picture reads it as a rocking hand.
 *
 * It comes in over [RAMP_IN] from the note's start (a player lets a note speak before the vibrato) and goes over
 * [RAMP_OUT] before the note ends, so the hand never jumps.
 */
object FretWiggle {
    /**
     * How far the hand rocks at the most, each way along the string, in metres (the maintainer, 2026-12-15, of 4 mm:
     * "It works fine, but let us half the intensity.").
     */
    const val MOST = 0.002

    /** The vibrato depth at which the hand rocks its [MOST], in semitones. */
    const val FULL = 0.5

    /** Of the tremolo's depth (0 to 1), the share that counts as semitones of vibrato. */
    const val TREMOLO_SHARE = 0.5

    /** The slowest the hand rocks, in Hz. */
    const val SLOWEST = 4.0

    /** The fastest the hand rocks, in Hz. */
    const val FASTEST = 7.0

    /** How fast the hand rocks where the note gives no rate, in Hz. */
    const val USUAL = 5.5

    /** How long the rocking takes to come in after the note's start, in seconds. */
    const val RAMP_IN = 0.15

    /** How long the rocking takes to go before the note ends, in seconds. */
    const val RAMP_OUT = 0.08

    /**
     * Of the hand's rocking, the share the fingertips go along: a fingertip rolls on its string while the hand rocks
     * over it, so it moves less than the wrist.
     */
    const val ROLL = 0.3

    /** How far the hand rocks each way for a note with [wobble], in metres: 0 for a note with neither. */
    fun size(wobble: Wobble): Double {
        val amount = wobble.vibrato + TREMOLO_SHARE * wobble.tremolo

        // NaN-guard: written so, an amount of no number is none
        if (!(amount > 0.0)) {
            return 0.0
        }

        return MOST * sqrt(min(1.0, amount / FULL))
    }

    /** How fast the hand rocks for a note with [wobble], in Hz: between [SLOWEST] and [FASTEST]. */
    fun rate(wobble: Wobble): Double {
        // NaN-guard: written so, a depth or a rate of no number is passed over (the usual rate at the end)
        val given = when {
            wobble.vibrato > 0.0 && wobble.vibratoRate > 0.0 -> wobble.vibratoRate
            wobble.tremolo > 0.0 && wobble.tremoloRate > 0.0 -> wobble.tremoloRate
            else -> USUAL
        }

        return given.coerceIn(SLOWEST, FASTEST)
    }

    /**
     * How far the hand is rocked along the string (toward the body is positive), in metres, [since] seconds after the
     * start of a note with [wobble] that is held [left] seconds more. 0 before the note and after it.
     */
    fun at(wobble: Wobble, since: Double, left: Double): Double {
        val size = size(wobble)

        if (size == 0.0) {
            return 0.0
        }

        val swell = FrettingHand.smooth(since / RAMP_IN) * FrettingHand.smooth(left / RAMP_OUT)

        // (a time of no number swells to none: smooth says 0 for it)
        if (swell == 0.0) {
            return 0.0
        }

        return size * swell * sin(2 * PI * rate(wobble) * since)
    }
}
