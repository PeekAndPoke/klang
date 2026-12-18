/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.measures.Orbit

// The arcs: the camera's slow ways round one player. Those set for where the band stands are the stage plot's
// (`Arrangement.arcs`), so that the camera neither stands in another player nor looks at its player through one
// (KLANG-00454): `LooksSpec` holds every arc against the places. Who moves a player sets the arcs anew.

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
