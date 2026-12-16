/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.band.Player

// The arcs: the camera's slow ways round one player. Those set for where the band stands are the stage plot's
// (`Arrangement.arcs`), so that the camera neither stands in another player nor looks at its player through one
// (KLANG-00454): `LooksSpec` holds every arc against the places. Who moves a player sets the arcs anew.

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

/** Where the total's camera stands, on the ground: where a dolly back from an arc goes to. */
val TOTAL_FROM = Ground(x = 0.0, z = 9.4)

/**
 * Round one player who stands with room about them: everyone the stage plot sets no arc for (in Der Schmetterling's
 * places the rhythm guitarist, and the frontwoman for an arc by hand; the round gives her none).
 */
private val STANDING_ARC = Orbit(far = 2.7, high = 1.35, at = Triple(0.0, 1.15, 0.1), fov = 38.0, from = -0.75, to = 0.75)

/** Round one who sits cross-legged on the floor: nearer, lower, and only before them (others sit close by). */
private val SITTING_ARC = Orbit(far = 2.3, high = 0.80, at = Triple(0.0, 0.52, 0.1), fov = 38.0, from = -0.55, to = 0.55)

/**
 * The arc round [player]: the one the stage plot sets for them ([arcs], `Arrangement.arcs`), else the plain one; round
 * one who [sits] on the floor the low one, whoever they are.
 */
fun arcOf(player: Player, arcs: Map<Player, Orbit>, sits: Boolean = false): Orbit = if (sits) SITTING_ARC else arcs[player] ?: STANDING_ARC
