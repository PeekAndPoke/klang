/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Follower
import io.peekandpoke.klang.viz.liveact.ShowStep

/**
 * What a scenery behind the fence offers ([VistaLook.offers]), so that what asks for a look gets it only where the
 * scenery shown has room for it (the maintainer, 2026-12-13: "each scenery also needs to provide what it can do. F.e.
 * if it has the opaque wall for the shadows / ghosts available. The space scene would not and therefore we will not
 * have ghost / shadows there").
 *
 * - [screen]: something opaque the band's shadows and the ghosts can fall on: the wall, or a land's fog before it.
 * - [fence]: the wire mesh and its posts stand before it.
 * - [surroundings]: the shapes round the audience stand (the live act's `Around`).
 */
data class SceneryOffers(val screen: Boolean, val fence: Boolean, val surroundings: Boolean) {
    companion object {
        /** Everything: the wall, and every land that lies in a mist the fog can thicken into a screen. */
        val ALL = SceneryOffers(screen = true, fence = true, surroundings = true)
    }
}

/**
 * What the scenery behind the fence shows this frame, as the [SceneryManager] decided it.
 *
 * @property shown the land the opened wall shows ([VistaLook.Wall] before any was chosen)
 * @property next the land waiting for the wall to close over the one shown, to take its place; none: no change
 * @property open how far the wall is open onto it, 0 (closed) to 1
 * @property veil how thick the fog before the land is, 0 (the land shows) to 1 (a screen; [VistaVeil])
 * @property screen how far the band's shadows and the ghosts may show, 0 to 1: only where the scenery offers a screen
 *   and the land is hidden behind it (never while a land is still seen)
 * @property fence how far the fence stands, 0 (gone) to 1
 * @property surroundings how far the shapes round the audience stand, 0 to 1
 * @property offers what the scenery standing offers: the land shown while the wall is open, else the wall's
 */
data class SceneryFrame(
    val shown: VistaLook,
    val next: VistaLook?,
    val open: Double,
    val veil: Double,
    val screen: Double,
    val fence: Double,
    val surroundings: Double,
    val offers: SceneryOffers,
) {
    companion object {
        /** Before the first frame: the wall closed, everything it offers there. */
        val CLOSED = SceneryFrame(
            shown = VistaLook.Wall,
            next = null,
            open = 0.0,
            veil = 0.0,
            screen = 1.0,
            fence = 1.0,
            surroundings = 1.0,
            offers = SceneryOffers.ALL,
        )
    }
}

/**
 * The one authority over what the scenery behind the fence shows, frame by frame ([follow]): which land, how far the
 * wall is open onto it, how thick the fog before it is, and how far the looks that need what a scenery offers may show
 * ([SceneryOffers]): the band's shadows and the ghosts, the fence, the surroundings (the maintainer, 2026-12-13: "a
 * 'SceneryManager' or similar that is the central authority of what is on and what if off and what can be turned on").
 * Whatever wants such a look (the front lamp and the stroboscope, the time of day and its ghosts, the tour, a key)
 * asks it, and gets only what the scenery standing offers.
 *
 * Its rules:
 * - The band's shadows and the ghosts never show while a land is still seen (the maintainer: they "must never appear
 *   while a vista is still visible"): the fog comes in first, and they show only as it hides the land ([HIDDEN_FROM]);
 *   where the scenery offers no screen (space) the fog does not come for them, and they show only as the wall closes
 *   over it. They go at once where they may not show, and take [SCREEN_RISE] at the least to come in.
 * - A land changes only while the wall is closed (the maintainer, 2026-12-19: "Yes move through the default world"):
 *   asked for while another is open, the wall closes over that one ([Vista.OPENING]), the land changes once it is
 *   shut, and the wall opens onto the new one. The fog does not come in for a change; the shadows may show as the
 *   wall closes. Two lands never stand at once, so what is on is what the land shown offers, till the wall has shut.
 * - The fence and the surroundings go as the wall opens onto a scenery without them, and come back as it closes;
 *   never in one frame (taking [Vista.VEIL_IN] at the least).
 *
 * A [Follower]: it steps by the show's time, and a settling frame (the first, a jump in time) forgets the way it came
 * and stands as a page opened at that moment stands once it has waited: the land chosen open, the fog as thick as
 * the shadows ask, and on the tour its first land, or the next where the fog stands thick before it (see [follow]).
 *
 * A known gap against the north star (KLANG-00542): which land the tour shows depends on the way it came (when the
 * fog stood thick), not on the show's time alone. A settle in a running show (a jump, not the first frame) keeps the
 * tour's land as it is and puts only the motions at rest; a page opened at that moment would show another land. It
 * can be told from the time once the concert's timeline keeps the tour's changes as facts with a time (KLANG-00535).
 */
class SceneryManager : Follower {
    private val opening = VistaOpening()
    private val fog = VistaVeil()

    /** The last frame decided ([SceneryFrame.CLOSED] before the first). */
    var frame: SceneryFrame = SceneryFrame.CLOSED
        private set

    /** Whether a frame was decided yet: the first settles. */
    private var started = false

