/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.workshop.threejs.Matrix4
import io.peekandpoke.klang.workshop.threejs.RenderTargetOptions
import io.peekandpoke.klang.workshop.threejs.ShaderMaterial
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.TextureDataType
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.WebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.createWebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.getRenderTarget
import io.peekandpoke.klang.workshop.threejs.setRenderTarget
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.kraft.addons.threejs.js.Camera
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import kotlin.js.Promise

/**
 * The land behind the fence and all round the theatre, drawn once for each picture the stage is drawn into, before
 * the stage (KLANG-00516, step 1): a scene of its own, its pass working out the land ([FarLand.pass]) along
 * the eye's ray through every pixel, into a picture of the same size. The surface behind the fence and the band round
 * the eye ([PlaceBand]) read it at their own pixel ([READ_GLSL]) instead of each working the land out again; the
 * mirror's picture gets its own, from its own camera, as large as the mirror draws.
 *
 * Each pixel holds the land's light, already times how much of the pixel it covers, and that cover (the pass's,
 * `vLand`, with the land's things over it), in half floats (bytes where the card cannot draw those): the light before
 * tone mapping. The sky where it covers nothing is the reader's (it is cheap).
 *
 * Drawn from the stage scene's `onBeforeRender` ([before]), which three.js calls at the start of every render of it,
 * the mirror's nested one too, before it sets anything up for that render; [after] (its `onAfterRender`) hands the
 * readers the picture of the render around it again. Only while the land is seen at all ([need]).
 *
 * The land's light comes from [uniforms], the same the band reads; the picture to read and its size go back into
 * them (`uLandPicture`, `uLandSize`). [seed]: the show's, for what a land leaves to chance ([Garden]).
 */
internal class FarScene(private val uniforms: Uniforms, private val seed: Int) {

    /** The picture the readers read in the render being drawn, and its size in pixels. */
    private val picture: Uniform<dynamic> = uniform(null)
    private val size: Uniform<dynamic> = uniform(Three.addon.createVector2(1.0, 1.0))

    /** From the screen's corners (-1 to 1) to the world, for the camera being drawn from. */
    private val fromClip: Uniform<Matrix4> = uniform(mat4())

    private val scene = Three.addon.createScene()

    /** The camera the pass is drawn with: placed where the stage's camera is, for `cameraPosition`. */
    private val camera: Camera = Three.addon.createPerspectiveCamera(fov = 50.0, aspect = 1.0, near = 0.1, far = 10.0)

    /**
     * The lands made so far, each with what stands in it, drawn over its pass while it is the land ([program]). One is made when
     * it is first asked for, which is before the show, one after the other ([Fence.warm]): all in one go held the page. (With
     * a fence first made in the show, by a turn of the look, each comes with its first turn, and that frame waits for it.)
     */
    private val lands = mutableMapOf<VistaLook, FarLand>()

    /** Each land's pass, a program of its own. */
    private val passes = mutableMapOf<FarLand, ShaderMaterial>()

    private val quad = Three.addon.create<Mesh>("Mesh", Three.addon.createPlaneGeometry(width = 2.0, height = 2.0))

    /** The land drawn now ([program]); null: none (the wall closed). */
    private var shown: FarLand? = null

    /** The pictures, one for each picture the stage is drawn into (the screen, the mirror's), the last used last. */
    private val pictures = mutableListOf<Drawn>()

    /** The pictures of the renders under way, the innermost last (a mirror's render runs inside the screen's). */
    private val drawing = mutableListOf<WebGLRenderTarget?>()

    /** Whether the land is seen this frame ([need]). */
    private var needed = false

    /** The frames begun (outermost renders), and the screen's size read for the screen's picture. */
    private var frames = 0
    private val buffer: dynamic = Three.addon.createVector2()

    /** Whether the card can draw into half floats; asked once, when the first picture is made. */
    private var halfFloats: Boolean? = null

