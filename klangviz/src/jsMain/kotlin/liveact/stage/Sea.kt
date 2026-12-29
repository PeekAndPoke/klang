/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.createLatheGeometry
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.Vector2
import kotlin.math.PI

/**
 * The sea (`?vista=sea`) in the far scene, a [FarLand] (KLANG-00516, step 4c; its rocks and shore KLANG-00528): the
 * water and the moon's path on it are the pass's (they have no outline of their own); round the plateau a shore runs
 * down to it ([SHORE_GLSL]: a dry turf, a bank of rock, a long beach of sand), the theatre's floor fading into it; the rocks standing in
 * the sea are bodies lit by the land's light ([SeaRocks]: a crag, an arch, boulders, skerries and headlands), and
 * the lighthouse on the crag turns its beam through the haze.
 */
internal class Sea(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Sea

    /** The rocks, all in one draw. */
    val rocks: Mesh

    /** The lighthouse's tower, and its beam. */
    val tower: Mesh
    val beam: Mesh

    /** The shore round the plateau, down to the water. */
    val shore: Mesh

    init {
        val rockLook = farMaterial(uniforms = uniforms, look = look, vertex = ROCK_VERTEX, fragment = ROCK_FRAGMENT, draw = FarDraw.SOLID)

        rocks = Three.addon.createMesh(rockGeometry(), rockLook)
        rocks.frustumCulled = false

        val (hx, hz, ground) = SeaRocks.LIGHTHOUSE
        val towerLook = farMaterial(uniforms = uniforms, look = look, vertex = FAR_VERTEX, fragment = TOWER_FRAGMENT, draw = FarDraw.SOLID)

        tower = Three.addon.createMesh(
            Three.addon.createLatheGeometry(
                points = TOWER.map { (out, up) -> Three.addon.createVector2(out, up) }.toTypedArray<Vector2>(),
                segments = 16,
            ),
            towerLook,
        )
        // sunk a little into the crag's slanted top, so it stands on it wherever the slant leaves it
        tower.position.set(hx, LEVEL + ground - TOWER_SUNK, hz)
        tower.frustumCulled = false

        val beamLook = farMaterial(uniforms = uniforms, look = look, vertex = BEAM_VERTEX, fragment = BEAM_FRAGMENT, draw = FarDraw.ADD)

        beam = Three.addon.createMesh(beamGeometry(), beamLook)
        beam.position.set(hx, LEVEL + ground - TOWER_SUNK + LAMP_UP, hz)
        beam.frustumCulled = false
        beam.renderOrder = 2

        val shoreLook =
            farMaterial(uniforms = uniforms, look = look, vertex = SHORE_VERTEX, fragment = SHORE_FRAGMENT, draw = FarDraw.SOLID)

        shore = farGround(look = shoreLook, rings = SHORE_RINGS, round = SHORE_ROUND, reach = SHORE_R)
    }

    override val things = listOf(shore, rocks, tower, beam)

    companion object {
        /**
         * The sea's level, in metres: far below the plateau, a long beach running down to it (the shaders' `SEA` is
         * made from it; -9 till 2026-12-17, the maintainer: "lower the water level").
         */
        const val LEVEL = -20.0

        /** The shore's disc: how far out from the stage's middle (past where the water covers it all round), its rings and steps round. */
        const val SHORE_R = 260.0
        const val SHORE_RINGS = 90
        const val SHORE_ROUND = 360

        /**
         * The lighthouse's outline from its foot up (metres out, metres up): a tapering white tower, the gallery, the
         * lantern room and its roof; the lamp at [LAMP_UP], inside the lantern.
         */
        private val TOWER = listOf(
            0.1 to 0.0, SeaRocks.LIGHTHOUSE_FOOT to 0.0, 2.0 to 14.0, 2.8 to 14.0, 2.8 to 14.6, 1.7 to 14.6, 1.7 to 17.4, 2.0 to 17.4,
            0.1 to 19.2,
        )
        const val LAMP_UP = 16.0
        const val TOWER_SUNK = 1.0

        /**
         * The beam: how far it reaches through the haze, how wide it is there, in metres; how long a turn takes,
         * seconds (it was 10: the maintainer, 2026-12-16, "it could move slightly slower").
         */
        const val BEAM_LONG = 600.0
        const val BEAM_WIDE = 26.0
        const val BEAM_TURN = 14.0

        /** All rocks in one geometry, placed at the sea's level; `aTone` each corner's layer's tone. */
        private fun rockGeometry(): dynamic {
            val position = ArrayList<Double>()
            val tone = ArrayList<Double>()

            for (rock in SeaRocks.ALL) {
                val mesh = SeaRocks.mesh(rock)

                for (i in mesh.positions.indices) {
                    position.add(if (i % 3 == 1) mesh.positions[i] + LEVEL else mesh.positions[i])
                }

                tone.addAll(mesh.tone.toList())
            }

            return Three.addon.createBufferGeometry().also {
                it.setAttribute("position", Three.addon.createFloat32Attribute(position.toTypedArray(), 3))
                it.setAttribute("aTone", Three.addon.createFloat32Attribute(tone.toTypedArray(), 1))
            }
        }

        /**
         * The beam: two open cones from the lamp, opposite each other, along x at rest (the vertex shader turns them),
         * [BEAM_LONG] long, [BEAM_WIDE] wide at the end.
         */
        private fun beamGeometry(): dynamic {
            val cone = Three.addon.createCylinderGeometry(
                radiusTop = 0.4, radiusBottom = BEAM_WIDE, height = BEAM_LONG, radialSegments = 24, heightSegments = 8,
                openEnded = true, thetaStart = 0.0, thetaLength = 2 * PI,
            )
            val turnable = cone.asDynamic()

            // its tip at the lamp, lying along +x
            turnable.translate(0.0, -BEAM_LONG / 2, 0.0)
            turnable.rotateZ(PI / 2)

            val back = turnable.clone()

            back.rotateY(PI)

            return farMerged(listOf(cone, back))
        }

        /**
         * `vSeaLit`: the light on what stands in the sea, a stone of colour [albedo] at [world], its face looking along
         * [n]. As on the peaks (`Peaks`' `vPeakSun`): the land's light over the horizon behind the stage, as a place
         * before the farthest rocks, so each rock is lit on its side toward the middle and lies in the sky's cold shade
         * on the other. Its far side goes into the haze, which takes the horizon's colour.
         */
        private const val SEA_LIT_GLSL = """
vec3 vSeaLit(vec3 world, vec3 n, vec3 albedo) {
  float dist = length(world.xz);
  vec3 to = normalize(vec3(-world.x, 0.3 * dist, -0.75 * dist - world.z));
  float sun = smoothstep(0.15, 0.5, dot(n, to));
  vec3 shade = mix(uSkyLow, uSkyHigh, 0.5 + 0.5 * n.y) * 1.1 + uVistaMist * 0.35;
  // (the light stands behind the stage: what lies behind the audience gets little of it, as its sky does)
  float turned = mix(0.22, 1.0, smoothstep(-0.6, 0.7, -world.z / max(dist, 1.0)));
  vec3 light = albedo * mix(shade, (uLandGlow * 1.2 + uSunGlow * 0.3) * turned, sun);
  vec3 way = world - cameraPosition;
  float t = length(way);
  return mix(light, vHaze(way, vSun(), t, 1100.0), vMisty(t, 1500.0));
}"""

        /** The rocks' vertex: their place in the world and their layer's tone. */
        private val ROCK_VERTEX = """
attribute float aTone;
varying vec3 vWorld;
varying float vTone;
void main() {
  vTone = aTone;
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        /**
         * The rocks' light: dark stone in flat planes (`vHewn`, as the peaks' faces), each bed its own tone, wet and
         * dark at the waterline, grass and moss where a face looks up; lit by the
         * land's light, its face flat to each facet.
         */
        private val ROCK_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SEA_LIT_GLSL
varying vec3 vWorld;
varying float vTone;
void main() {
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  if (dot(n, cameraPosition - vWorld) < 0.0) {
    n = -n;
  }
  float up = vWorld.y - SEA;
  // the bed's own tone, and the stone broken into planes too small for the mesh
  vec2 face = vec2(atan(vWorld.x, -vWorld.z) * length(vWorld.xz), up);
  vec2 cut_ = vHewn(face * vec2(0.16, 0.20)) + 0.6 * vHewn(face * vec2(0.5, 0.55) + 9.0);
  vec3 round_ = normalize(vec3(-vWorld.z, 0.0, vWorld.x));
  n = normalize(n + 0.38 * cut_.x * round_ + vec3(0.0, 0.30 * cut_.y, 0.0));
  vec3 stone = mix(vec3(0.19, 0.18, 0.17), vec3(0.27, 0.25, 0.22), vTone) * (1.0 + 0.2 * cut_.y);
  // a little rust and lichen in the stone, by patches
  stone *= mix(vec3(1.0), vec3(1.12, 1.0, 0.86), vNoise(vWorld.xz * 0.05 + up * 0.08));
  // wet and dark where the waves reach, a green of weed just above the water
  float wet = 1.0 - smoothstep(0.6, 4.0, up);
  stone = mix(stone, stone * 0.4 + vec3(0.0, 0.025, 0.012), wet);
  // grass and moss on what looks up: the tops and the ledges, in patches
  float grass = smoothstep(0.7, 0.92, n.y) * smoothstep(0.25, 0.55, vNoise(vWorld.xz * 0.25) * 0.6 + 0.4 * smoothstep(8.0, 30.0, up));
  stone = mix(stone, vec3(0.15, 0.21, 0.08), grass);
  gl_FragColor = vec4(vSeaLit(vWorld, n, stone), 1.0);
}"""

        /** The lighthouse: white, a red band, the lantern lit, flashing as the beam faces the eye. */
        private val TOWER_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SEA_LIT_GLSL
varying vec3 vWorld;
void main() {
  vec3 foot = vec3(${SeaRocks.LIGHTHOUSE.first.toFixed(2)}, ${(LEVEL + SeaRocks.LIGHTHOUSE.third - TOWER_SUNK).toFixed(2)},
    ${SeaRocks.LIGHTHOUSE.second.toFixed(2)});
  float up = vWorld.y - foot.y;
  vec3 paint = mix(vec3(0.85, 0.84, 0.8), vec3(0.6, 0.09, 0.07), step(6.0, up) * step(up, 9.5));
  paint = up > 14.0 ? vec3(0.12) : paint;
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  vec3 c = vSeaLit(vWorld, dot(n, cameraPosition - vWorld) < 0.0 ? -n : n, paint);
  // the lantern
  float lantern = step(14.6, up) * step(up, 17.4);
  float turn = 6.2831853 * uVistaTime / ${BEAM_TURN.toFixed(1)};
  vec3 toEye = normalize(cameraPosition - foot);
  float facing = abs(dot(vec2(cos(turn), -sin(turn)), normalize(toEye.xz)));
  c += lantern * vec3(1.0, 0.88, 0.6) * (0.6 + 6.0 * pow(facing, 80.0));
  gl_FragColor = vec4(c, 1.0);
}"""

        /** The beam turning: the cones turned about the upright by the land's clock; `vAlong` how far out (0 to 1). */
        private val BEAM_VERTEX = """
uniform float uVistaTime;
varying vec3 vWorld;
varying float vAlong;
void main() {
  vAlong = abs(position.x) / ${BEAM_LONG.toFixed(1)};
  float turn = 6.2831853 * uVistaTime / ${BEAM_TURN.toFixed(1)};
  float c = cos(turn);
  float s = sin(turn);
  vec3 p = vec3(c * position.x + s * position.z, position.y, -s * position.x + c * position.z);
  vWorld = (modelMatrix * vec4(p, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        /**
         * The beam's light in the haze: brightest near the lamp, fading out along it, soft at its edges (the more
         * straight on a face is seen, the more haze the look crosses); far brighter at night than by day (the
         * maintainer, 2026-12-16: "much fainter", then "It does not need to be too much fainter. It is almost good
         * like this": two thirds of what it first was).
         */
        private val BEAM_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
varying vec3 vWorld;
varying float vAlong;
void main() {
  vec3 n = normalize(cross(dFdx(vWorld), dFdy(vWorld)));
  vec3 toEye = normalize(cameraPosition - vWorld);
  float through = abs(dot(n, toEye));
  float dark = 1.0 - clamp(dot(uSkyLow, vec3(0.3, 0.55, 0.15)) * 2.5, 0.0, 1.0);
  float fade = pow(1.0 - vAlong, 2.0) * smoothstep(0.0, 0.02, vAlong);
  vec3 c = vec3(1.0, 0.9, 0.7) * through * through * fade * (0.03 + 0.15 * dark);
  // it covers as much as it shines, so the band round the audience shows it as the wall does (PlaceBand divides the
  // light by the cover)
  gl_FragColor = vec4(c, min(max(c.r, max(c.g, c.b)), 1.0));
}"""

        /** The shore's vertex: lifted to the shore's height ([SHORE_GLSL]), its slope's direction from its neighbours'. */
        private val SHORE_VERTEX = """
$NOISE_GLSL
$FLOOR_EDGE_GLSL
$SHORE_GLSL
varying vec3 vWorld;
varying vec3 vUp;
void main() {
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  float e = 1.0;
  float h = vShore(vWorld.xz);
  vUp = normalize(vec3(h - vShore(vWorld.xz + vec2(e, 0.0)), e, h - vShore(vWorld.xz + vec2(0.0, e))));
  vWorld.y = h;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        /**
         * The shore's light: a dry turf running down, the bank's dark stone where it is steep, the beach's sand,
         * pebbles along the water, wet and dark where the waves reach; out of the theatre's dark from the floor's
         * edge; under the sea it is not drawn (the water is the pass's, which lies below every solid thing).
         */
        private val SHORE_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SEA_LIT_GLSL
varying vec3 vWorld;
varying vec3 vUp;
void main() {
  if (vWorld.y < SEA) {
    discard;
  }
  float t = length(vWorld - cameraPosition);
  vec3 n = normalize(vUp);
  vec2 xz = vWorld.xz;
  float above = vWorld.y - SEA;
  // a dry turf, more straw than green (the maintainer, 2026-12-17: "somehow tinted green")
  vec3 grass = mix(vec3(0.25, 0.25, 0.17), vec3(0.36, 0.32, 0.22), vNoise(xz * 0.08));
  vec3 stone = vec3(0.24, 0.23, 0.2) * (0.8 + 0.4 * vNoise(xz * 0.3));
  vec3 pebbles = vec3(0.24, 0.23, 0.21) * (0.75 + 0.5 * vNoise(xz * 1.3));
  vec3 ground = mix(grass, stone, smoothstep(0.75, 0.55, n.y));
  // the beach's sand below the bank, dark and even (the theatre stands before it, and the surf is what shines), pebbles along the water
  vec3 sand = vec3(0.24, 0.21, 0.17) * (0.88 + 0.24 * vNoise(xz * 0.45));
  ground = mix(ground, sand, smoothstep(${(SHORE_BEACH - 4.0).toFixed(1)}, ${(SHORE_BEACH + 3.0).toFixed(1)}, vShoreOut(xz)));
  ground = mix(ground, pebbles, 1.0 - smoothstep(1.2, 2.4, above));
  ground = mix(ground, ground * 0.45, 1.0 - smoothstep(0.1, 0.7, above));
  gl_FragColor = vec4(vFloorBeyond(t, xz, vSeaLit(vWorld, n, ground * 0.5), 6.0, 1.0), 1.0);
}"""
    }
}
