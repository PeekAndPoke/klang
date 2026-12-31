/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.theatre

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
import io.peekandpoke.klang.viz.liveact.measures.STAGE_EDGE_GLSL
import io.peekandpoke.klang.viz.liveact.measures.StageEdge
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.CompiledShader
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.fog
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.onBeforeCompile
import io.peekandpoke.klang.workshop.threejs.set
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.Material
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.PI
import kotlin.math.acos

// The stage's stone rim and the ring of still black water round it (KLANG-00509; the maintainer, 2026-12-10, on the
// concept art: "The stone rim is nice especially with the water circle surrounding it"). The rim is a band of
// stone round the stage's edge ([StageEdge], a circle that touches the fence's line behind), lit by the stage's own
// lamps; the water lies round it in a circle of its own, the stage's circle inside it, the two all but touching
// behind the drummer (the maintainer, 2026-12-14: "a circle in a bigger circle").
//
// The water mirrors without a drawing of its own: it knows what is bright round it (the sky, the fires at the
// aisles' ends, the crowd's lights along its bank) and works out, for each of its points, what the eye would see
// mirrored there on a slowly moving surface: the sky's colour where the eye's ray, bent by the water, goes up; a
// trembling streak of fire under each fire; a faint warm shimmer under the crowd. The stage itself is not mirrored
// in it: that is the mirror floor's.

/**
 * The rim and the water, added to [group]; [time] and [level] are the crowd's own (the time, how bright the stage's
 * light is). Each frame: [sky].
 */
class Water(group: Group, time: Uniform<Double>, level: Uniform<Double>, hue: Uniform<Vector3>, crystal: Uniform<Double>) {

    private val horizon = uniform(vec(0.0, 0.0, 0.0))
    private val zenith = uniform(vec(0.0, 0.0, 0.0))

