/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How an old dead tree is grown, in plain numbers (the forest's motif and the giants beside it; `stage/Woods.kt` makes
 * meshes of them): a trunk that bends as it rises, branches that fork and bend the more the thinner they are, and roots
 * gripping the ground. A tree is a list of [Limb]s, each a piece of a tapering, [SIDES] sided branch, so its faces are
 * flat planes (`klangviz/ref/style.md`). Its foot stands at 0, 0, 0; y is up; every number is its [Tree.seed]'s.
 */
object DeadTree {

    /** How many sides a limb has. */
    const val SIDES = 7

    /** Pieces a branch is bent in, and pieces of the trunk. */
    private const val PIECES = 5
    private const val TRUNK_PIECES = 6

    /** A place, or a way, in metres. */
    data class At(val x: Double, val y: Double, val z: Double) {
        operator fun plus(o: At): At = At(x = x + o.x, y = y + o.y, z = z + o.z)
        operator fun times(by: Double): At = At(x = x * by, y = y * by, z = z * by)

        /** Its length. */
        val long: Double get() = sqrt(x * x + y * y + z * z)

        /** The same way, 1 long; straight up where it has no length. */
        fun one(): At = if (long > 1e-9) this * (1.0 / long) else At(x = 0.0, y = 1.0, z = 0.0)
    }

    /** A piece of a branch from [from] to [to], [thick] and [thin] metres from its middle at the two ends. */
    data class Limb(val from: At, val to: At, val thick: Double, val thin: Double)

    /**
     * One tree: its [seed]; its trunk [trunk] m high up to where it forks and [thick] m from its middle at the foot; its
     * main branches ([boughs]) some [reach] m long, forking [forks] times; its [roots], some [spread] m long.
     */
    data class Tree(
        val seed: Int,
        val trunk: Double,
        val thick: Double,
        val boughs: Int,
        val reach: Double,
        val forks: Int,
        val roots: Int,
        val spread: Double,
    )

