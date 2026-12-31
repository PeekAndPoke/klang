/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_engine

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe

/** [AudioStutterWatch] (KLANG-00578): it tells an output that jumps from one that runs, and from a busy main thread. */
class AudioStutterWatchSpec : StringSpec({

    class Rig {
        val watch = AudioStutterWatch()
        val summaries = mutableListOf<AudioStutterWatch.Summary>()
        var atMs = 5_000.0
        var timelineMs = 900_000.0

        /** The output runs for [ms], a report every 20 ms, rendering [speed] times real time. */
        fun run(ms: Double, speed: Double = 1.0) {
            repeat((ms / 20.0).toInt()) {
                atMs += 20.0
                timelineMs += 20.0 * speed
                report()
            }
        }

        fun report() {
            watch.onReport(timelineMs = timelineMs, atMs = atMs)?.let { summaries.add(it) }
        }
    }

    "a smooth output says nothing, the drift between the clocks included" {
        val rig = Rig()
        // Five minutes: 60 ms apart in the end, three times what counts as a jump
        rig.run(ms = 300_000.0, speed = 1.0002)

        rig.summaries.shouldBeEmpty()
    }

    "a jump ahead is told once, with its size" {
        val rig = Rig()
        rig.run(ms = 5_000.0)
        rig.timelineMs += 80.0
        rig.run(ms = 30_000.0)

        rig.summaries shouldHaveSize 1
        rig.summaries[0].jumps shouldBe 1
        rig.summaries[0].aheadMs shouldBe (80.0 plusOrMinus 1e-6)
        rig.summaries[0].behindMs shouldBe 0.0
        rig.summaries[0].longestGapMs shouldBe (20.0 plusOrMinus 1e-6)
    }

    "an output that stood still fell behind, and the gap is told" {
        val rig = Rig()
        // In the middle of a window: the fall shows in the next one, the gap was in this one
        rig.run(ms = 5_500.0)
        rig.atMs += 300.0
        rig.run(ms = 30_000.0)

        rig.summaries shouldHaveSize 1
        rig.summaries[0].aheadMs shouldBe 0.0
        rig.summaries[0].behindMs shouldBe (300.0 plusOrMinus 1e-6)
        rig.summaries[0].longestGapMs shouldBe (320.0 plusOrMinus 1e-6)
    }

    "a main thread that takes the reports late, then all at once, is no stutter" {
        val rig = Rig()
        rig.run(ms = 5_000.0)

        repeat(20) {
            // 400 ms of reports, all read at the end of them
            rig.atMs += 400.0

            repeat(20) {
                rig.timelineMs += 20.0
                rig.report()
            }

            rig.run(ms = 600.0)
        }

        rig.summaries.shouldBeEmpty()
    }

    "small steps add up: 15 ms every second is a stutter" {
        val rig = Rig()
        rig.run(ms = 5_000.0)

        repeat(60) {
            rig.timelineMs += 15.0
            rig.run(ms = 1_000.0)
        }

        // 900 ms in a minute; the last summary may be ten seconds old, and the level forgives 0.5 ms a second
        rig.summaries.sumOf { it.aheadMs } shouldBeGreaterThan 700.0
        rig.summaries.sumOf { it.behindMs } shouldBe 0.0
    }

    "a pause (a locked phone) is no stutter, and the output starts up anew after it" {
        val rig = Rig()
        rig.run(ms = 5_000.0)
        rig.atMs += 300_000.0
        rig.run(ms = 500.0)
        rig.watch.settled shouldBe false
        rig.timelineMs += 170.0
        rig.run(ms = 30_000.0)

        rig.watch.settled shouldBe true
        rig.summaries.shouldBeEmpty()
    }

    "a hidden tab, read once a second, is not judged" {
        val rig = Rig()
        rig.run(ms = 5_000.0)

        repeat(60) { second ->
            rig.atMs += 1_000.0
            // The one reading lands anywhere in a burst: up to 60 ms short
            val short = (second % 4) * 20.0

            repeat(50) { i ->
                rig.watch.onReport(timelineMs = rig.timelineMs + (i + 1) * 20.0 - short, atMs = rig.atMs)
                    ?.let { rig.summaries.add(it) }
            }

            rig.timelineMs += 1_000.0
        }

        rig.summaries.shouldBeEmpty()
    }

    "back from a long time hidden, what the clocks drifted apart meanwhile is no stutter" {
        val rig = Rig()
        rig.run(ms = 5_000.0)

        // Fifteen minutes read once a second, the clocks 45 ms apart in the end
        repeat(900) {
            rig.atMs += 1_000.0
            rig.timelineMs += 1_000.05
            rig.report()
        }

        rig.run(ms = 30_000.0)

        rig.watch.settled shouldBe true
        rig.summaries.shouldBeEmpty()
    }

    "the gap told is the one at the jump, not a main thread's stall long before" {
        val rig = Rig()
        rig.run(ms = 5_000.0)
        rig.atMs += 900.0

        // The stalled reports, read in one go
        repeat(45) {
            rig.timelineMs += 20.0
            rig.report()
        }

        rig.run(ms = 20_000.0)
        rig.summaries.shouldBeEmpty()

        rig.timelineMs += 80.0
        rig.run(ms = 5_000.0)

        rig.summaries shouldHaveSize 1
        rig.summaries[0].longestGapMs shouldBe (20.0 plusOrMinus 1e-6)
    }

    "what the output does while it starts up does not count" {
        val rig = Rig()
        rig.run(ms = 500.0)
        rig.watch.settled shouldBe false
        rig.timelineMs += 170.0
        rig.run(ms = 30_000.0)

        rig.watch.settled shouldBe true
        rig.summaries.shouldBeEmpty()
    }

    "an output that stutters on is summed up, one summary in ten seconds" {
        val rig = Rig()
        rig.run(ms = 5_000.0)

        repeat(30) {
            rig.timelineMs += 50.0
            rig.run(ms = 1_000.0)
        }

        // The first at once, then one every ten seconds
        rig.summaries shouldHaveSize 3
        rig.summaries[0].jumps shouldBe 1
        rig.summaries[1].jumps shouldBe 10
        rig.summaries[1].aheadMs shouldBe (500.0 plusOrMinus 1e-6)
        rig.summaries[2].jumps shouldBe 10
    }
})
