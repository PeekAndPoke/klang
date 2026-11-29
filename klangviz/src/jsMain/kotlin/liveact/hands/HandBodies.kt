/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.hands

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.hand.Basis
import io.peekandpoke.klang.viz.liveact.band.hand.Digit
import io.peekandpoke.klang.viz.liveact.band.hand.HandFrames
import io.peekandpoke.klang.viz.liveact.band.hand.HandJoint
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.hand.JointFrame
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.InstancedMesh
import io.peekandpoke.klang.workshop.threejs.createInstancedMesh
import io.peekandpoke.klang.workshop.threejs.emissive
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setTo
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Color
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.Material
import io.peekandpoke.kraft.addons.threejs.js.MaterialParameters
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.abs

/** A hand to draw where it is: the [side] one in [pose], its wrist at [origin], its frame turned by [basis]. */
internal class PlacedHand(val pose: HandPose, val side: Side, val origin: Vec3, val basis: Basis)

/**
 * Both hands of the hands' page, drawn from their bones: each bone a capsule (a tapering cylinder from joint to joint,
 * a sphere at each joint), dark lacquer for the bones and dark bronze for the joints, and, when asked for, each
 * joint's frame as three small axes (x red, y green, z blue). Every bone of both hands is one drawing of one
 * cylinder ([InstancedMesh]), every joint one of one sphere, each axis colour one more: five draws for the two hands.
 *
 * The right hand stands at [RIGHT_AT], the left at [LEFT_AT], both upright (the fingers up, +y) with the palm toward
 * the camera's first place (+z): as a person facing the camera holds up both hands. The hands' own frames are the
 * skeleton's ([HandSkeleton]): the world takes them as they are, only moved.
 *
 * [update] sets the poses; it is cheap (some 200 matrices) and may run each frame. Everything is in [group], freed with
 * the scene. [updatePlaced] draws hands where they are placed instead: a hand on a neck (the guitar hand's page), a
 * figure's two hands (`FigureHands`).
 */
internal class HandBodies(private val skeleton: HandSkeleton) {

    val group: Group = Three.addon.createGroup()

    private val bones: InstancedMesh
    private val joints: InstancedMesh
    private val axes: List<InstancedMesh>

    /** Every drawing, to update and to add in one go. */
    private val meshes: List<InstancedMesh>

    /** The hand's two materials, the links' and the joints': they glow where the stage goes dark for it ([glow]). */
    private val linksLook: MeshStandardMaterial
    private val jointsLook: MeshStandardMaterial

    /** Kept so no three.js object is made per instance per frame (the hand's own small vectors still are). */
    private val matrix = mat4()
    private val ax: Vector3 = vec()
    private val ay: Vector3 = vec()
    private val az: Vector3 = vec()

    init {
        val lacquer = Three.addon.create<MeshStandardMaterial>(
            "MeshPhysicalMaterial",
            jsObject<MaterialParameters> {
                color = LACQUER
                roughness = 0.42
                metalness = 0.0
            },
        )

        lacquer.asDynamic().clearcoat = 1.0
        lacquer.asDynamic().clearcoatRoughness = 0.12

        val bronze = Three.addon.createMeshStandardMaterial(jsObject {
            color = BRONZE
            roughness = 0.38
            metalness = 0.7
        })

        bones = instanced(geometry = cylinder(TAPER), material = lacquer, count = 2 * LINKS.size)
        joints = instanced(
            geometry = Three.addon.createSphereGeometry(radius = 1.0, widthSegments = 16, heightSegments = 10),
            material = bronze,
            count = 2 * HandJoint.entries.size,
        )
        axes = AXIS_COLOURS.map { colour ->
            instanced(
                geometry = cylinder(1.0),
                material = Three.addon.createMeshBasicMaterial(jsObject { color = colour }),
                count = 2 * HandJoint.entries.size,
            )
        }

        meshes = listOf(bones, joints) + axes
        linksLook = lacquer
        jointsLook = bronze

        // the hand throws a shadow, as the figure it belongs to does; the joints' axes are a drawing aid and throw none
        bones.castShadow = true
        joints.castShadow = true

        for (mesh in meshes) {
            group.add(mesh)
        }
    }

    /** Both hands in their poses; their joints' frames shown where [frames]. */
    fun update(right: HandPose, left: HandPose, frames: Boolean) {
        val r = skeleton.forward(pose = right, side = Side.R)
        val l = skeleton.forward(pose = left, side = Side.L)

        place(hand = r, at = RIGHT_AT, slot = 0, frames = frames)
        place(hand = l, at = LEFT_AT, slot = 1, frames = frames)
        drawn(slots = 2)

        for (mesh in meshes) {
            mesh.instanceMatrix.needsUpdate = true
        }

        for (mesh in axes) {
            mesh.visible = frames
        }
    }

