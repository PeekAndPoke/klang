/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.toFixed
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
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin

/**
 * Light in the air of the dead wood (KLANG-00575): the low light behind the stage falls between the trees through drifting
 * mist, so it stands in beams and the trees throw their shadows through the air. After gfx-playground's `AirLight`
 * (GFX-00064): its scattering, its mist in banks, its shadow looked up and not marched for.
 *
 * The air lies in a box behind the fence ([AIR_GLSL]'s `airWay`; never over the stage nor the audience). For each picture
 * it is worked out ahead, coarsely, in [SLICES] slices along the eye's rays through the box, laid out as tiles of one
 * picture: first each slice's own light and how much it lets through ([parts]), then all of them added up from the eye
 * on ([sums]). Whatever stands in the wood reads there the air between the eye and itself (`airOver`). So the see-through
 * cards, which have no depth, get the air before them and no more, their soft edges too; the brick's way, one march for
 * each pixel up to its depth, would need a depth from them.
 *
 * The shadow is a picture of the wood seen from the light ([shade]): how far toward the light the nearest tree stands.
 * Drawn once: the light of the air has one place ([SLOPE]), whatever the hour. The trees sway a little, their shadows do
 * not.
 *
 * **Cost:** two draws of [TILE_WIDE] x [TILE_HIGH] x [SLICES] texels (0.7 million) for each picture (the screen's, the
 * mirror's), the first with one shadow (four reads) and four noises a texel, the second with 16 reads in the mean; then
 * two reads for each pixel of each tree and of the ground, and the shadow once more on the ground near by and at the
 * trees' feet there. Nothing of it while another land is shown.
 */
internal class WoodAir(private val uniforms: Uniforms, private val casts: List<Pair<Mesh, ShaderMaterial>>) {

    private val shadeRead: Uniform<dynamic> = uniform(null)
    private val partsRead: Uniform<dynamic> = uniform(null)
    private val sumsRead: Uniform<dynamic> = uniform(null)

    /** 1 once the air can be read; 0 on a card that cannot draw half floats: a wood without it, its haze as cool as with it. */
    private val there: Uniform<Double> = uniform(0.0)

    private var shade: WebGLRenderTarget? = null
    private var parts: WebGLRenderTarget? = null
    private var sums: WebGLRenderTarget? = null

    private val partsLook = pass(PARTS_FRAGMENT)
    private val sumsLook = pass(SUMS_FRAGMENT)
    private val quad = Three.addon.createMesh(Three.addon.createPlaneGeometry(width = 2.0, height = 2.0), partsLook).also {
        it.frustumCulled = false
    }
    private val scene = Three.addon.createScene().also { it.add(quad) }

    private var prepared = false

    init {
        uniforms.asDynamic()["uAirShade"] = shadeRead
        uniforms.asDynamic()["uAirParts"] = partsRead
        uniforms.asDynamic()["uAirSums"] = sumsRead
        uniforms.asDynamic()["uAirThere"] = there
    }

    /** Makes the pictures and draws the shadow, once. */
    fun prepare(renderer: WebGLRenderer) {
        if (prepared) {
            return
        }

        prepared = true

        if (!canDrawHalfFloats(renderer)) {
            return
        }

        val seen = made(wide = SHADE_WIDE, tall = SHADE_TALL, depth = true)
        val each = made(wide = TILE_WIDE * COLUMNS, tall = TILE_HIGH * ROWS, depth = false)
        val all = made(wide = TILE_WIDE * COLUMNS, tall = TILE_HIGH * ROWS, depth = false)

        shade = seen
        parts = each
        sums = all
        shadeRead.value = seen.texture
        partsRead.value = each.texture
        sumsRead.value = all.texture
        there.value = 1.0

        castShadow(renderer = renderer, into = seen)
        // (once now, so the card has both programs before the show and not at the wood's first frame)
        draw(renderer = renderer, camera = Three.addon.createPerspectiveCamera(fov = 50.0, aspect = 1.0, near = 0.1, far = 10.0))
    }

    /** Works out the air as [camera] sees it, before the land is drawn with it (`uFromClip` is that camera's). */
    fun draw(renderer: WebGLRenderer, camera: Camera) {
        val each = parts ?: return
        val all = sums ?: return

        into(renderer) {
            quad.asDynamic().material = partsLook
            renderer.setRenderTarget(each)
            renderer.render(scene, camera)

            quad.asDynamic().material = sumsLook
            renderer.setRenderTarget(all)
            renderer.render(scene, camera)
        }
    }

