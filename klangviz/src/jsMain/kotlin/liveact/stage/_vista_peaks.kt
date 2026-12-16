/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/** The peaks' piece of [VISTA_GLSL] (KLANG-00550): `vPeaksLand`, their sky only; the rest is [Peaks]'s. */
internal val VISTA_PEAKS_GLSL = """
// 2: the peaks: their sky only; the ground, the hills and the ridges stand in the far scene ([Peaks])
vec3 vPeaksLand(vec3 eye, vec3 dir, out float cover) {
  cover = 0.0;
  return vec3(0.0);
}"""