    init {
        uniforms.asDynamic()["uLandPicture"] = picture
        uniforms.asDynamic()["uLandSize"] = size
        uniforms.asDynamic()["uFromClip"] = fromClip

        quad.frustumCulled = false
        // first of all: it covers every pixel, without depth, and three.js would sort a solid thing ([FarDraw.SOLID])
        // before it by distance
        quad.renderOrder = -1000
        scene.add(quad)

        // placed by hand each render, as the stage's camera stands ([before])
        camera.asDynamic().matrixAutoUpdate = false
        camera.asDynamic().matrixWorldAutoUpdate = false
    }

    /** Whether the land is seen this frame at all: on the opened wall or round the eye. Not drawn otherwise. */
    fun need(seen: Boolean) {
        needed = seen
    }

    /** Takes the land [look] as the one to draw: its pass, and what stands in it; none for the wall. */
    fun program(look: VistaLook) {
        shown = lands[look] ?: made(look)
        shown?.let { quad.asDynamic().material = passes.getValue(it) }
        lands.values.forEach { it.show(it === shown) }
    }

    /** Makes the land [look]; null for the wall. */
    private fun made(look: VistaLook): FarLand? = landOf(look = look, uniforms = uniforms, seed = seed)?.also { land ->
        lands[look] = land
        passes[land] = passOf(uniforms = uniforms, land = land)
        land.things.forEach { scene.add(it) }
    }

    /**
     * Draws the land for the render of the stage about to begin, seen from [eye], into the picture of the same size as
     * [target] (null: the screen), and has the readers read it; called from the stage scene's `onBeforeRender`.
     */
    fun before(renderer: WebGLRenderer, eye: Camera, target: dynamic) {
        if (drawing.isEmpty()) {
            frames++
            letGo()
        }

        val land = shown

        if (!needed || land == null) {
            drawing.add(null)

            return
        }

        land.prepare(renderer)

        val drawn = pictureFor(renderer = renderer, target = target)
        val from: dynamic = eye
        val to: dynamic = camera

        to.matrixWorld.copy(from.matrixWorld)
        to.matrixWorldInverse.copy(from.matrixWorldInverse)
        // its lens, for what stands in the land ([FarLand]), with a depth of its own ([farDepth]): the stage's ends at
        // 110 m, for the depth's precision at the stage's centimetres
        to.projectionMatrix.copy(from.projectionMatrix)
        farDepth(to.projectionMatrix.elements)
        to.projectionMatrixInverse.copy(to.projectionMatrix).invert()
        fromClip.value.asDynamic().multiplyMatrices(from.matrixWorld, from.projectionMatrixInverse)

        land.ahead(renderer = renderer, camera = camera)

        val r: dynamic = renderer
        val drawnTo = renderer.getRenderTarget()
        val face = r.getActiveCubeFace()
        val level = r.getActiveMipmapLevel()

        try {
            renderer.setRenderTarget(drawn)
            renderer.render(scene, camera)
        } finally {
            r.setRenderTarget(drawnTo, face, level)
        }

        // (taken on only once drawn: a pass that throws leaves no picture behind for the render it was for)
        drawing.add(drawn)
        read(drawn)
    }

    /** The render [before] began is done: the readers read the picture of the render around it again. */
    fun after() {
        drawing.removeLastOrNull()

        drawing.lastOrNull()?.let { read(it) }
    }

    /**
     * Compiles the pass's program as it is now ahead, as it will draw (into a picture); gives the card's promise, kept at once
     * for the wall.
     */
    fun compileAsync(renderer: WebGLRenderer): dynamic {
        // (the wall: no land, no pass)
        val land = shown ?: return Promise.resolve(Unit)

        // (what the land reads instead of working it out, made here too: while the stage warms up, not in the show)
        land.prepare(renderer)

        val drawnTo = renderer.getRenderTarget()
        val into = made(renderer = renderer, width = 1, height = 1)

        try {
            renderer.setRenderTarget(into)

            return renderer.asDynamic().compileAsync(scene, camera)
        } finally {
            renderer.setRenderTarget(drawnTo)
            into.dispose()
        }
    }

    fun dispose() {
        // (what stands in the lands with it)
        scene.disposeTree()
        lands.values.forEach { it.dispose() }
        passes.values.forEach { it.dispose() }
        pictures.forEach { it.picture.dispose() }
        pictures.clear()
    }

