/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches

/**
 * The band's tools for trials, as the address asks (KLANG-00547; each switch's entry in [Switch] says what it does):
 * read once, handed to the band and to what warms the eyes.
 *
 * [warm]: everyone's eyes held at that warmth (`?warm=1`), 0 to 1, null where the playing decides (also for what is
 * no number, or no finite one). [snakes]: Medusa's snakes drawn as well (`?snakes`). [noSnakes]: none at all, not
 * even in her shadow (`?nosnakes`). [straight]: the string players held straightened up by that share
 * (`?straight=1`), 0 to 1, null where they straighten now and then (also for what is no number). [fibres]: how strongly
 * the muscles' fibres show in the lacquered suits (`?fibres=0.5`), 0 (none) to 2, 0.5 without it and for what is no number.
 */
data class BandTrials(
    val warm: Double? = null,
    val snakes: Boolean = false,
    val noSnakes: Boolean = false,
    val straight: Double? = null,
    val fibres: Double = 0.5,
) {
    companion object {
        /** The band's tools for trials the address's [switches] ask for. */
        fun of(switches: Switches): BandTrials = BandTrials(
            warm = switches.double(Switch.Warm)?.takeIf { it.isFinite() }?.coerceIn(0.0, 1.0),
            snakes = switches.has(Switch.Snakes),
            noSnakes = switches.has(Switch.NoSnakes),
            straight = switches.double(Switch.Straight)?.coerceIn(0.0, 1.0),
            fibres = switches.double(Switch.Fibres)?.takeIf { it.isFinite() }?.coerceIn(0.0, 2.0) ?: 0.5,
        )
    }
}
