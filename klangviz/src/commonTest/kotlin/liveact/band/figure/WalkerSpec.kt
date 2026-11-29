/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.peekandpoke.klang.viz.liveact.walk.TrackShape
import io.peekandpoke.klang.viz.liveact.walk.WalkTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

/** A body like the plain figure's, a little taller. */
private val BODY = WalkBody(
    s = 1.05,
    hipsPivot = Point3(0.0, 1.01, -0.01),
    hip = Point3(0.095, 0.95, 0.0),
    // half way down the leg: straight at rest
    knee = Point3(0.1, 0.52, 0.01),
    ankle = Point3(0.105, 0.09, 0.02),
    heelBack = 0.05,
    tipAhead = 0.17,
    ballAhead = 0.17,
    soleY = 0.0,
)

/** A straight walk along +z at [speed] (m/s), [cadence] strides a second, from the time 0. */
private class Straight(val speed: Double, val cadence: Double, val heading: Double = 0.0) : WalkCourse {
    override fun spotAt(t: Double) = FloorSpot(x = sin(heading) * speed * t, z = cos(heading) * speed * t, heading = heading)
    override fun phaseAt(t: Double) = cadence * t
    override fun timeAt(phase: Double) = phase / cadence
}

/** A circle of [radius] round the origin at [speed], [cadence] strides a second. */
private class Round(val radius: Double, val speed: Double, val cadence: Double) : WalkCourse {
    override fun spotAt(t: Double): FloorSpot {
        val a = speed * t / radius

        return FloorSpot(x = radius * sin(a), z = radius * cos(a), heading = a + PI / 2)
    }

    override fun phaseAt(t: Double) = cadence * t
    override fun timeAt(phase: Double) = phase / cadence
}

private val COURSES = listOf(
    "slow" to Straight(speed = 0.4, cadence = 0.6),
    "plain" to Straight(speed = 1.2, cadence = 0.9),
    "fast" to Straight(speed = 1.8, cadence = 1.0),
    "turned" to Straight(speed = 1.0, cadence = 0.85, heading = 2.1),
    "round" to Round(radius = 1.5, speed = 1.0, cadence = 0.85),
)

private val TIMES = (0 until 3000).map { 2.0 + it * 0.002 }

/** The sole's heel and tip under [foot], in the world, as its pitch and yaw have them. */
private fun soleOf(foot: FootPose): List<Point3> {
    val h = BODY.ankle.y - BODY.soleY

    return listOf(-BODY.heelBack, BODY.tipAhead).map { along ->
        val a = along * cos(foot.pitch) + h * sin(foot.pitch)
        val up = along * sin(foot.pitch) - h * cos(foot.pitch)

        Point3(x = foot.ankle.x + sin(foot.yaw) * a, y = foot.ankle.y + up, z = foot.ankle.z + cos(foot.yaw) * a)
    }
}

private fun distance(a: Point3, b: Point3) = hypot(hypot(a.x - b.x, a.y - b.y), a.z - b.z)

/** The points of the sole that touch the floor, from the drawn foot itself (its ankle, yaw and pitch). */
private fun touching(foot: FootPose): List<Point3> {
    val (heel, tip) = soleOf(foot)

    return when (foot.hold) {
        Hold.Heel -> listOf(heel)
        Hold.Ball -> listOf(tip)
        Hold.Sole -> listOf(heel, tip)
        null -> emptyList()
    }
}

/**
 * Over [times] on [course], for both feet of [walker]: while a foot holds the same point of its sole in the same step,
 * that point (as the drawn foot has it) stays where it is, on the floor; and the model's [FootPose.planted] is it.
 */
