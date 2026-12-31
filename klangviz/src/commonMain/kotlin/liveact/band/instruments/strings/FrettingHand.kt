/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.hand.Basis
import io.peekandpoke.klang.viz.liveact.band.hand.Digit
import io.peekandpoke.klang.viz.liveact.band.hand.FingerShape
import io.peekandpoke.klang.viz.liveact.band.hand.HandJoint
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandShape
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.hand.ThumbShape
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.hand.reach
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// The left hand of a string player on the neck (KLANG-00495, step 3.3): where the wrist is and how each finger
// stands for every moment of a planned part ([Fingered], from planStrings). Plain arithmetic, so it has a spec.

/**
 * A neck as the fretting hand meets it. **The neck's frame**: x along the strings from the nut toward the body, y
 * across the board toward the highest string (the treble side), z out of the board's face; the nut's middle on the
 * board's face is the origin. Lengths in metres.
 *
 * [scale]: the nut to the bridge; [strings]: how many; [nutSpread] and [bridgeSpread]: the outer strings' distance
 * apart at the nut and at the bridge (the strings fan out along the neck); [nutWidth] and [heelWidth]: the board's
 * width at the nut and at its last fret ([frets]); [height]: the strings above the board; [depth]: the neck's
 * thickness, the board's face to its back. The defaults are an electric guitar's: a scale of 648 mm (25.5 inches),
 * a nut of 43 mm (common measures, from memory).
 */
data class Neck(
    val scale: Double = 0.648,
    val strings: Int = 6,
    val frets: Int = 15,
    val nutSpread: Double = 0.035,
    val bridgeSpread: Double = 0.052,
    val nutWidth: Double = 0.043,
    val heelWidth: Double = 0.054,
    val height: Double = 0.003,
    val depth: Double = 0.022,
) {
    /** Where fret [n] lies from the nut: equal temperament, each fret a twelfth root of 2 nearer the bridge. */
    fun fretAt(n: Int): Double = scale * (1.0 - 2.0.pow(-n / 12.0))

    /**
     * Where a finger stops a string at [fret], from the nut: just behind the fret wire, [BEHIND] of the way from the
     * fret before; 0 (the nut) for an open string.
     */
    fun stopAt(fret: Int): Double = if (fret <= 0) 0.0 else fretAt(fret - 1) + (fretAt(fret) - fretAt(fret - 1)) * BEHIND

    /** The board's width [x] metres from the nut, widening evenly up to the last fret and on. */
    fun widthAt(x: Double): Double = nutWidth + (heelWidth - nutWidth) * x / fretAt(frets)

    /** Where [string] (0 the lowest) lies across the board, [x] metres from the nut: 0 is the board's middle. */
    fun stringAt(string: Int, x: Double): Double {
        val spread = nutSpread + (bridgeSpread - nutSpread) * x / scale
        val share = if (strings > 1) string.toDouble() / (strings - 1) else 0.5

        return (share - 0.5) * spread
    }

    /** Where [stop] is pressed down: on its string, just behind its fret, at the board's face. */
    fun pressAt(stop: Stop): Vec3 {
        val x = stopAt(stop.fret)

        return Vec3(x = x, y = stringAt(stop.string, x), z = 0.0)
    }

    companion object {
        /** How far between the fret before and its own fret a finger stops the string: close behind the wire. */
        const val BEHIND = 0.72
    }
}

/**
 * The fretting hand at one moment: the wrist's place and frame in the neck's frame ([Neck]): its [wrist] and its
 * [basis] (the hand's own frame turned into the neck's: the left hand's, [HandSkeleton]), the joints' [pose], the hand
 * [position] on the neck (the first finger's fret, between two when it moves), and the [pressed] stops: those a finger
 * holds down now, each with the finger that holds it.
 */
data class FretHand(
    val wrist: Vec3,
    val basis: Basis,
    val pose: HandPose,
    val position: Double,
    val pressed: Map<Stop, Digit>,
)

