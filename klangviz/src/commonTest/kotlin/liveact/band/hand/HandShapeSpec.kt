/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import kotlin.math.PI

class HandShapeSpec : StringSpec({

    fun degrees(radians: Double): Double = radians * 180.0 / PI

    /** [angle] (radians) lies within [min] and [max] degrees, with a hair's room for rounding. */
    fun within(angle: Double, min: Double, max: Double) {
        degrees(angle) shouldBeGreaterThanOrEqual min - 1e-9
        degrees(angle) shouldBeLessThanOrEqual max + 1e-9
    }

    /** The limits written out by hand from the sources (KLANG-00495), per finger: CMC, MCP, abduction, PIP, DIP. */
    val fingerLimits: Map<Digit, List<Pair<Double, Double>>> = mapOf(
        Digit.Index to listOf(0.0 to 11.0, -20.0 to 80.0, -25.0 to 25.0, 0.0 to 104.0, 0.0 to 68.0),
        Digit.Middle to listOf(0.0 to 7.0, -20.0 to 85.0, -20.0 to 20.0, 0.0 to 104.0, 0.0 to 68.0),
        Digit.Ring to listOf(0.0 to 15.0, -20.0 to 90.0, -20.0 to 20.0, 0.0 to 104.0, 0.0 to 68.0),
        Digit.Little to listOf(0.0 to 25.0, -20.0 to 95.0, -30.0 to 30.0, 0.0 to 104.0, 0.0 to 68.0),
    )

    fun withinLimits(pose: HandPose) {
        within(pose.thumb.cmcRadial, min = -10.0, max = 63.0)
        within(pose.thumb.cmcPalmar, min = 0.0, max = 61.0)
        within(pose.thumb.cmcRotation, min = 0.0, max = 60.0)
        within(pose.thumb.mcpFlex, min = -10.0, max = 60.0)
        within(pose.thumb.ipFlex, min = -15.0, max = 88.0)

        for ((digit, limits) in fingerLimits) {
            val finger = pose.finger(digit)
            val angles = listOf(finger.metacarpalFlex, finger.mcpFlex, finger.mcpAbduction, finger.pipFlex, finger.dipFlex)

            for ((angle, range) in angles.zip(limits)) {
                within(angle, min = range.first, max = range.second)
            }
        }
    }

    "every preset's pose stays within the joints' limits" {
        for (preset in HandPreset.entries) {
            withinLimits(preset.shape.pose())
        }
    }

    "shapes beyond their ranges, and a pose beyond the limits, are held within the limits" {
        val wild = FingerShape(curl = 5.0, hook = -3.0, spread = 9.0)
        val shapes = listOf(
            HandShape(
                thumb = ThumbShape(opposition = 4.0, flex = 4.0),
                index = wild,
                middle = wild,
                ring = wild,
                little = wild,
                cup = 7.0,
                grip = 3.0,
                dipRatio = 3.0,
            ),
            HandShape(
                thumb = ThumbShape(opposition = -4.0, flex = -4.0),
                index = FingerShape(curl = -1.0, hook = 2.0, spread = -9.0),
                little = FingerShape(spread = -9.0),
                cup = -1.0,
                grip = -1.0,
                dipRatio = -1.0,
            ),
        )

        for (shape in shapes) {
            withinLimits(shape.pose())
        }

        val far = FingerPose(metacarpalFlex = 9.0, mcpFlex = -9.0, mcpAbduction = 9.0, pipFlex = -9.0, dipFlex = 9.0)
        val clamped = HandLimits.DEFAULT.clamp(
            HandPose(
                thumb = ThumbPose(cmcRadial = 9.0, cmcPalmar = -9.0, cmcRotation = 9.0, mcpFlex = -9.0, ipFlex = 9.0),
                index = far,
                middle = far,
                ring = far,
                little = far,
            ),
        )

        withinLimits(clamped)
        degrees(clamped.index.metacarpalFlex) shouldBe (11.0 plusOrMinus 1e-9)
        degrees(clamped.index.mcpFlex) shouldBe (-20.0 plusOrMinus 1e-9)
        degrees(clamped.little.mcpAbduction) shouldBe (30.0 plusOrMinus 1e-9)
        degrees(clamped.thumb.ipFlex) shouldBe (88.0 plusOrMinus 1e-9)
        degrees(clamped.thumb.mcpFlex) shouldBe (-10.0 plusOrMinus 1e-9)
    }

    "a full curl closes the finger as far as it goes, the DIP held at 68 although 2/3 of the PIP is more" {
        val pose = HandShape(index = FingerShape(curl = 1.0)).pose()

        degrees(pose.index.mcpFlex) shouldBe (80.0 plusOrMinus 1e-9)
        degrees(pose.index.pipFlex) shouldBe (104.0 plusOrMinus 1e-9)
        degrees(pose.index.dipFlex) shouldBe (68.0 plusOrMinus 1e-9)
        // the others untouched: straight
        pose.middle.pipFlex shouldBe 0.0
    }

    "a half curl bends each joint half its range, the DIP 0.67 of the PIP" {
        val pose = HandShape(middle = FingerShape(curl = 0.5)).pose()

        degrees(pose.middle.mcpFlex) shouldBe (42.5 plusOrMinus 1e-9)
        degrees(pose.middle.pipFlex) shouldBe (52.0 plusOrMinus 1e-9)
        degrees(pose.middle.dipFlex) shouldBe (34.84 plusOrMinus 1e-9)

        val pressing = HandShape(middle = FingerShape(curl = 0.5), dipRatio = 0.4).pose()

        degrees(pressing.middle.dipFlex) shouldBe (20.8 plusOrMinus 1e-9)
    }

    "a hook keeps the knuckle straight and bends the middle joint" {
        val pose = HandShape(ring = FingerShape(hook = 1.0)).pose()

        pose.ring.mcpFlex shouldBe (0.0 plusOrMinus 1e-12)
        degrees(pose.ring.pipFlex) shouldBe (104.0 plusOrMinus 1e-9)

        val half = HandShape(ring = FingerShape(curl = 0.5, hook = 0.5)).pose()

        // the knuckle 0.5 * 0.5 of its 90, the PIP 0.5 + 0.5 * 0.5 of its 104
        degrees(half.ring.mcpFlex) shouldBe (22.5 plusOrMinus 1e-9)
        degrees(half.ring.pipFlex) shouldBe (78.0 plusOrMinus 1e-9)
    }

    "at spread 0 the fingers stand parallel to the middle one, their fan undone; spread 1 takes each away" {
        val together = HandShape().pose()

        degrees(together.index.mcpAbduction) shouldBe (-7.0 plusOrMinus 1e-9)
        degrees(together.middle.mcpAbduction) shouldBe (0.0 plusOrMinus 1e-9)
        degrees(together.ring.mcpAbduction) shouldBe (6.0 plusOrMinus 1e-9)
        degrees(together.little.mcpAbduction) shouldBe (14.0 plusOrMinus 1e-9)

        val apart = HandShape(index = FingerShape(spread = 1.0), little = FingerShape(spread = 1.0)).pose()

        // away from the middle finger: the index radially (+), the little finger ulnarly (-)
        degrees(apart.index.mcpAbduction) shouldBe (18.0 plusOrMinus 1e-9)
        degrees(apart.little.mcpAbduction) shouldBe (-16.0 plusOrMinus 1e-9)

        // pressed toward the middle finger as far as it goes: the little finger's 14 + 30 is held at 30
        degrees(HandShape(little = FingerShape(spread = -1.0)).pose().little.mcpAbduction) shouldBe (30.0 plusOrMinus 1e-9)
    }

    "the cup bends the metacarpals at their bases, the little finger's most" {
        val pose = HandShape(cup = 1.0).pose()

        degrees(pose.index.metacarpalFlex) shouldBe (11.0 plusOrMinus 1e-9)
        degrees(pose.middle.metacarpalFlex) shouldBe (7.0 plusOrMinus 1e-9)
        degrees(pose.ring.metacarpalFlex) shouldBe (15.0 plusOrMinus 1e-9)
        degrees(pose.little.metacarpalFlex) shouldBe (25.0 plusOrMinus 1e-9)
    }

    "the grip closes every finger and the thumb the rest of the way" {
        val pose = HandShape(index = FingerShape(curl = 0.5), grip = 0.5).pose()

        // 0.5 + 0.5 * 0.5 of the index's 80 and 104
        degrees(pose.index.mcpFlex) shouldBe (60.0 plusOrMinus 1e-9)
        degrees(pose.index.pipFlex) shouldBe (78.0 plusOrMinus 1e-9)
        degrees(pose.little.mcpFlex) shouldBe (47.5 plusOrMinus 1e-9)
        degrees(pose.thumb.mcpFlex) shouldBe (30.0 plusOrMinus 1e-9)
    }

    "the thumb goes from out to the side to opposed, turning about its axis, and bends with its flex" {
        val out = HandShape().pose().thumb

        degrees(out.cmcRadial) shouldBe (45.0 plusOrMinus 1e-9)
        degrees(out.cmcPalmar) shouldBe (10.0 plusOrMinus 1e-9)
        out.cmcRotation shouldBe (0.0 plusOrMinus 1e-12)

        val opposed = HandShape(thumb = ThumbShape(opposition = 1.0)).pose().thumb

        degrees(opposed.cmcRadial) shouldBe (20.0 plusOrMinus 1e-9)
        degrees(opposed.cmcPalmar) shouldBe (55.0 plusOrMinus 1e-9)
        degrees(opposed.cmcRotation) shouldBe (60.0 plusOrMinus 1e-9)

        val bent = HandShape(thumb = ThumbShape(flex = 1.0)).pose().thumb

        degrees(bent.cmcRadial) shouldBe (15.0 plusOrMinus 1e-9)
        degrees(bent.mcpFlex) shouldBe (60.0 plusOrMinus 1e-9)
        degrees(bent.ipFlex) shouldBe (88.0 plusOrMinus 1e-9)
    }

    "NaN-guard: a shape of no numbers is the hand at rest, the DIP's ratio the usual one; an angle of no number is 0" {
        val nan = Double.NaN
        val none = FingerShape(curl = nan, hook = nan, spread = nan)
        val pose = HandShape(
            thumb = ThumbShape(opposition = nan, flex = nan),
            index = none,
            middle = none,
            ring = none,
            little = none,
            cup = nan,
            grip = nan,
            dipRatio = nan,
        ).pose()

        pose shouldBe HandShape().pose()

        val half = HandShape(index = FingerShape(curl = 0.5), dipRatio = nan).pose()

        degrees(half.index.dipFlex) shouldBe (34.84 plusOrMinus 1e-9)

        AngleRange.degrees(min = 0.0, max = 90.0).clamp(nan) shouldBe 0.0
        // a range that does not reach 0: its nearest end
        AngleRange.degrees(min = 10.0, max = 90.0).clamp(nan) shouldBe (10.0 * PI / 180.0 plusOrMinus 1e-15)
    }
})
