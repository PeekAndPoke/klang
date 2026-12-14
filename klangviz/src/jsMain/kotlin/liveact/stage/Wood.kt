/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.theatre.TheatreTiers
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.BlendFactor
import io.peekandpoke.klang.workshop.threejs.Blending
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.forceSinglePass
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.toneMapped
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.utils.jsObject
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
 * The trees of the dead wood (`?vista=forest`) as geometry in the far scene (KLANG-00516, step 2): each stem and each
 * conifer a card standing where the painting's rings had it, facing the stage's middle, its shader drawing that one
 * tree's silhouette ([VISTA_GLSL]'s `vStem` and `vFirCard`); the eyes between them as cards too, placed where
 * [WoodEyes] has them each frame. All in one draw, far to near (a card is drawn over the ones before it, as the
 * painting laid its rings over each other), so the far scene's picture gets the light times the cover the painting
 * gave, and the eyes stay hidden behind the stems nearer than they are. The ground under them is the far scene's pass
 * (`vForestLand`); the shafts of light falling through the wood are [shafts], drawn last over everything, as before.
 *
 * Until step 2 the painting worked all 22 rings out at every pixel, its program some 1,900 hashes long: on the Mac mini
 * 9 frames a second facing the fence. A card's program holds one tree.
 *
 * The cards are drawn without depth: the far scene has none, and the order is the buffer's. Their depth is set so that
 * only what lies behind the eye is cut, never what is far ([CARD_VERTEX]): the stage's camera ends at 110 m.
 */
internal class Wood(uniforms: Uniforms) {

    /** The cards, far to near. */
    val cards: Mesh

    /** The shafts of light behind the drummer, slanting through the wood into the fog: the last thing drawn. */
    val shafts: Mesh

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

        val cardLook = material(uniforms = uniforms, vertex = CARD_VERTEX, fragment = CARD_FRAGMENT, adds = false)

        cards = Three.addon.createMesh(geometry, cardLook)
        cards.frustumCulled = false
        cards.renderOrder = 1

        // the part of the ring at SHAFT_R the shafts can fall in (three.js's turn starts toward +z, behind the drummer
        // is -z), from a little below the ground up out of every camera's sight
        val ring = Three.addon.createCylinderGeometry(
            radiusTop = SHAFT_R,
            radiusBottom = SHAFT_R,
            height = SHAFT_TOP - SHAFT_FOOT,
            radialSegments = 48,
            heightSegments = 1,
            openEnded = true,
            thetaStart = PI - SHAFT_ROUND,
            thetaLength = 2 * SHAFT_ROUND,
        )

        val shaftLook = material(uniforms = uniforms, vertex = SHAFT_VERTEX, fragment = SHAFT_FRAGMENT, adds = true)

