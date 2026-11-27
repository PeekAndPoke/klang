/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset

/**
 * The address's switch for the hands' page (`?hands`, [HandsPage], KLANG-00495): the page opens on it in place of the
 * start screen. A preset's name as its value (`?hands=fist`) starts both hands in that preset.
 */
const val HANDS = "hands"

/** Whether the address opens the hands' page ([HANDS]). */
fun showsHands(query: String): Boolean = handsPart(query) != null

/** The preset the address starts the hands' page in (`?hands=fist`, any case); null for none or another word. */
fun handsPreset(query: String): HandPreset? {
    val word = handsPart(query)?.substringAfter("=", missingDelimiterValue = "") ?: return null

    return HandPreset.entries.firstOrNull { it.name.equals(word, ignoreCase = true) }
}

/** The address's part that names [HANDS] (`hands` or `hands=...`); null where there is none. */
private fun handsPart(query: String): String? =
    query.removePrefix("?").split("&").firstOrNull { it.substringBefore("=") == HANDS }
