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
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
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

    "a land's sky is cool above and warm along the horizon; the wall and space have none of their own" {
        // the hour's own sky, a warm grey, by day
        val day = SkyColors(
            horizon = Triple(0.38, 0.255, 0.165), zenith = Triple(0.04, 0.058, 0.105), stars = 0.0, toward = -1.0, made = 0.0,
        )

        val warm = listOf(VistaLook.Ocean, VistaLook.Peaks, VistaLook.Woods, VistaLook.Ruins, VistaLook.Desert, VistaLook.Garden)

        for (look in warm) {
            val sky = LandGrade.of(look).of(day)

            // blue leads up there, red in the light along the horizon
            sky.high.third shouldBeGreaterThan sky.high.first
            sky.glow.first shouldBeGreaterThan 2 * sky.glow.third
            // and the light is the brightest of the land
            sky.glow.first shouldBeGreaterThan sky.low.first
            sky.glow.first shouldBeGreaterThan sky.mist.first
        }

        // the shadow theatre: blue leads in its mist too, and in the light along its horizon, a moon's
        val twin = LandGrade.of(VistaLook.ShadowTheatre).of(day)

        twin.mist.third shouldBeGreaterThan twin.mist.first
        twin.glow.third shouldBeGreaterThan 2 * twin.glow.first

        for (look in listOf(VistaLook.Wall, VistaLook.Spaceship, VistaLook.Tour)) {
            LandGrade.of(look) shouldBe LandGrade.none
            LandGrade.of(look).of(day).low shouldBe day.horizon
        }
    }

    "the moon takes the glow's warmth" {
        val hour = SkyColors(
            horizon = Triple(0.2, 0.2, 0.2), zenith = Triple(0.05, 0.05, 0.05), stars = 0.0, toward = -1.0, made = 0.0,
        )
        val sun = LandGrade.of(VistaLook.Peaks).of(hour).glow
        val moon = LandGrade.of(VistaLook.Peaks).of(hour.copy(toward = 0.7)).glow

        (moon.first / moon.third) shouldBeLessThan 0.5 * (sun.first / sun.third)
        moon.first shouldBeLessThan sun.first
    }

    "a bright hour is held back more than a dark one, so the land stays darker than the stage" {
        val calm = LandGrade(calm = 2.0)
        val grey = SkyColors(
            horizon = Triple(0.5, 0.5, 0.5), zenith = Triple(0.1, 0.1, 0.1), stars = 0.0, toward = 0.0, made = 0.0,
        )

        // the mist 0.55 bright (Vista.GAIN 1.1): everything over 1 + 2 * 0.55
        calm.of(grey).low.first shouldBe (0.5 / 2.1 plusOrMinus 1e-12)
        calm.of(grey).high.first shouldBe (0.1 / 2.1 plusOrMinus 1e-12)
        // the mist 0.011 bright
        calm.of(grey.copy(horizon = Triple(0.01, 0.01, 0.01))).low.first shouldBe (0.01 / 1.022 plusOrMinus 1e-12)
    }

    "the stage as made has no sky: a land with a dusk lights its own, by as much as the hour is the made one" {
        val made = SkyColors(horizon = Triple(0.0, 0.0, 0.0), zenith = Triple(0.0, 0.0, 0.0), stars = 1.0, toward = 0.0, made = 1.0)
        val full = LandGrade(dusk = 1.0).of(made)
        val half = LandGrade(dusk = 1.0).of(made.copy(made = 0.5))

        full.low.first shouldBeGreaterThan full.high.first
        full.high.first shouldBeGreaterThan 0.0
        half.low.first shouldBe (full.low.first / 2 plusOrMinus 1e-12)
        LandGrade().of(made).low shouldBe Triple(0.0, 0.0, 0.0)
    }
})
