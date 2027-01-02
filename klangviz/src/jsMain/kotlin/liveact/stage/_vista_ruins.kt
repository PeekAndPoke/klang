/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/** The ruins' own code after [VISTA_GLSL], for its programs only: the misty meadow (`vLand`); the hills and the stones are [Ruins]'s. */
internal val VISTA_RUINS_GLSL = """$VISTA_GLSL

// the ruins' land: the plateau running out into a misty meadow (the hills and the stones are [Ruins]'s things)
// how thick the mist lies low over the meadow toward the horizon, all round
float vRuinsMist(vec3 dir) { return 0.30 * exp(-abs(dir.y) * 40.0); }

vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    vec2 at = eye.xz + dir.xz * t;
    // dark grass in patches, the horizon's light lying on it under the sun, and the farther the more haze
    float patch_ = 0.55 * vNoise(at * 0.12) + 0.45 * vNoise(at * vec2(0.35, 1.1));
    float beside = dot(at, vec2(-sun.z, sun.x));
    vec3 grass = vec3(0.17, 0.20, 0.12) * (uSkyLow * 0.8 + uSkyHigh * 0.5 + uVistaMist * 0.2) * (0.6 + 0.8 * patch_);
    grass += vec3(0.30, 0.22, 0.10) * uLandGlow * 0.30 * smoothstep(0.35, 0.8, patch_) * exp(-beside * beside / 900.0);
    grass = mix(grass, vHaze(dir, sun, t, 400.0), vMisty(t, 260.0));
    // (the mist on the meadow only: the land never lights the theatre's floor, KLANG-00517)
    return vFloorBeyond(t, at, grass + uVistaMist * vRuinsMist(dir), 12.0, 2.0);
  }
  // (in the air over the meadow, all round: a veil, it covers as much as it shines, so the band and the wall agree)
  cover = vRuinsMist(dir);
  return uVistaMist * cover;
}"""
