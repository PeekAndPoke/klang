/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The low wall of old hewn blocks that stands between the fence and the shadow theatre's first row ([ShadowTheatre]), with two
 * bowls of cold fire on it: the land's near layer, carved by hand, where the stands behind it are only stone and mist
 * (`ref/style.md`). Its blocks are of uneven width and height, some worn down to half, their corners knocked askew.
 *
 * Built in the theatre's own frame, as the theatre's stone is (behind the stage is +z: [ShadowTheatre] mirrors it over).
 *
 * Cost: one draw of about 560 triangles, and a point for each fire; with the hills and the moon some 0.5 ms a frame at
 * most (2026-12-29, the development machine, 1600 by 900, from the front by day).
 */
internal object Balustrade {

    /** Where the bowls stand to either side of the middle, how high their blocks are and the fires over them, in metres. */
    const val BOWL_X = 7.4
    private const val BOWL_ON = 1.55
    const val FIRE_HIGH = 2.4
    private const val FIRE_UP = BOWL_ON + 0.62 + FIRE_HIGH * 0.36

    /** How far the wall reaches to either side, how far behind the stage's middle it stands there, and how it bows. */
    private const val REACH = 15.5
    private const val BEHIND = 13.4
    private const val BOW = 95.0

    /** Whether a light of the crowd at [x], [z] stands free of the wall, behind it: the rows begin behind the wall. */
    fun free(x: Double, z: Double): Boolean = abs(x) > REACH + 0.6 || z > behind(x) + 1.0

    private fun behind(x: Double): Double = BEHIND - x * x / BOW

    /** The fires' middles and seeds, as the theatre's flames take them (`StoneTheatre.FLAME_VERTEX`). */
    fun fires(): BufferGeometry = Three.addon.createBufferGeometry().also {
        it.setAttribute(
            "position",
            Three.addon.createFloat32Attribute(listOf(-BOWL_X, BOWL_X).flatMap { x -> listOf(x, FIRE_UP, behind(x)) }.toTypedArray(), 3),
        )
        it.setAttribute("seed", Three.addon.createFloat32Attribute(arrayOf(0.17, 0.71), 1))
    }

    /** The wall and its bowls: each corner's place, its place on its own block (`aOwn`) and that block's half size (`aHalf`). */
    fun stones(): BufferGeometry {
        val position = ArrayList<Double>()
        val own = ArrayList<Double>()
        val half = ArrayList<Double>()

        fun corner(at: List<Double>, on: List<Double>, size: List<Double>) {
            position.addAll(at)
            own.addAll(on)
            half.addAll(size)
        }

        fun block(x: Double, wide: Double, high: Double, seed: Double) {
            val size = listOf(wide / 2, high / 2, 0.55)
            val turn = 2 * x / BOW + (hash01(seed + 0.7) - 0.5) * 0.10

            // the corner on the sides [sx], [sy], [sz] of the block, knocked a little off its place at the top
            fun at(sx: Int, sy: Int, sz: Int): Pair<List<Double>, List<Double>> {
                val worn = if (sy > 0) 0.16 else 0.05
                val id = seed * 3.1 + sx * 1.7 + sy * 2.9 + sz * 4.3
                val lx = sx * size[0] - sx * worn * hash01(id)
                val ly = high / 2 + sy * size[1] - (if (sy > 0) worn * hash01(id + 5.1) else 0.0)
                val lz = sz * size[2] - sz * worn * hash01(id + 9.7)

                return listOf(x + lx * cos(turn) + lz * sin(turn), ly, behind(x) - lx * sin(turn) + lz * cos(turn)) to
                    listOf(lx, ly - high / 2, lz)
            }

            // each face by its four corners round
            val faces = listOf(
                listOf(at(-1, -1, -1), at(1, -1, -1), at(1, 1, -1), at(-1, 1, -1)),
                listOf(at(-1, -1, 1), at(1, -1, 1), at(1, 1, 1), at(-1, 1, 1)),
                listOf(at(-1, 1, -1), at(1, 1, -1), at(1, 1, 1), at(-1, 1, 1)),
                listOf(at(-1, -1, -1), at(-1, -1, 1), at(-1, 1, 1), at(-1, 1, -1)),
                listOf(at(1, -1, -1), at(1, -1, 1), at(1, 1, 1), at(1, 1, -1)),
            )

            for (face in faces) {
                listOf(0, 1, 2, 0, 2, 3).forEach { corner(at = face[it].first, on = face[it].second, size = size) }
            }
        }

        // the bowl, turned on a wheel: its outline from the foot up over the lip and down inside
        fun bowl(x: Double) {
            val outline = listOf(0.42 to 0.0, 0.30 to 0.14, 0.62 to 0.26, 0.98 to 0.58, 1.02 to 0.68, 0.90 to 0.66, 0.40 to 0.42)

            for ((from, to) in outline.zipWithNext()) {
                for (j in 0 until BOWL_SIDES) {
                    fun at(p: Pair<Double, Double>, k: Int): List<Double> {
                        val a = 2 * PI * k / BOWL_SIDES

                        return listOf(x + p.first * cos(a), BOWL_ON - 0.08 + p.second, behind(x) + p.first * sin(a))
                    }

                    listOf(at(from, j), at(from, j + 1), at(to, j + 1), at(from, j), at(to, j + 1), at(to, j)).forEach {
                        corner(at = it, on = listOf(0.0, 0.0, 0.0), size = listOf(0.0, 0.0, 0.0))
                    }
                }
            }
        }

        for ((i, stone) in row().withIndex()) {
            block(x = stone.x, wide = stone.wide, high = stone.high, seed = i * 1.37 + 0.4)
        }

        bowl(-BOWL_X)
        bowl(BOWL_X)

        return Three.addon.createBufferGeometry().also {
            it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
            it.setAttribute("aOwn", Three.addon.createFloat32Attribute(own.toTypedArray(), 3))
            it.setAttribute("aHalf", Three.addon.createFloat32Attribute(half.toTypedArray(), 3))
        }
    }

