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
        LookVariants.of(Switches.parse("?look=new")).vista shouldBe VistaLook.Tour
        LookVariants.of(Switches.parse("?look=new&vista=sea")).vista shouldBe VistaLook.Sea
        VistaLook.of(Switches.parse("?vista=tour")) shouldBe VistaLook.Tour
    }

    "the shader's numbers: the wall 0, the lands 1 to 5, each its own; the tour none (-1)" {
        VistaLook.entries.map { it.kind } shouldBe listOf(0, 1, 2, 3, 4, 5, -1)
        VistaLook.Wall.kind shouldBe 0
    }

    "the lands drawn all round are the shader's 1 to 3 and space (5); the abbey (4) is painted behind the fence only" {
        VistaLook.ALL_ROUND.map { it.kind }.sorted() shouldBe listOf(1, 2, 3, 5)
        VistaLook.entries.filter { it.kind > 0 && it !in VistaLook.ALL_ROUND } shouldBe listOf(VistaLook.Abbey)
    }

    "space is another world, not a land on this one: the tour leaves it out, and it has no surrounding of its own" {
        VistaLook.of(Switches.parse("?vista=space")) shouldBe VistaLook.Space
        (VistaLook.Space in VistaLook.LANDS) shouldBe false
        VistaLook.Space.around shouldBe null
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

    "the fog stands thick before the shadows are seen, none where they are not" {
        Vista.veilFor(0.0) shouldBe 0.0
        Vista.veilFor(Double.NaN) shouldBe 0.0
        Vista.veilFor(1.0 / 6) shouldBe (0.5 plusOrMinus 1e-9)
        Vista.veilFor(1.0 / 3) shouldBe 1.0
        Vista.veilFor(1.0) shouldBe 1.0
    }

    "the fog comes in quickly and thins slowly, never past where it goes" {
        Vista.veil(from = 0.0, toward = 1.0, dt = 0.5) shouldBe (0.25 plusOrMinus 1e-9)
        Vista.veil(from = 1.0, toward = 0.0, dt = 2.0) shouldBe (0.75 plusOrMinus 1e-9)
        Vista.veil(from = 0.9, toward = 1.0, dt = 2.0) shouldBe 1.0
        Vista.veil(from = 0.1, toward = 0.0, dt = 8.0) shouldBe 0.0
        Vista.veil(from = 0.2, toward = 0.6, dt = 2.0) shouldBe 0.6
    }

    "the fog starts where it wants to be, then follows the shadows" {
        val veil = VistaVeil()

        veil.follow(shown = 1.0, dt = 0.016) shouldBe 1.0
        veil.follow(shown = 0.0, dt = 1.0) shouldBe (0.875 plusOrMinus 1e-9)

        val thin = VistaVeil()

        thin.follow(shown = 0.0, dt = 0.016) shouldBe 0.0
        thin.follow(shown = 1.0, dt = 0.5) shouldBe (0.25 plusOrMinus 1e-9)
    }

    "the tour shows each land in turn, the next only where the fog hid a land that was seen" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0) shouldBe 1.0
        tour.shown shouldBe VistaLook.Sea
        // thick, but not all the way: the land stays
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.95)
        tour.shown shouldBe VistaLook.Sea
        // all the way: the next
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
        tour.shown shouldBe VistaLook.Peaks
        // the fog stays, or thins only part of the way: no further
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.5)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
        tour.shown shouldBe VistaLook.Peaks
        // seen through thin fog, then hidden: the next, and after the last the first again
        for (next in listOf(VistaLook.Forest, VistaLook.Abbey, VistaLook.Sea)) {
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1)
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
            tour.shown shouldBe next
        }
    }

    "the tour does not move on before its first land was seen, and a chosen land never moves" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
        tour.shown shouldBe VistaLook.Sea

        val pinned = VistaOpening()

        pinned.follow(chosen = VistaLook.Forest, dt = 0.016, veil = 0.0)
        pinned.follow(chosen = VistaLook.Forest, dt = 0.016, veil = 1.0)
        pinned.shown shouldBe VistaLook.Forest
    }

    "each land has the surrounding that belongs to it; the wall and the tour none" {
        VistaLook.Forest.around shouldBe Surrounding.Forest
        VistaLook.Abbey.around shouldBe Surrounding.Ruins
        VistaLook.Sea.around shouldBe Surrounding.Stones
        VistaLook.Peaks.around shouldBe Surrounding.Stones
        VistaLook.Wall.around shouldBe null
        VistaLook.Tour.around shouldBe null
    }

    "the surrounding never changes in one frame: the one standing fades out, then the next fades in" {
        val swap = AroundSwap()

        swap.follow(wanted = Surrounding.Forest, dt = 0.016)
        swap.shown shouldBe Surrounding.Forest
        swap.share shouldBe 1.0

        swap.follow(wanted = Surrounding.Ruins, dt = 1.0)
        swap.shown shouldBe Surrounding.Forest
        swap.share shouldBe (0.5 plusOrMinus 1e-9)

        swap.follow(wanted = Surrounding.Ruins, dt = 1.0)
        swap.shown shouldBe Surrounding.Ruins
        swap.share shouldBe (0.0 plusOrMinus 1e-9)

        swap.follow(wanted = Surrounding.Ruins, dt = 1.0)
        swap.shown shouldBe Surrounding.Ruins
        swap.share shouldBe (0.5 plusOrMinus 1e-9)

        swap.follow(wanted = Surrounding.Ruins, dt = 5.0)
        swap.share shouldBe 1.0
    }

    "held, the surrounding is there at once and in full" {
        val swap = AroundSwap()

        swap.follow(wanted = Surrounding.Forest, dt = 0.016)
        swap.follow(wanted = Surrounding.Ruins, dt = 1.0)
        swap.hold(Surrounding.Stones)
        swap.shown shouldBe Surrounding.Stones
        swap.share shouldBe 1.0
    }
})
