/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.measures

import io.peekandpoke.klang.viz.liveact.glsl

// The stage's edge (StageEdge) in the floors' shaders: where the mirror ends.

/**
 * The stage's edge for a floor's fragment shader, as [StageEdge.distance] has it: `stageEdge(p)`, how far the floor's
 * point `p` (x, z) lies inside it, in metres.
 */
internal val STAGE_EDGE_GLSL = """
float stageEdge(vec2 p) {
  return ${glsl(StageEdge.RADIUS)} - length(p - vec2(0.0, ${glsl(StageEdge.MIDDLE_Z)}));
}"""
