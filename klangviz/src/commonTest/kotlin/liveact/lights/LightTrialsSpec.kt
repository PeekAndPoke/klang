/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Switches

// The expectations are the switches' KDoc in Switch.kt, written out (KLANG-00547).
class LightTrialsSpec : StringSpec({

    "without a switch, the show decides the rig, the front lamp's colour and level, and it strobes" {
        LightTrials.of(Switches.parse("")) shouldBe LightTrials(rig = null, frontColor = null, front = null, noStrobe = false)
    }

    "each switch as it is given" {
        LightTrials.of(Switches.parse("?rig=inner&fcolor=ff8800&front=1&nostrobe")) shouldBe
            LightTrials(rig = BackRig.INNER, frontColor = 0xff8800, front = 1.0, noStrobe = true)
        LightTrials.of(Switches.parse("?rig=outer")).rig shouldBe BackRig.OUTER
        LightTrials.of(Switches.parse("?rig=all")).rig shouldBe BackRig.ALL
        LightTrials.of(Switches.parse("?front=0")) shouldBe LightTrials(front = 0.0)
        LightTrials.of(Switches.parse("?nostrobe")) shouldBe LightTrials(noStrobe = true)
    }

    "a rig that names none leaves it to the show; a colour of no such number is black; a level of no number is NaN" {
        LightTrials.of(Switches.parse("?rig=none")).rig shouldBe null
        LightTrials.of(Switches.parse("?rig=INNER")).rig shouldBe null
        LightTrials.of(Switches.parse("?fcolor=orange")).frontColor shouldBe 0
        LightTrials.of(Switches.parse("?fcolor")).frontColor shouldBe 0
        LightTrials.of(Switches.parse("?front")).front?.isNaN() shouldBe true
        LightTrials.of(Switches.parse("?front=full")).front?.isNaN() shouldBe true
    }
})
