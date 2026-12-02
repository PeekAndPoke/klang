/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments

import kotlin.math.exp

/**
 * The flash of a hit where the stage has gone dark for the glow (`WorldLook.Glow`, KLANG-00502; the maintainer,
 * 2026-12-02: "In the glow world the instruments highlights need to really flash"): every instrument's light at a hit
 * (a string, a marimba bar, the kick and the snare, the trumpet's bell) flares [PEAK] times as bright and falls back
 * to its own light within a few frames ([FALL]). Out of the glow nothing changes; between, the flash grows with how
 * dark the stage has gone.
 */
object GlowFlash {
    /** How many times as bright as its own light a hit is at its moment, in the full glow. */
    const val PEAK = 5.0

    /** How quickly the flash falls back to the instrument's own light, in seconds to 1/e: some four frames. */
    const val FALL = 0.07

    /**
     * The factor on an instrument's light [age] seconds after a hit, where the stage has gone dark for the glow by
     * [share] (0 to 1): 1 out of the glow, before the hit and long after it, [PEAK] at the hit in the full glow.
     * NaN-guard: an age or a share of no number is no flash.
     */
    fun boost(age: Double, share: Double): Double {
        // NaN-guard: no time, a time before the hit, or no share is no flash
        if (!(age >= 0.0) || !(share > 0.0)) {
            return 1.0
        }

        return 1.0 + share.coerceAtMost(1.0) * (PEAK - 1.0) * exp(-age / FALL)
    }
}
