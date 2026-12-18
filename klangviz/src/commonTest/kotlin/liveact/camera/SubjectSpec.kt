/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.measures.Placement

class SubjectSpec : StringSpec({

    "the camera's looks at one who stands go by their seat: the drummer's the kit's, the marimba player's the marimba's" {
        // the kit's first look is over the kick drum, the marimba's down on the bars: told apart by where each stands
        val overTheKick = Placement(pos = Triple(1.2, 1.0, 3.1), at = Triple(0.0, 0.95, 0.4), fov = 40.0)
        val downOnTheBars = Placement(pos = Triple(0.2, 2.2, 2.3), at = Triple(0.0, 0.90, 0.5), fov = 42.0)

        looksOf(player = Player.Wucht, kit = Player.Wucht, marimba = Player.Rune).first() shouldBe overTheKick
        looksOf(player = Player.Rune, kit = Player.Wucht, marimba = Player.Rune).first() shouldBe downOnTheBars
        // whoever sits there, not who they are
        looksOf(player = Player.Klaue, kit = Player.Klaue, marimba = Player.Wucht).first() shouldBe overTheKick
        looksOf(player = Player.Wucht, kit = Player.Klaue, marimba = Player.Wucht).first() shouldBe downOnTheBars
    }

    "one with neither seat is looked at as anyone who stands, the marimba player too where no marimba is played" {
        looksOf(player = Player.Klaue, kit = Player.Wucht, marimba = Player.Rune) shouldBe STANDING_LOOKS
        looksOf(player = Player.Rune, kit = Player.Wucht, marimba = null) shouldBe STANDING_LOOKS
    }
})
