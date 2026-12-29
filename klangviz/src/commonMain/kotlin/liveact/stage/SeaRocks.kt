/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// The sea's rocks (KLANG-00528), since 2026-12-29 hewn as the style asks (`klangviz/ref/style.md`: a land's middle has
// plain, strong shapes in few large planes, one motif among them): each rock is a crag of a few great beds, every bed a
// prism with its own ragged outline and few corners, so its faces are flat planes; it narrows as it rises, the waves have
// cut a notch at the waterline, the tops are slanted and grown over. (Before, from 2026-12-16, thin layers with ledges:
// at the distance they read as stacked plates.) Built here in plain numbers (the sea's far scene, `stage/Ocean.kt`, makes
// a mesh of them), so the specs can hold the shapes.

/**
 * One rock standing in the sea: its middle at the waterline at [x], [z] (metres, the stage's middle at 0, -z straight
 * behind the drummer), [wide] and [deep] metres from its middle along its long axis and across it at its foot, the
 * long axis turned [turn] radians from x; it rises [high] metres above the sea from [foot] metres above it (0: out of
 * the water; above it the top of an arch). [taper]: how much narrower its top is, a share of its foot. [lean]: how many
 * metres its middle moves along its long axis for each metre up (an arch's legs lean together). [layer]: its strata's
 * mean thickness, in metres. [sides]: the points round each layer's outline. [seed]: its own chance.
 */
data class SeaRock(
    val x: Double,
    val z: Double,
    val wide: Double,
    val deep: Double,
    val turn: Double,
    val high: Double,
    val seed: Int,
    val foot: Double = 0.0,
    val taper: Double = 0.3,
    val lean: Double = 0.0,
    val layer: Double = 9.0,
    val sides: Int = 13,
)

/**
 * A rock's layers as triangles: [positions] three numbers a corner (x, y, z; y up from the sea's level, so the mesh is
 * placed at the sea), and for each corner its layer's [tone], 0 to 1 (the strata's colour, light and dark); [tops]
 * each layer's top above the sea, bottom to top; [crown] the height of the last ring under the top, [crownCorners] its
 * corners in the rock's own frame (along its long axis, across it), the first at round 0; [capLowest] the lowest corner
 * of the slanted top.
 */
class SeaRockMesh(
    val positions: DoubleArray,
    val tone: DoubleArray,
    val tops: List<Double>,
    val crown: Double = 0.0,
    val crownCorners: List<Pair<Double, Double>> = emptyList(),
    val capLowest: Double = 0.0,
)

/** How the sea's rocks are built and where they stand. */
object SeaRocks {

    /** How deep the notch the waves cut at the waterline reaches, a share of the outline; and how high it is, metres. */
    const val NOTCH = 0.78
    const val NOTCH_HIGH = 2.5

    /** A soft layer is cut back to this share of its outline, a hard one juts out to this. */
    const val SOFT = 0.985
    const val HARD = 1.01

    /** The ragged line's sines (2 to this many round the rock) and their size. */
    const val RAGGED_WAVES = 9
    const val RAGGED = 0.3

    /** The clefts down a rock: how many, how deep at most (a share of the outline), how wide (radians). */
    const val CLEFTS = 4
    const val CLEFT_DEEP = 0.3
    const val CLEFT_WIDE = 0.16

    /** Where a layer's lower and upper outline lie, a share of the layer up. */
    const val SEAM_HIGH = 0.08
    const val BODY_HIGH = 0.55

    /** The share of layers a block has fallen out of, and how deep it reaches in. */
    const val BREAKS = 0.12
    const val BREAK_DEEP = 0.25

    /** How much the rock's waist comes and goes as it rises, a share of its outline. */
    const val WAIST = 0.07

    /**
     * How much the rock's top is slanted: metres down for each metre across, at most this share of its last layer's
     * thickness (the top never sinks below the layer under it).
     */
    const val SLANT = 0.22
    const val SLANT_MOST = 0.7

    /**
     * How far round from straight behind the drummer the sea stays open to the horizon, either way, in radians: no rock
     * stands in it (the maintainer, 2026-12-16: "The ocean should be mostly openly visible").
     */
    const val OPEN = 0.12

