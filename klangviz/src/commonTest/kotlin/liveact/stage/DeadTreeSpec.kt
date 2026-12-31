/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.abs

class DeadTreeSpec : StringSpec({

    val tree = DeadTree.Tree(
        seed = 5, trunk = 9.0, thick = 1.8, lean = 2.0, boughs = 5, low = 0.5, first = -1.0, reach = 11.0, forks = 2,
        roots = 7, spread = 7.0,
    )
    val branches = DeadTree.grow(tree)
    val trunk = branches.first()
    val roots = branches.takeLast(tree.roots)
    val crown = branches.drop(1).dropLast(tree.roots)

    "every branch begins on the middle of a thicker one, every root inside the trunk's foot: nothing hangs in the air" {
        crown.forEachIndexed { i, branch ->
            withClue("branch $i") {
                val begins = branch.knots.first()

                branches[branch.on!!].knots.any { it.at == begins.at && it.thick > begins.thick } shouldBe true
            }
        }
        roots.forEach { root ->
            val begins = root.knots.first().at

            begins.copy(y = 0.0).long shouldBeLessThan tree.thick
            begins.y shouldBeLessThan 2.0 * tree.thick
        }
    }

    "the boughs leave the trunk at different heights, to both sides" {
        val on = trunk.knots.map { it.at }.toSet()
        val boughs = crown.filter { it.knots.first().at in on }

        boughs.size shouldBe tree.boughs
        // (from the lowest to the highest nearly half the trunk's height, no two at one)
        val heights = boughs.map { it.knots.first().at.y }.sorted()

        (heights.last() - heights.first() > 0.4 * tree.trunk) shouldBe true
        heights.toSet().size shouldBe tree.boughs
        boughs.map { it.knots.last().at.x > it.knots.first().at.x }.toSet().size shouldBe 2
    }

    "no branch comes out of the trunk wider than the trunk, nor grows thicker on its way" {
        for (branch in branches) {
            branch.knots.zipWithNext { a, b -> (b.thick <= a.thick) shouldBe true }
            (branch.knots.last().thick > 0.0) shouldBe true
        }
    }

    "only the trunk's foot and the roots reach into the ground" {
        crown.forEach { branch -> branch.knots.forEach { (it.at.y > 0.5) shouldBe true } }
    }

    "the same seed grows the same tree, another one another" {
        DeadTree.grow(tree) shouldBe branches
        (DeadTree.grow(tree.copy(seed = 6)) == branches) shouldBe false
    }

    "a branch's skin has no gap where it bends: every edge is shared by two of its triangles" {
        // (told apart by place: corners at one place are one)
        val corners = DeadTree.mesh(listOf(crown.first())).places.chunked(3)
        val edges = corners.chunked(3).flatMap { (a, b, c) -> listOf(setOf(a, b), setOf(b, c), setOf(c, a)) }

        edges.groupingBy { it }.eachCount().values.toSet() shouldBe setOf(2)
    }

    "where a branch leaves another their skins fill out toward each other, and nowhere else" {
        fun straight(from: DeadTree.At, to: DeadTree.At) = DeadTree.Branch(
            knots = listOf(DeadTree.Knot(at = from, thick = 1.0), DeadTree.Knot(at = to, thick = 1.0)), sides = 7,
        )
        // it goes along y, a metre thick
        val other = straight(from = DeadTree.At(x = 0.0, y = -9.0, z = 0.0), to = DeadTree.At(x = 0.0, y = 9.0, z = 0.0))
        fun filled(x: Double) = DeadTree.fillet(at = DeadTree.At(x = x, y = 0.0, z = 0.0), thick = 0.5, other = other)

        // most where the skins cross, less to either side of it, nothing farther off or deep inside
        (filled(1.0) > 0.1) shouldBe true
        (filled(1.3) in 0.01..0.1) shouldBe true
        (filled(0.7) in 0.01..0.1) shouldBe true
        filled(2.0) shouldBe 0.0
        filled(0.1) shouldBe 0.0

        // and the mesh does it, for the branch and for the one that bears it
        val side = straight(from = DeadTree.At(x = 0.0, y = 0.0, z = 0.0), to = DeadTree.At(x = 1.0, y = 0.0, z = 0.0))
        fun out(skin: DeadTree.Skin) = skin.places.chunked(3).map { (x, _, z) -> DeadTree.At(x = x, y = 0.0, z = z).long }
        // (one more ring where the side branch comes out)
        val ringed = other.copy(knots = listOf(other.knots[0], DeadTree.Knot(at = side.knots[0].at, thick = 1.0), other.knots[1]))
        val apart = out(DeadTree.mesh(listOf(ringed, side)))
        val grown = out(DeadTree.mesh(listOf(ringed, side.copy(on = 0))))
        val ofBearer = 6 * 7 * 2
        val more = grown.zip(apart) { a, b -> a - b }.take(ofBearer)

        more.all { it >= -1e-9 } shouldBe true
        more.any { it > 0.05 } shouldBe true
    }

    "a branch's skin lies as far from its middle as the branch is thick, but for its furrows, and has its bark's place" {
        val up = DeadTree.Branch(
            knots = listOf(
                DeadTree.Knot(at = DeadTree.At(x = 1.0, y = 0.0, z = 2.0), thick = 0.5),
                DeadTree.Knot(at = DeadTree.At(x = 1.0, y = 4.0, z = 2.0), thick = 0.25),
            ),
            sides = 7,
        )
        val skin = DeadTree.mesh(listOf(up))

        skin.bark.size * 3 shouldBe skin.places.size * 2
        skin.rounds.size shouldBe skin.places.size
        skin.places.chunked(3).forEachIndexed { i, at ->
            val bark = skin.bark.subList(2 * i, 2 * i + 2)
            val round = skin.rounds.subList(3 * i, 3 * i + 3)
            val way = DeadTree.At(x = at[0] - 1.0, y = 0.0, z = at[2] - 2.0)
            val out = way.long

            // (straight out from the middle to this corner)
            ((way.one() - DeadTree.At(x = round[0], y = round[1], z = round[2])).long < 1e-9) shouldBe true

            val wide = if (at[1] < 2.0) 0.5 else 0.25

            (abs(out / wide - 1.0) < 0.07) shouldBe true
            bark[1] shouldBe at[1]
        }
    }
})
