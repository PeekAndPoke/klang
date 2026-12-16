/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.lights.WorldVisit
import io.peekandpoke.klang.viz.liveact.lights.WorldVisits

class SceneryQueueSpec : StringSpec({

    val seed = 42
    val ghosts = listOf(WorldVisit.GHOSTS)
    val glow = listOf(WorldVisit.GLOW)

    /** The first visit of the show of [seed] (the same for any scenery): from, and where its turn back is over. */
    fun firstVisit(): Pair<Double, Double> {
        var t = 0.0

        while (WorldVisits.visitAt(t = t, seed = seed, scenery = ghosts) == null) {
            t += 0.5
        }

        val from = t

        while (WorldVisits.visitAt(t = t, seed = seed, scenery = ghosts) != null) {
            t += 0.5
        }

        return from to t + WorldVisits.TURN_SECONDS
    }

    "the first song's scenery, due from the start, is used at once" {
        val queue = SceneryQueue()

        queue.hand(scenery = ghosts, from = Double.NEGATIVE_INFINITY)
        queue.at(t = -3.0, seed = seed) shouldBe ghosts
    }

    "the next song's is not used before it is due" {
        val queue = SceneryQueue()

        queue.hand(scenery = ghosts, from = Double.NEGATIVE_INFINITY)
        queue.at(t = 0.0, seed = seed)
        queue.hand(scenery = glow, from = 30.0)

        queue.at(t = 29.0, seed = seed) shouldBe ghosts
        queue.at(t = 31.0, seed = seed) shouldBe glow
    }

    "nor while a visit of the one before runs or turns back, and then at once" {
        val (from, clear) = firstVisit()
        val queue = SceneryQueue()

        queue.hand(scenery = ghosts, from = Double.NEGATIVE_INFINITY)
        queue.at(t = 0.0, seed = seed)
        queue.hand(scenery = glow, from = from + 2.0)

        queue.at(t = from + 3.0, seed = seed) shouldBe ghosts
        queue.at(t = clear - 2.0, seed = seed) shouldBe ghosts
        queue.at(t = clear + 1.0, seed = seed) shouldBe glow
    }

    "at a time of no number it waits" {
        val queue = SceneryQueue()

        queue.hand(scenery = ghosts, from = Double.NEGATIVE_INFINITY)
        queue.at(t = Double.NaN, seed = seed) shouldBe emptyList()
        queue.at(t = 0.0, seed = seed) shouldBe ghosts
    }
})