    /**
     * The rocks: to the left the land's one motif, the crag with the lighthouse on it ([LIGHTHOUSE]); to the right, far
     * out, an arch off the point of a long low headland in the haze; boulders near the beach to either side; low
     * skerries at the open sea's edges; and round to behind the audience more headlands, one behind another.
     */
    val ALL: List<SeaRock> by lazy { crag() + arch() + boulders() + skerries() + headlands() }

    /** How far out along the crag's long axis the lighthouse stands, a share of its half length (its higher end). */
    const val LIGHTHOUSE_OUT = -0.12

    /** How far the lighthouse's tower reaches from its middle at its foot, in metres. */
    const val LIGHTHOUSE_FOOT = 2.6

    /** Where the lighthouse stands (x, z) and the ground's height there above the sea, in metres. */
    val LIGHTHOUSE: Triple<Double, Double, Double> by lazy {
        val point = crag().first()
        val (ax, az) = along(turn = point.turn, by = point.wide * LIGHTHOUSE_OUT)

        Triple(point.x + ax, point.z + az, point.high)
    }

    /** The place [r] metres out, [ang] radians round to the right of straight behind the drummer (x, z). */
    fun at(r: Double, ang: Double): Pair<Double, Double> = Pair(r * sin(ang), -r * cos(ang))

    /** How far round to the right of straight behind the drummer the point [x], [z] lies, in radians (-PI to PI). */
    fun angleOf(x: Double, z: Double): Double = atan2(x, -z)

    /** The long axis turned [turn], [by] metres along it (x, z). */
    private fun along(turn: Double, by: Double): Pair<Double, Double> = Pair(cos(turn) * by, sin(turn) * by)

    /** The turn of a long axis lying across the look from the stage at [x], [z] (side on to the stage). */
    private fun across(x: Double, z: Double): Double = atan2(z, x) + PI / 2

    /** The crag the lighthouse stands on, and a lower shoulder of it fallen away beside it. */
    private fun crag(): List<SeaRock> {
        val (x, z) = at(r = 290.0, ang = -0.31)
        val turn = across(x, z) + 0.25
        val (sx, sz) = along(turn = turn, by = -27.0)

        return listOf(
            SeaRock(x = x, z = z, wide = 27.0, deep = 20.0, turn = turn, high = 50.0, seed = 1, taper = 0.52),
            SeaRock(x = x + sx, z = z + sz, wide = 13.0, deep = 11.0, turn = turn + 0.6, high = 15.0, seed = 2, taper = 0.55, layer = 6.0),
        )
    }

    /** Rounded blocks standing in the shallows, to either side of the open sea. */
    private fun boulders(): List<SeaRock> = listOf(
        listOf(262.0, -0.55, 9.0, 8.0), listOf(272.0, -0.49, 5.0, 5.0), listOf(266.0, 0.42, 7.0, 6.0),
        listOf(258.0, 0.50, 14.0, 13.0), listOf(275.0, 0.58, 9.0, 7.0),
    ).mapIndexed { i, (r, ang, wide, high) ->
        val (x, z) = at(r = r, ang = ang)

        SeaRock(
            x = x, z = z, wide = wide, deep = wide * 0.7, turn = across(x, z) + 0.5 * i, high = high, seed = 60 + i, taper = 0.55,
            layer = 3.0, sides = 11,
        )
    }

    /**
     * The arch to the right, side on to the stage: two legs leaning together and the bridge on them, and a needle
     * beside its seaward leg (the second photo's shapes).
     */
    private fun arch(): List<SeaRock> {
        val (cx, cz) = at(r = 640.0, ang = 0.27)
        val turn = across(cx, cz) - 0.25
        val (ax, az) = along(turn = turn, by = 19.0)
        val (nx, nz) = at(r = 610.0, ang = 0.215)

        return listOf(
            SeaRock(x = cx - ax, z = cz - az, wide = 7.0, deep = 9.0, turn = turn, high = 30.0, seed = 3, taper = 0.1, lean = 0.3),
            SeaRock(x = cx + ax, z = cz + az, wide = 8.0, deep = 10.0, turn = turn, high = 30.0, seed = 4, taper = 0.1, lean = -0.3),
            SeaRock(x = cx, z = cz, wide = 21.0, deep = 9.0, turn = turn, high = 39.0, seed = 5, foot = 22.0, taper = 0.4),
            SeaRock(x = nx, z = nz, wide = 4.0, deep = 3.5, turn = turn, high = 30.0, seed = 6, taper = 0.75),
        )
    }

