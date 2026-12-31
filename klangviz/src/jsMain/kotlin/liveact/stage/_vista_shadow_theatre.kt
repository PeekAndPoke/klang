/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.theatre.StoneTheatre

/**
 * The shadow theatre's own code after [VISTA_GLSL], for its programs only (KLANG-00565): the ground it stands
 * on and the mist over it (`vLand`); the two hills far behind it; its stone, its lights and the
 * shapes behind its rim are [ShadowTheatre]'s.
 */
internal val VISTA_SHADOW_THEATRE_GLSL = """$VISTA_GLSL

// the shadow theatre's land: the theatre's own dark floor running on behind the fence, level, going into a cold
// mist the further from the stage (the theatre's stone goes into the same, StoneTheatre's SHADOW_THEATRE_MIST_GLSL), and that
// mist low in the air on the shadow theatre's side, so its rim and what stands behind it have no hard line against
// the sky; the stands that close the circle, their lights and the horizon's shadow are [ShadowTheatre]'s things
${StoneTheatre.SHADOW_THEATRE_MIST_GLSL}

// a hill's soft back on the ring [r] m out behind the shadow theatre, up to [high] m: how much of the pixel it covers,
// and how far up it the place lies (0 its foot, 1 its top)
vec2 vShadowTheatreHill(vec3 eye, vec3 dir, float r, float high, float seed) {
  vec2 way = normalize(dir.xz + 1e-6);
  float b = dot(eye.xz, way);
  float t = -b + sqrt(max(b * b - dot(eye.xz, eye.xz) + r * r, 0.0));
  float y = eye.y + dir.y / max(length(dir.xz), 1e-4) * t;
  vec2 at = eye.xz + way * t;
  float round_ = atan(at.x, -at.y);
  float top = high * (0.42 + 0.58 * vNoise(vec2(round_ * 2.6 + seed, seed)) + 0.10 * vNoise(vec2(round_ * 11.0, seed + 4.0)));
  top *= 1.0 - smoothstep(1.1, 1.9, abs(round_));
  return vec2(vCover(y - top) * step(0.0, y), clamp(y / max(top, 1.0), 0.0, 1.0));
}

vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  // two hills behind the rim's firs, flat as cut paper, each paler than the one before it, their feet in the mist
  vec2 far_ = vShadowTheatreHill(eye, dir, 620.0, 50.0, 2.7);
  vec2 near_ = vShadowTheatreHill(eye, dir, 330.0, 23.0, 9.4);
  vec3 hills = mix(coldMist(), uSkyLow * 0.80, 0.75 * far_.y);
  hills = mix(hills, mix(coldMist(), uSkyHigh * 0.35 + coldMist() * 0.45, smoothstep(0.1, 1.0, near_.y)), near_.x);
  float standing = max(far_.x, near_.x);
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    vec3 ground = mix(vTheatreFloor(t) + vGroundLit(eye.xz + dir.xz * t, 2.0), coldMist(), coldMisty(length(eye.xz + dir.xz * t)));
    return mix(ground, hills, standing);
  }
  // (a veil: it covers as much as it shines; only behind the line through the stage's middle, where the twin stands)
  float behind = smoothstep(-0.15, 0.35, -dir.z / max(length(dir.xz), 1e-4));
  cover = 0.9 * exp(-dir.y * 6.0) * behind;
  vec3 veil = coldMist() * cover;
  cover = mix(cover, 1.0, standing);
  return mix(veil, hills, standing);
}"""
