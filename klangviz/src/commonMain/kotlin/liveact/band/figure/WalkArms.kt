/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A figure's arm as a walk swings it (KLANG-00500), for the left side (the right is its mirror), in metres:
 * [shoulder], the shoulder joint in the figure's own space at rest (x to its left, y up, z ahead); [upper], from the
 * shoulder to the elbow; [fore], from the elbow to the wrist.
 */
data class WalkArm(val shoulder: Point3, val upper: Double, val fore: Double) {

    /** How far the arm reaches with its elbow bent by [bend] (radians, 0 straight). */
    fun reachBent(bend: Double): Double = sqrt(upper * upper + fore * fore + 2 * upper * fore * cos(bend))

    /**
     * Where the wrist of [side] is, in the figure's own space, for the arms' [swing] (`WalkPose.swing`: 1 as the left
     * foot lands ahead, so the left arm back and the right one ahead) in a walk of [style]: on an arc about the
     * shoulder, the elbow bent at least [WalkStyle.elbowBend] and more as the arm comes forward, as an arm swings. So
     * the arm never goes straight, at any swing (the maintainer, 2026-11-29: "The arms have a little bit of the same
     * issue").
     */
    fun wristAt(side: Side, swing: Double, style: WalkStyle): Point3 {
        // ahead positive: the left arm goes back as the left foot lands ahead
        val ahead = -swing * side.sign
        val angle = REST + SWING * ahead
        // more bent from back to front, evenly: a bend that set in only past the middle was a jolt there
        val bend = style.elbowBend + FORWARD_BEND * (1 + ahead) / 2
        val reach = reachBent(bend)
        val dx = side.sign * OUT
        val dy = -cos(angle)
        val dz = sin(angle)
        val length = hypot(hypot(dx, dy), dz)

        return Point3(
            x = side.sign * shoulder.x + reach * dx / length,
            y = shoulder.y + reach * dy / length,
            z = shoulder.z + reach * dz / length,
        )
    }

    companion object {
        /** How far ahead of straight down the arm hangs at rest, in radians. */
        const val REST = 0.06

        /** How far the arm swings to either side of its rest at a full swing, in radians (about 15 degrees). */
        const val SWING = 0.26

        /** How much more the elbow bends with the arm all the way forward, in radians (about 17 degrees). */
        const val FORWARD_BEND = 0.3

        /** How far out from the body the wrist hangs, a share of the way down. */
        const val OUT = 0.08
    }
}
