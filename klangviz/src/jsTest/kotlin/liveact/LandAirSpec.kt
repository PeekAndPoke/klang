/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.AirPlace
import kotlin.math.cos
import kotlin.math.sin

/** The light in a land's air (KLANG-00575): what no still shows at once when a number is tuned. */
class LandAirSpec : StringSpec({

    "the shadow's picture holds all of the air: outside of it its edge would be smeared into false streaks" {
        for (place in AirPlace.ALL) {
            for (x in listOf(-place.wide, place.wide)) {
                for (y in listOf(0.0, place.top)) {
                    for (z in listOf(place.front, place.back)) {
                        // how high the corner lies as the light sees it
                        val up = y * cos(place.high) + z * sin(place.high)

                        withClue("${place.look}, corner $x, $y, $z: $x across, $up up") {
                            (x > -place.shadeX && x < place.shadeX) shouldBe true
                            (up > place.shadeFoot && up < place.shadeTop) shouldBe true
                        }
                    }
                }
            }
        }
    }
})