    fun dispose() {
        listOf(shade, parts, sums).forEach { it?.dispose() }
        shade = null
        parts = null
        sums = null
        partsLook.dispose()
        sumsLook.dispose()
        scene.disposeTree()
        casts.forEach { (_, look) -> look.dispose() }
    }

    /** The wood as the light sees it, [casts] in their shadows' looks, at the wind's first moment. */
    private fun castShadow(renderer: WebGLRenderer, into: WebGLRenderTarget) {
        val from = Three.addon.createScene()

        for ((mesh, look) in casts) {
            from.add(Three.addon.createMesh(mesh.asDynamic().geometry, look).also { it.frustumCulled = false })
        }

        // straight against the light, from beyond the last trees; seen from there +x lies to the left
        val eye = Three.addon.create<Camera>("OrthographicCamera", -SHADE_X, SHADE_X, SHADE_TOP, SHADE_FOOT, 1.0, SHADE_FROM * 1.5)

        eye.position.set(0.0, SHADE_FROM * sin(HIGH), -SHADE_FROM * cos(HIGH))
        eye.asDynamic().lookAt(0.0, 0.0, 0.0)

        val r: dynamic = renderer
        val clear: dynamic = Three.addon.create<dynamic>("Color")
        val clearAlpha = r.getClearAlpha()
        val time: Uniform<Double> = uniforms.asDynamic()["uVistaTime"].unsafeCast<Uniform<Double>>()
        val now = time.value

        r.getClearColor(clear)

        try {
            into(renderer) {
                // (0: no tree there)
                r.setClearColor(0x000000, 0.0)
                time.value = 0.0
                renderer.setRenderTarget(into)
                r.clear()
                renderer.render(from, eye)
            }
        } finally {
            time.value = now
            r.setClearColor(clear, clearAlpha)
        }
    }

    /** Runs [draws], then the renderer draws where it drew before. */
    private fun into(renderer: WebGLRenderer, draws: () -> Unit) {
        val r: dynamic = renderer
        val drawnTo = renderer.getRenderTarget()
        val face = r.getActiveCubeFace()
        val level = r.getActiveMipmapLevel()

        try {
            draws()
        } finally {
            r.setRenderTarget(drawnTo, face, level)
        }
    }