/**
 * The left hand of a string player playing [plucks] (a part as planned, sorted by time) on [neck]: [at] gives the
 * hand at any moment.
 *
 * One finger per fret: in a grip's position the index finger takes its fret, the middle finger the next, the ring
 * and the little finger the two after ([Tuning.SPAN]), as [Tuning.grips] planned it. An open string needs no finger.
 * Where a grip asks one finger for two strings, it holds the lower one (a barre is to come).
 *
 * How it moves:
 * - **the hand** slides along the neck to the next grip's position in the [SHIFT] before its note (between two close
 *   notes in the second half of the time between, [HOLD_SHARE], so the first is still seen held); it stands still
 *   otherwise;
 * - **a finger** presses its stop from its pluck on and holds it as long as the note is held (its gate, up to the
 *   next pluck), unless the hand moves away earlier or the finger is wanted on another stop next; it comes off the
 *   string over [RELEASE];
 * - before a pluck, each finger it needs comes down onto its stop over the [LEAD] (shorter between quick notes);
 * - between two presses a finger hovers [LIFT] above the string it plays next, over its own fret; where there is less
 *   time than the release and the lead take, both shrink to fit and the hover sinks with them, so no fingertip ever
 *   jumps;
 * - **a note with a vibrato or a tremolo** rocks the hand a little along the string while it is held ([FretWiggle]),
 *   the fingertips rolling on their strings with it (KLANG-00485).
 *
 * The wrist hangs below the treble side of the neck and behind it ([wristAcross], [wristBehind], [tilt] how far the
 * hand leans forward, out of the neck's plane), the palm toward the neck, the thumb behind it. Each finger reaches
 * for its point ([reach]); the hand stays the [shape]'s otherwise. The fingertip is taken [PAD] above its point, so
 * the fingertip's pad (the drawing's fingertip is the bone's end, inside the flesh) rests on the string.
 *
 * Known limits of this first version (2026-11-28): the wrist keeps its place across the neck and its turn, whatever
 * the strings, so the little finger stays some 6 to 8 mm short of the lowest string, the middle and ring fingers some
 * 4 to 7 mm short of the highest, and the index finger near the nut a few millimetres short of the high strings; the
 * middle strings are reached by every finger (a hand would roll its wrist toward the string, which is to come).
 */
