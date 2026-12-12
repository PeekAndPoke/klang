/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.common.math

/**
 * A span of musical time `[begin, end)` measured in [CycleTime] ticks.
 *
 * Renamed from the former `TimeSpan` and moved to `common/math` alongside [CycleTime].
 * Arithmetic is delegated to [CycleTime], so `shift`/`duration`/`clipTo` are exact integer-tick ops
 * and only `scale` (tempo) rounds to the grid.
 */
data class CycleTimeSpan(
    val begin: CycleTime,
    val end: CycleTime,
) {
    val isValid = end >= begin

    val duration: CycleTime get() = end - begin

    /**
     * Equal when both ends round to the same tick ([CycleTime.isSameTick]). Written by hand: a [CycleTime] keeps a
     * fraction of a tick, and the generated `equals` would compare the raw doubles.
     */
    override fun equals(other: Any?): Boolean =
        other is CycleTimeSpan && begin.isSameTick(other.begin) && end.isSameTick(other.end)

    override fun hashCode(): Int = 31 * begin.ticks.hashCode() + end.ticks.hashCode()

    /** Shift this span by an offset (exact). */
    fun shift(offset: CycleTime): CycleTimeSpan =
        CycleTimeSpan(begin + offset, end + offset)

    /**
     * Both ends put on the musical grid with [CycleTime.snapToGrid] (see there for what it is for).
     *
     * A span that was not empty never becomes empty: when both ends would snap onto the same line (a short sample of
     * a continuous signal under a slow, for example), the span is kept as it was. A span that nothing moves is
     * returned as it is, with no new object.
     */
    fun snapToGrid(slack: Double): CycleTimeSpan {
        if (slack <= 0.0) {
            return this
        }

        val snappedBegin = begin.snapToGrid(slack)
        val snappedEnd = end.snapToGrid(slack)

        if (snappedEnd <= snappedBegin && end > begin) {
            return this
        }

        if (snappedBegin.isSameTick(begin) && snappedEnd.isSameTick(end)) {
            return this
        }

        return CycleTimeSpan(begin = snappedBegin, end = snappedEnd)
    }

    /** Scale this span by a dimensionless factor (for tempo operations). Rounds to the grid. */
    fun scale(factor: Double): CycleTimeSpan =
        CycleTimeSpan(begin.scaleBy(factor), end.scaleBy(factor))

    /** Clip this span to bounds (for clipping operations). */
    fun clipTo(bounds: CycleTimeSpan): CycleTimeSpan? {
        return clipTo(bounds.begin, bounds.end)
    }

    /** Clip this span to bounds (for clipping operations). */
    fun clipTo(begin: CycleTime, end: CycleTime): CycleTimeSpan? {
        val clippedBegin = this.begin.coerceAtLeast(begin)
        val clippedEnd = this.end.coerceAtMost(end)
        return if (clippedEnd > clippedBegin) {
            CycleTimeSpan(clippedBegin, clippedEnd)
        } else {
            null
        }
    }

    /**
     * Transforms time relative to the cycle (sam = start of cycle = floor).
     * Takes cycle-local time, applies transformation, then adds sam back.
     */
    fun withCycle(funcTime: (CycleTime) -> CycleTime): CycleTimeSpan {
        val sam = begin.floorToCycle()
        val b = sam + funcTime(begin - sam)
        val e = sam + funcTime(end - sam)
        return CycleTimeSpan(b, e)
    }
}
