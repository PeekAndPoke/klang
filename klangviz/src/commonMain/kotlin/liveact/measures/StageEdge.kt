/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.measures

import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.hypot

/**
 * Where the stage ends on the floor (the maintainer, 2026-11-20: "only the stage should reflect ... Should be an arc,
 * a few 'meters' away from the audience"): a circle of [RADIUS] round the band ([MIDDLE_Z]), that
 * just reaches the fence or the wall behind at [BACK] (the maintainer, 2026-12-13: "The band should be more in the
 * middle of the circle ... it should be a real circle"; "this angle looks like a toilet seat"). Until then it was an
 * oval that followed the audience's first row 2.5 m inward, 8.7 m to the sides and 13.5 m ahead, cut straight at the
 * back: the band stood in its back third.
 *
 * The mirror floor mirrors within it only, fading out over the last [FADE] m.
 */
object StageEdge {
    /** The back, along z: the fence's mesh and the wall stand there (both at -8 m). */
    const val BACK = -8.0

    /**
     * The circle's middle along z, in metres: a little before the stage's middle, among the band (the drummer at
     * -2.1, the guitarists at 1.7), so the stroll's walk up close to the total camera (to some 8 m ahead) keeps its
     * way from the front edge.
     */
    const val MIDDLE_Z = 0.75

    /** The circle's radius, in metres: it reaches the back and no farther. */
    const val RADIUS = MIDDLE_Z - BACK

    /** The mirror fades out over this much before the edge, in metres. */
    const val FADE = 0.5

    /** The lamps' light on the mirror floor fades out over this much past the edge, in metres: gone before the crowd. */
    const val SPILL = 1.0

    /** How much of the lamps' light the mirror floor keeps beyond [SPILL], so the ground among the audience is not dead black. */
    const val BEYOND = 0.1

    /**
     * How much of the lamps' own light the mirror floor shows at [distance] from the edge (see [distance]): all of it
     * on the stage, fading out over [SPILL] m past the edge, then [BEYOND] (the maintainer, 2026-12-04: "The lighting
     * sometimes overreaches the reflective stage"; a lamp's pool ran on over the floor among the audience). The twin of
     * the shader's `stageLit` (the mirror floor's fragment shader): a change to one is made to the other.
     * NaN-guard: a distance of no number is on the stage.
     */
    fun lit(distance: Double): Double {
        // NaN-guard: no number is on the stage (every comparison with it is false)
        if (!(distance < 0.0)) {
            return 1.0
        }

        return BEYOND + (1.0 - BEYOND) * smooth((distance + SPILL) / SPILL)
    }

    /**
     * How far the floor's point at [x], [z] lies inside the stage's edge, in metres: above 0 inside, 0 on the edge,
     * below 0 outside; [RADIUS] at the circle's middle. The circle alone: it only touches the line behind at [BACK],
     * so all behind that line is off the stage already. It is the reference twin of the shader's copy
     * (`STAGE_EDGE_GLSL`, the floors' fragment shaders): a change to one is made to the other.
     */
    fun distance(x: Double, z: Double): Double = RADIUS - hypot(x, z - MIDDLE_Z)
}
