/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Matrix4
import io.peekandpoke.klang.workshop.threejs.RenderTargetOptions
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.WebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.createWebGLRenderTarget
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.getRenderTarget
import io.peekandpoke.klang.workshop.threejs.setRenderTarget
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.Camera
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.tan

/**
 * The band's shadow from the front lamp on the surface behind, as two soft pictures in the lamp's own view, made once
 * a frame for the shade on the lands and the ghosts ([Fence]) to read with one look each (the maintainer, 2026-12-13: "this
 * could be way simpler without losing anything visually"). Before, every pixel of the surface read the lamp's map 5
 * times for the shade and 32 times for a ghost, blurring the same silhouette anew a million times a frame.
 *
 * - [held]: for each place of the lamp's map, whether the band holds the lamp's light back from the surface there,
 *   read [gap] metres toward the lamp, level (past the fence's posts, short of the band); one reading of the map each. The
 *   shade's edge, crisp (read with the card's own blend between pixels).
 * - [body]: that, softened over [BODY] metres: the ghosts' edge.
 * - [aura]: that, softened over [AURA] metres, in a smaller picture: how thick a ghost is there, and its glow.
 *
 * The surface is a piece of a ring ([radius] round the middle at [middleZ]): where each place of the lamp's map
 * meets it is worked out from the map's own matrix. Drawn as the surface is drawn ([Fence]'s `onBeforeRender`), so
 * the map is this frame's.
 */
