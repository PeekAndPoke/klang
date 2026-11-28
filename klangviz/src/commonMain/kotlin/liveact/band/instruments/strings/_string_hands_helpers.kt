/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.peekandpoke.klang.viz.liveact.band.instruments.strings.FrettingHand.Companion.smooth

// The string players' hands with fingers (KLANG-00495): how far a hand is drawn as the player has it on the instrument.

/** Where the wrist is within this of where the player put it, the hand is all on the instrument (figure's measure). */
internal const val HELD_NEAR = 0.01

/** Where the wrist is this far or farther from where the player put it, the hand is off the instrument. */
internal const val HELD_GONE = 0.08

/**
 * How far a string player's hand is drawn as the player has it on the instrument: [wanted] of the way (the player's
 * own share: 1 on the instrument, less while an idle skill takes the hand away), all of that while the wrist is
 * where the player put it, less the farther it is from there ([miss], in the figure's measure [s]: an arm that could
 * not reach, or one another pose holds, as on a walk-in with empty hands), and none from [HELD_GONE] on. NaN-guard: a
 * share or a miss of no number is none.
 */
internal fun heldShare(wanted: Double, miss: Double, s: Double): Double {
    val off = miss / s

    // NaN-guard: a share or a miss of no number is none (the comparisons are false for NaN)
    if (!(wanted > 0.0) || !(off >= 0.0)) {
        return 0.0
    }

    return wanted.coerceAtMost(1.0) * (1.0 - smooth((off - HELD_NEAR) / (HELD_GONE - HELD_NEAR)))
}

/** The quickest a string player's hand goes all the way onto the instrument or off it, in seconds. */
internal const val HAND_EASE = 0.25

/**
 * How far a hand is on the instrument now: from [before] (how far it was at the last frame; null on the first) toward
 * [want], by at most [since] (the time since that frame) over [HAND_EASE]; a gap of [HAND_EASE] or more (a jump in the
 * show) lets it go all the way. No time passed (the show's clock gives the same time to two frames: it goes by the
 * engine's reports) changes nothing; a first frame, a step back in time or a time of no number gives [want] at once.
 */
internal fun easedShare(before: Double?, want: Double, since: Double): Double {
    // NaN-guard: a time of no number is a jump (the comparison is false for NaN; without it the same would come of
    // coerceIn with bounds of no number, which lets the whole step through, but by chance)
    if (before == null || !(since >= 0.0)) {
        return want
    }

    val most = since / HAND_EASE

    return before + (want - before).coerceIn(-most, most)
}
