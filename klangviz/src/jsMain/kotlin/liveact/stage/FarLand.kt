/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.BlendFactor
import io.peekandpoke.klang.workshop.threejs.Blending
import io.peekandpoke.klang.workshop.threejs.ShaderMaterial
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.createShape
import io.peekandpoke.klang.workshop.threejs.createShapeGeometry
import io.peekandpoke.klang.workshop.threejs.forceSinglePass
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.toneMapped
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Camera
import io.peekandpoke.kraft.addons.threejs.js.Material
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import org.khronos.webgl.Float32Array
import org.khronos.webgl.Uint32Array
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * One land in the far scene ([FarScene], KLANG-00516 step 4), every land in the same shape: the far scene's pass draws
 * what has no outline of its own (the land's sky, its ground, water or deck: [pass]), and [things] stand in it, meshes
 * drawn after the pass with the far picture's depth (three.js draws every [FarDraw.SOLID] thing before every card,
 * whatever their [Mesh.renderOrder], which orders the cards among themselves): cards whose shader draws one
 * silhouette (a tree, a ridge, a rock), laid over each other far to near
 * ([FarDraw.OVER]), and solid meshes where a thing needs volume and light ([FarDraw.SOLID]). A land with nothing
 * standing in it needs none (space: the pass draws it whole, all of it at the sky's distance or the dome's simple
 * shape). The things are the far scene's: it shows those of the land shown and frees them with itself.
 *
 * A new land: its sheet ([LandSheet]), its line in [VistaLook], and a file of its own with its [FarLand] (its constants,
 * its things and their shader code, its pass where it has one), listed in [FarScene].
 */
internal interface FarLand {

    /** The land this is. */
    val look: VistaLook

    /** The code of the land's pass: `vLand` after what it needs ([SKY_ONLY_GLSL] says what it gives). */
    val pass: String
        get() = SKY_ONLY_GLSL

    /** What stands in the land, added to the far scene once. */
    val things: List<Mesh>

    /** The light in the land's air, for a land that has it; made, drawn before each picture and freed with the land. */
    val air: LandAir?
        get() = null

    /** Whether the land is the one drawn: its things are seen only then. */
    fun show(shown: Boolean) {
        things.forEach { it.visible = shown }
    }

    /**
     * Makes what the land reads instead of working it out at every pixel (a picture drawn once with [renderer]), if it
     * has such; called while the stage warms up and before the land is drawn, so it must do its work once only.
     */
    fun prepare(renderer: WebGLRenderer) {
        air?.prepare(renderer)
    }

    /**
     * Draws what the land needs worked out anew for the picture about to be drawn as [camera] sees it (the far scene's,
     * `uFromClip` its too); called before each picture of the land. It leaves the renderer drawing where it drew.
     */
    fun ahead(renderer: WebGLRenderer, camera: Camera) {
        air?.draw(renderer = renderer, camera = camera)
    }

    /** Frees what [prepare] made; the land's [things] are freed with the far scene. */
    fun dispose() {
        air?.dispose()
    }
}

/**
 * How a far thing goes into the far picture, which holds a land's light times its cover and the cover: [SOLID] covers
 * its pixel whole and writes the depth (the ground, a statue; nothing solid may lie below the pass's ground, which
 * writes no depth, so it would show through); [OVER] is laid over what lies behind it, its light
 * premultiplied by its cover (a card's silhouette), tested against the depth, not writing it; [ADD] adds its light, its
 * cover the larger of the two (light in the air: the sea's lighthouse beam).
 */
internal enum class FarDraw { SOLID, OVER, ADD }

/**
 * A material for a thing of the land [look] in the far scene: its program made for that land ([holdLand]), lit by the
 * land's [uniforms], drawn as [draw] says, both faces in one pass (three.js draws a two-sided see-through thing as two,
 * backs then fronts, which would break the order far to near and make two programs of each). No tone mapping: the far
 * picture holds the light as worked out.
 */
