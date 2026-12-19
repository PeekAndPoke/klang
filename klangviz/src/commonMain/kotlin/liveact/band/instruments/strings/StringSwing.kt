/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * How a played string swings and where it is drawn for it (KLANG-00532). The maintainer, 2026-12-16: "can the strings
 * wobble slightly like real strings?", and "only the part that sounds. not the other half of the string"; 2026-12-18:
 * "only highlight the part of the strings that is sounding, not the part between finger and head of the guitar".
 *
 * A string is drawn as [RINGS] cross-sections along its length ([ringAt]): all but the last two spread evenly over the
 * part that sounds, from the bridge to the fret that stops it (the nut, open), the last but one on that fret again and
 * the last at the nut. So the part that sounds bends as one bow ([bow]) and is lit as a whole ([sounds]), and the rest
 * lies still and dark, with a sharp end at the fret, whichever fret it is.
 *
 * The swing is a function of the show's time alone ([swing]): the same on every screen at the same moment.
 */
object StringSwing {
    /** How many stretches the part that sounds is drawn in: enough for a bow of a millimetre to read as round. */
    const val STRETCHES = 10

    /** The cross-sections of one string: the sounding part's, the fret's again, and the nut's. */
    const val RINGS = STRETCHES + 3

    /**
     * How far the lowest string swings to each side at the full, in the figure's measure (a figure of the plain size
     * is in metres): a millimetre or so, and the higher strings less ([widthOf]).
     */
    const val WIDE = 0.0016

    /** The share of [WIDE] the highest string swings: a thin string moves less. */
    const val THIN = 0.55

    /**
     * How often the lowest string swings to and fro in a second, and how much quicker each string above it: far below
     * a real string, and fast enough to read as a blur at 60 pictures a second. No two strings swing in step.
     */
    const val RATE = 19.0
    const val RATE_UP = 0.09

    /**
     * How a string's swing dies once its note has ended, in seconds to 1/e: a plucked string rings on for a moment,
     * where its light goes out at once (`NoteLight.DAMP`). Without it each string of a quick arpeggio swung two or
     * three times and stood still, which read as no swing at all (the maintainer, 2026-12-19: "The strings on Sirenes
     * and Runes guitar do not seem to whobble yet"; the swing's width is right as it is, on long notes it showed).
     */
    const val RINGS_ON = 0.35

    /** Where the cross-section [ring] of a string lies along it, between [bridge] and [nut], stopped at [stop]. */
    fun ringAt(ring: Int, bridge: Double, stop: Double, nut: Double): Double = when {
        ring <= STRETCHES -> bridge + (stop - bridge) * ring / STRETCHES
        ring == STRETCHES + 1 -> stop
        else -> nut
    }

    /**
     * The cross-section of a point of a string as it is built, straight and in even stretches from [bridge] to [nut]:
     * the one nearest to where the point lies along it ([at]).
     */
    fun ringOf(at: Double, bridge: Double, nut: Double): Int =
        ((at - bridge) / (nut - bridge) * (RINGS - 1)).roundToInt().coerceIn(0, RINGS - 1)

    /** Whether the cross-section [ring] belongs to the part that sounds (and is lit with it). */
    fun sounds(ring: Int): Boolean = ring <= STRETCHES

    /** How far the cross-section [ring] goes with the swing, 0 to 1: a bow over the sounding part, none at its ends. */
    fun bow(ring: Int): Double = if (ring in 1 until STRETCHES) sin(PI * ring / STRETCHES) else 0.0

    /** How far [string] of [strings] (0 the lowest) swings at the full, as a share of [WIDE]: 1 down to [THIN]. */
    fun widthOf(string: Int, strings: Int): Double = if (strings > 1) 1.0 - (1.0 - THIN) * string / (strings - 1) else 1.0

    /**
     * Where the middle of [string] of [strings] is at the show's time [t], to the side of its rest, in the figure's
     * measure: ringing at [level] (0 still to 1, as its note rings). NaN-guard: a time or a level of no
     * number is the string at rest.
     */
    fun swing(t: Double, string: Int, strings: Int, level: Double): Double {
        if (!(level > 0.0) || !t.isFinite()) {
            return 0.0
        }

        val rate = RATE * (1.0 + RATE_UP * string)

        return WIDE * widthOf(string = string, strings = strings) * level * sin(2 * PI * rate * t + string * 1.7)
    }
}
