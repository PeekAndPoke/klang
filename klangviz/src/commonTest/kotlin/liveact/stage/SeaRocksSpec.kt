/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlin.math.abs
import kotlin.math.hypot

/** The sea's rocks ([SeaRocks]): their layers, their bounds, the open sea, the lighthouse's footing. */
class SeaRocksSpec : StringSpec({

    "every rock's layers lie one on another from its foot to its height, the first a notch at the waterline" {
        for (rock in SeaRocks.ALL) {
            val tops = SeaRocks.tops(rock)

            (tops.isNotEmpty()) shouldBe true
            tops.last() shouldBe rock.high
            (tops.zipWithNext().all { (a, b) -> b > a }) shouldBe true
            (tops.first() > rock.foot) shouldBe true

            if (rock.foot == 0.0 && rock.high > SeaRocks.NOTCH_HIGH * 2) {
                tops.first() shouldBe SeaRocks.NOTCH_HIGH
            }
        }
    }

    "no corner of a rock lies below its foot or above its height, nor farther out than it may reach" {
        for (rock in SeaRocks.ALL) {
            val mesh = SeaRocks.mesh(rock)
            val reach = SeaRocks.spread(rock)

            (mesh.positions.size % 9) shouldBe 0
            (mesh.positions.size / 3) shouldBe mesh.tone.size

            for (i in mesh.positions.indices step 3) {
                val x = mesh.positions[i]
                val y = mesh.positions[i + 1]
                val z = mesh.positions[i + 2]

                (x == x && y == y && z == z) shouldBe true
                (y >= rock.foot - 1e-9 && y <= rock.high + 1e-9) shouldBe true
                (hypot(x - rock.x, z - rock.z) <= reach) shouldBe true
            }
        }
    }

    "the sea straight behind the drummer stays open: no rock reaches into it" {
        for (rock in SeaRocks.ALL) {
            val middle = SeaRocks.angleOf(x = rock.x, z = rock.z)
            val half = SeaRocks.spread(rock) / hypot(rock.x, rock.z)

            (abs(middle) - half > SeaRocks.OPEN) shouldBe true
        }
    }

    "every rock stands out in the sea, clear of the plateau and its shore" {
        // the shore reaches at most 172 m from the stage's middle (`SHORE_FARTHEST`: the plateau's 90 m, the shore's 68 m
        // and its wander's 14 m)
        for (rock in SeaRocks.ALL) {
            (hypot(rock.x, rock.z) - SeaRocks.spread(rock) > 175.0) shouldBe true
        }
    }

    "a rock's slanted top never sinks below the ring under it" {
        for (rock in SeaRocks.ALL) {
            val mesh = SeaRocks.mesh(rock)

            (mesh.capLowest >= mesh.crown) shouldBe true
            (mesh.capLowest <= rock.high) shouldBe true
        }
    }

    "the lighthouse stands on the first headland's top, toward the open sea" {
        val (x, z, ground) = SeaRocks.LIGHTHOUSE
        val headland = SeaRocks.ALL.first { it.seed == 40 }

        ground shouldBe headland.high
        (hypot(x - headland.x, z - headland.z) < headland.wide * 0.7) shouldBe true

        // the tower's foot inside the top's outline: the outline round its spot (round 0, along the long axis, and the
        // corners to either side) reaches farther out than the tower's far side
        val crown = SeaRocks.mesh(headland).crownCorners
        val far = SeaRocks.LIGHTHOUSE_OUT * headland.wide + SeaRocks.LIGHTHOUSE_FOOT

        for (j in listOf(crown.lastIndex, 0, 1)) {
            (crown[j].first > far) shouldBe true
        }

        (abs(SeaRocks.angleOf(x = x, z = z)) < abs(SeaRocks.angleOf(x = headland.x, z = headland.z))) shouldBe true
    }

    "a rock of no height or no layer has no layers" {
        SeaRocks.tops(SeaRock(x = 0.0, z = -300.0, wide = 5.0, deep = 5.0, turn = 0.0, high = 0.0, seed = 1)).isEmpty() shouldBe true
        SeaRocks.tops(SeaRock(x = 0.0, z = -300.0, wide = 5.0, deep = 5.0, turn = 0.0, high = 10.0, seed = 1, layer = Double.NaN))
            .isEmpty() shouldBe true
        SeaRocks.mesh(SeaRock(x = 0.0, z = -300.0, wide = 5.0, deep = 5.0, turn = 0.0, high = 0.0, seed = 1)).positions.size shouldBe 0
    }
})
