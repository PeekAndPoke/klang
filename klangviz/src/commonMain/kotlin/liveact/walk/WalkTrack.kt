/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.walk

import io.peekandpoke.klang.viz.liveact.band.figure.FloorSpot
import io.peekandpoke.klang.viz.liveact.band.figure.WalkCourse
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** The shape the walk page's figure walks along (KLANG-00500), measured by the way along it from its start. */
enum class TrackShape(val label: String) {
    /**
     * A straight line along +x from the origin, without end: nothing turns, so the walk's cycle is seen alone (the
     * maintainer, 2026-11-29: "the additional movement makes it hard to judge the walking cycle").
     */
    Straight("Straight"),

    /** A circle of [CIRCLE] metres' radius. */
    Circle("Circle"),

    /** A running track: two straights of [STRAIGHT] metres joined by half circles of [BEND] metres' radius. */
    Track("Track");

    /** How long once round is, in metres; the straight line never comes round. */
    val length: Double
        get() = when (this) {
            Straight -> Double.POSITIVE_INFINITY
            Circle -> 2 * PI * CIRCLE
            Track -> 2 * STRAIGHT + 2 * PI * BEND
        }

    /** Where the way [far] along it is (once round and on), facing the way on. Anticlockwise seen from above. */
    fun spotAt(far: Double): FloorSpot {
        if (this == Straight) {
            return FloorSpot(x = far, z = 0.0, heading = PI / 2)
        }

        val d = far - floor(far / length) * length

        return when (this) {
            Straight -> error("the straight line is not round")
            Circle -> {
                val a = d / CIRCLE

                FloorSpot(x = CIRCLE * sin(a), z = CIRCLE * cos(a), heading = a + PI / 2)
            }

            Track -> {
                val bend = PI * BEND

                when {
                    // along +x at z = -BEND, from the straight's start
                    d < STRAIGHT -> FloorSpot(x = -STRAIGHT / 2 + d, z = -BEND, heading = PI / 2)
                    d < STRAIGHT + bend -> {
                        val a = (d - STRAIGHT) / BEND

                        FloorSpot(x = STRAIGHT / 2 + BEND * sin(a), z = -BEND * cos(a), heading = PI / 2 - a)
                    }

                    d < 2 * STRAIGHT + bend -> FloorSpot(x = STRAIGHT / 2 - (d - STRAIGHT - bend), z = BEND, heading = -PI / 2)
                    else -> {
                        val a = (d - 2 * STRAIGHT - bend) / BEND

                        FloorSpot(x = -STRAIGHT / 2 - BEND * sin(a), z = BEND * cos(a), heading = -PI / 2 - a)
                    }
                }
            }
        }
    }

    companion object {
        const val CIRCLE = 1.6
        const val STRAIGHT = 3.0
        const val BEND = 1.0
    }
}

/**
 * How many strides a second a figure of the size [s] takes at [speed] (metres per second), walking freely: the step
 * grows with about the square root of the speed (KLANG-00500's research, from memory: a step about 0.41 of the
 * stature at 1.3 m/s). Standing: none.
 */
fun freeCadence(speed: Double, s: Double): Double {
    if (speed <= 1e-6) {
        return 0.0
    }

    val step = STEP_AT_PLAIN * s * sqrt(speed / PLAIN_SPEED)

    return speed / (2 * step)
}

/** A plain walk's speed, in metres per second. */
const val PLAIN_SPEED = 1.3

/** A plain walk's step, in the figure's size (0.41 of a 1.78 m stature). */
const val STEP_AT_PLAIN = 0.73

/**
 * The walk page's course (KLANG-00500): round the [shape], at a speed and a cadence that may change at any time
 * ([change]); the way made and the steps' phase go on from where they were, so nothing jumps. A change is to be made
 * no sooner than the walk allows (`Walker.safeFrom`), or a foot already down may move. Until the first change it
 * stands at the start, stepping in place from the time [from] (its feet still and flat): every phase is reached, so a
 * first change moves nothing either.
 */
class WalkTrack(val shape: TrackShape, from: Double = 0.0) : WalkCourse {

    /** From [t] on: [far] metres along at [t], going [speed] m/s, the phase [phase] at [t], [cadence] strides/s. */
    private data class Leg(val t: Double, val far: Double, val speed: Double, val phase: Double, val cadence: Double)

    /** The legs; the first one also reaches back before its start. */
    private val legs = mutableListOf(Leg(t = from, far = 0.0, speed = 0.0, phase = 0.0, cadence = STANDING_CADENCE))

    private fun legAt(t: Double): Leg = legs.lastOrNull { it.t <= t } ?: legs.first()

    /**
     * From [t] on: [speed] and [cadence]; what came after [t] before is forgotten. A stop keeps the steps going (the
     * cadence of the leg before, where none is given): a figure that stands steps in place, its feet still and flat,
     * and one that stopped in mid step puts its foot down. Legs that ended more than [KEEP] seconds before [t] are
     * dropped: nobody asks about them. A change before the first leg's start is made at that start.
     */
    fun change(t: Double, speed: Double, cadence: Double) {
        // never before the first leg's start: the legs stay in the order of their times
        val at = max(t, legs.first().t)
        val far = farAt(at)
        val phase = phaseAt(at)
        val steps = if (cadence > 0) cadence else legAt(at).cadence

        legs.removeAll { it.t >= at && it !== legs.first() }
        legs.add(Leg(t = at, far = far, speed = speed, phase = phase, cadence = steps))

        while (legs.size > 2 && legs[1].t < at - KEEP) {
            legs.removeAt(0)
        }
    }

    /** How many legs are kept (for the specs: old ones are dropped). */
    internal val kept: Int get() = legs.size

    /** How many strides a second at [t]. */
    fun cadenceAt(t: Double): Double = legAt(t).cadence

    /** How far along at [t]. */
    fun farAt(t: Double): Double {
        val leg = legAt(t)

        return leg.far + leg.speed * (t - leg.t)
    }

    override fun spotAt(t: Double): FloorSpot = shape.spotAt(farAt(t))

    override fun phaseAt(t: Double): Double {
        val leg = legAt(t)

        return leg.phase + leg.cadence * (t - leg.t)
    }

    /** When the phase is [phase]: every leg steps, so every phase has its time (one before the first leg's start too). */
    override fun timeAt(phase: Double): Double {
        val leg = legs.lastOrNull { phase >= it.phase } ?: legs.first()

        return leg.t + (phase - leg.phase) / leg.cadence
    }

    private companion object {
        /** How long a leg is kept after it ended, in seconds: far more than a walk looks back. */
        const val KEEP = 30.0

        /** The steps of one who stands from the start (in place): strides a second. */
        const val STANDING_CADENCE = 0.9
    }
}
