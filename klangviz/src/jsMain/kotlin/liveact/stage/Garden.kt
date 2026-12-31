/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.smooth
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Camera
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * The garden (`?vista=garden`, KLANG-00576) in the far scene, a [FarLand]: the [Desert]'s counterpart. The maintainer,
 * 2026-12-30: "In the desert the warrior destroys everything and leaves a desert behind. The opposite is a blossoming
 * garden where the heroine is a kind woman / mother statue". After gfx-playground's `/garden` (GFX-00065).
 *
 * The same picture, answered, so the two are known as a pair: she stands where he stands and is as tall ([statue]), his
 * broken temple is whole ([temple]), his half sunk blocks lie level ([carved]), blossoming trees stand where his
 * pyramids are ([PAPER_TREES]), his dunes are meadow ([meadow]) and his blown sand is petals ([petals]). Life comes from her: a brook
 * from her feet to the stage, the blossom thickest along it.
 *
 * She is a young woman alone, or a mother who helps a child up, by the show's [seed] ("Both at random choice", the maintainer):
 * one of them all through a show, the same in every run of that show.
 *
 * What moves: her dress and hair, slowly, as large as they are; petals on the wind; the flowers near by, and the crowns.
 *
 * Cost: the meadow a disc of [GROUND_RINGS] x [GROUND_ROUND], three heights a corner (two noises each, four beyond the
 * middle distance), and for a pixel three noises and the nine places of the drifts' net; the cuts some 4100 triangles, all flat
 * colours; [PLANTS] and [PETALS] small cards.
 * The light in the air is [LandAir]'s, its cost there.
 */
internal class Garden(uniforms: Uniforms, seed: Int) : FarLand {

    override val look = VistaLook.Garden

    /** The meadow and its hills, from the stage's middle out to [GROUND_R]. */
    val meadow: Mesh = farGround(
        look = farMaterial(uniforms = uniforms, look = look, vertex = GROUND_VERTEX, fragment = GROUND_FRAGMENT, draw = FarDraw.SOLID),
        rings = GROUND_RINGS, round = GROUND_ROUND, reach = GROUND_R,
    )

    /** The statue, and the trees: flat cuts, each facing the stage's middle. */
    val statue: Mesh = paper(uniforms = uniforms, cuts = Cuts().also { it.woman(mother = isMother(seed)) })
    val trees: Mesh = paper(uniforms = uniforms, cuts = Cuts().also { cuts -> PAPER_TREES.forEach { cuts.tree(it) } })

    /** The temple beside her, as it was before it broke. */
    val temple: Mesh = Three.addon.createMesh(
        farMerged(temple()),
        farMaterial(uniforms = uniforms, look = look, vertex = FAR_VERTEX, fragment = TEMPLE_FRAGMENT, draw = FarDraw.SOLID),
    ).also {
        it.position.set(Desert.STATUE_X, 0.0, Desert.STATUE_Z)
        it.rotation.y = atan2(-Desert.STATUE_X, -Desert.STATUE_Z)
        it.frustumCulled = false
    }

    /** The carved blocks right outside the fence, whole and level. */
    val carved: List<Mesh>

    init {
        val carvedLook = farMaterial(
            uniforms = uniforms, look = look, vertex = FAR_OWN_VERTEX, fragment = CARVED_FRAGMENT, draw = FarDraw.SOLID,
        )

        carved = Desert.CARVED.map { lies ->
            Lies(x = lies.x, y = CARVED_HIGH * 0.42, z = lies.z, turn = lies.turn)
                .lay(Three.addon.createMesh(farBox(wide = CARVED_WIDE, high = CARVED_HIGH, deep = CARVED_HIGH), carvedLook))
        }
    }

    /** The flowers and tufts of grass near by, far to near. */
    val plants: Mesh = cards(
        uniforms = uniforms, places = plantPlaces(), vertex = PLANT_VERTEX, fragment = PLANT_FRAGMENT, order = 1,
    )

    /** What the wind carries. */
    val petals: Mesh = cards(
        uniforms = uniforms, places = List(PETALS) { listOf(hash01(it * 3.1 + 0.7), hash01(it * 5.3 + 1.9), hash01(it * 7.7 + 4.1), 0.0) },
        vertex = PETAL_VERTEX, fragment = PETAL_FRAGMENT, order = 2,
    )

    override val things = listOf(meadow, statue, trees, temple, plants, petals) + carved

