/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.disposeTree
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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Light in the air of a land (KLANG-00575), the same work for each land that has it, with its own numbers ([place]): the low
 * light behind the stage falls through drifting mist or dust past what stands there, so it stands in beams and the things
 * throw their shadows through the air. After gfx-playground's `AirLight` (GFX-00064): its scattering, its mist in banks, its
 * shadow looked up and not marched for.
 *
 * The air lies in a box behind the fence ([glsl]'s `airWay`; never over the stage nor the audience). For each picture
 * it is worked out ahead, coarsely, in [SLICES] slices along the eye's rays through the box, laid out as tiles of one
 * picture: first each slice's own light and how much it lets through ([parts]), then all of them added up from the eye
 * on ([sums]). Whatever stands in the land reads there the air between the eye and itself (`airOver`). So see-through
 * cards, which have no depth, get the air before them and no more, their soft edges too; the brick's way, one march for
 * each pixel up to its depth, would need a depth from them.
 *
 * The shadow is a picture of [casts] seen from the light ([shade]): how far toward the light the nearest thing stands.
 * Drawn once: the light of the air has one place ([AirPlace.slope]), whatever the hour. What sways a little in the wind has a
 * shadow that does not.
 *
 * What the Dead Woods taught (the maintainer, 2026-12-30), for every land: the light low, so the beams spread from a place
 * seen in the picture; little air, or it hides what stands in it; its colour partly the mist's own; dark things behind it.
 *
 * **Cost:** two draws of [TILE_WIDE] x [TILE_HIGH] x [SLICES] texels (0.7 million) for each picture (the screen's, the
 * mirror's), the first with one shadow (four reads) and four noises a texel, the second with 16 reads in the mean; then
 * two reads for each pixel of each thing and of the ground, and the shadow once more on the ground. Nothing of it while a
 * land without it is shown.
 */
internal class LandAir(
    private val uniforms: Uniforms,
    private val look: VistaLook,
    val place: AirPlace,
    private val casts: List<Pair<Mesh, ShaderMaterial>>,
    land: String = VISTA_GLSL,
) {

    /** What the land's pass reads the air with ([Companion.glsl]). */
    val glsl: String = glsl(place)

    /** The program that works out each slice ([Companion.partsFragment]). */
    val partsFragment: String = partsFragment(land = land, place = place)

    // (the lands' programs share one set of uniforms: every land's air the same three, holding its own pictures as it is drawn)
    private val shadeRead: Uniform<dynamic> = shared(name = "uAirShade", first = null)
    private val partsRead: Uniform<dynamic> = shared(name = "uAirParts", first = null)
    private val sumsRead: Uniform<dynamic> = shared(name = "uAirSums", first = null)

    /** 1 once the air can be read; 0 on a card that cannot draw half floats: a land without it. */
    private val there: Uniform<dynamic> = shared(name = "uAirThere", first = 0.0)

    private var shade: WebGLRenderTarget? = null
    private var parts: WebGLRenderTarget? = null
    private var sums: WebGLRenderTarget? = null

    private val partsLook = pass(partsFragment)
    private val sumsLook = pass(SUMS_FRAGMENT)
    private val quad = Three.addon.createMesh(Three.addon.createPlaneGeometry(width = 2.0, height = 2.0), partsLook).also {
        it.frustumCulled = false
    }
    private val scene = Three.addon.createScene().also { it.add(quad) }

    private var prepared = false

    private fun shared(name: String, first: Any?): Uniform<dynamic> {
        val all: dynamic = uniforms

        if (all[name] == null) {
            all[name] = uniform<dynamic>(first)
        }

        return all[name].unsafeCast<Uniform<dynamic>>()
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

        val seen = made(wide = place.shadeWide, tall = place.shadeTall, depth = true)
        val each = made(wide = TILE_WIDE * COLUMNS, tall = TILE_HIGH * ROWS, depth = false)
        val all = made(wide = TILE_WIDE * COLUMNS, tall = TILE_HIGH * ROWS, depth = false)

        shade = seen
        parts = each
        sums = all
        castShadow(renderer = renderer, into = seen)
        // (once now, so the card has both programs before the show and not at the land's first frame)
        draw(renderer = renderer, camera = Three.addon.createPerspectiveCamera(fov = 50.0, aspect = 1.0, near = 0.1, far = 10.0))
    }

    /** Works out the air as [camera] sees it, before the land is drawn with it (`uFromClip` is that camera's). */
    fun draw(renderer: WebGLRenderer, camera: Camera) {
        val each = parts ?: return
        val all = sums ?: return

        shadeRead.value = shade?.texture
        partsRead.value = each.texture
        sumsRead.value = all.texture
        there.value = 1.0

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

    /** The land as the light sees it, [casts] in their shadows' looks, at the wind's first moment. */
    private fun castShadow(renderer: WebGLRenderer, into: WebGLRenderTarget) {
        val from = Three.addon.createScene()

        for ((mesh, look) in casts) {
            val cast = Three.addon.createMesh(mesh.asDynamic().geometry, look)

            cast.position.copy(mesh.position)
            cast.asDynamic().rotation.copy(mesh.asDynamic().rotation)
            cast.frustumCulled = false
            from.add(cast)
        }

        // straight against the light, from beyond the last things; seen from there +x lies to the left
        val eye = Three.addon.create<Camera>(
            "OrthographicCamera", -place.shadeX, place.shadeX, place.shadeTop, place.shadeFoot, 1.0, place.from * 1.5,
        )

        eye.position.set(0.0, place.from * sin(place.high), -place.from * cos(place.high))
        eye.asDynamic().lookAt(0.0, 0.0, 0.0)

        val r: dynamic = renderer
        val clear: dynamic = Three.addon.create<dynamic>("Color")
        val clearAlpha = r.getClearAlpha()
        val time: Uniform<Double> = uniforms.asDynamic()["uVistaTime"].unsafeCast<Uniform<Double>>()
        val now = time.value

        r.getClearColor(clear)

        try {
            into(renderer) {
                // (0: nothing there)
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
        this.uniforms = this@LandAir.uniforms
        vertexShader = FarScene.VERTEX
        fragmentShader = fragment
        depthWrite = false
        depthTest = false
    }).also {
        it.asDynamic().toneMapped = false
        it.holdLand(look)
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

        /** The look with which a solid thing throws its shadow: how far toward the light it stands. */
        fun shadeFragment(place: AirPlace): String = """
${place.numbers()}
varying vec3 vWorld;
void main() {
  gl_FragColor = vec4(dot(vWorld, AIR_TO), 0.0, 0.0, 1.0);
}"""

        /**
         * What reads the air of [place], its numbers with it: `airWay` (from where to where the ray from
         * [eye] along [dir] runs through the air, in metres), `airLit` (how much of the light reaches a place, 0 to 1),
         * `airGround` (what the shadows leave of a ground's light), `airTo` (the light of the air up to [t] m
         * along a ray, and what it lets through), `airOver` (a thing's premultiplied light [c] with the air before it).
         * [clip]: where on the picture, -1 to 1; `airOver`'s is undivided, `gl_Position.xyw`.
         */
        fun glsl(place: AirPlace): String = """
uniform sampler2D uAirShade, uAirSums;
uniform float uAirThere;
${place.numbers()}
const float AIR_SPREAD = 1.35;

vec2 airWay(vec3 eye, vec3 dir) {
  vec3 d = mix(vec3(1e-5), dir, step(vec3(1e-5), abs(dir)));
  vec3 a = (AIR_LOW - eye) / d;
  vec3 b = (AIR_HIGH - eye) / d;
  vec3 in_ = min(a, b);
  vec3 out_ = max(a, b);
  return vec2(max(max(in_.x, max(in_.y, in_.z)), 0.0), min(out_.x, min(out_.y, out_.z)));
}

// how much of the light passes all that stands in the land and reaches [p]
float airPast(vec3 p) {
  vec2 across = vec2(-p.x, -p.y * AIR_TO.z + p.z * AIR_TO.y);
  vec2 at = (across - AIR_SHADE_LOW) / (AIR_SHADE_HIGH - AIR_SHADE_LOW) * AIR_SHADE_SIZE - 0.5;
  ivec2 base = ivec2(floor(at));
  vec2 f = fract(at);
  float here = dot(p, AIR_TO) + AIR_NEAR;
  vec4 lit;
  for (int i = 0; i < 4; i++) {
    float stands = texelFetch(uAirShade, clamp(base + ivec2(i & 1, i >> 1), ivec2(0), ivec2(AIR_SHADE_SIZE) - 1), 0).r;
    // (0: nothing stands there; not compared, since `here` lies below 0 over the audience, where the desert's sand goes on)
    lit[i] = stands > 0.0 ? step(stands, here) : 1.0;
  }
  return mix(mix(lit.x, lit.y, f.x), mix(lit.z, lit.w, f.x), f.y);
}

// how much of the light reaches [p]: past what stands there, and through the gaps of what is not drawn
float airLit(vec3 p) {
  float gaps = 1.0;
  vec2 across = vec2(-p.x, -p.y * AIR_TO.z + p.z * AIR_TO.y);
${place.gaps.trim('\n')}
  return airPast(p) * gaps;
}

// how much brighter or darker the ground at [p] is for the light that falls on it
float airGround(vec3 p) {
  float k = 1.0;
  if (uAirThere > 0.5) {
${place.ground.trim('\n')}
  }
  return k;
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

        /** Each slice alone: the light it scatters to the eye, and what it lets through; [land]: the land's code [place]'s pieces use. */
        fun partsFragment(land: String, place: AirPlace): String = """
${Fence.SUN_GLOW}
$land
${glsl(place)}
$TILE_GLSL

// the mist sends most of the light on nearly straight ahead: the beams are bright toward the light
float airPhase(float c, float g) {
  return (1.0 - g * g) / (12.566 * pow(1.0 + g * g - 2.0 * g * c, 1.5));
}

// how thick the air is, for each metre: a thin haze, and banks that drift
float airThick(vec3 p) {
  float thick = 0.0;
${place.thick.trim('\n')}
  return thick;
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
  float c = dot(dir, AIR_TO);
  vec3 light = vec3(0.0);
  vec3 mist = vec3(0.0);
  vec3 shade = vec3(0.0);
  float mixed = 0.0;
${place.light.trim('\n')}
  // (a part of it in the mist's own colour, as bright: all in the land's glow the beams lay on the land and not in it)
  const vec3 seen = vec3(0.3, 0.55, 0.15);
  light = mix(light, mist * dot(light, seen) / max(dot(mist, seen), 1e-4), mixed);
  light *= 0.62 * airPhase(c, 0.72) + 0.38 * airPhase(c, 0.35);
  gl_FragColor = vec4((light * airLit(p) + shade) * (1.0 - kept), kept);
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
