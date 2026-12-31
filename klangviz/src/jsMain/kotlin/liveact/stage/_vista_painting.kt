/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.measures.STAGE_EDGE_GLSL
import io.peekandpoke.klang.viz.liveact.toFixed

// What lies behind the fence where the wall has opened ([VistaLook], KLANG-00509), as the surface behind draws it
// ([Fence]). Not a picture on the surface: for each point of it the eye's ray goes on through it, and the land is
// worked out where the ray meets it, layer by layer at its own distance (upright layers, as the far land of [Fence]
// has them, and for the sea its level water), so it moves against the fence as the camera moves, as a land far off
// does. Everything farther lies deeper in the mist; the sky above is the sky's own (SkyLight), so the surface's top
// edge does not show against it (over the open ground, where the sky is the night sky as made, a land with a dusk of its
// own, [LandGrade.dusk], brings its light along); the sun is the one that glows behind the drummer.
//
// The wall opens ([vistaOpen]) from the top down in ragged patches, as mist thins, across its whole width.

/**
 * How far the plateau the theatre stands on reaches from the stage's middle, in metres (KLANG-00509, round 1): the
 * floor's edge with the wall; the sea cuts it nearer (CLIFF_BEHIND), every other land ends it at the surface behind
 * the fence (`VistaLook.floorEdge`).
 */
internal const val PLATEAU = 90.0

/**
 * How far behind the fence's mesh the plateau ends where the sea lies round the theatre, in metres (the maintainer,
 * 2026-12-14: "bring the cliff behind the fence closer to the fence"; since 2026-12-16 its shore runs down to the
 * water from there, [SHORE_GLSL]): its plateau is the disc of [PLATEAU] cut by a circle this much wider than the
 * fence's curve round the same middle, so behind the fence the edge runs along it, and beside and behind the stands
 * the plateau reaches as far as ever (`vPastFloor`, Stage's floor). The peaks had it too, till the same day: "get rid
 * of this fuzzy cliff line" (a plain with hills now).
 */
internal const val CLIFF_BEHIND = 8.0

/** The circle that cuts the sea's plateau behind the fence ([CLIFF_BEHIND]): its radius. */
internal const val CLIFF_R = Fence.CURVE + CLIFF_BEHIND

/** The radius of the dark surface behind the fence's mesh, in metres (Fence's back), round the fence's middle. */
internal const val BACK_R = Fence.CURVE + Fence.MESH_Z - Fence.BACK_Z

/**
 * Where the theatre's own floor ends (KLANG-00517: a land never lights the theatre), for the floor disc (Stage) and
 * the painted floor beyond it alike, so the two meet without a step. `vPastFloor(at, edge)`: how far a point at x, z
 * (in metres) lies past that edge, below zero on the theatre's floor; [edge] which edge: 0 the plateau's (a disc of
 * [PLATEAU]), 1 the sea's cliff (that disc cut [CLIFF_BEHIND] behind the fence), 2 every other land's (the forest,
 * the peaks, the ruins, the desert, space), the dark surface behind the fence ([BACK_R]: their floor runs on from
 * there, the maintainer, 2026-12-14:
 * "a gradient for the floor into the woods", and for the peaks "from the black before the fence into the peaks
 * land"; in space the sun's rays run out from there).
 */
internal val FLOOR_EDGE_GLSL = """
float vPastFloor(vec2 at, float edge) {
  float plateau = length(at) - ${PLATEAU.toFixed(1)};
  float fence = length(at - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)}));
  return edge < 0.5 ? plateau : (edge < 1.5 ? max(plateau, fence - ${CLIFF_R.toFixed(1)}) : fence - ${BACK_R.toFixed(1)});
}"""

/**
 * The lands' random numbers and noise (`vHash`, `vNoise`, `vFbm`, `vNoiseSlope`): none asks the card for a pixel's
 * neighbours, so a vertex shader can take them too
 * (the peaks' ground is lifted by them in its vertex shader, so the ground and the ridges' feet follow one law on the
 * card; the sin hash in floats is not the same number as in doubles, [VistaNoise]).
 */
