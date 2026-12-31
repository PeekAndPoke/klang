/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.RenderTargetOptions
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.TextureDataType
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.WebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.colorSpace
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.createWebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.extensions
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.getRenderTarget
import io.peekandpoke.klang.workshop.threejs.setRenderTarget
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.TextureWrapping
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject

/**
 * The toolbox: what the show's shaders read instead of working it out again for every pixel of every frame, made once
 * before the show starts, so that nothing of it is made while the show plays and no frame stutters for it (the
 * maintainer, 2026-12-13: a shared tool box "computed once before the show starts to avoid stutters during the show.
 * We can add more precomputed things to the tool box over time").
 *
 * Made a piece a frame ([step], while the figures load), not in one go: in one go it held up the page (the
 * maintainer, 2026-12-13: it "seems to fully block the ui. So we need to split this over multiple
 * 'requestAnimationFrame'"). Its shaders are compiled first, on the card's own time where it can
 * (`compileAsync`); then each [step] draws one of [BANDS] bands of a picture. What is not made yet is not shown
 * (`uNebulaShare`: 0 until the gas's picture is whole).
 *
 * What it holds:
 * - [nebula]: the gas of space ([VistaLook.Spaceship]) all round, as a picture of the whole sky ([NEBULA_WIDE] by half
 *   that, the sky's directions laid out by their angle round and their height). The gas took some 70 steps of noise
 *   for each pixel, twice a frame (round the eye and on the wall); now it is one look into the picture. Drawn on the
 *   graphics card, with half floats where the card can draw them, so the dark gas has no steps of
 *   brightness; else in bytes stored as sRGB (finer steps in the dark), which the card turns back on reading.
 *
 * A shader reads it through [TOOLBOX_GLSL] (included in [VISTA_GLSL]), with [uniforms] among its own. Each thing
 * added here gets a line above, a uniform in [uniforms], and its reading in [TOOLBOX_GLSL]. When the stage goes:
 * [dispose].
 *
 * What is drawn on the card is lost with the card's context (a GPU switch or reset): three.js makes its textures
 * again from their data, but a drawn picture has none, so space would show no gas until the page is loaded again.
 * Nothing in the live act handles a lost context yet.
 */
internal class Toolbox(private val renderer: WebGLRenderer) {

    private val halfFloats = canDrawHalfFloats(renderer)

    private val nebulaPicture: WebGLRenderTarget = Three.addon.createWebGLRenderTarget(
        width = NEBULA_WIDE,
        height = NEBULA_WIDE / 2,
        options = jsObject<RenderTargetOptions> {
            type = if (halfFloats) TextureDataType.HalfFloatType else TextureDataType.UnsignedByteType
            depthBuffer = false
            stencilBuffer = false
        },
    )

    /** The gas of space all round, as a texture ([TOOLBOX_GLSL]'s `vNebulaAt`). */
    val nebula: Uniform<dynamic> = uniform(nebulaPicture.texture)

    /** How far the gas shows: 0 until its picture is whole, then 1. */
    private val nebulaShare: Uniform<Double> = uniform(0.0)

    /** The gas's drawing: a quad filling the picture ([bakeScene]), seen by a camera of no account. */
    private val bakeScene = Three.addon.createScene()
    private val bakeCamera = Three.addon.createPerspectiveCamera(fov = 50.0, aspect = 1.0, near = 0.1, far = 10.0)

    /** Whether the drawing's shader is compiled, so a band can be drawn without waiting for it. */
    private var compiled = false

    /** How many of the picture's bands are drawn. */
    private var bands = 0

    /** Whether everything is made: the show can use all of it. */
    val ready: Boolean
        get() = bands >= BANDS

    /** How much of everything is made, 0 to 1. */
    val share: Double
        get() = bands.toDouble() / BANDS

