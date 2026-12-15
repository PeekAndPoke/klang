/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe

class VistaNoiseSpec : StringSpec({

    "the random number follows the shaders' sin hash law, in doubles" {
        // fract(sin(x * 127.1 + y * 311.7) * 43758.5453), worked out by hand
        VistaNoise.hash(0.0, 0.0) shouldBe 0.0
        VistaNoise.hash(1.0, 0.0) shouldBe (0.325611427 plusOrMinus 1e-6)
        VistaNoise.hash(0.0, 1.0) shouldBe (0.819311730 plusOrMinus 1e-6)
        VistaNoise.hash(3.0, 7.0) shouldBe (0.372685308 plusOrMinus 1e-6)
    }
})
