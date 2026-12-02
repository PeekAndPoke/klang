/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe

class GlowFlashSpec : StringSpec({

    "in the full glow a hit flashes, and is back to its own light within a few frames" {
        GlowFlash.boost(age = 0.0, share = 1.0) shouldBe GlowFlash.PEAK
        // one fall on: 1 + 4 / e
        GlowFlash.boost(age = GlowFlash.FALL, share = 1.0) shouldBe (2.471518 plusOrMinus 1e-6)
        // a fifth of a second on, the flash is all but gone
        GlowFlash.boost(age = 0.2, share = 1.0) - 1.0 shouldBeLessThan 0.25
    }

    "out of the glow nothing changes; between, the flash grows with how dark the stage has gone" {
        GlowFlash.boost(age = 0.0, share = 0.0) shouldBe 1.0
        GlowFlash.boost(age = 0.0, share = 0.5) shouldBe 1.0 + 0.5 * (GlowFlash.PEAK - 1.0)
        // a share past the full glow is the full glow
        GlowFlash.boost(age = 0.0, share = 3.0) shouldBe GlowFlash.PEAK
    }

    "before the hit, and for an age or a share of no number, there is no flash" {
        GlowFlash.boost(age = -0.01, share = 1.0) shouldBe 1.0
        GlowFlash.boost(age = Double.NaN, share = 1.0) shouldBe 1.0
        GlowFlash.boost(age = 0.0, share = Double.NaN) shouldBe 1.0
    }
})
