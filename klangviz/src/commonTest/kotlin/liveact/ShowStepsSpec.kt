/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe

class ShowStepsSpec : StringSpec({

    "the first frame settles, wherever the show's time stands" {
        listOf(-15.0, 0.0, 62.1).forEach { t ->
            ShowSteps().next(t) shouldBe ShowStep(t = t, dt = 0.0, settle = true, first = true)
        }
    }

    "a show whose time stands steps by nothing, and does not settle after its first frame" {
        val steps = ShowSteps()

        steps.next(62.1)
        steps.next(62.1) shouldBe ShowStep(t = 62.1, dt = 0.0, settle = false)
        steps.next(62.1) shouldBe ShowStep(t = 62.1, dt = 0.0, settle = false)
    }

    "an ordinary frame steps by the show's time since the one before" {
        val steps = ShowSteps()

        steps.next(10.0)

        val step = steps.next(10.016)

        step.settle shouldBe false
        step.dt shouldBe (0.016 plusOrMinus 1e-12)
        steps.next(10.05).dt shouldBe (0.034 plusOrMinus 1e-12)
    }

    "a slow frame below a jump steps, but no further than the longest step: a hitch of two seconds eases on" {
        val steps = ShowSteps()

        steps.next(10.0)
        steps.next(10.5) shouldBe ShowStep(t = 10.5, dt = ShowSteps.LONGEST, settle = false)
        steps.next(12.5) shouldBe ShowStep(t = 12.5, dt = ShowSteps.LONGEST, settle = false)
    }

    "a time that went back settles, and the frames after it step from there" {
        val steps = ShowSteps()

        steps.next(30.0)
        steps.next(30.1)
        steps.next(20.1) shouldBe ShowStep(t = 20.1, dt = 0.0, settle = true)
        steps.next(20.2).dt shouldBe (0.1 plusOrMinus 1e-12)
    }

    "a jump ahead settles: ten seconds by the arrow key, or a page that was hidden" {
        val steps = ShowSteps()

        steps.next(30.0)
        steps.next(40.0) shouldBe ShowStep(t = 40.0, dt = 0.0, settle = true)
        steps.next(45.0) shouldBe ShowStep(t = 45.0, dt = 0.0, settle = true)
        steps.next(45.01).settle shouldBe false
    }

    "a time of no number, or at no end, stands and is forgotten: the next frame steps from the last real one" {
        val steps = ShowSteps()

        steps.next(5.0)

        listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY).forEach { none ->
            val step = steps.next(none)

            step.dt shouldBe 0.0
            step.settle shouldBe false
        }

        val after = steps.next(5.1)

        after.settle shouldBe false
        after.dt shouldBe (0.1 plusOrMinus 1e-12)

        // and before any real time, the first real one still settles
        val fresh = ShowSteps()

        fresh.next(Double.NaN).settle shouldBe false
        fresh.next(3.0) shouldBe ShowStep(t = 3.0, dt = 0.0, settle = true, first = true)
    }

    "a small step back (a grown output latency) steps by nothing and does not settle; the next steps from the later time" {
        val steps = ShowSteps()

        steps.next(30.0)
        steps.next(30.4)
        // back by 200 ms (a Bluetooth device attached): nothing moves, no settle
        steps.next(30.2) shouldBe ShowStep(t = 30.2, dt = 0.0, settle = false)
        // and the next frame steps from the later time
        steps.next(30.42).dt shouldBe (0.02 plusOrMinus 1e-12)
        // back by ten seconds (the left arrow): a jump back
        steps.next(20.42).settle shouldBe true
    }

    "a change by hand settles the next frame where the clock stands, and is forgotten after one frame" {
        val steps = ShowSteps()

        steps.next(t = 62.1, stands = true)
        steps.next(t = 62.1, stands = true).settle shouldBe false

        // frozen, paused, waiting: the change shows at once, as a jump would put it (not the first frame)
        steps.changedByHand()
        steps.next(t = 62.1, stands = true) shouldBe ShowStep(t = 62.1, dt = 0.0, settle = true)
        steps.next(t = 62.1, stands = true).settle shouldBe false
    }

    "a change by hand while the time runs eases: no settle, also where the time did not move since the frame before" {
        val steps = ShowSteps()

        steps.next(t = 10.0)
        steps.changedByHand()
        steps.next(t = 10.0) shouldBe ShowStep(t = 10.0, dt = 0.0, settle = false)

        // made while the time ran, it is gone: a frame that stands later does not settle for it
        steps.next(t = 10.0, stands = true).settle shouldBe false
    }
})
