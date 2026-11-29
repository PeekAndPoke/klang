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
 * starts (what the hips turn about); [hip]: the left hip joint; [knee]: the left knee joint; [ankle]: the left ankle
 * joint; [heelBack] and
 * [tipAhead]: how far the sole reaches behind the ankle and ahead of it, along the foot; [ballAhead]: where the foot
 * rolls over (a rigid shoe: its tip; one that bends: its ball); [soleY]: the sole's height at rest (where the floor
 * is under it).
 */
data class WalkBody(
    val s: Double,
    val hipsPivot: Point3,
    val hip: Point3,
    val knee: Point3,
    val ankle: Point3,
    val heelBack: Double,
    val tipAhead: Double,
    val ballAhead: Double,
    val soleY: Double,
) {
    /** From the hip joint to the ankle joint at rest: as far as a leg reaches here. */
    val reach: Double get() = hypot(hypot(hip.x - ankle.x, hip.y - ankle.y), hip.z - ankle.z)

    /**
     * How far a leg reaches with its knee bent by at least [bend] (radians, 0 straight): from the thigh and the shin,
     * never further than at rest.
     */
    fun reachBent(bend: Double): Double {
        val thigh = hypot(hypot(hip.x - knee.x, hip.y - knee.y), hip.z - knee.z)
        val shin = hypot(hypot(knee.x - ankle.x, knee.y - ankle.y), knee.z - ankle.z)

        return min(reach, sqrt(thigh * thigh + shin * shin + 2 * thigh * shin * cos(bend)))
    }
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
 * [HipMotion], [Gait]); [sneak]: how far the knees stay bent, 0 to 1 (see [kneeBend]); [elbows]: how far the elbows
 * stay bent as the arms swing, 0 to 1 (see [elbowBend]).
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
    val sneak: Double = HUMAN,
    val elbows: Double = HUMAN_ELBOWS,
) {
    /**
     * The least the knees bend while walking, in radians (the maintainer, 2026-11-29: "no human fully extends the knee
     * to the max ... imagine a cat sneaking up to prey"): [sneak] 0 is a stork's walk, every step on a straight leg;
     * 1 a cat's, the knees well bent all the way ([MOST_BEND]); a person walks about [HUMAN]. The hips come down for
     * it ([Walker.at]).
     */
    val kneeBend: Double
        get() {
            // NaN-guard: a sneak of no number is a person's
            val share = if (sneak != sneak) HUMAN else sneak.coerceIn(0.0, 1.0)

            return share * MOST_BEND
        }

    /**
     * The least the elbows bend as the arms swing, in radians ([WalkArm.wristAt]): [elbows] 0 straight arms, 1 bent
     * as far as [MOST_ELBOW_BEND]; a person's about [HUMAN_ELBOWS].
     */
    val elbowBend: Double
        get() {
            // NaN-guard: elbows of no number are a person's
            val share = if (elbows != elbows) HUMAN_ELBOWS else elbows.coerceIn(0.0, 1.0)

            return share * MOST_ELBOW_BEND
        }

    companion object {
        /** The knees' least bend at a sneak of 1 (a cat's), in radians: 60 degrees. */
        const val MOST_BEND = PI / 3

        /**
         * A person's sneak: a bend of about 12 degrees. People walk with the knee never quite straight, about 5 to
         * 15 degrees at heel strike and through mid stance (KLANG-00500, to verify).
         */
        const val HUMAN = 0.2

        /** The elbows' least bend at 1, in radians: 90 degrees, a runner's arms. */
        const val MOST_ELBOW_BEND = PI / 2

        /** A person's elbows: a bend of about 18 degrees, the arm hanging loose, never straight (a first guess). */
        const val HUMAN_ELBOWS = 0.2
    }
}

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
 * The hips come down as far as both legs need to reach their feet with the knees bent at least [WalkStyle.kneeBend]:
 * lowest with both feet on the floor, highest over one leg, as a walk is; never so high that a leg is out of reach (a
 * foot that hangs short of the floor) or straighter than the style allows (the knee that snaps straight).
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

        /** The steps of the hips' smoothed lowering, in seconds ([lowerAt]): it looks up to four of them ahead and back. */
        const val HOLD_STEP = 0.065

        /** How far ahead the hips' lowering looks, in seconds. */
        private const val HOLD_LOOK = 4 * HOLD_STEP

        /** In how many parts a step is asked what the legs need. */
        private const val HOLD_SUB = 10

        /** How much further the hips come down than the legs were found to need, in the figure's size: for between. */
        const val MARGIN = 0.0005

        /**
         * From 0 to 1 as [x] goes from 0 to 1, starting and ending still: its speed and also its acceleration nought at
         * either end (a smootherstep; a matter of taste over a plain smoothstep, whose speed is as smooth, and not
         * checked by a spec).
         */
        private fun smooth(x: Double): Double {
            val u = x.coerceIn(0.0, 1.0)

            return u * u * u * (u * (6 * u - 15) + 10)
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
            // the hips' lowering looks [HOLD_LOOK] ahead: counted before the phase, so at the cadence there is now
            max(t + HOLD_LOOK, course.timeAt(course.phaseAt(t + HOLD_LOOK) + 1 + style.plantAt * style.stance + LOOK_MARGIN)) + SPEED_OVER

        /** A step shorter than this (metres, and radians of turn) is none: the foot stays down. */
        private const val STILL = 1e-9

        /** A little more than the look ahead needs, in strides. */
        private const val LOOK_MARGIN = 0.05
    }

    private val s get() = body.s

    /** What the legs need at the moments on the hips' grid ([lowerAt]) already asked, by their index, for [asked]. */
    private val needs = HashMap<Int, Double>()
    private var asked: WalkCourse? = null

    /** The last time [lowerAt] was asked about: one asked about an earlier time forgets what it remembered. */
    private var lastAsked = Double.NEGATIVE_INFINITY

    /** How far a leg reaches in this walk: its knee bent at least as far as the style says. */
    val reach: Double = body.reachBent(style.kneeBend)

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
                    val pitch = -style.push * goes * smooth(w)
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
        val lift = style.lift * s * roll * sin(PI * w) * sin(PI * w)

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

        return WalkPose(
            hips = motion.copy(lower = lowerAt(course, t)),
            feet = Side.entries.associateWith { footAt(course, it, t) },
            swing = cos(2 * PI * phase) * going,
            going = going,
            phase = phase,
        )
    }

    /**
     * How far the hips come down at [t], smoothed over time (the maintainer, 2026-11-29: "measure how fast each joint
     * moves through space"): what the legs need ([needAt]) turns a corner wherever the leg that holds the hips down
     * changes, and every joint above jolts with it. So the time is cut in steps of [HOLD_STEP] seconds; each step's
     * value is the most the legs need within two steps of it, and the hips go by a cubic B-spline through those values:
     * smooth in its speed and its acceleration, and never higher than the legs allow (at any moment it is a weighed
     * mean of the four steps about it, each at least what is needed then). They come down a little early and go up a
     * little late about each change.
     */
    fun lowerAt(course: WalkCourse, t: Double): Double {
        val h = HOLD_STEP
        val k = floor(t / h)
        val u = t / h - k
        val sub = h / HOLD_SUB
        // what the legs need, finely, from two steps before the first of the four steps to two after the last; each
        // moment asked on the grid once while the course stays the same (what was asked never changes: [safeFrom])
        val first = (k.toInt() - 3) * HOLD_SUB
        val count = 7 * HOLD_SUB + 1

        // (a time asked before the last one may lie before a change made since: what was remembered past it is not
        // what the course says now)
        if (asked !== course || t < lastAsked) {
            asked = course
            needs.clear()
        }

        lastAsked = t

        if (needs.size > 4 * count) {
            needs.keys.removeAll { it < first || it >= first + count }
        }

        val need = DoubleArray(count) { i -> needs.getOrPut(first + i) { needAt(course, (first + i) * sub) } }

        fun stepValue(j: Int): Double {
            // the step k - 1 + j: the most needed within two steps of it
            var most = 0.0

            for (i in j * HOLD_SUB..(j + 4) * HOLD_SUB) {
                most = max(most, need[i])
            }

            return most
        }

        val u2 = u * u
        val u3 = u2 * u

        // and a hair more: the legs are asked only every so often, and between those moments may need a little more
        return MARGIN * s + ((1 - u) * (1 - u) * (1 - u) * stepValue(0) +
            (3 * u3 - 6 * u2 + 4) * stepValue(1) +
            (-3 * u3 + 3 * u2 + 3 * u + 1) * stepValue(2) +
            u3 * stepValue(3)) / 6
    }

    /** How far the hips must come down at [t] for both legs to reach their feet, the knees bent as the style says. */
    fun needAt(course: WalkCourse, t: Double): Double {
        val phase = course.phaseAt(t)
        val going = smooth(speedAt(course, t) / (WALKING * s))
        val motion = HipMotion.at(stride = phase, going = going, amount = style.hips, s = s, hipHalf = body.hip.x)
        val spot = course.spotAt(t)
        val feet = Side.entries.associateWith { footAt(course, it, t) }
        val lx = cos(spot.heading)
        val lz = -sin(spot.heading)
        val ax = sin(spot.heading)
        val az = cos(spot.heading)
        // for each leg: how far its hip may still come down before the leg is as straight as the style allows (below
        // zero: it must come down)
        val spare = ArrayList<Double>(2)

        for ((side, foot) in feet) {
            val hip = hipOf(side = side, motion = motion)
            val hx = spot.x + lx * hip.x + ax * hip.z
            val hz = spot.z + lz * hip.x + az * hip.z
            val flat = hypot(foot.ankle.x - hx, foot.ankle.z - hz)

            spare.add(foot.ankle.y + sqrt(max(0.0, reach * reach - flat * flat)) - hip.y)
        }

        // rounded where one leg takes over from the other, always alike: a rounding that came and went with how far the
        // legs ask the hips down was itself a jolt (the maintainer, 2026-11-29: the leg behind "snaps", the foot ahead
        // "falls" to the floor); it lowers the hips a little more where both legs ask alike (at most a quarter of it)
        val (a, b) = spare

        return max(0.0, -smin(a = a, b = b, k = ROUND * s))
    }
}