    /** Low rocks far out at the open sea's edges, barely above the swell. */
    private fun skerries(): List<SeaRock> = listOf(
        Triple(480.0, -0.17, 3.0), Triple(540.0, 0.19, 2.5), Triple(430.0, -0.36, 4.0), Triple(500.0, 0.5, 3.0),
    ).mapIndexed { i, (r, ang, high) ->
        val (x, z) = at(r = r, ang = ang)

        SeaRock(x = x, z = z, wide = 10.0, deep = 5.0, turn = across(x, z), high = high, seed = 20 + i, taper = 0.5, layer = 2.0)
    }

    /**
     * The headlands: sheer cliffs with flat tops, one behind another into the haze to either side (the third photo),
     * round to behind the audience; the first is the long one the arch stands before.
     */
    private fun headlands(): List<SeaRock> = listOf(
        // (how far, how far round, half its length, half its depth, how high)
        listOf(1500.0, 0.60, 400.0, 120.0, 78.0),
        listOf(1050.0, -0.78, 210.0, 80.0, 70.0),
        listOf(700.0, -1.15, 170.0, 80.0, 72.0),
        listOf(900.0, 0.86, 190.0, 70.0, 66.0),
        listOf(780.0, 1.2, 190.0, 85.0, 78.0),
        listOf(560.0, -2.0, 160.0, 70.0, 60.0),
        listOf(600.0, 2.3, 170.0, 70.0, 58.0),
    ).mapIndexed { i, (r, ang, wide, deep, high) ->
        val (x, z) = at(r = r, ang = ang)

        SeaRock(
            x = x, z = z, wide = wide, deep = deep, turn = across(x, z), high = high, seed = 40 + i, taper = 0.3, layer = 16.0, sides = 30,
        )
    }

    /** A random number from 0 to 1 for the rock [seed] and [a], [b]. */
    private fun chance(seed: Int, a: Int, b: Int): Double = VistaNoise.hash(x = seed * 17.31 + a * 3.17, y = b * 7.13 + seed * 0.91)

    /**
     * How far a rock's outline reaches round at [round] radians, a share of its ellipse, through all its layers: its own
     * ragged line, cut by the joints the sea has widened into clefts running down the whole rock.
     */
    private fun ragged(rock: SeaRock, round: Double): Double {
        var r = 1.0

        for (k in 2..RAGGED_WAVES) {
            r += RAGGED / k * sin(k * round + 2 * PI * chance(seed = rock.seed, a = k, b = 0))
        }

        for (c in 0 until CLEFTS) {
            val at = 2 * PI * chance(seed = rock.seed, a = c, b = 6)
            val deep = CLEFT_DEEP * (0.4 + 0.6 * chance(seed = rock.seed, a = c, b = 7))

            r -= deep * dip(round = round, at = at, wide = CLEFT_WIDE)
        }

        return r
    }

    /** How much of a dip at [at] radians, [wide] radians wide, lies at [round]: 1 at its middle, gone at its edges. */
    private fun dip(round: Double, at: Double, wide: Double): Double {
        // the shortest way round between the two
        val apart = ((round - at) % (2 * PI) + 3 * PI) % (2 * PI) - PI
        val u = apart / wide

        return if (u * u < 1.0) (1.0 - u * u) * (1.0 - u * u) else 0.0
    }

    /**
     * A layer's own breaks: now and then a block has fallen out of it (a dip [BREAK_DEEP] deep), and the rock's waist
     * comes and goes as it rises (the harder and softer beds over many layers); [up] how far up the layer lies, 0 to 1.
     */
    private fun broken(rock: SeaRock, i: Int, round: Double, up: Double): Double {
        val beds = 0.8 + 0.7 * chance(seed = rock.seed, a = 0, b = 8)
        val waist = 1.0 + WAIST * sin(2 * PI * (up * beds + chance(seed = rock.seed, a = 1, b = 8)))

        if (chance(seed = rock.seed, a = i, b = 9) > BREAKS) {
            return waist
        }

        val at = 2 * PI * chance(seed = rock.seed, a = i, b = 10)

        return waist * (1.0 - BREAK_DEEP * dip(round = round, at = at, wide = 0.6))
    }

