/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

/** The quiet link on the start screen to the team's page ([TeamPage]). */
const val MEET_THE_TEAM = "Meet the team"

/** The team page's headline (the maintainer, 2026-12-17: "Headline something like 'Join the band?!'"). */
const val JOIN_THE_BAND = "Join the band?!"

/** The line under the headline. */
const val TEAM_SAYS = "Behind the stage there is another one, and most of its places are still empty."

/** The label on an open position's card. */
const val OPEN_POSITION = "Open position"

/**
 * One card of the team page: who (or which place), what they do, and a line about it. A place nobody has yet has
 * [OPEN_POSITION] as its role.
 */
data class TeamMember(val name: String, val role: String, val says: String) {
    /** Whether nobody has this place yet. */
    val open: Boolean get() = role == OPEN_POSITION
}

/**
 * The team, in the page's order (the maintainer, 2026-12-17): the one who is here, then the open positions.
 */
val TEAM: List<TeamMember> = listOf(
    TeamMember(
        name = "PeekAndPoke",
        role = "Initiator",
        says = "Started it, and keeps saying what the band should do next.",
    ),
    TeamMember(
        name = "Riff-Writer",
        role = OPEN_POSITION,
        says = "Writes what the band plays. The songs are code here; the riffs still come from a person.",
    ),
    TeamMember(
        name = "Lore-Writer",
        role = OPEN_POSITION,
        says = "Who raised the old stones, and why do the shadows have eyes? Somebody has to know.",
    ),
    TeamMember(
        name = "Gfx-Coder / Artist",
        role = OPEN_POSITION,
        says = "Shaders, lands and light: a sea, a desert, a sky, each out of a few lines.",
    ),
    TeamMember(
        name = "Painter / Art Director",
        role = OPEN_POSITION,
        says = "Holds the look in one hand: concept art, colours, the shirts.",
    ),
    TeamMember(
        name = "LowLevel-Coder",
        role = OPEN_POSITION,
        says = "Makes the engine under the music fast, and keeps it that way.",
    ),
)
