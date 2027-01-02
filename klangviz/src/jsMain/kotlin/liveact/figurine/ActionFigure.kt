/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.figurine

import io.peekandpoke.klang.viz.liveact.Score
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.workshop.threejs.asPerspectiveCamera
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.html.Tag
import kotlinx.html.div
import kotlinx.html.style
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.MouseEvent
import kotlin.math.hypot

/**
 * [player] as an action figure: on a round base, with the instrument they play in [score], turning slowly. A drag turns it
 * by hand; the small switch on its back turns its eyes off and on.
 *
 * [models] is the address of the folder that holds the figures (ending in a slash); [version] the figures' release, asked
 * for with each file (as for the live act). [onFigures]: told how many of the six figures' files have arrived, as each one
 * does. [onFailed]: told once where the figure could not be made (the picture stays dark then; the reason is in the
 * console).
 */
@Suppress("FunctionName")
fun Tag.ActionFigure(
    player: Player,
    score: Score,
    models: String,
    version: String,
    onFigures: ((count: Int, of: Int) -> Unit)? = null,
    onFailed: (() -> Unit)? = null,
) = comp(
    ActionFigure.Props(
        player = player,
        score = score,
        models = models,
        version = version,
        onFigures = onFigures,
        onFailed = onFailed,
    )
) {
    ActionFigure(it)
}

/**
 * The action figure as a component: it fills its box. Another [Props.player] handed in takes the place on the table at once: all
 * six are made together ([Figurine]). Which eyes are off is kept while the component is mounted. Everything it makes
 * is freed when it goes, as "Meet the Band" does it.
 */
class ActionFigure(ctx: Ctx<Props>) : Component<ActionFigure.Props>(ctx) {

    data class Props(
        val player: Player,
        val score: Score,
        val models: String,
        val version: String,
        val onFigures: ((count: Int, of: Int) -> Unit)? = null,
        val onFailed: (() -> Unit)? = null,
    )

    @Suppress("unused")
    private val threeAddon: ThreeJsAddon? by subscribingTo(addons.threeJs)

    private val scope = MainScope()

    private var figurine: Figurine? = null
    private var scene: Scene? = null
    private var renderer: WebGLRenderer? = null
    private var camera: PerspectiveCamera? = null

    /** Who stands on the table; null before the first. */
    private var shown: Player? = null

    private val table = Turntable(start = START)

    /** The pointer that holds the table, where it was last, and how far it has gone since it came down. */
    private var pointer: Int? = null
    private var lastX = 0.0
    private var lastY = 0.0
    private var gone = 0.0

    private var box: HTMLElement? = null

    private val onResize: (Event) -> Unit = { resize() }

    private val onDown: (Event) -> Unit = { event ->
        val e = event.unsafeCast<MouseEvent>()

        // one pointer at a time: a second finger is not listened to
        if (pointer == null && e.button.toInt() == 0) {
            pointer = idOf(event)
            lastX = e.clientX.toDouble()
            lastY = e.clientY.toDouble()
            gone = 0.0
            table.grab()
            // the drag goes on outside the box; a pointer the browser does not know (a made-up one) is not captured
            runCatching { box?.asDynamic()?.setPointerCapture(idOf(event)) }
        }
    }

    private val onMove: (Event) -> Unit = { event ->
        val e = event.unsafeCast<MouseEvent>()

        if (pointer == null) {
            box?.style?.cursor = if (onSwitch(e)) "pointer" else "grab"
        } else if (idOf(event) == pointer) {
            val dx = e.clientX - lastX

            gone += hypot(dx, e.clientY - lastY)
            lastX = e.clientX.toDouble()
            lastY = e.clientY.toDouble()

            // (the small way a finger slips in a tap is no drag)
            if (gone > TAP) {
                table.drag(dx)
                box?.style?.cursor = "grabbing"
            }
        }
    }

    private val onUp: (Event) -> Unit = { event ->
        if (idOf(event) == pointer) {
            if (event.type == "pointerup" && gone <= TAP && onSwitch(event.unsafeCast<MouseEvent>())) {
                figurine?.flip()
            }

            pointer = null
            table.release()
            box?.style?.cursor = "grab"
        }
    }

    private val listeners = listOf(
        "pointerdown" to onDown,
        "pointermove" to onMove,
        "pointerup" to onUp,
        "pointercancel" to onUp,
        "lostpointercapture" to onUp,
    )

