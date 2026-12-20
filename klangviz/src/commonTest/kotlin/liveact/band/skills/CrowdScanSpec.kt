/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.skills

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.triggers.ChanceInSlots
import kotlin.math.abs

private val SCAN = CrowdScan(
    timing = ChanceInSlots(
        every = 31.0, chance = 0.5, least = 7.0, most = 9.0, earliest = 0.5, reserve = 11.0, rise = 1.2, fall = 1.8,
    ),
    wide = 60.0,
    off = 30.0,
)

/** The scan's uses in the first [until] seconds: each the angles one after another, looked at every twentieth of a second. */
private fun passes(roll: (Double) -> Double, until: Double): List<List<Double>> {
    val out = mutableListOf<MutableList<Double>>()
    var open: MutableList<Double>? = null
    var t = 0.0

    while (t < until) {
        val angle = SCAN.angleAt(t = t, roll = roll)

        if (angle == null) {
            open = null
        } else {
            val list = open ?: mutableListOf<Double>().also { out.add(it) }

            open = list
            list.add(angle)
        }

        t += 0.05
    }

    return out
}

class CrowdScanSpec : StringSpec({

    val show = Show(seed = 7)
    val roll = { i: Double -> show.own(index = i, salt = 67.0) }

    "a scan is one even pass from one side of the crowd to the other, and both ways come" {
        val all = passes(roll = roll, until = 3000.0)
        var leftToRight = 0
        var rightToLeft = 0

        all.size shouldBeGreaterThan 20

        for (pass in all) {
            val way = if (pass.last() > pass.first()) 1.0 else -1.0

            if (way > 0) {
                leftToRight += 1
            } else {
                rightToLeft += 1
            }

            // it begins at one end and ends at the other
            pass.first() shouldBe ((-way * 60.0) plusOrMinus 1.5)
            pass.last() shouldBe ((way * 60.0) plusOrMinus 1.5)

            // evenly: every step the same way and the same size
            val steps = pass.zipWithNext { a, b -> (b - a) * way }
            val mean = steps.average()

            for (step in steps) {
                withClue("a step of $step degrees against the mean $mean") {
                    step shouldBeGreaterThan 0.0
                    abs(step - mean) shouldBe (0.0 plusOrMinus 1e-6)
                }
            }

            // slowly: seven seconds and more for the 120 degrees
            (pass.size * 0.05) shouldBeGreaterThan 7.0
        }

        leftToRight shouldBeGreaterThan 3
        rightToLeft shouldBeGreaterThan 3
    }

    "it looks somewhere exactly where its timing has it in use" {
        var t = 0.0

        while (t < 400.0) {
            val angle = SCAN.angleAt(t = t, roll = roll)
            val used = SCAN.timing.inUse(t = t, roll = SCAN.own(roll)) > 0.0

            val span = SCAN.timing.spanAt(t = t, roll = SCAN.own(roll))
            val atAnEnd = span != null && (t == span.start || t == span.endInclusive)

            withClue("at $t s") {
                if (!atAnEnd) {
                    (angle != null) shouldBe used
                }
            }

            t += 0.37
        }
    }
})
