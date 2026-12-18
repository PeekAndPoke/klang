/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import kotlin.math.min

/**
 * A run up to a frozen show's time (`?t=120&lead=4,30`, [Switch.Lead]): the show plays the last [seconds] before its
 * frozen time in frames of a fixed length, [fps] of them to a second of the show, however fast the page draws, and
 * stands at the frozen time from then on.
 *
 * It is the north star's test of a running show (KLANG-00542): the same seed and second, come to at 30 and at 120
 * frames a second, are compared picture against picture (`klangviz/tools/shots/same.py`). A show frozen without a
 * lead stands at rest from its first frame and says nothing of how one gets there.
 */
class Lead(val seconds: Double, val fps: Double) {
    /** The show's time of the frame numbered [frame], from 0, in a show frozen at [to]: never past [to]. */
    fun timeAt(frame: Int, to: Double): Double = min(to, to - seconds + frame / fps)

    /** Whether the frame numbered [frame] has come to the frozen time: the show stands from here on. */
    fun done(frame: Int): Boolean = frame / fps >= seconds

    companion object {
        /**
         * What `lead=` says: the seconds and the frames a second, with a comma between (`4,30`). Null where it is not
         * two numbers above 0: the show is frozen without a lead.
         */
        fun parse(text: String?): Lead? {
            val parts = text?.split(",")?.map { it.toDoubleOrNull() } ?: return null

            if (parts.size != 2) {
                return null
            }

            val seconds = parts[0] ?: return null
            val fps = parts[1] ?: return null

            // NaN-guard: a number that is none, or without an end, is no lead
            if (!seconds.isFinite() || !fps.isFinite() || seconds <= 0.0 || fps <= 0.0) {
                return null
            }

            return Lead(seconds = seconds, fps = fps)
        }
    }
}
