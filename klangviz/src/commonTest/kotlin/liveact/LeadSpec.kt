/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe

class LeadSpec : StringSpec({

    "a lead plays the seconds before the frozen time in frames of a fixed length, and stands there" {
        val lead = Lead(seconds = 2.0, fps = 4.0)

        lead.timeAt(frame = 0, to = 120.0) shouldBe (118.0 plusOrMinus 1e-12)
        lead.timeAt(frame = 1, to = 120.0) shouldBe (118.25 plusOrMinus 1e-12)
        lead.timeAt(frame = 7, to = 120.0) shouldBe (119.75 plusOrMinus 1e-12)
        lead.timeAt(frame = 8, to = 120.0) shouldBe (120.0 plusOrMinus 1e-12)
        lead.timeAt(frame = 500, to = 120.0) shouldBe (120.0 plusOrMinus 1e-12)

        lead.done(frame = 7) shouldBe false
        lead.done(frame = 8) shouldBe true
    }

    "two leads of the same seconds come to the same time, whatever their frames a second" {
        val slow = Lead(seconds = 4.0, fps = 30.0)
        val fast = Lead(seconds = 4.0, fps = 120.0)

        slow.timeAt(frame = 0, to = 62.1) shouldBe (58.1 plusOrMinus 1e-12)
        fast.timeAt(frame = 0, to = 62.1) shouldBe (58.1 plusOrMinus 1e-12)
        slow.timeAt(frame = 120, to = 62.1) shouldBe (62.1 plusOrMinus 1e-12)
        fast.timeAt(frame = 480, to = 62.1) shouldBe (62.1 plusOrMinus 1e-12)
        fast.done(frame = 120) shouldBe false
    }

    "what the address says: seconds and frames a second, or no lead at all" {
        Lead.parse("4,30")?.let { it.seconds to it.fps } shouldBe (4.0 to 30.0)
        Lead.parse(null) shouldBe null
        Lead.parse("4") shouldBe null
        Lead.parse("4,0") shouldBe null
        Lead.parse("-1,30") shouldBe null
        Lead.parse("a,b") shouldBe null
        Lead.parse("NaN,30") shouldBe null
        Lead.parse("Infinity,30") shouldBe null
        Lead.parse("6,Infinity") shouldBe null
        Lead.parse("4,x,30") shouldBe null
        Lead.parse("6,30,30") shouldBe null
    }
})