    init {
        lifecycle {
            onMount {
                window.addEventListener("resize", onResize)
                box = dom?.unsafeCast<HTMLElement>()?.also { element ->
                    listeners.forEach { (type, listener) -> element.addEventListener(type, listener) }
                }
            }

            onUnmount {
                window.removeEventListener("resize", onResize)
                box?.let { element ->
                    listeners.forEach { (type, listener) -> element.removeEventListener(type, listener) }
                }
                box = null
                // the loading too, where it still runs: nothing is built after this
                scope.cancel()
                // the bodies get their suits back first: the scene frees what they wear
                figurine?.dispose()
                figurine = null
                scene?.disposeTree()
                scene = null
                // (the context itself Kraft gives up when its component stops, since Ultra 0.119.0, ULTRA-00348)
                renderer = null
            }
        }
    }

    override fun VDom.render() {
        div {
            // (pan-y: a swipe up or down still scrolls a page it stands in)
            style = "position: relative; width: 100%; height: 100%; overflow: hidden; background: #0a0d15; " +
                "touch-action: pan-y; cursor: grab; user-select: none;"

            ThreeJs(
                onReady = { ctx -> build(ctx) },
                onFrame = { frame -> step(dt = frame.deltaMs / 1000) },
                createCamera = { aspect ->
                    Three.addon = threeAddon ?: error("three.js is not loaded")

                    Three.addon.createPerspectiveCamera(fov = FOV, aspect = aspect, near = 0.1, far = 40.0)
                },
            )
        }
    }

    private fun build(ctx: ThreeJsContext) {
        renderer = ctx.renderer
        camera = ctx.camera.asPerspectiveCamera ?: error("The camera of the action figure is not a perspective camera")
        scene = ctx.scene
        ctx.renderer.setPixelRatio(minOf(window.devicePixelRatio, 2.0))
        // nothing is shown until the figure stands
        ctx.scene.visible = false

        scope.launch {
            try {
                figurine = Figurine.load(
                    scene = ctx.scene,
                    renderer = ctx.renderer,
                    score = props.score,
                    models = props.models,
                    version = props.version,
                    arrived = { count, of -> props.onFigures?.invoke(count, of) },
                )
                present()
                ctx.scene.visible = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                console.error("The action figure could not be made (its figures are looked for in '${props.models}')", e)
                props.onFailed?.invoke()
            }
        }
    }

    /** The one asked for onto the table, and the camera to where all of it is seen. */
    private fun present() {
        figurine?.present(props.player)
        shown = props.player
        resize()
    }

    private fun step(dt: Double) {
        val figure = figurine ?: return

        if (shown != null && shown != props.player) {
            present()
        }

        table.step(dt)
        figure.turn(table.angle)
    }

    private fun onSwitch(event: MouseEvent): Boolean {
        val rect = box?.getBoundingClientRect() ?: return false
        val lens = camera ?: return false

        return figurine?.onSwitch(
            x = (event.clientX - rect.left) / rect.width * 2 - 1,
            y = 1 - (event.clientY - rect.top) / rect.height * 2,
            camera = lens,
        ) == true
    }

    /** The picture follows the box's size, and the camera stands where the figure and its base fill it. */
    private fun resize() {
        val element = dom?.unsafeCast<HTMLElement>() ?: return
        val width = element.clientWidth
        val height = element.clientHeight

        if (width <= 0 || height <= 0) {
            return
        }

        renderer?.setSize(width, height)
        camera?.let { lens ->
            val figure = figurine

            lens.aspect = width.toDouble() / height.toDouble()

            if (figure != null) {
                // (seen from a little above, the base's near and far edge add to the height)
                val away = ROOM * figureDistance(
                    radius = figure.radius,
                    height = figure.height + 2 * figure.radius * ABOVE,
                    fov = FOV,
                    aspect = lens.aspect,
                )

                lens.position.set(0.0, figure.height / 2 + away * ABOVE, away)
                lens.lookAt(0.0, figure.height / 2, 0.0)
            }

            lens.updateProjectionMatrix()
        }
    }

    private companion object {
        /** The lens, in degrees from top to bottom: a long one, as a small thing is photographed. */
        const val FOV = 24.0

        /** The room left round the figure, and how far above its middle the camera stands, as a share of how far off. */
        const val ROOM = 1.08
        const val ABOVE = 0.16

        /** How the table stands at first, in radians: turned a little to a side. */
        const val START = -0.35

        /** How far a pointer may slip, in pixels, and still have tapped. */
        const val TAP = 6.0

        fun idOf(event: Event): Int = (event.asDynamic().pointerId as? Number)?.toInt() ?: 0
    }
}
