/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.measures

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.theatre.CrowdPlaces
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class StageEdgeSpec : StringSpec({

    "a circle round the stage's middle that just reaches the back: the band in its middle, nothing cut off" {
        // it reaches the back's line in the middle and no farther
        StageEdge.distance(x = 0.0, z = StageEdge.BACK) shouldBe (0.0 plusOrMinus 1e-9)
        StageEdge.distance(x = 0.0, z = StageEdge.BACK + 0.1) shouldBeGreaterThan 0.0
        // on the circle all round, the back included (where the line behind only touches it)
        for (i in 0 until 36) {
            val a = i * PI / 18

            val x = StageEdge.RADIUS * sin(a)
            val z = StageEdge.MIDDLE_Z + StageEdge.RADIUS * cos(a)

            StageEdge.distance(x = x, z = z) shouldBe (0.0 plusOrMinus 1e-9)
        }
        // as far in front as to the sides, and as far behind, from the circle's middle
        val m = StageEdge.MIDDLE_Z

        StageEdge.distance(x = 0.0, z = m + 6.0) shouldBe (StageEdge.distance(x = 6.0, z = m) plusOrMinus 1e-9)
        StageEdge.distance(x = 0.0, z = m - 6.0) shouldBe (StageEdge.distance(x = 6.0, z = m) plusOrMinus 1e-9)
        // the band in the middle: the circle's middle between the drummer's place and the guitarists'
        (m > -2.1 && m < 1.7) shouldBe true
    }

    "inside above 0, outside below, in metres, exactly; the radius at the circle's middle" {
        val m = StageEdge.MIDDLE_Z

        StageEdge.distance(x = 0.0, z = m) shouldBe (StageEdge.RADIUS plusOrMinus 1e-9)
        StageEdge.distance(x = 0.0, z = m + StageEdge.RADIUS - 0.3) shouldBe (0.3 plusOrMinus 1e-9)
        StageEdge.distance(x = StageEdge.RADIUS + 0.4, z = m) shouldBe (-0.4 plusOrMinus 1e-9)
        // on a slant, along the radius
        StageEdge.distance(x = 3.0, z = m + 4.0) shouldBe ((StageEdge.RADIUS - 5.0) plusOrMinus 1e-9)
        // behind the fence's line it is off the stage
        StageEdge.distance(x = 0.0, z = StageEdge.BACK - 0.5) shouldBe (-0.5 plusOrMinus 1e-9)
    }

    "the band stands on the stage, the audience off it" {
        // Der Schmetterling's stage plot's places, the drummer and the outermost guitarists (DER_SCHMETTERLING)
        listOf(0.1 to -2.1, -3.0 to 1.7, 3.0 to 1.7, -0.7 to 2.2).forEach { (x, z) ->
            StageEdge.distance(x = x, z = z) shouldBeGreaterThan 3.0
        }
        CrowdPlaces.all.forEach { light -> StageEdge.distance(x = light.x, z = light.z) shouldBeLessThan -1.0 }
    }

    "the lamps' light on the mirror floor: all of it on the stage, fading past the edge, a little left among the crowd" {
        StageEdge.lit(distance = 2.0) shouldBe 1.0
        StageEdge.lit(distance = 0.0) shouldBe 1.0
        StageEdge.lit(distance = -StageEdge.SPILL / 2) shouldBe (0.55 plusOrMinus 1e-9)
        StageEdge.lit(distance = -StageEdge.SPILL) shouldBe (StageEdge.BEYOND plusOrMinus 1e-9)
        StageEdge.lit(distance = -10.0) shouldBe (StageEdge.BEYOND plusOrMinus 1e-9)
        // where the crowd stands it is all but dark
        CrowdPlaces.all.forEach { light -> StageEdge.lit(StageEdge.distance(x = light.x, z = light.z)) shouldBe (StageEdge.BEYOND plusOrMinus 1e-9) }
        // NaN-guard: no number is on the stage
        StageEdge.lit(distance = Double.NaN) shouldBe 1.0
    }
})