    private fun read(drawn: WebGLRenderTarget) {
        picture.value = drawn.texture
        size.value.set(drawn.width, drawn.height)
    }

    /**
     * The picture for [target] (null: the screen): as large as it, drawing the same part of it (the mirror draws only a
     * part of its picture); made or grown as needed, the least used one let go where there are too many.
     */
    private fun pictureFor(renderer: WebGLRenderer, target: dynamic): WebGLRenderTarget {
        val r: dynamic = renderer
        val wide: Int
        val tall: Int

        // (at least a pixel each way: a folded-away canvas draws nothing, and a picture of none is an error on the card)
        if (target == null) {
            r.getDrawingBufferSize(buffer)
            wide = buffer.x.unsafeCast<Double>().toInt().coerceAtLeast(1)
            tall = buffer.y.unsafeCast<Double>().toInt().coerceAtLeast(1)
        } else {
            wide = target.width.unsafeCast<Int>().coerceAtLeast(1)
            tall = target.height.unsafeCast<Int>().coerceAtLeast(1)
        }

        val found = pictures.firstOrNull { it.target === target }
        val drawn = if (found != null) {
            pictures.remove(found)
            found
        } else {
            if (pictures.size >= MOST) {
                pictures.removeAt(0).picture.dispose()
            }

            Drawn(target = target, picture = made(renderer = renderer, width = wide, height = tall))
        }

        drawn.lastFrame = frames
        pictures.add(drawn)

        val p: dynamic = drawn.picture

        if (p.width != wide || p.height != tall) {
            p.setSize(wide, tall)
        }

        if (target == null) {
            // the part of the screen drawn, in its pixels, as this render will set it
            r.getCurrentViewport(p.viewport)
            p.scissorTest = r.getScissorTest()

            if (p.scissorTest == true) {
                r.getScissor(p.scissor)
                p.scissor.multiplyScalar(r.getPixelRatio()).floor()
            }
        } else {
            p.viewport.copy(target.viewport)
            p.scissor.copy(target.scissor)
            p.scissorTest = target.scissorTest
        }

        return drawn.picture
    }

    /**
     * Lets go of the pictures not drawn for [KEPT_FRAMES]: a mirror's whose picture was made anew (at a new size) or
     * that is off, and all of them a while after the land has gone. Not sooner: a shot that does not see the mirror
     * for a moment would have its picture made anew on the card at the cut back.
     */
    private fun letGo() {
        val gone = pictures.filter { it.lastFrame < frames - KEPT_FRAMES }

        gone.forEach { it.picture.dispose() }
        pictures.removeAll(gone)
    }

    /**
     * A picture [width] by [height]: of half floats where [renderer]'s card can draw them (the land's light before tone
     * mapping goes above 1 in the sun's glow), else of bytes, the glow cut at 1 and the dark night lands in visible
     * steps, rather than no land at all.
     */
    private fun made(renderer: WebGLRenderer, width: Int, height: Int): WebGLRenderTarget {
        val floats = halfFloats ?: canDrawHalfFloats(renderer).also { halfFloats = it }
        val options = jsObject<RenderTargetOptions> {
            type = if (floats) TextureDataType.HalfFloatType else TextureDataType.UnsignedByteType
            // the depth of what stands in the land ([FarLand]): a ridge hidden by the ground before it
            depthBuffer = true
            stencilBuffer = false
            // each pixel read at its own pixel: no blend between them
            asDynamic().minFilter = NEAREST
            asDynamic().magFilter = NEAREST
        }

        return Three.addon.createWebGLRenderTarget(width = width, height = height, options = options)
    }

    /** One picture: drawn for [target] (null: the screen), last in the frame [lastFrame]. */
    private class Drawn(val target: dynamic, val picture: WebGLRenderTarget) {
        var lastFrame = 0
    }

