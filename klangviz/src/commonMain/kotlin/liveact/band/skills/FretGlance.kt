/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.skills

import io.peekandpoke.klang.viz.liveact.triggers.ChanceInSlots

/**
 * A look at the own fretting hand, now and then, while there is a lot to play (the maintainer, 2026-12-31: "looking at the
 * fretting hand sometimes"). No [TimedSkill]: where the hand is, only the pose itself knows, so a string player's pose
 * turns the head (see `StringPlayer`); any look the member takes at something else goes first.
 */
data class FretGlance(override val timing: ChanceInSlots) : ChanceSkill {
    override val rolls: Double get() = 17000.0
}
