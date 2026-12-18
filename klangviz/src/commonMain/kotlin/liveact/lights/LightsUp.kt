/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.peekandpoke.klang.viz.liveact.Switch

/**
 * How the stage's light comes up in a show that opens (`?opening=ember`, [Switch.Opening]; the maintainer,
 * 2026-11-20: "I would only do the lights and start from pitch black", "Do the initial fade in of the stage over 10
 * seconds please", "Guys can already walk in"; 2026-12-12: twenty seconds, slowly, then fifteen: "too long"): the
 * house level, from 0 (pitch black) when the walk-in begins to 1 after [SECONDS], eased at both ends and squared, so
 * the first seconds stay dark and most of the rise comes in the second half (the eye reads light by ratios: a quarter
 * of it looks half up), without the flash of lamps switched on that a show without an opening has. The walk-in goes
 * on meanwhile, and the song may begin before the light is fully up.
 *
 * The seconds since the walk-in began are the show's time since then (KLANG-00542): the light stands while the show
 * stands, and a show seen from any moment of the walk-in has the light of that moment. (Until 2026-12-17 they were
 * counted frame by frame, at most a quarter of a second each, so a frame that held the page did not eat the rise; the
 * walk-in itself goes by the show's time, and the light now goes with it.)
 */
object LightsUp {

    /**
     * How long the light takes to come up from pitch black, in seconds (10 until 2026-12-12: "too sudden"; then 20:
     * "too long ... make it 15 seconds please").
     */
    const val SECONDS = 15.0

    /** The house level [since] seconds after the walk-in began, 0 to 1; a time below 0, or no number, is 0. */
    fun level(since: Double): Double {
        // NaN-guard: no time is the beginning, pitch black
        val along = if (since != since) 0.0 else (since / SECONDS).coerceIn(0.0, 1.0)

        val eased = along * along * (3 - 2 * along)

        return eased * eased
    }
}
