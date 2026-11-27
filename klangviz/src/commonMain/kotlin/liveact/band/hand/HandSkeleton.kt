/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.peekandpoke.klang.viz.liveact.band.figure.Side

/** Where a joint is and how it is turned, in the wrist's frame: its [position] (metres) and its [basis]. */
data class JointFrame(val position: Vec3, val basis: Basis)

/**
 * Every joint of a posed hand ([HandSkeleton.forward]), in the order of [HandJoint]: each one's place and frame in the
 * wrist's frame.
 */
data class HandFrames(val frames: List<JointFrame>) {

    operator fun get(joint: HandJoint): JointFrame = frames[joint.ordinal]

    /** The same hand seen in the mirror of the wrist's plane x = 0: a right hand as the left one. */
    fun mirrored(): HandFrames = HandFrames(frames.map { JointFrame(position = it.position.mirrored(), basis = it.basis.mirrored()) })
}

/**
 * A hand's bones at rest, and where they go in a pose: forward kinematics for the 25 joints of [HandJoint].
 *
 * **The wrist's frame** (of the right hand): the wrist at the origin, y along the hand toward the fingers, z out of
 * the palm (the side the fingers bend to), x = y cross z toward the thumb. The left hand is its mirror image in the
 * plane x = 0 ([HandFrames.mirrored]): its thumb lies toward -x. Every joint's frame is the frame of the bone that
 * starts there (as WebXR has it; a tip takes its last bone's): y along the bone, z toward the palm's side, x = y cross
 * z, so a flexion is always a positive turn about the joint's x, for either hand.
 *
 * **At rest** ([HandPose] of zeros) the four metacarpals fan out of the carpus from their bases
 * ([FINGER_BASES], [FAN]), and the knuckles (MCP) lie on a gentle arc, the middle one farthest; every finger goes
 * straight on along its metacarpal, the thumb stands at its saddle ([THUMB_BASE], palmar and radial), along the index
 * metacarpal's line, in the palm's plane, its axis already turned out of the palm by [THUMB_PRONATION]. Each bone is
 * as long as [proportions] makes it of the hand's [length] (the wrist to the middle fingertip). The middle finger's
 * base lies so that its straight finger ends exactly [length] from the wrist.
 *
 * [length] in metres; one of no number, or not above 0, is [DEFAULT_LENGTH].
 */
class HandSkeleton(length: Double = DEFAULT_LENGTH, val proportions: HandProportions = HandProportions.BUCHHOLZ) {

    /** The hand's length, wrist to the middle fingertip, in metres. */
    val length: Double = if (length > 0.0 && length.isFinite()) length else DEFAULT_LENGTH

    /** A digit's bones in metres. */
    fun bones(digit: Digit): DigitBones {
        val share = proportions.of(digit)

        return DigitBones(
            metacarpal = share.metacarpal * length,
            proximal = share.proximal * length,
            middle = share.middle * length,
            distal = share.distal * length,
        )
    }

    /** Where a digit's metacarpal starts (its CMC), in the wrist's frame of the right hand, in metres. */
    fun base(digit: Digit): Vec3 {
        if (digit == Digit.Thumb) {
            return THUMB_BASE * length
        }

        val middle = proportions.middle
        val middleBase = 1.0 - middle.metacarpal - middle.phalanges
        val share = FINGER_BASES.getValue(digit)

        return Vec3(x = share.x, y = middleBase + share.y, z = share.z) * length
    }

    /** Every joint's place and frame in [pose], in the wrist's frame of the [side] hand ([HandSkeleton]). */
    fun forward(pose: HandPose, side: Side = Side.R): HandFrames {
        val frames = arrayOfNulls<JointFrame>(HandJoint.entries.size)

        frames[HandJoint.Wrist.ordinal] = JointFrame(position = Vec3.ZERO, basis = Basis.IDENTITY)
        thumb(pose.thumb, frames)

        for (digit in Digit.FINGERS) {
            finger(digit = digit, pose = pose.finger(digit), into = frames)
        }

        val right = HandFrames(frames.map { it ?: error("A joint was left out") })

        return when (side) {
            Side.R -> right
            Side.L -> right.mirrored()
        }
    }

