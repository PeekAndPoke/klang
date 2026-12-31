/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/** The garden's piece of [VISTA_GLSL]: `vGardenLand`, its sky only; the rest is [Garden]'s. */
internal val VISTA_GARDEN_GLSL = """
// 8: the garden: its sky only; the meadow, the statue and the trees stand in the far scene ([Garden])
vec3 vGardenLand(vec3 eye, vec3 dir, out float cover) {
  cover = 0.0;
  return vec3(0.0);
}"""
