/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.abs

class WoodEyesSpec : StringSpec({

    "the first pair is where the wood always had it until its first move, and open" {
        for (t in listOf(0.0, 1.0, 10.0, Double.NaN)) {
            WoodEyes.spell(pair = 0, t = t) shouldBe 0
            WoodEyes.at(pair = 0, t = t) shouldBe WoodEyes.FIRST
        }
    }

    "each pair moves seldom, at spells of different lengths, and is closed where it moves" {
        val step = 0.05

        for (pair in 0 until WoodEyes.PAIRS) {
            val moves = mutableListOf<Double>()
            var was = WoodEyes.spell(pair = pair, t = 0.0)
            var t = 0.0

            while (t < 4000.0) {
                t += step
                val n = WoodEyes.spell(pair = pair, t = t)

                // one spell after the other, none skipped
                (n - was) shouldBe (if (n != was) 1 else 0)

                if (n != was) {
                    moves += t
                    WoodEyes.at(pair = pair, t = t).open shouldBeLessThan 0.05
                    WoodEyes.at(pair = pair, t = t - step).open shouldBeLessThan 0.05
                }

                was = n
            }

            val gaps = moves.zipWithNext { a, b -> b - a }

            moves.size.toDouble() shouldBeGreaterThan 4000.0 / WoodEyes.SPELL * 0.8
            moves.size.toDouble() shouldBeLessThan 4000.0 / WoodEyes.SPELL * 1.2
            gaps.min() shouldBeGreaterThan 0.4 * WoodEyes.SPELL - step
            gaps.max() shouldBeLessThan 1.6 * WoodEyes.SPELL + step
            // not on a beat: the spells differ
            (gaps.max() - gaps.min()) shouldBeGreaterThan 0.3 * WoodEyes.SPELL
        }
    }

    "the first pair is always there; the others only now and then, so mostly one pair shows, sometimes more" {
        var one = 0
        var more = 0
        val times = (0 until 20000).map { 60.0 + it * 3.1 }

        for (t in times) {
            // the pairs open at that time (one about to move or just moved counts as not open)
            val shown = (0 until WoodEyes.PAIRS).count { WoodEyes.at(pair = it, t = t).open > 0.5 }

            WoodEyes.at(pair = 0, t = t).open shouldBeGreaterThan 0.0

            if (shown == 1) {
                one++
            } else if (shown > 1) {
                more++
            }
        }

        // some two thirds of the time one pair, now and then two or three
        one shouldBeGreaterThan times.size * 58 / 100
        more shouldBeGreaterThan times.size * 20 / 100
        more shouldBeLessThan times.size * 42 / 100
    }

    "each pair keeps its own spells: they seldom move at the same moment" {
        fun movesOf(pair: Int): List<Double> {
            val moves = mutableListOf<Double>()
            var was = 0
            var t = 0.0

            while (t < 4000.0) {
                t += 0.05
                val n = WoodEyes.spell(pair = pair, t = t)

                if (n != was) {
                    moves += t
                }

                was = n
            }

            return moves
        }

        val all = (0 until WoodEyes.PAIRS).map { movesOf(it) }

        for (a in 0 until WoodEyes.PAIRS) {
            for (b in a + 1 until WoodEyes.PAIRS) {
                // moves of two pairs within a second of each other: by chance now and then, never as a rule
                val together = all[a].count { ta -> all[b].any { tb -> abs(ta - tb) < 1.0 } }

                together shouldBeLessThan all[a].size / 5
            }
        }
    }

    "a pair is hidden only by the ranks of stems before it: the first two before the third rank, the last behind it" {
        // the cut is the third rank itself
        WoodEyes.NEARER shouldBe WoodEyes.stemRank(2)
        // the ranks grow outward, the second before every pair
        WoodEyes.stemRank(1) shouldBeGreaterThan WoodEyes.stemRank(0)
        WoodEyes.stemRank(1) shouldBeLessThan WoodEyes.FAR.min()
        // the first two pairs before the third rank, the last between the third and the fourth
        WoodEyes.FAR[0] shouldBeLessThan WoodEyes.stemRank(2)
        WoodEyes.FAR[1] shouldBeLessThan WoodEyes.stemRank(2)
        WoodEyes.FAR[2] shouldBeGreaterThan WoodEyes.stemRank(2)
        WoodEyes.FAR[2] shouldBeLessThan WoodEyes.stemRank(3)
    }

    "every pair stays among the dead stems seen through the fence, low over the ground, at its own depth" {
        for (pair in 0 until WoodEyes.PAIRS) {
            val places = mutableSetOf<Double>()

            for (i in 0 until 3000) {
                val glance = WoodEyes.at(pair = pair, t = 50.0 + i * 1.7)

                abs(glance.round) shouldBeLessThanOrEqual WoodEyes.ROUND
                glance.high shouldBeGreaterThan WoodEyes.LOW - 1e-9
                glance.high shouldBeLessThanOrEqual WoodEyes.HIGH
                glance.far shouldBe WoodEyes.FAR[pair]
                places += glance.round
            }

            // each pair does go elsewhere
            places.size shouldBeGreaterThan 20
        }
    }
})