        shafts = Three.addon.createMesh(ring, shaftLook)
        shafts.position.y = (SHAFT_TOP + SHAFT_FOOT) / 2
        shafts.frustumCulled = false
        shafts.renderOrder = 2
    }

    /** Whether the wood is drawn: only in the forest's far scene. */
    fun show(shown: Boolean) {
        cards.visible = shown
        shafts.visible = shown
    }

    /**
     * A material for the far scene's picture, which holds light times cover and the cover: a card's is laid over what
     * is drawn ([adds] false: premultiplied), the shafts' light added to it, their cover the larger of the two.
     */
    private fun material(uniforms: Uniforms, vertex: String, fragment: String, adds: Boolean) =
        Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
            this.uniforms = uniforms
            this.asDynamic()["defines"] = jsObject<dynamic> { this["VISTA"] = VistaLook.Forest.kind }
            vertexShader = vertex
            fragmentShader = fragment
            transparent = true
            depthWrite = false
            depthTest = false
            side = MaterialSide.DoubleSide
            blending = Blending.CustomBlending
            blendSrc = BlendFactor.OneFactor
            blendDst = if (adds) BlendFactor.OneFactor else BlendFactor.OneMinusSrcAlphaFactor
            asDynamic().blendSrcAlpha = BlendFactor.OneFactor
            asDynamic().blendDstAlpha = if (adds) BlendFactor.OneFactor else BlendFactor.OneMinusSrcAlphaFactor
            if (adds) {
                // the cover the larger of the two, as the painting had it
                asDynamic().blendEquationAlpha = MAX_EQUATION
            }
        }).also {
            it.toneMapped = false
            // both faces in one pass: three.js draws a two-sided see-through thing as two (backs, then fronts), which
            // would break the order far to near and make two programs of each
            it.forceSinglePass = true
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

        /** How far round from straight behind the stage the stems stand, in radians: on the plateau, and beyond it. */
        const val STEMS_INSIDE = 1.1

        /** The shafts' ring, how far round they fall either way (radians), from and to what height (metres). */
        const val SHAFT_R = 60.0
        const val SHAFT_ROUND = 0.7
        const val SHAFT_FOOT = -2.0
        const val SHAFT_TOP = 400.0

        /** The painting's random number for [id] and [n] (`vHash(vec2(id, n))`), the same law in doubles. */
        fun hash(id: Double, n: Double): Double {
            val v = sin(id * 127.1 + n * 311.7) * 43758.5453

            return v - floor(v)
        }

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
                val there = hash(id = id, n = i) >= 0.2 && hash(id = id, n = i + 80.0) >= firShare(middle) &&
                    !(inside && abs(middle) >= STEMS_INSIDE)

                if (!there) {
                    return@mapNotNull null
                }

                // measured from straight behind the drummer, to the right: the foot at (r sin, -r cos)
                val at = (id + 0.2 + 0.6 * hash(id = id, n = i + 9.0)) * step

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
                val at = (id + 0.1 + 0.8 * hash(id = id, n = j + 91.0)) * step
                val h = high * (0.75 + 0.5 * hash(id = id, n = j + 92.0))
                val theta = atan2(-sin(at), cos(at))
                val onPath = TheatreTiers.lowerStairs.any { r * abs(theta - it) < FOREST_PATH + 0.1 * h }
                val there = hash(id = id, n = j + 90.0) >= 0.05 && hash(id = id, n = j + 95.0) <= firShare(PI - abs(middle)) &&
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

        /** three.js's `MaxEquation`. */
        private const val MAX_EQUATION = 104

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
         * ([WoodEyes] through `uWoodEyes`), folded away while it is not there. The depth is not the camera's: only
         * what lies behind the eye is cut (w under some 5 cm), nothing for being far.
         */
        val CARD_VERTEX = """
uniform vec4 uWoodEyes[${WoodEyes.PAIRS}];
attribute vec4 aFoot;
attribute vec4 aTree;
attribute vec2 aShape;
varying vec3 vWorld;
varying vec2 vCardOn;
varying vec4 vCardTree;
varying vec2 vCardShape;
void main() {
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
  vWorld = vec3(foot.x + along.x * position.x, up + position.y, foot.y + along.y * position.x);
  vCardOn = position.xy;
  vCardTree = aTree;
  vCardShape = aShape;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  gl_Position.z = 0.9 * gl_Position.w - 0.1;
}"""

        val CARD_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
varying vec3 vWorld;
varying vec2 vCardOn;
varying vec4 vCardTree;
varying vec2 vCardShape;
void main() {
  float px = fwidth(vCardOn.y);
  vec4 c;
  if (vCardTree.x < 0.5) {
    c = vStem(vWorld, vCardOn.x, vCardOn.y, px, vCardTree.z, vCardTree.y, vCardTree.w);
  } else if (vCardTree.x < 1.5) {
    c = vFirCard(vWorld, vCardOn.x, vCardOn.y, px, vCardTree.z, vCardTree.y, vCardTree.w, vCardShape.x, vCardShape.y);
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
  gl_FragColor = c;
}"""

        val SHAFT_VERTEX = """
varying vec3 vWorld;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  gl_Position.z = 0.9 * gl_Position.w - 0.1;
}"""

        /**
         * The shafts behind the drummer, slanting, drifting slowly, falling through the stems into the fog: light in
         * the air, it covers as much as it shines, as the lighthouse does, so the band and the wall agree.
         */
        val SHAFT_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
varying vec3 vWorld;
void main() {
  vec2 round_ = vRound(vWorld, ${SHAFT_R.toFixed(1)});
  float shaft = pow(vNoise(vec2((round_.x + vWorld.y * 0.35) * 0.3 + uVistaTime * 0.03, 0.5)), 4.0);
  shaft *= smoothstep(0.6, 0.0, abs(round_.y)) * smoothstep(-2.0, 10.0, vWorld.y);
  gl_FragColor = vec4((vFog() * 0.5 + uSunGlow * 0.35) * shaft, min(shaft, 1.0));
}"""
    }
}
