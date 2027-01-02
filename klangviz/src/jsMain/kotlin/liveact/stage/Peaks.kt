/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.RenderTargetOptions
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.TextureDataType
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.WebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.createWebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.getRenderTarget
import io.peekandpoke.klang.workshop.threejs.setRenderTarget
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.TextureWrapping
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.PI
import kotlin.math.pow

/**
 * The peaks (`?vista=peaks`) in the far scene, a [FarLand] (KLANG-00516, step 4b): the land the theatre stands on, level
 * at first, then falling into valleys far below it, is a mesh ([ground], lifted on the card by the land's law,
 * [GROUND_VERTEX]), so the pass no longer walks along every eye's ray to find it; the gentle hills from just behind
 * the fence and the ridges of mountains beyond them are cards ([farRidges], [ridges]), one upright ring for each, whose
 * shader draws the ridge's outline where the eye meets the ring (as the painting did, one ring at a pixel instead of eight), hidden by the
 * ground before them through the far picture's depth. The pass draws the sky.
 *
 * What moves (the maintainer, 2026-12-29: every land has "a few elements that 'move'"): the wind blows snow off
 * the giant's summit and its shoulder (`vPlume`), and down by the river burns a small fire whose smoke bends in the
 * same wind ([fire]), beside the river's glints and the clouds. Banks of mist in the valley were tried the same day and
 * taken out: a veil over the gold, and hidden by the near rocks from before the stage.
 *
 * **Cost** (the ways are numbered in KLANG-00551; this land's ticket is KLANG-00554):
 * - As drawn: the twelve rings of [farRidges] and [ridges] lie over each other far to near, see-through at their outlines and
 *   writing no depth, so a pixel pays for every ring that stands on it, the hidden ones too. That is this land's
 *   largest cost. 2026-12-17, in part: a card's top edge lies just over its outline (RIDGE_VERTEX), so the empty
 *   air over a ring costs nothing. A ring hidden behind a nearer one is still worked out (NOT taken care of).
 * - 2026-12-17, in: the rings' outlines from a picture made once ([Outlines], way 1). Measured with the faces flat
 *   and with a trivial outline: of the ridges' 3.4 ms a frame the outline was 2.3 and the faces 1.0.
 * - 2026-12-29: the faces' planes (`vHewn`, three sizes) take twelve random numbers, as the three noises of the relief
 *   before them did. New: the nearest hills are stone now (`vRimFace`: twelve random numbers and two noises where a flat
 *   dark stood). Measured with `?bench=peaks` from the front: within 0.3 ms a frame of before.
 * - 2026-12-17, in: a face all but lost in the haze is not worked out (way 5, `vPeakFace`).
 */
