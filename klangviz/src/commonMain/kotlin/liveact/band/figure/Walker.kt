/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** A place on the floor (x, z, in the world) and the way a figure faces there ([heading]: 0 along +z, as `rotation.y`). */
data class FloorSpot(val x: Double, val z: Double, val heading: Double)

/** A point in the world: x, y up, z. */
data class Point3(val x: Double, val y: Double, val z: Double)

/**
 * Where a walk goes and when its steps fall (KLANG-00500). [spotAt]: where the figure's root is at a time (seconds)
 * and which way it faces; [phaseAt]: the steps' phase then, in strides (the left foot lands at every whole number,
 * the right one half a stride later), rising with the time; [timeAt]: the time of a phase, the inverse. Both are
 * asked for times a little before and after the one walked, up to a stride: a foot lands where the figure will be.
 */
interface WalkCourse {
    fun spotAt(t: Double): FloorSpot
    fun phaseAt(t: Double): Double
    fun timeAt(phase: Double): Double
}

/**
 * A figure's legs and feet as a walk needs them, in metres, in its own space at rest (x to its left, y up, z ahead),
 * for the left side (the right is its mirror). [s]: the figure's size (the rig's); [hipsPivot]: where the hips' bone
 * starts (what the hips turn about); [hip]: the left hip joint; [ankle]: the left ankle joint; [heelBack] and
 * [tipAhead]: how far the sole reaches behind the ankle and ahead of it, along the foot; [ballAhead]: where the foot
 * rolls over (a rigid shoe: its tip; one that bends: its ball); [soleY]: the sole's height at rest (where the floor
 * is under it).
 */
data class WalkBody(
    val s: Double,
    val hipsPivot: Point3,
    val hip: Point3,
    val ankle: Point3,
    val heelBack: Double,
    val tipAhead: Double,
    val ballAhead: Double,
    val soleY: Double,
) {
    /** From the hip joint to the ankle joint at rest: as far as a leg reaches here. */
    val reach: Double get() = hypot(hypot(hip.x - ankle.x, hip.y - ankle.y), hip.z - ankle.z)
}

/**
 * How a walk looks, all of it to tune by eye (the test page `/dev/walk`); lengths in the figure's size `s`, angles in
 * radians. Defaults from the gait literature where it has a number (KLANG-00500, to verify), else first guesses.
 *
 * [stance]: the share of a stride a foot is on the floor (about 0.6); [flatAt]: where in its stance the heel's roll
 * ends and the sole lies flat; [heelOff]: where the heel begins to rise; [strike]: the foot's pitch, toes up, as the
 * heel lands; [push]: its pitch, heel up, as the toes leave; [lift]: how high the ankle rises over its two ends in
 * mid swing; [fullStride]: the stride at which [strike], [push] and [lift] are full (shorter steps roll less: a
 * figure that hardly moves hardly lifts its feet); [width]: how far each foot lands from the walk's middle line;
 * [toeOut]: how far the toes turn out, over the foot's own turn at rest; [plantAt]: where in its stance the body
 * passes over a foot (the foot lands so that the figure is over it then); [hips]: how much the hips move (see
 * [HipMotion], [Gait]).
 */
data class WalkStyle(
    val stance: Double = 0.6,
    val flatAt: Double = 0.12,
    val heelOff: Double = 0.55,
    val strike: Double = 0.30,
    val push: Double = 0.50,
    val lift: Double = 0.055,
    val fullStride: Double = 1.1,
    val width: Double = 0.07,
    val toeOut: Double = 0.10,
    val plantAt: Double = 0.45,
    val hips: Double = 1.0,
)

/** Which point of a sole is held on the floor: the heel (rolling down onto it), the whole sole, the ball. */
enum class Hold { Heel, Sole, Ball }

/**
 * Where one foot is: its ankle joint ([ankle], world), which way it points ([yaw], as a heading) and its pitch
 * ([pitch]: toes up positive, the sole level at 0). [planted]: the point of the sole held on the floor, where it is
 * on the floor, and [hold] which point that is; both null in the air.
 */