internal val NOISE_GLSL = """
float vHash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float vNoise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(mix(vHash(i), vHash(i + vec2(1.0, 0.0)), f.x), mix(vHash(i + vec2(0.0, 1.0)), vHash(i + vec2(1.0, 1.0)), f.x), f.y);
}
float vFbm(vec2 p) { return 0.55 * vNoise(p) + 0.3 * vNoise(p * 2.1 + 3.1) + 0.15 * vNoise(p * 4.3 + 7.7); }
// `vNoise` with its slope, in closed form: the value, and how it changes along the two directions of [p]; a slope
// worked out so costs one noise, where differences between neighbouring places cost three (KLANG-00551, way 3)
vec3 vNoiseSlope(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  vec2 u = f * f * (3.0 - 2.0 * f);
  vec2 du = 6.0 * f * (1.0 - f);
  float a = vHash(i);
  float b = vHash(i + vec2(1.0, 0.0));
  float c = vHash(i + vec2(0.0, 1.0));
  float k = a - b - c + vHash(i + vec2(1.0, 1.0));
  return vec3(a + (b - a) * u.x + (c - a) * u.y + k * u.x * u.y, du.x * (b - a + k * u.y), du.y * (c - a + k * u.x));
}"""

/**
 * The land's light on the ground at the fence ([GroundLight]), for the theatre's own floor (Stage, [MirrorFloor]) and the
 * painted ground beyond it alike, so the two meet without a step: `vGroundLit(at, edge)`, the light at x, z. All of it
 * from the floor's [edge] outward, gone toward the stage before its rim; brightest under the light behind the stage;
 * uneven, as trodden earth is. After [FLOOR_EDGE_GLSL], [NOISE_GLSL] and [STAGE_EDGE_GLSL].
 *
 * Cost: two noises and two exponentials for a pixel of the floor behind the stage and of the land's ground.
 */
internal val GROUND_LIGHT_GLSL = """
uniform vec3 uGroundLight;
vec3 vGroundLit(vec2 at, float edge) {
  // (the sea's floor runs on behind the fence to its shore, so its light reaches farther in)
  // (where the floor runs on level behind the fence, on the plateau, the light starts at the fence all the same)
  float from = edge < 0.5 ? 2.0 : edge;
  float near = exp(min(vPastFloor(at, from), 0.0) / (from > 1.5 ? 3.0 : 7.0));
  near *= smoothstep(0.0, 1.6, -stageEdge(at)) * (1.0 - smoothstep(-5.0, 2.0, at.y));
  float under = 0.45 + 0.55 * exp(-at.x * at.x / 500.0);
  float worn = 0.55 + 0.6 * vNoise(at * vec2(0.45, 1.1)) + 0.3 * vNoise(at * vec2(2.3, 5.0));
  return uGroundLight * near * under * worn;
}"""

/**
 * [GROUND_LIGHT_GLSL]'s light put on a floor of three.js's own material, at [at] (a vec2, x and z): after the distance's
 * fog, which would lay it dark, so it goes through the screen's tone mapping and colour here.
 */
internal fun groundLit(at: String): String = """
vec4 groundShine = vec4(vGroundLit($at, uFloorEdge), 1.0);
#if defined(TONE_MAPPING)
  groundShine.rgb = toneMapping(groundShine.rgb);
#endif
gl_FragColor.rgb += linearToOutputTexel(groundShine).rgb;"""

/** `LAND_GLOW`, defined for the lands whose palette has a light along the horizon ([LandGrade.glow]). */
private val LANDS_WITH_GLOW: String = VistaLook.LANDS.filter { LandGrade.of(it).glowBright > 0.0 }
    .joinToString(separator = " || ", prefix = "#if ", postfix = "\n#define LAND_GLOW\n#endif") { "VISTA == ${it.kind}" }