    /** The thumb's four joints ([HandJoint.ThumbMetacarpal] on). */
    private fun thumb(pose: ThumbPose, into: Array<JointFrame?>) {
        val bones = bones(Digit.Thumb)
        val base = base(Digit.Thumb)
        // the saddle's two turns, from the index metacarpal's line, then the metacarpal's own axial turn
        val metacarpal = Basis.aboutZ(-(pose.cmcRadial + FAN.getValue(Digit.Index))) *
            Basis.aboutX(pose.cmcPalmar) *
            Basis.aboutY(-(THUMB_PRONATION + pose.cmcRotation))
        val mcp = base + metacarpal * (Vec3.Y * bones.metacarpal)
        val proximal = metacarpal * Basis.aboutX(pose.mcpFlex)
        val ip = mcp + proximal * (Vec3.Y * bones.proximal)
        val distal = proximal * Basis.aboutX(pose.ipFlex)
        val tip = ip + distal * (Vec3.Y * bones.distal)

        into[HandJoint.ThumbMetacarpal.ordinal] = JointFrame(position = base, basis = metacarpal)
        into[HandJoint.ThumbProximal.ordinal] = JointFrame(position = mcp, basis = proximal)
        into[HandJoint.ThumbDistal.ordinal] = JointFrame(position = ip, basis = distal)
        into[HandJoint.ThumbTip.ordinal] = JointFrame(position = tip, basis = distal)
    }

    /** A finger's five joints, from its metacarpal's base to its tip. */
    private fun finger(digit: Digit, pose: FingerPose, into: Array<JointFrame?>) {
        val joints = HandJoint.of(digit)
        val bones = bones(digit)
        val base = base(digit)
        val metacarpal = Basis.aboutZ(-FAN.getValue(digit)) * Basis.aboutX(pose.metacarpalFlex)
        val mcp = base + metacarpal * (Vec3.Y * bones.metacarpal)
        val proximal = metacarpal * Basis.aboutZ(-pose.mcpAbduction) * Basis.aboutX(pose.mcpFlex)
        val pip = mcp + proximal * (Vec3.Y * bones.proximal)
        val middle = proximal * Basis.aboutX(pose.pipFlex)
        val dip = pip + middle * (Vec3.Y * bones.middle)
        val distal = middle * Basis.aboutX(pose.dipFlex)
        val tip = dip + distal * (Vec3.Y * bones.distal)

        into[joints[0].ordinal] = JointFrame(position = base, basis = metacarpal)
        into[joints[1].ordinal] = JointFrame(position = mcp, basis = proximal)
        into[joints[2].ordinal] = JointFrame(position = pip, basis = middle)
        into[joints[3].ordinal] = JointFrame(position = dip, basis = distal)
        into[joints[4].ordinal] = JointFrame(position = tip, basis = distal)
    }

    companion object {
        /** A hand's length, the wrist to the middle fingertip: some 10.8 % of 1.78 m (from memory, to verify). */
        const val DEFAULT_LENGTH = 0.19

        /**
         * Where each finger's metacarpal starts, as shares of the hand's length: x and z as they are, y from the
         * middle finger's base ([base]). The bases sit close together in the carpus, the ring's and the little
         * finger's a little toward the palm (the transverse arch), the index's and the little finger's nearer the
         * wrist (so the middle knuckle lies farthest, the little finger's nearest). Guessed
         * from the bones' pictures, to tune by eye.
         */
        val FINGER_BASES: Map<Digit, Vec3> = mapOf(
            Digit.Index to Vec3(x = 0.065, y = -0.012, z = 0.0),
            Digit.Middle to Vec3(x = 0.0, y = 0.0, z = 0.0),
            Digit.Ring to Vec3(x = -0.072, y = 0.0, z = 0.010),
            Digit.Little to Vec3(x = -0.135, y = -0.020, z = 0.022),
        )

        /**
         * How each finger's metacarpal fans out of the carpus, radians, radial positive: so the knuckles spread
         * wider than the bases. To tune by eye.
         */
        val FAN: Map<Digit, Double> = mapOf(
            Digit.Index to deg(7.0),
            Digit.Middle to 0.0,
            Digit.Ring to deg(-6.0),
            Digit.Little to deg(-14.0),
        )

        /**
         * Where the thumb's saddle (CMC, on the trapezium) lies, as shares of the hand's length: radial of the index
         * base, a little nearer the wrist, and toward the palm. To tune by eye.
         */
        val THUMB_BASE = Vec3(x = 0.095, y = 0.05, z = 0.05)

        /**
         * How far the thumb's metacarpal is turned about its own axis at rest, radians: its pad faces partly the
         * fingers, not the palm's way (the thumb's nail sits at an angle to the fingers' nails). The rest look of the
         * thumb (KLANG-00495, "Decide before implementing"), to tune by eye; the opposition turns it further
         * ([ThumbPose.cmcRotation]).
         */
        val THUMB_PRONATION = deg(40.0)
    }
}
