/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe

/** Tells [sharpness] the same frame rate [times] times; whether any of them changed the ratio. */
private fun tell(sharpness: Sharpness, fps: Double, times: Int): Boolean =
    (1..times).map { sharpness.judge(fps) }.any { it }

/** Tells [sharpness] of frames at the screen's full rate, a cut after each, until it steps up; how many it took. */
private fun stretchesBeforeStepUp(sharpness: Sharpness): Int {
    var stretches = 0

    while (!sharpness.cut()) {
        sharpness.judge(60.0)
        stretches++

        if (stretches > 10_000) {
            error("no step up after $stretches calm stretches")
        }
    }

    return stretches
}

/** Two steps down from full 2 (1.4112), with frames that then came fast enough, so fewer pixels helped. */
private fun twoStepsDown(): Sharpness {
    val sharpness = Sharpness(full = 2.0)

    tell(sharpness, fps = 22.0, times = 4)
    tell(sharpness, fps = 30.0, times = 4)

    return sharpness
}

class SharpnessSpec : StringSpec({

    "it starts at full and stays there while the frames come fast enough" {
        val sharpness = Sharpness(full = 2.0)

        sharpness.ratio shouldBe 2.0
        tell(sharpness, fps = 60.0, times = 40) shouldBe false
        tell(sharpness, fps = 47.0, times = 40) shouldBe false
        // a screen of 50 pictures a second, measured a hair below
        tell(sharpness, fps = 49.9, times = 40) shouldBe false
        sharpness.ratio shouldBe 2.0
    }

    "it takes a step down only at the fourth slow stretch in a row" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 46.9, times = 3) shouldBe false
        sharpness.ratio shouldBe 2.0
        sharpness.judge(46.9) shouldBe true
        sharpness.ratio shouldBe (1.68 plusOrMinus 1e-12)
    }

    "a fast stretch between slow ones starts the count again" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 22.0, times = 3) shouldBe false
        sharpness.judge(60.0) shouldBe false
        tell(sharpness, fps = 22.0, times = 3) shouldBe false
        sharpness.ratio shouldBe 2.0
    }

    "it goes on down while fewer pixels help, and stops where the frames are fast enough" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        tell(sharpness, fps = 30.0, times = 4) shouldBe true
        tell(sharpness, fps = 41.0, times = 4) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 * 0.84 plusOrMinus 1e-12)
        tell(sharpness, fps = 48.0, times = 40) shouldBe false
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 * 0.84 plusOrMinus 1e-12)
    }

    "it never goes below a plain screen's pixels, and reports no change once it is there" {
        val sharpness = Sharpness(full = 1.3)

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        sharpness.ratio shouldBe (1.092 plusOrMinus 1e-12)
        tell(sharpness, fps = 30.0, times = 4) shouldBe true
        sharpness.ratio shouldBe 1.0
        tell(sharpness, fps = 40.0, times = 4) shouldBe false
        sharpness.ratio shouldBe 1.0
    }

    "a plain screen has nothing to give: it stays at full" {
        val sharpness = Sharpness(full = 1.0)

        tell(sharpness, fps = 10.0, times = 40) shouldBe false
        sharpness.ratio shouldBe 1.0
    }

    "where two steps did not make the frames faster it goes back to full and stays" {
        val sharpness = Sharpness(full = 2.0)

        // a browser saving power: 30 frames a second whatever is drawn
        tell(sharpness, fps = 30.0, times = 8) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        tell(sharpness, fps = 33.0, times = 4) shouldBe true
        sharpness.ratio shouldBe 2.0
        tell(sharpness, fps = 30.0, times = 40) shouldBe false
        sharpness.ratio shouldBe 2.0
    }

    "faster by an eighth after two steps counts as helped" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 30.0, times = 8) shouldBe true
        tell(sharpness, fps = 34.0, times = 4) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 * 0.84 plusOrMinus 1e-12)
    }

    "reset brings it back to full and lets it judge again" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 30.0, times = 12) shouldBe true
        sharpness.ratio shouldBe 2.0
        sharpness.reset() shouldBe false

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        sharpness.reset() shouldBe true
        sharpness.ratio shouldBe 2.0
        tell(sharpness, fps = 22.0, times = 3) shouldBe false
        sharpness.judge(22.0) shouldBe true
        sharpness.ratio shouldBe (1.68 plusOrMinus 1e-12)
    }

    "once fewer pixels helped, a later slow stretch is a step and never the way back to full" {
        val sharpness = Sharpness(full = 3.0)

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        tell(sharpness, fps = 30.0, times = 4) shouldBe true
        tell(sharpness, fps = 41.0, times = 4) shouldBe true
        // a heavier scene: slower than at the start, with fewer pixels
        tell(sharpness, fps = 23.0, times = 4) shouldBe true
        sharpness.ratio shouldBe (3.0 * 0.84 * 0.84 * 0.84 * 0.84 plusOrMinus 1e-12)
    }

    "frames that came fast enough after a step say that fewer pixels help" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 44.0, times = 4) shouldBe true
        sharpness.judge(60.0) shouldBe false
        tell(sharpness, fps = 45.0, times = 4) shouldBe true
        sharpness.judge(60.0) shouldBe false
        tell(sharpness, fps = 46.0, times = 4) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 * 0.84 plusOrMinus 1e-12)
    }

    "one stretch that is fast enough by a hair proves nothing" {
        val sharpness = Sharpness(full = 2.0)

        // held back by something else than pixels, near the line
        tell(sharpness, fps = 45.0, times = 4) shouldBe true
        sharpness.judge(48.0) shouldBe false
        tell(sharpness, fps = 45.0, times = 8) shouldBe true
        sharpness.ratio shouldBe 2.0
    }

    "fast frames before any step prove nothing" {
        val sharpness = Sharpness(full = 2.0)

        sharpness.judge(60.0) shouldBe false
        tell(sharpness, fps = 30.0, times = 12) shouldBe true
        sharpness.ratio shouldBe 2.0
    }

    "reset starts the count of slow stretches again" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 22.0, times = 3) shouldBe false
        sharpness.reset() shouldBe false
        tell(sharpness, fps = 22.0, times = 3) shouldBe false
        sharpness.ratio shouldBe 2.0
    }

    "reset forgets that fewer pixels helped" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 44.0, times = 4) shouldBe true
        sharpness.judge(60.0) shouldBe false
        sharpness.reset() shouldBe true
        tell(sharpness, fps = 30.0, times = 12) shouldBe true
        sharpness.ratio shouldBe 2.0
    }

    "reset takes the screen's ratio as it is now, and the floor follows it" {
        val sharpness = Sharpness(full = 2.0)

        sharpness.reset(full = 0.9) shouldBe true
        sharpness.ratio shouldBe 0.9
        sharpness.least shouldBe 0.9
        tell(sharpness, fps = 22.0, times = 8) shouldBe false
        sharpness.reset(full = 1.5) shouldBe true
        sharpness.least shouldBe 1.0
        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        sharpness.ratio shouldBe (1.26 plusOrMinus 1e-12)
    }

    // the pixels notstrom's picture test draws at (`?soft`): the retina screen's 2 settles at a plain screen's 1
    "the floor is a plain screen's one pixel, or the screen's own where it has fewer" {
        Sharpness.leastFor(full = 2.0) shouldBe 1.0
        Sharpness.leastFor(full = 1.5) shouldBe 1.0
        Sharpness.leastFor(full = 1.0) shouldBe 1.0
        Sharpness.leastFor(full = 0.8) shouldBe 0.8
    }

    "a screen ratio that is no number, none or below none gives a plain screen's floor" {
        Sharpness.leastFor(full = Double.NaN) shouldBe 1.0
        Sharpness.leastFor(full = 0.0) shouldBe 1.0
        Sharpness.leastFor(full = -1.0) shouldBe 1.0
        Sharpness(full = Double.NaN).least shouldBe 1.0
    }

    // stepping back up (KLANG-00494)

    "after a calm stretch at the screen's full rate it steps up one step at the next cut" {
        val sharpness = twoStepsDown()

        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        tell(sharpness, fps = 60.0, times = Sharpness.CALM - 1) shouldBe false
        sharpness.cut() shouldBe false
        sharpness.judge(60.0) shouldBe false
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        sharpness.cut() shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 plusOrMinus 1e-12)
    }

    "it steps up only at a cut, however long the calm" {
        val sharpness = twoStepsDown()

        tell(sharpness, fps = 60.0, times = 400) shouldBe false
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        sharpness.cut() shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 plusOrMinus 1e-12)
        // one step a cut: the next cut right after it changes nothing
        sharpness.cut() shouldBe false
    }

    "it never steps up above where it started" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe Sharpness.CALM
        sharpness.ratio shouldBe 2.0
        tell(sharpness, fps = 60.0, times = 400) shouldBe false
        sharpness.cut() shouldBe false
        sharpness.ratio shouldBe 2.0
    }

    "from the floor it steps up to the step it came from" {
        val sharpness = Sharpness(full = 1.3)

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        tell(sharpness, fps = 30.0, times = 4) shouldBe true
        sharpness.ratio shouldBe 1.0
        stretchesBeforeStepUp(sharpness) shouldBe Sharpness.CALM
        sharpness.ratio shouldBe (1.092 plusOrMinus 1e-12)
    }

    "fast enough is not room: only the screen's full rate counts as calm, and a stretch below it starts the count again" {
        val sharpness = twoStepsDown()

        // a 50 Hz screen, or a show that just keeps up: it stays where it is
        tell(sharpness, fps = 50.0, times = 400) shouldBe false
        sharpness.cut() shouldBe false

        tell(sharpness, fps = 60.0, times = Sharpness.CALM - 1) shouldBe false
        sharpness.judge(57.9) shouldBe false
        tell(sharpness, fps = 60.0, times = Sharpness.CALM - 1) shouldBe false
        sharpness.cut() shouldBe false
        sharpness.judge(58.0) shouldBe false
        sharpness.cut() shouldBe true
    }

    "a step up that does not hold goes back down at the first slow stretch" {
        val sharpness = twoStepsDown()
        val low = sharpness.ratio

        stretchesBeforeStepUp(sharpness)
        sharpness.ratio shouldBe (2.0 * 0.84 plusOrMinus 1e-12)
        sharpness.judge(46.9) shouldBe true
        sharpness.ratio shouldBe low
    }

    "frames fast enough but below the full rate hold a step up" {
        val sharpness = twoStepsDown()

        stretchesBeforeStepUp(sharpness)
        tell(sharpness, fps = 50.0, times = Sharpness.WATCH) shouldBe false
        sharpness.ratio shouldBe (2.0 * 0.84 plusOrMinus 1e-12)
        // once watched, a slow stretch is a plain step down again: after the patience
        tell(sharpness, fps = 30.0, times = Sharpness.PATIENCE - 1) shouldBe false
        sharpness.judge(30.0) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
    }

    "after each step up that did not hold it waits twice as long, up to the most" {
        val sharpness = twoStepsDown()

        // 20 seconds, then 40, 80, 160, and 160 from then on (half a second a stretch)
        stretchesBeforeStepUp(sharpness) shouldBe 40
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 80
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 160
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 320
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 320
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 320
    }

    "a step up is watched for six stretches: a slow sixth takes it back down, a slow seventh does not" {
        val failed = twoStepsDown()

        stretchesBeforeStepUp(failed) shouldBe 40
        tell(failed, fps = 60.0, times = 5) shouldBe false
        failed.judge(30.0) shouldBe true
        failed.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        // a try that did not hold: the wait doubles
        stretchesBeforeStepUp(failed) shouldBe 80

        val held = twoStepsDown()

        stretchesBeforeStepUp(held) shouldBe 40
        tell(held, fps = 60.0, times = 6) shouldBe false
        held.judge(30.0) shouldBe false
        held.ratio shouldBe (2.0 * 0.84 plusOrMinus 1e-12)
    }

    "a step up that fails on a later watched stretch waits exactly twice as long: the calm before the failure is gone" {
        val sharpness = twoStepsDown()

        stretchesBeforeStepUp(sharpness) shouldBe 40
        tell(sharpness, fps = 60.0, times = 3) shouldBe false
        sharpness.judge(30.0) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        stretchesBeforeStepUp(sharpness) shouldBe 80
    }

    "a step down soon after a step up that held the watch is a try that did not hold: the wait doubles" {
        // the MacBook Air in the ghosts (review round 1): the step up holds the three seconds it is watched, and the
        // frames slow ten seconds after it; the way down then is the plain one, after the patience
        val sharpness = twoStepsDown()

        stretchesBeforeStepUp(sharpness) shouldBe 40
        tell(sharpness, fps = 60.0, times = 20) shouldBe false
        tell(sharpness, fps = 40.0, times = 3) shouldBe false
        sharpness.judge(40.0) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        // the next try after twice the wait, not after the first wait again (which pumped every 20 seconds)
        stretchesBeforeStepUp(sharpness) shouldBe 80
    }

    "a step up that held as long as the wait was makes the wait the first again" {
        val sharpness = Sharpness(full = 2.0)

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        tell(sharpness, fps = 30.0, times = 4) shouldBe true
        tell(sharpness, fps = 41.0, times = 4) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 40
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 80
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 plusOrMinus 1e-12)
        // it holds for 79 of the 80 stretches: no step up yet, the wait is still twice the first
        tell(sharpness, fps = 60.0, times = 79) shouldBe false
        sharpness.cut() shouldBe false
        // the 80th: the wait is the first again, and the calm of 80 is more than it, so the next cut steps up
        sharpness.judge(60.0) shouldBe false
        sharpness.cut() shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 plusOrMinus 1e-12)
        // that try does not hold: twice the first wait, not twice the one before
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe 80
    }

    "a step up and the way back from it never make it give up on fewer pixels" {
        val sharpness = twoStepsDown()

        stretchesBeforeStepUp(sharpness)
        sharpness.judge(30.0) shouldBe true
        // slow again, no faster than before: still a step down, never the way back to full
        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        sharpness.ratio shouldBe (2.0 * 0.84 * 0.84 * 0.84 plusOrMinus 1e-12)
    }

    "where it never stepped down, or gave up on fewer pixels, a cut changes nothing" {
        val untouched = Sharpness(full = 2.0)

        untouched.cut() shouldBe false
        tell(untouched, fps = 60.0, times = 400) shouldBe false
        untouched.cut() shouldBe false
        untouched.ratio shouldBe 2.0

        val helpless = Sharpness(full = 2.0)

        tell(helpless, fps = 30.0, times = 8) shouldBe true
        tell(helpless, fps = 33.0, times = 4) shouldBe true
        helpless.ratio shouldBe 2.0
        tell(helpless, fps = 60.0, times = 400) shouldBe false
        helpless.cut() shouldBe false
        helpless.ratio shouldBe 2.0
    }

    // where the live act does not adapt (2x and 4x oversampling, `?sharp`, `?soft`, a frozen show) it neither judges
    // nor tells of cuts; what is left to the sharpness itself is that a cut alone never steps up
    "a cut alone, with no stretch judged, never steps up" {
        val sharpness = twoStepsDown()
        val low = sharpness.ratio

        repeat(400) {
            sharpness.cut() shouldBe false
        }

        sharpness.ratio shouldBe low
    }

    "reset makes the wait the first again and forgets a step up being watched" {
        val sharpness = twoStepsDown()

        stretchesBeforeStepUp(sharpness)
        sharpness.judge(30.0) shouldBe true
        stretchesBeforeStepUp(sharpness)
        sharpness.reset() shouldBe true
        // no step up is watched any more: one slow stretch is no step
        sharpness.judge(30.0) shouldBe false
        sharpness.ratio shouldBe 2.0
        // (a fast stretch clears the count of slow ones)
        sharpness.judge(60.0) shouldBe false

        tell(sharpness, fps = 22.0, times = 4) shouldBe true
        tell(sharpness, fps = 30.0, times = 4) shouldBe true
        stretchesBeforeStepUp(sharpness) shouldBe Sharpness.CALM
    }

    "a rate that is no number says nothing: no calm, no slow stretch, no verdict on a step up" {
        val sharpness = twoStepsDown()
        val low = sharpness.ratio

        tell(sharpness, fps = Double.NaN, times = 400) shouldBe false
        sharpness.cut() shouldBe false
        sharpness.ratio shouldBe low

        // nor does it break a calm stretch
        tell(sharpness, fps = 60.0, times = Sharpness.CALM - 1) shouldBe false
        sharpness.judge(Double.NaN) shouldBe false
        sharpness.judge(60.0) shouldBe false
        sharpness.cut() shouldBe true

        // nor take a step up back down
        sharpness.judge(Double.NaN) shouldBe false
        sharpness.ratio shouldBe (2.0 * 0.84 plusOrMinus 1e-12)

        val fresh = Sharpness(full = 2.0)

        tell(fresh, fps = Double.NaN, times = 40) shouldBe false
        fresh.ratio shouldBe 2.0
    }
})