    init {
        val water = Three.addon.createMesh(
            // a flat disc round the stage's middle, as wide as the open ground; the shader keeps the water only
            Three.addon.createCylinderGeometry(
                radiusTop = CrowdPlaces.FRONT + 0.5,
                radiusBottom = 0.0,
                height = 0.0,
                radialSegments = 96,
                heightSegments = 1,
                openEnded = true,
                thetaStart = 0.0,
                thetaLength = 2 * PI,
            ),
            Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
                uniforms = uniformsOf(
                    "uTime" to time,
                    "uLevel" to level,
                    "uHorizon" to horizon,
                    "uZenith" to zenith,
                    "uFireHue" to hue,
                    "uCrystal" to crystal,
                )
                vertexShader = VERTEX
                fragmentShader = FRAGMENT
                side = MaterialSide.DoubleSide
            }),
        )

        water.position.y = SURFACE
        water.frustumCulled = false
        group.add(water)

        // the rim: an outer face, an inner face and a top, round the stage's edge (a circle, which only touches the back),
        // each with the line of light along it (see LINE)
        fun stone(line: String): Material {
            val material = Three.addon.createMeshStandardMaterial(jsObject {
                color = 0x34363c
                roughness = 0.85
                metalness = 0.0
                // seen from the audience and from the stage, the inner face as well as the outer
                side = MaterialSide.DoubleSide
            }).also { it.fog = false }

            material.onBeforeCompile("rim-line-$line") { shader: CompiledShader ->
                shader.uniforms["uLevel"] = level
                shader.vertexShader = shader.vertexShader
                    .replaceFirst("#include <common>", "#include <common>\nvarying vec3 vWorld;")
                    .replaceFirst("#include <begin_vertex>", "#include <begin_vertex>\nvWorld = (modelMatrix * vec4(transformed, 1.0)).xyz;")
                shader.fragmentShader = shader.fragmentShader
                    .replaceFirst("#include <common>", "#include <common>\n$LINE")
                    .replaceFirst("#include <emissivemap_fragment>", "#include <emissivemap_fragment>\ntotalEmissiveRadiance += $line;")
            }

            return material
        }
        // where the circle meets the back, as an angle round it from straight ahead: it only touches it, so the ring
        // goes all the way round
        val end = acos(((StageEdge.BACK - StageEdge.MIDDLE_Z) / StageEdge.RADIUS).coerceIn(-1.0, 1.0))

        // a ring part from [bottom] (its radius at its foot) to [top] (at its top), [high] tall; the stage's radius makes
        // it the stage's shape
        fun part(top: Double, bottom: Double, high: Double, y: Double, material: Material) {
            val mesh = Three.addon.createMesh(
                Three.addon.createCylinderGeometry(
                    radiusTop = top,
                    radiusBottom = bottom,
                    height = high,
                    radialSegments = 128,
                    heightSegments = 1,
                    openEnded = true,
                    thetaStart = -end,
                    thetaLength = 2 * end,
                ),
                material,
            )

            // a circle of 1 m, drawn out to the stage's edge
            mesh.scale.set(StageEdge.RADIUS, 1.0, StageEdge.RADIUS)
            mesh.position.set(0.0, y, StageEdge.MIDDLE_Z)
            mesh.receiveShadow = true
            mesh.frustumCulled = false
            group.add(mesh)
        }

        // the line of light along the rim, near its outer edge, so the eye sees where the stage ends (the maintainer,
        // 2026-12-11: "the stage needs some visible 'edge' ... Otherwise it somehow does not 'bind' with the
        // audience"): warm, as the fires and the crowd's lights are, and as bright as the stage's light is. Drawn in
        // the rim's top, never thinner than a pixel (a strip of its own was thinner than a pixel from the floor and
        // broke into dashes: "aliases heavily ... on 1x"); one line only (the faces' light along their top edges
        // made it read double: "too much")
        val faces = stone(line = "vec3(0.0)")

        part(top = 1.0, bottom = 1.0, high = RIM, y = RIM / 2, material = faces)
        part(top = 1.0 - WIDE, bottom = 1.0 - WIDE, high = RIM, y = RIM / 2, material = faces)
        // the top: wider at its foot than at its top, so its faces look up, and a hair tall, so three.js finds its
        // normals (at no height they come out as NaN), which point almost straight up
        part(top = 1.0 - WIDE, bottom = 1.0, high = 0.001, y = RIM, material = stone(line = "rimTop()"))
    }

    /** The sky the water mirrors at this time of day ([SkyColors]; none: no sky's light, as the night sky as made). */
    fun sky(light: SkyColors?) {
        horizon.value.set(light?.horizon?.first ?: 0.0, light?.horizon?.second ?: 0.0, light?.horizon?.third ?: 0.0)
        zenith.value.set(light?.zenith?.first ?: 0.0, light?.zenith?.second ?: 0.0, light?.zenith?.third ?: 0.0)
    }

    private companion object {
        /**
         * The pond round the stage: a circle with the stage's own inside it (the maintainer, 2026-12-14: "a circle in a
         * bigger circle"), behind the drummer only [POND_BEHIND] m past the stage's edge, before the band reaching the
         * first row (CrowdPlaces.FRONT), "the walkways as before"; where the circle runs past the first row's oval
         * beside the stage, the first row bounds it, the two edges going into each other in a bend [POND_BEND] m wide
         * (none straight before the band, where they touch).
         * Behind, it stops at the fence's line straight behind the stage (StageEdge.BACK).
         */
        const val POND_BEHIND = 0.25
        const val POND_R = (CrowdPlaces.FRONT - StageEdge.BACK + POND_BEHIND) / 2
        const val POND_Z = CrowdPlaces.FRONT - POND_R
        const val POND_BEND = 1.5

        /** The water's surface, in metres: a little above the floor, below the rim's top. */
        const val SURFACE = 0.015

        /**
         * The rim's height above the floor, in metres: level with the stage's floor to the eye, a stone band laid in
         * it (0.32, then 0.12, until 2026-12-11, when from the floor it stood up as a step round the stage; the
         * maintainer: "Can we raise the entire stage so that the ring is the same height as the stage floor?": the
         * ring came down instead, as the stage, its band, lamps and mirror stand on the floor at 0).
         */
        const val RIM = 0.03

        /**
         * The rim's width, as a share of the stage's radius (some 0.18 m): narrow, as it hides the mirror floor where
         * it lies (0.06 until 2026-12-11; the maintainer: "maybe the non-reflective ring is to wide").
         */
        const val WIDE = 0.022

        /**
         * Where the light on the rim's top lies across it, as shares of the stage's radius in from its edge: a line near
         * its outer edge.
         */
        const val LINE_OUT = 0.005
        const val LINE_IN = 0.014

        /** The line's warm colour. */
        val WARM = "vec3(1.0, 0.58, 0.26)"

        // The line of light, for the rim's stone (its light added to the stone's own): `rimLine` lies [hw] to either
        // side of [at] along [v], with soft edges a pixel wide, and never thinner than a pixel: where it would be, it
        // is drawn a pixel wide and as much dimmer, so it neither breaks into dashes nor flickers as it moves. Across the
        // rim's top (`rimTop`).
        val LINE = """
uniform float uLevel;
varying vec3 vWorld;
float rimLine(float v, float at, float hw) {
  float px = fwidth(v) + 1e-6;
  float w = max(hw, px);
  return (hw / w) * (1.0 - smoothstep(w - px * 0.5, w + px * 0.5, abs(v - at)));
}
vec3 rimTop() {
  float q = length(vWorld.xz - vec2(0.0, ${StageEdge.MIDDLE_Z.toFixed(3)})) / ${StageEdge.RADIUS.toFixed(3)};
  return $WARM * 0.8 * uLevel * rimLine(q, ${(1.0 - (LINE_OUT + LINE_IN) / 2).toFixed(4)}, ${((LINE_IN - LINE_OUT) / 2).toFixed(4)});
}"""

        val VERTEX = """
  varying vec3 vWorld;
  void main() {
    vec4 world = modelMatrix * vec4(position, 1.0);
    vWorld = world.xyz;
    gl_Position = projectionMatrix * viewMatrix * world;
  }"""

        val FRAGMENT = """
  uniform float uTime, uLevel;
  uniform vec3 uHorizon, uZenith;
  $LIGHTS_GLSL
  varying vec3 vWorld;
  $STAGE_EDGE_GLSL
  const float PI = 3.14159265;
  const float LOWER = ${TheatreTiers.LOWER.toDouble().toFixed(1)};
  const float FRONT = ${CrowdPlaces.FRONT.toFixed(3)};
  const float OPEN_SIDE = ${CrowdPlaces.OPEN_SIDE.toFixed(3)};
  // the fires at the aisles' ends: how high the brightest of their flames burns above the water
  const float FLAME_HIGH = ${(TheatreTiers.surface(0.0) + FIRE_HEART - SURFACE).toFixed(3)};
  const vec3 DARK = vec3(2.0, 3.0, 8.0) / 255.0;
  float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
  // the space ship's depth seen through the glass of the ring round the stage (KLANG-00526; the maintainer,
  // 2026-12-15: "Nothing that catches the eye immediately but things that make it more interesting if one pays
  // attention to"): three levels of ribs (along the radius) and rings (round the middle) below each other, fainter
  // the deeper, their lines softened by the pixel's size and gone where finer than a pixel (nothing shimmers); far
  // down a few small lights, one in a few blinking slowly
  vec3 shaft(vec3 eye) {
    vec3 c = vec3(0.0);
    float down = max(-eye.y, 0.05);
    for (int k = 0; k < 3; k++) {
      float depth = 2.5 * pow(2.6, float(k));
      vec3 q = vWorld + eye * (depth / down);
      float ang = atan(q.x, q.z) / (2.0 * PI) * 36.0;
      float rad = length(q.xz) * 0.8;
      float wa = fwidth(ang) + 1e-4;
      float wr = fwidth(rad) + 1e-4;
      float rib = (1.0 - smoothstep(0.05, 0.05 + wa, abs(fract(ang) - 0.5))) * (1.0 - smoothstep(0.15, 0.4, wa));
      float ring = (1.0 - smoothstep(0.04, 0.04 + wr, abs(fract(rad) - 0.5))) * (1.0 - smoothstep(0.15, 0.4, wr));
      float lit = 0.6 + 0.4 * hash(floor(vec2(ang, rad)) + float(k) * 7.0);
      c += vec3(0.035, 0.045, 0.06) * max(rib, ring) * lit * exp(-float(k) * 0.9);
    }
    vec3 deep = vWorld + eye * (30.0 / down);
    vec2 cell = floor(deep.xz * 0.4);
    float h = hash(cell + 3.7);
    float d = length(fract(deep.xz * 0.4) - 0.5);
    float blink = mix(1.0, step(0.5, fract(uTime * 0.35 + h * 10.0)), step(0.985, h));
    vec3 tint = mix(uFireHue, vec3(1.0, 0.55, 0.25), step(0.975, h));
    // gone where a cell is about a pixel or less, so they never sparkle at a grazing look
    float fine = 1.0 - smoothstep(0.3, 1.0, length(fwidth(deep.xz * 0.4)));
    c += tint * 0.5 * exp(-d * d * 300.0) * step(0.94, h) * blink * fine;
    return c;
  }
  void main() {
    vec2 p = vWorld.xz;
    // the water: a circle round the stage (POND_R round POND_Z), the stage's own circle inside it (the maintainer,
    // 2026-12-14: "a circle in a bigger circle"), as far as the first row's oval where that is nearer (a smooth max of
    // the two distances, so they meet in a bend); it fills the ring between the stage and that edge. Straight before
    // the band the two edges run together (they touch at the first row), where a bend would only hold the water back
    // from the row: there the bend narrows to none. Behind, the water stops at the line straight behind the
    // stage (StageEdge.BACK)
    float inside = stageEdge(p);
    float round_ = length(p - vec2(0.0, ${POND_Z.toFixed(3)})) - ${POND_R.toFixed(3)};
    float row = (length(p / vec2(OPEN_SIDE, FRONT)) - 1.0) * OPEN_SIDE;
    float wide = ${POND_BEND.toFixed(2)} * smoothstep(2.0, 6.0, abs(p.x)) + 1e-4;
    float bend = clamp(0.5 + 0.5 * (row - round_) / wide, 0.0, 1.0);
    float edge = mix(round_, row, bend) + wide * bend * (1.0 - bend);
    if (edge >= 0.0 || inside > 0.0 || p.y < ${StageEdge.BACK.toFixed(3)}) {
      discard;
    }
    // a slowly moving surface: long low swells and a fine shiver over them
    float t = uTime;
    vec2 slope = 0.022 * vec2(sin(p.x * 0.9 + t * 0.6) + sin(p.y * 1.3 - t * 0.45), sin(p.y * 0.8 + t * 0.5) + sin(p.x * 1.1 + t * 0.7))
      + 0.010 * vec2(sin(p.x * 5.1 + p.y * 2.3 + t * 1.9), sin(p.y * 4.7 - p.x * 2.9 + t * 2.2));
    // on the space ship no water: polished black glass, flat (KLANG-00526)
    slope *= 1.0 - uCrystal;
    vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));
    vec3 eye = normalize(vWorld - cameraPosition);
    vec3 r = reflect(eye, n);
    float fresnel = 0.02 + 0.98 * pow(1.0 - clamp(dot(-eye, n), 0.0, 1.0), 5.0);
    // the sky, as the sky's own light has it: bright toward the horizon
    vec3 sky = mix(uZenith, uHorizon, exp(-max(r.y, 0.0) * 3.0));
    // the crowd's lights along the bank: a faint warm shimmer where the bent ray goes low and outward
    float outward = max(dot(normalize(r.xz + vec2(1e-5)), normalize(p)), 0.0);
    float shimmer = (1.0 - smoothstep(0.02, 0.22, r.y)) * outward * (0.5 + 0.5 * hash(floor(p * 9.0 + floor(t * 6.0))));
    vec3 crowd = vec3(0.10, 0.055, 0.02) * shimmer;
    // the fires at the aisles' ends: a trembling streak under each; the crystals' steadier, in their colour
    vec3 fire = vec3(0.0);
    for (int i = 0; i < int(LOWER) - 1; i++) {
      float a = (float(i) - (LOWER / 2.0 - 1.0)) * PI / LOWER;
      // (none on the middle aisle, see TheatreTiers.fires)
      if (abs(a) < 0.01) {
        continue;
      }
      vec2 o = vec2(sin(a) / OPEN_SIDE, cos(a) / FRONT);
      float off = 1.0 / length(o) + 0.9;
      vec3 at = vec3(off * sin(a), FLAME_HIGH + ${SURFACE.toFixed(3)}, off * cos(a));
      vec3 l = normalize(at - vWorld);
      float d = max(dot(r, l), 0.0);
      float flick = lightsAlive(0.85 + 0.15 * sin(t * 11.0 + float(i) * 3.1), float(i) * 3.1);
      fire += lightsTint(vec3(1.0, 0.45, 0.12)) * (pow(d, 1400.0) * 5.0 + pow(d, 90.0) * 0.18) * flick;
    }
    // the rim's line of light: its glow on the water just before it, and its mirror image right at the stone
    vec3 rimLight = $WARM * (0.06 * exp(inside * 1.4) + 0.35 * exp(inside * 9.0) * (0.8 + 0.2 * sin(p.x * 3.0 + t * 1.5)));
    vec3 colour = vec3(0.003, 0.005, 0.008) + fresnel * (sky + crowd) + fire + rimLight;
    // under the glass the ship's depth, where the glass lets it through
    colour += uCrystal * (1.0 - fresnel) * shaft(eye);
    gl_FragColor = vec4(DARK * 0.5 + colour * uLevel, 1.0);
  }"""
    }
}
