/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

@file:Suppress("NOTHING_TO_INLINE")

package io.peekandpoke.klang.sprudel.pattern

import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.SprudelPatternEvent

/**
 * Helper utilities for pattern query operations.
 *
 * These functions centralize common allocation hotspots and repetitive logic.
 * Time values are [CycleTime] (fixed-point ticks); scale/span factors are dimensionless [Double].
 */

// ============================================================================
// Event List Creation
// ============================================================================

/** Creates a mutable event list. Centralized to enable future pooling/reuse strategies. */
internal inline fun createEventList(): MutableList<SprudelPatternEvent> {
    return mutableListOf()
}

/** Creates a mutable event list with expected capacity hint. */
internal inline fun createEventList(capacityHint: Int): MutableList<SprudelPatternEvent> {
    return ArrayList(capacityHint)
}

// ============================================================================
// Overlap / Clipping Detection
// ============================================================================

/** Overlap range between two spans, or null if they don't overlap. */
internal inline fun calculateOverlapRange(
    begin1: CycleTime,
    end1: CycleTime,
    begin2: CycleTime,
    end2: CycleTime,
): Pair<CycleTime, CycleTime>? {
    if (end1 <= begin2 || end2 <= begin1) {
        return null
    }

    val overlapBegin = begin1.coerceAtLeast(begin2)
    val overlapEnd = end1.coerceAtMost(end2)

    return if (overlapEnd <= overlapBegin) null else Pair(overlapBegin, overlapEnd)
}

// ============================================================================
// Time Mapping / Scaling
// ============================================================================

/** Maps event time by adding an offset (early/late). Returns (shiftedPart, shiftedWhole). */
internal inline fun offsetEventTime(
    event: SprudelPatternEvent,
    offset: CycleTime,
): Pair<CycleTimeSpan, CycleTimeSpan> {
    return Pair(
        event.part.shift(offset),
        event.whole.shift(offset)
    )
}

// ============================================================================
// Multi-Cycle Iteration
// ============================================================================

/**
 * Calculates the range of cycle indices that overlap with [from, to), inclusive of both ends.
 */
internal inline fun calculateCycleBounds(from: CycleTime, to: CycleTime): IntRange {
    return from.cycleIndex()..to.cycleIndex()
}

/** Returns true if [queryFrom, queryTo) intersects the cycle region [regionStart, regionEnd). */
internal inline fun cycleRegionIntersects(
    queryFrom: CycleTime,
    queryTo: CycleTime,
    regionStart: CycleTime,
    regionEnd: CycleTime,
): Boolean {
    return queryTo > regionStart && queryFrom < regionEnd
}