data class FootPose(val ankle: Point3, val yaw: Double, val pitch: Double, val planted: Point3?, val hold: Hold?)

/**
 * The whole walk at one moment: the hips ([hips], with [HipMotion.lower] from the legs' reach), both feet, the
 * arms' swing ([swing], 1 as the left foot lands ahead, times how far the figure walks), how far it walks ([going],
 * 0 standing to 1) and the steps' [phase].
 */
data class WalkPose(val hips: HipMotion, val feet: Map<Side, FootPose>, val swing: Double, val going: Double, val phase: Double)

/**
 * A walk whose feet stay on the floor (KLANG-00500): one model for a figure's legs, feet and hips.
 *
 * Each step of a foot has a place on the floor, worked out from the [WalkCourse]: where the figure will be as its body
 * passes over that foot ([WalkStyle.plantAt]), the foot to its side. On the floor a foot does not move: it rolls down
 * about its heel, lies flat, then rolls over its ball ([WalkBody.ballAhead]); whichever point touches is held where it
 * is. In the air it goes from where it left to where it lands next. So the step is as long as the way the figure makes
 * while that foot is in the air, whatever the speed or the curve; a figure that stands steps in place, its feet still
 * and flat (no roll, no lift for a step of no length).
 *
 * The course is asked about times ahead (a step's place lies where the figure will be): a course that changes must
 * change only from [Walker.safeFrom] on, or a foot already down may move.
 *
 * The hips come down as far as both legs need to reach their feet: lowest with both feet on the floor, highest over
 * one straight leg, as a walk is; never so high that a leg is out of reach (a foot that hangs short of the floor).
 * Their reach is measured from where the hip joints will be once the hips have swayed, turned and tilted as their own
 * motion has them ([HipMotion], about [WalkBody.hipsPivot], as `walkHips` does it).
 */
class Walker(val body: WalkBody, val style: WalkStyle = WalkStyle()) {

    companion object {
        /** How long a stretch of time the speed is taken over, in seconds. */
        const val SPEED_OVER = 0.25

        /** The speed at which a figure walks fully ([WalkPose.going] 1), in its size per second. */
        const val WALKING = 0.45

        /** How round the hips' lowering is where one leg takes over from the other, in the figure's size. */
        const val ROUND = 0.02

        private fun smooth(x: Double): Double {
            val u = x.coerceIn(0.0, 1.0)

            return u * u * (3 - 2 * u)
        }

        /** The smaller of [a] and [b], rounded where they are within [k] of each other. */
        private fun smin(a: Double, b: Double, k: Double): Double {
            val h = (0.5 + 0.5 * (b - a) / k).coerceIn(0.0, 1.0)

            return b * (1 - h) + a * h - k * h * (1 - h)
        }

        /** The turn from [from] to [to] the short way, [share] of it. */
        private fun turnBetween(from: Double, to: Double, share: Double): Double {
            val d = atan2(sin(to - from), cos(to - from))

            return from + d * share
        }

        /** Where the phase of [side] begins: the left foot lands at whole numbers, the right half a stride later. */
        fun landsAt(side: Side): Double = if (side == Side.L) 0.0 else 0.5

        /**
         * The earliest time a change of the [course] may take effect, asked at [t], for a walk in [style]: past every
         * time such a walk has asked about up to [t] (the place of the next step but one while a foot is down, and the
         * speed's stretch). Taken from the course itself, so a change still waiting to take effect is counted with its
         * own cadence.
         */
        fun safeFrom(style: WalkStyle, course: WalkCourse, t: Double): Double =
            // never before [t]: a course that stands still gives a time long past for a phase it never reaches
            max(t, course.timeAt(course.phaseAt(t) + 1 + style.plantAt * style.stance + LOOK_MARGIN)) + SPEED_OVER

        /** A step shorter than this (metres, and radians of turn) is none: the foot stays down. */
        private const val STILL = 1e-9

        /** A little more than the look ahead needs, in strides. */
        private const val LOOK_MARGIN = 0.05
    }

    private val s get() = body.s

