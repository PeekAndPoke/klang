/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.figurine

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.dot
import io.peekandpoke.klang.workshop.threejs.emissive
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.getWorldPosition
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.klang.workshop.threejs.transformDirection
import io.peekandpoke.klang.workshop.threejs.minus
import io.peekandpoke.klang.workshop.threejs.worldToLocal
import io.peekandpoke.kraft.addons.threejs.js.Camera
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.utils.jsObject

/**
 * The small switch on an action figure's back that turns its eyes on and off (the maintainer, 2027-01-01: "the figures need
 * a small switch on the back to turn off and on the eyes"): a dark plate with a slot, a knob that slides in it, and the
 * two marks every switch has, a line for on and a ring for off. The knob's amber glows while the eyes are on.
 *
 * One switch for whichever figure is shown: [sitOn] puts it on that figure's back, [show] sets its knob, [hitBy] tells whether
 * a pointer is on it. It stands in the scene given ([stage]) and is freed with it.
 */
internal class EyeSwitch(private val stage: Object3D) {

    private val group: Group = Three.addon.createGroup()
    private val knob: Object3D
    private val glow: MeshStandardMaterial

    private val raycaster: dynamic = Three.addon.create<Any>("Raycaster")

    init {
        val plate = Three.addon.createMeshStandardMaterial(jsObject {
            color = 0x17181c
            roughness = 0.45
            metalness = 0.3
        })
        val slot = Three.addon.createMeshStandardMaterial(jsObject {
            color = 0x020203
            roughness = 0.9
        })
        val mark = Three.addon.createMeshStandardMaterial(jsObject {
            color = 0xd8dce6
            roughness = 0.6
        })

        glow = Three.addon.createMeshStandardMaterial(jsObject {
            color = 0xc98a3c
            roughness = 0.35
        })
        glow.emissive.setHex(0xffa040)

        fun box(width: Double, height: Double, deep: Double, material: MeshStandardMaterial, x: Double, z: Double): Object3D {
            val mesh = Three.addon.createMesh(Three.addon.createBoxGeometry(width, height, deep), material)

            mesh.position.set(x, 0.0, z)
            group.add(mesh)

            return mesh
        }

        // (its depth goes well into the back, which is round: no gap shows at its edges)
        box(width = WIDE, height = HIGH, deep = DEEP, material = plate, x = 0.0, z = PROUD - DEEP / 2)
        box(width = WIDE * 0.46, height = HIGH * 0.5, deep = 0.002, material = slot, x = 0.0, z = PROUD)
        // the line: on
        box(width = HIGH * 0.07, height = HIGH * 0.42, deep = 0.002, material = mark, x = WIDE * 0.37, z = PROUD)

        // the ring: off
        val ring = Three.addon.createMesh(Three.addon.createTorusGeometry(HIGH * 0.17, HIGH * 0.035, 8, 24), mark)

        ring.position.set(-WIDE * 0.37, 0.0, PROUD)
        group.add(ring)
        knob = box(width = WIDE * 0.2, height = HIGH * 0.42, deep = 0.016, material = glow, x = 0.0, z = PROUD + 0.006)
        stage.add(group)
        show(on = true)
    }

    /** The knob to the line ([on]) or to the ring. */
    fun show(on: Boolean) {
        knob.position.x = if (on) SLIDE else -SLIDE
        glow.emissiveIntensity = if (on) 0.9 else 0.0
    }

    /**
     * On the back of the figure [rig] as it is posed now, in the small of the back: where a ray from behind first meets
     * the skin, turned as the skin is round there (the mean of a few rays: one triangle alone may lie askew), and lifted over
     * what bulges beside it under the plate's ends (the muscles along the spine). [skin]: what the rays may meet. Gives whether
     * there is a back to put it on; where there is none, no switch is seen.
     */
    fun sitOn(rig: Rig, skin: Array<Object3D>): Boolean {
        val ahead = vec(0.0, 0.0, 1.0).transformDirection(rig.root.asDynamic().matrixWorld)
        val side = vec(1.0, 0.0, 0.0).transformDirection(rig.root.asDynamic().matrixWorld)
        val small = rig.at("belly").add(vec(0.0, ABOVE_BELLY * rig.s, 0.0))
        val out = vec()
        val met = mutableListOf<Vector3>()
        var middle: Vector3? = null

        for ((x, y) in RAYS) {
            val from = small.clone().addScaledVector(side, x * rig.s).addScaledVector(ahead, -1.0).add(vec(0.0, y * rig.s, 0.0))

            raycaster.set(from, ahead)

            val hit: dynamic = raycaster.intersectObjects(skin, false).unsafeCast<Array<dynamic>>().firstOrNull() ?: continue
            val normal = hit.face.normal.clone().unsafeCast<Vector3>().transformDirection(hit.`object`.matrixWorld)

            out.add(normal)
            met.add(hit.point.unsafeCast<Vector3>())

            if (x == 0.0 && y == 0.0) {
                middle = hit.point.unsafeCast<Vector3>()
            }
        }

        val at = middle

        group.visible = at != null

        if (at == null) {
            return false
        }

        out.normalize()
        at.addScaledVector(out, met.maxOf { (it - at).dot(out) })
        group.position.copy(stage.worldToLocal(at.clone()))
        // the plate looks along its own z, out of the back, and lies level
        group.lookAt(at.x + out.x, at.y + out.y, at.z + out.z)
        group.scale.set(rig.s, rig.s, rig.s)

        return true
    }

    /**
     * Whether a pointer at [x], [y] (the picture's own measure, -1 to 1 from left to right and from the bottom up) is on the switch as
     * [camera] sees it: within a finger's width of it, and only while the back is turned to the camera and nothing of
     * [before] stands between.
     */
    fun hitBy(x: Double, y: Double, camera: Camera, before: Array<Object3D>): Boolean {
        if (!group.visible) {
            return false
        }

        group.updateWorldMatrix(updateParents = true, updateChildren = false)
        raycaster.setFromCamera(Three.addon.createVector2(x, y), camera)

        val ray: dynamic = raycaster.ray
        val at = group.getWorldPosition(vec())
        val out = vec(0.0, 0.0, 1.0).applyQuaternion(group.getWorldQuaternion(quat()))

        if (out.dot(ray.direction.unsafeCast<Vector3>()) > -FACING || (ray.distanceToPoint(at) as Double) > FINGER) {
            return false
        }

        val away = (ray.origin.distanceTo(at) as Double) - FINGER
        val first: dynamic = raycaster.intersectObjects(before, false).unsafeCast<Array<dynamic>>().firstOrNull()

        return first == null || (first.distance as Double) > away
    }

    private companion object {
        /** The plate, in metres on a figure of the plain size: a toy's switch is large for its figure. */
        const val WIDE = 0.105
        const val HIGH = 0.05
        const val DEEP = 0.06

        /** How far the plate stands out of the back, and how far the knob slides to each side. */
        const val PROUD = 0.012
        const val SLIDE = WIDE * 0.125

        /** How far above where the belly's bone starts it sits: in the small of the back, over the hips. */
        const val ABOVE_BELLY = 0.09

        /** How near a pointer must come to the switch, in metres, and how far the back must be turned to the camera. */
        const val FINGER = 0.09
        const val FACING = 0.25

        /**
         * Where the rays meet the back, from the small of it: across and up, in metres. The first is where the switch sits,
         * the next two are at the plate's ends.
         */
        val RAYS = listOf(0.0 to 0.0, 0.05 to 0.0, -0.05 to 0.0, 0.0 to 0.03, 0.0 to -0.03)
    }
}
