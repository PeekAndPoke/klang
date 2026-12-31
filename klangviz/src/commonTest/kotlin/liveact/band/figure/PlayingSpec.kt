/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Timed
import kotlin.math.abs

private class At(override val t: Double) : Timed

private const val BEAT = 0.4

/** Notes [each] beats apart, from the beat [from] on and before the beat [until]. */
private fun row(each: Double, from: Double, until: Double): List<At> =
    generateSequence(from) { it + each }.takeWhile { it < until - 1e-9 }.map { At(it * BEAT) }.toList()

private fun playing(vararg rows: List<At>): Playing = Playing(plays = rows.toList().flatten(), beat = BEAT, from = 0.0)

class PlayingSpec : StringSpec({

    "the more notes, the livelier: a pause is 0, a fast run 1, and nothing steps at a note" {
        val slow = playing(row(each = 1.0, from = 0.0, until = 60.0))
        val quick = playing(row(each = 0.25, from = 0.0, until = 60.0))

        slow.lively(12.0) shouldBeGreaterThan 0.1
        quick.lively(12.0) shouldBeGreaterThan slow.lively(12.0) + 0.4
        playing(row(each = 0.125, from = 0.0, until = 60.0)).lively(12.0) shouldBe 1.0
        playing().lively(12.0) shouldBe 0.0
        slow.lively(100.0) shouldBe 0.0
        slow.lively(Double.NaN) shouldBe 0.0

        for (i in 0 until 3000) {
            abs(slow.lively((i + 1) / 100.0) - slow.lively(i / 100.0)) shouldBeLessThan 0.02
        }
    }

    "a strum counts once, however many strings it sounds" {
        val single = row(each = 0.5, from = 0.0, until = 40.0)
        val doubled = single.flatMap { listOf(it, At(it.t + 0.01)) }

        playing(doubled).lively(8.0) shouldBe (playing(single).lively(8.0) plusOrMinus 1e-12)
    }

    "a passage begins where the notes double, and where they come back after a pause; not where they thin out" {
        val part = playing(
            row(each = 0.5, from = 16.0, until = 32.0),
            row(each = 0.25, from = 32.0, until = 48.0),
            row(each = 0.5, from = 48.0, until = 64.0),
        )

        part.starts shouldHaveSize 2
        part.starts[0].t shouldBe (16.0 * BEAT plusOrMinus 1e-9)
        part.starts[1].t shouldBe (32.0 * BEAT plusOrMinus 1e-9)
        // (out of nothing is the larger one)
        part.starts[0].size shouldBeGreaterThan part.starts[1].size
    }

    "an even part has no passage but its first" {
        playing(row(each = 0.5, from = 0.0, until = 64.0)).starts shouldHaveSize 1
        playing().starts.shouldBeEmpty()
    }

    "a faster run begins on the beat, not a note early" {
        val part = playing(row(each = 0.25, from = 0.0, until = 32.0), row(each = 1.0 / 6, from = 32.0, until = 36.0))

        part.starts.last().t shouldBe (32.0 * BEAT plusOrMinus 1e-9)
    }

    "the body comes up before a passage, is down on its first note, comes out of it over three beats, and never jumps" {
        val part = playing(row(each = 0.25, from = 32.0, until = 64.0))
        val start = 32.0 * BEAT

        part.accent(start - 0.6 * BEAT) shouldBeLessThan -0.3
        part.accent(start) shouldBe (1.0 plusOrMinus 1e-9)
        part.accent(start + 1.5 * BEAT) shouldBe (0.5 plusOrMinus 1e-9)
        part.accent(start - 2 * BEAT) shouldBe 0.0
        part.accent(start + 3.1 * BEAT) shouldBe 0.0
        part.accent(Double.NaN) shouldBe 0.0

        for (i in 0 until 4000) {
            abs(part.accent((i + 1) / 200.0) - part.accent(i / 200.0)) shouldBeLessThan 0.06
        }
    }

    "the nods stay deeper through the passage's first bar, wear off slowly and are as ever four bars in" {
        val part = playing(row(each = 0.25, from = 32.0, until = 80.0))

        part.fresh(30.0 * BEAT) shouldBe 0.0
        part.fresh(33.0 * BEAT) shouldBe (1.0 plusOrMinus 1e-9)
        part.fresh(36.0 * BEAT) shouldBe (1.0 plusOrMinus 1e-9)
        part.fresh(42.0 * BEAT) shouldBe (0.5 plusOrMinus 1e-9)
        part.fresh(48.5 * BEAT) shouldBe 0.0
    }

    "a part known only from a while ago on moves the body as the whole one does" {
        val whole = row(each = 0.5, from = 0.0, until = 32.0) + row(each = 0.25, from = 32.0, until = 96.0)
        val known = whole.filter { it.t > 14.0 * BEAT && it.t < 60.0 * BEAT }

        for (i in 0..80) {
            val t = (28.0 + i / 10.0) * BEAT

            playing(known).accent(t) shouldBe (playing(whole).accent(t) plusOrMinus 1e-12)
            playing(known).lively(t) shouldBe (playing(whole).lively(t) plusOrMinus 1e-12)
        }
    }

    "of equals the first begins the passage, also where the notes lie a hair off the beat, as a recording has them" {
        // the note on beat 32 and the one on 33 have one note in the bar before them and four in the bar after
        val hairs = mapOf(28.5 to 0.0020, 32.0 to 0.0022, 33.0 to 0.0018, 34.0 to 0.0021, 35.0 to 0.0019, 36.5 to 0.0020)
        val part = playing(hairs.map { (beat, hair) -> At((beat + hair) * BEAT) })

        part.starts.last().t shouldBe (32.0022 * BEAT plusOrMinus 1e-9)
    }

    "at a change of song the body goes over from the old part to the new within a moment, without a step" {
        val now = PlayingNow()
        val at = 40.0 * BEAT

        now.lively(1.0) shouldBe 0.0
        now.plan(playing(row(each = 0.125, from = 0.0, until = 200.0)))
        now.lively(at) shouldBe 1.0

        now.changes(at = at)
        now.plan(playing(row(each = 0.5, from = 100.0, until = 200.0)))
        now.lively(at) shouldBe 1.0
        // (planned anew as the song grows, it still goes over)
        now.plan(playing(row(each = 0.5, from = 100.0, until = 220.0)))
        now.lively(at + PlayingNow.EASE / 2) shouldBe (0.5 plusOrMinus 1e-9)
        now.lively(at + PlayingNow.EASE) shouldBe 0.0

        for (i in 0 until 400) {
            abs(now.lively(at + (i + 1) / 100.0) - now.lively(at + i / 100.0)) shouldBeLessThan 0.02
        }
    }

    "at a change of song a movement goes over from where it was in the last frame" {
        val now = PlayingNow()
        val nod = now.Carried()

        nod.at(t = 9.9, value = 0.3) shouldBe 0.3
        now.plan(playing())
        nod.at(t = 10.0, value = 0.8) shouldBe 0.8

        now.changes(at = 10.0)
        nod.at(t = 10.0, value = 0.0) shouldBe 0.8
        nod.at(t = 10.0 + PlayingNow.EASE / 2, value = 0.2) shouldBe (0.5 plusOrMinus 1e-9)
        nod.at(t = 10.0 + PlayingNow.EASE, value = 0.2) shouldBe 0.2
        nod.at(t = 20.0, value = 0.6) shouldBe 0.6
    }
})
