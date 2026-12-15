/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe

class MarimbaLayoutSpec : StringSpec({

    "the bars are 5.8 cm wide at most, narrower where many naturals have to fit into 1.25 m" {
        // 48 to 84: 22 naturals, 1.25 / 22 = 0.0568
        MarimbaLayout(low = 48, high = 84, s = 1.0).width shouldBe (0.056818 plusOrMinus 1e-6)
        // 60 to 72: 8 naturals, the full 5.8 cm
        MarimbaLayout(low = 60, high = 72, s = 1.0).width shouldBe 0.058
        // at twice the size, twice as wide
        MarimbaLayout(low = 60, high = 72, s = 2.0).width shouldBe 0.116
    }

    "the naturals lie side by side round the middle, low notes at x > 0, the others half a bar on from the natural below" {
        val layout = MarimbaLayout(low = 60, high = 72, s = 1.0)

        // eight naturals, 7 widths from the first to the last
        layout.span shouldBe (0.406 plusOrMinus 1e-9)
        layout.x(60) shouldBe (0.203 plusOrMinus 1e-9)
        layout.x(72) shouldBe (-0.203 plusOrMinus 1e-9)
        layout.x(62) shouldBe (0.145 plusOrMinus 1e-9)
        layout.x(61) shouldBe (0.174 plusOrMinus 1e-9)
        layout.index(66) shouldBe 3.5
    }

    "a note beyond the bars lies on the same note as many octaves nearer as it takes" {
        val layout = MarimbaLayout(low = 60, high = 72, s = 1.0)

        layout.fold(36) shouldBe 60
        layout.fold(85) shouldBe 61
        layout.fold(97) shouldBe 61
        layout.fold(66) shouldBe 66
    }

    "the naturals are the white keys, below middle c too" {
        listOf(0, 2, 4, 5, 7, 9, 11, 60, -1, -12).map { MarimbaLayout.isNatural(it) } shouldBe
            listOf(true, true, true, true, true, true, true, true, true, true)
        listOf(1, 3, 6, 8, 10, 61, -2).map { MarimbaLayout.isNatural(it) } shouldBe
            listOf(false, false, false, false, false, false, false)
    }
})
