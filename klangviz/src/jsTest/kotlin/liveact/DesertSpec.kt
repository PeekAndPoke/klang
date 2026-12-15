/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.Desert
import kotlin.math.hypot
import kotlin.math.sqrt

/** The desert in the far scene (KLANG-00519): the robe the cape hangs round, the ruins' heights, the level ground. */
class DesertSpec : StringSpec({

    "the robe's outline runs straight between its points, its hem's below it and its neck's above it" {
        Desert.robeAt(21.0) shouldBe 24.0
        Desert.robeAt(30.5) shouldBe (23.5 plusOrMinus 1e-9)
        Desert.robeAt(10.0) shouldBe 24.0
        Desert.robeAt(130.0) shouldBe 6.0
    }

    "the statue is the tallest thing there: the pyramids at most half of it, the temple and the avenue at most a third" {
        // (its height is its head's top, 141 m)
        Desert.STATUE_HIGH shouldBe 141.0
        Desert.PYRAMIDS.forEach { it.high shouldBeLessThanOrEqual Desert.STATUE_HIGH / 2 }
        Desert.TEMPLE_TOP shouldBeLessThanOrEqual Desert.STATUE_HIGH / 3
        Desert.COLUMNS.flatMap { it.second }.forEach { (3.0 + it) shouldBeLessThanOrEqual Desert.TEMPLE_TOP - 4.0 }
        Desert.AVENUE.forEach { it.third shouldBeLessThanOrEqual Desert.STATUE_HIGH / 3 }
    }

    "the ruins stand on the level ground round the statue, and each pyramid on its own" {
        Desert.AVENUE.forEach { (x, z, _) -> hypot(x, z) shouldBeLessThan Desert.BASIN_FLAT }
        Desert.COLUMNS.forEach { (z, highs) ->
            highs.indices.forEach { i -> hypot(Desert.COLUMN_FIRST + Desert.COLUMN_STEP * i, z) shouldBeLessThan Desert.BASIN_FLAT }
        }
        // (the temple's floor, to its far corner)
        val corner = hypot(Desert.COLUMN_FIRST + Desert.COLUMN_STEP * 3 + Desert.TEMPLE_WIDE / 2, Desert.TEMPLE_Z + Desert.TEMPLE_DEEP / 2)
        corner shouldBeLessThan Desert.BASIN_FLAT
        // (a pyramid's corners lie its half width times the root of two out)
        Desert.PYRAMID_FLAT shouldBeGreaterThan sqrt(2.0)
    }

    "the pyramids stand farther off than the statue, to the right of straight behind the stage" {
        Desert.PYRAMIDS.forEach {
            it.r shouldBeGreaterThan Desert.STATUE_R
            it.round shouldBeGreaterThan 0.0
        }
    }
})
