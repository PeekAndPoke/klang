/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe

class StringHandsHelpersSpec : StringSpec({

    "a wrist where the player put it: the hand is on the instrument as far as the player wants it" {
        heldShare(wanted = 1.0, miss = 0.0, s = 1.0) shouldBe 1.0
        heldShare(wanted = 0.4, miss = HELD_NEAR * 0.9, s = 1.0) shouldBe (0.4 plusOrMinus 1e-12)
        heldShare(wanted = 1.0, miss = HELD_NEAR, s = 1.0) shouldBe (1.0 plusOrMinus 1e-12)
    }

    "the farther the wrist is from where the player put it, the less the hand is on the instrument; none from HELD_GONE on" {
        val a = heldShare(wanted = 1.0, miss = 0.02, s = 1.0)
        val b = heldShare(wanted = 1.0, miss = 0.04, s = 1.0)
        val c = heldShare(wanted = 1.0, miss = 0.07, s = 1.0)

        a shouldBeLessThan 1.0
        b shouldBeLessThan a
        c shouldBeLessThan b
        c shouldBeGreaterThan 0.0
        heldShare(wanted = 1.0, miss = HELD_GONE, s = 1.0) shouldBe (0.0 plusOrMinus 1e-12)
        heldShare(wanted = 1.0, miss = 1.0, s = 1.0) shouldBe 0.0
    }

    "half way between the near and the gone, the hand is half on the instrument (eased)" {
        heldShare(wanted = 1.0, miss = (HELD_NEAR + HELD_GONE) / 2, s = 1.0) shouldBe (0.5 plusOrMinus 1e-12)
        heldShare(wanted = 0.5, miss = (HELD_NEAR + HELD_GONE) / 2, s = 1.0) shouldBe (0.25 plusOrMinus 1e-12)
        // eased: a quarter of the way the hand has let go of less than a quarter (smoothstep: 0.15625)
        heldShare(wanted = 1.0, miss = HELD_NEAR + (HELD_GONE - HELD_NEAR) / 4, s = 1.0) shouldBe (0.84375 plusOrMinus 1e-12)
    }

    "the miss is taken in the figure's measure: a figure twice the size lets go twice as far" {
        heldShare(wanted = 1.0, miss = 0.04, s = 2.0) shouldBe (heldShare(wanted = 1.0, miss = 0.02, s = 1.0) plusOrMinus 1e-12)
    }

    "a wanted share is held at 1; none wanted is none" {
        heldShare(wanted = 3.0, miss = 0.0, s = 1.0) shouldBe 1.0
        heldShare(wanted = 0.0, miss = 0.0, s = 1.0) shouldBe 0.0
        heldShare(wanted = -1.0, miss = 0.0, s = 1.0) shouldBe 0.0
    }

    "a share or a miss of no number is none (NaN-guard)" {
        heldShare(wanted = Double.NaN, miss = 0.0, s = 1.0) shouldBe 0.0
        heldShare(wanted = 1.0, miss = Double.NaN, s = 1.0) shouldBe 0.0
        heldShare(wanted = 1.0, miss = 0.0, s = 0.0) shouldBe 0.0
    }

    "a hand eases toward how far it is wanted, at most all the way in HAND_EASE seconds" {
        easedShare(before = 0.0, want = 1.0, since = HAND_EASE / 4) shouldBe (0.25 plusOrMinus 1e-12)
        easedShare(before = 1.0, want = 0.0, since = HAND_EASE / 2) shouldBe (0.5 plusOrMinus 1e-12)
        // a step smaller than the most is taken whole
        easedShare(before = 0.5, want = 0.55, since = HAND_EASE / 2) shouldBe (0.55 plusOrMinus 1e-12)
    }

    "no time passed changes nothing: the show's clock gives two frames the same time" {
        easedShare(before = 0.3, want = 1.0, since = 0.0) shouldBe 0.3
    }

    "a first frame, a step back, a long gap or a time of no number puts the hand where it is wanted at once" {
        easedShare(before = null, want = 0.7, since = 0.01) shouldBe 0.7
        easedShare(before = 0.0, want = 0.7, since = -0.01) shouldBe 0.7
        easedShare(before = 0.0, want = 1.0, since = HAND_EASE) shouldBe 1.0
        easedShare(before = 0.3, want = 0.7, since = Double.NaN) shouldBe 0.7
    }
})
