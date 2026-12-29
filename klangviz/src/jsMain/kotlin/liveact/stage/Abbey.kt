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
import kotlin.math.PI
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
        private const val HILLS_TOP = 58.0
        private const val RIDGE_NEAR = 120.0
        private const val RIDGE_FAR = 240.0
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

        /**
         * The aqueduct in the haze before the band, on the hills' ring (the maintainer, 2026-12-21, of the plain
         * ridges behind the theatre's ruins: they "need to go away or need to be replaced by something that has more
         * shape", then: "Try 2. and 3. together", a ruined aqueduct and hills with an outline): how high its deck
         * runs, how wide a bay of its great arches is (three small arches of the upper tier over each), and how far
         * off it lies for the mist, all in metres on the ring.
         */
        private const val AQUEDUCT_DECK = 34.0
        private const val AQUEDUCT_BAY = 14.0
        private const val AQUEDUCT_FAR = 55.0

        /**
         * How wide a tree's place on the near ridge's crest is, in metres along the ring: the ring's round in 134
         * places, a whole even number, so no tree is cut where the count along the ring starts again.
         */
        private const val CREST_TREE = 2.0 * PI * HILLS_R / 134.0

        /**
         * The hills where the eye meets their ring: low and wooded, standing on the meadow's level; behind them two
         * ridges with an outline, cypresses and umbrella pines along the nearer one's crest, and before the band a
         * ruined aqueduct between the hills and the ridges.
         *
         * Cost: for a pixel of the ring (a card 59 m high all round, mostly hidden by the theatre) five noises more
         * than the plain ridges took, and a few hashes; nothing by the frame. The abbey only.
         */
        val HILLS_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
