/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.abs

private val BARS = (0..2800).map { it / 100.0 }

class FalconSpec : StringSpec({

    "it takes as long as the flight before her did without the falcon, and flies out as that one did" {
        Falcon.END shouldBe (Flight.END - Flight.OUT)
        Falcon.THERE shouldBe (Flight.THERE - Flight.OUT)

        for (bars in BARS.filter { it <= Falcon.THERE }) {
            Falcon.out(bars) shouldBe (Flight.share(FlightWay.OutAndBack, Flight.OUT + bars) plusOrMinus 1e-12)
        }
    }

    "it stays at the desk only shortly: two bars, not eight" {
        (Falcon.IN - Falcon.THERE) shouldBe 2.0
        Falcon.out(Falcon.THERE) shouldBe 1.0
        Falcon.toHand(Falcon.IN) shouldBe 0.0
    }

    "the steps come in their order: at the desk, the call, the way in, on the hand, off, the total" {
        listOf(0.0, Falcon.THERE, Falcon.CALL, Falcon.IN, Falcon.LANDS, Falcon.OFF, Falcon.END).zipWithNext().forEach { (a, b) ->
            (a < b) shouldBe true
        }

        Falcon.toHand(Falcon.LANDS) shouldBe 1.0
        Falcon.toHand((Falcon.IN + Falcon.LANDS) / 2) shouldBe (0.5 plusOrMinus 1e-12)
        Falcon.off(Falcon.OFF) shouldBe 0.0
        Falcon.off(Falcon.END) shouldBe 1.0
    }

    "her arm is down until the call, out before the camera leaves the desk, out while it sits, and down when it is back" {
        Falcon.arm(0.0) shouldBe 0.0
        Falcon.arm(Falcon.CALL) shouldBe 0.0
        Falcon.arm(Falcon.IN) shouldBe 1.0
        Falcon.arm(Falcon.LANDS) shouldBe 1.0
        Falcon.arm(Falcon.OFF) shouldBe 1.0
        Falcon.arm(Falcon.OFF + Falcon.ARM_DOWN) shouldBe 0.0
        Falcon.arm(Falcon.END) shouldBe 0.0
        Falcon.arm(Falcon.END + 5) shouldBe 0.0
        Falcon.arm(-1.0) shouldBe 0.0
        Falcon.arm(Double.NaN) shouldBe 0.0
    }

    "nothing jumps: the camera's ways and her arm go softly from one hundredth of a bar to the next" {
        for ((a, b) in BARS.zipWithNext()) {
            withClue("from bar $a to $b") {
                abs(Falcon.out(b) - Falcon.out(a)) shouldBeLessThan 0.003
                abs(Falcon.toHand(b) - Falcon.toHand(a)) shouldBeLessThan 0.004
                abs(Falcon.off(b) - Falcon.off(a)) shouldBeLessThan 0.006
                abs(Falcon.arm(b) - Falcon.arm(a)) shouldBeLessThan 0.012
            }
        }
    }
})
