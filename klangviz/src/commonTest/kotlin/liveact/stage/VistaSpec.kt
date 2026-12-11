/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Switches
import io.peekandpoke.klang.viz.liveact.lights.SkyColors

class VistaSpec : StringSpec({

    "the address asks for a land behind the fence; without it, or with an unknown one, the wall" {
        VistaLook.of(Switches.parse("?vista=sea")) shouldBe VistaLook.Sea
        VistaLook.of(Switches.parse("?vista=abbey")) shouldBe VistaLook.Abbey
        VistaLook.of(Switches.parse("?vista=moon")) shouldBe VistaLook.Wall
        VistaLook.of(Switches.parse("")) shouldBe VistaLook.Wall
        LookVariants.of(Switches.parse("?vista=forest")).vista shouldBe VistaLook.Forest
        LookVariants.of(Switches.parse("")).vista shouldBe VistaLook.Wall
    }

    "the shader's numbers: the wall 0, the lands 1 to 4, each its own" {
        VistaLook.entries.map { it.kind } shouldBe listOf(0, 1, 2, 3, 4)
        VistaLook.Wall.kind shouldBe 0
    }

    "the wall opens evenly in six seconds and closes as evenly, never past open or closed" {
        Vista.follow(from = 0.0, open = true, dt = 3.0) shouldBe (0.5 plusOrMinus 1e-12)
        Vista.follow(from = 0.5, open = true, dt = 6.0) shouldBe 1.0
        Vista.follow(from = 1.0, open = false, dt = 1.5) shouldBe (0.75 plusOrMinus 1e-12)
        Vista.follow(from = 0.1, open = false, dt = 6.0) shouldBe 0.0
    }

    "the mist is the sky's band made brighter; with no band, moonlit grey" {
        val dusk = SkyColors(horizon = Triple(0.2, 0.1, 0.05), zenith = Triple(0.0, 0.0, 0.0), stars = 1.0, toward = 0.0)
        val (r, g, b) = Vista.mist(dusk)

        r shouldBe (0.22 plusOrMinus 1e-12)
        g shouldBe (0.11 plusOrMinus 1e-12)
        b shouldBe (0.055 plusOrMinus 1e-12)

        val none = SkyColors(horizon = Triple(0.0, 0.0, 0.0), zenith = Triple(0.0, 0.0, 0.0), stars = 1.0, toward = 0.0)

        Vista.mist(none) shouldBe Triple(0.055, 0.072, 0.11)
    }

    "a land asked for by the address is open from the first frame; none, the wall stays closed" {
        VistaOpening().follow(chosen = VistaLook.Sea, dt = 0.016) shouldBe 1.0
        VistaOpening().follow(chosen = VistaLook.Wall, dt = 0.016) shouldBe 0.0
    }

    "chosen later, the wall opens over six seconds; turned back, it closes over the land it showed" {
        val wall = VistaOpening()

        wall.follow(chosen = VistaLook.Wall, dt = 0.016)
        wall.follow(chosen = VistaLook.Peaks, dt = 3.0) shouldBe (0.5 plusOrMinus 1e-12)
        wall.shown shouldBe VistaLook.Peaks
        wall.follow(chosen = VistaLook.Peaks, dt = 3.0) shouldBe (1.0 plusOrMinus 1e-12)
        wall.follow(chosen = VistaLook.Wall, dt = 1.5) shouldBe (0.75 plusOrMinus 1e-12)
        // closing, it still shows the peaks, not the wall's number 0
        wall.shown shouldBe VistaLook.Peaks
        wall.open shouldBe (0.75 plusOrMinus 1e-12)
    }
})