internal fun farMaterial(uniforms: Uniforms, look: VistaLook, vertex: String, fragment: String, draw: FarDraw): ShaderMaterial =
    Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
        this.uniforms = uniforms
        vertexShader = vertex
        fragmentShader = fragment
        side = MaterialSide.DoubleSide
        depthTest = true

        when (draw) {
            FarDraw.SOLID -> {
                transparent = false
                depthWrite = true
                blending = Blending.NoBlending
            }

            FarDraw.OVER, FarDraw.ADD -> {
                val adds = draw == FarDraw.ADD

                transparent = true
                depthWrite = false
                blending = Blending.CustomBlending
                blendSrc = BlendFactor.OneFactor
                blendDst = if (adds) BlendFactor.OneFactor else BlendFactor.OneMinusSrcAlphaFactor
                asDynamic().blendSrcAlpha = BlendFactor.OneFactor
                asDynamic().blendDstAlpha = if (adds) BlendFactor.OneFactor else BlendFactor.OneMinusSrcAlphaFactor

                if (adds) {
                    // the cover the larger of the two
                    asDynamic().blendEquationAlpha = MAX_EQUATION
                }
            }
        }
    }).also {
        it.toneMapped = false
        it.forceSinglePass = true
        it.holdLand(look)
    }

/** The names of the defines [holdLand] sets. */
internal val LAND_DEFINES = listOf("LAND_GLOW", "GLOW_HELD", "SKY_DISC", "SKY_COLD_MOON", "CLOUD_FROM", "CLOUD_COVER")

/**
 * What the shaders ([VISTA_GLSL]) must know of the land [look] before they are compiled, from its sheet, as defines: whether a
 * light lies along its horizon and how much of it the haze holds, what stands in its sky, its clouds. Lands alike in all of
 * it share a program where the source is one (the wall's, the band's round the eye).
 */
internal fun landDefines(look: VistaLook): Map<String, String> = buildMap {
    val sheet = look.sheet

    if (sheet.grade.glowBright > 0.0) {
        put("LAND_GLOW", "1")
    }

    if (sheet.grade.glowHeld != 1.0) {
        put("GLOW_HELD", sheet.grade.glowHeld.toFixed(2))
    }

    when (sheet.light) {
        LandSheet.SkyLight.Sun -> Unit
        LandSheet.SkyLight.Disc -> put("SKY_DISC", "1")
        LandSheet.SkyLight.ColdMoon -> put("SKY_COLD_MOON", "1")
    }

    if (sheet.clouds != null) {
        put("CLOUD_FROM", sheet.clouds.from.toFixed(2))
        put("CLOUD_COVER", sheet.clouds.cover.toFixed(2))
    }
}

/** Has this material's program made for the land [look] ([landDefines]), its other defines kept. */
internal fun Material.holdLand(look: VistaLook) {
    val defines: dynamic = this.asDynamic().defines
    val own = landDefines(look)

    for (name in LAND_DEFINES) {
        // (undefined: three.js would write it out as one; so it goes)
        js("delete defines[name]")
        own[name]?.let { defines[name] = it }
    }

    asDynamic().needsUpdate = true
}

/** three.js's `MaxEquation`. */
private const val MAX_EQUATION = 104

/**
 * The vertex of a plain far thing: its place in the world (`vWorld`, for the fragment) and in the picture (`vClipAt`, where it
 * reads the air before it, [LandAir]), drawn with the far camera
 * ([FarScene]: the stage camera's lens, its own depth from 2 m to 50 km).
 */
