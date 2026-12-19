/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * How bright a played string is, 0 to 1, as its note sounds: full at the pluck, and from then on falling at once toward
 * a glow ([FLOOR]) over the time the note is held, so that every hit of a string shows; from the note's end it goes out
 * quickly ([DAMP]), as a hand damps the string.
 *
 * The fall takes a third of the note's length to 1/e ([STAGE]), so it is nearly done where the note ends, never quicker
 * than [QUICKEST] and never slower than [SLOWEST], so that a long note still shows its hit falling. A note ends where
 * its gate ends, or at the player's next pluck if that comes sooner, on whichever string (`StringPlayer`): the hand
 * moves on, so in an arpeggio played legato each string goes out as the next is plucked.
 *
 * History, briefly. The maintainer, 2026-11-27, of the glass guitars: their long notes went dark early, "looking as if
 * no-one is playing"; "Can we somehow tap into the actual duration of the notes". The light then followed each note's
 * envelope where the band could read it, and with a high sustain a string stayed full until its note ended. The
 * maintainer, the same day: "the highlights on the strings must start to fade out immediately after they lit up and
 * hold at a certain floor... or follow the envelope so that a hit of the string is visual. Right now it looks as if
 * they only fade out once the gate ends. So maybe we do not follow the envelope but use the full duration of the note
 * for the fade out of the highlight." So the light goes by how long the note is held alone; no envelope is read.
 */
object NoteLight {
    /** The light of a note still held, at the least: a string that rings. */
    const val FLOOR = 0.35

    /** How the light falls once the note has ended, in seconds to 1/e, as the hand damps the string. */
    const val DAMP = 0.06

    /** The fall while the note is held, in seconds to 1/e, as a share of how long it is held: a third, so 5 % of it is left at the end. */
    const val STAGE = 1.0 / 3

    /** The quickest fall, in seconds to 1/e: a light that goes out in one frame would flicker. */
    const val QUICKEST = 0.02

    /** The slowest fall while the note is held, in seconds to 1/e: a long note's hit still shows as a fall. */
    const val SLOWEST = 1.5

    /**
     * How long after its pluck a note is looked at, at the least, in seconds: the four seconds the string player always
     * looked back (its eyes' glow counts the notes of the last four seconds, and would drop at once without them).
     */
    const val WINDOW = 4.0

    /** How many falls to 1/e after the note's end a light is looked at: five leave under 1 %. */
    const val FALLS = 5.0

    /**
     * How long after its pluck a note held [held] seconds is looked at, in seconds: while it is held and five falls of
     * [damp] after (the light's own [DAMP]; the string player looks as far as the swing rings on), never under
     * [WINDOW]. NaN-guard: a held time of no number is none.
     */
    fun lasts(held: Double, damp: Double = DAMP): Double {
        val gate = if (held.isFinite() && held > 0.0) held else 0.0

        return max(WINDOW, gate + FALLS * damp)
    }

    /**
     * For notes plucked at [starts] (sorted) and looked at for [lasts] seconds each: for every note, the latest moment
     * any note up to it is still looked at. A look back from a moment stops at the first note whose reach lies before
     * that moment: nothing before it is lit any more, however long ago a long note was plucked.
     */
    fun reach(starts: DoubleArray, lasts: DoubleArray): DoubleArray {
        val out = DoubleArray(starts.size)
        var most = Double.NEGATIVE_INFINITY

        for (i in starts.indices) {
            most = max(most, starts[i] + lasts[i])
            out[i] = most
        }

        return out
    }

    /**
     * The light [age] seconds after the pluck of a note held [held] seconds. An age before the pluck, or of no number,
     * is dark; a [held] of no number, or below 0, is none. From the note's end it goes out in [damp] seconds to 1/e
     * (the light's own [DAMP]; a string's swing rings on longer, `StringSwing.RINGS_ON`).
     */
    fun level(age: Double, held: Double, damp: Double = DAMP): Double {
        // NaN-guard: no time, or a time before the pluck, is no light
        if (!(age >= 0.0)) {
            return 0.0
        }

        // NaN-guard: a held time of no number is none
        val gate = if (held.isFinite() && held > 0.0) held else 0.0
        val fall = min(SLOWEST, max(QUICKEST, gate * STAGE))
        // while held, from full toward the glow; from the end on, from where it stood, out as the hand damps it
        val standing = FLOOR + (1.0 - FLOOR) * exp(-min(age, gate) / fall)
        val after = max(0.0, age - gate)

        return standing * exp(-after / damp)
    }
}
