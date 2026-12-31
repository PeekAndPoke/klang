/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Breath
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.measures.HOME
import io.peekandpoke.klang.workshop.threejs.RenderTargetOptions
import io.peekandpoke.klang.workshop.threejs.WebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.createWebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.getRenderTarget
import io.peekandpoke.klang.workshop.threejs.info
import io.peekandpoke.klang.workshop.threejs.setRenderTarget
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject

/**
 * The rehearsal, the last thing before the show (KLANG-00580): with the band on the stage, the graphics card makes every program
 * of the [scene] ([programs]), and each land is drawn once ([pictures]), unseen, so its shapes and pictures are on the card.
 * Until 2026-12-31 the show's first picture did all of that at once and the page stood still for it (4.5 s with the
 * processor slowed six times), most of it waiting for some hundred programs.
 *
 * The [scene] is hidden while the show gets ready; it is shown only for the length of each call here, or three.js would
 * gather none of its lamps.
 */
internal class Rehearsal(
    private val renderer: WebGLRenderer,
    private val camera: PerspectiveCamera,
    private val scene: Scene,
    private val breath: Breath,
) {
    /**
     * Has every program of the scene made, for the screen and, where the floor is a mirror ([mirrored]), for its picture: a few at a
     * time ([MOST_ASKED]), each taken in as it is done, so nothing holds the page. Tells [done] how far it is, 0 to 1.
     */
    suspend fun programs(mirrored: Boolean, done: (Double) -> Unit) {
        val drawn = mutableListOf<dynamic>()

        scene.asDynamic().traverse { it: dynamic ->
            if (it.material != undefined) {
                drawn.add(it)
            }
        }

        // a picture of a pixel, to compile into as the mirror draws into its own
        val options = jsObject<RenderTargetOptions> { depthBuffer = false }
        val picture = if (mirrored) Three.addon.createWebGLRenderTarget(width = 1, height = 1, options = options) else null
        val taken: dynamic = js("new WeakSet()")

        try {
            // (what the stage asked for before, first)
            takeIn(taken = taken, most = MOST_ASKED)

            drawn.forEachIndexed { i, thing ->
                shown {
                    renderer.asDynamic().compile(thing, camera, scene)
                    picture?.let { into(it) { renderer.asDynamic().compile(thing, camera, scene) } }
                }
                breath.piece()
                takeIn(taken = taken, most = MOST_ASKED)
                done((i + 1.0) / (drawn.size + 1))
            }

            takeIn(taken = taken, most = 0)
        } finally {
            picture?.dispose()
        }

        done(1.0)
    }

    /**
     * Takes in ([taken]) three.js's programs that are done, frame by frame, until no more than [most] are still in the making.
     * `isReady` asks without waiting (where the browser can say, KHR_parallel_shader_compile; else it says yes, and the first
     * use waits), `getUniforms` is the first use. Chrome answers so only for the programs asked for last: with all hundred
     * asked for at once, the question for an old one waited until the card had worked off all of them (3.1 s).
     */
    private suspend fun takeIn(taken: dynamic, most: Int) {
        while (true) {
            // (read anew each time: one freed meanwhile, as by a turn of the fog, never says it is ready)
            val asked = renderer.info.asDynamic().programs.unsafeCast<Array<dynamic>>()
                .filter { !taken.has(it).unsafeCast<Boolean>() }
            var left = asked.size

            for (program in asked) {
                if (program.isReady().unsafeCast<Boolean>()) {
                    program.getUniforms()
                    taken.add(program)
                    left--
                    breath.piece()
                }
            }

            if (left <= most) {
                return
            }

            breath.frame()
        }
    }

    /**
     * Draws the stage once with each of [lands] ([with] has it stand there for the drawing), into a corner of the screen that is cleared
     * again before anyone sees it. Tells [done] how far it is, 0 to 1.
     */
    suspend fun pictures(lands: List<VistaLook>, with: (VistaLook, draw: () -> Unit) -> Unit, done: (Double) -> Unit) {
        val r: dynamic = renderer
        val viewport: dynamic = Three.addon.create<dynamic>("Vector4")

        lands.forEachIndexed { i, land ->
            breath.frame()

            // from where the show begins to look: what stands outside the picture would not be drawn
            camera.position.copy(HOME.pos)
            camera.lookAt(HOME.at)
            r.getViewport(viewport)

            try {
                r.setViewport(0, 0, WIDE, HIGH)
                shown { with(land) { renderer.render(scene, camera) } }
                r.clear()
            } finally {
                r.setViewport(viewport)
            }

            done((i + 1.0) / lands.size)
        }
    }

    /** Runs [work] with the scene shown. */
    private fun shown(work: () -> Unit) {
        val seen = scene.visible

        try {
            scene.visible = true
            work()
        } finally {
            scene.visible = seen
        }
    }

    /** Runs [work] with the renderer drawing into [picture], as the mirror does: another program than the screen's. */
    private fun into(picture: WebGLRenderTarget, work: () -> Unit) {
        val drawnTo = renderer.getRenderTarget()

        try {
            renderer.setRenderTarget(picture)
            work()
        } finally {
            renderer.setRenderTarget(drawnTo)
        }
    }

    companion object {
        /** So many programs may be in the making before the next is asked for. */
        private const val MOST_ASKED = 8

        /** The corner of the screen the lands are rehearsed in, in pixels. */
        private const val WIDE = 64
        private const val HIGH = 36
    }
}
