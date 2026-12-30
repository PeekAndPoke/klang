/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.Ruins

/** The ruins' fireflies: where they keep. No spec runs the shaders that move them. */
class RuinsSpec : StringSpec({

    "the fireflies keep over the meadow far behind the fence, never in the ground, however far they wander" {
        Ruins.FLIES.size shouldBe Ruins.FLY_COUNT

        Ruins.FLIES.forEach { fly ->
            // the surface behind the fence stands at some -10.5 m; they keep well away from it
            (fly.z + Ruins.FLY_WANDER) shouldBeLessThan -35.0
            (fly.y - Ruins.FLY_WANDER_UP) shouldBeGreaterThan 0.1
        }
    }

    "they are spread, not in a heap: each third of the meadow has its share" {
        val thirds = Ruins.FLIES.groupBy { ((it.x + 40.0) / 80.0 * 3).toInt().coerceIn(0, 2) }

        (0..2).forEach { third -> thirds.getValue(third).size.toDouble() shouldBeGreaterThan 4.0 }
    }
})
