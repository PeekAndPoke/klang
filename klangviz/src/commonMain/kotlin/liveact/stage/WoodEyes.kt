/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow

/**
 * The eyes in the dead wood behind the fence (`?vista=woods`, KLANG-00509): a pair low between the stems, hidden
 * where a nearer stem stands before it, and now and then a second or a third (the maintainer, 2026-12-12: "There is
 * a pair of eyes in the dead woods behind the fence. It even is behind the trees. This is nice. Can we make it change
 * positions, not too often though"; "in the dead wood we need another pair of eyes, or maybe sometimes even
 * multiple"). The wood's cards draw them (`Woods`, from [at] for each of the [PAIRS], every frame) and blink them
 * now and then.
 *
 * Each pair keeps to a place for a spell, [SPELL] seconds on average and from 0.4 to 1.6 times it, the spells of each
 * pair its own, so the moves come seldom and not on a beat. Around each move it closes over [CLOSE]
 * seconds and opens over as many at the new place. The first pair is always there, at the place it had before it
 * moved ([FIRST]) until its first move; the others only in some spells ([THERE]), at their own depth.
 */
object WoodEyes {
    /** How many pairs there may be at once. */
    const val PAIRS = 3

    /** How long a pair stays at one place on average, in seconds. */
    const val SPELL = 40.0

    /** How long a pair takes to close before a move, and to open after it, in seconds. */
    const val CLOSE = 0.8

    /**
     * How far round the ring from straight behind the stage a pair may be, either way, in radians: within what is
     * seen through the fence, among the dead stems (they stand to 1.1 radians round, the firs beyond).
     */
    const val ROUND = 0.65

    /** How high the eyes may be over the ground, from and to, in metres. */
    const val LOW = 0.8
    const val HIGH = 2.4

    /**
     * How far off each pair is, in metres: the first just before the third rank of stems ([NEARER]), one nearer, one
     * behind it.
     */
    val FAR = listOf(56.0, 42.0, 75.0)

    /**
     * Where the third rank of stems stands, in metres ([stemRank]): eyes before it are hidden by the two nearest ranks
     * only (22 and 35.2 m), eyes behind it by the third as well.
     */
    val NEARER = stemRank(2)

    /**
     * How often a pair other than the first is there in a spell (the first always is): one pair some two thirds of
     * the time, two or three now and then.
     */
    val THERE = listOf(1.0, 0.25, 0.12)

    /** Where the first pair is until its first move: low on the right, as the wood had it from the start. */
    val FIRST = Glance(round = 0.62, high = 1.2, far = FAR[0], open = 1.0)

    /** How far a spell's end may lie from its even place, as a share of [SPELL], either way. */
    private const val JITTER = 0.3

    /**
     * A pair of eyes as it is: [round] radians round the ring from straight behind the stage (to the right above 0),
     * [high] metres over the ground, [far] metres off the stage's middle, [open] from 0 (closed, or not there) to 1.
     */
    data class Glance(val round: Double, val high: Double, val far: Double, val open: Double)

    /**
     * How far off the wood's rank [i] of dead stems stands round the stage, in metres (0 the nearest): 22 m, then each
     * 1.6 times as far (the wood's stems stand there, `Woods`).
     */
    fun stemRank(i: Int): Double = 22.0 * 1.6.pow(i)

    /** Pair [pair] (0 until [PAIRS]) at the wood's time [t], in seconds. */
    fun at(pair: Int, t: Double): Glance {
        // NaN-guard: a time of no number (or before the start) is the start
        val now = if (t > 0.0) t else 0.0
        val n = spell(pair = pair, t = now)

        if (pair == 0 && n == 0) {
            return FIRST.copy(open = open(pair = pair, n = n, t = now))
        }

        val there = hash01(pair * 13.7 + n * 29.31 + 0.5) < THERE[pair]
        val round = (2 * hash01(pair * 7.13 + n * 41.87 + 1.1) - 1) * ROUND
        val high = LOW + (HIGH - LOW) * hash01(pair * 3.71 + n * 23.17 + 8.4)

        return Glance(round = round, high = high, far = FAR[pair], open = if (there) open(pair = pair, n = n, t = now) else 0.0)
    }

    /**
     * Which spell of pair [pair] the time [t] falls in: 0 from the start (and before it) to its first move, then 1, 2
     * and on.
     */
    fun spell(pair: Int, t: Double): Int {
        // NaN-guard: a time of no number stays in the first spell
        if (!(t > 0.0)) {
            return 0
        }

        // the ends lie within JITTER of their even places, so t is in the spell of its even place or next to it
        var n = maxOf(0, floor(t / SPELL).toInt() - 1)

        while (end(pair = pair, n = n) <= t) {
            n++
        }

        return n
    }

    /** How open pair [pair] is at [t] in its spell [n]: closed at each move, open between. */
    private fun open(pair: Int, n: Int, t: Double): Double {
        val sinceMove = if (n > 0) t - end(pair = pair, n = n - 1) else Double.MAX_VALUE
        val untilMove = end(pair = pair, n = n) - t

        return smooth(min(sinceMove, untilMove) / CLOSE)
    }

    /** When spell [n] of pair [pair] ends and the pair moves, in seconds. */
    private fun end(pair: Int, n: Int): Double =
        (n + 1 + JITTER * (2 * hash01(n * 17.31 + pair * 5.9 + 3.7) - 1)) * SPELL
}
