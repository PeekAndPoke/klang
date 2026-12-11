/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.theatre

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Switches
import io.peekandpoke.klang.viz.liveact.stage.LookVariants
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The place [off] m from the stage's middle, [degrees] to the right of straight ahead. */
private fun at(off: Double, degrees: Double): Pair<Double, Double> =
    Pair(off * sin(degrees * PI / 180.0), off * cos(degrees * PI / 180.0))

private fun stair(off: Double, degrees: Double): Boolean = at(off = off, degrees = degrees).let { TheatreTiers.onStair(x = it.first, z = it.second) }

class TheatreTiersSpec : StringSpec({

    "the address asks for the theatre of stone; without it the ground is as it was made" {
        TheatreLook.of(Switches.parse("?theatre=tiers")) shouldBe TheatreLook.Tiers
        TheatreLook.of(Switches.parse("?theatre=marble")) shouldBe TheatreLook.Open
        LookVariants.of(Switches.parse("")).theatre shouldBe TheatreLook.Open
        LookVariants.of(Switches.parse("?look=new")).theatre shouldBe TheatreLook.Tiers
        LookVariants.of(Switches.parse("?look=new&theatre=open")).theatre shouldBe TheatreLook.Open
    }

    "a stair runs straight ahead of the stage, as wide as a stair, from where the ground climbs" {
        stair(off = 30.0, degrees = 0.0) shouldBe true
        stair(off = 60.0, degrees = 0.0) shouldBe true
        // half a stair's width to the side, and just beyond it
        TheatreTiers.onStair(x = TheatreTiers.STAIR / 2 - 0.05, z = 30.0) shouldBe true
        TheatreTiers.onStair(x = TheatreTiers.STAIR / 2 + 0.05, z = 30.0) shouldBe false
        // on the flat ground before the slope it goes on as an aisle, down to the first row
        stair(off = CrowdPlaces.RISE - 0.5, degrees = 0.0) shouldBe true
        stair(off = CrowdPlaces.FRONT + 0.5, degrees = 0.0) shouldBe true
    }

    "below the walkway a stair every eighth of the half circle, above it twice as many" {
        stair(off = 30.0, degrees = 22.5) shouldBe true
        stair(off = 30.0, degrees = -45.0) shouldBe true
        stair(off = 30.0, degrees = 11.25) shouldBe false
        stair(off = 50.0, degrees = 11.25) shouldBe true
        stair(off = 50.0, degrees = -33.75) shouldBe true
        stair(off = 50.0, degrees = 5.0) shouldBe false
    }

    "the two ends of the half circle have no stair" {
        stair(off = 30.0, degrees = 89.5) shouldBe false
        stair(off = 50.0, degrees = -89.5) shouldBe false
    }

    "the walkway is a ring half way up" {
        TheatreTiers.onWalk(x = 0.0, z = TheatreTiers.WALK + 0.1) shouldBe true
        TheatreTiers.onWalk(x = TheatreTiers.WALK + TheatreTiers.WALK_WIDE - 0.1, z = 0.0) shouldBe true
        TheatreTiers.onWalk(x = 0.0, z = TheatreTiers.WALK - 0.1) shouldBe false
        TheatreTiers.onWalk(x = 0.0, z = TheatreTiers.WALK + TheatreTiers.WALK_WIDE + 0.1) shouldBe false
        // it lies on the slope, well inside the crowd
        TheatreTiers.WALK shouldBeGreaterThan CrowdPlaces.RISE + 5.0
        TheatreTiers.WALK + TheatreTiers.WALK_WIDE shouldBeLessThan CrowdPlaces.LAST - 5.0
    }

    "nobody stands on a stair or on the walkway, and everybody else is still there" {
        val all = CrowdPlaces.all
        val seated = CrowdPlaces.seated

        seated.filter { TheatreTiers.isWay(x = it.x, z = it.z) }.shouldBeEmpty()
        seated.map { it.seed } shouldBe all.filterNot { TheatreTiers.isWay(x = it.x, z = it.z) }.map { it.seed }
        // the ways take some lights, and leave most
        (all.size - seated.size) shouldBeGreaterThan 500
        seated.size * 10 shouldBeGreaterThan all.size * 8
        // the aisles cut the flat ground before the slope too
        val near = { light: CrowdLight -> light.x * light.x + light.z * light.z < CrowdPlaces.RISE * CrowdPlaces.RISE }
        (all.count(near) - seated.count(near)) shouldBeGreaterThan 100
    }

    "the upper tier stands on the wall behind the walkway, the lower as it was" {
        val before = CrowdPlaces.all.associateBy { it.seed }

        for (light in CrowdPlaces.seated) {
            val lift = if (TheatreTiers.upper(x = light.x, z = light.z)) TheatreTiers.LIFT else 0.0

            light.y shouldBe (before.getValue(light.seed).y + lift)
        }

        // by the numbers: before the walkway's end the lower tier, behind it the upper, 1.8 m up
        TheatreTiers.upper(x = 0.0, z = 43.0) shouldBe false
        TheatreTiers.upper(x = 0.0, z = 45.0) shouldBe true
        TheatreTiers.LIFT shouldBe 1.8
        val lowAt = CrowdPlaces.seated.filter { hypot(it.x, it.z) < 43.0 && hypot(it.x, it.z) > 30.0 }
        val highAt = CrowdPlaces.seated.filter { hypot(it.x, it.z) > 45.0 }
        lowAt.all { it.y == before.getValue(it.seed).y } shouldBe true
        highAt.all { it.y == before.getValue(it.seed).y + 1.8 } shouldBe true

        TheatreTiers.surface(TheatreTiers.WALK_END + 0.01) - TheatreTiers.surface(TheatreTiers.WALK_END - 0.01) shouldBeGreaterThan
            TheatreTiers.LIFT
    }

    "a fire where each aisle meets the first row, every other on the walkway, none on the rim, all on the stone" {
        // seven lower stairs, the outermost three eighths of a half turn to either side (the shaders count on it)
        TheatreTiers.lowerStairs.size shouldBe 7
        TheatreTiers.lowerStairs.last() shouldBe (3 * PI / 8 plusOrMinus 1e-12)
        // at the first row on each aisle but the middle one (it stood in the wide total's picture)
        // on the walkway the middle aisle's and the second to either side; none on the rim
        TheatreTiers.fires.size shouldBe 9
        TheatreTiers.fires.none { it.x == 0.0 && it.z < TheatreTiers.WALK } shouldBe true
        TheatreTiers.fires.none { hypot(it.x, it.z) > TheatreTiers.WALK_END } shouldBe true

        val onWalk = TheatreTiers.fires.filter { hypot(it.x, it.z) > TheatreTiers.WALK }.map { atan2(it.x, it.z) }

        onWalk.size shouldBe 3
        onWalk[0] shouldBe (-PI / 4 plusOrMinus 1e-9)
        onWalk[1] shouldBe (0.0 plusOrMinus 1e-9)
        onWalk[2] shouldBe (PI / 4 plusOrMinus 1e-9)

        for (fire in TheatreTiers.fires) {
            val off = hypot(fire.x, fire.z)

            fire.y shouldBe (TheatreTiers.surface(off) plusOrMinus 1e-9)
            // on a stair's axis, so on a way and not among the crowd
            TheatreTiers.onStair(x = fire.x, z = fire.z) shouldBe true
        }

        // the first row's edge: the open ground's oval
        TheatreTiers.firstRow(0.0) shouldBe (CrowdPlaces.FRONT plusOrMinus 1e-9)
        TheatreTiers.firstRow(PI / 2) shouldBe (CrowdPlaces.OPEN_SIDE plusOrMinus 1e-9)
    }
})
