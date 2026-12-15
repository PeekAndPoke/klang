/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * How finely the picture is drawn, following how fast it can be drawn. Nearly all of the stage's cost is paid per
 * pixel (the lamps, their shadows, the fog), and a fine screen has four times the pixels of a plain one: where the
 * frames come too slowly the picture is drawn with fewer pixels and scaled up, a little softer and much faster.
 *
 * [ratio] is the pixels drawn for each of the page's, each way. It starts at [full] (the screen's own) and goes down
 * in steps, never below [least]: a plain screen's one pixel, so it is never coarser than a plain screen shows it.
 *
 * It comes up again a step at a time where the show has room again (KLANG-00494; the maintainer, 2026-11-27: "how we
 * can step back up methodically"): after [CALM] stretches in a row at the screen's full rate ([ROOM]) it is ready for
 * one step up, and takes it at the camera's next cut ([cut]), where a change of sharpness is not seen; a step down
 * stays immediate, a slow picture is worse than a visible step. A step up is watched for [WATCH] stretches: one slow
 * stretch in them and it goes back down at once, and waits twice as long before the next try (up to [CALM_MOST]), so
 * a machine at the edge does not go soft and sharp by turns. A step down after [PATIENCE] slow stretches, within as
 * many stretches of a step up as the wait was, counts as a try that did not hold too: a machine that holds the watch
 * and slows a little later (the MacBook Air in the ghosts) waits longer each time as well. A step up that held for the
 * whole wait makes the wait the first again.
 * At 60 Hz the rate stops at 60, whatever a frame costs: it can say that there is room, not how much, so only a try
 * tells.
 *
 * It comes up all the way at once through [reset], or where fewer pixels did not help (see [judge]).
 *
 * Tell it the frame rate of each stretch of frames with [judge], and of each cut of the camera with [cut].
 *
 * A known limit: whether fewer pixels help is asked once. A slow machine in a browser that draws 30 frames a second
 * at most gains up to those 30 and then goes on down to the floor for nothing; never coarser than a plain screen,
 * and a new window size starts it fine again.
 */
class Sharpness(full: Double) {

    /** The screen's own pixels for each of the page's, each way. */
    var full: Double = full
        private set

    /** The fewest it goes down to ([leastFor]). */
    val least: Double get() = leastFor(full = full)

    /** The pixels drawn for each of the page's, each way. */
    var ratio: Double = full
        private set

    /** How many steps [ratio] is below [full]: one step more where it would change nothing (at the floor) is not taken. */
    private var level = 0

    /** How many stretches in a row came at the screen's full rate ([ROOM]). */
    private var calm = 0

    /** So many calm stretches in a row before a step up: [CALM], doubled after each step up that did not hold. */
    private var wait = CALM

    /** How many stretches the last step up is still watched for; none where it is not watched. */
    private var watching = 0

    /**
     * How many stretches the last step up still has to hold (as many as the wait was when it was taken) before the
     * wait is the first again; a step down before then counts as a try that did not hold. None where none is pending.
     */
    private var holding = 0

    /** How many stretches in a row were too slow. */
    private var slow = 0

    /** How many steps down were asked for since the picture was full (at the floor a step changes nothing). */
    private var steps = 0

    /** The frame rate that made it take the first step. */
    private var before = 0.0

    /** Fewer pixels did not help: it stays at full. */
    private var helpless = false

    /** Fewer pixels did help once: that is not asked again. */
    private var proven = false

    /**
     * Takes the frame rate of the last stretch of frames ([fps], a second). After [PATIENCE] stretches in a row below
     * [ENOUGH] it takes a step down; a single slow stretch (a stutter) is not enough. Right after a step up ([cut]) a
     * single slow stretch is enough: the step did not hold, and it goes back down at once. A step down within as many
     * stretches of a step up as the wait was counts as a step up that did not hold as well (the wait doubles); a step
     * up that held that long makes the wait the first again.
     *
     * Where the first two steps did not make the frames come faster, pixels are not what holds them back (a browser
     * that saves power draws 30 frames a second, whatever there is to draw): it goes back to full and stays there.
     * That is asked once, right after those two steps; frames that came fast enough after a step, and faster
     * than before it by the same measure, answer it too.
     * Later a slow stretch always means a step: by then the scene may have become heavier. A step up and the way
     * back down from it are not part of that question: a step up comes only after frames at the screen's full rate,
     * which have answered it already.
     *
     * Tell it only of stretches that were seen: a page in the background draws a frame a second in some browsers,
     * which says nothing about the machine. A rate that is no number says nothing either.
     *
     * Returns whether [ratio] changed.
     */
    fun judge(fps: Double): Boolean {
        // NaN-guard: a rate that is no number says nothing, and changes no count
        if (helpless || fps != fps) {
            return false
        }

        if (watching > 0) {
            watching--

            if (fps < ENOUGH) {
                return back()
            }
        }

        if (holding > 0) {
            holding--

            if (holding == 0) {
                // the step up held as long as the wait was: the next try waits the first time again
                wait = CALM
            }
        }

        if (fps >= ENOUGH) {
            slow = 0
            proven = proven || (steps > 0 && fps >= before * HELPED)
            calm = if (fps >= ROOM) calm + 1 else 0

            return false
        }

        calm = 0
        slow++

        if (slow < PATIENCE) {
            return false
        }

        slow = 0

        if (holding > 0) {
            // a step down soon after a step up: that try did not hold either
            holding = 0
            wait = min(wait * 2, CALM_MOST)
        }

        if (steps == 0) {
            before = fps
        }

        if (!proven && steps >= TRIED) {
            if (fps < before * HELPED) {
                helpless = true
                steps = 0
                level = 0

                return change(full)
            }

            proven = true
        }

        steps++

        return down()
    }

    /**
     * The camera cuts now: where the show has had room for long enough (see [judge]), the picture takes one step up,
     * never above [full], and is watched for [WATCH] stretches. Returns whether [ratio] changed.
     */
    fun cut(): Boolean {
        if (level == 0 || watching > 0 || calm < wait) {
            return false
        }

        level--
        calm = 0
        slow = 0
        watching = WATCH
        holding = wait

        return change(ratioAt(level))
    }

    /**
     * Back to full, and judging from the start: after the picture's size changed. [full] is the screen's own ratio
     * as it is now (a window moved to another screen has another). Returns whether [ratio] changed.
     */
    fun reset(full: Double = this.full): Boolean {
        this.full = full
        slow = 0
        steps = 0
        helpless = false
        proven = false
        level = 0
        calm = 0
        wait = CALM
        watching = 0
        holding = 0

        return change(full)
    }

    /** One step down, where it changes the picture (not at the floor). */
    private fun down(): Boolean {
        val to = ratioAt(level + 1)

        if (to == ratio) {
            return false
        }

        level++

        return change(to)
    }

    /** The step up did not hold: back down to where it was, at once, and twice the wait before the next try. */
    private fun back(): Boolean {
        watching = 0
        holding = 0
        calm = 0
        slow = 0
        wait = min(wait * 2, CALM_MOST)
        level++

        return change(ratioAt(level))
    }

    /** The pixels [level] steps below [full], never below [least]. */
    private fun ratioAt(level: Int): Double = max(least, full * STEP.pow(level))

    private fun change(to: Double): Boolean {
        val changed = to != ratio

        ratio = to

        return changed
    }

    companion object {
        /**
         * Frames a second that are enough: below it the picture is too slow. A little under 50, which a screen of 50
         * pictures a second gives when nothing holds the frames back, measured now a hair above and now a hair below.
         */
        const val ENOUGH = 47.0

        /** So many slow stretches in a row before a step down. */
        const val PATIENCE = 4

        /** A step down: this share of the pixels each way (about 0.7 of the pixels drawn). */
        const val STEP = 0.84

        /** After so many steps the frames must have come faster. */
        const val TRIED = 2

        /** Faster by this factor at least, against the rate before the first step. */
        const val HELPED = 1.12

        /**
         * Frames a second at which the show has room: the screen's full rate, measured a hair below. At 60 Hz the
         * rate stops at 60, so this is the most it can say; a 50 Hz screen never has room by it, and stays where it is.
         */
        const val ROOM = 58.0

        /** So many stretches in a row at [ROOM] (half a second each, so 20 seconds) before the first step up. */
        const val CALM = 40

        /** The wait before a step up doubles after each that did not hold, up to so many stretches (160 seconds). */
        const val CALM_MOST = 320

        /** So many stretches after a step up (three seconds) in which one slow stretch takes it back down at once. */
        const val WATCH = 6

        /**
         * The fewest pixels the picture goes down to on a screen of [full] pixels for each of the page's, each way: a
         * plain screen's one, or the screen's own where it has fewer. The pixels a show on that screen may settle at,
         * and what notstrom's picture test draws at (`?soft`).
         */
        fun leastFor(full: Double): Double {
            // NaN-guard: a screen whose ratio is no number, or none at all, counts as a plain screen
            if (!(full > 0.0)) {
                return 1.0
            }

            return min(full, 1.0)
        }
    }
}
