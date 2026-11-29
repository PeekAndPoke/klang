/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Where a figure that wanders about its place is at one moment, against where it stands at rest: [x] to its left and
 * [z] ahead (the figure's space at rest, in the figure's measures), and its [turn] about the up axis (radians).
 */
data class WanderPose(val x: Double, val z: Double, val turn: Double) {
    /** A point of the figure at rest ([x], [z] in its own space) where this pose has it, in the space at rest. */
    fun out(x: Double, z: Double): Pair<Double, Double> {
        val c = cos(turn)
        val s = sin(turn)

        return Pair(x * c + z * s + this.x, -x * s + z * c + this.z)
    }

    /** A point of the space at rest in the figure's own space as this pose has the figure: [out] undone. */
    fun into(x: Double, z: Double): Pair<Double, Double> {
        val c = cos(turn)
        val s = sin(turn)
        val dx = x - this.x
        val dz = z - this.z

        return Pair(dx * c - dz * s, dx * s + dz * c)
    }
}

/** A foot of a figure that wanders, at one moment: where it is in the figure's own space, and how high it is lifted. */
data class WanderFoot(val x: Double, val z: Double, val lift: Double)

/**
 * A figure that plays standing does not stand frozen at one spot (the maintainer, 2026-11-29): it wanders a little
 * about its place and turns a little, and its feet step after it. It tumbles more than it walks (the maintainer,
 * 2026-11-29: "they must also be able to change direction between individual steps ... more like tumbling"): with
 * every step of a foot the figure goes to another spot near its place, whichever way that lies, and turns another
 * way. The wander is anchored: every spot is drawn about the place and the angle at rest, never about the spot
 * before, so the figure never drifts away from them. It goes by the beat alone (no state: any moment of the show can
 * be drawn on its own), each figure's own way by its [seed].
 *
 * The feet: each foot stands still on the floor and steps once in [EVERY] beats, the two feet half of that apart, the
 * right one on beat 1 and the left one on beat 3 of four (when the dance from leg to leg has the weight on the other
 * leg, see `StringPlayer`). A step takes [STEP] beats and goes to where the figure will be in the middle of the
 * foot's next stand: the foot leads, the body comes after and passes it.
 *
 * [s]: the figure's size (the rig's `s`), in which the wander is measured.
 */
class Wander(private val seed: Double, private val s: Double) {

    /** Where the figure is at [beat]. */
    fun at(beat: Double): WanderPose {
        // with the step that begins at beat 2 k + 0.5 (either foot's: they take turns, see [foot]) the figure sets
        // out for its spot k, and is there as the next step begins
        val k = floor((beat - (1.0 - STEP / 2)) / (EVERY / 2))
        val u = smooth((beat - (1.0 - STEP / 2)) / (EVERY / 2) - k)
        val from = spot(k - 1)
        val to = spot(k)

        return WanderPose(
            x = from.x + (to.x - from.x) * u,
            z = from.z + (to.z - from.z) * u,
            turn = from.turn + (to.turn - from.turn) * u,
        )
    }

    /** The spot the figure goes to with its step [k], and how it is turned there: drawn about its place at rest. */
    private fun spot(k: Double): WanderPose = WanderPose(
        x = FAR_X * s * near(k = k, n = 0),
        z = FAR_Z * s * near(k = k, n = 1),
        turn = TURN * near(k = k, n = 2),
    )

    /**
     * Step [k]'s own chance and half of the step's before: so one step never takes the figure from one end of its
     * place to the other (that looked drunk, the maintainer, 2026-11-29), and it still may turn back on its way.
     */
    private fun near(k: Double, n: Int): Double = 0.5 * chance(k = k, n = n) + 0.5 * chance(k = k - 1, n = n)

    /**
     * The foot of [side] at [beat], which stands at rest at [x], [z] in the figure's own space: where it is in that
     * space now, as the figure is at [beat], and how high it is lifted (in the figure's measures).
     */
    fun foot(side: Side, beat: Double, x: Double, z: Double): WanderFoot {
        val first = if (side == Side.R) 1.0 else 3.0
        // the step this foot made last, or is making: it began at `from`
        val n = floor((beat - first + STEP / 2) / EVERY)
        val from = first + n * EVERY - STEP / 2
        val u = (beat - from) / STEP
        val now = at(beat)
        val stands = landing(step = n, first = first).out(x = x, z = z)

        if (u >= 1) {
            val (fx, fz) = now.into(x = stands.first, z = stands.second)

            return WanderFoot(x = fx, z = fz, lift = 0.0)
        }

        val stood = landing(step = n - 1, first = first).out(x = x, z = z)
        val k = smooth(u)
        val (fx, fz) = now.into(
            x = stood.first + (stands.first - stood.first) * k,
            z = stood.second + (stands.second - stood.second) * k,
        )
        // a short step is a shuffle: the foot hardly leaves the floor
        val far = hypot(stands.first - stood.first, stands.second - stood.second)

        return WanderFoot(
            x = fx,
            z = fz,
            lift = LIFT * s * spring(side = side, beat = beat) * min(1.0, far / (LIFT_FULL * s)) * sin(PI * u),
        )
    }

    /**
     * How high the foot of [side] comes off the floor on the step it makes about [beat], [SPRING_LEAST] to 1: another
     * height with every step, or it looks like a machine (the maintainer, 2026-11-29: "always the same height ...
     * it looks robotic"). The same from two beats before the step's middle to two beats after it, so whatever else
     * lifts that foot on that step (the dance from leg to leg) can go by it too.
     */
    fun spring(side: Side, beat: Double): Double {
        val first = if (side == Side.R) 1.0 else 3.0
        val step = floor((beat - first + EVERY / 2) / EVERY)

        return SPRING_LEAST + (1 - SPRING_LEAST) * (0.5 + 0.5 * chance(k = step, n = if (side == Side.R) 3 else 4))
    }

    /** Where the figure is in the middle of the stand that follows the [step] of the foot whose steps begin at [first]. */
    private fun landing(step: Double, first: Double): WanderPose = at(first + step * EVERY + EVERY / 2)

    /** A number from -1 to 1 that is the same whenever it is asked for: step [k]'s, this figure's own by its seed, the [n]th. */
    private fun chance(k: Double, n: Int): Double {
        val x = sin(k * 12.9898 + seed * 78.233 + n * 37.719) * 43758.5453

        return 2 * (x - floor(x)) - 1
    }

    companion object {
        /**
         * How far the figure goes to a side and ahead or back (the figure's measures), and how far it turns (radians).
         * At 0.16, 0.10 and 0.14 the walking was "too far, too obvious" (the maintainer, 2026-11-29); at 0.07, 0.045
         * and 0.07, a whole new spot with every step, "now they look drunk ... bit more subtle please".
         */
        const val FAR_X = 0.055
        const val FAR_Z = 0.035
        const val TURN = 0.04

        /** How many beats lie between two steps of a foot, and how many a step takes. */
        const val EVERY = 4.0
        const val STEP = 0.8

        /**
         * How high a foot is lifted on a step at most (the figure's measures; at 0.03, and every step alike, it was
         * too much), and from how long a step on it is lifted that high.
         */
        const val LIFT = 0.022
        const val LIFT_FULL = 0.03

        /** The least a step's own height is, of the highest (see [spring]). */
        const val SPRING_LEAST = 0.15
    }
}
