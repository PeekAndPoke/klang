/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.lights.AroundLight
import io.peekandpoke.klang.viz.liveact.lights.WorldTime
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.BlendFactor
import io.peekandpoke.klang.workshop.threejs.Blending
import io.peekandpoke.klang.workshop.threejs.ShaderMaterial
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.TextureFormat
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.CanvasTexture
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.utils.jsObject
import org.w3c.dom.HTMLCanvasElement
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The surroundings of the stage and the audience (KLANG-00478, [Surrounding]), built into [scene]: large dark shapes
 * lit from below, in three see-through shapes of their own, as a group.
 *
 * - **Beside the stage:** two upright planes, [SIDE_FROM] to [SIDE_TO] m out to either side of the stage's middle and
 *   [SIDE_HIGH] m high, just before the dark surface behind the fence on the chord of its curve ([Fence.backZ]), among
 *   its haze; where the fence runs on past the band, the forest (or the ruins, or the stones) presses against the mesh. Each plane shows four
 *   rows of shapes behind one another, as far as 26 m behind it, each where the look through the plane meets it: they
 *   shift against one another as the camera moves, and none of it stands behind the surface, which would hide it. Their
 *   feet sink into the dark ([SIDE_SINK]). The middle behind the
 *   drummer stays free for the sun and the band's shadows. Only while the fence stands ([sides]): the wall hides them.
 * - **Round the audience:** a band of a ring [FAR_RADIUS] m round the stage's middle, behind the audience's last row,
 *   from the floor ([FAR_FLOOR]) to [FAR_BASE] + [FAR_HIGH] m up, the shapes from [FAR_BASE] up but a land's conifers
 *   from the ground, [FAR_WRAP] radians to either side of straight ahead: silhouettes
 *   against the night sky, just over the audience's last lights in the middle of the reverse total and rising toward
 *   its edges. They hide the stars and the moon behind them.
 *
 * What they show is drawn once, as the stage is built ([paintSides], [paintFar]): two pictures, each surrounding in
 * its own colour channel, so a turn from one to another is a uniform ([light]). The beside picture is
 * [SIDES_PIXELS_WIDE] by [SIDES_PIXELS_HIGH] (the audience's left in its left half), the round one [FAR_PIXELS_WIDE] by
 * [FAR_PIXELS_HIGH], the rows further back beside the stage [DEEP_PIXELS_WIDE] by [DEEP_PIXELS_HIGH]; with their smaller
 * copies, and the relief of the horizon's near shapes (as large as their picture), some 35 MB on the graphics card. Three draws a frame, two more in the mirror
 * floor where it sees the sides (the round band is hidden while the mirror draws, [hideFar]: it is never seen there);
 * no shadows, no light of their own on anything else.
 *
 * Their light: dim, from below, fading upward into the dark ([AroundLight]), with a lit edge where a shape has nothing
 * below it (beside the stage also where it has nothing toward the stage). The horizon's shapes have a relief: rounded
 * from their edge to their middle and rough with a grain (bark, courses of stone), lit from below and from either side
 * ([FAR_ROUND], [FAR_ROUGH]). The standing stones are carved besides (KLANG-00563, [paintStoneCarvings]): fine lines
 * cut into their faces, from a finer picture of their own, with gold in the grooves (the maintainer, 2026-12-17:
 * "Gold"), which gives back the light on its stone far stronger than the stone does ([CARVINGS_GOLD]).
 *
 * Hidden and shown again with [show] (the look turned off and on again: kept). [dispose] takes it out of the scene and
 * frees what it holds.
 */
class Around(private val scene: Scene) {
    internal val group: Group = Three.addon.createGroup()

    /** The pictures: beside the stage the near shapes and the ones further back, and the horizon. */
    private val sidesPicture: CanvasTexture = picture(paintSides(row = Row.Near, width = SIDES_PIXELS_WIDE, height = SIDES_PIXELS_HIGH))
    private val deepPicture: CanvasTexture = picture(paintSides(row = Row.Deep, width = DEEP_PIXELS_WIDE, height = DEEP_PIXELS_HIGH))
    private val farPicture: CanvasTexture = picture(paintFar(row = Row.Near, width = FAR_PIXELS_WIDE, height = FAR_PIXELS_HIGH))
    private val farDeepPicture: CanvasTexture = picture(paintFar(row = Row.Deep, width = FAR_DEEP_PIXELS_WIDE, height = FAR_DEEP_PIXELS_HIGH))

    /** The relief of the horizon's near shapes (see [paintFarRelief]). */
    private val farReliefPicture: CanvasTexture = picture(paintFarRelief(width = FAR_PIXELS_WIDE, height = FAR_PIXELS_HIGH))

    /** The carvings in the standing stones round the audience (see [paintStoneCarvings]): one number a pixel. */
    private val carvingsPicture: CanvasTexture =
        picture(paintStoneCarvings(width = CARVINGS_PIXELS_WIDE, height = CARVINGS_PIXELS_HIGH))
            .also { it.asDynamic().format = TextureFormat.RedFormat }

    /** Which surrounding is shown: one of the channels, 1. */
    private val pick = vec(1.0, 0.0, 0.0)

    /** How much of the shapes is there, 0 to 1. */
    private val shown = uniform(1.0)

    /** The horizon's pictures and which surrounding is shown, for whoever draws its shadow ([shadow]). */
    private val farNear = uniform(farPicture)
    private val farDeep = uniform(farDeepPicture)
    private val picked = uniform(pick)

    /** The show's time, in seconds: the wind in the forest's trees goes by it. */
    private val time = uniform(0.0)

    /** How far the shapes beside the stage are there: as [shown], less as far as they give way to the land. */
    private val sideShown = uniform(1.0)

    /** How far they give way to the land behind the fence ([yieldTo]), 0 to 1. */
    private var yielded = 0.0

    /** The light at their feet on the audience's left, and on its right, linear, at its strength. */
    private val cold = vec()
    private val warm = vec()

    private val color = Three.addon.createColor(0xffffff)

    /** The grain of the horizon's surfaces: how many of its bumps a metre holds, along and up (see [FAR_GRAINS]). */
    private val grain = Three.addon.createVector2(x = 1.0, y = 1.0)

    private val left: Mesh
    private val right: Mesh
    private val far: Mesh

    init {
        left = side(way = -1)
        right = side(way = 1)
        far = horizon()

        group.add(left)
        group.add(right)
        group.add(far)
        scene.add(group)
    }

    /**
     * Sets them for this frame: the surrounding of [moment] as far as it is there; the light at the time of day
     * [world]; [level] (0 to 1) how bright what gives light of its own is (the stage's light coming up in a show that
     * opens, from pitch black; 1 otherwise); [t] the show's time, in seconds (the wind in the trees).
     */
    fun light(moment: AroundMoment, world: WorldTime, level: Double, t: Double) {
        // NaN-guard: a time of no number leaves the trees where they stand
        time.value = if (t != t) 0.0 else t

        when (moment.surrounding) {
            Surrounding.Forest -> pick.set(1.0, 0.0, 0.0)
            Surrounding.Ruins -> pick.set(0.0, 1.0, 0.0)
            Surrounding.Stones -> pick.set(0.0, 0.0, 1.0)
            null -> pick.set(0.0, 0.0, 0.0)
        }

        moment.surrounding?.let { FAR_GRAINS.getValue(it) }?.let { (along, up) -> grain.set(along, up) }

        val there = moment.presence * AroundLight.shown(world) * level

        // NaN-guard: what is no number is not there
        shown.value = if (there != there) 0.0 else there.coerceIn(0.0, 1.0)
        sideShown.value = shown.value * (1.0 - yielded)

        val strength = AroundLight.level(world)

        color.setHex(AroundLight.coldSide(world))
        cold.set(color.r * strength, color.g * strength, color.b * strength)
        color.setHex(AroundLight.warmSide(world))
        warm.set(color.r * strength, color.g * strength, color.b * strength)
    }

    /**
     * The shapes beside the stage give way to the land behind the fence as far as it is open ([open], 0 to 1): the
     * land then fills the fence's whole width, one picture with what is round it (the maintainer, 2026-12-11: "the left
     * and right surrounding do not fit with the vista").
     */
    fun yieldTo(open: Double) {
        // NaN-guard: an opening of no number gives nothing way
        yielded = if (open != open) 0.0 else open.coerceIn(0.0, 1.0)
        sideShown.value = shown.value * (1.0 - yielded)
    }

    /**
     * Hands the horizon to the lands behind the fence, for one that draws it once more (the shadow theatre, KLANG-00565: as
     * dark shapes in its mist): its pictures (near and deep rows), which surrounding is shown (a channel of the
     * pictures) and how far, under the names [LAND_NEAR], [LAND_DEEP], [LAND_PICK] and [LAND_SHOWN] [into] the lands'
     * uniforms. The same objects each time, so it may be called every frame.
     */
    internal fun shadow(into: Uniforms) {
        val lands = into.asDynamic()

        lands[LAND_NEAR] = farNear
        lands[LAND_DEEP] = farDeep
        lands[LAND_PICK] = picked
        lands[LAND_SHOWN] = shown
    }

    /** Shows the shapes beside the stage ([visible]: the fence stands) or hides them (the wall stands before them). */
    fun sides(visible: Boolean) {
        left.visible = visible
        right.visible = visible
    }

    /** Hides the horizon round the audience ([hidden]) or shows it again: for the mirror floor, which never sees it. */
    fun hideFar(hidden: Boolean) {
        far.visible = !hidden
    }

    /** Shows the surroundings ([visible]) or hides them, with all they hold kept. */
    fun show(visible: Boolean) {
        group.visible = visible
    }

    /** Takes them out of the scene and frees their shapes, materials and pictures. Call it once. */
    fun dispose() {
        scene.remove(group)
        group.disposeTree()
        // the pictures are the materials' uniforms, which the tree does not see
        sidesPicture.dispose()
        deepPicture.dispose()
        farPicture.dispose()
        farDeepPicture.dispose()
        farReliefPicture.dispose()
        carvingsPicture.dispose()
    }

    /** The plane on the audience's left ([way] -1) or right (1): the rows of shapes behind one another are seen in it. */
    private fun side(way: Int): Mesh {
        val wide = SIDE_TO - SIDE_FROM
        val uniforms = uniformsOf(
            "uNear" to uniform(sidesPicture),
            "uDeep" to uniform(deepPicture),
            "uWay" to uniform(way.toDouble()),
            "uReach" to uniform(Three.addon.createVector2(x = SIDE_FROM, y = wide)),
            "uHigh" to uniform(SIDE_HIGH),
            "uEdge" to uniform(EDGE),
            "uPick" to uniform(pick),
            "uShow" to sideShown,
            "uCold" to uniform(cold),
            "uWarm" to uniform(warm),
            "uFall" to uniform(SIDE_FALL),
            "uGain" to uniform(SIDE_GAIN),
            "uHides" to uniform(SIDE_HIDES),
            "uSink" to uniform(SIDE_SINK),
            "uTime" to time,
        )
        val mesh = Three.addon.createMesh(
            Three.addon.createPlaneGeometry(wide, SIDE_HIGH),
            Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
                this.uniforms = uniforms
                vertexShader = VERTEX
                fragmentShader = SIDE_FRAGMENT
                transparent = true
                depthWrite = false
                side = MaterialSide.FrontSide
                // the light added, what is behind hidden as far as the shapes hide it
                blending = Blending.CustomBlending
                blendSrc = BlendFactor.OneFactor
                blendDst = BlendFactor.OneMinusSrcAlphaFactor
            }),
        )

        // on the chord of the curved fence's surface between its two ends, just before it (Fence.CURVE)
        val nearZ = Fence.backZ(SIDE_FROM) + SIDE_BEFORE
        val farZ = Fence.backZ(SIDE_TO) + SIDE_BEFORE

        mesh.position.set(way * (SIDE_FROM + wide / 2), SIDE_HIGH / 2, (nearZ + farZ) / 2)
        mesh.rotation.y = -way * atan2(farZ - nearZ, wide)
        mesh.scale.x = hypot(wide, farZ - nearZ) / wide
        mesh.renderOrder = SIDE_ORDER

        return mesh
    }

    /** The band of the ring round the audience. */
    private fun horizon(): Mesh {
        val geometry = Three.addon.createCylinderGeometry(
            radiusTop = FAR_RADIUS,
            radiusBottom = FAR_RADIUS,
            height = FAR_SPAN,
            radialSegments = 160,
            heightSegments = 1,
            openEnded = true,
            thetaStart = -FAR_WRAP,
            thetaLength = 2 * FAR_WRAP,
        )
        val mesh = Three.addon.createMesh(
            geometry,
            material(
                picture = farPicture,
                deep = farDeepPicture,
                below = FAR_EDGE / FAR_SPAN,
                foot = FAR_FOOT,
                fall = FAR_FALL,
                gain = FAR_GAIN,
                spread = FAR_SPREAD,
                // laid over the stars and the moon, which are drawn before it: its soft edge stays soft against them
                depthWrite = false,
                // seen from inside the ring
                side = MaterialSide.BackSide,
            ),
        )

        mesh.position.y = FAR_FLOOR + FAR_SPAN / 2
        mesh.renderOrder = FAR_ORDER

        return mesh
    }

    /**
     * The material of the band: it reads [picture] (its near shapes) and [deep] (the ones behind them) across its
     * whole width; a shape's edge is lit where the picture is empty [below] of its height under it; the light is
     * strongest at [foot] metres up and falls to 1/e over [fall]; [gain] how strong it is; [spread] over how many
     * metres to either side of the stage's middle the light turns from the cold side to the warm one. A shape hides
     * what is behind it fully.
     */
    private fun material(
        picture: CanvasTexture,
        deep: CanvasTexture,
        below: Double,
        foot: Double,
        fall: Double,
        gain: Double,
        spread: Double,
        depthWrite: Boolean,
        side: Int,
    ): ShaderMaterial {
        val uniforms = uniformsOf(
            "uMap" to uniform(picture),
            "uDeep" to uniform(deep),
            "uBelow" to uniform(below),
            "uPick" to uniform(pick),
            "uShow" to shown,
            "uCold" to uniform(cold),
            "uWarm" to uniform(warm),
            "uFoot" to uniform(foot),
            "uFall" to uniform(fall),
            "uGain" to uniform(gain),
            "uSpread" to uniform(spread),
            "uMetres" to uniform(Three.addon.createVector2(x = 2 * FAR_WRAP * FAR_RADIUS, y = FAR_SPAN)),
            "uGrain" to uniform(grain),
            "uTime" to time,
            "uRound" to uniform(FAR_ROUND),
            "uRough" to uniform(FAR_ROUGH),
            "uRelief" to uniform(farReliefPicture),
            "uTexel" to uniform(Three.addon.createVector2(x = 1.0 / FAR_PIXELS_WIDE, y = 1.0 / FAR_PIXELS_HIGH)),
            "uCarve" to uniform(FAR_CARVE),
            "uCarvings" to uniform(carvingsPicture),
            "uCarvingsTexel" to uniform(Three.addon.createVector2(x = 1.0 / CARVINGS_PIXELS_WIDE, y = 1.0 / CARVINGS_PIXELS_HIGH)),
            "uCut" to uniform(CARVINGS_DEEP),
            "uGold" to uniform(CARVINGS_GOLD),
        )

        return Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
            this.uniforms = uniforms
            vertexShader = VERTEX
            fragmentShader = FRAGMENT
            transparent = true
            this.depthWrite = depthWrite
            this.side = side
            // the light added, what is behind hidden as far as the shape hides it
            blending = Blending.CustomBlending
            blendSrc = BlendFactor.OneFactor
            blendDst = BlendFactor.OneMinusSrcAlphaFactor
        })
    }

    /** A picture from [canvas], its smaller copies read at a slant as well (the planes beside the stage, from the side). */
    private fun picture(canvas: HTMLCanvasElement): CanvasTexture {
        val texture = Three.addon.createCanvasTexture(canvas)

        texture.anisotropy = 4

        return texture
    }

    companion object {
        /** The names under which the lands read the horizon ([shadow]). */
        internal const val LAND_NEAR = "uAroundNear"
        internal const val LAND_DEEP = "uAroundDeep"
        internal const val LAND_PICK = "uAroundPick"
        internal const val LAND_SHOWN = "uAroundShown"

        /** Beside the stage: from and to how far out from its middle, how high, and where along z. */
        // out of the total's frame (some 11 m to either side there at 16:9) and clear of the band's shadows on the
        // surface behind, which the shapes would hide (the outer players' reach some 10 m out; the maintainer,
        // 2026-11-22)
        const val SIDE_FROM = 12.0
        const val SIDE_TO = 30.0
        const val SIDE_HIGH = 18.0
        /** How far before the surface behind the fence the planes beside the stage stand, in metres. */
        const val SIDE_BEFORE = 0.15

        /**
         * Their place among what is drawn see-through: by where they stand, just before the surface behind the fence
         * (the haze's sheets are ordered the same way, ten a metre, GroundFog), so only the last sheet, at the surface,
         * comes before them, and the wires and every other sheet, which stand before them, after them.
         */
        const val SIDE_ORDER = -71

        /** How far their light rises before it falls to 1/e, in metres, how strong it is, and how much they hide. */
        const val SIDE_FALL = 3.4
        const val SIDE_GAIN = 0.22
        const val SIDE_HIDES = 0.85

        /** Over how many metres from the ground they sink into the haze (the maintainer, 2026-11-22: no sharp foot). */
        const val SIDE_SINK = 4.5

        /** The beside picture's size, in pixels: the left half for the audience's left, the right half for its right. */
        const val SIDES_PIXELS_WIDE = 2048
        const val SIDES_PIXELS_HIGH = 1024

        /** The picture of the shapes further back beside the stage, laid out as the near one: they are dim and far. */
        const val DEEP_PIXELS_WIDE = 1024
        const val DEEP_PIXELS_HIGH = 512

        /** Round the audience: the ring's radius, how far it goes round to either side, from where and how high. */
        const val FAR_RADIUS = 85.0
        const val FAR_WRAP = 2.1
        const val FAR_BASE = 8.0
        const val FAR_HIGH = 30.0

        /**
         * Where the ring's band begins, on the floor, and how tall it is from there to its top: the shapes stand from
         * [FAR_BASE] up, where the audience's last rows hide their foot, but a land's conifers stand on the ground, so
         * no light sky of a land shows under them (the maintainer, 2026-12-12: "flying small trees").
         */
        const val FAR_FLOOR = 0.0
        const val FAR_SPAN = FAR_BASE + FAR_HIGH - FAR_FLOOR

        /** Its place among what is drawn see-through: after the sky (`NightSky.ORDER`), which it hides, before the crowd's lights. */
        const val FAR_ORDER = -90

        /**
         * Where its light is strongest (at the audience's last row, which hides its foot), how far it rises before it
         * falls to 1/e, and how strong it is.
         */
        const val FAR_FOOT = 10.5
        const val FAR_FALL = 4.5
        const val FAR_GAIN = 0.24

        /** Over how many metres to either side of straight ahead its light turns from the cold side to the warm one. */
        const val FAR_SPREAD = 40.0

        /** The round picture's size, in pixels. */
        const val FAR_PIXELS_WIDE = 4096
        const val FAR_PIXELS_HIGH = 512

        /** The picture of the horizon's shapes further back, laid out as the near one. */
        const val FAR_DEEP_PIXELS_WIDE = 2048
        const val FAR_DEEP_PIXELS_HIGH = 256

        /**
         * The horizon's relief (the maintainer, 2026-11-22: "in order to make them not appear that flat we need to
         * apply some normal maps on the surfaces"). A shape's surface leans as its picture, read blurred, rises from
         * its edge to its middle (how far it bulges, in metres: [FAR_ROUND]). On that the near shapes wear a painted
         * relief ([FAR_CARVE]); the dim ones behind them only a grain of bumps ([FAR_ROUGH] metres deep, [FAR_GRAINS]
         * bumps to a metre along and up: bark runs upward, a wall is laid in courses, a stone is rough every way).
         */
        const val FAR_ROUND = 0.9
        const val FAR_ROUGH = 0.8

        /**
         * The standing stones' carvings (the maintainer, 2026-12-17: "more deliberate and finer carvings in the
         * stones"): their picture's size, twice as fine each way as the horizon's so a cut line of some 6 cm is a pixel and
         * a third wide; how deep a line is cut, in metres; and the grey of a plain face in the picture (the
         * byte the painter's level of 0.5 comes out as, 127 of 255: a face reads as cut 0 exactly).
         *
         * Cost: one more picture read five times a pixel of the near row, and only while the stones are the
         * surrounding shown (the shader steps over it for the forest and the ruins); some 11 MB on the graphics
         * card with its smaller copies (one number a pixel), and the canvas it was painted on, 32 MB, which the
         * texture keeps for as long as the surroundings stand (so it can be sent again after a lost context);
         * painted and sent once, when the surroundings are built. Its smaller copies fade the lines out with
         * distance, so they do not shimmer.
         */
        const val CARVINGS_PIXELS_WIDE = 8192
        const val CARVINGS_PIXELS_HIGH = 1024
        const val CARVINGS_DEEP = 0.04
        const val CARVINGS_LEVEL = 127.0 / 255.0

        /** The gold in the carvings: how many times the light on its stone a groove gives back. */
        const val CARVINGS_GOLD = 20.0

        /** How deep the near shapes' painted relief is from its lowest to its highest, in metres (see [paintFarRelief]). */
        const val FAR_CARVE = 0.7
        val FAR_GRAINS: Map<Surrounding, Pair<Double, Double>> = mapOf(
            Surrounding.Forest to (1.7 to 0.22),
            Surrounding.Ruins to (0.35 to 0.9),
            Surrounding.Stones to (0.45 to 0.4),
        )

        /**
         * How far an edge looks for the empty dark that lights it, in metres: beside the stage below and toward the
         * stage ([EDGE]), on the horizon below only ([FAR_EDGE]).
         */
        const val EDGE = 0.15
        const val FAR_EDGE = 0.35

        /**
         * The wind in the forest's trees round the audience (the maintainer, 2026-12-20: "Can the trees behind the
         * stadium slightly wave in the wind?"): how far, in metres along the band, a shape leans at [along] m along it
         * and at the share [up] of the band's height, at the time [t]; [shift] sets a row apart from the others.
         * Nothing at the foot, [WIND] m at the very top; each stretch of some tens of metres in its own slow time, and a gust
         * that travels along the band. The shadow theatre's shapes wave by the same ([ShadowTheatre]).
         */
        internal val WIND_GLSL = """
  float windSway(float along, float up, float t, float shift) {
    // (slow along the band, so a whole crown leans together and is not stretched or squeezed)
    float own = sin(along * 0.08 + shift) * 2.1 + sin(along * 0.031 + shift * 1.7) * 3.3;
    float gust = 0.6 + 0.4 * sin(t * 0.13 - along * 0.021 + shift);
    return ${WIND.toFixed(2)} * up * up * gust * (0.65 * sin(t * 0.55 + own) + 0.35 * sin(t * 0.93 + own * 1.9));
  }"""

        /** How far a tree's top leans in the wind at most, in metres ([WIND_GLSL]). */
        const val WIND = 0.45

        /**
         * What the trees beside the stage have of that wind (the maintainer, 2026-12-20, chose "the trees beside the
         * stage wave too"): they stand much nearer than those round the audience, so the same lean would look larger.
         */
        private const val SIDE_WIND = 0.6

        private val VERTEX = """
  varying vec2 vUv;
  varying vec3 vWorld;
  void main() {
    vUv = uv;
    vec4 world = modelMatrix * vec4(position, 1.0);
    vWorld = world.xyz;
    gl_Position = projectionMatrix * viewMatrix * world;
  }"""

        // The planes beside the stage: four rows of shapes behind one another, each seen where the look through the
        // plane meets it (so they shift against one another as the camera moves, as a deep forest does): the near
        // picture on the plane, the same picture mirrored some metres behind it, the deep picture further back, and
        // mirrored further still. A row goes on outward by its picture turned over and over. The further back, the
        // dimmer. Each row's light rises from the ground and fades upward; an edge with nothing below it or toward
        // the stage catches more; over its lowest metres a row sinks into the haze on the ground, light and shape
        // alike, so nothing ends in a hard foot. The colour leans cold on the audience's left, warm on its right.
        private val SIDE_FRAGMENT = """
  uniform sampler2D uNear, uDeep;
  uniform vec3 uPick, uCold, uWarm;
  // what the forest's trees keep of the light on them: a little green, so the wood is not all one tone (the
  // maintainer, 2026-12-19)
  const vec3 FOREST_TINT = vec3(0.72, 1.0, 0.84);
  // how far the forest's trees lose their relief and their lit edges, 0 (as the stones have them) to 1 (flat)
  const float FOREST_FLAT = 0.9;
  uniform vec2 uReach;
  uniform float uWay, uHigh, uEdge, uShow, uFall, uGain, uHides, uSink, uTime;
  varying vec3 vWorld;
  $WIND_GLSL
  float shapeAt(sampler2D map, float along, float up) {
    // turned over and over outward: 0 to 1, back to 0, ...
    float u = clamp(abs(mod(along + 1.0, 2.0) - 1.0), 0.002, 0.998);
    return dot(texture2D(map, vec2(uWay < 0.0 ? 0.5 - 0.5 * u : 0.5 + 0.5 * u, up)).rgb, uPick);
  }
  // A row [back] metres behind the plane, its picture slid [slide] of its width: its light and how much it hides.
  vec4 row(sampler2D map, vec3 ray, float back, float slide, float dim) {
    vec3 at = vWorld + ray * (back / max(-ray.z, 0.05));
    float out_ = uWay * at.x;
    float up = at.y / uHigh;
    if (out_ < uReach.x || up <= 0.0 || up >= 1.0) return vec4(0.0);
    float along = (out_ - uReach.x) / uReach.y + slide;
    // (the forest's trees wave in the wind as those round the audience do, each row in its own time: SIDE_WIND)
    if (uPick.r > 0.0) {
      along += uPick.r * ${SIDE_WIND.toFixed(2)} * windSway(along * uReach.y, up, uTime, back) / uReach.y;
    }
    float v = shapeAt(map, along, up);
    float below = shapeAt(map, along, up - uEdge / uHigh);
    float inward = shapeAt(map, along - uEdge / uReach.y, up);
    float glow = exp(-max(at.y, 0.0) / uFall);
    // (the forest's trees flat, without a lit edge: FOREST_FLAT)
    float rim = (max(v - below, 0.0) + 0.6 * max(v - inward, 0.0)) * (1.0 - FOREST_FLAT * uPick.r);
    float stands = smoothstep(0.0, uSink, at.y);
    float lit = (v * v * (0.01 + glow) + rim * (0.02 + 0.9 * glow)) * dim * stands;
    return vec4(vec3(lit), clamp(v * 2.2, 0.0, 1.0) * uHides * stands);
  }
  void main() {
    if (uShow <= 0.0) discard;
    vec3 ray = normalize(vWorld - cameraPosition);
    vec4 seen = row(uNear, ray, 0.0, 0.0, 1.0);
    vec4 next = row(uNear, ray, 6.0, 0.37, 0.5);
    seen += (1.0 - seen.a) * next;
    next = row(uDeep, ray, 14.0, 0.0, 0.24);
    seen += (1.0 - seen.a) * next;
    next = row(uDeep, ray, 26.0, 0.61, 0.11);
    seen += (1.0 - seen.a) * next;
    if (seen.a < 0.003) discard;
    vec3 light = mix(uCold, uWarm, step(0.0, uWay));
    // (the forest's trees a little green: FOREST_TINT)
    light *= mix(vec3(1.0), FOREST_TINT, uPick.r);
    gl_FragColor = vec4(light * seen.rgb * uGain * uShow, seen.a * uShow);
    #include <tonemapping_fragment>
    #include <colorspace_fragment>
  }"""

        // The horizon. A shape is its channel of its picture, the near shapes in one, those behind them in another
        // (dimmer, and a little see-through), so each has its whole soft edge: a picture read larger than it is drawn
        // then shows no steps (with both in one picture, the far shapes' half strength had to be doubled, which made
        // every edge hard; the maintainer, 2026-11-22: "pixellated outlines"). Its light rises from its foot and fades
        // upward; an edge with nothing below it catches more. The colour leans cold on the
        // audience's left, warm on its right.
        private val FRAGMENT = """
  uniform sampler2D uMap, uDeep, uRelief, uCarvings;
  uniform vec3 uPick, uCold, uWarm;
  // what the forest's trees keep of the light on them: a little green, so the wood is not all one tone (the
  // maintainer, 2026-12-19)
  const vec3 FOREST_TINT = vec3(0.72, 1.0, 0.84);
  // how far the forest's trees lose their relief and their lit edges, 0 (as the stones have them) to 1 (flat)
  const float FOREST_FLAT = 0.9;
  uniform vec2 uMetres, uGrain, uTexel, uCarvingsTexel;
  uniform float uBelow, uShow, uFoot, uFall, uGain, uSpread, uRound, uRough, uCarve, uCut, uGold, uTime;
  varying vec2 vUv;
  varying vec3 vWorld;
  $WIND_GLSL
  float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
  float bumps(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
  }
  // How far a shape of [map] bulges at [uv], 0 to 1: from its edge to its middle (the picture read blurred).
  float body(sampler2D map, vec2 uv) { return dot(texture2D(map, uv, 3.0).rgb, uPick); }
  // A grain of bumps, 0 to 1, for the shapes that have no painted relief.
  float rough(vec2 uv, float shift) {
    vec2 q = (uv * uMetres + shift) * uGrain;
    return 0.6 * bumps(q) + 0.4 * bumps(q * 2.7 + 5.3);
  }
  // The painted relief at [uv], 0 to 1.
  float carved(vec2 uv) { return dot(texture2D(uRelief, uv).rgb, uPick); }
  // The standing stones' carvings at [uv]: how deep the stone is cut, 0 (its face) to 1 (the deepest, [Carver.DEEP]).
  float cut(vec2 uv) { return (1.0 - texture2D(uCarvings, uv).r / ${CARVINGS_LEVEL.toFixed(5)}) / ${Carver.DEEP.toFixed(3)}; }
  // A row's light from the cold side (x), from the warm side (y), and how much of it is there (z); [dim] how dark
  // it is against the near row; [painted]: it wears the painted relief (1), else a grain slid by [shift]; [side],
  // [up_], [face]: along the band, up, and out of it.
  vec3 row(sampler2D map, float dim, float glow, float painted, float shift, vec3 side, vec3 up_, vec3 face) {
    // the forest's trees wave slightly in the wind (uPick.r: how far the forest is the surrounding shown)
    vec2 uv = vUv;
    if (uPick.r > 0.0) {
      uv.x += uPick.r * windSway(vUv.x * uMetres.x, vUv.y, uTime, shift) / uMetres.x;
    }
    float v = dot(texture2D(map, uv).rgb, uPick);
    if (v < 0.003) return vec3(0.0);
    float below = dot(texture2D(map, uv - vec2(0.0, uBelow)).rgb, uPick);
    // no rim where what is below lies under the shapes' base ([FAR_BASE]): a ruin or a stone stands there on nothing
    // painted, now that the band reaches the ground for the conifers ([FAR_FLOOR]), and its foot caught a lit strip;
    // the audience's last rows hide that height anyway
    float rim = max(v - below, 0.0) * step(${((FAR_BASE - FAR_FLOOR) / FAR_SPAN).toFixed(4)}, vUv.y - uBelow);
    // the surface's lean, from its height a little to either side and above and below
    vec2 e = vec2(0.35) / uMetres;
    vec2 ex = vec2(e.x, 0.0);
    vec2 ey = vec2(0.0, e.y);
    float along = uRound * (body(map, uv + ex) - body(map, uv - ex)) / 0.7;
    float rise = uRound * (body(map, uv + ey) - body(map, uv - ey)) / 0.7;
    if (painted > 0.5) {
      vec2 tx = vec2(uTexel.x, 0.0);
      vec2 ty = vec2(0.0, uTexel.y);
      along += uCarve * (carved(uv + tx) - carved(uv - tx)) / (2.0 * uTexel.x * uMetres.x);
      rise += uCarve * (carved(uv + ty) - carved(uv - ty)) / (2.0 * uTexel.y * uMetres.y);
      // the standing stones' carvings (uPick.b: how far the stones are the surrounding shown): their walls lean
      if (uPick.b > 0.0) {
        vec2 cx = vec2(uCarvingsTexel.x, 0.0);
        vec2 cy = vec2(0.0, uCarvingsTexel.y);
        along -= uPick.b * uCut * (cut(uv + cx) - cut(uv - cx)) / (2.0 * uCarvingsTexel.x * uMetres.x);
        rise -= uPick.b * uCut * (cut(uv + cy) - cut(uv - cy)) / (2.0 * uCarvingsTexel.y * uMetres.y);
      }
    } else {
      along += uRough * (rough(uv + ex, shift) - rough(uv - ex, shift)) / 0.7;
      rise += uRough * (rough(uv + ey, shift) - rough(uv - ey, shift)) / 0.7;
    }
    // the forest's trees are flat shapes, as the ranks of the wood behind them are: all but no lean on them and no
    // lit edge (the maintainer, 2026-12-19: "they have this pseudo 3d-shape with the edges and this does not fit the
    // trees behind them")
    float flat_ = 1.0 - FOREST_FLAT * uPick.r;
    along *= flat_;
    rise *= flat_;
    rim *= flat_;
    vec3 n = normalize(face - along * side - rise * up_);
    // lit from below and from either side; a flat face is as bright as it was without relief
    float under = max(dot(n, normalize(face - 0.9 * up_)), 0.0) / 0.743;
    float cold = max(dot(n, normalize(face - vec3(1.3, 0.2, 0.0))), 0.0);
    float warm = max(dot(n, normalize(face + vec3(1.3, -0.2, 0.0))), 0.0);
    float body = dim * dim * v * v * (0.01 + glow) * (0.55 + 0.45 * under);
    float edge = dim * rim * (0.02 + 0.9 * glow);
    return vec3(body * (0.25 + cold * 1.5) + edge, body * (0.25 + warm * 1.5) + edge, v);
  }
  void main() {
    if (uShow <= 0.0) discard;
    float glow = exp(-max(vWorld.y - uFoot, 0.0) / uFall);
    // the band stands round the stage's middle: out of it is toward the middle, along it is across that
    vec3 face = normalize(vec3(-vWorld.x, 0.0, -vWorld.z));
    vec3 up_ = vec3(0.0, 1.0, 0.0);
    vec3 side = (dFdx(vWorld) * dFdy(vUv).y - dFdy(vWorld) * dFdx(vUv).y)
      * sign(dFdx(vUv).x * dFdy(vUv).y - dFdy(vUv).x * dFdx(vUv).y);
    side = normalize(side - dot(side, face) * face - dot(side, up_) * up_ + 1e-6 * cross(up_, face));
    vec3 near = row(uMap, 1.0, glow, 1.0, 0.0, side, up_, face);
    vec3 deep = row(uDeep, 0.42, glow, 0.0, 31.7, side, up_, face);
    float there = near.z + (1.0 - near.z) * 0.92 * deep.z;
    if (there < 0.003) discard;
    vec2 lit = near.xy + (1.0 - near.z) * deep.xy;
    // each side's light where it stands, a little of it everywhere
    float warmth = smoothstep(-uSpread, uSpread, vWorld.x);
    vec3 light = uCold * lit.x * mix(1.0, 0.3, warmth) + uWarm * lit.y * mix(0.3, 1.0, warmth);
    // gold in the standing stones' carvings (the maintainer, 2026-12-17: "Gold"): the grooves give back the light that
    // falls on their stone, far stronger than the stone does and in gold's colour; as dark as the stone where the
    // light is all but gone (the ghosts), since it is the stone's own light they give back; and gone with the stones
    // where these are only a trace (a visit of the ghosts or the glow, a turn of the surroundings: uShow), where the
    // far stronger gold would still be seen when the stone is not
    if (uPick.b > 0.0) {
      // (only the deep of a cut, not its soft slopes: the lines stay fine, the maintainer, 2026-12-17: "a little finer
      // lines")
      float groove = uPick.b * near.z * smoothstep(0.44, 1.0, cut(vUv));
      light += vec3(1.0, 0.72, 0.30) * groove * uGold * dot(light, vec3(0.3333)) * smoothstep(${AroundLight.TRACE.toFixed(2)}, 0.6, uShow);
    }
    // (the forest's trees a little green: FOREST_TINT)
    light *= mix(vec3(1.0), FOREST_TINT, uPick.r);
    gl_FragColor = vec4(light * uGain * uShow, there * uShow);
    #include <tonemapping_fragment>
    #include <colorspace_fragment>
  }"""
    }
}
