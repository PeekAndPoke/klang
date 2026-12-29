/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/**
 * A gull over the sea: it flies round a ring whose middle is at [x], [z] and whose radius is [r], [up] over the water,
 * [speed] metres a second (its sign the way round); [own] sets it apart from the others, in radians round its ring.
 * It shoots into the water every [dives] seconds, or never (0).
 */
data class SeaGull(
    val x: Double,
    val z: Double,
    val r: Double,
    val up: Double,
    val speed: Double,
    val own: Double,
    val dives: Double = 0.0,
)

/**
 * The gulls of the ocean (KLANG-00528, step 6): some wheel high round the lighthouse's crag, others lower over the open
 * water, and these fish. The maintainer, 2026-12-29: "some seagulls here circling around and shooting into the water
 * to catch some fish".
 */
object SeaGulls {

    /** A dive, in seconds: how long a gull falls, stays under, and takes to be back up on its round. */
    const val FALLS = 1.7
    const val UNDER = 0.7
    const val RISES = 7.0

    /** Round the crag, higher than its top; they never dive (its foot is below them). */
    private val CRAG: List<SeaGull> by lazy {
        val (x, z) = SeaRocks.LIGHTHOUSE

        listOf(
            SeaGull(x = x, z = z, r = 34.0, up = 62.0, speed = 8.0, own = 0.3),
            SeaGull(x = x + 6.0, z = z + 4.0, r = 26.0, up = 70.0, speed = 7.5, own = 2.6),
            SeaGull(x = x - 8.0, z = z + 8.0, r = 41.0, up = 55.0, speed = 8.5, own = 4.4),
            SeaGull(x = x + 10.0, z = z, r = 30.0, up = 78.0, speed = -7.5, own = 1.4),
        )
    }

    /** Over the open water right of the crag, clear of every rock; each dives in its own time. */
    private val FISHING: List<SeaGull> = listOf(
        SeaGull(x = -34.0, z = -300.0, r = 24.0, up = 27.0, speed = 8.5, own = 0.9, dives = 31.0),
        SeaGull(x = 38.0, z = -290.0, r = 20.0, up = 24.0, speed = -8.0, own = 3.7, dives = 43.0),
        SeaGull(x = 66.0, z = -330.0, r = 30.0, up = 31.0, speed = 9.0, own = 5.2, dives = 37.0),
        SeaGull(x = 8.0, z = -345.0, r = 34.0, up = 35.0, speed = -9.0, own = 2.2, dives = 53.0),
    )

    /** All of them. */
    val ALL: List<SeaGull> by lazy { CRAG + FISHING }
}
