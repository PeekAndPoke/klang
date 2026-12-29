/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.FarRing
import io.peekandpoke.klang.viz.liveact.stage.FarScene
import io.peekandpoke.klang.viz.liveact.stage.Peaks
import io.peekandpoke.klang.viz.liveact.stage.farRingCorners
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.tan

/** The peaks in the far scene (KLANG-00516, step 4b): the ground's mesh, the rings, the far camera's depth. */
class PeaksSpec : StringSpec({

    "the ground's rings run from the middle out to GROUND_R, ever wider" {
        Peaks.groundRingR(0) shouldBe 0.0
        Peaks.groundRingR(1) shouldBe 12.0
        Peaks.groundRingR(Peaks.GROUND_RINGS - 1) shouldBe (Peaks.GROUND_R plusOrMinus 1e-6)
        // (after the first, which is the fan round the middle)
        (2 until Peaks.GROUND_RINGS - 1).forEach { k ->
            (Peaks.groundRingR(k + 1) - Peaks.groundRingR(k)) shouldBeGreaterThan (Peaks.groundRingR(k) - Peaks.groundRingR(k - 1))
        }
    }

    "two rings of hills, six of ridges to 4.8 km and three far ranges to 27 km, the giant among them, far to near" {
        (0 until Peaks.RINGS).map { Peaks.ringR(it) } shouldBe
            listOf(28.0, 62.0, 150.0, 300.0, 600.0, 1200.0, 2400.0, 4800.0, 9000.0, 16000.0, 27000.0)
        Peaks.rings().map { it.id } shouldBe listOf(10, 9, Peaks.GIANT, 8, 7, 6, 5, 4, 3, 2, 1, 0)
        Peaks.rings().map { it.r } shouldBe
            listOf(27000.0, 16000.0, 9500.0, 9000.0, 4800.0, 2400.0, 1200.0, 600.0, 300.0, 150.0, 62.0, 28.0)
        // the hills all 0.07, the nearest ridge 0.24, each farther one 0.8 of the one before (higher since 2026-12-15);
        // the far ranges and the giant their own
        val slopes = listOf(0.065, 0.07, 0.205, 0.075, 0.0786, 0.0983, 0.1229, 0.1536, 0.192, 0.24, 0.07, 0.07)
        Peaks.rings().map { it.shape }.zip(slopes).forEach { (got, want) -> got shouldBe (want plusOrMinus 1e-4) }
    }

    "the fire is drawn after the ridges behind it and before the hills in front: none of them writes depth" {
        withThree { three ->
            Three.addon = three

            val peaks = Peaks(uniformsOf())
            val corners = { mesh: Mesh -> mesh.geometry.asDynamic().attributes.position.count.unsafeCast<Int>() }

            (peaks.farRidges.renderOrder.toDouble() < peaks.fire.renderOrder.toDouble()) shouldBe true
            (peaks.fire.renderOrder.toDouble() < peaks.ridges.renderOrder.toDouble()) shouldBe true
            // of the twelve rings, six stand nearer than it and six at its distance or beyond
            corners(peaks.ridges) shouldBe corners(peaks.farRidges)
        }
    }

    "every far range stands lower to the eye than the ridge before it, so it shows only as the eye rises" {
        // (the maintainer, 2026-12-17: "some that only become visible when the camera moves up to the FoH")
        (Peaks.RIDGES_END until Peaks.RINGS).forEach { i ->
            Peaks.ringSlope(i) shouldBeLessThan Peaks.ringSlope(i - 1)
        }
    }

    "the far camera's depth runs from NEAR to FAR, whatever the lens had" {
        // a lens of 50 degrees ending at 110 m, as the stage's, its numbers column by column, its depth tilted across
        // the picture as an oblique lens's is (2 and 6): the far camera's has none
        val f = 1.0 / tan(25.0 * PI / 180.0)
        val e = arrayOf(f, 0.0, 0.3, 0.0, 0.0, f, -0.2, 0.0, 0.0, 0.0, -1.0036, -1.0, 0.0, 0.0, -0.2002, 0.0).toDoubleArray()
        val lens: dynamic = e

        FarScene.farDepth(lens)

        fun ndcZ(d: Double): Double = (e[10] * -d + e[14]) / d

        ndcZ(FarScene.NEAR) shouldBe (-1.0 plusOrMinus 1e-9)
        ndcZ(FarScene.FAR) shouldBe (1.0 plusOrMinus 1e-9)
        ndcZ(5000.0) shouldBeLessThan 1.0
        e[2] shouldBe 0.0
        e[6] shouldBe 0.0
        e[0] shouldBe f
        e[11] shouldBe -1.0
    }

    "a ring's card stands round the middle at its radius, from its foot to its top, each corner carrying its ring's numbers" {
        val near = FarRing(id = 1, r = 45.0, foot = -2.0, top = 7.0, shape = 0.05)
        val far = FarRing(id = 0, r = 150.0, foot = -3.0, top = 20.0, shape = 0.11)
        val (position, ring) = farRingCorners(rings = listOf(far, near), round = 4)

        position.size shouldBe 2 * 4 * 6 * 3
        ring.size shouldBe position.size
        // the first step of the far ring starts straight behind the drummer, at its foot
        position[0] shouldBe (0.0 plusOrMinus 1e-9)
        position[1] shouldBe -3.0
        position[2] shouldBe (-150.0 plusOrMinus 1e-9)

        (0 until position.size / 3).forEach { c ->
            // the far ring's corners first, as listed
            val want = if (c < 4 * 6) far else near

            hypot(position[3 * c], position[3 * c + 2]) shouldBe (want.r plusOrMinus 1e-9)
            listOf(want.foot, want.top).contains(position[3 * c + 1]) shouldBe true
            ring.subList(3 * c, 3 * c + 3) shouldBe listOf(want.id.toDouble(), want.r, want.shape)
        }
    }
})