varying vec3 vWorld;
varying vec3 vRing;
const float RING = ${HILLS_R.toFixed(1)};
const vec2 MOONWARD = vec2(${MOON_X.toFixed(4)}, ${MOON_Z.toFixed(4)});
// a valley between the ridges where the moon stands, so they never cover it
float aValley(vec2 xz) {
  return mix(0.5, 1.0, 1.0 - smoothstep(0.955, 0.992, dot(normalize(xz), MOONWARD)));
}
// the nearer ridge's crest over [xz]: rounded heights with shoulders
float aNear(vec2 xz) {
  return (17.0 + 20.0 * vFbm(xz * 0.021 + vec2(3.0, 9.0)) + 4.0 * vNoise(xz * 0.09 + 5.0)) * aValley(xz);
}
// the farther ridge's: peaks with saddles between them (a noise folded over, so its crests are edges)
float aFar(vec2 xz) {
  float fold = 1.0 - abs(2.0 * vFbm(xz * 0.013 + vec2(7.0, 1.0)) - 1.0);
  float high = 20.0 + 30.0 * fold * fold + 5.0 * vFbm(xz * 0.05 + 2.0);
  // (toward the moon never higher than the plain ridges stood there, 24.5 m: the moon's disc begins at 24.6)
  return min(high * aValley(xz), mix(24.0, 60.0, aValley(xz) * 2.0 - 1.0));
}
// where on the ring [s] m along it lies (s counted from straight before the band)
vec2 aAt(float s) {
  float a = s / RING;
  return RING * vec2(sin(a), cos(a));
}
// the trees along the nearer ridge's crest at [s] along the ring, [y] high: in most places one, a cypress (a slim
// flame) or an umbrella pine (a flat crown on a bare trunk), each standing on the crest where its place's middle is
float aTrees(float s, float y) {
  float cell = floor(s / ${CREST_TREE.toFixed(4)});
  float h = vHash(vec2(cell, 3.0));
  vec2 at = aAt((cell + 0.5) * ${CREST_TREE.toFixed(4)});
  // (none toward the moon: a tree would stand before its disc)
  if (h < 0.3 || dot(at, MOONWARD) > 0.94 * RING) {
    return 0.0;
  }
  float x = s - (cell + 0.5) * ${CREST_TREE.toFixed(4)};
  float tall = 6.0 + 7.0 * vHash(vec2(cell, 7.0));
  float up = y - aNear(at) + 1.0;
  if (h < 0.68) {
    float t = clamp(up / (tall + 2.0), 0.0, 1.0);
    return vCover(max(abs(x) - 4.2 * sqrt(t) * (1.0 - t), up - tall - 2.0)) * step(0.0, up);
  }
  float trunk = vCover(max(abs(x) - 0.35, up - tall));
  float crown = vCover((length(vec2(x / 3.3, (up - tall) / 1.5)) - 1.0) * 1.5);
  return max(trunk, crown) * step(0.0, up);
}
// the aqueduct at [s] along the ring, [y] high: great arches bay by bay, a tier of small arches over them and the
// deck on top; only before the band, never before the moon, and broken: a bay stands whole, or has lost its upper
// tier, or is gone, each bay as a whole (so no arch is left hanging over nothing)
float aAqueduct(float s, float y) {
  float bay = floor(s / ${AQUEDUCT_BAY.toFixed(1)});
  vec2 at = aAt((bay + 0.5) * ${AQUEDUCT_BAY.toFixed(1)}) / RING;
  float left = vNoise(vec2(bay * 0.21, 5.0)) * smoothstep(0.1, 0.35, at.y) * (1.0 - smoothstep(0.94, 0.97, dot(at, MOONWARD)));
  if (left < 0.3) {
    return 0.0;
  }
  float top = left < 0.38 ? ${(AQUEDUCT_DECK - 5.5).toFixed(1)} : ${AQUEDUCT_DECK.toFixed(1)};
  float x = s - (bay + 0.5) * ${AQUEDUCT_BAY.toFixed(1)};
  float spring = ${(AQUEDUCT_DECK - 12.0).toFixed(1)};
  float great = max(vCover(max(abs(x) - 5.4, y - spring)), vCover(length(vec2(x, y - spring)) - 5.4));
  float x2 = mod(x + ${(AQUEDUCT_BAY / 2).toFixed(2)}, ${(AQUEDUCT_BAY / 3).toFixed(4)}) - ${(AQUEDUCT_BAY / 6).toFixed(4)};
  float low = ${(AQUEDUCT_DECK - 5.5).toFixed(1)};
  float small = max(
    vCover(max(max(abs(x2) - 1.45, y - low - 1.6), low - y)),
    vCover(max(length(vec2(x2, y - low - 1.6)) - 1.45, low + 1.6 - y)));
  return vCover(y - top) * (1.0 - great) * (1.0 - small);
}
void main() {
  // along the ring in metres from straight before the band (where the count starts again lies behind the abbey)
  float s = atan(vWorld.x, vWorld.z) * RING;
  // (the noise taken along the ring itself, so it closes round without a seam)
  float hill = -3.0 + 7.0 * vFbm(vWorld.xz * 0.04 + vec2(0.0, 2.0)) + 3.0 * pow(vNoise(vWorld.xz * 0.6 + 3.0), 6.0);
  // two ridges behind them, what gives the land its depth over the theatre's rim; their mist is set for their
  // outline against each other and the sky, not by how far off they lie (the nearer one darker than the hills)
  float kHill = vCover(vWorld.y - hill);
  float kNear = max(vCover(vWorld.y - aNear(vWorld.xz)), aTrees(s, vWorld.y));
  float kFar = vCover(vWorld.y - aFar(vWorld.xz));
  float kWater = aAqueduct(s, vWorld.y);
  float k = max(max(kHill, kWater), max(kNear, kFar)) * step(0.0, vWorld.y);
  if (k <= 0.0) {
    discard;
  }
  vec3 c = vShape(vWorld - cameraPosition, ${RIDGE_FAR.toFixed(1)}, 120.0);
  c = mix(c, vShape(vWorld - cameraPosition, ${RIDGE_NEAR.toFixed(1)}, 120.0), kNear);
  c = mix(c, vShape(vWorld - cameraPosition, ${AQUEDUCT_FAR.toFixed(1)}, 120.0), kWater);
  c = mix(c, vShape(vWorld - cameraPosition, vRing.y, 120.0), kHill);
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
  vec3 ruin = mix(vShape(vWorld - cameraPosition, 38.0, 85.0), lit, vCover(glass) * step(x, 7.5));
  float k = vCover(stone);
  // the mist low among the stones, on the stones only (over the meadow it is the pass's, vAbbeyMist)
  vec3 mist = uVistaMist * 0.45 * exp(-max(p.y - ground, 0.0) * 0.35);
  gl_FragColor = vec4((ruin + mist) * k, k);
}"""
    }
}
