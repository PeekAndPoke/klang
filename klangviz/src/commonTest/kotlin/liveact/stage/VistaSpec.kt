/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Switches
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
import io.peekandpoke.klang.viz.liveact.theatre.TheatreLights
import io.peekandpoke.klang.viz.liveact.theatre.TheatreLightsFade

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

    "the shader's numbers: the wall 0, the lands 1 to 6, each its own; the tour none (-1)" {
        VistaLook.entries.map { it.kind } shouldBe listOf(0, 1, 2, 3, 4, 5, 6, -1)
        VistaLook.Wall.kind shouldBe 0
    }

    "the lands are the shader's 1 to 6, every one of them; neither the wall nor the tour is one" {
        VistaLook.LANDS.map { it.kind }.sorted() shouldBe listOf(1, 2, 3, 4, 5, 6)
        VistaLook.entries.filter { it.kind > 0 && it !in VistaLook.LANDS } shouldBe emptyList()
    }

    "space is on the tour, last, and has no surrounding of its own" {
        VistaLook.of(Switches.parse("?vista=space")) shouldBe VistaLook.Space
        VistaLook.LANDS.last() shouldBe VistaLook.Space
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
        for (next in listOf(VistaLook.Forest, VistaLook.Abbey, VistaLook.Desert, VistaLook.Space, VistaLook.Sea)) {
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

    "on the tour space gives way at the next wish for the shadows, not at the one it came with, behind the fog" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0)

        // on to space: each land seen through thin fog, then hidden (bounded, so a tour that stops fails, not hangs)
        var rounds = 0

        while (tour.shown != VistaLook.Space && rounds < 20) {
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1)
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
            rounds++
        }

        tour.shown shouldBe VistaLook.Space

        // the wish that brought the fog for the change still stands as space is seen: space stays
        repeat(3) {
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0, shadows = 1.0)
        }

        tour.shown shouldBe VistaLook.Space
        tour.changing shouldBe false

        // let go, and wished for anew: the next land waits behind the fog, which space never brings on its own
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0, shadows = 0.0)
        tour.changing shouldBe false
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0, shadows = 0.6)
        tour.changing shouldBe true
        tour.waiting shouldBe VistaLook.Sea
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.9, shadows = 0.6)
        tour.shown shouldBe VistaLook.Space
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0, shadows = 0.6)
        tour.shown shouldBe VistaLook.Sea
        tour.changing shouldBe false

        // a land with a screen moves on only by its fog, as before: a wish alone does nothing
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1, shadows = 0.0)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1, shadows = 1.0)
        tour.shown shouldBe VistaLook.Sea
        tour.changing shouldBe false
    }

    "on the tour space is seen before it gives way: a wish that lapses and comes back in the fog it came behind keeps it" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0)

        var rounds = 0

        while (tour.shown != VistaLook.Space && rounds < 20) {
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1)
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
            rounds++
        }

        tour.shown shouldBe VistaLook.Space

        // still in the fog it came behind, not seen yet: the wish lapses and comes back
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.9, shadows = 0.0)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.9, shadows = 1.0)
        tour.changing shouldBe false
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0, shadows = 1.0)
        tour.shown shouldBe VistaLook.Space
    }

    "space chosen, not toured, stays whatever the shadows wish" {
        val space = VistaOpening()

        space.follow(chosen = VistaLook.Space, dt = 0.016, veil = 0.0, shadows = 0.0)
        space.follow(chosen = VistaLook.Space, dt = 0.016, veil = 0.0, shadows = 1.0)
        space.follow(chosen = VistaLook.Space, dt = 0.016, veil = 1.0, shadows = 1.0)
        space.shown shouldBe VistaLook.Space
        space.changing shouldBe false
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

    "on the space ship crystals glow at the aisles, in blue; every other land keeps its fire (KLANG-00526)" {
        VistaLook.Space.lights shouldBe TheatreLights.BlueCrystals
        VistaLook.Space.lights.crystals shouldBe Triple(0.35, 0.65, 1.0)

        for (look in VistaLook.entries.filter { it != VistaLook.Space }) {
            withClue(look) {
                look.lights shouldBe TheatreLights.Fire
            }
        }

        TheatreLights.Fire.crystals shouldBe null
    }

    "the change between fire and crystals is eased over TURN seconds, both ways, in the crystals' own colour" {
        val fade = TheatreLightsFade()

        fade.follow(to = TheatreLights.Fire, dt = 0.0, settle = true)
        fade.share shouldBe 0.0

        fade.follow(to = TheatreLights.BlueCrystals, dt = TheatreLightsFade.TURN / 4)
        fade.share shouldBe (0.25 plusOrMinus 1e-12)
        fade.hue shouldBe TheatreLights.BlueCrystals.crystals

        fade.follow(to = TheatreLights.BlueCrystals, dt = TheatreLightsFade.TURN)
        fade.share shouldBe 1.0

        // back to fire: the crystals fade in their own colour
        fade.follow(to = TheatreLights.Fire, dt = TheatreLightsFade.TURN / 2)
        fade.share shouldBe (0.5 plusOrMinus 1e-12)
        fade.hue shouldBe TheatreLights.BlueCrystals.crystals

        // a frame of no number moves nothing; a settling frame is where it is asked to be
        fade.follow(to = TheatreLights.Fire, dt = Double.NaN)
        fade.share shouldBe (0.5 plusOrMinus 1e-12)
        fade.follow(to = TheatreLights.BlueCrystals, dt = 0.0, settle = true)
        fade.share shouldBe 1.0
    }

    "settling, the surrounding and the fire or the crystals stand where following comes to (KLANG-00542)" {
        val followed = AroundSwap()
        val settled = AroundSwap()

        followed.follow(wanted = Surrounding.Forest, dt = 0.016)
        repeat(500) { followed.follow(wanted = Surrounding.Ruins, dt = 0.02) }
        settled.follow(wanted = Surrounding.Forest, dt = 0.016)
        settled.follow(wanted = Surrounding.Stones, dt = 1.0)
        settled.follow(wanted = Surrounding.Ruins, dt = 0.0, settle = true)
        (settled.shown to settled.share) shouldBe (followed.shown to followed.share)

        listOf(TheatreLights.Fire, TheatreLights.BlueCrystals).forEach { to ->
            val burning = TheatreLightsFade()
            val turned = TheatreLightsFade()

            burning.follow(to = TheatreLights.BlueCrystals, dt = 0.0, settle = true)
            burning.follow(to = TheatreLights.Fire, dt = TheatreLightsFade.TURN / 2)
            repeat(500) { turned.follow(to = to, dt = 0.02) }
            burning.follow(to = to, dt = 0.0, settle = true)
            burning.share shouldBe turned.share
        }
    }
})
