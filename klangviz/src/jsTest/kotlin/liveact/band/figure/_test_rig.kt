/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.Bone
import io.peekandpoke.klang.workshop.threejs.Quaternion
import io.peekandpoke.klang.workshop.threejs.quaternion
import io.peekandpoke.kraft.addons.threejs.js.Vector3

// A figure's skeleton built in code, for specs that pose a rig without a figure's file (KLANG-00548).

/**
 * The joints of the base figure of `klangviz/figures/figure.py` (`CENTRE` and `SIDE`, a man of 1.78 m), in the
 * figure's space: x to its left, y up, z ahead. figure.py writes Blender's space (x to the left, -y ahead, z up),
 * so its (x, y, z) is (x, z, -y) here. Each joint with the joint before it; the right side is the left mirrored.
 */
private val CENTRE = listOf(
    TestJoint(name = "hips", parent = null, x = 0.0, y = 0.98, z = 0.0),
    TestJoint(name = "belly", parent = "hips", x = 0.0, y = 1.12, z = 0.0),
    TestJoint(name = "chest", parent = "belly", x = 0.0, y = 1.40, z = 0.01),
    TestJoint(name = "neck", parent = "chest", x = 0.0, y = 1.535, z = 0.01),
    TestJoint(name = "head", parent = "neck", x = 0.0, y = 1.645, z = 0.025),
)

/** The left side's joints; a parent that is not `chest` or `hips` is on the same side. */
private val LEFT = listOf(
    TestJoint(name = "shoulder", parent = "chest", x = 0.19, y = 1.445, z = 0.0),
    TestJoint(name = "elbow", parent = "shoulder", x = 0.245, y = 1.15, z = -0.01),
    TestJoint(name = "wrist", parent = "elbow", x = 0.265, y = 0.90, z = 0.05),
    TestJoint(name = "hand", parent = "wrist", x = 0.27, y = 0.75, z = 0.075),
    TestJoint(name = "hip", parent = "hips", x = 0.092, y = 0.92, z = 0.0),
    TestJoint(name = "knee", parent = "hip", x = 0.10, y = 0.52, z = 0.01),
    TestJoint(name = "ankle", parent = "knee", x = 0.105, y = 0.085, z = -0.015),
    TestJoint(name = "toe", parent = "ankle", x = 0.118, y = 0.035, z = 0.17),
)

/** How far below its joint the hips' bone starts, as figure.py's `make_rig` has it (the root bone's own length). */
private const val HIPS_BONE = 0.10

/** A joint of the test skeleton: where it is at rest, in the figure's space, and the joint before it. */
private class TestJoint(val name: String, val parent: String?, val x: Double, val y: Double, val z: Double)

/** Every joint of the test skeleton, parents first, the left side then the right. */
private fun testJoints(): List<TestJoint> = CENTRE + listOf("L" to 1.0, "R" to -1.0).flatMap { (side, sign) ->
    LEFT.map { j ->
        TestJoint(
            name = j.name + side,
            parent = if (j.parent == "chest" || j.parent == "hips") j.parent else j.parent + side,
            x = j.x * sign,
            y = j.y,
            z = j.z,
        )
    }
}

/**
 * A rig on the members' skeleton, built in code: no mesh, no skin, no eyes; three.js must be loaded (`Three.addon`).
 * Its bones are as a member's `.glb` has them: one for each joint, named after the joint it ends at and starting at
 * the joint before it (the hips' bone [HIPS_BONE] below the hips' joint), each with its own y along it. The root
 * stands at [x], [z] on the floor, turned by [turn] about the up axis, so a spec sees whether a move keeps to the
 * figure's own axes or to the world's.
 *
 * Parity with the real figures: compared by hand on 2026-12-16 (the joints' table of each member's `.glb`, read from
 * the file's JSON, against this one): all six members have these bones with these parents (Rune has eight bones of
 * hair besides), and each bone at rest points as here within 15 degrees, the toes within 30 (each member shapes its
 * feet). The members differ in measure, not in shape: a sign or an axis that holds here holds for them. Compare
 * again when figure.py's skeleton changes.
 */
fun testRig(x: Double = 0.0, z: Double = 0.0, turn: Double = 0.0): Rig {
    val root = Three.addon.createObject3D()

    root.position.set(x, 0.0, z)
    root.rotation.y = turn
    val joints = testJoints()
    val at = joints.associate { it.name to vec(it.x, it.y, it.z) }
    val bones = mutableMapOf<String, Bone>()
    val turns = mutableMapOf<String, Quaternion>()
    val lengths = mutableMapOf<String, Double>()

    for (joint in joints) {
        val end = at.getValue(joint.name)
        val start = joint.parent?.let { at.getValue(it) } ?: vec(end.x, end.y - HIPS_BONE, end.z)
        val along: Vector3 = end.clone().sub(start)
        val bone = Three.addon.create<Bone>("Bone")
        // the bone's own y along it, in the figure's space
        val inFigure = quat().setFromUnitVectors(vec(0.0, 1.0, 0.0), along.clone().normalize())

        bone.name = joint.name

        if (joint.parent == null) {
            bone.position.copy(start)
            bone.quaternion.copy(inFigure)
            root.add(bone)
        } else {
            val parent = joint.parent
            // a child starts where its parent ends: along the parent's own y, as far as the parent is long
            bone.position.set(0.0, lengths.getValue(parent), 0.0)
            bone.quaternion.copy(turns.getValue(parent).clone().invert().multiply(inFigure))
            bones.getValue(parent).add(bone)
        }

        bones[joint.name] = bone
        turns[joint.name] = inFigure
        lengths[joint.name] = along.length()
    }

    return Rig(root)
}
