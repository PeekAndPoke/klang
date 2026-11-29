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
import kotlin.math.round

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

        withClue("one step never takes the figure from one end of its place to the other: half of that at most") {
            ways.maxOf { abs(it.first) } shouldBeLessThanOrEqual Wander.FAR_X * S + 1e-12
            ways.maxOf { abs(it.second) } shouldBeLessThanOrEqual Wander.FAR_Z * S + 1e-12
        }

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
                // (a whole way is 0.06 at most to a side, and takes 40 of these moments)
                hypot(q.x - p.x, q.z - p.z) shouldBeLessThan 0.006 * S
                abs(q.turn - p.turn) shouldBeLessThan 0.004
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

            lifts.maxOf { it.second } shouldBeGreaterThan 0.6 * Wander.LIFT * S

            for ((beat, lift) in lifts) {
                if (lift > 0) {
                    withClue("the $side foot is in the air at beat $beat") {
                        abs((beat - on + 2) % 4 - 2) shouldBeLessThanOrEqual Wander.STEP / 2 + 1e-9
                    }
                }
            }
        }
    }

    "every step has its own height: some hardly leave the floor, some come up all the way, and one step keeps its height" {
        val wander = Wander(seed = 4.0, s = S)

        for ((side, on) in listOf(Side.R to 1.0, Side.L to 3.0)) {
            val springs = (0 until 200).map { wander.spring(side = side, beat = on + it * Wander.EVERY) }

            springs.min() shouldBeLessThan 0.3
            springs.max() shouldBeGreaterThan 0.85
            springs.min() shouldBeGreaterThan Wander.SPRING_LEAST - 1e-9
            springs.max() shouldBeLessThanOrEqual 1.0

            for (step in 0 until 200) {
                val middle = on + step * Wander.EVERY

                wander.spring(side = side, beat = middle - 1.9) shouldBe springs[step]
                wander.spring(side = side, beat = middle + 1.9) shouldBe springs[step]
            }

            // and the foot's lift goes by it: the highest point of each step, against the highest of all
            val (x, z) = restOf(side)
            val peaks = (0 until 200).map { wander.foot(side, on + it * Wander.EVERY, x, z).lift }

            for (step in 0 until 200) {
                withClue("the $side foot's step $step comes up no higher than its own height") {
                    peaks[step] shouldBeLessThanOrEqual Wander.LIFT * S * springs[step] + 1e-12
                }
            }

            withClue("the $side foot's highest step") {
                peaks.max() shouldBeGreaterThan 0.6 * Wander.LIFT * S
            }
        }
    }

    "at a rest the figure has arrived and both feet stand; a rest is never before the beat asked from, and two beats on at most" {
        val wander = Wander(seed = 4.0, s = S)

        for (beat in BEATS) {
            val rest = Wander.restFrom(beat)

            (rest >= beat - 1e-8) shouldBe true
            (rest - beat) shouldBeLessThanOrEqual Wander.EVERY / 2

            for (side in Side.entries) {
                val (x, z) = restOf(side)

                wander.foot(side, rest, x, z).lift shouldBe (0.0 plusOrMinus 1e-9)
            }

            // (arrived: it hardly moves just before)
            hypot(wander.at(rest).x - wander.at(rest - 0.01).x, wander.at(rest).z - wander.at(rest - 0.01).z) shouldBeLessThan 1e-4
        }
    }

    "one who plays wanders by the show's beat; one who stops makes the step and stands; playing again, they go on from there" {
        val clock = WanderClock()
        val frame = 0.03
        var beat = 10.0
        var at = clock.at(beat = beat, busy = true)

        fun run(beats: Double, busy: Boolean, each: (Double, Double) -> Unit) {
            val until = beat + beats

            while (beat < until) {
                val before = at

                beat += frame
                at = clock.at(beat = beat, busy = busy)

                withClue("the wander's beat never goes back and never leaps, at the show's beat $beat") {
                    (at >= before) shouldBe true
                    (at - before) shouldBeLessThanOrEqual frame + 1e-9
                }

                each(beat, at)
            }
        }

        run(beats = 7.3, busy = true) { show, wander -> wander shouldBe (show plusOrMinus 1e-9) }

        val stopped = at
        val rest = Wander.restFrom(stopped)

        run(beats = 9.0, busy = false) { _, wander -> wander shouldBeLessThanOrEqual rest }

        withClue("it stands at the rest that followed") {
            at shouldBe (rest plusOrMinus 1e-9)
            (rest > stopped) shouldBe true
        }

        var moved = false

        run(beats = 6.0, busy = true) { show, wander ->
            if (wander > rest + 1e-9) {
                moved = true

                withClue("going again, the show's beat is whole bars ahead: the feet keep their beats") {
                    val ahead = (show - wander) / Wander.EVERY

                    abs(ahead - round(ahead)) shouldBeLessThan 1e-6
                    (ahead > 0.5) shouldBe true
                }
            }
        }

        moved shouldBe true
    }

    "where the show's beat leaps (the next song counts anew), the figure does not: it makes its step, stands, and goes on" {
        val frame = 0.03

        // (from the middle of a step, from between two steps, and from a rest she stands at after a pause of three
        // beats; to a beat before the next song's start)
        for ((from, paused) in listOf(401.0 to false, 402.3 to false, 402.3 to true)) {
            val clock = WanderClock()
            var beat = 380.0
            var at = clock.at(beat = beat, busy = true)

            while (beat < from) {
                beat += frame
                at = clock.at(beat = beat, busy = true)
            }

            if (paused) {
                val until = beat + 3.0

                while (beat < until) {
                    beat += frame
                    at = clock.at(beat = beat, busy = false)
                }

                withClue("she stands at a rest before the leap") {
                    at shouldBe (Wander.restFrom(at) plusOrMinus 1e-9)
                }
            }

            val was = at

            beat = -8.0
            at = clock.at(beat = beat, busy = true)

            withClue("at the leap from beat $from") {
                at shouldBe was
            }

            var moved = false
            val rest = Wander.restFrom(was)
            val leapt = beat

            while (beat < 4.0) {
                val before = at

                beat += frame
                at = clock.at(beat = beat, busy = true)

                // the step under way is made at once, not held in the air until the beat comes round: from the
                // second frame after the leap it goes on, and it stands at the rest within the step's own time
                if (was < rest - 1e-6 && beat - leapt > 2 * frame && beat - leapt < 3 * frame) {
                    withClue("the step under way goes on at once after the leap from beat $from") {
                        (at > was) shouldBe true
                    }
                }

                if (was < rest - 1e-6 && beat - leapt > (rest - was) + 3 * frame && beat - leapt < (rest - was) + 4 * frame) {
                    withClue("the step under way is made after the leap from beat $from") {
                        (at >= rest - 1e-9) shouldBe true
                    }
                }

                withClue("after the leap from beat $from, at the show's beat $beat") {
                    (at >= before) shouldBe true
                    (at - before) shouldBeLessThanOrEqual frame + 1e-9
                }

                if (at > Wander.restFrom(was) + 1e-9) {
                    moved = true
                }
            }

            withClue("after the leap from beat $from it goes again, whole bars off the show's beat") {
                val ahead = (beat - at) / Wander.EVERY

                moved shouldBe true
                abs(ahead - round(ahead)) shouldBeLessThan 1e-6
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
