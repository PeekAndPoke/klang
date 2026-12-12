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
  float ends = uVista > 1.5 && uVista < 2.5 ? 1.0 : 1.0 - smoothstep(27.0, 30.0, abs(world.x));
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

// 1: the sea, far below the cliff the theatre stands on, headlands to either side
vec3 vSea(vec3 world, vec3 dir, vec3 sun) {
  vec3 c = vSky(dir, sun);
  float sea = -9.0;
  if (dir.y < -0.0005) {
    float t = (sea - world.y) / dir.y;
    vec2 at = world.xz + dir.xz * t;
    // the swell, calmer to the eye the farther it lies
    float calm = exp(-t / 260.0);
    vec2 slope = calm * (0.05 * vec2(sin(at.x * 0.07 + uVistaTime * 0.5), sin(at.y * 0.11 - uVistaTime * 0.4))
      + 0.03 * vec2(sin(at.x * 0.31 + at.y * 0.2 + uVistaTime * 1.1), sin(at.y * 0.37 - at.x * 0.13 + uVistaTime * 0.9)));
    vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));
    vec3 r = reflect(dir, n);
    r.y = abs(r.y);
    float fresnel = 0.04 + 0.96 * pow(1.0 - max(-dot(dir, n), 0.0), 5.0);
    vec3 water = uVistaMist * 0.05 + vSky(r, sun) * fresnel;
    // the sun's path: a glitter of small waves under it
    float glint = pow(max(dot(r, sun), 0.0), 220.0) * (0.6 + 0.8 * vNoise(at * vec2(0.6, 0.15) + uVistaTime * 0.7));
    water += uSunGlow * glint * 3.0;
    c = mix(water, uVistaMist * 0.9, vMisty(t, 520.0));
    // a mist lying on the water toward the horizon
    c += uVistaMist * 0.35 * exp(-abs(dir.y) * 60.0);
  }
  // the headlands: left near and high, right farther and lower
  vec2 a = vAt(world, dir, 150.0);
  float left = sea + 36.0 * (1.0 - smoothstep(-95.0, -25.0, a.x)) + 6.0 * vFbm(vec2(a.x * 0.05, 1.0)) * (1.0 - smoothstep(-60.0, -15.0, a.x));
  float hl = vCover(a.y - left);
  c = mix(c, vShape(150.0, 380.0, exp(-max(left - a.y, 0.0) * 0.6)), hl);
  vec2 b = vAt(world, dir, 300.0);
  float right = sea + 24.0 * smoothstep(40.0, 150.0, b.x) + 8.0 * vFbm(vec2(b.x * 0.03, 4.0)) * smoothstep(30.0, 90.0, b.x);
  float hr = vCover(b.y - right);
  c = mix(c, vShape(300.0, 380.0, exp(-max(right - b.y, 0.0) * 0.4)), hr * (1.0 - hl));
  return c;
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
  // the plateau's edge: lumps of rock along its rim, their tops catching the light, and below the floor's edge the
  // cliff, dark, going into the mist the deeper it falls
  vec3 rim = vRing(eye, dir, ${PLATEAU.toFixed(1)});
  vec2 round_ = normalize(rim.xz);
  float lumps = 0.4 + 2.8 * pow(vNoise(round_ * 40.0 + 3.0), 2.0) + 0.8 * vNoise(round_ * 140.0 + 9.0);
  float onRim = rim.y - lumps;
  float k = vCover(onRim);
  vec3 rock = uVistaMist * 0.035 + uSunGlow * 0.12 * exp(-max(-onRim, 0.0) * 1.2);
  rock = mix(rock, uVistaMist * 0.85, smoothstep(-2.0, -45.0, rim.y));
  land = land * (1.0 - k) + rock * k;
  a = a * (1.0 - k) + k;
  cover = a;
  return land;
}

vec3 vPeaks(vec3 dir, vec3 sun) {
  float cover;
  vec3 land = vPeaksLand(cameraPosition, dir, cover);
  return land + vSky(dir, sun) * (1.0 - cover);
}

// 3: tall trunks in the mist, rank behind rank, light falling in shafts
vec3 vForest(vec3 world, vec3 dir, vec3 sun) {
  vec3 c = vSky(dir, sun);
  // the canopy: the sky is hidden higher up, the mist glows beneath
  c = mix(c, uVistaMist * 0.8, 1.0 - smoothstep(0.25, 0.6, dir.y));
  for (int i = 5; i >= 0; i--) {
    float dist = 5.0 * pow(1.75, float(i));
    vec2 at = vAt(world, dir, dist);
    float cell = floor(at.x / 3.2);
    float there = step(0.3, vHash(vec2(cell, float(i))));
    float mid = (cell + 0.2 + 0.6 * vHash(vec2(cell, float(i) + 9.0))) * 3.2;
    float wide = 0.18 + 0.35 * vHash(vec2(cell, float(i) + 3.0));
    // a little wider at the foot, leaning a touch
    float lean = (vHash(vec2(cell, float(i) + 6.0)) - 0.5) * 0.06;
    float d = abs(at.x - mid - lean * at.y) - wide * (1.0 + 0.6 * exp(-max(at.y + 2.0, 0.0) * 0.8));
    // a bare branch now and then, reaching up and out
    float reach = abs(at.x - mid);
    float bough = abs(at.y - (8.0 + 6.0 * vHash(vec2(cell, float(i) + 2.0))) - reach * 0.9) - 0.06;
    bough = max(bough, reach - 2.2) + step(vHash(vec2(cell, float(i) + 4.0)), 0.5) * 10.0;
    float cover = max(vCover(d), vCover(bough) * 0.9) * there;
    c = mix(c, vShape(dist, 26.0, 0.0), cover);
  }
  // shafts of light from above, slanting, drifting slowly
  vec2 near = vAt(world, dir, 12.0);
  float shaft = pow(vNoise(vec2((near.x + near.y * 0.35) * 0.35 + uVistaTime * 0.03, 0.5)), 4.0);
  c += (uVistaMist * 0.5 + uSunGlow * 0.35) * shaft * smoothstep(-2.0, 10.0, near.y);
  // the ground mist
  c += uVistaMist * 0.4 * exp(-max(near.y + 1.0, 0.0) * 0.6);
  return c;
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
  dir.z = min(dir.z, -0.05);
  dir = normalize(dir);
  // the sun, where it glows on the surface behind the drummer, as far off as the sky
  vec3 sun = normalize(vec3(0.0, (uSunAt.y - 1.0) / 20.0 + 0.03, -1.0));
  vec3 c;
  if (uVista < 1.5) {
    c = vSea(world, dir, sun);
  } else if (uVista < 2.5) {
    // all round the theatre, as the band round the eye draws it too (PlaceBand): no darker ends
    return vPeaks(dir, sun);
  } else if (uVista < 3.5) {
    c = vForest(world, dir, sun);
  } else {
    c = vAbbey(world, dir, sun);
  }
  // darker toward the fence's ends, away from the light behind the band, so the land goes over into the night round
  // the theatre instead of ending at an edge
  return c * (1.0 - 0.85 * smoothstep(10.0, 29.5, abs(world.x)));
}"""
