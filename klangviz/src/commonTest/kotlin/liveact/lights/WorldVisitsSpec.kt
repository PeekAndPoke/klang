/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.GhostLight
import io.peekandpoke.klang.viz.liveact.stage.WorldLook

class WorldVisitsSpec : StringSpec({

    val ghosts = listOf(WorldVisit.GHOSTS)
    val both = listOf(WorldVisit.GHOSTS, WorldVisit.GLOW)

    /** A visit: from and to in whole seconds, and its world. */
    data class Visit(val from: Int, val to: Int, val world: WorldLook)

    /** The visits of a show over [seconds], of the song's [scenery]. */
    fun visits(seed: Int, seconds: Int, scenery: List<SceneSkill>): List<Visit> {
        val found = mutableListOf<Visit>()
        var from: Int? = null
        var world: WorldLook? = null

        for (s in 0..seconds) {
            val now = WorldVisits.visitAt(t = s.toDouble(), seed = seed, scenery = scenery)

            if (now != null && from == null) {
                from = s
                world = now
            }

            // a visit is one world from its start to its end
            if (now != null) {
                now shouldBe world
            }

            if (now == null && from != null) {
                found.add(Visit(from = from, to = s, world = world!!))
                from = null
            }
        }

        return found
    }

    "none before the song, none in its first minute, none at no time" {
        for (seed in 1..20) {
            WorldVisits.visitAt(t = -5.0, seed = seed, scenery = both) shouldBe null
            WorldVisits.visitAt(t = 59.0, seed = seed, scenery = both) shouldBe null
            WorldVisits.visitAt(t = Double.NaN, seed = seed, scenery = both) shouldBe null
        }
    }

    "they come, but not often: a visit stays its time, and well apart from the next" {
        for (seed in listOf(1, 7, 42)) {
            val found = visits(seed = seed, seconds = 1800, scenery = both)

            found.size shouldBeGreaterThan 5

            for (visit in found) {
                (visit.to - visit.from).toDouble() shouldBeGreaterThan WorldVisits.HOLD - 2
                (visit.to - visit.from).toDouble() shouldBeLessThan WorldVisits.HOLD + 2
            }

            for ((a, b) in found.zipWithNext()) {
                (b.from - a.to).toDouble() shouldBeGreaterThan WorldVisits.TURN_SECONDS
            }

            // not too often: a visit is there less than a quarter of the show
            found.sumOf { it.to - it.from }.toDouble() shouldBeLessThan 0.25 * 1800
        }
    }

    "only the song's own worlds visit, each of them comes, and a song with none has no visit" {
        for (seed in listOf(1, 7, 42)) {
            visits(seed = seed, seconds = 1800, scenery = ghosts).map { it.world }.toSet() shouldBe setOf(WorldLook.Ghosts)
            visits(seed = seed, seconds = 1800, scenery = listOf(WorldVisit.GLOW)).map { it.world }.toSet() shouldBe
                setOf(WorldLook.Glow)
            visits(seed = seed, seconds = 3600, scenery = both).map { it.world }.toSet() shouldContainExactlyInAnyOrder
                listOf(WorldLook.Ghosts, WorldLook.Glow)
            visits(seed = seed, seconds = 1800, scenery = emptyList()) shouldBe emptyList()
        }
    }

    "the visits lie where they lie whatever the song lists: only the world that comes differs" {
        for (seed in listOf(1, 7, 42)) {
            val alone = visits(seed = seed, seconds = 1800, scenery = ghosts).map { it.from to it.to }
            val shared = visits(seed = seed, seconds = 1800, scenery = both).map { it.from to it.to }

            shared shouldBe alone
        }
    }

    "a weight makes its world come more often" {
        val heavy = listOf(WorldVisit.GHOSTS, WorldVisit(world = WorldLook.Glow, weight = 4.0))
        var glows = 0
        var all = 0

        for (seed in 1..20) {
            val found = visits(seed = seed, seconds = 3600, scenery = heavy)

            glows += found.count { it.world == WorldLook.Glow }
            all += found.size
        }

        // four in five of them, roughly
        (glows.toDouble() / all) shouldBeGreaterThan 0.7
        (glows.toDouble() / all) shouldBeLessThan 0.9
    }

    "each of the ghosts' visits takes the next of the three colours, and the colour stays until their next begins" {
        for (seed in listOf(1, 7, 42)) {
            for (scenery in listOf(ghosts, both)) {
                val found = visits(seed = seed, seconds = 3600, scenery = scenery).filter { it.world == WorldLook.Ghosts }
                val colours = found.map { WorldVisits.light(t = it.from + 1.0, seed = seed, scenery = scenery) }

                colours.take(3) shouldContainAll GhostLight.entries

                for ((i, visit) in found.withIndex()) {
                    // through the visit, and after it while the stage turns back, and through a glow that comes between
                    WorldVisits.light(t = visit.to - 1.0, seed = seed, scenery = scenery) shouldBe colours[i]

                    // (after the last one found, until the window's end: one may begin past it unfound)
                    val until = found.getOrNull(i + 1)?.from ?: 3600

                    for (t in visit.to until until step 5) {
                        WorldVisits.light(t = t.toDouble(), seed = seed, scenery = scenery) shouldBe colours[i]
                    }
                }

                // before the first visit: the colour it will have
                WorldVisits.light(t = 0.0, seed = seed, scenery = scenery) shouldBe colours.first()
            }
        }
    }

    "clear only where no visit runs nor turns back: there a song's scenery may change" {
        for (seed in listOf(1, 7, 42)) {
            for (visit in visits(seed = seed, seconds = 1800, scenery = both)) {
                WorldVisits.clear(t = visit.from - 1.0, seed = seed, scenery = both) shouldBe true
                WorldVisits.clear(t = visit.from + 1.0, seed = seed, scenery = both) shouldBe false
                WorldVisits.clear(t = visit.to + WorldVisits.TURN_SECONDS - 2.0, seed = seed, scenery = both) shouldBe false
                WorldVisits.clear(t = visit.to + WorldVisits.TURN_SECONDS + 1.0, seed = seed, scenery = both) shouldBe true
                // a song without visits is clear all the time
                WorldVisits.clear(t = visit.from + 1.0, seed = seed, scenery = emptyList()) shouldBe true
            }
        }
    }

    "no visit of the stage as made or of the drift, nor of no weight" {
        shouldThrow<IllegalArgumentException> { WorldVisit(world = WorldLook.Off) }
        shouldThrow<IllegalArgumentException> { WorldVisit(world = WorldLook.Drift) }
        shouldThrow<IllegalArgumentException> { WorldVisit(world = WorldLook.Glow, weight = 0.0) }
        shouldThrow<IllegalArgumentException> { WorldVisit(world = WorldLook.Glow, weight = Double.NaN) }
    }
})
