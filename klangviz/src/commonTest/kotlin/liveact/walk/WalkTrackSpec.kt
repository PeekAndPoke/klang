/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.walk

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.figure.WalkStyle
import io.peekandpoke.klang.viz.liveact.band.figure.Walker
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class WalkTrackSpec : StringSpec({

    "each shape is one line without a jump, and the figure faces the way on" {
        for (shape in TrackShape.entries) {
            val step = 0.001
            var far = 0.0

            // (twice round; the straight line, which never comes round, for 20 metres)
            while (far < minOf(2 * shape.length, 20.0)) {
                val a = shape.spotAt(far)
                val b = shape.spotAt(far + step)

                hypot(b.x - a.x, b.z - a.z) shouldBe (step plusOrMinus 1e-6)

                val way = atan2(b.x - a.x, b.z - a.z)
                val off = atan2(sin(way - a.heading), cos(way - a.heading))

                abs(off) shouldBeLessThan 0.01
                far += 0.05
            }
        }
    }

    "a change of speed goes on from where the figure is and where its steps are" {
        val track = WalkTrack(TrackShape.Track)

        track.change(t = 0.0, speed = 1.0, cadence = 0.9)
        track.change(t = 4.0, speed = 1.6, cadence = 1.1)

        track.farAt(4.0) shouldBe (4.0 plusOrMinus 1e-9)
        track.phaseAt(4.0) shouldBe (3.6 plusOrMinus 1e-9)
        track.farAt(5.0) shouldBe (5.6 plusOrMinus 1e-9)
        track.phaseAt(5.0) shouldBe (4.7 plusOrMinus 1e-9)
    }

    "the time of a phase is the inverse of the phase of a time, across changes" {
        val track = WalkTrack(TrackShape.Circle)

        track.change(t = 0.0, speed = 1.0, cadence = 0.9)
        track.change(t = 3.0, speed = 0.5, cadence = 0.6)

        for (t in listOf(0.5, 2.9, 3.0, 3.1, 8.0)) {
            track.timeAt(track.phaseAt(t)) shouldBe (t plusOrMinus 1e-9)
        }
    }

    "a figure that stops stands where it stopped, and its steps go on at the cadence it had" {
        val track = WalkTrack(TrackShape.Circle)

        track.change(t = 0.0, speed = 1.0, cadence = 0.9)
        track.change(t = 2.0, speed = 0.0, cadence = 0.0)

        val here = track.spotAt(2.0)
        val there = track.spotAt(9.0)

        hypot(there.x - here.x, there.z - here.z) shouldBeLessThan 1e-9
        track.cadenceAt(5.0) shouldBe 0.9
        track.phaseAt(3.0) shouldBe (2.7 plusOrMinus 1e-9)
    }

    "before the first change the figure stands at the start, stepping in place" {
        val track = WalkTrack(TrackShape.Track)

        track.change(t = 5.0, speed = 1.0, cadence = 0.9)

        track.farAt(1.0) shouldBe 0.0
        track.farAt(-3.0) shouldBe 0.0
        track.phaseAt(1.0) shouldBe (0.9 plusOrMinus 1e-9)
        track.timeAt(-0.45) shouldBe (-0.5 plusOrMinus 1e-9)
        track.timeAt(track.phaseAt(3.0)) shouldBe (3.0 plusOrMinus 1e-9)
    }

    "old legs are dropped, and what is asked about now is as it was" {
        val track = WalkTrack(TrackShape.Circle)

        for (i in 0 until 200) {
            track.change(t = i * 1.0, speed = 1.0 + 0.001 * (i % 2), cadence = 0.9)
        }

        val far = track.farAt(199.5)
        val phase = track.phaseAt(199.5)

        track.timeAt(phase) shouldBe (199.5 plusOrMinus 1e-9)
        // the way made: a metre a second, a thousandth more every other second (100 of the 199 whole ones, and half
        // of the last at 1.001)
        far shouldBe (199.5 + 0.001 * 99 + 0.0005 plusOrMinus 1e-9)
        // the legs that ended long ago are gone
        track.kept shouldBeLessThan 40
    }

    "the first change, made as soon as the walk allows, starts the walk from the start, not before" {
        val track = WalkTrack(TrackShape.Circle)
        val from = Walker.safeFrom(style = WalkStyle(), course = track, t = 0.0)

        from shouldBeGreaterThanOrEqual 0.0
        track.change(t = from, speed = 1.0, cadence = 0.8)
        track.farAt(0.0) shouldBe 0.0
        track.phaseAt(0.0) shouldBe 0.0
        track.farAt(from + 1.0) shouldBe (1.0 plusOrMinus 1e-9)
    }

    "the free cadence: a plain step at the plain speed, none standing" {
        val cadence = freeCadence(speed = PLAIN_SPEED, s = 1.0)

        PLAIN_SPEED / (2 * cadence) shouldBe (STEP_AT_PLAIN plusOrMinus 1e-9)
        freeCadence(speed = 0.0, s = 1.0) shouldBe 0.0
    }
})
