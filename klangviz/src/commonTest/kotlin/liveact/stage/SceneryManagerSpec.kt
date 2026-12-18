/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

/** [seconds] of frames of [dt] seconds each with the same wish; gives the last. */
private fun SceneryManager.run(chosen: VistaLook, shadows: Double, seconds: Double, dt: Double = 0.05): SceneryFrame {
    var last = frame
    var left = seconds

    while (left > 1e-9) {
        last = follow(chosen = chosen, shadows = shadows, dt = dt)
        left -= dt
    }

    return last
}

class SceneryManagerSpec : StringSpec({

    "space offers no screen, no fence and nothing round the audience; every other scenery all of it" {
        VistaLook.Space.offers shouldBe SceneryOffers(screen = false, fence = false, surroundings = false)

        for (look in VistaLook.entries.filter { it != VistaLook.Space }) {
            look.offers shouldBe SceneryOffers.ALL
        }
    }

    "before the closed wall the shadows and the ghosts show at once" {
        val scenery = SceneryManager()

        scenery.follow(chosen = VistaLook.Wall, shadows = 1.0, dt = 0.016).screen shouldBe 1.0
    }

    "before a land they wait for the fog: nothing while the land is seen, all of them once it is hidden" {
        val scenery = SceneryManager()

        // the land open from the first frame, the fog thin
        scenery.run(chosen = VistaLook.Sea, shadows = 0.0, seconds = 1.0).screen shouldBe 0.0

        // the shadows asked for: the fog comes in (all the way in 2 s), and they wait while the land shows through
        val coming = scenery.run(chosen = VistaLook.Sea, shadows = 1.0, seconds = 1.0)

        coming.veil shouldBe (0.5 plusOrMinus 1e-9)
        coming.screen shouldBe 0.0

        val hidden = scenery.run(chosen = VistaLook.Sea, shadows = 1.0, seconds = 1.0)

        hidden.veil shouldBe 1.0
        // and they come in over a moment once it is
        scenery.run(chosen = VistaLook.Sea, shadows = 1.0, seconds = SceneryManager.SCREEN_RISE).screen shouldBe 1.0
    }

    "in space the shadows and the ghosts never show, and the fog does not come for them" {
        val scenery = SceneryManager()
        val space = scenery.run(chosen = VistaLook.Space, shadows = 1.0, seconds = 10.0)

        space.screen shouldBe 0.0
        space.veil shouldBe 0.0
        space.offers.screen shouldBe false
    }

    "the fence and the surroundings go as the wall opens onto space, and come back as it closes" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Wall, shadows = 0.0, seconds = 0.1)

        // the wall opens in 6 s
        val half = scenery.run(chosen = VistaLook.Space, shadows = 0.0, seconds = 3.0)

        half.fence shouldBe (0.5 plusOrMinus 1e-9)
        half.surroundings shouldBe (0.5 plusOrMinus 1e-9)
        scenery.run(chosen = VistaLook.Space, shadows = 0.0, seconds = 3.0).fence shouldBe (0.0 plusOrMinus 1e-9)

        val closing = scenery.run(chosen = VistaLook.Wall, shadows = 0.0, seconds = 1.5)

        closing.fence shouldBe (0.25 plusOrMinus 1e-9)
        // closed: the wall's own offers again, the shadows show
        val closed = scenery.run(chosen = VistaLook.Wall, shadows = 1.0, seconds = 4.6)

        closed.fence shouldBe 1.0
        closed.screen shouldBe 1.0
    }

    "a land chosen while another is seen changes only behind thick fog, which then thins again" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Sea, shadows = 0.0, seconds = 1.0)

        // the forest chosen: the sea stays while the fog comes in, the forest waiting behind it
        val coming = scenery.run(chosen = VistaLook.Forest, shadows = 0.0, seconds = 1.0)

        coming.shown shouldBe VistaLook.Sea
        coming.next shouldBe VistaLook.Forest
        coming.veil shouldBe (0.5 plusOrMinus 0.03)

        // once it stood thick: the forest, and the fog thins (all the way in 8 s)
        scenery.run(chosen = VistaLook.Forest, shadows = 0.0, seconds = 1.2).shown shouldBe VistaLook.Forest

        val clear = scenery.run(chosen = VistaLook.Forest, shadows = 0.0, seconds = 8.0)

        clear.shown shouldBe VistaLook.Forest
        clear.next shouldBe null
        clear.veil shouldBe 0.0
    }

    "from space the shadows wait for the next land behind the fog: never on space, never on a land still seen" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Space, shadows = 0.0, seconds = 1.0)

        // the sea chosen while the shadows are asked for: space stays till the fog stands thick, and shows none
        var frame = scenery.follow(chosen = VistaLook.Sea, shadows = 1.0, dt = 0.05)
        var frames = 1

        // (the fog is all the way in within 2 s: 40 frames; a few more at most)
        while (frame.shown == VistaLook.Space && frames < 60) {
            frame.screen shouldBe 0.0
            frame = scenery.follow(chosen = VistaLook.Sea, shadows = 1.0, dt = 0.05)
            frames++
        }

        frame.shown shouldBe VistaLook.Sea

        // the sea came behind thick fog: the shadows may show, coming in over a moment, never in one frame (not even
        // in the frame of the swap)
        frame.veil shouldBe 1.0
        (frame.screen <= 0.05 / SceneryManager.SCREEN_RISE + 1e-9) shouldBe true

        var was = frame.screen

        repeat(10) {
            val now = scenery.follow(chosen = VistaLook.Sea, shadows = 1.0, dt = 0.05).screen

            (now - was <= 0.05 / SceneryManager.SCREEN_RISE + 1e-9) shouldBe true
            was = now
        }

        was shouldBe 1.0
    }

    "on the tour space does not stay for good: a new wish for the shadows brings the fog, and the next land behind it" {
        val scenery = SceneryManager()
        var frame = scenery.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = 1.0)

        // on through the lands: a wish for the shadows thickens each land's fog, and the tour moves on behind it once
        // the land was seen (the fog thins over Vista.VEIL_OUT); a bounded walk, so a tour that stops fails, not hangs
        var rounds = 0

        while (frame.shown != VistaLook.Space && rounds < 20) {
            scenery.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 4.0)
            frame = scenery.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = Vista.VEIL_OUT + 4.0)
            rounds++
        }

        frame.shown shouldBe VistaLook.Space

        // space, a long while without a wish: it stays, and its fog stays thin
        frame = scenery.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = 60.0)
        frame.shown shouldBe VistaLook.Space
        frame.veil shouldBe 0.0

        // the next wish: the fog comes in, the sea comes behind it, and the shadows show there
        frame = scenery.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 6.0)
        frame.shown shouldBe VistaLook.Sea
        frame.screen shouldBe 1.0
    }

    "the fence never jumps across a change between space and a land: it goes while the fog comes in, and comes back" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Sea, shadows = 0.0, seconds = 1.0).fence shouldBe 1.0

        // to space: what both offer while the fog comes in, so the fence and the shadows go before the swap
        var frame = scenery.follow(chosen = VistaLook.Space, shadows = 1.0, dt = 0.05)
        var fence = frame.fence

        frame.screen shouldBe 0.0

        while (frame.shown == VistaLook.Sea) {
            frame = scenery.follow(chosen = VistaLook.Space, shadows = 1.0, dt = 0.05)
            (fence - frame.fence <= 0.05 / Vista.VEIL_IN + 1e-9) shouldBe true
            frame.screen shouldBe 0.0
            fence = frame.fence
        }

        frame.fence shouldBe (0.0 plusOrMinus 1e-9)

        // and back to the sea: the fence comes back after the swap, as gently
        while (frame.shown == VistaLook.Space) {
            frame = scenery.follow(chosen = VistaLook.Sea, shadows = 0.0, dt = 0.05)
            (frame.fence - fence <= 0.05 / Vista.VEIL_IN + 1e-9) shouldBe true
            fence = frame.fence
        }

        repeat(50) {
            val now = scenery.follow(chosen = VistaLook.Sea, shadows = 0.0, dt = 0.05).fence

            (now - fence <= 0.05 / Vista.VEIL_IN + 1e-9) shouldBe true
            fence = now
        }

        fence shouldBe 1.0
    }

    "as the wall closes over space the shadows come before it is shut, not in one frame after" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Space, shadows = 1.0, seconds = 1.0).screen shouldBe 0.0

        // the wall closes in 6 s; with some 3 in 100 of it still open the shadows are on their way: it looks shut there
        val nearly = scenery.run(chosen = VistaLook.Wall, shadows = 1.0, seconds = 5.8)

        (nearly.open > 0.0) shouldBe true
        (nearly.screen > 0.5) shouldBe true
    }

    "a wish for the shadows of no number asks for nothing, and a change of land still goes through" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Sea, shadows = 0.0, seconds = 1.0)
        scenery.run(chosen = VistaLook.Forest, shadows = Double.NaN, seconds = 2.5).shown shouldBe VistaLook.Forest
    }

    "settling, it stands where a show standing at that moment comes to, whatever it showed before (KLANG-00542)" {
        val wishes = listOf(
            VistaLook.Sea to 0.0,
            VistaLook.Sea to 1.0,
            VistaLook.Forest to 0.2,
            VistaLook.Space to 1.0,
            VistaLook.Wall to 1.0,
            VistaLook.Tour to 0.0,
            VistaLook.Tour to 1.0,
        )

        for ((chosen, shadows) in wishes) {
            // a page opened now, its first frame and then a minute of frames at a standing moment
            val standing = SceneryManager()

            standing.follow(chosen = chosen, shadows = shadows, dt = 0.0)

            val rest = standing.run(chosen = chosen, shadows = shadows, seconds = 60.0)

            // one that showed something else, then settles at that moment as the show's first frame
            val settled = SceneryManager()

            settled.run(chosen = VistaLook.Abbey, shadows = 1.0 - shadows, seconds = 3.0)
            settled.run(chosen = VistaLook.Desert, shadows = shadows, seconds = 1.0)

            withClue("$chosen, shadows $shadows") {
                settled.follow(chosen = chosen, shadows = shadows, dt = 0.0, settle = true, fresh = true) shouldBe rest
                // and there it rests: nothing moves after it, at once or a minute on
                settled.follow(chosen = chosen, shadows = shadows, dt = 0.0) shouldBe rest
                settled.run(chosen = chosen, shadows = shadows, seconds = 60.0) shouldBe rest
            }
        }
    }

    "a settle in a running show keeps the tour's land and puts only its motions at rest; the first frame starts anew" {
        for (shadows in listOf(0.0, 1.0)) {
            val tour = SceneryManager()

            // on through the tour to its third land, the fog half way in
            var frame = tour.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = 1.0)
            var rounds = 0

            while (frame.shown != VistaLook.Forest && rounds < 20) {
                tour.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 4.0)
                frame = tour.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = Vista.VEIL_OUT + 4.0)
                rounds++
            }

            frame.shown shouldBe VistaLook.Forest
            tour.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 0.5).veil shouldBe (0.25 plusOrMinus 1e-9)

            withClue("shadows $shadows") {
                // a jump: the forest stays, the fog and what it lets show where they rest for it
                val jumped = tour.follow(chosen = VistaLook.Tour, shadows = shadows, dt = 0.0, settle = true)
                val forest = SceneryManager().also {
                    it.follow(chosen = VistaLook.Forest, shadows = shadows, dt = 0.0)
                }.run(chosen = VistaLook.Forest, shadows = shadows, seconds = 60.0)

                jumped shouldBe forest.copy(shown = VistaLook.Forest)

                // the show's first frame: the tour starts anew, as a page opened now
                tour.follow(chosen = VistaLook.Tour, shadows = shadows, dt = 0.0, settle = true, fresh = true).shown shouldNotBe
                    VistaLook.Forest
            }
        }
    }
})
