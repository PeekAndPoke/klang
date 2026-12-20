/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.skills

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.theatre.CrowdLight
import io.peekandpoke.klang.viz.liveact.triggers.ChanceInSlots
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.viz.liveact.withThree
import io.peekandpoke.klang.workshop.threejs.distanceTo
import kotlin.math.abs

class CrowdGazeLookSpec : StringSpec({

    "the crowd gaze tells where it lay at another moment, so a head lets go of it slowly as it wanders off" {
        withThree { three ->
            Three.addon = three
            checkGazeAtWhen()
        }
    }

    "the crowd scan looks out over the audience, from one side to the other, at the crowd's height" {
        withThree { three ->
            Three.addon = three
            checkScanLook()
        }
    }
})

/** The crowd scan's look lies before the stage, begins on one side and ends on the other (three.js loaded). */
private fun checkScanLook() {
    // always in use: every slot one pass of 8.5 s from its very start
    val scan = CrowdScan(
        timing = ChanceInSlots(
            every = 10.0, chance = 1.0, least = 8.0, most = 8.0, earliest = 0.0, reserve = 10.0, rise = 0.5, fall = 0.5,
        ),
        wide = 60.0,
        off = 30.0,
    )
    val spots = listOf(
        CrowdLight(x = -20.0, y = 2.0, z = 10.0, seed = 0.0, group = 0.0),
        CrowdLight(x = 20.0, y = 6.0, z = 10.0, seed = 1.0, group = 0.0),
    )
    val places = LookPlaces(camera = vec(0.0, 2.0, 10.0), eyes = { vec() }, crowd = spots, nowhere = { vec() })
    val roll: (Double) -> Double = { index -> (index * 0.618034) % 1.0 }

    fun lookAt(t: Double): Look = lookAt(who = Player.Sirene, skills = listOf(scan), t = t, roll = roll, places = places).single()

    val early = lookAt(0.2)
    val late = lookAt(8.3)

    // near the ends of the pass, some 57 degrees to a side and 30 m out: about 25 m to the side and 16 m before the
    // stage, the two ends on opposite sides
    for (look in listOf(early, late)) {
        look.at.z shouldBe (16.0 plusOrMinus 1.5)
        abs(look.at.x) shouldBe (25.0 plusOrMinus 1.5)
        look.at.y shouldBe (4.0 plusOrMinus 1e-9)
    }

    (early.at.x * late.at.x < 0.0) shouldBe true

    // and it tells where it lay at another moment: before the pass began, where it begins
    val atWhen = late.atWhen.shouldNotBeNull()

    atWhen(8.3).distanceTo(late.at) shouldBe (0.0 plusOrMinus 1e-9)
    atWhen(0.2).distanceTo(early.at) shouldBe (0.0 plusOrMinus 1e-9)
    atWhen(-1.0).distanceTo(atWhen(0.0)) shouldBe (0.0 plusOrMinus 1e-9)
    (atWhen(-1.0).x * early.at.x > 0.0) shouldBe true
}

/** The crowd gaze's look tells where it lay a moment before, as it lies now (three.js loaded). */
private fun checkGazeAtWhen() {
    // always in use, from spot to spot every 2 s; four spots round the stage
    val gaze = CrowdGaze(
        timing = ChanceInSlots(
            every = 10.0, chance = 1.0, least = 8.0, most = 8.0, earliest = 0.0, reserve = 9.0, rise = 0.5, fall = 0.5,
        ),
        spotLeast = 2.0,
        spotMost = 2.0,
        move = 0.8,
    )
    val spots = listOf(
        CrowdLight(x = 20.0, y = 1.0, z = 0.0, seed = 0.0, group = 0.0),
        CrowdLight(x = 0.0, y = 1.0, z = 20.0, seed = 1.0, group = 0.0),
        CrowdLight(x = -20.0, y = 1.0, z = 0.0, seed = 2.0, group = 0.0),
        CrowdLight(x = 0.0, y = 1.0, z = -20.0, seed = 3.0, group = 0.0),
    )
    val places = LookPlaces(camera = vec(0.0, 2.0, 10.0), eyes = { vec() }, crowd = spots, nowhere = { vec() })
    val roll: (Double) -> Double = { index -> (index * 0.618034) % 1.0 }

    fun lookAt(t: Double): Look = lookAt(who = Player.Sirene, skills = listOf(gaze), t = t, roll = roll, places = places).single()

    for (t in listOf(3.0, 4.4, 5.2)) {
        val look = lookAt(t)
        val atWhen = look.atWhen.shouldNotBeNull()

        withClue("now, at $t s") {
            atWhen(t).distanceTo(look.at) shouldBe (0.0 plusOrMinus 1e-9)
        }

        withClue("a moment before $t s, where it lay then") {
            atWhen(t - 1.0).distanceTo(lookAt(t - 1.0).at) shouldBe (0.0 plusOrMinus 1e-9)
        }
    }
}
