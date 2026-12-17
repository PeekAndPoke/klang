/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.X_AXIS
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.Z_AXIS
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.viz.liveact.withThree
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.dot
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.klang.workshop.threejs.worldToLocal
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import kotlin.math.atan2

/** Where [p] (a point in the world) is in the figure's space. */
private fun Rig.inFigure(p: Vector3): Vector3 = root.worldToLocal(p.clone())

/** Where the point [local] of the bone [name] (in the bone's own space) is just now, in the figure's space. */
private fun Rig.pointOf(name: String, local: Vector3): Vector3 {
    update()

    return inFigure(bone(name).localToWorld(local.clone()))
}

/** A point [along] the bone [name] from its start, on its own y, in the figure's space: where its end goes. */
private fun Rig.tipOf(name: String, along: Double = 0.1): Vector3 = pointOf(name, vec(0.0, along, 0.0))

/** Where the bone [name] starts just now, in the figure's space. */
private fun Rig.startOf(name: String): Vector3 {
    update()

    return inFigure(at(name))
}

/** Which way the face looks just now, in the figure's space: its turn to the left (radians, as `atan2(x, z)`). */
private fun Rig.faceYaw(): Double {
    update()

    val inWorld = faceAhead.clone().applyQuaternion(bone("head").getWorldQuaternion(quat()))
    val ahead = inWorld.applyQuaternion(root.getWorldQuaternion(quat()).invert())

    return atan2(ahead.x, ahead.z)
}

/** A rig standing somewhere off the origin and turned, so that the figure's axes are not the world's. */
private fun placedRig(): Rig = testRig(x = 1.5, z = -2.0, turn = 2.2).also {
    it.reset()
    it.update()
}

/**
 * The rig's conventions (KLANG-00548), on a rig built in code with the members' skeleton ([testRig]): which way a
 * turn about each of the figure's axes moves a bone, the hollow back of [walkHips], how far [Rig.faceTo] turns a
 * head, and where [Rig.hand] puts a hand. A check for the future: a pose that relies on a sign relies on these.
 * The figure's space: x to its left, y up, z ahead. The expected values are worked out by hand from the base
 * figure's joints (`klangviz/figures/figure.py`), never read from the code they guard.
 */
