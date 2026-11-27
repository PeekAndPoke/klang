/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset

class HandsHelpersSpec : StringSpec({

    "hands in the address opens the hands' page, with or without a value" {
        showsHands("?hands") shouldBe true
        showsHands("?dev&hands=fist") shouldBe true
        showsHands("?handsome") shouldBe false
        showsHands("?seed=3") shouldBe false
        showsHands("") shouldBe false
    }

    "a preset's name as its value starts both hands in it, in any case; another word starts in none" {
        handsPreset("?hands=fist") shouldBe HandPreset.Fist
        handsPreset("?hands=Valves&dev") shouldBe HandPreset.Valves
        handsPreset("?hands") shouldBe null
        handsPreset("?hands=claw") shouldBe null
        handsPreset("?fist") shouldBe null
    }

    "hands is the app's own switch: it is not handed on to the live act" {
        showSwitches(query = "?hands&seed=3", strobe = true) shouldBe showSwitches(query = "?seed=3", strobe = true)
    }
})
