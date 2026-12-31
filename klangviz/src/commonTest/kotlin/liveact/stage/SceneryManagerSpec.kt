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
import kotlin.math.abs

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

/**
 * Frames of [dt] seconds with the same wish until the land shown changes, at most [limit] seconds (so a change that
 * never comes fails, not hangs); [each] sees every frame that still shows the land it began with. Gives the last frame
 * before the change and the first after it.
 */
private fun SceneryManager.change(
    chosen: VistaLook,
    shadows: Double,
    dt: Double = 0.05,
    limit: Double = 20.0,
    each: (SceneryFrame) -> Unit = {},
): Pair<SceneryFrame, SceneryFrame> {
    val from = frame.shown
    var before = frame
    var seconds = 0.0

    while (seconds < limit) {
        val now = follow(chosen = chosen, shadows = shadows, dt = dt)

        seconds += dt

        if (now.shown != from) {
            return before to now
        }

        each(now)
        before = now
    }

    error("$from did not give way to $chosen within $limit s")
}

class SceneryManagerSpec : StringSpec({

    "space offers no screen, no fence and nothing round the audience; every other scenery all of it" {
        VistaLook.Spaceship.sheet.offers shouldBe SceneryOffers(screen = false, fence = false, surroundings = false)

        for (look in VistaLook.entries.filter { it != VistaLook.Spaceship }) {
            look.sheet.offers shouldBe SceneryOffers.ALL
        }
    }

    "before the closed wall the shadows and the ghosts show at once" {
        val scenery = SceneryManager()

        scenery.follow(chosen = VistaLook.Wall, shadows = 1.0, dt = 0.016).screen shouldBe 1.0
    }

    "before a land they wait for the fog: nothing while the land is seen, all of them once it is hidden" {
        val scenery = SceneryManager()

        // the land open from the first frame, the fog thin
        scenery.run(chosen = VistaLook.Ocean, shadows = 0.0, seconds = 1.0).screen shouldBe 0.0

        // the shadows asked for: the fog comes in (all the way in 2 s), and they wait while the land shows through
        val coming = scenery.run(chosen = VistaLook.Ocean, shadows = 1.0, seconds = 1.0)

        coming.veil shouldBe (0.5 plusOrMinus 1e-9)
        coming.screen shouldBe 0.0

        val hidden = scenery.run(chosen = VistaLook.Ocean, shadows = 1.0, seconds = 1.0)

        hidden.veil shouldBe 1.0
        // and they come in over a moment once it is
        scenery.run(chosen = VistaLook.Ocean, shadows = 1.0, seconds = SceneryManager.SCREEN_RISE).screen shouldBe 1.0
    }

    "in space the shadows and the ghosts never show, and the fog does not come for them" {
        val scenery = SceneryManager()
        val space = scenery.run(chosen = VistaLook.Spaceship, shadows = 1.0, seconds = 10.0)

        space.screen shouldBe 0.0
        space.veil shouldBe 0.0
        space.offers.screen shouldBe false
    }

    "the fence and the surroundings go as the wall opens onto space, and come back as it closes" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Wall, shadows = 0.0, seconds = 0.1)

        // the wall opens in 6 s
        val half = scenery.run(chosen = VistaLook.Spaceship, shadows = 0.0, seconds = 3.0)

        half.fence shouldBe (0.5 plusOrMinus 1e-9)
        half.surroundings shouldBe (0.5 plusOrMinus 1e-9)
        scenery.run(chosen = VistaLook.Spaceship, shadows = 0.0, seconds = 3.0).fence shouldBe (0.0 plusOrMinus 1e-9)

        val closing = scenery.run(chosen = VistaLook.Wall, shadows = 0.0, seconds = 1.5)

        closing.fence shouldBe (0.25 plusOrMinus 1e-9)
        // closed: the wall's own offers again, the shadows show
        val closed = scenery.run(chosen = VistaLook.Wall, shadows = 1.0, seconds = 4.6)

        closed.fence shouldBe 1.0
        closed.screen shouldBe 1.0
    }

    "a land chosen while another is seen: the wall closes over it, it changes once shut, the wall opens; no fog for it" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Ocean, shadows = 0.0, seconds = 1.0)

        // the forest chosen: the sea stays while the wall closes (6 s), the forest waiting, the fog thin all along
        var closing = 0.0
        val (before, after) = scenery.change(chosen = VistaLook.Woods, shadows = 0.0) {
            it.next shouldBe VistaLook.Woods
            it.veil shouldBe 0.0
            closing += 0.05
        }

        before.shown shouldBe VistaLook.Ocean
        before.open shouldBe 0.0
        closing shouldBe (6.0 plusOrMinus 0.1)

        // shut: the forest, and the wall opens onto it in 6 s more, the fog still thin
        after.shown shouldBe VistaLook.Woods
        after.next shouldBe null

        val half = scenery.run(chosen = VistaLook.Woods, shadows = 0.0, seconds = 3.0)

        half.open shouldBe (0.5 plusOrMinus 0.01)
        half.veil shouldBe 0.0

        val open = scenery.run(chosen = VistaLook.Woods, shadows = 0.0, seconds = 3.1)

        open.shown shouldBe VistaLook.Woods
        open.open shouldBe 1.0
        open.veil shouldBe 0.0
    }

    "from space the shadows come as the wall closes over it, never on space still seen, and stay on the sea behind" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Spaceship, shadows = 0.0, seconds = 1.0)

        // the sea chosen while the shadows are asked for: the fog does not come while the wall is open (space has no
        // screen), the shadows wait till the wall has closed over space nine tenths of the way
        var shadowed = false
        val (before, after) = scenery.change(chosen = VistaLook.Ocean, shadows = 1.0) {
            if (it.open > 0.0) {
                it.veil shouldBe 0.0
            }

            if (it.open > 1.0 - SceneryManager.HIDDEN_FROM) {
                it.screen shouldBe 0.0
            }

            if (it.screen > 0.0) {
                shadowed = true
            }
        }

        shadowed shouldBe true
        before.shown shouldBe VistaLook.Spaceship
        before.open shouldBe 0.0
        before.screen shouldBe 1.0

        // shut: the sea, the wall opening onto it, its fog standing for the shadows, which stay
        after.shown shouldBe VistaLook.Ocean

        // and they never blink as it opens: the sea's fog stands at once behind the shut wall
        repeat(60) {
            val frame = scenery.follow(chosen = VistaLook.Ocean, shadows = 1.0, dt = 0.05)

            withClue("the shadows ${it * 0.05} s after the change, the wall ${frame.open} open") {
                frame.screen shouldBe 1.0
            }
        }

        val sea = scenery.run(chosen = VistaLook.Ocean, shadows = 1.0, seconds = 8.1)

        sea.shown shouldBe VistaLook.Ocean
        sea.open shouldBe 1.0
        sea.veil shouldBe 1.0
        sea.screen shouldBe 1.0
    }

    "the wall opens onto space with no fog, though the shadows were on the thick fog of the land before" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Ocean, shadows = 1.0, seconds = 1.0).veil shouldBe 1.0

        val (_, after) = scenery.change(chosen = VistaLook.Spaceship, shadows = 1.0)

        after.shown shouldBe VistaLook.Spaceship
        after.veil shouldBe 0.0
    }

    "on the tour space does not stay for good: a new wish for the shadows closes the wall, and it opens onto the sea" {
        val scenery = SceneryManager()
        var frame = scenery.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = 1.0)

        // on through the lands: a wish for the shadows thickens each land's fog, and once the land was seen the tour
        // moves on through the closed wall (the fog thins over Vista.VEIL_OUT meanwhile, the wall closes and opens in
        // 12 s); a bounded walk, so a tour that stops fails, not hangs
        var rounds = 0

        while (frame.shown != VistaLook.Spaceship && rounds < 20) {
            scenery.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 4.0)
            frame = scenery.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = Vista.VEIL_OUT + 4.0)
            rounds++
        }

        frame.shown shouldBe VistaLook.Spaceship

        // space, a long while without a wish: it stays, and its fog stays thin
        frame = scenery.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = 60.0)
        frame.shown shouldBe VistaLook.Spaceship
        frame.veil shouldBe 0.0

        // the next wish: the wall closes over space, its fog thin while it is open, and the sea comes once it is shut
        val (before, after) = scenery.change(chosen = VistaLook.Tour, shadows = 1.0) {
            it.next shouldBe VistaLook.Ocean

            if (it.open > 0.0) {
                it.veil shouldBe 0.0
            }
        }

        before.open shouldBe 0.0
        after.shown shouldBe VistaLook.Ocean

        // the wall opens onto the sea, its fog thick for the shadows, which show there; and the sea stays while they
        // are wished (it was not seen: the fog came in before the wall was open)
        frame = scenery.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 30.0)
        frame.shown shouldBe VistaLook.Ocean
        frame.next shouldBe null
        frame.open shouldBe 1.0
        frame.screen shouldBe 1.0
    }

    "the fence never jumps across a change between space and a land: it stands at the closed wall, goes as it opens" {
        val scenery = SceneryManager()
        val gentle = 0.05 / Vista.VEIL_IN + 1e-9
        var fence = scenery.run(chosen = VistaLook.Ocean, shadows = 0.0, seconds = 1.0).fence

        fence shouldBe 1.0

        // to space: the wall closes over the sea, the fence moving only gently, and stands at the closed wall
        val (shut, space) = scenery.change(chosen = VistaLook.Spaceship, shadows = 0.0) {
            (abs(it.fence - fence) <= gentle) shouldBe true
            fence = it.fence
        }

        shut.open shouldBe 0.0
        shut.fence shouldBe 1.0
        space.shown shouldBe VistaLook.Spaceship

        // the wall opens onto space: the fence goes, as gently
        fence = space.fence

        repeat(130) {
            val now = scenery.follow(chosen = VistaLook.Spaceship, shadows = 0.0, dt = 0.05).fence

            (abs(now - fence) <= gentle) shouldBe true
            fence = now
        }

        fence shouldBe (0.0 plusOrMinus 1e-9)

        // and back to the sea: it comes back as the wall closes over space, and stays as it opens onto the sea
        val (closed, sea) = scenery.change(chosen = VistaLook.Ocean, shadows = 0.0) {
            (abs(it.fence - fence) <= gentle) shouldBe true
            fence = it.fence
        }

        closed.fence shouldBe 1.0
        sea.shown shouldBe VistaLook.Ocean

        repeat(130) {
            val now = scenery.follow(chosen = VistaLook.Ocean, shadows = 0.0, dt = 0.05).fence

            now shouldBe 1.0
        }
    }

    "as the wall closes over space the shadows come before it is shut, not in one frame after" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Spaceship, shadows = 1.0, seconds = 1.0).screen shouldBe 0.0

        // the wall closes in 6 s; with some 3 in 100 of it still open the shadows are on their way: it looks shut there
        val nearly = scenery.run(chosen = VistaLook.Wall, shadows = 1.0, seconds = 5.8)

        (nearly.open > 0.0) shouldBe true
        (nearly.screen > 0.5) shouldBe true
    }

    "a wish for the shadows of no number asks for nothing, and a change of land still goes through" {
        val scenery = SceneryManager()

        scenery.run(chosen = VistaLook.Ocean, shadows = 0.0, seconds = 1.0)

        val forest = scenery.run(chosen = VistaLook.Woods, shadows = Double.NaN, seconds = 7.0)

        forest.shown shouldBe VistaLook.Woods
        forest.veil shouldBe 0.0
    }

    "settling, it stands where a show standing at that moment comes to, whatever it showed before (KLANG-00542)" {
        val wishes = listOf(
            VistaLook.Ocean to 0.0,
            VistaLook.Ocean to 1.0,
            VistaLook.Woods to 0.2,
            VistaLook.Spaceship to 1.0,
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

            settled.run(chosen = VistaLook.Ruins, shadows = 1.0 - shadows, seconds = 3.0)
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

            while (frame.shown != VistaLook.Woods && rounds < 20) {
                tour.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 4.0)
                frame = tour.run(chosen = VistaLook.Tour, shadows = 0.0, seconds = Vista.VEIL_OUT + 4.0)
                rounds++
            }

            frame.shown shouldBe VistaLook.Woods
            tour.run(chosen = VistaLook.Tour, shadows = 1.0, seconds = 0.5).veil shouldBe (0.25 plusOrMinus 1e-9)

            withClue("shadows $shadows") {
                // a jump: the forest stays, the fog and what it lets show where they rest for it
                val jumped = tour.follow(chosen = VistaLook.Tour, shadows = shadows, dt = 0.0, settle = true)
                val forest = SceneryManager().also {
                    it.follow(chosen = VistaLook.Woods, shadows = shadows, dt = 0.0)
                }.run(chosen = VistaLook.Woods, shadows = shadows, seconds = 60.0)

                jumped shouldBe forest.copy(shown = VistaLook.Woods)

                // the show's first frame: the tour starts anew, as a page opened now
                tour.follow(chosen = VistaLook.Tour, shadows = shadows, dt = 0.0, settle = true, fresh = true).shown shouldNotBe
                    VistaLook.Woods
            }
        }
    }
})
