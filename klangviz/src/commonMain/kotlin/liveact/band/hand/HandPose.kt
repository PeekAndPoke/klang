/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

/**
 * A finger's joint angles (radians; flexion positive toward the palm): the metacarpal's flexion at its base (the
 * palm's cup), the knuckle's (MCP) flexion and abduction (radial positive, from the metacarpal's own line), the
 * middle joint (PIP) and the last (DIP). Within the limits only where [HandLimits.clamp] held it so.
 */
data class FingerPose(
    val metacarpalFlex: Double = 0.0,
    val mcpFlex: Double = 0.0,
    val mcpAbduction: Double = 0.0,
    val pipFlex: Double = 0.0,
    val dipFlex: Double = 0.0,
)

/**
 * The thumb's joint angles (radians): the saddle (CMC) radially in the palm's plane from the index metacarpal's line
 * ([cmcRadial]) and out of it toward the palm's side ([cmcPalmar]), the metacarpal's axial turn ([cmcRotation],
 * pronation: its pad turns toward the fingers), the MCP's and the IP's flexion.
 */
data class ThumbPose(
    val cmcRadial: Double = 0.0,
    val cmcPalmar: Double = 0.0,
    val cmcRotation: Double = 0.0,
    val mcpFlex: Double = 0.0,
    val ipFlex: Double = 0.0,
)

/** A hand's joint angles: the thumb's and each finger's. The same for a left and a right hand. */
data class HandPose(
    val thumb: ThumbPose = ThumbPose(),
    val index: FingerPose = FingerPose(),
    val middle: FingerPose = FingerPose(),
    val ring: FingerPose = FingerPose(),
    val little: FingerPose = FingerPose(),
) {
    /** A finger's angles; the thumb has its own ([thumb]). */
    fun finger(digit: Digit): FingerPose = when (digit) {
        Digit.Thumb -> error("The thumb has a pose of its own")
        Digit.Index -> index
        Digit.Middle -> middle
        Digit.Ring -> ring
        Digit.Little -> little
    }

    /** The pose with [digit]'s angles [pose] in place of its own; the thumb has its own ([thumb]). */
    fun withFinger(digit: Digit, pose: FingerPose): HandPose = when (digit) {
        Digit.Thumb -> error("The thumb has a pose of its own")
        Digit.Index -> copy(index = pose)
        Digit.Middle -> copy(middle = pose)
        Digit.Ring -> copy(ring = pose)
        Digit.Little -> copy(little = pose)
    }
}
