/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.drums

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.distanceTo

/**
 * The drummer's wind-up turns the stick up about the elbow (KLANG-00524: "a very strange snapping"): the tip keeps
 * its distance from the elbow, so the hand can never land past it and the stick never flips toward the body.
 */
class SwungUpSpec : StringSpec({
    val elbow = vec(0.3, 1.0, -0.2)
    val down = vec(0.3, 0.75, 0.25)

    "the tip keeps its distance from the elbow at every turn" {
        val reach = down.distanceTo(elbow)

        for (k in 0..10) {
            Drummer.swungUp(elbow = elbow, down = down, turn = Drummer.LIFT_TURN * k / 10).distanceTo(elbow) shouldBe
                (reach plusOrMinus 1e-9)
        }
    }

    "no turn is the striking place; a turn lifts the tip, which stays in front of the elbow" {
        val struck = Drummer.swungUp(elbow = elbow, down = down, turn = 0.0)

        struck.distanceTo(down) shouldBe (0.0 plusOrMinus 1e-12)

        val up = Drummer.swungUp(elbow = elbow, down = down, turn = Drummer.LIFT_TURN)

        (up.y > down.y) shouldBe true
        // still in front of the elbow: the stick points away from the body, as it does at the hit
        (up.z > elbow.z) shouldBe true
    }

    "a tip straight below the elbow has no way to turn: it stays" {
        val below = vec(elbow.x, elbow.y - 0.4, elbow.z)

        Drummer.swungUp(elbow = elbow, down = below, turn = 1.0).distanceTo(below) shouldBe (0.0 plusOrMinus 1e-12)
    }
})
