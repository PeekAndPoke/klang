/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe

class SwitchSpec : StringSpec({

    "no two switches share a key" {
        Switch.entries.groupBy { it.key }.filterValues { it.size > 1 }.keys.shouldBeEmpty()
    }

    "every key is lower case letters and digits only" {
        Switch.entries.map { it.key }.filterNot { it.matches(Regex("[a-z0-9]+")) }.shouldBeEmpty()
    }

    // The keys are in page addresses the maintainer and the test plans use: a renamed or dropped switch is noticed here.
    "the keys are the ones the addresses use" {
        Switch.entries.map { it.key } shouldBe listOf(
            "seed", "t", "lead", "test", "meet", "clock",
            "bench", "nohud", "quality", "oversample", "sharp", "soft", "shadows", "reflections",
            "still", "move", "view", "cam", "at", "head", "from", "down", "far", "outline", "shadowsonly",
            "warm", "snakes", "nosnakes", "straight", "eyes", "skin", "fibres",
            "rig", "fcolor", "front", "nostrobe",
            "nosky", "fog", "stage", "floor", "haze", "world", "ghosts", "drift", "opening",
            "underworld", "around", "theatre", "crowd", "vista",
            "look",
        )
    }

    "a switch is read by its key" {
        val switches = Switches.parse("?nosky&straight=0.4&view=stadium")

        switches.has(Switch.NoSky) shouldBe true
        switches.has(Switch.Snakes) shouldBe false
        switches.double(Switch.Straight) shouldBe 0.4
        switches[Switch.View] shouldBe "stadium"
        switches[Switch.Time] shouldBe null
    }

    // The router writes a comma as %2C when it carries the switches to the show's page (2026-12-11): the free camera
    // went black there, as `cam=0%2C1.7%2C9` read as no numbers.
    "escaped values are decoded" {
        val switches = Switches.parse("?cam=0%2C1.7%2C9&at=0%2c2.5%2C-10&view=st%C3%BChle")

        switches.triple(Switch.Cam) shouldBe Triple(0.0, 1.7, 9.0)
        switches.triple(Switch.At) shouldBe Triple(0.0, 2.5, -10.0)
        switches[Switch.View] shouldBe "st\u00fchle"
    }

    "a broken escape is kept as written" {
        Switches.decoded("50%") shouldBe "50%"
        Switches.decoded("%2") shouldBe "%2"
        Switches.decoded("%zz1") shouldBe "%zz1"
        Switches.decoded("%-1") shouldBe "%-1"
        Switches.decoded("a%2Cb%") shouldBe "a,b%"
    }
})