internal val FAR_VERTEX = """
varying vec3 vWorld;
varying vec3 vClipAt;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

/**
 * An upright ring round the stage's middle, [r] m out, from [foot] to [top] m high: the card a land draws an outline on
 * all round (a ridge, a row of sea stacks), the outline where the eye meets the ring worked out by the ring's shader,
 * which gets its number [id], its radius and a [shape] of the land's own (a ridge's steepness) as `vRing` (x, y, z), so
 * no number is typed twice. An eye outside a ring (the stadium's camera beyond the nearest hills) meets it twice and
 * the shader draws both crossings: a ring nearer than the farthest eye cuts itself where it runs over the theatre's
 * floor (`vPastFloor`, as the peaks' hills), and a ring whose card reaches below its ground cuts itself there for a
 * mirror's eye, which lies below the floor (as the peaks' ridges).
 */
internal data class FarRing(val id: Int, val r: Double, val foot: Double, val top: Double, val shape: Double = 0.0)

/**
 * One geometry for [rings], in their order (draw them far to near: a card is laid over the ones drawn before it), each
 * [round] steps round; `aRing` each corner's ring's [FarRing.id], [FarRing.r] and [FarRing.shape]. Faces round from
 * straight behind the drummer (-z), to the right.
 */
internal fun farRings(rings: List<FarRing>, round: Int): dynamic {
    val (position, ring) = farRingCorners(rings = rings, round = round)

    return Three.addon.createBufferGeometry().also {
        it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
        it.setAttribute("aRing", Three.addon.createFloat32Attribute(ring.toTypedArray(), 3))
    }
}

/**
 * [farRings]' numbers, apart from three.js: each corner's place (x, y, z) and its ring's [FarRing.id], [FarRing.r] and
 * [FarRing.shape], six corners (two triangles) for each step round.
 */
internal fun farRingCorners(rings: List<FarRing>, round: Int): Pair<List<Double>, List<Double>> {
    val position = ArrayList<Double>(rings.size * round * 18)
    val numbers = ArrayList<Double>(rings.size * round * 18)

    for (ring in rings) {
        for (j in 0 until round) {
            val a0 = 2 * PI * j / round
            val a1 = 2 * PI * (j + 1) / round
            val corners = listOf(a0 to ring.foot, a1 to ring.foot, a1 to ring.top, a0 to ring.foot, a1 to ring.top, a0 to ring.top)

            for ((a, y) in corners) {
                position.add(ring.r * sin(a))
                position.add(y)
                position.add(-ring.r * cos(a))
                numbers.add(ring.id.toDouble())
                numbers.add(ring.r)
                numbers.add(ring.shape)
            }
        }
    }

    return position to numbers
}

/** The vertex of [farRings]: its place in the world (`vWorld`) and its ring's number, radius and shape (`vRing`). */
internal val FAR_RING_VERTEX = """
attribute vec3 aRing;
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vRing;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  vRing = aRing;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""

/**
 * The radius of ring [k] of a [farDisc] of [rings] rings reaching [reach] m: the first at the middle, the next 12 m out,
 * then each a little farther than the one before it (the same share farther), so the steps are short near and long far.
 */
internal fun farDiscRingR(k: Int, rings: Int, reach: Double): Double =
    if (k == 0) 0.0 else 12.0 * (reach / 12.0).pow((k - 1).toDouble() / (rings - 2))

/**
 * A land's ground: a [farDisc] of [rings], [round] and [reach] drawn with [look], seen from above only (its faces look
 * up; an eye below the land, the mirror floor's, looks up through it, or the reflected land would be the ground's
 * underside, as the painting had it), never culled by the frustum (its vertex shader moves it). Every land's ground
 * is made here, so none can forget the side.
 */
internal fun farGround(look: Material, rings: Int, round: Int, reach: Double): Mesh {
    look.asDynamic().side = MaterialSide.FrontSide

    return Three.addon.createMesh(farDisc(rings = rings, round = round, reach = reach), look).also {
        it.frustumCulled = false
    }
}

/**
 * A flat disc of ground round the stage's middle, [rings] rings ([farDiscRingR]) of [round] steps out to [reach] m,
 * its faces looking up: the ground of a land whose vertex shader lifts it to the land's shape (the peaks' valleys, the
 * desert's dunes); made into a mesh by [farGround].
 */
internal fun farDisc(rings: Int, round: Int, reach: Double): dynamic {
    // (written straight into the card's own arrays: some hundred thousand points, and the page waits meanwhile)
    val position = Float32Array(rings * round * 3)
    val index = Uint32Array((rings - 1) * round * 6)
    var p = 0
    var i = 0

    for (k in 0 until rings) {
        val r = farDiscRingR(k = k, rings = rings, reach = reach)

        for (j in 0 until round) {
            val a = 2 * PI * j / round

            position.asDynamic()[p++] = r * sin(a)
            position.asDynamic()[p++] = 0.0
            position.asDynamic()[p++] = -r * cos(a)
        }
    }

    // (each point once, the triangles naming them, so the vertex shader lifts each point once)
    fun at(k: Int, j: Int): Int = k * round + j % round

    for (k in 0 until rings - 1) {
        for (j in 0 until round) {
            // (wound so their faces look up: the turn round goes clockwise seen from above)
            index.asDynamic()[i++] = at(k, j)
            index.asDynamic()[i++] = at(k, j + 1)
            index.asDynamic()[i++] = at(k + 1, j)
            index.asDynamic()[i++] = at(k, j + 1)
            index.asDynamic()[i++] = at(k + 1, j + 1)
            index.asDynamic()[i++] = at(k + 1, j)
        }
    }

    return Three.addon.createBufferGeometry().also {
        it.setAttribute("position", Three.addon.create("BufferAttribute", position, 3))
        it.asDynamic().setIndex(Three.addon.create<dynamic>("BufferAttribute", index, 1))
    }
}

