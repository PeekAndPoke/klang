/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.measures.REVERSE
import io.peekandpoke.klang.viz.liveact.theatre.Sky
import io.peekandpoke.klang.viz.liveact.theatre.TheatreTiers
import kotlinx.browser.document
import org.w3c.dom.CanvasFillRule
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.EVENODD
import org.w3c.dom.HTMLCanvasElement
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// How the surroundings' shapes are drawn (Around): once, as the stage is built, onto two canvases, by code and the
// same every time (each shape's numbers come from a seeded stream, Dice). A caricature: bold dark shapes, no detail.
//
// Each surrounding goes into its own colour channel of the pictures (Surrounding.ordinal: red, green, blue), so one
// texture holds all three, and a turn from one to the next is a uniform. Each row of shapes, the near ones and those
// further back, has a picture of its own (Row); in a channel, 1 is a shape of that row, 0 nothing. What is drawn in
// metres: the canvas's transform turns them into its pixels. The finest limbs are kept some pixels wide and fade as
// they get thinner, so they do not shimmer as the camera moves.

/** A stream of numbers from 0 to 1, the same every time for the same [salt]: what makes a shape the same every time. */
internal class Dice(private val salt: Double) {
    private var n = 0

    /** The next number, 0 to 1. */
    fun roll(): Double {
        n++

        return hash01(salt + n * 1.618034)
    }

    /** The next number, between [from] and [to]. */
    fun between(from: Double, to: Double): Double = from + (to - from) * roll()
}

/** A row of the shapes of a picture: the near ones, or the ones further back. Each has a picture of its own. */
internal enum class Row { Near, Deep }

/** Where the shapes beside the stage are drawn from and to, in the painter's metres: its picture's inner and outer edge. */
private const val DRAWN_FROM = 4.0
private const val DRAWN_TO = DRAWN_FROM + Around.SIDE_TO - Around.SIDE_FROM

/**
 * A picture of the shapes left and right of the stage (see [Around]), [width] by [height] pixels: the audience's left
 * in its left half; of the shapes only those of [row], drawn whole and at full strength. The other row's are rolled
 * as well, so each surrounding's shapes are of the same place in both pictures.
 */