internal class Peaks(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Peaks

    /** The ground, from the stage's middle out to [GROUND_R]: writes the depth the ridges are hidden by. */
    val ground: Mesh

    /** The rings of the ridges farther than the fire by the river, far to near, in one draw. */
    val farRidges: Mesh

    /** The nearer ridges' rings and the hills', drawn after the fire: they write no depth, so only the order hides it. */
    val ridges: Mesh

    /** The camp fire by the river and its smoke, one card. */
    val fire: Mesh

    /** The ridges' outlines as a picture ([Outlines]); made by [prepare], null where the card cannot draw it. */
    private var outlines: Outlines? = null
    private var prepared = false
    private val outline: Uniform<dynamic> = uniform(null)
    private val outlineBaked: Uniform<Double> = uniform(0.0)

    init {
        val groundLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = GROUND_VERTEX,
            fragment = GROUND_FRAGMENT,
            draw = FarDraw.SOLID,
        )

        uniforms.asDynamic()["uOutline"] = outline
        uniforms.asDynamic()["uOutlineBaked"] = outlineBaked

        ground = farGround(look = groundLook, rings = GROUND_RINGS, round = GROUND_ROUND, reach = GROUND_R)

        val ridgeLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = RIDGE_VERTEX,
            fragment = RIDGE_FRAGMENT,
            draw = FarDraw.OVER,
        )

        val (far, near) = rings().partition { it.r >= FIRE_R }

        farRidges = Three.addon.createMesh(farRings(rings = far, round = RIDGE_ROUND), ridgeLook)
        farRidges.frustumCulled = false
        farRidges.renderOrder = 1

        ridges = Three.addon.createMesh(farRings(rings = near, round = RIDGE_ROUND), ridgeLook)
        ridges.frustumCulled = false
        ridges.renderOrder = 3

        val fireLook = farMaterial(uniforms = uniforms, look = look, vertex = FIRE_VERTEX, fragment = FIRE_FRAGMENT, draw = FarDraw.OVER)

        fire = Three.addon.createMesh(Three.addon.createPlaneGeometry(width = 1.0, height = 1.0), fireLook)
        fire.frustumCulled = false
        fire.renderOrder = 2
    }

    override val things = listOf(ground, farRidges, fire, ridges)

    override fun prepare(renderer: WebGLRenderer) {
        super.prepare(renderer)

        if (prepared) {
            return
        }

        prepared = true

        if (!canDrawHalfFloats(renderer)) {
            return
        }

        outlines = Outlines(renderer).also {
            outline.value = it.picture.texture
            outlineBaked.value = 1.0
        }
    }

    override fun dispose() {
        super.dispose()
        outlines?.dispose()
        outlines = null
    }

    /**
     * The outlines of all rings as one picture, drawn once: [OUTLINE_ROWS] rows of how high the outline stands at each
     * direction round (read between its pixels), and as many rows of the peak that direction belongs to (read at the
     * pixel: how far round from its summit, its flank's width, its height, its own number). An outline depends on the
     * direction alone, so it need not be worked out for every pixel of every ring of every frame (some 37 random
     * numbers each; KLANG-00551, way 1).
     */
    private class Outlines(renderer: WebGLRenderer) {

        val picture: WebGLRenderTarget = Three.addon.createWebGLRenderTarget(
            width = minOf(OUTLINE_WIDE, renderer.asDynamic().capabilities.maxTextureSize.unsafeCast<Int>()),
            height = OUTLINE_ROWS * 2,
            options = jsObject<RenderTargetOptions> {
                type = TextureDataType.HalfFloatType
                depthBuffer = false
                stencilBuffer = false
            },
        )

        init {
            // round the ring the picture goes on where it began
            picture.texture.wrapS = TextureWrapping.RepeatWrapping
            picture.texture.wrapT = TextureWrapping.ClampToEdgeWrapping

            val look = Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
                vertexShader = OUTLINE_VERTEX
                fragmentShader = OUTLINE_BAKE
                depthWrite = false
                depthTest = false
            })
            look.asDynamic().toneMapped = false

            val quad = Three.addon.createMesh(Three.addon.createPlaneGeometry(width = 2.0, height = 2.0), look)
            quad.frustumCulled = false

            val scene = Three.addon.createScene()
            scene.add(quad)

            val camera = Three.addon.createPerspectiveCamera(fov = 50.0, aspect = 1.0, near = 0.1, far = 10.0)
            val r: dynamic = renderer
            val drawnTo = renderer.getRenderTarget()
            val face = r.getActiveCubeFace()
            val level = r.getActiveMipmapLevel()

            try {
                renderer.setRenderTarget(picture)
                renderer.render(scene, camera)
            } finally {
                r.setRenderTarget(drawnTo, face, level)
                scene.disposeTree()
            }
        }

        fun dispose() {
            picture.dispose()
        }
    }

    companion object {
        /**
         * How far round from straight behind the stage the ridges give way to the far view, in radians, at the nearest
         * ridge; narrower the farther (`vValley`), so the valley closes into the distance as if the river had cut it
         * (the maintainer, 2026-12-15).
         */
        const val OPEN = 0.45

        /**
         * How fast the valley's opening closes with distance: its angle as (150 m / distance) to this power. In metres
         * the valley widens into the distance (0.75 till 2026-12-17, the maintainer: "the valley should
         * slightly widen in the distance"; 0.62 till 2026-12-29: "the valley should be wider in the far distance").
         */
        const val NARROWING = 0.42

        /**
         * The valleys (`vPeaksGround`): how far past the surface behind the fence the land stays level with the theatre,
         * over how far it falls from there, and how deep, in metres (the maintainer, 2026-12-14: "way below where the
         * stage is"; 2026-12-15: the level part shorter, falling off earlier).
         */
        const val LEVEL = 10.0
        const val FALL = 320.0
        const val DROP = 140.0

        /** How far out the ground reaches, in metres: as far as the painting's look along a ray went. */
        const val GROUND_R = 30_000.0

        /** How far the valley's floor and the river on it fall, in metres a kilometre ([PEAKS_GLSL]'s `vPeaksGround`). */
        const val RIVER_FALL = 3.0

        /** From how far out the river and its banks fade into the haze, and where they are gone, in metres. */
        const val RIVER_LOST_FROM = 4_000.0
        const val RIVER_LOST_AT = 12_000.0

        /** The ground's mesh: its rings out from the plateau's middle, and its steps round. */
        const val GROUND_RINGS = 112
        const val GROUND_ROUND = 512

        /**
         * The hills (the nearest two rings), the ridges beyond them to 4.8 km, and three far ranges behind those, to
         * 27 km: eleven rings in all. The far ranges stand lower to the eye than every ridge before them, so from
         * the stage they are hidden and they rise into view as the eye rises (the maintainer, 2026-12-17: "more
         * mountains in the distance, especially some that only become visible when the camera moves up to the FoH").
         */
        const val RINGS = 11

        /** [Outlines]' picture: a row for each ring and one for the giant, and how many pixels round. */
        private const val OUTLINE_ROWS = RINGS + 1
        private const val OUTLINE_WIDE = 16_384
        const val HILLS = 2
        const val RIDGES_END = 8

        /** The far ranges' radii and how steep they stand, in metres and as [ringSlope]: some 720, 1190 and 1870 m high. */
        private val FAR_R = listOf(9_000.0, 16_000.0, 27_000.0)
        private val FAR_SLOPE = listOf(0.075, 0.07, 0.065)

        /**
         * The giant: one mountain to the left, behind the ridges, with a cap of snow (the maintainer, 2026-12-17: "a
         * giant mountain with snow-cap on the left side"): its ring's number in the shader, how far off it stands,
         * how steep (its summit some 1950 m up; the ridges before it kept low,
         * [GIANT_FREE], so it stands free), and how far round to the
         * left of straight behind the stage, in radians.
         */
        const val GIANT = 20
        const val GIANT_R = 9_500.0
        const val GIANT_SLOPE = 0.205
        const val GIANT_AT = -0.5

        /** Above how many metres the giant's snow lies. */
        const val GIANT_SNOW = 800.0

        /** Above how many metres the snow lies, and how far its line wanders up and down. */
        const val SNOW_LINE = 820.0
        const val SNOW_WANDER = 120.0

        /**
         * How much thinner the haze is higher up: a point's haze hides all at 1300 m plus this many metres for each
         * metre it stands above the theatre, so the summits of the far ranges stand pale above the haze their feet
         * are lost in, almost imperceptible at the farthest (the maintainer, 2026-12-17: "The mountains 'just stop'
         * in the distance... they need to fade more into the far haze").
         */
        const val HAZE_LIFT = 4.0

        /** How many peaks a ridge has round its ring at most ([PEAKS_GLSL]'s `vRidge`, each in a cell of its own). */
        const val RIDGE_CELLS = 30

        /**
         * Where the light on the peaks comes from ([RIDGE_FRAGMENT]'s `vPeakSun`): this far out along the way to the
         * peak and this high, shares of the peak's own distance, toward the land's sun ([LandSheet.sun]).
         */
        const val PEAK_SUN_OUT = 0.60
        const val PEAK_SUN_HIGH = 0.30

        /** How far off, in metres, the haze is half the horizon's light (`vHaze`). */
        const val HAZE_GLOW = 5_000.0

        /** How far off the giant counts for the haze, a share of its distance: the land's one motif stands clear. */
        const val GIANT_CLEAR = 0.30

        /**
         * How low the ridges before the giant stand, a share of their height, and how far round to either side of it, in
         * radians, they stay so and rise again: the motif stands free.
         */
        const val GIANT_FREE = 0.22
        const val GIANT_FREE_ROUND = 0.30
        const val GIANT_FREE_OVER = 0.28

        /** How many steps round a ridge's ring has. */
        private const val RIDGE_ROUND = 1024

        /** How high a ridge stands at most, over its ring's slope times its radius: `vRidge`'s 1.05 times 1.3, less 0.3. */
        const val RIDGE_HIGHEST = 1.05 * 1.3 - 0.3

        /**
         * How far below the theatre a ring's card reaches: under the valley's floor where it lies deepest, at the
         * ground's rim ([RIVER_FALL] a kilometre out to [GROUND_R]), where the ground hides it. Till 2026-12-17 only
         * under the floor near the theatre, so past some 14 km the floor lay deeper than the far ranges' feet and
         * the sky showed between them (the maintainer: "a bright horizontal line beneath the last mountain on the
         * right in the valley").
         */
        private const val RIDGE_FOOT = -(DROP * 1.4 + RIVER_FALL / 1000.0 * GROUND_R + 40.0)

        /** How high the giant's summit stands, in metres. */
        private const val GIANT_TOP = GIANT_R * GIANT_SLOPE

        /** The giant's shoulder to the right: how far round from its summit, how high of it, and where it ends, in metres. */
        private const val SHOULDER_AT = 0.23
        private const val SHOULDER_HIGH = 0.6
        private const val SHOULDER_TOP = GIANT_TOP * (1.3 * SHOULDER_HIGH - 0.3)

        /** The snow blown off the giant's summit: how far it reaches to the lee, and how high it stands there, in metres. */
        private const val PLUME_LONG = 1_500.0
        private const val PLUME_HIGH = 230.0

        /**
         * The radius of ring [i] ([RINGS]), in metres: the hills at 28 and 62 (nearer since 2026-12-15, the maintainer:
         * "the hills start earlier"), the ridges from 150 doubling, then the far ranges ([FAR_R]).
         */
        fun ringR(i: Int): Double = when {
            i < HILLS -> 28.0 + 34.0 * i
            i < RIDGES_END -> 150.0 * 2.0.pow(i - HILLS)
            else -> FAR_R[i - RIDGES_END]
        }

        /** How steep ring [i] stands at most: its highest point over its radius. */
        fun ringSlope(i: Int): Double = when {
            i < HILLS -> 0.07
            i < RIDGES_END -> 0.24 * 0.8.pow(i - HILLS)
            else -> FAR_SLOPE[i - RIDGES_END]
        }

        /** The radius of the ground's ring [k] ([GROUND_RINGS]): the first at the middle, then ever wider to [GROUND_R]. */
        fun groundRingR(k: Int): Double = farDiscRingR(k = k, rings = GROUND_RINGS, reach = GROUND_R)

        /** The rings' cards and the giant's among them, far to near, from under the valleys up past each one's highest ridge. */
        fun rings(): List<FarRing> {
            val ranges = (0 until RINGS).map { i ->
                FarRing(id = i, r = ringR(i), foot = RIDGE_FOOT, top = ringR(i) * ringSlope(i) * RIDGE_HIGHEST + 5.0, shape = ringSlope(i))
            }
            val giantTop = GIANT_R * GIANT_SLOPE * RIDGE_HIGHEST + 5.0
            val giant = FarRing(id = GIANT, r = GIANT_R, foot = RIDGE_FOOT, top = giantTop, shape = GIANT_SLOPE)

            return (ranges + giant).sortedByDescending { it.r }
        }

        /**
         * The peaks' own shader code, no derivatives in it (the ground's vertex shader takes it too): how high the land
         * lies at [xz], level with the theatre up to [LEVEL] past the surface behind the fence, then falling over
         * [FALL] into valleys some [DROP] deep, deeper here and shallower there; and a ridge's outline round its ring.
         */
        val PEAKS_GLSL = """
// how far round from straight behind the stage the valley is open at [d] m out, in radians
float vValley(float d) { return ${OPEN.toFixed(2)} * pow(150.0 / max(d, 150.0), ${NARROWING.toFixed(2)}); }

// where the valley's floor winds at [d] m out, round from straight behind the stage, in radians: the river runs on it
float vValleyBend(float d) { return vValley(d) * (0.2 * sin(d * 0.0021 + 0.7) + 0.12 * sin(d * 0.0057 + 2.1)); }

// how far the river lies to the side of the valley floor's middle at [d] m out, in metres: it meanders on the floor,
// the more the farther out, where the floor is wide (the maintainer, 2026-12-17: "the river should meander more
// strongly in the distance")
float vRiverAside(float d) {
  float far = smoothstep(300.0, 4000.0, d);
  return (40.0 + d * 0.035) * 0.75 * far * (0.6 * sin(d * 0.0034 + 1.3) + 0.4 * sin(d * 0.0079 + 4.0));
}

float vPeaksGround(vec2 xz) {
  float past = length(xz - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)})) - ${BACK_R.toFixed(1)};
  float fall = smoothstep(${LEVEL.toFixed(1)}, ${(LEVEL + FALL).toFixed(1)}, past);
  float land = -${DROP.toFixed(1)} * fall * (0.6 + 0.8 * vNoise(xz * 0.003));
  // (the valley's floor: flat across, the river on it, falling RIVER_FALL m a kilometre into the distance, as a river
  // in a mountain valley does; the land rises from it at either side; the maintainer, 2026-12-15: "almost flat,
  // descending slightly into the distance")
  float d = length(xz);
  float off = d * (atan(xz.x, -xz.y) - vValleyBend(d));
  float wide = 40.0 + d * 0.035;
  float fallen = smoothstep(${(LEVEL + FALL * 0.5).toFixed(1)}, ${(LEVEL + FALL).toFixed(1)}, past);
  float onFloor = (1.0 - smoothstep(wide, wide * 3.0, abs(off))) * fallen;
  float level = -${(DROP * 1.4).toFixed(1)} - ${(RIVER_FALL / 1000.0).toFixed(4)} * max(d - 400.0, 0.0);
  return mix(land, level, onFloor);
}

// the crags on an outline that stands [high] (0 to 1) where its ring is met at [xz]: three sizes of broken rock, up
// and down round nothing, larger the higher the outline (round the ring by the direction, so there is no seam)
float vCrags(vec2 xz, float seed, float high) {
  vec2 q = normalize(xz);
  vec2 s = vec2(seed, seed * 0.37);
  float c = (1.0 - abs(2.0 * vNoise(q * 14.0 + s) - 1.0)) * 0.5
    + (1.0 - abs(2.0 * vNoise(q * 37.0 + s * 1.7) - 1.0)) * 0.3
    + (1.0 - abs(2.0 * vNoise(q * 95.0 + s * 2.9) - 1.0)) * 0.2;
  return (0.035 + 0.13 * high) * (c - 0.42);
}

// a ridge round the theatre: its height where its ring is met at [xz], 0 to about 1: single peaks, triangles with
// flanks and a sharp summit, each its own height and width, overlapping in a row as in the Himalaya (the
// maintainer, 2026-12-15); RIDGE_CELLS to the round (half as many again on the far ranges), so the cells tile the
// circle and the ring has no seam; each peak's flanks bent its own way, hollow or bellied, and crags over all of it
// in three sizes, the larger the higher the outline stands, so no edge is a ruled line (the maintainer, 2026-12-17:
// "a bit too geometric and the edges are too smooth"); [peak] gets the peak the point lies on: how far round from its
// summit (radians, below zero to its left), its flank's width (radians), its height (0 to 1), and a number of its own
float vRidge(vec2 xz, float seed, out vec4 peak) {
  float n = seed > 55.0 ? ${RIDGE_CELLS * 3 / 2}.0 : ${RIDGE_CELLS}.0;
  float w = 6.2831853 / n;
  float a = atan(xz.x, -xz.y);
  float c = floor(a / w);
  float high = 0.0;
  peak = vec4(0.0, 1.0, 0.0, 0.0);
  for (int k = -2; k <= 2; k++) {
    float cell = c + float(k);
    float id = mod(cell, n);
    float tall = 0.3 + 0.7 * vHash(vec2(id, seed));
    float centre = (cell + 0.2 + 0.6 * vHash(vec2(id + 0.5, seed + 3.1))) * w;
    float flank = w * (0.9 + 0.9 * vHash(vec2(id + 0.25, seed + 7.7))) * tall;
    float bend = 0.75 + 0.7 * vHash(vec2(id + 0.6, seed + 5.9));
    float h = tall * (1.0 - pow(abs(a - centre) / flank, bend));
    if (h > high) {
      high = h;
      peak = vec4(a - centre, flank, tall, vHash(vec2(id + 0.75, seed + 1.3)));
    }
  }
  return max(high, 0.0) + vCrags(xz, seed, max(high, 0.0));
}

// the giant's outline where its ring is met at [xz], as vRidge's: one great summit to the left with a shoulder at
// either side, its flanks a little hollow, crags over it; [peak] as vRidge's
float vGiant(vec2 xz, out vec4 peak) {
  float a = atan(xz.x, -xz.y);
  // (each: how far round from the giant's middle, its flank's width, its height)
  vec3 parts[3];
  parts[0] = vec3(0.0, 0.40, 1.0);
  parts[1] = vec3(${SHOULDER_AT.toFixed(2)}, 0.22, ${SHOULDER_HIGH.toFixed(2)});
  parts[2] = vec3(-0.28, 0.19, 0.44);
  float high = -1.0;
  peak = vec4(0.0, 1.0, 0.0, 0.0);
  for (int k = 0; k < 3; k++) {
    float centre = ${GIANT_AT.toFixed(2)} + parts[k].x;
    float h = parts[k].z * (1.0 - pow(abs(a - centre) / parts[k].y, k == 0 ? 0.85 : 1.1));
    if (h > high) {
      high = h;
      peak = vec4(a - centre, parts[k].y, parts[k].z, 0.3 + 0.2 * float(k));
    }
  }
  return max(high, 0.0) + (high > 0.0 ? vCrags(xz, 91.0, high) * 0.6 : 0.0);
}

// how much of its height ring [i] keeps at the direction [angle]: the ridges before the giant are low
float vLowered(float angle, float i) {
  if (i > ${RIDGES_END}.0 - 0.5) {
    return 1.0;
  }
  float aside = abs(angle - ${GIANT_AT.toFixed(2)});
  return mix(${GIANT_FREE.toFixed(2)}, 1.0,
    smoothstep(${GIANT_FREE_ROUND.toFixed(2)}, ${(GIANT_FREE_ROUND + GIANT_FREE_OVER).toFixed(2)}, aside));
}

// how high ring [i] ([dist] m off, as steep as [slope]) stands at the direction [angle], where its [outline] is that
// high (vRidge's, vGiant's) and the ground lies at [base]: the hills on the ground; a ridge down to the valley's floor
// in a straight flank, as steep as a peak's, so the valley is a V, not a row of domes; each ring's spur reaches in
// from one side, the next ring's from the other, so they overlap as a river's valley does, and hide its floor in
// places (the maintainer, 2026-12-15)
float vRingHigh(float angle, float i, float dist, float slope, float outline, float base) {
  float high = dist * slope * (1.3 * outline - 0.3);
  if (i < ${HILLS}.0 - 0.5) {
    return base + max(high, 0.0);
  }
  if (i > ${GIANT}.0 - 0.5) {
    return max(high, base);
  }
  high *= vLowered(angle, i);
  float side = angle - vValleyBend(dist);
  float spur = mod(i, 2.0) < 0.5 ? 1.0 : -1.0;
  // (the far spurs reach in less: one of them stood as a peak of its own beside the river; the maintainer, 2026-12-29:
  // "that one peak left of the river is too much")
  float reach = side * spur > 0.0 ? mix(0.05, 0.6, smoothstep(700.0, 2600.0, dist)) : 0.6;
  float wall = base + max(abs(side) - vValley(dist) * reach, 0.0) * dist * 1.1;
  return min(max(high, base), wall);
}"""

        /**
         * The fire by the river: how far off, and how far round to the right of straight behind the stage, in radians: in
         * the valley's opening, where no ridge stands before it (the hills just behind the fence do: [ridges] is
         * drawn after it), and far enough that the
         * terrace's edge does not hide the valley's floor there from the stadium. How wide and high its card is,
         * in metres: the smoke is gone before it ends.
         */
        const val FIRE_R = 2400.0
        const val FIRE_AT = 0.075
        private const val FIRE_WIDE = 460.0
        private const val FIRE_HIGH = 420.0

        /** The card stands on the ground where the fire burns; `vCard`: metres across from the fire (the wind's way) and up. */
        private val FIRE_VERTEX = """
$NOISE_GLSL
$PEAKS_GLSL
varying vec3 vWorld;
varying vec2 vCard;
void main() {
  vec2 foot = ${FIRE_R.toFixed(1)} * vec2(sin(${FIRE_AT.toFixed(3)}), -cos(${FIRE_AT.toFixed(3)}));
  vCard = vec2((position.x + 0.35) * ${FIRE_WIDE.toFixed(1)}, (position.y + 0.5) * ${FIRE_HIGH.toFixed(1)});
  vWorld = vec3(foot.x + vCard.x, vPeaksGround(foot) + vCard.y, foot.y);
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        /**
         * A small fire that flickers in a glow on the ground round it, and its smoke: a thin column that leans over to the
         * lee, widens and thins out as it rises, torn by the clouds' picture sliding up through it.
         */
        private val FIRE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
varying vec3 vWorld;
varying vec2 vCard;
void main() {
  float up = clamp(vCard.y / ${FIRE_HIGH.toFixed(1)}, 0.0, 1.0);
  float t = uVistaTime;
  // (the wind takes it the more the higher it is, and the whole column sways a little)
  float middle = 190.0 * up * up + 60.0 * up + 14.0 * up * sin(t * 0.31 - up * 5.0);
  float wide = 5.0 + 62.0 * pow(up, 0.8);
  vec2 q = vec2((vCard.x - middle) / 300.0, up * 0.9 - t * 0.022);
  float torn = 0.6 * textureLod($CLOUDS_UNIFORM, q, 0.0).r + 0.4 * textureLod($CLOUDS_UNIFORM, q * 2.0 + 0.3, 0.0).g;
  float off = abs(vCard.x - middle + (torn - 0.45) * wide * 1.6) / wide;
  float smoke = (1.0 - smoothstep(0.15, 1.0, off)) * pow(1.0 - up, 1.6) * smoothstep(0.0, 0.015, up);
  smoke *= 0.8 * smoothstep(0.25, 0.6, torn + 0.25 * (1.0 - up));
  vec3 way = vWorld - cameraPosition;
  vec3 c = mix(uSkyHigh * 0.55 + uSkyLow * 0.12, vHaze(way, vSun(), length(way), 900.0), 0.25);
  // lit from below by the fire, near it
  c += vec3(1.0, 0.42, 0.12) * 0.5 * exp(-vCard.y / 26.0);
  float flicker = 0.82 + 0.12 * sin(t * 7.3) + 0.09 * sin(t * 12.7 + 1.0);
  float d = length(vCard * vec2(1.0, 0.8) - vec2(0.0, 4.0));
  vec3 fire = vec3(1.0, 0.46, 0.13) * flicker * (2.6 * exp(-d * d * 0.03) + 0.30 * exp(-d * 0.06));
  gl_FragColor = vec4(c * smoke + fire, smoke);
}"""

        /**
         * The ground's vertex: lifted to the land's height where it lies ([PEAKS_GLSL]'s `vPeaksGround`), on the card, so
         * the ground and the ridges' feet follow one law (the sin hash in floats is not the same number as in doubles).
         */
        val GROUND_VERTEX = """
$NOISE_GLSL
$PEAKS_GLSL
varying vec3 vWorld;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  vWorld.y = vPeaksGround(vWorld.xz);
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        /**
         * The ground's light: its floor out of the theatre's dark behind the fence into the land's own (the maintainer,
         * 2026-12-14: "some kind of color gradient from the black before the fence into the peaks land"), then down
         * into the valleys, where the mist lies, the deeper the thicker, and the distance's.
         */
        val GROUND_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$PEAKS_GLSL
varying vec3 vWorld;
void main() {
  float t = length(vWorld - cameraPosition);
  vec3 plain = uVistaMist * 0.22 * (0.85 + 0.3 * vNoise(vWorld.xz * 0.05));
  plain = mix(plain, uVistaMist * 0.8, 0.75 * (1.0 - smoothstep(-${DROP.toFixed(1)}, 0.0, vWorld.y)));
  // the river down the middle of the valley, winding, on its floor where the land has fallen deep, the sky's light on
  // it (the maintainer, 2026-12-15: "features in the central valley like a river ... that gives it even more depth")
  float d = length(vWorld.xz);
  // (it winds within the valley's floor, which narrows into the distance, vValleyBend)
  float off = d * (atan(vWorld.x, -vWorld.z) - vValleyBend(d)) - vRiverAside(d);
  float deep = 1.0 - smoothstep(-0.6 * ${DROP.toFixed(1)}, -0.4 * ${DROP.toFixed(1)}, vWorld.y);
  // (some 5 m wide where it starts, hardly wider far out, so to the eye it thins to a line in the distance; the
  // maintainer, 2026-12-15: "only as a thin line in the far distance")
  float wide = (7.0 + d * 0.0045) * (0.8 + 0.4 * vNoise(vec2(d * 0.004, 3.0)));
  // (lost in the haze far out: its reaches run across the view where it meanders widely, and seen so flat they
  // stood as pale lines under the last mountains, the farthest a bright one at the valley's end; the maintainer,
  // 2026-12-17: "a bright horizontal line beneath the last mountain on the right in the valley")
  float lost = 1.0 - smoothstep(${RIVER_LOST_FROM.toFixed(1)}, ${RIVER_LOST_AT.toFixed(1)}, d);
  float river = vCover(abs(off) - wide) * deep * lost;
  // (pale gravel banks either side, so it reads as a river, not a road)
  float bank = vCover(abs(off) - wide * 1.4) * deep * lost * (1.0 - river);
  // (the water: the sky mirrored, darker than the haze in its middle, brighter at its edges; the sun's glints on its
  // waves, moving downstream, thickest in the path where the sun's light comes off the water to the eye; their size
  // grows with the distance, so they stay glints, not noise)
  vec3 sun = vSun();
  vec3 toEye = normalize(cameraPosition - vWorld);
  float path = pow(max(dot(reflect(-toEye, vec3(0.0, 1.0, 0.0)), sun), 0.0), 6.0);
  float grain = 1.0 + t * 0.004;
  float wave = vNoise(vec2(off * 1.3, d * 0.35 - uVistaTime * 2.2) / grain);
  float wave2 = vNoise(vec2(off * 2.9 + 7.0, d * 0.8 - uVistaTime * 3.1) / grain);
  float glint = smoothstep(0.78, 0.92, wave * 0.6 + wave2 * 0.4) * (0.25 + 0.75 * path);
  vec3 water = mix(uSkyLow * 0.55 + uVistaMist * 0.35, uSkyLow * 0.8 + uVistaMist * 0.6, smoothstep(0.3, 1.0, abs(off) / wide));
  // (the horizon's light lies on it: the one warm line through the cool valley)
  water = mix(water, uLandGlow * 0.95, 0.75) + (uSunGlow + uLandGlow) * (0.4 * path + 0.9 * glint);
  vec3 gravel = uVistaMist * 0.8 + uLandGlow * 0.12;
  float misty = vMisty(t, 1200.0);
  plain = mix(plain, vHaze(vWorld - cameraPosition, sun, d, ${HAZE_GLOW.toFixed(1)}), misty);
  plain = mix(plain, gravel, bank * 0.7 * (1.0 - 0.7 * misty));
  plain = mix(plain, water, river * (1.0 - 0.45 * misty));
  // (and the farthest of it goes into the sky over it, or the valley ended in a ruled line)
  if (d > 5000.0) {
    vec3 way = vWorld - cameraPosition;
    plain = mix(plain, vSky(normalize(vec3(way.x, 0.0, way.z)), sun), smoothstep(5000.0, 22000.0, d));
  }
  gl_FragColor = vec4(vFloorBeyond(t, vWorld.xz, plain, 18.0, 2.0), 1.0);
}"""

        /**
         * The rings' corners, as [FAR_RING_VERTEX], but a card's top edge is lowered to just over its outline there
         * (the highest of five looks into [Outlines] from the corner's neighbour to the left to the one to the right,
         * and a margin for the crags between the looks): a ring's card stood as high as its highest summit all
         * round, most of it empty air, worst in the valley's opening behind the stage, where all twelve lay over
         * each other for nothing (KLANG-00551, way 9).
         */
        private val RIDGE_VERTEX = """
$NOISE_GLSL
$PEAKS_GLSL
uniform sampler2D uOutline;
uniform float uOutlineBaked;
attribute vec3 aRing;
varying vec3 vWorld;
varying vec3 vRing;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  vRing = aRing;
  if (uOutlineBaked > 0.5 && position.y > 0.0) {
    float i = floor(aRing.x + 0.5);
    float row = i > ${GIANT}.0 - 0.5 ? ${RINGS}.0 : i;
    float rows = float(textureSize(uOutline, 0).y);
    float angle = atan(vWorld.x, -vWorld.z);
    float top = -1e6;
    for (int k = -2; k <= 2; k++) {
      float a = angle + float(k) * ${(PI / RIDGE_ROUND).toFixed(6)};
      vec2 xz = aRing.y * vec2(sin(a), -cos(a));
      float outline = textureLod(uOutline, vec2(a / 6.2831853 + 0.5, (row + 0.5) / rows), 0.0).r;
      float base = vPeaksGround(xz);
      top = max(top, max(vRingHigh(a, i, aRing.y, aRing.z, outline, base), base));
    }
    top += aRing.y * aRing.z * 0.1 + 3.0;
    // (beside the giant's summit and its shoulder the card stays as high as the snow blown off them)
    if (i > ${GIANT}.0 - 0.5) {
      float lee = (angle - ${GIANT_AT.toFixed(2)}) * aRing.y;
      float past = lee - ${(SHOULDER_AT * GIANT_R).toFixed(1)};
      top = lee > -200.0 && lee < ${(PLUME_LONG + 200.0).toFixed(1)} ? max(top, ${(GIANT_TOP + PLUME_HIGH).toFixed(1)}) : top;
      top = past > -200.0 && past < ${(PLUME_LONG + 200.0).toFixed(1)} ? max(top, ${(SHOULDER_TOP + PLUME_HIGH).toFixed(1)}) : top;
    }
    vWorld.y = min(vWorld.y, top);
  }
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        private val OUTLINE_VERTEX = """
varying vec2 vUv;
void main() {
  vUv = uv;
  gl_Position = vec4(position.xy, 0.0, 1.0);
}"""

        /** [Outlines]' drawing: the lower rows each ring's outline, the upper rows the peak it belongs to. */
        private val OUTLINE_BAKE = """
$NOISE_GLSL
$PEAKS_GLSL
varying vec2 vUv;
void main() {
  float rows = ${OUTLINE_ROWS}.0;
  float row = floor(vUv.y * rows * 2.0);
  float ring = mod(row, rows);
  float a = (vUv.x - 0.5) * 6.2831853;
  vec2 xz = vec2(sin(a), -cos(a));
  vec4 peak;
  float high = ring > rows - 1.5 ? vGiant(xz, peak) : vRidge(xz, ring * 7.3, peak);
  gl_FragColor = row < rows - 0.5 ? vec4(high, 0.0, 0.0, 1.0) : peak;
}"""

        /**
         * One ring's outline where the eye meets it: the hills small everywhere; the ridges left and right, none
         * straight behind the stage, where the view goes on to the horizon (the maintainer, 2026-12-14: "not have
         * mountains directly in the middle ... mountains left and right and also small ones, while we still have a far
         * view in the middle"), between their peaks dipping to the valley's floor; each farther one lower to the eye and
         * paler, its edge catching the light, the cloud lying in the valley at its foot.
         */
        val RIDGE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$PEAKS_GLSL
uniform sampler2D uOutline;
uniform float uOutlineBaked;
varying vec3 vWorld;
varying vec3 vRing;

// where the light on a peak standing at [at], [dist] m out, comes from: the land's sun, taken as a place some way before
// the peaks, so every mountain is lit on its side toward it and lies in shade on the other (`ref/style.md`, "The horizon
// is the light")
vec3 vPeakSun(vec3 at, float dist) {
  vec2 place = vSunPlace(${PEAK_SUN_OUT.toFixed(2)} * dist);
  return normalize(vec3(place.x - at.x, ${PEAK_SUN_HIGH.toFixed(2)} * dist, place.y - at.z));
}

// the light of a peak's face at [at] on ring [i] (its [dist], its [slope]), from the peak it lies on ([peak], vRidge):
// the peak as a body, a pyramid with its summit, the corners of
// its foot left and right on the ring, and a front corner toward the stage, set to one side, so the arete from the
// summit to it leans as a mountain's does. Its faces are cut into few large planes, each lit or in shade, as a painter
// lays them down ([vHewn]), fanning out from the summit. In the
// [haze] of its distance, thinner the higher the point stands (HAZE_LIFT)
vec3 vPeakFace(vec3 at, float angle, float dist, float slope, float i, vec4 peak, vec3 haze) {
  bool giant = i > ${GIANT}.0 - 0.5;
  // (the motif stands clearer than its distance would have it)
  float misty = vMisty(dist * (giant ? ${GIANT_CLEAR.toFixed(2)} : 1.0), 1300.0 + ${HAZE_LIFT.toFixed(1)} * max(at.y, 0.0));

  // (a face all but lost in the haze is the haze: its light is not worked out; KLANG-00551, way 5)
  if (misty > 0.985) {
    return haze;
  }

  float top = dist * slope * (1.3 * peak.z - 0.3) * vLowered(angle, i);
  float foot = dist * slope * -0.3;
  float tall = max(top - foot, 1.0);
  float wide = peak.y * dist;
  float lean = (peak.w - 0.5) * 1.4;
  vec3 summit = vec3(0.0, top, 0.0);
  vec3 left = vec3(-wide, foot, 0.0);
  vec3 right = vec3(wide, foot, 0.0);
  vec3 front = vec3(lean * wide, foot, wide * 0.9);
  float t = peak.x * dist;
  float down = clamp((top - at.y) / tall, 0.0, 3.0);
  vec2 q = vec2(t / wide, down);
  float off = q.x - lean * down;
  vec3 n = off < 0.0 ? cross(front - summit, left - summit) : cross(right - summit, front - summit);
  n = normalize(n);
  if (n.z < 0.0) {
    n = -n;
  }
  // (the planes fan out from the summit and grow toward the foot: great ones, smaller ones on them, and broken rock)
  vec2 fan = vec2(off / (0.22 + 0.78 * down), down) + peak.w * 37.0;
  float size = giant ? 1.5 : 1.0;
  vec2 g1 = vHewn(fan * vec2(2.3, 2.9) * size);
  vec2 g2 = vHewn(fan * vec2(5.7, 6.1) * size + 11.0);
  vec2 g3 = vHewn(fan * vec2(15.0, 14.0) * size + 23.0);
  vec2 tilt = 1.0 * g1 + 0.62 * g2 + 0.30 * g3;
  n = normalize(n + vec3(tilt.x, 0.55 * tilt.y, 0.0));
  // (from the summit's frame, round the ring and in toward the stage, to the world's)
  float a0 = angle - peak.x;
  vec3 round_ = vec3(cos(a0), 0.0, sin(a0));
  vec3 inward = vec3(-sin(a0), 0.0, cos(a0));
  vec3 nw = normalize(n.x * round_ + vec3(0.0, n.y, 0.0) + n.z * inward);
  float sun = smoothstep(0.38, 0.62, dot(nw, vPeakSun(at, dist)));

  // (a face runs out into half light where its peak ends, so two peaks never meet in a cut)
  sun = mix(0.4, sun, 1.0 - smoothstep(0.7, 1.15, abs(q.x)));
  // (and what is kept low before the giant steps back in its light as well: pressed flat, its peaks met in a cut)
  sun = mix(0.45, sun, 0.25 + 0.75 * vLowered(angle, i));

  // the snow above its line, lying lower on the ledges and in the shade's gullies, blown off the steep planes
  float line = (giant ? ${GIANT_SNOW.toFixed(1)} : ${SNOW_LINE.toFixed(1)})
    + ${SNOW_WANDER.toFixed(1)} * (1.6 * tilt.x - 1.4 * g2.y + 1.2 * g3.x);
  float snow = smoothstep(line - 25.0, line + 25.0, at.y);

  // one warm side and one cool one: the horizon's light on the planes toward it, the sky's on the others
  // (the ranges away from the sun, behind the audience, get little of it, as their sky does)
  float toward = dot(vec2(sin(angle), -cos(angle)), vSunPlace(1.0));
  vec3 lamp = (uLandGlow * 1.05 + uSunGlow * 0.5) * mix(0.22, 1.0, smoothstep(-0.6, 0.7, toward));
  vec3 shade = uSkyLow * 0.9 + uSkyHigh * 0.8 + uVistaMist * 0.35;
  float grain = 1.0 + 0.22 * g2.y + 0.16 * g3.y;
  vec3 rock = mix(vec3(0.42, 0.42, 0.44) * shade, vec3(0.80, 0.60, 0.50) * lamp, sun) * grain;
  float bright = dot(shade, vec3(0.3, 0.55, 0.15));
  vec3 cap = mix(mix(shade, vec3(bright), 0.35) * 1.5, mix(lamp, vec3(dot(lamp, vec3(0.3, 0.55, 0.15))), 0.45) * 1.7 + bright * 0.5, sun);
  vec3 light = mix(rock, cap, snow);

  return mix(light, haze, misty);
}

// the nearest hills, right outside the theatre: broken rock as old as the carved stones, its planes in metres, not in
// shares of a mountain ([above] m over its outline, so negative below it). It stands between the stage and the light, so
// its faces lie in shade: the planes that lean back catch the sky, the crest the horizon's light, and it sinks into the
// dark toward its foot, where the theatre begins (`ref/style.md`: the closest layer never competes with the stage)
vec3 vRimFace(vec3 at, float angle, float dist, float above) {
  vec2 p = vec2(angle * dist, at.y);
  vec2 g1 = vHewn(p * vec2(0.22, 0.42) + dist);
  vec2 g2 = vHewn(p * vec2(0.75, 1.10) + 7.0);
  vec2 g3 = vHewn(p * vec2(2.6, 3.4) + 19.0);
  vec2 tilt = g1 + 0.6 * g2 + 0.3 * g3;
  float lean = smoothstep(-0.5, 0.9, tilt.y + 0.35 * tilt.x * (1.0 - 2.0 * smoothstep(-0.15, 0.15, angle)));
  float under = max(-above, 0.0);
  float crest = exp(-under * 1.1);
  float sink = exp(-under * 0.34);
  float toSun = pow(max(dot(vec2(sin(angle), -cos(angle)), vSunPlace(1.0)), 0.0), 2.0);
  vec3 light = (uSkyLow * 0.55 + uSkyHigh * 0.4 + uVistaMist * 0.12) * mix(0.18, 0.75, lean) * sink;
  light += uLandGlow * vec3(0.9, 0.8, 0.7) * (0.05 * lean * sink + 0.30 * crest * smoothstep(0.3, 0.8, lean)) * mix(0.35, 1.0, toSun);
  return mix(light, uVistaMist * 0.95, vMisty(dist, 1600.0));
}

// the snow the wind blows off a summit standing [top] m high at the direction [from], at [at], [size] times as large as
// the giant's: a thin veil to the lee, torn, sinking as it goes; its cover
float vPlume(vec3 at, float angle, float from, float top, float size) {
  float lee = (angle - from) * ${GIANT_R.toFixed(1)} / (size * ${PLUME_LONG.toFixed(1)});
  if (lee < -0.02 || lee > 1.0) {
    return 0.0;
  }
  float high = size * ${PLUME_HIGH.toFixed(1)};
  float middle = top + high * (0.35 * sqrt(max(lee, 0.0)) - 0.55 * lee);
  float wide = high * (0.12 + 0.70 * lee);
  float torn = textureLod($CLOUDS_UNIFORM, vec2(lee * 0.42 - uVistaTime * 0.016, at.y / 1500.0 + uVistaTime * 0.002), 0.0).g;
  float off = abs(at.y - middle + (torn - 0.5) * wide * 1.6) / wide;
  return (1.0 - smoothstep(0.2, 1.0, off)) * smoothstep(-0.02, 0.03, lee) * pow(1.0 - max(lee, 0.0), 1.4) * smoothstep(0.2, 0.6, torn);
}

void main() {
  float i = floor(vRing.x + 0.5);
  bool hill = i < ${HILLS}.0 - 0.5;
  bool giant = i > ${GIANT}.0 - 0.5;
  float dist = vRing.y;
  float slope = vRing.z;
  vec3 at = vWorld;
  float angle = atan(at.x, -at.z);
  vec4 peak;
  float outline;
  // (the ring's outline at this direction and the peak it belongs to: looked up in the picture made once, [Outlines];
  // worked out here only where the card cannot draw such a picture)
  if (uOutlineBaked > 0.5) {
    ivec2 size = textureSize(uOutline, 0);
    float row = giant ? ${RINGS}.0 : i;
    float u = angle / 6.2831853 + 0.5;
    outline = textureLod(uOutline, vec2(u, (row + 0.5) / float(size.y)), 0.0).r;
    int column = min(int(u * float(size.x)), size.x - 1);
    peak = texelFetch(uOutline, ivec2(column, int(row) + ${OUTLINE_ROWS}), 0);
    // (stored as how far round from its summit the picture's pixel lies, a small number a half float holds finely;
    // the summit's own direction, up to 3.7, it held to a pixel's width on the far ranges only)
    peak.x += angle - ((float(column) + 0.5) / float(size.x) - 0.5) * 6.2831853;
  } else {
    outline = giant ? vGiant(at.xz, peak) : vRidge(at.xz, i * 7.3, peak);
  }
  float base = vPeaksGround(at.xz);
  float high = vRingHigh(angle, i, dist, slope, outline, base);
  if (hill) {
    // (broken along its crest: blocks and gaps a metre or two wide)
    float run = angle * dist;
    high += dist * 0.011 * (vNoise(vec2(run * 0.55, dist)) + 0.5 * floor(3.0 * vNoise(vec2(run * 0.9, dist + 5.0))) / 3.0 - 0.7);
  }
  float above = at.y - max(high, base);
  // (for a mirror's eye below the floor, outside the nearest hills' ring, cut at its own ground too, or it would see
  // the card's foot as a dark hill; an eye above the land has the ground's depth for that; and the hills only behind
  // the surface behind the fence, their ring runs inside the theatre at the sides)
  float k = vCover(above) * (cameraPosition.y < 0.0 ? vCover(base - at.y) : 1.0);
  if (hill) {
    k *= vCover(-vPastFloor(at.xz, 2.0));
  }
  // (a far range is cut at its own ground for every eye: out there the ground's mesh is too coarse to hide the
  // card's foot, which stood in the valley as steps)
  if (i > ${RIDGES_END}.0 - 0.5) {
    k *= vCover(base - at.y);
  }
  // (off the giant's summit, and off its white shoulder, which the stadium sees whole)
  float plume = 0.0;
  if (giant) {
    plume = vPlume(at, angle, ${GIANT_AT.toFixed(2)}, ${GIANT_TOP.toFixed(1)}, 1.0);
    plume = max(plume, vPlume(at, angle, ${(GIANT_AT + SHOULDER_AT).toFixed(2)}, ${SHOULDER_TOP.toFixed(1)}, 0.6)) * (1.0 - k);
  }
  if (k + plume <= 0.0) {
    discard;
  }
  vec3 shape;
  float down = clamp(-above / max(high - base, 1.0), 0.0, 1.0);
  if (hill) {
    shape = vRimFace(at, angle, dist, above);
  } else {
    vec3 haze = vHaze(at - cameraPosition, vSun(), dist, ${HAZE_GLOW.toFixed(1)});
    shape = vPeakFace(at, angle, dist, slope, i, peak, haze);
    // (each range paler down to its foot, where the mist lies between the ranges, so they stand behind each other in
    // layers; the maintainer's pictures, 2026-12-15)
    shape = mix(shape, haze, (giant ? 0.45 : 0.65) * pow(down, giant ? 1.6 : 0.8));
    shape = mix(shape, haze, (1.0 - smoothstep(base, base + dist * 0.05, at.y)) * 0.6);
  }
  gl_FragColor = vec4(shape * k, k);
  if (plume > 0.0) {
    vec3 snow = uSkyLow * 0.9 + uVistaMist * 0.4 + uLandGlow * 0.5;
    gl_FragColor += vec4(snow * plume, plume) * 0.85;
  }
}"""
    }
}
