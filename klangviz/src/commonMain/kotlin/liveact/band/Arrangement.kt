/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band

import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.StrollRoute
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.StrollRoute.Offset
import io.peekandpoke.klang.viz.liveact.measures.Orbit

// The band's arrangement: what follows from where each one stands on a stage plot and what they play there, beyond
// the places themselves. A stage plot carries one (`StagePlot.arrangement`); the band, the frontwoman's strolls and
// the camera are handed it, so the shared code that reads it names nobody. Set by hand for one plot: a plot that
// moves a player sets it anew (working it out from the places is a feature for later, KLANG-00544).

/**
 * What follows from a stage plot, beyond the places: [contacts], the pairs who have something to say to each other in
 * an eye contact (see `contactAt`); [visits], whom the one who strolls visits and how (see [StrollRoute.Visits]);
 * [arcs], the camera's slow ways round those behind a kit or an instrument, or with others close by (see `arcOf`;
 * everyone else has the plain one).
 */
data class Arrangement(
    val contacts: List<Pair<Player, Player>>,
    val visits: StrollRoute.Visits,
    val arcs: Map<Player, Orbit>,
)

/**
 * The arrangement of the band's first stage plot, Der Schmetterling's of 2026-11-21 (Noch seltsamere Dinge stands on
 * the same plot; Kokon borrows it until it asks for its own). The orders of [Arrangement.contacts] and of the visits'
 * order and pairs feed a seed's choice: they stay as they are, or the same seed gives another show.
 */
val SCHMETTERLING_ARRANGEMENT: Arrangement = Arrangement(
    // the rhythm section, neighbours, the frontwoman and whoever she passes. Each of the two turns only with the skill
    // (`EyeContact`): one without it does not answer, the other still offers the look
    contacts = listOf(
        Player.Beben to Player.Wucht,
        Player.Skalpell to Player.Beben,
        Player.Sirene to Player.Skalpell,
        Player.Rune to Player.Klaue,
        Player.Wucht to Player.Rune,
        Player.Sirene to Player.Rune,
        Player.Sirene to Player.Wucht,
        Player.Beben to Player.Sirene,
        Player.Klaue to Player.Wucht,
        Player.Skalpell to Player.Klaue,
    ),
    visits = StrollRoute.Visits(
        // Where she stands to visit each of the others: off their place, in her sizes (some 0.98 m each), each spot
        // chosen on the stage plot of 2026-11-21 (`StagePlot`). Beside them as the total sees them, so she hides
        // nobody there (0.4 m or more off the total's line of sight to anyone behind her), and clear of their
        // instruments: in front of the guitarists, on the side toward the middle (some 1.35 m from the left one and
        // 1.27 m from the right one); before the bass player on the side toward the middle (1.57 m from him, his
        // bass's head reaching out that way); left of the marimba (1.2 m from its player, 0.48 m from the marimba's
        // end); and before the riser, right of its middle (0.55 m before it, 2.1 m from the drummer up on it, 1.03 m
        // from the marimba player).
        //
        // The guitarists and the bass player she visits a fifth farther off than she did (the maintainer, 2026-11-27:
        // "she get a little too close to the others and then she almost 'breaks her neck' trying to look at them"):
        // some 1.14 m, 1.06 m and 1.31 m before; the left guitarist's spot a little more to the audience as well, so
        // she keeps off the line of sight to the bass player. The marimba player's spot stays: farther left she stood
        // in the line of sight to the drummer, and every spot farther off that does not (behind him) has her way
        // there pass the marimba. The drummer's spot stays, as far off as it is.
        beside = mapOf(
            Player.Skalpell to Offset(x = 0.95, z = 1.0),
            Player.Beben to Offset(x = 1.1, z = 1.16),
            Player.Wucht to Offset(x = 0.71, z = 2.04),
            Player.Rune to Offset(x = -1.22, z = 0.1),
            Player.Klaue to Offset(x = -0.98, z = 0.85),
        ),
        // the others in the order the roll picks the first of a visit from
        order = listOf(Player.Klaue, Player.Skalpell, Player.Beben, Player.Wucht, Player.Rune),
        // whom she may go on to from whom on a visit: the ways between their spots are clear of the others and their
        // instruments (between the bass player's and the drummer's the bass's head stands in the way, and between the
        // marimba's and the right guitarist's the marimba)
        pairs = listOf(
            Player.Skalpell to Player.Beben,
            Player.Skalpell to Player.Klaue,
            Player.Wucht to Player.Rune,
        ),
    ),
    // where the whole of the plain arc would pass through someone
    arcs = mapOf(
        // the drummer, at the back: near him, inside the row before him, from his right side round to his front. The
        // straight way back to the total would pass the frontwoman's head: it cuts
        Player.Wucht to Orbit(
            far = 2.0, high = 1.30, at = Triple(0.0, 0.95, 0.4), fov = 40.0, from = -1.25, to = 0.18, cutsBack = true,
        ),
        // the marimba player: the frontwoman's place is on her right, the guitarist's on her left
        Player.Rune to Orbit(far = 3.0, high = 1.60, at = Triple(0.0, 1.00, 0.4), fov = 40.0, from = -0.30, to = 0.45),
        // the bass player stands between two who stand before him: further off, and only the little there is room for
        Player.Beben to Orbit(far = 3.4, high = 1.35, at = Triple(0.0, 1.15, 0.1), fov = 31.0, from = -0.30, to = 0.22),
        // the lead guitarist: the frontwoman's place is on his left
        Player.Skalpell to Orbit(far = 2.7, high = 1.35, at = Triple(0.0, 1.15, 0.1), fov = 38.0, from = -0.95, to = 0.50),
    ),
)
