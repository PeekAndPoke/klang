/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.walk

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.band.figure.FootPose
import io.peekandpoke.klang.viz.liveact.band.figure.Hold
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.figure.WalkArm
import io.peekandpoke.klang.viz.liveact.band.figure.WalkStyle
import io.peekandpoke.klang.viz.liveact.band.figure.Walker
import io.peekandpoke.klang.viz.liveact.band.figure.walk
import io.peekandpoke.klang.viz.liveact.band.figure.walkArmOf
import io.peekandpoke.klang.viz.liveact.band.figure.walkBodyOf
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.members.Members
import io.peekandpoke.klang.viz.liveact.band.notstrom.Notstrom
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.hands.Orbit
import io.peekandpoke.klang.viz.liveact.hands.OrbitPointer
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.ShadowMapType
import io.peekandpoke.klang.workshop.threejs.ToneMapping
import io.peekandpoke.klang.workshop.threejs.asPerspectiveCamera
import io.peekandpoke.klang.workshop.threejs.createCircleGeometry
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.gltfLoader
import io.peekandpoke.klang.workshop.threejs.toneMapping
import io.peekandpoke.klang.workshop.threejs.tuneShadow
import io.peekandpoke.kraft.addons.registry.AddonRegistry.Companion.addons
import io.peekandpoke.kraft.addons.threejs.ThreeJs
import io.peekandpoke.kraft.addons.threejs.ThreeJsAddon
import io.peekandpoke.kraft.addons.threejs.ThreeJsContext
import io.peekandpoke.kraft.addons.threejs.js.DirectionalLight
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Object3D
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.html.Tag
import kotlinx.html.div
import kotlinx.html.style
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor

/**
 * The walk's bench (KLANG-00500, the page `/dev/walk`): [player]'s figure walking round the [track] as the walk model
 * has it ([Walker] with [style]), at the time [clock] gives (seconds); the points of the soles held on the floor
 * marked where [marks]; the [camera] going with the figure or standing ([BenchCamera]). [models] and [version]:
 * where the figures lie and their release, as for the show.
 */
@Suppress("FunctionName")
fun Tag.WalkBench(
    player: Player,
    track: WalkTrack,
    style: WalkStyle,
    marks: Boolean,
    camera: BenchCamera,
    models: String,
    version: String,
    clock: () -> Double,
) = comp(
    WalkBench.Props(
        player = player,
        track = track,
        style = style,
        marks = marks,
        camera = camera,
        models = models,
        version = version,
        clock = clock,
    )
) {
    WalkBench(it)
}

/**
 * How the walk bench's camera goes (the maintainer, 2026-11-29: "the camera should not automatically follow ... or at
 * least there is a setting"). A drag turns it and the wheel brings it nearer in each.
 */
enum class BenchCamera(val label: String) {
    /** With the figure's way on the floor, exactly: on the straight line the figure stays put and the floor goes by. */
    With("Goes with"),

    /** After the figure's hips, easing (a quarter of a second behind). */
    After("Eases after"),

    /** Where it is: the figure walks by. */
    Still("Stands still"),
}

/**
 * The walk's bench as a component: a wide grey floor with the track's line on it, a light from above that throws the
 * figure's shadow, and the figure, loaded and dressed as the show does it. The camera goes round the figure
 * ([OrbitPointer]: drag to turn, the wheel to come nearer) and goes along with it or stands ([BenchCamera]). On the
 * straight line, which has no end, the floor and its line go along by whole metres: they look the same at every metre.
 * Everything it made is freed when it goes.
 */
class WalkBench(ctx: Ctx<Props>) : Component<WalkBench.Props>(ctx) {

    data class Props(
        val player: Player,
        val track: WalkTrack,
        val style: WalkStyle,
        val marks: Boolean,
        val camera: BenchCamera,
        val models: String,
        val version: String,
        val clock: () -> Double,
    )

    @Suppress("unused")
    private val threeAddon: ThreeJsAddon? by subscribingTo(addons.threeJs)

    private val scope = MainScope()

