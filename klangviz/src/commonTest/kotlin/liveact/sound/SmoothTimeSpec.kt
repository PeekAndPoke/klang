/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.floor

/** The music's time as it is reported at the true time [t]: in steps of [step] seconds. */
private fun stepped(t: Double, step: Double = 0.021): Double = floor(t / step) * step

class SmoothTimeSpec : StringSpec({

    "between two reports it runs on: at 120 pictures a second every picture has a moment of its own" {
        val time = SmoothTime()
        val given = (0 until 1200).map { frame ->
            val now = 5.0 + frame / 120.0

            time.at(reported = stepped(now - 5.0 + 30.0), now = now, stands = false)
        }
        val steps = given.zipWithNext { a, b -> b - a }.drop(240)

        // every picture goes on by nearly a picture's time (the reports themselves stand for one or two pictures,
        // then jump 21 ms)
        steps.min() shouldBeGreaterThan 0.006
        steps.max() shouldBeLessThan 0.011
    }

    "it stays with the reports: behind the true time, by less than a step, once settled" {
        val time = SmoothTime()

        for (frame in 0 until 1200) {
            val now = frame / 60.0
            val given = time.at(reported = stepped(now + 100.0), now = now, stands = false)

            if (frame >= 300) {
                (now + 100.0 - given) shouldBeGreaterThan 0.0
                (now + 100.0 - given) shouldBeLessThan 0.021
            }
        }
    }

    "the music's clock and the page's differ a little: it is steered, and stays with the reports all the same" {
        val time = SmoothTime()

        for (frame in 0 until 7200) {
            val now = frame / 60.0
            // the music runs a fifth of a percent fast: a quarter of a second in two minutes
            val music = now * 1.002
            val given = time.at(reported = stepped(music), now = now, stands = false)

            if (frame >= 300) {
                (music - given) shouldBeGreaterThan 0.0
                (music - given) shouldBeLessThan 0.025
            }
        }
    }

    "it never goes backward while the music runs" {
        val time = SmoothTime()
        var before = Double.NEGATIVE_INFINITY

        for (frame in 0 until 600) {
            // pictures of uneven length, some of them long
            val now = frame / 60.0 + (if (frame % 7 == 0) 0.004 else 0.0) + (if (frame > 300) 0.05 else 0.0)
            val given = time.at(reported = stepped(now), now = now, stands = false)

            (given >= before) shouldBe true
            before = given
        }

        // pictures a millisecond apart while the reports are well behind: steered back, it waits and does not turn
        for (frame in 0 until 50) {
            val given = time.at(reported = before - 0.2, now = 10.04 + frame / 1000.0, stands = false)

            (given >= before) shouldBe true
            before = given
        }
    }

    "a report that holds while the music is said to run (the sound starts up, seeks, stalls): it waits a little ahead" {
        for (rate in listOf(60.0, 120.0)) {
            val time = SmoothTime()
            var before = Double.NEGATIVE_INFINITY

            for (frame in 0 until (rate * 1.5).toInt()) {
                val now = 3.0 + frame / rate
                // the report holds at 0 for a second, then the music is heard
                val given = time.at(reported = stepped(maxOf(0.0, now - 4.0)), now = now, stands = false)

                (given >= before) shouldBe true
                given shouldBeLessThan maxOf(0.0, now - 4.0) + 0.0501
                before = given
            }
        }
    }

    "begun anew, it takes the next report as it is" {
        val time = SmoothTime()

        time.at(reported = 0.1, now = 1.0, stands = false) shouldBe 0.1
        time.anew()
        time.at(reported = 0.0, now = 1.016, stands = false) shouldBe 0.0
    }

    "a skip or a jump of the music is taken at once, forward and back" {
        val time = SmoothTime()

        time.at(reported = 10.0, now = 1.0, stands = false) shouldBe 10.0
        time.at(reported = 20.0, now = 1.016, stands = false) shouldBe 20.0
        time.at(reported = 3.0, now = 1.032, stands = false) shouldBe 3.0
    }

    "music that stands gives its report, and so does the first picture after a long while" {
        val time = SmoothTime()

        time.at(reported = 10.0, now = 1.0, stands = false) shouldBe 10.0
        time.at(reported = 10.0, now = 1.016, stands = true) shouldBe 10.0
        time.at(reported = 10.0, now = 9.0, stands = true) shouldBe 10.0
        // it stood for a long while and runs again: from the report, not from the page's clock
        time.at(reported = 10.1, now = 60.0, stands = false) shouldBe 10.1
    }

    "a report of no number is given back, and the next one begins anew" {
        val time = SmoothTime()

        time.at(reported = 10.0, now = 1.0, stands = false) shouldBe 10.0
        time.at(reported = Double.NaN, now = 1.016, stands = false).isNaN() shouldBe true
        time.at(reported = 10.03, now = 1.032, stands = false) shouldBe 10.03
        time.at(reported = 10.03, now = 1.048, stands = false) shouldBe (10.046 plusOrMinus 0.001)
    }
})
