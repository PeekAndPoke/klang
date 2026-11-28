/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import kotlin.math.exp

class SoftAimSpec : StringSpec({

    val here = Vec3(x = 0.0, y = 1.0, z = 0.0)
    val there = Vec3(x = 1.0, y = 1.0, z = 0.0)

    "a new shot aims where the hands are, and the camera stands against that place" {
        val aim = SoftAim()

        aim.next(of = "a", t = 3.0, hands = here) shouldBe here
        aim.start shouldBe here
    }

    "the aim goes softly: in 0.8 s, frame by frame, about two thirds of the way to where the hands are" {
        val aim = SoftAim()

        aim.next(of = "a", t = 3.0, hands = here)

        var now = here

        for (frame in 1..48) {
            now = aim.next(of = "a", t = 3.0 + frame / 60.0, hands = there)
        }

        now.x shouldBe (0.632 plusOrMinus 0.01)
        now.y shouldBe (1.0 plusOrMinus 1e-12)
        // the camera stays where the shot began
        aim.start shouldBe here
    }

    "how far the aim goes does not hang on how many frames the time is cut into" {
        val once = SoftAim()
        val twice = SoftAim()

        once.next(of = "a", t = 3.0, hands = here)
        twice.next(of = "a", t = 3.0, hands = here)
        twice.next(of = "a", t = 3.1, hands = there)

        twice.next(of = "a", t = 3.2, hands = there).x shouldBe (once.next(of = "a", t = 3.2, hands = there).x plusOrMinus 1e-12)
    }

    "in the same moment again the aim does not move" {
        val aim = SoftAim()

        aim.next(of = "a", t = 3.0, hands = here)
        aim.next(of = "a", t = 3.0, hands = there) shouldBe here
    }

    "another shot starts anew where the hands are" {
        val aim = SoftAim()

        aim.next(of = "a", t = 3.0, hands = here)
        aim.next(of = "b", t = 3.1, hands = there) shouldBe there
        aim.start shouldBe there
    }

    "a moment that does not follow on (the time went back, or jumped) starts anew" {
        val back = SoftAim()

        back.next(of = "a", t = 3.0, hands = here)
        back.next(of = "a", t = 2.9, hands = there) shouldBe there

        // more than half a second later: a jump
        val jump = SoftAim()

        jump.next(of = "a", t = 3.0, hands = here)
        jump.next(of = "a", t = 3.6, hands = there) shouldBe there

        // half a second later: it follows on
        val near = SoftAim()

        near.next(of = "a", t = 3.0, hands = here)
        near.next(of = "a", t = 3.5, hands = there).x shouldBe ((1 - exp(-0.5 / 0.8)) plusOrMinus 1e-12)
    }

    "a time of no number starts anew (NaN-guard)" {
        val aim = SoftAim()

        aim.next(of = "a", t = 3.0, hands = here)
        aim.next(of = "a", t = Double.NaN, hands = there) shouldBe there
        aim.next(of = "a", t = 3.1, hands = here) shouldBe here
    }

    "hands of no number once: the next frame starts anew where the hands are (NaN-guard)" {
        val aim = SoftAim()

        aim.next(of = "a", t = 3.0, hands = here)
        aim.next(of = "a", t = 3.1, hands = Vec3(x = Double.NaN, y = 1.0, z = 0.0))
        aim.next(of = "a", t = 3.2, hands = there) shouldBe there
    }

    "a close shot for one who plays the other way round: the other hand, from the other side" {
        val fretting = HandLook(aim = HandAim.Left, from = Triple(0.3, 0.2, 0.7), fov = 30.0, words = "w")
        val mirrored = fretting.mirrored()

        mirrored.aim shouldBe HandAim.Right
        mirrored.from shouldBe Triple(-0.3, 0.2, 0.7)
        mirrored.fov shouldBe 30.0
        HandLook(aim = HandAim.Right, from = Triple(0.0, 0.0, 1.0), fov = 30.0, words = "w").mirrored().aim shouldBe HandAim.Left
        HandLook(aim = HandAim.Both, from = Triple(0.0, 0.0, 1.0), fov = 30.0, words = "w").mirrored().aim shouldBe HandAim.Both
    }
})
