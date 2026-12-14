/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.theatre.Sky
import io.peekandpoke.klang.viz.liveact.theatre.TheatreTiers
import io.peekandpoke.klang.viz.liveact.toFixed
import kotlin.math.PI
import kotlin.math.floor

// What lies behind the fence where the wall has opened ([VistaLook], KLANG-00509), as the surface behind draws it
// ([Fence]). Not a picture on the surface: for each point of it the eye's ray goes on through it, and the land is
// worked out where the ray meets it, layer by layer at its own distance (upright layers, as the far land of [Fence]
// has them, and for the sea its level water), so it moves against the fence as the camera moves, as a land far off
// does. Everything farther lies deeper in the mist; the sky above is the sky's own (SkyLight), so the surface's top
// edge does not show against it (over the open ground, where the sky is the night sky as made, it has no light of its
// own either); the sun is the one that glows behind the drummer.
//
// The wall opens ([vistaOpen]) from the top down in ragged patches, as mist thins; toward the surface's ends it stays.

/**
 * How far the plateau the theatre stands on reaches from the stage's middle, in metres (KLANG-00509, round 1): the
 * floor's edge with the wall and the abbey; the sea cuts it nearer (CLIFF_BEHIND), the forest, the peaks and space
 * end it at the surface behind the fence (floorEdge).
 */
internal const val PLATEAU = 90.0

/**
 * How far behind the fence's mesh the cliff falls away where the sea lies round the theatre, in metres (the
 * maintainer, 2026-12-14: "bring the cliff behind the fence closer to the fence"): its plateau is the disc of
 * [PLATEAU] cut by a circle this much wider than the fence's curve round the same middle, so behind the fence the
 * cliff runs along it, and beside and behind the stands the plateau reaches as far as ever (`vPastFloor`, Stage's
 * floor). The peaks had it too, till the same day: "get rid of this fuzzy cliff line" (a plain with hills now).
 */
internal const val CLIFF_BEHIND = 20.0

/** How far round from straight behind the stage the peaks give way to the far view, in radians (vPeaksLand). */
private const val PEAKS_OPEN = 0.45

/**
 * The peaks' valleys (vPeaksGround): how far past the surface behind the fence the land stays level with the theatre,
 * over how far it falls from there, and how deep, in metres (the maintainer, 2026-12-14: "way below where the stage is").
 */
private const val PEAKS_LEVEL = 40.0
private const val PEAKS_FALL = 450.0
private const val PEAKS_DROP = 140.0

/**
 * How steep the sea's big swell is (vWater): the slope of its long rollers (the maintainer, 2026-12-14: "the waves can
 * still be much bigger"); and how bright the foam on their crests.
 */
private const val WAVES = 0.45
private const val FOAM = 0.6

/** The circle that cuts the sea's plateau behind the fence ([CLIFF_BEHIND]): its radius. */
internal const val CLIFF_R = Fence.CURVE + CLIFF_BEHIND

/** The radius of the dark surface behind the fence's mesh, in metres (Fence's back), round the fence's middle. */
internal const val BACK_R = Fence.CURVE + Fence.MESH_Z - Fence.BACK_Z

/**
 * Where the theatre's own floor ends (KLANG-00517: a land never lights the theatre), for the floor disc (Stage) and
 * the painted floor beyond it alike, so the two meet without a step. `vPastFloor(at, edge)`: how far a point at x, z
 * (in metres) lies past that edge, below zero on the theatre's floor; [edge] which edge: 0 the plateau's (a disc of
 * [PLATEAU]), 1 the sea's cliff (that disc cut [CLIFF_BEHIND] behind the fence), 2 the forest's, the peaks' and
 * space's, the dark surface behind the fence ([BACK_R]: their floor runs on from there, the maintainer, 2026-12-14:
 * "a gradient for the floor into the woods", and for the peaks "from the black before the fence into the peaks
 * land"; in space the sun's rays run out from there).
 */
internal val FLOOR_EDGE_GLSL = """
float vPastFloor(vec2 at, float edge) {
  float plateau = length(at) - ${PLATEAU.toFixed(1)};
  float fence = length(at - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)}));
  return edge < 0.5 ? plateau : (edge < 1.5 ? max(plateau, fence - ${CLIFF_R.toFixed(1)}) : fence - ${BACK_R.toFixed(1)});
}"""

/** Which edge of the theatre's floor ([FLOOR_EDGE_GLSL]) goes with the land [look] while it is open. */
internal fun floorEdge(look: VistaLook): Double = when (look) {
    VistaLook.Sea -> 1.0
    VistaLook.Peaks, VistaLook.Forest, VistaLook.Space -> 2.0
    VistaLook.Wall, VistaLook.Abbey, VistaLook.Tour -> 0.0
}

/**
 * The dome over the theatre afloat in space ([VistaLook.Space]): its radius round the stage's middle, in metres (wide
 * enough that every camera stands inside it); how many ribs rise from its rim; each rib's half width, in metres; how
 * high up they end, in a ring, as an angle over the horizon from the middle (radians: the crown above stays open, the
 * sky always seen); and how bright the deck inside it is (its blue a little more).
 */
internal const val DOME = 150.0
internal const val RIBS = 16.0
internal const val RIB = 1.4
internal const val CROWN = 1.05
internal const val SPACE_DECK = 0.012

/** How high space's dome is, as a share of its radius [DOME] (the maintainer, 2026-12-14: "maybe 75%"). */
internal const val DOME_HIGH = 0.75

/**
 * The sun's rays on space's deck, behind the stage (the maintainer, 2026-12-14): each line's half width, in metres, and
 * how bright it is, in the crowd's warm light.
 */
internal const val SUN_RAY = 0.35
internal const val SUN_LIGHT = 0.9

/** The planet in space ([VistaLook.Space]): how large it looks, its radius as an angle (radians). */
internal const val PLANET = 0.10

/** How often a shooting star may cross space ([VistaLook.Space]): one span in two of so many seconds has one. */
internal const val METEOR = 9.0

/**
 * The shader's part (after [Fence]'s `SUN_GLOW`, whose sun it uses): `vistaOpen(world)`, how far the wall is open at a
 * place of the surface (0 to 1), and `vista(world)`, the light of the land seen through it there.
 */
