/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import kotlin.math.floor

/**
 * The clouds of a land's sky, as they are painted once before the show (the maintainer, 2026-12-20: "none of the
 * nature scenes has a real 'sky', like clouds", and: "No per frame operations if possible. If we use noise per frame
 * it has to be precomputed"): a field that goes on where it began in both directions, so its picture can be laid
 * over the whole sky and drift for ever. A place in it is ([u], [v]), 1 its whole width.
 *
 * Three things are known of each place: how thick the big [billows] are, how thick the fine [wisps] (another field,
 * laid over the first at another size and pace, so the clouds change as they drift), and how much of the sun's light
 * the billows catch there ([lit]). The sun always stands the same way from the sky's picture (toward smaller v; the
 * picture is turned with the land's sun), so that light is known before the show too.
 */
object SkyClouds {

    /** How many of the largest cells the field holds along its width: a billow is about one of them. */
    const val CELLS = 4

    /** How many finer layers of noise lie on one another, each half as large and half as strong as the last. */
    const val LAYERS = 5

    /** How far toward the sun a place looks to see whether it faces it, as a share of the field's width. */
    const val SUNWARD = 6.0 / 512.0

    /** How strongly a slope toward the sun is lit ([lit]). */
    const val LIT_GAIN = 9.0

    /** How thick the billows are at ([u], [v]), 0 to 1 (about 0.5 in the mean). */
    fun billows(u: Double, v: Double): Double = field(u = u, v = v, seed = 11)

    /** How thick the wisps are at ([u], [v]), 0 to 1 (about 0.5 in the mean). */
    fun wisps(u: Double, v: Double): Double = field(u = u, v = v, seed = 47)

    /**
     * How much of the sun's light the billows catch at a place, 0 to 1, from how thick they are [here] and a step of
     * [SUNWARD] toward the sun ([sunward]: at v less that step): 0.5 where they lie level, more where they thin out
     * toward the sun (an edge that faces it), less where they thicken toward it (in their own shade).
     */
    fun lit(here: Double, sunward: Double): Double = (0.5 + LIT_GAIN * (here - sunward)).coerceIn(0.0, 1.0)

    private fun field(u: Double, v: Double, seed: Int): Double {
        var sum = 0.0
        var strong = 0.5
        var all = 0.0

        for (layer in 0 until LAYERS) {
            val cells = CELLS shl layer

            sum += strong * noise(x = u * cells, y = v * cells, cells = cells, seed = seed + layer)
            all += strong
            strong *= 0.5
        }

        return sum / all
    }

    /** A smooth noise over a lattice that repeats every [cells] cells. */
    private fun noise(x: Double, y: Double, cells: Int, seed: Int): Double {
        val xi = floor(x)
        val yi = floor(y)
        val fx = x - xi
        val fy = y - yi
        val sx = fx * fx * (3.0 - 2.0 * fx)
        val sy = fy * fy * (3.0 - 2.0 * fy)
        val x0 = wrap(i = xi.toInt(), cells = cells)
        val y0 = wrap(i = yi.toInt(), cells = cells)
        val x1 = wrap(i = x0 + 1, cells = cells)
        val y1 = wrap(i = y0 + 1, cells = cells)
        val near = hash(x = x0, y = y0, seed = seed)
        val far = hash(x = x0, y = y1, seed = seed)
        val low = near + (hash(x = x1, y = y0, seed = seed) - near) * sx
        val high = far + (hash(x = x1, y = y1, seed = seed) - far) * sx

        return low + (high - low) * sy
    }

    private fun wrap(i: Int, cells: Int): Int = ((i % cells) + cells) % cells

    /** A random number from 0 to 1 for the lattice point ([x], [y]). */
    private fun hash(x: Int, y: Int, seed: Int): Double {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177

        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)

        return (h and 0xFFFFFF) / 16777215.0
    }
}