    private class Stone(val x: Double, val wide: Double, val high: Double)

    /** The wall's blocks: the two under the bowls, and between and beside them blocks as they come. */
    private fun row(): List<Stone> {
        val under = 2.3
        val inner = BOWL_X - under / 2
        val outer = BOWL_X + under / 2

        // blocks from [from] to [to], their widths uneven and made to fit; now and then one is worn down to half
        fun stretch(from: Double, to: Double, seed: Double): List<Stone> {
            val count = ((to - from) / 2.1).toInt()
            val shares = (0 until count).map { 0.65 + 0.8 * hash01(seed + it * 2.3) }
            var x = from

            return shares.mapIndexed { i, share ->
                val wide = (to - from) * share / shares.sum()
                val low = hash01(seed + i * 5.9 + 1.1) < 0.28
                val high = (if (low) 0.55 else 1.02) + 0.22 * hash01(seed + i * 3.7 + 2.0)

                Stone(x = x + wide / 2, wide = wide - 0.05, high = high).also { x += wide }
            }
        }

        return stretch(from = -REACH, to = -outer, seed = 1.3) + Stone(x = -BOWL_X, wide = under, high = BOWL_ON) +
            stretch(from = -inner, to = inner, seed = 4.9) + Stone(x = BOWL_X, wide = under, high = BOWL_ON) +
            stretch(from = outer, to = REACH, seed = 8.2)
    }

    private const val BOWL_SIDES = 18

    val VERTEX = """
attribute vec3 aOwn;
attribute vec3 aHalf;
varying vec3 vWorld;
varying vec3 vOwn;
varying vec3 vHalf;
void main() {
  vOwn = aOwn;
  vHalf = aHalf;
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

    /**
     * Hewn stone, dark (the near ground stays darker than what lies behind it), lit by the land and by the two fires; a
     * worn line of gold follows each block's edge, as on the stones that stand round the audience.
     */
    val FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LAND_LIT_GLSL
uniform vec3 uFireHue;
varying vec3 vWorld;
varying vec3 vOwn;
varying vec3 vHalf;
vec3 fireOn(vec3 n, float side) {
  vec3 to = vec3(side * ${BOWL_X.toFixed(2)}, ${FIRE_UP.toFixed(2)}, ${(-behind(BOWL_X)).toFixed(3)}) - vWorld;
  float d2 = dot(to, to);
  float breath = 0.85 + 0.15 * sin(uVistaTime * 2.3 + side * 1.9) * sin(uVistaTime * 5.1);
  return uFireHue * breath * max(0.92 * dot(n, to * inversesqrt(d2)) + 0.08, 0.0) / (1.6 + 0.5 * d2);
}
void main() {
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  if (dot(n, cameraPosition - vWorld) < 0.0) {
    n = -n;
  }
  vec2 face = abs(n.y) > 0.7 ? vWorld.xz : vec2(vWorld.x - vWorld.z, vWorld.y);
  vec2 hewn = vHewn(face * vec2(1.3, 1.5)) + 0.5 * vHewn(face * 3.7 + 5.0);
  bool isBowl = vHalf.x <= 0.0;
  vec3 stone = isBowl ? vec3(0.055, 0.055, 0.062) : vec3(0.20, 0.22, 0.25) * (1.0 + 0.30 * hewn.y) * (0.7 + 0.5 * vNoise(face * 0.7));
  vec3 c = vLandLit(vWorld, normalize(n + vec3(0.25 * hewn.x, 0.0, 0.0)), stone, 1.1, 400.0, 900.0) * 0.45;
  c += stone * (fireOn(n, -1.0) + fireOn(n, 1.0)) * 11.0;
  c *= 0.35 + 0.65 * smoothstep(0.0, 0.7, vWorld.y);
  // how far the place lies from its block's nearest edge on this face: the distance to the sides the face does not lie in
  vec3 off = vHalf - abs(vOwn);
  float edge = off.x + off.y + off.z - max(off.x, max(off.y, off.z)) - min(off.x, min(off.y, off.z));
  float worn = smoothstep(0.30, 0.62, vNoise(face * 1.7 + 3.0));
  float line = vCover(abs(edge - 0.15) - 0.018);
  c += isBowl ? vec3(0.0) : vec3(0.85, 0.50, 0.17) * 0.16 * line * worn;
  gl_FragColor = vec4(c, 1.0);
}"""
}
