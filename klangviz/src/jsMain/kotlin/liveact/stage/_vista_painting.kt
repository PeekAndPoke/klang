/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.toFixed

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
 * The shader's part (after [Fence]'s `SUN_GLOW`, whose sun it uses): `vistaOpen(world)`, how far the wall is open at a
 * place of the surface (0 to 1), and `vista(world)`, the light of the land seen through it there.
 */
internal val VISTA_GLSL = """
uniform float uVista, uOpen, uVistaTime;
uniform vec3 uVistaMist, uSkyLow, uSkyHigh;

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
  float ends = uVista < 3.5 ? 1.0 : 1.0 - smoothstep(27.0, 30.0, abs(world.x));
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

// the plateau's edge seen from [eye] along [dir]: lumps of rock along its rim, their tops catching the light, and below
// the floor's edge the cliff, dark, going into [below] the deeper it falls, down to [foot] (below it, nothing: what lies
// there is in front), its lumps [lumpy] times as tall as the peaks'; how much of the pixel it covers ([k])
vec3 vRim(vec3 eye, vec3 dir, vec3 below, float foot, float lumpy, out float k) {
  vec3 rim = vRing(eye, dir, ${PLATEAU.toFixed(1)});
  vec2 round_ = normalize(rim.xz);
  float lumps = lumpy * (0.4 + 2.8 * pow(vNoise(round_ * 40.0 + 3.0), 2.0) + 0.8 * vNoise(round_ * 140.0 + 9.0));
  float onRim = rim.y - lumps;
  k = vCover(onRim) * step(foot, rim.y);
  vec3 rock = uVistaMist * 0.035 + uSunGlow * 0.12 * exp(-max(-onRim, 0.0) * 1.2);
  return mix(rock, below, smoothstep(-2.0, -45.0, rim.y));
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
  for (int i = 3; i >= 0; i--) {
    float dist = 150.0 * pow(2.0, float(i));
    vec3 at = vRing(eye, dir, dist);
    float high = valley + dist * (0.18 + 0.15 * vRidge(at.xz, float(i) * 7.3));
    float above = at.y - high;
    float k = vCover(above);
    vec3 shape = vShape(dist, 600.0, exp(-max(-above, 0.0) * 30.0 / dist));
    // the cloud lying in the valley below the ridge: brighter toward its foot
    shape = mix(shape, uVistaMist, (1.0 - smoothstep(valley, valley + dist * 0.07, at.y)) * 0.85);
    land = land * (1.0 - k) + shape * k;
    a = a * (1.0 - k) + k;
  }
  float k;
  vec3 rock = vRim(eye, dir, uVistaMist * 0.85, -1e4, 1.0, k);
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
  c = vStacks(eye, dir, 160.0, 26.0, 14.0, 34.0, 3.0, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  // the cliff into the sea, dark wet stone, down to the water
  c = vRim(eye, dir, uVistaMist * 0.06, SEA, 0.3, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  cover = a;
  return land;
}

// 3: the forest all round the plateau: a sea of cold fog below its edge, rank behind rank of tall trunks rising out
// of it, a wall of mist and the canopy's line beyond, light falling in shafts behind the drummer, eyes low on the right
vec3 vFog() { return uVistaMist * vec3(0.75, 1.0, 1.08); }

// a ring of [r] m of trunks, one in a cell of [cellM] m mostly, [thick] m wide or so, from the fog up out of sight
vec3 vTrunks(vec3 eye, vec3 dir, float r, float cellM, float thick, float seed, out float k) {
  vec3 at = vRing(eye, dir, r);
  float ang = atan(at.x, -at.z);
  // a whole number of cells round the ring, so it closes without a seam behind the audience
  float n = floor(6.2831853 * r / cellM);
  float step_ = 6.2831853 / n;
  float base = floor(ang / step_);
  float flare = 1.0 + 0.5 * exp(-max(at.y + 8.0, 0.0) * 0.3);
  // the nearest trunk of the cell and its neighbours, so the distance runs on smoothly across a cell's edge
  float d = 1e4;
  for (int j = -1; j <= 1; j++) {
    float cell = base + float(j);
    float id = mod(cell, n);
    float there = step(0.45, vHash(vec2(id, seed)));
    float mid = (cell + 0.2 + 0.6 * vHash(vec2(id, seed + 1.0))) * step_;
    float wide = thick * (0.6 + 0.8 * vHash(vec2(id, seed + 2.0)));
    float lean = (vHash(vec2(id, seed + 3.0)) - 0.5) * 0.05;
    d = min(d, abs((ang - mid) * r - lean * at.y) - wide * flare + (1.0 - there) * 1e3);
  }
  k = vCover(d);
  vec3 c = vShape(r, 900.0, 0.0);
  // the fog at their feet
  return mix(c, vFog() * 0.9, smoothstep(4.0, -12.0, at.y) * 0.9);
}

vec3 vForestLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  vec3 land = vec3(0.0);
  float a = 0.0;
  // the canopy's line far off, and a wall of mist before it, standing up out of the fog
  vec3 far_ = vRing(eye, dir, 1200.0);
  float k = vCover(far_.y - (70.0 + 20.0 * vFbm(normalize(far_.xz) * 9.0)));
  land = land * (1.0 - k) + mix(vShape(1200.0, 400.0, 0.0), vFog(), 0.5) * k;
  a = a * (1.0 - k) + k;
  vec3 wall = vRing(eye, dir, 600.0);
  k = vCover(wall.y - (38.0 + 14.0 * vFbm(normalize(wall.xz) * 14.0 + 4.0)));
  land = land * (1.0 - k) + mix(vShape(600.0, 300.0, 0.0), vFog(), 0.7) * k;
  a = a * (1.0 - k) + k;
  // the fog below the plateau's edge, all the way out
  if (dir.y < -0.0005) {
    land = vFog() * 0.9;
    a = 1.0;
  }
  vec3 c = vTrunks(eye, dir, 300.0, 22.0, 2.6, 7.0, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  float near;
  c = vTrunks(eye, dir, 160.0, 15.0, 2.0, 2.0, near);
  land = land * (1.0 - near) + c * near;
  a = a * (1.0 - near) + near;
  // the canopy over the near trunks: their crowns as one dark ragged roof, high up, thinning toward the far trunks
  vec3 roof = vRing(eye, dir, 160.0);
  float crown = 34.0 + 8.0 * vFbm(normalize(roof.xz) * 12.8 + 1.7);
  float under = vCover(crown - roof.y);
  c = vShape(160.0, 900.0, 0.0) * 0.8;
  land = land * (1.0 - under) + c * under;
  a = a * (1.0 - under) + under;
  // shafts of light behind the drummer, slanting, drifting slowly, falling through the trunks into the fog
  vec3 at = vRing(eye, dir, 160.0);
  vec2 round_ = vRound(at, 160.0);
  float shaft = pow(vNoise(vec2((round_.x + at.y * 0.35) * 0.12 + uVistaTime * 0.03, 0.5)), 4.0);
  // light in the air: it covers as much as it shines, as the eyes and the lighthouse do, so the band and the wall agree
  shaft *= smoothstep(0.6, 0.0, abs(round_.y)) * smoothstep(-6.0, 12.0, at.y);
  land += (vFog() * 0.5 + uSunGlow * 0.35) * shaft;
  a = max(a, min(shaft, 1.0));
  // eyes low between the trunks on the right: a pair, blinking now and then
  vec2 eye_ = vec2(round_.x - 0.62 * 160.0, at.y - 3.0);
  float shine = smoothstep(0.22, 0.05, length(eye_ - vec2(-0.35, 0.0))) + smoothstep(0.22, 0.05, length(eye_ - vec2(0.35, 0.0)));
  shine *= step(0.04, fract(uVistaTime * 0.11)) * (1.0 - near);
  land += vec3(1.0, 0.78, 0.2) * shine * 1.6;
  a = max(a, min(shine, 1.0));
  // the plateau's edge: earth and stone, into the fog
  c = vRim(eye, dir, vFog() * 0.9, -1e4, 0.6, k);
  land = land * (1.0 - k) + c * k;
  a = a * (1.0 - k) + k;
  cover = a;
  return land;
}

// a land drawn all round the theatre (the sea, the peaks, the forest), seen from [eye] along [dir]: its light, already
// times how much of the pixel it covers, and that cover ([cover]); where it covers nothing, the sky
vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  if (uVista < 1.5) {
    return vSeaLand(eye, dir, sun, cover);
  } else if (uVista < 2.5) {
    return vPeaksLand(eye, dir, cover);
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
  if (uVista < 3.5) {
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
