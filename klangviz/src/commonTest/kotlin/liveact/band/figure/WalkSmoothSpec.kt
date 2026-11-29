/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** A body like the plain figure's, its knee half way down the leg, and its arm. */
private val BODY = WalkBody(
    s = 1.05,
    hipsPivot = Point3(0.0, 1.01, -0.01),
    hip = Point3(0.095, 0.95, 0.0),
    knee = Point3(0.1, 0.52, 0.01),
    ankle = Point3(0.105, 0.09, 0.02),
    heelBack = 0.05,
    tipAhead = 0.17,
    ballAhead = 0.17,
    soleY = 0.0,
)
private val ARM = WalkArm(shoulder = Point3(0.19, 1.42, -0.02), upper = 0.3, fore = 0.26)

/** A walk along a circle of [radius] (or straight, where infinite) at [speed] (m/s), [cadence] strides a second. */
private class Way(val speed: Double, val cadence: Double, val radius: Double = Double.POSITIVE_INFINITY) : WalkCourse {
    override fun spotAt(t: Double): FloorSpot {
        if (radius.isInfinite()) {
            return FloorSpot(x = 0.0, z = speed * t, heading = 0.0)
        }

        val a = speed * t / radius

        return FloorSpot(x = radius * sin(a), z = radius * cos(a), heading = a + PI / 2)
    }

    override fun phaseAt(t: Double) = cadence * t
    override fun timeAt(phase: Double) = phase / cadence
}

private fun sub(a: Point3, b: Point3) = Point3(a.x - b.x, a.y - b.y, a.z - b.z)
private fun len(a: Point3) = hypot(hypot(a.x, a.y), a.z)
private fun along(a: Point3, d: Point3, k: Double) = Point3(a.x + d.x * k, a.y + d.y * k, a.z + d.z * k)

/** The middle joint (knee, elbow) of two bones [a] and [b] long from [from] reaching [to], bent toward [pole]. */
private fun middle(from: Point3, to: Point3, a: Double, b: Double, pole: Point3): Point3 {
    val span = sub(to, from)
    val d = len(span).coerceIn(1e-6, (a + b) * 0.999)
    val dir = along(Point3(0.0, 0.0, 0.0), span, 1 / len(span))
    val cosA = (a * a + d * d - b * b) / (2 * a * d)
    val sinA = sqrt(max(0.0, 1 - cosA * cosA))
    val p = along(pole, dir, -(pole.x * dir.x + pole.y * dir.y + pole.z * dir.z))

    return along(along(from, dir, a * cosA), p, a * sinA / len(p))
}

/** Every joint of a walk of [style] on [course] at [t]: the hips, knees, ankles, heels, toe tips, elbows, wrists. */
private fun jointsAt(walker: Walker, style: WalkStyle, course: WalkCourse, t: Double): Map<String, Point3> {
    val pose = walker.at(course, t)
    val spot = course.spotAt(t)
    val ahead = Point3(sin(spot.heading), 0.0, cos(spot.heading))
    val joints = LinkedHashMap<String, Point3>()

    fun world(p: Point3) = Point3(
        x = spot.x + cos(spot.heading) * p.x + sin(spot.heading) * p.z,
        y = p.y - pose.hips.lower,
        z = spot.z - sin(spot.heading) * p.x + cos(spot.heading) * p.z,
    )

    for (side in Side.entries) {
        val foot = pose.feet.getValue(side)
        val hip = world(walker.hipOf(side, pose.hips))
        val h = BODY.ankle.y - BODY.soleY

        fun sole(at: Double): Point3 {
            val a = at * cos(foot.pitch) + h * sin(foot.pitch)
            val up = at * sin(foot.pitch) - h * cos(foot.pitch)

            return Point3(foot.ankle.x + sin(foot.yaw) * a, foot.ankle.y + up, foot.ankle.z + cos(foot.yaw) * a)
        }

        val thigh = len(sub(BODY.hip, BODY.knee))
        val shin = len(sub(BODY.knee, BODY.ankle))
        // the shoulder comes down with the hips, and the arm reaches from it (as the bench reaches from the shoulder
        // where it is; the hips' sway and turn left out here)
        val shoulder = world(Point3(side.sign * ARM.shoulder.x, ARM.shoulder.y, ARM.shoulder.z))
        val wrist = world(ARM.wristAt(side = side, swing = pose.swing, style = style))

        joints["hip $side"] = hip
        joints["knee $side"] = middle(from = hip, to = foot.ankle, a = thigh, b = shin, pole = ahead)
        joints["ankle $side"] = foot.ankle
        joints["heel $side"] = sole(-BODY.heelBack)
        joints["tip $side"] = sole(BODY.tipAhead)
        joints["wrist $side"] = wrist
        joints["elbow $side"] =
            middle(from = shoulder, to = wrist, a = ARM.upper, b = ARM.fore, pole = along(Point3(0.0, 0.0, 0.0), ahead, -1.0))
    }

    return joints
}