/**
 * The head of [VISTA_GLSL] every land shares (KLANG-00550): its uniforms, the toolbox, the noise, how far the wall is
 * open (`vistaOpen`), the floor's edge and the shore, the theatre's floor and what lies beyond it, the sky, the
 * shapes in the mist, the sun.
 */
internal val VISTA_COMMON_GLSL = """
$LANDS_WITH_GLOW
uniform float uVista, uOpen, uVistaTime;
uniform vec3 uVistaMist, uSkyLow, uSkyHigh, uLandGlow;
$TOOLBOX_GLSL
// the eyes in the dead wood, a pair each: how far round, how high, how far off, how open (WoodEyes)
uniform vec4 uWoodEyes[${WoodEyes.PAIRS}];

$NOISE_GLSL

float vistaOpen(vec3 world) {
  if (uOpen <= 0.0 || uVista < 0.5) {
    return 0.0;
  }
  float n = 0.55 * vFbm(world.xy * 0.18) + 0.45 * (1.0 - clamp(world.y / 18.0, 0.0, 1.0));
  float u = uOpen * 1.25 - 0.1;
  // open across the fence's whole width (to 23 m until 2026-12-11, the shapes beside the stage then stood there; the
  // ruins' ends stayed closed until KLANG-00516 step 4, when it came to be drawn all round)
  return smoothstep(n - 0.12, n + 0.12, u);
}

// how much of the pixel a shape covers whose edge is [d] (inside where d < 0)
float vCover(float d) { return clamp(0.5 - d / (fwidth(d) + 1e-4), 0.0, 1.0); }

// how deep in the mist a thing [dist] m off lies, for mist that hides all at some [thick] metres
float vMisty(float dist, float thick) { return 1.0 - exp(-dist / thick); }
${FLOOR_EDGE_GLSL}
$SHORE_GLSL
$STAGE_EDGE_GLSL
$GROUND_LIGHT_GLSL

// the theatre's own dark ([Stage.DARK] in linear light): what the scene's distance fog lays over everything from 9 to
// 22 m off the eye, whatever land is open (KLANG-00517)
const vec3 THEATRE_DARK = vec3(${Stage.darkLinear().joinToString { it.toFixed(5) }});

// the theatre's own floor [t] m from the eye, as its distance fog has it: lit near the eye (as the mist lights it,
// roughly), going into the theatre's dark from 9 to 22 m
vec3 vTheatreFloor(float t) {
  return mix(uVistaMist * 0.08, THEATRE_DARK, clamp((t - 9.0) / 13.0, 0.0, 1.0));
}

// the land's floor at [at], [t] m from the eye: the theatre's own as far as its floor reaches (to its [edge],
// FLOOR_EDGE_GLSL; the scene's fog lays that floor dark), so the picture behind the fence and the floor before it meet
// without a step, and the band round the eye meets the floor's edge without one; past that edge it comes up out of the
// dark into the land's own [ground] over some [thick] m, a gradient with no edge. The land never lights the theatre's
// floor (the maintainer, KLANG-00517: the forest's bright ground lay as a band all round the stage and behind the
// fence); but for a little of its light on the ground at the fence, on both sides of the edge (vGroundLit)
vec3 vFloorBeyond(float t, vec2 at, vec3 ground, float thick, float edge) {
  return mix(vTheatreFloor(t) + vGroundLit(at, edge), ground, vMisty(max(vPastFloor(at, edge), 0.0), thick));
}

// a rock face hewn into flat planes: the slope (along the two of [p]) of a height that runs straight from corner to
// corner of a net of slanted triangles, each corner its own height; so it is one number all over a plane, and the
// planes meet in straight edges. Four random numbers
vec2 vHewn(vec2 p) {
  p = vec2(p.x + 0.35 * p.y, p.y - 0.22 * p.x);
  vec2 i = floor(p);
  vec2 f = p - i;
  float a = vHash(i);
  float d = vHash(i + 1.0);
  float b = vHash(i + vec2(1.0, 0.0));
  float c = vHash(i + vec2(0.0, 1.0));
  return f.x > f.y ? vec2(b - a, d - b) : vec2(d - c, c - a);
}

// how much of the land's light ([LandGrade.glow]) stands in the direction [dir]: a band low over the horizon, all of it
// toward the [sun], a fifth of it behind the audience
float vGlowAt(vec3 dir, vec3 sun) {
  float round_ = 0.5 + 0.5 * dot(normalize(dir.xz + 1e-5), normalize(sun.xz));
  float up = max(dir.y, 0.0);
  float glow = (0.70 * exp(-up * 20.0) + 0.30 * exp(-up * 8.0)) * mix(0.2, 1.0, pow(max(round_, 0.0), 9.0));
#if VISTA == 3
  // (the wood's warm light stands in its air, in beams ([LandAir]): over all of the haze too, the middle was one brown)
  glow *= 0.35;
#endif
  return glow;
}

// the haze [dist] m off in the direction [dir]: the land's mist near, and the farther the more of the horizon's light in
// it, so the last things take on the horizon's colour and not a grey (`ref/style.md`); [far] where it is half that
vec3 vHaze(vec3 dir, vec3 sun, float dist, float far) {
#ifdef LAND_GLOW
  float k = (1.0 - exp(-dist / far * 0.7)) * vGlowAt(vec3(dir.x, 0.0, dir.z), sun);
  return mix(uVistaMist * 0.95, uLandGlow * 0.8, k * 0.85);
#else
  return uVistaMist * 0.95;
#endif
}

// the sky in the direction [dir]: the sky's own colours, the mist's glow low over the horizon, the land's own light
// there in its place where it has one, the sun
vec3 vSky(vec3 dir, vec3 sun) {
  float up = max(dir.y, 0.0);
  float band = 0.45 * exp(-up * 6.0) + 0.55 * exp(-up * 1.9);
  vec3 c = mix(uSkyHigh, uSkyLow, band) + uVistaMist * exp(-up * 9.0);
#ifdef LAND_GLOW
  c = mix(uSkyHigh, uSkyLow, band);
  c = mix(c, uLandGlow, vGlowAt(dir, sun));
#endif
  float s = max(dot(dir, sun), 0.0);
#if VISTA == 7
  // (over the shadow theatre a cold moon behind thin cloud, whatever the hour's light is)
  vec3 moon = (dot(uSunGlow, vec3(0.45)) + dot(uSkyLow, vec3(0.6))) * vec3(0.55, 0.92, 1.12);
  c += moon * (0.9 * smoothstep(0.99945, 0.99965, s) + 0.55 * pow(s, 160.0) + 0.30 * pow(s, 22.0));
#else
  c += uSunGlow * (2.5 * pow(s, 1800.0) + 0.5 * pow(s, 120.0) + 0.1 * pow(s, 18.0));
#endif
#if VISTA == 1
  // over the sea the sun (or the moon) is a disc with an edge, about three degrees across, in a halo; it stands
  // in the sky's own pale light too, so it is there while the show's lights have its glow turned down
  c += (uSunGlow * 3.0 + uSkyLow * 1.3) * smoothstep(0.99962, 0.99974, s) + uSkyLow * (0.35 * pow(s, 400.0) + 0.12 * pow(s, 40.0));
#endif
  return c;
}

$SKY_CLOUDS_GLSL

// the sun (or the moon), where it glows on the surface behind the drummer, as far off as the sky; the wall and the band
// round the eye take the same one
vec3 vSun() { return normalize(vec3(0.0, (uSunAt.y - 1.0) / 20.0 + 0.03, -1.0)); }

// a silhouette [dist] m off in the mist, seen along [dir]
vec3 vShape(vec3 dir, float dist, float thick) {
  return mix(uVistaMist * 0.05, vHaze(dir, vSun(), dist, 260.0), vMisty(dist, thick));
}

// where along a ring the point [at] is, in metres from straight behind the drummer, and its angle from there
vec2 vRound(vec3 at, float r) {
  float ang = atan(at.x, -at.z);
  return vec2(ang * r, ang);
}"""

