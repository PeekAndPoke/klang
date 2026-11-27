/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset

/** The preset a word names (the path's `/dev/hands/fist`, any case, [Nav.devHandsIn]); null for none or another word. */
fun handsPreset(word: String?): HandPreset? =
    HandPreset.entries.firstOrNull { it.name.equals(word, ignoreCase = true) }
