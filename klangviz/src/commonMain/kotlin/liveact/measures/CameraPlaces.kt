/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.measures

// Where the camera stands and how long a look lasts, in plain numbers: the measures the camera, the band and the
// stage must agree on (KLANG-00541). The camera owns its choreography; the band keeps its strolls in the total's
// frame and out of a look, and the stage plot sets the camera's arcs round its players.

/** A fixed place of the camera, in plain numbers: where it is, what it looks at, the lens. */
data class Placement(
    val pos: Triple<Double, Double, Double>,
    val at: Triple<Double, Double, Double>,
    val fov: Double,
)

/**
 * The reverse total: from behind the drummer, over his left shoulder, the band from the back and the audience's
 * lights before it (the maintainer, 2026-11-17: "so the crowd can be seen for longer").
 *
 * Wider and looking a little up (it looked down, 40 degrees high, until 2026-12-11), so the land and the sky over the
 * theatre fill the upper half of the picture (the maintainer: "we need a different camera angle ... so we can also
 * show some 'stuff' of the vista when looking from the stage").
 */
val REVERSE: Placement = Placement(pos = Triple(1.1, 2.4, -4.6), at = Triple(-0.8, 3.3, 12.0), fov = 52.0)

/** A place on the stage's floor. */
data class Ground(val x: Double, val z: Double)

/** Where the total's camera stands, on the ground: where a dolly back from an arc goes to. */
val TOTAL_FROM = Ground(x = 0.0, z = 9.4)

/**
 * A slow way round one player, in the player's own space: how [far] off, how [high], what it looks [at], the lens
 * ([fov], degrees), and the part of the round it takes: from the angle [from] to the angle [to] (radians; 0 is
 * straight before the player, a positive angle toward their left). [cutsBack]: the way back from it to the total is
 * a cut, never a dolly: for an arc that ends where the straight way to the total's camera would pass through
 * another player.
 */
data class Orbit(
    val far: Double,
    val high: Double,
    val at: Triple<Double, Double, Double>,
    val fov: Double,
    val from: Double,
    val to: Double,
    val cutsBack: Boolean = false,
) {
    /**
     * The camera's angle as far through the arc as [u] (0 to 1): from [from] to [to] where [way] is 1, the other
     * way round where it is -1.
     */
    fun angle(way: Int, u: Double): Double {
        val middle = (from + to) / 2
        val half = (to - from) / 2

        return middle + way * half * (2 * u - 1)
    }
}

/**
 * How long one look lasts, in bars: the camera judges who plays over that long, and a stroller's notes are kept from it
 * that long before she sets off (`StringStroller`), so no look on her begins and then swings round her as she walks.
 */
internal const val LOOK_BARS = 3