    /**
     * One hand alone, the [side] one in [pose], its wrist at [origin] and its frame turned by [basis] (both in the
     * group's frame: a hand on an instrument); the other hand is not drawn.
     */
    fun updatePlaced(pose: HandPose, side: Side, origin: Vec3, basis: Basis, frames: Boolean) {
        updatePlaced(hands = listOf(PlacedHand(pose = pose, side = side, origin = origin, basis = basis)), frames = frames)
    }

    /**
     * The hands glow in [color] as far as [share] says, 0 (not at all: as they are made) to 1: for the stage gone
     * dark for the glow (`WorldLook.Glow`), where the hands are what is seen of a player.
     */
    fun glow(color: Color, share: Double) {
        // NaN-guard: a share of no number is no glow
        val by = if (share != share) 0.0 else share.coerceIn(0.0, 1.0)

        linksLook.emissive.setTo(color)
        linksLook.emissiveIntensity = GLOW_LINKS * by
        jointsLook.emissive.setTo(color)
        jointsLook.emissiveIntensity = GLOW_JOINTS * by
    }

    /** Up to two [hands], each where it is placed (in the group's frame: hands on a figure); no others drawn. */
    fun updatePlaced(hands: List<PlacedHand>, frames: Boolean) {
        val shown = hands.take(2)

        shown.forEachIndexed { slot, hand ->
            val own = skeleton.forward(pose = hand.pose, side = hand.side)
            val placed = HandFrames(
                own.frames.map { JointFrame(position = hand.origin + hand.basis * it.position, basis = hand.basis * it.basis) },
            )

            place(hand = placed, at = Vec3.ZERO, slot = slot, frames = frames)
        }

        drawn(slots = shown.size)

        for (mesh in meshes) {
            mesh.instanceMatrix.needsUpdate = true
        }

        for (mesh in axes) {
            mesh.visible = frames
        }
    }

    /** Draws the first [slots] hands of each drawing (0 to 2). */
    private fun drawn(slots: Int) {
        bones.count = slots * LINKS.size
        joints.count = slots * HandJoint.entries.size

        for (mesh in axes) {
            mesh.count = slots * HandJoint.entries.size
        }
    }

    /** One hand's bones, joints and frames, at [at] in the world, into its [slot] (0 or 1) of each drawing. */
    private fun place(hand: HandFrames, at: Vec3, slot: Int, frames: Boolean) {
        val length = skeleton.length

        LINKS.forEachIndexed { i, link ->
            val from = hand[link.from].position + at
            val to = hand[link.to].position + at

            setSegment(mesh = bones, index = slot * LINKS.size + i, from = from, to = to, radius = link.radius * length)
        }

        for (joint in HandJoint.entries) {
            val p = hand[joint].position + at
            val radius = RADII[joint.ordinal] * length * KNUCKLE

            ax.set(radius, 0.0, 0.0)
            ay.set(0.0, radius, 0.0)
            az.set(0.0, 0.0, radius)
            matrix.makeBasis(ax, ay, az)
            matrix.asDynamic().setPosition(p.x, p.y, p.z)
            joints.setMatrixAt(slot * HandJoint.entries.size + joint.ordinal, matrix)

            if (frames) {
                val b = hand[joint].basis

                val index = slot * HandJoint.entries.size + joint.ordinal

                setSegment(mesh = axes[0], index = index, from = p, to = p + b.x * AXIS_LENGTH, radius = AXIS_RADIUS)
                setSegment(mesh = axes[1], index = index, from = p, to = p + b.y * AXIS_LENGTH, radius = AXIS_RADIUS)
                setSegment(mesh = axes[2], index = index, from = p, to = p + b.z * AXIS_LENGTH, radius = AXIS_RADIUS)
            }
        }
    }

    /** The [index]th drawing of [mesh]'s upright unit cylinder, stretched from [from] to [to], [radius] thick. */
    private fun setSegment(mesh: InstancedMesh, index: Int, from: Vec3, to: Vec3, radius: Double) {
        val along = to - from
        val length = along.length()
        val dir = if (length > 1e-12) along * (1.0 / length) else Vec3.Y
        // any two directions at right angles to the bone, in a proper frame (x, dir, z)
        val helper = if (abs(dir.y) < 0.9) Vec3.Y else Vec3.X
        val side = helper.cross(dir).let { it * (1.0 / it.length()) }
        val other = side.cross(dir)

        ax.set(side.x * radius, side.y * radius, side.z * radius)
        ay.set(along.x, along.y, along.z)
        az.set(other.x * radius, other.y * radius, other.z * radius)
        matrix.makeBasis(ax, ay, az)
        matrix.asDynamic().setPosition(from.x, from.y, from.z)
        mesh.setMatrixAt(index, matrix)
    }

