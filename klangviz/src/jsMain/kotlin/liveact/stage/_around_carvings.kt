/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import org.w3c.dom.CanvasLineCap
import org.w3c.dom.CanvasLineJoin
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.ROUND
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// The carvings in the standing stones round the audience (Around, Surrounding.Stones): fine lines cut into each
// stone's face, every stone with a draw of its own from one set of patterns. The maintainer, 2026-12-17: "For the
// 'stone henge' surroundings we need more deliberate and finer carvings in the stones", and of the patterns shown:
// "We keep all of the pattern", "I have no rules for combinations... Let us just try". The place is old and its
// makers know nothing of the band (the maintainer, the same day: "this should be an old place, and it's makers have
// no idea of the band"): megalith art, three scripts nobody reads, plain lines, and sound as they may have seen it
// (rings on water, a string's harmonics, sand on a sounding plate).
//
// Drawn as a relief, like the painter's other detail: grey where the face is plain, darker the deeper a line is cut.

/** One pattern: how high it is for its width ([high], times the half width it is given), and how it is drawn. */
private class Pattern(val high: Double, val draw: Carver.(x: Double, y: Double, w: Double) -> Unit)

/**
 * Cuts patterns into stones on [g], in the painter's metres with up as more, by the numbers of [dice]; a cut line is
 * [line] metres wide. The face is at [level] (a relief's plain grey, 0 to 1).
 */
