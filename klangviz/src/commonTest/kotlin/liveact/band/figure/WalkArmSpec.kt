/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.hypot

/** An arm like the plain figure's. */
private val ARM = WalkArm(shoulder = Point3(0.19, 1.42, -0.02), upper = 0.3, fore = 0.26)

private fun reachOf(wrist: Point3, side: Side): Double =
    hypot(hypot(wrist.x - side.sign * ARM.shoulder.x, wrist.y - ARM.shoulder.y), wrist.z - ARM.shoulder.z)

class WalkArmSpec : StringSpec({

    val swings = (0..100).map { -1.0 + it * 0.02 }

    "the elbow never goes straight: the wrist stays within the reach of an arm bent as far as the style says" {
        for (elbows in listOf(0.05, WalkStyle.HUMAN_ELBOWS, 0.6, 1.0)) {
            val style = WalkStyle(elbows = elbows)
            val most = ARM.reachBent(style.elbowBend)

            most shouldBeLessThan ARM.upper + ARM.fore - 1e-4

            for (side in Side.entries) {
                for (swing in swings) {
                    withClue("$elbows $side $swing") {
                        reachOf(ARM.wristAt(side = side, swing = swing, style = style), side) shouldBeLessThan most + 1e-9
                    }
                }
            }
        }
    }

    "the arms swing against the legs: the left one back as the left foot lands ahead, the right one forward" {
        val style = WalkStyle()
        val left = ARM.wristAt(side = Side.L, swing = 1.0, style = style)
        val right = ARM.wristAt(side = Side.R, swing = 1.0, style = style)

        left.z shouldBeLessThan ARM.shoulder.z
        right.z shouldBeGreaterThan ARM.shoulder.z + 0.1
        // each on its own side, below its shoulder
        left.x shouldBeGreaterThan ARM.shoulder.x
        right.x shouldBeLessThan -ARM.shoulder.x
        left.y shouldBeLessThan ARM.shoulder.y - 0.4
    }

    "the elbow bends more as the arm comes forward than as it goes back" {
        val style = WalkStyle()
        val back = reachOf(ARM.wristAt(side = Side.L, swing = 1.0, style = style), Side.L)
        val ahead = reachOf(ARM.wristAt(side = Side.L, swing = -1.0, style = style), Side.L)

        back shouldBe (ARM.reachBent(style.elbowBend) plusOrMinus 1e-9)
        ahead shouldBeLessThan back - 0.01
    }

    "straight arms at 0, a runner's at 1, elbows of no number a person's" {
        WalkStyle(elbows = 0.0).elbowBend shouldBe 0.0
        WalkStyle(elbows = 1.0).elbowBend shouldBe (WalkStyle.MOST_ELBOW_BEND plusOrMinus 1e-12)
        WalkStyle(elbows = Double.NaN).elbowBend shouldBe WalkStyle().elbowBend
    }
})
