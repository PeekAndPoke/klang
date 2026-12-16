/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/** The desert's piece of [VISTA_GLSL] (KLANG-00550): `vDesertLand`, its sky only; the rest is [Desert]'s. */
internal val VISTA_DESERT_GLSL = """
// 6: the desert: its sky only; the sand, the statue and the ruins stand in the far scene ([Desert])
vec3 vDesertLand(vec3 eye, vec3 dir, out float cover) {
  cover = 0.0;
  return vec3(0.0);
}"""