    /**
     * The scenery [dt] seconds on, with [chosen] chosen now and the band's shadows or the ghosts wanted [shadows] that
     * far (0 to 1: the front lamp's light, or the ghosts' share of the time of day); gives what it shows.
     *
     * The first frame, and one that [settle]s: everything where it belongs at once, as a page opened now has it, then
     * [SETTLE_ROUNDS] waits of [SETTLE_SECONDS] each, so what waits for something else to stand first has come too
     * (the tour's next land, asked for once the fog stood thick after its first was seen, and come through the closed
     * wall): where a show standing still at this moment comes to rest. On the tour a settle that is not [fresh] (a
     * jump in a running show, a change by hand while it stands) keeps the land it shows and puts only the wall, the
     * fog and what they let show at rest for it (see the class: a known gap). [fresh]: the show's first frame ([ShowStep.first]).
     */
    fun follow(chosen: VistaLook, shadows: Double, dt: Double, settle: Boolean = false, fresh: Boolean = false): SceneryFrame {
        // NaN-guard: a wish of no number asks for nothing
        val asked = if (shadows > 0.0) shadows else 0.0

        if (started && !settle) {
            return step(chosen = chosen, asked = asked, dt = dt, fresh = false)
        }

        val kept = opening.shown

        if (started && !fresh && chosen == VistaLook.Tour && kept in VistaLook.LANDS) {
            // the tour's land kept, its motions at rest for it, at once (no wait: a wait would let the tour move on)
            opening.hold(kept)

            return step(chosen = chosen, asked = asked, dt = 0.0, fresh = true, held = true)
        }

        step(chosen = chosen, asked = asked, dt = 0.0, fresh = true)

        repeat(SETTLE_ROUNDS) {
            step(chosen = chosen, asked = asked, dt = SETTLE_SECONDS, fresh = false)
        }

        return frame
    }

    /**
     * One frame [dt] seconds on; [fresh]: as the first frame, whatever came before. [held]: the wall stands as it was
     * put ([VistaOpening.hold]), and only what follows it is taken where it belongs.
     */
    private fun step(chosen: VistaLook, asked: Double, dt: Double, fresh: Boolean, held: Boolean = false): SceneryFrame {
        // the wall first, with the fog as it stood (none yet where it starts anew): the tour asks for its next land
        // once it stands thick
        val before = if (fresh) 0.0 else maxOf(0.0, fog.thick)
        // whether the wall stood shut as this frame began (not before the first: that one is fresh)
        val shut = opening.open == 0.0
        val open = if (held) {
            opening.open
        } else {
            opening.follow(chosen = chosen, dt = dt, veil = before, shadows = asked, settle = fresh).coerceIn(0.0, 1.0)
        }
        // the land shown offers what is on till the wall has shut over it: the next comes only after that
        val next = opening.waiting
        val own = opening.shown.offers
        val offers = if (open > 0.0) own else VistaLook.Wall.offers
        // the fog is only what the shadows ask where the scenery offers a screen: it does not come in for a change
        val wanted = if (offers.screen) asked else 0.0
        // behind the shut wall no fog is seen, so as the wall opens the fog stands at once where the land it opens onto
        // has it: thick for the shadows asked for (they do not blink as it opens), none where the land has no screen
        val veil = fog.follow(shown = wanted, dt = dt, settle = fresh || shut)
        // how far the land is hidden: behind the closing wall, and behind the fog where it thickens into a screen
        val hidden = 1.0 - open * (1.0 - if (own.screen) veil else 0.0)

        started = true
        frame = SceneryFrame(
            shown = opening.shown,
            next = next,
            open = open,
            veil = veil,
            screen = rise(from = frame.screen, to = smooth(from = HIDDEN_FROM, to = 1.0, x = hidden), dt = dt, first = fresh),
            fence = toward(from = frame.fence, to = if (own.fence) 1.0 else 1.0 - open, dt = dt, first = fresh),
            surroundings = toward(from = frame.surroundings, to = if (own.surroundings) 1.0 else 1.0 - open, dt = dt, first = fresh),
            offers = offers,
        )

        return frame
    }

    companion object {
        /**
         * How far the land must be hidden (behind the fog, or the wall closed over it) before the shadows and the
         * ghosts begin to show; all of them once it is hidden whole. The land is gone behind the fog by then (the
         * fence's and the band's shaders hide it by this much fog), so the shadows never fall on a land still seen.
         */
        const val HIDDEN_FROM = 0.9

        /** How long the shadows and the ghosts take at the least to come in all the way, in seconds. */
        const val SCREEN_RISE = 0.3

        /**
         * How long each wait of a settling frame is, in seconds ([follow]): longer than anything here takes to come all
         * the way (the slowest, the fog thinning, [Vista.VEIL_OUT]; the wall opening, [Vista.OPENING]).
         */
        const val SETTLE_SECONDS = 60.0

        /**
         * How many waits a settling frame takes ([follow]): on the tour where the fog stands thick, one in which the
         * next land is asked for and the wall closes over the first, one in which it changes and the wall opens onto
         * it; and one to spare.
         */
        const val SETTLE_ROUNDS = 3

        /** [to] at once on the [first] frame and where it is lower; else up from [from] by [dt] / [SCREEN_RISE] at most. */
        private fun rise(from: Double, to: Double, dt: Double, first: Boolean): Double =
            if (first || to <= from) to else minOf(to, from + dt / SCREEN_RISE)

        /** [to] at once on the [first] frame; else from [from] toward it by [dt] / [Vista.VEIL_IN] at most. */
        private fun toward(from: Double, to: Double, dt: Double, first: Boolean): Double {
            if (first) {
                return to
            }

            val step = dt / Vista.VEIL_IN

            return if (to > from) minOf(to, from + step) else maxOf(to, from - step)
        }

        /** 0 below [from], 1 above [to], smooth between (GLSL's smoothstep). */
        private fun smooth(from: Double, to: Double, x: Double): Double {
            val t = ((x - from) / (to - from)).coerceIn(0.0, 1.0)

            return t * t * (3.0 - 2.0 * t)
        }
    }
}