    /** A bone drawn between two joints, [radius] thick at its start (a share of the hand's length). */
    private class Link(val from: HandJoint, val to: HandJoint, val radius: Double)

    private companion object {
        /** Where each hand's wrist stands in the world, in metres. */
        val RIGHT_AT = Vec3(x = -0.12, y = 0.0, z = 0.0)
        val LEFT_AT = Vec3(x = 0.12, y = 0.0, z = 0.0)

        /** The lacquer's and the joints' colours. */
        const val LACQUER = 0x141419

        /** How brightly the links and the joints glow at the most ([glow]). First guesses for the maintainer's eye. */
        const val GLOW_LINKS = 1.6
        const val GLOW_JOINTS = 0.9
        const val BRONZE = 0x6a4a2c

        /** How much thinner a bone is at its end than at its start. */
        const val TAPER = 0.86

        /** How much fuller a joint's sphere is than its bone: the knuckles read. */
        const val KNUCKLE = 1.08

        /** The frames' axes: their length and their thickness, in metres, and their colours (x, y, z). */
        const val AXIS_LENGTH = 0.022
        const val AXIS_RADIUS = 0.0009
        val AXIS_COLOURS = listOf(0xe0483c, 0x52c45a, 0x4a78e8)

        /**
         * How thick a digit is at each of its joints, as a share of the hand's length (radius): fuller at the
         * knuckle, slimmer toward the tip, the thumb fuller, the little finger slimmer. Guessed from a hand, to tune.
         */
        fun radiusAt(joint: HandJoint): Double {
            val digit = joint.digit ?: return 0.05
            val steps = HandJoint.of(digit)
            val step = steps.indexOf(joint)
            val scale = when (digit) {
                Digit.Thumb -> 1.0
                Digit.Index -> 1.0
                Digit.Middle -> 1.03
                Digit.Ring -> 0.97
                Digit.Little -> 0.86
            }
            val radii = if (digit == Digit.Thumb) THUMB_RADII else FINGER_RADII

            return radii[step] * scale
        }

        /** A thumb's radius at its CMC, MCP, IP and tip. */
        val THUMB_RADII = listOf(0.06, 0.058, 0.052, 0.045)

        /** A finger's radius at its metacarpal's base, its MCP, PIP, DIP and tip. */
        val FINGER_RADII = listOf(0.04, 0.05, 0.045, 0.04, 0.034)

        /** Each joint's [radiusAt], by its place in [HandJoint], worked out once (after the radii above). */
        val RADII: DoubleArray = DoubleArray(HandJoint.entries.size) { radiusAt(HandJoint.entries[it]) }

        /**
         * Every bone drawn: each joint's from its parent (the carpus' links from the wrist thinner, as the base it
         * leads to), three across the knuckles and one from the thumb's base to the index's, so the palm reads as one.
         */
        val LINKS: List<Link> = HandJoint.entries.mapNotNull { joint ->
            val parent = joint.parent ?: return@mapNotNull null
            val radius = if (parent == HandJoint.Wrist) RADII[joint.ordinal] * 0.7 else RADII[parent.ordinal]

            Link(from = parent, to = joint, radius = radius)
        } + listOf(
            Link(from = HandJoint.IndexProximal, to = HandJoint.MiddleProximal, radius = 0.03),
            Link(from = HandJoint.MiddleProximal, to = HandJoint.RingProximal, radius = 0.03),
            Link(from = HandJoint.RingProximal, to = HandJoint.LittleProximal, radius = 0.03),
            Link(from = HandJoint.ThumbMetacarpal, to = HandJoint.IndexMetacarpal, radius = 0.03),
        )

        /** An upright cylinder of radius 1 at its foot ([top] at its head), from y 0 to y 1. */
        fun cylinder(top: Double): BufferGeometry {
            val geometry = Three.addon.createCylinderGeometry(radiusTop = top, radiusBottom = 1.0, height = 1.0, radialSegments = 14)

            geometry.translate(x = 0.0, y = 0.5, z = 0.0)

            return geometry
        }

        /** [geometry] drawn [count] times with [material], never left out for lying outside the picture. */
        fun instanced(geometry: BufferGeometry, material: Material, count: Int): InstancedMesh {
            val mesh = Three.addon.createInstancedMesh(geometry = geometry, material = material, count = count)

            mesh.frustumCulled = false

            return mesh
        }
    }
}
