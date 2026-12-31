/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.kotest.matchers.types.shouldNotBeSameInstanceAs
import io.peekandpoke.klang.viz.liveact.lights.FrontLight
import io.peekandpoke.klang.viz.liveact.lights.Lamp
import io.peekandpoke.klang.viz.liveact.lights.LampGroup
import io.peekandpoke.klang.viz.liveact.lights.ShadowQuality
import io.peekandpoke.klang.viz.liveact.lights.WorldLook
import io.peekandpoke.klang.viz.liveact.lights.WorldTime
import io.peekandpoke.klang.viz.liveact.measures.STAGE_FAR
import io.peekandpoke.klang.viz.liveact.measures.StageEdge
import io.peekandpoke.klang.viz.liveact.stage.AroundLook
import io.peekandpoke.klang.viz.liveact.stage.BackWall
import io.peekandpoke.klang.viz.liveact.stage.FarScene
import io.peekandpoke.klang.viz.liveact.stage.Fence
import io.peekandpoke.klang.viz.liveact.stage.FloorLook
import io.peekandpoke.klang.viz.liveact.stage.FogQuality
import io.peekandpoke.klang.viz.liveact.stage.HazeLook
import io.peekandpoke.klang.viz.liveact.stage.LAND_DEFINES
import io.peekandpoke.klang.viz.liveact.stage.LookVariants
import io.peekandpoke.klang.viz.liveact.stage.PLATEAU
import io.peekandpoke.klang.viz.liveact.stage.ReflectionQuality
import io.peekandpoke.klang.viz.liveact.stage.Stage
import io.peekandpoke.klang.viz.liveact.stage.StageLook
import io.peekandpoke.klang.viz.liveact.stage.Toolbox
import io.peekandpoke.klang.viz.liveact.stage.UnderworldLook
import io.peekandpoke.klang.viz.liveact.stage.VistaLook
import io.peekandpoke.klang.viz.liveact.stage.landDefines
import io.peekandpoke.klang.viz.liveact.theatre.CrowdPlaces
import io.peekandpoke.klang.workshop.threejs.createWebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.fog
import io.peekandpoke.klang.workshop.threejs.isLight
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import kotlinx.browser.window
import kotlinx.coroutines.delay
import kotlin.js.Promise

/**
 * A renderer that draws nothing: the test browser has no graphics card to draw on, and a stage only sets a few
 * things on its renderer. Its card offers no extensions, so the fog is worked out for every pixel. It notes where it
 * draws: `target`, the picture it draws into now (null: the screen), and `drawn`, every picture it drew into, in turn.
 */
private fun standInRenderer(): WebGLRenderer {
    val renderer: dynamic = js(
        "({ shadowMap: {}, domElement: { height: 520 }, setPixelRatio: function () {}, getPixelRatio: function () { return 1; }, " +
            "extensions: { has: function () { return false; } }, " +
            "target: null, drawn: [], " +
            "getRenderTarget: function () { return this.target; }, " +
            "setRenderTarget: function (t) { this.target = t; }, " +
            "render: function () { this.drawn.push(this.target); } })",
    )

    return renderer.unsafeCast<WebGLRenderer>()
}

/** The listeners for [type] put on the window and not taken off again, while [block] runs. */
private fun listenersLeft(type: String, block: (left: List<dynamic>) -> Unit): List<dynamic> {
    val w: dynamic = window
    val add: dynamic = w.addEventListener
    val remove: dynamic = w.removeEventListener
    val left = mutableListOf<dynamic>()

    w.addEventListener = { t: String, listener: dynamic, options: dynamic ->
        if (t == type) {
            left.add(listener)
        }

        add.call(w, t, listener, options)
    }
    w.removeEventListener = { t: String, listener: dynamic, options: dynamic ->
        if (t == type) {
            left.remove(listener)
        }

        remove.call(w, t, listener, options)
    }

    try {
        block(left)
    } finally {
        // the window's own two again: ours lay over them
        js("delete w.addEventListener")
        js("delete w.removeEventListener")
    }

    return left
}

/** The kick's tag, as the stages here are given it (their shows have no song). */
private const val KICK = "kick"

/** The fog's sheets at high and at low (KLANG-00484: four and two since 2026-11-26). */
private val HIGH = FogQuality.High.layers
private val LOW = FogQuality.Low.layers

/**
 * The stage built on real three.js with a stand-in renderer. The whole live act cannot be mounted here: its
 * component needs a WebGL context, which the test browser does not give.
 */