    /** The light in the garden's air, with the shadows the statue, the trees and the temple throw in it. */
    private val air = LandAir(
        uniforms = uniforms,
        place = AirPlace.GARDEN,
        casts = listOf(statue to PAPER_VERTEX, trees to PAPER_VERTEX, temple to FAR_VERTEX).map { (mesh, vertex) ->
            mesh to farMaterial(uniforms = uniforms, look = look, vertex = vertex, fragment = LandAir.SHADE_FRAGMENT, draw = FarDraw.SOLID)
        },
    )

    override fun prepare(renderer: WebGLRenderer) {
        air.prepare(renderer)
    }

    override fun ahead(renderer: WebGLRenderer, camera: Camera) {
        air.draw(renderer = renderer, camera = camera)
    }

    override fun dispose() {
        air.dispose()
    }

    /** A mesh of [cuts]. */
    private fun paper(uniforms: Uniforms, cuts: Cuts): Mesh = Three.addon.createMesh(
        cuts.geometry(),
        farMaterial(uniforms = uniforms, look = look, vertex = PAPER_VERTEX, fragment = PAPER_FRAGMENT, draw = FarDraw.SOLID),
    ).also {
        it.frustumCulled = false
    }

    /** Small cards, one at each of [places] (four numbers the shader knows, `aPlace`), `aCorner` which corner (-1 to 1). */
    private fun cards(uniforms: Uniforms, places: List<List<Double>>, vertex: String, fragment: String, order: Int): Mesh {
        val place = ArrayList<Double>()
        val corner = ArrayList<Double>()

        for (one in places) {
            for ((across, up) in listOf(-1.0 to -1.0, 1.0 to -1.0, 1.0 to 1.0, -1.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0)) {
                place.addAll(one)
                corner.addAll(listOf(across, up, 0.0))
            }
        }

        val geometry = Three.addon.createBufferGeometry().also {
            // (three.js counts the corners by `position`)
            it.setAttribute("position", Three.addon.createFloat32Attribute(corner.toTypedArray(), 3))
            it.setAttribute("aPlace", Three.addon.createFloat32Attribute(place.toTypedArray(), 4))
        }
        val material = farMaterial(uniforms = uniforms, look = look, vertex = vertex, fragment = fragment, draw = FarDraw.OVER)

        return Three.addon.createMesh(geometry, material).also {
            it.frustumCulled = false
            it.renderOrder = order
        }
    }

    /**
     * A thing that stands: how far off and round (radians, to the right of straight behind the stage) and how high; a tree
     * turned the other way, or with the spear ([BlossomTree]).
     */
    class Stands(val r: Double, val round: Double, val high: Double, val mirrored: Boolean = false, val shoot: Boolean = false) {
        val x: Double get() = r * sin(round)
        val z: Double get() = -r * cos(round)
    }

    /** Flat pieces standing in the land, laid over each other in the order they come. */
    private class Cuts {
        private val position = ArrayList<Double>()
        private val stands = ArrayList<Double>()
        private val color = ArrayList<Double>()

        /** The statue, a [mother] with her child or a young woman alone. */
        fun woman(mother: Boolean) {
            val whole = if (mother) GardenCut.MOTHER else GardenCut.YOUNG
            val lit = if (mother) GardenCut.MOTHER_LIT else GardenCut.YOUNG_LIT
            val metres = Desert.STATUE_HIGH / 1000

            // her cloth and her hair are in the wind, her hands are not
            fun wind(x: Double, y: Double): Double = when {
                y < 520.0 -> CLOTH_SWING * smooth((x - 130.0) / 350.0)
                y > 640.0 -> CLOTH_SWING * 0.8 * smooth((x - 110.0) / 270.0)
                else -> 0.0
            }

            for ((outlines, tone) in listOf(whole to HER_DARK, lit to HER_LIT)) {
                val before = if (tone === HER_LIT) 1.5 else 0.0

                outlines.forEach { outline ->
                    for ((x, y) in cutTriangles(StatueCut.corners(outline))) {
                        corner(at = HER, x = x * metres, y = y * metres, z = before, wind = wind(x = x, y = y), tone = tone)
                    }
                }
            }
        }

        fun tree(at: Stands) {
            BlossomTree(seed = (at.r * 7).toInt(), mirrored = at.mirrored, shoot = at.shoot).pieces.forEachIndexed { i, piece ->
                for ((x, y) in cutTriangles(piece.corners)) {
                    corner(
                        at = at, x = x * at.high, y = y * at.high, z = at.r * LAYER * i,
                        wind = 0.012 * at.high * smooth((y - 0.4) / 0.6), tone = TREE_TONES.getValue(piece.tone),
                    )
                }
            }
        }

