/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.DOME
import io.peekandpoke.klang.viz.liveact.stage.DWARF
import io.peekandpoke.klang.viz.liveact.stage.RIB
import io.peekandpoke.klang.viz.liveact.stage.RIBS
import io.peekandpoke.klang.viz.liveact.theatre.Sky
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor

/** The dome in space: where the white dwarf stands among its ribs. */
class SpaceshipSpec : StringSpec({

    "the white dwarf stands as high as the moon, in a window: its disc and near glare clear of every rib" {
        val step = 2 * PI / RIBS
        // round as the dome's shader counts it for its ribs (from straight behind the stage)
        val round = atan2(DWARF.x, -DWARF.z)
        // how far round from the nearest rib's middle line (the ribs stand a step apart)
        val off = abs(round - step * floor(round / step + 0.5))
        // in metres on the dome at the dwarf's height, past the rib's own half width
        val free = off * DOME * cos(DWARF.height) - RIB

        DWARF.height shouldBe Sky.MOON.height
        // its disc is 0.034 radians across the middle: 5 m on the dome; and as much again of its glare
        free shouldBeGreaterThan 10.0
    }

    "the white dwarf stands in the window the moon stands in or beside: half a window from it at most" {
        val step = 2 * PI / RIBS
        val apart = abs(atan2(DWARF.x, DWARF.z) - atan2(Sky.MOON.x, Sky.MOON.z))

        apart shouldBeLessThan step / 2 + 1e-9
    }
})
