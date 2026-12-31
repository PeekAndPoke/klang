/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.theatre.TheatreTiers
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.ShaderMaterial
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.kraft.addons.threejs.js.Camera
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import org.khronos.webgl.Float32Array
import org.khronos.webgl.set
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * The trees of the dead wood (`?vista=woods`) as geometry in the far scene (KLANG-00516, step 2): each stem and each
 * conifer a card standing where the painting's rings had it, facing the stage's middle, its shader drawing that one
 * tree's silhouette ([VISTA_WOODS_GLSL]'s `vStem` and `vFirCard`); the eyes between them as cards too, placed where
 * [WoodEyes] has them each frame. All in one draw, far to near (a card is drawn over the ones before it, as the
 * painting laid its rings over each other), so the far scene's picture gets the light times the cover the painting
 * gave, and the eyes stay hidden behind the stems nearer than they are. The ground under them is the far scene's pass
 * (`vLand`); the light falling through the wood stands in its air, [LandAir].
 *
 * Until step 2 the painting worked all 22 rings out at every pixel, its program some 1,900 hashes long: on the Mac mini
 * 9 frames a second facing the fence. A card's program holds one tree.
 *
 * Before the ranks, right outside the fence, stand three old dead trees and a fallen trunk, solid and lit by the land
 * ([old], grown by [DeadTree]; 2026-12-29, `ref/style.md`: a land's near level is worked by hand). The great one, right of
 * the drummer, is the land's motif: no stem of the ranks stands in the clearing round it ([clearing]).
 *
 * The wood is a [FarLand] (step 4), the first in the lands' shared shape. Its cards write no depth: the order far to
 * near is the buffer's; they are tested against the depth of what is solid, as every card is ([FarDraw.OVER]).
 *
 * All of it stands in the wind (2026-12-29): the stems and the conifers lean from their feet, the old trees' crowns a
 * little; at the cards' corners only, nothing more at a pixel.
 *
 * **Cost** (the ways are numbered in KLANG-00551; this land's ticket is KLANG-00555):
 * - As drawn: 8 ranks of stems and 14 of conifers lie over each other far to near, see-through and writing no depth,
 *   a stem's card three times as wide as its cell: a pixel behind the stage pays for some 20 cards, most of them
 *   empty there. 2026-12-17, in part (way 9): a stem's card is only as wide as that stem reaches to each side
 *   (CARD_VERTEX), and beside a conifer's crown nothing is worked out (`vFir`). The far ranks as one band: not tried.
 * - 2026-12-17, in: a stem's own numbers (its width, its lean, its three branches: 20 random numbers) are worked
 *   out at its card's corners, not at every pixel (way 4; CARD_VERTEX). The picture is the same to the pixel.
 * - 2026-12-29: the old trees, one draw, made up for by the stems the clearing leaves out: no dearer than before (the
 *   development machine, 1600 by 900, from the front by day).
 * - 2026-12-31: the old trees grown as one piece (KLANG-00577), some 23,000 triangles, about twice as many, in the picture
 *   and in the air's shadows: 15.6 ms a frame before and after (the same machine and size, a bench step each).
 * - 2026-12-17, in: the same for a conifer's own numbers (8 of its 26; the rest change from tier to tier).
 */
internal class Woods(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Woods

    override val pass = VISTA_WOODS_GLSL

    /** The show's time as the lands read it, in seconds. */
    private val time: Uniform<Double> = uniforms.asDynamic()["uVistaTime"].unsafeCast<Uniform<Double>>()

    /** The eyes between the stems, four numbers a pair ([WoodEyes], the shader's `uWoodEyes`), as they are now ([glance]). */
    private val eyes = Float32Array(4 * WoodEyes.PAIRS)

    init {
        uniforms.asDynamic()["uWoodEyes"] = uniform(eyes)
    }

    /** The cards, far to near. */
    val cards: Mesh

    init {
        val all = plan()
        val geometry = Three.addon.createBufferGeometry()

        // two triangles to a card, each corner with all its card's numbers (no index in the bindings: six corners)
        val corner = listOf(0 to 0, 1 to 0, 1 to 1, 0 to 0, 1 to 1, 0 to 1)
        val position = ArrayList<Double>(all.size * 18)
        val foot = ArrayList<Double>(all.size * 24)
        val tree = ArrayList<Double>(all.size * 24)
        val shape = ArrayList<Double>(all.size * 12)

        for (c in all) {
            for ((cx, cy) in corner) {
                position.add(if (cx == 0) c.left else c.right)
                position.add(if (cy == 0) c.bottom else c.top)
                position.add(0.0)
                foot.add(c.x)
                foot.add(c.z)
                foot.add(c.alongX)
                foot.add(c.alongZ)
                tree.add(c.kind.toDouble())
                tree.add(c.rank)
                tree.add(c.id)
                tree.add(c.r)
                shape.add(c.high)
                shape.add(c.cell)
            }
        }

        geometry.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
        geometry.setAttribute("aFoot", Three.addon.createFloat32Attribute(foot.toTypedArray(), 4))
        geometry.setAttribute("aTree", Three.addon.createFloat32Attribute(tree.toTypedArray(), 4))
        geometry.setAttribute("aShape", Three.addon.createFloat32Attribute(shape.toTypedArray(), 2))

        val cardLook = farMaterial(uniforms = uniforms, look = look, vertex = CARD_VERTEX, fragment = CARD_FRAGMENT, draw = FarDraw.OVER)

        cards = Three.addon.createMesh(geometry, cardLook)
        cards.frustumCulled = false
        cards.renderOrder = 1
    }

    /** The old trees, solid: the great one in the clearing behind the stage, the giants at its sides, a fallen trunk. */
    val old: Mesh

    init {
        val geometry = Three.addon.createBufferGeometry()

        val skin = oldTrees()

        geometry.setAttribute("position", Three.addon.createFloat32Attribute(skin.places.toTypedArray(), 3))
        geometry.setAttribute("aBark", Three.addon.createFloat32Attribute(skin.bark.toTypedArray(), 2))
        geometry.setAttribute("aLimbOut", Three.addon.createFloat32Attribute(skin.rounds.toTypedArray(), 3))
        old = Three.addon.createMesh(
            geometry,
            farMaterial(uniforms = uniforms, look = look, vertex = OLD_VERTEX, fragment = OLD_FRAGMENT, draw = FarDraw.SOLID),
        )
        old.frustumCulled = false
    }

    /** The light in the wood's air, with the shadows the trees throw in it. */
    override val air = LandAir(
        uniforms = uniforms,
        look = look,
        place = AIR,
        land = VISTA_WOODS_GLSL,
        casts = listOf(
            old to shadowLook(uniforms = uniforms, vertex = OLD_VERTEX, fragment = OLD_FRAGMENT),
            cards to shadowLook(uniforms = uniforms, vertex = CARD_VERTEX, fragment = CARD_FRAGMENT),
        ),
    )

    override val things = listOf(old, cards)

    override fun ahead(renderer: WebGLRenderer, camera: Camera) {
        glance(t = time.value)
        super.ahead(renderer = renderer, camera = camera)
    }

    /** The eyes where each pair is at [t] seconds of the show's time, and how open. */
    private fun glance(t: Double) {
        for (pair in 0 until WoodEyes.PAIRS) {
            val glance = WoodEyes.at(pair = pair, t = t)

            eyes[4 * pair] = glance.round.toFloat()
            eyes[4 * pair + 1] = glance.high.toFloat()
            eyes[4 * pair + 2] = glance.far.toFloat()
            eyes[4 * pair + 3] = glance.open.toFloat()
        }
    }

    /** A thing of the wood as the air's light sees it: how far toward the light it stands, where it covers ([LandAir]). */
    private fun shadowLook(uniforms: Uniforms, vertex: String, fragment: String): ShaderMaterial =
        farMaterial(uniforms = uniforms, look = look, vertex = vertex, fragment = fragment, draw = FarDraw.SOLID).also {
            it.asDynamic().defines["AIR_SHADE"] = 1
        }

    /**
     * One card: a tree of [kind] ([STEM], [FIR], or a pair of [EYES]), the [id]th of its [rank], whose ring lies [r]
     * m round the stage's middle; its foot at [x], [z], its across along [alongX], [alongZ] (the way its ring turns,
     * so a card faces the stage's middle); how far it reaches across ([left], [right]) and up ([bottom], [top]) from
     * its foot, in metres; a conifer's height [high] and the width of its cell [cell]. A pair of eyes is placed by its
     * shader from [WoodEyes] (its rank is the pair's number); its foot here is only for the order.
     */
    data class Card(
        val kind: Int,
        val rank: Double,
        val id: Double,
        val r: Double,
        val x: Double,
        val z: Double,
        val alongX: Double,
        val alongZ: Double,
        val left: Double,
        val right: Double,
        val bottom: Double,
        val top: Double,
        val high: Double = 0.0,
        val cell: Double = 0.0,
    )

    companion object {
        /**
         * The Dead Woods. The light was at 0.20 until the maintainer, 2026-12-30 ("the "sun" stands too high"); now over the
         * land's own glow, seen between the trees.
         */
        val AIR = AirPlace(
            slope = 0.08,
            wide = 95.0,
            top = 42.0,
            front = -11.0,
            back = -125.0,
            shadeX = 100.0,
            shadeFoot = -13.0,
            shadeTop = 43.0,
            texel = 0.09765625,
            from = 700.0,
            near = 0.7,
            // the wood goes on far behind the trees drawn here, denser and denser: the light comes through its gaps only
            gaps = """
  vec2 sway = across + vec2(0.10 * uVistaTime, 0.0);
  float gap = 0.62 * vNoise(sway / vec2(2.8, 7.0) + 40.0) + 0.38 * vNoise(sway / vec2(1.1, 2.6) + 90.0);
  gaps = smoothstep(0.44, 0.66, gap);""",
            // patches of light near by (gone by 75 m, where they grow thin and grainy), none on the theatre's floor nor
            // right at its edge, where the two grounds are one
            ground = """
    float near = smoothstep(75.0, 40.0, length(p.xz)) * smoothstep(1.0, 8.0, vPastFloor(p.xz, 2.0));
    k = near > 0.0 ? mix(1.0, mix(0.70, 1.15, airLit(p)), near) : 1.0;""",
            // banks as high as a house that drift along the wood; it begins behind the fence and has no edge anywhere
            thick = """
  vec2 q = vec2(p.x + 0.55 * uVistaTime + 0.7 * p.y, p.z + 1.3 * p.y);
  float big = vNoise(q / 21.0);
  float small = vNoise(vec2(q.x + 0.3 * uVistaTime, q.y - 0.12 * uVistaTime) / 7.0 + 31.0);
  float bank = smoothstep(0.40, 0.70, 0.66 * big + 0.34 * small) * exp(-p.y / 8.0) * mix(0.45, 1.0, smoothstep(0.0, 2.0, p.y));
  float in_ = smoothstep(14.0, 26.0, length(p.xz)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 30.0, abs(p.x));
  in_ *= smoothstep(AIR_LOW.z, AIR_LOW.z + 30.0, p.z) * smoothstep(AIR_HIGH.y, AIR_HIGH.y - 14.0, p.y);
  thick = in_ * (0.0042 * exp(-p.y / 26.0) + 0.016 * bank);""",
            light = """
  light = uLandGlow * vec3(3.1, 3.1, 3.0) + uSunGlow;
  mist = vFog();
  mixed = 0.28;
  shade = mist * 0.22;""",
        )

        /** What the wood's things read the air with ([LandAir.glsl]). */
        private val AIR_GLSL = LandAir.glsl(AIR)

        const val STEM = 0
        const val FIR = 1
        const val EYES = 2

        /** The stems' ranks (22 m, then each 1.6 times as far: [WoodEyes.stemRank]) and the conifers' (90 m times 1.21). */
        const val STEM_RANKS = 8
        const val FIR_RANKS = 14

        /** How wide a stem's cell is round its ring, in metres: one stem in most. */
        const val STEM_CELL = 3.5

        /**
         * How far a stem reaches to either side of its foot, in metres: its flared foot, its longest bough, and its
         * lean up its height (times it); how high it shows at most, in metres plus a share of its ring's radius (its
         * top's fade, `vStem`).
         */
        private const val STEM_REACH = 4.6
        private const val STEM_LEAN = 0.03
        private const val STEM_TOP = 25.0
        private const val STEM_TOP_FAR = 0.04

        /**
         * The clearing behind the stage, where the great tree stands: no stem within this many radians either way of
         * its middle ([CLEARING_AT]) near the fence, fewer and fewer kept away from [CLEARING_FROM] m out to
         * [CLEARING_TO], where the wood closes behind it.
         */
        const val CLEARING = 0.50

        /** Where the clearing's middle lies, in radians to the right of straight behind the stage: toward the great tree. */
        const val CLEARING_AT = 0.10
        const val CLEARING_FROM = 60.0
        const val CLEARING_TO = 200.0

        /** How far round either way the clearing reaches [r] m out, in radians. */
        fun clearing(r: Double): Double = CLEARING * (1.0 - smoothstep(edge0 = CLEARING_FROM, edge1 = CLEARING_TO, x = r))

        /** An old tree and where it stands (x, z): the great one to the right of the light, a giant at either side. */
        class Stands(val tree: DeadTree.Tree, val x: Double, val z: Double)

        val OLD = listOf(
            Stands(
                tree = DeadTree.Tree(
                    seed = 11, trunk = 9.5, thick = 2.0, lean = 2.6, boughs = 5, low = 0.52, first = -1.0, reach = 13.0, forks = 2,
                    roots = 11, spread = 10.5,
                ),
                x = 9.0, z = -38.0,
            ),
            Stands(
                tree = DeadTree.Tree(
                    seed = 4, trunk = 20.0, thick = 2.1, lean = 1.6, boughs = 4, low = 0.62, first = 1.0, reach = 8.5, forks = 1,
                    roots = 9, spread = 9.5,
                ),
                x = -25.5, z = -23.0,
            ),
            Stands(
                tree = DeadTree.Tree(
                    seed = 9, trunk = 22.0, thick = 1.9, lean = -1.8, boughs = 4, low = 0.58, first = -1.0, reach = 8.5, forks = 1,
                    roots = 9, spread = 9.0,
                ),
                x = 27.5, z = -25.0,
            ),
        )

        /** All old trees' skin where they stand, and the trunk that fell before them, broken in two. */
        private fun oldTrees(): DeadTree.Skin {
            fun DeadTree.Branch.movedTo(stands: Stands) = copy(
                knots = knots.map { it.copy(at = it.at + DeadTree.At(x = stands.x, y = 0.0, z = stands.z)) },
            )

            fun lies(x0: Double, z0: Double, x1: Double, z1: Double, thick: Double, thin: Double, high: Double): DeadTree.Branch {
                val from = DeadTree.At(x = x0, y = thick * 0.7 + high, z = z0)
                val to = DeadTree.At(x = x1, y = thin * 0.7, z = z1)

                return DeadTree.Branch(
                    knots = List(LOG_PIECES + 1) { i ->
                        val t = i.toDouble() / LOG_PIECES

                        DeadTree.Knot(at = from + (to - from) * t, thick = thick + (thin - thick) * t)
                    },
                    sides = 11, snapped = true,
                )
            }

            val trees = OLD.map { stands -> DeadTree.mesh(DeadTree.grow(stands.tree).map { it.movedTo(stands) }) }
            val logs = DeadTree.mesh(
                listOf(
                    lies(x0 = -19.0, z0 = -20.0, x1 = -12.6, z1 = -18.6, thick = 1.05, thin = 0.9, high = 0.5),
                    lies(x0 = -12.2, z0 = -18.9, x1 = -5.5, z1 = -20.6, thick = 0.85, thin = 0.5, high = 0.1),
                    lies(x0 = -9.5, z0 = -19.4, x1 = -8.2, z1 = -17.4, thick = 0.24, thin = 0.06, high = 1.0),
                    lies(x0 = 15.0, z0 = -19.0, x1 = 20.5, z1 = -21.0, thick = 0.34, thin = 0.7, high = 0.0),
                ),
            )

            val all = trees + logs

            return DeadTree.Skin(
                places = all.flatMap { it.places }, bark = all.flatMap { it.bark }, rounds = all.flatMap { it.rounds },
            )
        }

        /** The pieces a fallen trunk is made of. */
        private const val LOG_PIECES = 4

        /** How far round from straight behind the stage the stems stand, in radians: on the plateau, and beyond it. */
        const val STEMS_INSIDE = 1.1

        /**
         * How much of the wood is conifers at [ang] radians round the stage's middle from straight behind the
         * drummer: none toward the stage, all behind the audience, mixed at the sides.
         */
        fun firShare(ang: Double): Double = smoothstep(edge0 = 1.1, edge1 = 1.9, x = abs(ang))

        /**
         * Every card of the wood, far to near: the stems' ranks and the conifers' where the painting stood them, and
         * the eyes at their own distance among them ([WoodEyes.FAR]: each pair hidden by the stems nearer than it).
         */
        fun plan(): List<Card> {
            val all = mutableListOf<Card>()

            for (i in 0 until STEM_RANKS) {
                all += stems(rank = i)
            }

            for (j in 0 until FIR_RANKS) {
                all += firs(rank = j)
            }

            WoodEyes.FAR.forEachIndexed { pair, far ->
                all += Card(
                    kind = EYES, rank = pair.toDouble(), id = 0.0, r = far, x = 0.0, z = -far, alongX = 1.0, alongZ = 0.0,
                    left = -EYE_REACH, right = EYE_REACH, bottom = -EYE_HIGH, top = EYE_HIGH,
                )
            }

            // far to near; a stable sort, so a ring keeps its own order
            return all.sortedByDescending { it.r }
        }

        /**
         * The dead stems of rank [rank]: one in most cells of some 3.5 m round the ring, toward the stage (within 1.1
         * radians on the plateau, where the ring runs through the theatre), giving way to conifers at the sides.
         */
        private fun stems(rank: Int): List<Card> {
            val r = WoodEyes.stemRank(rank)
            val i = rank.toDouble()
            val n = floor(2 * PI * r / STEM_CELL)
            val step = 2 * PI / n
            val top = STEM_TOP + STEM_TOP_FAR * r
            val reach = STEM_REACH + STEM_LEAN * top
            val inside = r <= PLATEAU

            return (0 until n.toInt()).mapNotNull { cell ->
                val id = cell.toDouble()
                val middle = wrapped((id + 0.5) * step)
                val there = VistaNoise.hash(x = id, y = i) >= 0.2 &&
                    VistaNoise.hash(x = id, y = i + 80.0) >= firShare(middle) &&
                    !(inside && abs(middle) >= STEMS_INSIDE) &&
                    abs(middle - CLEARING_AT) >= clearing(r)

                if (!there) {
                    return@mapNotNull null
                }

                // measured from straight behind the drummer, to the right: the foot at (r sin, -r cos)
                val at = (id + 0.2 + 0.6 * VistaNoise.hash(x = id, y = i + 9.0)) * step

                Card(
                    kind = STEM, rank = i, id = id, r = r,
                    x = r * sin(at), z = -r * cos(at), alongX = cos(at), alongZ = sin(at),
                    left = -reach, right = reach, bottom = 0.0, top = top,
                )
            }
        }

        /**
         * The conifers of rank [rank], [high] m tall or so, close together so a row reads as a row: behind the
         * audience and mixing in at the sides ([firShare]), none on a path into the wood, where a stair that runs all
         * the way down leaves the theatre ([FOREST_PATH], as wide in metres, wider by the crown's reach).
         */
        private fun firs(rank: Int): List<Card> {
            val j = rank.toDouble()
            val r = 90.0 * 1.21.pow(rank)
            val high = 22.0 + 5.5 * rank
            val cellM = high * 0.24
            val n = floor(2 * PI * r / cellM)
            val step = 2 * PI / n

            return (0 until n.toInt()).mapNotNull { cell ->
                val id = cell.toDouble()
                // measured from straight behind the audience
                val middle = wrapped((id + 0.5) * step)
                val at = (id + 0.1 + 0.8 * VistaNoise.hash(x = id, y = j + 91.0)) * step
                val h = high * (0.75 + 0.5 * VistaNoise.hash(x = id, y = j + 92.0))
                val theta = atan2(-sin(at), cos(at))
                val onPath = TheatreTiers.lowerStairs.any { r * abs(theta - it) < FOREST_PATH + 0.1 * h }
                val there = VistaNoise.hash(x = id, y = j + 90.0) >= 0.05 &&
                    VistaNoise.hash(x = id, y = j + 95.0) <= firShare(PI - abs(middle)) &&
                    !onPath

                if (!there) {
                    return@mapNotNull null
                }

                // the crown kept within its cell's neighbours (`vFir`), a slight lean, a margin of a pixel or so at its distance
                val reach = min(h * 0.3, cellM * 0.75) + 0.02 * h + 0.2 + 0.002 * r

                // the foot at (-r sin, r cos); across the way the angle grows
                Card(
                    kind = FIR, rank = j, id = id, r = r,
                    x = -r * sin(at), z = r * cos(at), alongX = -cos(at), alongZ = -sin(at),
                    left = -reach, right = reach, bottom = 0.0, top = h * 1.12, high = h, cell = cellM,
                )
            }
        }

        /**
         * How far a tree's top leans in the wind, in the wind's own leans ([Around.WIND]): a dead stem's, a conifer's
         * for each metre it is high, and the old trees' crowns'. The maintainer, 2026-12-29: "some trees moving in the
         * wind might already do the trick".
         */
        const val STEM_WIND = 2.4
        const val FIR_WIND = 0.075
        const val OLD_WIND = 1.5

        /** How high the great old tree's crown reaches, in metres: the old trees' lean grows up to a little above it. */
        private const val OLD_HIGH = 24.0

        /** How far a pair of eyes' card reaches to either side of its middle, and up and down, in metres. */
        private const val EYE_REACH = 0.35
        private const val EYE_HIGH = 0.15

        /** [a] radians, brought into -pi to pi. */
        private fun wrapped(a: Double): Double = if (a > PI) a - 2 * PI else a

        private fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
            val t = max(0.0, min(1.0, (x - edge0) / (edge1 - edge0)))

            return t * t * (3 - 2 * t)
        }

        /**
         * The cards' corners: a tree's card stands at its foot, across along its ring; a pair of eyes at its place now
         * ([WoodEyes] through `uWoodEyes`), folded away while it is not there. Their depth the far camera's own (2 m
         * to 50 km, [FarScene.farDepth]): tested against a solid thing's, as every card's.
         */
        val CARD_VERTEX = """
$NOISE_GLSL
uniform float uVistaTime;
uniform vec4 uWoodEyes[${WoodEyes.PAIRS}];
attribute vec4 aFoot;
attribute vec4 aTree;
attribute vec2 aShape;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vCardOn;
varying vec4 vCardTree;
varying vec2 vCardShape;
flat varying vec2 vStemSize;
flat varying vec4 vBough0;
flat varying vec4 vBough1;
flat varying vec4 vBough2;
flat varying vec3 vBoughThick;
flat varying vec4 vFirCrown;
flat varying vec4 vFirTrunk;

${Around.WIND_GLSL}

// a stem's branch [fb] (0 to 2): to which side it grows (0: none), from how high, how steeply it rises (from some 20
// to 55 degrees), how long; each its own (the maintainer, 2026-12-12: "individual for each tree ... slight
// differences in angles"); and [thick] it is
vec4 stemBough(float id, float i, float fb, out float thick) {
  float side = vHash(vec2(id, i + 20.0 + fb)) < 0.5 ? -1.0 : 1.0;
  float from = 4.0 + fb * 6.0 + 4.0 * vHash(vec2(id, i + 30.0 + fb));
  float rise = 0.35 + 1.05 * vHash(vec2(id, i + 50.0 + fb));
  float long_ = (2.6 - fb * 0.5) * (0.6 + 0.7 * vHash(vec2(id, i + 60.0 + fb)));
  thick = 0.05 + 0.05 * vHash(vec2(id, i + 70.0 + fb));
  return vec4(vHash(vec2(id, i + 40.0 + fb)) <= 0.55 ? 0.0 : side, from, rise, long_);
}

void main() {
  // (a stem's own numbers, the same at every pixel of its card: worked out here, at its six corners, where till
  // 2026-12-17 every pixel of the card drew 20 random numbers for them; KLANG-00551, way 4)
  vStemSize = vec2(0.0);
  vBough0 = vec4(0.0);
  vBough1 = vec4(0.0);
  vBough2 = vec4(0.0);
  vBoughThick = vec3(0.0);
  vFirCrown = vec4(0.0);
  vFirTrunk = vec4(0.0);
  float across = position.x;
  if (aTree.x > 0.5 && aTree.x < 1.5) {
    // (a conifer's own numbers, as the stems': which kind it is (a slender spruce with drooping tiers, a broader fir
    // with level ones, or an old one, sparse, its top often broken off), how wide, how many tiers, how they droop,
    // its lean; from where to where its crown reaches, whether it is old, its tone)
    vec2 id = vec2(aTree.z, aTree.y * 13.0 + 100.0);
    float h = aShape.x;
    float kind = vHash(id);
    float spruce = step(kind, 0.5);
    float old = step(0.75, kind);
    float fir = 1.0 - spruce - old;
    float slender = spruce * mix(0.28, 0.36, vHash(id + 1.3)) + fir * mix(0.38, 0.48, vHash(id + 1.3))
      + old * mix(0.3, 0.42, vHash(id + 1.3));
    float tiers = old > 0.5 ? 5.0 + floor(4.0 * vHash(id + 2.1)) : 7.0 + floor(5.0 * vHash(id + 2.1));
    float droop = spruce * mix(0.25, 0.6, vHash(id + 3.7)) + fir * mix(-0.1, 0.15, vHash(id + 3.7))
      + old * mix(0.3, 0.7, vHash(id + 3.7));
    // symmetric by tendency, as the painter's: a slight lean, each tier nearly the same to either side
    float tilt = (vHash(id + 4.9) - 0.5) * 0.03;
    float foot = old > 0.5 ? mix(0.12, 0.25, vHash(id + 5.3)) : mix(0.04, 0.14, vHash(id + 5.3));
    float broken = old * step(0.4, vHash(id + 6.1));
    vFirCrown = vec4(h * slender, tiers, droop, tilt);
    vFirTrunk = vec4(h * foot, h * (1.0 - 0.12 * broken), old, vHash(vec2(aTree.z, aTree.y + 97.0)));
  }
  if (aTree.x < 0.5) {
    vStemSize = vec2(0.2 + 0.4 * vHash(vec2(aTree.z, aTree.y + 3.0)), (vHash(vec2(aTree.z, aTree.y + 6.0)) - 0.5) * 0.06);
    vBough0 = stemBough(aTree.z, aTree.y, 0.0, vBoughThick.x);
    vBough1 = stemBough(aTree.z, aTree.y, 1.0, vBoughThick.y);
    vBough2 = stemBough(aTree.z, aTree.y, 2.0, vBoughThick.z);
    // (its card only as wide as it reaches to that side: the stem itself, its longest branch there, its lean up to
    // its top, and a pixel or so; a card stood ${STEM_REACH.toFixed(1)} m and more to either side for every stem,
    // most of it empty; KLANG-00551, way 9)
    float side = sign(position.x);
    float reach = vStemSize.x * 1.6;
    reach = max(reach, vBough0.x * side > 0.5 ? vBough0.w : 0.0);
    reach = max(reach, vBough1.x * side > 0.5 ? vBough1.w : 0.0);
    reach = max(reach, vBough2.x * side > 0.5 ? vBough2.w : 0.0);
    float top = ${STEM_TOP.toFixed(1)} + ${STEM_TOP_FAR.toFixed(3)} * aTree.w;
    reach += max(vStemSize.y * side * top, 0.0) + 0.3 + 0.004 * aTree.w;
    across = side * min(abs(position.x), reach);
  }
  vec2 foot = aFoot.xy;
  vec2 along = aFoot.zw;
  float up = 0.0;
  if (aTree.x > 1.5) {
    vec4 w = uWoodEyes[int(aTree.y + 0.5)];
    foot = vec2(sin(w.x), -cos(w.x)) * w.z;
    along = vec2(cos(w.x), sin(w.x));
    up = w.y;
    if (w.w <= 0.0) {
      gl_Position = vec4(0.0, 0.0, 2.0, 1.0);
      return;
    }
  }
  // the tree in the wind: its card leans over its foot, so all of it leans with the one lean of its top (the same to
  // either side), a crown's neighbours together and the ranks each in their own time
  float lean = 0.0;
  if (aTree.x < 1.5) {
    float round_ = atan(aFoot.x, -aFoot.y) * aTree.w;
    float far = aTree.x < 0.5 ? ${STEM_WIND.toFixed(2)} : ${FIR_WIND.toFixed(3)} * position.y;
    lean = position.y > 0.0 ? far * windSway(round_, 1.0, uVistaTime, aTree.y * 1.7 + aTree.x) : 0.0;
  }
  vWorld = vec3(foot.x + along.x * (across + lean), up + position.y, foot.y + along.y * (across + lean));
  vCardOn = vec2(across, position.y);
  vCardTree = aTree;
  vCardShape = aShape;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        val CARD_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_WOODS_GLSL
$AIR_GLSL
uniform vec4 uWoodEyes[${WoodEyes.PAIRS}];
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec2 vCardOn;
varying vec4 vCardTree;
varying vec2 vCardShape;
flat varying vec2 vStemSize;
flat varying vec4 vBough0;
flat varying vec4 vBough1;
flat varying vec4 vBough2;
flat varying vec3 vBoughThick;
flat varying vec4 vFirCrown;
flat varying vec4 vFirTrunk;
void main() {
  float px = fwidth(vCardOn.y);
  vec4 c;
  if (vCardTree.x < 0.5) {
    c = vStem(vWorld, vCardOn.x, vCardOn.y, px, vCardTree.y, vCardTree.w, vStemSize, vBough0, vBough1, vBough2, vBoughThick);
  } else if (vCardTree.x < 1.5) {
    c = vFirCard(
      vWorld, vCardOn.x, vCardOn.y, px, vCardTree.z, vCardTree.y, vCardTree.w, vCardShape.x, vCardShape.y, vFirCrown, vFirTrunk
    );
  } else {
    // a pair of eyes low between the stems, each blinking now and then on its own; dim, a deep amber, each pair
    // glowing up and sinking back slowly on its own, at times hardly there (the maintainer, 2026-12-13: "too bright
    // ... they need to appear a bit more 'hidden' / mysterious")
    float fp = vCardTree.y;
    vec4 w = uWoodEyes[int(fp + 0.5)];
    float shine = smoothstep(0.11, 0.02, length(vCardOn - vec2(-0.2, 0.0))) + smoothstep(0.11, 0.02, length(vCardOn - vec2(0.2, 0.0)));
    shine *= w.w * step(0.04, fract(uVistaTime * (0.11 + 0.017 * fp) + 0.37 * fp));
    float glows = 0.25 + 0.75 * smoothstep(-0.4, 1.0, sin(uVistaTime * (0.21 + 0.05 * fp) + 2.3 * fp));
    // light added to what lies behind, which keeps its cover: no cover of its own (laid over, its dark core showed
    // as a dot on the lit ground by day)
    c = vec4(vec3(0.9, 0.5 - 0.05 * fp, 0.1) * shine * 0.55 * glows, 0.0);
  }
#ifdef AIR_SHADE
  if (c.a < 0.5) {
    discard;
  }
  gl_FragColor = vec4(dot(vWorld, AIR_TO), 0.0, 0.0, 1.0);
#else
  if (vCardTree.x < 0.5 && c.a > 0.0 && vCardOn.y < 2.5) {
    // (a stem's foot is the ground's colour: the light on the ground there falls on it too)
    c.rgb *= mix(1.0, airGround(vec3(vWorld.x, 0.0, vWorld.z)), smoothstep(2.5, 0.0, vCardOn.y));
  }
  gl_FragColor = c.a > 0.0 || vCardTree.x > 1.5 ? airOver(c, vClipAt, vWorld) : c;
#endif
}"""

        /** The old trees' corners: the crowns lean in the wind, the trunks and the roots stand. */
        private val OLD_VERTEX = """
uniform float uVistaTime;
attribute vec2 aBark;
attribute vec3 aLimbOut;
varying vec2 vBark;
varying vec3 vLimbOut;
varying vec3 vWorld;
varying vec3 vClipAt;
${Around.WIND_GLSL}
void main() {
  vec3 p = (modelMatrix * vec4(position, 1.0)).xyz;
  float up = clamp(p.y / ${OLD_HIGH.toFixed(1)}, 0.0, 1.2);
  p.x += ${OLD_WIND.toFixed(2)} * windSway(p.x, up, uVistaTime, 0.6);
  p.y += ${(OLD_WIND * 0.35).toFixed(2)} * windSway(p.x * 2.0, up, uVistaTime, 2.9);
  vWorld = p;
  vBark = aBark;
  vLimbOut = aLimbOut;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

        /**
         * The old trees' wood: grey bark in long planes, moss where it looks up and on the roots; lit from behind the
         * stage as all solid things are, so they stand dark before the light with one bright side toward the middle.
         */
        val OLD_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$AIR_GLSL
$LAND_LIT_GLSL
varying vec2 vBark;
varying vec3 vLimbOut;
varying vec3 vWorld;
varying vec3 vClipAt;
void main() {
  vec3 dx = dFdx(vWorld);
  vec3 dy = dFdy(vWorld);
  vec3 n = normalize(cross(dx, dy));
  if (dot(n, cameraPosition - vWorld) < 0.0) {
    n = -n;
  }
  // hewn in planes, but round as a whole: half the light goes by the face, half by the branch (by the face alone the light
  // stopped at some faces and not at their neighbours, a chequered trunk)
  n = normalize(n + 1.1 * vLimbOut);
  // the way round the branch at this pixel: where the bark's way along it stands still
  vec3 round_ = dx * dFdy(vBark.y) - dy * dFdx(vBark.y);
  round_ /= max(length(round_), 1e-6);
  vec2 bark = vHewn(vBark * vec2(2.6, 0.32)) + 0.6 * vHewn(vBark * vec2(6.5, 0.9) + 7.0);
  n = normalize(n + 0.32 * bark.x * round_ + vec3(0.0, 0.10 * bark.y, 0.0));
  vec3 wood = vec3(0.27, 0.19, 0.145) * (1.0 + 0.30 * bark.x) * (0.75 + 0.5 * vNoise(vBark * vec2(0.9, 0.25)));
  float moss = smoothstep(0.25, 0.8, n.y) + 0.9 * exp(-max(vWorld.y, 0.0) * 0.55);
  moss *= smoothstep(0.35, 0.65, vNoise(vWorld.xz * 0.8 + vWorld.y * 0.35));
  wood = mix(wood, vec3(0.16, 0.16, 0.055), clamp(moss, 0.0, 1.0) * 0.8);
  vec3 c = vLandLit(vWorld, n, wood, 0.95, 300.0, 520.0);
  // the feet into the mist on the ground
  c = mix(c, vHaze(vWorld - cameraPosition, vSun(), 60.0, 260.0), 0.18 * exp(-max(vWorld.y, 0.0) * 0.8));
  // (what is sunk in the ground: the ground has no depth and would not hide it)
  if (vWorld.y < 0.0) {
    discard;
  }
#ifdef AIR_SHADE
  gl_FragColor = vec4(dot(vWorld, AIR_TO), 0.0, 0.0, 1.0);
#else
  gl_FragColor = airOver(vec4(c, 1.0), vClipAt, vWorld);
#endif
}"""
    }
}
