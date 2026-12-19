/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe

private const val EPS = 1e-6

class NoteLightSpec : StringSpec({

    "full at the pluck, and falling at once: a hit shows (the maintainer, 2026-11-27)" {
        NoteLight.level(age = 0.0, held = 1.0) shouldBe 1.0
        // a third of a second to 1/e for a note held a second: 0.35 + 0.65 * e^-0.15
        NoteLight.level(age = 0.05, held = 1.0) shouldBe (0.909460 plusOrMinus EPS)
        (NoteLight.level(age = 0.05, held = 1.0) < 1.0) shouldBe true
    }

    "near the glow where the note ends: the fall is nearly done, three falls to 1/e" {
        NoteLight.level(age = 1.0, held = 1.0) shouldBe (0.382362 plusOrMinus EPS)
        NoteLight.level(age = 2.0, held = 2.0) shouldBe (0.382362 plusOrMinus EPS)
    }

    "a short note, held a tenth of a second, is a flash" {
        NoteLight.level(age = 0.0, held = 0.1) shouldBe 1.0
        NoteLight.level(age = 0.05, held = 0.1) shouldBe (0.495035 plusOrMinus EPS)
        NoteLight.level(age = 0.1, held = 0.1) shouldBe (0.382362 plusOrMinus EPS)
        // and out quickly after, as the hand damps it
        NoteLight.level(age = 0.16, held = 0.1) shouldBe (0.140663 plusOrMinus EPS)
    }

    "a very short note falls no quicker than a light can show" {
        // held 30 ms: a third of that would be 10 ms, the quickest is 20 ms
        NoteLight.level(age = 0.02, held = 0.03) shouldBe (0.589122 plusOrMinus EPS)
    }

    "a long note's fall is no slower than a second and a half to 1/e: its hit still shows falling" {
        // held 8 s: a third would be 2.67 s
        NoteLight.level(age = 1.5, held = 8.0) shouldBe (0.589122 plusOrMinus EPS)
        NoteLight.level(age = 8.0, held = 8.0) shouldBe (0.353138 plusOrMinus EPS)
    }

    "from the note's end, out from where it stood as the hand damps it" {
        NoteLight.level(age = 1.06, held = 1.0) shouldBe (0.140663 plusOrMinus EPS)
        NoteLight.level(age = 1.12, held = 1.0) shouldBe (0.051747 plusOrMinus EPS)
    }

    "no time, a time before the pluck, or a held time of no number" {
        NoteLight.level(age = Double.NaN, held = 1.0) shouldBe 0.0
        NoteLight.level(age = -0.1, held = 1.0) shouldBe 0.0

        withClue("a held time of no number, or below 0, is none: full at the pluck, damped from there") {
            NoteLight.level(age = 0.3, held = Double.NaN) shouldBe (0.006738 plusOrMinus EPS)
            NoteLight.level(age = 0.3, held = -1.0) shouldBe (0.006738 plusOrMinus EPS)
            NoteLight.level(age = 0.3, held = Double.POSITIVE_INFINITY) shouldBe (0.006738 plusOrMinus EPS)
        }
    }

    "how long a note is lit: while it is held and five falls of the damping; never under the four seconds of old" {
        NoteLight.lasts(held = 5.4) shouldBe (5.7 plusOrMinus EPS)
        NoteLight.lasts(held = 0.3) shouldBe 4.0
        NoteLight.lasts(held = Double.NaN) shouldBe 4.0
        NoteLight.lasts(held = -9.0) shouldBe 4.0
        // where a light is no longer looked at, it is out
        (NoteLight.level(age = NoteLight.lasts(held = 5.4), held = 5.4) < 0.01) shouldBe true
        // and so is a swing that rings on longer, looked at as much longer
        NoteLight.lasts(held = 5.4, damp = 0.35) shouldBe (7.15 plusOrMinus EPS)
        (NoteLight.level(age = NoteLight.lasts(held = 5.4, damp = 0.35), held = 5.4, damp = 0.35) < 0.01) shouldBe true
    }

    "a long note held alone glows to its end, and the look back still reaches it from later notes" {
        // looked at for 5.7 s (held 5.4 s with no pluck after it), then notes looked at for 0.6 s each: the reach takes
        // any lengths
        val starts = doubleArrayOf(0.0, 1.0, 1.25, 1.5)
        val lasts = doubleArrayOf(NoteLight.lasts(held = 5.4), 0.6, 0.6, 0.6)
        val reach = NoteLight.reach(starts = starts, lasts = lasts)

        // the last note's own light is long out at 5 s, but the reach up to it still holds the long note
        reach[3] shouldBe (5.7 plusOrMinus EPS)
        (NoteLight.level(age = 5.0, held = 5.4) > 0.35) shouldBe true
        // where nothing long came before: the reach is the latest note's own
        NoteLight.reach(starts = doubleArrayOf(0.0, 1.0), lasts = doubleArrayOf(0.5, 0.5)).toList() shouldBe listOf(0.5, 1.5)
    }

    "with a longer fall after the note's end it rings on: the same while held, more after" {
        // while the note is held the fall after its end plays no part
        NoteLight.level(age = 0.1, held = 0.25, damp = 0.35) shouldBe (0.545776 plusOrMinus EPS)
        NoteLight.level(age = 0.1, held = 0.25) shouldBe (0.545776 plusOrMinus EPS)

        // 0.2 s after the end of a short note: the light is gone, a swing of 0.35 s to 1/e is still over half there
        NoteLight.level(age = 0.25, held = 0.25) shouldBe (0.382362 plusOrMinus EPS)
        NoteLight.level(age = 0.45, held = 0.25) shouldBeLessThan 0.02
        NoteLight.level(age = 0.45, held = 0.25, damp = 0.35) shouldBe (0.215927 plusOrMinus EPS)
    }
})
