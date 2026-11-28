/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import kotlin.math.PI
import kotlin.math.sqrt

class HandGripSpec : StringSpec({

    val skeleton = HandSkeleton(length = 0.19)
    val stick = HandPreset.Stick.shape.pose()

    fun near(a: Vec3, b: Vec3, tolerance: Double = 1e-9) {
        a.x shouldBe (b.x plusOrMinus tolerance)
        a.y shouldBe (b.y plusOrMinus tolerance)
        a.z shouldBe (b.z plusOrMinus tolerance)
    }

    /** The middle of a finger's four joints from the knuckle to the tip: the ring it curls. */
    fun ringOf(frames: HandFrames, digit: Digit): Vec3 {
        val joints = HandJoint.of(digit).drop(1)

        return joints.map { frames[it].position }.reduce { a, b -> a + b } * (1.0 / joints.size)
    }

    /** How far [p] lies from the line [line]. */
    fun offLine(line: HeldLine, p: Vec3): Double {
        val v = p - line.at

        return (v - line.along * v.dot(line.along)).length()
    }

    "a stick in the stick grip goes through the index's ring, from the little finger's ring toward it" {
        val line = skeleton.heldLine(pose = stick).shouldNotBeNull()
        val frames = skeleton.forward(stick)
        val index = ringOf(frames, Digit.Index)
        val little = ringOf(frames, Digit.Little)

        near(line.at, index)
        near(line.along, (index - little) * (1.0 / (index - little).length()))
        offLine(line, little) shouldBe (0.0 plusOrMinus 1e-9)
    }

    "the stick grip's line runs across the palm on the slant: toward the thumb and the fingers, within the curl" {
        val line = skeleton.heldLine(pose = stick).shouldNotBeNull()
        val frames = skeleton.forward(stick)

        // toward the thumb (+x for the right hand) and toward the fingers (+y), lying nearly in the palm's plane
        line.along.x shouldBeGreaterThan 0.5
        line.along.y shouldBeGreaterThan 0.5
        line.along.z shouldBeLessThan 0.2
        // inside the curled fingers: on the palm's side of the knuckles, short of the fingertips
        line.at.z shouldBeGreaterThan frames[HandJoint.IndexProximal].position.z
        line.at.z shouldBeLessThan frames[HandJoint.IndexTip].position.z
        // the middle and the ring finger curl round it too: their rings lie near the line (within 1.5 cm)
        offLine(line, ringOf(frames, Digit.Middle)) shouldBeLessThan 0.015
        offLine(line, ringOf(frames, Digit.Ring)) shouldBeLessThan 0.015
    }

    "the left hand holds the stick as the right one does, in the mirror" {
        val right = skeleton.heldLine(pose = stick, side = Side.R).shouldNotBeNull()
        val left = skeleton.heldLine(pose = stick, side = Side.L).shouldNotBeNull()

        near(left.at, right.at.mirrored())
        near(left.along, right.along.mirrored())
    }

    "a hand twice as long holds its stick twice as far from the wrist, the same way" {
        val small = skeleton.heldLine(pose = stick).shouldNotBeNull()
        val big = HandSkeleton(length = 0.38).heldLine(pose = stick).shouldNotBeNull()

        near(big.at, small.at * 2.0)
        near(big.along, small.along)
    }

    "a pose of no number leaves no line (NaN-guard)" {
        skeleton.heldLine(pose = HandPose(index = FingerPose(mcpFlex = Double.NaN))).shouldBeNull()
    }

    "the grip's frame takes the held way onto the way to go, a proper turn" {
        val held = Vec3(x = 0.76, y = 0.64, z = 0.1)
        val along = Vec3(x = 0.0, y = 0.3, z = 1.0)
        val basis = gripBasis(held = held, along = along, palm = Vec3(x = 0.0, y = -1.0, z = 0.0)).shouldNotBeNull()

        near(basis * (held * (1.0 / held.length())), along * (1.0 / along.length()))
        basis.determinant() shouldBe (1.0 plusOrMinus 1e-12)
        basis.x.dot(basis.y) shouldBe (0.0 plusOrMinus 1e-12)
        basis.y.dot(basis.z) shouldBe (0.0 plusOrMinus 1e-12)
        basis.x.length() shouldBe (1.0 plusOrMinus 1e-12)
    }

    "the grip's frame turns the palm toward the wish as far as the held way allows" {
        // held along the hand's own y: the palm can face the wish exactly where it is at right angles to the way
        val straight = gripBasis(held = Vec3.Y, along = Vec3.Z, palm = Vec3(x = 0.0, y = -1.0, z = 0.0)).shouldNotBeNull()

        near(straight.z, Vec3(x = 0.0, y = -1.0, z = 0.0))
        near(straight.y, Vec3.Z)

        // held on the slant: of every turn about the way to go, the palm leans furthest toward the wish
        val held = Vec3(x = 0.6, y = 0.6, z = 0.3) * (1.0 / sqrt(0.81))
        val along = Vec3.Z
        val wish = Vec3(x = 0.0, y = -1.0, z = 0.0)
        val best = gripBasis(held = held, along = along, palm = wish).shouldNotBeNull()

        for (step in 1 until 12) {
            val turned = Basis.aboutZ(step * PI / 6) * best

            turned.z.dot(wish) shouldBeLessThan best.z.dot(wish) + 1e-12
        }
    }

    "no grip's frame where a way has no length, or the palm's wish lies along the way, or a number is missing" {
        gripBasis(held = Vec3.ZERO, along = Vec3.Z, palm = Vec3.Y).shouldBeNull()
        gripBasis(held = Vec3.Y, along = Vec3.ZERO, palm = Vec3.Y).shouldBeNull()
        gripBasis(held = Vec3.Y, along = Vec3.Z, palm = Vec3.Z).shouldBeNull()
        gripBasis(held = Vec3.Z, along = Vec3.Y, palm = Vec3.X).shouldBeNull()
        gripBasis(held = Vec3.Y, along = Vec3(x = Double.NaN, y = 0.0, z = 1.0), palm = Vec3.Y).shouldBeNull()
    }
})
