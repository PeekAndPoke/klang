/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.hash01
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A blossoming tree as a paper cut, for the Garden (KLANG-00576), after gfx-playground's `GardenCuts` (GFX-00065): two roots
 * spread like a stance, three boughs, a crown of clumps blown to one side, each clump in three tones. The warrior of the
 * Desert is in it for who looks twice: with a [shoot] it bears his spear, one straight shoot at its side.
 *
 * Worked out once, when the land is made; the dice are [seed]'s.
 */
class BlossomTree(seed: Int, private val mirrored: Boolean, shoot: Boolean) {

    /** What a piece is cut from: the wood's dark and lit side, the blossom's shade, body and light. */
    enum class Tone { WOOD, WOOD_LIT, SHADE, BODY, LIGHT }

    /** One flat piece: its corners in turn, round the tree's foot, y up, in shares of the tree's height. */
    class Piece(val corners: List<Pair<Double, Double>>, val tone: Tone)

    /** The pieces, each laid over the ones before it. */
    val pieces: List<Piece> = buildList {
        fun cut(corners: List<Pair<Double, Double>>, tone: Tone) {
            add(Piece(corners = corners.map { (x, y) -> x / HIGH to y / HIGH }, tone = tone))
        }

        fun limb(line: List<Pair<Double, Double>>, vararg wide: Double) {
            cut(corners = bough(line = line, wide = wide.toList()), tone = Tone.WOOD)
        }

        cut(corners = at(TRUNK), tone = Tone.WOOD)

        if (shoot) {
            limb(at(listOf(-14, 84, -40, 112, -60, 150, -66, 210, -68, 300, -70, 392)), 15.0, 12.0, 9.0, 7.0, 5.0, 1.0)
        }

        limb(at(listOf(-12, 160, -44, 200, -86, 236)), 22.0, 15.0, 8.0)
        limb(at(listOf(-2, 160, 4, 220, -2, 290)), 24.0, 17.0, 8.0)
        limb(at(listOf(8, 160, 48, 204, 104, 230, 160, 236)), 24.0, 17.0, 11.0, 5.0)
        cut(corners = at(TRUNK_LIT), tone = Tone.WOOD_LIT)

        // back to front; the clumps of a layer grow into one crown: all their shade first, their light last
        CROWN.forEachIndexed { l, layer ->
            val clumps = layer.mapIndexed { i, clump -> clump(of = clump, seed = seed * 100 + l * 10 + i) }

            for ((k, tone) in listOf(Tone.SHADE, Tone.BODY, Tone.LIGHT).withIndex()) {
                clumps.forEach { cut(corners = it[k], tone = tone) }
            }
        }

        if (shoot) {
            limb(at(listOf(-68, 250, -69, 320, -70, 392)), 6.0, 4.0, 1.0)
        }
    }

    /** [numbers] as places, x and y in turn, turned to the tree's side. */
    private fun at(numbers: List<Int>): List<Pair<Double, Double>> =
        numbers.chunked(2).map { (x, y) -> (if (mirrored) -x else x).toDouble() to y.toDouble() }

    /** A limb along [line], as wide as [wide] says at each of its places. */
    private fun bough(line: List<Pair<Double, Double>>, wide: List<Double>): List<Pair<Double, Double>> {
        val sides = line.indices.map { i ->
            val (ax, ay) = line[maxOf(0, i - 1)]
            val (bx, by) = line[minOf(line.size - 1, i + 1)]
            val long = hypot(bx - ax, by - ay)

            -(by - ay) / long * wide[i] / 2 to (bx - ax) / long * wide[i] / 2
        }

        return line.indices.map { line[it].first + sides[it].first to line[it].second + sides[it].second } +
            line.indices.reversed().map { line[it].first - sides[it].first to line[it].second - sides[it].second }
    }

    /** A clump of blossom: its shade, its body and its light, one smaller than the other, their edges ragged alike. */
    private fun clump(of: List<Int>, seed: Int): List<List<Pair<Double, Double>>> {
        val (x, y, wide, high) = of.map { it.toDouble() }
        val edge = List(CLUMP_CORNERS) { 0.84 + 0.3 * hash01(seed * 7.3 + it * 1.9) }

        return listOf(Triple(1.0, 0.0, 0.0), Triple(0.84, 6.0, 0.16 * high), Triple(0.5, 0.26 * wide, 0.36 * high)).map { (k, dx, dy) ->
            List(CLUMP_CORNERS) { i ->
                val a = i * 2.0 * PI / CLUMP_CORNERS

                (if (mirrored) -x else x) + dx + cos(a) * wide * k * edge[i] to y + dy + sin(a) * high * k * edge[i]
            }
        }
    }

    companion object {
        /** How high the crown reaches in the drawing's own units: a tree's height in them. */
        private const val HIGH = 372.0

        private const val CLUMP_CORNERS = 16

        private val TRUNK = listOf(
            -58, -5, -34, 14, -24, 44, -20, 90, -24, 140, -30, 176, 24, 182, 20, 140, 20, 90, 27, 46, 40, 16, 70, -5, 30, -3,
            12, 10, 4, 30, -6, 12, -22, -3,
        )
        private val TRUNK_LIT = listOf(12, 178, 24, 182, 20, 140, 20, 90, 27, 46, 40, 16, 70, -5, 46, -4, 24, 18, 12, 50, 10, 100)

        /** The crown's layers, back to front, each clump its middle (x, y) and its half width and height. */
        private val CROWN = listOf(
            listOf(
                listOf(-66, 262, 54, 30), listOf(4, 292, 72, 44), listOf(78, 272, 76, 40), listOf(150, 262, 60, 24),
                listOf(208, 256, 40, 13),
            ),
            listOf(listOf(-34, 306, 50, 32), listOf(2, 338, 40, 30), listOf(46, 310, 58, 34), listOf(110, 290, 54, 24)),
            listOf(listOf(-40, 240, 46, 20), listOf(34, 246, 60, 24), listOf(108, 244, 50, 18)),
        )
    }
}
