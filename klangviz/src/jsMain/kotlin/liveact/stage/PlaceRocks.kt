/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * The near shapes of a place (KLANG-00509, round 1's pilot: the peaks): one tall jagged crag at each end of the fence,
 * in the wedge between the audience's last seats and the fence, so it frames the stage from the front and hides the
 * fence's end from the side (the shared base: "one large near shape stands in each"). Plain dark stone, flat-shaded,
 * lit by the stage's own lamps; shown only while the land they belong to is open ([show]).
 */
internal class PlaceRocks(scene: Scene) {
    private val group: Group = Three.addon.createGroup()
    private val material: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject {
        color = STONE
        roughness = 0.95
        metalness = 0.0
    })

    init {
        material.asDynamic().flatShading = true

        for ((side, seed) in listOf(-1.0 to 3.0, 1.0 to 11.0)) {
            val crag = Three.addon.createMesh(crag(seed), material)

            crag.position.set(side * X, 0.0, Z)
            crag.rotation.y = side * 0.4
            crag.castShadow = false
            crag.receiveShadow = true
            group.add(crag)
        }

        group.visible = false
        scene.add(group)
    }

    /** Shows the crags ([visible]) or hides them. */
    fun show(visible: Boolean) {
        group.visible = visible
    }

    private companion object {
        /** The stone's colour: dark, a touch of rusty violet. */
        const val STONE = 0x2b2126

        /**
         * How far out to either side the crags stand, and where along z: at the curved fence's ends (±29 m, -1 to -3),
         * far enough back to stay clear of the audience's last places at the ends of their rows.
         */
        const val X = 32.5
        const val Z = -5.0

        /** How tall and how wide a crag is, in metres. */
        const val HIGH = 17.0
        const val WIDE = 6.5

        /**
         * A crag: a ball of facets drawn up tall, narrower toward its top, each point pushed in or out by how its
         * direction hashes (the same point always the same way, so the facets stay closed), leaning a little; its foot
         * sunk below the floor.
         */
        fun crag(seed: Double): BufferGeometry {
            val geometry = Three.addon.create<BufferGeometry>("IcosahedronGeometry", 1.0, 2)
            val position: dynamic = geometry.asDynamic().attributes.position
            val count = position.count.unsafeCast<Int>()

            for (i in 0 until count) {
                val x = position.getX(i).unsafeCast<Double>()
                val y = position.getY(i).unsafeCast<Double>()
                val z = position.getZ(i).unsafeCast<Double>()
                val up = (y + 1.0) / 2.0
                val rough = 0.75 + 0.5 * hash(x * 3.1 + seed, y * 2.7 - seed, z * 3.7)
                val narrow = 1.0 - 0.7 * up

                position.setXYZ(
                    i,
                    x * WIDE / 2 * narrow * rough + up * up * 1.8 * sin(seed),
                    (up * HIGH - 1.5) * (0.9 + 0.2 * hash(seed, x, z)),
                    z * WIDE / 2 * narrow * rough,
                )
            }

            geometry.asDynamic().computeVertexNormals()

            return geometry
        }

        /** A number from 0 to 1 that hashes ([a], [b], [c]): the same numbers always the same. */
        fun hash(a: Double, b: Double, c: Double): Double {
            val h = sin(a * 127.1 + b * 311.7 + c * 74.7) * 43758.5453

            return abs(h - floor(h))
        }
    }
}
