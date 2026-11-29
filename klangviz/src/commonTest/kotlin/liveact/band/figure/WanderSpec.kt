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
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import kotlin.math.abs
import kotlin.math.hypot

private const val S = 1.07

/** Where the feet stand at rest, in the figure's own space. */
private const val FOOT_X = 0.17
private const val FOOT_Z = 0.02

private val BEATS = (0 until 4000).map { it * 0.05 }

private fun restOf(side: Side): Pair<Double, Double> = Pair(FOOT_X * side.sign, FOOT_Z)

/** Where the foot of [side] is on the floor at [beat]: in the space of the figure at rest, which does not move. */
private fun Wander.onFloor(side: Side, beat: Double): Pair<Double, Double> {
    val (x, z) = restOf(side)
    val foot = foot(side = side, beat = beat, x = x, z = z)

    return at(beat).out(x = foot.x, z = foot.z)
}

class WanderSpec : StringSpec({

    "the figure stays about its place and its angle, and does leave them" {
        val wander = Wander(seed = 4.0, s = S)
        val poses = BEATS.map { wander.at(it) }

        for (pose in poses) {
            abs(pose.x) shouldBeLessThanOrEqual Wander.FAR_X * S
            abs(pose.z) shouldBeLessThanOrEqual Wander.FAR_Z * S
            abs(pose.turn) shouldBeLessThanOrEqual Wander.TURN
        }

        poses.maxOf { abs(it.x) } shouldBeGreaterThan 0.6 * Wander.FAR_X * S
        poses.maxOf { abs(it.z) } shouldBeGreaterThan 0.6 * Wander.FAR_Z * S
        poses.maxOf { abs(it.turn) } shouldBeGreaterThan 0.6 * Wander.TURN
    }

    "the figure tumbles: from one step to the next it often turns back on its way, and it does not always" {
        val wander = Wander(seed = 4.0, s = S)
        // where it is as each step begins: there it has reached the spot of the step before
        val spots = (0 until 400).map { wander.at(1.0 - Wander.STEP / 2 + it * Wander.EVERY / 2) }
        val ways = spots.zipWithNext().map { (a, b) -> Pair(b.x - a.x, b.z - a.z) }
        val back = ways.zipWithNext().count { (a, b) -> a.first * b.first + a.second * b.second < 0 }

        withClue("of ${ways.size - 1} steps, those that turn back on the one before") {
            back.toDouble() shouldBeGreaterThan 0.3 * ways.size
            back.toDouble() shouldBeLessThan 0.9 * ways.size
        }
    }

    "the figure itself goes without a jump, also where one step's way ends and the next one's begins" {
        val wander = Wander(seed = 4.0, s = S)

        for ((a, b) in BEATS.zipWithNext()) {
            val p = wander.at(a)
            val q = wander.at(b)

            withClue("the figure from beat $a to $b") {
                // (a whole way is 0.14 at most to a side, and takes 40 of these moments)
                hypot(q.x - p.x, q.z - p.z) shouldBeLessThan 0.012 * S
                abs(q.turn - p.turn) shouldBeLessThan 0.012
            }
        }
    }

    "two figures go their own ways" {
        val a = Wander(seed = 4.0, s = S)
        val b = Wander(seed = 7.0, s = S)

        BEATS.maxOf { abs(a.at(it).x - b.at(it).x) } shouldBeGreaterThan 0.5 * Wander.FAR_X * S
    }

    "a foot that is not lifted stands still on the floor, while the figure moves and turns over it" {
        val wander = Wander(seed = 4.0, s = S)

        for (side in Side.entries) {
            var slid = 0.0
            var stood = 0

            for ((a, b) in BEATS.zipWithNext()) {
                val (x, z) = restOf(side)

                if (wander.foot(side, a, x, z).lift == 0.0 && wander.foot(side, b, x, z).lift == 0.0) {
                    val p = wander.onFloor(side, a)
                    val q = wander.onFloor(side, b)

                    slid = maxOf(slid, hypot(q.first - p.first, q.second - p.second))
                    stood++
                }
            }

            withClue("the $side foot stands most of the time") {
                stood.toDouble() shouldBeGreaterThan 0.7 * BEATS.size
            }

            withClue("how far the $side foot slides while it stands") {
                slid shouldBeLessThan 1e-9
            }
        }
    }

    "a step is one move without a jump, and the two feet never step at the same time" {
        val wander = Wander(seed = 4.0, s = S)
        // (a stepping foot goes some 0.015 in one of these moments at its quickest)
        val jump = 0.03 * S

        for ((a, b) in BEATS.zipWithNext()) {
            for (side in Side.entries) {
                val p = wander.onFloor(side, a)
                val q = wander.onFloor(side, b)

                withClue("the $side foot from beat $a to $b") {
                    hypot(q.first - p.first, q.second - p.second) shouldBeLessThan jump
                }
            }

            val lifted = Side.entries.count { side ->
                val (x, z) = restOf(side)

                wander.foot(side, a, x, z).lift > 0
            }

            withClue("feet in the air at beat $a") {
                (lifted <= 1) shouldBe true
            }
        }
    }

    "the feet do step: each is lifted, the right one about beat 1 of four and the left one about beat 3" {
        val wander = Wander(seed = 4.0, s = S)

        for ((side, on) in listOf(Side.R to 1.0, Side.L to 3.0)) {
            val (x, z) = restOf(side)
            val lifts = BEATS.map { it to wander.foot(side, it, x, z).lift }

            lifts.maxOf { it.second } shouldBeGreaterThan 0.3 * Wander.LIFT * S

            for ((beat, lift) in lifts) {
                if (lift > 0) {
                    withClue("the $side foot is in the air at beat $beat") {
                        abs((beat - on + 2) % 4 - 2) shouldBeLessThanOrEqual Wander.STEP / 2 + 1e-9
                    }
                }
            }
        }
    }

    "a pose's two ways undo each other" {
        val pose = WanderPose(x = 0.11, z = -0.07, turn = 0.3)
        val (x, z) = pose.out(x = 0.4, z = -0.2)
        val (bx, bz) = pose.into(x = x, z = z)

        bx shouldBe (0.4 plusOrMinus 1e-12)
        bz shouldBe (-0.2 plusOrMinus 1e-12)
    }
})
