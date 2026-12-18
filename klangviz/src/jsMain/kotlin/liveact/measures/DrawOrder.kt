/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.measures

// The order things are drawn in about the fence (`Fence`) behind the band: the measures the stage, the band (Sirene's
// eyes in her shadow, `ShadowEyes`), the camera and the Meet the Band page must agree on (KLANG-00541).

/** The place of the fence's mesh among what is drawn see-through: after the haze, before all the rest. */
const val FENCE_ORDER = -50

/**
 * How far before the fence's mesh the haze behind it begins, in metres (GroundFog; what is drawn after it,
 * ShadowEyes).
 */
const val FENCE_HAZE_BEFORE = 2.0
