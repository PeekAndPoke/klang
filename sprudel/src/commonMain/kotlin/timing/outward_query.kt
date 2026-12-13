/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

// Outward queries (KLANG-00508): how a time map asks its source, rounded outward for a scaling map,
// exact for a pure shift, and at least one tick wide for zoom.
// Details: sprudel/ref/event-model.md.

@file:Suppress("FunctionName")

package io.peekandpoke.klang.sprudel.timing

import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.SprudelPattern
import io.peekandpoke.klang.sprudel.SprudelPattern.QueryContext
import io.peekandpoke.klang.sprudel.SprudelPatternEvent
import io.peekandpoke.klang.sprudel._withQuerySpan
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The query [from] to [to] mapped by [map] and rounded outward (see [_withQueryStretched]). Floating-point noise can ask
 * one tick more; that is harmless, since what a stretch maps back outside its query is dropped ([keptByQuery]).
 */
fun stretchedQuery(from: CycleTime, to: CycleTime, map: (Double) -> Double): CycleTimeSpan =
    CycleTimeSpan(begin = CycleTime(floor(map(from.ticks))), end = CycleTime(ceil(map(to.ticks))))

/**
 * Queries this pattern through a scaling query map [map] (ticks to ticks, rising), rounded outward: the begin down,
 * the end up (KLANG-00508). A stretch maps a window to fewer ticks, and the nearest tick can lie inside the piece of a
 * note that ends or starts within a tick of the window's edge, which the window then never asks for. Every scaling
 * site maps its query with this ([stretchedQuery]), a compression as well as a stretch; the exceptions are zoom and
 * linger, which map per cycle with [_withQuerySpan], and a sequence's step (nearest tick, exact for whole cycles).
 * The snap of [withSpansOnGrid] puts what comes back in place.
 */
fun SprudelPattern._withQueryStretched(map: (Double) -> Double): SprudelPattern =
    _withQuerySpan { query -> stretchedQuery(from = query.begin, to = query.end, map = map) }

/**
 * Queries this pattern with each query edge mapped by [transform]. Only pure shifts use it (KLANG-00508): a scaling map
 * asks outward ([_withQueryStretched]); zoom and linger map per cycle ([_withQuerySpan]).
 */
fun SprudelPattern._withQueryTime(transform: (CycleTime) -> CycleTime): SprudelPattern = object : SprudelPattern {
    override val weight: Double get() = this@_withQueryTime.weight
    override val numSteps: Double? get() = this@_withQueryTime.numSteps
    override fun estimateCycleDuration(): Double = this@_withQueryTime.estimateCycleDuration()

    override fun queryArcContextual(from: CycleTime, to: CycleTime, ctx: QueryContext): List<SprudelPatternEvent> {
        return this@_withQueryTime.queryArcContextual(transform(from), transform(to), ctx)
    }
}

/**
 * Scales a query time range by a factor (multiplication). Returns (scaledFrom, scaledTo), rounded outward like every
 * scaling map ([stretchedQuery], KLANG-00508).
 */
internal fun scaleTimeRange(
    from: CycleTime,
    to: CycleTime,
    scale: Double,
): Pair<CycleTime, CycleTime> {
    val query = stretchedQuery(from = from, to = to) { ticks -> ticks * scale }

    return Pair(query.begin, query.end)
}

/**
 * `zoom`'s query window, [this] mapped from the window [asked] (KLANG-00508): a window that is not empty stays at least
 * one tick wide, so a head a tick before a cycle line, which maps to less than a tick, is still asked for.
 */
internal fun CycleTimeSpan.keptOneTickWide(asked: CycleTimeSpan): CycleTimeSpan = when (asked.end > asked.begin && end <= begin) {
    true -> CycleTimeSpan(begin = begin, end = begin + CycleTime(1.0))
    false -> this
}
