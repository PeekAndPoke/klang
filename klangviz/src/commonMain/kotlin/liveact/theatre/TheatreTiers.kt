/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.theatre

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

// The audience's ground as a theatre of stone (KLANG-00509; the maintainer, 2026-12-10, on the concept pictures: "The
// theater becoming a real theater with stairs and different sections. The solves the confetti problem."). Where the
// ground climbs, the crowd stands in sections, as in an ancient theatre: stairs run up between them from the stage
// outward, a walkway crosses them half way up, and above the walkway there are twice as many stairs. Nobody stands on
// a stair or on the walkway, so the carpet of lights gets lanes of bare stone, and the theatre a shape. On the flat
// ground before the slope the lower stairs go on as level aisles down to the first row.

/**
 * Whether the audience stands in a theatre of stone (`?theatre=tiers`, [Switch.Theatre]); [word] is its name in the
 * address.
 * - [Open]: the ground as it was made, the lights in loose rows all over it.
 * - [Tiers]: sections between stairs and a walkway ([TheatreTiers]).
 */
enum class TheatreLook(val word: String) {
    Open("open"),
    Tiers("tiers");

    companion object {
        /** What the address asks for: `?theatre=tiers` [Tiers]; any other value, or none, [Open]. */
        fun of(switches: Switches): TheatreLook = entries.firstOrNull { it.word == switches[Switch.Theatre] } ?: Open
    }
}

/**
 * Where the stairs and the walkway are.
 *
 * - The walkway: a ring [WALK_WIDE] m wide, from [WALK] m off the stage's middle, where the ground climbs.
 * - The stairs: [STAIR] m wide, straight up the slope. Below the walkway one every [LOWER] of the half circle, the
 *   middle one straight ahead of the stage; above it twice as many. On the flat ground before the slope the lower
 *   ones go on as aisles down to the first row (the maintainer, 2026-12-10, on the tiers: the crowd near the stage
 *   was still a carpet of lights).
 */
object TheatreTiers {
    /** The walkway begins this far from the stage's middle, in metres, */
    const val WALK = 42.0

    /** and is this wide. */
    const val WALK_WIDE = 2.4

    /** A stair is this wide, in metres. */
    const val STAIR = 1.6

    /** Below the walkway the half circle has this many sections (so one stair less, the middle one straight ahead). */
    const val LOWER = 8

    /** A step of the theatre is this deep, in metres (two rows of the crowd stand on it), */
    const val STEP = 1.38

    /** and a stair has two steps to each of them. */
    const val STAIR_STEP = STEP / 2

    /** Where the walkway ends and the upper tier begins, in metres from the stage's middle. */
    const val WALK_END = WALK + WALK_WIDE

    /**
     * The upper tier stands this much higher than the slope would have it, in metres: it begins on a wall behind the
     * walkway, as in an ancient theatre (the concept art of 2026-12-11), and the wall's face shows that step.
     */
    const val LIFT = 1.8

    /** Where the theatre ends, behind the last row: its rim wall stands there, in metres from the stage's middle. */
    const val TOP = CrowdPlaces.LAST + 0.8

    /**
     * How high the theatre's stone surface is [off] m from the stage's middle, in metres: the height of the crowd's
     * shoulders, which is what is seen of the ground (the people standing on it are dark); level before the slope,
     * then climbing, and [LIFT] higher from the walkway's end on.
     */
    fun surface(off: Double): Double {
        val climbed = CrowdPlaces.SLOPE * max(0.0, off - CrowdPlaces.RISE)
        val lifted = if (off >= WALK_END) LIFT else 0.0

        return -CrowdPlaces.PIT + SHOULDERS + climbed + lifted
    }

    /** How high the people stand who hold the lights up, to their shoulders, in metres (the lowest light is at 1.95 m). */
    const val SHOULDERS = 1.65

    /** The angles of the lower stairs, in radians from straight ahead (to the right positive): their aisles and fires. */
    val lowerStairs: List<Double> = (-(LOWER / 2 - 1)..(LOWER / 2 - 1)).map { it * PI / LOWER }

    /**
     * Whether the lower stair [index] (in [lowerStairs], from the left) has a fire on the walkway: every other one,
     * the middle's among them.
     */
    fun onWalk(index: Int): Boolean = (index - (LOWER / 2 - 1)) % 2 == 0

    /**
     * Where the fires burn, in iron baskets on legs: one where each lower stair's aisle meets the first row (but the
     * middle one), and one where every other aisle comes up onto the walkway, against the wall where the upper tier
     * begins: the middle one's and the second to either side ([onWalk]). None on the rim behind the last row, so the
     * rim goes over darkly into the land beyond (Gemini, 2026-12-11; until then the rim had a fire on every aisle,
     * the walkway too). Each is the place of the fire's foot (x, y, z in metres).
     */
    val fires: List<Fire> by lazy {
        lowerStairs.mapIndexed { index, angle -> index to angle }.flatMap { (index, angle) ->
            // none at the first row on the middle aisle: it stood right in the wide total's picture
            val first = if (angle == 0.0) emptyList() else listOf(firstRow(angle) + 0.9)
            val walk = if (onWalk(index)) listOf(WALK_END - 0.5) else emptyList()

            (first + walk).map { off ->
                Fire(x = off * sin(angle), y = surface(off), z = off * cos(angle))
            }
        }
    }

    /** How far the first row is from the stage's middle at [angle]: the open ground's edge (an oval, [CrowdPlaces]). */
    fun firstRow(angle: Double): Double {
        val a = sin(angle) / CrowdPlaces.OPEN_SIDE
        val b = cos(angle) / CrowdPlaces.FRONT

        return 1.0 / sqrt(a * a + b * b)
    }

    /** Whether a light at [x], [z] stands on the upper tier, lifted by [LIFT]. */
    fun upper(x: Double, z: Double): Boolean = hypot(x, z) >= WALK_END

    /** How many sections the half circle has [off] m from the stage's middle: twice as many above the walkway. */
    fun sections(off: Double): Int = if (off < WALK) LOWER else LOWER * 2

    /** Whether [x], [z] lies on the walkway. */
    fun onWalk(x: Double, z: Double): Boolean {
        val off = hypot(x, z)

        return off >= WALK && off < WALK + WALK_WIDE
    }

    /** Whether [x], [z] lies on a stair. */
    fun onStair(x: Double, z: Double): Boolean {
        val off = hypot(x, z)

        // the stairs stand at whole steps of the half circle's sections; the two ends of the half circle have none
        val step = PI / sections(off)
        val angle = atan2(x, z)
        val nearest = round(angle / step) * step

        if (abs(nearest) > PI / 2 - step / 2) {
            return false
        }

        return off * abs(angle - nearest) < STAIR / 2
    }

    /** Whether nobody stands at [x], [z]: a stair or the walkway. */
    fun isWay(x: Double, z: Double): Boolean = onWalk(x = x, z = z) || onStair(x = x, z = z)
}

/** A fire's foot: where its iron basket stands (x, y, z in metres). */
data class Fire(val x: Double, val y: Double, val z: Double)
