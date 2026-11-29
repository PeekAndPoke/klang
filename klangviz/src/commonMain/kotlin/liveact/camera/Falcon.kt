/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.smooth
import io.peekandpoke.klang.viz.liveact.smoother

// The falcon (KLANG-00483; the maintainer, 2026-11-24: "extend her left arm and the camera will fly in until it sits
// on her hand like a falcon returning to his master", and 2026-11-29: "when the camera flies back to the FOH it
// should only shortly stay and Sirene calls the falcon back to her hand"). The camera took off backward before the
// frontwoman as she came walking at it (see Approach); it is at the mixing desk only shortly, she holds her left arm
// out, and it flies in to her hand, sits there a while looking at her, and is let fly back to the total.

/**
 * When the falcon does what, in bars from the camera's take-off before her. As long as that flight was without it
 * (out, a while at the desk, back in: [Flight.END] less [Flight.OUT]), so whatever waits for its end waits as before.
 */
object Falcon {
    /** It has arrived at the mixing desk (as a round's flight out takes: [Flight.THERE] less [Flight.OUT]). */
    const val THERE = 10.0

    /** She begins to hold her arm out: the call. */
    const val CALL = 10.5

    /** It leaves the desk for her hand; her arm is out. */
    const val IN = 12.0

    /** It sits on her hand. */
    const val LANDS = 20.0

    /** She lets it fly: it leaves her hand for the total, and her arm comes down within [ARM_DOWN] bars. */
    const val OFF = 24.0

    /** It is on the total again. */
    const val END = 28.0

    /** How long her arm takes to come down, in bars. */
    const val ARM_DOWN = 1.5

    /** How far the camera is from the total (0) toward the desk (1) at [bars], on the way out: very softly, as a flight. */
    fun out(bars: Double): Double = smoother(bars / THERE)

    /** How far it is from the desk (0) to her hand (1) at [bars]. */
    fun toHand(bars: Double): Double = smoother((bars - IN) / (LANDS - IN))

    /** How far it is from her hand (0) back to the total (1) at [bars]. */
    fun off(bars: Double): Double = smoother((bars - OFF) / (END - OFF))

    /** How far she holds her arm out for it at [bars], 0 to 1: up for the call, out while it comes and sits, down as it leaves. */
    fun arm(bars: Double): Double {
        // NaN-guard: a moment of no number is no call (every comparison with it is false)
        if (!(bars >= 0.0 && bars < END)) {
            return 0.0
        }

        return smooth((bars - CALL) / (IN - CALL)) * (1 - smooth((bars - OFF) / ARM_DOWN))
    }
}
