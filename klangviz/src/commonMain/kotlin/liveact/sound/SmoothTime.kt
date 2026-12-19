/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The music's time made smooth (KLANG-00542). What plays the music reports its time in steps (the app's sound every
 * 21 ms or so, a file's player in steps of its own), so at 120 pictures a second most pictures drew the same moment
 * as the one before. This time runs on by the page's clock between two reports and is steered by them: it goes a
 * little faster or slower so as to stay with the reports. While the music runs it never goes backward; while the
 * reports run or hold (the sound starts up, seeks or stalls) it is at most [LEAD] ahead of the newest one and waits
 * there; a report that steps back by less than [FAR] is waited for. Where a report is far off (the music was moved,
 * by a skip or a jump), and where the music stands, the time is the report as it is, backward too.
 *
 * It is level with the newest report on average, so about half a step behind the music, as the reports are.
 *
 * Known, and kept plain while it is a switch to compare with (`?clock=smooth`): a report that steps forward by more
 * than [LEAD] and less than [FAR] (a long picture after which the reports catch up, an output latency that
 * shrinks) is not taken at once but steered to, a twentieth of the way with each picture, so the picture is behind
 * the sound for some tenths of a second, longest where the pictures are few.
 */
class SmoothTime {
    /** The time given last, and the page's clock then, in seconds; none before the first report. */
    private var given: Double = Double.NaN
    private var givenAt: Double = 0.0

    /**
     * The music's time for the [reported] one at [now] on the page's clock (both in seconds). [stands]: the music
     * does not run (paused, or not heard yet): the time is the report itself. NaN-guard: a report or a clock of no
     * number is given back as it is, and the next report begins anew.
     */
    fun at(reported: Double, now: Double, stands: Boolean): Double {
        val before = given
        val on = before + (now - givenAt)
        // NaN-guard: before the first report, and with a report or a clock of no number, this is false: begin anew
        val near = abs(reported - on) <= FAR

        given = if (stands || !near) reported else max(before, min(on + STEER * (reported - on), reported + LEAD))
        givenAt = now

        return given
    }

    /** Begins anew: the next report is taken as it is (another song's music). */
    fun anew() {
        given = Double.NaN
    }

    companion object {
        /**
         * How far past the newest report the time runs at the most, in seconds: more than two of the reports' steps,
         * far less than is seen as the picture ahead of the sound.
         */
        const val LEAD = 0.05

        /** A report further than this from where the time has run to is a move of the music: taken at once (seconds). */
        const val FAR = 0.25

        /** The share of its distance to the report the time is steered by with each picture. */
        const val STEER = 0.05
    }
}
