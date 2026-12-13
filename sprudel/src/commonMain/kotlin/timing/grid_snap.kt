/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

// The grid snap (KLANG-00506, KLANG-00508): a stretching map puts what it maps back onto the musical
// grid, and decides the onset where the snap moves a note's begin.
// Details: sprudel/ref/event-model.md.

@file:Suppress("NOTHING_TO_INLINE", "FunctionName")

package io.peekandpoke.klang.sprudel.timing

import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.SprudelPattern
import io.peekandpoke.klang.sprudel.SprudelPattern.QueryContext
import io.peekandpoke.klang.sprudel.SprudelPatternEvent

/**
 * This event with [part] and [whole], the spans a stretching site mapped it to, its whole put on the musical grid
 * ([CycleTime.snapToGrid], [slack] from [CycleTime.stretchSlack]; KLANG-00506, KLANG-00508).
 *
 * - The whole snaps both ends. A whole that would snap empty (a tiny event) stays as it is, with its part.
 * - A part edge that sits on an edge of the whole moves with it. A part edge that is a query cut is never snapped: it
 *   stays where it is, clamped into the snapped whole, so a piece cut at a query edge stays in the query that holds
 *   it. A piece the clamp leaves empty is for [keptByQuery]: no event has a zero-length part.
 * - Where the snap moves the whole's begin, the piece that holds the snapped start strikes if it was a start already
 *   or begins at or before its query's begin [queryFrom]: a cut inside the query is the rest of a note struck before,
 *   never a second strike. An empty piece a query edge leaves on the line is for [keptByQuery]. Elsewhere the flag is
 *   carried.
 */
fun SprudelPatternEvent.withSpansOnGrid(
    part: CycleTimeSpan,
    whole: CycleTimeSpan,
    slack: Double,
    queryFrom: CycleTime,
): SprudelPatternEvent {
    if (slack <= 0.0) {
        return copy(part = part, whole = whole)
    }

    val wholeBegin = whole.begin.snapToGrid(slack)
    val wholeEnd = whole.end.snapToGrid(slack)

    // A tiny whole stays as it is
    if (wholeEnd <= wholeBegin && whole.end > whole.begin) {
        return copy(part = part, whole = whole)
    }

    if (wholeBegin == whole.begin && wholeEnd == whole.end) {
        return copy(part = part, whole = whole)
    }

    fun onWhole(time: CycleTime): CycleTime = when {
        time == whole.begin -> wholeBegin
        time == whole.end -> wholeEnd
        else -> time.coerceAtLeast(wholeBegin).coerceAtMost(wholeEnd)
    }

    val snappedPart = CycleTimeSpan(begin = onWhole(part.begin), end = onWhole(part.end))
    val snappedWhole = CycleTimeSpan(begin = wholeBegin, end = wholeEnd)

    // Where the snap moves the note's start, the piece that holds the snapped start is the onset, if it is a start
    // already or begins at or before its query's begin: a cut inside the query never becomes a start
    return when (wholeBegin == whole.begin) {
        true -> copy(part = snappedPart, whole = snappedWhole)
        false -> copy(
            part = snappedPart,
            whole = snappedWhole,
            isOnset = (isOnset || part.begin <= queryFrom) && snappedWhole.begin == snappedPart.begin,
        )
    }
}

/**
 * Maps each event with [transform], which puts its whole on the grid ([withSpansOnGrid]) with [slack], and keeps what
 * the query owns ([keptByQuery]): a scaling map asks its source a little more than the query ([_withQueryStretched]), so
 * what lies outside the query after the map back is dropped, and a piece that begins before the query loses its onset.
 * Mostly the query before strikes that note; a start mapped back to within a tick before a cycle line can be struck by
 * neither query (a known limit, KLANG-00508). A compression (no slack) keeps a tick of an onset piece it would round
 * empty ([withOnsetTickKept]).
 */
fun SprudelPattern._mapEventsOnGrid(
    slack: Double,
    transform: (event: SprudelPatternEvent, queryFrom: CycleTime) -> SprudelPatternEvent,
): SprudelPattern =
    object : SprudelPattern {
        override val weight: Double get() = this@_mapEventsOnGrid.weight
        override val numSteps: Double? get() = this@_mapEventsOnGrid.numSteps
        override fun estimateCycleDuration(): Double = this@_mapEventsOnGrid.estimateCycleDuration()

        override fun queryArcContextual(from: CycleTime, to: CycleTime, ctx: QueryContext): List<SprudelPatternEvent> =
            this@_mapEventsOnGrid.queryArcContextual(from, to, ctx)
                .mapNotNull { event ->
                    val mapped = transform(event, from)
                    val kept = mapped.withTickKeptIfCompressed(slack = slack, source = event.part, queryFrom = from)

                    kept?.keptByQuery(queryFrom = from, queryTo = to)
                }
    }

/**
 * Maps each event's part and whole with [transform], a map that stretches, and puts the whole on the grid with
 * [withSpansOnGrid] (KLANG-00506, KLANG-00508).
 */
fun SprudelPattern._withHapSpanOnGrid(slack: Double, transform: (CycleTimeSpan) -> CycleTimeSpan): SprudelPattern =
    _mapEventsOnGrid(slack) { event, queryFrom ->
        event.withSpansOnGrid(part = transform(event.part), whole = transform(event.whole), slack = slack, queryFrom = queryFrom)
    }

/**
 * Maps event time by dividing by a scale factor (faster playback). Scales part and whole equally and returns the
 * event with its whole on the grid ([withSpansOnGrid], KLANG-00507), or null for an empty piece.
 */
internal inline fun mapEventTimeByScale(
    event: SprudelPatternEvent,
    scale: Double,
    queryFrom: CycleTime,
): SprudelPatternEvent? {
    val inv = 1.0 / scale
    val slack = CycleTime.stretchSlack(inv)

    // KLANG-00506, KLANG-00507: a scale under 1 (rev(n)'s slow half) stretches, so the mapped event goes onto the grid;
    // a compression keeps a tick of an onset piece (KLANG-00508)
    val mapped = event.withSpansOnGrid(
        part = event.part.scale(inv),
        whole = event.whole.scale(inv),
        slack = slack,
        queryFrom = queryFrom,
    )

    return mapped.withTickKeptIfCompressed(slack = slack, source = event.part, queryFrom = queryFrom)
}

/**
 * Maps event time using span-based compression within a cycle (compress/focus/fastGap).
 *
 * @param cycleBase The cycle start
 * @param compressedStart The start of the compressed region
 * @param span The span of the compressed region as a fraction of a cycle (Double)
 * @param queryFrom The begin of the query that asked; a compression keeps a tick of an onset piece there (KLANG-00508)
 * @return The event with its whole on the grid ([withSpansOnGrid], KLANG-00507), or null for an empty piece
 */
internal inline fun mapEventTimeBySpan(
    event: SprudelPatternEvent,
    cycleBase: CycleTime,
    compressedStart: CycleTime,
    span: Double,
    queryFrom: CycleTime,
): SprudelPatternEvent? {
    val slack = CycleTime.stretchSlack(span)

    // KLANG-00506, KLANG-00507: a span over a cycle (fastGap under 1) stretches, so the mapped event goes onto the grid
    val mapped = event.withSpansOnGrid(
        part = event.part.shift(-cycleBase).scale(span).shift(compressedStart),
        whole = event.whole.shift(-cycleBase).scale(span).shift(compressedStart),
        slack = slack,
        queryFrom = queryFrom,
    )

    return mapped.withTickKeptIfCompressed(slack = slack, source = event.part, queryFrom = queryFrom)
}
