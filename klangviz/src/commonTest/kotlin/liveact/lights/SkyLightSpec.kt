/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe

private val DAY = WorldTime(on = 1.0, night = 0.0, ember = 0.0)
private val NIGHT = WorldTime(on = 1.0, night = 1.0, ember = 0.0)
private val EMBER = WorldTime(on = 1.0, night = 1.0, ember = 1.0)
private val GHOSTS = WorldTime(on = 1.0, night = 1.0, ember = 0.0, ghosts = 1.0)

private fun Triple<Double, Double, Double>.sum(): Double = first + second + third

class SkyLightSpec : StringSpec({

    "with no time of day the sky is as it was made: no band, the stars at full" {
        val sky = SkyLight.at(WorldTime.OFF)

        sky.horizon shouldBe Triple(0.0, 0.0, 0.0)
        sky.zenith shouldBe Triple(0.0, 0.0, 0.0)
        sky.stars shouldBe 1.0
        sky.toward shouldBe 0.0
        sky.made shouldBe 1.0
    }

    "by day the band is warm and stands behind the stage, the stars are faint" {
        val sky = SkyLight.at(DAY)

        sky.horizon.first shouldBeGreaterThan sky.horizon.third
        sky.zenith.third shouldBeGreaterThan sky.zenith.first
        sky.toward shouldBe -1.0
        sky.stars shouldBeLessThan 0.3
        // nothing left of the stage as made
        sky.made shouldBe 0.0
    }

    "at night the band is cold, far dimmer than by day, and strongest under the moon" {
        val sky = SkyLight.at(NIGHT)

        sky.horizon.third shouldBeGreaterThan sky.horizon.first
        sky.horizon.sum() * 3 shouldBeLessThan SkyLight.at(DAY).horizon.sum()
        sky.toward shouldBeGreaterThan 0.0
        sky.stars shouldBe 1.0
    }

    "in the ember the band is red" {
        val sky = SkyLight.at(EMBER)

        sky.horizon.first shouldBeGreaterThan sky.horizon.second * 3
        sky.toward shouldBe -1.0
    }

    "with the ghosts the sky steps back" {
        SkyLight.at(GHOSTS).horizon.sum() * 3 shouldBeLessThan SkyLight.at(NIGHT).horizon.sum()
    }

    "the band is always brighter than the sky above it" {
        for (world in listOf(DAY, NIGHT, EMBER, GHOSTS, WorldTime(on = 1.0, night = 0.5, ember = 0.0))) {
            val sky = SkyLight.at(world)

            sky.horizon.sum() shouldBeGreaterThan sky.zenith.sum()
        }
    }
})
