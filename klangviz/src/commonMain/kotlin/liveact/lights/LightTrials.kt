/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches

/**
 * The lamps' tools for trials, as the address asks (KLANG-00547; each switch's entry in [Switch] says what it does):
 * read once, handed to the light plan ([LightPlan]).
 *
 * [rig]: the back lamps' rig held all through (`?rig=inner`), null where the show decides (also for a name that is
 * no rig's). [frontColor]: the front lamp's colour (`?fcolor=ff8800`), null where the show decides; what is no
 * hexadecimal number is black, 0 (as `parseInt(..., 16)` in the prototype). [front]: the front lamp held at that
 * level (`?front=1`), null where the show decides; what is no number (`?front`) is no number (NaN), as in the
 * prototype. [noStrobe]: the front lamp never strobes (`?nostrobe`).
 */
data class LightTrials(
    val rig: BackRig? = null,
    val frontColor: Int? = null,
    val front: Double? = null,
    val noStrobe: Boolean = false,
) {
    companion object {
        /** The lamps' tools for trials the address's [switches] ask for. */
        fun of(switches: Switches): LightTrials = LightTrials(
            rig = switches[Switch.Rig]?.let { name -> BackRig.entries.firstOrNull { it.name.lowercase() == name } },
            frontColor = switches[Switch.FrontColor]?.let { it.toIntOrNull(16) ?: 0 },
            front = if (switches.has(Switch.Front)) switches.double(Switch.Front) ?: Double.NaN else null,
            noStrobe = switches.has(Switch.NoStrobe),
        )
    }
}