class WalkSmoothSpec : StringSpec({

    "no joint snaps: no joint's speed jumps, at any frame rate" {
        // (the maintainer, 2026-11-29: the leg behind "snaps", the foot ahead "falls" to the floor, "measure how fast
        // each joint moves through space"). A snap is a speed that jumps: seen at a finer frame rate its acceleration
        // grows as the frames shorten, where a smooth move's stays what it is. So each stretch of the walk (a 24th of a
        // second) is seen at 240 frames a second and at eight times that; the finer may show at most 2.5 times as much.
        // Before (2026-11-29) the knees and the ankles showed 13 to 15 times as much, at some 50 m/s²: where one leg took
        // over the hips from the other, and as the feet left and touched the floor. A joint all but still is left out.
        for (style in listOf(WalkStyle(sneak = 0.15, elbows = 0.1), WalkStyle(), WalkStyle(sneak = 0.6, elbows = 0.6))) {
            val walker = Walker(body = BODY, style = style)

            for ((name, course) in WALKS) {
                val frames = (0..FINE * COARSE_FRAMES).map { jointsAt(walker, style, course, 4.0 + it * DT / FINE) }

                for (joint in frames.first().keys) {
                    val fine = frames.map { it.getValue(joint) }
                    val coarse = fine.filterIndexed { i, _ -> i % FINE == 0 }
                    val fineAcc = accelerations(fine, DT / FINE)
                    val coarseAcc = accelerations(coarse, DT)

                    // (an acceleration's index i is the frame i + 1's: the fine ones of a stretch are those between its
                    // first and last coarse frames; the coarse look a frame wider either way, as it sees a quick turn
                    // only where its frames fall)
                    for (w in 1 until COARSE_FRAMES / STRETCH - 1) {
                        val seen = coarseAcc.subList(w * STRETCH - 1, (w + 1) * STRETCH + 2).max()
                        val finer = fineAcc.subList((w * STRETCH + 1) * FINE - 1, ((w + 1) * STRETCH + 1) * FINE - 1).max()

                        withClue("${style.sneak} $name $joint at ${4.0 + w * STRETCH * DT}") {
                            finer shouldBeLessThan GROWS * max(seen, STILL)
                        }
                    }
                }
            }
        }
    }

    "the hips go up and down as a body does: they never turn sharply, at a plain walk or a fast one" {
        // (a quick turn of a frame or two looks as a jolt as a jump does: where the leg holding the hips down changed,
        // they turned at some 40 m/s² at a plain walk and 100 at a fast one; smoothed, about 9 and 15, as they still
        // go up and down some 2.5 and 5 centimetres)
        for ((course, most) in listOf(Way(speed = 1.0, cadence = 0.9) to 12.0, Way(speed = 1.5, cadence = 1.0) to 20.0)) {
            for (sneak in listOf(0.15, WalkStyle.HUMAN, 0.6)) {
                val walker = Walker(body = BODY, style = WalkStyle(sneak = sneak))
                val lower = (0..2 * 240).map { walker.at(course, 4.0 + it * DT).hips.lower }

                for (i in 1 until lower.size - 1) {
                    withClue("${course.speed} m/s, sneak $sneak, at ${4.0 + i * DT}") {
                        abs(lower[i + 1] - 2 * lower[i] + lower[i - 1]) / (DT * DT) shouldBeLessThan most
                    }
                }

                // and they still go up and down
                withClue("${course.speed} m/s, sneak $sneak") { lower.max() - lower.min() shouldBeGreaterThan 0.015 }
            }
        }
    }
})

/** The walks: slow, plain, fast, and round a circle. */
private val WALKS = listOf(
    "slow" to Way(speed = 0.5, cadence = 0.7),
    "plain" to Way(speed = 1.0, cadence = 0.9),
    "fast" to Way(speed = 1.5, cadence = 1.0),
    "round" to Way(speed = 1.0, cadence = 0.85, radius = 1.5),
)

/** A frame at 240 a second, and how many of them are looked at (two seconds). */
private const val DT = 1.0 / 240
private const val COARSE_FRAMES = 480

/** How many times finer the finer look is. */
private const val FINE = 8

/** How many frames a stretch is. */
private const val STRETCH = 10

/** How much more acceleration the finer look may show (a jump shows [FINE] times as much). */
private const val GROWS = 2.5

/** Below this acceleration, in m/s², a joint counts as all but still: a jump there is less than a centimetre a second. */
private const val STILL = 5.0

/** How much a joint's velocity changes from each frame to the next, over the frame's time: its acceleration. */
private fun accelerations(at: List<Point3>, dt: Double): List<Double> {
    val velocity = (1 until at.size).map { along(Point3(0.0, 0.0, 0.0), sub(at[it], at[it - 1]), 1 / dt) }

    return (1 until velocity.size).map { len(sub(velocity[it], velocity[it - 1])) / dt }
}