/** A stone of a far land: a column's drum, a pillar, a plinth ([sides] 4), standing round its own middle. */
internal fun farCylinder(top: Double, bottom: Double, high: Double, sides: Int, turned: Double = 0.0): BufferGeometry =
    Three.addon.createCylinderGeometry(
        radiusTop = top, radiusBottom = bottom, height = high, radialSegments = sides, heightSegments = 1,
        openEnded = false, thetaStart = turned, thetaLength = 2 * PI,
    )

/** The triangles of a flat piece cut along [corners], three places (x, y) each. */
internal fun cutTriangles(corners: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
    val shape = Three.addon.createShape()

    corners.forEachIndexed { i, (x, y) ->
        if (i == 0) {
            shape.moveTo(x, y)
        } else {
            shape.lineTo(x, y)
        }
    }

    val cut = Three.addon.createShapeGeometry(shape)
    val flat = cut.asDynamic().toNonIndexed()
    val at = flat.getAttribute("position")

    cut.dispose()

    return List(at.count.unsafeCast<Int>()) { at.getX(it).unsafeCast<Double>() to at.getY(it).unsafeCast<Double>() }
}

/**
 * [triangles] cut on until no edge is longer than [longest]: for a flat piece that bends. An edge is halved for its own
 * length only, so two triangles that share it halve it alike and no gap opens between them.
 */
internal fun finer(triangles: List<Pair<Double, Double>>, longest: Double): List<Pair<Double, Double>> {
    val done = ArrayList<Pair<Double, Double>>()

    fun cut(a: Pair<Double, Double>, b: Pair<Double, Double>, c: Pair<Double, Double>) {
        val ab = hypot(b.first - a.first, b.second - a.second)
        val bc = hypot(c.first - b.first, c.second - b.second)
        val ca = hypot(a.first - c.first, a.second - c.second)
        val most = maxOf(ab, bc, ca)

        when {
            // (written so that a length that is no number ends it too)
            !(most > longest) -> done.addAll(listOf(a, b, c))
            // (its first edge asked first: of two edges equally long, one after the other would be turned to for ever)
            most > ab && most == bc -> cut(b, c, a)
            most > ab -> cut(c, a, b)

            else -> {
                val middle = (a.first + b.first) / 2 to (a.second + b.second) / 2

                cut(a, middle, c)
                cut(middle, b, c)
            }
        }
    }

    for ((a, b, c) in triangles.chunked(3)) {
        cut(a, b, c)
    }

    return done
}

/** A block of a far land round its own middle. */
internal fun farBox(wide: Double, high: Double, deep: Double): BufferGeometry =
    Three.addon.createBoxGeometry(width = wide, height = high, depth = deep)

/**
 * One geometry of [parts] (each already where it stands), so a land's many stones are one draw; the parts are freed.
 * Positions only: a far thing's light takes its faces from the picture's own steps (`vSolidLit`). Takes indexed parts
 * (three.js's shapes are) and plain ones alike.
 */
internal fun farMerged(parts: List<dynamic>): dynamic {
    val position = ArrayList<Double>()

    for (part in parts) {
        val flat = if (part.index == null) part else part.toNonIndexed()
        val array = flat.attributes.position.array
        val n: Int = array.length.unsafeCast<Int>()

        for (i in 0 until n) {
            position.add(array[i].unsafeCast<Double>())
        }

        if (flat !== part) {
            flat.dispose()
        }

        part.dispose()
    }

    return Three.addon.createBufferGeometry().also {
        it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
    }
}

/** How a fallen stone lies: its middle, and how it is turned, tipped and rolled, in radians. */
internal class Lies(val x: Double, val y: Double, val z: Double, val turn: Double, val tip: Double = 0.0, val roll: Double = 0.0) {

    /** Lays [stone] down so. */
    fun lay(stone: Mesh): Mesh = stone.also {
        it.position.set(x, y, z)
        it.rotation.set(tip, turn, roll)
    }
}

/** A thing's vertex with its place in the world (`vWorld`) and in its own frame (`vOwn`: what is drawn on it, carvings). */
internal const val FAR_OWN_VERTEX = """
varying vec3 vWorld;
varying vec3 vClipAt;
varying vec3 vOwn;
void main() {
  vOwn = position;
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
  vClipAt = gl_Position.xyw;
}"""
