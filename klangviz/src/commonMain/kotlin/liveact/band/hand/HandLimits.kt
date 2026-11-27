/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import kotlin.math.PI

/** Degrees as radians: the limits below are written in degrees, as the sources give them. */
internal fun deg(degrees: Double): Double = degrees * PI / 180.0

/** How far a joint turns, from [min] to [max] (radians). */
data class AngleRange(val min: Double, val max: Double) {

    /** [angle] held within the range. NaN-guard: an angle of no number is the joint at 0, held within the range. */
    fun clamp(angle: Double): Double {
        // NaN-guard: no number is the joint straight (0), as far as the range allows
        if (angle != angle) {
            return 0.0.coerceIn(min, max)
        }

        return angle.coerceIn(min, max)
    }

    companion object {
        /** A range given in degrees. */
        fun degrees(min: Double, max: Double): AngleRange = AngleRange(min = deg(min), max = deg(max))
    }
}

/**
 * How far each joint of a finger turns: the metacarpal's flexion at its base (CMC), the knuckle's (MCP) flexion and
 * its abduction (radial positive, measured from the metacarpal's own line), the middle joint (PIP) and the last
 * (DIP). Flexion is positive toward the palm, extension negative.
 */
data class FingerLimits(
    val metacarpalFlex: AngleRange,
    val mcpFlex: AngleRange,
    val mcpAbduction: AngleRange,
    val pipFlex: AngleRange,
    val dipFlex: AngleRange,
) {
    fun clamp(pose: FingerPose): FingerPose = FingerPose(
        metacarpalFlex = metacarpalFlex.clamp(pose.metacarpalFlex),
        mcpFlex = mcpFlex.clamp(pose.mcpFlex),
        mcpAbduction = mcpAbduction.clamp(pose.mcpAbduction),
        pipFlex = pipFlex.clamp(pose.pipFlex),
        dipFlex = dipFlex.clamp(pose.dipFlex),
    )
}

/**
 * How far the thumb's joints turn: the saddle (CMC) in the palm's plane ([cmcRadial], radial abduction, from the
 * index metacarpal's line), out of it ([cmcPalmar], palmar abduction), and the metacarpal's axial turn that comes
 * with opposition ([cmcRotation], pronation positive); then the MCP and the IP, flexion positive.
 */
data class ThumbLimits(
    val cmcRadial: AngleRange,
    val cmcPalmar: AngleRange,
    val cmcRotation: AngleRange,
    val mcpFlex: AngleRange,
    val ipFlex: AngleRange,
) {
    fun clamp(pose: ThumbPose): ThumbPose = ThumbPose(
        cmcRadial = cmcRadial.clamp(pose.cmcRadial),
        cmcPalmar = cmcPalmar.clamp(pose.cmcPalmar),
        cmcRotation = cmcRotation.clamp(pose.cmcRotation),
        mcpFlex = mcpFlex.clamp(pose.mcpFlex),
        ipFlex = ipFlex.clamp(pose.ipFlex),
    )
}

/** How far every joint of a hand turns ([ThumbLimits], [FingerLimits]); [clamp] holds a pose within them. */
data class HandLimits(
    val thumb: ThumbLimits,
    val index: FingerLimits,
    val middle: FingerLimits,
    val ring: FingerLimits,
    val little: FingerLimits,
) {
    /** A finger's limits; the thumb has its own ([thumb]). */
    fun finger(digit: Digit): FingerLimits = when (digit) {
        Digit.Thumb -> error("The thumb has limits of its own")
        Digit.Index -> index
        Digit.Middle -> middle
        Digit.Ring -> ring
        Digit.Little -> little
    }

    /** [pose] with every joint held within its limits. */
    fun clamp(pose: HandPose): HandPose = HandPose(
        thumb = thumb.clamp(pose.thumb),
        index = index.clamp(pose.index),
        middle = middle.clamp(pose.middle),
        ring = ring.clamp(pose.ring),
        little = little.clamp(pose.little),
    )

    companion object {
        /** The PIP's flexion, 104 degrees (the index's, review in Saf Health Work 2014, PMC4372184; for all four). */
        val PIP = AngleRange.degrees(min = 0.0, max = 104.0)

        /** The DIP's flexion, 68 degrees (the index's, the same review; for all four). */
        val DIP = AngleRange.degrees(min = 0.0, max = 68.0)

        /** The knuckle's extension: 20 degrees back (from memory, to verify). */
        const val MCP_EXTENSION = -20.0

        /**
         * The limits the hand is posed within. Verified: the index's MCP 80, PIP 104 and DIP 68 (PMC4372184); the
         * thumb's CMC radial abduction 63, palmar abduction 61, MCP flexion 60 and IP flexion 88 (Barakat et al.,
         * PMC3653006); the 2nd and 3rd CMC's flexion 11 and 7; the MCP's side to side some 22 to 32 for the index,
         * more for the little finger (PMC6436119). From memory, to verify: the thumb's axial turn in opposition
         * (some 60, put down in the research as Santello et al.'s; the exact source is not named yet), the 4th and
         * 5th CMC's flexion (15 and 25), the other fingers' MCP flexion (85, 90, 95: the fingers toward the little
         * one bend further), the abductions of the middle and ring fingers (20 each way), every extension (the MCP's
         * 20, the thumb's MCP 10 and IP 15) and the thumb's flexion in the palm's plane past the index line (10).
         */
        val DEFAULT = HandLimits(
            thumb = ThumbLimits(
                cmcRadial = AngleRange.degrees(min = -10.0, max = 63.0),
                cmcPalmar = AngleRange.degrees(min = 0.0, max = 61.0),
                cmcRotation = AngleRange.degrees(min = 0.0, max = 60.0),
                mcpFlex = AngleRange.degrees(min = -10.0, max = 60.0),
                ipFlex = AngleRange.degrees(min = -15.0, max = 88.0),
            ),
            index = FingerLimits(
                metacarpalFlex = AngleRange.degrees(min = 0.0, max = 11.0),
                mcpFlex = AngleRange.degrees(min = MCP_EXTENSION, max = 80.0),
                mcpAbduction = AngleRange.degrees(min = -25.0, max = 25.0),
                pipFlex = PIP,
                dipFlex = DIP,
            ),
            middle = FingerLimits(
                metacarpalFlex = AngleRange.degrees(min = 0.0, max = 7.0),
                mcpFlex = AngleRange.degrees(min = MCP_EXTENSION, max = 85.0),
                mcpAbduction = AngleRange.degrees(min = -20.0, max = 20.0),
                pipFlex = PIP,
                dipFlex = DIP,
            ),
            ring = FingerLimits(
                metacarpalFlex = AngleRange.degrees(min = 0.0, max = 15.0),
                mcpFlex = AngleRange.degrees(min = MCP_EXTENSION, max = 90.0),
                mcpAbduction = AngleRange.degrees(min = -20.0, max = 20.0),
                pipFlex = PIP,
                dipFlex = DIP,
            ),
            little = FingerLimits(
                metacarpalFlex = AngleRange.degrees(min = 0.0, max = 25.0),
                mcpFlex = AngleRange.degrees(min = MCP_EXTENSION, max = 95.0),
                mcpAbduction = AngleRange.degrees(min = -30.0, max = 30.0),
                pipFlex = PIP,
                dipFlex = DIP,
            ),
        )
    }
}
