/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.FOREST_PATH
import io.peekandpoke.klang.viz.liveact.stage.PLATEAU
import io.peekandpoke.klang.viz.liveact.stage.Woods
import io.peekandpoke.klang.viz.liveact.stage.WoodEyes
import io.peekandpoke.klang.viz.liveact.theatre.TheatreTiers
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/** The dead wood's cards (KLANG-00516, step 2): where they stand, which way they face, in which order they are drawn. */
class WoodsSpec : StringSpec({

    val plan = Woods.plan()
    val stems = plan.filter { it.kind == Woods.STEM }
    val firs = plan.filter { it.kind == Woods.FIR }

    /** How far round from straight behind the drummer a card's foot stands, to the right above 0 (radians). */
    fun round(card: Woods.Card): Double = atan2(card.x, -card.z)

    "the cards are drawn far to near, so a nearer one lies over a farther one" {
        plan.zipWithNext().forEach { (a, b) ->
            withClue("${a.kind} at ${a.r} m before ${b.kind} at ${b.r} m") {
                (b.r <= a.r) shouldBe true
            }
        }
    }

    "every rank of stems and of conifers has its trees, on its own ring" {
        (0 until Woods.STEM_RANKS).forEach { i ->
            val rank = stems.filter { it.rank == i.toDouble() }

            withClue("stem rank $i") {
                (rank.size > 5) shouldBe true
                rank.forEach { it.r shouldBe WoodEyes.stemRank(i) }
            }
        }

        (0 until Woods.FIR_RANKS).forEach { j ->
            withClue("conifer rank $j") {
                (firs.count { it.rank == j.toDouble() } > 10) shouldBe true
            }
        }
    }

    "each card stands on its ring and faces the stage's middle" {
        plan.filter { it.kind != Woods.EYES }.forEach { card ->
            withClue("${card.kind} ${card.rank}/${card.id}") {
                hypot(card.x, card.z) shouldBe (card.r plusOrMinus 1e-6)
                // across the ring, the way the angle round it grows (a tree's left and right as its shape has them):
                // stems and conifers alike turn that way
                card.alongX shouldBe (-card.z / card.r plusOrMinus 1e-9)
                card.alongZ shouldBe (card.x / card.r plusOrMinus 1e-9)
                (card.left < 0.0 && card.right > 0.0 && card.bottom == 0.0 && card.top > 10.0) shouldBe true
            }
        }
    }

    "each card holds all its tree can reach (the limits of `vStem` and `vFir`)" {
        stems.forEach { stem ->
            withClue("stem ${stem.rank}/${stem.id}") {
                // up: past the fade's end, 8 + 8 + 8 m and 0.04 of its ring
                (stem.top >= 24.0 + 0.04 * stem.r) shouldBe true
                // across: its flared foot (0.6 x 1.6), its longest bough (2.6 x 1.3), its lean (0.03 of its height)
                val reach = 0.96 + 3.38 + 0.03 * stem.top

                (stem.right >= reach && -stem.left >= reach) shouldBe true
            }
        }

        firs.forEach { fir ->
            withClue("conifer ${fir.rank}/${fir.id}") {
                // up: its top tier reaching a third of a tier (at most a fifth of it) over its height
                (fir.top >= fir.high * 1.07) shouldBe true
                // across: its widest tier (0.48 x 0.5 x 1.1 x 1.05 of its height) or its cell's cap, and its lean
                val reach = min(0.2772 * fir.high, 0.75 * fir.cell) + 0.015 * fir.high

                (fir.right >= reach && -fir.left >= reach) shouldBe true
            }
        }
    }

    "the stems stand toward the stage, on the plateau only near the fence; the conifers behind the audience, off the paths" {
        stems.forEach { stem ->
            withClue("stem ${stem.rank}/${stem.id} at ${round(stem)}") {
                // (a cell's width round its ring past the share's edge at most)
                val cell = Woods.STEM_CELL / stem.r
                (abs(round(stem)) < 1.9 + cell) shouldBe true

                if (stem.r <= PLATEAU) {
                    (abs(round(stem)) < Woods.STEMS_INSIDE + cell) shouldBe true
                }
            }
        }

        firs.forEach { fir ->
            val fromAudience = PI - abs(round(fir))

            withClue("conifer ${fir.rank}/${fir.id} at $fromAudience from behind the audience") {
                (fromAudience < PI - 1.1 + fir.cell / fir.r) shouldBe true

                // the angle round from straight behind the audience, as the theatre's stairs count it
                val theta = atan2(fir.x, fir.z)

                TheatreTiers.lowerStairs.forEach { stair ->
                    (fir.r * abs(theta - stair) >= FOREST_PATH + 0.1 * fir.high - 1e-6) shouldBe true
                }
            }
        }
    }

    "no stem stands before the great dead tree or close beside it" {
        val great = Woods.OLD.first()
        val far = hypot(great.x, great.z)
        val at = atan2(great.x, -great.z)

        // (its branches reach some 11 m to either side of it)
        stems.filter { it.r < far + 15.0 }.forEach { stem ->
            withClue("stem ${stem.rank}/${stem.id} at ${stem.x}, ${stem.z}") {
                (abs(round(stem) - at) * far > 9.0) shouldBe true
            }
        }
    }

    "the stems give way to conifers at the sides: both stand there, mixed" {
        val sides = { a: Double -> abs(a) in 1.3..1.7 }

        (stems.count { sides(round(it)) } > 20) shouldBe true
        (firs.count { sides(round(it)) } > 20) shouldBe true
    }

    "each pair of eyes is drawn after the stems farther off than it, before the nearer ones, so only those hide it" {
        WoodEyes.FAR.forEachIndexed { pair, far ->
            val at = plan.indexOfFirst { it.kind == Woods.EYES && it.rank == pair.toDouble() }

            withClue("pair $pair at $far m") {
                (at >= 0) shouldBe true
                plan[at].r shouldBe far
                plan.take(at).filter { it.kind == Woods.STEM }.forEach { (it.r > far) shouldBe true }
                plan.drop(at + 1).filter { it.kind == Woods.STEM }.forEach { (it.r < far) shouldBe true }
            }
        }
    }
})