class RigConventionsSpec : StringSpec({

    "a positive turn about the figure's x bends the hips, the belly, the chest and the head forward, a negative one back" {
        withThree { three ->
            Three.addon = three

            for (name in listOf("hips", "belly", "chest", "head")) {
                for (sign in listOf(1.0, -1.0)) {
                    val rig = placedRig()
                    val before = rig.tipOf(name)

                    rig.turn(name, X_AXIS, 0.3 * sign)

                    val after = rig.tipOf(name)

                    withClue("$name turned by ${0.3 * sign}: its end from z ${before.z} to ${after.z}") {
                        // 10 cm along a bone that stands about upright, turned by 0.3: about 3 cm ahead or back
                        ((after.z - before.z) * sign) shouldBeGreaterThan 0.02
                    }
                }
            }
        }
    }

    "a positive turn about the figure's y turns the chest to its left: the left shoulder goes back, the right one ahead" {
        withThree { three ->
            Three.addon = three

            val rig = placedRig()
            // the arm's first bone starts at the shoulder
            val left = rig.startOf("elbowL")
            val right = rig.startOf("elbowR")

            rig.turn("chest", Y_AXIS, 0.3)

            withClue("the left shoulder, 19 cm to the left of the middle, goes back by about 19 cm * sin(0.3)") {
                (rig.startOf("elbowL").z - left.z) shouldBeLessThan -0.04
            }

            withClue("the right shoulder goes ahead as far") {
                (rig.startOf("elbowR").z - right.z) shouldBeGreaterThan 0.04
            }
        }
    }

    "a positive turn about the figure's z (ahead) lifts the left hip and drops the right one" {
        withThree { three ->
            Three.addon = three

            val rig = placedRig()
            // the leg's first bone starts at the hip joint
            val left = rig.startOf("kneeL")
            val right = rig.startOf("kneeR")

            rig.turn("hips", Z_AXIS, 0.1)

            withClue("the left hip joint, 9 cm to the left of the turn, rises by about 9 cm * sin(0.1)") {
                (rig.startOf("kneeL").y - left.y) shouldBeGreaterThan 0.005
            }

            withClue("the right one drops as far") {
                (rig.startOf("kneeR").y - right.y) shouldBeLessThan -0.005
            }
        }
    }

    "a hollow back (walkHips with tip > 0): the pelvis tips, the small of the back half as far, the ribs stay" {
        withThree { three ->
            Three.addon = three

            // (the maintainer, 2026-12-17: "the upper body is leaning forward, which looks like an old lady walking.
            // So the arch of the back has to be in the lower back")
            val hollow = HipMotion(
                sway = 0.0, lower = 0.0, yaw = 0.0, roll = 0.0, waist = 0.0, chestYaw = 0.0, chestRoll = 0.0,
                tip = 0.2,
            )
            val rig = placedRig()
            // a point 12 cm ahead of where the hips' bone ends (the pelvis), held by the hips' bone
            val front = rig.bone("hips").worldToLocal(rig.root.localToWorld(rig.pelvis.clone().add(vec(0.0, 0.0, 0.12))))
            val frontBefore = rig.pointOf("hips", front)
            val hipsBefore = rig.startOf("hips")
            val above = listOf("chest", "neck", "head", "shoulderL", "shoulderR")
            val aboveBefore = above.map { rig.startOf(it) }
            val beltBefore = rig.startOf("belly")
            val crownBefore = rig.tipOf("head", along = 0.11)
            val chestUpBefore = rig.tipOf("chest", along = 0.1)

            walkHips(rig = rig, motion = hollow)

            val frontAfter = rig.pointOf("hips", front)
            val hipsAfter = rig.startOf("hips")

            withClue("the front of the pelvis drops, the pelvis tipped forward") {
                (frontAfter.y - frontBefore.y) shouldBeLessThan -0.015
            }

            withClue("the bottom goes back: the hips' bone of 10 cm turned by 0.2, the belly's of 14 cm by 0.1: 3.4 cm") {
                (hipsAfter.z - hipsBefore.z) shouldBe (-0.034 plusOrMinus 0.002)
                (hipsAfter.x - hipsBefore.x) shouldBe (0.0 plusOrMinus 1e-6)
            }

            withClue("the small of the back leans half as far: its 14 cm by 0.1, the waist 1.4 cm behind the ribs' foot") {
                (rig.startOf("belly").z - beltBefore.z) shouldBe (-0.014 plusOrMinus 0.001)
            }

            for ((i, name) in above.withIndex()) {
                withClue("the $name stays where it stood: the bend is all below the ribs") {
                    rig.startOf(name).distanceTo(aboveBefore[i]) shouldBeLessThan 1e-6
                }
            }

            withClue("the chest and the head stand as upright as they did") {
                rig.tipOf("chest", along = 0.1).distanceTo(chestUpBefore) shouldBeLessThan 1e-6
                rig.tipOf("head", along = 0.11).distanceTo(crownBefore) shouldBeLessThan 1e-6
            }
        }
    }

    "the hollow back as the walk works it out (HipMotion.at, the back as hollow as 1) leaves the head where it stood" {
        withThree { three ->
            Three.addon = three

            val rig = placedRig()
            val motion = HipMotion.at(stride = 0.0, going = 1.0, amount = 0.0, s = rig.s, hipHalf = rig.hipHalf, hollow = 1.0)
            val headBefore = rig.tipOf("head", along = 0.11)
            val hipsBefore = rig.startOf("hips")

            walkHips(rig = rig, motion = motion)

            withClue("the head over the feet as before, the hips behind where they were") {
                rig.tipOf("head", along = 0.11).distanceTo(headBefore) shouldBeLessThan 1e-6
                (rig.startOf("hips").z - hipsBefore.z) shouldBeLessThan -0.03
            }
        }
    }

    "faceTo never turns the head further than about 72 degrees to a side, nor further than it is asked to" {
        withThree { three ->
            Three.addon = three

            // behind the figure, to its left and to its right: some 110 degrees round
            for (sign in listOf(1.0, -1.0)) {
                val rig = placedRig()
                val behind = rig.root.localToWorld(vec(3.0 * sign, 1.6, -1.0))

                rig.faceTo(target = behind, w = 1.0)

                withClue("a look behind, to the side ${if (sign > 0) "left" else "right"}") {
                    (rig.faceYaw() * sign) shouldBe (1.25 plusOrMinus 0.01)
                }
            }

            val rig = placedRig()

            rig.faceTo(target = rig.root.localToWorld(vec(3.0, 1.6, -1.0)), w = 1.0, most = 0.6)

            withClue("a look held to 0.6 to the side") {
                rig.faceYaw() shouldBe (0.6 plusOrMinus 0.01)
            }
        }
    }

    "hand puts the wrist on a target within the arm's reach, the elbow bent toward the pole" {
        withThree { three ->
            Three.addon = three

            for (side in Side.entries) {
                val rig = placedRig()
                val sign = side.sign
                val shoulder = rig.at("elbow$side")
                // 44 cm from the shoulder, down, ahead and out: the arm (30 cm and 26 cm) reaches it bent
                val target = shoulder.clone().add(rig.dir(0.1 * sign, -0.3, 0.3).multiplyScalar(0.44))
                val pole = rig.dir(sign, 0.0, 0.0)

                rig.hand(side = side, target = target, pole = pole)
                rig.update()

                withClue("$side: the wrist on the target") {
                    rig.at("hand$side").distanceTo(target) shouldBe (0.0 plusOrMinus 1e-3)
                }

                val along = target.clone().sub(shoulder).normalize()
                val elbow = rig.at("wrist$side").sub(shoulder)
                val off = elbow.clone().addScaledVector(along, -elbow.dot(along))

                withClue("$side: the elbow out of the line from the shoulder to the wrist, toward the pole") {
                    off.dot(pole) shouldBeGreaterThan 0.05
                }
            }
        }
    }

    "hand stops at full stretch, toward the target, where the target is beyond the arm's reach" {
        withThree { three ->
            Three.addon = three

            for (side in Side.entries) {
                val rig = placedRig()
                val shoulder = rig.at("elbow$side")
                // the arm from the shoulder to the wrist: 30 cm and 26 cm in the base figure
                val upper = shoulder.distanceTo(rig.at("wrist$side"))
                val lower = rig.at("wrist$side").distanceTo(rig.at("hand$side"))
                val along = rig.dir(0.2 * side.sign, -0.2, 1.0)
                val target = shoulder.clone().addScaledVector(along, 1.5)

                rig.hand(side = side, target = target, pole = rig.dir(0.0, -1.0, 0.0))
                rig.update()

                val wrist = rig.at("hand$side")

                withClue("$side: the arm stretched out (${upper + lower} m)") {
                    shoulder.distanceTo(wrist) shouldBe ((upper + lower) plusOrMinus 2e-3)
                }

                withClue("$side: straight toward the target") {
                    wrist.clone().sub(shoulder).normalize().dot(along) shouldBe (1.0 plusOrMinus 1e-4)
                }
            }
        }
    }
})
