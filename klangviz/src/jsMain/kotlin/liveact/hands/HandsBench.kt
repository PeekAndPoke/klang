/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.hands

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.workshop.threejs.ToneMapping
import io.peekandpoke.klang.workshop.threejs.asPerspectiveCamera
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.toneMapping
import io.peekandpoke.kraft.addons.registry.AddonRegistry.Companion.addons
import io.peekandpoke.kraft.addons.threejs.ThreeJs
import io.peekandpoke.kraft.addons.threejs.ThreeJsAddon
import io.peekandpoke.kraft.addons.threejs.ThreeJsContext
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.addons.threejs.threeJs
import io.peekandpoke.kraft.components.Component
import io.peekandpoke.kraft.components.Ctx
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.vdom.VDom
import kotlinx.browser.window
import kotlinx.html.Tag
import kotlinx.html.div
import kotlinx.html.style
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.MouseEvent

/**
 * The hands' bench: both hands drawn from their bones ([HandBodies]) in [right] and [left], with their joints' frames
 * where [frames], under a plain light, round which the camera goes ([Orbit]: drag to turn, the wheel to come nearer).
 */
@Suppress("FunctionName")
fun Tag.HandsBench(right: HandPose, left: HandPose, frames: Boolean) = comp(
    HandsBench.Props(right = right, left = left, frames = frames)
) {
    HandsBench(it)
}

/**
 * The hands' bench as a component: it fills its box with the two hands, a key light from the front above, a cool
 * rim light from behind and a faint fill from below, on a dark ground. The poses are the app's ([Props]); the
 * camera is the bench's own, turned by a drag (a mouse, a pen or one finger) and brought nearer or farther by the
 * wheel. Everything it made is freed when it goes; the renderer and its context are Kraft's ([ThreeJs]).
 */
class HandsBench(ctx: Ctx<Props>) : Component<HandsBench.Props>(ctx) {

    data class Props(val right: HandPose, val left: HandPose, val frames: Boolean)

    @Suppress("unused")
    private val threeAddon: ThreeJsAddon? by subscribingTo(addons.threeJs)

    private var scene: Scene? = null
    private var renderer: WebGLRenderer? = null
    private var camera: PerspectiveCamera? = null
    private var bodies: HandBodies? = null

    /** What the bodies show now: drawn anew only when it changes. */
    private var shown: Props? = null

    private var orbit = Orbit()

    /** Where the pointer that turns the camera was last, while it is down; NaN while none is. */
    private var dragX = Double.NaN
    private var dragY = Double.NaN

    /**
     * Which pointer turns the camera, while one does: the first one down. Another (a second finger) is not listened
     * to, so two fingers on the screen do not pull the camera to and fro.
     */
    private var dragging: Int? = null

    /** The element the pointer is listened on, once built. */
    private var box: HTMLElement? = null

    private val onResize: (Event) -> Unit = { resize() }

    private val onPointerDown: (Event) -> Unit = { event ->
        val id = pointerIdOf(event)

        // the same pointer down again (its up was missed) starts its drag anew; another pointer is not listened to
        if (dragging == null || dragging == id) {
            val e = event.unsafeCast<MouseEvent>()

            dragging = id
            dragX = e.clientX.toDouble()
            dragY = e.clientY.toDouble()
            // the drag goes on outside the box; a pointer the browser does not know (a made-up one) is not captured
            runCatching { box?.asDynamic()?.setPointerCapture(id) }
        }
    }

    private val onPointerMove: (Event) -> Unit = { event ->
        if (dragging != null && pointerIdOf(event) == dragging) {
            val e = event.unsafeCast<MouseEvent>()
            val x = e.clientX.toDouble()
            val y = e.clientY.toDouble()

            orbit = orbit.dragged(dx = x - dragX, dy = y - dragY)
            dragX = x
            dragY = y
        }
    }