    /** Where the ankle of [side] stands on the floor in step [k] (its sole flat), and the way the foot points. */
    fun plantOf(course: WalkCourse, side: Side, k: Int): FloorSpot {
        val spot = course.spotAt(course.timeAt(k + landsAt(side) + style.plantAt * style.stance))
        val across = side.sign * style.width * s
        val ahead = body.ankle.z - body.hip.z
        // the figure's left and ahead, in the world
        val lx = cos(spot.heading)
        val lz = -sin(spot.heading)
        val ax = sin(spot.heading)
        val az = cos(spot.heading)

        return FloorSpot(
            x = spot.x + lx * across + ax * ahead,
            z = spot.z + lz * across + az * ahead,
            // a larger heading turns the toes to the figure's left: out for the left foot
            heading = spot.heading + side.sign * style.toeOut,
        )
    }

    /** How much of a full roll a stride from [a] to [b] has: 0 for none, 1 from [WalkStyle.fullStride] on. */
    private fun rollOf(a: FloorSpot, b: FloorSpot): Double = smooth(hypot(b.x - a.x, b.z - a.z) / (style.fullStride * s))

    /**
     * The ankle of a foot flat at [plant], pitched by [pitch] about a point [pivot] along the foot (ahead positive);
     * and that point on the floor.
     */
    private fun ankleAbout(plant: FloorSpot, pivot: Double, pitch: Double): Pair<Point3, Point3> {
        val h = body.ankle.y - body.soleY
        val ax = sin(plant.heading)
        val az = cos(plant.heading)
        // the pivot on the floor, and the ankle from it in the foot's own plane (along, up), turned by the pitch
        val px = plant.x + ax * pivot
        val pz = plant.z + az * pivot
        val along = -pivot * cos(pitch) - h * sin(pitch)
        val up = -pivot * sin(pitch) + h * cos(pitch)

        return Pair(
            Point3(x = px + ax * along, y = body.soleY + up, z = pz + az * along),
            Point3(x = px, y = body.soleY, z = pz),
        )
    }

    /** The foot of [side] at [t] on the [course]. */
    fun footAt(course: WalkCourse, side: Side, t: Double): FootPose {
        val rel = course.phaseAt(t) - landsAt(side)
        val k = floor(rel).toInt()
        val u = rel - k
        val plant = plantOf(course, side, k)
        val st = style.stance

        if (u < st) {
            val came = rollOf(plantOf(course, side, k - 1), plant)
            val goes = rollOf(plant, plantOf(course, side, k + 1))
            val v = u / st

            return when {
                v < style.flatAt -> {
                    val pitch = style.strike * came * (1 - smooth(v / style.flatAt))
                    val (ankle, pivot) = ankleAbout(plant = plant, pivot = -body.heelBack, pitch = pitch)

                    FootPose(ankle = ankle, yaw = plant.heading, pitch = pitch, planted = pivot, hold = Hold.Heel)
                }

                v < style.heelOff -> {
                    val (ankle, pivot) = ankleAbout(plant = plant, pivot = 0.0, pitch = 0.0)

                    FootPose(ankle = ankle, yaw = plant.heading, pitch = 0.0, planted = pivot, hold = Hold.Sole)
                }

                else -> {
                    val w = (v - style.heelOff) / (1 - style.heelOff)
                    val pitch = -style.push * goes * w * w
                    val (ankle, pivot) = ankleAbout(plant = plant, pivot = body.ballAhead, pitch = pitch)

                    FootPose(ankle = ankle, yaw = plant.heading, pitch = pitch, planted = pivot, hold = Hold.Ball)
                }
            }
        }

        val next = plantOf(course, side, k + 1)

        // a step of no length (the figure stands): the foot stays flat where it is, on its sole
        if (hypot(next.x - plant.x, next.z - plant.z) < STILL && abs(next.heading - plant.heading) < STILL) {
            val (ankle, pivot) = ankleAbout(plant = plant, pivot = 0.0, pitch = 0.0)

            return FootPose(ankle = ankle, yaw = plant.heading, pitch = 0.0, planted = pivot, hold = Hold.Sole)
        }

        // in the air: from where it left to where it lands, lifted on the way
        val roll = rollOf(plant, next)
        val w = (u - st) / (1 - st)
        val fromPitch = -style.push * roll
        val toPitch = style.strike * roll
        val (from, _) = ankleAbout(plant = plant, pivot = body.ballAhead, pitch = fromPitch)
        val (to, _) = ankleAbout(plant = next, pivot = -body.heelBack, pitch = toPitch)
        val m = smooth(w)
        // the pitch comes level early and turns toes up only toward the landing: the toes never dip in mid swing
        val pitch = fromPitch * (1 - smooth(w / 0.5)) + toPitch * smooth((w - 0.4) / 0.6)
        val lift = style.lift * s * roll * sin(PI * w)

        return FootPose(
            ankle = Point3(
                x = from.x + (to.x - from.x) * m,
                y = from.y + (to.y - from.y) * m + lift,
                z = from.z + (to.z - from.z) * m,
            ),
            yaw = turnBetween(from = plant.heading, to = next.heading, share = m),
            pitch = pitch,
            planted = null,
            hold = null,
        )
    }

