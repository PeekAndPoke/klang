/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeSorted
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.Rehearsal
import io.peekandpoke.klang.viz.liveact.stage.VistaLook
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

/** The rehearsal before the show (KLANG-00580). */
class RehearsalSpec : StringSpec({

    "every program is asked for in the shown scene, for the screen and the mirror, and none is used before it is ready" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val compiled = mutableListOf<String>()
            val used = mutableListOf<String>()
            val told = mutableListOf<Double>()
            val renderer: dynamic = js("({ target: null })")

            // a program is ready only when it has been asked so often
            fun program(name: String, readyAt: Int, onAsked: () -> Unit = {}): dynamic {
                val it: dynamic = js("({})")
                var asked = 0

                it.isReady = {
                    if (++asked == 4) {
                        onAsked()
                    }

                    asked >= readyAt
                }
                it.getUniforms = { used.add("$name after $asked") }

                return it
            }

            renderer.info = js("({})")
            // the last is freed while the rehearsal waits for it frame by frame (with the slow one's fourth asking)
            val slow = program(name = "slow", readyAt = 5) {
                renderer.info.programs = renderer.info.programs.unsafeCast<Array<dynamic>>().sliceArray(0..1)
            }

            renderer.info.programs =
                arrayOf(program(name = "quick", readyAt = 1), slow, program(name = "freed", readyAt = Int.MAX_VALUE))
            renderer.getRenderTarget = { renderer.target }
            renderer.setRenderTarget = { to: dynamic -> renderer.target = to }
            renderer.compile = { _: dynamic, _: dynamic, lamps: dynamic ->
                compiled.add("${if (renderer.target == null) "screen" else "mirror"} ${lamps.visible}")
            }

            scene.add(three.create("Mesh"))
            scene.visible = false

            // (waiting for the freed one would never end)
            withTimeout(3.seconds) {
                rehearsal(renderer = renderer, scene = scene).programs(mirrored = true) { told.add(it) }
            }

            compiled shouldBe listOf("screen true", "mirror true")
            used shouldBe listOf("quick after 1", "slow after 5")
            told.shouldBeSorted()
            told.last() shouldBe 1.0
            scene.visible shouldBe false
            (renderer.target == null) shouldBe true
        }
    }

    "only a few programs are in the making at a time" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val renderer: dynamic = js("({ info: { programs: [] } })")
            var making = 0
            var most = 0

            renderer.compile = { _: dynamic, _: dynamic, _: dynamic ->
                val program: dynamic = js("({})")
                var asked = 0

                program.isReady = { ++asked >= 20 }
                program.getUniforms = { making-- }
                renderer.info.programs.push(program)
                making++
                most = maxOf(most, making)
            }

            repeat(40) { scene.add(three.create("Mesh")) }

            rehearsal(renderer = renderer, scene = scene).programs(mirrored = false) {}

            making shouldBe 0
            most shouldBeLessThan 12
        }
    }

    "each land is drawn once in a corner, wiped again, and the screen is whole after it" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val did = mutableListOf<String>()
            val renderer: dynamic = js("({ port: 'whole' })")

            renderer.getViewport = { into: dynamic -> into.kept = renderer.port }
            renderer.setViewport = { x: dynamic, _: dynamic, wide: dynamic, _: dynamic ->
                renderer.port = if (wide == undefined) x.kept else "corner"
            }
            renderer.render = { what: dynamic, _: dynamic -> did.add("drawn ${renderer.port} ${what.visible}") }
            renderer.clear = { did.add("wiped") }
            scene.visible = false

            rehearsal(renderer = renderer, scene = scene).pictures(
                lands = listOf(VistaLook.Wall, VistaLook.Garden),
                with = { land, draw ->
                    did.add(land.name)
                    draw()
                },
                done = {},
            )

            did shouldBe listOf("Wall", "drawn corner true", "wiped", "Garden", "drawn corner true", "wiped")
            (renderer.port == "whole") shouldBe true
            scene.visible shouldBe false
        }
    }
})

private fun rehearsal(renderer: dynamic, scene: Scene) = Rehearsal(
    renderer = renderer.unsafeCast<WebGLRenderer>(),
    camera = Three.addon.createPerspectiveCamera(fov = 35.0, aspect = 1.5, near = 1.0, far = 100.0),
    scene = scene,
    breath = Breath(),
)
