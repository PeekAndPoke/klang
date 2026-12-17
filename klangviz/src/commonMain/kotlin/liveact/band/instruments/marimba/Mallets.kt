/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import io.peekandpoke.klang.viz.liveact.Timed
import io.peekandpoke.klang.viz.liveact.lastIndexAt
import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.max

// A marimba player holds two mallets in each hand. Which of the notes that sound together each hand takes is plain
// arithmetic on the bars' places, so it has a spec.

/**
 * The notes of one moment as the two hands share them: the bars for the hand on the low notes ([low]) and for the
 * hand on the high ones ([high]), each none, one or two, as indices into the bars given.
 */
data class MalletShare(val low: List<Int>, val high: List<Int>)

/**
 * How the two hands share the bars at [places] (how far along the instrument each lies, from the low end, in any
 * order), with two mallets each. A hand's two mallets open no wider than [reach].
 *
 * Two notes: one for each hand. Three: the two that lie nearer together go to one hand. Four or more: the two
 * lowest and the two highest. Where a hand's two notes lie wider apart than its mallets open, it plays the outer
 * one alone. A note that finds no mallet is not played (its bar still lights).
 */
fun malletShare(places: List<Double>, reach: Double): MalletShare {
    val order = places.indices.sortedBy { places[it] }

    fun within(bars: List<Int>, keep: Int): List<Int> = when {
        bars.size == 2 && places[bars[1]] - places[bars[0]] > reach -> listOf(bars[keep])
        else -> bars
    }

    return when (order.size) {
        0 -> MalletShare(low = emptyList(), high = emptyList())
        1 -> MalletShare(low = order, high = emptyList())
        2 -> MalletShare(low = order.take(1), high = order.drop(1))
        3 -> {
            val lowPair = places[order[1]] - places[order[0]] <= places[order[2]] - places[order[1]]

            when {
                lowPair -> MalletShare(low = within(order.take(2), keep = 0), high = order.drop(2))
                else -> MalletShare(low = order.take(1), high = within(order.drop(1), keep = 1))
            }
        }

        else -> MalletShare(low = within(order.take(2), keep = 0), high = within(order.takeLast(2), keep = 1))
    }
}

/**
 * How far each hand's inner mallet gives way, in the measure of the places given, so the two hands' mallets do not
 * reach through each other (the maintainer, 2026-12-17: "her mallets cross through each other (left and right hand)
 * when she hits"): the left hand's inner head [left] its way, toward its own outer mallet, and the right hand's
 * [right] its way.
 */
data class MalletsYield(val left: Double, val right: Double)

/**
 * How free a hand's inner mallet is to give way, 0 to 1: not at all while it plays (it struck less than
 * [INNER_HOLDS] seconds ago, or strikes in less than that), wholly free [INNER_FREES] seconds further from its blows,
 * and smoothly between. [since]: how long ago its last blow that counts was, [until]: how long until its next one, in
 * seconds; [struck] and [strikes]: whether there is such a blow (where not, its time is not read).
 */
fun innerFree(since: Double, until: Double, struck: Boolean, strikes: Boolean): Double {
    val after = if (struck) 1.0 - smooth((since - INNER_HOLDS) / INNER_FREES) else 0.0
    val before = if (strikes) 1.0 - smooth((until - INNER_HOLDS) / INNER_FREES) else 0.0

    return 1.0 - max(after, before)
}

/**
 * [innerFree] at [t] for a hand with [blows] (sorted by time): by its nearest blows that count ([counts]: for the
 * inner mallet those that land it, for the whole hand every one), not by its nearest blows. A blow of the outer
 * mallet between two of the inner one would else let the inner one go free at once: a jump.
 */
fun <T : Timed> innerFreeAt(blows: List<T>, t: Double, counts: (T) -> Boolean): Double {
    val at = blows.lastIndexAt(t)
    var before = at
    var after = at + 1

    while (before >= 0 && !counts(blows[before])) {
        before--
    }

    while (after < blows.size && !counts(blows[after])) {
        after++
    }

    return innerFree(
        since = if (before >= 0) t - blows[before].t else 0.0,
        until = if (after < blows.size) blows[after].t - t else 0.0,
        struck = before >= 0,
        strikes = after < blows.size,
    )
}

/**
 * How far the two hands' inner mallets give way to each other ([MalletsYield]). [leftInner] and [rightInner]: where
 * each hand's inner head is across the instrument (to her left the larger; the left hand's belongs at least [gap]
 * left of the right hand's). [leftFree], [rightFree]: how free each is to give way ([innerFree]).
 *
 * Where they are nearer than [gap], or past each other, what is missing is shared by how free each is: one that
 * rides above the bars closes up to its hand's playing mallet, one that plays stays on its bar. Where neither is
 * free, neither gives way (two blows that cross are the plan's to avoid, [planMarimba]).
 */
fun malletsYield(leftInner: Double, rightInner: Double, leftFree: Double, rightFree: Double, gap: Double): MalletsYield {
    val missing = rightInner + gap - leftInner

    // NaN-guard: a place that is no number moves no mallet
    if (!(missing > 0.0)) {
        return MalletsYield(left = 0.0, right = 0.0)
    }

    // (less than the whole of it where both are only partly free: it comes in and goes smoothly)
    val shared = max(leftFree + rightFree, 1.0)

    return MalletsYield(left = missing * leftFree / shared, right = missing * rightFree / shared)
}

private const val INNER_HOLDS = 0.12
private const val INNER_FREES = 0.25
