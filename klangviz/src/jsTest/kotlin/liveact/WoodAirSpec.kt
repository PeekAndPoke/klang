/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.WoodAir
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin

/** The light in the dead wood's air (KLANG-00575): what no still shows at once when a number is tuned. */
class WoodAirSpec : StringSpec({

    "the shadow's picture holds all of the air: outside of it its edge would be smeared into false streaks" {
        val high = atan(WoodAir.SLOPE)

        for (x in listOf(-WoodAir.WIDE, WoodAir.WIDE)) {
            for (y in listOf(0.0, WoodAir.TOP)) {
                for (z in listOf(WoodAir.FRONT, WoodAir.BACK)) {
                    // how high the corner lies as the light sees it
                    val up = y * cos(high) + z * sin(high)

                    withClue("corner $x, $y, $z: $x across, $up up") {
                        (x > -WoodAir.SHADE_X && x < WoodAir.SHADE_X) shouldBe true
                        (up > WoodAir.SHADE_FOOT && up < WoodAir.SHADE_TOP) shouldBe true
                    }
                }
            }
        }
    }
})
