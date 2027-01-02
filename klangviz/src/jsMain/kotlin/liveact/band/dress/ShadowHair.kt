/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.dress

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.InstancedMesh
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.colorWrite
import io.peekandpoke.klang.workshop.threejs.createInstancedMesh
import io.peekandpoke.klang.workshop.threejs.createLatheGeometry
import io.peekandpoke.klang.workshop.threejs.cross
import io.peekandpoke.klang.workshop.threejs.depthWrite
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.klang.workshop.threejs.lerp
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.kraft.addons.threejs.js.MaterialParameters
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.Vector2
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.PI
import kotlin.math.sin

/**
 * Hair that is seen only as a shadow: Medusa's snakes on the head of [rig], writhing (see [MedusaHair]). They are
 * not drawn, but they stand in the lamps' light: so the figure wears its hair as ever, and its shadow on the wall
 * behind the stage, and on the floor, has snakes for hair (the maintainer, 2026-11-17: "moving medusa hair, like
 * snakes, but only in the shadow on the backwall").
 *
 * Each snake's own head does not go with her head: when she nods or turns it stays where it was and finds its place
 * again, and only when its body is stretched straight is it pulled along (the maintainer, 2026-11-17: "imagine
 * every snake head having its own mind of where to move").
 *
 * [shown]: draws them as well, to look at them (`?snakes`).
 *
 * Each snake ends in a head of its own: wider than its neck, flat, a blunt snout, and now and then a forked tongue
 * flicking out of it (the maintainer, 2026-12-11: "can we give Runes Medusa hair real snake heads ... Does not need
 * to be too detailed as it is only seen in the shadows / ghosts"). The head lies flat across the front lamp's light,
 * so its shadow on the wall behind shows it wide.
 *
 * The bodies are one mesh drawn many times over (a piece of a snake's body each), the heads one more and the tongues
 * one more, so they cost three draws for the picture and three for each lamp's shadow.
 */
class ShadowHair(val rig: Rig, shown: Boolean) {
    private val hair = MedusaHair()

    /** The pieces of one snake's body: one between each two joints. */
    private val pieces = hair.joints - 1

    private val mesh: InstancedMesh
    private val heads: InstancedMesh
    private val tongues: InstancedMesh

    /** All of the snakes, beside the figure in its scene. */
    val drawn: List<Object3D> get() = listOf(mesh, heads, tongues)

    /** How long the head's bone is and how large the head, in the world. */
    private val bone: Double
    private val radius: Double

    /** How the head's bone is turned against the figure at rest. */
    private val headAtRest = rig.restTurn("head")

    /**
     * Where each snake's own head is, in the world, and the moment it was set: the one thing here that goes on
     * from the frame before. A snake's head has a mind of its own (see [pulledHead]); a still, whose time stands,
     * shows it where it wants to be.
     */
    private val tips = arrayOfNulls<HairPoint>(hair.snakes)
    private var last: Double? = null

    private val place = mat4()
    private val turn = quat()

    /** How a snake's head is turned: its own, as [turn] holds the head the snakes grow on while they are set. */
    private val facing = quat()
    private val size = vec()

    init {
        val stage = rig.root.parent ?: error("The figure stands on no stage")
        val material = Three.addon.createMeshBasicMaterial(jsObject<MaterialParameters> { color = 0x101014 })

        if (!shown) {
            // nothing of it reaches the picture; the lamps' shadows are drawn from its shape alone
            material.colorWrite = false
            material.depthWrite = false
        }

        // one piece: a round stick one long and one thick, standing on its foot
        val stick = Three.addon.createCylinderGeometry(radiusTop = 0.5, radiusBottom = 0.5, height = 1.0, radialSegments = 6)

        stick.translate(x = 0.0, y = 0.5, z = 0.0)

        // a head: turned about its length from the neck (at 0) to the snout (at 1), widest behind the jaws; one
        // across at its widest
        val profile = HEAD_SHAPE.map { (along, across) -> Three.addon.createVector2(across, along) }
        val head = Three.addon.createLatheGeometry(points = profile.toTypedArray<Vector2>(), segments = 10)

        mesh = shadowOnly(Three.addon.createInstancedMesh(geometry = stick, material = material, count = hair.snakes * pieces), stage)
        heads = shadowOnly(Three.addon.createInstancedMesh(geometry = head, material = material, count = hair.snakes), stage)
        tongues = shadowOnly(Three.addon.createInstancedMesh(geometry = stick, material = material, count = hair.snakes * 2), stage)

        val grown = rig.root.scale.y

        bone = rig.restStart("head").distanceTo(rig.restTail("head")) * grown
        radius = HEAD * rig.s
    }

