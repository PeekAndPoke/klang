/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe

class GroundLightSpec : StringSpec({

    "the ground before the fence is dark while the wall is closed, and again as the fog before the land stands thick" {
        GroundLight.through(open = 0.0, veil = 0.0) shouldBe 0.0
        // the wall opens from its top: near the ground it is still closed here
        GroundLight.through(open = 0.4, veil = 0.0) shouldBe 0.0
        GroundLight.through(open = 1.0, veil = 0.0) shouldBe 1.0
        GroundLight.through(open = 1.0, veil = 1.0) shouldBe 0.0
        GroundLight.through(open = 1.0, veil = 0.75) shouldBe (0.25 plusOrMinus 1e-12)
        GroundLight.through(open = 0.9, veil = 0.0) shouldBeGreaterThan GroundLight.through(open = 0.7, veil = 0.0)
    }

    "no number lets no light through" {
        GroundLight.through(open = Double.NaN, veil = 0.0) shouldBe 0.0
        GroundLight.through(open = 1.0, veil = Double.NaN) shouldBe 0.0
    }
})
