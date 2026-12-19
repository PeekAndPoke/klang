/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.theatre.StoneTheatre

/**
 * The shadow theatre's piece of [VISTA_GLSL] (KLANG-00565): the ground it stands on and the mist over it
 * (`vTwinLand`); its stone, its lights and the shapes behind its rim are [Twin]'s.
 */
internal val VISTA_TWIN_GLSL = """
// 7: the shadow theatre's land: the theatre's own dark floor running on behind the fence, level, going into a cold
// mist the further from the stage (the theatre's stone goes into the same, StoneTheatre's TWIN_MIST_GLSL), and that
// mist low in the air on the shadow theatre's side, so its rim and what stands behind it have no hard line against
// the sky; the stands that close the circle, their lights and the horizon's shadow are [Twin]'s things
${StoneTheatre.TWIN_MIST_GLSL}

vec3 vTwinLand(vec3 eye, vec3 dir, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    return mix(vTheatreFloor(t), twinMist(), twinMisty(length(eye.xz + dir.xz * t)));
  }
  // (a veil: it covers as much as it shines; only behind the line through the stage's middle, where the twin stands)
  float behind = smoothstep(-0.15, 0.35, -dir.z / max(length(dir.xz), 1e-4));
  cover = 0.9 * exp(-dir.y * 6.0) * behind;
  return twinMist() * cover;
}"""
