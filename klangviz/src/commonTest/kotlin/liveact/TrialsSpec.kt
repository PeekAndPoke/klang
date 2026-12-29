/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.BandTrials
import io.peekandpoke.klang.viz.liveact.camera.CameraTrials
import io.peekandpoke.klang.viz.liveact.lights.LightTrials

// The expectations are the switches' KDoc in Switch.kt, written out (KLANG-00547); the three parts' own defaults are
// pinned as literals by their own specs (CameraTrialsSpec, LightTrialsSpec, BandTrialsSpec).
class TrialsSpec : StringSpec({

    "without a switch, nothing is left out or held: the drift's round 240 s" {
        Trials.of(Switches.parse("")) shouldBe Trials(
            camera = CameraTrials(),
            lights = LightTrials(),
            band = BandTrials(),
            noHud = false,
            noSky = false,
            sharp = false,
            soft = false,
            drift = 240.0,
        )
    }

    "each switch as it is given" {
        for ((query, expected) in listOf(
            "?nohud" to Trials(noHud = true),
            "?nosky" to Trials(noSky = true),
            "?crowd=eyes" to Trials(crowdEyes = true),
            "?crowd=lights" to Trials(),
            "?sharp" to Trials(sharp = true),
            "?soft" to Trials(soft = true),
            "?sharp&soft" to Trials(sharp = true, soft = true),
            "?drift=30" to Trials(drift = 30.0),
        )) {
            Trials.of(Switches.parse(query)) shouldBe expected
        }
    }

    "a drift of no number, or of no number above 1 s, is 240 s" {
        for (query in listOf("?drift", "?drift=slow", "?drift=0.5", "?drift=NaN", "?drift=Infinity")) {
            Trials.of(Switches.parse(query)).drift shouldBe 240.0
        }
    }

    "the parts' own are read by their own" {
        val trials = Trials.of(Switches.parse("?still&front=1&snakes"))

        trials.camera.still shouldBe true
        trials.lights.front shouldBe 1.0
        trials.band.snakes shouldBe true
        trials.noHud shouldBe false
    }
})