internal fun paintSides(row: Row, width: Int, height: Int): HTMLCanvasElement = packed(width = width, height = height) { g, surrounding ->
    val wide = DRAWN_TO - DRAWN_FROM
    val perX = width / 2 / wide
    val perY = height / Around.SIDE_HIGH
    val half = width / 2.0

    for (way in listOf(-1, 1)) {
        g.save()
        g.setTransform(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
        g.beginPath()
        g.rect(if (way < 0) 0.0 else half, 0.0, half, height.toDouble())
        g.clip()
        // drawn in metres outward (d, from DRAWN_FROM at the picture's inner edge) and up from the floor (y): on the audience's right as it
        // is, on its left mirrored, both toward the stage at the picture's middle
        if (way < 0) {
            g.setTransform(-perX, 0.0, 0.0, -perY, DRAWN_TO * perX, height.toDouble())
        } else {
            g.setTransform(perX, 0.0, 0.0, -perY, half - DRAWN_FROM * perX, height.toDouble())
        }

        val painter = Painter(g = g, dice = Dice(salt = 11.0 * (surrounding.ordinal + 1) + 3.0 * way), pixels = min(perX, perY), only = row)

        when (surrounding) {
            Surrounding.Forest -> painter.forestBeside()
            Surrounding.Ruins -> painter.ruinsBeside()
            Surrounding.Stones -> painter.stonesBeside()
        }

        g.restore()
    }
}

/**
 * A picture of the horizon round the audience (see [Around]), [width] by [height] pixels: along the ring from one end
 * to the other; of the shapes only those of [row], as [paintSides] draws them.
 */
internal fun paintFar(row: Row, width: Int, height: Int): HTMLCanvasElement =
    far(row = row, relief = false, width = width, height = height)

/**
 * The relief of the horizon's near shapes, a picture laid out as [paintFar]'s: how far a shape's surface stands out,
 * place by place, from 0 (deep in a joint) to 1, [LEVEL] where it is plain and where nothing is. Painted, not worked
 * out (the maintainer, 2026-11-22: "painted maps would be better"): a wall's courses of blocks and the stones round
 * its arches, a column's flutes, a standing stone in facets (its carvings: [paintStoneCarvings]).
 */
internal fun paintFarRelief(width: Int, height: Int): HTMLCanvasElement =
    far(row = Row.Near, relief = true, width = width, height = height)

/**
 * The carvings in the standing stones round the audience, a picture laid out as [paintFar]'s but finer (a cut line
 * is a pixel and a third of it wide): how deep the stone is cut, place by place, [LEVEL] where its face is plain and
 * where nothing is. A picture of its own, with the stones alone: the other surroundings have no such lines, and at
 * the fineness these need, a third channel each would be paid for nothing. See [Carver].
 */
internal fun paintStoneCarvings(width: Int, height: Int): HTMLCanvasElement {
    val out = canvas(width = width, height = height)
    val g = out.getContext("2d") as CanvasRenderingContext2D

    g.fillStyle = grey(LEVEL)
    g.fillRect(0.0, 0.0, width.toDouble(), height.toDouble())

    // the same stones at the same places as [far] draws them: the same painter
    farPainter(g = g, surrounding = Surrounding.Stones, row = Row.Near, relief = true, carvings = true, width = width, height = height)
        .stonesFar(Horizon(reach = Around.FAR_WRAP * Around.FAR_RADIUS))

    return out
}

/**
 * The painter of [surrounding]'s shapes round the audience on [g], a picture of [width] by [height]: drawn in metres
 * along the ring (s, 0 straight ahead of the band, to the audience's right for more) and up (y), by the surrounding's
 * own dice. One place for both the shapes and the stones' carvings, so the two lie on each other.
 */
private fun farPainter(
    g: CanvasRenderingContext2D,
    surrounding: Surrounding,
    row: Row,
    relief: Boolean,
    carvings: Boolean,
    width: Int,
    height: Int,
): Painter {
    val reach = Around.FAR_WRAP * Around.FAR_RADIUS
    val perX = width / (2 * reach)
    val perY = height / Around.FAR_SPAN

    g.setTransform(perX, 0.0, 0.0, -perY, reach * perX, height + Around.FAR_FLOOR * perY)

    return Painter(
        g = g,
        dice = Dice(salt = 101.0 * (surrounding.ordinal + 1)),
        pixels = min(perX, perY),
        only = row,
        relief = relief,
        carvings = carvings,
    )
}

private fun far(row: Row, relief: Boolean, width: Int, height: Int): HTMLCanvasElement = packed(
    width = width,
    height = height,
    ground = if (relief) grey(LEVEL) else "#000000",
) { g, surrounding ->
    val painter = farPainter(
        g = g, surrounding = surrounding, row = row, relief = relief, carvings = false, width = width, height = height,
    )
    val horizon = Horizon(reach = Around.FAR_WRAP * Around.FAR_RADIUS)

    when (surrounding) {
        Surrounding.Forest -> painter.forestFar(horizon)
        Surrounding.Ruins -> painter.ruinsFar(horizon)
        Surrounding.Stones -> painter.stonesFar(horizon)
    }
}

/**
 * A picture of [width] by [height] pixels with each surrounding drawn by [paint] in its own channel: each is drawn
 * white on a clear canvas, put on [ground], turned to its channel's colour and added.
 */
private fun packed(
    width: Int,
    height: Int,
    ground: String = "#000000",
    paint: (CanvasRenderingContext2D, Surrounding) -> Unit,
): HTMLCanvasElement {
    val w = width.toDouble()
    val h = height.toDouble()
    val out = canvas(width = width, height = height)
    val o = out.getContext("2d") as CanvasRenderingContext2D
    val each = canvas(width = width, height = height)
    val g = each.getContext("2d") as CanvasRenderingContext2D

    o.fillStyle = "#000000"
    o.fillRect(0.0, 0.0, w, h)

    for (surrounding in Surrounding.entries) {
        g.setTransform(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
        g.globalCompositeOperation = "source-over"
        g.globalAlpha = 1.0
        g.clearRect(0.0, 0.0, w, h)
        paint(g, surrounding)

        g.setTransform(1.0, 0.0, 0.0, 1.0, 0.0, 0.0)
        g.globalAlpha = 1.0
        g.globalCompositeOperation = "destination-over"
        g.fillStyle = ground
        g.fillRect(0.0, 0.0, w, h)
        g.globalCompositeOperation = "multiply"
        g.fillStyle = CHANNELS[surrounding.ordinal]
        g.fillRect(0.0, 0.0, w, h)

        o.globalCompositeOperation = "lighter"
        o.drawImage(each, 0.0, 0.0)
    }

    return out
}

/** A canvas of its own, never put into the page. */
private fun canvas(width: Int, height: Int): HTMLCanvasElement {
    val canvas = document.createElement("canvas") as HTMLCanvasElement

    canvas.width = width
    canvas.height = height

    return canvas
}

/**
 * How far to either side of a path into the wood no tree stands, in metres along the horizon's ring: a path where each
 * stair that runs all the way down (TheatreTiers.lowerStairs) leaves the theatre (the maintainer, 2026-12-12: "leave
 * paths between the trees where the main stair ... exit into the woods"). Its crowns still lean over it.
 */
internal const val FOREST_PATH = 4.0

/** A relief's level where a surface is plain, 0 to 1: room to stand out from it and to sink into it. */
private const val LEVEL = 0.5

/** The grey of [level] (0 to 1), as a canvas's colour. */
private fun grey(level: Double): String {
    val n = (level.coerceIn(0.0, 1.0) * 255).toInt()

    return "rgb($n,$n,$n)"
}

/** The channel of each surrounding, by its place. */
private val CHANNELS = listOf("#ff0000", "#00ff00", "#0000ff")

/**
 * How high the horizon's shapes reach at a place along the ring ([top], in metres up), as the reverse total sees them
 * (the look back from behind the drummer over the audience, [REVERSE]): low in its middle, just over the audience's last
 * lights (they end some 12.6 m up there, as seen from that camera), and rising toward its left and right edges so they
 * frame it; and below the moon ([moonAt]), which they never cover.
 */
private class Horizon(val reach: Double) {
    /** Where the reverse total looks, as a round of the ring (radians, 0 straight ahead of the band). */
    val middle: Double = roundSeen(dx = REVERSE.at.first - REVERSE.pos.first, dz = REVERSE.at.third - REVERSE.pos.third)

    /** Where the moon stands over the ring, seen from the reverse total, in metres along it. */
    val moonAt: Double = roundSeen(dx = Sky.MOON.x, dz = Sky.MOON.z) * Around.FAR_RADIUS

    /** How high the shapes reach at [s] metres along the ring. */
    fun top(s: Double): Double {
        val x = ((abs(s / Around.FAR_RADIUS - middle) - 0.2) / 0.36).coerceIn(0.0, 1.0)
        val high = LOW + (HIGH - LOW) * x * x * (3 - 2 * x)
        val m = abs(s - moonAt) / MOON_GAP

        return if (m < 1.0) min(high, UNDER_MOON + 1.4 * m * m) else high
    }

    /** Where a level look from the reverse total's camera along [dx], [dz] meets the ring: its round. */
    private fun roundSeen(dx: Double, dz: Double): Double {
        val px = REVERSE.pos.first
        val pz = REVERSE.pos.third
        val length = sqrt(dx * dx + dz * dz)
        val ux = dx / length
        val uz = dz / length
        val b = px * ux + pz * uz
        val c = px * px + pz * pz - Around.FAR_RADIUS * Around.FAR_RADIUS
        val t = -b + sqrt(b * b - c)

        return atan2(px + ux * t, pz + uz * t)
    }

    companion object {
        /** How high the shapes reach in the middle and at the sides, in metres up. */
        const val LOW = 15.2
        const val HIGH = 31.0

        /** Below the moon (its disc comes down to some 15.3 m), and how far to its sides, in metres. */
        const val UNDER_MOON = 14.0
        const val MOON_GAP = 6.0
    }
}

/**
 * Draws shapes onto [g] in metres, by the numbers of [dice]; [pixels] is how many of the picture's pixels a metre is at
 * least, so the finest limbs stay some pixels wide. Of the shapes just those of the row [only] are drawn, whole and
 * at full strength; the other row's leave no mark. With [relief], not the shapes are drawn but how far their
 * surfaces stand out (see [paintFarRelief]): the same shapes at the same places, plain at [LEVEL], their detail on them;
 * with [carvings] as well, a standing stone's detail is not its facets but the lines cut into it ([paintStoneCarvings]).
 */
private class Painter(
    val g: CanvasRenderingContext2D,
    val dice: Dice,
    val pixels: Double,
    val only: Row,
    val relief: Boolean = false,
    val carvings: Boolean = false,
) {
    /** Whether the shapes drawn just now leave no mark. */
    private var unseen = false

    /** The numbers of a relief's detail: its own, so the shapes are the same with and without it. */
    private val detail = Dice(salt = 977.0)

    /** Whether a relief's detail is drawn now. */
    private val carving: Boolean get() = relief && !unseen

    /** Draws [draw] within the shape through [xy] alone, and only onto what is there: a relief's detail on a shape. */
    private fun within(xy: List<Double>, draw: () -> Unit) {
        if (!carving) {
            return
        }

        g.save()
        g.beginPath()
        g.moveTo(xy[0], xy[1])

        for (i in 2 until xy.size step 2) {
            g.lineTo(xy[i], xy[i + 1])
        }

        g.closePath()
        g.clip()
        g.globalCompositeOperation = "source-atop"
        g.globalAlpha = 1.0
        draw()
        g.restore()
    }

    /** A fill that runs from the grey [from] at ([x0], [y0]) to the grey [to] at ([x1], [y1]): a surface that leans. */
    private fun lean(x0: Double, y0: Double, from: Double, x1: Double, y1: Double, to: Double) {
        val fill = g.createLinearGradient(x0, y0, x1, y1)

        fill.addColorStop(0.0, grey(from))
        fill.addColorStop(1.0, grey(to))
        g.fillStyle = fill
    }

    /** Shapes from now on leave no mark: nothing drawn behind what is there, whatever strength a shape sets. */
    private fun none() {
        unseen = true
        g.globalCompositeOperation = "destination-over"
        g.globalAlpha = 1.0
        g.fillStyle = "rgba(0,0,0,0)"
    }

    /** Shapes from now on near: white, over what is there. */
    fun near() {
        if (only == Row.Deep) {
            return none()
        }

        unseen = false
        g.globalCompositeOperation = "source-over"
        g.globalAlpha = 1.0
        g.fillStyle = if (relief) grey(LEVEL) else "#ffffff"
    }

    /** Shapes from now on further back: in a picture of their own, white, whole and at full strength. */
    fun far() {
        if (only == Row.Near) {
            return none()
        }

        unseen = false
        g.globalAlpha = 1.0
        g.globalCompositeOperation = "source-over"
        g.fillStyle = "#ffffff"
    }

    /** Shapes from now on cut out of what is there (an arch's opening). */
    fun cut() {
        if (unseen) {
            return
        }

        g.globalCompositeOperation = "destination-out"
        g.globalAlpha = 1.0
        g.fillStyle = "#ffffff"
    }

    /** A filled shape through the points [xy] (x, y, x, y, ...). */
    fun polygon(xy: List<Double>) {
        g.beginPath()
        g.moveTo(xy[0], xy[1])

        for (i in 2 until xy.size step 2) {
            g.lineTo(xy[i], xy[i + 1])
        }

        g.closePath()
        g.fill()
    }

    /** A filled disc. */
    fun disc(x: Double, y: Double, radius: Double) {
        g.beginPath()
        g.arc(x, y, radius, 0.0, 2 * PI)
        g.fill()
    }

    /** An arched opening cut from [left] to [right], from [bottom] up to where its arch springs at [spring]. */
    fun opening(left: Double, right: Double, bottom: Double, spring: Double) {
        cut()
        g.fillRect(left, bottom, right - left, spring - bottom)
        disc(x = (left + right) / 2, y = spring, radius = (right - left) / 2)
        near()

        if (!carving) {
            return
        }

        // the relief: the arch's stones stand out round it, a joint between each two
        val x = (left + right) / 2
        val radius = (right - left) / 2
        val deep = min(0.8, radius * 0.4)

        g.save()
        g.globalCompositeOperation = "source-atop"
        g.lineWidth = deep
        g.strokeStyle = grey(0.72)
        g.beginPath()
        g.arc(x, spring, radius + deep / 2, 0.0, PI)
        g.stroke()
        g.fillStyle = grey(0.72)
        g.fillRect(left - deep, bottom, deep, spring - bottom)
        g.fillRect(right, bottom, deep, spring - bottom)
        g.lineWidth = JOINT
        g.strokeStyle = grey(0.18)

        val stones = max(5, (PI * radius / 0.8).toInt())

        for (i in 0..stones) {
            val a = PI * i / stones

            g.beginPath()
            g.moveTo(x + cos(a) * radius, spring + sin(a) * radius)
            g.lineTo(x + cos(a) * (radius + deep), spring + sin(a) * (radius + deep))
            g.stroke()
        }

        g.restore()
    }

    /**
     * A piece of wall from [left] to [right], from [bottom] up to about [top], broken off: its top in steps of a few
     * blocks, each [rough] metres higher or lower.
     */
    fun broken(left: Double, right: Double, bottom: Double, top: Double, rough: Double) {
        val xy = mutableListOf(left, bottom)
        val steps = 3 + (dice.roll() * 3).toInt()

        for (i in 0 until steps) {
            val from = left + (right - left) * i / steps
            val to = left + (right - left) * (i + 1) / steps
            val y = top + dice.between(-rough, rough)

            xy += listOf(from, y, to - (to - from) * dice.between(0.0, 0.3), y)
        }

        xy += listOf(right, bottom)
        polygon(xy)

        // the relief: courses of blocks, each a little further out or in than the next, a joint between them; the
        // same courses along the whole ring, so one piece of wall goes on in the next
        within(xy) {
            var course = floor((bottom - Around.FAR_BASE) / COURSE).toInt()

            while (Around.FAR_BASE + course * COURSE < top + rough) {
                val y = Around.FAR_BASE + course * COURSE
                val shift = if (course % 2 == 0) 0.0 else BLOCK / 2
                var block = floor((left - shift) / BLOCK).toInt()

                while (shift + block * BLOCK < right) {
                    val x = shift + block * BLOCK

                    g.fillStyle = grey(0.4 + 0.24 * hash01(course * 17.3 + block * 3.1))
                    g.fillRect(x, y, BLOCK, COURSE)
                    g.fillStyle = grey(0.16)
                    g.fillRect(x, y, BLOCK, JOINT)
                    g.fillRect(x, y, JOINT * 1.3, COURSE)
                    block++
                }

                course++
            }
        }
    }

    /**
     * A limb from ([x], [y]) at [angle] from straight up, [length] long, [width] thick at its foot: it bends once on
     * its way, thins, and forks into two or three, which fork again, until they are as thin as the picture lets them
     * be. The thinner a limb, the fainter it is drawn.
     */
    fun limb(x: Double, y: Double, angle: Double, length: Double, width: Double, depth: Int) {
        val bent = angle + dice.between(-0.2, 0.2)
        val mx = x + sin(angle) * length * 0.5
        val my = y + cos(angle) * length * 0.5
        val ex = mx + sin(bent) * length * 0.5
        val ey = my + cos(bent) * length * 0.5
        val end = width * 0.72
        val mid = (width + end) / 2
        val shown = g.globalAlpha

        g.globalAlpha = shown * faint(mid)
        taper(x0 = x, y0 = y, w0 = width, x1 = mx, y1 = my, w1 = mid)
        taper(x0 = mx, y0 = my, w0 = mid, x1 = ex, y1 = ey, w1 = end)
        g.globalAlpha = shown

        if (end * pixels < FINEST || depth >= 8) {
            return
        }

        val forks = if (dice.roll() < 0.3) 3 else 2
        val way = if (dice.roll() < 0.5) 1.0 else -1.0

        for (i in 0 until forks) {
            val spread = dice.between(0.22, 0.5)
            val turn = when (i) {
                0 -> way * spread * 0.5
                1 -> -way * spread
                else -> way * spread * 1.5
            }
            // they reach for the sky again: the way they point is pulled back toward straight up
            val toward = (bent * 0.6 + turn).coerceIn(-1.3, 1.3)
            val share = if (i == 0) 0.85 else dice.between(0.55, 0.7)

            limb(x = ex, y = ey, angle = toward, length = length * dice.between(0.68, 0.84), width = end * share, depth = depth + 1)
        }
    }

    /** How strongly a limb [width] metres thick is drawn: full from some 3 pixels, fainter below. */
    private fun faint(width: Double): Double = ((width * pixels - 0.6) / 2.4).coerceIn(0.2, 1.0)

    /** A piece of a limb from ([x0], [y0]) [w0] thick to ([x1], [y1]) [w1] thick, round at its end. */
    private fun taper(x0: Double, y0: Double, w0: Double, x1: Double, y1: Double, w1: Double) {
        val dx = x1 - x0
        val dy = y1 - y0
        val length = sqrt(dx * dx + dy * dy)

        if (length <= 0.0) {
            return
        }

        val nx = -dy / length
        val ny = dx / length

        polygon(
            listOf(
                x0 + nx * w0 / 2, y0 + ny * w0 / 2,
                x1 + nx * w1 / 2, y1 + ny * w1 / 2,
                x1 - nx * w1 / 2, y1 - ny * w1 / 2,
                x0 - nx * w0 / 2, y0 - ny * w0 / 2,
            )
        )
        disc(x = x1, y = y1, radius = w1 / 2)

        if (!carving) {
            return
        }

        // the relief: round, highest along its middle
        val plain = g.fillStyle

        for ((share, level) in listOf(0.62 to 0.64, 0.28 to 0.78)) {
            g.fillStyle = grey(level)
            polygon(
                listOf(
                    x0 + nx * w0 / 2 * share, y0 + ny * w0 / 2 * share,
                    x1 + nx * w1 / 2 * share, y1 + ny * w1 / 2 * share,
                    x1 - nx * w1 / 2 * share, y1 - ny * w1 / 2 * share,
                    x0 - nx * w0 / 2 * share, y0 - ny * w0 / 2 * share,
                )
            )
        }

        g.fillStyle = plain
    }

    /**
     * A conifer at [x], its foot at [base], [height] tall, each its own (the maintainer, 2026-12-12: "a nicer model for
     * the conifer ... one that allows for an individual look of each. I like the general style"): a slender spruce
     * with drooping tiers, a broader fir with level ones, or an old one, sparse, a tier gone here and there, its top
     * often broken off; how many tiers, how far apart, how far each reaches to either side, how it leans and how much
     * bare trunk shows at its foot, all its own. The rows the land draws behind it (`vFir` in the vista's painting)
     * are the same tree.
     */
    fun conifer(x: Double, base: Double, height: Double) {
        val roll = dice.roll()
        val spruce = roll < 0.5
        val old = roll >= 0.75
        val slender = when {
            spruce -> dice.between(0.28, 0.36)
            old -> dice.between(0.3, 0.42)
            else -> dice.between(0.38, 0.48)
        }
        val width = height * slender
        val tiers = if (old) 5 + (dice.roll() * 4).toInt() else 7 + (dice.roll() * 5).toInt()
        val droop = when {
            spruce -> dice.between(0.25, 0.6)
            old -> dice.between(0.3, 0.7)
            else -> dice.between(-0.1, 0.15)
        }
        // symmetric by tendency (the maintainer, 2026-12-12: "a bit too ... uneven ... could be more symmetrical"):
        // a slight lean, each tier's reach and droop its own but nearly the same to either side
        val tilt = dice.between(-0.015, 0.015)
        val foot = if (old) dice.between(0.12, 0.25) else dice.between(0.04, 0.14)
        val broken = old && dice.roll() < 0.6
        val top = base + height
        // a broken top: the tiers end lower, and so does the trunk, as the vista's own conifers do (`vFir`): a bare
        // trunk above the crown read as a pole ("fat lines and not like trees", the maintainer, 2026-12-12)
        val crownTo = if (broken) base + height * 0.88 else top
        val trunk = width * 0.06

        polygon(
            listOf(
                x - trunk, base - 0.3,
                x + trunk, base - 0.3,
                x + trunk * 0.4 + tilt * height, crownTo,
                x - trunk * 0.4 + tilt * height, crownTo,
            )
        )

        val crownFrom = base + height * foot
        val shares = List(tiers) { dice.between(0.7, 1.3) }
        val sum = shares.sum()
        var below = crownFrom

        for (i in 0 until tiers) {
            val tall = shares[i] / sum * (crownTo - crownFrom)
            val above = below + tall
            // 1 at the lowest tier, toward 0 at the top
            val f = 1.0 - (below - crownFrom) / (crownTo - crownFrom)
            val gone = old && i > 0 && dice.roll() < 0.25
            val middle = x + tilt * (below - base)

            val tierReach = dice.between(0.85, 1.1)
            // the lower tiers hang the most, those near the top reach out almost level
            val tierHang = droop * tall * dice.between(0.8, 1.2) * (0.2 + 0.8 * f)

            for (side in listOf(-1.0, 1.0)) {
                val short = if (old && dice.roll() < 0.15) 0.5 else 1.0
                val reach = width / 2 * f.pow(0.85) * tierReach * dice.between(0.95, 1.05) * short
                val hang = tierHang * dice.between(0.95, 1.05)

                if (gone) {
                    continue
                }

                // a tier on one side: from the trunk well above it out to its tip, which hangs by the droop, and back
                // under it to the trunk below its foot, so each tier overlaps the one under it and the tree is one dark
                // mass with a toothed edge (the maintainer, 2026-12-12: the tiers read as loose chevrons); no relief
                // of its own, which drew lines inside the mass where the tiers overlap
                polygon(
                    listOf(
                        middle, above + tall * 0.6,
                        middle + side * reach, below + tall * 0.1 - hang,
                        middle + side * reach * 0.3, below + tall * 0.05 - hang * 0.6,
                        middle, below - tall * 0.3,
                    )
                )
            }

            below = above
        }
    }

    /**
     * A rough standing stone at [x], its foot at [base], [width] wide at its foot and [height] tall, leaning by [lean]
     * (metres across for a metre up): narrower toward its top, its edges and its top uneven.
     */
    fun monolith(x: Double, base: Double, width: Double, height: Double, lean: Double) {
        val half = width / 2

        // rough-hewn: nearly straight sides, a little narrower up high, a broken shoulder at the top
        fun at(across: Double, up: Double): List<Double> = listOf(x + across + lean * up * height, base + up * height)

        val xy = at(-half, 0.0) +
            at(-half * dice.between(0.9, 1.0), dice.between(0.35, 0.55)) +
            at(-half * dice.between(0.78, 0.9), dice.between(0.8, 0.88)) +
            at(-half * dice.between(0.3, 0.5), dice.between(0.98, 1.03)) +
            at(half * dice.between(0.1, 0.4), dice.between(0.9, 1.0)) +
            at(half * dice.between(0.75, 0.88), dice.between(0.72, 0.84)) +
            at(half * dice.between(0.9, 1.0), dice.between(0.3, 0.5)) +
            at(half, 0.0)

        polygon(xy)

        // the relief: hewn in a few large faces, each leaning its own way; or the lines cut into it, in a picture of
        // their own (the cracks it once had went with them: they read as carvings without a hand behind them)
        within(xy) {
            if (carvings) {
                // (what the audience's rows hide is left uncut)
                Carver(g = g, dice = detail, line = CARVED_PIXELS / pixels, level = LEVEL)
                    .stone(x = x, base = base, width = width, height = height, lean = lean, from = CARVED_FROM)

                return@within
            }

            lean(x0 = x - half, y0 = base, from = detail.between(0.3, 0.5), x1 = x + half, y1 = base + height * 0.3, to = detail.between(0.55, 0.75))
            g.fillRect(x - width, base, width * 2, height * 1.1)

            repeat(4) {
                val up = detail.between(0.05, 0.85)
                val across = detail.between(-0.5, 0.5) * width
                val wide = detail.between(0.5, 0.9) * width
                val high = detail.between(0.15, 0.3) * height
                val (ax, ay) = at(across, up)

                lean(
                    x0 = ax, y0 = ay, from = detail.between(0.25, 0.75),
                    x1 = ax + wide * detail.between(-1.0, 1.0), y1 = ay + high, to = detail.between(0.25, 0.75),
                )
                polygon(listOf(ax, ay, ax + wide, ay + high * detail.between(0.1, 0.5), ax + wide * 0.6, ay + high, ax - wide * 0.3, ay + high * 0.7))
            }
        }
    }

    /**
     * A column at [x], its foot at [base], [width] thick and [height] tall: with its capital where it stands whole
     * ([whole]), else broken off, its top jagged and slanting.
     */
    fun column(x: Double, base: Double, width: Double, height: Double, whole: Boolean) {
        // its base block
        g.fillRect(x - width * 0.7, base - 0.3, width * 1.4, width * 0.55 + 0.3)

        // the relief of its shaft: round, and fluted
        fun fluted(xy: List<Double>) = within(xy) {
            val round = g.createLinearGradient(x - width / 2, 0.0, x + width / 2, 0.0)

            round.addColorStop(0.0, grey(0.25))
            round.addColorStop(0.5, grey(0.8))
            round.addColorStop(1.0, grey(0.25))
            g.fillStyle = round
            g.fillRect(x - width, base, width * 2, height + width)
            g.fillStyle = "rgba(0,0,0,0.45)"

            for (i in 1..5) {
                g.fillRect(x - width / 2 + width * i / 6 - JOINT / 2, base, JOINT, height + width)
            }
        }

        if (whole) {
            val shaft = listOf(x - width / 2, base, x - width * 0.42, base + height, x + width * 0.42, base + height, x + width / 2, base)

            polygon(shaft)
            fluted(shaft)
            g.fillRect(x - width * 0.62, base + height, width * 1.24, width * 0.35)
            g.fillRect(x - width * 0.8, base + height + width * 0.35, width * 1.6, width * 0.4)

            return
        }

        val slant = dice.between(-0.25, 0.25) * width

        val shaft = listOf(
            x - width / 2, base,
            x - width * 0.44, base + height - slant,
            x - width * 0.15, base + height + dice.between(-0.4, 0.2) * width,
            x + width * 0.1, base + height - dice.between(0.1, 0.5) * width,
            x + width * 0.44, base + height + slant,
            x + width / 2, base,
        )

        polygon(shaft)
        fluted(shaft)
    }

    /** The forest beside the stage: bare giants and a few young trees before dark pines further back. */
    fun forestBeside() {
        near()

        var d = DRAWN_FROM + dice.between(0.6, 1.4)

        while (d < DRAWN_TO + 1.0) {
            stem(x = d, base = 0.0, width = dice.between(0.35, 0.8))
            d += dice.between(1.8, 3.6)
        }

        // behind them more stems, thinner and closer: beside the stage the wood is still the dead wood behind the
        // fence; conifers there, seen huge from the stage, fell apart into loose lit tiers
        far()
        d = DRAWN_FROM + dice.between(0.4, 1.0)

        while (d < DRAWN_TO + 2.0) {
            stem(x = d, base = 0.0, width = dice.between(0.25, 0.5))
            d += dice.between(1.0, 2.2)
        }
    }

    /**
     * A dead stem at [x], its foot at [base], [width] thick there: straight, a little leaning, on past the picture's
     * top, with a few short broken boughs, the stems of the wood behind the fence (`vStem` in the vista's painting,
     * drawn on `Woods`'s cards) as they stand beside the stage (the maintainer, 2026-12-12: from the stage the conifers
     * there fell apart into loose tiers; "standing in front of a forest ... you only see the stems").
     */
    fun stem(x: Double, base: Double, width: Double) {
        val top = Around.SIDE_HIGH + 2.0
        val lean = dice.between(-0.025, 0.025)

        polygon(
            listOf(
                x - width * 0.9, base - 0.3,
                x - width * 0.5, base + width * 1.2,
                x - width * 0.38 + lean * top, top,
                x + width * 0.38 + lean * top, top,
                x + width * 0.5, base + width * 1.2,
                x + width * 0.9, base - 0.3,
            )
        )

        val boughs = (dice.roll() * 4).toInt()

        for (i in 0 until boughs) {
            val y = base + dice.between(3.0, Around.SIDE_HIGH - 1.0)
            val side = if (dice.roll() < 0.5) -1.0 else 1.0

            // depth 8: a stub that does not fork
            limb(
                x = x + lean * (y - base),
                y = y,
                angle = side * dice.between(0.7, 1.3),
                length = dice.between(0.8, 2.4),
                width = width * dice.between(0.12, 0.2),
                depth = 8,
            )
        }
    }

    /**
     * The ruins beside the stage: a broken column near it and a drum fallen from it, then the arcade of a colossal
     * theatre, its arches whole in the lower tier but here and there a bay fallen in, the upper tier broken off lower
     * toward the stage; and further back its outer wall, higher still.
     */
    fun ruinsBeside() {
        near()
        column(x = 5.3 + dice.between(-0.2, 0.2), base = 0.0, width = 1.15, height = dice.between(4.0, 5.2), whole = false)
        polygon(listOf(6.1, -0.2, 6.15, 1.0, 7.5, 1.05, 7.55, -0.2))

        val from = 8.0 + dice.between(-0.3, 0.3)
        val module = 5.6
        val pier = 2.0
        var left = from

        while (left < DRAWN_TO + 1.0) {
            val share = (left - from) / (DRAWN_TO - from)
            // the lower tier's arches stand (their crowns at 6.8 m), unless the bay has fallen in
            val fallen = left > from && dice.roll() < 0.22
            val top = if (fallen) dice.between(3.8, 5.8) else (8.6 + 6.0 * share + dice.between(-1.0, 1.2)).coerceIn(7.9, 14.6)

            broken(left = left, right = left + module, bottom = -0.3, top = top, rough = 0.7)

            if (top > 8.9) {
                g.fillRect(left - 0.1, 8.0, module + 0.2, 0.45)
            }

            opening(left = left + pier, right = left + module, bottom = -0.3, spring = 5.0)

            if (top > 11.2) {
                opening(left = left + pier + 0.3, right = left + module - 0.3, bottom = 9.0, spring = 10.4)
            }

            left += module
        }

        // blocks fallen from it
        for (i in 0 until 4) {
            val x = dice.between(DRAWN_FROM + 0.8, DRAWN_TO)
            val w = dice.between(0.9, 1.8)
            val h = dice.between(0.5, 1.0)

            polygon(listOf(x - w / 2, -0.2, x - w / 2 + 0.1, h, x + w / 2, h - dice.between(0.0, 0.3), x + w / 2 + 0.1, -0.2))
        }

        // the outer wall behind, its arches whole: an outline with the openings in it
        far()
        g.beginPath()

        val wallFrom = 12.5
        val wallTo = DRAWN_TO + 2.0

        g.moveTo(wallFrom, -0.3)

        var x = wallFrom

        while (x < wallTo) {
            val y = 16.4 + dice.between(-0.6, 0.8)

            g.lineTo(x, y)
            x += dice.between(1.2, 2.6)
            g.lineTo(x, y)
        }

        g.lineTo(wallTo, -0.3)
        g.closePath()

        var bay = wallFrom + 2.2

        while (bay + 4.2 < wallTo) {
            g.moveTo(bay, -0.3)
            g.lineTo(bay, 11.0)
            g.arc(bay + 2.1, 11.0, 2.1, PI, 0.0, true)
            g.lineTo(bay + 4.2, -0.3)
            g.closePath()
            bay += 6.4
        }

        g.fill(CanvasFillRule.EVENODD)
    }

    /**
     * The standing stones beside the stage: a ring of rough monoliths, small near the stage and towering further out,
     * with one pair under its lintel, boulders at their feet, and smaller stones further back between them.
     */
    fun stonesBeside() {
        near()

        for ((at, wide, high) in STONES) {
            monolith(
                x = at + dice.between(-0.4, 0.4),
                base = -0.3,
                width = wide * dice.between(0.9, 1.1),
                height = high * dice.between(0.92, 1.06),
                lean = dice.between(-0.03, 0.03),
            )
        }

        // the lintel on the pair
        val lift = dice.between(-0.2, 0.2)

        polygon(listOf(13.6, 9.1 + lift, 13.8, 10.5, 19.6, 10.6 - lift, 19.9, 9.2))

        for (i in 0 until 5) {
            monolith(
                x = dice.between(DRAWN_FROM + 1.0, DRAWN_TO),
                base = -0.3,
                width = dice.between(0.9, 1.5),
                height = dice.between(0.8, 1.4),
                lean = dice.between(-0.2, 0.2),
            )
        }

        far()

        var d = DRAWN_FROM + dice.between(2.0, 3.0)

        while (d < DRAWN_TO + 2.0) {
            monolith(x = d, base = -0.3, width = dice.between(1.2, 2.0), height = dice.between(2.8, 5.8), lean = dice.between(-0.04, 0.04))
            d += dice.between(2.2, 3.4)
        }
    }

    /**
     * The forest round the audience: a row of dark conifers, each standing on its own, its neighbours of other heights
     * so their tops part (the maintainer, 2026-12-12: "the needle-trees around the stadium clump together"); no dead
     * snags, whose bare trunks read as poles ("fat lines and not like trees"); a path left open where each stair that
     * runs all the way down leaves the theatre ([FOREST_PATH]).
     * Nothing behind it in this picture: a dimmer row here stood on the same ring and looked close however dim it was
     * ("they appear to stand very close"); the rows further back are the land's (`vFirCard` on `Woods`'s cards),
     * which stand 100 m and more away, and leave the same paths.
     */
    fun forestFar(horizon: Horizon) {
        near()

        var s = -horizon.reach

        while (s < horizon.reach) {
            if (onPath(s)) {
                s += 1.0
                continue
            }

            val top = horizon.top(s) * dice.between(0.78, 1.04)

            // on the ground, not on the band's old foot 8 m up: under a land's light sky the gap showed
            conifer(x = s, base = Around.FAR_FLOOR, height = top - Around.FAR_FLOOR)

            s += dice.between(3.2, 5.2)
        }
    }

    /** Whether [s] metres along the ring lies on a path into the wood, where no tree stands ([FOREST_PATH]). */
    private fun onPath(s: Double): Boolean =
        TheatreTiers.lowerStairs.any { abs(s - it * Around.FAR_RADIUS) < FOREST_PATH }

    /**
     * The ruins round the audience: the outer wall of the colossal theatre, one building and not pieces put side by
     * side (the maintainer, 2026-12-19: "more interesting and look less like 'lego-bricks' put together"). One wall
     * all round, in bays of an arch each, three tiers with a cornice between them and a half column on each pier;
     * high at the sides and broken down toward the middle, crumbled course by course as a wall falls ([ruinTop]): the
     * piers stand longest, an arch between two of them breaks at its crown and leaves where it sprang. In it, part of
     * it, the great gate round the moon ([RUIN_GATE]), from whose edges the bays are counted, so no bay is cut by
     * it. Behind the low middle, dimmer, pieces of the wall's far side. Not much of it is left, and what has grown
     * since stands in it and behind it: cypresses and umbrella pines ([cypress], [stonePine]), bushes on its top,
     * creepers in its arches.
     */
    fun ruinsFar(horizon: Horizon) {
        val moon = horizon.moonAt
        val origin = moon - RUIN_GATE
        val step = BLOCK / 2

        // what has grown behind it since: cypresses and umbrella pines, a wood of them, taller toward the sides; none
        // before the moon
        far()

        var grown = -horizon.reach

        while (grown < horizon.reach) {
            val top = horizon.top(grown) * dice.between(0.62, 0.98) + 3.0
            val pine = dice.roll() < 0.4

            if (abs(grown - moon) > 6.5) {
                if (pine) {
                    stonePine(x = grown, base = Around.FAR_BASE - 2.0, height = top - Around.FAR_BASE + 2.0)
                } else {
                    cypress(x = grown, base = Around.FAR_BASE - 2.0, height = top - Around.FAR_BASE + 2.0)
                }
            }

            grown += if (pine) dice.between(7.0, 12.0) else dice.between(3.0, 8.0)
        }

        // the far side's pieces, behind the low middle: smaller bays, further off

        for (at in listOf(-0.21, -0.03, 0.16)) {
            val middle = (horizon.middle + at) * Around.FAR_RADIUS + dice.between(-3.0, 3.0)
            val half = dice.between(8.0, 13.0)
            val high = dice.between(17.0, 20.5)

            if (abs(middle - moon) < half + RUIN_GATE + 3.0) {
                continue
            }

            // highest in its middle, broken down to both ends
            fun rough(x: Double): Double {
                val share = abs(x - middle) / half

                return high - 5.5 * share * share + 2.4 * (wave(x / 6.1 + 91.0) - 0.5)
            }

            // (as the wall itself: over a broken arch nothing is left, see [ruinTop])
            fun top(x: Double): Double {
                val from = x - (middle - half + 1.6)
                val inBay = from - floor(from / 5.4) * 5.4
                var y = rough(x)

                if (from >= 0.0 && inBay < 3.4) {
                    val left = x - inBay
                    val least = (0..6).minOf { rough(left + it * 3.4 / 6) }

                    y = when {
                        least < 13.4 + 1.7 + 0.8 -> min(y, Around.FAR_BASE + 2.0)
                        least < 18.5 + 1.3 + 0.8 -> min(y, 16.4)
                        else -> y
                    }
                }

                return Around.FAR_BASE + floor((y - Around.FAR_BASE) / COURSE) * COURSE
            }

            val xy = mutableListOf(middle - half, Around.FAR_BASE)
            var x = middle - half

            while (x < middle + half) {
                val y = top(x + step / 2)

                xy += listOf(x, y, x + step, y)
                x += step
            }

            xy += listOf(x, Around.FAR_BASE)
            polygon(xy)
            cut()

            var bay = middle - half + 1.6

            while (bay + 3.4 < middle + half) {
                g.fillRect(bay, Around.FAR_BASE, 3.4, 13.4 - Around.FAR_BASE)
                disc(x = bay + 1.7, y = 13.4, radius = 1.7)
                g.fillRect(bay + 0.4, 17.2, 2.6, 1.3)
                disc(x = bay + 1.7, y = 18.5, radius = 1.3)
                bay += 5.4
            }

            far()
        }

        // the wall, all of it one shape: its top as it has crumbled, a block and a half at a time
        near()

        val first = floor(-horizon.reach / step).toInt()
        val last = floor(horizon.reach / step).toInt()
        val xy = mutableListOf(first * step, Around.FAR_BASE)

        for (n in first..last) {
            val x = n * step
            val top = ruinTop(s = x + step / 2, horizon = horizon)
            // (no block lies quite level any more)
            val tilt = 0.14 * (hash01(n * 7.31 + 2.0) - 0.5)

            xy += listOf(x + 0.12 * hash01(n * 3.17), top + tilt, x + step, top - tilt)
        }

        xy += listOf((last + 1) * step, Around.FAR_BASE)
        polygon(xy)

        // the relief: courses of blocks of uneven length, here and there one fallen out; the cornices and the piers'
        // half columns stand out
        within(xy) {
            var course = 0

            while (Around.FAR_BASE + course * COURSE < Around.FAR_BASE + Around.FAR_HIGH) {
                val y = Around.FAR_BASE + course * COURSE
                var x = -horizon.reach - BLOCK * hash01(course * 5.7)
                var block = 0

                while (x < horizon.reach) {
                    val seed = course * 17.3 + block * 3.1
                    val long = BLOCK * (0.62 + 0.9 * hash01(seed + 0.5))
                    val gone = hash01(seed + 0.9) < 0.025

                    g.fillStyle = grey(if (gone) 0.1 else 0.42 + 0.2 * hash01(seed))
                    g.fillRect(x, y, long, COURSE)
                    g.fillStyle = grey(0.27)
                    g.fillRect(x, y, long, JOINT * 0.8)
                    g.fillRect(x, y, JOINT, COURSE)
                    x += long
                    block++
                }

                course++
            }

            for (cornice in RUIN_CORNICES) {
                g.fillStyle = grey(0.8)
                g.fillRect(-horizon.reach, cornice - RUIN_CORNICE, 2 * horizon.reach, RUIN_CORNICE)
                g.fillStyle = grey(0.16)
                g.fillRect(-horizon.reach, cornice - RUIN_CORNICE - 0.16, 2 * horizon.reach, 0.16)
            }

            // a half column on each pier, in the two lower tiers; the gate's two stand from the ground to its attic
            fun halfColumn(x: Double, wide: Double, from: Double, to: Double) {
                val round = g.createLinearGradient(x - wide / 2, 0.0, x + wide / 2, 0.0)

                round.addColorStop(0.0, grey(0.3))
                round.addColorStop(0.5, grey(0.86))
                round.addColorStop(1.0, grey(0.3))
                g.fillStyle = round
                g.fillRect(x - wide / 2, from, wide, to - from - 0.45)
                g.fillStyle = grey(0.8)
                g.fillRect(x - wide * 0.75, to - 0.45, wide * 1.5, 0.45)
                g.fillRect(x - wide * 0.7, from, wide * 1.4, 0.4)
            }

            var pier = floor((-horizon.reach - origin) / RUIN_BAY).toInt()

            while (origin + pier * RUIN_BAY < horizon.reach) {
                val x = origin + pier * RUIN_BAY

                if (pier != 1) {
                    val gate = pier == 0 || pier == 2

                    if (gate) {
                        val at = x + if (pier == 0) 1.3 else -1.3

                        halfColumn(x = at, wide = 1.3, from = Around.FAR_BASE, to = RUIN_CORNICES[1] - RUIN_CORNICE)
                    } else {
                        halfColumn(x = x, wide = 0.95, from = Around.FAR_BASE, to = RUIN_CORNICES[0] - RUIN_CORNICE)
                        halfColumn(x = x, wide = 0.85, from = RUIN_CORNICES[0], to = RUIN_CORNICES[1] - RUIN_CORNICE)
                    }
                }

                pier++
            }

            // the gate's attic: a panel let into it, where its makers' words stood
            g.fillStyle = grey(0.26)
            g.fillRect(moon - 3.6, RUIN_CORNICES[1] + 0.6, 7.2, 1.5)
        }

        // the arches: one a bay in the two lower tiers, a narrow window in the third; the great arch in the gate
        var bay = floor((-horizon.reach - origin) / RUIN_BAY).toInt()

        while (origin + bay * RUIN_BAY < horizon.reach) {
            val left = origin + bay * RUIN_BAY
            val middle = left + RUIN_BAY / 2
            // how high the wall still stands over this bay, at its highest
            val stands = max(
                ruinTop(s = left + 0.6, horizon = horizon),
                max(ruinTop(s = middle, horizon = horizon), ruinTop(s = left + RUIN_BAY - 0.6, horizon = horizon)),
            )

            if (bay == 0 || bay == 1) {
                bay++

                continue
            }

            opening(left = middle - 2.3, right = middle + 2.3, bottom = Around.FAR_BASE, spring = 12.6)

            if (stands > 18.4) {
                opening(left = middle - 2.0, right = middle + 2.0, bottom = 17.0, spring = 18.8)
            }

            if (stands > 26.4) {
                opening(left = middle - 0.9, right = middle + 0.9, bottom = 25.0, spring = 27.2)
            }

            bay++
        }

        opening(left = moon - 4.6, right = moon + 4.6, bottom = Around.FAR_BASE, spring = 17.2)

        // columns standing in the middle, where the wall is broken down
        for (at in listOf(-0.16, 0.05, 0.19)) {
            val x = (horizon.middle + at) * Around.FAR_RADIUS + dice.between(-2.0, 2.0)

            if (abs(x - moon) > RUIN_GATE + 2.0) {
                column(x = x, base = Around.FAR_BASE, width = 1.7, height = dice.between(8.0, 10.0), whole = dice.roll() < 0.4)
            }
        }

        // nature has claimed it back (the maintainer, 2026-12-19: "a very old abendoned roman theater... not much
        // left of it and nature has claimed it back"): bushes on what is left of its top, creepers hanging in its
        // arches, a bare tree where it has fallen, and a few great trees before it toward the sides
        var green = -horizon.reach + dice.between(0.0, 5.0)

        while (green < horizon.reach) {
            val top = ruinTop(s = green, horizon = horizon)

            if (top > Around.FAR_BASE + 4.5 && abs(green - moon) > RUIN_GATE - 1.5) {
                bush(x = green, y = top, size = dice.between(0.7, 1.5))
            } else if (top <= Around.FAR_BASE + 4.5 && dice.roll() < 0.5 && abs(green - moon) > RUIN_GATE + 3.0) {
                val long = dice.between(2.2, 3.2)

                limb(x = green, y = Around.FAR_BASE + 1.0, angle = dice.between(-0.15, 0.15), length = long, width = 0.6, depth = 2)
            }

            green += dice.between(4.0, 11.0)
        }

        var hung = floor((-horizon.reach - origin) / RUIN_BAY).toInt()

        while (origin + hung * RUIN_BAY < horizon.reach) {
            val middle = origin + hung * RUIN_BAY + RUIN_BAY / 2
            val some = dice.roll() < 0.45
            val low = dice.roll() < 0.5

            if (some && hung != 0 && hung != 1) {
                val spring = if (low) 12.6 else 18.8
                val radius = if (low) 2.3 else 2.0

                if (ruinTop(s = middle, horizon = horizon) > spring + radius) {
                    creepers(x = middle, spring = spring, radius = radius)
                }
            }

            hung++
        }

        for (at in listOf(-0.52, -0.36, 0.33, 0.55)) {
            val x = (horizon.middle + at) * Around.FAR_RADIUS + dice.between(-3.0, 3.0)
            val high = horizon.top(x) * dice.between(0.8, 0.98) - Around.FAR_BASE + 2.0
            val pine = dice.roll() < 0.5

            if (abs(x - moon) < RUIN_GATE + 6.0) {
                continue
            }

            if (pine) {
                stonePine(x = x, base = Around.FAR_BASE - 2.0, height = high)
            } else {
                cypress(x = x, base = Around.FAR_BASE - 2.0, height = high)
            }
        }
    }

    /** A cypress at [x], its foot at [base], [height] tall: a slim dark flame, ragged at its edge, on a short trunk. */
    fun cypress(x: Double, base: Double, height: Double) {
        val half = height * dice.between(0.04, 0.06)
        val lean = dice.between(-0.02, 0.02)
        val foot = base + height * 0.05
        val steps = 11
        val left = mutableListOf<Double>()
        val right = mutableListOf<Double>()

        g.fillRect(x - half * 0.14, base - 0.3, half * 0.28, height * 0.08 + 0.3)

        for (i in 0..steps) {
            val u = i.toDouble() / steps
            // widest a third up, a point at its top
            val wide = half * 2.1 * u.pow(0.45) * (1 - u).pow(0.6)
            val y = foot + (height - height * 0.05) * u
            val middle = x + lean * height * u

            left += listOf(middle - wide * dice.between(0.78, 1.14), y)
            right += listOf(y, middle + wide * dice.between(0.78, 1.14))
        }

        // (up its left edge, down its right one)
        polygon(left + right.reversed())
    }

    /**
     * An umbrella pine at [x], its foot at [base], [height] tall: a long bare trunk, a few boughs fanning out of its
     * top, and on them a flat crown of rounded cushions.
     */
    fun stonePine(x: Double, base: Double, height: Double) {
        val lean = dice.between(-0.07, 0.07) * height
        val forkX = x + lean
        val forkY = base + height * dice.between(0.56, 0.66)
        val crown = base + height * 0.86
        val reach = height * dice.between(0.17, 0.24)

        taper(x0 = x, y0 = base - 0.3, w0 = height * 0.036, x1 = forkX, y1 = forkY, w1 = height * 0.022)

        for (way in listOf(-1.0, -0.35, 0.3, 1.0)) {
            val toX = forkX + way * reach * 0.8
            val toY = crown - abs(way) * height * 0.035

            taper(x0 = forkX, y0 = forkY, w0 = height * 0.015, x1 = toX, y1 = toY, w1 = height * 0.007)
        }

        val cushions = 7

        for (i in 0 until cushions) {
            val across = (i.toDouble() / (cushions - 1) - 0.5) * 2
            val wide = reach * dice.between(0.4, 0.6)

            g.beginPath()
            g.ellipse(
                forkX + across * reach * 0.85 + dice.between(-0.1, 0.1) * reach,
                crown + (1 - across * across) * height * 0.06 + dice.between(-0.02, 0.02) * height,
                wide,
                wide * dice.between(0.44, 0.6),
                0.0,
                0.0,
                2 * PI,
            )
            g.fill()
        }
    }

    /** A bush at ([x], [y]), about [size] metres: a few rounded cushions of leaves, sitting on what is below it. */
    fun bush(x: Double, y: Double, size: Double) {
        for (i in 0 until 4) {
            disc(x = x + dice.between(-0.9, 0.9) * size, y = y + dice.between(-0.1, 0.45) * size, radius = size * dice.between(0.35, 0.6))
        }
    }

    /** Creepers hanging in an arch at [x] that springs at [spring] with [radius]: thin strands from its crown, each its own length. */
    fun creepers(x: Double, spring: Double, radius: Double) {
        val strands = 3 + (dice.roll() * 4).toInt()

        for (i in 0 until strands) {
            val across = dice.between(-0.85, 0.85) * radius
            val from = spring + sqrt(radius * radius - across * across)
            val long = dice.between(0.8, 3.4)
            val sway = dice.between(-0.25, 0.25)

            taper(x0 = x + across, y0 = from + 0.1, w0 = 0.22, x1 = x + across + sway, y1 = from - long, w1 = 0.1)
        }
    }

    /**
     * How high the ruins' wall still stands at [s] metres along the ring, on a course of its blocks: about as high as
     * the [horizon] asks, more here and less there in long waves; whole up to a cornice where it is near one (a
     * cornice holds a wall together); higher on a pier than over the arch beside it; fallen to the ground in
     * places; over a broken arch down to its tier's floor, so nothing hangs over; and the gate round the moon whole,
     * but for a corner.
     */
    private fun ruinTop(s: Double, horizon: Horizon): Double {
        val raw = ruinRough(s = s, horizon = horizon)
        val from = s - (horizon.moonAt - RUIN_GATE)
        val bay = floor(from / RUIN_BAY)
        val middle = horizon.moonAt - RUIN_GATE + (bay + 0.5) * RUIN_BAY

        // the gate is whole; so is a pier, whatever is left of it
        if ((from >= 0.0 && from < 2 * RUIN_GATE) || abs(s - middle) > RUIN_ARCH) {
            return raw
        }

        // over an arch the wall stands only if the arch is whole: where it is broken anywhere along its span, all that
        // lay on it is down, to the floor of its tier (the maintainer, 2026-12-19: "I really do not like the
        // overhanging arches": half an arch in the air with wall on it)
        var least = raw

        for (i in 0..8) {
            least = min(least, ruinRough(s = middle + (i / 4.0 - 1.0) * RUIN_ARCH, horizon = horizon))
        }

        return when {
            least < 12.6 + RUIN_ARCH + 0.9 -> min(raw, Around.FAR_BASE + 3 * COURSE)
            least < 18.8 + 2.0 + 0.9 -> min(raw, RUIN_CORNICES[0])
            least < 27.2 + 0.9 + 0.7 -> min(raw, RUIN_CORNICES[1])
            else -> raw
        }
    }

    /** [ruinTop] before its arches are asked: how high the wall would stand at [s], each place by itself. */
    private fun ruinRough(s: Double, horizon: Horizon): Double {
        val moon = horizon.moonAt
        val from = s - (moon - RUIN_GATE)

        if (from >= 0.0 && from < 2 * RUIN_GATE) {
            // the gate: its shoulders as high as the second cornice, between them its attic, whose left end has
            // fallen, a course at a time
            val inner = from - 2.0

            return RUIN_CORNICES[1] + when {
                inner < 0.0 || from > 2 * RUIN_GATE - 2.0 -> 0.0
                inner < 3.4 -> floor(inner / 1.1) * COURSE
                else -> 3 * COURSE
            }
        }

        val round = s / Around.FAR_RADIUS - horizon.middle

        // (the horizon's own dip under the moon is the gate's now: the wall beside the gate is as high as further on)
        val asked = max(horizon.top(s), horizon.top(s + if (s < moon) -2 * Horizon.MOON_GAP else 2 * Horizon.MOON_GAP))
        // (not much of it is left: three quarters of what the horizon asks at the most, long stretches lower still)
        var top = 0.74 * asked + 7.0 * (wave(s / 17.0) - 0.62) + 2.2 * (wave(s / 5.3 + 40.0) - 0.5) -
            6.0 * max(0.0, 0.5 - wave(s / 31.0 + 3.0))

        for (cornice in RUIN_CORNICES) {
            if (abs(top - cornice) < 1.4) {
                top = cornice
            }
        }

        // on a pier (the bays' edges) it stands higher than over the arch
        val inBay = from - floor(from / RUIN_BAY) * RUIN_BAY
        val pier = floor((from + RUIN_BAY / 2) / RUIN_BAY)

        val off = min(inBay, RUIN_BAY - inBay)
        val more = hash01(pier * 12.7 + 5.0)

        // (every other pier or so, and less toward its edges: a stump, not a battlement)
        if (off < 1.7 && more > 0.45) {
            top += 5.0 * (more - 0.45) * (1.0 - off / 1.7)
        }

        // beside the gate the wall comes down from the gate's shoulder, not all at once
        val beside = if (from < 0.0) -from else from - 2 * RUIN_GATE

        top = max(top, RUIN_CORNICES[1] - 0.5 - 0.62 * beside - 1.2 * hash01(floor(s / 2.3) * 3.3))

        // fallen to the ground here and there, most in the low middle (the audience's last rows hide what is left)
        val fallen = if (abs(round) < 0.27) 0.36 else 0.27

        if (wave(s / 9.0 + 7.0) < fallen && abs(s - moon) > RUIN_GATE + 2 * RUIN_BAY) {
            top = Around.FAR_BASE + 2.0 + 2.0 * hash01(pier * 3.3)
        }

        return Around.FAR_BASE + floor((max(top, Around.FAR_BASE + 2.0) - Around.FAR_BASE) / COURSE + 0.5) * COURSE
    }

    /** A slow wave of numbers from 0 to 1 along [x], the same every time: one number for each whole x, eased between. */
    private fun wave(x: Double): Double {
        val at = floor(x)
        val f = x - at
        val eased = f * f * (3 - 2 * f)

        return hash01(at * 1.37 + 11.0) * (1 - eased) + hash01((at + 1) * 1.37 + 11.0) * eased
    }

    /**
     * The standing stones round the audience: monoliths along the ring, towering at the sides and low in the middle,
     * one pair under its lintel round the moon, smaller stones behind in the gaps.
     */
    fun stonesFar(horizon: Horizon) {
        near()

        val moon = horizon.moonAt
        var s = -horizon.reach

        while (s < horizon.reach) {
            // exact both ways, so a stone set just past the gap is never found in it again
            if (s > moon - 8.5 && s < moon + 8.5) {
                s = moon + 8.5

                continue
            }

            val top = horizon.top(s) * dice.between(0.9, 1.05)

            monolith(
                x = s,
                base = Around.FAR_BASE,
                width = dice.between(3.0, 5.5),
                height = top - Around.FAR_BASE,
                lean = dice.between(-0.03, 0.03),
            )
            s += dice.between(6.5, 11.0)
        }

        // the pair round the moon and their lintel
        monolith(x = moon - 5.0, base = Around.FAR_BASE, width = 3.2, height = 13.6, lean = 0.01)
        monolith(x = moon + 5.0, base = Around.FAR_BASE, width = 3.2, height = 13.4, lean = -0.01)
        polygon(listOf(moon - 7.4, 21.0, moon - 7.2, 23.4, moon + 7.0, 23.2, moon + 7.3, 21.1))

        far()
        s = -horizon.reach + dice.between(2.0, 5.0)

        while (s < horizon.reach) {
            val high = horizon.top(s) * 0.82 - Around.FAR_BASE

            monolith(x = s, base = Around.FAR_BASE, width = dice.between(2.0, 3.5), height = high, lean = 0.0)
            s += dice.between(4.0, 7.0)
        }
    }

    companion object {
        /** A limb thinner than this many pixels forks no further. */
        const val FINEST = 1.5

        /** A wall's relief: how high a course of its blocks is, how long a block, and how wide a joint, in metres. */
        const val COURSE = 0.95
        const val BLOCK = 2.1
        const val JOINT = 0.13

        /**
         * The ruins' wall round the audience ([ruinsFar]): how wide a bay of it is, half the width of the gate round
         * the moon (the gate is two bays), where its cornices' tops lie, and how high a cornice is, in metres.
         */
        const val RUIN_BAY = 7.2
        const val RUIN_GATE = RUIN_BAY
        const val RUIN_CORNICE = 0.6

        /** Half the width of an arch of the lowest tier, in metres: between the piers, a bay's wall lies on its arches. */
        const val RUIN_ARCH = 2.3
        val RUIN_CORNICES = listOf(16.6, 23.8, 30.6)

        /**
         * A standing stone's carvings: how wide a cut line is, in the picture's pixels (as fine as the picture carries:
         * some 6 cm at its size), and from how far up the stones are cut, in metres.
         */
        const val CARVED_PIXELS = 1.35
        const val CARVED_FROM = 12.0

        /** The standing stones beside the stage: where, how wide and how tall, in metres out from its middle. */
        val STONES = listOf(
            Triple(5.7, 1.9, 4.6),
            Triple(8.5, 2.5, 6.4),
            Triple(11.7, 2.9, 8.2),
            Triple(15.0, 2.3, 9.4),
            Triple(18.4, 2.3, 9.4),
            Triple(22.8, 3.3, 11.4),
            Triple(27.8, 3.9, 13.2),
        )
    }
}
