/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.hands

import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The hands' page's camera, going round what it looks at ([target]): [yaw] round the upright (radians, 0 in front,
 * on +z), [pitch] above the level (radians, held within [MAX_PITCH] either way) and [distance] from it (metres, held
 * within [NEAREST] and [FARTHEST]). A drag turns it ([dragged]), the wheel brings it nearer or farther ([zoomed]).
 */
data class Orbit(
    val target: Vec3 = Vec3(x = -0.04, y = 0.1, z = 0.0),
    val yaw: Double = 0.45,
    val pitch: Double = 0.3,
    val distance: Double = 0.62,
) {
    /** Where the camera stands. */
    fun eye(): Vec3 = target + Vec3(x = sin(yaw) * cos(pitch), y = sin(pitch), z = cos(yaw) * cos(pitch)) * distance

    /**
     * Turned by a drag of [dx] and [dy] pixels: to the right turns the camera to the left round the target (the
     * hands seem to turn with the mouse), downward lifts it. NaN-guard: a drag of no number turns nothing.
     */
    fun dragged(dx: Double, dy: Double): Orbit {
        // NaN-guard: a drag of no number (or none at all) keeps the camera where it is
        if (!dx.isFinite() || !dy.isFinite()) {
            return this
        }

        return copy(yaw = yaw - dx * TURN_PER_PIXEL, pitch = (pitch + dy * TURN_PER_PIXEL).coerceIn(-MAX_PITCH, MAX_PITCH))
    }

    /**
     * Nearer or farther by a wheel's [delta] (as the browser gives it: some 100 a notch, positive away from the
     * screen's reader: farther). NaN-guard: a delta of no number moves nothing.
     */
    fun zoomed(delta: Double): Orbit {
        // NaN-guard: a delta of no number keeps the distance
        if (!delta.isFinite()) {
            return this
        }

        return copy(distance = (distance * exp(delta * ZOOM_PER_DELTA)).coerceIn(NEAREST, FARTHEST))
    }

    companion object {
        /** How far a pixel of a drag turns the camera, in radians. */
        const val TURN_PER_PIXEL = 0.008

        /** How far the camera goes above or below the level at the most: short of straight up or down. */
        const val MAX_PITCH = 1.45

        /** How a wheel's delta changes the distance: a notch of 100 some 12 % farther. */
        const val ZOOM_PER_DELTA = 0.0012

        /** The nearest and the farthest the camera comes, in metres. */
        const val NEAREST = 0.2
        const val FARTHEST = 3.0
    }
}