    /** The tree [tree]'s limbs. */
    fun grow(tree: Tree): List<Limb> {
        val limbs = ArrayList<Limb>()
        var rolls = 0

        // a random number from -1 to 1, the next of this tree's
        fun roll(): Double = 2.0 * VistaNoise.hash(x = tree.seed * 3.71 + 0.13, y = (rolls++) * 1.37 + 0.71) - 1.0

        fun branch(from: At, way: At, long: Double, thick: Double, forks: Int) {
            var at = from
            var goes = way.one()
            val step = long / PIECES

            for (i in 0 until PIECES) {
                // bent a little at each piece, and drawn upward again, as wood that sought the light
                goes = (goes + At(x = 0.42 * roll(), y = 0.34 * roll() + 0.10, z = 0.30 * roll())).one()

                // (never down into the ground)
                val to = (at + goes * step).let { it.copy(y = max(it.y, 0.6)) }
                val here = thick * (1.0 - 0.72 * i / PIECES)
                val next = thick * (1.0 - 0.72 * (i + 1) / PIECES)

                limbs.add(Limb(from = at, to = to, thick = here, thin = next))
                at = to

                if (forks > 0 && i >= 1) {
                    val side = if (roll() < 0.0) -1.0 else 1.0
                    // out to one side in the plane across the look, a little toward it or away
                    val out = At(
                        x = goes.x + side * (0.75 + 0.3 * roll()) * abs(goes.y),
                        y = goes.y * 0.6 + 0.25 * roll(),
                        z = goes.z + 0.35 * roll(),
                    )

                    branch(from = at, way = out, long = long * (0.50 + 0.14 * roll()), thick = next * 0.72, forks = forks - 1)
                }
            }
        }

        // the trunk, winding
        var at = At(x = 0.0, y = 0.0, z = 0.0)
        val step = tree.trunk / TRUNK_PIECES

        for (i in 0 until TRUNK_PIECES) {
            val to = at + At(x = 0.20 * step * roll(), y = step, z = 0.14 * step * roll())
            // wide at its foot, narrow in its waist, wide again where it forks
            fun wide(k: Int): Double {
                val up = k.toDouble() / TRUNK_PIECES

                return tree.thick * (0.62 + 0.38 * (1.0 - up) * (1.0 - up) * (1.0 - up) + 0.06 * up)
            }

            limbs.add(Limb(from = at, to = to, thick = wide(i), thin = wide(i + 1)))
            at = to
        }

        // the main branches, fanned out from one side to the other
        for (b in 0 until tree.boughs) {
            val fan = if (tree.boughs > 1) 2.0 * b / (tree.boughs - 1) - 1.0 else 0.0
            val way = At(x = 1.15 * fan + 0.15 * roll(), y = 1.0 - 0.55 * abs(fan), z = 0.4 * roll())
            val long = tree.reach * (0.85 + 0.2 * roll())

            branch(from = at, way = way, long = long, thick = tree.thick * (0.42 + 0.07 * roll()), forks = tree.forks)
        }

        // the roots: out of the foot, over the ground and into it
        for (k in 0 until tree.roots) {
            val round = 2 * PI * (k + 0.35 * roll()) / tree.roots
            val long = tree.spread * (0.75 + 0.3 * roll())
            var from = At(x = 0.45 * tree.thick * cos(round), y = tree.thick * 0.75, z = 0.45 * tree.thick * sin(round))
            var turn = round

            for (i in 0 until ROOT_PIECES) {
                val up = tree.thick * 0.75 * (1.0 - (i + 1.0) / ROOT_PIECES) * (1.0 - (i + 1.0) / ROOT_PIECES)

                turn += 0.45 * roll()

                val to = At(
                    x = from.x + long / ROOT_PIECES * cos(turn),
                    y = up,
                    z = from.z + long / ROOT_PIECES * sin(turn),
                )
                val thick = tree.thick * 0.40

                limbs.add(
                    Limb(
                        from = from,
                        to = to,
                        thick = thick * (1.0 - 0.8 * i / ROOT_PIECES),
                        thin = thick * (1.0 - 0.8 * (i + 1) / ROOT_PIECES),
                    ),
                )
                from = to
            }
        }

        return limbs
    }

    private const val ROOT_PIECES = 4

    /** [limbs] as triangles, nine numbers each: every limb a tapering tube of [SIDES] sides, open at its ends. */
    fun mesh(limbs: List<Limb>): List<Double> {
        val out = ArrayList<Double>(limbs.size * SIDES * 18)

        for (limb in limbs) {
            val way = (limb.to + limb.from * -1.0).one()
            // two ways across it: any that is not along it, then the one across both
            val help = if (abs(way.y) < 0.9) At(x = 0.0, y = 1.0, z = 0.0) else At(x = 1.0, y = 0.0, z = 0.0)
            val u = across(way, help).one()
            val v = across(way, u)

            // (each piece begins a little inside the one it grows from, so no gap opens where the branch bends)
            val from = limb.from + way * (-0.35 * limb.thick)

            fun corner(end: At, r: Double, k: Int): At {
                val a = 2 * PI * k / SIDES

                return end + u * (r * cos(a)) + v * (r * sin(a))
            }

            for (k in 0 until SIDES) {
                val a = corner(end = from, r = limb.thick, k = k)
                val b = corner(end = from, r = limb.thick, k = k + 1)
                val c = corner(end = limb.to, r = limb.thin, k = k + 1)
                val d = corner(end = limb.to, r = limb.thin, k = k)

                for (p in listOf(a, b, c, a, c, d)) {
                    out.add(p.x)
                    out.add(p.y)
                    out.add(p.z)
                }
            }
        }

        return out
    }

    /** The way square to both [a] and [b]. */
    private fun across(a: At, b: At): At = At(x = a.y * b.z - a.z * b.y, y = a.z * b.x - a.x * b.z, z = a.x * b.y - a.y * b.x)
}
