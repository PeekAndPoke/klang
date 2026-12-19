/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import kotlin.math.min

/**
 * One frame's step on the show's clock (KLANG-00542): the show's time [t] in seconds; the show's time since the frame
 * before [dt], which is 0 while the show stands, and also in a running show between two of the music's reports (its
 * time moves in steps, every 20 ms or so, and holds at a song's start until the sound is heard; not so with
 * `?clock=smooth`, see `SmoothTime`); and whether this
 * frame [settle]s: every [Follower] then forgets the way it came and stands where it would come to rest for this
 * frame's targets (its [dt] is 0).
 *
 * [first]: this is the first frame, with nothing before it (it settles too); a settle that is not [first] comes from
 * a jump in a running show (or a change by hand while it stands), where a follower whose rest cannot be told from the
 * time alone keeps what it shows (the tour's land, `SceneryManager`).
 *
 * Whether the show's clock stands (frozen, paused, waiting for the click) is the clock's to say, not [dt]'s (see
 * above): [ShowSteps.next] takes it, to settle a frame after a change by hand ([ShowSteps.changedByHand]).
 *
 * Made once a frame by [ShowSteps].
 */
data class ShowStep(
    val t: Double,
    val dt: Double,
    val settle: Boolean,
    val first: Boolean = false,
)

/**
 * Turns the show's time, frame by frame, into each frame's [ShowStep]: there is one clock, the show's, and what
 * follows steps by it, not by the page's clock (the maintainer, 2026-12-17: "I would not make the show depend on
 * song/music time, rather on the shows time. Then a pause makes sense to stop transitions, like a real pause on a
 * video tape."). So a pause stops every transition, and two machines that come to the same moment come to nearly the
 * same state: not quite the same, since a slow frame steps at most [LONGEST] seconds and targets that move with the
 * time are met where the frames fall.
 *
 * A frame settles where the way since the frame before says nothing: the first frame, a time that went back by more
 * than [SLIP] (the left arrow), and a time that went on by more than [JUMP] seconds (the right arrow, a page that was
 * hidden while the music ran on). Below that each frame steps by the show's time since the one before, at most
 * [LONGEST] seconds (a slow frame is taken as a short one, as the stage's fades always took it). A small step back
 * (the music's time moves back where the sound's output latency grows: a Bluetooth device attached adds 100 to 200
 * ms) steps by nothing, and the next frame steps from the later time.
 *
 * A change by hand ([changedByHand]: a key, an app's control that sets a look, the front lamp, the eyes) settles the
 * next frame where the show's clock stands then (frozen, paused, waiting for the click), so the
 * change shows at once instead of never; while the time runs it eases as any change does, also on a frame whose time
 * did not move (between two of the music's reports). Such a change is a tool for trying things, outside the north
 * star by design (KLANG-00542: "Outside the rule by design: a camera moved by hand, the trial switches").
 */
class ShowSteps {
    /** The latest show's time a frame had; none before the first. */
    private var last = Double.NaN

    /** Whether something was changed by hand since the last [next]. */
    private var byHand = false

    /** Something was changed by hand: the next frame settles where the show's clock stands (see the class). */
    fun changedByHand() {
        byHand = true
    }

    /**
     * The step of the frame at the show's time [t] (seconds); [stands]: the show's clock stands (`ShowClock.stands`).
     * A change by hand since the last frame settles it where the clock stands, and is forgotten either way.
     */
    fun next(t: Double, stands: Boolean = false): ShowStep {
        val step = stepAt(t)
        val handled = byHand && stands && !step.settle

        byHand = false

        return if (handled) step.copy(dt = 0.0, settle = true) else step
    }

    /** The step at [t] by the time alone. */
    private fun stepAt(t: Double): ShowStep {
        // NaN-guard: a time of no number (or at no end) moves nothing and is not kept: the frame stands, and the
        // next one steps from the last time that was a number
        if (!t.isFinite()) {
            return ShowStep(t = t, dt = 0.0, settle = false)
        }

        // NaN-guard: no time kept yet, the first frame
        val first = last != last
        val since = t - last

        if (since < 0.0 && since >= -SLIP) {
            // a slip back, no jump: nothing moves, and the later time is kept
            return ShowStep(t = t, dt = 0.0, settle = false)
        }

        last = t

        // NaN-guard: the first frame has no time before it (since is no number, and fails the test)
        if (!(since >= 0.0 && since <= JUMP)) {
            return ShowStep(t = t, dt = 0.0, settle = true, first = first)
        }

        return ShowStep(t = t, dt = min(since, LONGEST), settle = false)
    }

    companion object {
        /**
         * The most the show's time may go on between two frames and still be stepped through, in seconds: more is a
         * jump (the arrow keys jump ten seconds, a page that was hidden comes back seconds later), and the frame
         * settles. A hitch below it (the page held for a second or two, a material compiled the first time on a slow
         * machine) steps on by [LONGEST] and the transitions go on easing, as they did on the page's clock: a running
         * show is not put at rest by a slow frame.
         */
        const val JUMP = 3.0

        /** The most one frame steps, in seconds: a slower frame below [JUMP] steps this far. */
        const val LONGEST = 0.25

        /**
         * The most the show's time may go back between two frames without a settle, in seconds: what a grown output
         * latency takes off the music's time (a Bluetooth device, typically 100 to 200 ms, `AudioLatencyGuess`); far
         * below the smallest jump back meant (the left arrow: ten seconds).
         */
        const val SLIP = 0.5
    }
}