    /**
     * The layers' tops above the sea, bottom to top, from the rock's [SeaRock.foot] to [SeaRock.high]: each its own
     * thickness about [SeaRock.layer]; the first ends at the notch's top where the rock stands in the water.
     */
    fun tops(rock: SeaRock): List<Double> {
        val tops = ArrayList<Double>()
        var y = rock.foot
        var i = 0

        // NaN-guard: a layer of no thickness, or a rock of no height, has no layers (every comparison with it is false)
        if (!(rock.layer > 0.0) || !(rock.high > rock.foot)) {
            return tops
        }

        if (notches(rock)) {
            y = NOTCH_HIGH
            tops.add(y)
        }

        while (y < rock.high - 1e-9) {
            y = minOf(rock.high, y + rock.layer * (0.5 + chance(seed = rock.seed, a = i, b = 1)))
            tops.add(y)
            i++
        }

        return tops
    }

    /** Whether the waves have cut a notch at [rock]'s foot: it stands in the water and is tall enough for one. */
    fun notches(rock: SeaRock): Boolean = rock.foot == 0.0 && rock.high > NOTCH_HIGH * 2

    /**
     * How far out a rock's layer [i] (of [count]) reaches, a share of its outline at the foot: its taper and hardness;
     * [within] how far up the layer, 0 to 1, so the rock narrows evenly and not in a step from layer to layer (the steps
     * showed as a column of dark boxes down the crag).
     */
    fun reach(rock: SeaRock, i: Int, count: Int, notched: Boolean, within: Double = 0.0): Double {
        if (notched) {
            return NOTCH
        }

        val up = if (count > 1) min((i + within) / (count - 1), 1.0) else 0.0
        val hard = chance(seed = rock.seed, a = i, b = 2)
        val kind = if (hard < 0.18) SOFT else if (hard > 0.86) HARD else 1.0

        return (1.0 - rock.taper * up) * kind
    }

