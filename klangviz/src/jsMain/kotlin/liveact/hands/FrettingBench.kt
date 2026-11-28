/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.hands

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.FrettingHand
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.Neck
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.ToneMapping
import io.peekandpoke.klang.workshop.threejs.asPerspectiveCamera
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.toneMapping
import io.peekandpoke.kraft.addons.registry.AddonRegistry.Companion.addons
import io.peekandpoke.kraft.addons.threejs.ThreeJs
import io.peekandpoke.kraft.addons.threejs.ThreeJsAddon
import io.peekandpoke.kraft.addons.threejs.ThreeJsContext
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.addons.threejs.threeJs
import io.peekandpoke.kraft.components.Component
import io.peekandpoke.kraft.components.Ctx
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.utils.jsObject
import io.peekandpoke.kraft.vdom.VDom
import kotlinx.browser.window
import kotlinx.html.Tag
import kotlinx.html.div
import kotlinx.html.style
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp

/**
 * A guitar's neck and the left hand that frets it ([FrettingHand]), at the moment [Props.clock] gives (seconds into
 * the part); the stops held now glow on the board. The camera turns as on the hands' bench ([OrbitPointer]).
 */
@Suppress("FunctionName")
fun Tag.FrettingBench(hand: FrettingHand, neck: Neck, clock: () -> Double) = comp(
    FrettingBench.Props(hand = hand, neck = neck, clock = clock)
) {
    FrettingBench(it)
}

/**
 * The fretting bench as a component: the neck (board, frets, nut, dots and strings, a body beyond the last fret)
 * seen from the audience's side, the headstock to the right, and the left hand on it, drawn from its bones
 * ([HandBodies]) each frame. Everything it made is freed when it goes; the renderer and its context are Kraft's.
 */
class FrettingBench(ctx: Ctx<Props>) : Component<FrettingBench.Props>(ctx) {

    data class Props(val hand: FrettingHand, val neck: Neck, val clock: () -> Double)

    @Suppress("unused")
    private val threeAddon: ThreeJsAddon? by subscribingTo(addons.threeJs)

    private var scene: Scene? = null
    private var renderer: WebGLRenderer? = null
    private var camera: PerspectiveCamera? = null
    private var bodies: HandBodies? = null

    /** A glowing dot for each string, shown under the stop held on it. */
    private var dots: List<Mesh> = emptyList()

    /** The neck and the hand, in the neck's frame ([Neck]). */
    private var instrument: Group? = null

    /** The neck and the hand's bones the instrument was built for: built anew where others come. */
    private var built: Neck? = null
    private var builtSkeleton: HandSkeleton? = null

    /** The camera, turned by the pointer. */
    private val pointer = OrbitPointer(Orbit(target = Vec3.ZERO, yaw = 0.35, pitch = 0.3, distance = 0.42))

    /** The element the pointer is listened on, once built. */
    private var listenedOn: HTMLElement? = null

    private val onResize: (Event) -> Unit = { resize() }

    init {
        lifecycle {
            onMount {
                window.addEventListener("resize", onResize)
                // the pointer is listened on the bench's own element, there once it is mounted
                dom?.unsafeCast<HTMLElement>()?.let {
                    pointer.listenTo(element = it, on = true)
                    listenedOn = it
                }
            }

            onUnmount {
                window.removeEventListener("resize", onResize)
                listenedOn?.let { pointer.listenTo(element = it, on = false) }
                listenedOn = null
                bodies = null
                instrument = null
                dots = emptyList()
                scene?.disposeTree()
                scene = null
                renderer = null
            }
        }
    }

    override fun VDom.render() {
        div {
            // the page's own drags: the browser neither scrolls nor zooms on them
            style = "position: relative; width: 100%; height: 100%; overflow: hidden; background: #262a34; " +
                "touch-action: none; cursor: grab;"

            ThreeJs(
                onReady = { ctx -> build(ctx) },
                onFrame = { frame -> step(deltaMs = frame.deltaMs) },
                createCamera = { aspect ->
                    Three.addon = threeAddon ?: error("three.js is not loaded")

                    Three.addon.createPerspectiveCamera(fov = 32.0, aspect = aspect, near = 0.02, far = 20.0)
                },
            )
        }
    }