    /** [mesh] on the [stage], throwing shadows, drawn wherever it is. */
    private fun shadowOnly(mesh: InstancedMesh, stage: Object3D): InstancedMesh {
        mesh.castShadow = true
        mesh.receiveShadow = false
        mesh.frustumCulled = false
        stage.add(mesh)

        return mesh
    }

    /** The snakes at [t] (seconds), on the head as it is held right now: call it once the figure's pose is set. */
    fun update(t: Double) {
        val held = rig.bone("head").getWorldQuaternion(turn)
        // the head's middle: where the head's bone ends
        val middle = rig.at("head").addScaledVector(vec(0.0, 1.0, 0.0).applyQuaternion(held), bone)
        // how the head would be held if it only went with the figure as a whole: a snake's own head keeps to that,
        // and does not nod or turn with the head it grows on
        val calm = rig.root.getWorldQuaternion(quat()).multiply(headAtRest)
        // a moment that does not follow the last one (the first, a jump in the song): every snake is where it wants
        val dt = sinceLast(last = last, t = t, most = MOMENT)
        val anew = dt == null
        val tipJoint = hair.joints - 1

        last = t

        for (snake in 0 until hair.snakes) {
            val shape = (0 until hair.joints).map { joint ->
                val p = hair.at(snake = snake, joint = joint, t = t)

                vec(p.x, p.y, p.z)
            }
            val root = shape[0].clone().applyQuaternion(held).multiplyScalar(radius).add(middle)
            val wants = shape[tipJoint].clone().applyQuaternion(calm).multiplyScalar(radius).add(middle)
            val before = tips[snake]
            val tip = pulledHead(
                head = if (anew || before == null) wants.point() else before,
                wants = wants.point(),
                root = root.point(),
                reach = REACH * hair.length * radius,
                dt = dt ?: 0.0,
            )

            tips[snake] = tip

            // each point of the body: with the head it grows on near the root, with its own head near the tip
            val points = shape.mapIndexed { joint, p ->
                val grown = p.clone().applyQuaternion(held).multiplyScalar(radius).add(middle)
                val own = p.clone().sub(shape[tipJoint]).applyQuaternion(calm).multiplyScalar(radius).add(vec(tip.x, tip.y, tip.z))

                grown.lerp(own, hair.free(joint))
            }

            for (joint in 1 until hair.joints) {
                val from = points[joint - 1]
                val to = points[joint]
                val along = joint.toDouble() / tipJoint
                // thinner toward the tip
                val thick = radius * (THICK - (THICK - THIN) * along)

                set(index = snake * pieces + joint - 1, from = from, to = to, thick = thick)

                if (joint == tipJoint) {
                    head(snake = snake, neck = to, on = to.clone().sub(from).normalize(), t = t)
                }
            }
        }

        mesh.instanceMatrix.needsUpdate = true
        heads.instanceMatrix.needsUpdate = true
        tongues.instanceMatrix.needsUpdate = true
    }