class FrettingHand(
    private val plucks: List<Fingered>,
    private val neck: Neck = Neck(),
    val skeleton: HandSkeleton = HandSkeleton(),
    val wristAcross: Double = WRIST_ACROSS,
    val wristBehind: Double = WRIST_BEHIND,
    val tilt: Double = TILT,
    val shape: HandShape = SHAPE,
) {
    /**
     * The hand's frame in the neck's: x along the neck toward the body (the little finger's side), y toward the
     * fingers, z the palm's side.
     */
    val basis: Basis = run {
        val y = Vec3(x = 0.0, y = -sin(tilt), z = cos(tilt))
        val z = Vec3(x = 0.0, y = -cos(tilt), z = -sin(tilt))

        Basis(x = y.cross(z), y = y, z = z)
    }

    /** The pose the fingers reach from: the [shape]'s. */
    private val rest: HandPose = shape.pose()

    /** Where the middle of the four fingers' knuckles lies along the hand's x, from the wrist, in metres. */
    private val knucklesMiddle: Double = run {
        val frames = skeleton.forward(pose = rest, side = Side.L)

        (frames[HandJoint.IndexProximal].position.x + frames[HandJoint.LittleProximal].position.x) / 2
    }

    /**
     * One finger on one [stop], from [from] to [until] seconds; [lead]: how long the finger takes to come down onto it.
     */
    private class Press(val stop: Stop, val from: Double, val until: Double, val lead: Double)

    /**
     * Each finger's presses, in the order of time: from its pluck as long as the note is held (its gate, up to the
     * next pluck), ending where the hand moves away, and early enough to reach another stop the same finger plays next.
     */
    private val presses: Map<Digit, List<Press>> = FINGERS.associateWith { finger ->
        plucks.indices.mapNotNull { j ->
            val stop = stopOf(finger = finger, pluck = plucks[j]) ?: return@mapNotNull null
            val from = plucks[j].t
            var until = min(from + heldFor(j), shiftStart(j) ?: Double.POSITIVE_INFINITY)
            val after = plucks.getOrNull(j + 1)
            val coming = after?.let { stopOf(finger = finger, pluck = it) }

            // wanted on another stop at the next pluck: it leaves in time to come down there
            if (after != null && coming != null && coming != stop) {
                until = min(until, after.t - leadBefore(j + 1))
            }

            Press(stop = stop, from = from, until = max(from, until), lead = leadBefore(j))
        }
    }

    /** The hand at [t] seconds. NaN-guard: a time of no number is before the first note. */
    fun at(t: Double): FretHand {
        val i = lastBefore(t)
        val position = positionAt(t = t, i = i)
        // the hand's vibrato: the wrist rocks along the string, the fingertips roll a little with it
        val wiggle = wiggleAt(t = t, i = i)
        val wrist = wristAt(position) + Vec3(x = wiggle, y = 0.0, z = 0.0)
        val roll = Vec3(x = wiggle * FretWiggle.ROLL, y = 0.0, z = 0.0)
        val pressed = mutableMapOf<Stop, Digit>()
        var pose = rest

        for (finger in FINGERS) {
            val (point, holds) = fingerAt(finger = finger, t = t, position = position)

            if (holds != null) {
                pressed[holds] = finger
            }

            val local = basis.transposedTimes(point + roll - wrist)

            pose = skeleton.reach(finger = finger, target = local, from = pose, side = Side.L, dipRatio = shape.dipRatio).pose
        }

        return FretHand(wrist = wrist, basis = basis, pose = pose, position = position, pressed = pressed)
    }

    /**
     * Where [finger]'s tip goes at [t], the hand at [position], and the stop it holds there (null where it holds none).
     * Between two presses it comes off the first over [RELEASE], hovers [LIFT] above the string it plays next, over
     * its own fret, and comes down onto it over its lead; where the time between is shorter than the release and the
     * lead, both shrink to fit, and the hover sinks with them. So the tip never jumps, and between two quick notes on
     * the same stop it hardly lifts.
     */
    private fun fingerAt(finger: Digit, t: Double, position: Double): Pair<Vec3, Stop?> {
        val list = presses.getValue(finger)
        val k = lastPressBefore(list = list, t = t)
        val before = list.getOrNull(k)
        val after = list.getOrNull(k + 1)

        if (before != null && t < before.until) {
            return pressPoint(before.stop) to before.stop
        }

        val gap = if (before != null && after != null) after.from - before.until else Double.POSITIVE_INFINITY
        val fit = min(1.0, gap / (RELEASE + (after?.lead ?: 0.0)))
        val release = RELEASE * fit
        val lead = (after?.lead ?: 0.0) * fit
        val column = FINGERS.indexOf(finger)
        val fret = position.toInt() + column
        val x = neck.stopAt(fret) + (neck.stopAt(fret + 1) - neck.stopAt(fret)) * (position - position.toInt())
        // above the string it plays next (else the one it left, else the board's middle)
        val string = (after ?: before)?.stop?.string
        val y = if (string != null) neck.stringAt(string, x) else 0.0
        val hover = Vec3(x = x, y = y, z = neck.height + PAD + LIFT * fit)

        val point = when {
            before != null && t < before.until + release -> {
                blend(from = pressPoint(before.stop), to = hover, share = smooth((t - before.until) / release))
            }

            after != null && t > after.from - lead -> {
                blend(from = hover, to = pressPoint(after.stop), share = smooth((t - (after.from - lead)) / lead))
            }

            else -> hover
        }

        return point to null
    }

    /**
     * How far the hand is rocked along the string at [t] ([FretWiggle]), the pluck [i] the last one begun: while its
     * note is held (its gate, up to the next pluck, until the hand moves away), where it has a vibrato or a tremolo
     * and a finger stops a string (an open string has nothing to rock).
     */
    private fun wiggleAt(t: Double, i: Int): Double {
        val pluck = plucks.getOrNull(i) ?: return 0.0

        if (!pluck.strum.wobble.any || pluck.grip.stops.none { it.fret > 0 }) {
            return 0.0
        }

        val until = min(pluck.t + heldFor(i), shiftStart(i) ?: Double.POSITIVE_INFINITY)

        return FretWiggle.at(wobble = pluck.strum.wobble, since = t - pluck.t, left = until - t)
    }

    /** The wrist's place at [t] without its vibrato: where the hand is, for who looks at it (far cheaper than [at]). */
    fun wristWhen(t: Double): Vec3 = wristAt(positionAt(t = t, i = lastBefore(t)))

    /** The wrist's place for the hand at [position] (a fret, between two while it moves). */
    fun wristAt(position: Double): Vec3 {
        val middle = (neck.stopAt(position.toInt()) + neck.stopAt(position.toInt() + Tuning.SPAN)) / 2
        val next = (neck.stopAt(position.toInt() + 1) + neck.stopAt(position.toInt() + 1 + Tuning.SPAN)) / 2
        val share = position - position.toInt()
        val along = middle + (next - middle) * share

        return Vec3(x = along - knucklesMiddle, y = wristAcross, z = -wristBehind)
    }

    /** Where a fingertip goes to press [stop]: on the string, the pad's thickness above the board. */
    private fun pressPoint(stop: Stop): Vec3 = neck.pressAt(stop) + Vec3(x = 0.0, y = 0.0, z = neck.height + PAD)

    /** The stop [finger] holds in [pluck]'s grip: its fret's, the lowest string where two ask for it; null for none. */
    private fun stopOf(finger: Digit, pluck: Fingered): Stop? {
        val fret = pluck.grip.position + FINGERS.indexOf(finger)

        return pluck.grip.stops.firstOrNull { it.fret > 0 && it.fret == fret }
    }

    /** The hand's position at [t], the pluck [i] the last one begun: sliding toward the next grip's while it shifts. */
    private fun positionAt(t: Double, i: Int): Double {
        if (plucks.isEmpty()) {
            return 1.0
        }

        if (i < 0) {
            return plucks.first().grip.position.toDouble()
        }

        val from = plucks[i].grip.position.toDouble()
        val next = plucks.getOrNull(i + 1) ?: return from
        val start = shiftStart(i) ?: return from
        val share = smooth((t - start) / (next.t - start))

        return from + (next.grip.position - from) * share
    }

    /**
     * When the hand starts to move away from the pluck [i]'s position: the [SHIFT] before the next pluck, but not before
     * [HOLD_SHARE] of the time between the two; null where the next pluck keeps the position.
     */
    private fun shiftStart(i: Int): Double? {
        val now = plucks.getOrNull(i) ?: return null
        val next = plucks.getOrNull(i + 1) ?: return null

        if (next.grip.position == now.grip.position) {
            return null
        }

        // the note before is held for a share of its time at least, however quick the notes
        return max(now.t + (next.t - now.t) * HOLD_SHARE, next.t - SHIFT)
    }

    /** How long the pluck [i]'s note is held: its gate, at most up to the next pluck. */
    private fun heldFor(i: Int): Double {
        val pluck = plucks[i]
        val gap = plucks.getOrNull(i + 1)?.let { it.t - pluck.t } ?: Double.POSITIVE_INFINITY

        return min(pluck.strum.g, gap)
    }

    /** How long before the pluck [j] its fingers come down: [LEAD], or most of the gap to the pluck before. */
    private fun leadBefore(j: Int): Double {
        val gap = if (j > 0) plucks[j].t - plucks[j - 1].t else Double.POSITIVE_INFINITY

        return max(QUICKEST, min(LEAD, gap * GAP_SHARE))
    }

    /** The last pluck begun at or before [t]: -1 before the first. */
    private fun lastBefore(t: Double): Int {
        var lo = 0
        var hi = plucks.size

        while (lo < hi) {
            val mid = (lo + hi) / 2

            if (plucks[mid].t <= t) {
                lo = mid + 1
            } else {
                hi = mid
            }
        }

        return lo - 1
    }

    /** The last of [list] begun at or before [t]: -1 before the first. */
    private fun lastPressBefore(list: List<Press>, t: Double): Int {
        var lo = 0
        var hi = list.size

        while (lo < hi) {
            val mid = (lo + hi) / 2

            if (list[mid].from <= t) {
                lo = mid + 1
            } else {
                hi = mid
            }
        }

        return lo - 1
    }

    companion object {
        /** The four fingers, from the nut's side on: one fret each. */
        val FINGERS: List<Digit> = listOf(Digit.Index, Digit.Middle, Digit.Ring, Digit.Little)

        /** How long the hand takes to move to another position, at most, in seconds. */
        const val SHIFT = 0.12

        /** Of the time between a note and the next one in another position, the share the hand holds the first. */
        const val HOLD_SHARE = 0.5

        /** How long a finger takes to come down onto its stop, at most, in seconds. */
        const val LEAD = 0.08

        /** The least time a finger takes to come down, in seconds: never in one frame. */
        const val QUICKEST = 0.02

        /** Of the gap to the pluck before, the share a finger may take to come down. */
        const val GAP_SHARE = 0.6

        /** How long a finger takes to come off its string, in seconds. */
        const val RELEASE = 0.05

        /** How high an idle finger hovers above the strings, in metres. */
        const val LIFT = 0.012

        /** The fingertip's pad: the bone's end lies this far above the string it presses, in metres. */
        const val PAD = 0.006

        /** Where the wrist hangs: across the board beyond the treble side, in metres (to tune by eye). */
        const val WRIST_ACROSS = 0.09

        /** Where the wrist hangs: behind the board's face, in metres (to tune by eye). */
        const val WRIST_BEHIND = 0.07

        /** How far the hand leans forward out of the neck's plane, radians (to tune by eye). */
        const val TILT = 0.3

        /** The hand the fingers reach from: loosely curled, the thumb across behind the neck (to tune by eye). */
        val SHAPE = HandShape(
            thumb = ThumbShape(opposition = 0.7, flex = 0.25),
            index = FingerShape(curl = 0.5),
            middle = FingerShape(curl = 0.5),
            ring = FingerShape(curl = 0.5),
            little = FingerShape(curl = 0.5),
            cup = 0.2,
            dipRatio = 0.45,
        )

        /** [share] (0 to 1, held there) eased in and out. NaN-guard: a share of no number is none. */
        fun smooth(share: Double): Double {
            // NaN-guard: a share of no number is none
            if (share != share) {
                return 0.0
            }

            val s = share.coerceIn(0.0, 1.0)

            return s * s * (3.0 - 2.0 * s)
        }

        private fun blend(from: Vec3, to: Vec3, share: Double): Vec3 = from + (to - from) * share
    }
}

/** [v] in this frame's own coordinates: the transposed basis times [v] (the basis is a rotation). */
internal fun Basis.transposedTimes(v: Vec3): Vec3 = Vec3(x = x.dot(v), y = y.dot(v), z = z.dot(v))
