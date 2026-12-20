/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.abs

class SkyCloudsSpec : StringSpec({

    val places = (0 until 40).flatMap { i -> (0 until 40).map { j -> (i + 0.37) / 40.0 to (j + 0.61) / 40.0 } }

    "the field goes on where it began, to every side: its picture can drift over the sky for ever" {
        for ((u, v) in places.take(200)) {
            SkyClouds.billows(u = u + 1.0, v = v) shouldBe (SkyClouds.billows(u = u, v = v) plusOrMinus 1e-9)
            SkyClouds.billows(u = u, v = v - 1.0) shouldBe (SkyClouds.billows(u = u, v = v) plusOrMinus 1e-9)
            SkyClouds.wisps(u = u - 2.0, v = v + 3.0) shouldBe (SkyClouds.wisps(u = u, v = v) plusOrMinus 1e-9)
        }
    }

    "it is smooth across the seam: no step where the picture begins again" {
        for (i in 0 until 50) {
            val v = (i + 0.5) / 50.0

            (SkyClouds.billows(u = 0.999, v = v) - SkyClouds.billows(u = 1.001, v = v)).let { abs(it) } shouldBeLessThan 0.03
        }
    }

    "billows and wisps are thick and thin about evenly, and are two fields" {
        val billows = places.map { (u, v) -> SkyClouds.billows(u = u, v = v) }
        val wisps = places.map { (u, v) -> SkyClouds.wisps(u = u, v = v) }

        billows.average() shouldBe (0.5 plusOrMinus 0.06)
        wisps.average() shouldBe (0.5 plusOrMinus 0.06)
        billows.min() shouldBeGreaterThan -1e-9
        billows.max() shouldBeLessThan 1.0 + 1e-9
        // both thick places and thin ones: a threshold near the middle leaves clouds and gaps
        billows.count { it > 0.55 }.toDouble() shouldBeGreaterThan places.size * 0.1
        billows.count { it < 0.45 }.toDouble() shouldBeGreaterThan places.size * 0.1
        billows.zip(wisps).count { (a, b) -> abs(a - b) > 0.05 }.toDouble() shouldBeGreaterThan places.size * 0.3
    }

    "a place is lit where the billows thin out toward the sun, and in shade where they thicken toward it" {
        SkyClouds.lit(here = 0.5, sunward = 0.5) shouldBe (0.5 plusOrMinus 1e-9)
        SkyClouds.lit(here = 0.55, sunward = 0.50) shouldBeGreaterThan 0.6
        SkyClouds.lit(here = 0.50, sunward = 0.55) shouldBeLessThan 0.4
        SkyClouds.lit(here = 1.0, sunward = 0.0) shouldBe 1.0
        SkyClouds.lit(here = 0.0, sunward = 1.0) shouldBe 0.0
    }
})
