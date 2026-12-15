/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

/**
 * Whether the camera cut between two frames, told from how it moved: where the picture's sharpness may step up
 * unseen ([Sharpness.cut], KLANG-00494). A flight or a dolly moves the camera by centimetres from frame to frame and
 * changes its lens slowly; a cut moves it by metres, or changes the lens at once.
 *
 * A frame that came late (a hitch: longer than [HITCH] seconds) lets a fast flight cover more than [METRES] in one
 * frame, so there a jump is a cut only where it goes further than the camera's recent speed explains. A cut it misses
 * only makes a step up wait for the next one; a cut it sees where there was none shows a step up in a shot.
 */
object CameraCut {
    /**
     * The camera moved further than this in one frame, in metres: a cut. A flight moves it some centimetres a frame at
     * the screen's full rate, a cut between two looks at one player a metre or more. A cut it misses (two close shots
     * of the same hands) only makes a step up wait for the next one.
     */
    const val METRES = 0.75

    /** The camera's lens changed by more than this in one frame, in degrees: a cut (a dolly zoom changes it slowly). */
    const val DEGREES = 4.0

    /** A frame longer than this, in seconds, is a hitch: two and a half frames at 60 Hz. */
    const val HITCH = 2.5 / 60.0

    /**
     * Whether a frame of [dt] seconds, in which the camera moved [moved] metres and its lens changed by [zoomed]
     * degrees, was a cut. [speed] (metres a second) and [zooming] (degrees a second) are how fast the camera and its
     * lens went in the frames before, those that were no cut: on a hitch, a jump or a lens change up to what they
     * carry the camera in [dt] is a flight, and only one beyond that by more than [METRES] or [DEGREES] is a cut.
     */
    fun cuts(moved: Double, zoomed: Double, dt: Double, speed: Double, zooming: Double): Boolean {
        // NaN-guard: what is no number (the first frame has no lens before it) says nothing, and is no cut
        if (moved.isNaN() || zoomed.isNaN() || dt.isNaN() || speed.isNaN() || zooming.isNaN()) {
            return false
        }

        // on a hitch the camera went on as fast as before: that much of the way is no cut
        val hitch = dt > HITCH
        val flown = if (hitch) speed * dt else 0.0
        val turned = if (hitch) zooming * dt else 0.0

        return moved - flown > METRES || zoomed - turned > DEGREES
    }
}
