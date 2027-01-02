/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.figurine

import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.atan
import kotlin.math.tan

/**
 * The turntable an action figure stands on: its [angle] about the upright, in radians. Left alone it turns slowly, one
 * round in [ROUND] seconds; while a hand holds it ([grab], [drag], [release]) it goes only as it is dragged, and after that
 * it stands for [REST] seconds and comes up to its pace again. Each frame: [step].
 */
class Turntable(start: Double = 0.0) {

    /** How far it has turned, in radians: to the right as seen from before it. */
    var angle: Double = start
        private set

    /** Whether a hand holds it. */
    var held: Boolean = false
        private set

    /** How long it has been left alone, in seconds. It starts as one long left alone. */
    private var alone: Double = REST + EASE

    fun grab() {
        held = true
    }

    /** Dragged [dx] pixels to the right, while it is held. */
    fun drag(dx: Double) {
        // NaN-guard: a drag of no number turns nothing
        if (held && dx.isFinite()) {
            angle += dx * TURN_PER_PIXEL
        }
    }

    fun release() {
        held = false
        alone = 0.0
    }

    /** Goes on by [dt] seconds. */
    fun step(dt: Double) {
        // NaN-guard: a step of no number is none; and one after a long pause of the page is a short one
        val by = if (dt > 0.0) minOf(dt, LONGEST) else 0.0

        if (held) {
            return
        }

        alone += by
        angle += by * 2 * PI / ROUND * smooth((alone - REST) / EASE)
    }

    companion object {
        /** One round, the stand after a hand let go, and how long it takes to come up to its pace, in seconds. */
        const val ROUND = 16.0
        const val REST = 1.5
        const val EASE = 1.5

        /** How far a pixel of a drag turns it, in radians. */
        const val TURN_PER_PIXEL = 0.01

        /** The longest step taken at once, in seconds. */
        const val LONGEST = 0.1
    }
}

/**
 * How far off a camera must stand to see all of what turns on a table: an upright cylinder [radius] wide to each side and
 * [height] high, looked at in its middle, with a lens of [fov] degrees from top to bottom and a picture [aspect] times as
 * wide as high. The nearest part of its edge is what fills the picture.
 */
fun figureDistance(radius: Double, height: Double, fov: Double, aspect: Double): Double {
    val up = tan(fov * PI / 360)
    val across = atan(up * aspect)

    // the height at the near edge; and the cylinder's side as the lens sees it from the middle of the picture
    return max(radius + height / 2 / up, radius / sin(across))
}

/** The widest a box [width] by [depth] gets to each side while it turns about its middle. */
fun turningRadius(width: Double, depth: Double): Double = hypot(width, depth) / 2
