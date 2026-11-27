/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset

class HandsHelpersSpec : StringSpec({

    "a preset's name starts both hands in it, in any case; another word or none starts in none" {
        handsPreset("fist") shouldBe HandPreset.Fist
        handsPreset("Valves") shouldBe HandPreset.Valves
        handsPreset("claw") shouldBe null
        handsPreset("") shouldBe null
        handsPreset(null) shouldBe null
    }
})