    private fun pass(fragment: String): ShaderMaterial = Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
        this.uniforms = this@WoodAir.uniforms
        this.asDynamic()["defines"] = jsObject<dynamic> { this["VISTA"] = VistaLook.Woods.kind }
        vertexShader = FarScene.VERTEX
        fragmentShader = fragment
        depthWrite = false
        depthTest = false
    }).also {
        it.asDynamic().toneMapped = false
    }

    private fun made(wide: Int, tall: Int, depth: Boolean): WebGLRenderTarget =
        Three.addon.createWebGLRenderTarget(
            width = wide,
            height = tall,
            options = jsObject<RenderTargetOptions> {
                type = TextureDataType.HalfFloatType
                depthBuffer = depth
                stencilBuffer = false
            },
        )

    companion object {
        /** The slices along a ray, their tiles in the picture, and a tile's texels. */
        const val COLUMNS = 8
        const val ROWS = 4
        const val SLICES = COLUMNS * ROWS
        const val TILE_WIDE = 200
        const val TILE_HIGH = 112

        /**
         * How steeply the light falls (its rise for each metre back): low, so the beams spread from a place seen between
         * the trees, near the land's own glow (0.20 until the maintainer, 2026-12-30: "the "sun" stands too high").
         */
        const val SLOPE = 0.08
        private val HIGH = atan(SLOPE)

        /** The air's box, in metres: this far to either side, up to [TOP], from [FRONT] at the fence back to [BACK]. */
        const val WIDE = 95.0
        const val TOP = 42.0
        const val FRONT = -11.0
        const val BACK = -125.0

        /**
         * What the shadow's picture holds: this far to either side, and across the light from [SHADE_FOOT] to
         * [SHADE_TOP]. All of the air's box (`WoodAirSpec`), so with another [SLOPE] other numbers.
         */
        const val SHADE_X = 100.0
        const val SHADE_FOOT = -13.0
        const val SHADE_TOP = 43.0
        private const val SHADE_FROM = 700.0
        private const val SHADE_WIDE = 2048
        private const val SHADE_TALL = 573

        /** The way toward the air's light, in GLSL; how far toward it a place lies is what the shadow's picture holds. */
        val TO_LIGHT = "vec3(0.0, ${sin(HIGH).toFixed(5)}, ${(-cos(HIGH)).toFixed(5)})"

        /**
         * What reads the air: `airWay` (from where to where the ray from [eye] along [dir] runs through the air, in
         * metres), `airLit` (how much of the light reaches a place, 0 to 1), `airTo` (the light of the air up to [t] m
         * along a ray, and what it lets through), `airOver` (a thing's premultiplied light [c] with the air before it).
         * [clip]: where on the picture, -1 to 1; `airOver`'s is undivided, `gl_Position.xyw`.
         */
        val AIR_GLSL = """
uniform sampler2D uAirShade, uAirSums;
uniform float uAirThere;
const vec3 AIR_LOW = vec3(${(-WIDE).toFixed(1)}, 0.0, ${BACK.toFixed(1)});
const vec3 AIR_HIGH = vec3(${WIDE.toFixed(1)}, ${TOP.toFixed(1)}, ${FRONT.toFixed(1)});
const float AIR_SPREAD = 1.35;

vec2 airWay(vec3 eye, vec3 dir) {
  vec3 d = mix(vec3(1e-5), dir, step(vec3(1e-5), abs(dir)));
  vec3 a = (AIR_LOW - eye) / d;
  vec3 b = (AIR_HIGH - eye) / d;
  vec3 in_ = min(a, b);
  vec3 out_ = max(a, b);
  return vec2(max(max(in_.x, max(in_.y, in_.z)), 0.0), min(out_.x, min(out_.y, out_.z)));
}

float airLit(vec3 p) {
  const vec3 to = $TO_LIGHT;
  vec2 across = vec2(-p.x, -p.y * to.z + p.z * to.y);
  vec2 size = vec2(${SHADE_WIDE}.0, ${SHADE_TALL}.0);
  vec2 low = vec2(${(-SHADE_X).toFixed(1)}, ${SHADE_FOOT.toFixed(1)});
  vec2 at = (across - low) / vec2(${(2 * SHADE_X).toFixed(1)}, ${(SHADE_TOP - SHADE_FOOT).toFixed(1)}) * size - 0.5;
  ivec2 base = ivec2(floor(at));
  vec2 f = fract(at);
  // (0 in the picture: no tree; every place asked for, behind the fence, lies above it)
  float here = dot(p, to) + 0.7;
  vec4 lit;
  for (int i = 0; i < 4; i++) {
    lit[i] = step(texelFetch(uAirShade, clamp(base + ivec2(i & 1, i >> 1), ivec2(0), ivec2(size) - 1), 0).r, here);
  }
  // the wood goes on far behind the trees drawn here, denser and denser: the light comes through its gaps only
  vec2 sway = across + vec2(0.10 * uVistaTime, 0.0);
  float gap = 0.62 * vNoise(sway / vec2(2.8, 7.0) + 40.0) + 0.38 * vNoise(sway / vec2(1.1, 2.6) + 90.0);
  return mix(mix(lit.x, lit.y, f.x), mix(lit.z, lit.w, f.x), f.y) * smoothstep(0.44, 0.66, gap);
}

// how much brighter or darker the ground at [at] is for the light that falls between the trees: patches near by (gone
// by 75 m, where they grow thin and grainy), none on the theatre's floor nor right at its edge, where the two grounds are one
float airGround(vec2 at) {
  float k = uAirThere * smoothstep(75.0, 40.0, length(at)) * smoothstep(1.0, 8.0, vPastFloor(at, 2.0));
  return k > 0.0 ? mix(1.0, mix(0.70, 1.15, airLit(vec3(at.x, 0.0, at.y))), k) : 1.0;
}

vec4 airSlice(vec2 clip, float k) {
  vec2 tile = vec2(${TILE_WIDE}.0, ${TILE_HIGH}.0);
  vec2 at = clamp((clip * 0.5 + 0.5) * tile, vec2(0.5), tile - 0.5);
  return texture(uAirSums, (vec2(mod(k, ${COLUMNS}.0), floor(k / ${COLUMNS}.0)) * tile + at) / (tile * vec2(${COLUMNS}.0, ${ROWS}.0)));
}

vec4 airTo(vec2 clip, vec3 eye, vec3 dir, float t) {
  vec4 none = vec4(0.0, 0.0, 0.0, 1.0);
  vec2 way = airWay(eye, dir);
  if (uAirThere < 0.5 || way.y <= way.x || t <= way.x) {
    return none;
  }
  float v = pow(clamp((t - way.x) / (way.y - way.x), 0.0, 1.0), 1.0 / AIR_SPREAD) * ${SLICES}.0;
  float k = min(floor(v), ${SLICES - 1}.0);
  return mix(k > 0.5 ? airSlice(clip, k - 1.0) : none, airSlice(clip, k), v - k);
}

vec4 airOver(vec4 c, vec3 clip, vec3 world) {
  vec3 way = world - cameraPosition;
  float t = length(way);
  vec4 air = airTo(clip.xy / clip.z, cameraPosition, way / t, t);
  return vec4(c.rgb * air.a + air.rgb * c.a, c.a);
}"""

        /** Which slice a texel is in, and the ray through it. */
        private val TILE_GLSL = """
uniform mat4 uFromClip;
int airTile(out ivec2 inTile) {
  ivec2 at = ivec2(gl_FragCoord.xy);
  ivec2 size = ivec2($TILE_WIDE, $TILE_HIGH);
  ivec2 tile = at / size;
  inTile = at - tile * size;
  return tile.y * $COLUMNS + tile.x;
}"""

        /** Each slice alone: the light it scatters to the eye, and what it lets through. */
        val PARTS_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$AIR_GLSL
$TILE_GLSL

// the mist sends most of the light on nearly straight ahead: the beams are bright toward the light
float airPhase(float c, float g) {
  return (1.0 - g * g) / (12.566 * pow(1.0 + g * g - 2.0 * g * c, 1.5));
}

// how thick the air is, for each metre: a thin haze, and banks as high as a house that drift along the wood
float airThick(vec3 p) {
  vec2 q = vec2(p.x + 0.55 * uVistaTime + 0.7 * p.y, p.z + 1.3 * p.y);
  float big = vNoise(q / 21.0);
  float small = vNoise(vec2(q.x + 0.3 * uVistaTime, q.y - 0.12 * uVistaTime) / 7.0 + 31.0);
  float bank = smoothstep(0.40, 0.70, 0.66 * big + 0.34 * small) * exp(-p.y / 8.0) * mix(0.45, 1.0, smoothstep(0.0, 2.0, p.y));
  // it begins behind the fence and has no edge anywhere
  float in_ = smoothstep(14.0, 26.0, length(p.xz)) * smoothstep(${WIDE.toFixed(1)}, ${(WIDE - 30.0).toFixed(1)}, abs(p.x));
  in_ *= smoothstep(${(-BACK).toFixed(1)}, ${(-BACK - 30.0).toFixed(1)}, -p.z);
  in_ *= smoothstep(${TOP.toFixed(1)}, ${(TOP - 14.0).toFixed(1)}, p.y);
  return in_ * (0.0042 * exp(-p.y / 26.0) + 0.016 * bank);
}

void main() {
  ivec2 inTile;
  float k = float(airTile(inTile));
  vec2 clip = (vec2(inTile) + 0.5) / vec2(${TILE_WIDE}.0, ${TILE_HIGH}.0) * 2.0 - 1.0;
  vec4 far = uFromClip * vec4(clip, 1.0, 1.0);
  vec3 dir = normalize(far.xyz / far.w - cameraPosition);
  vec2 way = airWay(cameraPosition, dir);
  if (way.y <= way.x) {
    gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
    return;
  }
  vec2 ends = way.x + (way.y - way.x) * pow(vec2(k, k + 1.0) / ${SLICES}.0, vec2(AIR_SPREAD));
  vec3 p = cameraPosition + dir * 0.5 * (ends.x + ends.y);
  float kept = exp(-airThick(p) * (ends.y - ends.x));
  float c = dot(dir, $TO_LIGHT);
  // (a part of it in the mist's own colour, as bright: all in the land's glow the beams lay on the wood and not in it)
  vec3 light = uLandGlow * vec3(3.1, 3.1, 3.0) + uSunGlow;
  const vec3 seen = vec3(0.3, 0.55, 0.15);
  light = mix(light, vFog() * dot(light, seen) / max(dot(vFog(), seen), 1e-4), 0.28);
  light *= 0.62 * airPhase(c, 0.72) + 0.38 * airPhase(c, 0.35);
  gl_FragColor = vec4((light * airLit(p) + vFog() * 0.22) * (1.0 - kept), kept);
}"""

        /** The slices added up from the eye to each one's far end. */
        val SUMS_FRAGMENT = """
uniform sampler2D uAirParts;
$TILE_GLSL
void main() {
  ivec2 inTile;
  int last = airTile(inTile);
  vec4 sum = vec4(0.0, 0.0, 0.0, 1.0);
  for (int i = 0; i <= last; i++) {
    vec4 part = texelFetch(uAirParts, ivec2(i % $COLUMNS, i / $COLUMNS) * ivec2($TILE_WIDE, $TILE_HIGH) + inTile, 0);
    sum.rgb += sum.a * part.rgb;
    sum.a *= part.a;
  }
  gl_FragColor = sum;
}"""
    }
}
