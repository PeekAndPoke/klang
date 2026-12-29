/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createConeGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The desert (`?vista=desert`, KLANG-00519) in the far scene, a [FarLand] (KLANG-00516, step 4): the sand is a mesh
 * shaped into dunes on the card ([sand], `vDune`): crests across the wind, which blows from behind toward the
 * stage, in three sizes on each other, each a long windward slope up to a sharp crest and a steep slip face in shade,
 * the crests running in arcs; low before the statue and the pyramids, level near the fence and round the ruins.
 * A kilometre away behind the stage, a little to the left, a giant statue, a heavy figure of its own with a staff,
 * 135 m high with its plinth, the tallest thing there ([figure], its shape a file the live act fetches and hands
 * to [stand]); an avenue of obelisks leading to it and a broken temple colonnade at its side; two pyramids farther
 * off ([stone]: two meshes, the plinth with the ruins and the pyramids; no part higher than half the statue, the
 * maintainer, 2026-12-15); a
 * cape from its shoulders blows in the wind ([cloth]), slowly, the one thing that moves at that distance (the
 * maintainer, 2026-12-13). Lit live by the land's light, the sun behind it as it is behind the drummer, so it stands
 * mostly as a dark shape in the haze. Near by, one great dune comes in from the side with a long curved crest
 * (`vNearDune`), and right outside the fence lie carved blocks and pieces of a column, half sunk ([carved]; 2026-12-29).
 *
 * **Cost** (the ways are numbered in KLANG-00551; this land's ticket is KLANG-00552):
 * - 2026-12-17, in: the sand's slope for every pixel in closed form, worked out with the height in one go (way 3,
 *   `vDuneSlope`): about 15 noise lookups a pixel. Before, the same day, three heights a pixel (about 55): the
 *   costliest land of all on the first table of the measuring run.
 * - Tried and dropped, 2026-12-17: one height a pixel and the card's own differences to the pixels beside it (the
 *   other form of way 3, as cheap): teeth along every crest, where the difference is taken across its edge, and the
 *   edge of light and shade in steps (the maintainer: "pretty pixelated at the edges of the dunes").
 * - 2026-12-17, in: each size of dune only where it has any height (way 5, `vDune`'s branches).
 * - 2026-12-17, in: in the mirror the slope by the mesh's corners and no height a pixel (way 10; the mirror's eye
 *   lies below the floor, which is how the program knows).
 * - Tried and dropped, 2026-12-17: the slope by the mesh's corners alone (way 11), even with 380 rings of 768
 *   steps: a crest that runs askew to the mesh is lit in steps.
 * - 2026-12-29: the great dune and the carved blocks: up to 0.8 ms a frame more than without them (the development
 *   machine, 1600 by 900, from the front by day).
 * - Not tried: the dunes baked into nested textures (way 1), the next step if the sand is still too dear.
 */
