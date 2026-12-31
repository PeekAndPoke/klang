/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_engine

import kotlin.math.abs
import kotlin.math.max

/**
 * Sees the audio output stutter, from the backend's reports alone (KLANG-00578): how far the rendered timeline is ahead
 * of the frontend's clock, its lead, stays level while the output runs smoothly.
 *
 * It rises when the output asked for more than real time: Chrome's audio buffer ran empty and it renders extra to catch
 * up, so the song and the cycle counter jump ahead. It falls when the output asked for less, or stood still.
 *
 * The lead is read as the highest of each [WINDOW_MS]: reports come in bursts and a busy main thread takes them late,
 * which only ever lowers a single reading. It is held against a level that follows by [DRIFT_MS] a window, the drift
 * between the two clocks, so many small steps add up to a jump as one large one does.
 *
 * Not judged: the first [SETTLE_WINDOWS] windows, the output starting up, the same again after a pause of [PAUSE_MS] (a
 * locked phone, a call), and a window with fewer than [MIN_READS] readings (a hidden tab's timers are slowed down).
 */
internal class AudioStutterWatch {
    companion object {
        /** How long a window is whose highest lead is held against the level. */
        const val WINDOW_MS = 1_000.0

        /** How far the lead must be from the level to count as a jump. */
        const val MIN_STEP_MS = 20.0

        /** How far the level follows the lead in one window: some times what two clocks drift apart in a second. */
        const val DRIFT_MS = 0.5

        /** How many windows the output has to start up in. */
        const val SETTLE_WINDOWS = 2

        /** No report for this long is a pause, not a stutter. */
        const val PAUSE_MS = 3_000.0

        /** The least readings that make a window worth judging. Bursts of 100 ms still give ten. */
        const val MIN_READS = 5

        /**
         * This many windows in a row not judged, and the output settles anew: the level stood still meanwhile, and the
         * clocks drifted on. Not after a single one, which may be the stall itself.
         */
        const val UNJUDGED_WINDOWS = 5

        /** Reports closer together than this were read in one go: one reading. */
        const val SAME_READ_MS = 5.0

        /** At most one [Summary] in this time, so a session that stutters on does not flood the log. */
        const val SUMMARY_EVERY_MS = 10_000.0
    }

    /** What happened since the last summary. */
    data class Summary(
        /** How many windows the timeline jumped in, ahead or behind. */
        val jumps: Int,
        /** All the jumps ahead of real time, added up. */
        val aheadMs: Double,
        /** All the falls behind real time, added up. */
        val behindMs: Double,
        /** The longest time between two reports around those jumps. */
        val longestGapMs: Double,
    )

    /** True once the output has had its time to start up: from then on its latency figures are worth reading. */
    val settled: Boolean get() = windowsSeen >= SETTLE_WINDOWS

    private var windowsSeen = 0
    private var unjudgedWindows = 0
    private var levelMs = Double.NaN

    private var windowStartMs = Double.NaN
    private var windowLeadMs = Double.NEGATIVE_INFINITY
    private var windowReads = 0
    private var windowGapMs = 0.0
    private var gapBeforeMs = 0.0

    private var lastReportMs = Double.NaN
    private var lastSummaryMs = Double.NEGATIVE_INFINITY

    private var jumps = 0
    private var aheadMs = 0.0
    private var behindMs = 0.0
    private var longestGapMs = 0.0

    /** A report: the backend's timeline was at [timelineMs] when the frontend's clock read [atMs]. A summary when one is due. */
    fun onReport(timelineMs: Double, atMs: Double): Summary? {
        val gapMs = if (lastReportMs.isNaN()) 0.0 else atMs - lastReportMs

        if (lastReportMs.isNaN() || gapMs >= PAUSE_MS) {
            windowsSeen = 0
            startWindow(atMs)
        } else {
            // The report that ends a window belongs to the next one
            if (atMs - windowStartMs >= WINDOW_MS) {
                endWindow()
                startWindow(atMs)
            }

            windowGapMs = max(windowGapMs, gapMs)
        }

        if (windowReads == 0 || gapMs >= SAME_READ_MS) {
            windowReads++
        }

        lastReportMs = atMs
        windowLeadMs = max(windowLeadMs, timelineMs - atMs)

        return summaryAt(atMs)
    }

    private fun startWindow(atMs: Double) {
        gapBeforeMs = windowGapMs
        windowStartMs = atMs
        windowLeadMs = Double.NEGATIVE_INFINITY
        windowReads = 0
        windowGapMs = 0.0
    }

    private fun endWindow() {
        if (windowReads < MIN_READS) {
            unjudgedWindows++

            if (unjudgedWindows >= UNJUDGED_WINDOWS) {
                windowsSeen = 0
            }

            return
        }

        unjudgedWindows = 0

        val step = windowLeadMs - levelMs

        when {
            !settled -> {
                windowsSeen++
                levelMs = windowLeadMs
            }

            abs(step) >= MIN_STEP_MS -> {
                jumps++
                aheadMs += max(step, 0.0)
                behindMs += max(-step, 0.0)
                // A stall shows in the window after it: the highest lead of its own was read before it
                longestGapMs = max(longestGapMs, max(windowGapMs, gapBeforeMs))
                levelMs = windowLeadMs
            }

            else -> levelMs += step.coerceIn(-DRIFT_MS, DRIFT_MS)
        }
    }

    private fun summaryAt(atMs: Double): Summary? {
        if (jumps == 0 || atMs - lastSummaryMs < SUMMARY_EVERY_MS) {
            return null
        }

        val summary = Summary(jumps = jumps, aheadMs = aheadMs, behindMs = behindMs, longestGapMs = longestGapMs)

        lastSummaryMs = atMs
        jumps = 0
        aheadMs = 0.0
        behindMs = 0.0
        longestGapMs = 0.0

        return summary
    }
}
