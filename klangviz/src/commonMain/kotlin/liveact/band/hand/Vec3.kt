/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import kotlin.math.sqrt

/**
 * A point or a direction, in metres: the shared code's own small vector (three.js's is JS only), so what is worked out
 * with it and its specs run on the JVM as well: a hand's bones in the hand's frame, the desert's broken blocks.
 */
data class Vec3(val x: Double, val y: Double, val z: Double) {

    operator fun plus(o: Vec3): Vec3 = Vec3(x = x + o.x, y = y + o.y, z = z + o.z)

    operator fun minus(o: Vec3): Vec3 = Vec3(x = x - o.x, y = y - o.y, z = z - o.z)

    operator fun times(s: Double): Vec3 = Vec3(x = x * s, y = y * s, z = z * s)

    fun dot(o: Vec3): Double = x * o.x + y * o.y + z * o.z

    fun cross(o: Vec3): Vec3 = Vec3(x = y * o.z - z * o.y, y = z * o.x - x * o.z, z = x * o.y - y * o.x)

    fun length(): Double = sqrt(dot(this))

    fun distanceTo(o: Vec3): Double = (this - o).length()

    /** The same point seen in the mirror of the plane x = 0: a right hand's point as the left hand's. */
    fun mirrored(): Vec3 = Vec3(x = -x, y = y, z = z)

    /** Whether every part is a number (no NaN, no infinity). */
    fun isFinite(): Boolean = x.isFinite() && y.isFinite() && z.isFinite()

    companion object {
        val ZERO = Vec3(x = 0.0, y = 0.0, z = 0.0)
        val X = Vec3(x = 1.0, y = 0.0, z = 0.0)
        val Y = Vec3(x = 0.0, y = 1.0, z = 0.0)
        val Z = Vec3(x = 0.0, y = 0.0, z = 1.0)
    }
}
