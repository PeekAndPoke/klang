/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.Riser
import kotlin.math.sqrt

/** The glow on the floor round the drummer's riser follows its six sides, soft, with rounded corners (2026-12-15). */
class RiserSpec : StringSpec({
    val r = Riser.RADIUS
    val d = Riser.DEPTH

    "the outline: 0 on each side and at each corner, below 0 inside, above 0 outside" {
        Riser.outlineDistance(x = r, z = 0.0) shouldBe (0.0 plusOrMinus 1e-9)
        Riser.outlineDistance(x = r / 2, z = d / 2) shouldBe (0.0 plusOrMinus 1e-9)
        Riser.outlineDistance(x = 0.0, z = d / 2) shouldBe (0.0 plusOrMinus 1e-9)
        Riser.outlineDistance(x = 3 * r / 4, z = d / 4) shouldBe (0.0 plusOrMinus 1e-9)
        Riser.outlineDistance(x = 0.0, z = 0.0) shouldBe (-d / 2 plusOrMinus 1e-9)
        Riser.outlineDistance(x = 0.0, z = d / 2 + 0.2) shouldBe (0.2 plusOrMinus 1e-9)
        Riser.outlineDistance(x = r + 0.2, z = 0.0) shouldBe (0.2 plusOrMinus 1e-9)
    }

    "the glow is as bright at the same distance outside every side and corner: soft, its corners rounded" {
        // the slanted side's outward way
        val n = sqrt((d / 2) * (d / 2) + (r / 2) * (r / 2))
        val ox = (d / 2) / n
        val oz = (r / 2) / n
        val out = 0.25
        val front = Riser.poolAt(x = 0.0, z = d / 2 + out)

        (front > 0.0) shouldBe true

        withClue("the slanted side") {
            Riser.poolAt(x = 3 * r / 4 + ox * out, z = d / 4 + oz * out) shouldBe (front plusOrMinus 1e-9)
        }
        withClue("the left corner, straight out") {
            Riser.poolAt(x = -(r + out), z = 0.0) shouldBe (front plusOrMinus 1e-9)
        }
        withClue("the back, mirrored") {
            Riser.poolAt(x = 0.0, z = -(d / 2 + out)) shouldBe (front plusOrMinus 1e-9)
        }
    }

    "brightest on the outline, gone far inside and beyond its reach, soft in between" {
        Riser.poolAt(x = 0.0, z = d / 2) shouldBe (1.0 plusOrMinus 1e-9)
        Riser.poolAt(x = 0.0, z = 0.0) shouldBe 0.0
        Riser.poolAt(x = 0.0, z = d / 2 + Riser.REACH + 0.01) shouldBe 0.0
        Riser.poolAt(x = 0.0, z = d / 2 - Riser.POOL_IN / 2) shouldBe (0.5 plusOrMinus 1e-9)

        var was = 1.0

        for (k in 1..20) {
            val now = Riser.poolAt(x = 0.0, z = d / 2 + Riser.REACH * k / 20)

            (now <= was) shouldBe true
            was = now
        }

        // a crisp edge on the polished floor: most of the light within a few centimetres of the outline, and the
        // reach itself no wider than a hand's breadth or two (the maintainer, 2026-12-16)
        (Riser.poolAt(x = 0.0, z = d / 2 + 0.1) < 0.3) shouldBe true
        Riser.poolAt(x = 0.0, z = d / 2 + 0.4) shouldBe 0.0

        // a round glow would be as bright at the corners' radius all round: here, at that radius, it is brightest at a
        // corner and faint before the flat front side, which lies much nearer the middle
        Riser.poolAt(x = r, z = 0.0) shouldBe (1.0 plusOrMinus 1e-9)
        (Riser.poolAt(x = 0.0, z = r) < 0.25) shouldBe true
        Riser.poolAt(x = Double.NaN, z = 0.0) shouldBe 0.0
    }
})