internal class Carver(
    private val g: CanvasRenderingContext2D,
    private val dice: Dice,
    private val line: Double,
    private val level: Double,
) {
    /** A whole number from [from] to [to], both among them. */
    private fun count(from: Int, to: Int): Int = min(to, from + (dice.roll() * (to - from + 1)).toInt())

    /** Whether a coin with [chance] of yes says yes. */
    private fun coin(chance: Double = 0.5): Boolean = dice.roll() < chance

    /** One way or the other: 1 or -1. */
    private fun way(): Double = if (coin()) 1.0 else -1.0

    /**
     * Cuts the line through [xy] (x, y, x, y ...), [wide] times a line's width: a soft slope to either side and the
     * deep cut in its middle, so its walls catch the light.
     */
    private fun cut(xy: List<Double>, wide: Double = 1.0) {
        g.lineCap = CanvasLineCap.ROUND
        g.lineJoin = CanvasLineJoin.ROUND
        // (the deeper cut stays where two meet: a later line's soft slope does not fill an earlier line's deep)
        g.globalCompositeOperation = DEEPER

        for ((width, depth) in listOf(2.4 to 0.45, 1.0 to 1.0)) {
            g.strokeStyle = shade(depth)
            g.lineWidth = line * wide * width
            g.beginPath()
            g.moveTo(xy[0], xy[1])

            for (i in 2 until xy.size step 2) {
                g.lineTo(xy[i], xy[i + 1])
            }

            g.stroke()
        }
    }

    /** A cup: a round hollow at ([x], [y]), [wide] times a line's width across. */
    private fun cup(x: Double, y: Double, wide: Double = 1.6) {
        g.globalCompositeOperation = DEEPER

        for ((width, depth) in listOf(1.6 to 0.45, 1.0 to 1.0)) {
            g.fillStyle = shade(depth)
            g.beginPath()
            g.arc(x, y, line * wide * width / 2, 0.0, 2 * PI)
            g.fill()
        }
    }

    /** The grey of a cut [depth] deep (0 the face, 1 the deepest). */
    private fun shade(depth: Double): String {
        val n = (level * (1 - DEEP * depth) * 255).toInt()

        return "rgb($n,$n,$n)"
    }

    /** The points of a curve round ([x], [y]) from the angle [a0] to [a1], its radius going from [r0] to [r1]. */
    private fun curve(x: Double, y: Double, r0: Double, r1: Double, a0: Double, a1: Double, steps: Int = 72): List<Double> =
        (0..steps).flatMap { i ->
            val f = i.toDouble() / steps
            val r = r0 + (r1 - r0) * f
            val a = a0 + (a1 - a0) * f

            listOf(x + r * cos(a), y + r * sin(a))
        }

    private fun ring(x: Double, y: Double, r: Double, wide: Double = 1.0) =
        cut(curve(x, y, r0 = r, r1 = r, a0 = 0.0, a1 = 2 * PI), wide)

    /** The points of [steps] + 1 places from [x0] to [x1], each as high as [at] says for 0 to 1 along. */
    private fun graph(x0: Double, x1: Double, steps: Int = 96, at: (Double) -> Double): List<Double> =
        (0..steps).flatMap { i -> listOf(x0 + (x1 - x0) * i / steps, at(i.toDouble() / steps)) }

    // megalith art

    private fun spiral(x: Double, y: Double, w: Double) {
        val from = dice.between(0.0, 2 * PI)

        cut(curve(x, y, r0 = line, r1 = w * 0.72, a0 = from, a1 = from + way() * 2 * PI * dice.between(2.2, 3.2)))
    }

    private fun twinSpirals(x: Double, y: Double, w: Double) {
        val turns = 2 * PI * dice.between(1.8, 2.5) + PI

        cut(curve(x - w * 0.47, y, r0 = line, r1 = w * 0.44, a0 = PI, a1 = PI + turns))
        cut(curve(x + w * 0.47, y, r0 = line, r1 = w * 0.44, a0 = 0.0, a1 = turns))
    }

    private fun tripleSpiral(x: Double, y: Double, w: Double) {
        val turned = dice.between(0.0, 2 * PI)

        for (k in 0 until 3) {
            val a = turned + k * 2 * PI / 3

            cut(curve(x + w * 0.42 * cos(a), y + w * 0.42 * sin(a), r0 = line, r1 = w * 0.36, a0 = a + PI, a1 = a + PI + 2 * PI * 2.0))
        }
    }

    private fun cupAndRing(x: Double, y: Double, w: Double) {
        val rings = count(3, 4)

        for (k in 1..rings) {
            ring(x, y, w * 0.62 * k / rings)
        }

        cup(x, y)

        // the groove that runs out of many of them
        if (coin(0.6)) {
            val a = -dice.between(0.3, PI - 0.3)

            cut(listOf(x, y, x + w * 0.78 * cos(a), y + w * 0.78 * sin(a)))
        }
    }

    private fun zigzag(x: Double, y: Double, w: Double) {
        val rows = count(1, 3)
        val teeth = count(5, 8)
        val amp = w * 0.09

        for (j in 0 until rows) {
            val at = y + (j - (rows - 1) / 2.0) * amp * 1.9

            cut((0..2 * teeth).flatMap { k -> listOf(x - w * 0.8 + 1.6 * w * k / (2 * teeth), at + if (k % 2 == 0) -amp else amp) })
        }
    }

    private fun lozenges(x: Double, y: Double, w: Double) {
        val n = count(3, 5)
        val a = w * 0.8 / n
        val b = w * 0.2
        val nested = coin(0.6)

        for (k in 0 until n) {
            val cx = x - w * 0.8 + a * (2 * k + 1)

            cut(listOf(cx - a, y, cx, y - b, cx + a, y, cx, y + b, cx - a, y))

            if (nested) {
                cut(listOf(cx - a / 2, y, cx, y - b / 2, cx + a / 2, y, cx, y + b / 2, cx - a / 2, y), wide = 0.7)
            }
        }
    }

    private fun cups(x: Double, y: Double, w: Double) {
        val n = count(5, 9)
        val rows = count(1, 2)

        for (j in 0 until rows) {
            for (k in 0 until n) {
                cup(x - w * 0.7 + 1.4 * w * (k + 0.5 * (j % 2)) / n, y + (j - (rows - 1) / 2.0) * w * 0.16)
            }
        }
    }

    private fun arcs(x: Double, y: Double, w: Double) {
        val n = count(3, 5)
        val up = coin(0.7)
        val foot = if (up) y - w * 0.35 else y + w * 0.35

        for (k in 1..n) {
            val r = w * 0.7 * k / n

            cut(curve(x, foot, r0 = r, r1 = r, a0 = if (up) 0.0 else PI, a1 = if (up) PI else 2 * PI, steps = 40))
        }
    }

    private fun wavyLine(x: Double, y: Double, w: Double) {
        val waves = count(3, 6)

        cut(graph(x - w * 0.8, x + w * 0.8) { f -> y + w * 0.1 * sin(2 * PI * waves * f) })
    }

    // writing: three scripts nobody reads

    /** One sign of staves: an upright with a branch or two, [s] wide and [high] to either side of [y]. */
    private fun sign(x: Double, y: Double, s: Double, high: Double) {
        cut(listOf(x, y - high, x, y + high), wide = 0.8)

        when (count(0, 6)) {
            0 -> cut(listOf(x, y + high, x + s, y + high * 0.4, x, y - high * 0.1), wide = 0.8)
            1 -> cut(listOf(x, y + high * 0.5, x + s, y - high * 0.5), wide = 0.8)
            2 -> {
                cut(listOf(x - s, y + high, x, y + high * 0.1), wide = 0.8)
                cut(listOf(x + s, y + high, x, y + high * 0.1), wide = 0.8)
            }

            3 -> {
                cut(listOf(x, y + high * 0.8, x + s, y + high), wide = 0.8)
                cut(listOf(x, y + high * 0.2, x + s, y + high * 0.4), wide = 0.8)
            }

            4 -> cut(listOf(x - s, y - high * 0.5, x + s, y + high * 0.5), wide = 0.8)
            5 -> cut(listOf(x, y - high, x + s, y - high * 0.3, x, y + high * 0.3), wide = 0.8)
            else -> Unit
        }
    }

    private fun staves(x: Double, y: Double, w: Double, high: Double) {
        val n = count(6, 9)

        for (k in 0 until n) {
            sign(x = x - w * 0.84 + 1.68 * w * k / (n - 1), y = y, s = w * 0.1, high = high * 0.76)
        }
    }

    private fun strokesOnALine(x: Double, y: Double, w: Double, high: Double) {
        cut(listOf(x - w * 0.9, y, x + w * 0.9, y), wide = 0.7)

        var at = x - w * 0.82

        while (at < x + w * 0.7) {
            val n = count(1, 4)
            val kind = count(0, 3)
            val step = max(w * 0.06, line * 2.6)

            for (k in 0 until n) {
                val sx = at + k * step

                when (kind) {
                    0 -> cut(listOf(sx, y, sx, y + high * 0.8), wide = 0.8)
                    1 -> cut(listOf(sx, y, sx, y - high * 0.8), wide = 0.8)
                    2 -> cut(listOf(sx, y - high * 0.8, sx, y + high * 0.8), wide = 0.8)
                    else -> cut(listOf(sx - step / 2, y - high * 0.7, sx + step / 2, y + high * 0.7), wide = 0.8)
                }
            }

            at += n * step + w * 0.13
        }
    }

    private fun dotsAndBars(x: Double, y: Double, w: Double, high: Double) {
        var at = x - w * 0.8

        while (at < x + w * 0.66) {
            val bars = count(0, 3)
            val dots = count(if (bars == 0) 1 else 0, 3)
            val wide = w * 0.22

            for (b in 0 until bars) {
                cut(listOf(at, y - high * 0.75 + b * high * 0.5, at + wide, y - high * 0.75 + b * high * 0.5))
            }

            for (d in 0 until dots) {
                cup(at + wide * (d + 0.5) / dots, y - high * 0.75 + bars * high * 0.5 + high * 0.1, wide = 1.3)
            }

            at += wide + w * 0.14
        }
    }

    /** One or two bands of [script] between ruled lines. */
    private fun bands(x: Double, y: Double, w: Double, script: (Double, Double, Double, Double) -> Unit) {
        val n = count(1, 2)
        val high = w * 0.13

        for (k in 0 until n) {
            val at = y + (k - (n - 1) / 2.0) * high * 3.0

            cut(listOf(x - w * 0.92, at - high * 1.3, x + w * 0.92, at - high * 1.3), wide = 0.7)
            cut(listOf(x - w * 0.92, at + high * 1.3, x + w * 0.92, at + high * 1.3), wide = 0.7)
            script(x, at, w, high)
        }
    }

    /** A column of signs between two long rules, read upward. */
    private fun column(x: Double, y: Double, w: Double) {
        val half = w * 0.3
        val high = w * 1.1
        val signs = 6

        cut(listOf(x - half, y - high, x - half, y + high), wide = 0.7)
        cut(listOf(x + half, y - high, x + half, y + high), wide = 0.7)

        for (k in 0 until signs) {
            sign(x = x, y = y - high + 2 * high * (k + 0.5) / signs, s = half * 0.6, high = high / signs * 0.6)
        }
    }

    // lines

    private fun fan(x: Double, y: Double, w: Double, hangs: Boolean) {
        val high = w * 1.5
        val up = if (hangs) -1.0 else 1.0
        val foot = y - up * high / 2
        val rays = listOf(5, 7, 9)[count(0, 2)]
        val spread = dice.between(0.9, 1.25) / 2

        for (k in 0 until rays) {
            val a = (k - (rays - 1) / 2.0) / ((rays - 1) / 2.0) * spread
            val dx = sin(a)
            val dy = cos(a)
            val reach = min(high / dy, if (abs(dx) > 1e-6) w * 0.95 / abs(dx) else high)

            val from = w * 0.2

            cut(
                xy = listOf(x + dx * from, foot + up * dy * from, x + dx * reach, foot + up * dy * reach),
                wide = if (k % 2 == 0) 1.0 else 0.8,
            )
        }

        for (r in listOf(0.2, 0.3)) {
            cut(curve(x, foot, r0 = w * r, r1 = w * r, a0 = if (hangs) PI else 0.0, a1 = if (hangs) 2 * PI else PI, steps = 24), wide = 0.8)
        }
    }

    private fun chevrons(x: Double, y: Double, w: Double) {
        val n = count(3, 5)
        val up = way()
        val high = w * 1.0

        for (k in 0 until n) {
            val at = y - high / 2 + high * (k + 0.5) / n
            val dip = high / n * 0.42 * up

            cut(listOf(x - w * 0.95, at - dip, x, at + dip, x + w * 0.95, at - dip))
        }
    }

    private fun flutes(x: Double, y: Double, w: Double) {
        val n = listOf(5, 7, 9)[count(0, 2)]
        val high = w * 1.2
        val shape = count(0, 2)

        for (k in 0 until n) {
            val f = (k - (n - 1) / 2.0) / ((n - 1) / 2.0)
            val short = when (shape) {
                0 -> 0.45 * abs(f)
                1 -> 0.5 * f * f
                else -> 0.0
            }

            cut(listOf(x + f * w * 0.9, y - high / 2, x + f * w * 0.9, y + high / 2 - high * short), wide = if (k % 2 == 0) 1.0 else 0.7)
        }

        cut(listOf(x - w * 0.96, y - high / 2 - line, x + w * 0.96, y - high / 2 - line))
    }

    private fun risingSun(x: Double, y: Double, w: Double) {
        val foot = y - w * 0.4
        val radius = w * 0.8
        val rings = count(2, 4)
        val rays = listOf(7, 9, 13)[count(0, 2)]

        for (k in 1..rings) {
            cut(curve(x, foot, r0 = radius * 0.62 * k / rings, r1 = radius * 0.62 * k / rings, a0 = 0.0, a1 = PI, steps = 40))
        }

        for (k in 0 until rays) {
            val a = PI * (k + 0.5) / rays

            cut(listOf(x + radius * 0.7 * cos(a), foot + radius * 0.7 * sin(a), x + radius * cos(a), foot + radius * sin(a)), wide = 0.8)
        }

        cut(listOf(x - radius, foot, x + radius, foot))
    }

    private fun steps(x: Double, y: Double, w: Double) {
        val high = w * 1.0
        val foot = y - high / 2
        val stairs = count(3, 4)

        for (j in 0 until count(2, 3)) {
            val k = 1 - j * 0.28
            val left = mutableListOf(-w * 0.92 * k, 0.0)

            for (i in 0 until stairs) {
                left += listOf(-w * 0.92 * k * (1 - i.toDouble() / stairs), high * k * (i + 1) / stairs)
                left += listOf(-w * 0.92 * k * (1 - (i + 1.0) / stairs), high * k * (i + 1) / stairs)
            }

            // up the left side, down the right one
            val right = left.chunked(2).reversed().flatMap { (px, py) -> listOf(-px, py) }

            cut((left + right).chunked(2).flatMap { (px, py) -> listOf(x + px, foot + py) })
        }
    }

    private fun lattice(x: Double, y: Double, w: Double) {
        val n = count(3, 4)
        val wide = w * 0.9
        val high = w * 0.9
        val x0 = x - wide
        val y0 = y - high / 2

        for (k in 0..n) {
            val f = k.toDouble() / n

            cut(listOf(x0 + 2 * wide * f, y0, x0, y0 + high * f), wide = 0.7)
            cut(listOf(x0 + 2 * wide, y0 + high * f, x0 + 2 * wide * f, y0 + high), wide = 0.7)
            cut(listOf(x0 + 2 * wide * (1 - f), y0, x0 + 2 * wide, y0 + high * f), wide = 0.7)
            cut(listOf(x0, y0 + high * f, x0 + 2 * wide * (1 - f), y0 + high), wide = 0.7)
        }

        cut(listOf(x0, y0, x0 + 2 * wide, y0, x0 + 2 * wide, y0 + high, x0, y0 + high, x0, y0))
    }

    // sound

    private fun ripples(x: Double, y: Double, w: Double) {
        val rings = count(3, 5)

        // two stones thrown: their rings run through each other
        if (coin(0.4)) {
            for (side in listOf(-1.0, 1.0)) {
                for (k in 1..rings) {
                    ring(x + side * w * 0.3, y, w * 0.55 * k / rings, wide = 0.8)
                }

                cup(x + side * w * 0.3, y)
            }

            return
        }

        for (k in 1..rings) {
            ring(x, y, w * 0.68 * k / rings, wide = if (k % 2 == 1) 1.0 else 0.7)
        }

        cup(x, y)
    }

    private fun waveTrains(x: Double, y: Double, w: Double) {
        val rows = count(2, 3)
        val first = listOf(1.5, 2.0, 3.0)[count(0, 2)]

        for (j in 0 until rows) {
            val amp = w * 0.11 / (1 + 0.35 * j)
            val at = y - (j - (rows - 1) / 2.0) * w * 0.34

            // (each train swells and dies away)
            cut(graph(x - w * 0.85, x + w * 0.85) { f -> at + amp * sin(2 * PI * first * (j + 1) * f) * sin(PI * f).pow(0.7) })
        }
    }

    /** A string's harmonics: its whole length, its halves, its thirds ... each between its still points. */
    private fun harmonics(x: Double, y: Double, w: Double) {
        val rows = count(3, 4)

        for (j in 0 until rows) {
            val parts = j + 1
            val at = y + ((rows - 1) / 2.0 - j) * w * 0.34

            for (side in listOf(-1.0, 1.0)) {
                cut(graph(x - w * 0.82, x + w * 0.82) { f -> at + side * w * 0.12 * sin(PI * parts * f) }, wide = 0.8)
            }

            for (k in 0..parts) {
                cup(x - w * 0.82 + 1.64 * w * k / parts, at, wide = 1.3)
            }
        }
    }

    /** A voice: arcs spreading from a mouth. */
    private fun voice(x: Double, y: Double, w: Double) {
        val arcs = count(4, 5)
        val open = dice.between(0.5, 0.9)
        val up = if (coin(0.7)) 1.0 else -1.0
        val mouth = y - up * w * 0.55

        for (k in 1..arcs) {
            val r = w * 1.15 * k / arcs

            cut(
                xy = curve(x, mouth, r0 = r, r1 = r, a0 = up * PI / 2 - open, a1 = up * PI / 2 + open, steps = 32),
                wide = if (k % 2 == 1) 1.0 else 0.7,
            )
        }

        cup(x, mouth)
    }

    /** A melody: cups as high as its notes over a ground line, each on its stem. */
    private fun melody(x: Double, y: Double, w: Double) {
        val notes = count(7, 10)
        val ground = y - w * 0.3
        var step = count(1, 4)

        cut(listOf(x - w * 0.85, ground, x + w * 0.85, ground), wide = 0.8)

        for (k in 0 until notes) {
            step = (step + count(-2, 2)).coerceIn(0, 5)

            val nx = x - w * 0.75 + 1.5 * w * k / (notes - 1)
            val ny = ground + (step + 1) * w * 0.1

            cut(listOf(nx, ground, nx, ny), wide = 0.5)
            cup(nx, ny)
        }
    }

    /**
     * A sand figure: the lines sand gathers in on a square plate that sounds (the plate's still lines), within its
     * frame. Its lines are where `cos(n x) cos(m y) - cos(m x) cos(n y)` (or their sum) is nought.
     */
    private fun sandFigure(x: Double, y: Double, w: Double) {
        val (n, m) = listOf(1 to 2, 1 to 3, 2 to 3, 1 to 4, 3 to 4, 2 to 5)[count(0, 5)]
        val sign = way()
        val half = w * 0.75
        val cells = 28

        fun plate(i: Int, j: Int): Double {
            val px = PI * i / cells
            val py = PI * j / cells

            return cos(n * px) * cos(m * py) - sign * cos(m * px) * cos(n * py)
        }

        fun place(i: Double, j: Double) = listOf(x - half + 2 * half * i / cells, y - half + 2 * half * j / cells)

        g.lineCap = CanvasLineCap.ROUND

        for ((width, depth) in listOf(2.4 to 0.45, 1.0 to 1.0)) {
            g.strokeStyle = shade(depth)
            g.lineWidth = line * width
            g.beginPath()

            // cell by cell: where the plate's value changes its sign along an edge, the line crosses that edge
            for (i in 0 until cells) {
                for (j in 0 until cells) {
                    val corners = listOf(i to j, i + 1 to j, i + 1 to j + 1, i to j + 1)
                    val crossings = mutableListOf<List<Double>>()

                    for (k in 0 until 4) {
                        val (ai, aj) = corners[k]
                        val (bi, bj) = corners[(k + 1) % 4]
                        val a = plate(ai, aj)
                        val b = plate(bi, bj)

                        if ((a > 0) != (b > 0)) {
                            val f = a / (a - b)

                            crossings += place(ai + (bi - ai) * f, aj + (bj - aj) * f)
                        }
                    }

                    for (pair in crossings.chunked(2)) {
                        if (pair.size == 2) {
                            g.moveTo(pair[0][0], pair[0][1])
                            g.lineTo(pair[1][0], pair[1][1])
                        }
                    }
                }
            }

            g.stroke()
        }

        cut(listOf(x - half, y - half, x + half, y - half, x + half, y + half, x - half, y + half, x - half, y - half))
    }

    /** Every pattern there is: any of them may land on any stone. */
    private val patterns = listOf(
        Pattern(high = 1.5) { x, y, w -> spiral(x, y, w) },
        Pattern(high = 0.95) { x, y, w -> twinSpirals(x, y, w) },
        Pattern(high = 1.6) { x, y, w -> tripleSpiral(x, y, w) },
        Pattern(high = 1.45) { x, y, w -> cupAndRing(x, y, w) },
        Pattern(high = 0.5) { x, y, w -> zigzag(x, y, w) },
        Pattern(high = 0.5) { x, y, w -> lozenges(x, y, w) },
        Pattern(high = 0.36) { x, y, w -> cups(x, y, w) },
        Pattern(high = 0.78) { x, y, w -> arcs(x, y, w) },
        Pattern(high = 0.3) { x, y, w -> wavyLine(x, y, w) },
        Pattern(high = 0.85) { x, y, w -> bands(x, y, w, ::staves) },
        Pattern(high = 0.85) { x, y, w -> bands(x, y, w, ::strokesOnALine) },
        Pattern(high = 0.85) { x, y, w -> bands(x, y, w, ::dotsAndBars) },
        Pattern(high = 2.3) { x, y, w -> column(x, y, w) },
        Pattern(high = 1.5) { x, y, w -> fan(x, y, w, hangs = false) },
        Pattern(high = 1.5) { x, y, w -> fan(x, y, w, hangs = true) },
        Pattern(high = 1.0) { x, y, w -> chevrons(x, y, w) },
        Pattern(high = 1.3) { x, y, w -> flutes(x, y, w) },
        Pattern(high = 0.85) { x, y, w -> risingSun(x, y, w) },
        Pattern(high = 1.05) { x, y, w -> steps(x, y, w) },
        Pattern(high = 0.95) { x, y, w -> lattice(x, y, w) },
        Pattern(high = 1.45) { x, y, w -> ripples(x, y, w) },
        Pattern(high = 1.15) { x, y, w -> waveTrains(x, y, w) },
        Pattern(high = 1.4) { x, y, w -> harmonics(x, y, w) },
        Pattern(high = 1.25) { x, y, w -> voice(x, y, w) },
        Pattern(high = 0.85) { x, y, w -> melody(x, y, w) },
        Pattern(high = 1.6) { x, y, w -> sandFigure(x, y, w) },
    )

    /**
     * Carves the stone at [x], its foot at [base], [width] wide and [height] tall, leaning by [lean] (as the
     * painter's monolith): patterns one over the other up its face, each as wide as the stone is there, none twice
     * in a row, from above [from] metres up (what is below, the audience's rows hide); on some stones strokes along
     * one edge as well.
     */
    fun stone(x: Double, base: Double, width: Double, height: Double, lean: Double, from: Double) {
        val half = width / 2

        // how wide a pattern may be at a height (0 to 1 up the stone): the stone narrows toward its broken top
        // (and a margin to its edges, the maintainer, 2026-12-17: "bit more space to the edges of the stones, except for the
        // vertical ones that are meant to be at the edges": the strokes along an edge below stay there)
        fun room(up: Double): Double = half * INSIDE * (if (up < 0.55) 1.0 else max(0.45, 1.0 - (up - 0.55) * 1.3))

        var at = max(0.06 * height, from - base)
        var last: Pattern? = null

        // (nothing above [TOP], the maintainer, 2026-12-17: "Some of the carvings in the stones sit to far to the top")
        while (at < (TOP - 0.04) * height) {
            val up = at / height
            val w = room(min(up + 0.1, 0.95))
            // (a stone too narrow for a line's width takes nothing: its patterns would run together)
            val fits = patterns.filter { it !== last && at + it.high * w <= TOP * height && w * 0.1 >= line }

            if (fits.isEmpty()) {
                break
            }

            val pattern = fits[count(0, fits.size - 1)]
            val high = pattern.high * w
            val middle = (at + high / 2) / height

            pattern.draw(this, x + lean * middle * height, base + at + high / 2, w)
            // (room between two patterns, the maintainer, 2026-12-17: "Little bit of space between them")
            at += high + GAP * height
            last = pattern
        }

        // strokes along an edge, as on the old boundary stones: counted in groups, read upward
        if (coin(0.35)) {
            val side = way()
            var up = max(0.05, (from - base) / height)

            while (up < 0.6) {
                val long = half * (if (coin(0.33)) 0.14 else 0.08)
                val edge = x + side * half * 0.9 + lean * up * height

                cut(listOf(edge - side * long, base + up * height, edge, base + up * height), wide = 0.8)
                up += max(line * 2.6 / height, if (coin(0.33)) 0.03 else 0.012)
            }
        }
    }

    companion object {
        /** How much darker than the face the deepest of a cut is, 0 to 1 of the face's grey. */
        const val DEEP = 0.8

        /** The room between two patterns on a stone, of the stone's height. */
        const val GAP = 0.075

        /** How a cut is laid on what is cut already: the darker of the two stays. */
        const val DEEPER = "darken"

        /**
         * How far up a stone its patterns may reach, of its height: below its broken shoulders (the lowest of them is
         * at 0.72, see the painter's monolith), so none runs into the slope of its top.
         */
        const val TOP = 0.7

        /** How much of a stone's half width a pattern may take: the rest is the margin to its edges. */
        const val INSIDE = 0.64
    }
}