/**
 * `vLandLit`: the land's light on a solid thing, a stone of colour [albedo] at [world], its face looking along [n]. As on
 * the peaks (`Peaks`' `vPeakSun`): the light over the horizon behind the stage, as a place before the farthest things, so
 * each is lit on its side toward the middle and lies in the sky's cold shade on the other; [behind] how far behind the
 * stage that place lies, in shares of the thing's own distance. It goes into the haze, which
 * takes the horizon's colour from about [far] m on and hides all at some [thick] m. After [VISTA_GLSL].
 */
internal const val LAND_LIT_GLSL = """
vec3 vLandLit(vec3 world, vec3 n, vec3 albedo, float behind, float far, float thick) {
  float dist = length(world.xz);
  vec3 to = normalize(vec3(-world.x, 0.3 * dist, -behind * dist - world.z));
  float sun = smoothstep(0.15, 0.5, dot(n, to));
  vec3 shade = mix(uSkyLow, uSkyHigh, 0.5 + 0.5 * n.y) * 1.1 + uVistaMist * 0.35;
  // (the light stands behind the stage: what lies behind the audience gets little of it, as its sky does)
  float turned = mix(0.22, 1.0, smoothstep(-0.6, 0.7, -world.z / max(dist, 1.0)));
  vec3 light = albedo * mix(shade, (uLandGlow * 1.2 + uSunGlow * 0.3) * turned, sun);
  vec3 way = world - cameraPosition;
  float t = length(way);
  return mix(light, vHaze(way, vSun(), t, far), vMisty(t, thick));
}"""