    private var scene: Scene? = null
    private var renderer: WebGLRenderer? = null
    private var camera: PerspectiveCamera? = null
    private var sun: DirectionalLight? = null
    private var floor: Object3D? = null

    /** The figure shown, and whose it is; the one being loaded. */
    private var rig: Rig? = null
    private var rigOf: Player? = null
    private var loading: Player? = null

    /** The walk for the figure and the style, made anew when either changes. */
    private var walker: Walker? = null

    /** The figure's arm as the walk swings it, measured with the walk's body. */
    private var arm: WalkArm? = null

    /** The track's line on the floor, and for which shape. */
    private var line: Object3D? = null
    private var lineOf: TrackShape? = null

    /** A mark for each foot where its sole is held on the floor. */
    private val markOf = mutableMapOf<Side, Mesh>()
    /** The marks' looks by the point held (made once three.js is there, in [build]; freed when the bench goes). */
    private var looks: Map<Hold, MeshStandardMaterial> = emptyMap()

    // (from the side and a little ahead of a figure on the straight line, going along +x)
    private val pointer = OrbitPointer(Orbit(target = Vec3(0.0, 0.9, 0.0), yaw = 0.5, pitch = 0.12, distance = 3.0))
    private var listenedOn: HTMLElement? = null

    private val onResize: (Event) -> Unit = { resize() }

    init {
        lifecycle {
            onMount {
                window.addEventListener("resize", onResize)
                dom?.unsafeCast<HTMLElement>()?.let {
                    pointer.listenTo(element = it, on = true)
                    listenedOn = it
                }
            }

            onUnmount {
                window.removeEventListener("resize", onResize)
                listenedOn?.let { pointer.listenTo(element = it, on = false) }
                listenedOn = null
                scope.cancel()
                rig = null
                // a mark wears one look at a time: the scene frees that one, the others are freed here
                looks.values.forEach { it.dispose() }
                looks = emptyMap()
                scene?.disposeTree()
                scene = null
                renderer = null
            }
        }
    }

    override fun VDom.render() {
        div {
            style = "position: relative; width: 100%; height: 100%; overflow: hidden; background: #262a34; " +
                "touch-action: none; cursor: grab;"

            ThreeJs(
                onReady = { ctx -> build(ctx) },
                onFrame = { frame -> step(deltaMs = frame.deltaMs) },
                createCamera = { aspect ->
                    Three.addon = threeAddon ?: error("three.js is not loaded")

                    Three.addon.createPerspectiveCamera(fov = 40.0, aspect = aspect, near = 0.05, far = 60.0)
                },
            )
        }
    }

