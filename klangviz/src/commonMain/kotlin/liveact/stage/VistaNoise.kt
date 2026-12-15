/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import kotlin.math.floor
import kotlin.math.sin

/**
 * The lands' random number (`vHash` in `NOISE_GLSL`), the same law in doubles, for what is placed before the show (the
 * wood's trees). Not the same number the card works out: the sin hash multiplies the smallest difference in its sine
 * some 44,000 times, and the card works in floats, so the two agree only at (0, 0). Placing things by it is fine (each
 * is where this law puts it); what the card must meet exactly (the peaks' ground under their ridges) is worked out on
 * the card, from `NOISE_GLSL`.
 */
object VistaNoise {

    /** A random number from 0 to 1 for the point ([x], [y]): `vHash(vec2(x, y))`'s law. */
    fun hash(x: Double, y: Double): Double {
        val v = sin(x * 127.1 + y * 311.7) * 43758.5453

        return v - floor(v)
    }
}