    companion object {
        /** The land [look], made; null for what is no land (the `when` names each look, so a new land cannot be left out by accident). */
        fun landOf(look: VistaLook, uniforms: Uniforms, seed: Int): FarLand? = when (look) {
            VistaLook.Ocean -> Ocean(uniforms)
            VistaLook.Peaks -> Peaks(uniforms)
            VistaLook.Woods -> Woods(uniforms)
            VistaLook.Ruins -> Ruins(uniforms)
            VistaLook.Desert -> Desert(uniforms)
            VistaLook.ShadowTheatre -> ShadowTheatre(uniforms)
            VistaLook.Garden -> Garden(uniforms = uniforms, seed = seed)
            VistaLook.Spaceship -> Spaceship()
            VistaLook.Wall, VistaLook.Tour -> null
        }

        private fun passOf(uniforms: Uniforms, land: FarLand): ShaderMaterial =
            Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
                this.uniforms = uniforms
                vertexShader = VERTEX
                fragmentShader = passFragment(land)
                depthWrite = false
                depthTest = false
            }).also {
                // the numbers as worked out: no tone mapping (into a picture three.js adds no colour space either)
                it.asDynamic().toneMapped = false
                it.holdLand(land.look)
            }

        /** How many pictures are kept at most: the screen's and the mirror's, and one more besides. */
        private const val MOST = 3

        /** How many frames a picture is kept undrawn ([letGo]): some two seconds. */
        const val KEPT_FRAMES = 120

        /** The far camera's depth, from and to how far in metres: the nearest trees at 22 m, the peaks' ground to 30 km. */
        const val NEAR = 2.0
        const val FAR = 50_000.0

        /**
         * The depth of a lens's matrix (three.js's, its numbers column by column; its depth is the third row: 2, 6, 10,
         * 14) made the far camera's: from [NEAR] to [FAR] whatever the lens had (the stage's camera ends at 110 m), and
         * no tilt of the depth across the picture (an oblique lens would have one; none of ours has today).
         */
        fun farDepth(e: dynamic) {
            e[2] = 0.0
            e[6] = 0.0
            e[10] = -(FAR + NEAR) / (FAR - NEAR)
            e[14] = -2.0 * FAR * NEAR / (FAR - NEAR)
        }

        /** three.js's `NearestFilter`. */
        private const val NEAREST = 1003

        /**
         * For the readers: the land as the far scene drew it at this pixel (`farLand()`: its light times its cover,
         * and the cover). Needs the uniforms `uLandPicture` and `uLandSize`.
         */
        val READ_GLSL = """
uniform sampler2D uLandPicture;
uniform vec2 uLandSize;
vec4 farLand() { return texture(uLandPicture, gl_FragCoord.xy / uLandSize); }"""

        val VERTEX = """
varying vec2 vClip;
void main() {
  vClip = position.xy;
  gl_Position = vec4(position.xy, 0.0, 1.0);
}"""

        /** The program of [land]'s pass: the land along the eye's ray through each pixel, with the air before it. */
        fun passFragment(land: FarLand): String {
            val air = land.air

            return """
${Fence.SUN_GLOW}
${land.pass}
${air?.glsl.orEmpty()}
uniform mat4 uFromClip;
varying vec2 vClip;
void main() {
  // the eye's ray through this pixel, as the stage's camera sees it
  vec4 far = uFromClip * vec4(vClip, 1.0, 1.0);
  vec3 dir = normalize(far.xyz / far.w - cameraPosition);
  float cover;
  vec3 land = vLand(cameraPosition, dir, vSun(), cover);
  gl_FragColor = vec4(land, cover);
${if (air != null) THROUGH_AIR else ""}
}"""
        }

        /**
         * The land's air, before its ground (the wood's; the desert's sand is a thing of its own) and before the sky, which
         * the readers paint behind it.
         */
        private const val THROUGH_AIR = """
  float to = dir.y < -0.0005 ? -cameraPosition.y / dir.y : 1e5;
  if (cover > 0.0 && to < 1e5) {
    gl_FragColor.rgb *= airGround(cameraPosition + dir * to);
  }
  vec4 air = airTo(vClip, cameraPosition, dir, to);
  gl_FragColor = vec4(gl_FragColor.rgb * air.a + air.rgb, 1.0 - (1.0 - cover) * air.a);"""
    }
}
