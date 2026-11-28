/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.peekandpoke.klang.viz.liveact.band.figure.Side

// A hand that holds something: where a stick lies in a curled hand, and how the hand is turned to hold one that goes
// a given way (KLANG-00495, the hands everywhere).

/** A line through a hand, in the wrist's frame ([HandSkeleton]): [at] a point on it, [along] its way (a unit vector). */
data class HeldLine(val at: Vec3, val along: Vec3)

/**
 * Where a stick held in [pose] lies in the [side] hand, in its wrist's frame: through the middle of the ring the
 * curled index makes ([HeldLine.at], where the thumb's pad holds the stick against it: the fulcrum of a matched grip)
 * and on through the little finger's ring, from there toward the index's ([HeldLine.along]): the way the stick comes
 * out of the hand between the thumb and the index. A curled finger's ring is the middle of its four joints from the
 * knuckle to the tip. In a grip that cascades (each finger curled a little more than the one before it, as the stick
 * presets are) the line runs across the palm on the slant, from the heel to the web of the thumb. Null where the two
 * rings lie in one place.
 */
fun HandSkeleton.heldLine(pose: HandPose, side: Side = Side.R): HeldLine? {
    val frames = forward(pose = pose, side = side)

    fun ringOf(digit: Digit): Vec3 {
        val joints = HandJoint.of(digit).drop(1)

        return joints.map { frames[it].position }.reduce { a, b -> a + b } * (1.0 / joints.size)
    }

    val fulcrum = ringOf(Digit.Index)
    val way = fulcrum - ringOf(Digit.Little)
    val length = way.length()

    // NaN-guard: a way of no number is no line (the comparison is false for NaN)
    if (!(length > MIN_WAY)) {
        return null
    }

    return HeldLine(at = fulcrum, along = way * (1.0 / length))
}

/**
 * The frame of a hand that holds something going [along] (where the hand is: the world, an instrument), whose own way
 * in the hand is [held] (in the wrist's frame: a [HeldLine.along]), its palm turned as near toward [palm] as that
 * allows: the hand is turned so that [held] goes [along], and about that line so that its palm (the frame's z) leans
 * toward [palm] as far as it can. Null where [held] or [along] has no length, or [palm] lies along [along], or the
 * palm's own z lies along [held] (or anything is no number).
 */
fun gripBasis(held: Vec3, along: Vec3, palm: Vec3): Basis? {
    // the hand's own frame round the held way: the way, the palm's part at right angles to it, and the third
    val own = handBasis(along = held, palm = Vec3.Z) ?: return null
    // the same where the hand is: the way to go, and the palm's wish at right angles to it
    val there = handBasis(along = along, palm = palm) ?: return null

    // a direction of the hand's frame, as it is turned where the hand is: its parts on the three axes round the held
    // way, taken onto the three round the way to go
    fun turned(v: Vec3): Vec3 = there.y * own.y.dot(v) + there.z * own.z.dot(v) + there.x * own.x.dot(v)

    return Basis(x = turned(Vec3.X), y = turned(Vec3.Y), z = turned(Vec3.Z))
}

/** Below this the way between two rings of a hand has no length to speak of, in metres. */
private const val MIN_WAY = 1e-6
