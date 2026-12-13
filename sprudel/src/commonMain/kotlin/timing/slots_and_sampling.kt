/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

// Slots and sampling (KLANG-00508): struct, segment and euclid play the note meant to be at their
// slot's start, and a control is sampled one grid line wide.
// Details: sprudel/ref/event-model.md.

package io.peekandpoke.klang.sprudel.timing

import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.SprudelPattern
import io.peekandpoke.klang.sprudel.SprudelPattern.QueryContext
import io.peekandpoke.klang.sprudel.SprudelPatternEvent

/**
 * The pieces this pattern plays in one slot of a structure (a mask event of struct, a step of euclid, a slice of
 * segment): asked over the slot's part within [from] to [to], kept to the slot with its rounding dust swept
 * ([piecesInSlot]), and given the slot's whole, which decides their onsets (KLANG-00508). struct and euclid share it,
 * so `euclid(k, n)` and `struct("1(k,n)")` cannot differ.
 */
internal fun SprudelPattern.slotPieces(
    slotPart: CycleTimeSpan,
    slotWhole: CycleTimeSpan,
    from: CycleTime,
    to: CycleTime,
    ctx: QueryContext,
): List<SprudelPatternEvent> {
    val queryFrom = from.coerceAtLeast(slotPart.begin)
    val queryTo = to.coerceAtMost(slotPart.end)

    if (queryTo <= queryFrom) {
        return emptyList()
    }

    return queryArcContextual(from = queryFrom, to = queryTo, ctx = ctx).piecesInSlot(slotPart).map { piece ->
        piece.withSpansDecided(part = piece.part, whole = slotWhole)
    }
}

/**
 * The pieces of [this], a source's events, that a slot (struct, segment, euclid) plays: each part clipped to [slot],
 * with the rounding dust at the slot's edges swept away (KLANG-00508). The slot plays the note meant to be at its
 * start, whatever the rounding did:
 * - the tail of a note whose whole crosses the slot's begin, or the head of one whose whole crosses its end, shorter
 *   than one grid line ([CycleTime.GRID], the tolerance of the snap and of `sampleAt`), is dropped. A whole note is never
 *   dropped, however short;
 * - a piece that begins less than a grid line after the slot's begin reaches back to it, unless another kept piece
 *   ends where it begins (its own voice, cut before it); the same for a piece that ends less than a grid line before
 *   the slot's end. So each voice of a stack reaches the edge on its own, whatever the other voices do.
 *
 * A slot shorter than two grid lines is only clipped: there a short piece is the music, not dust.
 *
 * The pieces keep their source's onset flag: [slotPieces] decides it again from the slot's whole.
 */
internal fun List<SprudelPatternEvent>.piecesInSlot(slot: CycleTimeSpan): List<SprudelPatternEvent> {
    val clipped = mapNotNull { event -> event.part.clipTo(slot)?.let { part -> event to part } }

    if (slot.duration.ticks < 2 * CycleTime.GRID) {
        return clipped.map { (event, part) -> event.copy(part = part) }
    }

    val kept = clipped.filterNot { (event, part) ->
        part.duration.ticks < CycleTime.GRID && (event.whole.begin < slot.begin || event.whole.end > slot.end)
    }

    val begins = kept.map { (_, part) -> part.begin.ticks }
    val ends = kept.map { (_, part) -> part.end.ticks }

    return kept.map { (event, part) ->
        val reachBack = part.begin > slot.begin &&
            part.begin.ticks - slot.begin.ticks < CycleTime.GRID &&
            part.begin.ticks !in ends
        val reachOn = part.end < slot.end &&
            slot.end.ticks - part.end.ticks < CycleTime.GRID &&
            part.end.ticks !in begins
        val begin = if (reachBack) slot.begin else part.begin
        val end = if (reachOn) slot.end else part.end

        event.copy(part = CycleTimeSpan(begin = begin, end = end))
    }
}

/**
 * Samples the pattern at [time]: it asks a window one grid line wide ([CycleTime.GRID], 1/6720 cycle) and returns the
 * event whose part holds the time, else the first event in the window, or null when there is none. Used to read a
 * control (a signal, a stepped value) at a note's time.
 *
 * Why the window is a grid line and not one tick (KLANG-00508): a stretch maps a one-tick window to less than a tick,
 * which rounds onto the step before or to nothing, and the snap of a stretch moves a start by a few ticks. A grid line
 * is wider than both. The price: in a rest, a sample up to one grid line before the next event returns that event,
 * where a one-tick window returned null; and the snap can move a stretched note's end up to f + 1 ticks later, so a
 * sample in those ticks reads the next note (a known limit, KLANG-00508).
 *
 * @param time The time to sample at
 * @param ctx Query context
 * @return The event that holds the time, else the first event in the window, or null
 */
fun SprudelPattern.sampleAt(time: CycleTime, ctx: QueryContext): SprudelPatternEvent? {
    val events = queryArcContextual(from = time, to = time + CycleTime(CycleTime.GRID), ctx = ctx)

    return events.firstOrNull { time >= it.part.begin && time < it.part.end } ?: events.firstOrNull()
}

/** Samples at a cycle position given as a [Double] (convenience). */
fun SprudelPattern.sampleAt(time: Double, ctx: QueryContext): SprudelPatternEvent? =
    sampleAt(CycleTime.ofCycles(time), ctx)
