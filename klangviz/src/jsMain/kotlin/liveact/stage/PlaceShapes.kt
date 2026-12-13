/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * The near shapes of a place (KLANG-00509's rounds): one large shape at each end of the fence, in the wedge between the
 * audience's last seats and the fence, so it frames the stage from the front and hides the fence's end from the side
 * (the shared base: "one large near shape stands in each"). The peaks have a jagged crag, the sea a tall stack of
 * basalt, the forest a giant trunk leaning in; plain and dark, flat-shaded, lit by the stage's own lamps. Only the
 * shapes of the land that is open show ([show]).
 */
internal class PlaceShapes(scene: Scene) {
    private val material: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject {
        color = STONE
        roughness = 0.95
        metalness = 0.0
    })
    private val bark: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject {
        color = BARK
        roughness = 1.0
        metalness = 0.0
    })

    /** The shapes of each land, a group each. */
    private val byLand: Map<VistaLook, Group> = mapOf(
        VistaLook.Peaks to pair(material) { seed -> crag(seed, high = 17.0, wide = 6.5, narrow = 0.7, lean = 1.8) },
        VistaLook.Sea to pair(material) { seed -> crag(seed, high = 26.0, wide = 7.5, narrow = 0.35, lean = 0.8) },
        VistaLook.Forest to pair(bark) { seed -> trunk(seed) },
    )

    init {
        material.asDynamic().flatShading = true
        bark.asDynamic().flatShading = true
        // the wood's trunks stay dark as its stems do: the scene's distance fog took them to the wood's pale ground
        // colour, a flat pale slab at each end of the fence (the maintainer, 2026-12-12: "this strange thing")
        bark.asDynamic().fog = false

        for (group in byLand.values) {
            group.visible = false
            scene.add(group)
        }
    }

    /** Shows the shapes of the land [look] and hides all others (none for a land without shapes). */
    /**
     * Compiles every land's shapes ahead ([Fence.warm]), hidden as they are, in the [scene]'s lamps and fog: their
     * bark keys a program of its own, which the first opening of its land would compile otherwise. Gives the card's
     * promises.
     */
    fun compileAsync(renderer: WebGLRenderer, camera: PerspectiveCamera, scene: Scene): List<dynamic> =
        byLand.values.map { group -> renderer.asDynamic().compileAsync(group, camera, scene) }

    fun show(look: VistaLook) {
        for ((land, group) in byLand) {
            group.visible = land == look
        }
    }

    /** A group of two shapes made by [made] in [surface], one at each end of the fence, turned toward the stage. */
    private fun pair(surface: MeshStandardMaterial, made: (seed: Double) -> BufferGeometry): Group {
        val group: Group = Three.addon.createGroup()

        for ((side, seed) in listOf(-1.0 to 3.0, 1.0 to 11.0)) {
            val shape = Three.addon.createMesh(made(seed), surface)

            shape.position.set(side * X, 0.0, Z)
            shape.rotation.y = side * 0.4
            shape.castShadow = false
            shape.receiveShadow = true
            group.add(shape)
        }

        return group
    }

    private companion object {
        /** The stone's colour: dark, a touch of rusty violet. */
        const val STONE = 0x2b2126

        /** The bark's colour: dark, a touch of moss. */
        const val BARK = 0x1f2320

        /**
         * How far out to either side the shapes stand, and where along z: at the curved fence's ends (±29 m, -1 to
         * -3), far enough back to stay clear of the audience's last places at the ends of their rows (a giant trunk's
         * roots, the widest foot, reach some 4 m out).
         */
        const val X = 32.5
        const val Z = -5.0

        /**
         * A crag: a ball of facets drawn up [high] m tall and [wide] m wide, [narrow] narrower toward its top, each
         * point pushed in or out by how its direction hashes (the same point always the same way, so the facets stay
         * closed), its top leaning [lean] m; its foot sunk below the floor.
         */
        fun crag(seed: Double, high: Double, wide: Double, narrow: Double, lean: Double): BufferGeometry {
            val geometry = Three.addon.create<BufferGeometry>("IcosahedronGeometry", 1.0, 2)
            val position: dynamic = geometry.asDynamic().attributes.position
            val count = position.count.unsafeCast<Int>()

            for (i in 0 until count) {
                val x = position.getX(i).unsafeCast<Double>()
                val y = position.getY(i).unsafeCast<Double>()
                val z = position.getZ(i).unsafeCast<Double>()
                val up = (y + 1.0) / 2.0
                val rough = 0.75 + 0.5 * hash(x * 3.1 + seed, y * 2.7 - seed, z * 3.7)
                val thin = 1.0 - narrow * up

                position.setXYZ(
                    i,
                    x * wide / 2 * thin * rough + up * up * lean * sin(seed),
                    (up * high - 1.5) * (0.9 + 0.2 * hash(seed, x, z)),
                    z * wide / 2 * thin * rough,
                )
            }

            geometry.asDynamic().computeVertexNormals()

            return geometry
        }

        /**
         * A giant trunk: a rough cylinder [TRUNK_HIGH] m tall, out of sight above, its foot flaring into roots, each
         * ring of points pushed in or out by its hash, leaning toward the stage as it rises.
         */
        fun trunk(seed: Double): BufferGeometry {
            val geometry = Three.addon.create<BufferGeometry>("CylinderGeometry", 1.0, 1.0, 1.0, 10, 16, true)
            val position: dynamic = geometry.asDynamic().attributes.position
            val count = position.count.unsafeCast<Int>()

            for (i in 0 until count) {
                val x = position.getX(i).unsafeCast<Double>()
                val y = position.getY(i).unsafeCast<Double>()
                val z = position.getZ(i).unsafeCast<Double>()
                val up = y + 0.5
                val flare = 1.0 + 0.9 * (1.0 - up).let { it * it * it * it * it * it }
                val rough = 0.8 + 0.4 * hash(x * 2.3 + seed, up * 9.0, z * 2.9)
                val wide = 1.9 * (1.0 - 0.3 * up) * flare * rough

                position.setXYZ(
                    i,
                    x * wide - up * up * 6.0 * sign(seed),
                    up * TRUNK_HIGH - 1.0,
                    z * wide,
                )
            }

            geometry.asDynamic().computeVertexNormals()

            return geometry
        }

        /** How tall a giant trunk is, in metres: its top out of every camera's sight. */
        const val TRUNK_HIGH = 60.0

        /** Which way a shape of [seed] leans in: the left one (seed 3) to the right, the right one to the left. */
        fun sign(seed: Double): Double = if (seed < 5.0) -1.0 else 1.0

        /** A number from 0 to 1 that hashes ([a], [b], [c]): the same numbers always the same. */
        fun hash(a: Double, b: Double, c: Double): Double {
            val h = sin(a * 127.1 + b * 311.7 + c * 74.7) * 43758.5453

            return abs(h - floor(h))
        }
    }
}
