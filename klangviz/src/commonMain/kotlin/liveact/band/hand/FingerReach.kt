/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.peekandpoke.klang.viz.liveact.band.figure.Side
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * What a fingertip's reach found ([HandSkeleton.reach]): the hand's [pose] with the finger turned toward the target
 * (every joint within its limits), whether its tip [reached] the target within the tolerance, and how far it stayed
 * from it ([miss], metres; infinite where the target was no place).
 */
data class FingerReach(val pose: HandPose, val reached: Boolean, val miss: Double)

/** How near a fingertip must come to its target to have reached it, in metres: a tenth of a millimetre. */
const val REACH_TOLERANCE = 1e-4

/** How many halvings the reach takes to find the middle joint's angle: far below a hair's width. */
private const val REACH_STEPS = 60

/**
 * [finger]'s tip toward [target] (a place in the wrist's frame of the [side] hand), the rest of the hand as in [from]:
 * the finger's metacarpal stays as [from] has it. Solved in two steps, analytically but for one bounded bisection:
 *
 * 1. the knuckle's (MCP) abduction turns the finger's plane through the target: from the target's place seen from
 *    the knuckle, projected on the metacarpal's palm plane; held within its limits;
 * 2. in that plane the finger is a chain of three bones whose last joint (DIP) bends [dipRatio] of the middle one's
 *    (PIP) angle: two unknowns. How far the tip lies from the knuckle depends on the middle joint alone and shrinks
 *    as it bends, so a bisection over the middle joint's range finds the distance the target asks for; the knuckle's
 *    flexion then turns the chain onto it. A target too far is reached for with the finger straight, one too near
 *    with the middle joint bent as far as it goes; each angle is held within its limits. The last joint follows
 *    within its own limits, in the solving as in the pose; the middle joint is sought from straight (0) on, never
 *    bent backward, whatever its range allows.
 *
 * The pose is held within [limits]; [FingerReach.reached] says whether the tip came within [tolerance] of the target.
 * NaN-guard: a target that is no place leaves [from] as it is (within its limits), not reached. The thumb has no reach
 * of its own here.
 */
fun HandSkeleton.reach(
    finger: Digit,
    target: Vec3,
    from: HandPose = HandPose(),
    side: Side = Side.R,
    dipRatio: Double = HandShape.DIP_RATIO,
    limits: HandLimits = HandLimits.DEFAULT,
    tolerance: Double = REACH_TOLERANCE,
): FingerReach {
    require(finger != Digit.Thumb) { "The thumb has no reach of its own" }

    val start = limits.clamp(from)

    if (!target.isFinite()) {
        return FingerReach(pose = start, reached = false, miss = Double.POSITIVE_INFINITY)
    }

    val goal = if (side == Side.L) target.mirrored() else target
    // NaN-guard: a ratio of no number is the usual one
    val k = if (dipRatio != dipRatio) HandShape.DIP_RATIO else dipRatio.coerceIn(0.0, 1.0)
    val range = limits.finger(finger)
    val joints = HandJoint.of(finger)
    val at = forward(start)
    val metacarpal = at[joints[0]].basis
    val v = goal - at[joints[1]].position
    // the target from the knuckle, in the metacarpal's frame
    val lx = metacarpal.x.dot(v)
    val ly = metacarpal.y.dot(v)
    val lz = metacarpal.z.dot(v)
    val was = start.finger(finger)

    // 1. the finger's plane through the target (a target behind the knuckle lies in the same plane, turned round)
    val abduction = when {
        hypot(lx, ly) < 1e-12 -> was.mcpAbduction
        ly >= 0.0 -> range.mcpAbduction.clamp(atan2(lx, ly))
        else -> range.mcpAbduction.clamp(atan2(-lx, -ly))
    }
    val u = lx * sin(abduction) + ly * cos(abduction)
    val w = lz

    // 2. the planar chain: the middle joint by the distance, then the knuckle by the direction
    val bones = bones(finger)
    // the last joint as the pose will hold it: its share of the middle one's angle, within its own limits
    fun chainX(pip: Double): Double =
        bones.proximal + bones.middle * cos(pip) + bones.distal * cos(pip + range.dipFlex.clamp(k * pip))

    fun chainY(pip: Double): Double = bones.middle * sin(pip) + bones.distal * sin(pip + range.dipFlex.clamp(k * pip))

    fun spanAt(pip: Double): Double = hypot(chainX(pip), chainY(pip))

    val distance = hypot(u, w)
    // the span shrinks as the middle joint bends from straight: a middle joint bent backward is not sought
    val lo = maxOf(range.pipFlex.min, 0.0)
    val hi = range.pipFlex.max
    val pip = when {
        distance >= spanAt(lo) -> lo
        distance <= spanAt(hi) -> hi
        else -> {
            var near = lo
            var far = hi

            for (step in 0 until REACH_STEPS) {
                val mid = (near + far) / 2

                if (spanAt(mid) > distance) {
                    near = mid
                } else {
                    far = mid
                }
            }

            (near + far) / 2
        }
    }
    val mcp = range.mcpFlex.clamp(wrapAngle(atan2(w, u) - atan2(chainY(pip), chainX(pip))))
    val pose = limits.clamp(
        start.withFinger(
            digit = finger,
            pose = was.copy(mcpFlex = mcp, mcpAbduction = abduction, pipFlex = pip, dipFlex = k * pip),
        )
    )
    val miss = forward(pose)[HandJoint.tipOf(finger)].position.distanceTo(goal)

    return FingerReach(pose = pose, reached = miss <= tolerance, miss = miss)
}

/** [angle], a difference of two directions (-2 pi to 2 pi), brought into -pi to pi. */
private fun wrapAngle(angle: Double): Double = when {
    angle > PI -> angle - 2 * PI
    angle < -PI -> angle + 2 * PI
    else -> angle
}
