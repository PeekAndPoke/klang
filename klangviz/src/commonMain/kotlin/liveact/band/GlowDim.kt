/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band

/**
 * One glow of the band, dimmed once a frame (the live act's BandGlow): it keeps its own value, [own], and is given
 * that value times the level. What the glow holds when the next pass comes says whether somebody set it in between:
 * the value the pass gave last means nobody did, so a glow set once is never dimmed twice; any other value was set
 * anew and is its own now.
 */
class GlowDim(own: Double) {

    /** The glow's own value, as it was last set by whoever sets it. */
    var own: Double = own
        private set

    /** The value this pass gave the glow last. */
    private var given: Double = own

    /** The value to give the glow that holds [now], at [level] (0 dark to 1). */
    fun pass(now: Double, level: Double): Double {
        if (now != given) {
            own = now
        }

        given = own * level

        return given
    }
}
