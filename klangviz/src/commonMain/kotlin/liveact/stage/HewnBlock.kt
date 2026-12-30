/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.hash01
import kotlin.math.abs
import kotlin.math.atan2

/**
 * An old block of stone, [wide] by [high] by [deep] metres round its own middle, broken and worn by the dice of [seed]:
 * its edges are gone, a wide or a narrow strip each, two of its corners are knocked off, and one end is broken away at
 * a slant. A solid thing: every cut is closed by a face of its own, so nobody looks into it (until 2026-12-30 the
 * corners were holes in the walls of a hollow box: "these stones look like damaged parcels", the maintainer).
 *
 * How: a box, cut by one plane after the other ([cut]); what is left is always convex. Worked out once, when the land
 * is made.
 */
class HewnBlock(wide: Double, high: Double, deep: Double, seed: Double) {

    /** Its faces, each its corners in turn, counted against the clock as seen from outside. */
    val faces: List<List<Vec3>> = run {
        val x = wide / 2
        val y = high / 2
        val z = deep / 2
        var left = box(x = x, y = y, z = z)
        var die = 0

        fun roll(from: Double, to: Double): Double = from + (to - from) * hash01(seed * 13.7 + die++ * 3.1)

        // every edge worn off, its strip a little askew
        for (a in listOf(-1.0, 1.0)) {
            for (b in listOf(-1.0, 1.0)) {
                left = left.cut(out = Vec3(roll(-0.05, 0.05), a, b * roll(0.7, 1.3)), corner = Vec3(0.0, a * y, b * z), by = roll(0.05, 0.16))
                left = left.cut(out = Vec3(a, b * roll(0.7, 1.3), roll(-0.08, 0.08)), corner = Vec3(a * x, b * y, 0.0), by = roll(0.05, 0.20))
                left = left.cut(out = Vec3(a, roll(-0.08, 0.08), b * roll(0.7, 1.3)), corner = Vec3(a * x, 0.0, b * z), by = roll(0.05, 0.16))
            }
        }

        // one end broken away at a slant, from the top down, and a second break across it
        val end = if (roll(0.0, 1.0) < 0.5) -1.0 else 1.0
        val slant = roll(0.45, 0.9)
        val aside = roll(-0.35, 0.35)

        left = left.cut(out = Vec3(end, slant, aside), corner = Vec3(end * x, y, 0.0), by = roll(0.45, 0.8))
        left = left.cut(out = Vec3(end, slant * 0.3, -aside * 2.2), corner = Vec3(end * x, 0.0, 0.0), by = roll(0.10, 0.25))

        // two corners of the other end knocked off, an upper one well, the one across from it less
        val side = if (roll(0.0, 1.0) < 0.5) -1.0 else 1.0

        left = left.cut(
            out = Vec3(-end * roll(0.6, 1.0), roll(0.8, 1.2), side * roll(0.6, 1.0)),
            corner = Vec3(-end * x, y, side * z), by = roll(0.40, 0.65),
        )
        left.cut(
            out = Vec3(-end * roll(0.6, 1.0), roll(0.5, 1.0), -side * roll(0.8, 1.2)),
            corner = Vec3(-end * x, y, -side * z), by = roll(0.20, 0.35),
        )
    }

    /** Its faces as triangles, three numbers a corner, for a geometry. */
    fun triangles(): Array<Double> = faces.flatMap { face ->
        (1 until face.size - 1).flatMap { i -> listOf(face[0], face[i], face[i + 1]) }
    }.flatMap { listOf(it.x, it.y, it.z) }.toTypedArray()

    companion object {
        private fun unit(v: Vec3): Vec3 = v * (1.0 / v.length())

        private fun box(x: Double, y: Double, z: Double): List<List<Vec3>> = listOf(
            listOf(Vec3(x, -y, -z), Vec3(x, y, -z), Vec3(x, y, z), Vec3(x, -y, z)),
            listOf(Vec3(-x, -y, z), Vec3(-x, y, z), Vec3(-x, y, -z), Vec3(-x, -y, -z)),
            listOf(Vec3(-x, y, z), Vec3(x, y, z), Vec3(x, y, -z), Vec3(-x, y, -z)),
            listOf(Vec3(-x, -y, -z), Vec3(x, -y, -z), Vec3(x, -y, z), Vec3(-x, -y, z)),
            listOf(Vec3(-x, -y, z), Vec3(x, -y, z), Vec3(x, y, z), Vec3(-x, y, z)),
            listOf(Vec3(x, -y, -z), Vec3(-x, -y, -z), Vec3(-x, y, -z), Vec3(x, y, -z)),
        )

        /** What is left of these faces when all that lies outward of a plane is cut away: facing [out], [by] metres in from [corner]. */
        private fun List<List<Vec3>>.cut(out: Vec3, corner: Vec3, by: Double): List<List<Vec3>> {
            val n = unit(out)
            val at = n.dot(corner) - by
            val rim = mutableListOf<Vec3>()

            val kept = map { face ->
                face.indices.flatMap { i ->
                    val a = face[i]
                    val b = face[(i + 1) % face.size]
                    val da = n.dot(a) - at
                    val db = n.dot(b) - at
                    val here = if (da <= 0.0) listOf(a) else emptyList()

                    if ((da <= 0.0) == (db <= 0.0)) {
                        here
                    } else {
                        val cross = a + (b - a) * (da / (da - db))

                        // (each cut edge is walked once each way, by its two faces: its cut counted on the way out)
                        if (da <= 0.0) {
                            rim.add(cross)
                        }

                        here + cross
                    }
                }
            }.filter { it.size >= 3 }

            // the cut's own face: its corners in turn round their middle
            if (rim.size < 3) {
                return kept
            }

            val middle = rim.reduce { a, b -> a + b } * (1.0 / rim.size)
            val u = unit(n.cross(if (abs(n.y) < 0.9) Vec3(0.0, 1.0, 0.0) else Vec3(1.0, 0.0, 0.0)))
            val v = n.cross(u)

            return kept + listOf(rim.sortedBy { atan2((it - middle).dot(v), (it - middle).dot(u)) })
        }
    }
}
