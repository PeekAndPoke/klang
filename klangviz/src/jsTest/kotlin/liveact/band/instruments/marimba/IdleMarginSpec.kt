/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.skills.CrossedMallets

class IdleMarginSpec : StringSpec({

    "after a phrase the margin keeps clear of the slower way down out of the crossed pose" {
        // at 240 beats a minute: before a phrase 3.0 + 1.5 + 1.2 = 5.7 s; after it 2.6 + 1.5 + 2.4 = 6.5 s; and 1 s more
        val margin = MarimbaPlayer.idleMargin(bpm = 240.0, skills = listOf(CrossedMallets(hold = 1.5, move = 1.2, lower = 2.4)))

        margin shouldBe (7.5 plusOrMinus 1e-9)
    }

    "before a phrase the way into the pose counts" {
        // at 240 beats a minute with a slow way in: before 3.0 + 1.5 + 2.4 = 6.9 s; after 2.6 + 1.5 + 1.2 = 5.3 s
        val margin = MarimbaPlayer.idleMargin(bpm = 240.0, skills = listOf(CrossedMallets(hold = 1.5, move = 2.4, lower = 1.2)))

        margin shouldBe (7.9 plusOrMinus 1e-9)
    }
})
