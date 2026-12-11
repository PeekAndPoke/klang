/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

// The stage's edge (StageEdge) in the floors' shaders: where the mirror ends.

/** [value] as a shader's number: with a point always (Kotlin/JS writes 7.0 as 7, a whole number to a shader). */
internal fun glsl(value: Double): String = value.toString().let { if ('.' in it || 'e' in it) it else "$it.0" }

/**
 * The stage's edge for a floor's fragment shader, as [StageEdge.distance] has it: `stageEdge(p)`, how far the floor's
 * point `p` (x, z) lies inside it, in metres.
 */
internal val STAGE_EDGE_GLSL = """
float stageEdge(vec2 p) {
  float back = p.y - ${glsl(StageEdge.BACK)};
  vec2 axes = vec2(${glsl(StageEdge.HALF_X)}, ${glsl(StageEdge.HALF_Z)});
  vec2 q = p / axes;
  vec2 g = p / (axes * axes);
  float slope = 2.0 * length(g);
  // at the very middle the oval has no slope: as far inside as it gets (no division by nought)
  float arc = slope > 1e-9 ? min((1.0 - dot(q, q)) / slope, axes.x) : axes.x;
  return min(back, arc);
}"""
