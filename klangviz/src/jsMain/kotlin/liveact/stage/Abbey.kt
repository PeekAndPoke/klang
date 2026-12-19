/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.theatre.Sky
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import kotlin.math.sqrt

/**
 * The abbey (`?vista=abbey`) in the far scene, a [FarLand] (KLANG-00516, step 4d), no longer worked out on the wall
 * alone: the theatre's plateau running out into a misty meadow is the pass's, and low wooded hills stand all round on
 * a ring ([hills]); the ruin itself stands behind the stage, a card upright across the view ([ruin]) whose shader
 * draws the west front with its gable, the great window lit from behind, the side walls with their arches and the
 * broken tower, the mist low among the stones (the mist over the meadow is the pass's). Seen all round now, as every
 * land is.
 */
internal class Abbey(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Abbey

    /** The hills all round, [HILLS_R] m out. */
    val hills: Mesh

    /** The ruin's card, [RUIN_Z] along z, across the view. */
    val ruin: Mesh

    init {
        val hillLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = FAR_RING_VERTEX,
            fragment = HILLS_FRAGMENT,
            draw = FarDraw.OVER,
        )

        val hillRing = FarRing(id = 0, r = HILLS_R, foot = -1.0, top = HILLS_TOP)

        hills = Three.addon.createMesh(farRings(rings = listOf(hillRing), round = 256), hillLook)
        hills.frustumCulled = false
        hills.renderOrder = 1

        val ruinLook = farMaterial(uniforms = uniforms, look = look, vertex = FAR_VERTEX, fragment = RUIN_FRAGMENT, draw = FarDraw.OVER)

        ruin = Three.addon.createMesh(Three.addon.createPlaneGeometry(width = RUIN_WIDE, height = RUIN_HIGH), ruinLook)
        ruin.position.set(0.0, RUIN_HIGH / 2, RUIN_Z)
        ruin.frustumCulled = false
        ruin.renderOrder = 2
    }

    override val things = listOf(hills, ruin)

    companion object {
        /** How far out the hills stand, in metres, all round the stage's middle. */
        const val HILLS_R = 150.0

        /**
         * The ridges behind the hills, drawn on the hills' ring: how high the ring's card is for them, how far off
         * each lies for the mist, in metres, and where the moon stands over the ring (the valley between them).
         */
        private const val HILLS_TOP = 52.0
        private const val RIDGE_NEAR = 215.0
        private const val RIDGE_FAR = 330.0
        private val MOON_ROUND = sqrt(Sky.MOON.x * Sky.MOON.x + Sky.MOON.z * Sky.MOON.z)
        private val MOON_X = Sky.MOON.x / MOON_ROUND
        private val MOON_Z = Sky.MOON.z / MOON_ROUND

        /**
         * Where the ruin's front stands along z (38 m behind the surface behind the fence), how wide and high its card is
         * (its stones end 27 m to either side; the card no wider, so its shader runs on few pixels).
         */
        const val RUIN_Z = Fence.BACK_Z - 38.0
        const val RUIN_WIDE = 64.0
        const val RUIN_HIGH = 32.0

        /** The hills where the eye meets their ring: low and wooded, standing on the meadow's level. */
        val HILLS_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
varying vec3 vWorld;
varying vec3 vRing;
void main() {
  // (the noise taken along the ring itself, so it closes round without a seam)
  float hill = -3.0 + 7.0 * vFbm(vWorld.xz * 0.04 + vec2(0.0, 2.0)) + 3.0 * pow(vNoise(vWorld.xz * 0.6 + 3.0), 6.0);
  // two ridges behind them, each further off and paler in the mist: what gives the land its depth over the theatre's
  // rim; a valley between them where the moon stands, so they never cover it
  float moonward = dot(normalize(vWorld.xz), vec2(${MOON_X.toFixed(4)}, ${MOON_Z.toFixed(4)}));
  float valley = mix(0.5, 1.0, 1.0 - smoothstep(0.955, 0.992, moonward));
  float near_ = (11.0 + 17.0 * vFbm(vWorld.xz * 0.021 + vec2(3.0, 9.0))) * valley;
  float far_ = (23.0 + 26.0 * vFbm(vWorld.xz * 0.011 + vec2(7.0, 1.0))) * valley;
  float kHill = vCover(vWorld.y - hill);
  float kNear = vCover(vWorld.y - near_);
  float kFar = vCover(vWorld.y - far_);
  float k = max(kHill, max(kNear, kFar)) * step(0.0, vWorld.y);
  if (k <= 0.0) {
    discard;
  }
  vec3 c = vShape(${RIDGE_FAR.toFixed(1)}, 120.0, 0.0);
  c = mix(c, vShape(${RIDGE_NEAR.toFixed(1)}, 120.0, 0.0), kNear);
  c = mix(c, vShape(vRing.y, 120.0, 0.0), kHill);
  gl_FragColor = vec4(c * k, k);
}"""

        /**
         * The ruin where the eye meets its card ([p] its place across and up): the west front, a gable, its top broken;
         * the side walls, lower and more broken, an arcade of round arches through them; a broken tower to the left;
         * the great window, a pointed arch, two lights and a rose in its head, lit from behind; the mist low among
         * its stones.
         */
        val RUIN_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
varying vec3 vWorld;
void main() {
  vec2 p = vWorld.xy;
  float x = abs(p.x);
  float ground = 0.0;
  float broken = 1.6 * vFbm(vec2(p.x * 0.7, 1.0));
  float gable = min(24.0 - x * 0.9, 21.0) - broken;
  float front = max(x - 7.5, p.y - gable);
  front = max(front, ground - p.y);
  float walls = max(x - 27.0, p.y - (10.0 - 3.0 * vFbm(vec2(p.x * 0.35, 2.0)) - 2.5 * step(0.7, vNoise(vec2(p.x * 0.4, 6.0)))));
  float bay = mod(x - 7.5, 4.5) - 2.25;
  float arch = p.y < 4.0 ? abs(bay) - 1.35 : length(vec2(bay, p.y - 4.0)) - 1.35;
  arch = max(arch, ground + 0.2 - p.y);
  walls = max(walls, -arch);
  float tower = max(abs(p.x + 20.0) - 2.4, p.y - (27.0 - 3.0 * vNoise(vec2(p.x * 2.0, 1.0))));
  float stone = min(min(front, walls), tower);
  stone = max(stone, ground - p.y);
  vec2 w = vec2(x, p.y - 12.0);
  float pointed = max(length(vec2(w.x + 1.9, w.y)) - 4.6, length(vec2(w.x - 1.9, w.y)) - 4.6);
  float window = w.y < 0.0 ? max(x - 2.7, 3.5 - p.y) : pointed;
  float tracery = min(abs(p.x) - 0.12, abs(length(vec2(p.x, p.y - 13.6)) - 1.0) - 0.1);
  tracery = min(tracery, abs(p.y - 12.0) - 0.1);
  float glass = max(window, -tracery);
  vec3 lit = (uSunGlow * 1.6 + vec3(0.30, 0.13, 0.05)) * (0.7 + 0.3 * vNoise(p * 1.3));
  vec3 ruin = mix(vShape(38.0, 85.0, 0.0), lit, vCover(glass) * step(x, 7.5));
  float k = vCover(stone);
  // the mist low among the stones, on the stones only (over the meadow it is the pass's, vAbbeyMist)
  vec3 mist = uVistaMist * 0.45 * exp(-max(p.y - ground, 0.0) * 0.35);
  gl_FragColor = vec4((ruin + mist) * k, k);
}"""
    }
}
