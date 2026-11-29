/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.PI
import kotlin.math.ceil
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
        // with the step that begins at beat 2 k + 0.6 (either foot's: they take turns, see [foot]) the figure sets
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
         * The next beat from [beat] on at which the figure is at rest: it has reached a spot, the next step has not
         * begun, and both feet stand.
         */
        fun restFrom(beat: Double): Double {
            val first = 1.0 - STEP / 2

            // (a beat a hair past a rest is that rest: a clock put at one stands at it, however its number rounds)
            return first + ceil((beat - first) / (EVERY / 2) - REST_EXACT) * (EVERY / 2)
        }

        /**
         * How far the figure goes to a side and ahead or back (the figure's measures), and how far it turns (radians).
         * At 0.16, 0.10 and 0.14 the walking was "too far, too obvious" (the maintainer, 2026-11-29); at 0.07, 0.045
         * and 0.07, a whole new spot with every step, "now they look drunk ... bit more subtle please".
         */
        const val FAR_X = 0.055
        const val FAR_Z = 0.035
        const val TURN = 0.04

        /** How near a rest, in half bars, a beat past it still counts as that rest ([restFrom]). */
        private const val REST_EXACT = 1e-9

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

/**
 * The beat a [Wander] goes by, for one who wanders only while playing (the maintainer, 2026-11-29: "when they not
 * play the tumbling needs to stop"). While the player is busy it is the show's beat, less a whole number of bars of
 * four: the feet keep their beats. When the player stops, the step under way is made to its end, and the clock stands
 * at the next rest ([Wander.restFrom]): the figure stands where it got to, both feet on the floor. When the player
 * plays again it goes on from there, as soon as the show's beat is a whole number of bars ahead of it again (four
 * beats later at most), so nothing jumps and the feet step on their beats as before. Where the show's beat leaps (the
 * next song counts its beats anew, the time was moved), the figure does not: it makes its step, stands, and goes on
 * from where it is in the same way.
 *
 * Call [at] once a frame; it keeps what it needs from the frame before.
 */
class WanderClock {
    private var clock = Double.NaN
    private var last = Double.NaN

    /** The wander's beat at the show's [beat], the player [busy] playing or not. */
    fun at(beat: Double, busy: Boolean): Double {
        val gone = beat - last

        // NaN-guard: the first frame has no beat before it: the wander begins at the show's beat
        if (clock != clock) {
            clock = beat
            last = beat

            return clock
        }

        // a leap of the show's beat is no time gone by, and the figure stays where it is (a NaN fails the range
        // check too): from the next frame on it finds its way back to the beat as one who stood does
        if (gone !in 0.0..LEAP) {
            last = beat

            return clock
        }

        val ahead = bars(beat - clock)
        val before = bars(last - clock)

        last = beat

        if (before < EXACT || before > Wander.EVERY - EXACT) {
            // going with the show's beat: on while busy, else only to the next rest
            clock = if (busy) clock + gone else min(clock + gone, Wander.restFrom(clock))
        } else if (clock < Wander.restFrom(clock)) {
            // off the show's beat in the middle of a step (the beat leapt): the step is made to its end
            clock = min(clock + gone, Wander.restFrom(clock))
        } else if (busy && ahead < before) {
            // standing, and the show's beat has just come a whole number of bars ahead: on from here
            clock += ahead
        }

        return clock
    }

    private fun bars(beats: Double): Double = beats - floor(beats / Wander.EVERY) * Wander.EVERY

    private companion object {
        /** More beats than this between two frames is a leap of the show's clock. */
        const val LEAP = 2.0

        /** How near a whole number of bars counts as one. */
        const val EXACT = 1e-6
    }
}
