/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.common.math

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlin.math.floor

/**
 * Pins the fixed-point [CycleTime] primitive semantics — especially the cases the migration review
 * flagged: negative-time floor/frac/mod, exact tuplet snapping, and round-half-up (not banker's).
 */
class CycleTimeSpec : StringSpec({

    val T = CycleTime.T // 691891200.0
    val grid = CycleTime.GRID

    "T is 2^10 * 3^3 * 5^2 * 7 * 11 * 13 (KLANG-00506; before: 2^20 * 3 * 5 * 7 = 110100480)" {
        T shouldBe 1024.0 * 27 * 25 * 7 * 11 * 13
        T shouldBe 691891200.0
    }

    "T is exact for 1/1024, 1/27, 1/25, 1/7, 1/11, 1/13 and their products" {
        for (n in listOf(2, 1024, 3, 9, 27, 5, 25, 7, 11, 13, 52, 99, 143, 945, 3003)) {
            val step = CycleTime.ofSubdivision(1, n)

            (step.ticks * n) shouldBe T
            CycleTime.ofSubdivision(n, n) shouldBe CycleTime.ONE
        }
    }

    "2^53 ticks are about 13.0 million cycles" {
        val cycles = 9007199254740992.0 / T

        (cycles > 13.0e6) shouldBe true
        (cycles < 13.1e6) shouldBe true
    }

    // --- Exact arithmetic (no rounding) ---

    "plus / minus / times are exact integer tick arithmetic" {
        (CycleTime.ofCycleIndex(3) - CycleTime.ofCycleIndex(1)) shouldBe CycleTime.ofCycleIndex(2)
        (CycleTime.HALF + CycleTime.HALF) shouldBe CycleTime.ONE
        (CycleTime.QUARTER * 4) shouldBe CycleTime.ONE
    }

    // --- Tuplet snapping: round-half-up keeps thirds exact (plain floor would be one tick low) ---

    "ofSubdivision tiles exactly for divisors of T (triplets, quintuplets, septuplets)" {
        CycleTime.ofSubdivision(1, 3).ticks shouldBe 230630400.0    // T/3 exact
        CycleTime.ofSubdivision(3, 3) shouldBe CycleTime.ONE         // 3 thirds == 1 cycle
        CycleTime.ofSubdivision(5, 5) shouldBe CycleTime.ONE
        CycleTime.ofSubdivision(7, 7) shouldBe CycleTime.ONE
    }

    "ofCycles(1/3) rounds to the nearest tick (230630400), not truncated (230630399)" {
        // 1.0/3.0 is just below a true third; plain floor would give 230630399.
        CycleTime.ofCycles(1.0 / 3.0).ticks shouldBe 230630400.0
    }

    "ofCycles never produces -0.0" {
        CycleTime.ofCycles(-0.0).ticks shouldBe 0.0
        (CycleTime.ofCycles(-0.0) == CycleTime.ZERO) shouldBe true
    }

    // --- Negative-time semantics (early()/rev() can reach negative cycle positions) ---

    "cycleIndex floors toward -infinity for negative times" {
        CycleTime.ofCycles(-0.25).cycleIndex() shouldBe -1
        CycleTime.ofCycleIndex(-1).cycleIndex() shouldBe -1
        CycleTime.ofCycles(0.25).cycleIndex() shouldBe 0
    }

    "floorToCycle / ceilToCycle for negative times" {
        CycleTime.ofCycles(-0.25).floorToCycle() shouldBe CycleTime.ofCycleIndex(-1)
        CycleTime.ofCycles(-0.25).ceilToCycle() shouldBe CycleTime.ZERO
        CycleTime.ofCycleIndex(-1).ceilToCycle() shouldBe CycleTime.ofCycleIndex(-1) // already on boundary
    }

    "fracOfCycle is always in [0,1) including negatives" {
        CycleTime.ofCycles(-0.25).fracOfCycle().toCycles() shouldBe 0.75
        CycleTime.ofCycles(0.25).fracOfCycle().toCycles() shouldBe 0.25
        CycleTime.ofCycleIndex(-2).fracOfCycle() shouldBe CycleTime.ZERO
    }

    "modCycles wraps to a non-negative result" {
        // -0.25 cycle mod 1 cycle == 0.75 cycle
        CycleTime.ofCycles(-0.25).modCycles(CycleTime.ONE).toCycles() shouldBe 0.75
        CycleTime.ofCycles(2.5).modCycles(CycleTime.ONE).toCycles() shouldBe 0.5
    }

    // --- snapToGrid (KLANG-00506) ---

    "the grid has 6720 lines per cycle, 102960 ticks apart" {
        CycleTime.GRID_LINES shouldBe 6720.0
        grid shouldBe 102960.0
        (grid * CycleTime.GRID_LINES) shouldBe T
    }

    "snapToGrid keeps a value on a grid line" {
        CycleTime(5 * grid).snapToGrid(slack = 10.0) shouldBe CycleTime(5 * grid)
        CycleTime.ONE.snapToGrid(slack = 10.0) shouldBe CycleTime.ONE
    }

    "snapToGrid pulls a value within the slack before or after a line onto the line" {
        CycleTime(5 * grid - 10.0).snapToGrid(slack = 10.0) shouldBe CycleTime(5 * grid)
        CycleTime(5 * grid + 10.0).snapToGrid(slack = 10.0) shouldBe CycleTime(5 * grid)
        CycleTime(T - 3.0).snapToGrid(slack = 10.0) shouldBe CycleTime.ONE
    }

    "snapToGrid leaves a value just outside the slack where it is" {
        CycleTime(5 * grid - 11.0).snapToGrid(slack = 10.0) shouldBe CycleTime(5 * grid - 11.0)
        CycleTime(5 * grid + 11.0).snapToGrid(slack = 10.0) shouldBe CycleTime(5 * grid + 11.0)
    }

    "snapToGrid leaves a true place off the grid alone (1/17 is at least grid / 17 ticks from a line)" {
        val place = CycleTime.ofSubdivision(5, 17)

        place.snapToGrid(slack = 129.0) shouldBe place
    }

    "snapToGrid works for negative times and never gives -0.0" {
        CycleTime(-3 * grid + 4.0).snapToGrid(slack = 5.0) shouldBe CycleTime(-3 * grid)
        CycleTime(-3 * grid - 4.0).snapToGrid(slack = 5.0) shouldBe CycleTime(-3 * grid)

        val zero = CycleTime(-4.0).snapToGrid(slack = 5.0)

        zero shouldBe CycleTime.ZERO
        (1.0 / zero.ticks) shouldBe Double.POSITIVE_INFINITY
    }

    "snapToGrid with slack 0 changes nothing" {
        CycleTime(5 * grid + 1.0).snapToGrid(slack = 0.0) shouldBe CycleTime(5 * grid + 1.0)
        CycleTime(5 * grid - 0.5).snapToGrid(slack = 0.0) shouldBe CycleTime(5 * grid - 0.5)
    }

    "stretchSlack is f + 1 for a stretch and 0 otherwise" {
        CycleTime.stretchSlack(9.0) shouldBe 10.0
        CycleTime.stretchSlack(1.5) shouldBe 2.5
        CycleTime.stretchSlack(1.0) shouldBe 0.0
        CycleTime.stretchSlack(0.25) shouldBe 0.0
    }

    "CycleTimeSpan.snapToGrid snaps both ends" {
        val span = CycleTimeSpan(begin = CycleTime(grid - 3.0), end = CycleTime(2 * grid + 2.0))

        span.snapToGrid(slack = 10.0) shouldBe CycleTimeSpan(begin = CycleTime(grid), end = CycleTime(2 * grid))
    }

    "CycleTimeSpan.snapToGrid never makes a span that was not empty empty" {
        // A short point sample (for example through sine.slow(8)) around a line: both ends would land on it
        val span = CycleTimeSpan(begin = CycleTime(2 * grid - 3.0), end = CycleTime(2 * grid + 4.0))

        span.snapToGrid(slack = 10.0) shouldBe span
    }

    "CycleTimeSpan.snapToGrid moves an empty span near a line onto the line (the guard is for spans that were not empty)" {
        val point = CycleTimeSpan(begin = CycleTime(grid + 3.0), end = CycleTime(grid + 3.0))

        point.snapToGrid(slack = 10.0) shouldBe CycleTimeSpan(begin = CycleTime(grid), end = CycleTime(grid))
    }

    "CycleTimeSpan.snapToGrid with slack 0 changes nothing" {
        val span = CycleTimeSpan(begin = CycleTime(grid - 3.0), end = CycleTime(2 * grid + 2.0))

        span.snapToGrid(slack = 0.0) shouldBe span
    }

    "values a tick or less apart that round to the same tick are isSameTick, and CycleTimeSpan equality agrees (tick doubles)" {
        val a = CycleTime(5 * grid)
        val nudged = listOf(5 * grid - 0.5, 5 * grid - 0.25, 5 * grid + 0.25, 5 * grid + 0.49).map { CycleTime(it) }
        val apart = listOf(5 * grid - 0.51, 5 * grid + 0.5, 5 * grid + 1.0).map { CycleTime(it) }

        nudged.filterNot { it.isSameTick(a) } shouldBe emptyList()
        apart.filter { it.isSameTick(a) } shouldBe emptyList()
        nudged.map { it.ticks } shouldBe List(nudged.size) { 5 * grid }

        val span = CycleTimeSpan(begin = a, end = CycleTime(9 * grid))

        for (n in nudged) {
            val other = CycleTimeSpan(begin = n, end = CycleTime(9 * grid + 0.3))

            (other == span) shouldBe true
            other.hashCode() shouldBe span.hashCode()
        }

        for (n in apart) {
            (CycleTimeSpan(begin = n, end = CycleTime(9 * grid)) == span) shouldBe false
        }
    }

    "scaleBy and divBy keep the fraction of a tick, ticks reads it rounded (tick doubles)" {
        val seventeenth = CycleTime.ONE.divBy(17.0)

        seventeenth.ticks shouldBe floor(T / 17 + 0.5)
        seventeenth.scaleBy(17.0).isSameTick(CycleTime.ONE) shouldBe true
        CycleTime(T / 17).times(17).isSameTick(CycleTime.ONE) shouldBe true
    }
})