    /** The pointer that turns the camera is up, cancelled or lost its capture: the drag ends; another's does nothing. */
    private val onPointerUp: (Event) -> Unit = { event ->
        if (pointerIdOf(event) == dragging) {
            dragging = null
            dragX = Double.NaN
            dragY = Double.NaN
        }
    }

    private val onWheel: (Event) -> Unit = { event ->
        event.preventDefault()
        orbit = orbit.zoomed(delta = (event.asDynamic().deltaY as? Number)?.toDouble() ?: 0.0)
    }

    init {
        lifecycle {
            onMount {
                window.addEventListener("resize", onResize)
            }

            onUnmount {
                window.removeEventListener("resize", onResize)
                box?.let { listenTo(element = it, on = false) }
                box = null
                bodies = null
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
                onFrame = { step() },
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
        camera = ctx.camera.asPerspectiveCamera ?: error("The hands' bench camera is not a perspective camera")

        ctx.renderer.toneMapping = ToneMapping.ACESFilmicToneMapping
        ctx.renderer.setPixelRatio(minOf(window.devicePixelRatio, 2.0))
        ctx.scene.background = Three.addon.createColor(GROUND)

        // the key from the front above and to the side, the rim from behind, a faint fill from below
        ctx.scene.add(Three.addon.createAmbientLight(color = 0x5a6478, intensity = 1.1))
        light(ctx.scene, colour = 0xfff0dc, intensity = 3.4, x = 0.6, y = 1.2, z = 1.0)
        light(ctx.scene, colour = 0x8fb0ff, intensity = 2.4, x = -0.8, y = 0.6, z = -1.0)
        light(ctx.scene, colour = 0x8a7a70, intensity = 0.8, x = 0.0, y = -1.0, z = 0.6)

        val made = HandBodies(HandSkeleton())

        ctx.scene.add(made.group)
        bodies = made

        val element = dom?.unsafeCast<HTMLElement>()

        if (element != null) {
            listenTo(element = element, on = true)
            box = element
        }

        resize()
    }

    /** A directional light of [colour] from ([x], [y], [z]) toward the hands. */
    private fun light(scene: Scene, colour: Int, intensity: Double, x: Double, y: Double, z: Double) {
        val light = Three.addon.createDirectionalLight(colour, intensity)

        light.position.set(x, y, z)
        light.target.position.set(0.0, 0.1, 0.0)
        scene.add(light)
        scene.add(light.target)
    }

    /** One frame: the camera where the orbit has it, the hands drawn anew where their poses changed. */
    private fun step() {
        val lens = camera ?: return
        val made = bodies ?: return
        val eye = orbit.eye()

        lens.position.set(eye.x, eye.y, eye.z)
        lens.lookAt(orbit.target.x, orbit.target.y, orbit.target.z)

        if (shown != props) {
            made.update(right = props.right, left = props.left, frames = props.frames)
            shown = props
        }
    }

    /** The pointer's and the wheel's listeners on [element], added ([on]) or taken away. */
    private fun listenTo(element: HTMLElement, on: Boolean) {
        val pointer = listOf(
            "pointerdown" to onPointerDown,
            "pointermove" to onPointerMove,
            "pointerup" to onPointerUp,
            "pointercancel" to onPointerUp,
            "lostpointercapture" to onPointerUp,
        )

        if (on) {
            for ((type, listener) in pointer) {
                element.addEventListener(type, listener)
            }

            // the wheel's default (scrolling the page) is taken back, which a passive listener could not
            element.addEventListener("wheel", onWheel, js("({ passive: false })"))
        } else {
            for ((type, listener) in pointer) {
                element.removeEventListener(type, listener)
            }

            element.removeEventListener("wheel", onWheel)
        }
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
        /** A pointer event's pointer id; 0 where the event names none. */
        fun pointerIdOf(event: Event): Int = (event.asDynamic().pointerId as? Number)?.toInt() ?: 0

        /** The ground's colour behind the hands. */
        const val GROUND = 0x262a34
    }
}
