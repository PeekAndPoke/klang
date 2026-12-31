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

/**
 * On the tour, the land shown seen through thin fog, then hidden by thick fog: the next is asked for and the wall
 * closes over the land shown (one frame of [Vista.OPENING]), then it changes and the wall opens onto it (one more).
 */
private fun VistaOpening.passOn() {
    follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1)
    follow(chosen = VistaLook.Tour, dt = Vista.OPENING, veil = 1.0)
    follow(chosen = VistaLook.Tour, dt = Vista.OPENING, veil = 1.0)
}

class VistaSpec : StringSpec({

    "the address asks for a land behind the fence; without it, or with an unknown one, the wall" {
        VistaLook.of(Switches.parse("?vista=ocean")) shouldBe VistaLook.Ocean
        VistaLook.of(Switches.parse("?vista=ruins")) shouldBe VistaLook.Ruins
        VistaLook.of(Switches.parse("?vista=moon")) shouldBe VistaLook.Wall
        VistaLook.of(Switches.parse("")) shouldBe VistaLook.Wall
        LookVariants.of(Switches.parse("?vista=woods")).vista shouldBe VistaLook.Woods
        LookVariants.of(Switches.parse("")).vista shouldBe VistaLook.Wall
        LookVariants.of(Switches.parse("?look=new")).vista shouldBe VistaLook.Tour
        LookVariants.of(Switches.parse("?look=new&vista=ocean")).vista shouldBe VistaLook.Ocean
        VistaLook.of(Switches.parse("?vista=tour")) shouldBe VistaLook.Tour
    }

    "the words of before still open their land" {
        val old = mapOf(
            "sea" to VistaLook.Ocean,
            "forest" to VistaLook.Woods,
            "abbey" to VistaLook.Ruins,
            "twin" to VistaLook.ShadowTheatre,
            "space" to VistaLook.Spaceship,
        )

        old.forEach { (word, land) -> VistaLook.of(Switches.parse("?vista=$word")) shouldBe land }
    }

    "the shader's numbers: the wall 0, the lands 1 to 8, each its own; the tour none (-1)" {
        VistaLook.entries.map { it.kind } shouldBe listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, -1)
        VistaLook.Wall.kind shouldBe 0
    }

    "the lands are the shader's 1 to 8, every one of them; neither the wall nor the tour is one" {
        VistaLook.LANDS.map { it.kind }.sorted() shouldBe listOf(1, 2, 3, 4, 5, 6, 7, 8)
        VistaLook.entries.filter { it.kind > 0 && it !in VistaLook.LANDS } shouldBe emptyList()
    }

    "space is on the tour, last, and has no surrounding of its own" {
        VistaLook.of(Switches.parse("?vista=ship")) shouldBe VistaLook.Spaceship
        VistaLook.TOUR.last() shouldBe VistaLook.Spaceship
        VistaLook.Spaceship.sheet.around shouldBe null
    }

    "the wall opens evenly in six seconds and closes as evenly, never past open or closed" {
        Vista.follow(from = 0.0, open = true, dt = 3.0) shouldBe (0.5 plusOrMinus 1e-12)
        Vista.follow(from = 0.5, open = true, dt = 6.0) shouldBe 1.0
        Vista.follow(from = 1.0, open = false, dt = 1.5) shouldBe (0.75 plusOrMinus 1e-12)
        Vista.follow(from = 0.1, open = false, dt = 6.0) shouldBe 0.0
    }

    "the mist is the sky's band made brighter; with no band, moonlit grey" {
        val dusk = SkyColors(horizon = Triple(0.2, 0.1, 0.05), zenith = Triple(0.0, 0.0, 0.0), stars = 1.0, toward = 0.0, made = 0.0)
        val (r, g, b) = Vista.mist(dusk)

        r shouldBe (0.22 plusOrMinus 1e-12)
        g shouldBe (0.11 plusOrMinus 1e-12)
        b shouldBe (0.055 plusOrMinus 1e-12)

        val none = SkyColors(horizon = Triple(0.0, 0.0, 0.0), zenith = Triple(0.0, 0.0, 0.0), stars = 1.0, toward = 0.0, made = 1.0)

        Vista.mist(none) shouldBe Triple(0.055, 0.072, 0.11)

        // half way from the one to the other, half of each: never dark between them
        val half = dusk.copy(horizon = Triple(0.1, 0.05, 0.025), made = 0.5)

        Vista.mist(half).first shouldBe (0.11 + 0.0275 plusOrMinus 1e-12)
        Vista.mist(half).third shouldBe (0.0275 + 0.055 plusOrMinus 1e-12)
    }

    "a land asked for by the address is open from the first frame; none, the wall stays closed" {
        VistaOpening().follow(chosen = VistaLook.Ocean, dt = 0.016) shouldBe 1.0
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

    "the tour shows each land in turn, the next only where the fog hid a land that was seen, through the closed wall" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0) shouldBe 1.0
        tour.shown shouldBe VistaLook.Ocean
        // thick, but not all the way: the land stays, nothing waits
        tour.follow(chosen = VistaLook.Tour, dt = 0.0, veil = 0.95) shouldBe 1.0
        tour.shown shouldBe VistaLook.Ocean
        tour.changing shouldBe false
        // all the way: the next waits, and the wall closes over the sea (6 s), which stays till it is shut
        tour.follow(chosen = VistaLook.Tour, dt = 3.0, veil = 1.0) shouldBe (0.5 plusOrMinus 1e-12)
        tour.shown shouldBe VistaLook.Ocean
        tour.waiting shouldBe VistaLook.Peaks
        tour.follow(chosen = VistaLook.Tour, dt = 3.0, veil = 1.0) shouldBe 0.0
        tour.shown shouldBe VistaLook.Ocean
        // shut: the peaks, and the wall opens onto them
        tour.follow(chosen = VistaLook.Tour, dt = 3.0, veil = 1.0) shouldBe (0.5 plusOrMinus 1e-12)
        tour.shown shouldBe VistaLook.Peaks
        tour.changing shouldBe false
        // the fog stays, or thins only part of the way: no further
        tour.follow(chosen = VistaLook.Tour, dt = 3.0, veil = 1.0) shouldBe 1.0
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.5)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0) shouldBe 1.0
        tour.shown shouldBe VistaLook.Peaks
        tour.changing shouldBe false
        // seen through thin fog, then hidden: the next, and after the last the first again
        val nexts = VistaLook.TOUR.drop(2) + VistaLook.TOUR.first()

        for (next in nexts) {
            tour.passOn()
            tour.shown shouldBe next
            tour.open shouldBe 1.0
        }
    }

    "a land not on the tour is shown when it is chosen, and the tour goes from it to its own first land" {
        val tour = VistaOpening(lands = listOf(VistaLook.Peaks, VistaLook.Desert))

        tour.follow(chosen = VistaLook.Ocean, dt = 0.016) shouldBe 1.0
        tour.shown shouldBe VistaLook.Ocean
        // toured from there: the wall closes over the sea, whatever the fog, then opens onto the tour's first
        tour.follow(chosen = VistaLook.Tour, dt = Vista.OPENING) shouldBe 0.0
        tour.shown shouldBe VistaLook.Ocean
        tour.follow(chosen = VistaLook.Tour, dt = Vista.OPENING) shouldBe 1.0
        tour.shown shouldBe VistaLook.Peaks

        // and from there only through the tour's own lands
        for (next in listOf(VistaLook.Desert, VistaLook.Peaks)) {
            tour.passOn()
            tour.shown shouldBe next
        }

        // chosen and left for the tour again before the wall has shut: it never comes
        tour.passOn()
        tour.shown shouldBe VistaLook.Desert
        tour.follow(chosen = VistaLook.Ocean, dt = 3.0)
        tour.waiting shouldBe VistaLook.Ocean
        tour.follow(chosen = VistaLook.Tour, dt = 3.0) shouldBe 0.0
        tour.follow(chosen = VistaLook.Tour, dt = 3.0)
        tour.shown shouldBe VistaLook.Peaks
    }

    "a land chosen while another is open: the wall closes over it, the land changes once it is shut, the wall opens" {
        val wall = VistaOpening()

        wall.follow(chosen = VistaLook.Ocean, dt = 0.016) shouldBe 1.0
        // the forest chosen: the sea stays while the wall closes (6 s), thick fog or not
        wall.follow(chosen = VistaLook.Woods, dt = 1.5, veil = 1.0) shouldBe (0.75 plusOrMinus 1e-12)
        wall.shown shouldBe VistaLook.Ocean
        wall.waiting shouldBe VistaLook.Woods
        wall.follow(chosen = VistaLook.Woods, dt = 4.4, veil = 1.0) shouldBe (0.1 / 6.0 plusOrMinus 1e-12)
        wall.shown shouldBe VistaLook.Ocean
        // the frame it shuts still shows the sea; the next the forest, the wall opening onto it
        wall.follow(chosen = VistaLook.Woods, dt = 0.2, veil = 1.0) shouldBe 0.0
        wall.shown shouldBe VistaLook.Ocean
        wall.follow(chosen = VistaLook.Woods, dt = 1.5) shouldBe (0.25 plusOrMinus 1e-12)
        wall.shown shouldBe VistaLook.Woods
        wall.changing shouldBe false
        wall.follow(chosen = VistaLook.Woods, dt = 4.5) shouldBe 1.0
        wall.shown shouldBe VistaLook.Woods
    }

    "the land shown chosen again while the wall closes: nothing waits, it opens again from where it is" {
        val wall = VistaOpening()

        wall.follow(chosen = VistaLook.Ocean, dt = 0.016)
        wall.follow(chosen = VistaLook.Woods, dt = 1.5) shouldBe (0.75 plusOrMinus 1e-12)
        wall.follow(chosen = VistaLook.Ocean, dt = 0.75) shouldBe (0.875 plusOrMinus 1e-12)
        wall.shown shouldBe VistaLook.Ocean
        wall.changing shouldBe false
    }

    "on the tour a land is seen only once the wall is open all the way: thick fog before that does not pass it by" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1)
        tour.follow(chosen = VistaLook.Tour, dt = Vista.OPENING, veil = 1.0) shouldBe 0.0
        // the peaks come through the closed wall with the fog thin, and the fog thickens while the wall still opens
        tour.follow(chosen = VistaLook.Tour, dt = 1.5, veil = 0.0) shouldBe (0.25 plusOrMinus 1e-12)
        tour.shown shouldBe VistaLook.Peaks
        tour.follow(chosen = VistaLook.Tour, dt = 1.5, veil = 0.0) shouldBe (0.5 plusOrMinus 1e-12)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
        tour.changing shouldBe false
        tour.shown shouldBe VistaLook.Peaks
    }

    "the tour does not move on before its first land was seen, and a chosen land never moves" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0)
        tour.shown shouldBe VistaLook.Ocean

        val pinned = VistaOpening()

        pinned.follow(chosen = VistaLook.Woods, dt = 0.016, veil = 0.0)
        pinned.follow(chosen = VistaLook.Woods, dt = 0.016, veil = 1.0)
        pinned.shown shouldBe VistaLook.Woods
    }

    "on the tour space gives way at the next wish for the shadows, not at the one it came with, through the closed wall" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0)

        // on to space: each land seen through thin fog, then hidden (bounded, so a tour that stops fails, not hangs)
        var rounds = 0

        while (tour.shown != VistaLook.Spaceship && rounds < 20) {
            tour.passOn()
            rounds++
        }

        tour.shown shouldBe VistaLook.Spaceship

        // the wish the change came with still stands as space is seen: space stays
        repeat(3) {
            tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0, shadows = 1.0)
        }

        tour.shown shouldBe VistaLook.Spaceship
        tour.changing shouldBe false

        // let go, and wished for anew: the next land waits, and the wall closes over space, the fog thin
        tour.follow(chosen = VistaLook.Tour, dt = 0.0, veil = 0.0, shadows = 0.0)
        tour.changing shouldBe false
        tour.follow(chosen = VistaLook.Tour, dt = 0.0, veil = 0.0, shadows = 0.6) shouldBe 1.0
        tour.changing shouldBe true
        tour.waiting shouldBe VistaLook.Ocean
        tour.follow(chosen = VistaLook.Tour, dt = 3.0, veil = 0.0, shadows = 0.6) shouldBe (0.5 plusOrMinus 1e-12)
        tour.shown shouldBe VistaLook.Spaceship
        tour.follow(chosen = VistaLook.Tour, dt = 3.0, veil = 0.0, shadows = 0.6) shouldBe 0.0
        tour.shown shouldBe VistaLook.Spaceship
        // shut: the sea, the wall opening onto it
        tour.follow(chosen = VistaLook.Tour, dt = 3.0, veil = 0.0, shadows = 0.6) shouldBe (0.5 plusOrMinus 1e-12)
        tour.shown shouldBe VistaLook.Ocean
        tour.changing shouldBe false

        // a land with a screen moves on only by its fog, as before: a wish alone does nothing
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1, shadows = 0.0)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.1, shadows = 1.0)
        tour.shown shouldBe VistaLook.Ocean
        tour.changing shouldBe false
    }

    "on the tour space is seen before it gives way: a wish that lapses and comes back in the fog it came in keeps it" {
        val tour = VistaOpening()

        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.0)

        var rounds = 0

        while (tour.shown != VistaLook.Spaceship && rounds < 20) {
            tour.passOn()
            rounds++
        }

        tour.shown shouldBe VistaLook.Spaceship

        // still in the thick fog it came in, not seen yet: the wish lapses and comes back
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.9, shadows = 0.0)
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 0.9, shadows = 1.0)
        tour.changing shouldBe false
        tour.follow(chosen = VistaLook.Tour, dt = 0.016, veil = 1.0, shadows = 1.0)
        tour.shown shouldBe VistaLook.Spaceship
    }

    "space chosen, not toured, stays whatever the shadows wish" {
        val space = VistaOpening()

        space.follow(chosen = VistaLook.Spaceship, dt = 0.016, veil = 0.0, shadows = 0.0)
        space.follow(chosen = VistaLook.Spaceship, dt = 0.016, veil = 0.0, shadows = 1.0)
        space.follow(chosen = VistaLook.Spaceship, dt = 0.016, veil = 1.0, shadows = 1.0)
        space.shown shouldBe VistaLook.Spaceship
        space.changing shouldBe false
    }

    "each land has the surrounding that belongs to it; the wall and the tour none" {
        VistaLook.Woods.sheet.around shouldBe Surrounding.Forest
        VistaLook.Ruins.sheet.around shouldBe Surrounding.Ruins
        VistaLook.Ocean.sheet.around shouldBe Surrounding.Stones
        VistaLook.Peaks.sheet.around shouldBe Surrounding.Stones
        VistaLook.Wall.sheet.around shouldBe null
        VistaLook.Tour.sheet.around shouldBe null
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
        VistaLook.Spaceship.sheet.lights shouldBe TheatreLights.BlueCrystals
        VistaLook.Spaceship.sheet.lights.crystals shouldBe Triple(0.35, 0.65, 1.0)

        for (look in VistaLook.entries.filter { it != VistaLook.Spaceship }) {
            withClue(look) {
                look.sheet.lights shouldBe TheatreLights.Fire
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
