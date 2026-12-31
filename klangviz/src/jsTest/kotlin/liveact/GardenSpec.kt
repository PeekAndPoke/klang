/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.Garden
import io.peekandpoke.klang.viz.liveact.stage.TwinPlace
import io.peekandpoke.klang.viz.liveact.stage.finer
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** The garden in the far scene (KLANG-00576): who stands there, and that nothing stands before her. */
class GardenSpec : StringSpec({

    "the mother in about half of the shows, the young woman in the others" {
        (0 until 1000).count { Garden.isMother(it) } shouldBeInRange 450..550
    }

    "no tree stands before the statue, as seen from the stage" {
        for (tree in Garden.TREES.filter { it.r < TwinPlace.STATUE_R }) {
            // half her width with her hair and dress, and half the tree's, as angles
            val half = atan2(0.5 * TwinPlace.STATUE_HIGH, TwinPlace.STATUE_R) + atan2(0.7 * tree.high, tree.r)

            withClue("the tree ${tree.r} m off at ${tree.round}") {
                abs(tree.round - TwinPlace.STATUE_ROUND) shouldBeGreaterThan half
            }
        }
    }

    "a cut made finer covers what it covered, has no long edge, and no corner lies on another triangle's edge" {
        // (two triangles that share an edge, one of them with its two longest edges alike)
        val cut = listOf(0.0 to 0.0, 100.0 to 0.0, 50.0 to 200.0, 100.0 to 0.0, 0.0 to 0.0, 30.0 to -40.0)
        val fine = finer(cut, longest = 40.0).chunked(3)

        fun area(t: List<Pair<Double, Double>>) =
            abs((t[1].first - t[0].first) * (t[2].second - t[0].second) - (t[2].first - t[0].first) * (t[1].second - t[0].second)) / 2

        fine.sumOf { area(it) } shouldBe (12_000.0 plusOrMinus 1e-6)

        val corners = fine.flatten().toSet()

        for (triangle in fine) {
            for (i in 0..2) {
                val a = triangle[i]
                val b = triangle[(i + 1) % 3]

                hypot(b.first - a.first, b.second - a.second) shouldBeLessThanOrEqual 40.0

                // (one that did would come away from the edge as the cloth bends: a gap)
                corners.none { c ->
                    c != a && c != b && abs(hypot(c.first - a.first, c.second - a.second) + hypot(b.first - c.first, b.second - c.second) -
                        hypot(b.first - a.first, b.second - a.second)) < 1e-9
                } shouldBe true
            }
        }
    }
})
