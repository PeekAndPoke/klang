/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.song.Wobble
import kotlin.math.abs

class FretWiggleSpec : StringSpec({

    "a note with neither a vibrato nor a tremolo does not rock the hand" {
        FretWiggle.size(Wobble.NONE) shouldBe 0.0
        FretWiggle.size(Wobble(vibratoRate = 6.0, tremoloRate = 6.0)) shouldBe 0.0

        for (since in listOf(0.0, 0.1, 0.3, 0.77)) {
            withClue(since) { FretWiggle.at(wobble = Wobble.NONE, since = since, left = 1.0) shouldBe 0.0 }
        }
    }

    "the rocking grows with the depth, the tremolo counting less than the vibrato, up to its most at a full vibrato" {
        val depths = listOf(0.01, 0.03, 0.1, 0.2, 0.4)
        val sizes = depths.map { FretWiggle.size(Wobble(vibrato = it)) }

        sizes.zipWithNext().forEach { (a, b) -> b shouldBeGreaterThan a }
        FretWiggle.size(Wobble(vibrato = 0.2, tremolo = 0.2)) shouldBeGreaterThan FretWiggle.size(Wobble(vibrato = 0.2))
        FretWiggle.size(Wobble(tremolo = 0.2)) shouldBeLessThan FretWiggle.size(Wobble(vibrato = 0.2))
        FretWiggle.size(Wobble(tremolo = 0.2)) shouldBeGreaterThan 0.0
        FretWiggle.size(Wobble(vibrato = FretWiggle.FULL)) shouldBe (FretWiggle.MOST plusOrMinus 1e-12)
        // the square-root law: a quarter of the full depth rocks half the most
        FretWiggle.size(Wobble(vibrato = FretWiggle.FULL / 4)) shouldBe (FretWiggle.MOST / 2 plusOrMinus 1e-12)
        FretWiggle.size(Wobble(vibrato = 12.0, tremolo = 1.0)) shouldBe (FretWiggle.MOST plusOrMinus 1e-12)
        // a few millimetres at the most
        FretWiggle.MOST shouldBeLessThanOrEqual 0.005
    }

    "the rocking keeps the vibrato's rate, else the tremolo's, else the usual one, held to what a hand does" {
        FretWiggle.rate(Wobble(vibrato = 0.1, vibratoRate = 5.0, tremolo = 0.2, tremoloRate = 6.5)) shouldBe 5.0
        FretWiggle.rate(Wobble(tremolo = 0.2, tremoloRate = 6.5)) shouldBe 6.5
        // a vibrato with no rate known takes the tremolo's
        FretWiggle.rate(Wobble(vibrato = 0.1, tremolo = 0.2, tremoloRate = 6.5)) shouldBe 6.5
        FretWiggle.rate(Wobble(vibrato = 0.1)) shouldBe FretWiggle.USUAL
        // a rate without its depth is not the note's
        FretWiggle.rate(Wobble(vibratoRate = 6.0, tremolo = 0.2)) shouldBe FretWiggle.USUAL
        FretWiggle.rate(Wobble(vibrato = 0.1, vibratoRate = 0.5)) shouldBe FretWiggle.SLOWEST
        FretWiggle.rate(Wobble(vibrato = 0.1, vibratoRate = 30.0)) shouldBe FretWiggle.FASTEST
    }

    "the rocking comes in after the note's start and goes before its end, never beyond its size" {
        val wobble = Wobble(vibrato = 0.3, vibratoRate = 5.0)
        val size = FretWiggle.size(wobble)

        FretWiggle.at(wobble = wobble, since = 0.0, left = 1.0) shouldBe 0.0
        FretWiggle.at(wobble = wobble, since = 0.5, left = 0.0) shouldBe 0.0
        // at a crest of the rock (sin of -PI/2, of 5.5 PI at 5 Hz): before the note, and after it, still none
        FretWiggle.at(wobble = wobble, since = -0.05, left = 1.0) shouldBe 0.0
        FretWiggle.at(wobble = wobble, since = 0.55, left = -0.2) shouldBe 0.0
        FretWiggle.at(wobble = wobble, since = 0.55, left = -0.05) shouldBe 0.0
        // the same crest while the note is held: the furthest the other way
        FretWiggle.at(wobble = wobble, since = 0.55, left = 1.0) shouldBe (-size plusOrMinus 1e-12)
        // a rock and a quarter in at 5 Hz: the furthest, fully swelled
        FretWiggle.at(wobble = wobble, since = 0.25, left = 1.0) shouldBe (size plusOrMinus 1e-12)
        // just after the start, and just before the end: hardly at all
        abs(FretWiggle.at(wobble = wobble, since = 0.01, left = 1.0)) shouldBeLessThan size * 0.05
        abs(FretWiggle.at(wobble = wobble, since = 0.25, left = 0.005)) shouldBeLessThan size * 0.05

        var t = 0.0

        while (t < 1.0) {
            withClue(t) { abs(FretWiggle.at(wobble = wobble, since = t, left = 1.0 - t)) shouldBeLessThanOrEqual size + 1e-12 }
            t += 0.007
        }
    }

    "numbers of no number rock nothing, or rock at the usual rate" {
        FretWiggle.size(Wobble(vibrato = Double.NaN)) shouldBe 0.0
        FretWiggle.size(Wobble(vibrato = Double.NaN, tremolo = 0.5)) shouldBe 0.0
        FretWiggle.rate(Wobble(vibrato = 0.1, vibratoRate = Double.NaN)) shouldBe FretWiggle.USUAL
        FretWiggle.at(wobble = Wobble(vibrato = 0.3), since = Double.NaN, left = 1.0) shouldBe 0.0
        FretWiggle.at(wobble = Wobble(vibrato = 0.3), since = 0.3, left = Double.NaN) shouldBe 0.0
    }
})
