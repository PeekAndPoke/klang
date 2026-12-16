/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Switches

// The expectations are the switches' KDoc in Switch.kt, written out (KLANG-00547).
class CameraTrialsSpec : StringSpec({

    "without a switch: the choreography, no fixed camera, a head seen from the side, 1.2 m off" {
        CameraTrials.of(Switches.parse("")) shouldBe CameraTrials(
            still = false,
            move = null,
            view = "front",
            cam = null,
            at = "0,1,0",
            head = null,
            from = "side",
            down = 0.0,
            far = 1.2,
            outline = false,
            shadowsOnly = false,
        )
    }

    "each switch as it is given" {
        val query = "?still&move=circle&view=side&cam=1.2,1.7,2.6&at=1.7,0.95,0.4&head=sirene&from=front&down=0.3&far=1.8" +
            "&outline&shadowsonly"

        CameraTrials.of(Switches.parse(query)) shouldBe CameraTrials(
            still = true,
            move = "circle",
            view = "side",
            cam = "1.2,1.7,2.6",
            at = "1.7,0.95,0.4",
            head = "sirene",
            from = "front",
            down = 0.3,
            far = 1.8,
            outline = true,
            shadowsOnly = true,
        )
    }

    "an empty view, at or from is as none; a down or far of no number is as none" {
        CameraTrials.of(Switches.parse("?view=&at=&from=&down=deep&far=near")) shouldBe CameraTrials()
        CameraTrials.of(Switches.parse("?view&at&from")) shouldBe CameraTrials()
    }

    "the words stay words: the view makes of them what it did of the switches" {
        // an empty move leaves the choice to the show, another name gives looks: the view's forcedKind says so
        CameraTrials.of(Switches.parse("?move=")).move shouldBe ""
        CameraTrials.of(Switches.parse("?move=spiral")).move shouldBe "spiral"
        // a head named by no player still asks for the inspection light; a side named by none stops the show at the frame
        CameraTrials.of(Switches.parse("?head")).head shouldBe ""
        CameraTrials.of(Switches.parse("?from=above")).from shouldBe "above"
        // a camera given no numbers is still held
        CameraTrials.of(Switches.parse("?cam")).cam shouldBe ""
        CameraTrials.of(Switches.parse("?view=nobody")).view shouldBe "nobody"
    }
})
