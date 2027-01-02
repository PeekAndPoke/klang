/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.glsl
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
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import kotlin.math.max

/**
 * The garden (`?vista=garden`, KLANG-00576) in the far scene, a [FarLand]: the [Desert]'s counterpart. The maintainer,
 * 2026-12-30: "In the desert the warrior destroys everything and leaves a desert behind. The opposite is a blossoming
 * garden where the heroine is a kind woman / mother statue". After gfx-playground's `/garden` (GFX-00065).
 *
 * The same picture, answered, so the two are known as a pair: she stands where he stands and is as tall ([statue], [TwinPlace]), his
 * broken temple is whole ([temple]), his half sunk blocks lie level ([carved]), blossoming trees stand where his
 * pyramids are ([TREES]), his dunes are meadow ([meadow]) and his blown sand is petals ([petals]). Life comes from her: a brook
 * from her feet to the stage, the blossom thickest along it.
 *
 * She is a young woman alone, or a mother who helps a child up, by the show's [seed] ("Both at random choice", the maintainer):
 * one of them all through a show, the same in every run of that show.
 *
 * She and the temple are flat, as the warrior is; the land round them has form, as in the [Ruins] (the maintainer, 2026-12-31:
 * "make the garden match the realism levels of the other scenes... now it sticks out as unfinished"): ragged crowns, blades,
 * light from one side. Two tones, a deep blue green and the evening's rose; the blossom is the one accent.
 *
 * What moves: her dress and hair, slowly, as large as they are; the petals, dancing in small whirls ([DANCE_GLSL]); the grass and
 * the crowns.
 *
 * Cost: the meadow a disc of [GROUND_RINGS] x [GROUND_ROUND], three heights a corner (two noises each, four beyond the
 * middle distance), and some ten noises a pixel; a tree's pixel 13 masses, four noises and eleven limbs, and the trees are drawn a
 * second time for the shadow; the grass ten see-through strips over each other, for a pixel four noises, two rows of
 * blades and two of blossoms; every corner of a petal that drifts by works out all of the [WHIRLS]. The light in the air is
 * [LandAir]'s, its cost there.
 */
internal class Garden(uniforms: Uniforms, seed: Int) : FarLand {

    override val look = VistaLook.Garden

    /** The meadow and its hills, from the stage's middle out to [GROUND_R]. */
    val meadow: Mesh = farGround(
        look = farMaterial(uniforms = uniforms, look = look, vertex = GROUND_VERTEX, fragment = GROUND_FRAGMENT, draw = FarDraw.SOLID),
        rings = GROUND_RINGS, round = GROUND_ROUND, reach = GROUND_R,
    )

    /** The statue: a flat cut in two tones, as the warrior is, facing the stage's middle. */
    val statue: Mesh = Three.addon.createMesh(
        woman(mother = isMother(seed)),
        farMaterial(uniforms = uniforms, look = look, vertex = PAPER_VERTEX, fragment = PAPER_FRAGMENT, draw = FarDraw.SOLID),
    ).also {
        it.frustumCulled = false
    }

    /** The blossoming trees, far to near: a card each, facing the stage's middle. */
    val trees: Mesh = cards(
        uniforms = uniforms, places = TREES.map { listOf(it.x, it.z, it.high, if (it.mirrored) -1.0 else 1.0) },
        vertex = TREE_VERTEX, fragment = TREE_FRAGMENT, order = 1,
    )

    /** The temple beside her, as it was before it broke. */
    val temple: Mesh = Three.addon.createMesh(
        farMerged(temple()),
        farMaterial(uniforms = uniforms, look = look, vertex = FAR_VERTEX, fragment = TEMPLE_FRAGMENT, draw = FarDraw.SOLID),
    ).also {
        TwinPlace.stand(it)
    }

    /** The carved blocks right outside the fence, whole and level. */
    val carved: List<Mesh>

    init {
        val carvedLook = farMaterial(
            uniforms = uniforms, look = look, vertex = FAR_OWN_VERTEX, fragment = CARVED_FRAGMENT, draw = FarDraw.SOLID,
        )

        carved = TwinPlace.BLOCKS.map { lies ->
            Lies(x = lies.x, y = CARVED_HIGH * 0.42, z = lies.z, turn = lies.turn)
                .lay(Three.addon.createMesh(farBox(wide = TwinPlace.BLOCK_WIDE, high = CARVED_HIGH, deep = CARVED_HIGH), carvedLook))
        }
    }

    /** The grass near by with its blossoms, in strips round the stage, far to near. */
    val grass: Mesh = Three.addon.createMesh(
        strips(),
        farMaterial(uniforms = uniforms, look = look, vertex = GRASS_VERTEX, fragment = GRASS_FRAGMENT, draw = FarDraw.OVER),
    ).also {
        it.frustumCulled = false
        it.renderOrder = 2
    }

    /** What the wind carries. */
    val petals: Mesh = cards(
        uniforms = uniforms,
        places = List(PETALS + WHIRLS * WHIRL_PETALS) {
            val whirl = if (it < PETALS) -1.0 else (it % WHIRLS).toDouble()

            listOf(hash01(it * 3.1 + 0.7), hash01(it * 5.3 + 1.9), hash01(it * 7.7 + 4.1), whirl)
        },
        vertex = PETAL_VERTEX, fragment = PETAL_FRAGMENT, order = 3,
    )

    override val things = listOf(meadow, statue, temple, trees, grass, petals) + carved