    /** How fast the figure goes at [t], in metres per second. */
    fun speedAt(course: WalkCourse, t: Double): Double {
        val a = course.spotAt(t - SPEED_OVER / 2)
        val b = course.spotAt(t + SPEED_OVER / 2)

        return hypot(b.x - a.x, b.z - a.z) / SPEED_OVER
    }

    /**
     * Where the hip joint of [side] is in the figure's space once the hips have moved as [motion] has them, before
     * they come down: swayed, turned about the up axis and tilted about the axis ahead, both about [WalkBody.hipsPivot]
     * (as `walkHips` turns the hips' bone: first the turn, then the tilt, each about the figure's own axes).
     */
    fun hipOf(side: Side, motion: HipMotion): Point3 {
        val o = body.hipsPivot
        val dx = side.sign * body.hip.x - o.x
        val dy = body.hip.y - o.y
        val dz = body.hip.z - o.z
        // the turn about y
        val tx = dx * cos(motion.yaw) + dz * sin(motion.yaw)
        val tz = -dx * sin(motion.yaw) + dz * cos(motion.yaw)
        // the tilt about z
        val rx = tx * cos(motion.roll) - dy * sin(motion.roll)
        val ry = tx * sin(motion.roll) + dy * cos(motion.roll)

        return Point3(x = o.x + motion.sway + rx, y = o.y + ry, z = o.z + tz)
    }

    /** The walk at [t] on the [course]: the feet, the hips' motion and how far they come down. */
    fun at(course: WalkCourse, t: Double): WalkPose {
        val phase = course.phaseAt(t)
        val going = smooth(speedAt(course, t) / (WALKING * s))
        val motion = HipMotion.at(stride = phase, going = going, amount = style.hips, s = s, hipHalf = body.hip.x)
        val spot = course.spotAt(t)
        val feet = Side.entries.associateWith { footAt(course, it, t) }
        val lx = cos(spot.heading)
        val lz = -sin(spot.heading)
        val ax = sin(spot.heading)
        val az = cos(spot.heading)
        val reach = body.reach
        // for each leg: how far its hip may still come down before the leg is straight (below zero: it must come down)
        val spare = ArrayList<Double>(2)

        for ((side, foot) in feet) {
            val hip = hipOf(side = side, motion = motion)
            val hx = spot.x + lx * hip.x + ax * hip.z
            val hz = spot.z + lz * hip.x + az * hip.z
            val flat = hypot(foot.ankle.x - hx, foot.ankle.z - hz)

            spare.add(foot.ankle.y + sqrt(max(0.0, reach * reach - flat * flat)) - hip.y)
        }

        // rounded where one leg takes over from the other while both must come down; at rest not at all
        val (a, b) = spare
        val round = ROUND * s * smooth(-max(a, b) / (ROUND * s))
        val least = if (round > 1e-12) smin(a, b, round) else min(a, b)

        return WalkPose(
            hips = motion.copy(lower = max(0.0, -least)),
            feet = feet,
            swing = cos(2 * PI * phase) * going,
            going = going,
            phase = phase,
        )
    }
}