    private fun build(ctx: ThreeJsContext) {
        renderer = ctx.renderer
        scene = ctx.scene
        camera = ctx.camera.asPerspectiveCamera ?: error("The fretting bench camera is not a perspective camera")

        ctx.renderer.toneMapping = ToneMapping.ACESFilmicToneMapping
        ctx.renderer.setPixelRatio(minOf(window.devicePixelRatio, 2.0))
        ctx.scene.background = Three.addon.createColor(GROUND)

        ctx.scene.add(Three.addon.createAmbientLight(color = 0x5a6478, intensity = 1.1))
        light(ctx.scene, colour = 0xfff0dc, intensity = 3.2, x = 0.4, y = 1.0, z = 1.2)
        light(ctx.scene, colour = 0x8fb0ff, intensity = 2.0, x = -0.8, y = 0.5, z = -1.0)
        light(ctx.scene, colour = 0x8a7a70, intensity = 0.8, x = 0.0, y = -1.0, z = 0.6)

        resize()
    }

    /** The neck and the hand's drawing, in the neck's frame, turned to face the audience: built once per neck and bones. */
    private fun buildInstrument(scene: Scene, neck: Neck, skeleton: HandSkeleton) {
        instrument?.let {
            scene.remove(it)
            it.disposeTree()
        }

        val group = Three.addon.createGroup()
        // the neck's frame seen from the audience: along the neck to the left, the treble side down, the board's
        // face toward the camera; the middle of the frets the hand plays most in front of the camera
        group.rotation.z = PI
        group.position.set(neck.fretAt(MIDDLE_FRET), 0.0, 0.0)

        val board = material(colour = BOARD, roughness = 0.7, metalness = 0.0)
        val wood = material(colour = WOOD, roughness = 0.55, metalness = 0.0)
        val metal = material(colour = FRET_METAL, roughness = 0.3, metalness = 0.9)
        val string = material(colour = STRING_METAL, roughness = 0.35, metalness = 0.85)
        val pearl = material(colour = PEARL, roughness = 0.4, metalness = 0.0)
        val end = neck.fretAt(neck.frets) + END_PAST

        // the board, and the neck's wood below it
        group.add(
            taper(
                from = -NUT_THICK,
                to = end,
                near = neck.nutWidth,
                far = neck.widthAt(end),
                top = 0.0,
                bottom = -BOARD_THICK,
                material = board,
            )
        )
        group.add(
            taper(
                from = -NUT_THICK,
                to = end,
                near = neck.nutWidth * 0.96,
                far = neck.widthAt(end) * 0.96,
                top = -BOARD_THICK,
                bottom = -neck.depth,
                material = wood,
            )
        )

        // the nut and the frets
        group.add(box(x = -NUT_THICK / 2, y = 0.0, z = NUT_HIGH / 2, sx = NUT_THICK, sy = neck.nutWidth, sz = NUT_HIGH, material = pearl))

        for (n in 1..neck.frets) {
            val x = neck.fretAt(n)

            group.add(box(x = x, y = 0.0, z = FRET_HIGH / 2, sx = FRET_THICK, sy = neck.widthAt(x), sz = FRET_HIGH, material = metal))
        }

        // the dots between the frets, two at the twelfth
        for (n in DOTS) {
            val x = (neck.fretAt(n - 1) + neck.fretAt(n)) / 2
            val across = if (n % 12 == 0) listOf(-neck.widthAt(x) / 5, neck.widthAt(x) / 5) else listOf(0.0)

            for (y in across) {
                group.add(disc(x = x, y = y, z = 0.0002, radius = DOT_RADIUS, material = pearl))
            }
        }

        // the body beyond the neck, its top below the board, and the bridge
        val slab = Three.addon.createCylinderGeometry(radiusTop = 1.0, radiusBottom = 1.0, height = 1.0, radialSegments = 48)
        val body = Three.addon.createMesh(slab, wood)

        body.rotation.x = PI / 2
        body.scale.set(BODY_LONG, BODY_DEEP, BODY_WIDE)
        body.position.set(neck.scale * BODY_AT, 0.0, -BODY_TOP - BODY_DEEP / 2)
        group.add(body)
        group.add(
            box(
                x = neck.scale,
                y = 0.0,
                z = -BODY_TOP + BRIDGE_HIGH / 2,
                sx = 0.012,
                sy = neck.bridgeSpread * 1.6,
                sz = BRIDGE_HIGH,
                material = metal,
            )
        )

        // the strings, from the nut to the bridge, the low ones thicker
        for (s in 0 until neck.strings) {
            val from = Vec3(x = 0.0, y = neck.stringAt(s, 0.0), z = neck.height)
            val to = Vec3(x = neck.scale, y = neck.stringAt(s, neck.scale), z = neck.height)
            val radius = STRING_THIN + (STRING_THICK - STRING_THIN) * (neck.strings - 1 - s) / (neck.strings - 1).coerceAtLeast(1)

            group.add(segment(from = from, to = to, radius = radius, material = string))
        }

        // a glowing dot for each string, under its stop while it is held
        val glow = material(colour = GLOW, roughness = 0.4, metalness = 0.0)

        glow.asDynamic().emissive = Three.addon.createColor(GLOW)

        dots = (0 until neck.strings).map {
            val ball = Three.addon.createSphereGeometry(radius = DOT_GLOW, widthSegments = 16, heightSegments = 10)
            val dot = Three.addon.createMesh(ball, glow)

            dot.visible = false
            group.add(dot)
            dot
        }

        val hand = HandBodies(skeleton)

        group.add(hand.group)
        bodies = hand
        scene.add(group)
        instrument = group
        built = neck
        builtSkeleton = skeleton
    }

