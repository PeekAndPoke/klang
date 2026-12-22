/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.LandGrade.Tone

class LandGradeSpec : StringSpec({

    "a tone turns a colour toward its own, all the way at a share of 1, and keeps how bright it was" {
        val warm = Triple(0.8, 0.6, 0.4)
        // (0.3 * 0.8 + 0.55 * 0.6 + 0.15 * 0.4)
        val bright = 0.63
        val blue = Tone(red = 1.0, green = 2.0, blue = 4.0, share = 1.0)
        val (r, g, b) = blue.of(warm)

        // the tone's own ratio, 1 to 2 to 4
        (g / r) shouldBe (2.0 plusOrMinus 1e-12)
        (b / r) shouldBe (4.0 plusOrMinus 1e-12)
        // as bright as the colour was: 0.3 r + 0.55 g + 0.15 b
        (0.3 * r + 0.55 * g + 0.15 * b) shouldBe (bright plusOrMinus 1e-12)
        // (the tone's own brightness is 2.0, so the red is 0.63 / 2)
        r shouldBe (0.315 plusOrMinus 1e-12)
    }

    "a share of a half goes half the way, and only the tone's ratio counts, not how bright it is written" {
        val warm = Triple(0.8, 0.6, 0.4)
        val (r, g, b) = Tone(red = 1.0, green = 2.0, blue = 4.0, share = 0.5).of(warm)

        // half way from (0.8, 0.6, 0.4) to (0.315, 0.63, 1.26)
        r shouldBe (0.5575 plusOrMinus 1e-12)
        g shouldBe (0.615 plusOrMinus 1e-12)
        b shouldBe (0.83 plusOrMinus 1e-12)
        (0.3 * r + 0.55 * g + 0.15 * b) shouldBe (0.63 plusOrMinus 1e-12)

        Tone(red = 10.0, green = 20.0, blue = 40.0, share = 0.5).of(warm).first shouldBe (0.5575 plusOrMinus 1e-12)
    }

    "no share, more than all of it, a black tone or a share of no number" {
        val warm = Triple(0.8, 0.6, 0.4)

        Tone.none.of(warm) shouldBe warm
        Tone(red = 1.0, green = 2.0, blue = 4.0, share = 0.0).of(warm) shouldBe warm
        Tone(red = 1.0, green = 2.0, blue = 4.0, share = -1.0).of(warm) shouldBe warm
        Tone(red = 1.0, green = 2.0, blue = 4.0, share = Double.NaN).of(warm) shouldBe warm
        Tone(red = 0.0, green = 0.0, blue = 0.0, share = 1.0).of(warm) shouldBe warm
        // never past the tone
        Tone(red = 1.0, green = 2.0, blue = 4.0, share = 3.0).of(warm).first shouldBe (0.315 plusOrMinus 1e-12)
        // a black sky stays black (the stage as made has no sky of its own)
        Tone(red = 1.0, green = 2.0, blue = 4.0, share = 1.0).of(Triple(0.0, 0.0, 0.0)) shouldBe Triple(0.0, 0.0, 0.0)
    }

    "the sea, the peaks, the desert and the shadow theatre have a sky of their own, bluer the higher; the others the hour's" {
        val warm = Triple(0.8, 0.6, 0.4)

        for (look in listOf(VistaLook.Sea, VistaLook.Peaks, VistaLook.Desert, VistaLook.Twin)) {
            val grade = LandGrade.of(look)
            val low = grade.low.of(warm)
            val high = grade.high.of(warm)

            // blue leads up there, and more than low over the horizon
            high.third shouldBeGreaterThan high.first
            (high.third / high.first) shouldBeGreaterThan (low.third / low.first)
            low.third shouldBeGreaterThan low.first
        }

        // the desert's dust stays the hour's own warm colour; the sea's haze is turned cold, and the
        // shadow theatre's so far that no warm hour is left in it: blue leads there too
        LandGrade.of(VistaLook.Desert).mist.of(warm) shouldBe warm
        LandGrade.of(VistaLook.Sea).mist.of(warm).first shouldBeLessThan warm.first
        LandGrade.of(VistaLook.Twin).mist.of(warm).let { it.third shouldBeGreaterThan it.first }

        for (look in VistaLook.entries - setOf(VistaLook.Sea, VistaLook.Peaks, VistaLook.Desert, VistaLook.Twin)) {
            LandGrade.of(look) shouldBe LandGrade.none
        }
    }
})
