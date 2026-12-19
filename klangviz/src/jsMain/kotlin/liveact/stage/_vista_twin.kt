/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/**
 * The shadow theatre's piece of [VISTA_GLSL] (KLANG-00565): the ground it stands on (`vTwinLand`); its stone and its
 * flames are [Twin]'s.
 */
internal val VISTA_TWIN_GLSL = """
// 7: the shadow theatre's land: the theatre's own dark floor running on behind the fence, level, as far as the eye
// goes (the plateau as made); the stands that close the circle and their cold flames are [Twin]'s things, and the sky
// over them is the sky's own
vec3 vTwinLand(vec3 eye, vec3 dir, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    return vTheatreFloor(-eye.y / dir.y);
  }
  return vec3(0.0);
}"""
