/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeSorted
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Readiness.Part

/** The one bar over everything before the show (KLANG-00580). */
class GettingReadySpec : StringSpec({

    "the bar only ever goes on, though the figures and the stage get ready side by side, and ends full" {
        val told = mutableListOf<Readiness>()
        val ready = GettingReady { told.add(it) }

        ready.done(part = Part.Stage, share = 0.99)
        ready.done(part = Part.Figures, share = 0.5)
        // (a step back counts nothing: were it kept, the next part's beginning would be told with less than before)
        ready.done(part = Part.Stage, share = 0.0)
        ready.done(part = Part.Stage, share = Double.NaN)
        Part.entries.forEach { ready.done(it) }

        told.map { it.share }.shouldBeSorted()
        told.first().share shouldBeGreaterThan 0.0
        told.last().share shouldBe (1.0 plusOrMinus 1e-9)
    }

    "it names the first part that is not done" {
        val told = mutableListOf<Readiness>()
        val ready = GettingReady { told.add(it) }

        ready.done(Part.Stage)
        told.last().part shouldBe Part.Figures
        ready.done(Part.Figures)
        told.last().part shouldBe Part.Band
        ready.done(Part.Band)
        told.last().part shouldBe Part.Shaders
    }

    "small steps are told now and then, not each" {
        var told = 0
        val ready = GettingReady { told++ }

        repeat(10_000) { ready.done(part = Part.Shaders, share = it / 10_000.0) }

        told shouldBeLessThan 100
    }

    "where the figures fail, it says so and stays where it was" {
        var last = Readiness.NONE
        val ready = GettingReady { last = it }

        ready.done(part = Part.Stage, share = 0.5)

        val before = last

        ready.failed()
        last shouldBe before.copy(failed = true)
        // (the stage may go on for a moment)
        ready.done(Part.Stage)
        last shouldBe before.copy(failed = true)
    }
})
