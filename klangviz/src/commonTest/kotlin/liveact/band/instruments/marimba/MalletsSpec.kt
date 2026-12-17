/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Timed

class MalletsSpec : StringSpec({

    "none and one" {
        malletShare(places = emptyList(), reach = 0.3) shouldBe MalletShare(low = emptyList(), high = emptyList())
        malletShare(places = listOf(0.4), reach = 0.3) shouldBe MalletShare(low = listOf(0), high = emptyList())
    }

    "two notes: one for each hand, the lower for the hand on the low notes, in whatever order they come" {
        malletShare(places = listOf(0.1, 0.3), reach = 0.3) shouldBe MalletShare(low = listOf(0), high = listOf(1))
        malletShare(places = listOf(0.3, 0.1), reach = 0.3) shouldBe MalletShare(low = listOf(1), high = listOf(0))
    }

    "three: the two that lie nearer together go to one hand" {
        malletShare(places = listOf(0.0, 0.1, 0.5), reach = 0.3) shouldBe MalletShare(low = listOf(0, 1), high = listOf(2))
        malletShare(places = listOf(0.0, 0.4, 0.5), reach = 0.3) shouldBe MalletShare(low = listOf(0), high = listOf(1, 2))
        malletShare(places = listOf(0.5, 0.0, 0.4), reach = 0.3) shouldBe MalletShare(low = listOf(1), high = listOf(2, 0))
    }

    "four: two each; of more, the two lowest and the two highest" {
        malletShare(places = listOf(0.0, 0.1, 0.5, 0.6), reach = 0.3) shouldBe MalletShare(low = listOf(0, 1), high = listOf(2, 3))
        malletShare(places = listOf(0.0, 0.1, 0.3, 0.5, 0.6), reach = 0.3) shouldBe MalletShare(low = listOf(0, 1), high = listOf(3, 4))
    }

    "two notes wider apart than a hand's mallets open: the hand plays the outer one alone" {
        malletShare(places = listOf(0.0, 0.5, 0.6, 1.2), reach = 0.3) shouldBe MalletShare(low = listOf(0), high = listOf(3))
        malletShare(places = listOf(0.0, 0.4, 1.0), reach = 0.3) shouldBe MalletShare(low = listOf(0), high = listOf(2))
        malletShare(places = listOf(0.0, 0.6, 1.0), reach = 0.3) shouldBe MalletShare(low = listOf(0), high = listOf(2))
        // just within it: both
        malletShare(places = listOf(0.0, 0.3, 1.0), reach = 0.3) shouldBe MalletShare(low = listOf(0, 1), high = listOf(2))
    }

    "an inner mallet is free to give way only away from its own blows, and smoothly between" {
        // (it plays: struck just now, or strikes in a moment)
        innerFree(since = 0.05, until = 9.0, struck = true, strikes = false) shouldBe 0.0
        innerFree(since = 9.0, until = 0.05, struck = false, strikes = true) shouldBe 0.0
        // (long after and long before: free; and so with no blow that counts)
        innerFree(since = 2.0, until = 2.0, struck = true, strikes = true) shouldBe 1.0
        innerFree(since = 0.05, until = 0.05, struck = false, strikes = false) shouldBe 1.0
        // (half way through the 0.25 s after the 0.12 s it holds: half free)
        innerFree(since = 0.245, until = 9.0, struck = true, strikes = false) shouldBe (0.5 plusOrMinus 1e-9)
    }

    "a blow of the outer mallet between two of the inner one does not let the inner one go free" {
        class Blow(override val t: Double, val inner: Boolean) : Timed

        val blows = listOf(Blow(t = 0.0, inner = true), Blow(t = 0.1, inner = false), Blow(t = 0.3, inner = true))

        // just before the outer blow and just after it: held all the while by the inner blows on either side
        innerFreeAt(blows = blows, t = 0.099) { it.inner } shouldBe 0.0
        innerFreeAt(blows = blows, t = 0.101) { it.inner } shouldBe 0.0
        // the whole hand counts every blow; and far from all of them it is free, as is a hand with none
        innerFreeAt(blows = blows, t = 0.2) { true } shouldBe 0.0
        innerFreeAt(blows = blows, t = 2.0) { it.inner } shouldBe 1.0
        innerFreeAt(blows = emptyList<Blow>(), t = 0.0) { true } shouldBe 1.0
        // an outer blow next, the inner one only after it: the inner mallet is on its way to being free, not held
        (innerFreeAt(blows = blows.drop(1), t = 0.05) { it.inner } > 0.4) shouldBe true
        // only outer blows: the inner mallet is free right at them
        innerFreeAt(blows = listOf(Blow(t = 0.0, inner = false)), t = 0.01) { it.inner } shouldBe 1.0
    }

    "two hands' inner mallets nearer than the gap give way by how free each is, and not where they are apart" {
        // (x grows to her left: the left hand's inner head belongs 0.03 left of the right hand's)
        malletsYield(leftInner = 0.10, rightInner = 0.05, leftFree = 1.0, rightFree = 1.0, gap = 0.03) shouldBe
            MalletsYield(left = 0.0, right = 0.0)

        // past each other by 0.04, so 0.07 are missing: all of it from the one that is free
        val oneFree = malletsYield(leftInner = 0.01, rightInner = 0.05, leftFree = 1.0, rightFree = 0.0, gap = 0.03)

        oneFree.left shouldBe (0.07 plusOrMinus 1e-9)
        oneFree.right shouldBe 0.0

        // half each where both are free; nothing where neither is
        val bothFree = malletsYield(leftInner = 0.01, rightInner = 0.05, leftFree = 1.0, rightFree = 1.0, gap = 0.03)

        bothFree.left shouldBe (0.035 plusOrMinus 1e-9)
        bothFree.right shouldBe (0.035 plusOrMinus 1e-9)
        malletsYield(leftInner = 0.01, rightInner = 0.05, leftFree = 0.0, rightFree = 0.0, gap = 0.03) shouldBe
            MalletsYield(left = 0.0, right = 0.0)

        // one only partly free gives only that part: it comes in smoothly
        malletsYield(leftInner = 0.01, rightInner = 0.05, leftFree = 0.5, rightFree = 0.0, gap = 0.03).left shouldBe
            (0.035 plusOrMinus 1e-9)
    }
})
