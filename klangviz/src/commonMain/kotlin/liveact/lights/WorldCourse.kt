/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.peekandpoke.klang.viz.liveact.Follower
import io.peekandpoke.klang.viz.liveact.ShowStep
import io.peekandpoke.klang.viz.liveact.Switch

/**
 * The time of day as the stage shows it over a show (KLANG-00478): it follows the time the look asks for
 * ([WorldLook.target]) at the pace of a [WorldFade], and where the show has an [opening] (`?opening=ember`,
 * [Switch.Opening]; the maintainer, 2026-11-20: "It should also be dark in the beginning"), it opens in that world:
 * - Before the song (the show's time below 0: the wait for the click, the walk-in) the stage stands in the opening's
 *   world, from its first frame.
 * - When the song begins (the time reaches 0), it turns to the look's own at the slower pace [TURN_SECONDS], until it
 *   has arrived there once; from then on it follows the look at the usual paces, as a show without an opening does.
 *
 * No opening where the look's world is off (the look as made, where the time of day changes nothing), nor in a show
 * first seen at its song's start or later (`?t=0`, `?t=62.1`, a show that follows music already running): it starts
 * where the look asks at that moment, as without one. A world chosen by hand while the show opens ([chosen]: the
 * key n, the key x, an app's controls) ends the opening at once, for good. Where the stage stands is decided at the
 * first [follow], which knows the show's time, and again at each settling one (a jump in time: a jump back to before
 * the song opens anew); [period] is the drift's round ([WorldLook.period]).
 *
 * A [Follower]: it steps by the show's time ([ShowStep.dt]), and a settling frame puts it where the moment asks at
 * once, as a page opened at that moment would stand.
 */
class WorldCourse(private val opening: WorldLook, private val period: Double = WorldLight.DRIFT_PERIOD) : Follower {

    /** Where the show is in its opening. */
    private enum class Part {
        /** Before the song: the opening's world. */
        Before,

        /** The song has begun: on the way to the look's own, at [TURN_SECONDS]. */
        Turning,

        /** No opening, or it is over: the look's own at the usual paces. */
        Over,
    }

    /** Where the show is in its opening; decided anew at the first [follow] and at each settling one. */
    private var part: Part = Part.Over

    /** Whether a world was chosen by hand ([chosen]): the opening is over for good, also after a jump back. */
    private var byHand = false

    /** The time of day as the stage shows it, from the first [follow] on. */
    private var fade: WorldFade? = null

    /** Whether the show is still in its opening: before the song, or on its way from the opening's world. */
    val opens: Boolean
        get() = part == Part.Before || part == Part.Turning

    /**
     * Takes the stage on by [dt] seconds, at the show's time [t] (seconds), toward what [look] asks for or, while the
     * show opens, its opening's world, the ghosts in [ghost]; gives where it stands then. The first call, and one that
     * [settle]s, puts it where the moment asks at once: in the opening's world before the song where the show opens,
     * else the look's own. [turnSeconds]: how long a whole turn takes once the opening is over, where it is to be
     * slower than the usual pace (the ghosts' visits, [WorldVisits]); without it the usual pace.
     */
    fun follow(
        t: Double,
        look: WorldLook,
        dt: Double,
        ghost: GhostLight = GhostLight.Cold,
        turnSeconds: Double = WorldFade.TURN_SECONDS,
        settle: Boolean = false,
    ): WorldTime {
        val fresh = settle || fade == null

        if (fresh) {
            // seen before its song, with a look whose world is on: in the opening's world (NaN-guard: a time of no
            // number is not before the song)
            val before = opening != WorldLook.Off && !byHand && t < 0.0 && look != WorldLook.Off

            part = if (before) Part.Before else Part.Over
        }

        if (part == Part.Before && t >= 0.0) {
            part = Part.Turning
        }

        // NaN-guard: settling at a moment of no number or at no end, the song's start
        val at = if (fresh && !t.isFinite()) 0.0 else t
        val target = if (part == Part.Before) {
            opening.target(t = at, period = period, ghost = ghost)
        } else {
            look.target(t = at, period = period, ghost = ghost)
        }
        val turn = if (part == Part.Turning) TURN_SECONDS else turnSeconds
        val fade = fade ?: WorldFade(start = target).also { fade = it }
        val now = fade.follow(target = target, dt = dt, turnSeconds = turn, settle = fresh)

        if (part == Part.Turning && now == target) {
            part = Part.Over
        }

        return now
    }

    /** A world was chosen by hand: the opening, where it runs or has yet to begin, is over at once, for good. */
    fun chosen() {
        byHand = true
        part = Part.Over
    }

    companion object {
        /**
         * How long the turn from the opening's world to the look's own takes when the song begins, in seconds, as a
         * whole turn (from night to day): slow enough to be felt as the song's dawn, not as a switch. It was 8 (the
         * maintainer, 2026-11-21: "The change in mood after the walkin is too sudden"); the front lamp that lit the
         * walk-in goes down in the same time ([LightPlan.OPENING_FADE]).
         */
        const val TURN_SECONDS = 20.0
    }
}
