/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

/** A frame at 60 Hz, in seconds. */
private const val FRAME = 1.0 / 60.0

/** Whether a frame was a cut: by default a usual frame of a camera that stood still. */
private fun cuts(
    moved: Double = 0.0,
    zoomed: Double = 0.0,
    dt: Double = FRAME,
    speed: Double = 0.0,
    zooming: Double = 0.0,
): Boolean = CameraCut.cuts(moved = moved, zoomed = zoomed, dt = dt, speed = speed, zooming = zooming)

class CameraCutSpec : StringSpec({

    "a flight's step from frame to frame is no cut, a jump of more than 0.75 metres is" {
        // a fast flight, 12 metres a second: 0.2 metres a frame
        cuts(moved = 0.2, speed = 12.0) shouldBe false
        cuts(moved = 0.75) shouldBe false
        cuts(moved = 0.76) shouldBe true
        // a cut to another look, three metres away
        cuts(moved = 3.0, speed = 12.0) shouldBe true
    }

    "a lens that changes by more than 4 degrees in one frame is a cut, a dolly zoom's slow change is not" {
        cuts(zoomed = 0.3, zooming = 18.0) shouldBe false
        cuts(zoomed = 4.0) shouldBe false
        cuts(zoomed = 4.1) shouldBe true
    }

    "a hitch during a fast flight is no cut: the way the camera's speed explains is a flight" {
        // 12 metres a second, a frame of a fifth of a second: 2.4 metres, as the flight goes
        cuts(moved = 2.4, dt = 0.2, speed = 12.0) shouldBe false
        // and beyond that by up to 0.75 metres still; further, a cut
        cuts(moved = 3.1, dt = 0.2, speed = 12.0) shouldBe false
        cuts(moved = 3.2, dt = 0.2, speed = 12.0) shouldBe true
        // the lens likewise: 18 degrees a second for a fifth of a second
        cuts(zoomed = 3.6, dt = 0.2, zooming = 18.0) shouldBe false
        cuts(zoomed = 7.0, dt = 0.2, zooming = 18.0) shouldBe false
        cuts(zoomed = 7.7, dt = 0.2, zooming = 18.0) shouldBe true
        // a frame that is no hitch: the lens's speed explains nothing
        cuts(zoomed = 4.1, dt = 2.4 * FRAME, zooming = 60.0) shouldBe true
    }

    "a frame of up to two and a half frames' length is no hitch: the speed explains nothing there" {
        // 30 metres a second (half a metre a usual frame): a frame just over 2.5 frames long carries it 1.255 metres,
        // a jump of 1.26 is a flight; in a frame of 2.4 frames' length the same jump is a cut
        cuts(moved = 1.26, dt = 2.51 * FRAME, speed = 30.0) shouldBe false
        cuts(moved = 1.26, dt = 2.4 * FRAME, speed = 30.0) shouldBe true
    }

    "what is no number is no cut" {
        cuts(moved = Double.NaN) shouldBe false
        // the first frame: no lens before it
        cuts(moved = 0.0, zoomed = Double.NaN) shouldBe false
        cuts(moved = 3.0, dt = Double.NaN) shouldBe false
        cuts(moved = 3.0, speed = Double.NaN) shouldBe false
        cuts(zoomed = 9.0, zooming = Double.NaN) shouldBe false
    }
})
