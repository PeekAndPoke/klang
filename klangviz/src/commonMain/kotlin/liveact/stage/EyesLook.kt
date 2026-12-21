/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches

/**
 * Where Sirene's eyes glow besides her face while the front lamp throws the band's shadows (`?eyes=shadow`, [Switch.Eyes]); [word] is
 * its name in the address and in the line at the top.
 * - [Face]: in her face only, as she was made.
 * - [Shadow] (KLANG-00478, to be judged by eye; the maintainer, 2026-11-19: "when the front light is on Sirene eyes
 *   move to the shadow"): while the front lamp is on, eyes glow in the head of her shadow too, on the wall or on
 *   the surface behind the fence; her face keeps its own (the maintainer, 2026-12-21: "Sirene must always keep her
 *   real eyes").
 */
enum class EyesLook(val word: String) {
    Face("face"),
    Shadow("shadow");

    companion object {
        /** Where the address asks for her eyes: `?eyes=shadow` [Shadow]; any other value, or none, [Face]. */
        fun of(switches: Switches): EyesLook = entries.firstOrNull { it.word == switches[Switch.Eyes] } ?: Face
    }
}
