/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import kotlin.math.cos
import kotlin.math.sin

/**
 * A turn: the three axes of a frame ([x], [y], [z], each a unit vector) as seen in its parent's frame. A rotation
 * matrix by its columns, kept plain so the hand's bones need nothing but this and [Vec3].
 */
data class Basis(val x: Vec3, val y: Vec3, val z: Vec3) {

    /** [v], given in this frame, as seen in the parent's frame. */
    operator fun times(v: Vec3): Vec3 = x * v.x + y * v.y + z * v.z

    /** The frame [child] (given in this frame) as seen in the parent's frame: this turn, then [child]'s. */
    operator fun times(child: Basis): Basis = Basis(x = this * child.x, y = this * child.y, z = this * child.z)

    /** The determinant: 1 for a proper turn, -1 for a mirrored one. */
    fun determinant(): Double = x.dot(y.cross(z))

    /**
     * The same turn seen in the mirror of the plane x = 0, kept a proper (right-handed) frame: the mirrored y and z,
     * and the x that completes them ([Vec3.cross]), which is the mirrored x turned round. A right hand's joint frame
     * as the left hand's: its bone and its palm side mirrored, its x pointing to the other side of the finger.
     */
    fun mirrored(): Basis {
        val my = y.mirrored()
        val mz = z.mirrored()

        return Basis(x = my.cross(mz), y = my, z = mz)
    }

    companion object {
        val IDENTITY = Basis(x = Vec3.X, y = Vec3.Y, z = Vec3.Z)

        /** A turn by [angle] radians about x, by the right hand's rule: y toward z. */
        fun aboutX(angle: Double): Basis {
            val c = cos(angle)
            val s = sin(angle)

            return Basis(x = Vec3.X, y = Vec3(x = 0.0, y = c, z = s), z = Vec3(x = 0.0, y = -s, z = c))
        }

        /** A turn by [angle] radians about y, by the right hand's rule: z toward x. */
        fun aboutY(angle: Double): Basis {
            val c = cos(angle)
            val s = sin(angle)

            return Basis(x = Vec3(x = c, y = 0.0, z = -s), y = Vec3.Y, z = Vec3(x = s, y = 0.0, z = c))
        }

        /** A turn by [angle] radians about z, by the right hand's rule: x toward y. */
        fun aboutZ(angle: Double): Basis {
            val c = cos(angle)
            val s = sin(angle)

            return Basis(x = Vec3(x = c, y = s, z = 0.0), y = Vec3(x = -s, y = c, z = 0.0), z = Vec3.Z)
        }
    }
}
