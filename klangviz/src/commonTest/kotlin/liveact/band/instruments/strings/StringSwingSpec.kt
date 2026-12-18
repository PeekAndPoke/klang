/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlin.math.abs

private const val EPS = 1e-9

class StringSwingSpec : StringSpec({

    "the part that sounds runs from the bridge to the stop, the rest from the stop to the nut" {
        val last = StringSwing.RINGS - 1

        StringSwing.ringAt(ring = 0, bridge = -0.1, stop = 0.3, nut = 0.5) shouldBe (-0.1 plusOrMinus EPS)
        StringSwing.ringAt(ring = StringSwing.STRETCHES / 2, bridge = -0.1, stop = 0.3, nut = 0.5) shouldBe (0.1 plusOrMinus EPS)
        StringSwing.ringAt(ring = StringSwing.STRETCHES, bridge = -0.1, stop = 0.3, nut = 0.5) shouldBe (0.3 plusOrMinus EPS)
        // the stop twice: the lit part ends there and the dark one begins, with nothing between
        StringSwing.ringAt(ring = last - 1, bridge = -0.1, stop = 0.3, nut = 0.5) shouldBe (0.3 plusOrMinus EPS)
        StringSwing.ringAt(ring = last, bridge = -0.1, stop = 0.3, nut = 0.5) shouldBe (0.5 plusOrMinus EPS)
    }

    "each point of a string as built finds its cross-section, also where its place is a little off" {
        val last = StringSwing.RINGS - 1

        for (ring in 0..last) {
            val at = -0.1 + 0.6 * ring / last

            StringSwing.ringOf(at = at, bridge = -0.1, nut = 0.5) shouldBe ring
            StringSwing.ringOf(at = at - 1e-6, bridge = -0.1, nut = 0.5) shouldBe ring
            StringSwing.ringOf(at = at + 1e-6, bridge = -0.1, nut = 0.5) shouldBe ring
        }
    }

    "only the part that sounds is lit" {
        (0 until StringSwing.RINGS).map { StringSwing.sounds(it) } shouldBe
            List(StringSwing.STRETCHES + 1) { true } + listOf(false, false)
    }

    "the bow: none at the bridge, none at the stop or beyond it, the most in the middle" {
        StringSwing.bow(0) shouldBe 0.0
        StringSwing.bow(StringSwing.STRETCHES / 2) shouldBe (1.0 plusOrMinus EPS)
        StringSwing.bow(StringSwing.STRETCHES / 4) shouldBe (StringSwing.bow(StringSwing.STRETCHES - StringSwing.STRETCHES / 4) plusOrMinus EPS)

        for (ring in StringSwing.STRETCHES until StringSwing.RINGS) {
            StringSwing.bow(ring) shouldBe 0.0
        }
    }

    "a string at rest, or with no time, does not move" {
        StringSwing.swing(t = 1.234, string = 0, strings = 6, level = 0.0) shouldBe 0.0
        StringSwing.swing(t = 1.234, string = 0, strings = 6, level = Double.NaN) shouldBe 0.0
        StringSwing.swing(t = Double.NaN, string = 0, strings = 6, level = 1.0) shouldBe 0.0
    }

    "it swings to both sides, never further than its width, and less as its note fades" {
        val times = (0 until 2000).map { it / 2000.0 }
        val full = times.map { StringSwing.swing(t = it, string = 0, strings = 6, level = 1.0) }
        val half = times.map { StringSwing.swing(t = it, string = 0, strings = 6, level = 0.5) }
        val thin = times.map { StringSwing.swing(t = it, string = 5, strings = 6, level = 1.0) }

        full.max() shouldBe (0.0016 plusOrMinus 1e-5)
        full.min() shouldBe (-0.0016 plusOrMinus 1e-5)
        half.maxOf { abs(it) } shouldBe (0.0008 plusOrMinus 1e-5)
        // the highest string swings 55 % as far
        thin.maxOf { abs(it) } shouldBe (0.00088 plusOrMinus 1e-5)
    }

    "the same moment gives the same place: the swing is the show's time alone" {
        // 19 to and fro in a second on the lowest string: back where it was after one of them
        StringSwing.swing(t = 0.3 + 1.0 / 19.0, string = 0, strings = 6, level = 1.0) shouldBe
            (StringSwing.swing(t = 0.3, string = 0, strings = 6, level = 1.0) plusOrMinus 1e-9)
    }
})
