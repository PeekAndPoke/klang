/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeInRange
import io.peekandpoke.klang.viz.liveact.stage.Garden
import io.peekandpoke.klang.viz.liveact.stage.TwinPlace
import kotlin.math.abs
import kotlin.math.atan2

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
})