    private fun look(colour: Int): MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject {
        color = colour
        roughness = 0.5
    }).also {
        it.asDynamic().emissive = Three.addon.createColor(colour)
        it.asDynamic().emissiveIntensity = 0.8
    }

    private fun build(ctx: ThreeJsContext) {
        renderer = ctx.renderer
        scene = ctx.scene
        camera = ctx.camera.asPerspectiveCamera ?: error("The walk bench camera is not a perspective camera")

        ctx.renderer.toneMapping = ToneMapping.ACESFilmicToneMapping
        ctx.renderer.setPixelRatio(minOf(window.devicePixelRatio, 2.0))
        ctx.renderer.shadowMap.enabled = true
        ctx.renderer.shadowMap.type = ShadowMapType.PCFShadowMap
        ctx.scene.background = Three.addon.createColor(GROUND)

        val floor = Three.addon.createMesh(
            Three.addon.createPlaneGeometry(FLOOR, FLOOR),
            Three.addon.createMeshStandardMaterial(jsObject {
                color = FLOOR_COLOUR
                roughness = 0.9
                metalness = 0.0
            }),
        )

        floor.rotation.x = -PI / 2
        floor.receiveShadow = true
        ctx.scene.add(floor)
        this.floor = floor

        ctx.scene.add(Three.addon.createAmbientLight(color = 0x6a7488, intensity = 1.4))

        val light = Three.addon.createDirectionalLight(0xfff0dc, 3.0)

        light.castShadow = true
        light.tuneShadow(mapSize = 2048, bias = -0.0005)
        light.asDynamic().shadow.camera.left = -2.5
        light.asDynamic().shadow.camera.right = 2.5
        light.asDynamic().shadow.camera.top = 2.5
        light.asDynamic().shadow.camera.bottom = -2.5
        light.asDynamic().shadow.camera.near = 0.5
        light.asDynamic().shadow.camera.far = 12.0
        light.asDynamic().shadow.camera.updateProjectionMatrix()
        ctx.scene.add(light)
        ctx.scene.add(light.target)
        sun = light

        val back = Three.addon.createDirectionalLight(0x8fb0ff, 1.4)

        back.position.set(-3.0, 2.0, -4.0)
        ctx.scene.add(back)

        looks = mapOf(Hold.Heel to look(HEEL), Hold.Sole to look(FLAT), Hold.Ball to look(BALL))

        for (side in Side.entries) {
            val mark = Three.addon.createMesh(
                Three.addon.createSphereGeometry(radius = MARK, widthSegments = 16, heightSegments = 10),
                looks.getValue(Hold.Sole),
            )

            mark.visible = false
            ctx.scene.add(mark)
            markOf[side] = mark
        }

        resize()
    }

    /** Loads [player]'s figure and puts it in the scene, in place of the one there. */
    private fun load(player: Player, stage: Scene) {
        loading = player

        scope.launch {
            try {
                val query = "?v=" + js("encodeURIComponent")(props.version).unsafeCast<String>()
                val loaded = Three.addon.gltfLoader().load("${props.models}${Members.of(player).figure}$query")

                if (loading != player) {
                    // another member was asked for while this one came: it is not shown
                    loaded.scene.disposeTree()

                    return@launch
                }

                rig?.let {
                    stage.remove(it.root)
                    it.root.disposeTree()
                }

                val figure = loaded.scene

                figure.traverse { o -> o.castShadow = true }
                stage.add(figure)

                val made = Rig(figure)

                Notstrom.dress(player = player, rig = made)
                rig = made
                rigOf = player
                walker = null
                arm = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                console.warn("The walk's bench: the figure could not be loaded", e)
            }
        }
    }

    /** The track's line on the floor: a dot every so often. */
    private fun drawLine(stage: Scene, shape: TrackShape) {
        line?.let {
            stage.remove(it)
            it.disposeTree()
        }

        val group = Three.addon.createGroup()
        val dot = Three.addon.createCircleGeometry(radius = 0.012, segments = 10)
        val material = Three.addon.createMeshStandardMaterial(jsObject {
            color = LINE
            roughness = 1.0
        })
        // the straight line from as far behind to as far ahead as the floor goes (both go along with the figure)
        var far = if (shape == TrackShape.Straight) -FLOOR / 2 else 0.0
        val end = if (shape == TrackShape.Straight) FLOOR / 2 else shape.length

        while (far < end) {
            val spot = shape.spotAt(far)
            val mesh = Three.addon.createMesh(dot, material)

            mesh.rotation.x = -PI / 2
            mesh.position.set(spot.x, 0.001, spot.z)
            group.add(mesh)
            far += LINE_EVERY
        }

        stage.add(group)
        line = group
        lineOf = shape
    }

    private fun step(deltaMs: Double) {
        val lens = camera ?: return
        val stage = scene ?: return

        if (rigOf != props.player && loading != props.player) {
            load(props.player, stage)
        }

        if (lineOf != props.track.shape) {
            drawLine(stage, props.track.shape)
        }

        val figure = rig
        val t = props.clock()

        if (figure != null) {
            // the body is measured once per figure (it reads every point of the skin); a new style takes it over
            val made = walker
            val model = when {
                made == null -> Walker(body = walkBodyOf(figure), style = props.style).also { walker = it }
                made.style != props.style -> Walker(body = made.body, style = props.style).also { walker = it }
                else -> made
            }
            val spot = props.track.spotAt(t)
            val pose = model.at(props.track, t)

            val swung = arm ?: walkArmOf(figure).also { arm = it }

            figure.walk(pose = pose, spot = spot)
            arms(rig = figure, arm = swung, swing = pose.swing, style = props.style)
            figure.update()

            for ((side, foot) in pose.feet) {
                mark(side, foot)
            }

            // the camera goes with the figure's way, exactly, or eases after its hips alike at any frame rate, or stands;
            // the light and its shadow go along
            val hips = vec(spot.x, 0.9 * figure.s, spot.z)
            val was = pointer.orbit
            // NaN-guard: a frame's time of no number moves the camera not at all
            val share = when (props.camera) {
                BenchCamera.With -> 1.0
                BenchCamera.After -> if (deltaMs > 0.0) 1.0 - exp(-deltaMs / FOLLOW_MS) else 0.0
                BenchCamera.Still -> 0.0
            }

            pointer.orbit = was.copy(
                target = Vec3(
                    x = was.target.x + (hips.x - was.target.x) * share,
                    y = hips.y,
                    z = was.target.z + (hips.z - was.target.z) * share,
                ),
            )

            // on the straight line the floor and its line go along by whole metres (they look the same at each); on the
            // others they stay
            val shift = if (props.track.shape == TrackShape.Straight) floor(spot.x / TILE) * TILE else 0.0

            floor?.position?.x = shift
            line?.position?.x = shift

            val light = sun

            if (light != null) {
                light.position.set(spot.x + 2.0, 5.0, spot.z + 2.5)
                light.target.position.set(spot.x, 0.0, spot.z)
                light.target.asDynamic().updateMatrixWorld()
            }
        }

        val orbit = pointer.orbit
        val eye = orbit.eye()

        lens.position.set(eye.x, eye.y, eye.z)
        lens.lookAt(orbit.target.x, orbit.target.y, orbit.target.z)
    }

    /**
     * The arms hanging by the sides and swinging against the legs ([swing]: 1 as the left foot lands ahead), the
     * elbows never straight ([WalkArm.wristAt], as the [style] has them). Reached from where the shoulder is now,
     * once the hips have come down and the body has answered them: from the shoulder at rest the arm would reach as
     * much nearer as the hips came down, and its elbow bend with every step.
     */
    private fun arms(rig: Rig, arm: WalkArm, swing: Double, style: WalkStyle) {
        for (side in Side.entries) {
            val wrist = arm.wristAt(side = side, swing = swing, style = style)
            val rest = vec(side.sign * arm.shoulder.x, arm.shoulder.y, arm.shoulder.z)
            // the wrist from the shoulder, turned as the figure faces
            val reach = rig.root.localToWorld(vec(wrist.x, wrist.y, wrist.z)).sub(rig.root.localToWorld(rest.clone()))
            val target = rig.at("elbow$side").add(reach)

            rig.hand(side = side, target = target, pole = rig.dir(0.3 * side.sign, -0.3, -1.0))
        }
    }

    /** The mark of [side]'s foot: at the point held on the floor, its colour by which (heel, sole, ball); none in the air. */
    private fun mark(side: Side, foot: FootPose) {
        val mark = markOf[side] ?: return
        val held = foot.planted

        mark.visible = props.marks && held != null

        if (held == null) {
            return
        }

        mark.position.set(held.x, held.y + MARK, held.z)
        foot.hold?.let { hold -> looks[hold]?.let { mark.material = it } }
    }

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
        const val GROUND = 0x262a34
        const val FLOOR = 40.0
        const val FLOOR_COLOUR = 0x5b606b
        const val LINE = 0x9aa2b2
        const val LINE_EVERY = 0.1

        /** By how much the floor and its line go along on the straight line: a whole number of the line's dots. */
        const val TILE = 1.0

        /** The marks' colours: the heel's roll, the flat sole, the ball's roll. */
        const val HEEL = 0xff9a3c
        const val FLAT = 0x4cd07d
        const val BALL = 0x4cb8ff
        const val MARK = 0.014

        /** How fast the camera follows the figure, in milliseconds. */
        const val FOLLOW_MS = 250.0
    }
}