private fun noSlide(walker: Walker, course: WalkCourse, times: List<Double>, name: String) {
    for (side in Side.entries) {
        var held: Pair<Any, List<Point3>>? = null

        for (t in times) {
            val foot = walker.footAt(course, side, t)
            val points = touching(foot)
            val which = Pair(floor(course.phaseAt(t) - Walker.landsAt(side)).toInt(), foot.hold)
            val before = held

            withClue("$name $side at $t") {
                for (point in points) {
                    point.y shouldBe (BODY.soleY plusOrMinus 1e-9)
                }

                if (foot.hold == Hold.Heel || foot.hold == Hold.Ball) {
                    distance(points.single(), foot.planted!!) shouldBeLessThan 1e-9
                }

                if (before != null && before.first == which) {
                    for ((now, was) in points.zip(before.second)) {
                        distance(now, was) shouldBeLessThan 1e-9
                    }
                }
            }

            held = if (points.isEmpty()) null else Pair(which, points)
        }
    }
}

class WalkerSpec : StringSpec({

    val walker = Walker(body = BODY)

    "a foot on the floor does not slide: the point of the sole that touches stays where it touched, on the floor" {
        for ((name, course) in COURSES) {
            noSlide(walker = walker, course = course, times = TIMES, name = name)
        }
    }

    "the flat foot stays put from the heel's roll to the ball's: the ankle does not move while the sole lies flat" {
        for ((name, course) in COURSES) {
            var flatAnkle: Point3? = null

            for (t in TIMES) {
                val foot = walker.footAt(course, Side.L, t)
                val before = flatAnkle

                if (foot.planted != null && foot.pitch == 0.0) {
                    if (before != null && distance(before, foot.ankle) < 0.05) {
                        withClue("$name at $t") { distance(before, foot.ankle) shouldBeLessThan 1e-9 }
                    }

                    flatAnkle = foot.ankle
                }
            }
        }
    }

    "no sole goes below the floor, on the floor or in the air" {
        for ((name, course) in COURSES) {
            for (side in Side.entries) {
                for (t in TIMES) {
                    for (point in soleOf(walker.footAt(course, side, t))) {
                        withClue("$name $side at $t") { point.y shouldBeGreaterThanOrEqual BODY.soleY - 1e-9 }
                    }
                }
            }
        }
    }

    "on the floor the sole touches it: its lowest point is on the floor, not above it" {
        for ((name, course) in COURSES) {
            for (t in TIMES) {
                val foot = walker.footAt(course, Side.R, t)

                if (foot.planted != null) {
                    withClue("$name at $t") { soleOf(foot).minOf { it.y } shouldBe (BODY.soleY plusOrMinus 1e-9) }
                }
            }
        }
    }

    "in mid swing the foot clears the floor" {
        val course = Straight(speed = 1.2, cadence = 0.9)
        val mid = walker.style.stance + (1 - walker.style.stance) / 2
        val t = course.timeAt(3 + mid)

        soleOf(walker.footAt(course, Side.L, t)).minOf { it.y } shouldBeGreaterThan 0.02 * BODY.s
    }

    "in the air the foot is lifted: in mid swing the ankle is well above the line between the ends of its swing" {
        val course = Straight(speed = 1.2, cadence = 0.9)
        val st = walker.style.stance
        val left = walker.footAt(course, Side.L, course.timeAt(3 + st + 1e-6)).ankle.y
        val mid = walker.footAt(course, Side.L, course.timeAt(3 + st + (1 - st) / 2)).ankle.y
        val lands = walker.footAt(course, Side.L, course.timeAt(4 - 1e-6)).ankle.y

        mid shouldBeGreaterThan (left + lands) / 2 + 0.8 * walker.style.lift * BODY.s
    }

    "the feet step as far as the figure goes: one stride a cycle" {
        for ((speed, cadence) in listOf(0.5 to 0.6, 1.2 to 0.9, 1.8 to 1.0)) {
            val course = Straight(speed = speed, cadence = cadence)

            for (k in 2..6) {
                val a = walker.plantOf(course, Side.L, k)
                val b = walker.plantOf(course, Side.L, k + 1)

                hypot(b.x - a.x, b.z - a.z) shouldBe ((speed / cadence) plusOrMinus 1e-9)
            }
        }
    }

    "the feet land either side of the way, the left one on the left" {
        val course = Straight(speed = 1.2, cadence = 0.9)

        walker.plantOf(course, Side.L, 3).x shouldBe ((walker.style.width * BODY.s) plusOrMinus 1e-9)
        walker.plantOf(course, Side.R, 3).x shouldBe ((-walker.style.width * BODY.s) plusOrMinus 1e-9)
    }

    "a figure that stands takes no steps: its feet stay flat where they are and its hips come down only for its knees" {
        val still = Straight(speed = 0.0, cadence = 0.9)
        // as far as the knees' bend takes the hips down from a straight leg, and a quarter of the rounding where the
        // two legs ask alike
        val bent = BODY.reach - walker.reach + Walker.ROUND * BODY.s / 4 + Walker.MARGIN * BODY.s

        for (t in TIMES) {
            val pose = walker.at(still, t)

            for ((side, foot) in pose.feet) {
                withClue("$side at $t") {
                    foot.pitch shouldBe (0.0 plusOrMinus 1e-12)
                    foot.ankle.y shouldBe (BODY.ankle.y plusOrMinus 1e-12)
                    abs(foot.ankle.x - side.sign * walker.style.width * BODY.s) shouldBeLessThan 1e-9
                }
            }

            pose.going shouldBe (0.0 plusOrMinus 1e-12)
            // the feet stand a little nearer each other than at rest: the hips come down a hair more for it, no more
            pose.hips.lower shouldBe (bent plusOrMinus 0.002)
        }
    }

    "the hips come down so that both legs reach their feet, and only as far as they have to" {
        for ((name, course) in COURSES) {
            var lowest = 0.0

            for (t in TIMES) {
                val pose = walker.at(course, t)
                val spot = course.spotAt(t)

                for ((side, foot) in pose.feet) {
                    // the hip joint as the rig puts it: turned about the pelvis (the up axis, then the axis ahead),
                    // swayed, lowered, then into the world
                    val o = BODY.hipsPivot
                    val d = doubleArrayOf(side.sign * BODY.hip.x - o.x, BODY.hip.y - o.y, BODY.hip.z - o.z)
                    val yaw = pose.hips.yaw
                    val roll = pose.hips.roll
                    val turned = doubleArrayOf(d[0] * cos(yaw) + d[2] * sin(yaw), d[1], -d[0] * sin(yaw) + d[2] * cos(yaw))
                    val tilted = doubleArrayOf(
                        turned[0] * cos(roll) - turned[1] * sin(roll),
                        turned[0] * sin(roll) + turned[1] * cos(roll),
                        turned[2],
                    )
                    val x = o.x + tilted[0] + pose.hips.sway
                    val z = o.z + tilted[2]
                    val hip = Point3(
                        x = spot.x + cos(spot.heading) * x + sin(spot.heading) * z,
                        y = o.y + tilted[1] - pose.hips.lower,
                        z = spot.z - sin(spot.heading) * x + cos(spot.heading) * z,
                    )

                    withClue("$name $side at $t") { distance(hip, foot.ankle) shouldBeLessThanOrEqual walker.reach + 1e-9 }
                }

                lowest = maxOf(lowest, pose.hips.lower)
            }

            withClue(name) {
                lowest shouldBeGreaterThan 0.005
                // a plain walk's hips come down a few centimetres below the knees' own bend, not more (the fast one's
                // long steps ask more; the smoothing about each leg's turn about a centimetre)
                if (name == "plain") {
                    lowest shouldBeLessThan BODY.reach - walker.reach + Walker.ROUND * BODY.s / 4 + 0.08 * BODY.s
                }
            }
        }
    }

    "the hips are lowest with both feet on the floor and highest over one leg" {
        val course = Straight(speed = 1.2, cadence = 0.9)
        // both feet down just after the left heel lands; the right one alone mid way through its stance
        val both = walker.at(course, course.timeAt(4.02)).hips.lower
        val one = walker.at(course, course.timeAt(4.5 + 0.3 * walker.style.stance)).hips.lower

        both shouldBeGreaterThan one
    }

    "the foot rolls: toes up as the heel lands, flat, heel up as it leaves" {
        val course = Straight(speed = 1.2, cadence = 0.9)
        val st = walker.style.stance

        walker.footAt(course, Side.L, course.timeAt(3.001)).pitch shouldBeGreaterThan 0.1
        walker.footAt(course, Side.L, course.timeAt(3 + 0.3 * st)).pitch shouldBe 0.0
        walker.footAt(course, Side.L, course.timeAt(3 + 0.99 * st)).pitch shouldBeLessThan -0.2
    }

    "the toes turn out: the left foot's to the figure's left, the right one's to its right" {
        val course = Straight(speed = 1.2, cadence = 0.9)

        walker.plantOf(course, Side.L, 3).heading shouldBeGreaterThan 0.0
        walker.plantOf(course, Side.R, 3).heading shouldBeLessThan 0.0
    }

    "a figure that stops in mid step puts its foot down: a stride later both feet stand flat and still" {
        val track = WalkTrack(TrackShape.Track)

        track.change(t = 0.0, speed = 1.0, cadence = 0.9)
        // the left foot in mid swing: phase 3.8
        track.change(t = 3.8 / 0.9, speed = 0.0, cadence = 0.0)

        val later = (3.8 + 1.5) / 0.9

        for (t in listOf(later, later + 0.37, later + 2.0)) {
            for ((side, foot) in walker.at(track, t).feet) {
                withClue("$side at $t") {
                    foot.pitch shouldBe (0.0 plusOrMinus 1e-9)
                    foot.ankle.y shouldBe (BODY.ankle.y plusOrMinus 1e-9)
                    foot.planted shouldNotBe null
                }
            }
        }

        val a = walker.footAt(track, Side.L, later).ankle
        val b = walker.footAt(track, Side.L, later + 2.0).ankle

        distance(a, b) shouldBeLessThan 1e-9
    }

    "changes made as soon as the walk allows never move what was shown, even one made while another waits" {
        // the changes, each made at its time as the page makes them: to take effect as soon as allowed
        // (the second made while the first, a much slower one, still waits: it is counted with its own cadence; made
        // while the right foot rolls over its ball, which looks farthest ahead; the slow steps short, so their roll
        // is not full and shows any change)
        val changes = mapOf(300 to Pair(0.1, 0.25), 440 to Pair(1.7, 1.1), 1000 to Pair(1.2, 0.9), 1500 to Pair(0.0, 0.0))
        // fast, then very slow, and fast again while the slow one waits
        val sudden = mapOf(300 to Pair(0.15, 0.18), 320 to Pair(1.7, 1.1), 1000 to Pair(0.0, 0.0))

        // the plain style, and the page's sliders at their ends where the heel rises earliest (the ball's roll, which
        // looks farthest ahead, longest)
        for ((style, start, made) in listOf(
            Triple(WalkStyle(), Pair(1.0, 0.9), changes),
            Triple(WalkStyle(heelOff = 0.2, stance = 0.5), Pair(1.0, 0.9), changes),
            Triple(WalkStyle(heelOff = 0.2, stance = 0.5), Pair(1.4, 1.2), sudden),
        )) {
            val track = WalkTrack(TrackShape.Circle)
            val shown = mutableListOf<Pair<Double, WalkPose>>()
            val live = Walker(body = BODY, style = style)

            track.change(t = 0.0, speed = start.first, cadence = start.second)

            for (i in 0..2000) {
                val t = i * 0.01

                made[i]?.let { (speed, cadence) ->
                    track.change(t = Walker.safeFrom(style = style, course = track, t = t), speed = speed, cadence = cadence)
                }

                shown.add(Pair(t, live.at(track, t)))
            }

            // asked again by a walker that has asked nothing before (one remembers what it has asked)
            val fresh = Walker(body = BODY, style = style)

            for ((t, pose) in shown) {
                withClue("${style.heelOff} ${start.second} at $t") { fresh.at(track, t) shouldBe pose }
            }

            noSlide(walker = live, course = track, times = (0..10000).map { it * 0.002 }, name = "changing")
        }
    }

    "a figure that stands from the start and then sets off moves nothing shown before it was told to" {
        val track = WalkTrack(TrackShape.Circle)
        val shown = mutableListOf<Pair<Double, WalkPose>>()

        for (i in 0..800) {
            val t = i * 0.01

            if (i == 300) {
                track.change(t = Walker.safeFrom(style = walker.style, course = track, t = t), speed = 1.0, cadence = 0.78)
            }

            shown.add(Pair(t, walker.at(track, t)))
        }

        // asked again by a walker that has asked nothing before (one remembers what it has asked)
        val fresh = Walker(body = BODY)

        for ((t, pose) in shown) {
            withClue("at $t") { fresh.at(track, t) shouldBe pose }
        }

        noSlide(walker = walker, course = track, times = (0..4000).map { it * 0.002 }, name = "setting off")
        // and it did set off, soon after it was told to
        track.farAt(8.0) shouldBeGreaterThan 2.0
    }

    "the knees never go straight: each leg reaches its foot with the knee bent at least as far as the sneak says" {
        for (sneak in listOf(0.1, WalkStyle.HUMAN, 0.6, 1.0)) {
            val bent = Walker(body = BODY, style = WalkStyle(sneak = sneak))
            val most = bent.reach

            // the reach of a knee bent so far, from the thigh and the shin
            most shouldBeLessThan BODY.reach - 1e-4

            for ((name, course) in COURSES) {
                for (t in TIMES.filterIndexed { i, _ -> i % 7 == 0 }) {
                    val pose = bent.at(course, t)

                    for ((side, foot) in pose.feet) {
                        val hip = bent.hipOf(side = side, motion = pose.hips)
                        val spot = course.spotAt(t)
                        val x = spot.x + cos(spot.heading) * hip.x + sin(spot.heading) * hip.z
                        val z = spot.z - sin(spot.heading) * hip.x + cos(spot.heading) * hip.z
                        val world = Point3(x = x, y = hip.y - pose.hips.lower, z = z)

                        withClue("$sneak $name $side at $t") { distance(world, foot.ankle) shouldBeLessThanOrEqual most + 1e-9 }
                    }
                }
            }
        }
    }

    "a stork walks on straight legs, a cat low on bent ones, a person between" {
        val course = Straight(speed = 1.2, cadence = 0.9)
        val t = course.timeAt(4.5 + 0.3 * walker.style.stance)

        fun lower(sneak: Double) = Walker(body = BODY, style = WalkStyle(sneak = sneak)).at(course, t).hips.lower

        val stork = lower(0.0)
        val person = lower(WalkStyle.HUMAN)
        val cat = lower(1.0)

        Walker(body = BODY, style = WalkStyle(sneak = 0.0)).reach shouldBe (BODY.reach plusOrMinus 1e-9)
        // a knee bent 12 degrees: about half a centimetre lower than on a straight leg
        person shouldBeGreaterThan stork + 0.003
        cat shouldBeGreaterThan person + 0.05
        // a sneak of no number walks as a person
        WalkStyle(sneak = Double.NaN).kneeBend shouldBe WalkStyle(sneak = WalkStyle.HUMAN).kneeBend
    }

    "a walker asked about another course forgets what it asked about the first" {
        val first = Straight(speed = 1.2, cadence = 0.9)
        val second = Straight(speed = 0.6, cadence = 0.7, heading = 1.0)
        val asked = Walker(body = BODY)
        val fresh = Walker(body = BODY)

        for (t in TIMES.take(200)) {
            asked.at(first, t)
        }

        for (t in TIMES.take(200)) {
            withClue("at $t") { asked.at(second, t) shouldBe fresh.at(second, t) }
        }
    }
})
