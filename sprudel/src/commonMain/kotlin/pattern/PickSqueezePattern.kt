/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.sprudel.pattern

import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.sprudel.SprudelPattern
import io.peekandpoke.klang.sprudel.SprudelPatternEvent
import io.peekandpoke.klang.sprudel.SprudelVoiceData
import io.peekandpoke.klang.sprudel.timing.keptByQuery
import io.peekandpoke.klang.sprudel.timing.stretchedQuery
import io.peekandpoke.klang.sprudel.timing.withSpansOnGrid
import io.peekandpoke.klang.sprudel.timing.withTickKeptIfCompressed

/**
 * Pattern that selects from a lookup table based on a selector pattern and flattens with innerJoin.
 *
 * @param selector Pattern providing selection indices/keys
 * @param lookup Map of patterns to select from (keys can be Int for lists or String for maps)
 * @param modulo If true, wrap out-of-bounds indices; if false, clamp them
 * @param extractKey Function to extract the lookup key from a selector event value
 */
internal class PickSqueezePattern(
    private val selector: SprudelPattern,
    private val lookup: Map<Any, SprudelPattern>,
    private val modulo: Boolean,
    private val extractKey: (SprudelVoiceData, Boolean, Int) -> Any?,
) : SprudelPattern {

    override val weight: Double get() = selector.weight
    override val numSteps: Double? get() = selector.numSteps
    override fun estimateCycleDuration(): Double = selector.estimateCycleDuration()

    override fun queryArcContextual(
        from: CycleTime,
        to: CycleTime,
        ctx: SprudelPattern.QueryContext,
    ): List<SprudelPatternEvent> {
        // Query the selector pattern to get selection events
        val selectorEvents = selector.queryArcContextual(from, to, ctx)
        val result = mutableListOf<SprudelPatternEvent>()

        // For each selector event, look up the corresponding pattern and query it
        for (selectorEvent in selectorEvents) {
            // Extract the key/index from the selector event's value
            val key: Any? = extractKey(selectorEvent.data, modulo, lookup.size)

            // Get the pattern from lookup
            val selectedPattern = if (key != null) lookup[key] else null
            if (selectedPattern == null) continue

            // Determine the intersection of the query arc and the selector event
            val intersectStart = from.coerceAtLeast(selectorEvent.part.begin)
            val intersectEnd = to.coerceAtMost(selectorEvent.part.end)

            if (intersectEnd <= intersectStart) continue

            // Squeeze the inner pattern into the selector event's duration.
            // We map the outer time 't' to inner time 't'' such that:
            // selectorEvent.part.begin -> 0
            // selectorEvent.part.end -> 1 (assuming 1 cycle for inner pattern)

            val duration = selectorEvent.part.duration
            if (duration == CycleTime.ZERO) continue
            val durCycles = duration.toCycles()

            val slack = CycleTime.stretchSlack(durCycles)
            // KLANG-00508: a scaling map asks with the query rounded outward
            val inner = stretchedQuery(from = intersectStart, to = intersectEnd) { ticks ->
                (ticks - selectorEvent.part.begin.ticks) / durCycles
            }

            val innerEvents = selectedPattern.queryArcContextual(inner.begin, inner.end, ctx)

            // Map inner events back to outer time
            for (innerEvent in innerEvents) {
                // KLANG-00506, KLANG-00507: a selector event longer than a cycle (after stretchBy, for one) stretches, so
                // the mapped event goes onto the grid
                val mapped = innerEvent.withSpansOnGrid(
                    part = innerEvent.part.scale(durCycles).shift(selectorEvent.part.begin),
                    whole = innerEvent.whole.scale(durCycles).shift(selectorEvent.part.begin),
                    slack = slack,
                    queryFrom = intersectStart,
                )

                // KLANG-00508: a compression keeps a tick of an onset piece; the query was rounded outward, and what maps
                // back outside this query is not its own
                val kept = mapped.withTickKeptIfCompressed(slack = slack, source = innerEvent.part, queryFrom = intersectStart)

                kept?.keptByQuery(queryFrom = intersectStart, queryTo = intersectEnd)?.let { result.add(it) }
            }
        }

        return result
    }
}
