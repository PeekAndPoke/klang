/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.stage.AroundCourse
import io.peekandpoke.klang.viz.liveact.stage.GhostLight
import io.peekandpoke.klang.viz.liveact.stage.WorldLook
import kotlin.math.floor

/**
 * The visits of other worlds to a show whose world drifts (KLANG-00478, the ghosts; KLANG-00502, any world a song
 * lists, [WorldVisit]): now and then the stage turns to a world for a while and back to where the drift is. It was the
 * ghosts' alone (the maintainer, 2026-11-21: "A scenery like this also never appear during the performance ... would
 * be nice if they would appear in the three different colors, but not too often"); the glow joined them (2026-11-29).
 *
 * The show's time is cut in rounds of [ROUND] seconds. Each round has one chance ([CHANCE]) of a visit of [HOLD]
 * seconds, which begins somewhere in the round's first part, so two visits never touch; none begins before [FIRST]
 * seconds of the song. When the visits are goes by the show's seed alone, whatever the song lists, so the
 * surroundings turn in each of them ([AroundCourse]); which of the song's worlds comes in a round goes by the seed
 * and the visits' weights ([visitAt]). The ghosts take their three colours in turn, one more with each of their own
 * visits ([light]). A visit is the same whenever the show is asked.
 */
object WorldVisits {
    /** How long a round is, in seconds: at most one visit in each. */
    const val ROUND = 110.0

    /** The chance of a visit in a round. */
    const val CHANCE = 0.65

    /** How long a visit stays, in seconds, the turn to its world included ([TURN_SECONDS]); the turn back comes after. */
    const val HOLD = 26.0

    /** How long the stage takes to turn to a visit's world and back, in seconds: slowly, as a mood creeps in. */
    const val TURN_SECONDS = 9.0

    /** No visit begins before this many seconds of the song. */
    const val FIRST = 60.0

    /** The latest a visit begins in its round, in seconds: so it is over, its turn back too, when the round ends. */
    private const val LATEST = ROUND - HOLD - TURN_SECONDS - 5.0

    /** The ghosts' three colours, in the order their visits take them (the first by the seed). */
    private val COLOURS = listOf(GhostLight.Cold, GhostLight.Red, GhostLight.Green)

    /**
     * The world that visits at the show's time [t] (seconds) of the show of [seed], of the song's [scenery]; none
     * where no visit runs, where the song lists no visit, and at a time of no number.
     */
    fun visitAt(t: Double, seed: Int, scenery: List<SceneSkill>): WorldLook? {
        val round = roundOf(t) ?: return null
        val from = beginOf(round = round, seed = seed) ?: return null

        if (t < from || t >= from + HOLD) {
            return null
        }

        return worldOf(round = round, seed = seed, visits = scenery.filterIsInstance<WorldVisit>())
    }

    /**
     * Whether the show of [seed] is clear of the [scenery]'s visits at [t]: none runs, and the stage has turned back
     * from the last one ([TURN_SECONDS]). A song's scenery is changed only then (`Stage.handScenery`), so no visit
     * changes its world, nor the ghosts their colour, while it is seen.
     */
    fun clear(t: Double, seed: Int, scenery: List<SceneSkill>): Boolean =
        visitAt(t = t, seed = seed, scenery = scenery) == null && visitAt(t = t - TURN_SECONDS, seed = seed, scenery = scenery) == null

    /**
     * The ghosts' colour at [t], of the song's [scenery]: the colour of their visit that runs, or of the last of theirs
     * that began, so it stays while the stage turns back from it and while another world visits; before their first
     * visit, the colour it will have.
     */
    fun light(t: Double, seed: Int, scenery: List<SceneSkill>): GhostLight {
        val round = roundOf(t) ?: 0
        val visits = scenery.filterIsInstance<WorldVisit>()
        // the ghosts' visits begun up to now: this round's, where it has begun, and all of the rounds before
        var begun = 0

        for (r in 0..round) {
            val from = beginOf(round = r, seed = seed) ?: continue

            if ((r < round || t >= from) && worldOf(round = r, seed = seed, visits = visits) == WorldLook.Ghosts) {
                begun++
            }
        }

        val first = floor(hash01(seed * 0.618 + 77.7) * COLOURS.size).toInt().coerceIn(0, COLOURS.size - 1)

        return COLOURS[(first + maxOf(0, begun - 1)) % COLOURS.size]
    }

    /**
     * Which of a song's [visits] comes in [round] of the show of [seed], as often as its weight says against the
     * others; none where it has none. Asked only of a round that has a visit.
     */
    private fun worldOf(round: Int, seed: Int, visits: List<WorldVisit>): WorldLook? {
        if (visits.isEmpty()) {
            return null
        }

        var left = hash01(round * 71.3 + seed * 0.618 + 2.9) * visits.sumOf { it.weight }

        for (visit in visits) {
            left -= visit.weight

            if (left < 0.0) {
                return visit.world
            }
        }

        // (the roll at the very top of the sum, by rounding)
        return visits.last().world
    }

    /** The round [t] lies in, from 0; null before the song and for no number. */
    private fun roundOf(t: Double): Int? {
        // NaN-guard: no time is no round
        if (t != t || t < 0.0 || !t.isFinite()) {
            return null
        }

        return floor(t / ROUND).toInt()
    }

    /**
     * When the visit of [round] of the show of [seed] begins, in seconds; null where the round has none. (Also where the
     * surroundings turn, [AroundCourse].)
     */
    internal fun beginOf(round: Int, seed: Int): Double? {
        if (hash01(round * 127.1 + seed * 0.618 + 5.3) >= CHANCE) {
            return null
        }

        val from = round * ROUND + hash01(round * 311.7 + seed * 0.618 + 9.1) * LATEST

        return from.takeIf { it >= FIRST }
    }
}