class StageSpec : StringSpec({

    "a stage listens for no key on the window: the live act hears them all, the key f too (KLANG-00542)" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)

            val left = listenersLeft("keydown") { left ->
                val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = standInRenderer(), kick = KICK)

                left.size shouldBe 0
                stage.dispose()
            }

            left shouldBe emptyList()
        }
    }

    "a stage makes its toolbox a band a frame before the show, into a picture, and leaves the renderer where it was" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val renderer = standInRenderer()
            val noted: dynamic = renderer

            noted.target = "the screen"

            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = renderer, kick = KICK)

            try {
                // nothing drawn as the stage is built: that held up the page
                (noted.drawn as Array<dynamic>).size shouldBe 0

                // one band a frame, every one into the gas's picture, the renderer set back each time
                for (band in 1..Toolbox.BANDS) {
                    stage.prepare() shouldBe (band == Toolbox.BANDS)
                    (noted.drawn as Array<dynamic>).size shouldBe band
                    (noted.target === "the screen") shouldBe true
                }

                val drawn = (noted.drawn as Array<dynamic>).toList()

                (drawn[0] !== "the screen") shouldBe true
                drawn.all { it === drawn[0] } shouldBe true

                // made: nothing more to draw
                stage.prepare() shouldBe true
                (noted.drawn as Array<dynamic>).size shouldBe Toolbox.BANDS
            } finally {
                stage.dispose()
            }
        }
    }

    "the band's silhouette is made once a frame just before the surface behind is drawn, and only where it is read" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val renderer = standInRenderer()
            val noted: dynamic = renderer
            // each pass: where it draws to, the picture it reads (by the target that holds it), the way it steps
            val passes = mutableListOf<Triple<dynamic, dynamic, String>>()

            noted.compileAsync = { _: dynamic, _: dynamic, _: dynamic -> Promise.resolve(Unit) }
            noted.render = { drawn: dynamic, _: dynamic ->
                val u: dynamic = drawn.children[0].material.uniforms
                val step: dynamic = u.uStep?.value
                val way = when {
                    step == null -> "map"
                    step.x > 0.0 && step.y > 0.0 -> "both"
                    step.x > 0.0 -> "across"
                    else -> "up"
                }

                passes.add(Triple(noted.target, u.uSource?.value, way))
            }

            val fence = Fence(scene = scene, toolbox = Toolbox(renderer), seed = 7)
            val back: dynamic = scene.children.single { child ->
                val m: dynamic = child.asDynamic().material

                m != null && jsTypeOf(m.customProgramCacheKey) == "function" &&
                    m.customProgramCacheKey().unsafeCast<String>() == "fence-back-stains-sun-ghosts"
            }
            val light = three.createSpotLight(color = 0xffffff, intensity = 1.0, distance = 40.0, angle = 0.62, penumbra = 0.5, decay = 1.0)
            val front = Lamp(light = light, base = 1.0, seed = 0.0, group = LampGroup.FRONT)
            val ghosts = WorldTime(on = 1.0, night = 1.0, ember = 0.0, ghosts = 1.0)

            // the surface drawn twice a frame, on the screen and in the mirror's picture: the passes made, as
            // (where to, read from which pass's picture: its place, or -1 for the lamp's map, the way)
            fun frame(): List<Triple<Int, Int, String>> {
                passes.clear()
                noted.target = "the screen"
                back.onBeforeRender(renderer, scene, null)
                back.onBeforeRender(renderer, scene, null)
                (noted.target === "the screen") shouldBe true

                val targets = passes.map { it.first }

                targets.none { it == "the screen" || it == null } shouldBe true
                targets.distinct().size shouldBe targets.size

                return passes.mapIndexed { i, (_, source, way) ->
                    Triple(i, targets.indexOfFirst { it.texture === source }, way)
                }
            }

            // the shadow read for a land's shade; for the ghosts softened across and up for the edge, and shrunk and
            // softened across and up for the aura, each from the one before
            val shade = listOf(Triple(0, -1, "map"))
            val withGhosts = shade + listOf(
                Triple(1, 0, "across"), Triple(2, 1, "up"),
                Triple(3, 0, "both"), Triple(4, 3, "across"), Triple(5, 4, "up"),
            )

            // no map yet (the lamp has not cast): nothing to make
            fence.ghosts(front = front, share = 1.0)
            frame() shouldBe emptyList()

            light.asDynamic().shadow.map = js("({ depthTexture: {} })")

            // the ghosts show: the shadow and the softened pictures, once though the surface is drawn twice
            fence.world(ghosts)
            fence.ghosts(front = front, share = 0.5)
            frame() shouldBe withGhosts

            // nothing shows through the shadows, the wall closed: nothing made
            fence.ghosts(front = front, share = 0.0)
            frame() shouldBe emptyList()

            // a land open, darkened by the band's shadows: the shadow made, though no ghost shows
            fence.world(WorldTime.OFF)
            fence.vista(look = VistaLook.Ocean, open = 1.0, shade = 1.0, t = 0.0, sky = null, veil = 0.0)
            fence.ghosts(front = front, share = 0.0)
            frame() shouldBe shade

            // darkened, but the wall not open, or no land behind it: nothing made
            fence.vista(look = VistaLook.Ocean, open = 0.0, shade = 1.0, t = 0.0, sky = null, veil = 0.0)
            fence.ghosts(front = front, share = 0.0)
            frame() shouldBe emptyList()
            fence.vista(look = VistaLook.Wall, open = 1.0, shade = 1.0, t = 0.0, sky = null, veil = 0.0)
            fence.ghosts(front = front, share = 0.0)
            frame() shouldBe emptyList()

            // a land open but not darkened by them: nothing made
            fence.vista(look = VistaLook.Ocean, open = 1.0, shade = 0.0, t = 0.0, sky = null, veil = 0.0)
            fence.ghosts(front = front, share = 0.0)
            frame() shouldBe emptyList()

            // a shaded land open, then the map gone before the surface was drawn: nothing made from the old one
            fence.vista(look = VistaLook.Ocean, open = 1.0, shade = 1.0, t = 0.0, sky = null, veil = 0.0)
            fence.ghosts(front = front, share = 1.0)
            light.asDynamic().shadow.map = null
            fence.ghosts(front = front, share = 1.0)
            frame() shouldBe emptyList()
        }
    }

    "the land is drawn once for each picture the stage is drawn into, and read from the picture of the render it is in" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val renderer = standInRenderer()
            val noted: dynamic = renderer
            // each render: the picture drawn into, and whether it was the land's own scene
            val renders = mutableListOf<dynamic>()

            noted.getDrawingBufferSize = { v: dynamic -> v.set(800, 450) }
            // the screen drawn in part, within a box (in css pixels, two device pixels each)
            noted.getCurrentViewport = { v: dynamic -> v.set(10, 20, 700, 400) }
            noted.getScissorTest = { true }
            noted.getScissor = { v: dynamic -> v.set(5, 6, 7, 8) }
            noted.getPixelRatio = { 2 }
            noted.getActiveCubeFace = { 0 }
            noted.getActiveMipmapLevel = { 0 }
            noted.render = { drawn: dynamic, _: dynamic ->
                if (drawn !== scene) {
                    renders.add(noted.target)
                }
            }

            val fence = Fence(scene = scene, toolbox = Toolbox(renderer), seed = 7)
            val eye = three.createPerspectiveCamera(fov = 50.0, aspect = 16.0 / 9.0, near = 0.1, far = 110.0)
            val stage: dynamic = scene
            // the land's picture the band round the eye reads now (it shares the land's uniforms with the wall)
            val band: dynamic = scene.children.single { child ->
                val u: dynamic = child.asDynamic().material?.uniforms

                u != null && u.uBandShow != null
            }
            val reads = { band.material.uniforms.uLandPicture.value }
            val readSize = {
                val size: dynamic = band.material.uniforms.uLandSize.value

                "${size.x}x${size.y}"
            }
            // a mirror's picture: it draws only a part of itself, and only within its box
            val mirror: dynamic = three.createWebGLRenderTarget(width = 200, height = 100, options = js("({})"))

            mirror.viewport.set(0, 0, 150, 75)
            mirror.scissor.set(10, 20, 30, 40)
            mirror.scissorTest = true
            eye.asDynamic().updateMatrixWorld()

            fun open(look: VistaLook, veil: Double = 0.0) {
                fence.vista(look = look, open = 1.0, shade = 0.0, t = 0.0, sky = null, veil = veil)
            }

            // a frame: the screen's render, the mirror's inside it; gives the pictures the land was drawn into, and
            // what the band reads in the screen's render after the mirror's
            fun frame(): List<dynamic> {
                renders.clear()
                noted.target = null
                stage.onBeforeRender(renderer, scene, eye, null)
                stage.onBeforeRender(renderer, scene, eye, mirror)
                stage.onAfterRender(renderer, scene, eye)
                (noted.target === null) shouldBe true

                return renders.toList()
            }

            open(VistaLook.Ocean)

            val first = frame()

            // the screen's picture, then the mirror's: as large as each, drawing the same part of it
            first.size shouldBe 2
            first[0].unsafeCast<Any>() shouldNotBeSameInstanceAs first[1].unsafeCast<Any>()
            "${first[0].width}x${first[0].height}" shouldBe "800x450"
            "${first[0].viewport.x},${first[0].viewport.y},${first[0].viewport.z},${first[0].viewport.w}" shouldBe "10,20,700,400"
            "${first[0].scissor.x},${first[0].scissor.y},${first[0].scissor.z},${first[0].scissor.w}" shouldBe "10,12,14,16"
            first[0].scissorTest.unsafeCast<Boolean>() shouldBe true
            "${first[1].width}x${first[1].height}" shouldBe "200x100"
            "${first[1].viewport.z}x${first[1].viewport.w}" shouldBe "150x75"
            "${first[1].scissor.x},${first[1].scissor.y},${first[1].scissor.z},${first[1].scissor.w}" shouldBe "10,20,30,40"
            first[1].scissorTest.unsafeCast<Boolean>() shouldBe true

            // after the mirror's render the screen's picture is read again, at its size
            (reads() === first[0].texture) shouldBe true
            readSize() shouldBe "800x450"
            stage.onAfterRender(renderer, scene, eye)

            // the next frame draws into the same pictures
            val next = frame()

            next[0].unsafeCast<Any>() shouldBeSameInstanceAs first[0].unsafeCast<Any>()
            next[1].unsafeCast<Any>() shouldBeSameInstanceAs first[1].unsafeCast<Any>()
            stage.onAfterRender(renderer, scene, eye)

            // the window grown: the screen's picture grows with it
            noted.getDrawingBufferSize = { v: dynamic -> v.set(1000, 500) }

            val grown = frame()

            "${grown[0].width}x${grown[0].height}" shouldBe "1000x500"
            stage.onAfterRender(renderer, scene, eye)

            // the mirror's render on its own reads the mirror's picture
            stage.onBeforeRender(renderer, scene, eye, mirror)
            (reads() === first[1].texture) shouldBe true
            readSize() shouldBe "200x100"
            stage.onAfterRender(renderer, scene, eye)

            // the mirror not seen: its picture kept a while (a shot away from it and back), then let go (a mirror off,
            // or made anew at another size)
            var mirrorsFreed = false
            val mirrors: dynamic = first[1]
            val free: dynamic = mirrors.dispose

            mirrors.dispose = { mirrorsFreed = true; free.call(mirrors) }
            noted.target = null

            repeat(FarScene.KEPT_FRAMES) {
                stage.onBeforeRender(renderer, scene, eye, null)
                stage.onAfterRender(renderer, scene, eye)
            }

            mirrorsFreed shouldBe false
            stage.onBeforeRender(renderer, scene, eye, null)
            stage.onAfterRender(renderer, scene, eye)
            mirrorsFreed shouldBe true

            // the wall not open, or closed: no land drawn (the ruins are drawn as every land is, KLANG-00516 step 4)
            fence.vista(look = VistaLook.Ocean, open = 0.0, shade = 0.0, t = 0.0, sky = null, veil = 0.0)
            frame() shouldBe emptyList()
            stage.onAfterRender(renderer, scene, eye)
            open(VistaLook.Wall)
            frame() shouldBe emptyList()
            stage.onAfterRender(renderer, scene, eye)

            // behind thick fog a land is drawn as well, the wood too: the fog stands behind the fence only, and the band
            // round the eye and the surface's ends show the land through it
            // (the screen's picture kept through the few frames without a land)
            open(VistaLook.Woods, veil = 1.0)

            val again = frame()

            again.size shouldBe 2
            again[0].unsafeCast<Any>() shouldBeSameInstanceAs first[0].unsafeCast<Any>()
            stage.onAfterRender(renderer, scene, eye)

            // the wood's eyes are worked out for its picture: eight seconds in, the first pair is wide open, low on the right
            fence.vista(look = VistaLook.Woods, open = 1.0, shade = 0.0, t = 8.0, sky = null, veil = 0.0)
            frame()

            val eyes: dynamic = band.material.uniforms.uWoodEyes.value

            eyes[0].unsafeCast<Double>() shouldBe (0.62 plusOrMinus 1e-6)
            eyes[2].unsafeCast<Double>() shouldBe (56.0 plusOrMinus 1e-6)
            eyes[3].unsafeCast<Double>() shouldBe 1.0
            stage.onAfterRender(renderer, scene, eye)
            open(VistaLook.Ocean, veil = 1.0)
            frame().size shouldBe 2
            stage.onAfterRender(renderer, scene, eye)

            // the fence hidden: nothing of the land shows
            fence.show(false)
            open(VistaLook.Ocean)
            frame() shouldBe emptyList()
            stage.onAfterRender(renderer, scene, eye)
        }
    }

    "the surface behind and the band round the eye hold only the land shown, each land's program compiled ahead" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val renderer = standInRenderer()
            val noted: dynamic = renderer

            // what a material's program is told of its land, and what a land has told to it
            fun held(material: dynamic): String = LAND_DEFINES
                .filter { material.defines[it] != undefined }
                .joinToString(" ") { "$it=${material.defines[it]}" }

            fun told(look: VistaLook): String = landDefines(look).entries.joinToString(" ") { (name, value) -> "$name=$value" }

            // each compile: what is told of the land, whether in the scene's lamps (the scene given, and seen: hidden, three.js
            // gathers none), and whether into a picture (as the mirror draws)
            val compiled = mutableListOf<String>()
            // and the pass the far scene compiled, by its text; each land's as it should be (the desert's and the garden's
            // are one text: they share their air's box)
            val passes = mutableListOf<String>()
            val passOf = VistaLook.LANDS.mapNotNull {
                FarScene.landOf(look = it, uniforms = uniformsOf("uVistaTime" to uniform(0.0)), seed = 7)
            }
                .associate { it.look to FarScene.passFragment(it) }

            // (the toolbox compiles its own scene this way too, and waits for the card's promise)
            noted.compileAsync = { what: dynamic, _: dynamic, lit: dynamic ->
                val inLamps = lit === scene && scene.visible
                val into = if (noted.target !== "the screen") " into a picture" else ""
                val unlit = if (inLamps) "" else " unlit"

                if (what.isGroup == true) {
                    compiled.add("shapes$unlit$into")
                } else if (what.material != undefined) {
                    val which = if (what.material.type == "ShaderMaterial") "band" else "back"

                    compiled.add("$which ${held(what.material)}$unlit$into")
                } else if (what.isScene == true) {
                    what.children.unsafeCast<Array<dynamic>>().forEach { child ->
                        child.material?.fragmentShader.unsafeCast<String?>()?.takeIf { "uFromClip" in it }?.let { passes.add(it) }
                    }
                }

                Promise.resolve(Unit)
            }

            val fence = Fence(scene = scene, toolbox = Toolbox(renderer), seed = 7)
            val materials = scene.children.map { it.asDynamic().material }
            val back: dynamic = materials.single { m ->
                m != null && jsTypeOf(m.customProgramCacheKey) == "function" &&
                    m.customProgramCacheKey().unsafeCast<String>() == "fence-back-stains-sun-ghosts"
            }
            val band: dynamic = materials.single { m -> m != null && m.type == "ShaderMaterial" && m.uniforms?.uBandShow != undefined }

            fun held(): Pair<String, String> = held(back) to held(band)

            // closed: no land in either
            held() shouldBe ("" to "")
            told(VistaLook.Ocean) shouldBe "LAND_GLOW=1 SKY_DISC=1 CLOUD_FROM=0.47 CLOUD_COVER=0.85"
            told(VistaLook.Woods) shouldBe "LAND_GLOW=1 GLOW_HELD=0.35 CLOUD_FROM=0.47 CLOUD_COVER=0.85"
            told(VistaLook.ShadowTheatre) shouldBe "LAND_GLOW=1 SKY_COLD_MOON=1"
            told(VistaLook.Spaceship) shouldBe ""

            // ahead, one land a frame: none, then each land, the surface's and the band's, in the scene's lamps
            // though it is hidden while the show gets ready, and again into a picture for the mirror; then back to
            // the land shown, the scene hidden again, the renderer drawing where it drew
            fence.vista(look = VistaLook.Ocean, open = 1.0, shade = 0.0, t = 0.0, sky = null, veil = 0.0)
            scene.visible = false
            noted.target = "the screen"

            val looks = listOf(VistaLook.Wall) + VistaLook.LANDS

            looks.forEach { _ ->
                fence.warm(renderer = renderer, camera = camera, scene = scene, mirrored = true) shouldBe false
            }

            // the lands' shapes (two: the peaks', the sea's; the wood's trunks went 2026-12-14) with the first,
            // hidden as they are
            val shapes = List(2) { "shapes" }
            val shapesInto = List(2) { "shapes into a picture" }

            compiled shouldBe looks.flatMap {
                val first = it == looks.first()
                val land = told(it)

                (if (first) shapes else emptyList()) + listOf("back $land", "band $land") +
                    (if (first) shapesInto else emptyList()) + listOf("back $land into a picture", "band $land into a picture")
            }
            // the far scene's pass is each land's own, for the screen and for the mirror (the closed wall has none)
            passes.map { text -> passOf.filterValues { it == text }.keys } shouldBe
                VistaLook.LANDS.flatMap { look -> List(2) { passOf.filterValues { it == passOf[look] }.keys } }
            held() shouldBe (told(VistaLook.Ocean) to told(VistaLook.Ocean))
            scene.visible shouldBe false
            (noted.target === "the screen") shouldBe true

            // not done while the card still works on them; done once it has finished them all (its promises kept),
            // and nothing compiled again
            fence.warm(renderer = renderer, camera = camera, scene = scene) shouldBe false
            delay(10)
            fence.warm(renderer = renderer, camera = camera, scene = scene) shouldBe true
            compiled.size shouldBe 4 * looks.size + 4

            // a rehearsal has its land only as long as it draws, also where the drawing fails
            var rehearsed = "" to ""

            try {
                fence.rehearse(VistaLook.Garden) {
                    rehearsed = held()
                    error("the drawing fails")
                }
            } catch (_: IllegalStateException) {
                // meant to
            }

            rehearsed shouldBe (told(VistaLook.Garden) to told(VistaLook.Garden))
            held() shouldBe (told(VistaLook.Ocean) to told(VistaLook.Ocean))

            // the land shown is the land held; the wall closed, none
            fence.vista(look = VistaLook.Woods, open = 0.5, shade = 0.0, t = 0.0, sky = null, veil = 0.0)
            held() shouldBe (told(VistaLook.Woods) to told(VistaLook.Woods))
            fence.vista(look = VistaLook.Ruins, open = 1.0, shade = 0.0, t = 0.0, sky = null, veil = 0.0)
            held() shouldBe (told(VistaLook.Ruins) to told(VistaLook.Ruins))
            fence.vista(look = VistaLook.Wall, open = 0.0, shade = 0.0, t = 0.0, sky = null, veil = 0.0)
            held() shouldBe ("" to "")
        }
    }

    "a stage with the fence and the mirror compiles the lands' programs ahead, as three.js will draw with them" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val renderer = standInRenderer()
            val noted: dynamic = renderer
            // each program compiled ahead: the shadow map's type it is keyed for (three.js draws with type 1, PCF: it
            // swaps a soft map for it on the first frame that casts, after these are made)
            val types = mutableListOf<Int>()

            noted.compileAsync = { what: dynamic, _: dynamic, _: dynamic ->
                if (what.material != undefined) {
                    types.add(noted.shadowMap.type.unsafeCast<Int>())
                }

                Promise.resolve(Unit)
            }

            val stage = addressedStage(
                query = "?stage=mesh&floor=mirror&reflections=high",
                scene = scene,
                camera = camera,
                renderer = renderer,
            )

            try {
                // a frame each, the card's promises kept between frames (as the toolbox's own is)
                var frames = 0

                while (!stage.prepare() && frames < 100) {
                    frames++
                    delay(1)
                }

                frames shouldBeLessThan 100
                // nine programs (none, eight lands), the wall's and the band's, on the screen and into the mirror
                types shouldBe List(36) { 1 }
                stage.prepared shouldBe (1.0 plusOrMinus 1e-9)
            } finally {
                stage.dispose()
            }
        }
    }

    "a stage sets the camera's lens, the scene's haze and its six lamps, and its light step runs" {
        withThree { three ->
            Three.addon = three

            val scene = three.createScene()
            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val renderer = standInRenderer()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = renderer, kick = KICK)

            try {
                camera.fov shouldBe 35.0
                camera.far shouldBe STAGE_FAR
                // the audience's last row is seen from wherever the camera goes: up to some 9 m behind the stage's
                // middle or beside it, with room to spare
                STAGE_FAR shouldBeGreaterThan CrowdPlaces.LAST + 30.0
                scene.fog.shouldNotBeNull().far shouldBe 22.0
                renderer.asDynamic().shadowMap.enabled.unsafeCast<Boolean>() shouldBe true

                var lamps = 0
                scene.traverse { if (it.isLight) lamps++ }

                // the ambient light, four lamps above and the one low at the front
                lamps shouldBe 6
                // floor, wall, riser and its glow on the floor, the lamps with their targets, the crowd's lights and the terraces they stand
                // on, the night sky; and the fog's sheets (high)
                scene.children.size shouldBe 18 + HIGH

                // a frame's light step runs on it, before the song and in it
                stage.lightAt(t = -5.0, house = 0.07, waiting = true)
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)

                // the sky goes with the camera, once the stage is told where the camera stands this frame: its
                // stars, its moon, its shooting star and its dome are the one group in the scene that holds stars
                val sky = scene.children.single { it.children.size == 4 && it.children.any { child -> child.asDynamic().isPoints == true } }

                camera.position.set(4.0, 11.0, 46.0)
                (sky.position.x == 4.0) shouldBe false
                stage.follow()
                listOf(sky.position.x, sky.position.y, sky.position.z) shouldBe listOf(4.0, 11.0, 46.0)
            } finally {
                stage.dispose()
            }
        }
    }

    "the fog is worked out as maps once with every light step, where the card can hold them" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)

            // a renderer that says it can hold the maps, and notes what it is asked to draw into
            val renderer = standInRenderer()
            val r: dynamic = renderer
            val drawnInto = mutableListOf<dynamic>()
            var target: dynamic = "the screen"

            r.extensions = js("({ has: function (name) { return name === 'EXT_color_buffer_float' } })")
            r.getRenderTarget = { target }
            r.setRenderTarget = { to: dynamic -> target = to }

            val scene = three.createScene()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = renderer, kick = KICK)
            r.render = { _: dynamic, _: dynamic -> drawnInto.add(target) }
            var freed = 0

            try {
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)

                // one drawing, into a picture of its own, and the renderer draws to where it drew before
                drawnInto.size shouldBe 1
                (drawnInto[0] !== "the screen") shouldBe true
                (target === "the screen") shouldBe true

                stage.lightAt(t = 62.1, house = 1.0, waiting = false)
                drawnInto.size shouldBe 2

                // the picture the sheets read is the one drawn into; it is freed when the stage is given up
                val sheets = scene.children.filter { it.asDynamic().material?.uniforms?.uMaps != null }
                val picture: dynamic = sheets.first().asDynamic().material.uniforms.uMaps.value.renderTarget

                sheets.size shouldBe HIGH
                (picture === drawnInto[0]) shouldBe true
                picture.addEventListener("dispose") { _: dynamic -> freed++ }
            } finally {
                stage.dispose()
            }

            freed shouldBe 1

            // a card that cannot hold the maps: every sheet works the fog out for itself, and all eight are there
            r.extensions = js("({ has: function () { return false } })")

            val plain = three.createScene()
            val third = Stage(show = Show(seed = 1), scene = plain, camera = camera, renderer = renderer, kick = KICK)
            drawnInto.clear()

            try {
                third.lightAt(t = 62.0, house = 1.0, waiting = false)
                drawnInto.size shouldBe 0
                plain.children.count { it.asDynamic().material?.uniforms?.uHeight != null } shouldBe HIGH
            } finally {
                third.dispose()
            }
        }
    }

    "the fog starts at the address's quality: as many sheets, and none with ?fog=off" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)

            for ((query, sheets) in listOf("?fog=low" to LOW, "?fog=high" to HIGH, "?fog=xhigh" to HIGH, "?fog=off" to 0, "" to HIGH)) {
                val scene = three.createScene()
                val stage = addressedStage(query = query, scene = scene, camera = camera, renderer = standInRenderer())

                try {
                    sheetsOf(scene).size shouldBe sheets
                    scene.children.size shouldBe 18 + sheets
                } finally {
                    stage.dispose()
                }
            }
        }
    }

    "the fog at another quality: the old one leaves the scene with all it holds freed, the new one comes" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val renderer = standInRenderer()
            val r: dynamic = renderer

            // a card that can hold the maps, drawing nothing
            r.extensions = js("({ has: function (name) { return name === 'EXT_color_buffer_float' } })")
            r.getRenderTarget = { null }
            r.setRenderTarget = { _: dynamic -> Unit }
            r.render = { _: dynamic, _: dynamic -> Unit }

            val scene = three.createScene()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = renderer, kick = KICK)

            try {
                val high = sheetsOf(scene)
                val freed = mutableListOf<String>()
                val picture: dynamic = high.first().asDynamic().material.uniforms.uMaps.value.renderTarget

                high.size shouldBe HIGH

                for (sheet in high) {
                    sheet.asDynamic().material.addEventListener("dispose") { _: dynamic -> freed.add("material") }
                }

                high.first().asDynamic().geometry.addEventListener("dispose") { _: dynamic -> freed.add("geometry") }
                picture.addEventListener("dispose") { _: dynamic -> freed.add("maps") }

                // the same quality again changes nothing
                stage.fog(FogQuality.High)
                freed shouldBe emptyList()
                sheetsOf(scene) shouldBe high

                stage.fog(FogQuality.Low)
                freed.count { it == "material" } shouldBe HIGH
                freed.count { it == "geometry" } shouldBe 1
                freed.count { it == "maps" } shouldBe 1

                // two sheets, none of the old, reading a picture of 2 by 1 maps
                val low = sheetsOf(scene)
                val maps: dynamic = low.first().asDynamic().material.uniforms.uMaps.value.renderTarget

                low.size shouldBe LOW
                low.none { it in high } shouldBe true
                scene.children.size shouldBe 18 + LOW
                (maps.width.unsafeCast<Int>() to maps.height.unsafeCast<Int>()) shouldBe (2 * 384 to 1 * 324)
                low.map { it.asDynamic().material.uniforms.uCell.value.x.unsafeCast<Double>() } shouldBe listOf(0.0, 1.0)
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)

                // off: no sheet at all; and back to a fog
                stage.fog(FogQuality.Off)
                scene.children.size shouldBe 18
                stage.lightAt(t = 62.1, house = 1.0, waiting = false)
                stage.fog(FogQuality.High)
                sheetsOf(scene).size shouldBe HIGH
            } finally {
                stage.dispose()
            }

            scene.children.size shouldBe 18
        }
    }

    "a fog made anew frees its noise too, where every sheet works the fog out for itself" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val scene = three.createScene()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = standInRenderer(), kick = KICK)
            var freed = 0

            try {
                val noise: dynamic = sheetsOf(scene).first().asDynamic().material.uniforms.uNoise.value

                noise.addEventListener("dispose") { _: dynamic -> freed++ }
                stage.fog(FogQuality.Low)
                freed shouldBe 1
                sheetsOf(scene).size shouldBe LOW
            } finally {
                stage.dispose()
            }
        }
    }

    "the shadows at low: three lamps cast, in maps of 1024, the old maps freed; at high again four of 2048" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val scene = three.createScene()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = standInRenderer(), kick = KICK)
            val spots = scene.children.filter { it.asDynamic().isSpotLight == true }.map { it.asDynamic() }

            /** The lamps that cast, by the size of their maps. */
            fun casting(): List<Int> = spots.filter { it.castShadow == true }.map { it.shadow.mapSize.x.unsafeCast<Int>() }

            var freed = 0

            /** A map as three.js would have made it, that counts when it is freed. */
            fun mapsMade() {
                for (spot in spots.filter { it.castShadow == true }) {
                    val map: dynamic = js("({})")

                    map.dispose = { freed++ }
                    spot.shadow.map = map
                }
            }

            try {
                casting() shouldBe listOf(2048, 2048, 2048, 2048)
                mapsMade()

                // the same quality again changes nothing
                stage.shadows(ShadowQuality.High)
                freed shouldBe 0

                stage.shadows(ShadowQuality.Low)
                freed shouldBe 4
                spots.count { it.shadow.map != null } shouldBe 0
                casting() shouldBe listOf(1024, 1024, 1024)
                // the inner lamp behind casts none, the low front lamp still does
                spots.single { it.position.x == 0.0 && it.position.z == -7.0 }.castShadow.unsafeCast<Boolean>() shouldBe false
                spots.single { it.position.z == 10.5 }.castShadow.unsafeCast<Boolean>() shouldBe true
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)

                mapsMade()
                stage.shadows(ShadowQuality.High)
                freed shouldBe 7
                casting() shouldBe listOf(2048, 2048, 2048, 2048)
            } finally {
                stage.dispose()
            }
        }
    }

    "the look behind the band turns over while the show plays: the old one is hidden and kept, and freed with the stage" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val scene = three.createScene()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = standInRenderer(), kick = KICK)
            val freed = mutableListOf<String>()

            try {
                val wall = scene.children.single { it.asDynamic().geometry?.parameters?.width == 60.0 }
                val floorFog = sheetsOf(scene)

                wall.asDynamic().material.addEventListener("dispose") { _: dynamic -> freed.add("wall") }
                floorFog.first().asDynamic().material.addEventListener("dispose") { _: dynamic -> freed.add("fog") }

                // the same look again changes nothing
                stage.look(StageLook.Wall)
                freed shouldBe emptyList()

                // the fence: the wall and the fog on the floor are hidden, the mesh, the posts and the surface behind
                // come (with the land all round and the near shapes of two lands, hidden until a land opens), and
                // the haze stands upright behind the mesh
                stage.look(StageLook.Mesh)
                freed shouldBe emptyList()
                wall.visible shouldBe false
                floorFog.none { it.visible } shouldBe true
                scene.children.size shouldBe 18 + HIGH + 6 + HIGH

                val haze = sheetsOf(scene).filter { it !in floorFog }

                haze.size shouldBe HIGH
                haze.all { it.rotation.x == 0.0 && it.visible } shouldBe true
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)

                // the mesh and the surface behind it: pieces of a ring as large as the fence's curve (the posts are
                // narrow upright cylinders, the theatre's rim a whole ring)
                val fence = scene.children.filter {
                    val made: dynamic = it.asDynamic().geometry?.parameters

                    made != null && it.asDynamic().geometry.type == "CylinderGeometry" && (made.radiusTop as Double) >= Fence.CURVE &&
                        (made.thetaLength as Double) < 1.5
                }

                fence.size shouldBe 2

                for (part in fence) {
                    part.asDynamic().material.addEventListener("dispose") { _: dynamic -> freed.add("fence") }
                }

                haze.first().asDynamic().material.addEventListener("dispose") { _: dynamic -> freed.add("haze") }

                // and back to the wall as it was made: the same wall and fog shown again, nothing new made or freed
                stage.look(StageLook.Wall)
                freed shouldBe emptyList()
                wall.visible shouldBe true
                floorFog.all { it.visible } shouldBe true
                fence.none { it.visible } shouldBe true
                haze.none { it.visible } shouldBe true
                scene.children.size shouldBe 18 + HIGH + 6 + HIGH
                stage.lightAt(t = 62.1, house = 1.0, waiting = false)

                // and to the fence again: the one made before
                stage.look(StageLook.Mesh)
                fence.all { it.visible } shouldBe true
                haze.all { it.visible } shouldBe true
                scene.children.size shouldBe 18 + HIGH + 6 + HIGH
            } finally {
                stage.dispose()
            }

            // the stage frees both fogs; the wall and the fence are the scene's to free
            freed.sorted() shouldBe listOf("fog", "haze")
        }
    }

    "the surroundings: none in the look as made; with ?around a group of three, the sides only before the fence; kept while off; freed" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val plainScene = three.createScene()
            val plain = Stage(show = Show(seed = 1), scene = plainScene, camera = camera, renderer = standInRenderer(), kick = KICK)

            fun groups(scene: Scene): List<Object3D> =
                scene.children.filter { group ->
                    group.children.size == 3 && group.children.all { it.asDynamic().material?.uniforms?.uPick != null }
                }

            try {
                plain.prepare()
                groups(plainScene) shouldBe emptyList()
            } finally {
                plain.dispose()
            }

            val scene = three.createScene()
            val stage = addressedStage(
                query = "?around=ruins",
                scene = scene,
                camera = camera,
                renderer = standInRenderer(),
            )
            val freed = mutableListOf<String>()

            // (the surroundings are the first thing the stage makes before the show)
            stage.prepare() shouldBe false

            try {
                // floor, wall, riser and its glow, the lamps and their targets, the crowd, the terraces, the sky, the fog's
                // sheets, and the surroundings as one group
                scene.children.size shouldBe 18 + HIGH + 1

                val around = groups(scene).single()
                val (left, right, far) = around.children.toList()

                fun pick(): List<Double> {
                    val p: dynamic = left.asDynamic().material.uniforms.uPick.value

                    return listOf(p.x.unsafeCast<Double>(), p.y.unsafeCast<Double>(), p.z.unsafeCast<Double>())
                }

                fun shown(): Double = left.asDynamic().material.uniforms.uShow.value.unsafeCast<Double>()

                // beside the stage and round the audience: each the near shapes and the ones further back
                val sides: dynamic = left.asDynamic().material.uniforms

                val round: dynamic = far.asDynamic().material.uniforms

                for (picture in listOf(sides.uNear.value, sides.uDeep.value, round.uMap.value, round.uDeep.value, round.uRelief.value)) {
                    picture.addEventListener("dispose") { _: dynamic -> freed.add("picture") }
                }

                // the ruins, held: their channel, there in full; before the wall the sides are hidden, the horizon is not
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                pick() shouldBe listOf(0.0, 1.0, 0.0)
                shown() shouldBe 1.0
                listOf(left.visible, right.visible, far.visible) shouldBe listOf(false, false, true)

                // the fence: the sides come
                stage.look(StageLook.Mesh)
                stage.lightAt(t = 62.1, house = 1.0, waiting = false)
                listOf(left.visible, right.visible, far.visible) shouldBe listOf(true, true, true)

                // off: hidden and kept; on again, the stones: the same group, nothing new made
                stage.around(AroundLook.Off)
                around.visible shouldBe false
                stage.around(AroundLook.Stones)
                stage.lightAt(t = 62.2, house = 1.0, waiting = false)
                around.visible shouldBe true
                groups(scene).single() shouldBe around
                pick() shouldBe listOf(0.0, 0.0, 1.0)
                freed shouldBe emptyList()
            } finally {
                stage.dispose()
            }

            // the four pictures freed, and the group out of the scene
            freed shouldBe listOf("picture", "picture", "picture", "picture", "picture")
            groups(scene) shouldBe emptyList()
        }
    }

    "the mirror floor comes where it is chosen and the reflections are on, at every fog; goes off the floor; freed with the stage" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val scene = three.createScene()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = standInRenderer(), kick = KICK)
            var freed = 0

            try {
                // the floor is the first thing on the stage
                val floor: dynamic = scene.children.first()
                val plain: dynamic = floor.material

                (floor.geometry.parameters.radius == PLATEAU) shouldBe true
                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe false

                stage.floor(FloorLook.Mirror)

                val polished: dynamic = floor.material

                (polished !== plain) shouldBe true
                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe true
                scene.children.size shouldBe 18 + HIGH
                polished.addEventListener("dispose") { _: dynamic -> freed++ }

                // the fog has no say in it: at low and off the mirror stays on the floor
                for (fog in listOf(FogQuality.Low, FogQuality.Off, FogQuality.High)) {
                    stage.fog(fog)
                    (floor.material === polished) shouldBe true
                    (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe true
                }

                // the reflections off take the mirror off the floor, and give the floor its own material back; the
                // mirror's material is kept for the next time
                stage.reflections(ReflectionQuality.Off)
                freed shouldBe 0
                (floor.material === plain) shouldBe true
                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe false

                // on again, the same one comes back; the plain floor chosen takes it off
                stage.reflections(ReflectionQuality.Mid)
                (floor.material === polished) shouldBe true
                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe true
                stage.floor(FloorLook.Plain)
                (floor.material === plain) shouldBe true
                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe false
                freed shouldBe 0
            } finally {
                stage.dispose()
            }

            freed shouldBe 1
        }
    }

    "the mirror draws the scene from below the floor into a picture of its own, without the floor, the sky and the fog" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val renderer = standInRenderer()
            val r: dynamic = renderer
            var target: dynamic = "the screen"
            val drawn = mutableListOf<dynamic>()
            val scene = three.createScene()

            r.domElement = js("({ width: 1280, height: 800 })")
            r.autoClear = true
            r.state = js("({ buffers: { depth: { setMask: function () {} } } })")
            r.shadowMap.autoUpdate = true
            r.getRenderTarget = { target }
            r.setRenderTarget = { to: dynamic -> target = to }

            val stage = addressedStage(query = "?floor=mirror", scene = scene, camera = camera, renderer = renderer)
            r.render = { what: dynamic, seenBy: dynamic ->
                val floor: dynamic = scene.children.first()
                val fog = sheetsOf(scene)

                drawn.add(
                    listOf(
                        target,
                        seenBy.position.y,
                        floor.visible,
                        fog.any { it.visible },
                        r.shadowMap.autoUpdate,
                        what === scene,
                    )
                )
            }

            try {
                val floor: dynamic = scene.children.first()

                camera.position.set(0.0, 2.5, 12.0)
                camera.lookAt(0.0, 1.0, 0.0)
                camera.asDynamic().updateMatrixWorld()
                floor.onBeforeRender(renderer, scene, camera)

                // the mirror, then the blur's widths from its depth (the next case)
                drawn.size shouldBe 2

                val seen: List<dynamic> = drawn.first().unsafeCast<List<dynamic>>()
                val picture: dynamic = seen[0]
                val height: dynamic = seen[1]
                val floorShown: dynamic = seen[2]
                val fogShown: dynamic = seen[3]
                val shadowsDrawn: dynamic = seen[4]
                val whole: dynamic = seen[5]

                (picture !== "the screen") shouldBe true
                // the screen's own pixels (a canvas laid out nowhere has no page size to cap them by)
                (picture.width.unsafeCast<Int>() to picture.height.unsafeCast<Int>()) shouldBe (1280 to 800)
                (picture.depthTexture != null) shouldBe true
                // the camera mirrored in the floor, the floor and the fog on it hidden, no shadows drawn anew
                height.unsafeCast<Double>() shouldBe (-2.5 plusOrMinus 1e-9)
                floorShown.unsafeCast<Boolean>() shouldBe false
                fogShown.unsafeCast<Boolean>() shouldBe false
                shadowsDrawn.unsafeCast<Boolean>() shouldBe false
                whole.unsafeCast<Boolean>() shouldBe true

                // everything as it was after it
                (target === "the screen") shouldBe true
                (floor.visible == true) shouldBe true
                sheetsOf(scene).all { it.visible } shouldBe true
                (r.shadowMap.autoUpdate == true) shouldBe true

                // the same size again: the same picture; it is freed with the stage
                var freed = 0

                picture.addEventListener("dispose") { _: dynamic -> freed++ }
                floor.onBeforeRender(renderer, scene, camera)
                (drawn[2].unsafeCast<List<dynamic>>()[0] === picture) shouldBe true

                // close over the floor, which fills the screen: mid draws a smaller share of the picture (its budget),
                // high all of it; the same picture (the same size), the share followed over some frames
                camera.position.set(0.0, 0.5, 3.0)
                camera.lookAt(0.0, 0.0, 0.0)
                camera.asDynamic().updateMatrixWorld()
                repeat(80) { floor.onBeforeRender(renderer, scene, camera) }

                val atMid = picture.viewport.z.unsafeCast<Int>()

                withClue("the share mid draws close over the floor: $atMid of 1280") {
                    (atMid < 1200) shouldBe true
                }

                stage.reflections(ReflectionQuality.High)
                repeat(80) { floor.onBeforeRender(renderer, scene, camera) }
                (drawn[drawn.size - 2].unsafeCast<List<dynamic>>()[0] === picture) shouldBe true
                picture.viewport.z.unsafeCast<Int>() shouldBe 1280

                // the reflections at low: half the pixels each way, in a new picture, the old one freed
                stage.reflections(ReflectionQuality.Low)
                floor.onBeforeRender(renderer, scene, camera)

                val low: dynamic = drawn[drawn.size - 2].unsafeCast<List<dynamic>>()[0]

                (low.width.unsafeCast<Int>() to low.height.unsafeCast<Int>()) shouldBe (640 to 400)
                freed shouldBe 1

                // and at high the screen's own pixels again
                stage.reflections(ReflectionQuality.High)
                floor.onBeforeRender(renderer, scene, camera)

                val high: dynamic = drawn[drawn.size - 2].unsafeCast<List<dynamic>>()[0]

                (high.width.unsafeCast<Int>() to high.height.unsafeCast<Int>()) shouldBe (1280 to 800)

                // a screen past mid's cap: mid is cut to 1920 by 1200, and low is half of that each way, not the
                // screen's half (a quarter of mid's pixels on every screen)
                r.domElement = js("({ width: 3840, height: 2400 })")

                val sizeAt = { quality: ReflectionQuality ->
                    stage.reflections(quality)
                    floor.onBeforeRender(renderer, scene, camera)

                    val made: dynamic = drawn[drawn.size - 2].unsafeCast<List<dynamic>>()[0]

                    made.width.unsafeCast<Int>() to made.height.unsafeCast<Int>()
                }

                sizeAt(ReflectionQuality.Mid) shouldBe (1920 to 1200)
                sizeAt(ReflectionQuality.Low) shouldBe (960 to 600)
                stage.dispose()
                freed shouldBe 1
            } finally {
                stage.dispose()
            }
        }
    }

    "at fog low the mirror is drawn from the start, and hides the fog that lies on the floor then, also one made anew" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val renderer = standInRenderer()
            val r: dynamic = renderer
            var target: dynamic = "the screen"
            val scene = three.createScene()
            // for each drawing of the scene itself: the fog's sheets there, and how many of them were shown
            val fogSeen = mutableListOf<Pair<Int, Int>>()

            r.domElement = js("({ width: 1280, height: 800 })")
            r.autoClear = true
            r.state = js("({ buffers: { depth: { setMask: function () {} } } })")
            r.shadowMap.autoUpdate = true
            r.getRenderTarget = { target }
            r.setRenderTarget = { to: dynamic -> target = to }
            r.render = { what: dynamic, _: dynamic ->
                if (what === scene) {
                    val fog = sheetsOf(scene)

                    fogSeen.add(Pair(fog.size, fog.count { it.visible }))
                }
            }

            val stage = addressedStage(query = "?floor=mirror&fog=low", scene = scene, camera = camera, renderer = renderer)

            try {
                val floor: dynamic = scene.children.first()

                camera.position.set(0.0, 2.5, 12.0)
                camera.lookAt(0.0, 1.0, 0.0)
                camera.asDynamic().updateMatrixWorld()
                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe true
                floor.onBeforeRender(renderer, scene, camera)

                // the mirror drew the scene with the sheets of the fog at low hidden, and shows them again after it
                fogSeen shouldBe listOf(Pair(LOW, 0))
                sheetsOf(scene).count { it.visible } shouldBe LOW

                // the fog made anew at high: its new sheets are the ones hidden now
                stage.fog(FogQuality.High)
                fogSeen.clear()
                floor.onBeforeRender(renderer, scene, camera)
                fogSeen shouldBe listOf(Pair(HIGH, 0))
                sheetsOf(scene).count { it.visible } shouldBe HIGH
            } finally {
                stage.dispose()
            }
        }
    }

    "?reflections=off: the mirror floor the look chose is not put on the floor until the reflections are on" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val scene = three.createScene()
            val stage = addressedStage(
                query = "?floor=mirror&reflections=off",
                scene = scene,
                camera = camera,
                renderer = standInRenderer(),
            )

            try {
                val floor: dynamic = scene.children.first()
                val plain: dynamic = floor.material

                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe false

                stage.reflections(ReflectionQuality.Mid)
                (floor.material !== plain) shouldBe true
                (js("Object.prototype.hasOwnProperty").call(floor, "onBeforeRender") == true) shouldBe true
            } finally {
                stage.dispose()
            }
        }
    }

    "the stage's edge stands where the fence and the wall stand" {
        Fence.MESH_Z shouldBe StageEdge.BACK
        BackWall.Z shouldBe StageEdge.BACK
    }

    "the mirror draws only the box of the stage's floor the camera sees, and nothing where it sees none of it" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val renderer = standInRenderer()
            val r: dynamic = renderer
            var target: dynamic = "the screen"
            val drawn = mutableListOf<dynamic>()
            val scene = three.createScene()

            r.domElement = js("({ width: 1280, height: 800 })")
            r.autoClear = true
            r.state = js("({ buffers: { depth: { setMask: function () {} } } })")
            r.getRenderTarget = { target }
            r.setRenderTarget = { to: dynamic -> target = to }
            r.render = { _: dynamic, _: dynamic -> drawn.add(target) }

            val stage = addressedStage(query = "?floor=mirror", scene = scene, camera = camera, renderer = renderer)
            val floor: dynamic = scene.children.first()

            fun frame(lookAt: Triple<Double, Double, Double>) {
                drawn.clear()
                camera.position.set(0.0, 2.5, 12.0)
                camera.lookAt(lookAt.first, lookAt.second, lookAt.third)
                camera.asDynamic().updateMatrixWorld()
                floor.onBeforeRender(renderer, scene, camera)
            }

            try {
                // the stage before the camera, below the horizon: the mirror and the widths drawn, each only within
                // the box the stage's floor fills on the screen, which leaves out the sky above it
                frame(Triple(0.0, 1.0, 0.0))
                drawn.size shouldBe 2

                val picture: dynamic = drawn[0]
                val cut: dynamic = picture.scissor

                (picture.scissorTest == true) shouldBe true
                (drawn[1].scissorTest == true) shouldBe true
                (cut.y.unsafeCast<Double>() >= 0.0) shouldBe true
                (cut.y.unsafeCast<Double>() + cut.w.unsafeCast<Double>() < 800.0) shouldBe true

                // the camera turned to the audience, the stage behind it: nothing of it seen, nothing drawn
                frame(Triple(0.0, 2.5, 40.0))
                drawn.size shouldBe 0
            } finally {
                stage.dispose()
            }
        }
    }

    "the blur's widths are drawn from the mirror's depth into a picture of their own, freed with the mirror's" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val renderer = standInRenderer()
            val r: dynamic = renderer
            var target: dynamic = "the screen"
            val drawn = mutableListOf<Pair<dynamic, dynamic>>()
            val scene = three.createScene()

            r.domElement = js("({ width: 1280, height: 800 })")
            r.autoClear = true
            r.state = js("({ buffers: { depth: { setMask: function () {} } } })")
            r.getRenderTarget = { target }
            r.setRenderTarget = { to: dynamic -> target = to }
            // (a Pair made by hand: `to` on a dynamic would be looked for on the object)
            r.render = { what: dynamic, _: dynamic -> drawn.add(Pair(target, what)) }

            val stage = addressedStage(query = "?floor=mirror", scene = scene, camera = camera, renderer = renderer)
            val floor: dynamic = scene.children.first()

            fun frame() {
                drawn.clear()
                floor.onBeforeRender(renderer, scene, camera)
            }

            try {
                camera.position.set(0.0, 2.5, 12.0)
                camera.lookAt(0.0, 1.0, 0.0)
                camera.asDynamic().updateMatrixWorld()
                frame()

                // the mirror first, then the widths: into a picture half the mirror's size each way, without a depth
                // of its own, from a scene of their own that reads the mirror's depth; the screen's again after it
                drawn.size shouldBe 2

                val picture: dynamic = drawn[0].first
                val widths: dynamic = drawn[1].first
                val pass: dynamic = drawn[1].second
                val shape: dynamic = pass.children[0]

                (drawn[0].second === scene) shouldBe true
                (pass !== scene) shouldBe true
                (widths !== picture) shouldBe true
                (widths.width.unsafeCast<Int>() to widths.height.unsafeCast<Int>()) shouldBe (640 to 400)
                (widths.depthTexture == null) shouldBe true
                (shape.material.uniforms.uMirrorDepth.value === picture.depthTexture) shouldBe true
                (target === "the screen") shouldBe true

                // the same size again: the same widths' picture
                frame()
                (drawn[1].first === widths) shouldBe true

                var widthsFreed = 0
                var drawingFreed = 0
                var shapeFreed = 0

                widths.addEventListener("dispose") { _: dynamic -> widthsFreed++ }
                shape.material.addEventListener("dispose") { _: dynamic -> drawingFreed++ }
                shape.geometry.addEventListener("dispose") { _: dynamic -> shapeFreed++ }

                // the fog at low leaves the mirror as it is: the same widths' picture
                stage.fog(FogQuality.Low)
                frame()
                (drawn[1].first === widths) shouldBe true
                widthsFreed shouldBe 0

                // the reflections off take the mirror off: the widths' picture goes with the mirror's, the drawing is kept
                stage.reflections(ReflectionQuality.Off)
                widthsFreed shouldBe 1
                drawingFreed shouldBe 0
                shapeFreed shouldBe 0

                // on again: a new widths' picture, drawn by the same drawing
                stage.reflections(ReflectionQuality.Mid)
                frame()

                val again: dynamic = drawn[1].first

                (again !== widths) shouldBe true
                (drawn[1].second === pass) shouldBe true
                again.addEventListener("dispose") { _: dynamic -> widthsFreed++ }

                // the stage given up: the picture, the drawing and its shape freed
                stage.dispose()
                widthsFreed shouldBe 2
                drawingFreed shouldBe 1
                shapeFreed shouldBe 1
            } finally {
                stage.dispose()
            }
        }
    }

    "the shadows start at the address's quality" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 75.0, aspect = 1.5, near = 1.0, far = 1000.0)
            val scene = three.createScene()
            val stage = addressedStage(query = "?shadows=low", scene = scene, camera = camera, renderer = standInRenderer())

            try {
                val spots = scene.children.filter { it.asDynamic().isSpotLight == true }.map { it.asDynamic() }

                spots.filter { it.castShadow == true }.map { it.shadow.mapSize.x.unsafeCast<Int>() } shouldBe
                    listOf(1024, 1024, 1024)
            } finally {
                stage.dispose()
            }
        }
    }

    "the haze gives way to the band's shadows behind the fence with ?haze=parts, once the lamp has a map; it closes slowly" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val scene = three.createScene()
            val stage = addressedStage(
                query = "?stage=mesh&haze=parts&front=1",
                scene = scene,
                camera = camera,
                renderer = standInRenderer(),
            )
            val front: dynamic = scene.children.single { it.asDynamic().isSpotLight == true && it.position.z == 10.5 }

            /** How far each sheet of the haze has drawn back. */
            fun parts(): List<Double> = sheetsOf(scene).map { it.asDynamic().material.uniforms.uParts.value.unsafeCast<Double>() }

            try {
                // the lamp is on, but has no map yet: nothing parts
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                parts().size shouldBe HIGH
                parts().all { it == 0.0 } shouldBe true

                // a map as three.js would have made it: the haze opens with the lamp, reading that map
                val depth: dynamic = js("({})")

                front.shadow.map = js("({})")
                front.shadow.map.depthTexture = depth
                stage.lightAt(t = 62.1, house = 1.0, waiting = false)

                val opened = parts().first()

                opened shouldBeGreaterThan 0.0
                parts().all { it == opened } shouldBe true
                (sheetsOf(scene).first().asDynamic().material.uniforms.uFrontShadow.value === depth) shouldBe true
                (sheetsOf(scene).first().asDynamic().material.uniforms.uFrontShadowMatrix.value === front.shadow.matrix) shouldBe true

                // turned back (the key h): it closes over a second or two, not in one frame
                stage.haze(HazeLook.Whole)
                stage.lightAt(t = 62.2, house = 1.0, waiting = false)

                val closing = parts().first()

                closing shouldBeGreaterThan 0.0
                (closing < opened) shouldBe true
            } finally {
                front.shadow.map = null
                stage.dispose()
            }
        }
    }

    "the front lamp's shadow keeps being drawn while the haze's clearing fades after the lamp went dark, and stops after" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val scene = three.createScene()
            val stage = addressedStage(
                query = "?stage=mesh&haze=parts&front=1",
                scene = scene,
                camera = camera,
                renderer = standInRenderer(),
            )
            val front: dynamic = scene.children.single { it.asDynamic().isSpotLight == true && it.position.z == 10.5 }

            /** Whether three.js would draw the front lamp's shadow this frame. */
            fun drawn(): Boolean = front.shadow.autoUpdate == true

            try {
                // the lamp on, its shadow made: drawn, and the haze opens
                front.shadow.map = js("({ depthTexture: {} })")
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                stage.lightAt(t = 62.2, house = 1.0, waiting = false)
                drawn() shouldBe true

                // the lamp dark (waiting: the lamp is off): the clearing still fades and reads its shadow, so it is drawn
                stage.lightAt(t = 62.3, house = 1.0, waiting = true)
                (front.intensity.unsafeCast<Double>() == 0.0) shouldBe true
                drawn() shouldBe true

                // the clearing closed (some 1.6 s of the show's time): a dark lamp's shadow is not drawn any more
                repeat(12) {
                    stage.lightAt(t = 62.4 + 0.2 * it, house = 1.0, waiting = true)
                }
                drawn() shouldBe false
            } finally {
                front.shadow.map = null
                stage.dispose()
            }
        }
    }

    "the underworld comes into the mirror over about two seconds and goes over three; without the mirror drawn it never comes" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val mirrored = addressedStage(
                query = "?floor=mirror",
                scene = three.createScene(),
                camera = camera,
                renderer = standInRenderer(),
            )
            val plain = addressedStage(
                query = "",
                scene = three.createScene(),
                camera = camera,
                renderer = standInRenderer(),
            )
            val unreflected = addressedStage(
                query = "?floor=mirror&reflections=off",
                scene = three.createScene(),
                camera = camera,
                renderer = standInRenderer(),
            )

            try {
                mirrored.lightAt(t = 62.0, house = 1.0, waiting = false)
                plain.lightAt(t = 62.0, house = 1.0, waiting = false)
                unreflected.lightAt(t = 62.0, house = 1.0, waiting = false)
                mirrored.underworld shouldBe 0.0

                // turned on (the key v), and a tenth of a second of the show's time on
                listOf(mirrored, plain, unreflected).forEach { it.underworld(UnderworldLook.On) }
                mirrored.lightAt(t = 62.1, house = 1.0, waiting = false)
                plain.lightAt(t = 62.1, house = 1.0, waiting = false)
                unreflected.lightAt(t = 62.1, house = 1.0, waiting = false)

                val coming = mirrored.underworld

                coming shouldBeGreaterThan 0.0
                (coming < 0.25) shouldBe true
                plain.underworld shouldBe 0.0
                unreflected.underworld shouldBe 0.0

                // turned off (the key v): it goes, more slowly than it came
                mirrored.underworld(UnderworldLook.Off)
                mirrored.lightAt(t = 62.2, house = 1.0, waiting = false)

                val going = mirrored.underworld

                (going < coming) shouldBe true
                going shouldBeGreaterThan 0.0

                // while the show's time stands nothing moves; a jump in time puts it where it rests at once
                mirrored.lightAt(t = 62.2, house = 1.0, waiting = false)
                mirrored.underworld shouldBe going
                mirrored.lightAt(t = 72.2, house = 1.0, waiting = false)
                mirrored.underworld shouldBe 0.0
            } finally {
                mirrored.dispose()
                plain.dispose()
                unreflected.dispose()
            }
        }
    }

    "the lamp's creep for the ghosts stands all the way in from the first frame, where following it comes to (KLANG-00542)" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val settled = addressedStage(
                query = "?stage=mesh&world=ghosts",
                scene = three.createScene(),
                camera = camera,
                renderer = standInRenderer(),
            )
            val followed = addressedStage(query = "?stage=mesh", scene = three.createScene(), camera = camera, renderer = standInRenderer())

            try {
                settled.lightAt(t = 62.0, house = 1.0, waiting = false)
                // the other turned to the ghosts while the time runs, and followed for a minute of the show's time
                followed.lightAt(t = 62.0, house = 1.0, waiting = false)
                followed.world(WorldLook.Ghosts)

                for (i in 1..240) {
                    followed.lightAt(t = 62.0 + 0.25 * i, house = 1.0, waiting = false)
                }

                followed.ghostPull shouldBeGreaterThan 0.0
                settled.ghostPull shouldBe (followed.ghostPull plusOrMinus 1e-9)
            } finally {
                settled.dispose()
                followed.dispose()
            }
        }
    }

    "the theatre's crystals turn to fire at once on a jump in time, and over seconds while the time runs (KLANG-00542)" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val scene = three.createScene()
            val stage = addressedStage(
                query = "?stage=mesh&vista=ship&theatre=tiers",
                scene = scene,
                camera = camera,
                renderer = standInRenderer(),
            )

            /** How far the theatre of stone's lights have turned to crystals. */
            fun crystals(): Double {
                var found = Double.NaN

                scene.traverse {
                    val uniform: dynamic = it.asDynamic().material?.uniforms?.uCrystal

                    if (uniform != null && uniform != undefined) {
                        found = uniform.value.unsafeCast<Double>()
                    }
                }

                return found
            }

            try {
                // space from the first frame: crystals
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                crystals() shouldBe 1.0

                // the wall chosen while the time runs: space is still seen as the wall closes, the crystals stay
                stage.vista(VistaLook.Wall)
                stage.lightAt(t = 62.1, house = 1.0, waiting = false)
                crystals() shouldBe 1.0

                // ten seconds on (the arrow key): the wall is closed, and the fire burns at once
                stage.lightAt(t = 72.1, house = 1.0, waiting = false)
                crystals() shouldBe 0.0
            } finally {
                stage.dispose()
            }
        }
    }

    "the whole look turned at once (the key x): the fence, the mirror and the haze behind it; and back" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val scene = three.createScene()
            val stage = Stage(show = Show(seed = 1), scene = scene, camera = camera, renderer = standInRenderer(), kick = KICK)

            try {
                val floor: dynamic = scene.children.first()
                val plain: dynamic = floor.material
                val wall = scene.children.single { it.asDynamic().geometry?.parameters?.width == 60.0 }

                stage.turn(LookVariants.NEW)
                stage.shadowsAt shouldBe Fence.BACK_Z
                wall.visible shouldBe false
                (floor.material !== plain) shouldBe true
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)

                stage.turn(LookVariants())
                stage.shadowsAt shouldBe BackWall.Z
                wall.visible shouldBe true
                (floor.material === plain) shouldBe true
                stage.lightAt(t = 62.1, house = 1.0, waiting = false)
            } finally {
                stage.dispose()
            }
        }
    }

    "without ?haze=parts, or before the wall, the haze never reads the lamp's shadows" {
        withThree { three ->
            Three.addon = three

            for (query in listOf("?stage=mesh&front=1", "?haze=parts&front=1")) {
                val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
                val scene = three.createScene()
                val stage = addressedStage(query = query, scene = scene, camera = camera, renderer = standInRenderer())
                val front: dynamic = scene.children.single { it.asDynamic().isSpotLight == true && it.position.z == 10.5 }

                try {
                    front.shadow.map = js("({ depthTexture: {} })")
                    stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                    stage.lightAt(t = 62.1, house = 1.0, waiting = false)
                    sheetsOf(scene).size shouldBe HIGH
                    sheetsOf(scene).all { it.asDynamic().material.uniforms.uParts.value == 0.0 } shouldBe true
                } finally {
                    front.shadow.map = null
                    stage.dispose()
                }
            }
        }
    }

    "the lamps' shadows on the opened wall go by the scenery: three's own lookup, wrapped where the lights are worked out" {
        withThree { three ->
            Three.addon = three

            // the wrap takes three's lookup as it is (r186): six arguments, called so in the spot lamps' loop; another
            // three.js that changes it must change the wrap with it
            val lights = three.raw.ShaderChunk.lights_fragment_begin.unsafeCast<String>()

            lights shouldContain "getShadow( spotShadowMap[ i ], spotLightShadow.shadowMapSize, spotLightShadow.shadowIntensity, " +
                "spotLightShadow.shadowBias, spotLightShadow.shadowRadius, vSpotLightCoord[ i ] )"

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val scene = three.createScene()
            val stage = addressedStage(query = "?stage=mesh", scene = scene, camera = camera, renderer = standInRenderer())

            try {
                val back: dynamic = scene.children.map { it.asDynamic().material }.single { m ->
                    m != null && m.customProgramCacheKey().unsafeCast<String>() == "fence-back-stains-sun-ghosts"
                }
                val lib: dynamic = three.raw.ShaderLib.standard
                val shader: dynamic = js("({})")

                shader.vertexShader = lib.vertexShader
                shader.fragmentShader = lib.fragmentShader
                shader.uniforms = js("({})")
                back.onBeforeCompile(shader)

                shader.fragmentShader.unsafeCast<String>() shouldContain "#define getShadow(m, s, i, b, r, c) " +
                    "mix(1.0, getShadow(m, s, i, b, r, c), shadowKeep)\n#include <lights_fragment_begin>\n#undef getShadow"
                (shader.uniforms.uScreen != null) shouldBe true
            } finally {
                stage.dispose()
            }
        }
    }

    "the band's shadows show before the wall and the closed fence, never where space lies behind the fence" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)

            for ((query, screen) in listOf("?stage=mesh&front=1" to 1.0, "?stage=mesh&vista=ship&front=1" to 0.0, "" to 1.0)) {
                val scene = three.createScene()
                val stage = addressedStage(query = query, scene = scene, camera = camera, renderer = standInRenderer())

                try {
                    stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                    withClue(query) { stage.screen shouldBe screen }
                } finally {
                    stage.dispose()
                }
            }
        }
    }

    "behind the fence the haze holds the lamp's map even where it does not part, and lets go of a map the lamp gave up" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val scene = three.createScene()
            val stage = addressedStage(query = "?stage=mesh&front=1", scene = scene, camera = camera, renderer = standInRenderer())
            val front: dynamic = scene.children.single { it.asDynamic().isSpotLight == true && it.position.z == 10.5 }

            /** What each sheet of the haze reads as the lamp's map. */
            fun held(): List<dynamic> = sheetsOf(scene).map { it.asDynamic().material.uniforms.uFrontShadow.value }

            try {
                // an empty shadow sampler all the time took the front lamp's light off the fence (the stills of
                // 2026-11-20): the haze reads the lamp's own map as soon as there is one
                val depth: dynamic = js("({})")

                front.shadow.map = js("({})")
                front.shadow.map.depthTexture = depth
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                held().all { it === depth } shouldBe true
                sheetsOf(scene).all { it.asDynamic().material.uniforms.uParts.value == 0.0 } shouldBe true

                // the map given up (another shadow quality): not kept, three.js would make a freed one anew
                front.shadow.map = null
                stage.lightAt(t = 62.1, house = 1.0, waiting = false)
                held().all { it == null } shouldBe true
            } finally {
                front.shadow.map = null
                stage.dispose()
            }
        }
    }

    "the front lamp's shadows land on the wall, or behind the fence on the surface there; the stage says which and the lamp" {
        withThree { three ->
            Three.addon = three

            val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
            val scene = three.createScene()
            val stage = addressedStage(query = "?front=1", scene = scene, camera = camera, renderer = standInRenderer())

            try {
                stage.shadowsAt shouldBe -8.0
                stage.front shouldBe FrontLight.off
                stage.lightAt(t = 62.0, house = 1.0, waiting = false)
                stage.front shouldBe FrontLight(level = 1.0, strobing = false)
                listOf(stage.frontLamp.x, stage.frontLamp.y, stage.frontLamp.z) shouldBe listOf(0.0, 0.25, 10.5)
                stage.look(StageLook.Mesh)
                stage.shadowsAt shouldBe -10.5
            } finally {
                stage.dispose()
            }
        }
    }

    "the stage is handed the address's opening: the front lamp lights the walk-in (KLANG-00547)" {
        withThree { three ->
            Three.addon = three

            // what the front lamp gives 7 s before the song, after the click, under each address
            val levels = listOf("?opening=night", "?opening=off").map { query ->
                val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
                val stage = addressedStage(query = query, scene = three.createScene(), camera = camera, renderer = standInRenderer())

                try {
                    stage.lightAt(t = -7.0, house = 1.0, waiting = false)
                    stage.front
                } finally {
                    stage.dispose()
                }
            }

            levels shouldBe listOf(FrontLight(level = 1.0, strobing = false), FrontLight.off)
        }
    }

    "the stage is handed the address's ?nosky: the night sky is left out (KLANG-00547)" {
        withThree { three ->
            Three.addon = three

            // what stands in the scene under each address: the sky is one group of its own
            val counts = listOf("", "?nosky").map { query ->
                val camera = three.createPerspectiveCamera(fov = 35.0, aspect = 1.6, near = 0.1, far = 110.0)
                val scene = three.createScene()
                val stage = addressedStage(query = query, scene = scene, camera = camera, renderer = standInRenderer())

                try {
                    scene.children.size
                } finally {
                    stage.dispose()
                }
            }

            (counts[0] - counts[1]) shouldBe 1
        }
    }
})