        /** A corner of the thing that stands [at] a place: across, up and before it, how far the [wind] swings it, all in metres. */
        private fun corner(at: Stands, x: Double, y: Double, z: Double, wind: Double, tone: List<Double>) {
            position.addAll(listOf(x, y, z))
            stands.addAll(listOf(at.x, at.z, wind))
            color.addAll(tone)
        }

        fun geometry(): BufferGeometry = Three.addon.createBufferGeometry().also {
            it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
            it.setAttribute("aStands", Three.addon.createFloat32Attribute(stands.toTypedArray(), 3))
            it.setAttribute("aTone", Three.addon.createFloat32Attribute(color.toTypedArray(), 4))
        }
    }

    companion object {
        /** Whether the show of [seed] has the mother (else the young woman). */
        fun isMother(seed: Int): Boolean = hash01(seed * 12.9 + 4.7) < 0.5

        /** Whether a brook runs from her feet. A trial, to be judged in the show (the maintainer, 2026-12-30). */
        private const val BROOK = true

        /** How many flowers and tufts stand near by, and how many petals the wind carries: to be judged in the show too. */
        const val PLANTS = 2600
        const val PETALS = 260

        /** The meadow's mesh: how far out, its rings and its steps round. */
        private const val GROUND_R = 14_000.0
        private const val GROUND_RINGS = 220
        private const val GROUND_ROUND = 512

        /** How far a piece of a tree lies before the last, by its distance: enough for the depth to tell them apart. */
        private const val LAYER = 0.0006

        /** How far the wind swings her dress at its hem, in metres. */
        private const val CLOTH_SWING = 5.0

        /**
         * The trees. The great one at the right, on a knoll of its own ([KNOLL]), is level 2, the first thing behind the fence; it bears
         * the warrior's spear. Two at her side; two where the pyramids stand in the desert, as tall as they.
         */
        val PAPER_TREES = listOf(
            Stands(r = Desert.PYRAMIDS[1].r, round = Desert.PYRAMIDS[1].round, high = Desert.PYRAMIDS[1].high, mirrored = true),
            Stands(r = Desert.PYRAMIDS[0].r, round = Desert.PYRAMIDS[0].round, high = Desert.PYRAMIDS[0].high),
            Stands(r = 1040.0, round = -0.40, high = 46.0, mirrored = true),
            Stands(r = 900.0, round = -0.13, high = 30.0),
            Stands(r = 320.0, round = 0.62, high = 26.0, mirrored = true),
            Stands(r = 210.0, round = -0.78, high = 24.0),
            Stands(r = 135.0, round = 0.30, high = 19.0, shoot = true),
        )
        private val KNOLL = PAPER_TREES.last()

        /** Her place and height: the warrior's. */
        private val HER = Stands(r = Desert.STATUE_R, round = Desert.STATUE_ROUND, high = Desert.STATUE_HIGH)

        // The papers' colours, linear, and how much of the horizon's light they take
        private val HER_DARK = listOf(0.10, 0.15, 0.13, 0.0)
        private val HER_LIT = listOf(0.66, 0.52, 0.32, 0.9)
        private val TREE_TONES = mapOf(
            BlossomTree.Tone.WOOD to listOf(0.10, 0.11, 0.10, 0.0),
            BlossomTree.Tone.WOOD_LIT to listOf(0.55, 0.38, 0.22, 0.8),
            BlossomTree.Tone.SHADE to listOf(0.50, 0.17, 0.25, 0.10),
            BlossomTree.Tone.BODY to listOf(0.88, 0.36, 0.42, 0.35),
            BlossomTree.Tone.LIGHT to listOf(1.0, 0.66, 0.60, 0.8),
        )

        /** The temple as the desert's was ([Desert.COLUMNS]), each column whole, its beams and a flat roof on them. */
        private fun temple(): List<BufferGeometry> {
            val parts = mutableListOf<BufferGeometry>()
            val middle = Desert.COLUMN_FIRST + Desert.COLUMN_STEP * 3

            fun put(part: BufferGeometry, x: Double, y: Double, z: Double) {
                part.translate(x = x, y = y, z = z)
                parts.add(part)
            }

            put(farBox(wide = Desert.TEMPLE_WIDE, high = 3.0, deep = Desert.TEMPLE_DEEP), x = middle, y = 1.5, z = Desert.TEMPLE_Z)

            for ((z, highs) in Desert.COLUMNS) {
                highs.indices.forEach { i ->
                    val x = Desert.COLUMN_FIRST + Desert.COLUMN_STEP * i

                    put(farCylinder(top = 2.0, bottom = 2.4, high = 38.0, sides = 10), x = x, y = 22.0, z = z)
                }

                put(farBox(wide = Desert.COLUMN_STEP * 6 + 7.0, high = 4.0, deep = 5.0), x = middle, y = Desert.TEMPLE_TOP - 2.0, z = z)
            }

            put(
                farBox(wide = Desert.TEMPLE_WIDE, high = 2.5, deep = Desert.TEMPLE_DEEP - 6.0),
                x = middle, y = Desert.TEMPLE_TOP + 1.25, z = Desert.TEMPLE_Z,
            )

            return parts
        }

        private const val CARVED_WIDE = 4.2
        private const val CARVED_HIGH = 2.1

        /** Where the flowers and tufts stand: x, z, a number of its own, and 1 for a flower, 0 for a tuft; far to near. */
        private fun plantPlaces(): List<List<Double>> = List(PLANTS) { i ->
            // evenly over the picture from the stadium, so thinner far off
            val r = 1.0 / (1.0 / 20.0 + (1.0 / 230.0 - 1.0 / 20.0) * hash01(i * 2.17 + 0.3).pow(0.75))
            val a = (hash01(i * 4.73 + 1.1) - 0.5) * 2.5

            listOf(r * sin(a), -r * cos(a), hash01(i * 6.91 + 2.6), if (hash01(i * 9.37 + 3.3) < 0.55) 1.0 else 0.0)
        }.sortedBy { it[1] }

        /** The ground's height (`gGround`), where the brook runs (`gBrook`) and where it blooms (`gBloom`), at [xz]. */
        private val LAND_GLSL = """
const vec2 HER = vec2(${Desert.STATUE_X.toFixed(1)}, ${Desert.STATUE_Z.toFixed(1)});
const vec2 KNOLL = vec2(${KNOLL.x.toFixed(1)}, ${KNOLL.z.toFixed(1)});
float gPast(vec2 xz) { return length(xz - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)})) - ${BACK_R.toFixed(1)}; }

// how far to the side of the way from the stage to her
float gAside(vec2 xz) {
  vec2 to = normalize(HER);
  return dot(xz, vec2(-to.y, to.x));
}

// 0 in the brook's middle, 1 at its bank; it winds from her feet to the stage's left, narrower in metres as it
// comes, so that it is seen all the way
float gBrook(vec2 xz) {
  float t = clamp(xz.y / HER.y, 0.0, 1.0);
  float mid = mix(-9.0, HER.x + 22.0, t);
  mid += (24.0 * sin(xz.y * 0.021 + 0.8) + 9.0 * sin(xz.y * 0.057)) * smoothstep(0.0, 0.10, t) * (1.0 - t);
  return !$BROOK || xz.y < HER.y + 12.0 || xz.y > 0.0 ? 9.0 : abs(xz.x - mid) / (2.3 + 5.0 * t);
}

float gGround(vec2 xz) {
  float r = length(xz);
  float keep = smoothstep(6.0, 70.0, gPast(xz)) * smoothstep(150.0, 380.0, length(xz - HER));
  float sight = mix(0.18, 1.0, max(smoothstep(40.0, 240.0, abs(gAside(xz))), smoothstep(1300.0, 1900.0, r)));
  float h = 7.0 * vNoise(xz / 95.0 + 4.0) + 24.0 * vNoise(xz / 430.0 + 9.0) * smoothstep(250.0, 800.0, r);
  float far_ = r > 1300.0 ? (200.0 * vNoise(xz / 1700.0 + 2.0) + 75.0 * vNoise(xz / 640.0 + 6.0)) * smoothstep(1300.0, 3800.0, r) : 0.0;
  vec2 k = (xz - KNOLL) / 42.0;
  return (h * sight + far_) * keep + 6.0 * exp(-dot(k, k));
}

// life comes from her: thickest round her feet and along the way from her to the stage
float gBloom(vec2 xz) {
  float t = clamp(length(xz) / 1000.0, 0.0, 1.0);
  float off = gAside(xz) / (55.0 + 130.0 * t);
  float ahead = smoothstep(0.1, -0.5, xz.y / max(length(xz), 1.0));
  return (0.24 + 0.76 * exp(-off * off * 0.8)) * mix(0.35, 1.0, ahead) * (1.0 - smoothstep(1100.0, 2200.0, length(xz)));
}"""

        /** The garden's light on something of colour [albedo] facing [n]: from the left and a little behind, as the desert's. */
        private val LIT_GLSL = """
// (the sky's light with half its colour: all of its blue green on them, the pinks were grey)
vec3 gCool(vec3 c) { return mix(vec3(dot(c, vec3(0.3, 0.55, 0.15))), c, 0.45); }
vec3 gLit(vec3 albedo, vec3 n, float t) {
  float direct = smoothstep(0.05, 0.60, dot(n, normalize(vec3(-0.8, 0.45, -0.35))));
  vec3 shade = gCool(mix(uSkyLow, uSkyHigh, 0.5 + 0.5 * n.y) * 0.9 + uVistaMist * 0.45);
  vec3 light = uLandGlow * 0.60 + uSunGlow * 0.6;
  // (near the fence in the evening's shade, so the stage stays the brightest thing)
  return albedo * (shade + light * direct) * mix(0.70, 1.0, smoothstep(50.0, 500.0, t));
}
vec3 gHazed(vec3 c, vec3 way, float t, float thick) { return mix(c, vHaze(way, vSun(), t, 1500.0), vMisty(t, thick)); }"""

        private val GROUND_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vUp;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  float e = 1.0 + 0.006 * length(vWorld.xz);
  float h = gGround(vWorld.xz);
  vUp = normalize(vec3(h - gGround(vWorld.xz + vec2(e, 0.0)), e, h - gGround(vWorld.xz + vec2(0.0, e))));
  vWorld.y = h;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        /**
         * The meadow: broad flat greens, paler the farther, light on the slopes toward the sun; blossom in drifts, flat patches in the
         * places of a net that is wider the farther out (by the land's own middle, so nothing changes as the eye moves); the brook
         * with the horizon's light in it.
         */
        val GROUND_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LAND_GLSL
$LIT_GLSL
${LandAir.AIR_GLSL}
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vUp;

// the drift at [p], nets [size] m wide, where [bloom] says how many: its colour and cover; [soft]: a pixel, in metres
vec4 gDrifts(vec2 p, float size, float bloom, float soft) {
  vec4 best = vec4(0.0);
  vec2 q = p / size;
  vec2 c = floor(q);
  for (int y = -1; y <= 1; y++) {
    for (int x = -1; x <= 1; x++) {
      vec2 k = c + vec2(float(x), float(y));
      float own = vHash(k + size);
      if (own > bloom) {
        continue;
      }
      vec2 d = q - k - vec2(vHash(k + 3.7), vHash(k + 57.3));
      float a = atan(d.y, d.x);
      float wide = (0.30 + 0.42 * vHash(k + 91.1)) * (1.0 + 0.16 * sin(a * 3.0 + own * 40.0) + 0.10 * sin(a * 7.0 + own * 90.0));
      float in_ = (wide - length(d)) * size / soft;
      if (in_ > 0.0) {
        float pick = vHash(k + 23.9);
        vec3 col = pick < 0.40 ? vec3(0.72, 0.27, 0.34) : (pick < 0.66 ? vec3(0.86, 0.56, 0.50) : vec3(0.60, 0.17, 0.25));
        col = pick < 0.84 ? col : vec3(0.85, 0.63, 0.25);
        best = vec4(col, max(best.a, min(in_, 1.0)));
      }
    }
  }
  return best;
}

void main() {
  vec2 xz = vWorld.xz;
  vec3 way = vWorld - cameraPosition;
  float t = length(way);
  float r = max(length(xz), 24.0);
  vec3 n = normalize(vUp);
  vec3 green = mix(vec3(0.085, 0.235, 0.050), vec3(0.20, 0.38, 0.075), smoothstep(90.0, 500.0, r));
  green = mix(green, vec3(0.22, 0.38, 0.14), smoothstep(700.0, 3000.0, r));
  green *= 0.82 + 0.36 * smoothstep(0.35, 0.65, vNoise(xz / (6.0 + 0.05 * r) + 11.0));
  float bloom = gBloom(xz);
  float brook = gBrook(xz);
  // (each ring's net twice as wide as the last; the drifts fade where two rings meet)
  float ring = log2(r / 24.0);
  float level = floor(ring);
  float seam = smoothstep(0.0, 0.10, ring - level) * smoothstep(1.0, 0.90, ring - level);
  float soft = t * 0.0014 / max(abs(way.y) / t, 0.05);
  vec4 drift = gDrifts(xz, 3.4 * exp2(level), bloom * 0.85 * smoothstep(1.2, 2.2, brook), soft);
  vec3 albedo = mix(green, drift.rgb, drift.a * seam * 0.72);
  vec3 c = gLit(albedo, n, t);
  if (brook < 1.4) {
    // the brook: the sky over the horizon in it, a few flat glints; a dark bank
    float run = sin(xz.y * 0.55 / (1.0 + r * 0.004) + 2.0 * sin(xz.x * 0.33) + uVistaTime * 0.9);
    vec3 water = uSkyHigh * 1.5 + uSkyLow * 0.35 + uLandGlow * 0.10;
    water += uLandGlow * 0.55 * smoothstep(0.74, 0.90, run) * smoothstep(0.95, 0.5, brook);
    float edge = clamp((1.0 - brook) * 6.0 / soft, 0.0, 1.0);
    c = mix(c * mix(0.62, 1.0, smoothstep(1.0, 1.4, brook)), water, edge);
  }
  c = gHazed(c, way, t, 2600.0);
  c = vFloorBeyond(t, xz, c * airGround(vWorld), 10.0, 2.0);
  gl_FragColor = airOver(vec4(c, 1.0), vClipAt, vWorld);
}"""

        /** The cuts' corners: each piece round its foot, turned to the stage's middle, what is loose in the wind, slowly. */
        private val PAPER_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
uniform float uVistaTime;
attribute vec3 aStands;
attribute vec4 aTone;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec4 vTone;
varying float vHigh;
void main() {
  vec3 p = position;
  float t = uVistaTime;
  float wave = 0.65 * sin(t * 0.62 - p.x * 0.065 + p.y * 0.02) + 0.35 * sin(t * 1.07 - p.x * 0.11 + p.y * 0.05);
  p.y += aStands.z * (0.75 + 0.25 * sin(t * 0.17)) * wave;
  p.x += 0.5 * aStands.z * sin(t * 0.47 + p.y * 0.03 + aStands.x);
  vec2 back = normalize(aStands.xy);
  vHigh = p.y;
  vTone = aTone;
  vWorld = vec3(aStands.x, gGround(aStands.xy) + p.y, aStands.y);
  vWorld.xz += vec2(-back.y, back.x) * p.x - back * p.z;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        /** Flat tones: each paper's colour in the sky's light, the lit ones in the horizon's too; the feet in the haze. */
        val PAPER_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
${LandAir.AIR_GLSL}
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec4 vTone;
varying float vHigh;
void main() {
  vec3 way = vWorld - cameraPosition;
  float t = length(way);
  vec3 cool = gCool(uSkyLow * 0.70 + uSkyHigh * 0.55 + uVistaMist * 0.40);
  vec3 c = vTone.rgb * (cool + (uLandGlow * 0.75 + uSunGlow * 0.5) * vTone.a);
  float haze = vMisty(t, 11000.0);
  haze = mix(haze, 1.0, 0.25 * (1.0 - smoothstep(0.0, 40.0, vHigh)) * smoothstep(300.0, 900.0, t));
  c = mix(c, vHaze(way, vSun(), t, 1500.0), haze);
  gl_FragColor = airOver(vec4(c, 1.0), vClipAt, vWorld);
}"""

        /** The temple: pale stone, one light side toward the middle and one in shade. */
        val TEMPLE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
${LandAir.AIR_GLSL}
varying vec3 vWorld;
varying vec3 vClipAt;
void main() {
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  n = dot(n, cameraPosition - vWorld) < 0.0 ? -n : n;
  vec3 way = vWorld - cameraPosition;
  float t = length(way);
  gl_FragColor = airOver(vec4(gHazed(gLit(vec3(0.40, 0.38, 0.32), n, t), way, t, 4600.0), 1.0), vClipAt, vWorld);
}"""

        /** A carved block, whole: a frame and a row of blossoms on its long sides, gold in the grooves; moss on top, grass at its foot. */
        val CARVED_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
varying vec3 vWorld;
varying vec3 vOwn;
void main() {
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  n = dot(n, cameraPosition - vWorld) < 0.0 ? -n : n;
  vec2 face = abs(n.y) > 0.7 ? vWorld.xz : vec2(vWorld.x - vWorld.z, vWorld.y);
  vec2 hewn = vHewn(face * vec2(0.8, 0.6)) + 0.5 * vHewn(face * 2.3 + 5.0);
  vec3 stone = vec3(0.36, 0.34, 0.30) * (1.0 + 0.18 * hewn.y) * (0.75 + 0.45 * vNoise(face * 0.6));
  float moss = max(smoothstep(0.6, 0.95, n.y) * 0.7, exp(-max(vWorld.y, 0.0) * 3.5)) * smoothstep(0.25, 0.6, vNoise(face * 0.9 + 2.0));
  stone = mix(stone, vec3(0.11, 0.20, 0.06), moss);
  float t = length(vWorld - cameraPosition);
  vec3 c = gHazed(gLit(stone, n, t), vWorld - cameraPosition, t, 2600.0);
  vec2 p = vOwn.xy;
  float frame = abs(max(abs(p.x) - ${(CARVED_WIDE / 2).toFixed(2)}, abs(p.y) - ${(CARVED_HIGH / 2).toFixed(2)}) + 0.24);
  vec2 q = vec2(mod(p.x + 0.55, 1.1) - 0.55, p.y);
  float a = atan(q.y, q.x);
  float blossom = abs(length(q) - 0.42 * (0.55 + 0.45 * abs(cos(a * 2.5 + 0.8))));
  blossom = min(blossom, abs(length(q) - 0.09));
  float line = min(frame, max(blossom, abs(p.x) - 1.65)) - 0.028;
  float worn = (1.0 - moss) * smoothstep(0.15, 0.4, vNoise(p * 1.9 + vWorld.x)) * step(${(CARVED_HIGH / 2 - 0.02).toFixed(3)}, abs(vOwn.z));
  c = mix(c, c * 0.35, vCover(line - 0.03) * worn);
  c += vec3(0.85, 0.50, 0.17) * 0.30 * vCover(line) * worn;
  gl_FragColor = vec4(c, 1.0);
}"""

        /**
         * A flower or a tuft: its card stands on the meadow and turns to the eye, swaying from its foot; larger than life, and
         * never smaller than a pixel or two. None on the theatre's floor, in the brook, and no flower where the meadow does not bloom.
         */
        private val PLANT_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
uniform float uVistaTime;
attribute vec4 aPlace;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vAt;
varying float vOwn;
varying float vFlower;
void main() {
  vec2 xz = aPlace.xy;
  float own = aPlace.z;
  vOwn = own;
  vFlower = aPlace.w;
  vAt = vec2(position.x, position.y * 0.5 + 0.5);
  float kept = vFlower > 0.5 ? gBloom(xz) * (1.5 * smoothstep(0.35, 0.65, vNoise(xz / 9.0 + 21.0))) : 0.8;
  float there = step(vHash(xz), kept) * step(2.5, gPast(xz)) * step(1.3, gBrook(xz));
  float t = length(vec3(xz.x, 0.0, xz.y) - cameraPosition);
  float high = (vFlower > 0.5 ? 0.50 + 0.45 * own : 0.40 + 0.55 * own) * there;
  float half_ = max(high * (vFlower > 0.5 ? 0.42 : 0.55), t * 0.0016 * there);
  vec3 right = vec3(viewMatrix[0][0], viewMatrix[1][0], viewMatrix[2][0]);
  vWorld = vec3(xz.x, gGround(xz) + vAt.y * max(high, half_ * 1.6), xz.y);
  float sway = sin(uVistaTime * 1.1 - xz.x * 0.09 + xz.y * 0.05 + own * 1.5) * (0.6 + 0.4 * sin(uVistaTime * 0.23 - xz.x * 0.03));
  vWorld += normalize(vec3(right.x, 0.0, right.z)) * (position.x * half_ + 0.13 * high * vAt.y * vAt.y * (sway + 0.6));
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        val PLANT_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
${LandAir.AIR_GLSL}
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vAt;
varying float vOwn;
varying float vFlower;
void main() {
  vec3 green = mix(vec3(0.05, 0.13, 0.035), vec3(0.20, 0.32, 0.08), vAt.y * vAt.y);
  vec3 c = green;
  float k;
  if (vFlower > 0.5) {
    // (a stem, and an open blossom of five petals over it, seen a little from above)
    k = vCover(max(abs(vAt.x) - 0.07, vAt.y - 0.62)) * step(vAt.y, 0.62);
    vec2 q = vec2(vAt.x, (vAt.y - 0.68) * 3.1);
    float a = atan(q.y, q.x) + vOwn * 6.0;
    float head = vCover(length(q) - 0.95 * (0.72 + 0.28 * abs(cos(a * 2.5))));
    float pick = fract(vOwn * 17.3);
    vec3 petal = pick < 0.36 ? vec3(0.90, 0.45, 0.50) : (pick < 0.62 ? vec3(1.0, 0.80, 0.70) : vec3(0.76, 0.22, 0.31));
    petal = pick < 0.84 ? petal : vec3(0.95, 0.70, 0.27);
    petal = mix(petal * 0.72, petal, smoothstep(-0.5, 0.4, q.y));
    petal = mix(petal, vec3(0.85, 0.55, 0.15), vCover(length(q) - 0.26));
    c = mix(c, petal * 1.25, head);
    k = max(k, head);
  } else {
    // (three blades from one foot)
    float up = vAt.y;
    float lean = up * up;
    float w = 0.15 * (1.0 - up);
    k = vCover(abs(vAt.x + 0.12 + 0.55 * lean) - w);
    k = max(k, vCover(abs(vAt.x - 0.05 * lean) - w));
    k = max(k, vCover(max(abs(vAt.x - 0.12 - 0.70 * lean) - w, up - 0.82)));
  }
  if (k <= 0.0) {
    discard;
  }
  vec3 way = vWorld - cameraPosition;
  float t = length(way);
  c = gLit(c, normalize(vec3(-0.45, 0.85, 0.0)), t) * airGround(vWorld);
  c = gHazed(c, way, t, 2600.0);
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
}"""

        /**
         * A petal: the wind carries it from the left to the right, rising and sinking, turning
         * over; it grows out of nothing at one side and is gone at the other. Larger than life, so it is seen.
         */
        private val PETAL_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
uniform float uVistaTime;
attribute vec4 aPlace;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vAt;
varying float vOwn;
void main() {
  float t = uVistaTime;
  float own = aPlace.z * 61.0;
  float z = -24.0 - 230.0 * aPlace.x * aPlace.x;
  float reach = 34.0 - 0.85 * z;
  float way = fract(aPlace.y + t * (2.2 + 2.2 * aPlace.z) / (2.0 * reach));
  float x = (way * 2.0 - 1.0) * reach;
  vOwn = aPlace.z;
  vAt = position.xy;
  float up = 1.2 + (3.0 - 0.075 * z) * fract(own * 0.37) + (0.8 - 0.004 * z) * sin(t * 0.35 + x * 0.06 + own);
  vWorld = vec3(x, gGround(vec2(x, z)) + up, z);
  float far = length(vWorld - cameraPosition);
  float size = max(0.17 + 0.13 * fract(own * 0.71), far * 0.0016);
  size *= smoothstep(0.0, 0.08, way) * smoothstep(1.0, 0.92, way) * step(3.0, gPast(vec2(x, z)));
  float a = own + t * (0.4 + 0.7 * fract(own * 0.53));
  float turned = 0.35 + 0.65 * abs(cos(t * (0.6 + 0.6 * fract(own * 0.19)) + own));
  vec2 q = vec2(position.x * 1.35, position.y * 0.8 * turned) * size;
  q = vec2(q.x * cos(a) - q.y * sin(a), q.x * sin(a) + q.y * cos(a));
  vec3 right = vec3(viewMatrix[0][0], viewMatrix[1][0], viewMatrix[2][0]);
  vec3 above = vec3(viewMatrix[0][1], viewMatrix[1][1], viewMatrix[2][1]);
  vWorld += right * q.x + above * q.y;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        val PETAL_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
${LandAir.AIR_GLSL}
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vAt;
varying float vOwn;
void main() {
  // (pointed at one end)
  float k = vCover(length(vec2(vAt.x, vAt.y * (1.25 + 0.5 * vAt.x))) - 0.92);
  if (k <= 0.0) {
    discard;
  }
  float pick = fract(vOwn * 13.7);
  vec3 c = pick < 0.4 ? vec3(0.95, 0.66, 0.64) : pick < 0.75 ? vec3(0.88, 0.40, 0.46) : vec3(1.0, 0.85, 0.74);
  c *= gCool(uSkyLow * 0.8 + uSkyHigh * 0.5 + uVistaMist * 0.4) + uLandGlow * 0.40;
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
}"""
    }
}
