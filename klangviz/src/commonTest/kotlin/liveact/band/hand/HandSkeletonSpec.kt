/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import kotlin.math.PI

class HandSkeletonSpec : StringSpec({

    val skeleton = HandSkeleton()

    /** Every bone of a digit, the joint it ends at, and its length in metres for a hand of 0.19 m (by hand). */
    val boneLengths: List<Pair<HandJoint, Double>> = listOf(
        HandJoint.ThumbProximal to 0.04769,
        HandJoint.ThumbDistal to 0.03724,
        HandJoint.ThumbTip to 0.03002,
        HandJoint.IndexProximal to 0.07106,
        HandJoint.IndexIntermediate to 0.05035,
        HandJoint.IndexDistal to 0.02717,
        HandJoint.IndexTip to 0.01843,
        HandJoint.MiddleProximal to 0.07087,
        HandJoint.MiddleIntermediate to 0.05263,
        HandJoint.MiddleDistal to 0.0323,
        HandJoint.MiddleTip to 0.02052,
        HandJoint.RingProximal to 0.06384,
        HandJoint.RingIntermediate to 0.04921,
        HandJoint.RingDistal to 0.03135,
        HandJoint.RingTip to 0.02033,
        HandJoint.LittleProximal to 0.05605,
        HandJoint.LittleIntermediate to 0.03914,
        HandJoint.LittleDistal to 0.02223,
        HandJoint.LittleTip to 0.01767,
    )

    /** An odd pose, far from any preset, every joint turned (not held within the limits). */
    val odd = HandPose(
        thumb = ThumbPose(cmcRadial = 0.4, cmcPalmar = 0.9, cmcRotation = 0.7, mcpFlex = 0.3, ipFlex = 1.2),
        index = FingerPose(metacarpalFlex = 0.1, mcpFlex = 1.1, mcpAbduction = 0.3, pipFlex = 0.5, dipFlex = 0.9),
        middle = FingerPose(metacarpalFlex = 0.05, mcpFlex = -0.3, mcpAbduction = -0.2, pipFlex = 1.7, dipFlex = 0.2),
        ring = FingerPose(metacarpalFlex = 0.2, mcpFlex = 0.6, mcpAbduction = 0.1, pipFlex = 0.0, dipFlex = 1.1),
        little = FingerPose(metacarpalFlex = 0.4, mcpFlex = 1.6, mcpAbduction = -0.5, pipFlex = 1.8, dipFlex = 1.2),
    )

    "the 25 joints of WebXR Hand Input, by their names, each finger's from its metacarpal to its tip" {
        HandJoint.entries.size shouldBe 25
        HandJoint.Wrist.webXrName shouldBe "wrist"
        HandJoint.of(Digit.Thumb).map { it.webXrName } shouldBe listOf(
            "thumb-metacarpal",
            "thumb-phalanx-proximal",
            "thumb-phalanx-distal",
            "thumb-tip",
        )
        HandJoint.of(Digit.Little).map { it.webXrName } shouldBe listOf(
            "pinky-finger-metacarpal",
            "pinky-finger-phalanx-proximal",
            "pinky-finger-phalanx-intermediate",
            "pinky-finger-phalanx-distal",
            "pinky-finger-tip",
        )
        HandJoint.IndexIntermediate.parent shouldBe HandJoint.IndexProximal
        HandJoint.RingMetacarpal.parent shouldBe HandJoint.Wrist
        HandJoint.tipOf(Digit.Middle) shouldBe HandJoint.MiddleTip
    }

    "at rest the straight middle finger ends the hand's length from the wrist, straight along y" {
        val tip = skeleton.forward(HandPose())[HandJoint.MiddleTip].position

        tip.x shouldBe (0.0 plusOrMinus 1e-12)
        tip.y shouldBe (0.19 plusOrMinus 1e-12)
        tip.z shouldBe (0.0 plusOrMinus 1e-12)

        HandSkeleton(length = 0.25).forward(HandPose())[HandJoint.MiddleTip].position.y shouldBe (0.25 plusOrMinus 1e-12)
    }

    "at rest the index goes straight on along its metacarpal, fanned 7 degrees toward the thumb" {
        val tip = skeleton.forward(HandPose())[HandJoint.IndexTip].position

        // the base at (0.065, 0.060) of the hand, then 0.879 of it at 7 degrees radial
        tip.x shouldBe (0.032704 plusOrMinus 1e-6)
        tip.y shouldBe (0.177165 plusOrMinus 1e-6)
        tip.z shouldBe (0.0 plusOrMinus 1e-12)
    }

    "the knuckles lie on an arc: the middle one farthest from the wrist, the little finger's nearest" {
        val rest = skeleton.forward(HandPose())
        val index = rest[HandJoint.IndexProximal].position.y
        val middle = rest[HandJoint.MiddleProximal].position.y
        val ring = rest[HandJoint.RingProximal].position.y
        val little = rest[HandJoint.LittleProximal].position.y

        middle shouldBe (0.08455 plusOrMinus 1e-9)
        middle shouldBeGreaterThan index
        index shouldBeGreaterThan ring
        ring shouldBeGreaterThan little
    }

    "a flexion bends toward the palm: the middle finger's PIP at 90 degrees points its last two bones along z" {
        val bent = skeleton.forward(HandPose(middle = FingerPose(pipFlex = PI / 2)))
        val tip = bent[HandJoint.MiddleTip].position

        tip.x shouldBe (0.0 plusOrMinus 1e-12)
        tip.y shouldBe (0.13718 plusOrMinus 1e-9)
        tip.z shouldBe (0.05282 plusOrMinus 1e-9)
    }

    "a positive abduction turns a finger toward the thumb" {
        val turned = skeleton.forward(HandPose(middle = FingerPose(mcpAbduction = PI / 2)))
        val tip = turned[HandJoint.MiddleTip].position

        // the knuckle at y 0.08455, then the 0.555 of the hand's phalanges straight along +x
        tip.x shouldBe (0.10545 plusOrMinus 1e-9)
        tip.y shouldBe (0.08455 plusOrMinus 1e-9)
    }

    "the thumb at rest stands along the index metacarpal's line from its saddle, its frame pronated 40 degrees" {
        val rest = skeleton.forward(HandPose())
        val base = rest[HandJoint.ThumbMetacarpal]
        val tip = rest[HandJoint.ThumbTip].position

        base.position.x shouldBe (0.01805 plusOrMinus 1e-9)
        base.position.y shouldBe (0.0095 plusOrMinus 1e-9)
        base.position.z shouldBe (0.0095 plusOrMinus 1e-9)
        // 0.605 of the hand at 7 degrees radial
        tip.x shouldBe (0.01805 + 0.11495 * 0.121869 plusOrMinus 1e-6)
        tip.y shouldBe (0.0095 + 0.11495 * 0.992546 plusOrMinus 1e-6)
        tip.z shouldBe (0.0095 plusOrMinus 1e-9)
        // the pad side (z) turned from the palm's way toward the fingers (-x): cos 40 and sin 40
        base.basis.z.z shouldBe (0.766044 plusOrMinus 1e-6)
        base.basis.z.x shouldBeLessThan -0.6
    }

    "every bone keeps its length, at rest, in every preset and in an odd pose, for either hand" {
        val poses = listOf(HandPose(), odd) + HandPreset.entries.map { it.shape.pose() }

        for (pose in poses) {
            for (side in Side.entries) {
                val frames = skeleton.forward(pose = pose, side = side)

                for ((joint, length) in boneLengths) {
                    val parent = joint.parent ?: error("$joint has no parent")

                    frames[joint].position.distanceTo(frames[parent].position) shouldBe (length plusOrMinus 1e-12)
                }
            }
        }
    }

    "every joint's frame is a proper turn: unit axes at right angles, determinant 1, for either hand" {
        for (side in Side.entries) {
            val frames = skeleton.forward(pose = odd, side = side)

            for (joint in HandJoint.entries) {
                val b = frames[joint].basis

                b.determinant() shouldBe (1.0 plusOrMinus 1e-12)
                b.x.length() shouldBe (1.0 plusOrMinus 1e-12)
                b.y.dot(b.z) shouldBe (0.0 plusOrMinus 1e-12)
            }
        }
    }

    "a joint's frame points its y along the bone that starts there" {
        val frames = skeleton.forward(odd)
        val from = frames[HandJoint.RingIntermediate]
        val to = frames[HandJoint.RingDistal].position
        val along = (to - from.position) * (1.0 / 0.03135)

        along.distanceTo(from.basis.y) shouldBe (0.0 plusOrMinus 1e-9)
    }

    "the left hand is the right one's mirror image: x turned round, y and z as they are" {
        val right = skeleton.forward(pose = odd, side = Side.R)
        val left = skeleton.forward(pose = odd, side = Side.L)

        for (joint in HandJoint.entries) {
            left[joint].position.x shouldBe (-right[joint].position.x plusOrMinus 1e-15)
            left[joint].position.y shouldBe (right[joint].position.y plusOrMinus 1e-15)
            left[joint].position.z shouldBe (right[joint].position.z plusOrMinus 1e-15)
            left[joint].basis.y.x shouldBe (-right[joint].basis.y.x plusOrMinus 1e-15)
        }

        // the left thumb lies toward -x
        skeleton.forward(pose = HandPose(), side = Side.L)[HandJoint.ThumbTip].position.x shouldBeLessThan -0.03
    }

    "a hand's length of no number, or not above 0, is the default 0.19 m" {
        HandSkeleton(length = Double.NaN).length shouldBe 0.19
        HandSkeleton(length = 0.0).length shouldBe 0.19
        HandSkeleton(length = -1.0).length shouldBe 0.19
        HandSkeleton(length = Double.POSITIVE_INFINITY).length shouldBe 0.19
        HandSkeleton(length = 0.2).length shouldBe 0.2
    }

    "the turns about each axis follow the right hand's rule, and mirroring keeps a frame proper" {
        val q = PI / 2

        (Basis.aboutX(q) * Vec3.Y).distanceTo(Vec3.Z) shouldBe (0.0 plusOrMinus 1e-15)
        (Basis.aboutY(q) * Vec3.Z).distanceTo(Vec3.X) shouldBe (0.0 plusOrMinus 1e-15)
        (Basis.aboutZ(q) * Vec3.X).distanceTo(Vec3.Y) shouldBe (0.0 plusOrMinus 1e-15)

        val turned = Basis.aboutZ(0.3) * Basis.aboutX(0.8)

        turned.mirrored().determinant() shouldBe (1.0 plusOrMinus 1e-12)
        turned.mirrored().y shouldBe turned.y.mirrored()
    }
})