    init {
        // round the sky the picture goes on where it began, so the look across that seam blends both sides
        nebulaPicture.texture.wrapS = TextureWrapping.RepeatWrapping
        nebulaPicture.texture.wrapT = TextureWrapping.ClampToEdgeWrapping
        // the picture has no smaller copies (a drawn picture's default): with them, the look across atan's seam, where
        // the next pixel's place jumps by a whole turn, would take the smallest copy and draw a line; without them it
        // reads the picture alike everywhere

        if (!halfFloats) {
            // three.js's SRGBColorSpace: stored as sRGB, read back as linear, by the card itself
            nebulaPicture.texture.colorSpace = "srgb"
        }

        val material = Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
            this.uniforms = uniformsOf()
            vertexShader = BAKE_VERTEX
            fragmentShader = NEBULA_BAKE
            depthWrite = false
            depthTest = false
        })
        // the numbers as worked out: no tone mapping, no colour space (into a picture three.js adds neither anyway)
        material.asDynamic().toneMapped = false

        val quad = Three.addon.createMesh(Three.addon.createPlaneGeometry(2.0, 2.0), material)
        quad.frustumCulled = false
        bakeScene.add(quad)
        compile()
    }

    /** The toolbox's uniforms by their names in [TOOLBOX_GLSL], for a shader's own. */
    fun uniforms(): List<Pair<String, Uniform<*>>> = listOf("uNebula" to nebula, "uNebulaShare" to nebulaShare)

    /**
     * Makes the next piece, once a frame until [ready]: one band of the gas's picture, once its shader is compiled.
     * Gives whether everything is made.
     */
    fun step(): Boolean {
        if (ready || !compiled) {
            return ready
        }

        val tall = NEBULA_WIDE / 2 / BANDS
        val target: dynamic = nebulaPicture
        // where the renderer draws to: the screen, or a picture of someone's own
        val drawnTo = renderer.getRenderTarget()

        try {
            // only this band: the quad still fills the whole picture, so each pixel gets its own direction
            target.scissorTest = true
            target.scissor.set(0, bands * tall, NEBULA_WIDE, tall)
            renderer.setRenderTarget(nebulaPicture)
            renderer.render(bakeScene, bakeCamera)
        } finally {
            target.scissorTest = false
            renderer.setRenderTarget(drawnTo)
        }

        bands++

        if (ready) {
            nebulaShare.value = 1.0
            bakeScene.disposeTree()
        }

        return ready
    }

    fun dispose() {
        nebulaPicture.dispose()

        if (!ready) {
            bakeScene.disposeTree()
        }
    }

    /**
     * Compiles the drawing's shader before the first band, on the card's own time where three.js can
     * (`compileAsync`, with the browser's parallel compiling); else the first band compiles it. Compiled as it draws:
     * into the picture (what three.js compiles depends on where it draws to).
     */
    private fun compile() {
        val r: dynamic = renderer

        if (r.compileAsync == undefined) {
            compiled = true

            return
        }

        val drawnTo = renderer.getRenderTarget()

        try {
            renderer.setRenderTarget(nebulaPicture)
            val done: dynamic = r.compileAsync(bakeScene, bakeCamera)
            done.then({ _: dynamic -> compiled = true }, { _: dynamic -> compiled = true })
        } finally {
            renderer.setRenderTarget(drawnTo)
        }
    }

    companion object {
        /** In how many bands the gas's picture is drawn, one a frame: a 32nd of the work in each. */
        const val BANDS = 32

        /** How many pixels the gas's picture has round the sky (half as many from the bottom to the top). */
        private const val NEBULA_WIDE = 2048

        private val BAKE_VERTEX = """
varying vec2 vUv;
void main() {
  vUv = uv;
  gl_Position = vec4(position.xy, 0.0, 1.0);
}"""

        /** The gas for each pixel of the picture: its direction from where it lies round and up ([NEBULA_GLSL]). */
        private val NEBULA_BAKE = """
$NOISE3_GLSL
$NEBULA_GLSL
$SKY_MAP_GLSL
varying vec2 vUv;
void main() {
  gl_FragColor = vec4(vNebula(vSkyDir(vUv)), 1.0);
}"""
    }
}

/** Whether [renderer]'s card can draw into a picture of half floats (WebGL 2 needs an extension for it). */
internal fun canDrawHalfFloats(renderer: WebGLRenderer): Boolean {
    val extensions = renderer.extensions

    return extensions.has("EXT_color_buffer_float") || extensions.has("EXT_color_buffer_half_float")
}

/**
 * A picture of the whole sky, its directions laid out by their angle round (left to right, a whole turn, straight
 * ahead toward -z in the middle) and their height (bottom to top, straight down to straight up): `vSkyDir(uv)`, the
 * direction a place of the picture shows, and `vSkyUv(dir)`, where a direction lies in it, the one undoing the other.
 */
private val SKY_MAP_GLSL = """
vec3 vSkyDir(vec2 uv) {
  float round_ = (uv.x - 0.5) * 6.2831853;
  float up = (uv.y - 0.5) * 3.1415927;
  return vec3(sin(round_) * cos(up), sin(up), -cos(round_) * cos(up));
}
vec2 vSkyUv(vec3 dir) {
  // straight up or down atan has no angle round: any will do there, but not an undefined one
  float back = abs(dir.x) + abs(dir.z) < 1e-7 ? -1.0 : -dir.z;
  return vec2(atan(dir.x, back) / 6.2831853 + 0.5, asin(clamp(dir.y, -1.0, 1.0)) / 3.1415927 + 0.5);
}
"""

