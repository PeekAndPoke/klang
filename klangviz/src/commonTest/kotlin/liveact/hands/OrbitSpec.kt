/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.hands

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import kotlin.math.PI

class OrbitSpec : StringSpec({

    "the camera stands its distance from the target: in front on +z at yaw 0, to the side at a quarter turn" {
        val front = Orbit(target = Vec3.ZERO, yaw = 0.0, pitch = 0.0, distance = 0.5).eye()

        front.x shouldBe (0.0 plusOrMinus 1e-12)
        front.y shouldBe (0.0 plusOrMinus 1e-12)
        front.z shouldBe (0.5 plusOrMinus 1e-12)

        val side = Orbit(target = Vec3(x = 0.0, y = 0.1, z = 0.0), yaw = PI / 2, pitch = 0.0, distance = 0.5).eye()

        side.x shouldBe (0.5 plusOrMinus 1e-12)
        side.y shouldBe (0.1 plusOrMinus 1e-12)

        val above = Orbit(target = Vec3.ZERO, yaw = 0.0, pitch = PI / 6, distance = 1.0).eye()

        above.y shouldBe (0.5 plusOrMinus 1e-12)
    }

    "a drag turns it, and it never goes over the top" {
        val turned = Orbit(yaw = 0.0, pitch = 0.0).dragged(dx = 100.0, dy = 50.0)

        turned.yaw shouldBe (-0.8 plusOrMinus 1e-12)
        turned.pitch shouldBe (0.4 plusOrMinus 1e-12)
        Orbit(pitch = 0.0).dragged(dx = 0.0, dy = 10_000.0).pitch shouldBe 1.45
        Orbit(pitch = 0.0).dragged(dx = 0.0, dy = -10_000.0).pitch shouldBe -1.45
    }

    "the wheel brings it nearer or farther, within 0.2 m and 3 m" {
        Orbit(distance = 1.0).zoomed(delta = 0.0).distance shouldBe 1.0
        Orbit(distance = 1.0).zoomed(delta = 100.0).distance shouldBe (1.127497 plusOrMinus 1e-6)
        Orbit(distance = 1.0).zoomed(delta = 1e6).distance shouldBe 3.0
        Orbit(distance = 1.0).zoomed(delta = -1e6).distance shouldBe 0.2
    }

    "NaN-guard: a drag or a wheel of no number moves nothing" {
        val orbit = Orbit()

        orbit.dragged(dx = Double.NaN, dy = 1.0) shouldBe orbit
        orbit.dragged(dx = 1.0, dy = Double.POSITIVE_INFINITY) shouldBe orbit
        orbit.zoomed(delta = Double.NaN) shouldBe orbit
    }
})
