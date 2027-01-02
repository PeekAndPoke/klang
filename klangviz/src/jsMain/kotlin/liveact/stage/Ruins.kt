/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.theatre.Sky
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The ruins (`?vista=ruins`) in the far scene, a [FarLand] (KLANG-00516, step 4d): what is left of a very old Roman
 * theatre, claimed back by the meadow. Built after the style guide's levels (`klangviz/ref/style.md`; 2026-12-29, till
 * then an abbey's west front with a pointed window, a flat card):
 * 1. right outside: fallen drums, blocks and two carved stones in the grass ([stones], [carved], [grass]);
 * 2. the motif, left of the middle: the columns of the old stage front, a beam still on three of them ([stones]), and
 *    the tree that grew up between them ([tree]); opposite, low, a curve of the old seats;
 * 3. and 4. on a ring all round ([hills]): a dark slope with cypresses and pines in groups, a low aqueduct, two ranges
 *    of hills, each paler, the last one in the horizon's light.
 *
 * What moves (the maintainer, 2026-12-29: every land has "a few elements that 'move'"): fireflies over the meadow
 * ([flies]), lit only in the dark, none by day or twilight (the maintainer, 2026-12-30); the grass, and the great tree, which
 * leans a little in the wind that moves the trees round the audience (`Around.WIND_GLSL`), found on a second look.
 *
 * The meadow itself is the pass's (`_vista_ruins.kt`). No arch hangs in the air (the maintainer: "I really do not like
 * the overhanging arches").
 *
 * Cost: seven meshes, some 3000 triangles; the hills' ring some 26 noises for a pixel, a pixel of the grass a dozen
 * hashes on each of four strips over each other, a pixel of the tree's card some dozen ellipses; the fireflies are
 * [FLY_COUNT] small cards, most of them dark and then not drawn at all. The light in the mist is [LandAir]'s, its cost there.
 */