/** Noise in three directions, smooth (`vNoise3`, 0 to 1) and in four octaves (`vFbm3`); `vHash3`, a random number. */
internal val NOISE3_GLSL = """
float vHash3(vec3 p) { return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453); }
float vNoise3(vec3 p) {
  vec3 i = floor(p);
  vec3 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  float a = mix(vHash3(i), vHash3(i + vec3(1.0, 0.0, 0.0)), f.x);
  float b = mix(vHash3(i + vec3(0.0, 1.0, 0.0)), vHash3(i + vec3(1.0, 1.0, 0.0)), f.x);
  float c = mix(vHash3(i + vec3(0.0, 0.0, 1.0)), vHash3(i + vec3(1.0, 0.0, 1.0)), f.x);
  float d = mix(vHash3(i + vec3(0.0, 1.0, 1.0)), vHash3(i + vec3(1.0, 1.0, 1.0)), f.x);
  return mix(mix(a, b, f.y), mix(c, d, f.y), f.z);
}
float vFbm3(vec3 p) {
  return 0.5 * vNoise3(p) + 0.27 * vNoise3(p * 2.03 + 3.1) + 0.15 * vNoise3(p * 4.1 + 7.7) + 0.08 * vNoise3(p * 8.3 + 1.3);
}
"""

/**
 * The axis the gas of space turns round, slowly over a song ([NEBULA_DRIFT]): the pole of its band (the band is the
 * great circle across it), so turning round it keeps the band where it is and the gas flows along it.
 */
private const val NEBULA_AXIS = "normalize(vec3(-0.6, 0.75, 0.3))"

/** How fast the gas of space turns round its axis, in radians a second: a quarter of a radian in a five minute song. */
internal const val NEBULA_DRIFT = 0.0008

/**
 * The gas of space for a direction ([Toolbox.nebula] draws it once into its picture): a broad band of it across the
 * sky, tilted, its edges frayed, indigo where thin and gold where thick, a few bright knots where it is thickest,
 * dark lanes of dust through it.
 */
private val NEBULA_GLSL = """
vec3 vNebula(vec3 dir) {
  vec3 p = dir * 2.2;
  float n = vFbm3(p);
  float m = vFbm3(p * 2.3 + 5.1);
  // the band runs behind the stage, seen from the audience rising from low on the left to high on the right (its
  // middle passes through the view over the drummer), frayed by the gas itself; squared by hand: pow is not defined
  // for a base below 0
  float across = (dot(dir, $NEBULA_AXIS) + (n - 0.5) * 0.35) * 2.2;
  float band = exp(-across * across);
  float gas = smoothstep(0.4, 0.8, n) * (0.08 + 0.92 * band);
  // indigo, and a band of gold dust in it, as the theatre's own two colours (magenta and blue until 2026-12-29)
  vec3 c = vec3(0.007, 0.009, 0.026);
  c += vec3(0.030, 0.038, 0.115) * gas;
  c += vec3(0.30, 0.19, 0.075) * pow(gas, 1.6) * smoothstep(0.32, 0.68, m);
  float knot = smoothstep(0.7, 0.85, vNoise3(p * 7.0 + 9.3)) * gas * band;
  c += vec3(0.55, 0.40, 0.22) * knot * knot * 0.8;
  return c * (1.0 - 0.6 * smoothstep(0.55, 0.8, m) * band);
}
"""

/**
 * The toolbox as a shader reads it ([Toolbox]); its uniforms from [Toolbox.uniforms]. `vNebulaAt(dir, t)`: the gas of
 * space in direction [dir] at [t] seconds, turned round its axis by then ([NEBULA_DRIFT]).
 */
internal val TOOLBOX_GLSL = """
uniform sampler2D uNebula;
uniform float uNebulaShare;
$SKY_MAP_GLSL
vec3 vNebulaAt(vec3 dir, float t) {
  // turned back by the drift (Rodrigues' rotation), the direction looks where the gas that has come here was made
  vec3 axis = $NEBULA_AXIS;
  float a = -t * ${NEBULA_DRIFT.toFixed(5)};
  vec3 d = dir * cos(a) + cross(axis, dir) * sin(a) + axis * dot(axis, dir) * (1.0 - cos(a));
  return texture2D(uNebula, vSkyUv(d)).rgb * uNebulaShare;
}
"""