/** The end of [VISTA_GLSL] (KLANG-00550): `vLand`, the switch to the land a program is made for (`VISTA`). */
internal val VISTA_SWITCH_GLSL = """
// a land drawn all round the theatre (every land), seen from [eye] along [dir]: its light,
// already times how much of the pixel it covers, and that cover ([cover]); where it covers nothing, the sky
// (every program is made for one land, `VISTA` its kind ([VistaLook.kind]), and holds only that land's code,
// KLANG-00515; the closed wall and the tour none; a land's things are its [FarLand]'s, the forest's trees [Woods]'s cards)
vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
#if VISTA == 1
  return vOceanLand(eye, dir, sun, cover);
#elif VISTA == 2
  return vPeaksLand(eye, dir, cover);
#elif VISTA == 3
  return vWoodsLand(eye, dir, sun, cover);
#elif VISTA == 4
  return vRuinsLand(eye, dir, sun, cover);
#elif VISTA == 5
  return vSpaceshipLand(eye, dir, cover);
#elif VISTA == 6
  return vDesertLand(eye, dir, cover);
#elif VISTA == 7
  return vShadowTheatreLand(eye, dir, cover);
#elif VISTA == 8
  return vGardenLand(eye, dir, cover);
#else
  cover = 0.0;
  return vec3(0.0);
#endif
}"""

/**
 * The shader's part (after [Fence]'s `SUN_GLOW`, whose sun it uses): `vistaOpen(world)`, how far the wall is open at a
 * place of the surface (0 to 1), and `vLand(eye, dir, sun, cover)`, the far scene's pass of the land its program is
 * made for (`VISTA`).
 *
 * Put together from its pieces (KLANG-00550): the common head, each land's own beside its land (`_vista_<land>.kt`),
 * the switch last; GLSL wants a function before its use, so a piece may use only what comes before it.
 */
internal val VISTA_GLSL = """$VISTA_COMMON_GLSL
$VISTA_PEAKS_GLSL
$VISTA_OCEAN_GLSL
$VISTA_WOODS_GLSL
$VISTA_SPACESHIP_GLSL
$VISTA_RUINS_GLSL
$VISTA_DESERT_GLSL
$VISTA_SHADOW_THEATRE_GLSL
$VISTA_GARDEN_GLSL
$VISTA_SWITCH_GLSL
"""