    /**
     * A rock as triangles: one skin drawn through its layers from its foot to its top (a ring of [SeaRock.sides] points
     * at each height, two for a layer, [SEAM_HIGH] and [BODY_HIGH] up it, as far out as the layer reaches: [reach], a
     * block broken out now and then), so the layers run into each other and do not show as steps; the top closed,
     * slanted; the foot closed (an arch's bridge is seen from below).
     */
    fun mesh(rock: SeaRock): SeaRockMesh {
        val tops = tops(rock)
        val positions = ArrayList<Double>()
        val tone = ArrayList<Double>()
        val n = max(rock.sides, 3)
        val cosT = cos(rock.turn)
        val sinT = sin(rock.turn)

        if (tops.isEmpty()) {
            return SeaRockMesh(positions = DoubleArray(0), tone = DoubleArray(0), tops = tops)
        }

        // a ring: its height, its corners in the rock's own frame (along its long axis, across it), its tone
        class Ring(val y: Double, val corners: List<Pair<Double, Double>>, val shade: Double)

        fun outline(i: Int, y: Double, share: Double): List<Pair<Double, Double>> {
            val ox = rock.lean * y
            val wobble = 0.012 * (chance(seed = rock.seed, a = i, b = 4) - 0.5)
            val up = y / rock.high

            return (0 until n).map { j ->
                val round = 2 * PI * j / n
                val c = cos(round)
                val s = sin(round)
                val ellipse = 1.0 / sqrt((c / rock.wide) * (c / rock.wide) + (s / rock.deep) * (s / rock.deep))
                val own = 1.0 + 0.004 * (chance(seed = rock.seed, a = i * 64 + j, b = 5) - 0.5)
                val r = ellipse * ragged(rock = rock, round = round) * broken(rock = rock, i = i, round = round, up = up) * share * own

                Pair(c * r + ox + wobble * rock.wide, s * r)
            }
        }

        val rings = ArrayList<Ring>()

        for ((i, top) in tops.withIndex()) {
            val bottom = if (i == 0) rock.foot else tops[i - 1]
            val notched = i == 0 && notches(rock)
            val foot = reach(rock = rock, i = i, count = tops.size, notched = notched, within = SEAM_HIGH)
            val share = reach(rock = rock, i = i, count = tops.size, notched = notched, within = BODY_HIGH)
            val shade = chance(seed = rock.seed, a = i, b = 3)
            val high = top - bottom

            val seam = bottom + SEAM_HIGH * high
            val body = bottom + BODY_HIGH * high

            if (i == 0) {
                rings.add(Ring(y = bottom, corners = outline(i = i, y = bottom, share = foot), shade = shade))
            } else {
                rings.add(Ring(y = seam, corners = outline(i = i, y = seam, share = foot), shade = shade))
            }

            rings.add(Ring(y = body, corners = outline(i = i, y = body, share = share), shade = shade))
        }

        val lastTop = tops.last()
        val crown = rings.last()

        // the top: as far out as the last layer's body, slanted, highest at one end of the long axis, so no corner rises
        // above the rock's height
        val drop = min(SLANT * 2 * rock.wide, SLANT_MOST * (lastTop - crown.y))
        val ox = rock.lean * lastTop

        fun topAt(u: Double): Double = lastTop - drop * ((u - ox) / rock.wide + 1.0).coerceIn(0.0, 2.0) / 2

        fun world(u: Double, v: Double, y: Double): List<Double> =
            listOf(rock.x + u * cosT - v * sinT, y, rock.z + u * sinT + v * cosT)

        fun add(shade: Double, vararg corners: List<Double>) {
            for (c in corners) {
                positions.addAll(c)
                tone.add(shade)
            }
        }

        // the skin, ring to ring, and up to the top
        for (k in 0 until rings.size - 1) {
            val a = rings[k]
            val b = rings[k + 1]

            for (j in 0 until n) {
                val (u0, v0) = a.corners[j]
                val (u1, v1) = a.corners[(j + 1) % n]
                val (w0, x0) = b.corners[j]
                val (w1, x1) = b.corners[(j + 1) % n]

                add(a.shade, world(u = u0, v = v0, y = a.y), world(u = u1, v = v1, y = a.y))
                add(b.shade, world(u = w1, v = x1, y = b.y))
                add(a.shade, world(u = u0, v = v0, y = a.y))
                add(b.shade, world(u = w1, v = x1, y = b.y), world(u = w0, v = x0, y = b.y))
            }
        }

        val centreTop = world(u = ox, v = 0.0, y = topAt(ox))
        val foot = rings.first()
        val centreFoot = world(u = rock.lean * rock.foot, v = 0.0, y = rock.foot)

        for (j in 0 until n) {
            val (u0, v0) = crown.corners[j]
            val (u1, v1) = crown.corners[(j + 1) % n]

            val low0 = world(u = u0, v = v0, y = crown.y)
            val low1 = world(u = u1, v = v1, y = crown.y)
            val high0 = world(u = u0, v = v0, y = topAt(u0))
            val high1 = world(u = u1, v = v1, y = topAt(u1))

            add(crown.shade, low0, low1, high1)
            add(crown.shade, low0, high1, high0)
            add(crown.shade, centreTop, high0, high1)

            val (f0, g0) = foot.corners[j]
            val (f1, g1) = foot.corners[(j + 1) % n]

            add(foot.shade, centreFoot, world(u = f1, v = g1, y = foot.y), world(u = f0, v = g0, y = foot.y))
        }

        val capLowest = crown.corners.minOf { (u, _) -> topAt(u) }

        return SeaRockMesh(
            positions = positions.toDoubleArray(),
            tone = tone.toDoubleArray(),
            tops = tops,
            crown = crown.y,
            crownCorners = crown.corners,
            capLowest = capLowest,
        )
    }

    /**
     * How far any of the rock reaches from its middle at most, in metres, level: its ellipse's widest, ragged, a hard
     * layer's ledge, its lean at the top and a layer's wobble.
     */
    fun spread(rock: SeaRock): Double =
        max(rock.wide, rock.deep) * RAGGED_MOST * 1.025 * HARD + abs(rock.lean) * rock.high + 0.02 * rock.wide

    /** The most a ragged outline reaches past its ellipse ([ragged]'s sines at their tops together). */
    private val RAGGED_MOST = (1.0 + (2..RAGGED_WAVES).sumOf { RAGGED / it }) * (1.0 + WAIST)
}