    /**
     * The head of [snake] at [t], on its [neck], looking [on] (the way its body runs at the tip): lying flat across
     * the front lamp's light (its width across the way to the wall), its tongue out now and then.
     */
    private fun head(snake: Int, neck: Vector3, on: Vector3, t: Double) {
        val long = HEAD_LONG * radius
        val from = neck.clone().addScaledVector(on, -HEAD_SINK * long)
        // the head's own width: across the way it looks and the way to the wall; where it looks at the wall itself,
        // as it falls
        val wide = on.clone().cross(TOWARD_WALL)
        val lies = wide.length() > 1e-3
        val along = quat().setFromUnitVectors(Y_AXIS, on)

        if (lies) {
            val across = vec(1.0, 0.0, 0.0).applyQuaternion(along)

            facing.setFromUnitVectors(across, wide.normalize()).multiply(along)
        } else {
            facing.copy(along)
        }

        place.compose(position = from, quaternion = facing, scale = size.set(HEAD_WIDE * radius, long, HEAD_HIGH * radius))
        heads.setMatrixAt(snake, place)

        // the tongue: out from the snout in two forks, for a moment, at each snake's own pace
        val every = TONGUE_EVERY + TONGUE_SPREAD * (snake % 3)
        val now = ((t + snake * 0.73) / every).mod(1.0)
        val out = if (now < TONGUE_OUT) sin(PI * now / TONGUE_OUT) else 0.0
        val snout = from.clone().addScaledVector(on, long)
        val tongueSide = if (lies) wide else vec(1.0, 0.0, 0.0)

        for (side in 0..1) {
            val fork = on.clone().addScaledVector(tongueSide, if (side == 0) -TONGUE_FORK else TONGUE_FORK).normalize()
            val tip = snout.clone().addScaledVector(fork, out * TONGUE_LONG * radius)

            if (out > 0.0) {
                setOn(tongues, index = snake * 2 + side, from = snout, to = tip, thick = TONGUE_THICK * radius)
            } else {
                tongues.setMatrixAt(snake * 2 + side, place.compose(position = snout, quaternion = facing, scale = size.set(0.0, 0.0, 0.0)))
            }
        }
    }

    private fun Vector3.point() = HairPoint(x = x, y = y, z = z)

    /** The body's piece [index] reaches from [from] to [to], [thick] across. */
    private fun set(index: Int, from: Vector3, to: Vector3, thick: Double) {
        setOn(mesh, index = index, from = from, to = to, thick = thick)
    }

    /** The stick [index] of [sticks] reaches from [from] to [to], [thick] across. */
    private fun setOn(sticks: InstancedMesh, index: Int, from: Vector3, to: Vector3, thick: Double) {
        val way = to.clone().sub(from)
        val long = way.length()
        val q = quat().setFromUnitVectors(Y_AXIS, way.normalize())

        place.compose(position = from, quaternion = q, scale = size.set(thick, long, thick))
        sticks.setMatrixAt(index, place)
    }

    private companion object {
        /** A head's radius, in the figure's measure. */
        const val HEAD = 0.088

        /** How far a snake's head can be from its root, as a share of the snake's length: the body stretched straight. */
        const val REACH = 1.2

        /** Two frames further apart than this many seconds do not follow each other: the snakes are set anew. */
        const val MOMENT = 0.5

        /** How thick a snake is at its root and at its tip, in head radii. */
        const val THICK = 0.62
        const val THIN = 0.34

        /**
         * A snake's head, from the neck (0) to the snout (1): how wide at each point along it, as a share of its
         * widest; widest behind the jaws, then narrowing to a blunt snout (a spade, as a viper's head is seen from
         * above), closed at both ends.
         */
        val HEAD_SHAPE = listOf(
            0.0 to 0.0, 0.02 to 0.28, 0.18 to 0.44, 0.38 to 0.5, 0.6 to 0.43, 0.8 to 0.3, 0.93 to 0.17, 1.0 to 0.0,
        )

        /**
         * How long a head is, how wide and how high, in head radii (the figure's): flat, a little wider than the neck
         * (the maintainer, 2026-12-11: "a bit too thick, should be thinner"; until then 1.25 long and 1.05 wide).
         */
        const val HEAD_LONG = 1.35
        const val HEAD_WIDE = 0.72
        const val HEAD_HIGH = 0.4

        /** How much of the head sits back over the neck's end, as a share of its length. */
        const val HEAD_SINK = 0.15

        /** Where the wall behind the stage lies from the figures: the head lies flat across this way. */
        val TOWARD_WALL = vec(0.0, 0.0, -1.0)

        /**
         * How often a snake's tongue flicks, in seconds (each snake a little differently), and how long it is out, as
         * a share of that.
         */
        const val TONGUE_EVERY = 2.3
        const val TONGUE_SPREAD = 0.7
        const val TONGUE_OUT = 0.14

        /** The tongue: how long, how thick (in head radii), and how far its two forks part. */
        const val TONGUE_LONG = 0.75
        const val TONGUE_THICK = 0.08
        const val TONGUE_FORK = 0.28
    }
}
