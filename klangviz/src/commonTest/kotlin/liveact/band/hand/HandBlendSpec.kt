/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.figure.Side

private val fist = HandPreset.Fist.shape.pose()
private val open = HandPreset.Open.shape.pose()

/** Every angle of [pose], in a fixed order. */
private fun anglesOf(pose: HandPose): List<Double> {
    val t = pose.thumb

    return listOf(t.cmcRadial, t.cmcPalmar, t.cmcRotation, t.mcpFlex, t.ipFlex) +
        Digit.FINGERS.flatMap { digit ->
            val f = pose.finger(digit)

            listOf(f.metacarpalFlex, f.mcpFlex, f.mcpAbduction, f.pipFlex, f.dipFlex)
        }
}

/** A pose whose 30 angles are [start], [start] + [step], and so on: each one of its own. */
private fun distinct(start: Double, step: Double): HandPose {
    var next = start

    fun angle(): Double = next.also { next += step }

    fun finger() = FingerPose(metacarpalFlex = angle(), mcpFlex = angle(), mcpAbduction = angle(), pipFlex = angle(), dipFlex = angle())

    return HandPose(
        thumb = ThumbPose(cmcRadial = angle(), cmcPalmar = angle(), cmcRotation = angle(), mcpFlex = angle(), ipFlex = angle()),
        index = finger(),
        middle = finger(),
        ring = finger(),
        little = finger(),
    )
}

private fun near(v: Vec3, x: Double, y: Double, z: Double) {
    v.x shouldBe (x plusOrMinus 1e-12)
    v.y shouldBe (y plusOrMinus 1e-12)
    v.z shouldBe (z plusOrMinus 1e-12)
}

class HandBlendSpec : StringSpec({

    "a pose part of the way to another has every angle that part of the way, the thumb's and each finger's" {
        // every angle of each pose its own, and none the same in the two: an angle taken from another joint shows
        val from = distinct(start = 0.01, step = 0.013)
        val to = distinct(start = 0.9, step = -0.017)
        val a = anglesOf(from)
        val b = anglesOf(to)
        val between = anglesOf(from.towards(to = to, share = 0.25))

        a.toSet().size shouldBe a.size
        b.toSet().size shouldBe b.size

        for (i in a.indices) {
            between[i] shouldBe (a[i] + (b[i] - a[i]) * 0.25 plusOrMinus 1e-12)
        }
    }

    "none of the way is the pose itself, all of it the other; a share past either end is held there" {
        open.towards(to = fist, share = 0.0) shouldBe open
        open.towards(to = fist, share = 1.0) shouldBe fist
        open.towards(to = fist, share = -2.0) shouldBe open
        open.towards(to = fist, share = 3.0) shouldBe fist
    }

    "a share of no number is none of the way (NaN-guard)" {
        open.towards(to = fist, share = Double.NaN) shouldBe open
    }

    "a hand's frame: y along the fingers, z the palm's part at right angles to it, x = y cross z (proper)" {
        val basis = handBasis(along = Vec3(x = 0.0, y = 2.0, z = 0.0), palm = Vec3(x = 0.0, y = 3.0, z = 0.5)).shouldNotBeNull()

        near(basis.y, 0.0, 1.0, 0.0)
        near(basis.z, 0.0, 0.0, 1.0)
        near(basis.x, 1.0, 0.0, 0.0)
        basis.determinant() shouldBe (1.0 plusOrMinus 1e-12)
    }

    "a slanted hand's frame is at right angles throughout" {
        val basis = handBasis(along = Vec3(x = 0.3, y = -0.8, z = 0.1), palm = Vec3(x = -0.2, y = 0.1, z = -1.0)).shouldNotBeNull()

        basis.x.dot(basis.y) shouldBe (0.0 plusOrMinus 1e-12)
        basis.y.dot(basis.z) shouldBe (0.0 plusOrMinus 1e-12)
        basis.z.dot(basis.x) shouldBe (0.0 plusOrMinus 1e-12)
        basis.y.length() shouldBe (1.0 plusOrMinus 1e-12)
        basis.z.length() shouldBe (1.0 plusOrMinus 1e-12)
        basis.determinant() shouldBe (1.0 plusOrMinus 1e-12)
        // the palm's side stays the side it was asked to face
        (basis.z.dot(Vec3(x = -0.2, y = 0.1, z = -1.0)) > 0.0) shouldBe true
    }

    "no frame where the fingers go nowhere, the palm lies along them, or a direction is no number" {
        handBasis(along = Vec3.ZERO, palm = Vec3.Z).shouldBeNull()
        handBasis(along = Vec3.Y, palm = Vec3(x = 0.0, y = -4.0, z = 0.0)).shouldBeNull()
        handBasis(along = Vec3(x = Double.NaN, y = 1.0, z = 0.0), palm = Vec3.Z).shouldBeNull()
        handBasis(along = Vec3.Y, palm = Vec3(x = 0.0, y = 0.0, z = Double.NaN)).shouldBeNull()
    }

    "a hand seen in a mirror is the other hand in the same pose, placed by the frame its mirrored directions give" {
        // (how a left-handed player's instrument, mirrored, shows the left hand's fingering as a right hand)
        val skeleton = HandSkeleton()
        val pose = HandPreset.Pick.shape.pose()
        val frame = handBasis(along = Vec3(x = 0.3, y = -0.8, z = 0.1), palm = Vec3(x = -0.2, y = 0.1, z = -1.0)).shouldNotBeNull()
        val turn = Basis.aboutZ(0.7) * Basis.aboutX(0.3)
        val mirror = Basis(x = Vec3.X, y = Vec3(x = 0.0, y = -1.0, z = 0.0), z = Vec3.Z) * turn
        val left = skeleton.forward(pose = pose, side = Side.L)
        val right = skeleton.forward(pose = pose, side = Side.R)

        mirror.determinant() shouldBe (-1.0 plusOrMinus 1e-12)

        val mirrored = handBasis(along = mirror * frame.y, palm = mirror * frame.z).shouldNotBeNull()
        val turned = handBasis(along = turn * frame.y, palm = turn * frame.z).shouldNotBeNull()

        for (joint in HandJoint.entries) {
            val seen = mirror * (frame * left[joint].position)
            val drawn = mirrored * right[joint].position

            near(drawn, seen.x, seen.y, seen.z)

            // and only turned (no mirror), the same hand stays itself
            val moved = turn * (frame * left[joint].position)

            near(turned * left[joint].position, moved.x, moved.y, moved.z)
        }
    }
})
