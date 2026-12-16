/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/** The abbey's piece of [VISTA_GLSL] (KLANG-00550): the misty meadow (`vAbbeyLand`); the hills and the ruin are [Abbey]'s. */
internal val VISTA_ABBEY_GLSL = """
// 4: the abbey's land: the plateau running out into a misty meadow (the hills and the ruin are [Abbey]'s things)
// how thick the mist lies low over the meadow toward the horizon, all round (the ruin's card lays its own over its
// stones)
float vAbbeyMist(vec3 dir) { return 0.45 * exp(-abs(dir.y) * 40.0); }

vec3 vAbbeyLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    // (the mist on the meadow only: the land never lights the theatre's floor, KLANG-00517)
    return vFloorBeyond(t, eye.xz + dir.xz * t, vShape(t, 120.0, 0.0) + uVistaMist * vAbbeyMist(dir), 30.0, 2.0);
  }
  // (in the air over the meadow, all round: a veil, it covers as much as it shines, so the band and the wall agree)
  cover = vAbbeyMist(dir);
  return uVistaMist * cover;
}"""