    /** A directional light of [colour] from ([x], [y], [z]) toward the neck. */
    private fun light(scene: Scene, colour: Int, intensity: Double, x: Double, y: Double, z: Double) {
        val light = Three.addon.createDirectionalLight(colour, intensity)

        light.position.set(x, y, z)
        light.target.position.set(0.0, 0.0, 0.0)
        scene.add(light)
        scene.add(light.target)
    }

    /**
     * One frame, [deltaMs] after the one before: the camera where the orbit has it (following the hand), the hand
     * where the clock has it, the held stops lit.
     */
    private fun step(deltaMs: Double) {
        val lens = camera ?: return
        val stage = scene ?: return

        if (built != props.neck || builtSkeleton !== props.hand.skeleton) {
            buildInstrument(scene = stage, neck = props.neck, skeleton = props.hand.skeleton)
        }

        val made = bodies ?: return
        val now = props.hand.at(props.clock())
        // the camera follows the wrist along the neck (the neck's x runs to the world's left, from the middle fret),
        // easing toward it alike at any frame rate
        val along = props.neck.fretAt(MIDDLE_FRET) - now.wrist.x
        val was = pointer.orbit
        // NaN-guard: a frame's time of no number (or none) moves the camera not at all
        val share = if (deltaMs > 0.0) 1.0 - exp(-deltaMs / FOLLOW_MS) else 0.0

        pointer.orbit = was.copy(target = Vec3(x = was.target.x + (along - was.target.x) * share, y = 0.0, z = 0.0))

        val orbit = pointer.orbit
        val eye = orbit.eye()

        lens.position.set(eye.x, eye.y, eye.z)
        lens.lookAt(orbit.target.x, orbit.target.y, orbit.target.z)

        made.updatePlaced(pose = now.pose, side = Side.L, origin = now.wrist, basis = now.basis, frames = false)

        dots.forEachIndexed { s, dot ->
            val stop = now.pressed.keys.firstOrNull { it.string == s }

            dot.visible = stop != null

            if (stop != null) {
                val at = props.neck.pressAt(stop)

                dot.position.set(at.x, at.y, props.neck.height)
            }
        }
    }

    /** A plain material of [colour]. */
    private fun material(colour: Int, roughness: Double, metalness: Double): MeshStandardMaterial =
        Three.addon.createMeshStandardMaterial(jsObject {
            color = colour
            this.roughness = roughness
            this.metalness = metalness
        })

    /** A box of [sx] by [sy] by [sz] centred at ([x], [y], [z]). */
    private fun box(x: Double, y: Double, z: Double, sx: Double, sy: Double, sz: Double, material: MeshStandardMaterial): Mesh {
        val mesh = Three.addon.createMesh(Three.addon.createBoxGeometry(width = sx, height = sy, depth = sz), material)

        mesh.position.set(x, y, z)

        return mesh
    }

    /** A flat disc of [radius] lying on the board at ([x], [y], [z]). */
    private fun disc(x: Double, y: Double, z: Double, radius: Double, material: MeshStandardMaterial): Mesh {
        val geometry = Three.addon.createCylinderGeometry(radiusTop = radius, radiusBottom = radius, height = 0.0004, radialSegments = 20)
        val mesh = Three.addon.createMesh(geometry, material)

        mesh.rotation.x = PI / 2
        mesh.position.set(x, y, z)

        return mesh
    }