internal val VISTA_GLSL = """
uniform float uVista, uOpen, uVistaTime;
uniform vec3 uVistaMist, uSkyLow, uSkyHigh;
$TOOLBOX_GLSL
// the eyes in the dead wood, a pair each: how far round, how high, how far off, how open (WoodEyes)
uniform vec4 uWoodEyes[${WoodEyes.PAIRS}];

float vHash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float vNoise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(mix(vHash(i), vHash(i + vec2(1.0, 0.0)), f.x), mix(vHash(i + vec2(0.0, 1.0)), vHash(i + vec2(1.0, 1.0)), f.x), f.y);
}
float vFbm(vec2 p) { return 0.55 * vNoise(p) + 0.3 * vNoise(p * 2.1 + 3.1) + 0.15 * vNoise(p * 4.3 + 7.7); }

float vistaOpen(vec3 world) {
  if (uOpen <= 0.0 || uVista < 0.5) {
    return 0.0;
  }
  float n = 0.55 * vFbm(world.xy * 0.18) + 0.45 * (1.0 - clamp(world.y / 18.0, 0.0, 1.0));
  float u = uOpen * 1.25 - 0.1;
  // open across the fence's whole width (to 23 m until 2026-12-11, the shapes beside the stage then stood there)
  float ends = (uVista < 3.5 || uVista > 4.5) ? 1.0 : 1.0 - smoothstep(27.0, 30.0, abs(world.x));
  return smoothstep(n - 0.12, n + 0.12, u) * ends;
}

// where the ray from the eye through [world] meets an upright layer [dist] m behind the surface
vec2 vAt(vec3 world, vec3 dir, float dist) { return world.xy + dir.xy * (dist / -dir.z); }

// how much of the pixel a shape covers whose edge is [d] (inside where d < 0)
float vCover(float d) { return clamp(0.5 - d / (fwidth(d) + 1e-4), 0.0, 1.0); }

// how deep in the mist a thing [dist] m off lies, for mist that hides all at some [thick] metres
float vMisty(float dist, float thick) { return 1.0 - exp(-dist / thick); }
${FLOOR_EDGE_GLSL}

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
// fence)
vec3 vFloorBeyond(float t, vec2 at, vec3 ground, float thick, float edge) {
  return mix(vTheatreFloor(t), ground, vMisty(max(vPastFloor(at, edge), 0.0), thick));
}

// the sky in the direction [dir]: the sky's own colours, the mist's glow low over the horizon, the sun
vec3 vSky(vec3 dir, vec3 sun) {
  float up = max(dir.y, 0.0);
  float band = 0.45 * exp(-up * 6.0) + 0.55 * exp(-up * 1.9);
  vec3 c = mix(uSkyHigh, uSkyLow, band) + uVistaMist * exp(-up * 9.0);
  float s = max(dot(dir, sun), 0.0);
  c += uSunGlow * (2.5 * pow(s, 1800.0) + 0.5 * pow(s, 120.0) + 0.1 * pow(s, 18.0));
  return c;
}

// a silhouette of [dist] m off in the mist, its edge caught by the light where [rim] says
vec3 vShape(float dist, float thick, float rim) {
  vec3 dark = uVistaMist * 0.05 + uSunGlow * 0.04 * rim;
  return mix(dark, uVistaMist * 0.95, vMisty(dist, thick));
}

// where the ray from [eye] along [dir] leaves a ring of radius [r] round the stage's middle; where it never meets the
// ring (straight up or down), far above or below it
vec3 vRing(vec3 eye, vec3 dir, float r) {
  vec2 o = eye.xz;
  vec2 d = dir.xz;
  float a = dot(d, d);
  float b = dot(o, d);
  float disc = b * b - a * (dot(o, o) - r * r);
  // (a point off the middle even where the ring is missed: its direction round the ring is normalised)
  vec3 missed = vec3(eye.x + dir.x + 1e-3, dir.y < 0.0 ? -1e4 : 1e4, eye.z + dir.z);
  if (a < 1e-6 || disc < 0.0) {
    return missed;
  }
  float t = (-b + sqrt(disc)) / a;
  if (t <= 0.0) {
    return missed;
  }
  return eye + dir * t;
}

// a ridge of mountains round the theatre: its height where a ring is met at [xz], peaked; the noise runs round a
// circle, so the ring has no seam
float vRidge(vec2 xz, float seed) {
  vec2 q = normalize(xz) / 0.35 + vec2(seed, seed * 0.37);
  float r = 1.0 - abs(2.0 * vNoise(q) - 1.0);
  float r2 = 1.0 - abs(2.0 * vNoise(q * 2.3 + 5.0) - 1.0);
  return r * r * 0.75 + r2 * r2 * 0.25;
}

// how far a look from [eye] along [dir] goes, level, before it leaves the circle of [r] m round [c]; 1e9 where it
// never does
float vRingExit(vec3 eye, vec3 dir, float r, vec2 c) {
  vec2 o = eye.xz - c;
  vec2 d = dir.xz;
  float a = dot(d, d);
  float b = dot(o, d);
  float disc = b * b - a * (dot(o, o) - r * r);
  float t = (-b + sqrt(max(disc, 0.0))) / max(a, 1e-6);
  return (a < 1e-6 || disc < 0.0 || t <= 0.0) ? 1e9 : t;
}

// the sea's plateau seen from [eye] along [dir], as far as its edge (cut behind the fence, CLIFF_BEHIND): its floor
// running out level to the edge, and along the edge low lumps of rock, their tops catching the light, [lumpy] tall;
// how much of the pixel it covers ([k]). Its cliff is never seen from on it: a look past the edge below the floor's
// level has met the floor before (the maintainer, 2026-12-12: from the total the cliff "still looks like a small hill
// or wall")
vec3 vRim(vec3 eye, vec3 dir, float lumpy, out float k) {
  // the edge where the look leaves the plateau: the disc of PLATEAU m, cut behind the fence (CLIFF_BEHIND)
  float out_ = min(vRingExit(eye, dir, ${PLATEAU.toFixed(1)}, vec2(0.0)),
    vRingExit(eye, dir, ${CLIFF_R.toFixed(1)}, vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)})));
  vec3 missed = vec3(eye.x + dir.x + 1e-3, dir.y < 0.0 ? -1e4 : 1e4, eye.z + dir.z);
  vec3 rim = out_ < 1e8 ? eye + dir * out_ : missed;
  vec2 round_ = normalize(rim.xz);
  // low, so the edge does not stand before the land (the maintainer, 2026-12-12: "too high ... should be flatter. The
  // stony edge is nice though"): the small stony detail kept, the large lumps cut down
  float lumps = lumpy * (0.2 + 1.0 * pow(vNoise(round_ * 40.0 + 3.0), 2.0) + 0.5 * vNoise(round_ * 140.0 + 9.0));
  float onRim = rim.y - lumps;
  k = vCover(onRim);
  // the plateau's stones along its edge, the tops catching the light
  vec3 rock = uVistaMist * 0.22 + uSunGlow * 0.12 * exp(-max(-onRim, 0.0) * 1.2);
  if (rim.y < 0.0) {
    // the floor, where the look meets it: the theatre's own, as the floor before the fence has it (vTheatreFloor)
    rock = vTheatreFloor(-eye.y / min(dir.y, -1e-4));
  }
  return rock;
}

// the sun (or the moon), where it glows on the surface behind the drummer, as far off as the sky; the wall and the band
// round the eye take the same one
vec3 vSun() { return normalize(vec3(0.0, (uSunAt.y - 1.0) / 20.0 + 0.03, -1.0)); }

// where along a ring the point [at] is, in metres from straight behind the drummer, and its angle from there
vec2 vRound(vec3 at, float r) {
  float ang = atan(at.x, -at.z);
  return vec2(ang * r, ang);
}

// how high the peaks' land lies at [xz]: level with the theatre up to a step past the fence, then falling away into
// valleys far below it (the maintainer, 2026-12-14: "there should be valleys. The surface of the peaks can go way
// below where the stage is"), deeper here and shallower there
float vPeaksGround(vec2 xz) {
  float past = length(xz - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)})) - ${BACK_R.toFixed(1)};
  float fall = smoothstep(${PEAKS_LEVEL.toFixed(1)}, ${(PEAKS_LEVEL + PEAKS_FALL).toFixed(1)}, past);
  return -${PEAKS_DROP.toFixed(1)} * fall * (0.6 + 0.8 * vNoise(xz * 0.003));
}

// 2: the land all round the theatre, level at first, then falling into valleys; gentle hills from just behind the
// fence and ridge behind ridge of mountains beyond them, none straight behind the stage, where the view goes to the
// horizon; seen from [eye] along [dir]: the land's light, already times how much of the pixel it covers, and that
// cover ([cover]); where it covers nothing, the sky
vec3 vPeaksLand(vec3 eye, vec3 dir, out float cover) {
  // the land the theatre stands on, no cliff (the maintainer, 2026-12-14: "get rid of this fuzzy cliff line"): its
  // floor out of the theatre's dark behind the fence into the land's own ("some kind of color gradient from the black
  // before the fence into the peaks land"), then down into the valleys, where the mist lies. Where the look meets it:
  // stepped out ever wider, then found between the last step above it and the first below
  // (an eye below the land, as the mirror floor's is, sees no land: it looks up through it)
  float ground = 1e9;
  float t0 = 0.0;
  float t1 = 2.0;
  float hEye = eye.y - vPeaksGround(eye.xz);
  for (int i = 0; i < 40; i++) {
    if (hEye <= 0.0) {
      break;
    }
    vec3 p = eye + dir * t1;
    if (p.y < vPeaksGround(p.xz)) {
      // halved a few times, so a look that only grazes a brow finds it where its neighbours do
      for (int j = 0; j < 5; j++) {
        float mid = 0.5 * (t0 + t1);
        vec3 m = eye + dir * mid;
        if (m.y < vPeaksGround(m.xz)) {
          t1 = mid;
        } else {
          t0 = mid;
        }
      }
      vec3 p0 = eye + dir * t0;
      vec3 p1 = eye + dir * t1;
      float h0 = p0.y - vPeaksGround(p0.xz);
      float h1 = p1.y - vPeaksGround(p1.xz);
      ground = mix(t0, t1, clamp(h0 / max(h0 - h1, 1e-4), 0.0, 1.0));
      break;
    }
    t0 = t1;
    t1 *= 1.27;
  }
  vec3 land = vec3(0.0);
  float a = 0.0;
  if (ground < 1e8) {
    vec3 on = eye + dir * ground;
    vec3 plain = uVistaMist * 0.22 * (0.85 + 0.3 * vNoise(on.xz * 0.05));
    // the valleys' mist, the deeper the thicker, and the distance's
    plain = mix(plain, uVistaMist * 0.8, 0.75 * smoothstep(0.0, -${PEAKS_DROP.toFixed(1)}, on.y));
    plain = mix(plain, uVistaMist * 0.95, vMisty(ground, 1200.0));
    land = vFloorBeyond(ground, on.xz, plain, 40.0, 2.0);
    a = 1.0;
  }
  // ridge behind ridge as far as the eye can see (the maintainer, 2026-12-12: the far ones blocked the horizon),
  // each farther one lower to the eye and paler, their feet in the valleys; and before them, from just behind the
  // fence, gentle hills ("behind the fence the landscape has to already gentle start to be hills"). Each only where
  // the look meets it before it meets the ground
  for (int i = 7; i >= 0; i--) {
    bool hill = i < 2;
    float dist = hill ? 45.0 * pow(2.0, float(i)) : 150.0 * pow(2.0, float(i - 2));
    vec3 at = vRing(eye, dir, dist);
    float slope = hill ? 0.05 : 0.11 * pow(0.72, float(i - 2));
    float high = dist * slope * (1.3 * vRidge(at.xz, float(i) * 7.3) - 0.3);
    float base = vPeaksGround(at.xz);
    // straight behind the stage no mountains, so the view goes on to the horizon; left and right they stand as ever,
    // and the hills are small everywhere (the maintainer, 2026-12-14: "not have mountains directly in the middle ...
    // mountains left and right and also small ones, while we still have a far view in the middle"); between the
    // peaks the ridge dips down to the valley's floor
    float side = abs(atan(at.x, -at.z));
    high = hill ? base + max(high, 0.0) : mix(base, high, smoothstep(${(PEAKS_OPEN * 0.4).toFixed(3)}, ${PEAKS_OPEN.toFixed(2)}, side));
    float above = at.y - max(high, base);
    // before the ground, softly over a pixel's depth, so a hill's foot meets the land without a hard line; bounded,
    // so where a look beside it met no ground at all its pixel stays whole
    float near = clamp(ground - length(at - eye), -0.05 * dist, 0.05 * dist);
    float k = vCover(above) * clamp(near / (fwidth(near) + 1e-3) + 0.5, 0.0, 1.0);
    vec3 shape = vShape(dist, 1500.0, exp(-max(-above, 0.0) * 30.0 / dist));
    // the cloud lying in the valley at the ridge's foot
    shape = mix(shape, uVistaMist * 0.8, hill ? 0.0 : (1.0 - smoothstep(base, base + dist * 0.05, at.y)) * 0.6);
    land = land * (1.0 - k) + shape * k;
    a = a * (1.0 - k) + k;
  }
  cover = a;
  return land;
}


// 1: the sea all round the plateau, far below its cliff: open water to a flat horizon, the moon's path on it behind the
// drummer, a ring of tall stacks, low skerries farther out, a lighthouse far off to the left
const float SEA = -9.0;

vec3 vWater(vec3 eye, vec3 dir, vec3 sun, out float t) {
  t = (SEA - eye.y) / dir.y;
  vec2 at = eye.xz + dir.xz * t;
  // the swell, calmer to the eye the farther it lies; big long waves rolling in under the smaller ones (the
  // maintainer, 2026-12-14: "show bigger waves")
  float calm = exp(-t / 520.0);
  // the big swell: long rollers coming in from behind, their crests a line across the sea
  float roll = at.y * 0.018 + at.x * 0.006 + uVistaTime * 0.28 + 0.8 * sin(at.x * 0.011);
  vec2 slope = calm * (${WAVES.toFixed(2)} * vec2(0.3 * cos(roll), cos(roll))
    + 0.10 * vec2(sin(at.x * 0.07 + uVistaTime * 0.5), sin(at.y * 0.11 - uVistaTime * 0.4))
    + 0.05 * vec2(sin(at.x * 0.31 + at.y * 0.2 + uVistaTime * 1.1), sin(at.y * 0.37 - at.x * 0.13 + uVistaTime * 0.9)));
  vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));
  vec3 r = reflect(dir, n);
  r.y = abs(r.y);
  float fresnel = 0.04 + 0.96 * pow(1.0 - max(-dot(dir, n), 0.0), 5.0);
  vec3 water = uVistaMist * 0.05 + vSky(r, sun) * fresnel;
  // foam breaking along the rollers' crests, torn by a noise, fading with the swell into the distance
  float crest = smoothstep(0.75, 0.98, sin(roll)) * smoothstep(0.35, 0.75, vNoise(at * vec2(0.05, 0.2) + uVistaTime * 0.1));
  water += (uVistaMist * 0.6 + uSunGlow * 0.15) * crest * calm * ${FOAM.toFixed(2)};
  // the moon's path: a glitter of small waves under it
  float glint = pow(max(dot(r, sun), 0.0), 220.0) * (0.6 + 0.8 * vNoise(at * vec2(0.6, 0.15) + uVistaTime * 0.7));
  water += uSunGlow * glint * 3.0;
  water = mix(water, uVistaMist * 0.9, vMisty(t, 900.0));
  // a mist lying on the water toward the horizon
  return water + uVistaMist * 0.35 * exp(-abs(dir.y) * 60.0);
}

// a ring of [r] m of stacks standing in the sea, one in a cell of [cellM] m now and then (more often in front), from
// [low] to [high] m tall: their light, and how much of the pixel they cover ([k])
vec3 vStacks(vec3 eye, vec3 dir, float r, float cellM, float low, float high, float seed, out float k) {
  vec3 at = vRing(eye, dir, r);
  float ang = atan(at.x, -at.z);
  // a whole number of cells round the ring, so it closes without a seam behind the audience
  float n = floor(6.2831853 * r / cellM);
  float step_ = 6.2831853 / n;
  float base = floor(ang / step_);
  // the nearest stack of the cell and its neighbours, so the distance runs on smoothly across a cell's edge
  float d = 1e4;
  float top = SEA;
  for (int j = -1; j <= 1; j++) {
    float cell = base + float(j);
    float id = mod(cell, n);
    float middle = (id + 0.5) * step_;
    middle = middle > 3.1415927 ? middle - 6.2831853 : middle;
    float there = step(mix(0.45, 0.8, smoothstep(0.5, 2.2, abs(middle))), vHash(vec2(id, seed)));
    float mid = (cell + 0.3 + 0.4 * vHash(vec2(id, seed + 1.0))) * step_;
    float tall = low + (high - low) * vHash(vec2(id, seed + 2.0));
    float wide = cellM * (0.1 + 0.12 * vHash(vec2(id, seed + 3.0)));
    float up = clamp((at.y - SEA) / tall, 0.0, 1.0);
    // the top's notches from noise round the circle: no seam
    float itsTop = SEA + tall - 2.0 * vNoise(at.xz * 0.7 + seed);
    float itsD = max(abs(ang - mid) * r - wide * (1.0 - 0.35 * up), at.y - itsTop) + (1.0 - there) * 1e3;
    if (itsD < d) {
      d = itsD;
      top = itsTop;
    }
  }
  k = vCover(d) * step(SEA - 0.5, at.y);
  return vShape(r, 900.0, 0.4 * exp(-max(top - at.y, 0.0) * 0.4));
}

// the two giant rocks, [FELSEN_R] m out, some 35 degrees to either side of straight behind the drummer: broad humps
// [FELSEN_HIGH] m high, steep toward the view, their outline broken by noise round the circle; how much of the pixel
// they cover ([k])
const float FELSEN_R = 220.0;
const float FELSEN_HIGH = 55.0;

vec3 vFelsen(vec3 eye, vec3 dir, out float k) {
  vec3 at = vRing(eye, dir, FELSEN_R);
  float ang = atan(at.x, -at.z);
  // across the rock, -1 to 1: its inner flank (toward the view) steeper than its outer
  float side = sign(ang);
  float across = (abs(ang) - 0.62) / 0.3;
  float shape = 1.0 - pow(abs(across), across < 0.0 ? 1.4 : 2.6);
  // each its own height, the outline sinking below the sea past its ends (no edge to cut)
  float top = SEA + FELSEN_HIGH * (0.55 + 0.45 * vNoise(vec2(side * 3.0, 1.0))) * shape;
  top += 5.0 * vFbm(at.xz * 0.05) - 2.5;
  float d = at.y - top;
  k = vCover(d) * step(SEA - 0.5, at.y);
  return vShape(FELSEN_R, 900.0, 0.35 * exp(-max(top - at.y, 0.0) * 0.3));
}

vec3 vSeaLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  vec3 land = vec3(0.0);
  float a = 0.0;
  if (dir.y < -0.0005) {
    float t;
    land = vWater(eye, dir, sun, t);
    a = 1.0;
  }
  // the lighthouse (before the stacks, which hide it where one stands before it): a point far off to the left on the
  // horizon, its light sweeping round once in eight seconds
  vec3 toward = normalize(vec3(-0.78, 0.004, -0.62));
  float beam = pow(max(dot(dir, toward), 0.0), 60000.0) * (0.25 + 0.75 * pow(max(sin(uVistaTime * 0.785), 0.0), 6.0));
  land += vec3(1.0, 0.9, 0.7) * beam * 2.5;
  a = max(a, min(beam, 1.0));
  float k;
  vec3 c = vStacks(eye, dir, 320.0, 40.0, 3.0, 8.0, 11.0, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  // two giant rocks rising out of the sea to either side of the view, framing it (the maintainer, 2026-12-12: "the
  // ocean framed by two hills ... giant rocks that stick out of the ocean")
  c = vFelsen(eye, dir, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  c = vStacks(eye, dir, 160.0, 26.0, 14.0, 34.0, 3.0, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  // the plateau to its edge, the sea far below it
  c = vRim(eye, dir, 0.3, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  cover = a;
  return land;
}

// 3: the forest all round, a dead wood on flat ground (the maintainer, 2026-12-12: no cliff, "a flat surface where
// the trees stand on far into the distance ... fainter and fainter ... undurchdringlich"): the plateau runs on level
// into it, rank behind rank of bare stems from just behind the fence, each paler, until only the fog is left; their
// tops broken off under an open sky; light falling in shafts behind the drummer, eyes low on the right
vec3 vFog() { return uVistaMist * vec3(0.75, 1.0, 1.08); }

// what everything in the wood fades into the farther it lies, looking along [dir]: the sky's own colour at the horizon
// that way, so far off the ground, the last stems and the sky are one tone, and the wood has no end (the maintainer,
// 2026-12-12: "the forest floor has to fade into grey like the trees do ... the horizon line almost merges between
// ground and sky")
vec3 vWoodFar(vec3 dir, vec3 sun) {
  vec2 flat_ = dir.xz / max(length(dir.xz), 1e-4);
  // the wood's sky is the sky all round the stadium (PlaceBand draws it there), so behind the audience too the wood
  // fades into it (the maintainer, 2026-12-12: "The vista should be all around the stadium, so the background color
  // (sky) should be the same")
  return vSky(vec3(flat_.x, 0.0, flat_.y), sun);
}

// how thick the wood's mist is, in metres: what lies this far off is two thirds gone
const float WOOD_MIST = 90.0;

// the wood's ground at [at], [t] m along the eye's ray, at the stage's level: out of the theatre's dark at the fence's foot
// into [far_], the far mist the trees fade into too, over half the wood's mist (vFloorBeyond)
vec3 vWoodGround(float t, vec2 at, vec3 far_) {
  return vFloorBeyond(t, at, far_, WOOD_MIST * 0.5, 2.0);
}

// one dead stem of the wood ([Wood]'s cards), the [id]th of its rank [i] at [r] m round the stage's middle: at [x] m
// across from its foot and [y] m up its card, [world] that point; its light times how much of the pixel it covers, and
// that cover. Tall, their tops out of every camera's sight, so only the stems are seen, as standing before a forest
// (the maintainer, 2026-12-12: "much taller ... and a bit denser ... you only see the stems not the crowns ... some
// more branches, not a lot, some")
vec4 vStem(vec3 world, float x, float y, float px, float id, float i, float r) {
  float flare = 1.0 + 0.6 * exp(-max(y, 0.0) * 0.8);
  float wide = 0.2 + 0.4 * vHash(vec2(id, i + 3.0));
  float lean = (vHash(vec2(id, i + 6.0)) - 0.5) * 0.06;
  // thinning a little as it rises, out of sight above
  float d = abs(x - lean * y) - wide * flare * (1.0 - 0.3 * smoothstep(0.0, 60.0, y));
  // up to three bare branches, each to one side, reaching up and out, the higher ones shorter
  for (int b = 0; b < 3; b++) {
    float fb = float(b);
    float side = vHash(vec2(id, i + 20.0 + fb)) < 0.5 ? -1.0 : 1.0;
    float from = 4.0 + fb * 6.0 + 4.0 * vHash(vec2(id, i + 30.0 + fb));
    float reach = (x - lean * y) * side;
    // each branch its own: how steeply it rises (from some 20 to 55 degrees), how long, how thick (the maintainer,
    // 2026-12-12: "individual for each tree ... slight differences in angles")
    float rise = 0.35 + 1.05 * vHash(vec2(id, i + 50.0 + fb));
    float long_ = (2.6 - fb * 0.5) * (0.6 + 0.7 * vHash(vec2(id, i + 60.0 + fb)));
    float thick = 0.05 + 0.05 * vHash(vec2(id, i + 70.0 + fb));
    float bough = abs(y - from - reach * rise) / sqrt(1.0 + rise * rise) - thick * (1.0 - 0.6 * reach / long_);
    bough = max(bough, max(-reach, reach - long_)) + step(vHash(vec2(id, i + 40.0 + fb)), 0.55) * 1e3;
    d = min(d, bough);
  }
  float round_ = atan(world.x, -world.z) * r;
  // standing on the ground: nothing below it; and gone into the sky above some 8 to 30 m, each stretch of the rank at
  // a height of its own, so the sky stays open over the wood in the total (the maintainer, 2026-12-12: "fade them out
  // toward the top"; the boundary: "in the total the sky should always be visible")
  float fadeAt = 8.0 + 8.0 * vNoise(vec2(round_ * 0.08, i * 5.0));
  // softened by the pixel's size up the card ([px]), which runs on smoothly
  float k = clamp(0.5 - d / (px + 1e-4), 0.0, 1.0) * step(0.0, y) * (1.0 - smoothstep(fadeAt, fadeAt + 8.0 + 0.04 * r, y));
  // most of a card is empty: its colour only where it covers anything
  if (k <= 0.0) {
    return vec4(0.0);
  }
  vec3 dir = normalize(world - cameraPosition);
  vec3 far_ = vWoodFar(dir, vSun());
  vec3 c = mix(uVistaMist * 0.05, far_, vMisty(r, WOOD_MIST));
  // their feet go into the ground they stand on, its colour at their distance, not the far mist's (the maintainer,
  // 2026-12-12: the bright feet "should fade better into the ground"), the ground's mist counted from the eye as the
  // ground's own is; over their lowest few metres only (over 9 m they got "too faint too fast on their lower end"),
  // and fully, so no foot ends in an edge; how high it reaches changes along the wood, so the feet do not end on one
  // straight line ("These need to either fully fade to the ground color and need to be round")
  float footHigh = 2.5 + 3.5 * vNoise(vec2(round_ * 0.6, i * 3.0 + 11.0));
  c = mix(c, vWoodGround(length(world.xz - cameraPosition.xz), world.xz, far_), smoothstep(footHigh, 0.0, y));
  return vec4(c * k, k);
}

// one conifer [h] m tall, the one with the numbers [id], at [x] m across from its foot and [y] m up: how far outside
// it the point is (below 0 inside). The painter's conifer (Around's `conifer`), each its own: a slender spruce with
// drooping tiers, a broader fir with level ones, or an old one, sparse, a tier gone here and there, its top often
// broken off; its tiers, their reach to either side, its lean and its bare foot its own
float vFir(float x, float y, float h, vec2 id, float cell) {
  float kind = vHash(id);
  float spruce = step(kind, 0.5);
  float old = step(0.75, kind);
  float fir = 1.0 - spruce - old;
  float slender = spruce * mix(0.28, 0.36, vHash(id + 1.3)) + fir * mix(0.38, 0.48, vHash(id + 1.3))
    + old * mix(0.3, 0.42, vHash(id + 1.3));
  float wide = h * slender;
  float tiers = old > 0.5 ? 5.0 + floor(4.0 * vHash(id + 2.1)) : 7.0 + floor(5.0 * vHash(id + 2.1));
  float droop = spruce * mix(0.25, 0.6, vHash(id + 3.7)) + fir * mix(-0.1, 0.15, vHash(id + 3.7))
    + old * mix(0.3, 0.7, vHash(id + 3.7));
  // symmetric by tendency, as the painter's: a slight lean, each tier nearly the same to either side
  float tilt = (vHash(id + 4.9) - 0.5) * 0.03;
  float foot = old > 0.5 ? mix(0.12, 0.25, vHash(id + 5.3)) : mix(0.04, 0.14, vHash(id + 5.3));
  float broken = old * step(0.4, vHash(id + 6.1));
  float xs = x - tilt * y;
  float ax = abs(xs);
  float from = h * foot;
  float to = h * (1.0 - 0.12 * broken);
  // the trunk ends where the crown does: a broken top's bare trunk above it read from afar as a pole, "fat lines" and
  // not trees (the maintainer, 2026-12-12)
  float d = max(ax - wide * 0.06 * (1.0 - 0.6 * clamp(y / h, 0.0, 1.0)), max(y - to, -y));
  float tall = (to - from) / tiers;
  float t0 = floor((y - from) / tall);
  float side = xs < 0.0 ? 0.0 : 1.0;
  // this tier, the one below (whose top reaches up into it) and the one above (which hangs down into it)
  for (int k = -1; k <= 1; k++) {
    float t = t0 + float(k);

    if (t < 0.0 || t >= tiers) {
      continue;
    }

    vec2 tid = id + vec2(t * 7.1, side * 3.3);
    // a tier gone loses both sides, as the painter's conifer does: one side only left a seam down the trunk
    float gone = old * step(vHash(id + vec2(t * 7.1, 0.7)), 0.25) * step(0.5, t);
    float below = from + t * tall;
    float f = 1.0 - t / tiers;
    float short_ = 1.0 - old * 0.5 * step(vHash(tid + 1.9), 0.15);
    vec2 tier = id + vec2(t * 7.1, 0.0);
    // its reach kept within its cell's neighbours, so no tree is cut off at a cell's edge
    float reach = wide * 0.5 * pow(f, 0.85) * mix(0.85, 1.1, vHash(tier + 1.1)) * mix(0.95, 1.05, vHash(tid + 1.1)) * short_;
    reach = min(reach, cell * 0.75);
    // the lower tiers hang the most, those near the top reach out almost level
    float hang = droop * tall * mix(0.8, 1.2, vHash(tier + 2.3)) * mix(0.95, 1.05, vHash(tid + 2.3)) * (0.2 + 0.8 * f);
    float out_ = ax / max(reach, 1e-3);
    float tipY = below + tall * 0.15 - hang;
    // above its upper edge (from its tip up to the trunk), below its underside (from the trunk down to its tip),
    // past its tip
    float upper = y - (tipY + (below + tall * 1.35 - tipY) * (1.0 - out_));
    float lower = (below - hang * out_) - y;
    d = min(d, max(max(upper, lower), ax - reach) + gone * 1e3);
  }
  return d;
}

// one conifer of the wood ([Wood]'s cards), the [id]th of its rank [i] at [r] m, [h] m tall, in a cell [cell] m wide:
// at [x] m across from its foot and [y] m up its card, [world] that point; its light times how much of the pixel it
// covers, and that cover. The maintainer, 2026-12-12, from the stage toward the audience: "it would be fine to see
// full trees ... the conifers ... in different rows and some taller behind the first row ... fake depth ... trees
// further away and fading into grey"
vec4 vFirCard(vec3 world, float x, float y, float px, float id, float i, float r, float h, float cell) {
  float d = vFir(x, y, h, vec2(id, i * 13.0 + 100.0), cell);
  // the edge's softness from the pixel's size up the card ([px]), which runs on smoothly
  float k = clamp(0.5 - d / (px + 1e-4), 0.0, 1.0);
  if (k <= 0.0) {
    return vec4(0.0);
  }
  // its own tone: as if it stood a little nearer or farther than its rank
  float tone = vHash(vec2(id, i + 97.0));
  vec3 dir = normalize(world - cameraPosition);
  // a gentler mist than the stems': each rank a clear step paler than the one before it, fading into the sky right
  // behind it, not the horizon's brighter one: the far ranks melt into the sky over them instead of standing lighter
  vec3 c = mix(uVistaMist * 0.05, vSky(dir, vSun()), vMisty(r * (0.8 + 0.4 * tone), 480.0));
  // the foot into the ground it stands on
  c = mix(c, vWoodGround(length(world.xz - cameraPosition.xz), world.xz, vWoodFar(dir, vSun())), smoothstep(6.0, 0.0, y));
  return vec4(c * k, k);
}

// the wood's own pass draws only its ground, level with the stage, all the way into the fog; the trees, the light
// falling through them and the eyes between them are [Wood]'s, drawn over it far to near (KLANG-00516, step 2)
vec3 vForestLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    return vWoodGround(t, eye.xz + dir.xz * t, vWoodFar(dir, sun));
  }
  return vec3(0.0);
}

// 5: space all round, seen through the glass of a dome: a nebula of magenta and deep blue, stars, a white dwarf where
// the moon would be, a ringed planet low on the left, now and then a shooting star; the dome's dark ribs with cool
// running lights rise from its rim and end in a ring of light short of the top, the crown open (the sky always seen, no
// roof); inside it a dark deck, a ring of lights at the plateau's edge (VistaLook.Space)
// the gas, made once into the toolbox's picture (NEBULA_GLSL); the noise for the stars' random numbers
$NOISE3_GLSL

// a layer of stars: one at most in each cell of a grid [k] cells to the radian, [share] of the cells without one;
// each a soft point a pixel or two wide, of its own brightness and colour (most white, some warm, some blue),
// twinkling a little
vec3 vStarLayer(vec3 dir, float k, float share) {
  vec3 p = dir * k;
  vec3 cell = floor(p);
  float h = vHash3(cell);
  if (h < share) {
    return vec3(0.0);
  }
  // at least 0.3 of a cell from its edges, where a star of the widest is under 1 percent of its peak: none is cut
  vec3 at = vec3(vHash3(cell + 1.3), vHash3(cell + 2.7), vHash3(cell + 4.1)) * 0.4 + 0.3;
  float d = length(fract(p) - at) / k;
  float b = 0.25 + 0.75 * vHash3(cell + 8.9);
  // as wide as a star of the coarse layer at most, narrower in a finer one
  float wide = 2.2e-6 * min(1.0, (90.0 / k) * (90.0 / k));
  float hue = vHash3(cell + 5.5);
  vec3 tint = hue < 0.15 ? vec3(1.0, 0.78, 0.55) : (hue > 0.85 ? vec3(0.65, 0.78, 1.0) : vec3(0.88, 0.92, 1.0));
  return tint * b * exp(-d * d / wide) * (0.85 + 0.15 * sin(uVistaTime * (1.0 + 3.0 * h) + h * 60.0));
}

// a planet, large and low behind the stage on the left, lit from the side (from the right, a little from behind it),
// so half of it lies in its own night: faintly banded, a thin blue rim of air on its day side, a ring round it tilted
// toward the eye; its light and how much of the pixel it covers, the ring included
vec4 vPlanet(vec3 dir) {
  vec3 at = normalize(vec3(-0.42, 0.14, -0.9));
  vec3 light = normalize(vec3(0.85, 0.35, -0.4));
  float sinR = sin(${PLANET.toFixed(3)});
  float cosA = dot(dir, at);
  // the pixel's place on the planet's disc, 0 in its middle, 1 at its edge, and the planet's normal there (the planet
  // so far off that its disc is flat to the eye; its near side faces the eye, along -at)
  vec3 o = (dir - at * cosA) / sinR;
  float q = length(o);
  float aa = fwidth(q) + 1e-4;
  float inside = (1.0 - smoothstep(1.0 - aa, 1.0, q)) * step(0.0, cosA);
  vec3 nrm = normalize(o - at * sqrt(max(1.0 - q * q, 0.0)));
  float lat = dot(nrm, normalize(vec3(0.25, 1.0, 0.1)));
  float bands = 0.5 + 0.5 * sin(lat * 14.0 + 2.0 * vNoise(vec2(lat * 24.0, 1.0)));
  float sun = smoothstep(-0.1, 0.45, dot(nrm, light));
  vec3 planet = mix(vec3(0.09, 0.11, 0.15), vec3(0.22, 0.18, 0.15), bands * 0.5) * (0.04 + 0.9 * sun);
  planet += vec3(0.3, 0.5, 1.0) * pow(1.0 - max(dot(nrm, -at), 0.0), 3.0) * 0.35 * sun;
  // the ring: where the ray meets its plane, how far from the planet's middle (in the planet's radii); behind the
  // planet where the planet stands nearer
  vec3 up = normalize(vec3(0.15, 1.0, 0.35));
  float dn = dot(dir, up);
  dn = abs(dn) < 1e-4 ? 1e-4 : dn;
  float t = dot(at, up) / dn;
  float rr = length(dir * t - at) / sinR;
  float ring = smoothstep(1.35, 1.45, rr) * (1.0 - smoothstep(2.15, 2.25, rr)) * (0.8 + 0.2 * sin(rr * 25.0));
  // the gap's edges softened by the pixel's size on the ring, which is seen nearly edge on
  float rx = fwidth(rr) + 1e-4;
  ring *= 1.0 - 0.85 * smoothstep(1.78 - rx, 1.78 + rx, rr) * (1.0 - smoothstep(1.87 - rx, 1.87 + rx, rr));
  ring *= step(0.0, t) * 0.55;
  float front = cosA - sqrt(max(sinR * sinR - (1.0 - cosA * cosA), 0.0));
  ring *= 1.0 - inside * step(front, t);
  vec3 ringLit = vec3(0.30, 0.27, 0.24) * (0.2 + 0.6 * abs(dot(up, light)));
  vec3 c = mix(planet * inside, ringLit, ring);
  return vec4(c, inside + ring - inside * ring);
}

// now and then a shooting star: in one span of [METEOR] seconds in two, high in the sky, a short streak that fades
float vMeteor(vec3 dir) {
  float cell = floor(uVistaTime / ${METEOR.toFixed(1)});
  float s = uVistaTime - cell * ${METEOR.toFixed(1)};
  float on = step(0.5, vHash(vec2(cell, 3.3))) * step(s, 0.9);
  // mostly over the stage's side, where most eyes look
  vec3 from = normalize(vec3(vHash(vec2(cell, 1.1)) * 2.0 - 1.0, 0.35 + 0.5 * vHash(vec2(cell, 2.2)), -0.2 - 0.8 * vHash(vec2(cell, 4.4))));
  vec3 way = normalize(cross(from, vec3(0.0, 1.0, 0.0)) * (vHash(vec2(cell, 5.5)) < 0.5 ? -1.0 : 1.0) + vec3(0.0, -0.4, 0.0));
  vec3 head = normalize(from + way * s * 0.5);
  vec3 tail = normalize(from + way * max(s - 0.25, 0.0) * 0.5);
  vec3 seg = head - tail;
  float u = clamp(dot(dir - tail, seg) / max(dot(seg, seg), 1e-8), 0.0, 1.0);
  float d = length(dir - (tail + seg * u));
  return on * exp(-d * d / 1.5e-6) * u * (1.0 - s / 0.9) * step(0.0, dot(dir, from));
}

vec3 vSpaceLand(vec3 eye, vec3 dir, out float cover) {
  vec3 c = vNebulaAt(dir, uVistaTime);
  vec3 stars = vStarLayer(dir, 90.0, 0.93) + 0.5 * vStarLayer(dir, 220.0, 0.97) + 2.5 * vStarLayer(dir, 28.0, 0.985);
  c += (stars + vec3(0.9, 0.95, 1.0) * 1.5 * vMeteor(dir)) * (1.0 - 0.6 * clamp(length(c) * 3.0, 0.0, 1.0));
  // the white dwarf where the night's moon stands (Sky.MOON, where the flight's stop looks up): a hard white disc and
  // a wide cold glare
  vec3 toDwarf = normalize(vec3(${Sky.MOON.x.toFixed(4)}, ${Sky.MOON.y.toFixed(4)}, ${Sky.MOON.z.toFixed(4)}));
  float a = acos(clamp(dot(dir, toDwarf), -1.0, 1.0));
  float disc = 1.0 - smoothstep(0.030, 0.034, a);
  c += vec3(0.9, 0.95, 1.0) * (disc * 3.0 + 0.5 * exp(-a * 16.0) + 0.12 * exp(-a * 3.5));
  // the planet before all of it
  vec4 planet = vPlanet(dir);
  c = c * (1.0 - planet.a) + planet.rgb;
  vec3 lit = vec3(0.6, 0.8, 1.0);
  // (all worked out for every pixel and only then chosen between: a derivative inside a branch is not defined)
  // where the ray leaves the dome, a half sphere round the stage's middle with its foot on the deck, flattened to
  // DOME_HIGH of its width (the maintainer, 2026-12-14: "the roof of the spaceship is too high, maybe 75%"); worked
  // out on the sphere it is when its height is stretched back
  vec3 squash = vec3(1.0, 1.0 / ${DOME_HIGH.toFixed(3)}, 1.0);
  vec3 se = eye * squash;
  vec3 sd = dir * squash;
  float sa = dot(sd, sd);
  float b = dot(se, sd);
  float q = dot(se, se) - ${(DOME * DOME).toFixed(1)};
  float out_ = (-b + sqrt(max(b * b - sa * q, 0.0))) / sa;
  vec3 on = eye + dir * out_;
  float up = asin(clamp(on.y / ${(DOME * DOME_HIGH).toFixed(1)}, -1.0, 1.0));
  // the ribs, along the dome's meridians, as wide all the way up, with a running light along each edge
  float step_ = 6.2831853 / ${RIBS.toFixed(1)};
  float off = abs(mod(atan(on.x, -on.z) + step_ * 0.5, step_) - step_ * 0.5) * length(on.xz);
  float px = fwidth(off) + 1e-4;
  float rib = (1.0 - smoothstep(${RIB.toFixed(2)} - px, ${RIB.toFixed(2)} + px, off)) * step(up, ${CROWN.toFixed(3)});
  float edgeLight = (1.0 - smoothstep(0.12, 0.12 + px, abs(off - ${(RIB - 0.2).toFixed(2)}))) * rib;
  // the ring where the ribs end, short of the top, and the band at the dome's foot
  float across = abs(up - ${CROWN.toFixed(3)}) * ${DOME.toFixed(1)};
  float qx = fwidth(across) + 1e-4;
  float ring = 1.0 - smoothstep(${RIB.toFixed(2)} - qx, ${RIB.toFixed(2)} + qx, across);
  float ringLight = 1.0 - smoothstep(0.15, 0.15 + qx, abs(across - ${(RIB * 0.5).toFixed(2)}));
  float fx = fwidth(on.y) + 1e-4;
  float foot = 1.0 - smoothstep(2.5 - fx, 2.5 + fx, on.y);
  float frame = max(max(rib, ring), foot);
  // the glass darkens a little what lies behind it, below the ring only: the crown is open
  vec3 dome = c * (1.0 - 0.1 * step(up, ${CROWN.toFixed(3)}));
  dome = mix(dome, vec3(0.008, 0.009, 0.013), frame) + lit * 2.0 * max(edgeLight, ringLight * ring);
  // the deck, dark, where the ray meets it before the dome; a ring of cool lights where the plateau ends
  float down = -eye.y / min(dir.y, -1e-4);
  vec3 hit = eye + dir * down;
  float r = length(hit.xz);
  float line = 1.0 - smoothstep(0.25, 0.25 + 1.5 * fwidth(r), abs(r - ${(PLATEAU + 0.4).toFixed(1)}));
  float lamps = 0.55 + 0.45 * step(0.5, fract(atan(hit.x, -hit.z) * ${(floor(2 * PI * PLATEAU / 3.0) / (2 * PI)).toFixed(4)}));
  // (the deck on the plateau is the theatre's floor, beyond it the deck's own dark: vFloorBeyond)
  vec3 dark = vec3(${SPACE_DECK.toFixed(3)}, ${SPACE_DECK.toFixed(3)}, ${(SPACE_DECK * 1.6).toFixed(4)});
  vec3 deckFloor = vFloorBeyond(down, hit.xz, dark, 20.0, 2.0);
  vec3 deck = mix(deckFloor, lit * lamps * 1.4, line);
  // the sun's rays behind the stage: lit lines out from the stage's middle along the deck, one at each of the
  // audience's aisles' angles all the way round, so the crowd's half of the sun is made whole behind the band (the
  // maintainer, 2026-12-14: "the lit lines that complete the sun together with the audience"); a pulse of light
  // runs out along them, and they fade toward the dome's foot; the
  // theatre's floor ends at the surface behind the fence here too (floorEdge), so they run out from there
  float sector = ${(PI / TheatreTiers.LOWER).toFixed(5)};
  float across_ = abs(mod(atan(hit.x, hit.z) + sector * 0.5, sector) - sector * 0.5) * r;
  float ax = fwidth(across_) + 1e-4;
  float sunRay = 1.0 - smoothstep(${SUN_RAY.toFixed(2)} - ax, ${SUN_RAY.toFixed(2)} + ax, across_);
  float halo = exp(-across_ / ${(SUN_RAY * 4.0).toFixed(2)}) * 0.25;
  float pulse = 0.7 + 0.3 * sin(r * 0.08 - uVistaTime * 1.2);
  float reach = mix(1.0, 0.25, smoothstep(20.0, ${(DOME * 0.9).toFixed(1)}, r));
  deck += vec3(1.0, 0.78, 0.45) * ${SUN_LIGHT.toFixed(2)} * (sunRay + halo) * pulse * reach;
  float onDeck = step(dir.y, 0.0) * step(down, out_);
  cover = 1.0;
  return mix(dome, deck, onDeck);
}

// a land drawn all round the theatre (the sea, the peaks, the forest, space), seen from [eye] along [dir]: its light,
// already times how much of the pixel it covers, and that cover ([cover]); where it covers nothing, the sky
// (a program made for one land, `VISTA` its kind ([VistaLook.kind]), holds only that land's code: what main() cannot
// reach is left out by the compiler, KLANG-00515; without `VISTA` every land, chosen by uVista as it plays: no caller
// leaves it out now, the way is kept for a shader that wants every land in one; its forest has no trees, they are
// [Wood]'s cards)
vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
#if !defined(VISTA)
  if (uVista < 1.5) {
    return vSeaLand(eye, dir, sun, cover);
  } else if (uVista < 2.5) {
    return vPeaksLand(eye, dir, cover);
  } else if (uVista > 4.5) {
    return vSpaceLand(eye, dir, cover);
  }
  return vForestLand(eye, dir, sun, cover);
#elif VISTA == 1
  return vSeaLand(eye, dir, sun, cover);
#elif VISTA == 2
  return vPeaksLand(eye, dir, cover);
#elif VISTA == 3
  return vForestLand(eye, dir, sun, cover);
#elif VISTA == 5
  return vSpaceLand(eye, dir, cover);
#else
  cover = 0.0;
  return vec3(0.0);
#endif
}


// 4: an abbey's ruin in the mist, its great window lit from behind
vec3 vAbbey(vec3 world, vec3 dir, vec3 sun) {
  vec3 c = vSky(dir, sun);
  // low wooded hills far behind
  vec2 h = vAt(world, dir, 140.0);
  float hill = -6.0 + 7.0 * vFbm(vec2(h.x * 0.04, 2.0)) + 3.0 * pow(vNoise(vec2(h.x * 0.6, 3.0)), 6.0);
  c = mix(c, vShape(140.0, 120.0, 0.0), vCover(h.y - hill));
  vec2 p = vAt(world, dir, 38.0);
  float x = abs(p.x);
  float ground = -3.0;
  // the west front: a gable, its top broken
  float broken = 1.6 * vFbm(vec2(p.x * 0.7, 1.0));
  float gable = min(24.0 - x * 0.9, 21.0) - broken;
  float front = max(x - 7.5, p.y - gable);
  front = max(front, ground - p.y);
  // the side walls, lower and more broken, an arcade of round arches through them
  float walls = max(x - 27.0, p.y - (10.0 - 3.0 * vFbm(vec2(p.x * 0.35, 2.0)) - 2.5 * step(0.7, vNoise(vec2(p.x * 0.4, 6.0)))));
  float bay = mod(x - 7.5, 4.5) - 2.25;
  float arch = p.y < 4.0 ? abs(bay) - 1.35 : length(vec2(bay, p.y - 4.0)) - 1.35;
  arch = max(arch, ground + 0.2 - p.y);
  walls = max(walls, -arch);
  // a broken tower to the left
  float tower = max(abs(p.x + 20.0) - 2.4, p.y - (27.0 - 3.0 * vNoise(vec2(p.x * 2.0, 1.0))));
  float stone = min(min(front, walls), tower);
  stone = max(stone, ground - p.y);
  // the great window: a pointed arch, two lights and a rose in its head
  vec2 w = vec2(x, p.y - 12.0);
  float pointed = max(length(vec2(w.x + 1.9, w.y)) - 4.6, length(vec2(w.x - 1.9, w.y)) - 4.6);
  float window = w.y < 0.0 ? max(x - 2.7, 3.5 - p.y) : pointed;
  float tracery = min(abs(p.x) - 0.12, abs(length(vec2(p.x, p.y - 13.6)) - 1.0) - 0.1);
  tracery = min(tracery, abs(p.y - 12.0) - 0.1);
  float glass = max(window, -tracery);
  vec3 lit = (uSunGlow * 1.6 + vec3(0.30, 0.13, 0.05)) * (0.7 + 0.3 * vNoise(p * 1.3));
  vec3 ruin = vShape(38.0, 85.0, 0.0);
  ruin = mix(ruin, lit, vCover(glass) * step(x, 7.5));
  c = mix(c, ruin, vCover(stone));
  // the mist low among the stones
  c += uVistaMist * 0.45 * exp(-max(p.y - ground, 0.0) * 0.35);
  return c;
}

// all round the theatre, as the band round the eye draws it too (PlaceBand): no darker ends
vec3 vistaAllRound(vec3 dir, vec3 sun) {
  float cover;
  vec3 land = vLand(cameraPosition, dir, sun, cover);
  return land + vSky(dir, sun) * (1.0 - cover);
}

vec3 vistaAbbey(vec3 world, vec3 dir, vec3 sun) {
  dir.z = min(dir.z, -0.05);
  dir = normalize(dir);
  vec3 c = vAbbey(world, dir, sun);
  // darker toward the fence's ends, away from the light behind the band, so the land goes over into the night round
  // the theatre instead of ending at an edge
  return c * (1.0 - 0.85 * smoothstep(10.0, 29.5, abs(world.x)));
}

vec3 vista(vec3 world) {
  vec3 dir = normalize(world - cameraPosition);
  vec3 sun = vSun();
#if !defined(VISTA)
  if (uVista < 3.5 || uVista > 4.5) {
    return vistaAllRound(dir, sun);
  }
  return vistaAbbey(world, dir, sun);
#elif VISTA == 0
  return vec3(0.0);
#elif VISTA == 4
  return vistaAbbey(world, dir, sun);
#else
  return vistaAllRound(dir, sun);
#endif
}"""
