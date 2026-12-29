/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.abs

class DeadTreeSpec : StringSpec({

    val tree = DeadTree.Tree(seed = 5, trunk = 6.0, thick = 1.8, boughs = 5, reach = 9.0, forks = 2, roots = 7, spread = 5.0)
    val limbs = DeadTree.grow(tree)

    "every limb grows out of another one, or out of the ground: nothing hangs in the air" {
        val ends = limbs.map { it.to }.toSet()

        limbs.filter { it.from !in ends }.forEach { limb ->
            // the trunk's foot and the roots' beginnings: inside the trunk's foot
            (limb.from.y < tree.thick) shouldBe true
            (limb.from.copy(y = 0.0).long < tree.thick) shouldBe true
        }
    }

    "a limb thins out along its way, and no limb lies under the ground" {
        for (limb in limbs) {
            (limb.to.y >= 0.0) shouldBe true
            limb.thin shouldBeLessThan limb.thick * 1.05
            (limb.thin > 0.0) shouldBe true
        }
    }

    "the same seed grows the same tree, another one another" {
        DeadTree.grow(tree) shouldBe limbs
        (DeadTree.grow(tree.copy(seed = 6)) == limbs) shouldBe false
    }

    "a limb's mesh is a closed ring of faces, as wide as the limb" {
        val up = DeadTree.Limb(
            from = DeadTree.At(x = 1.0, y = 0.0, z = 2.0), to = DeadTree.At(x = 1.0, y = 4.0, z = 2.0), thick = 0.5, thin = 0.25,
        )
        val corners = DeadTree.mesh(listOf(up)).chunked(3)

        corners.size shouldBe 6 * DeadTree.SIDES
        for ((x, y, z) in corners) {
            val out = DeadTree.At(x = x - 1.0, y = 0.0, z = z - 2.0).long
            val wide = if (y < 2.0) 0.5 else 0.25

            (abs(out - wide) < 1e-9) shouldBe true
        }
    }
})
