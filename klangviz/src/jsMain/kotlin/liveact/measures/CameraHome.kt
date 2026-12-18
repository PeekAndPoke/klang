/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.measures

import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.kraft.addons.threejs.js.Vector3

// Where the total's camera stands in the world and how far the camera sees: the measures the camera, the band (its
// strollers keep in the total's frame), the theatre (its sky stands within the sight) and the stage must agree on
// (KLANG-00541).

/** The camera in the world: where it is ([pos]), what it looks at ([at]), its lens ([fov], degrees). */
class Shot(val pos: Vector3, val at: Vector3, val fov: Double)

/** The total, the start position. Never change it: copy first. */
val HOME: Shot by lazy { Shot(pos = vec(TOTAL_FROM.x, 1.85, TOTAL_FROM.z), at = vec(0.0, 1.0, 0.0), fov = 35.0) }

/** How far the total breathes from [HOME] at most (see `home`): across, up and down, and toward the stage and back. */
const val TOTAL_DRIFT_X = 0.15
const val TOTAL_DRIFT_Y = 0.04
const val TOTAL_DRIFT_Z = 0.12

/**
 * How far the camera sees, in metres. The audience stands up to `CrowdPlaces.LAST` m from the stage's
 * middle, and the camera goes up to some 9 m behind it or to its side (the flight round the band, the
 * reverse total); from the mixing desk the lights at the far sides are some 82 m off. 60 m, as it was at
 * first, cut the last rows off whenever the camera went round (the maintainer, 2026-11-17).
 */
const val STAGE_FAR = 110.0