/**
 * Each stage's steps on the show's clock, as the live act makes them for its one stage (KLANG-00542): a JavaScript
 * WeakMap, so a stage's entry goes with the stage and nothing grows from test to test.
 */
private val stepsOf: dynamic = js("new WeakMap()")

/** Lights the stage at the show's time [t], stepped from the time it was lit at before (its first light settles). */
private fun Stage.lightAt(t: Double, house: Double, waiting: Boolean) {
    if (stepsOf.has(this) != true) {
        stepsOf.set(this, ShowSteps())
    }

    val steps = stepsOf.get(this).unsafeCast<ShowSteps>()

    light(step = steps.next(t), house = house, waiting = waiting)
}

/**
 * A stage of a show of seed 1 under the address of [query], read as the live act reads it (KLANG-00547): the fog, the
 * shadows, the reflections, the look, the opening and the tools for trials.
 */
private fun addressedStage(query: String, scene: Scene, camera: PerspectiveCamera, renderer: WebGLRenderer): Stage {
    val switches = Switches.parse(query)
    val trials = Trials.of(switches)

    return Stage(
        show = Show(seed = 1),
        scene = scene,
        camera = camera,
        renderer = renderer,
        kick = KICK,
        fog = FogQuality.of(switches),
        shadows = ShadowQuality.of(switches),
        reflections = ReflectionQuality.of(switches),
        variants = LookVariants.of(switches),
        opensIn = WorldLook.opening(switches),
        noSky = trials.noSky,
        drift = trials.drift,
        lightTrials = trials.lights,
    )
}

/** The fog's sheets in [scene]: what reads the fog's maps, or works it out at its own height. */
private fun sheetsOf(scene: Scene): List<Object3D> = scene.children.filter {
    val uniforms: dynamic = it.asDynamic().material?.uniforms

    uniforms?.uMaps != null || uniforms?.uHeight != null
}
