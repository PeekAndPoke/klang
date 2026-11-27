/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import kotlin.math.PI

class FingerReachSpec : StringSpec({

    val skeleton = HandSkeleton()

    fun degrees(radians: Double): Double = radians * 180.0 / PI

    // The targets below were worked out apart from the code (a few lines of Python with the same proportions): the
    // middle fingertip with its knuckle at 30, its PIP at 60 and its DIP at 0.67 of that; the index fingertip with
    // its knuckle at 20 and 10 toward the thumb, its PIP at 45.
    val middleTarget = Vec3(x = 0.0, y = 0.11688412524907954, z = 0.07428809450758286)
    val indexTarget = Vec3(x = 0.03771665787105584, y = 0.13657522892544077, z = 0.060200696930533606)

    "a reachable target is reached: the middle finger finds the knuckle's and the middle joint's angles" {
        val found = skeleton.reach(finger = Digit.Middle, target = middleTarget)

        found.reached shouldBe true
        found.miss shouldBeLessThan 1e-6
        degrees(found.pose.middle.mcpFlex) shouldBe (30.0 plusOrMinus 1e-6)
        degrees(found.pose.middle.pipFlex) shouldBe (60.0 plusOrMinus 1e-6)
        degrees(found.pose.middle.dipFlex) shouldBe (40.2 plusOrMinus 1e-6)
        found.pose.middle.mcpAbduction shouldBe (0.0 plusOrMinus 1e-9)
        // the rest of the hand as it was
        found.pose.index shouldBe FingerPose()
    }

    "a target off to the side turns the finger's plane through it: the index's abduction, then its bend" {
        val found = skeleton.reach(finger = Digit.Index, target = indexTarget)

        found.reached shouldBe true
        degrees(found.pose.index.mcpAbduction) shouldBe (10.0 plusOrMinus 1e-6)
        degrees(found.pose.index.mcpFlex) shouldBe (20.0 plusOrMinus 1e-6)
        degrees(found.pose.index.pipFlex) shouldBe (45.0 plusOrMinus 1e-6)
    }

    "the tip lands on the target: the posed hand's fingertip is where it was asked to be" {
        val found = skeleton.reach(finger = Digit.Middle, target = middleTarget)

        skeleton.forward(found.pose)[HandJoint.MiddleTip].position.distanceTo(middleTarget) shouldBeLessThan 1e-6
    }

    "a target too far is reached for with the finger straight, and not reached" {
        val found = skeleton.reach(finger = Digit.Middle, target = Vec3(x = 0.0, y = 0.30, z = 0.0))

        found.reached shouldBe false
        found.miss shouldBe (0.11 plusOrMinus 1e-9)
        found.pose.middle.pipFlex shouldBe (0.0 plusOrMinus 1e-12)
        found.pose.middle.mcpFlex shouldBe (0.0 plusOrMinus 1e-9)
    }

    "a target too near the knuckle bends the middle joint as far as it goes, and is not reached" {
        val found = skeleton.reach(finger = Digit.Middle, target = Vec3(x = 0.0, y = 0.09, z = 0.005))

        found.reached shouldBe false
        degrees(found.pose.middle.pipFlex) shouldBe (104.0 plusOrMinus 1e-9)
        found.miss shouldBeGreaterThan 0.01
    }

    "a target beyond a joint's limits is reached for as far as the limits allow" {
        // far to the side: the middle finger's abduction held at its 20
        val aside = skeleton.reach(finger = Digit.Middle, target = Vec3(x = -0.2, y = 0.08455, z = 0.0))

        aside.reached shouldBe false
        degrees(aside.pose.middle.mcpAbduction) shouldBe (-20.0 plusOrMinus 1e-9)

        // behind the back of the hand: the knuckle held at its 20 of extension
        val back = skeleton.reach(finger = Digit.Middle, target = Vec3(x = 0.0, y = 0.11, z = -0.08))

        back.reached shouldBe false
        degrees(back.pose.middle.mcpFlex) shouldBe (-20.0 plusOrMinus 1e-9)
    }

    "the left hand reaches for the mirrored target with the same angles" {
        val right = skeleton.reach(finger = Digit.Index, target = indexTarget, side = Side.R)
        val left = skeleton.reach(finger = Digit.Index, target = indexTarget.mirrored(), side = Side.L)

        left.reached shouldBe true
        degrees(left.pose.index.mcpAbduction) shouldBe (degrees(right.pose.index.mcpAbduction) plusOrMinus 1e-9)
        degrees(left.pose.index.pipFlex) shouldBe (45.0 plusOrMinus 1e-6)
        val tip = skeleton.forward(pose = left.pose, side = Side.L)[HandJoint.IndexTip].position

        tip.distanceTo(indexTarget.mirrored()) shouldBeLessThan 1e-6
    }

    "the finger's metacarpal and the rest of the hand stay as the starting pose has them" {
        val from = HandShape(cup = 1.0, thumb = ThumbShape(opposition = 0.5)).pose()
        // worked out apart: the ring finger on its metacarpal bent 15 (the full cup), its knuckle at 40 and 5 away
        // from the thumb, its PIP at 50
        val target = Vec3(x = -0.022921122078402006, y = 0.07952759720655415, z = 0.10246024420276707)
        val found = skeleton.reach(finger = Digit.Ring, target = target, from = from)

        found.pose.ring.metacarpalFlex shouldBe from.ring.metacarpalFlex
        found.pose.thumb shouldBe from.thumb
        found.pose.little shouldBe from.little
        found.reached shouldBe true
        degrees(found.pose.ring.mcpFlex) shouldBe (40.0 plusOrMinus 1e-6)
        degrees(found.pose.ring.mcpAbduction) shouldBe (-5.0 plusOrMinus 1e-6)
        degrees(found.pose.ring.pipFlex) shouldBe (50.0 plusOrMinus 1e-6)
    }

    "a pressing fingertip bends its last joint less, by the ratio given" {
        val found = skeleton.reach(finger = Digit.Middle, target = middleTarget, dipRatio = 0.3)

        found.reached shouldBe true
        degrees(found.pose.middle.dipFlex) shouldBe (degrees(found.pose.middle.pipFlex) * 0.3 plusOrMinus 1e-9)
    }

    "the last joint is solved as the pose holds it: at its limit where the ratio asks for more" {
        // worked out apart: the middle finger's knuckle at 20, its PIP at 80, its DIP held at 68 (1.0 of 80 is more)
        val target = Vec3(x = 0.0, y = 0.10832559772626282, z = 0.05407615846110468)
        val found = skeleton.reach(finger = Digit.Middle, target = target, dipRatio = 1.0)

        found.reached shouldBe true
        degrees(found.pose.middle.pipFlex) shouldBe (80.0 plusOrMinus 1e-6)
        degrees(found.pose.middle.dipFlex) shouldBe (68.0 plusOrMinus 1e-9)
        degrees(found.pose.middle.mcpFlex) shouldBe (20.0 plusOrMinus 1e-6)
    }

    "a last joint that cannot straighten is solved as the pose holds it: lifted to its least angle" {
        // a DIP that bends 10 at the least; worked out apart: the middle finger's knuckle at 20, its PIP at 5, its
        // DIP held at 10 (0.67 of 5 is less)
        val stiff = HandLimits.DEFAULT.copy(
            middle = HandLimits.DEFAULT.middle.copy(dipFlex = AngleRange.degrees(min = 10.0, max = 68.0)),
        )
        val target = Vec3(x = 0.0, y = 0.1800887641020563, z = 0.043420878471378)
        val found = skeleton.reach(finger = Digit.Middle, target = target, limits = stiff)

        found.reached shouldBe true
        degrees(found.pose.middle.pipFlex) shouldBe (5.0 plusOrMinus 1e-6)
        degrees(found.pose.middle.dipFlex) shouldBe (10.0 plusOrMinus 1e-9)
        degrees(found.pose.middle.mcpFlex) shouldBe (20.0 plusOrMinus 1e-6)
    }

    "a middle joint that may bend backward is not sought so: a target too far is reached for with it straight" {
        val loose = HandLimits.DEFAULT.copy(
            middle = HandLimits.DEFAULT.middle.copy(pipFlex = AngleRange.degrees(min = -30.0, max = 104.0)),
        )
        val found = skeleton.reach(finger = Digit.Middle, target = Vec3(x = 0.0, y = 0.30, z = 0.0), limits = loose)

        found.reached shouldBe false
        found.pose.middle.pipFlex shouldBe (0.0 plusOrMinus 1e-12)
        found.miss shouldBe (0.11 plusOrMinus 1e-9)
    }

    "NaN-guard: a target that is no place leaves the hand as it was, and is not reached" {
        val from = HandShape(index = FingerShape(curl = 0.4)).pose()
        val found = skeleton.reach(finger = Digit.Index, target = Vec3(x = Double.NaN, y = 0.1, z = 0.0), from = from)

        found.reached shouldBe false
        found.pose shouldBe from
        found.miss shouldBe Double.POSITIVE_INFINITY

        // a ratio of no number is the usual 0.67
        val usual = skeleton.reach(finger = Digit.Middle, target = middleTarget, dipRatio = Double.NaN)

        degrees(usual.pose.middle.pipFlex) shouldBe (60.0 plusOrMinus 1e-6)
    }

    "the thumb has no reach of its own" {
        shouldThrow<IllegalArgumentException> {
            skeleton.reach(finger = Digit.Thumb, target = Vec3.ZERO)
        }
    }
})
