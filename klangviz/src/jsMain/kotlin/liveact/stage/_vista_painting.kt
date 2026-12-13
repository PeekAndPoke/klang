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
import kotlin.math.pow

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
 * floor ends there, and the lands fall away beyond it (the peaks: a cliff into the valleys' mist).
 */
internal const val PLATEAU = 90.0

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

// the plateau seen from [eye] along [dir], as far as its edge: its floor running out level to the edge, and along the
// edge low lumps of rock, their tops catching the light, its lumps [lumpy] times as tall as the peaks'; how much of the
// pixel it covers ([k]). Its cliff is never seen from on it: a look past the edge below the floor's level has met the
// floor before (the maintainer, 2026-12-12: from the total the cliff "still looks like a small hill or wall")
vec3 vRim(vec3 eye, vec3 dir, float lumpy, out float k) {
  vec3 rim = vRing(eye, dir, ${PLATEAU.toFixed(1)});
  vec2 round_ = normalize(rim.xz);
  // low, so the edge does not stand before the land (the maintainer, 2026-12-12: "too high ... should be flatter. The
  // stony edge is nice though"): the small stony detail kept, the large lumps cut down
  float lumps = lumpy * (0.2 + 1.0 * pow(vNoise(round_ * 40.0 + 3.0), 2.0) + 0.5 * vNoise(round_ * 140.0 + 9.0));
  float onRim = rim.y - lumps;
  k = vCover(onRim);
  // the plateau's own stone, as light as its floor in the fog (Fence's ground), the tops catching the light
  vec3 rock = uVistaMist * 0.22 + uSunGlow * 0.12 * exp(-max(-onRim, 0.0) * 1.2);
  if (rim.y < 0.0) {
    // the floor, where the look meets it: the same stone lying flat, a little uneven
    float t = -eye.y / min(dir.y, -1e-4);
    vec2 on = eye.xz + dir.xz * t;
    rock = uVistaMist * 0.22 * (0.85 + 0.3 * vNoise(on * 0.08));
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

// 2: the plateau's edge, a cliff falling into the mist, and beyond it ridge behind ridge all round the theatre, a sea
// of cloud in the valleys, seen from [eye] along [dir]: the land's light, already times how much of the pixel it
// covers, and that cover ([cover]); where it covers nothing, the sky
vec3 vPeaksLand(vec3 eye, vec3 dir, out float cover) {
  vec3 land = vec3(0.0);
  float a = 0.0;
  float valley = -40.0;
  // ridge behind ridge as far as the eye can see (the maintainer, 2026-12-12: the far ones blocked the horizon):
  // each farther one lower to the eye and paler, the last almost on the horizon, so the valleys of the nearer ones
  // open onto the farther ones
  for (int i = 5; i >= 0; i--) {
    float dist = 150.0 * pow(2.0, float(i));
    vec3 at = vRing(eye, dir, dist);
    float slope = 0.11 * pow(0.72, float(i));
    float high = dist * slope * (1.3 * vRidge(at.xz, float(i) * 7.3) - 0.3);
    float above = at.y - high;
    float k = vCover(above);
    vec3 shape = vShape(dist, 1500.0, exp(-max(-above, 0.0) * 30.0 / dist));
    // the cloud lying in the valley below the ridge: brighter toward its foot
    shape = mix(shape, uVistaMist, (1.0 - smoothstep(valley, valley + dist * 0.07, at.y)) * 0.85);
    land = land * (1.0 - k) + shape * k;
    a = a * (1.0 - k) + k;
  }
  // the plateau to its edge, the valleys far below it
  float k;
  vec3 rock = vRim(eye, dir, 1.0, k);
  land = land * (1.0 - k) + rock * k;
  a = a * (1.0 - k) + k;
  cover = a;
  return land;
}


// 1: the sea all round the plateau, far below its cliff: open water to a flat horizon, the moon's path on it behind the
// drummer, a ring of tall stacks, low skerries farther out, a lighthouse far off to the left
const float SEA = -9.0;

vec3 vWater(vec3 eye, vec3 dir, vec3 sun, out float t) {
  t = (SEA - eye.y) / dir.y;
  vec2 at = eye.xz + dir.xz * t;
  // the swell, calmer to the eye the farther it lies
  float calm = exp(-t / 260.0);
  vec2 slope = calm * (0.05 * vec2(sin(at.x * 0.07 + uVistaTime * 0.5), sin(at.y * 0.11 - uVistaTime * 0.4))
    + 0.03 * vec2(sin(at.x * 0.31 + at.y * 0.2 + uVistaTime * 1.1), sin(at.y * 0.37 - at.x * 0.13 + uVistaTime * 0.9)));
  vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));
  vec3 r = reflect(dir, n);
  r.y = abs(r.y);
  float fresnel = 0.04 + 0.96 * pow(1.0 - max(-dot(dir, n), 0.0), 5.0);
  vec3 water = uVistaMist * 0.05 + vSky(r, sun) * fresnel;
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

// how much of the wood is firs at the angle [ang] round the stage's middle (0 straight behind the drummer): none
// toward the stage, all behind the audience, mixed at the sides
float vFirShare(float ang) { return smoothstep(1.1, 1.9, abs(ang)); }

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

// the wood's ground [t] m along the eye's ray, at the stage's level: by the same law as the plateau before the fence,
// whose colour the scene's distance fog takes from 9 to 22 m toward the fence's ground (Fence's `vista`: the horizon
// and the mist), so the two meet without a step at the fence's foot; on into the far mist beyond
vec3 vWoodGround(float t, vec3 far_) {
  vec3 ground = mix(uVistaMist * 0.08, uSkyLow + uVistaMist, clamp((t - 9.0) / 13.0, 0.0, 1.0));
  return mix(ground, far_, vMisty(t, WOOD_MIST));
}

// a ring of [r] m of dead stems, the [i]th: one in a cell of some 3.5 m mostly; where the ring runs through the
// theatre (nearer than its rim, away from the fence), none. Tall, their tops out of every camera's sight, so only the
// stems are seen, as standing before a forest (the maintainer, 2026-12-12: "much taller ... and a bit denser ... you
// only see the stems not the crowns ... some more branches, not a lot, some")
vec3 vStems(vec3 eye, vec3 dir, vec3 at, float px, float r, float i, vec3 far_, out float k) {
  float ang = atan(at.x, -at.z);
  // a whole number of cells round the ring, so it closes without a seam behind the audience
  float n = floor(6.2831853 * r / 3.5);
  float step_ = 6.2831853 / n;
  float base = floor(ang / step_);
  float flare = 1.0 + 0.6 * exp(-max(at.y, 0.0) * 0.8);
  float inside = step(r, ${PLATEAU.toFixed(1)});
  // the nearest stem of the cell and its neighbours, so the distance runs on smoothly across a cell's edge
  float d = 1e4;
  for (int j = -1; j <= 1; j++) {
    float cell = base + float(j);
    float id = mod(cell, n);
    float middle = (id + 0.5) * step_;
    middle = middle > 3.1415927 ? middle - 6.2831853 : middle;
    // dead stems toward the stage, firs behind the audience (vFirs), the two mixed at the sides
    float firs = vFirShare(middle);
    float there = step(0.2, vHash(vec2(id, i))) * step(firs, vHash(vec2(id, i + 80.0)))
      * (1.0 - inside * step(1.1, abs(middle)));
    float mid = (cell + 0.2 + 0.6 * vHash(vec2(id, i + 9.0))) * step_;
    float x = (ang - mid) * r;
    float wide = 0.2 + 0.4 * vHash(vec2(id, i + 3.0));
    float lean = (vHash(vec2(id, i + 6.0)) - 0.5) * 0.06;
    // thinning a little as it rises, out of sight above
    float stem = abs(x - lean * at.y) - wide * flare * (1.0 - 0.3 * smoothstep(0.0, 60.0, at.y));
    // up to three bare branches, each to one side, reaching up and out, the higher ones shorter
    float boughs = 1e4;
    for (int b = 0; b < 3; b++) {
      float fb = float(b);
      float side = vHash(vec2(id, i + 20.0 + fb)) < 0.5 ? -1.0 : 1.0;
      float from = 4.0 + fb * 6.0 + 4.0 * vHash(vec2(id, i + 30.0 + fb));
      float reach = (x - lean * at.y) * side;
      // each branch its own: how steeply it rises (from some 20 to 55 degrees), how long, how thick (the maintainer,
      // 2026-12-12: "individual for each tree ... slight differences in angles")
      float rise = 0.35 + 1.05 * vHash(vec2(id, i + 50.0 + fb));
      float long_ = (2.6 - fb * 0.5) * (0.6 + 0.7 * vHash(vec2(id, i + 60.0 + fb)));
      float thick = 0.05 + 0.05 * vHash(vec2(id, i + 70.0 + fb));
      float bough = abs(at.y - from - reach * rise) / sqrt(1.0 + rise * rise) - thick * (1.0 - 0.6 * reach / long_);
      bough = max(bough, max(-reach, reach - long_)) + step(vHash(vec2(id, i + 40.0 + fb)), 0.55) * 1e3;
      boughs = min(boughs, bough);
    }
    d = min(d, min(stem, boughs) + (1.0 - there) * 1e3);
  }
  // standing on the ground: nothing below it; and gone into the sky above some 8 to 30 m, each stretch of the ring
  // at a height of its own, so the sky stays open over the wood in the total (the maintainer, 2026-12-12: "fade
  // them out toward the top"; the boundary: "in the total the sky should always be visible")
  float fadeAt = 8.0 + 8.0 * vNoise(vec2(atan(at.x, -at.z) * r * 0.08, i * 5.0));
  // softened by the pixel's size up the ring, not by vCover's change of the distance, which jumps where the nearest
  // stem changes cells (as in [vFirs]: hairlines)
  k = clamp(0.5 - d / (px + 1e-4), 0.0, 1.0) * step(0.0, at.y)
    * (1.0 - smoothstep(fadeAt, fadeAt + 8.0 + 0.04 * r, at.y));
  vec3 c = mix(uVistaMist * 0.05, far_, vMisty(r, WOOD_MIST));
  // their feet go into the ground they stand on, its colour at their distance, not the far mist's (the maintainer,
  // 2026-12-12: the bright feet "should fade better into the ground")
  // (the ground's mist counts from the eye, as the ground's own does)
  // over their lowest few metres only (the maintainer, 2026-12-12: over 9 m they got "too faint too fast on their
  // lower end"), and fully, so no foot ends in an edge; how high it reaches changes along the wood, so the feet do not
  // end on one straight line ("These need to either fully fade to the ground color and need to be round")
  float footHigh = 2.5 + 3.5 * vNoise(vec2(atan(at.x, -at.z) * r * 0.6, i * 3.0 + 11.0));
  return mix(c, vWoodGround(length(at.xz - eye.xz), far_), smoothstep(footHigh, 0.0, at.y));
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

// a ring of [r] m of conifers, the [i]th, some [high] m tall, close together so a row reads as a row; only behind
// the audience and mixing in at the sides ([vFirShare]). The maintainer, 2026-12-12, from the stage toward the
// audience: "it would be fine to see full trees ... the conifers ... in different rows and some taller behind the
// first row ... fake depth ... trees further away and fading into grey"
vec3 vFirs(vec3 eye, vec3 dir, vec3 at, float px, float r, float i, float high, vec3 far_, out float k) {
  // measured from straight behind the audience, so the angle's jump from one side to the other lies toward the stage,
  // where no conifer stands: behind the audience it drew a hairline down the sky
  float ang = atan(-at.x, at.z);
  float cellM = high * 0.24;
  // a whole number of cells round the ring, so it closes without a seam
  float n = floor(6.2831853 * r / cellM);
  float step_ = 6.2831853 / n;
  float base = floor(ang / step_);
  float d = 1e4;
  // the nearest tree's own tone: as if it stood a little nearer or farther than its ring
  float tone = 0.5;
  for (int j = -1; j <= 1; j++) {
    float cell = base + float(j);
    float id = mod(cell, n);
    float middle = (id + 0.5) * step_;
    middle = middle > 3.1415927 ? middle - 6.2831853 : middle;
    float there = step(0.05, vHash(vec2(id, i + 90.0))) * step(vHash(vec2(id, i + 95.0)), vFirShare(3.1415927 - abs(middle)));
    float mid = (cell + 0.1 + 0.8 * vHash(vec2(id, i + 91.0))) * step_;
    float h = high * (0.75 + 0.5 * vHash(vec2(id, i + 92.0)));
    // none on a path into the wood, where a stair that runs all the way down leaves the theatre: the painted ring's
    // paths ([FOREST_PATH]) going on, as wide in metres, so they narrow with the distance; wider by the crown's reach
    float theta = atan(-sin(mid), cos(mid));
    float stair = floor(theta / ${(PI / TheatreTiers.LOWER).toFixed(6)} + 0.5);
    float onPath = step(abs(stair), ${(TheatreTiers.LOWER / 2 - 1).toDouble().toFixed(1)})
      * step(r * abs(theta - stair * ${(PI / TheatreTiers.LOWER).toFixed(6)}), ${FOREST_PATH.toFixed(1)} + 0.1 * h);
    there *= 1.0 - onPath;
    float dj = vFir((ang - mid) * r, at.y, h, vec2(id, i * 13.0 + 100.0), step_ * r) + (1.0 - there) * 1e3;
    if (dj < d) {
      d = dj;
      tone = vHash(vec2(id, i + 97.0));
    }
  }
  // the edge's softness from the pixel's size in metres up the ring, which runs on smoothly, not from the distance's
  // own change, which jumps where the nearest tree changes from one cell to the next and drew hairlines down the sky
  k = clamp(0.5 - d / (px + 1e-4), 0.0, 1.0);
  // a gentler mist than the stems': each row a clear step paler than the one before it
  // fading into the sky right behind it, not the horizon's brighter one: the far rows melt into the sky over them
  // instead of standing lighter than it
  vec3 c = mix(uVistaMist * 0.05, vSky(dir, vSun()), vMisty(r * (0.8 + 0.4 * tone), 480.0));
  // the foot into the ground it stands on
  return mix(c, vWoodGround(length(at.xz - eye.xz), far_), smoothstep(6.0, 0.0, at.y));
}

vec3 vForestLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  vec3 far_ = vWoodFar(dir, sun);
  vec3 land = vec3(0.0);
  float a = 0.0;
  // the ground, level with the stage, all the way into the fog
  if (dir.y < -0.0005) {
    land = vWoodGround(-eye.y / dir.y, far_);
    a = 1.0;
  }
  float k;
  vec3 c;
  vec3 at;
  float px;
  float side;
  float near = 0.0;
  float nearer = 0.0;
  // the stems' rings and the firs' (behind the audience, row behind row, the farther ones taller and paler) in one
  // order from far to near, so a far stem never stands before a nearer fir where the two mix at the sides: before each
  // stem ring the fir rings farther than it
  // fourteen rings of conifers from 90 m out to some 1.1 km, each some 1.21 times as far as the one before, close
  // enough that with each tree's own place and tone they read as one wood, not as rows; the farther ones smaller in
  // the view, so it recedes all round the theatre (the maintainer, 2026-12-12: "more trees into the distance around
  // the stadium, so that really a sense of the theater being embedded into the woods arises"; "The rows can be more
  // spaced apart into the distance"; "distribute them more naturally to achieve more perceived density")
  // (the order is fixed, so it is written out here once, not found per pixel: [forestRings])
${forestRings()}
  // shafts of light behind the drummer, slanting, drifting slowly, falling through the stems into the fog
  at = vRing(eye, dir, 60.0);
  vec2 round_ = vRound(at, 60.0);
  float shaft = pow(vNoise(vec2((round_.x + at.y * 0.35) * 0.3 + uVistaTime * 0.03, 0.5)), 4.0);
  // light in the air: it covers as much as it shines, as the eyes and the lighthouse do, so the band and the wall agree
  shaft *= smoothstep(0.6, 0.0, abs(round_.y)) * smoothstep(-2.0, 10.0, at.y);
  land += (vFog() * 0.5 + uSunGlow * 0.35) * shaft;
  a = max(a, min(shaft, 1.0));
  // eyes low between the stems, a pair or a few (WoodEyes: where each is now and how open), each blinking now and
  // then on its own, hidden where a stem nearer than they are stands before them
  for (int p = 0; p < ${WoodEyes.PAIRS}; p++) {
    vec4 w = uWoodEyes[p];
    if (w.w <= 0.0) {
      continue;
    }
    float fp = float(p);
    vec3 low = vRing(eye, dir, w.z);
    vec2 eye_ = vec2((vRound(low, w.z).y - w.x) * w.z, low.y - w.y);
    float shine = smoothstep(0.14, 0.03, length(eye_ - vec2(-0.2, 0.0))) + smoothstep(0.14, 0.03, length(eye_ - vec2(0.2, 0.0)));
    float before = w.z < ${WoodEyes.NEARER.toFixed(3)} ? nearer : near;
    shine *= w.w * step(0.04, fract(uVistaTime * (0.11 + 0.017 * fp) + 0.37 * fp)) * (1.0 - before);
    land += vec3(1.0, 0.78 - 0.08 * fp, 0.2) * shine * 1.6;
    a = max(a, min(shine, 1.0));
  }
  cover = a;
  return land;
}

// 5: space all round, seen through the glass of a dome: a nebula of magenta and deep blue, stars, a white dwarf where
// the moon would be, a ringed planet low on the left, now and then a shooting star; the dome's dark ribs with cool
// running lights rise from its rim and end in a ring of light short of the top, the crown open (the sky always seen, no
// roof); inside it a dark deck, a ring of lights at the plateau's edge (VistaLook.Space)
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

// the gas: a broad band of it across the sky, tilted, its edges frayed, blue where thin and magenta where thick, a
// few bright knots where it is thickest, dark lanes of dust through it; it drifts too slowly to see but over a song
vec3 vNebula(vec3 dir) {
  vec3 p = dir * 2.2 + vec3(0.0, 0.0, uVistaTime * 0.002);
  float n = vFbm3(p);
  float m = vFbm3(p * 2.3 + 5.1);
  // the band runs behind the stage, seen from the audience rising from low on the left to high on the right (its
  // middle passes through the view over the drummer), frayed by the gas itself; squared by hand: pow is not defined
  // for a base below 0
  float across = (dot(dir, normalize(vec3(-0.6, 0.75, 0.3))) + (n - 0.5) * 0.35) * 2.2;
  float band = exp(-across * across);
  float gas = smoothstep(0.4, 0.8, n) * (0.08 + 0.92 * band);
  vec3 c = vec3(0.002, 0.003, 0.012);
  c += vec3(0.03, 0.05, 0.18) * gas;
  c += vec3(0.30, 0.03, 0.20) * pow(gas, 1.8) * smoothstep(0.35, 0.7, m);
  // (one octave only: the gas is worked out per pixel twice, on the band round the eye (PlaceBand) and the wall)
  float knot = smoothstep(0.7, 0.85, vNoise3(p * 7.0 + 9.3)) * gas * band;
  c += vec3(0.6, 0.18, 0.5) * knot * knot * 0.8;
  return c * (1.0 - 0.75 * smoothstep(0.5, 0.75, m) * band);
}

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
  vec3 c = vNebula(dir);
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
  // where the ray leaves the dome, a sphere round the stage's middle with its foot on the deck
  float b = dot(eye, dir);
  float q = dot(eye, eye) - ${(DOME * DOME).toFixed(1)};
  float out_ = -b + sqrt(max(b * b - q, 0.0));
  vec3 on = eye + dir * out_;
  float up = asin(clamp(on.y / ${DOME.toFixed(1)}, -1.0, 1.0));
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
  vec3 deck = mix(vec3(${SPACE_DECK.toFixed(3)}, ${SPACE_DECK.toFixed(3)}, ${(SPACE_DECK * 1.6).toFixed(4)}), lit * lamps * 1.4, line);
  float onDeck = step(dir.y, 0.0) * step(down, out_);
  cover = 1.0;
  return mix(dome, deck, onDeck);
}

// a land drawn all round the theatre (the sea, the peaks, the forest, space), seen from [eye] along [dir]: its light,
// already times how much of the pixel it covers, and that cover ([cover]); where it covers nothing, the sky
vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  if (uVista < 1.5) {
    return vSeaLand(eye, dir, sun, cover);
  } else if (uVista < 2.5) {
    return vPeaksLand(eye, dir, cover);
  } else if (uVista > 4.5) {
    return vSpaceLand(eye, dir, cover);
  }
  return vForestLand(eye, dir, sun, cover);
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

vec3 vista(vec3 world) {
  vec3 dir = normalize(world - cameraPosition);
  vec3 sun = vSun();
  if (uVista < 3.5 || uVista > 4.5) {
    // all round the theatre, as the band round the eye draws it too (PlaceBand): no darker ends
    float cover;
    vec3 land = vLand(cameraPosition, dir, sun, cover);
    return land + vSky(dir, sun) * (1.0 - cover);
  }
  dir.z = min(dir.z, -0.05);
  dir = normalize(dir);
  vec3 c = vAbbey(world, dir, sun);
  // darker toward the fence's ends, away from the light behind the band, so the land goes over into the night round
  // the theatre instead of ending at an edge
  return c * (1.0 - 0.85 * smoothstep(10.0, 29.5, abs(world.x)));
}"""

/**
 * The forest's rings for [VISTA_GLSL], far to near: the stems' eight (22 m times 1.6 to the i-th) and the conifers'
 * fourteen (90 m times 1.21 to the j-th, [vFirs]), one order by distance, each drawn over what is behind it; the three
 * nearest stem rings also count toward what stands before the eyes ([WoodEyes]): all three before the eyes behind
 * the third ([WoodEyes.NEARER]), the two nearest before the others.
 */
private fun forestRings(): String {
    val stems = (0..7).map { i ->
        val r = WoodEyes.stemRank(i)
        // the stems before the eyes: the ranks up to the third before those behind it, the ranks before the third
        // before the others ([WoodEyes.NEARER])
        val eyes = when {
            r < WoodEyes.NEARER -> "\n    near = near + k - near * k;\n    nearer = nearer + k - nearer * k;"
            r <= WoodEyes.NEARER -> "\n    near = near + k - near * k;"
            else -> ""
        }
        // where a stem may stand: toward the stage, the ranks on the plateau only before it ([vStems]' `there`)
        val within = (if (r < PLATEAU) STEMS_INSIDE else STEMS_WIDE) + STEM_REACH / r
        val where = "at.y < ${(STEM_TOP + 0.04 * r).toFixed(1)} + px && side < ${within.toFixed(3)}"

        r to Ring(where, "c = vStems(eye, dir, at, px, ${r.toFixed(3)}, ${i.toDouble().toFixed(1)}, far_, k);$eyes")
    }
    val firs = (0..13).map { j ->
        val r = 90.0 * 1.21.pow(j)
        val high = 22.0 + 5.5 * j
        // where a conifer may stand: behind the audience and at the sides ([vFirShare]), no higher than its tallest
        val where = "at.y < ${(high * FIR_TOP).toFixed(1)} + px && side > ${(FIRS_FROM - FIR_REACH).toFixed(3)}"

        r to Ring(where, "c = vFirs(eye, dir, at, px, ${r.toFixed(3)}, ${j.toDouble().toFixed(1)}, ${high.toFixed(1)}, far_, k);")
    }

    // each ring only where it can show at all: a ray meeting it above anything on it, below the ground, or where
    // nothing of its kind stands, skips its trees (the maintainer, 2026-12-13: on the Mac mini the wood took the frame
    // rate "from 60fps straight to 10 or so"); the pixel's size up the ring is taken before the skip, outside it, as
    // a derivative in a branch is not defined
    return (stems + firs).sortedByDescending { it.first }.joinToString("\n") { (r, ring) ->
        "  at = vRing(eye, dir, ${r.toFixed(3)});\n" +
            "  px = fwidth(at.y);\n" +
            "  side = abs(atan(at.x, -at.z));\n" +
            "  if (at.y > -px && ${ring.where}) {\n" +
            "    ${ring.draw}\n" +
            "    land = land * (1.0 - k) + c * k;\n" +
            "    a = a * (1.0 - k) + k;\n" +
            "  }"
    }
}

/** One ring of [forestRings]: where on it anything can show ([where], GLSL), and how it is drawn there ([draw]). */
private data class Ring(val where: String, val draw: String)

/**
 * The bounds [forestRings] skips a ring by, kept a little wider than what the trees reach, so a skip never cuts one:
 * how far round from straight behind the stage the stems stand (radians: on the plateau, and beyond it, [vStems]'
 * `there`), and how far a stem reaches past its cell's middle (metres: a cell and a half and its longest bough);
 * from how far round the conifers stand ([vFirShare]), and how far they reach across (radians); how high above the
 * ground a stem shows at most (metres, plus 0.04 of its ring's radius: [vStems]' fade), and a conifer (times its
 * ring's height: the tallest tree and its top tier).
 */
private const val STEMS_INSIDE = 1.1
private const val STEMS_WIDE = 1.9
private const val STEM_REACH = 9.0
private const val FIRS_FROM = 1.1
private const val FIR_REACH = 0.2
private const val STEM_TOP = 25.0
private const val FIR_TOP = 1.45
