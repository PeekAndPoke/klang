/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

// Query edges (KLANG-00508): what a map keeps of what it gets back for its query, and the one tick a
// compression or a stretch keeps of a start, so no event has a zero-length part.
// Details: sprudel/ref/event-model.md.

@file:Suppress("NOTHING_TO_INLINE")

package io.peekandpoke.klang.sprudel.timing

import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.SprudelPatternEvent
import kotlin.math.abs

/** Returns true if [eventBegin, eventEnd) intersects with [queryFrom, queryTo). */
internal inline fun hasOverlap(
    eventBegin: CycleTime,
    eventEnd: CycleTime,
    queryFrom: CycleTime,
    queryTo: CycleTime,
): Boolean {
    return eventEnd > queryFrom && eventBegin < queryTo
}

/**
 * What a time map keeps of an event it mapped back, for the query [queryFrom, queryTo) (KLANG-00508): nothing when the
 * part misses the query ([hasOverlap]); else the event, with its onset only when the part begins inside the query. A
 * scaling map asks its source a little more than the query (floor and ceil) and does not cut what it gets back, so a piece
 * that begins before the query is the earlier query's strike, and striking it here too would strike it twice. An empty
 * piece (the snap put a note's start on a line) keeps one tick from its start if it starts in the query, else nothing.
 */
internal fun SprudelPatternEvent.keptByQuery(queryFrom: CycleTime, queryTo: CycleTime): SprudelPatternEvent? = when {
    part.begin == part.end -> when (isOnset && part.begin >= queryFrom && part.begin < queryTo) {
        true -> copy(part = CycleTimeSpan(begin = part.begin, end = part.begin + CycleTime(1.0)))
        false -> null
    }

    !hasOverlap(eventBegin = part.begin, eventEnd = part.end, queryFrom = queryFrom, queryTo = queryTo) -> null
    isOnset && part.begin < queryFrom -> copy(isOnset = false)
    else -> this
}

/**
 * No piece has zero length (KLANG-00508). A compressing map never rounds a non-empty piece that holds its note's begin
 * ([source], the piece before the map) to nothing: it keeps one tick inside the query that asked, the tick before its
 * point, or the tick after when its point is the query's begin ([queryFrom]); the whole's begin moves with it. Any other
 * empty piece sounds nothing and is dropped (null). Not for a stretch's snap: there [keptByQuery] keeps one tick from a
 * start inside its query and drops an empty piece on its query's end, whose note the query after the line strikes.
 */
internal fun SprudelPatternEvent.withOnsetTickKept(source: CycleTimeSpan, queryFrom: CycleTime): SprudelPatternEvent? {
    if (part.begin != part.end) {
        return this
    }

    // The empty-source clause is defensive: dead while the invariant holds (no producer hands on an empty part)
    if (!isOnset || source.begin == source.end) {
        return null
    }

    val tick = CycleTime(1.0)
    val kept = when (part.end > queryFrom) {
        true -> CycleTimeSpan(begin = part.end - tick, end = part.end)
        false -> CycleTimeSpan(begin = part.begin, end = part.begin + tick)
    }

    return copy(part = kept, whole = CycleTimeSpan(begin = kept.begin, end = whole.end.coerceAtLeast(kept.end)))
}

/**
 * What a map keeps of [this], an event it mapped back from [source] (KLANG-00508): a compression (no [slack]) keeps a
 * tick of an onset piece it would round empty ([withOnsetTickKept]); a stretch keeps the event as it is, for
 * [keptByQuery] at its site.
 */
internal fun SprudelPatternEvent.withTickKeptIfCompressed(
    slack: Double,
    source: CycleTimeSpan,
    queryFrom: CycleTime,
): SprudelPatternEvent? = when (slack <= 0.0) {
    true -> withOnsetTickKept(source = source, queryFrom = queryFrom)
    false -> this
}

/**
 * What a swing keeps of [this], an event it swung from [source] (KLANG-00508): the compressed half keeps a tick of an
 * onset piece and drops any other empty piece ([withOnsetTickKept]); a [swing] of 1 or more compresses that half to
 * nothing, and no piece of it keeps a tick.
 */
internal fun SprudelPatternEvent.withSwungTickKept(swing: Double, source: CycleTimeSpan, queryFrom: CycleTime): SprudelPatternEvent? =
    when (abs(swing) >= 1.0 && part.begin == part.end) {
        true -> null
        false -> withOnsetTickKept(source = source, queryFrom = queryFrom)
    }

/**
 * [this] with the end [end] that `stretchBy` gives it, keeping one tick (KLANG-00508): no event has a zero-length part,
 * so a piece that was not empty keeps at least one tick (the empty-piece clause is defensive: dead while the invariant
 * holds).
 */
internal fun CycleTimeSpan.withEndKeepingTick(end: CycleTime): CycleTimeSpan = CycleTimeSpan(
    begin = begin,
    end = if (end > begin || this.end == begin) end else begin + CycleTime(1.0),
)
