/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

// Onset decisions (KLANG-00508): where a piece is cut, where a new whole or a reflection decides
// the onset from the spans, and where a squeeze strikes a pressed note once in its query.
// Details: sprudel/ref/event-model.md.

package io.peekandpoke.klang.sprudel.timing

import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.SprudelPatternEvent
import io.peekandpoke.klang.sprudel.SprudelVoiceData

/**
 * This event with a new [part] and/or [whole] made where a new whole is made or at a reflection (a stretch's snap
 * has its own rule, [withSpansOnGrid]):
 * [SprudelPatternEvent.isOnset] is decided here from the spans, in this place's own time (KLANG-00508). A plain cut
 * uses [withPartCut].
 */
fun SprudelPatternEvent.withSpansDecided(
    part: CycleTimeSpan = this.part,
    whole: CycleTimeSpan = this.whole,
): SprudelPatternEvent = copy(part = part, whole = whole, isOnset = whole.isValid && whole.begin.ticks == part.begin.ticks)

/**
 * This event cut to [part], a piece of [uncut] (its part, moved with its [whole] where the site moves both): the cut
 * keeps [SprudelPatternEvent.isOnset] only if it keeps the begin, and never makes a start (KLANG-00508).
 */
fun SprudelPatternEvent.withPartCut(
    part: CycleTimeSpan,
    uncut: CycleTimeSpan = this.part,
    whole: CycleTimeSpan = this.whole,
): SprudelPatternEvent = copy(part = part, whole = whole, isOnset = isOnset && part.begin.ticks == uncut.begin.ticks)

/**
 * KLANG-00508: a squeezed note is focused on its outer event's whole but asked over the outer part, and handed back
 * uncut, so the outer part alone cannot say whether this query strikes it: a cut outer piece (`linger`, `bite`, a
 * patterned `late`) can hold a note that begins before it, and an outer piece can reach past the query. So the
 * squeeze decides within its own query, per note keyed by its whole and its whole voice data: every note of the
 * first outer piece [outerParts] that hands it back holding its begin strikes, if the begin lies in [from, to); the
 * same note handed back by another outer piece does not. So a chord or a stack strikes each of its notes, and two
 * identical notes strike once only where different outer pieces hand them back.
 */
internal fun List<SprudelPatternEvent>.withSqueezedStartsStruck(
    outerParts: List<CycleTimeSpan>,
    from: CycleTime,
    to: CycleTime,
): List<SprudelPatternEvent> {
    val struck = mutableMapOf<Triple<CycleTime, CycleTime, SprudelVoiceData>, CycleTimeSpan>()

    return mapIndexed { index, event ->
        val holdsBegin = event.part.begin == event.whole.begin && event.whole.begin >= from && event.whole.begin < to
        val key = Triple(event.whole.begin, event.whole.end, event.data)
        val strikes = holdsBegin && struck.getOrPut(key) { outerParts[index] } == outerParts[index]

        when (strikes == event.isOnset) {
            true -> event
            false -> event.copy(isOnset = strikes)
        }
    }
}
