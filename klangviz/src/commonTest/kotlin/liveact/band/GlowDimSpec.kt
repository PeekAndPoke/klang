/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class GlowDimSpec : StringSpec({

    "a glow set once is dimmed once, not again each frame" {
        val dim = GlowDim(own = 4.0)
        var holds = 4.0

        repeat(5) { holds = dim.pass(now = holds, level = 0.5) }

        holds shouldBe 2.0
    }

    "a glow set anew each frame takes the new value as its own" {
        val dim = GlowDim(own = 4.0)
        var holds = 4.0

        for (set in listOf(10.0, 11.0, 12.0)) {
            dim.pass(now = holds, level = 0.5)
            holds = dim.pass(now = set, level = 0.5)
        }

        holds shouldBe 6.0
        dim.own shouldBe 12.0
    }

    "a glow comes back to its own value when the level is up" {
        val dim = GlowDim(own = 4.0)
        var holds = 4.0

        for (level in listOf(0.0, 0.1, 0.4, 1.0)) {
            holds = dim.pass(now = holds, level = level)
        }

        holds shouldBe 4.0
    }
})
