/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import kotlin.math.hypot

/** The ocean's gulls (KLANG-00528): where the ones that dive go in. */
class SeaGullsSpec : StringSpec({

    val diving = SeaGulls.ALL.filter { it.dives > 0.0 }

    "a gull that dives goes into open water: past the shore all the way round its ring, and into no rock" {
        diving.shouldNotBeEmpty()

        // (the shore's ground is under water from some 260 m out: Ocean.SHORE_R)
        diving.filter { hypot(it.x, it.z) - it.r < 260.0 }.shouldBeEmpty()

        diving.flatMap { gull -> SeaRocks.ALL.map { rock -> gull to rock } }
            .filter { (gull, rock) ->
                val apart = hypot(gull.x - rock.x, gull.z - rock.z)

                // (it passes the rock's reach somewhere on its ring)
                apart - gull.r < hypot(rock.wide, rock.deep) && gull.r - apart < hypot(rock.wide, rock.deep)
            }
            .shouldBeEmpty()
    }

    "a dive is over before the next one is due" {
        // (the shader starts the next by the clock alone, wherever the gull is then)
        diving.filter { it.dives <= SeaGulls.FALLS + SeaGulls.UNDER + SeaGulls.RISES }.shouldBeEmpty()
    }
})
