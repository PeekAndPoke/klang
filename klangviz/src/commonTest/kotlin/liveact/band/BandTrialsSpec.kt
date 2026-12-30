/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Switches

// The expectations are the switches' KDoc in Switch.kt, written out (KLANG-00547).
class BandTrialsSpec : StringSpec({

    "without a switch, the playing warms the eyes, the snakes are in her shadow only, the players straighten now and then" {
        BandTrials.of(Switches.parse("")) shouldBe BandTrials(warm = null, snakes = false, noSnakes = false, straight = null)
    }

    "each switch as it is given" {
        BandTrials.of(Switches.parse("?warm=1&snakes&nosnakes&straight=1")) shouldBe
            BandTrials(warm = 1.0, snakes = true, noSnakes = true, straight = 1.0)
        BandTrials.of(Switches.parse("?warm=0&straight=0.5")) shouldBe BandTrials(warm = 0.0, straight = 0.5)
    }

    "the warmth and the straightening from 0 to 1" {
        BandTrials.of(Switches.parse("?warm=3&straight=-2")) shouldBe BandTrials(warm = 1.0, straight = 0.0)
        BandTrials.of(Switches.parse("?warm=-1&straight=7")) shouldBe BandTrials(warm = 0.0, straight = 1.0)
    }

    "what is no number leaves the eyes to the playing and the straightening to now and then" {
        BandTrials.of(Switches.parse("?warm&straight")) shouldBe BandTrials()
        BandTrials.of(Switches.parse("?warm=hot&straight=up")) shouldBe BandTrials()
        BandTrials.of(Switches.parse("?warm=Infinity")).warm shouldBe null
    }

    "the fibres from 0 (none) to 2, half strong without a number" {
        listOf("?fibres=0" to 0.0, "?fibres=1" to 1.0, "?fibres=9" to 2.0, "?fibres=-1" to 0.0,
            "?fibres=x" to 0.5, "?fibres=NaN" to 0.5, "" to 0.5)
            .forEach { (address, strength) -> BandTrials.of(Switches.parse(address)).fibres shouldBe strength }
    }
})