internal class Desert(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Desert

    /** The sand, from the stage's middle out to [SAND_R], lifted into dunes. */
    val sand: Mesh

    /** The stone: the statue's plinth, the avenue, the temple; and the pyramids. */
    val stone: List<Mesh>

    /** The figure on the plinth: empty until its shape arrives ([stand]). */
    val figure: Mesh

    /** The cape (der Umhang) from its shoulders, blown out to the side by the wind. */
    val cloth: Mesh

    init {
        val sandLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = SAND_VERTEX,
            fragment = SAND_FRAGMENT,
            draw = FarDraw.SOLID,
        )

        sand = farGround(look = sandLook, rings = SAND_RINGS, round = SAND_ROUND, reach = SAND_R)

        val stoneLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = FAR_VERTEX,
            fragment = STONE_FRAGMENT,
            draw = FarDraw.SOLID,
        )
        val ruins = Three.addon.createMesh(farMerged(listOf(plinth()) + avenue() + temple()), stoneLook).also { place(it) }
        val pyramids = Three.addon.createMesh(farMerged(pyramids()), stoneLook).also { it.frustumCulled = false }

        stone = listOf(ruins, pyramids)

        val figureLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = FIGURE_VERTEX,
            fragment = FIGURE_FRAGMENT,
            draw = FarDraw.SOLID,
        )

        figure = Three.addon.createMesh(Three.addon.createBufferGeometry(), figureLook)
        place(figure)
        figure.position.y = PLINTH_HIGH
        (FIGURE_HIGH / FIGURE_FILE_HIGH).let { figure.scale.set(it, it, it) }

        val clothLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = CLOTH_VERTEX,
            fragment = CLOTH_FRAGMENT,
            draw = FarDraw.SOLID,
        )

        cloth = Three.addon.createMesh(clothGeometry(), clothLook)
        place(cloth)
    }

    /** Half sunk in the sand right outside the fence: carved blocks and a piece of a column, older than the ruins. */
    val carved: List<Mesh>

    init {
        val carvedLook = farMaterial(
            uniforms = uniforms,
            look = look,
            vertex = FAR_OWN_VERTEX,
            fragment = CARVED_FRAGMENT,
            draw = FarDraw.SOLID,
        )

        carved = CARVED.map {
            it.lay(Three.addon.createMesh(farBox(wide = BLOCK_WIDE, high = BLOCK_HIGH, deep = BLOCK_HIGH), carvedLook))
        } +
            FALLEN.map { it.lay(Three.addon.createMesh(farCylinder(top = 0.85, bottom = 0.95, high = 6.0, sides = 14), carvedLook)) }
    }

    override val things = listOf(sand) + stone + listOf(figure, cloth) + carved

    /** Whether the figure's shape has arrived ([stand]) and whether the desert is the land drawn ([show]). */
    private var standing = false
    private var shown = false

    /** The figure and its cape are seen once the figure's shape has arrived: till then the plinth stands empty. */
    override fun show(shown: Boolean) {
        this.shown = shown
        things.forEach { it.visible = shown }
        figure.visible = shown && standing
        cloth.visible = shown && standing
    }

    /** Stands the figure on its plinth: its shape from [STATUE_FILE], which the live act fetches beside the band's. */
    fun stand(shape: BufferGeometry) {
        figure.geometry = shape
        standing = true
        show(shown)
    }

    /** Stands [part] where the statue stands, facing the stage's middle. */
    private fun place(part: Mesh) {
        part.position.set(STATUE_X, 0.0, STATUE_Z)
        part.rotation.y = atan2(-STATUE_X, -STATUE_Z)
        part.frustumCulled = false
    }

    companion object {
        /** How the carved blocks and the pieces of columns lie before the fence's back, their sizes in metres. */
        private val CARVED = listOf(
            Lies(x = -24.0, y = 0.45, z = -20.5, turn = 0.35, roll = -0.14),
            Lies(x = -15.0, y = 0.05, z = -25.0, turn = -0.25, tip = 0.12, roll = 0.10),
            Lies(x = 15.5, y = -0.10, z = -22.5, turn = 0.30, tip = -0.25, roll = 0.06),
            Lies(x = 24.5, y = 0.50, z = -21.0, turn = -0.40, roll = 0.16),
            Lies(x = 35.0, y = 0.20, z = -26.0, turn = 0.20, roll = -0.10),
        )
        private val FALLEN = listOf(
            Lies(x = -34.0, y = 0.35, z = -27.0, turn = 0.40, roll = 1.66),
            Lies(x = 7.5, y = 0.05, z = -33.0, turn = -0.55, roll = 1.50),
        )
        private const val BLOCK_WIDE = 4.2
        private const val BLOCK_HIGH = 2.4

        /** How far off the statue stands, in metres, and how far round to the left of straight behind the stage (radians). */
        const val STATUE_R = 1000.0
        const val STATUE_ROUND = -0.28

        /** Where the statue stands. */
        val STATUE_X = STATUE_R * sin(STATUE_ROUND)
        val STATUE_Z = -STATUE_R * cos(STATUE_ROUND)

        /**
         * How high the plinth is and how tall the figure stands on it, in metres. The plinth was 21 m high until
         * 2026-12-17 (the maintainer: it "should probably only have half the current height"; the statue "can sit
         * lower").
         */
        const val PLINTH_HIGH = 10.5
        const val FIGURE_HIGH = 124.5

        /** How tall the statue stands, to the top of its head, in metres: nothing else there reaches half of it. */
        const val STATUE_HIGH = PLINTH_HIGH + FIGURE_HIGH

        /**
         * The dunes ([DUNE_GLSL]), three sizes on each other, each crest to crest and how high, in metres: the small
         * ones behind the fence, the dunes, and the great dunes they ride on; and the ranges at the skyline.
         */
        const val DUNE_SMALL = 150.0
        const val DUNE_SMALL_HIGH = 9.0
        const val DUNE_SPACING = 520.0
        const val DUNE_HIGH = 62.0
        const val DUNE_GREAT = 1500.0
        const val DUNE_GREAT_HIGH = 210.0
        const val DUNE_RANGE_HIGH = 850.0

        /** The one great dune before the ruins: how far behind the stage its peak stands and how high it is, in metres. */
        const val NEAR_DUNE_Z = 172.0
        const val NEAR_DUNE_HIGH = 17.0

        /**
         * A crest's arcs: how wide one crescent is, in the dunes' spacings, and how far its middle lies upwind of
         * its horns, in the same (the maintainer, 2026-12-17: "these typical sand dune arches").
         */
        const val DUNE_ARC_WIDE = 1.7
        const val DUNE_ARC = 0.42

        /** Of a dune's width, the share of its windward slope; the rest is the slip face and its apron. */
        const val DUNE_WINDWARD = 0.72

        /**
         * The sand's mesh: how far out, its rings and its steps round (far more than the peaks': a crest that runs
         * askew to them shows as steps on the skyline).
         */
        const val SAND_R = 30_000.0
        const val SAND_RINGS = 380
        const val SAND_ROUND = 768

        /** The ground level round the ruins: flat out to the first radius from the statue, dunes again from the second. */
        const val BASIN_FLAT = 230.0
        const val BASIN_FULL = 380.0

        /** A pyramid: how far off and round (radians, as [STATUE_ROUND]), how high and how wide at its foot (half). */
        data class Pyramid(val r: Double, val round: Double, val high: Double, val half: Double) {
            val x: Double get() = r * sin(round)
            val z: Double get() = -r * cos(round)
        }

        /**
         * The two pyramids, to the right of straight behind the stage, a little farther off than the statue, each in
         * a gap between the dunes (`vSight`). They stood at 1700 and 2400 m until 2026-12-17, when the dunes grew
         * and hid them (the maintainer: "the pyramid in the dessert needs a new home").
         */
        val PYRAMIDS = listOf(
            Pyramid(r = 1150.0, round = 0.3, high = 67.0, half = 59.5),
            Pyramid(r = 1550.0, round = 0.5, high = 52.0, half = 46.0),
        )

        /**
         * The statue's plinth, square, standing on the sand (nothing solid lies below the ground: it would show
         * through); four corners turned off the axes, so its sides stand 30 and 33 m from the middle, under the feet
         * and the staff.
         */
        private fun plinth(): BufferGeometry =
            farCylinder(top = 30.0 * sqrt(2.0), bottom = 33.0 * sqrt(2.0), high = PLINTH_HIGH, sides = 4, turned = PI / 4)
                .also { it.translate(x = 0.0, y = PLINTH_HIGH / 2, z = 0.0) }

        /**
         * The figure's file beside the band's figures, and how tall the figure in it is, in metres: a heavy figure
         * of its own, carved as from one block, a staff in its right hand, facing +z (`klangviz/figures/statue.py`,
         * which prints the measure). The maintainer, 2026-12-17: "start from scratch ... it must not resemble
         * skalpell and the head we had before was fully ok", "more brutal", and it "needs to look like a piece of
         * absolute mastery in stone masonry"; the staff in "the right hand (assuming it looks towards us)".
         */
        const val STATUE_FILE = "statue.glb"
        private const val FIGURE_FILE_HIGH = 1.793

        /** Where the avenue's obelisks stand toward the stage (z) either side (x), and how high each still stands. */
        val AVENUE = listOf(55.0, 85.0, 115.0, 145.0, 175.0).flatMapIndexed { i, z ->
            listOf(Triple(-24.0, z, if (i == 2) 8.0 else 18.0), Triple(24.0, z, if (i == 3) 11.0 else 18.0))
        }

        /** The avenue: obelisks in two rows from the plinth toward the stage, two of them broken. */
        private fun avenue(): List<BufferGeometry> = AVENUE.map { (x, z, high) ->
            farCylinder(top = 0.8, bottom = 2.0, high = high, sides = 4, turned = PI / 4).also { it.translate(x = x, y = high / 2, z = z) }
        }

        /** The temple's columns: two rows (z) of seven (x from its first), how high each still stands (the full 38 m). */
        val COLUMNS = listOf(
            -5.0 to listOf(38.0, 38.0, 38.0, 24.0, 38.0, 15.0, 31.0),
            25.0 to listOf(38.0, 29.0, 38.0, 38.0, 11.0, 38.0, 20.0),
        )
        const val COLUMN_FIRST = 72.0
        const val COLUMN_STEP = 13.0

        /** The temple's floor: how wide (along its rows) and deep, and where its middle lies toward the stage. */
        const val TEMPLE_WIDE = COLUMN_STEP * 7 + 12.0
        const val TEMPLE_DEEP = 46.0
        const val TEMPLE_Z = 10.0

        /** The temple's top: its floor (3 m), a whole column (38 m), a beam (4 m) on it. */
        const val TEMPLE_TOP = 3.0 + 38.0 + 4.0

        /** How far out from a pyramid's middle the ground round it lies level, over its half width at the foot. */
        const val PYRAMID_FLAT = 1.8

        /**
         * The temple at the statue's left (the stage's right of it): a stepped floor, two rows of columns, most broken,
         * the beams still lying on the few that stand whole side by side; at most a third of the statue's height.
         */
        private fun temple(): List<BufferGeometry> {
            val parts = mutableListOf<BufferGeometry>()
            val middle = COLUMN_FIRST + COLUMN_STEP * 3

            parts.add(farBox(wide = TEMPLE_WIDE, high = 3.0, deep = TEMPLE_DEEP).also { it.translate(x = middle, y = 1.5, z = TEMPLE_Z) })

            for ((z, highs) in COLUMNS) {
                highs.forEachIndexed { i, high ->
                    val x = COLUMN_FIRST + COLUMN_STEP * i

                    val column = farCylinder(top = 2.0, bottom = 2.4, high = high, sides = 10)

                    column.translate(x = x, y = 3.0 + high / 2, z = z)
                    parts.add(column)

                    // (a beam on two whole columns side by side)
                    if (i > 0 && high >= 38.0 && highs[i - 1] >= 38.0) {
                        val beam = farBox(wide = COLUMN_STEP + 4.0, high = 4.0, deep = 5.0)

                        beam.translate(x = x - COLUMN_STEP / 2, y = TEMPLE_TOP - 2.0, z = z)
                        parts.add(beam)
                    }
                }
            }

            return parts
        }

        /** The pyramids, each where it stands in the world (their own faces turned a little). */
        private fun pyramids(): List<BufferGeometry> = PYRAMIDS.map {
            Three.addon.createConeGeometry(
                radius = it.half * sqrt(2.0), height = it.high, radialSegments = 4, heightSegments = 1, openEnded = false,
            ).also { g ->
                g.asDynamic().rotateY(PI / 4 + it.round)
                g.translate(x = it.x, y = it.high / 2, z = it.z)
            }
        }

        /** The cape: how far round the back it wraps either way (radians), and its steps down and across. */
        const val CAPE_WRAP = 1.05
        private const val CAPE_DOWN = 40
        private const val CAPE_ACROSS = 16

        /** Where the cape hangs from (its shoulders) and where its hem hangs at rest, in metres up. */
        const val CAPE_TOP = PLINTH_HIGH + 0.80 * FIGURE_HIGH
        const val CAPE_HEM = PLINTH_HIGH + 0.10 * FIGURE_HIGH

        /** How far out from the statue's middle the cape hangs at its shoulders, in metres: round its back. */
        const val CAPE_OUT = 0.125 * FIGURE_HIGH

        /**
         * The cape at rest: from the shoulders ([CAPE_TOP]) down to [CAPE_HEM], wrapped round the statue's back (its back
         * is -z, it faces the stage), a little off it and wider toward the hem; `aCloth` how far down a point is (0 at
         * the shoulders, 1 at the hem) and how far across (0 to 1). The wind is the vertex shader's ([CLOTH_VERTEX]).
         */
        private fun clothGeometry(): BufferGeometry {
            val position = ArrayList<Double>()
            val cloth = ArrayList<Double>()

            fun add(u: Double, v: Double) {
                val up = CAPE_TOP + (CAPE_HEM - CAPE_TOP) * u
                val out = CAPE_OUT + 1.5 + 6.0 * u
                val round = (2.0 * v - 1.0) * CAPE_WRAP

                position.add(out * sin(round))
                position.add(up)
                position.add(-out * cos(round))
                cloth.add(u)
                cloth.add(v)
            }

            for (a in 0 until CAPE_DOWN) {
                for (b in 0 until CAPE_ACROSS) {
                    val u0 = a.toDouble() / CAPE_DOWN
                    val u1 = (a + 1).toDouble() / CAPE_DOWN
                    val v0 = b.toDouble() / CAPE_ACROSS
                    val v1 = (b + 1).toDouble() / CAPE_ACROSS

                    listOf(u0 to v0, u1 to v0, u1 to v1, u0 to v0, u1 to v1, u0 to v1).forEach { (u, v) -> add(u, v) }
                }
            }

            return Three.addon.createBufferGeometry().also {
                it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
                it.setAttribute("aCloth", Three.addon.createFloat32Attribute(cloth.toTypedArray(), 2))
            }
        }

        /**
         * A solid thing's light at [world] for its colour [albedo], its face turned to [n]: the sky from above and the
         * mist from around, the sun on the faces turned to it, the edges caught where the sun stands behind it, all into
         * the haze by distance. `vSolidLit` takes the face from the picture's own steps (flat to each face; it is far).
         */
        /**
         * The desert's grade, the last thing done to each of its colours: less colour, a little more contrast round
         * the haze's own brightness, a little darker (the maintainer, 2026-12-19: "The desert scene is too bright. It
         * needs less saturation without losing the contrast ... maybe even a little more contrast").
         */
        private const val GRADE_COLOUR = 0.80
        private const val GRADE_CONTRAST = 1.3
        private const val GRADE_LEVEL = 0.74

        private val GRADE_GLSL = """
vec3 vDesertGrade(vec3 c) {
  float grey = dot(c, vec3(0.3, 0.55, 0.15));
  float pivot = 0.6 * dot(uVistaMist, vec3(0.3, 0.55, 0.15));
  c = mix(vec3(grey), c, ${GRADE_COLOUR.toFixed(2)});
  return max((c - pivot) * ${GRADE_CONTRAST.toFixed(2)} + pivot, 0.0) * ${GRADE_LEVEL.toFixed(2)};
}"""

        val SOLID_GLSL = """
vec3 vSolidLitN(vec3 world, vec3 n, vec3 albedo) {
  vec3 toEye = normalize(cameraPosition - world);
  vec3 sun = vSun();
  vec3 sky = mix(uSkyLow, uSkyHigh, 0.5 + 0.5 * n.y);
  vec3 light = albedo * (sky * 0.6 + uVistaMist * 0.25 + uSunGlow * 0.8 * max(dot(n, sun), 0.0));
  float rim = pow(1.0 - max(dot(n, toEye), 0.0), 3.0) * max(dot(-toEye, sun), 0.0);
  light += uSunGlow * 0.6 * rim;
  return mix(light, uVistaMist * vec3(1.05, 0.97, 0.85) * 0.95, vMisty(length(world - cameraPosition), 1800.0));
}

vec3 vSolidLit(vec3 world, vec3 albedo) {
  vec3 n = normalize(cross(dFdx(world), dFdy(world)));
  if (dot(n, cameraPosition - world) < 0.0) {
    n = -n;
  }
  return vSolidLitN(world, n, albedo);
}"""

        /** Out to here, in metres, the sand's slope is worked out for every pixel ([SAND_FRAGMENT]). */
        const val SAND_EXACT = 3500.0

        /** Where the sand's light comes from ([SAND_FRAGMENT]): from the left and a little behind, above (x, y, z). */
        val SAND_LIGHT = listOf(-0.8, 0.35, -0.25)

        /** The ground wind, from behind toward the stage, and the weaker side wind (unit vectors on the ground). */
        private const val WIND_GLSL = """
const vec2 DUNE_WIND = vec2(0.419, 0.908);
const vec2 DUNE_SIDE_WIND = vec2(0.94, -0.34);"""

        /** The dunes kept low before each pyramid ([DUNE_GLSL], `vSight`), so it is seen from the stage. */
        private val PYRAMID_SIGHTS = PYRAMIDS.joinToString("\n") {
            val at = "vec2(${it.x.toFixed(1)}, ${it.z.toFixed(1)})"

            "  sightNear *= vSight(xz, $at, ${(it.half * 1.2).toFixed(1)}, ${(it.half * 4.0).toFixed(1)});"
        }

        /** The level ground round each pyramid ([DUNE_GLSL]). */
        private val PYRAMID_BASINS = PYRAMIDS.joinToString("\n") {
            val at = "vec2(${it.x.toFixed(1)}, ${it.z.toFixed(1)})"

            "  keep *= vBasin(xz, $at, ${(it.half * PYRAMID_FLAT).toFixed(1)}, ${(it.half * 4.0).toFixed(1)});"
        }

        /**
         * The dunes (`vDune`, height at [xz]), as the concept art of the desert shows them (the maintainer,
         * 2026-12-17: "It needs real sand dunes similar to the concept art"; before, 2026-12-15, a low field of even
         * rows on round swells, which read as a plain):
         * - every dune made by the wind from behind toward the stage (`vCrests`): a long windward slope that steepens
         *   up to a sharp crest, a steep slip face down from it and its apron; the slip face faces the stage, away
         *   from the light, so it lies in shade; the crests wind, rise and sink along their length;
         * - three sizes on each other: small ones right behind the fence ([DUNE_SMALL]), the dunes ([DUNE_SPACING]),
         *   and the great dunes they ride on ([DUNE_GREAT]), each beginning farther out than the one before and each
         *   fading where the mesh gets too coarse for its slip face;
         * - at the skyline, ranges of dunes as high as hills ([DUNE_RANGE_HIGH]), pale in the dust;
         * - every crest in arcs, crescent after crescent ([DUNE_ARC]);
         * - low along the stage's lines to the statue and to each pyramid (`vSight`), so no crest hides more than the
         *   statue's plinth's foot or its ruins from an eye at the stage's height;
         * - level up to the surface behind the fence, and level round the ruins ([BASIN_FLAT], [BASIN_FULL]) and the
         *   pyramids.
         */
        val DUNE_GLSL = """
$WIND_GLSL

float vBasin(vec2 xz, vec2 at, float flat_, float full) { return smoothstep(flat_, full, length(xz - at)); }

// (one set of crests across [wind], [spacing] m apart, 0 to 1: the windward slope, steeper toward the crest, which
// is sharp; the slip face after, and its apron. Each crest runs in arcs, crescent after crescent: the middle of
// each arc lies upwind and its two horns trail downwind, where they meet the next arc's in a point, and the crest
// is highest in the arc's middle and sinks to the horns)
float vCrests(vec2 xz, vec2 wind, float spacing, float seed) {
  float along = dot(xz, wind) / spacing;
  float across = dot(xz, vec2(-wind.y, wind.x)) / (spacing * ${DUNE_ARC_WIDE.toFixed(2)});
  float arc = abs(cos(3.14159 * (across + 1.3 * vNoise(xz / (spacing * 3.1) + seed * 3.0))));
  float bend = 0.6 * vNoise(xz / (spacing * 1.9) + seed) + 0.15 * vNoise(xz / (spacing * 0.55) + seed * 2.0);
  float u = fract(along + bend + ${DUNE_ARC.toFixed(2)} * arc);
  float a = u / ${DUNE_WINDWARD.toFixed(2)};
  float s = (u - ${DUNE_WINDWARD.toFixed(2)}) / ${(1.0 - DUNE_WINDWARD).toFixed(2)};
  float h = u < ${DUNE_WINDWARD.toFixed(2)} ? a * a * (1.8 - 0.8 * a) : (1.0 - s) * (1.0 - s);
  return h * (0.5 + 0.5 * arc);
}

// (how much of the dunes' height is left at [xz] so the thing that stands at [at] is seen from the stage: little
// along the stage's line to it, [near] to [far] m to either side; blended in along the line, not switched on its
// side of the middle, or it cuts a seam into the sand; all of it again well behind the thing)
float vSight(vec2 xz, vec2 at, float near, float far) {
  vec2 to = normalize(at);
  float aside = abs(dot(xz, vec2(-to.y, to.x)));
  float line = mix(1.0, smoothstep(near, far, aside), smoothstep(0.0, 300.0, dot(xz, to)));
  return max(line, smoothstep(length(at) + 400.0, length(at) + 1400.0, length(xz)));
}

// (the one great dune before the ruins, the land's first thing behind the fence: its crest runs in an S from its peak,
// ${NEAR_DUNE_Z.toFixed(0)} m behind the stage, toward the stage and to the right, sinking as it comes; long to the left, where the light
// stands, steep to the right. Its height and how that changes along x and z)
vec3 vNearDune(vec2 xz) {
  float back = -xz.y - ${NEAR_DUNE_Z.toFixed(1)};
  float w = back < 0.0 ? 105.0 : 80.0;
  float e = clamp(1.0 - back * back / (w * w), 0.0, 1.0);
  float high = ${NEAR_DUNE_HIGH.toFixed(1)} * e * e;
  float dHigh = ${NEAR_DUNE_HIGH.toFixed(1)} * 2.0 * e * (-2.0 * back / (w * w));
  float crest = 2.0 - 0.16 * back + 11.0 * sin(back * 0.036);
  float dCrest = -0.16 + 11.0 * 0.036 * cos(back * 0.036);
  float d = xz.x - crest;
  float wide = d < 0.0 ? 78.0 : 44.0;
  float a = clamp(1.0 - abs(d) / wide, 0.0, 1.0);
  float f = a * a * (1.6 - 0.6 * a);
  float df = (3.2 * a - 1.8 * a * a) * (d < 0.0 ? 1.0 : -1.0) / wide;
  // (`back` grows toward -z)
  return vec3(high * f, high * df, -(dHigh * f - high * df * dCrest));
}

float vDune(vec2 xz) {
  float r = length(xz);
  float past = length(xz - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)})) - ${BACK_R.toFixed(1)};
  vec2 statue = vec2(${STATUE_X.toFixed(1)}, ${STATUE_Z.toFixed(1)});
  float keep = smoothstep(5.0, 60.0, past);
  keep *= vBasin(xz, statue, ${BASIN_FLAT.toFixed(1)}, ${BASIN_FULL.toFixed(1)});
$PYRAMID_BASINS
  // (low along the stage's lines to the statue and to each pyramid)
  float sightNear = vSight(xz, statue, 160.0, 460.0);
$PYRAMID_SIGHTS
  // (the great dunes: far apart, each a mass of its own)
  // (each size only where it has any height: the others' noise is not worked out there)
  float great = 0.0;

  if (past > 250.0 && r < 16000.0) {
    float mass = smoothstep(0.25, 0.7, vNoise(xz / ${(DUNE_GREAT * 1.3).toFixed(1)} + 3.0));
    great = vCrests(xz, DUNE_WIND, ${DUNE_GREAT.toFixed(1)}, 41.0) * (0.3 + 0.7 * mass);
    great *= ${DUNE_GREAT_HIGH.toFixed(1)} * smoothstep(250.0, 1100.0, past) * (1.0 - smoothstep(9000.0, 16000.0, r));
  }

  // (the dunes: crests that rise and sink along their length, crossed by the side wind's weaker ones)
  float dunes = 0.0;

  if (past > 40.0 && r < 5000.0) {
    float body = smoothstep(0.2, 0.7, vNoise(xz / ${(DUNE_SPACING * 2.1).toFixed(1)} + 31.0));
    float crest = vCrests(xz, DUNE_WIND, ${DUNE_SPACING.toFixed(1)}, 0.0) * (0.3 + 0.7 * body);
    float side = vCrests(xz, DUNE_SIDE_WIND, ${(DUNE_SPACING * 0.6).toFixed(1)}, 19.0) * 0.35 * body;
    dunes = ${DUNE_HIGH.toFixed(1)} * max(crest, side) * smoothstep(40.0, 260.0, past);
    dunes *= 1.0 - smoothstep(2500.0, 5000.0, r);
  }

  // (the small ones, the first behind the fence)
  float small = 0.0;

  if (past > 10.0 && r < 1400.0) {
    float few = smoothstep(0.25, 0.65, vNoise(xz / ${(DUNE_SMALL * 2.3).toFixed(1)} + 57.0));
    small = vCrests(xz, DUNE_WIND, ${DUNE_SMALL.toFixed(1)}, 73.0) * (0.45 + 0.55 * few);
    small *= ${DUNE_SMALL_HIGH.toFixed(1)} * smoothstep(10.0, 70.0, past) * (1.0 - smoothstep(600.0, 1400.0, r));
  }

  // (the ranges at the skyline: ridges of sand as high as hills)
  float range = 0.0;

  if (r > 4500.0) {
    float ridge = 1.0 - abs(2.0 * vNoise(xz / 5200.0 + 11.0) - 1.0);
    range = ${DUNE_RANGE_HIGH.toFixed(1)} * ridge * ridge * (0.4 + 0.6 * vNoise(xz / 9000.0 + 5.0));
    range *= smoothstep(4500.0, 10000.0, r);
  }

  float low = mix(0.05, 1.0, sightNear);
  return max((great + dunes) * low + small * mix(0.2, 1.0, sightNear) + range, vNearDune(xz).x) * keep;
}

// (`vCrests` with its slope, in closed form: the height 0 to 1, and how it changes along x and z, a metre. At the
// crest the windward slope turns into the slip face's over [soft] metres, a pixel's width there, so the edge of
// light and shade along a crest is as soft as a pixel and does not show as steps)
vec3 vCrestsSlope(vec2 xz, vec2 wind, float spacing, float seed, float soft) {
  vec2 side = vec2(-wind.y, wind.x);
  float wide = spacing * ${DUNE_ARC_WIDE.toFixed(2)};
  vec3 n1 = vNoiseSlope(xz / (spacing * 3.1) + seed * 3.0);
  float q = 3.14159 * (dot(xz, side) / wide + 1.3 * n1.x);
  vec2 dq = 3.14159 * (side / wide + 1.3 * n1.yz / (spacing * 3.1));
  float arc = abs(cos(q));
  vec2 dArc = -sign(cos(q)) * sin(q) * dq;
  vec3 n2 = vNoiseSlope(xz / (spacing * 1.9) + seed);
  vec3 n3 = vNoiseSlope(xz / (spacing * 0.55) + seed * 2.0);
  float phase = dot(xz, wind) / spacing + 0.6 * n2.x + 0.15 * n3.x + ${DUNE_ARC.toFixed(2)} * arc;
  vec2 dPhase = wind / spacing + 0.6 * n2.yz / (spacing * 1.9) + 0.15 * n3.yz / (spacing * 0.55) + ${DUNE_ARC.toFixed(2)} * dArc;
  float u = fract(phase);
  float a = u / ${DUNE_WINDWARD.toFixed(2)};
  float s = (u - ${DUNE_WINDWARD.toFixed(2)}) / ${(1.0 - DUNE_WINDWARD).toFixed(2)};
  float h = u < ${DUNE_WINDWARD.toFixed(2)} ? a * a * (1.8 - 0.8 * a) : (1.0 - s) * (1.0 - s);
  float top = min(a, 1.0);
  float up = (3.6 * top - 2.4 * top * top) / ${DUNE_WINDWARD.toFixed(2)};
  float down = -2.0 * (1.0 - clamp(s, 0.0, 1.0)) / ${(1.0 - DUNE_WINDWARD).toFixed(2)};
  float w = max(soft * length(dPhase), 1e-4);
  float dh = mix(up, down, smoothstep(${DUNE_WINDWARD.toFixed(2)} - w, ${DUNE_WINDWARD.toFixed(2)} + w, u));
  float k = 0.5 + 0.5 * arc;
  return vec3(h * k, dh * k * dPhase + h * 0.5 * dArc);
}

// (the dunes' slope at [xz] in closed form, how the height changes along x and z: the three sizes of `vDune` with
// the same numbers. What changes slowly is taken as it stands there (how high a dune's mass is, the fades, the
// low lines to the statue and the pyramids); the ranges at the skyline are left to the mesh)
vec2 vDuneSlope(vec2 xz, float soft) {
  float r = length(xz);
  float past = length(xz - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)})) - ${BACK_R.toFixed(1)};
  vec2 statue = vec2(${STATUE_X.toFixed(1)}, ${STATUE_Z.toFixed(1)});
  float keep = smoothstep(5.0, 60.0, past);
  keep *= vBasin(xz, statue, ${BASIN_FLAT.toFixed(1)}, ${BASIN_FULL.toFixed(1)});
$PYRAMID_BASINS
  float sightNear = vSight(xz, statue, 160.0, 460.0);
$PYRAMID_SIGHTS
  vec2 great = vec2(0.0);

  if (past > 250.0 && r < 16000.0) {
    float mass = smoothstep(0.25, 0.7, vNoise(xz / ${(DUNE_GREAT * 1.3).toFixed(1)} + 3.0));
    great = vCrestsSlope(xz, DUNE_WIND, ${DUNE_GREAT.toFixed(1)}, 41.0, soft).yz * (0.3 + 0.7 * mass);
    great *= ${DUNE_GREAT_HIGH.toFixed(1)} * smoothstep(250.0, 1100.0, past) * (1.0 - smoothstep(9000.0, 16000.0, r));
  }

  vec2 dunes = vec2(0.0);

  if (past > 40.0 && r < 5000.0) {
    float body = smoothstep(0.2, 0.7, vNoise(xz / ${(DUNE_SPACING * 2.1).toFixed(1)} + 31.0));
    vec3 crest = vCrestsSlope(xz, DUNE_WIND, ${DUNE_SPACING.toFixed(1)}, 0.0, soft) * (0.3 + 0.7 * body);
    vec3 side = vCrestsSlope(xz, DUNE_SIDE_WIND, ${(DUNE_SPACING * 0.6).toFixed(1)}, 19.0, soft) * 0.35 * body;
    dunes = ${DUNE_HIGH.toFixed(1)} * (crest.x > side.x ? crest.yz : side.yz) * smoothstep(40.0, 260.0, past);
    dunes *= 1.0 - smoothstep(2500.0, 5000.0, r);
  }

  vec2 small = vec2(0.0);

  if (past > 10.0 && r < 1400.0) {
    float few = smoothstep(0.25, 0.65, vNoise(xz / ${(DUNE_SMALL * 2.3).toFixed(1)} + 57.0));
    small = vCrestsSlope(xz, DUNE_WIND, ${DUNE_SMALL.toFixed(1)}, 73.0, soft).yz * (0.45 + 0.55 * few);
    small *= ${DUNE_SMALL_HIGH.toFixed(1)} * smoothstep(10.0, 70.0, past) * (1.0 - smoothstep(600.0, 1400.0, r));
  }

  float low = mix(0.05, 1.0, sightNear);
  vec2 slope = (great + dunes) * low + small * mix(0.2, 1.0, sightNear);
  // (on the great dune before the ruins its own slope counts, the others' small shapes faint on it)
  vec3 near = vNearDune(xz);
  return mix(slope, near.yz + 0.25 * slope, smoothstep(0.5, 3.0, near.x)) * keep;
}"""

        /** The sand's vertex: lifted into the dunes ([DUNE_GLSL]), its slope's direction from its neighbours'. */
        val SAND_VERTEX = """
$NOISE_GLSL
$DUNE_GLSL
varying vec3 vWorld;
varying vec3 vUp;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  float e = 1.5;
  float h = vDune(vWorld.xz);
  vUp = normalize(vec3(h - vDune(vWorld.xz + vec2(e, 0.0)), e, h - vDune(vWorld.xz + vec2(0.0, e))));
  vWorld.y = h;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        /**
         * The sand's light, as the concept art has it (the maintainer, 2026-12-17): golden where a slope faces the
         * light, which comes from the left and a little behind, well above the land's low sun ([SAND_LIGHT]: by the sun
         * alone every slope toward the stage would be dark), and in a warm rose shade on the slip faces; the light is
         * the sun's glow and part of the sky's own, so the dunes stand in light while the show has the glow down.
         * Its colour in layers of sediment (the maintainer, 2026-12-15), now faint: ochre, rose and pale bands by the
         * height, winding with the ground. Near the eye the wind's ripples; and sand blowing: streaks drifting low
         * over all of it along the wind, and a veil streaming off the slip faces below each crest.
         */
        val SAND_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SOLID_GLSL
$GRADE_GLSL
$DUNE_GLSL
varying vec3 vWorld;
varying vec3 vUp;
void main() {
  float t = length(vWorld - cameraPosition);
  vec2 xz = vWorld.xz;
  float layer = vWorld.y * 0.09 + 1.6 * vNoise(xz * 0.0035) + 0.4 * vNoise(xz * 0.03);
  float b1 = 0.5 + 0.5 * sin(layer * 2.3);
  float b2 = 0.5 + 0.5 * sin(layer * 5.1 + 1.3);
  vec3 albedo = mix(vec3(0.9, 0.71, 0.48), vec3(0.88, 0.64, 0.48), 0.4 * smoothstep(0.3, 0.7, b1));
  albedo = mix(albedo, vec3(0.93, 0.8, 0.6), 0.3 * smoothstep(0.6, 0.9, b2));
  albedo = mix(albedo, vec3(0.9, 0.71, 0.49), smoothstep(900.0, 2600.0, t));
  albedo *= 0.95 + 0.1 * vNoise(xz * 0.05);
  // (the slope's direction from the dunes' own shape at this very place, in closed form: by the mesh's corners
  // alone a crest that runs askew to the mesh is lit in steps. Not in the mirror, whose eye lies below the floor,
  // and not far out: there the mesh's will do)
  vec3 n = normalize(vUp);

  if (cameraPosition.y > 0.0 && t < ${SAND_EXACT.toFixed(1)}) {
    vec2 slope = vDuneSlope(xz, 0.3 + t * 0.004);
    vec3 exact = normalize(vec3(-slope.x, 1.0, -slope.y));
    n = normalize(mix(exact, n, smoothstep(${(SAND_EXACT * 0.7).toFixed(1)}, ${SAND_EXACT.toFixed(1)}, t)));
  }

  // (the wind's ripples, across it, only near: farther off they would shimmer)
  float along = dot(xz, DUNE_WIND);
  float ripple = sin(along * 3.4 + 4.0 * vNoise(xz * 0.11)) * (1.0 - smoothstep(30.0, 150.0, t));
  n = normalize(n + vec3(DUNE_WIND.x, 0.0, DUNE_WIND.y) * 0.09 * ripple);
  // (how far the slope faces the wind's lee: the slip faces)
  float lee = dot(n.xz, DUNE_WIND);
  vec3 key = normalize(vec3(${SAND_LIGHT.joinToString(", ") { it.toFixed(2) }}));
  float direct = smoothstep(0.0, 0.55, dot(n, key));
  vec3 sky = mix(uSkyLow, uSkyHigh, 0.5 + 0.5 * n.y);
  vec3 shade = (sky * 0.6 + uVistaMist * 0.26) * vec3(1.0, 0.8, 0.8);
  vec3 sunLight = (uSunGlow * 1.3 + uSkyLow * 1.0) * vec3(1.0, 0.9, 0.68);
  vec3 lit = albedo * (shade + sunLight * direct);
  // (near the fence the sand lies in the shade of the evening, so the stage stays the brightest thing; the light
  // reaches the crests first)
  lit *= mix(0.62 + 0.18 * direct, 1.0, smoothstep(60.0, 700.0, t));
  // (sand in the air: streaks low over the ground, drifting along the wind, and a veil off the slip faces)
  float across = dot(xz, vec2(-DUNE_WIND.y, DUNE_WIND.x));
  float streak = vNoise(vec2(across * 0.05, along * 0.004 - uVistaTime * 0.25) + 2.0 * vNoise(xz * 0.002));
  float drift = smoothstep(0.5, 0.95, streak) * 0.3;
  float plume = vNoise(vec2(across * 0.02, along * 0.012 - uVistaTime * 0.5));
  drift += smoothstep(0.12, 0.4, lee) * smoothstep(0.35, 0.9, plume) * 0.45;
  vec3 dust = uVistaMist * vec3(1.05, 0.97, 0.85);
  lit = mix(lit, dust * 1.05, drift * (1.0 - smoothstep(1500.0, 4000.0, t)));
  lit = mix(lit, dust * 0.95, vMisty(t, 3000.0));
  gl_FragColor = vec4(vFloorBeyond(t, vWorld.xz, vDesertGrade(lit), 10.0, 2.0), 1.0);
}"""

        /** The figure's corners with its own faces' directions: carved smooth, not flat to each face as the ruins are. */
        val FIGURE_VERTEX = """
varying vec3 vWorld;
varying vec3 vFace;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  vFace = mat3(modelMatrix) * normal;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        val FIGURE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SOLID_GLSL
$GRADE_GLSL
varying vec3 vWorld;
varying vec3 vFace;
void main() {
  gl_FragColor = vec4(vDesertGrade(vSolidLitN(vWorld, normalize(vFace), vec3(0.55, 0.47, 0.38))), 1.0);
}"""

        /**
         * The blocks' stone: worn in planes, a frame and a band of chevrons on the long sides, a trace of gold in the
         * grooves as on the standing stones; blown sand on what looks up and at the foot.
         */
        private val CARVED_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LAND_LIT_GLSL
$GRADE_GLSL
varying vec3 vWorld;
varying vec3 vOwn;
void main() {
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  if (dot(n, cameraPosition - vWorld) < 0.0) {
    n = -n;
  }
  vec2 face = abs(n.y) > 0.7 ? vWorld.xz : vec2(vWorld.x - vWorld.z, vWorld.y);
  vec2 hewn = vHewn(face * vec2(0.8, 0.6)) + 0.5 * vHewn(face * 2.3 + 5.0);
  vec3 stone = vec3(0.52, 0.40, 0.29) * (1.0 + 0.22 * hewn.y) * (0.72 + 0.5 * vNoise(face * 0.5));
  float sandy = smoothstep(0.55, 0.95, n.y) * 0.8 + exp(-max(vWorld.y, 0.0) * 3.0);
  stone = mix(stone, vec3(0.62, 0.42, 0.27), clamp(sandy, 0.0, 1.0));
  vec3 c = vLandLit(vWorld, n, stone, 1.1, 400.0, 900.0);
  vec2 half_ = vec2(${(BLOCK_WIDE / 2).toFixed(2)}, ${(BLOCK_HIGH / 2).toFixed(2)});
  float frame = abs(max(abs(vOwn.x) - half_.x, abs(vOwn.y) - half_.y) + 0.26);
  float zig = abs(fract(vOwn.x / 1.05) - 0.5) * 1.05;
  float up = vOwn.y + 0.26 - zig;
  float chevron = min(abs(up - 0.34), min(abs(up), abs(up + 0.34)));
  float inside = max(abs(vOwn.x) - half_.x + 0.42, abs(vOwn.y) - half_.y + 0.42);
  float line = min(frame, max(chevron, inside)) - 0.03;
  float groove = vCover(line - 0.03);
  float gold = vCover(line);
  float worn = smoothstep(0.25, 0.55, vNoise(vOwn.xy * 1.9 + vWorld.x)) * step(${(BLOCK_HIGH / 2 - 0.02).toFixed(3)}, abs(vOwn.z));
  c = mix(c, c * 0.35, groove * worn);
  c += vec3(0.85, 0.50, 0.17) * 0.22 * gold * worn;
  // the corners broken off
  vec2 out_ = abs(vOwn.xy) / half_;
  float broken = out_.x + out_.y - 1.72 - 0.34 * vNoise(vOwn.xy * 2.6 + vec2(vWorld.z * 0.7, 3.0));
  if (broken > 0.0 && abs(vOwn.x) > 1.0) {
    discard;
  }
  // (through a broken corner the block's inside is seen: the break's own shade, not a lit wall)
  c *= gl_FrontFacing ? 1.0 : 0.30;
  gl_FragColor = vec4(vDesertGrade(c), 1.0);
}"""

        val STONE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SOLID_GLSL
$GRADE_GLSL
varying vec3 vWorld;
void main() {
  gl_FragColor = vec4(vDesertGrade(vSolidLit(vWorld, vec3(0.55, 0.47, 0.38))), 1.0);
}"""

        /**
         * The cape in the wind (from -x, so it blows out to +x and back): held at the shoulders, the more free the lower,
         * its hem lifted and thrown out, waves running down and across it; slow, as a cloth so large moves. Its wind is
         * its own, the high wind at a hundred metres up, not the dunes' [DUNE_GLSL] ground wind: blown along that one
         * it would stream toward the stage, in front of the figure, and hide it; out to the side it reads as a cape.
         */
        val CLOTH_VERTEX = """
uniform float uVistaTime;
attribute vec2 aCloth;
varying vec3 vWorld;
varying vec2 vCloth;
void main() {
  vCloth = aCloth;
  float u = aCloth.x;
  float v = aCloth.y;
  float t = uVistaTime;
  vec3 p = position;
  float free = u * u;
  float gust = 0.75 + 0.25 * sin(t * 0.37) + 0.1 * sin(t * 1.3 + 1.0);
  // (blown out to the side and back, the hem lifted, more where the wind side's edge catches it)
  p.x += free * gust * (34.0 + 10.0 * v);
  p.z -= free * gust * 14.0;
  p.y += free * gust * 16.0 * (0.5 + 0.5 * v);
  // (waves running down it and across, so it reads as cloth)
  p.z += sin(u * 5.0 - t * 1.2 + v * 4.0) * u * 5.0;
  p.x += sin(u * 3.5 - t * 0.9 + v * 2.5) * u * 4.0;
  p.y += sin(v * 9.0 - t * 1.6 + u * 3.0) * free * 3.0;
  vWorld = (modelMatrix * vec4(p, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        val CLOTH_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SOLID_GLSL
$GRADE_GLSL
varying vec3 vWorld;
varying vec2 vCloth;
void main() {
  // (its light first: the face's steps are taken before any pixel is thrown away)
  vec3 lit = vSolidLit(vWorld, vec3(0.5, 0.09, 0.05));
  // (its hem ragged, worn)
  if (vCloth.x > 0.93 + 0.07 * vNoise(vec2(vCloth.y * 23.0, 1.0))) {
    discard;
  }
  gl_FragColor = vec4(vDesertGrade(lit), 1.0);
}"""
    }
}