    /**
     * A slab along x from [from] to [to], [near] wide at its start and [far] at its end (centred on y = 0), from
     * [bottom] up to [top].
     */
    private fun taper(
        from: Double,
        to: Double,
        near: Double,
        far: Double,
        top: Double,
        bottom: Double,
        material: MeshStandardMaterial,
    ): Mesh {
        val geometry = Three.addon.createBoxGeometry(width = 1.0, height = 1.0, depth = 1.0)
        val position = geometry.asDynamic().attributes.position
        val count = (position.count as Number).toInt()

        for (i in 0 until count) {
            val share = (position.getX(i) as Number).toDouble() + 0.5
            val across = (position.getY(i) as Number).toDouble()
            val up = (position.getZ(i) as Number).toDouble() + 0.5

            position.setXYZ(i, from + (to - from) * share, across * (near + (far - near) * share), bottom + (top - bottom) * up)
        }

        position.needsUpdate = true
        geometry.asDynamic().computeVertexNormals()

        return Three.addon.createMesh(geometry, material)
    }

    /** A thin cylinder of [radius] from [from] to [to]. */
    private fun segment(from: Vec3, to: Vec3, radius: Double, material: MeshStandardMaterial): Mesh {
        val geometry = Three.addon.createCylinderGeometry(radiusTop = radius, radiusBottom = radius, height = 1.0, radialSegments = 8)
        val mesh = Three.addon.createMesh(geometry, material)
        val along = to - from
        val dir = along * (1.0 / along.length())
        val helper = if (abs(dir.z) < 0.9) Vec3.Z else Vec3.X
        val side = helper.cross(dir).let { it * (1.0 / it.length()) }
        val other = side.cross(dir)
        val matrix = mat4()
        val middle = from + along * 0.5

        matrix.makeBasis(vec(side.x, side.y, side.z), vec(along.x, along.y, along.z), vec(other.x, other.y, other.z))
        matrix.asDynamic().setPosition(middle.x, middle.y, middle.z)
        mesh.asDynamic().matrixAutoUpdate = false
        mesh.asDynamic().matrix.copy(matrix)

        return mesh
    }

    /** The picture follows the box's size. */
    private fun resize() {
        val element = dom?.unsafeCast<HTMLElement>() ?: return
        val width = element.clientWidth
        val height = element.clientHeight

        if (width <= 0 || height <= 0) {
            return
        }

        renderer?.setSize(width, height)
        camera?.let {
            it.aspect = width.toDouble() / height.toDouble()
            it.updateProjectionMatrix()
        }
    }

    private companion object {
        /** The ground's colour behind the guitar. */
        const val GROUND = 0x262a34

        const val BOARD = 0x2a1a12
        const val WOOD = 0x7a4a26
        const val FRET_METAL = 0xc8c8c0
        const val STRING_METAL = 0xd8d4c8
        const val PEARL = 0xe8e2d4
        const val GLOW = 0xffb040

        /** The fret at the world's middle. */
        const val MIDDLE_FRET = 6

        /** How quickly the camera's target follows the hand: to 1/e of the way left in this many milliseconds. */
        const val FOLLOW_MS = 200.0

        /** The board runs this far past its last fret, in metres. */
        const val END_PAST = 0.03

        const val BOARD_THICK = 0.006
        const val NUT_THICK = 0.005
        const val NUT_HIGH = 0.0045
        const val FRET_THICK = 0.0024
        const val FRET_HIGH = 0.0012
        const val DOT_RADIUS = 0.0032
        const val DOT_GLOW = 0.0035
        const val STRING_THIN = 0.00025
        const val STRING_THICK = 0.0006

        /** Where the frets with dots are. */
        val DOTS = listOf(3, 5, 7, 9, 12, 15)

        /** The body: its middle as a share of the scale from the nut, its half length, half width, depth, its top below the board. */
        const val BODY_AT = 0.86
        const val BODY_LONG = 0.2
        const val BODY_WIDE = 0.17
        const val BODY_DEEP = 0.045
        const val BODY_TOP = 0.012
        const val BRIDGE_HIGH = 0.014
    }
}