    /** The light in the garden's air, with the shadows the statue, the trees and the temple throw in it. */
    override val air = LandAir(
        uniforms = uniforms,
        look = look,
        place = AIR,
        casts = listOf(statue to PAPER_VERTEX, temple to FAR_VERTEX).map { (mesh, vertex) ->
            mesh to farMaterial(
                uniforms = uniforms, look = look, vertex = vertex, fragment = LandAir.shadeFragment(AIR), draw = FarDraw.SOLID,
            )
        } + (
            trees to farMaterial(uniforms = uniforms, look = look, vertex = TREE_VERTEX, fragment = TREE_FRAGMENT, draw = FarDraw.SOLID)
                .also { it.asDynamic().defines["AIR_SHADE"] = 1 }
            ),
    )

    /** Cards, one at each of [places] (four numbers the shader knows, `aPlace`), `position` which corner (-1 to 1). */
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

    /** A tree and which way its crown leans. */
    class Stands(r: Double, round: Double, high: Double, val mirrored: Boolean = false) : TwinPlace.Spot(r = r, round = round, high = high)

    companion object {
        /** The Garden: a thin morning mist in the hollows of the meadow in place of the Desert's dust ([TwinPlace.air]). */
        val AIR = TwinPlace.air(
            round = LandSheet.garden.sun.round,
            thick = """
  vec2 q = vec2(p.x - 1.4 * uVistaTime + 0.7 * p.y, p.z + 1.3 * p.y);
  float bank = smoothstep(0.40, 0.72, 0.66 * vNoise(q / 170.0) + 0.34 * vNoise(q / 52.0 + 31.0)) * exp(-p.y / 16.0);
  thick = in_ * (0.00012 * exp(-p.y / 80.0) + 0.0008 * bank);""",
            light = """
  light = uLandGlow * vec3(2.9, 2.6, 2.3) + uSunGlow;
  mist = uVistaMist;
  mixed = 0.2;
  shade = mist * 0.28;""",
        )

        /** What the garden's things read the air with ([LandAir.glsl]). */
        private val AIR_GLSL = LandAir.glsl(AIR)

        /** Whether the show of [seed] has the mother (else the young woman). */
        fun isMother(seed: Int): Boolean = hash01(seed * 12.9 + 4.7) < 0.5

        /** Whether a brook runs from her feet. A trial, to be judged in the show (the maintainer, 2026-12-30). */
        private const val BROOK = true

        /** How many of the places in the grass carry a blossom where it blooms the most: to be judged in the show too. */
        private const val FLOWERS = 0.75

        /** How many petals drift by, how many whirls dance at a time, and how many petals each of them has. */
        const val PETALS = 260
        const val WHIRLS = 3
        const val WHIRL_PETALS = 200

        /** The meadow's mesh: how far out, its rings and its steps round. */
        private const val GROUND_R = 14_000.0
        private const val GROUND_RINGS = 220
        private const val GROUND_ROUND = 512

        /**
         * How far the wind swings her dress at its hem, in metres; and the longest edge of her cut's triangles (thousandths of
         * her height): only corners move, so with fewer her cloth is a board. The maintainer, 2026-12-31: "The hair and the
         * dress of the woman is still too static."
         */
        private const val CLOTH_SWING = 12.0
        private const val CLOTH_EDGE = 40.0

        /**
         * A cut that hangs in the wind ([cut], and [lit] its planes that catch the light), drawn as it hangs in still air:
         * held at ([rootX], [rootY]), [long] down from there, in thousandths of her height. What is above its root stands still.
         */
        private class Hangs(val cut: List<String>, val lit: List<String>, val rootX: Double, val rootY: Double, val long: Double)

        private val HAIR = Hangs(
            cut = GardenCut.YOUNG_HAIR, lit = GardenCut.YOUNG_HAIR_LIT, rootX = 85.0, rootY = 925.0, long = 325.0,
        )
        private val SHAWL = Hangs(cut = GardenCut.SHAWL, lit = GardenCut.SHAWL_LIT, rootX = 85.0, rootY = 790.0, long = 250.0)
        private val TAIL = Hangs(cut = GardenCut.TAIL, lit = emptyList(), rootX = 0.0, rootY = 930.0, long = 110.0)

        /**
         * How far the wind lifts the ends of what hangs, as it drops and in the strongest gust, in radians out of the upright; and
         * the bits the way down is added up in.
         */
        private const val LIFT_LULL = 0.06
        private const val LIFT_GUST = 1.11
        private const val BITS = 12

        /**
         * The trees, far to near. The last stands on a knoll of its own ([KNOLL]), the first thing behind the fence. Two at her side; two
         * where the pyramids stand in the desert, as tall as they.
         */
        val TREES = listOf(
            Stands(r = TwinPlace.FARTHER.r, round = TwinPlace.FARTHER.round, high = TwinPlace.FARTHER.high, mirrored = true),
            Stands(r = TwinPlace.NEARER.r, round = TwinPlace.NEARER.round, high = TwinPlace.NEARER.high),
            Stands(r = 1040.0, round = -0.40, high = 46.0, mirrored = true),
            Stands(r = 900.0, round = -0.13, high = 30.0),
            Stands(r = 320.0, round = 0.62, high = 26.0, mirrored = true),
            Stands(r = 210.0, round = -0.78, high = 24.0),
            Stands(r = 135.0, round = 0.30, high = 21.0),
        ).sortedByDescending { it.r }
        private val KNOLL = TREES.last()

        /** A crown's masses of blossom, back to front: middle, half width and half height, in shares of the tree's height. */
        private val CROWN = listOf(
            listOf(-0.30, 0.66, 0.17, 0.09), listOf(0.02, 0.80, 0.22, 0.12), listOf(0.34, 0.68, 0.18, 0.09),
            listOf(-0.15, 0.78, 0.16, 0.10), listOf(0.20, 0.80, 0.17, 0.10), listOf(-0.42, 0.57, 0.11, 0.055),
            listOf(0.50, 0.58, 0.12, 0.055), listOf(-0.22, 0.62, 0.13, 0.065), listOf(0.05, 0.68, 0.14, 0.075),
            listOf(0.27, 0.62, 0.13, 0.065), listOf(-0.05, 0.87, 0.13, 0.07), listOf(0.40, 0.52, 0.09, 0.04),
            listOf(-0.33, 0.50, 0.08, 0.038),
        )
        private val CROWN_GLSL = CROWN.mapIndexed { i, mass ->
            "  crown[$i] = vec4(${mass.joinToString(", ") { it.toFixed(3) }});"
        }.joinToString("\n")

        /**
         * The strips of grass: how far out each stands (far to near), and how far round they reach (radians). All of them stand
         * before the tree on its knoll, since the trees are drawn first; the petals are drawn last, over what stands before
         * them too, and are too small for that to be seen.
         */
        private val GRASS_R = listOf(118.0, 96.0, 78.0, 62.0, 50.0, 40.0, 32.5, 27.0, 23.0, 20.0)
        private const val GRASS_ROUND = 1.35
        private const val GRASS_STEPS = 90

        // The papers' colours, linear, and how much of the horizon's light they take
        private val HER_DARK = listOf(0.10, 0.15, 0.13, 0.0)
        private val HER_LIT = listOf(0.66, 0.52, 0.32, 0.9)

        /** The statue's corners, a [mother] with her child or a young woman alone. */
        private fun woman(mother: Boolean): BufferGeometry {
            val position = ArrayList<Double>()
            val winds = ArrayList<Double>()
            val color = ArrayList<Double>()
            val metres = TwinPlace.STATUE_HIGH / 1000

            // her cloth is in the wind; her arms, her feet and the mother's step (up to 82) are not
            fun wind(x: Double, y: Double): Double = when {
                y < 520.0 -> CLOTH_SWING * smooth((x - 20.0) / 440.0) * smooth((y - 85.0) / 90.0) * smooth((520.0 - y) / 160.0)
                else -> 0.0
            }

            // one paper before the other, toward the stage
            var before = 0.0

            fun lay(outlines: List<String>, tone: List<Double>, hangs: Hangs?) {
                for (outline in outlines) {
                    for ((x, y) in finer(cutTriangles(StatueCut.corners(outline)), longest = CLOTH_EDGE)) {
                        position.addAll(listOf(x * metres, y * metres, before))
                        winds.addAll(
                            if (hangs == null) {
                                listOf(wind(x = x, y = y), 0.0, 0.0, 0.0)
                            } else {
                                listOf(0.0, max(0.0, hangs.rootY - y) * metres, hangs.rootX * metres, 1 / (hangs.long * metres))
                            }
                        )
                        color.addAll(tone)
                    }
                }

                before += 1.5
            }

            lay(outlines = if (mother) GardenCut.MOTHER else GardenCut.YOUNG, tone = HER_DARK, hangs = null)
            lay(outlines = if (mother) GardenCut.MOTHER_LIT else GardenCut.YOUNG_LIT, tone = HER_LIT, hangs = null)

            for (hangs in if (mother) listOf(SHAWL, TAIL) else listOf(HAIR)) {
                lay(outlines = hangs.cut, tone = HER_DARK, hangs = hangs)
                lay(outlines = hangs.lit, tone = HER_LIT, hangs = hangs)
            }

            return Three.addon.createBufferGeometry().also {
                it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
                it.setAttribute("aWind", Three.addon.createFloat32Attribute(winds.toTypedArray(), 4))
                it.setAttribute("aTone", Three.addon.createFloat32Attribute(color.toTypedArray(), 4))
            }
        }

        /** The strips' corners: how far round (radians), up (0 the foot, 1 the top), how far out. */
        private fun strips(): BufferGeometry {
            val position = ArrayList<Double>()

            for (r in GRASS_R) {
                for (k in 0 until GRASS_STEPS) {
                    val a = GRASS_ROUND * (2.0 * k / GRASS_STEPS - 1.0)
                    val b = GRASS_ROUND * (2.0 * (k + 1) / GRASS_STEPS - 1.0)

                    position.addAll(listOf(a, 0.0, r, b, 0.0, r, b, 1.0, r, a, 0.0, r, b, 1.0, r, a, 1.0, r))
                }
            }

            return Three.addon.createBufferGeometry().also {
                it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
            }
        }

        /** The temple as the desert's was before it broke, each column whole, its beams and a flat roof on them. */
        private fun temple(): List<BufferGeometry> {
            val parts = mutableListOf(TwinPlace.templeFloor())

            for (z in TwinPlace.ROWS) {
                for (i in 0 until TwinPlace.COLUMNS) {
                    parts.add(TwinPlace.templeColumn(i = i, z = z, high = TwinPlace.COLUMN_HIGH))
                }

                parts.add(
                    farBox(wide = TwinPlace.COLUMN_STEP * 6 + 7.0, high = 4.0, deep = 5.0).also {
                        it.translate(x = TwinPlace.TEMPLE_X, y = TwinPlace.TEMPLE_TOP - 2.0, z = z)
                    },
                )
            }

            parts.add(
                farBox(wide = TwinPlace.TEMPLE_WIDE, high = 2.5, deep = TwinPlace.TEMPLE_DEEP - 6.0).also {
                    it.translate(x = TwinPlace.TEMPLE_X, y = TwinPlace.TEMPLE_TOP + 1.25, z = TwinPlace.TEMPLE_Z)
                },
            )

            return parts
        }

        /** A carved block's height, in metres. */
        private const val CARVED_HIGH = 2.1

        /** The ground's height (`gGround`), where the brook runs (`gBrook`) and where it blooms (`gBloom`), at [xz]. */
        private val LAND_GLSL = """
const vec2 HER = vec2(${TwinPlace.STATUE_X.toFixed(1)}, ${TwinPlace.STATUE_Z.toFixed(1)});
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

        /** The garden's light on something of colour [albedo] facing [n]: from the right,
         * where its sun stands outside the picture ([LandSheet.sun]). */
        private val LIT_GLSL = """
// (the sky's light with half its colour: all of its blue green on them, the pinks were grey)
vec3 gCool(vec3 c) { return mix(vec3(dot(c, vec3(0.3, 0.55, 0.15))), c, 0.45); }
vec3 gLit(vec3 albedo, vec3 n, float t) {
  float direct = smoothstep(0.05, 0.60, dot(n, normalize(vec3(0.8, 0.45, -0.35))));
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
         * The meadow: a dark grey green in the evening's shade, its slopes toward the sun in the light; tufts, and blossom in loose
         * flecks. Both are laid out by the angle round the stage and the logarithm of the distance, so seen from the audience they
         * stand up as grass does and do not lie in stripes. The brook mirrors the sky between broken banks.
         */
        val GROUND_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LAND_GLSL
$LIT_GLSL
$AIR_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vUp;
void main() {
  vec2 xz = vWorld.xz;
  vec3 way = vWorld - cameraPosition;
  float t = length(way);
  float r = max(length(xz), 12.0);
  // (round the stage, the seam behind the audience, and outward)
  vec2 p = vec2(atan(xz.x, -xz.y), log(r));
  float pixel = max(fwidth(p.x), 1e-5);
  float fine = clamp(1.5 - pixel * 330.0, 0.0, 1.0);
  float blades = vNoise(vec2(p.x * 330.0, p.y * 9.0));
  float tufts = 0.6 * vNoise(vec2(p.x * 46.0, p.y * 13.0)) + 0.4 * vNoise(vec2(p.x * 120.0, p.y * 24.0) + 7.0);
  vec3 n = normalize(vUp);
  // (tufts catch the light on the side toward the sun)
  n = normalize(n + vec3(0.8, 0.0, -0.35) * 0.55 * (tufts - 0.5 + 0.5 * fine * (blades - 0.5)));
  vec3 green = mix(vec3(0.095, 0.160, 0.070), vec3(0.155, 0.220, 0.095), smoothstep(80.0, 700.0, r));
  green *= 0.55 + 0.75 * tufts + 0.35 * fine * (blades - 0.5);
  float bloom = gBloom(xz);
  float brook = gBrook(xz) + 0.35 * (vNoise(xz * 0.45) - 0.5) + 0.2 * fine * (blades - 0.5);
  // the blossom: loose fields, broken into flecks
  float field = smoothstep(0.62 - 0.34 * bloom, 0.86 - 0.24 * bloom, vNoise(vec2(p.x * 13.0, p.y * 5.0) + 3.0));
  float flecks = 0.55 * vNoise(vec2(p.x * 210.0, p.y * 44.0) + 11.0) + 0.45 * vNoise(vec2(p.x * 95.0, p.y * 26.0) + 5.0);
  float drift = field * smoothstep(0.50, 0.66, flecks) * smoothstep(0.02, 0.2, bloom) * smoothstep(1.1, 1.9, brook);
  vec3 albedo = mix(green, vec3(0.60, 0.300, 0.390) * (0.7 + 0.6 * tufts), 0.80 * drift);
  vec3 c = gLit(albedo, n, t);
  if (brook < 1.5) {
    // the sky in it, brighter and warmer the flatter it is seen; a dark bank
    float flat_ = 1.0 - clamp(abs(way.y) / t * 5.0, 0.0, 1.0);
    float run = vNoise(vec2(xz.x * 0.5 + 0.3 * sin(xz.y * 0.4), xz.y * 0.16 + uVistaTime * 0.55));
    vec3 water = mix(uSkyHigh * 0.9 + uSkyLow * 0.18, uSkyLow * 0.62 + uLandGlow * 0.16, flat_) * (0.72 + 0.5 * run);
    float edge = smoothstep(1.02, 0.86, brook);
    c = mix(c * mix(0.45, 1.0, smoothstep(1.0, 1.5, brook)), water, edge);
  }
  c = gHazed(c, way, t, 2600.0);
  c = vFloorBeyond(t, xz, c * airGround(vWorld), 10.0, 2.0);
  gl_FragColor = airOver(vec4(c, 1.0), vClipAt, vWorld);
}"""

        /**
         * The cut's corners, turned to the stage's middle, what is loose in the wind. Her hair, the shawl and the tail of the mother's
         * hair hang straight down from where they are held, and the wind takes their ends first and lifts them (the maintainer,
         * 2027-01-01: "The hair should hang on top first and be waved at the ends first"). The wind comes and goes: as it drops
         * they fall, and the dress slackens.
         *
         * `aWind`: how far the waves swing the dress (metres); for what hangs how far below its root it is, where the root is from side to
         * side, and 1 over its length (metres).
         */
        private val PAPER_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
uniform float uVistaTime;
attribute vec4 aWind;
attribute vec4 aTone;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec4 vTone;
varying float vHigh;
void main() {
  vec3 p = position;
  float t = uVistaTime;
  // waves that run outward along the cloth, a long one and shorter ones on it, faster than the warrior's heavy cape
  float wave = 0.60 * sin(t * 1.15 - p.x * 0.085 + p.y * 0.030) + 0.28 * sin(t * 2.05 - p.x * 0.17 + p.y * 0.075)
    + 0.12 * sin(t * 3.1 - p.x * 0.27 - p.y * 0.11);
  // the wind's strength, 0 to 1: some 13 seconds from gust to gust, no two alike
  float gust = 0.5 + 0.5 * sin(t * 0.48 + 1.3 * sin(t * 0.19));
  float swing = aWind.x * (0.45 + 0.55 * gust);
  if (aWind.y > 0.0) {
    // the lower, the more the wind turns it out of the upright, and the later; the outer locks more than the inner. The way
    // down is added up bit by bit, so it keeps its length
    float down = aWind.y * aWind.w;
    float off = p.x - aWind.z;
    float late = 0.5 + 0.5 * sin(t * 0.48 - 0.9 * down + 1.3 * sin(t * 0.19));
    float lift = mix(${LIFT_LULL.toFixed(2)}, ${LIFT_GUST.toFixed(2)}, late) + 1.6 * late * off * aWind.w;
    vec2 at = vec2(aWind.z, p.y + aWind.y);
    float a = 0.0;
    for (int i = 0; i < $BITS; i++) {
      float v = (float(i) + 0.5) / ${glsl(BITS.toDouble())} * down;
      a = lift * smoothstep(0.18, 1.0, v) + 0.2 * smoothstep(0.25, 1.0, v) * sin(t * 1.5 - v * 4.0) * (0.4 + 0.6 * late);
      at += aWind.y / ${glsl(BITS.toDouble())} * vec2(sin(a), -cos(a));
    }
    p.xy = at + off * vec2(cos(a), sin(a));
  } else {
    p.x += 0.35 * swing * sin(t * 0.83 + p.y * 0.05) - 0.55 * aWind.x * (1.0 - gust);
    p.y += swing * wave - 0.25 * aWind.x * (1.0 - gust);
  }
  vec2 stands = vec2(${TwinPlace.STATUE_X.toFixed(2)}, ${TwinPlace.STATUE_Z.toFixed(2)});
  vec2 back = normalize(stands);
  vHigh = p.y;
  vTone = aTone;
  vWorld = vec3(stands.x, gGround(stands) + p.y, stands.y);
  vWorld.xz += vec2(-back.y, back.x) * p.x - back * p.z;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        /** Flat tones: each paper's colour in the sky's light, the lit ones in the horizon's too; the feet in the haze. */
        val PAPER_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
$AIR_GLSL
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

        /** The temple: pale stone, one light side toward the sun and one in shade. */
        val TEMPLE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
$AIR_GLSL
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
  float frame = abs(max(abs(p.x) - ${(TwinPlace.BLOCK_WIDE / 2).toFixed(2)}, abs(p.y) - ${(CARVED_HIGH / 2).toFixed(2)}) + 0.24);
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

        /** A tree's card: its foot on the ground, facing the stage's middle; `vOwn` in shares of its height, y from the foot. */
        private val TREE_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
attribute vec4 aPlace;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vOwn;
// the tree's number, and which way it is turned: flat, since a hash of a number that differs by its last bit is another
flat varying vec2 vTree;
void main() {
  vec2 at = vec2(position.x * 0.74, position.y * 0.54 + 0.48);
  vOwn = vec2(at.x * aPlace.w, at.y);
  vTree = vec2(aPlace.x * 0.37, aPlace.w);
  vec2 back = normalize(aPlace.xy);
  vWorld = vec3(aPlace.x, gGround(aPlace.xy) + at.y * aPlace.z, aPlace.y);
  vWorld.xz += vec2(-back.y, back.x) * at.x * aPlace.z;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        /**
         * A tree in blossom, drawn as the Ruins' great tree: a leaning trunk, boughs seen between many small ragged masses with sky
         * in their gaps, the light from one side broken by the same noise. Each its own by its place.
         */
        val TREE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LIT_GLSL
$AIR_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vOwn;
flat varying vec2 vTree;
// how far [p] lies from a limb from [a] to [b], [ra] thick at its foot and [rb] at its end
float tLimb(vec2 p, vec2 a, vec2 b, float ra, float rb) {
  vec2 ab = b - a;
  float h = clamp(dot(p - a, ab) / dot(ab, ab), 0.0, 1.0);
  return length(p - a - ab * h) - mix(ra, rb, h);
}
void main() {
  vec2 p = vOwn;
  float own = vTree.x;
  // (a turned tree has its wind and its light from the same side as the others)
  float side = vTree.y;
  // (the wind comes in gusts, as on the statue's dress: it bends the whole tree, the more the higher, which swings back; the
  // boughs rock in it, the outer ones more, each part of the crown in its own time. The maintainer, 2027-01-02: "the trees need to
  // swing in the wind for sure")
  float t_ = uVistaTime;
  float gust = 0.5 + 0.5 * sin(t_ * 0.48 + 1.3 * sin(t_ * 0.19) - own);
  float lean = 0.015 + 0.095 * gust + (0.020 + 0.040 * gust) * sin(t_ * 1.05 + own) + 0.012 * sin(t_ * 2.1 + own * 2.0);
  p.x -= side * lean * p.y * p.y;
  float loose = smoothstep(0.25, 0.60, p.y) * (0.5 + 1.6 * abs(p.x)) * (0.35 + 0.65 * gust);
  p += loose * vec2(0.016, 0.026) * sin(t_ * vec2(1.6, 1.35) + p.x * vec2(4.0, 6.0) + p.y * 3.0 + own * vec2(1.0, 1.7));
  float fine = clamp(1.4 - max(fwidth(p.x), fwidth(p.y)) * 70.0, 0.0, 1.0);
  vec2 q = p + vec2(0.05 * (vNoise(vec2(p.y * 7.0, own)) - 0.5), 0.0);
  float limb = tLimb(q, vec2(0.02, -0.04), vec2(-0.03, 0.20), 0.046, 0.030);
  limb = min(limb, tLimb(q, vec2(-0.03, 0.20), vec2(0.02, 0.38), 0.030, 0.022));
  limb = min(limb, tLimb(q, vec2(-0.02, 0.26), vec2(-0.18, 0.46), 0.021, 0.013));
  limb = min(limb, tLimb(q, vec2(-0.18, 0.46), vec2(-0.40, 0.56), 0.013, 0.005));
  limb = min(limb, tLimb(q, vec2(-0.17, 0.45), vec2(-0.16, 0.74), 0.011, 0.004));
  limb = min(limb, tLimb(q, vec2(0.02, 0.37), vec2(-0.02, 0.82), 0.018, 0.005));
  limb = min(limb, tLimb(q, vec2(0.01, 0.34), vec2(0.22, 0.52), 0.020, 0.012));
  limb = min(limb, tLimb(q, vec2(0.22, 0.52), vec2(0.48, 0.58), 0.012, 0.004));
  limb = min(limb, tLimb(q, vec2(0.20, 0.50), vec2(0.22, 0.78), 0.011, 0.004));
  limb = min(limb, tLimb(q, vec2(0.02, 0.03), vec2(0.13, -0.03), 0.024, 0.006));
  limb = min(limb, tLimb(q, vec2(0.01, 0.03), vec2(-0.10, -0.03), 0.024, 0.006));
  vec3 cool = gCool(uSkyLow * 0.70 + uSkyHigh * 0.55 + uVistaMist * 0.30);
  float k = vCover(limb);
  float bark = smoothstep(0.35, 0.75, vNoise(q * vec2(60.0, 9.0)) + 5.0 * side * q.x * step(q.y, 0.36));
  vec3 c = mix(vec3(0.13, 0.11, 0.11) * cool, vec3(0.30, 0.19, 0.13) * uLandGlow, 0.8 * bark);
  // (the blossom's ragged edge, the same for all masses; far off only its coarse half, or it would shimmer)
  float leaf = 1.1 * vNoise(p * 26.0 + own) + 0.55 - 0.85 + fine * 0.95 * (vNoise(p * 70.0 + 3.0) - 0.5);
  vec4 crown[${CROWN.size}];
$CROWN_GLSL
  for (int i = 0; i < ${CROWN.size}; i++) {
    float id = float(i);
    vec2 stir = (0.005 + 0.007 * gust) * sin(t_ * vec2(1.31, 1.73) + id * vec2(1.9, 2.7) + own);
    vec2 moved = 0.07 * (vec2(vHash(vec2(id, own)), vHash(vec2(own, id + 3.0))) - 0.5);
    vec2 o = (p - crown[i].xy - moved + stir) / crown[i].zw;
    float cover = vCover((length(o) - 1.12) + leaf * 0.85);
    float lit = dot(o, vec2(0.62 * side, 0.70)) + 0.75 * leaf;
    vec3 petals = vec3(0.86, 0.330, 0.400) * cool * (0.62 + 0.45 * step(-0.35, lit) + 0.35 * step(0.05, lit));
    petals = mix(petals, vec3(0.46, 0.420, 0.560) * uLandGlow, 0.85 * smoothstep(0.38, 0.58, lit));
    c = mix(c, petals, cover);
    k = max(k, cover);
  }
#ifdef AIR_SHADE
  if (k < 0.5) {
    discard;
  }
  gl_FragColor = vec4(dot(vWorld, AIR_TO), 0.0, 0.0, 1.0);
#else
  if (k <= 0.0) {
    discard;
  }
  vec3 way = vWorld - cameraPosition;
  float t = length(way);
  c = gHazed(c, way, t, 5200.0);
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
#endif
}"""

        /** How far out the strip of [far] m runs at [round_] (radians): it wanders in and out, or its foot is a line round the stage. */
        private const val STRIP_GLSL = """
float gStrip(float round_, float far) { return far * (0.90 + 0.22 * vNoise(vec2(round_ * 14.0, far))); }"""

        /** The strips' corners, their feet on the ground; a strip is higher the farther out, so its blades stay blades. */
        private val GRASS_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
$STRIP_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vStrip;
flat varying float vFar;
void main() {
  float r = gStrip(position.x, position.z);
  float high = 1.45 + 0.013 * position.z;
  vec2 xz = r * vec2(sin(position.x), -cos(position.x));
  vStrip = vec2(position.x * position.z, position.y * high);
  vFar = position.z;
  vWorld = vec3(xz.x, gGround(xz) - 0.05 + position.y * high, xz.y);
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        /**
         * A strip of grass: blades with the light in their tips, in tufts, reeds along the brook; between them small blossoms seen from
         * the side, in loose groups, each on its stem and of its own height, most in the shade and few in the light.
         */
        val GRASS_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LAND_GLSL
$STRIP_GLSL
$LIT_GLSL
$AIR_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vStrip;
// how far out the strip stands, its dice too: flat, since a hash of a number that differs by its last bit is another
flat varying float vFar;
float sWind(float x, float seed) {
  return sin(uVistaTime * 1.1 - x * 0.16 + seed) * (0.6 + 0.4 * sin(uVistaTime * 0.23 - x * 0.03));
}
// how much of a pixel [pixel] m wide a shape covers whose edge is [d] m off. Not `vCover`: it asks the pixel beside, and at the
// border of two blades' places that is another blade's distance, seen as hairs in the air above the grass
float sCover(float d, float pixel) { return clamp(0.5 - d / pixel, 0.0, 1.0); }
// blades standing [wide] m apart at [x], [y] m up: how much of the pixel they cover (a tip within its own place)
float sBlades(float x, float y, float wide, float seed, float tall, float pixel) {
  float cell = floor(x / wide);
  float high = tall * (0.40 + 0.60 * vHash(vec2(cell, seed)));
  float lean = (vHash(vec2(cell, seed + 4.0)) - 0.5) * 0.3 + 0.08 + 0.18 * sWind(x, seed);
  float mid = (cell + 0.5) * wide + lean * wide * 1.2 * (y / high) * (y / high);
  return sCover(max(abs(x - mid) - 0.40 * wide * (1.0 - y / high), y - high), pixel);
}
void main() {
  float x = vStrip.x;
  float y = vStrip.y;
  float r = vFar;
  float pixel = fwidth(vStrip.x) + 1e-5;
  vec2 xz = vWorld.xz;
  float brook = gBrook(xz);
  float clump = smoothstep(0.30, 0.75, vNoise(vec2(x * 0.22, r)));
  float reeds = smoothstep(2.3, 1.35, brook);
  float tall = (0.10 + 0.85 * clump * (0.6 + 0.4 * vNoise(vec2(x * 1.1, r + 2.0))) + 0.5 * reeds) * (1.0 + 0.009 * r);
  // (the blossoms stand in the grass, not in the reeds)
  float grown = tall - 0.5 * reeds * (1.0 + 0.009 * r);
  tall *= smoothstep(1.02, 1.30, brook) * smoothstep(2.0, 6.0, gPast(xz));
  float wide = 0.12 + 0.0022 * r;
  float k = 0.0;
  // (no blades on the water, but a blossom of the bank may lean out over it: left out here, its head was cut at the edge)
  if (tall >= 0.05) {
    k = max(sBlades(x, y, wide * 1.5, r, tall, pixel), sBlades(x + 0.07, y, wide, r + 1.0, tall * 0.78, pixel));
  }
  float up = clamp(y / max(tall, 0.05), 0.0, 1.0);
  vec3 cool = gCool(uSkyLow * 0.70 + uSkyHigh * 0.50 + uVistaMist * 0.20);
  vec3 c = vec3(0.110, 0.185, 0.080) * cool * (0.55 + 0.8 * up);
  c += vec3(0.22, 0.25, 0.085) * uLandGlow * 0.60 * up * up * (0.35 + 0.65 * clump);
  // the blossoms: two rows of places, one head at most in each
  for (int i = 0; i < 2; i++) {
    float seed = r + 11.0 + 5.0 * float(i);
    float place = 0.34 + 0.0055 * r;
    float cell = floor(x / place + 0.5 * float(i));
    float own = vHash(vec2(cell, seed));
    // (whether it blooms there, and how the bank keeps it low, is asked at the place's middle, the same for all of the
    // blossom: asked at each pixel, the bank smeared a head into a slanted streak over the water)
    float at = (cell + 0.5 - 0.5 * float(i)) * place;
    vec2 stand = gStrip(at / r, r) * vec2(sin(at / r), -cos(at / r));
    float bloom = gBloom(stand) * smoothstep(0.30, 0.60, vNoise(vec2(at * 0.13, r * 0.7) + 9.0));
    float stands = grown * smoothstep(1.02, 1.30, gBrook(stand)) * smoothstep(2.0, 6.0, gPast(stand));
    float there = step(own, ${FLOWERS.toFixed(2)} * bloom) * step(0.10, stands);
    float pick = vHash(vec2(cell, seed + 1.0));
    float size = (0.055 + 0.030 * pick) * (1.0 + 0.016 * r);
    float high = stands * (0.55 + 0.75 * vHash(vec2(cell, seed + 2.0))) + size;
    float mid = at + 0.4 * (vHash(vec2(cell, seed + 3.0)) - 0.5) * place;
    mid += 0.10 * place * sWind(x, seed) * (y / high);
    float stem = there * sCover(max(abs(x - mid) - 0.010 - 0.0004 * r, y - high), pixel);
    c = mix(c, vec3(0.09, 0.11, 0.06) * cool, stem * (1.0 - k));
    // (a cup, open at the top, its rim uneven)
    vec2 q = vec2(x - mid, y - high) / size;
    float rim = 0.55 + 0.20 * abs(sin(q.x * 4.0 + pick * 9.0));
    float head = there * sCover(size * max(length(q * vec2(0.85, 1.0)) - 1.0, q.y - rim), pixel);
    float light = step(0.62, vHash(vec2(cell, seed + 6.0)));
    vec3 petal = mix(vec3(0.88, 0.270, 0.350), vec3(1.00, 0.60, 0.62), step(0.60, pick));
    vec3 lit = petal * (cool * (0.55 + 0.35 * clamp(q.y + 0.5, 0.0, 1.0)) + uLandGlow * 0.62 * light * smoothstep(-0.3, 0.5, q.x));
    c = mix(c, lit, head);
    k = max(k, max(stem, head));
  }
  if (k <= 0.0) {
    discard;
  }
  vec3 way = vWorld - cameraPosition;
  float t = length(way);
  c *= airGround(vWorld);
  c = gHazed(c, way, t, 2600.0);
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
}"""

        /**
         * The dance (the maintainer, 2026-12-31: the petals "should 'dance' in the wind in turbolences and little 'tornados'"; after
         * gfx-playground, GFX-00065), worked out from the time alone. `dWhirl`: a whirl that rises, wanders with the wind, dies
         * down and comes again elsewhere; `dWhirled`: a petal in one of the two ribbons round its slim funnel; `dSwept`: the
         * way of a petal flying past bent round the whirls; `dTumble`: loops, wide in a gust.
         */
        private val DANCE_GLSL = """
struct Whirl { vec2 at; float power; float high; float spin; float seed; };
Whirl dWhirl(float slot) {
  float lives = 13.0 + 6.0 * vHash(vec2(slot, 5.0));
  float t = uVistaTime / lives + vHash(vec2(slot, 6.0)) + slot / $WHIRLS.0;
  float age = fract(t);
  vec2 n = vec2(slot * 7.0 + 1.0, mod(floor(t), 997.0));
  float far = mix(48.0, 150.0, vHash(n));
  float round_ = mix(-0.55, 0.62, vHash(n + vec2(0.0, 0.31)));
  Whirl w;
  w.at = far * vec2(sin(round_), -cos(round_));
  w.at += vec2(1.6 * age * lives + 2.0 * sin(uVistaTime * 0.45 + far), 2.5 * sin(uVistaTime * 0.31 + far * 2.0));
  w.power = smoothstep(0.0, 0.22, age) * (1.0 - smoothstep(0.76, 1.0, age));
  w.high = (0.12 + 0.06 * vHash(n + vec2(0.0, 0.57))) * (far + 45.0);
  w.spin = vHash(n + vec2(0.0, 0.73)) < 0.5 ? -1.0 : 1.0;
  w.seed = vHash(n + vec2(0.0, 0.89)) * 6.28;
  return w;
}
// where it is, and how much of it is there
vec4 dWhirled(vec3 own, float slot) {
  Whirl w = dWhirl(slot);
  float up = fract(own.x + uVistaTime * (0.07 + 0.05 * own.y));
  float loose = 1.0 - w.power;
  float r = w.high * (0.035 + 0.21 * pow(up, 1.3)) * (0.88 + 0.24 * own.z) * (1.0 + 2.2 * loose);
  float a = 3.14 * step(0.5, fract(own.y * 37.0)) + (fract(own.z * 53.0) - 0.5) * (0.75 + 5.0 * loose);
  a += w.seed + w.spin * (uVistaTime * 1.5 + 11.0 * sqrt(up));
  vec2 sway = w.high * 0.10 * up * vec2(sin(uVistaTime * 0.8 + up * 2.6 + w.seed), cos(uVistaTime * 0.6 + up * 2.1 + w.seed));
  vec2 p = w.at + sway + r * vec2(cos(a), sin(a));
  float y = max(0.5 + w.high * up * w.power + 0.4 * sin(uVistaTime * 2.1 + 6.28 * own.z), 0.3);
  float there = smoothstep(0.0, 0.05, up) * (1.0 - smoothstep(0.8, 1.0, up)) * smoothstep(0.0, 0.35, w.power);
  return vec4(p.x, gGround(p) + y, p.y, there);
}
// (each whirl is asked where the petal would be without any: one after the other they multiplied its speed where two met,
// and it shot across the picture)
vec2 dSwept(vec2 p) {
  vec2 swept = p;
  for (int i = 0; i < $WHIRLS; i++) {
    Whirl w = dWhirl(float(i));
    vec2 d = p - w.at;
    float a = w.spin * 5.0 * w.power * exp(-dot(d, d) / (w.high * w.high * 0.8));
    swept += vec2(d.x * cos(a) - d.y * sin(a), d.x * sin(a) + d.y * cos(a)) - d;
  }
  return swept;
}
vec3 dTumble(vec3 p, vec3 own) {
  float gust = smoothstep(-0.2, 0.9, sin(p.x * 0.045 - uVistaTime * 0.55 + 2.0 * sin(p.z * 0.025)));
  float a = uVistaTime * (1.3 + 0.8 * own.z) + 6.28 * fract(own.x * 41.0);
  float r = (0.7 - 0.014 * p.z) * (0.25 + 1.2 * gust) * (0.5 + fract(own.y * 29.0));
  return p + r * vec3(1.3 * cos(a) + 0.5 * sin(a * 2.3 + p.z), sin(a) + 0.4 * sin(a * 1.7 + p.x * 0.1), 0.8 * sin(a * 0.7));
}"""

        /**
         * A petal: drifting by from the left to the right, looping in the gusts and swept round the whirls, or one of a whirl's own
         * ([DANCE_GLSL]); it turns over as it flies. Larger than life, so it is seen; never before the fence.
         */
        private val PETAL_VERTEX = """
$NOISE_GLSL
$LAND_GLSL
uniform float uVistaTime;
$DANCE_GLSL
attribute vec4 aPlace;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vAt;
varying float vOwn;
void main() {
  float t = uVistaTime;
  float own = aPlace.z * 61.0;
  float there = 1.0;
  vOwn = aPlace.z;
  vAt = position.xy;
  if (aPlace.w >= 0.0) {
    vec4 p = dWhirled(aPlace.xyz, aPlace.w);
    vWorld = p.xyz;
    there = 0.8 * p.w;
  } else {
    float z = -24.0 - 230.0 * aPlace.x * aPlace.x;
    float reach = 34.0 - 0.85 * z;
    float way = fract(aPlace.y + t * (2.2 + 2.2 * aPlace.z) / (2.0 * reach));
    float x = (way * 2.0 - 1.0) * reach;
    float up = 1.6 + (3.0 - 0.075 * z) * fract(own * 0.37);
    vec3 p = dTumble(vec3(x, up, z), aPlace.xyz);
    p.xz = dSwept(p.xz);
    vWorld = vec3(p.x, gGround(p.xz) + max(p.y, 0.3), p.z);
    there = smoothstep(0.0, 0.08, way) * smoothstep(1.0, 0.92, way);
  }
  float far = length(vWorld - cameraPosition);
  float size = max(0.12 + 0.10 * fract(own * 0.71), far * 0.0013);
  size *= there * smoothstep(5.0, 11.0, gPast(vWorld.xz));
  float a = own + t * (0.6 + 1.2 * fract(own * 0.53));
  float turned = 0.35 + 0.65 * abs(cos(t * (0.8 + fract(own * 0.19)) + own));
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
$AIR_GLSL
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
  vec3 c = pick < 0.4 ? vec3(0.70, 0.46, 0.46) : pick < 0.75 ? vec3(0.62, 0.30, 0.35) : vec3(0.80, 0.64, 0.58);
  c *= gCool(uSkyLow * 0.8 + uSkyHigh * 0.5 + uVistaMist * 0.4) + uLandGlow * 0.40;
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
}"""
    }
}