internal class Ruins(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Ruins

    override val pass = VISTA_RUINS_GLSL

    /** The hills all round, [HILLS_R] m out. */
    val hills: Mesh

    /** The old theatre's stones: the columns, the steps under them, the seats, what has fallen. */
    val stones: Mesh

    /** The carved stones among them, lines of gold in the grooves as on the standing stones round the audience. */
    val carved: List<Mesh>

    /** The tree between the columns. */
    val tree: Mesh

    /** The grass, strips across the view, far to near. */
    val grass: Mesh

    /** The fireflies over the meadow ([FLIES]). */
    val flies: Mesh

    init {
        val hillLook = farMaterial(
            uniforms = uniforms, look = look, vertex = FAR_RING_VERTEX, fragment = HILLS_FRAGMENT, draw = FarDraw.OVER,
        )

        val hillRing = FarRing(id = 0, r = HILLS_R, foot = -1.0, top = HILLS_TOP)

        hills = Three.addon.createMesh(farRings(rings = listOf(hillRing), round = 256), hillLook)
        hills.frustumCulled = false
        hills.renderOrder = 1

        val stoneLook = farMaterial(
            uniforms = uniforms, look = look, vertex = FAR_OWN_VERTEX, fragment = STONE_FRAGMENT, draw = FarDraw.SOLID,
        )

        stones = Three.addon.createMesh(farMerged(front() + listOf(seats()) + fallen()), stoneLook)
        stones.frustumCulled = false

        val carvedLook = farMaterial(
            uniforms = uniforms, look = look, vertex = FAR_OWN_VERTEX, fragment = CARVED_FRAGMENT, draw = FarDraw.SOLID,
        )

        carved = CARVED.map { lies ->
            lies.lay(Three.addon.createMesh(farBox(wide = CARVED_WIDE, high = CARVED_HIGH, deep = CARVED_HIGH), carvedLook))
        }

        val treeLook = farMaterial(uniforms = uniforms, look = look, vertex = FAR_OWN_VERTEX, fragment = TREE_FRAGMENT, draw = FarDraw.OVER)

        tree = Three.addon.createMesh(Three.addon.createPlaneGeometry(width = TREE_WIDE, height = TREE_HIGH), treeLook)
        tree.position.set(TREE_X, TREE_HIGH / 2, TREE_Z)
        tree.renderOrder = 2

        val grassLook = farMaterial(uniforms = uniforms, look = look, vertex = FAR_VERTEX, fragment = GRASS_FRAGMENT, draw = FarDraw.OVER)
        val strips = GRASS_Z.map { z ->
            Three.addon.createPlaneGeometry(width = GRASS_WIDE, height = GRASS_HIGH)
                .also { it.translate(x = 0.0, y = GRASS_HIGH / 2, z = z) }
        }

        grass = Three.addon.createMesh(farMerged(strips), grassLook)
        grass.frustumCulled = false
        grass.renderOrder = 3

        val fliesLook = farMaterial(uniforms = uniforms, look = look, vertex = FLIES_VERTEX, fragment = FLIES_FRAGMENT, draw = FarDraw.ADD)

        flies = Three.addon.createMesh(fliesCards(), fliesLook)
        // (its corners are moved by the vertex shader)
        flies.frustumCulled = false
        flies.renderOrder = 4
    }

    /** The light in the meadow's mist, with the shadows the stones and the tree throw in it. */
    override val air = LandAir(
        uniforms = uniforms,
        look = look,
        place = AIR,
        casts = (listOf(stones) + carved).map { mesh ->
            mesh to farMaterial(
                uniforms = uniforms, look = look, vertex = FAR_VERTEX, fragment = LandAir.shadeFragment(AIR), draw = FarDraw.SOLID,
            )
        } + (
            tree to farMaterial(
                uniforms = uniforms, look = look, vertex = FAR_OWN_VERTEX, fragment = TREE_FRAGMENT, draw = FarDraw.SOLID,
            ).also { it.asDynamic().defines["AIR_SHADE"] = 1 }
            ),
    )

    override val things = listOf(hills, stones, tree, grass, flies) + carved

    companion object {
        /**
         * The Ruins: the light stands low behind the hills, just over the old theatre's meadow, and the columns and the tree throw
         * long shadows through the evening mist and over the grass.
         */
        val AIR = AirPlace(
            slope = 0.10,
            round = LandSheet.ruins.sun.round,
            wide = 95.0,
            top = 36.0,
            front = -11.0,
            back = -135.0,
            texel = 0.09765625,
            from = 700.0,
            near = 0.7,
            // the light comes past the pines and the hills behind the meadow, in a few wide beams
            gaps = """
  vec2 sway = across + vec2(0.08 * uVistaTime, 0.0);
  float gap = 0.7 * vNoise(sway / vec2(5.5, 16.0) + 40.0) + 0.3 * vNoise(sway / vec2(2.2, 7.0) + 90.0);
  gaps = mix(0.35, 1.0, smoothstep(0.34, 0.62, gap));""",
            // the columns' and the tree's shadows on the meadow and its grass, none on the theatre's floor
            ground = """
    float near = smoothstep(90.0, 55.0, length(p.xz)) * smoothstep(1.0, 8.0, vPastFloor(p.xz, 2.0));
    k = near > 0.0 ? mix(1.0, mix(0.55, 1.1, airPast(p)), near) : 1.0;""",
            // ground mist, no higher than the steps in most places, drifting in banks; a thin haze up to the columns' heads
            thick = """
  vec2 q = vec2(p.x + 0.45 * uVistaTime + 0.7 * p.y, p.z + 1.3 * p.y);
  float big = vNoise(q / 24.0);
  float small = vNoise(vec2(q.x + 0.25 * uVistaTime, q.y - 0.1 * uVistaTime) / 8.0 + 31.0);
  float bank = smoothstep(0.38, 0.70, 0.66 * big + 0.34 * small) * exp(-p.y / 3.5);
  float in_ = smoothstep(16.0, 30.0, length(p.xz)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 30.0, abs(p.x));
  in_ *= smoothstep(AIR_LOW.z, AIR_LOW.z + 30.0, p.z) * smoothstep(AIR_HIGH.y, AIR_HIGH.y - 14.0, p.y);
  thick = in_ * (0.0016 * exp(-p.y / 9.0) + 0.0085 * bank);""",
            light = """
  light = uLandGlow * vec3(3.4, 2.7, 2.2) + uSunGlow;
  mist = uVistaMist;
  mixed = 0.12;
  shade = mist * 0.22;""",
        )

        /** What the ruins' things read the air with ([LandAir.glsl]). */
        private val AIR_GLSL = LandAir.glsl(AIR)

        /** How far out the hills stand, in metres, all round the stage's middle, and how high their card is. */
        const val HILLS_R = 150.0
        private const val HILLS_TOP = 34.0

        /** Where the night's moon stands over the ring: no tree before its disc. */
        private val MOON_ROUND = sqrt(Sky.MOON.x * Sky.MOON.x + Sky.MOON.z * Sky.MOON.z)
        private val MOON_X = Sky.MOON.x / MOON_ROUND
        private val MOON_Z = Sky.MOON.z / MOON_ROUND

        /**
         * The old stage front: how high its steps lift it, how far behind the stage it stands, and its columns, each its
         * place across (x) and how high it still stands, in metres. The middle, where the light stands behind the
         * drummer, stays free; the row turned a little ([FRONT_TURN]), so it has depth.
         */
        const val STEPS_HIGH = 1.2
        const val FRONT_X = -16.5
        const val FRONT_Z = -46.0
        private const val FRONT_TURN = 0.22
        const val COLUMN_HIGH = 12.5
        val COLUMNS = listOf(-11.0 to 13.6, -3.0 to COLUMN_HIGH, 1.6 to COLUMN_HIGH, 6.2 to COLUMN_HIGH, 10.4 to 5.6)

        /** The columns the beam still lies on: the first and the last of them. */
        const val BEAM_FROM = 1
        const val BEAM_TO = 3

        /** The tree: where it stands and how large its card is, in metres. */
        private const val TREE_X = -24.0
        private const val TREE_Z = -48.5
        private const val TREE_WIDE = 22.0
        private const val TREE_HIGH = 19.0

        /** How much more than the trees round the audience the great tree leans in the wind: it stands farther off. */
        private const val TREE_WIND = 1.6

        /** The grass' strips: how far behind the stage each stands (far to near), how wide and how high, in metres. */
        private val GRASS_Z = listOf(-43.0, -31.0, -22.0, -16.0)
        private const val GRASS_WIDE = 150.0
        private const val GRASS_HIGH = 1.7

        /** The two carved blocks, and how long and high they are, in metres. */
        private val CARVED = listOf(
            Lies(x = 12.5, y = 0.85, z = -19.5, turn = -0.35, roll = 0.10),
            Lies(x = -17.0, y = 0.75, z = -21.0, turn = 0.50, roll = -0.16),
        )
        private const val CARVED_WIDE = 3.6
        private const val CARVED_HIGH = 2.1

        /** The front's stones, round its own middle: the steps, the columns with foot and head, the beam. */
        private fun front(): List<BufferGeometry> {
            val parts = mutableListOf<BufferGeometry>()

            fun put(part: BufferGeometry, x: Double, y: Double, z: Double = 0.0) {
                part.translate(x = x, y = y, z = z)
                parts.add(part)
            }

            for (step in 0 until 3) {
                val high = STEPS_HIGH / 3

                put(farBox(wide = 29.0 - 1.6 * step, high = high, deep = 9.0 - 1.6 * step), x = 0.0, y = high * (step + 0.5))
            }

            for ((x, high) in COLUMNS) {
                val whole = high >= COLUMN_HIGH
                val shaft = if (whole) high - 1.3 else high

                put(farBox(wide = 2.7, high = 0.4, deep = 2.7), x = x, y = STEPS_HIGH + 0.2)
                put(farCylinder(top = 1.05, bottom = 1.25, high = 0.5, sides = 12), x = x, y = STEPS_HIGH + 0.65)
                put(farCylinder(top = 0.80, bottom = 0.98, high = shaft - 0.9, sides = 12), x = x, y = STEPS_HIGH + 0.9 + (shaft - 0.9) / 2)

                if (whole) {
                    put(farCylinder(top = 1.30, bottom = 0.84, high = 0.9, sides = 12), x = x, y = STEPS_HIGH + high - 0.85)
                    put(farBox(wide = 2.7, high = 0.4, deep = 2.7), x = x, y = STEPS_HIGH + high - 0.2)
                }
            }

            // the beam in two blocks, their joint over the middle column, and a shorter course left on the first
            val from = COLUMNS[BEAM_FROM].first
            val middle = COLUMNS[BEAM_FROM + 1].first
            val to = COLUMNS[BEAM_TO].first
            val top = STEPS_HIGH + COLUMN_HIGH

            put(farBox(wide = middle - from + 1.2, high = 1.3, deep = 2.2), x = (from + middle) / 2 - 0.6, y = top + 0.65)
            put(farBox(wide = to - middle + 1.1, high = 1.2, deep = 2.1), x = (middle + to) / 2 + 0.6, y = top + 0.6, z = 0.05)
            put(farBox(wide = 4.4, high = 0.8, deep = 2.6), x = from + 0.6, y = top + 1.7)

            parts.forEach {
                it.asDynamic().rotateY(FRONT_TURN)
                it.translate(x = FRONT_X, y = 0.0, z = FRONT_Z)
            }

            return parts
        }

        /** What has fallen: drums and blocks in the grass, bigger ones near the front. */
        private fun fallen(): List<BufferGeometry> {
            val drums = listOf(
                Lies(x = -27.0, y = 0.70, z = -19.0, turn = 0.5) to 3.6, Lies(x = -9.0, y = 0.65, z = -24.0, turn = -0.9) to 2.6,
                Lies(x = 6.0, y = 0.60, z = -30.0, turn = 0.25) to 4.2, Lies(x = 22.0, y = 0.70, z = -22.0, turn = 1.05) to 3.0,
                Lies(x = -36.0, y = 0.60, z = -30.0, turn = -0.3) to 4.6, Lies(x = 31.0, y = 0.55, z = -33.0, turn = 0.1) to 3.8,
            ).map { (lies, long) ->
                farCylinder(top = 0.92, bottom = 0.98, high = long, sides = 14).also {
                    it.asDynamic().rotateZ(PI / 2 + 0.04)
                    it.asDynamic().rotateY(lies.turn)
                    it.translate(x = lies.x, y = lies.y, z = lies.z)
                }
            }
            val blocks = listOf(
                Lies(x = -22.5, y = 0.40, z = -25.0, turn = 0.9, roll = 0.2) to 1.7,
                Lies(x = 17.0, y = 0.45, z = -25.0, turn = 0.3, roll = -0.3) to 1.9,
                Lies(x = -4.5, y = 0.35, z = -38.0, turn = 1.2, roll = 0.15) to 2.2,
                Lies(x = 27.0, y = 0.50, z = -18.5, turn = -0.5, roll = 0.25) to 2.0,
                Lies(x = -31.5, y = 0.45, z = -23.5, turn = 0.2, roll = -0.2) to 2.1,
                Lies(x = 37.0, y = 0.60, z = -24.0, turn = 0.7, roll = 0.12) to 2.6,
            ).map { (lies, long) ->
                farBox(wide = long, high = long * 0.6, deep = long * 0.75).also {
                    it.asDynamic().rotateZ(lies.roll)
                    it.asDynamic().rotateY(lies.turn)
                    it.translate(x = lies.x, y = lies.y, z = lies.z)
                }
            }

            return drums + blocks
        }

        /** The curve of old seats: its middle, how many rows, each how high and deep, and how far round they still go. */
        private const val SEATS_X = 36.0
        private const val SEATS_Z = -52.0
        private const val SEATS_ROWS = 9
        private const val SEATS_FROM = 11.0
        private const val SEATS_DEEP = 2.1
        private const val SEATS_HIGH = 0.62

        /** The seats: a row's front and its top, step by step round, each row broken off where time took it. */
        private fun seats(): BufferGeometry {
            val position = ArrayList<Double>()

            fun corner(r: Double, a: Double, y: Double) {
                position.add(SEATS_X + r * sin(a))
                position.add(y)
                position.add(SEATS_Z - r * cos(a))
            }

            fun face(r0: Double, y0: Double, r1: Double, y1: Double, a0: Double, a1: Double) {
                corner(r0, a0, y0)
                corner(r0, a1, y0)
                corner(r1, a1, y1)
                corner(r0, a0, y0)
                corner(r1, a1, y1)
                corner(r1, a0, y1)
            }

            for (row in 0 until SEATS_ROWS) {
                val r = SEATS_FROM + SEATS_DEEP * row
                val y = SEATS_HIGH * row
                // (their own ends, uneven, the upper rows the most broken)
                val left = -1.25 + 0.07 * sin(row * 1.7) + 0.05 * row
                val right = 1.15 + 0.08 * sin(row * 1.3 + 1.0) - 0.09 * row
                val steps = 26

                for (k in 0 until steps) {
                    val a0 = left + (right - left) * k / steps
                    val a1 = left + (right - left) * (k + 1) / steps

                    face(r0 = r, y0 = y - 0.4, r1 = r, y1 = y + SEATS_HIGH, a0 = a0, a1 = a1)
                    face(r0 = r, y0 = y + SEATS_HIGH, r1 = r + SEATS_DEEP + 0.05, y1 = y + SEATS_HIGH, a0 = a0, a1 = a1)

                    if (row == SEATS_ROWS - 1) {
                        // the back of the last row, down to the ground
                        face(r0 = r + SEATS_DEEP, y0 = 0.0, r1 = r + SEATS_DEEP, y1 = y + SEATS_HIGH, a0 = a0, a1 = a1)
                    }
                }

                // the row's two ends, closed down to the ground: what the seats lie on
                for (a in listOf(left, right)) {
                    corner(r, a, 0.0)
                    corner(r + SEATS_DEEP, a, 0.0)
                    corner(r + SEATS_DEEP, a, y + SEATS_HIGH)
                    corner(r, a, 0.0)
                    corner(r + SEATS_DEEP, a, y + SEATS_HIGH)
                    corner(r, a, y + SEATS_HIGH)
                }
            }

            return Three.addon.createBufferGeometry().also {
                it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
            }
        }

        /** `rStone`: old pale stone, worn in planes, its courses a dark line, moss where it looks up and at its foot. */
        private val STONE_GLSL = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$LAND_LIT_GLSL
$AIR_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vOwn;
vec3 rFace() {
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  return dot(n, cameraPosition - vWorld) < 0.0 ? -n : n;
}
vec3 rStone(vec3 n) {
  vec2 face = abs(n.y) > 0.7 ? vWorld.xz : vec2(vWorld.x - vWorld.z, vWorld.y);
  vec2 worn = vHewn(face * vec2(0.9, 0.55)) + 0.5 * vHewn(face * vec2(2.4, 1.9) + 5.0);
  vec3 stone = vec3(0.50, 0.45, 0.38) * (1.0 + 0.22 * worn.y) * (0.72 + 0.5 * vNoise(face * 0.35 + 3.0));
  // rain has drawn dark streaks down the upright faces
  stone *= mix(1.0, 0.72 + 0.4 * vNoise(vec2(face.x * 2.2, face.y * 0.16)), step(abs(n.y), 0.7));
  float moss = smoothstep(0.5, 0.9, n.y) * 0.75 + 0.7 * exp(-max(vWorld.y, 0.0) * 1.3);
  moss *= smoothstep(0.25, 0.6, vNoise(vWorld.xz * 0.7 + vWorld.y));
  return mix(stone, vec3(0.15, 0.19, 0.08), clamp(moss, 0.0, 1.0));
}"""

        val STONE_FRAGMENT = """
$STONE_GLSL
void main() {
  vec3 n = rFace();
  vec3 stone = rStone(n);
  // the joints between a column's drums and the courses of a wall
  float joint = vCover(1.27 - abs(fract((vWorld.y - 2.0) / 2.6) - 0.5) * 2.6);
  stone *= 1.0 - 0.55 * joint * step(${(STEPS_HIGH + 1.0).toFixed(1)}, vWorld.y) * step(abs(n.y), 0.5);
  vec3 c = vLandLit(vWorld, n, stone, 1.1, 400.0, 420.0);
  // (what is sunk in the meadow: the ground has no depth and would not hide it)
  if (vWorld.y < 0.0) {
    discard;
  }
  gl_FragColor = airOver(vec4(c, 1.0), vClipAt, vWorld);
}"""

        /** A carved block: a frame and a row of lozenges in each other on its long sides, gold in the grooves. */
        val CARVED_FRAGMENT = """
$STONE_GLSL
void main() {
  vec3 n = rFace();
  vec3 c = vLandLit(vWorld, n, rStone(n), 1.1, 400.0, 420.0);
  vec2 p = vOwn.xy;
  vec2 half_ = vec2(${(CARVED_WIDE / 2).toFixed(2)}, ${(CARVED_HIGH / 2).toFixed(2)});
  float frame = abs(max(abs(p.x) - half_.x, abs(p.y) - half_.y) + 0.24);
  float x = mod(p.x + 0.5, 1.0) - 0.5;
  float d = abs(x) + abs(p.y) * 0.72;
  float lozenge = min(abs(d - 0.44), abs(d - 0.20));
  float line = min(frame, max(lozenge, abs(p.x) - 1.5)) - 0.028;
  float groove = vCover(line - 0.03);
  float gold = vCover(line);
  // (worn away in places, as the standing stones' carvings are; the long sides only)
  float worn = smoothstep(0.22, 0.5, vNoise(p * 2.1 + vWorld.x)) * step(${(CARVED_HIGH / 2 - 0.02).toFixed(3)}, abs(vOwn.z));
  c = mix(c, c * 0.35, groove * worn);
  c += vec3(0.85, 0.50, 0.17) * 0.34 * gold * worn;
  if (vWorld.y < 0.0) {
    discard;
  }
  gl_FragColor = airOver(vec4(c, 1.0), vClipAt, vWorld);
}"""

        /** The tree's crown: masses of leaves, each its middle (x across from the trunk, y up) and its half width and height. */
        private val CROWN = listOf(
            listOf(-5.6, 9.4, 3.3, 2.0), listOf(5.4, 10.2, 3.6, 2.1), listOf(-0.6, 11.0, 4.6, 2.6), listOf(-4.0, 12.6, 3.7, 2.2),
            listOf(3.6, 13.4, 3.9, 2.3), listOf(-7.6, 11.4, 2.3, 1.5), listOf(7.8, 12.0, 2.2, 1.4), listOf(-0.8, 15.2, 3.8, 2.1),
            listOf(2.4, 9.0, 2.2, 1.2), listOf(-2.8, 8.6, 1.9, 1.0),
        )

        private val CROWN_GLSL = CROWN
            .mapIndexed { i, mass -> "  crown[$i] = vec4(${mass.joinToString { it.toFixed(2) }});" }
            .joinToString("\n")

        /**
         * The tree on its card: a trunk that forks low, and a crown of masses laid over each other, each with one light
         * side up toward the sun on its left and one in shade, in three tones (the style's level 2: a large thing in few planes).
         */
        val TREE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
${Around.WIND_GLSL}
$AIR_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vOwn;
// how far [p] lies from a limb from [a] to [b], [ra] thick at its foot and [rb] at its end
float tLimb(vec2 p, vec2 a, vec2 b, float ra, float rb) {
  vec2 ab = b - a;
  float h = clamp(dot(p - a, ab) / dot(ab, ab), 0.0, 1.0);
  return length(p - a - ab * h) - mix(ra, rb, h);
}
void main() {
  vec2 p = vec2(vOwn.x, vOwn.y + ${(TREE_HIGH / 2).toFixed(2)});
  // (the wind leans all of it, the more the higher; the crown's masses stir each in its own time)
  p.x += ${TREE_WIND.toFixed(1)} * windSway(0.0, clamp(p.y / ${TREE_HIGH.toFixed(1)}, 0.0, 1.0), uVistaTime, 5.0);
  float bend = 0.35 * (vNoise(p * 0.5) - 0.5);
  vec2 q = p + vec2(bend, 0.0);
  float limb = tLimb(q, vec2(0.0, -0.5), vec2(-0.5, 4.2), 1.15, 0.72);
  limb = min(limb, tLimb(q, vec2(-0.5, 4.0), vec2(-4.6, 9.6), 0.58, 0.22));
  limb = min(limb, tLimb(q, vec2(-0.5, 4.0), vec2(0.4, 11.0), 0.52, 0.2));
  limb = min(limb, tLimb(q, vec2(-0.3, 4.4), vec2(4.6, 10.4), 0.5, 0.2));
  // the roots, spread on the ground
  limb = min(limb, tLimb(q, vec2(0.0, 0.7), vec2(2.4, -0.2), 0.5, 0.15));
  limb = min(limb, tLimb(q, vec2(0.0, 0.8), vec2(-2.6, -0.2), 0.5, 0.15));
  vec3 cool = uSkyLow * 0.8 + uSkyHigh * 0.7 + uVistaMist * 0.25;
  float k = vCover(limb);
  float bark = smoothstep(0.1, 0.7, vNoise(q * vec2(2.4, 0.4)) - 0.25 * q.x);
  vec3 c = mix(vec3(0.20, 0.18, 0.16) * cool, vec3(0.34, 0.25, 0.18) * uLandGlow, bark);
  // (the leaves' ragged edge, the same for all masses)
  float leaf = 1.1 * vNoise(p * 1.7) + 0.75 * vNoise(p * 4.6 + 3.0) - 0.85;
  vec4 crown[${CROWN.size}];
$CROWN_GLSL
  for (int i = 0; i < ${CROWN.size}; i++) {
    vec2 stir = vec2(0.16, 0.07) * sin(uVistaTime * vec2(0.71, 0.93) + float(i) * vec2(1.9, 2.7));
    vec2 o = (p - crown[i].xy + stir) / crown[i].zw;
    float cover = vCover((length(o) - 1.0) * crown[i].w + leaf * 0.7);
    float lit = dot(o, vec2(-0.45, 0.82)) + 0.55 * leaf;
    vec3 leaves = vec3(0.13, 0.17, 0.12) * cool * (0.8 + 0.5 * step(-0.35, lit));
    leaves = mix(leaves, vec3(0.30, 0.25, 0.10) * uLandGlow, 0.9 * smoothstep(0.42, 0.56, lit));
    c = mix(c, leaves, cover);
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
  c = mix(c, vHaze(way, vSun(), t, 400.0), vMisty(t, 420.0));
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
#endif
}"""

        /** The grass where the eye meets a strip: tufts of blades, dark, their tips in the light; swaying slowly. */
        val GRASS_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$AIR_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
// blades standing [wide] m apart at [x], [y] m up, [seed] their row's: how high they reach there over [y]
// (how much of a pixel [pixel] m wide they cover. Not `vCover`: it asks the pixel beside, and at the border of two blades' places
// that is another blade's distance, seen as hairs in the air above the grass)
float gBlades(float x, float y, float wide, float seed, float tall, float pixel) {
  float cell = floor(x / wide);
  float h = vHash(vec2(cell, seed));
  float high = tall * (0.45 + 0.55 * h);
  // (the wind runs over the meadow in waves, a gust now and then; with a blade's own lean never past its place)
  float wind = sin(uVistaTime * 1.1 - x * 0.16 + seed) * (0.6 + 0.4 * sin(uVistaTime * 0.23 - x * 0.03));
  float lean = (vHash(vec2(cell, seed + 4.0)) - 0.5) * 0.3 + 0.08 + 0.18 * wind;
  // (its tip within its own place, or it is cut off there)
  float mid = (cell + 0.5) * wide + lean * wide * 1.2 * (y / high) * (y / high);
  return clamp(0.5 - max(abs(x - mid) - 0.42 * wide * (1.0 - y / high), y - high) / pixel, 0.0, 1.0);
}
void main() {
  float y = vWorld.y;
  float pixel = fwidth(vWorld.x) + 1e-5;
  float clump = smoothstep(0.30, 0.75, vNoise(vec2(vWorld.x * 0.22, vWorld.z)));
  float tall = 0.35 + 1.2 * clump * (0.6 + 0.4 * vNoise(vec2(vWorld.x * 1.1, vWorld.z + 2.0)));
  // (a strip's own number, whole: a hash of the place itself would differ from pixel to pixel by its last bit)
  float strip = floor(vWorld.z + 0.5);
  float k = max(gBlades(vWorld.x, y, 0.22, strip, tall, pixel), gBlades(vWorld.x + 0.09, y, 0.15, strip + 1.0, tall * 0.75, pixel));
  if (k <= 0.0) {
    discard;
  }
  vec3 way = vWorld - cameraPosition;
  float up = clamp(y / tall, 0.0, 1.0);
  vec3 cool = uSkyLow * 0.7 + uSkyHigh * 0.5 + uVistaMist * 0.2;
  vec3 sun = vSun();
  // (under the sun, as the meadow's light)
  float beside = dot(vWorld.xz, vec2(-sun.z, sun.x));
  float under = 0.4 + 0.6 * exp(-beside * beside / 700.0);
  vec3 c = vec3(0.13, 0.16, 0.10) * cool * (0.5 + 0.8 * up) + vec3(0.30, 0.24, 0.10) * uLandGlow * 0.55 * up * up * under;
  c *= airGround(vWorld);
  float t = length(way);
  c = mix(c, vHaze(way, vSun(), t, 400.0), vMisty(t, 420.0));
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
}"""

        /**
         * The fireflies: how many, and between which places over the meadow they keep, in metres (across, up, behind the
         * stage); how far each wanders from its own place at most, a little less up and down. Few,
         * and far back among the ruins: 72 from 6 m behind the fence on were "too close and too many" (the maintainer,
         * 2026-12-30).
         */
        const val FLY_COUNT = 24
        val FLY_ACROSS = -40.0..40.0
        val FLY_UP = 0.8..2.8
        val FLY_BACK = -75.0..-40.0
        const val FLY_WANDER = 2.4
        const val FLY_WANDER_UP = 0.6

        /** A firefly's own place, and a number of its own (0 to 1) its way and its flashes go by. */
        internal class Fly(val x: Double, val y: Double, val z: Double, val own: Double)

        /**
         * The fireflies' places, the same in every show; each in a stretch of the meadow's width of its own, closer
         * together toward the ground, where the grass is.
         */
        internal val FLIES: List<Fly> = List(FLY_COUNT) { i ->
            fun between(range: ClosedFloatingPointRange<Double>, share: Double): Double =
                range.start + (range.endInclusive - range.start) * share

            val low = hash01(i * 5.3 + 2.0)

            Fly(
                x = between(range = FLY_ACROSS, share = (i + hash01(i * 3.7 + 0.4)) / FLY_COUNT),
                y = between(range = FLY_UP, share = low * low),
                z = between(range = FLY_BACK, share = hash01(i * 7.1 + 5.0)),
                own = hash01(i * 11.9 + 9.0),
            )
        }

        /** The fireflies as one geometry: a card of two triangles each, its corners all at its place, `aFly` which corner it is. */
        private fun fliesCards(): BufferGeometry {
            val position = ArrayList<Double>()
            val fly = ArrayList<Double>()

            for (one in FLIES) {
                for ((across, up) in listOf(-1.0 to -1.0, 1.0 to -1.0, 1.0 to 1.0, -1.0 to -1.0, 1.0 to 1.0, -1.0 to 1.0)) {
                    position.addAll(listOf(one.x, one.y, one.z))
                    fly.addAll(listOf(across, up, one.own))
                }
            }

            return Three.addon.createBufferGeometry().also {
                it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
                it.setAttribute("aFly", Three.addon.createFloat32Attribute(fly.toTypedArray(), 3))
            }
        }

        /**
         * A firefly: it wanders slowly round its place and flashes in a time of its own, up quickly and slowly down, dark
         * for most of it (its card shrunk to nothing then, so no pixel is paid for). Its card turned to the eye, and never
         * smaller than a few pixels, so the stadium sees it too.
         */
        private val FLIES_VERTEX = """
attribute vec3 aFly;
uniform float uVistaTime;
uniform vec3 uSkyLow;
varying vec2 vAt;
varying float vLight;
void main() {
  float own = aFly.z * 61.0;
  float t = uVistaTime;
  vec3 at = position;
  at.x += ${FLY_WANDER.toFixed(1)} * (0.7 * sin(t * 0.23 + own) + 0.3 * sin(t * 0.61 + own * 2.3));
  at.y += ${FLY_WANDER_UP.toFixed(1)} * (0.7 * sin(t * 0.37 + own * 1.7) + 0.3 * sin(t * 0.83 + own * 3.1));
  at.z += ${FLY_WANDER.toFixed(1)} * (0.7 * cos(t * 0.19 + own * 1.3) + 0.3 * cos(t * 0.53 + own * 2.9));
  float period = 5.0 + 5.0 * fract(own * 0.77);
  float f = fract(t / period + fract(own * 0.31));
  vLight = smoothstep(0.0, 0.07, f) * (1.0 - smoothstep(0.11, 0.42, f));
  // only in the dark: the sky over the horizon is 0.05 to 0.065 bright by night, at ember and as made, 0.11 at twilight
  vLight *= 1.0 - smoothstep(0.065, 0.095, dot(uSkyLow, vec3(0.3, 0.55, 0.15)));
  vAt = aFly.xy;
  vec4 seen = viewMatrix * vec4(at, 1.0);
  seen.xy += aFly.xy * max(0.28, -seen.z * 0.0055) * step(0.002, vLight);
  gl_Position = projectionMatrix * seen;
}"""

        /** Its light: a small bright middle in a soft halo, yellow green. */
        private val FLIES_FRAGMENT = """
varying vec2 vAt;
varying float vLight;
void main() {
  float d = dot(vAt, vAt);
  float k = max(exp(-d * 26.0) + 0.16 * exp(-d * 5.0) - 0.0012, 0.0) * vLight;
  gl_FragColor = vec4(vec3(0.95, 1.0, 0.32) * 1.5 * k, 0.0);
}"""

        /** The aqueduct on the hills' ring: how high its deck runs, how wide a bay is, from where to where along the ring; metres. */
        private const val AQUEDUCT_DECK = 9.5
        private const val AQUEDUCT_BAY = 5.6

        /** Half a pier's width, in metres: the aqueduct begins and ends with a whole pier, never with half an arch. */
        private const val AQUEDUCT_PIER = 0.85

        private const val AQUEDUCT_FROM = 2 * AQUEDUCT_BAY - AQUEDUCT_PIER
        private const val AQUEDUCT_TO = 16 * AQUEDUCT_BAY + AQUEDUCT_PIER

        /** How wide a tree's place on the slope is, in metres along the ring: a whole number of places in the ring's round. */
        private const val SLOPE_TREE = 2.0 * PI * HILLS_R / 172.0

        /**
         * Levels 3 and 4 where the eye meets their ring: flat shapes, each level paler than the one before, their feet in
         * mist; the tone in each laid unevenly as a wash is, darker along its upper edge.
         */
        val HILLS_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$AIR_GLSL
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vRing;
const float RING = ${HILLS_R.toFixed(1)};
const vec2 MOONWARD = vec2(${MOON_X.toFixed(4)}, ${MOON_Z.toFixed(4)});
// where on the ring [s] m along it lies (s counted from straight behind the stage, to the right)
vec2 aAt(float s) {
  float a = s / RING;
  return RING * vec2(sin(a), -cos(a));
}
// how far round from straight behind the stage: 0 there, 1 behind the audience
float aAside(vec2 xz) { return 0.5 + 0.5 * normalize(xz).y; }
// the slope right behind the ruins: low in the middle, rising to either side
float aSlope(vec2 xz) {
  float side = smoothstep(0.004, 0.10, aAside(xz));
  return 0.5 + 8.0 * side + (1.5 + 6.0 * side) * vFbm(xz * 0.030 + vec2(3.0, 9.0));
}
// two ranges of hills, long and soft, falling toward the middle
float aNear(vec2 xz) { return 2.0 + (6.0 + 13.0 * smoothstep(0.0, 0.14, aAside(xz))) * vFbm(xz * 0.021 + vec2(1.0, 4.0)); }
float aFar(vec2 xz) { return 3.0 + (9.0 + 15.0 * smoothstep(0.0, 0.16, aAside(xz))) * vFbm(xz * 0.015 + vec2(7.0, 1.0)); }
// the trees on the slope at [s] along the ring, [y] high: in groups with gaps between them, a cypress (a slim flame) or
// an umbrella pine (a flat crown on a bare trunk), each on the slope where its place's middle is
float aTrees(float s, float y) {
  float cell = floor(s / ${SLOPE_TREE.toFixed(4)});
  float h = vHash(vec2(cell, 3.0));
  // (a pine's crown is nearly as wide as its place, so it stands in the middle of it)
  float aside = vHash(vec2(cell, 11.0)) - 0.5;
  float mid = (cell + 0.5 + (h < 0.62 ? 0.6 : 0.03) * aside) * ${SLOPE_TREE.toFixed(4)};
  vec2 at = aAt(mid);
  // (none toward the moon: a tree would stand before its disc; a mask, not a way out: vCover asks the pixels beside it)
  bool none = vNoise(vec2(cell * 0.31, 8.0)) < 0.36 || h < 0.12 || aAside(at) < 0.012 || dot(at, MOONWARD) > 0.94 * RING;
  float x = s - mid;
  float tall = 4.5 + 6.5 * vHash(vec2(cell, 7.0));
  float up = y - aSlope(at) + 1.0;
  float ragged = 0.22 * (vNoise(vec2(x, up) * 3.0) - 0.5);
  float t = clamp(up / (tall + 2.0), 0.0, 1.0);
  float cypress = vCover(max(abs(x) - 2.6 * sqrt(t) * (1.0 - t) + ragged, up - tall - 2.0));
  tall *= 0.85;
  float lean = 0.10 * (h - 0.8) * up;
  float trunk = vCover(max(abs(x - lean) - 0.16, up - tall));
  float crown = vCover(length(vec2((x - lean) / 2.3, (up - tall) / (up > tall ? 1.25 : 0.55))) - 1.0 + ragged);
  return none ? 0.0 : (h < 0.62 ? cypress : max(trunk, crown)) * step(0.0, up);
}
// the aqueduct: low, one row of arches, from pier to pier
float aAqueduct(float s, float y) {
  float x = mod(s, ${AQUEDUCT_BAY.toFixed(1)}) - ${(AQUEDUCT_BAY / 2).toFixed(2)};
  float spring = ${(AQUEDUCT_DECK - 3.6).toFixed(1)};
  float arch = (y < spring ? abs(x) : length(vec2(x, y - spring))) - ${(AQUEDUCT_BAY / 2 - AQUEDUCT_PIER).toFixed(2)};
  float there = step(${AQUEDUCT_FROM.toFixed(2)}, s) * step(s, ${AQUEDUCT_TO.toFixed(2)});
  return vCover(y - ${AQUEDUCT_DECK.toFixed(1)}) * (1.0 - vCover(arch)) * there;
}
// one level's tone: [k] how far it has gone into the haze, [under] metres below its edge
vec3 aTone(vec3 haze, float k, float y, float under, float seed) {
  float wash = 0.86 + 0.28 * vFbm(vWorld.xz * 0.035 + vec2(seed, y * 0.12));
  float edge = 1.0 - 0.18 * exp(-max(under, 0.0) * 0.5);
  float foot = exp(-max(y, 0.0) / 4.0);
  vec3 dark = uSkyHigh * 0.75 + uSkyLow * 0.10 + uVistaMist * 0.03;
  return mix(dark, haze, clamp(k + 0.35 * (1.0 - k) * foot, 0.0, 1.0)) * wash * edge;
}
void main() {
  // along the ring in metres from straight behind the stage (where the count starts again lies behind the audience)
  float s = atan(vWorld.x, -vWorld.z) * RING;
  float y = vWorld.y;
  float slope = aSlope(vWorld.xz);
  float near = aNear(vWorld.xz);
  float far_ = aFar(vWorld.xz);
  float kSlope = max(vCover(y - slope), aTrees(s, y));
  float kWater = aAqueduct(s, y);
  float kNear = vCover(y - near);
  float kFar = vCover(y - far_);
  float k = max(max(kSlope, kWater), max(kNear, kFar)) * step(0.0, y);
  if (k <= 0.0) {
    discard;
  }
  vec3 haze = vHaze(vWorld - cameraPosition, vSun(), 900.0, 260.0);
  vec3 c = aTone(haze, 0.74, y, far_ - y, 1.0);
  c = mix(c, aTone(haze, 0.46, y, near - y, 5.0), kNear);
  c = mix(c, aTone(haze, 0.27, y, ${AQUEDUCT_DECK.toFixed(1)} - y, 9.0), kWater);
  c = mix(c, aTone(haze, 0.10, y, slope - y, 13.0), kSlope);
  gl_FragColor = airOver(vec4(c * k, k), vClipAt, vWorld);
}"""
    }
}