internal class ShadowSilhouette(
    private val radius: Double,
    private val middleZ: Double,
    private val gap: Double,
) {
    /** Where each place of the lamp's map meets the surface, and whether the band holds the light back before it. */
    private val heldShader = """
uniform highp sampler2DShadow uFrontShadow;
uniform mat4 uToMap;
uniform mat4 uFromMap;
uniform vec3 uLamp;
varying vec2 vUv;
void main() {
  // the ray from the lamp through this place of the map, toward its far end (the lamp is the map's eye, so this
  // holds however the map stores its depths)
  vec4 b = uFromMap * vec4(vUv, 1.0, 1.0);
  vec3 from = uLamp;
  vec3 dir = normalize(b.xyz / b.w - from);
  // where it leaves the ring of the surface (the lamp stands inside it), seen from above
  vec2 o = from.xz - vec2(0.0, ${middleZ.toFixed(3)});
  vec2 d = dir.xz;
  float dd = dot(d, d);
  float od = dot(o, d);
  float disc = od * od - dd * (dot(o, o) - ${(radius * radius).toFixed(3)});
  float held = 0.0;
  if (dd > 1e-6 && disc > 0.0) {
    float t = (-od + sqrt(disc)) / dd;
    // tested this far toward the lamp, measured level, so the fence's posts stay behind the place tested however steeply
    // the ray rises (measured along the ray until 2026-12-29: high up it fell short of them, and the tops of two posts
    // stood as pale slivers over the ghosts)
    vec4 c = uToMap * vec4(from + dir * (t - ${gap.toFixed(3)} / sqrt(dd)), 1.0);
    if (c.w > 0.0 && c.z / c.w <= 1.0) {
      held = 1.0 - texture(uFrontShadow, vec3(vUv, c.z / c.w));
    }
  }
  gl_FragColor = vec4(held, held, held, 1.0);
}"""

    private val options = jsObject<RenderTargetOptions> {
        depthBuffer = false
        stencilBuffer = false
        // one number a pixel (three.js's RedFormat): a quarter of the memory and the card's reading of four
        asDynamic().format = RED_FORMAT
    }

    private val heldPicture = Three.addon.createWebGLRenderTarget(width = SIZE, height = SIZE, options = options)
    private val bodyHalf = Three.addon.createWebGLRenderTarget(width = SIZE, height = SIZE, options = options)
    private val bodyPicture = Three.addon.createWebGLRenderTarget(width = SIZE, height = SIZE, options = options)
    private val auraSmall = Three.addon.createWebGLRenderTarget(width = AURA_SIZE, height = AURA_SIZE, options = options)
    private val auraHalf = Three.addon.createWebGLRenderTarget(width = AURA_SIZE, height = AURA_SIZE, options = options)
    private val auraPicture = Three.addon.createWebGLRenderTarget(width = AURA_SIZE, height = AURA_SIZE, options = options)

    /** The shadow as the map holds it, unsoftened, for the shade's crisp edge (`uSilHeld`). */
    val held: Uniform<dynamic> = uniform(heldPicture.texture)

    /** The softened shadow, for the surface's shader (`uSilBody`). */
    val body: Uniform<dynamic> = uniform(bodyPicture.texture)

    /** The ghosts' thickness and glow, for the surface's shader (`uSilAura`). */
    val aura: Uniform<dynamic> = uniform(auraPicture.texture)

    private val map: Uniform<dynamic> = uniform(null)
    private val toMap: Uniform<Matrix4> = uniform(mat4())
    private val fromMap: Uniform<Matrix4> = uniform(mat4())
    private val lamp = Three.addon.createVector3(0.0, 0.0, 0.0)
    private val source: Uniform<dynamic> = uniform(null)
    private val step: Uniform<dynamic> = uniform(Three.addon.createVector2())

    private val heldMaterial = material(
        fragment = heldShader,
        uniforms = uniformsOf("uFrontShadow" to map, "uToMap" to toMap, "uFromMap" to fromMap, "uLamp" to uniform(lamp)),
    )
    private val blurMaterial = material(fragment = BLUR, uniforms = uniformsOf("uSource" to source, "uStep" to step))
    private val shrinkMaterial = material(fragment = SHRINK, uniforms = uniformsOf("uSource" to source, "uStep" to step))

    private val scene = Three.addon.createScene()
    private val camera: Camera = Three.addon.createPerspectiveCamera(fov = 50.0, aspect = 1.0, near = 0.1, far = 10.0)
    private val quad = Three.addon.createMesh(Three.addon.createPlaneGeometry(width = 2.0, height = 2.0), heldMaterial)

    init {
        quad.frustumCulled = false
        scene.add(quad)
    }

    /**
     * Makes the pictures anew from the front lamp's [shadow] (three.js's `SpotLightShadow`, its map drawn this frame),
     * the lamp standing [at] (in the world), [far] metres from the surface, its light [angle] wide each way from its
     * middle (radians). The softened pictures only where [ghosts] show: the shade reads the shadow as it is.
     */
    fun draw(renderer: WebGLRenderer, shadow: dynamic, at: Vector3, far: Double, angle: Double, ghosts: Boolean) {
        map.value = shadow.map.depthTexture
        lamp.copy(at)
        toMap.value.copy(shadow.matrix.unsafeCast<Matrix4>())
        fromMap.value.copy(shadow.matrix.unsafeCast<Matrix4>()).asDynamic().invert()

        // how much of the map one metre is, where it is read (the gap before the surface): the map spans this many
        val across = 2.0 * (far - gap) * tan(angle)
        // NaN-guard: a lamp at the gap or nearer spans nothing; the softening is then as at the lamp's usual place
        val perMetre = if (across > 0.0) 1.0 / across else 1.0 / USUAL_SPAN

        // (the quad's scene has no lamps: three.js draws no shadow maps for it, the lamps' stay as this frame drew them)
        val drawnTo = renderer.getRenderTarget()

        try {
            pass(renderer, heldMaterial, into = heldPicture)

            if (!ghosts) {
                return
            }

            // the edge: across, then up and down, in the map's own size
            source.value = heldPicture.texture
            step.value.set(BODY * perMetre, 0.0)
            pass(renderer, blurMaterial, into = bodyHalf)
            source.value = bodyHalf.texture
            step.value.set(0.0, BODY * perMetre)
            pass(renderer, blurMaterial, into = bodyPicture)

            // the aura: the shadow shrunk to a quarter each way first, each pixel the mean of the sixteen it covers (so no
            // thin arm falls between the pixels read and flickers as it moves), then softened as the edge is
            source.value = heldPicture.texture
            step.value.set(1.0 / SIZE, 1.0 / SIZE)
            pass(renderer, shrinkMaterial, into = auraSmall)
            source.value = auraSmall.texture
            step.value.set(AURA * perMetre, 0.0)
            pass(renderer, blurMaterial, into = auraHalf)
            source.value = auraHalf.texture
            step.value.set(0.0, AURA * perMetre)
            pass(renderer, blurMaterial, into = auraPicture)
        } finally {
            renderer.setRenderTarget(drawnTo)
        }
    }

    /** Compiles all three shaders ahead, as they will draw (into a picture), where three.js can; gives its promises. */
    fun compileAsync(renderer: WebGLRenderer): List<dynamic> {
        val drawnTo = renderer.getRenderTarget()

        try {
            renderer.setRenderTarget(heldPicture)

            return listOf(heldMaterial, blurMaterial, shrinkMaterial).map { material ->
                quad.material = material

                renderer.asDynamic().compileAsync(scene, camera)
            }
        } finally {
            renderer.setRenderTarget(drawnTo)
        }
    }

    fun dispose() {
        scene.disposeTree()
        heldMaterial.dispose()
        blurMaterial.dispose()
        shrinkMaterial.dispose()
        listOf(heldPicture, bodyHalf, bodyPicture, auraSmall, auraHalf, auraPicture).forEach { it.dispose() }
    }

    private fun pass(renderer: WebGLRenderer, material: dynamic, into: WebGLRenderTarget) {
        quad.material = material
        renderer.setRenderTarget(into)
        renderer.render(scene, camera)
    }

    private fun material(fragment: String, uniforms: Uniforms) = Three.addon.createShaderMaterial(
        jsObject<ShaderMaterialParameters> {
            this.uniforms = uniforms
            vertexShader = VERTEX
            fragmentShader = fragment
            depthWrite = false
            depthTest = false
        },
    ).also {
        // the numbers as worked out: no tone mapping (into a picture three.js adds no colour space either)
        it.asDynamic().toneMapped = false
    }

    companion object {
        /**
         * How many pixels the map's pictures have each way: some 2.4 cm each where the band is tested, nearly 3 cm on
         * the surface, at the front lamp.
         */
        const val SIZE = 1024

        /** The aura's picture, a quarter as large each way: some 10 cm a pixel, for a glow of 30 cm. */
        const val AURA_SIZE = 256

        /**
         * How soft the edge is, in metres where the map is read: as the ghosts' disc of 3.5 cm before ([Fence]), whose
         * edge rose over twice that; the spread of the softening (about half the disc's reach).
         */
        const val BODY = 0.018

        /** How far the aura reaches, in metres as [BODY]: as the ghosts' disc of 32 cm before. */
        const val AURA = 0.16

        private val VERTEX = """
varying vec2 vUv;
void main() {
  vUv = uv;
  gl_Position = vec4(position.xy, 0.0, 1.0);
}"""

        /** three.js's `RedFormat`: one channel a pixel. */
        private const val RED_FORMAT = 1028

        /** What the map's pictures span at the front lamp's usual place, in metres where the band is tested. */
        private const val USUAL_SPAN = 24.3

        /** Each pixel the mean of the four by four of the large picture it covers: four blended readings ([step]: a pixel of it). */
        private val SHRINK = """
uniform sampler2D uSource;
uniform vec2 uStep;
varying vec2 vUv;
void main() {
  float v = 0.25 * (texture(uSource, vUv + uStep * vec2(-1.0, -1.0)).r + texture(uSource, vUv + uStep * vec2(1.0, -1.0)).r +
    texture(uSource, vUv + uStep * vec2(-1.0, 1.0)).r + texture(uSource, vUv + uStep * vec2(1.0, 1.0)).r);
  gl_FragColor = vec4(v, v, v, 1.0);
}"""

        /** Nine readings across a line, three spreads each way, weighed as a bell (one spread is [step]). */
        private val BLUR = """
uniform sampler2D uSource;
uniform vec2 uStep;
varying vec2 vUv;
void main() {
  float sum = 0.0;
  float weights = 0.0;
  for (int i = -4; i <= 4; i++) {
    float x = float(i) * 0.75;
    float w = exp(-0.5 * x * x);
    sum += w * texture(uSource, vUv + uStep * x).r;
    weights += w;
  }
  float v = sum / weights;
  gl_FragColor = vec4(v, v, v, 1.0);
}"""
    }
}
