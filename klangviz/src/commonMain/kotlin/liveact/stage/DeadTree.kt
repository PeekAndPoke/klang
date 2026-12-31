/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How an old dead tree is grown, in plain numbers (the forest's motif and the giants beside it; `stage/Woods.kt` makes
 * meshes of them). A tree is a list of [Branch]es, each one unbroken skin along its bending middle, its faces flat planes
 * (`klangviz/ref/style.md`). Its foot stands at 0, 0, 0; y is up; every number is its [Tree.seed]'s.
 *
 * How the wood fits together (2026-12-31, the maintainer: "They need some refinement in how the trunk and big branches
 * fit together"):
 * - a branch begins on the middle of the one that bears it, follows it for a moment and then turns out of it, wide where
 *   it leaves (its collar);
 * - in the fork the two skins are filled out toward each other, a hollow instead of a crease ([fillet]);
 * - what a branch takes, its bearer has less of from there on, and the bearer turns a little away from it ([left]);
 * - the trunk does not end where the crown begins: it goes on as the crown's leader, and its boughs leave it at different
 *   heights, each to another side;
 * - the foot swells toward each root, and the root runs out of that swelling into the ground.
 */
object DeadTree {

    /** A place, or a way, in metres. */
    data class At(val x: Double, val y: Double, val z: Double) {
        operator fun plus(o: At): At = At(x = x + o.x, y = y + o.y, z = z + o.z)
        operator fun minus(o: At): At = At(x = x - o.x, y = y - o.y, z = z - o.z)
        operator fun times(by: Double): At = At(x = x * by, y = y * by, z = z * by)

        /** Its length. */
        val long: Double get() = sqrt(x * x + y * y + z * z)

        /** The same way, 1 long; straight up where it has no length. */
        fun one(): At = if (long > 1e-9) this * (1.0 / long) else At(x = 0.0, y = 1.0, z = 0.0)

        /** The way square to both this and [o]. */
        fun across(o: At): At = At(x = y * o.z - z * o.y, y = z * o.x - x * o.z, z = x * o.y - y * o.x)

        /** What of this lies square to [way] (1 long). */
        fun beside(way: At): At = this - way * (x * way.x + y * way.y + z * way.z)
    }

    /** A place on a branch's middle, and how far its bark is from there, in metres. */
    data class Knot(val at: At, val thick: Double)

    /**
     * One branch, the trunk or a root: its [knots] from where it begins to its tip, how many [sides] it has, whether it is
     * [snapped] off (its end a splintered stump), for the trunk the ways round its foot swells to ([swells], radians), and
     * which branch of the tree's list bears it ([on]; none: the trunk, a root).
     */
    data class Branch(
        val knots: List<Knot>,
        val sides: Int,
        val snapped: Boolean = false,
        val swells: List<Double> = emptyList(),
        val on: Int? = null,
    )

    /**
     * One tree: its [seed]; its trunk [trunk] m high up to the middle of its crown and [thick] m from its middle above the
     * foot, leaning to the right on its way (some half of [lean] m); its main branches ([boughs]) some [reach] m long, the first leaving at
     * the share [low] of the trunk, to the left of the look where [first] is -1.0, forking [forks] times; its [roots], some
     * [spread] m long.
     */
    data class Tree(
        val seed: Int,
        val trunk: Double,
        val thick: Double,
        val lean: Double,
        val boughs: Int,
        val low: Double,
        val first: Double,
        val reach: Double,
        val forks: Int,
        val roots: Int,
        val spread: Double,
    )

    /** How thick a branch still is, of 1, once a branch [share] times as thick has left it: what flows in flows out. */
    private fun left(share: Double): Double = (1.0 - share.pow(FLOW)).pow(1.0 / FLOW)

    /** The tree [tree]'s trunk (the first), branches and roots. */
    fun grow(tree: Tree): List<Branch> = Growing(tree).all

    /** One tree while it grows: its random numbers come one after the other. */
    private class Growing(private val tree: Tree) {
        val all = ArrayList<Branch>()
        private var rolls = 0

        init {
            val swells = List(tree.roots) { k -> 2 * PI * (k + 0.3 * roll()) / tree.roots }

            trunk(swells)
            swells.forEach { root(it) }
        }

        // a random number from -1 to 1, the next of this tree's
        private fun roll(): Double = 2.0 * VistaNoise.hash(x = tree.seed * 3.71 + 0.13, y = (rolls++) * 1.37 + 0.71) - 1.0

        /** The trunk and the leader it goes on as, its boughs leaving on the way. */
        private fun trunk(swells: List<Double>) {
            val knots = ArrayList<Knot>()
            val at = all.size
            var here = At(x = 0.0, y = -0.4, z = 0.0)
            var goes = At(x = 0.0, y = 1.0, z = 0.0)
            var thick = tree.thick
            val step = tree.trunk / TRUNK_PIECES
            var borne = 0

            // (its place in the list first, what grows on it after it; its leader's end broken off long ago)
            all.add(Branch(knots = knots, sides = TRUNK_SIDES, snapped = true, swells = swells))
            knots.add(Knot(at = here, thick = thick))

            for (i in 1..TRUNK_PIECES + LEADER_PIECES) {
                val up = i.toDouble() / TRUNK_PIECES
                // it leans one way and comes back, as a tree does that righted itself
                val sway = tree.lean / tree.trunk * cos(PI * 1.1 * up)

                goes = (goes * 0.55 + At(x = sway + 0.10 * roll(), y = 0.55, z = 0.08 * roll())).one()
                here = here + goes * step
                thick *= if (i <= TRUNK_PIECES) 0.985 else 0.84
                knots.add(Knot(at = here, thick = thick))

                // the boughs, spread evenly from the first one's height to a little above the trunk's
                val next = tree.low + (1.22 - tree.low) * borne / max(1, tree.boughs - 1)

                if (borne < tree.boughs && up >= next - 1e-9) {
                    val side = tree.first * (if (borne % 2 == 0) 1.0 else -1.0)
                    val share = 0.57 - 0.02 * borne + 0.05 * roll()
                    val high = borne.toDouble() / tree.boughs
                    // the lowest one far out, the higher ones steeper; each a little toward the look or away from it
                    val out = At(x = side * (1.0 - 0.35 * high), y = 0.42 + 0.55 * high, z = 0.55 * roll())

                    bough(
                        on = at, inside = knots[knots.lastIndex - 2], from = knots.last(), along = goes, out = out,
                        long = tree.reach * (1.0 - 0.38 * high + 0.08 * roll()),
                        thick = thick * share, forks = tree.forks, sides = BOUGH_SIDES,
                    )
                    thick *= left(share)
                    goes = (goes - At(x = out.x, y = 0.0, z = out.z) * 0.30).one()
                    borne++
                }
            }
        }

        /** A branch out of the [on]th, which goes [along] at [from], turning to [out]; it begins below, [inside] that one. */
        private fun bough(on: Int, inside: Knot, from: Knot, along: At, out: At, long: Double, thick: Double, forks: Int, sides: Int) {
            val knots = ArrayList<Knot>()
            val at = all.size
            val snapped = roll() > 0.62
            val pieces = if (forks > 0) BOUGH_PIECES else TWIG_PIECES
            val step = long / pieces
            var goes = (along * 0.75 + out.one()).one()
            var turn = PI * roll()
            var flow = thick

            all.add(Branch(knots = knots, sides = sides, snapped = snapped, on = on))

            // inside its bearer, rising in it, then out of its side little by little (its collar), then itself
            knots.add(Knot(at = inside.at, thick = min(thick * 1.32, from.thick * 0.80)))
            var here = from.at + (along + out.one() * 0.35).one() * (from.thick * 0.35)
            knots.add(Knot(at = here, thick = min(thick * 1.28, from.thick * 0.78)))
            here = here + goes * (from.thick * 0.75)
            knots.add(Knot(at = here, thick = min(thick * 1.18, from.thick * 0.76)))
            goes = (goes * 0.6 + out.one()).one()
            here = here + goes * (thick * 1.4)
            knots.add(Knot(at = here, thick = min(thick * 1.04, from.thick * 0.75)))

            for (i in 1..pieces) {
                val t = i.toDouble() / pieces
                // an elbow now and then, and always up again toward the light it sought
                val bend = 0.20 + 0.16 * t

                goes = (goes + At(x = bend * roll(), y = bend * roll() + 0.13, z = bend * 0.8 * roll())).one()
                here = (here + goes * step).let { it.copy(y = max(it.y, 0.8)) }
                flow *= 1.0 - 0.32 / pieces - (if (forks > 0) 0.0 else 0.75 / pieces)
                knots.add(Knot(at = here, thick = max(flow, THINNEST)))

                if (snapped && t > 0.55) {
                    break
                }

                if (forks > 0 && i < pieces && flow > 2.0 * THINNEST) {
                    // each to another side of it than the last (as leaves stand round a stem), rather sideways than at the look
                    turn += GOLDEN + 0.5 * roll()

                    val u = goes.across(At(x = 0.0, y = 0.0, z = 1.0)).one()
                    val v = goes.across(u)
                    val aside = u * cos(turn) + v * (0.6 * sin(turn))
                    val share = 0.60 + 0.10 * roll()
                    // (none straight down: it may hang a little)
                    val forkOut = (goes * 0.55 + aside + At(x = 0.0, y = 0.22, z = 0.0)).let { it.copy(y = max(it.y, -0.2)) }

                    bough(
                        on = at, inside = knots[knots.lastIndex - 1], from = knots.last(), along = goes, out = forkOut,
                        long = long * (0.66 - 0.26 * t + 0.08 * roll()),
                        thick = flow * share, forks = forks - 1, sides = max(TWIG_SIDES, sides - 2),
                    )
                    flow *= left(share)
                    goes = (goes - aside * 0.28).one()
                }
            }
        }

        /** The root that runs out of the foot's swelling at [round] radians, over the ground and into it. */
        private fun root(round: Double) {
            val knots = ArrayList<Knot>()
            val long = tree.spread * (0.75 + 0.3 * roll())
            val thick = tree.thick * (0.36 + 0.06 * roll())
            var turn = round
            var out = 0.35 * tree.thick
            var here = At(x = out * cos(turn), y = tree.thick * 1.15, z = out * sin(turn))

            knots.add(Knot(at = here, thick = thick))
            for (i in 1..ROOT_PIECES) {
                val t = i.toDouble() / ROOT_PIECES

                turn += (0.15 + 0.75 * t) * roll()
                out = long / ROOT_PIECES
                here = At(
                    x = here.x + out * cos(turn),
                    // steep down the foot, then winding along with its back out of the ground, its tip under it
                    y = tree.thick * 1.15 * exp(-3.8 * t) - 0.40 * thick * t * t,
                    z = here.z + out * sin(turn),
                )
                knots.add(Knot(at = here, thick = thick * (1.0 - 0.88 * t)))
            }
            all.add(Branch(knots = knots, sides = ROOT_SIDES))
        }
    }

    /**
     * What a mesh of branches is made of, three corners to a triangle: [places] three numbers a corner, [bark] two: how far
     * round its branch it lies and how far along, in metres, so the bark runs along every branch; [rounds] three: the way
     * out from the branch's middle, for the light to go round it and not only from face to face.
     */
    class Skin(val places: List<Double>, val bark: List<Double>, val rounds: List<Double>)

    /**
     * [branches], a tree's or any others, as triangles: every one a tapering tube of one skin, its rings shared by the
     * pieces at either side.
     */
    fun mesh(branches: List<Branch>): Skin {
        val places = ArrayList<Double>()
        val bark = ArrayList<Double>()
        val rounds = ArrayList<Double>()

        branches.forEachIndexed { number, branch ->
            val knots = branch.knots
            val sides = branch.sides
            // (what it is grown together with: the one that bears it, those it bears)
            val joins = branches.filterIndexed { i, other -> branch.on == i || other.on == number }
            // (round it in metres of where it is thickest: the furrows draw together as it thins)
            val girth = 2 * PI * knots.maxOf { it.thick }
            // (its bark begins somewhere else than its neighbour's)
            val begins = 13.7 * number
            var along = 0.0
            // the seam lies behind, away from the stage
            var u = At(x = 0.0, y = 0.0, z = -1.0)

            val rings = knots.mapIndexed { i, knot ->
                val before = knots[max(0, i - 1)].at
                val after = knots[min(knots.lastIndex, i + 1)].at
                val way = (after - before).one()

                // carried along from ring to ring, so the skin does not twist
                u = u.beside(way).let { if (it.long > 0.05) it else At(x = 1.0, y = 0.0, z = 0.0).beside(way) }.one()
                along += (knot.at - before).long

                val v = way.across(u)

                List(sides) { k ->
                    val a = 2 * PI * k / sides
                    val out = u * cos(a) + v * sin(a)
                    // furrowed: each side a little nearer or farther all along, more in old wood than in a twig
                    val furrow = 1.0 + 0.13 * (VistaNoise.hash(x = k * 2.31 + number, y = number * 0.77 + 5.0) - 0.5) * sides / TRUNK_SIDES
                    val splinter = if (branch.snapped && i == knots.lastIndex) {
                        way * (knot.thick * 1.6 * VistaNoise.hash(x = k * 5.17 + number, y = 3.0))
                    } else {
                        At(x = 0.0, y = 0.0, z = 0.0)
                    }

                    val skin = knot.at + out * (knot.thick * furrow * swell(branch = branch, knot = knot, out = out))
                    val filled = joins.maxOfOrNull { fillet(at = skin, thick = knot.thick, other = it) } ?: 0.0

                    (skin + out * filled + splinter) to out
                } to along
            }

            fun corner(ring: Int, k: Int) {
                val (at, out) = rings[ring].first[k % sides]

                places.add(at.x)
                places.add(at.y)
                places.add(at.z)
                bark.add(begins + girth * k / sides)
                bark.add(rings[ring].second)
                rounds.add(out.x)
                rounds.add(out.y)
                rounds.add(out.z)
            }

            for (i in 0 until rings.lastIndex) {
                for (k in 0 until sides) {
                    corner(ring = i, k = k)
                    corner(ring = i, k = k + 1)
                    corner(ring = i + 1, k = k + 1)
                    corner(ring = i, k = k)
                    corner(ring = i + 1, k = k + 1)
                    corner(ring = i + 1, k = k)
                }
            }

            // both ends closed: a fan over each
            for (ring in listOf(0, rings.lastIndex)) {
                for (k in 1 until sides - 1) {
                    corner(ring = ring, k = 0)
                    corner(ring = ring, k = k)
                    corner(ring = ring, k = k + 1)
                }
            }
        }

        return Skin(places = places, bark = bark, rounds = rounds)
    }

    /**
     * How far the skin of a branch [thick] m thick is filled out at [at], where the branch [other] comes near: most where
     * the two skins cross, nothing [HOLLOW] times the thinner one's thickness away. Both skins do it, so they meet in a round hollow
     * (the smooth union of two shapes, worked out at the corners only).
     */
    fun fillet(at: At, thick: Double, other: Branch): Double {
        var away = Double.MAX_VALUE
        var wide = 0.0

        for (i in 0 until other.knots.lastIndex) {
            val a = other.knots[i]
            val b = other.knots[i + 1]
            val way = b.at - a.at
            val on = at - a.at
            val t = ((on.x * way.x + on.y * way.y + on.z * way.z) / max(1e-9, way.long * way.long)).coerceIn(0.0, 1.0)
            val here = a.thick + (b.thick - a.thick) * t
            val far = (on - way * t).long - here

            if (far < away) {
                away = far
                wide = here
            }
        }

        val reach = HOLLOW * min(thick, wide)
        val near = max(0.0, 1.0 - abs(away) / reach)

        return 0.25 * reach * near * near
    }

    /** How far from the other's skin a branch's begins to fill out, in the thinner one's thicknesses. */
    private const val HOLLOW = 1.5

    /** How much wider the trunk is at [knot] on its side [out]: at its foot, most toward each root. */
    private fun swell(branch: Branch, knot: Knot, out: At): Double {
        if (branch.swells.isEmpty()) {
            return 1.0
        }

        val round = atan2(out.z, out.x)
        val ridge = branch.swells.maxOf { max(0.0, cos(round - it)).pow(14) }
        val up = max(0.0, knot.at.y) / knot.thick

        return 1.0 + 0.18 * exp(-1.1 * up) + ridge * (0.70 * exp(-0.9 * up) + 0.10 * exp(-0.25 * up))
    }

    /** How the thicknesses of two branches add up to their bearer's (2.0: their cut faces do; a tree's are nearer 2.3). */
    private const val FLOW = 2.3

    /** The turn from one branch to the next round their bearer, in radians. */
    private const val GOLDEN = 2.39996

    /** No twig is thinner than this, in metres: it would flicker from the seats; what is not twice as thick bears none. */
    private const val THINNEST = 0.03

    /** The pieces each is bent in, and the sides each has. */
    private const val TRUNK_PIECES = 14
    private const val LEADER_PIECES = 7
    private const val BOUGH_PIECES = 6
    private const val TWIG_PIECES = 4
    private const val ROOT_PIECES = 10
    private const val TRUNK_SIDES = 18
    private const val BOUGH_SIDES = 9
    private const val TWIG_SIDES = 5
    private const val ROOT_SIDES = 7
}
