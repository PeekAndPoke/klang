/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.band.Player

// What a look of the camera shows, and the looks it chooses from, in plain numbers: the camera's choice of a look
// (see chooseLook) works on these. Where a look puts the camera in the world, the choreography works out.

/** A fixed place of the camera, in plain numbers: where it is, what it looks at, the lens. */
data class Placement(
    val pos: Triple<Double, Double, Double>,
    val at: Triple<Double, Double, Double>,
    val fov: Double,
)

/** What a look shows: the stage from another angle, one player, or one player's hands. */
sealed class Subject {
    /** The player looked at; null for the stage. */
    abstract val player: Player?

    /** What it shows, in words (for the line at the top). */
    abstract val words: String

    /** The stage from [angle]. */
    class Angle(val angle: Placement) : Subject() {
        override val player: Player? get() = null

        override val words: String
            get() = when {
                angle === STADIUM -> "stadium"
                angle === REVERSE -> "reverse total"
                else -> "the stage from elsewhere"
            }
    }

    /** The [player], by [look] (in the player's own space). */
    class OnPlayer(override val player: Player, val look: Placement) : Subject() {
        override val words: String get() = player.key
    }

    /** The [player]'s hands up close, by [look]: only right after a portrait of them (KLANG-00498). */
    class OnHands(override val player: Player, val look: HandLook) : Subject() {
        override val words: String get() = "${look.words} of ${player.key}"
    }
}

/**
 * Looks at a player who stands, in the player's own space (x to their left, y up, z ahead of them): where the camera
 * is, what it looks at, the lens.
 */
val STANDING_LOOKS: List<Placement> = listOf(
    Placement(pos = Triple(0.7, 0.75, 2.4), at = Triple(0.0, 1.20, 0.1), fov = 42.0),       // from below, in front
    Placement(pos = Triple(2.0, 1.45, 0.9), at = Triple(0.0, 1.15, 0.2), fov = 38.0),       // from their left
    Placement(pos = Triple(-0.9, 1.55, 1.7), at = Triple(0.0, 1.30, 0.1), fov = 30.0),      // close on head and hands
    Placement(pos = Triple(-1.9, 1.1, 1.3), at = Triple(0.0, 1.10, 0.2), fov = 40.0),       // from their right, low
)

/**
 * Looks at a player who sits cross-legged on the floor (KLANG-00481), as [STANDING_LOOKS]: lower, and aimed at the
 * head and the hands of one who sits (the maintainer, 2026-11-23: "when the musicians are sitting we need to adjust
 * the direct shots of them, we are now aiming over their heads").
 */
val SITTING_LOOKS: List<Placement> = listOf(
    Placement(pos = Triple(0.6, 0.30, 2.1), at = Triple(0.0, 0.55, 0.1), fov = 42.0),       // from the floor, in front
    Placement(pos = Triple(1.9, 0.75, 0.9), at = Triple(0.0, 0.50, 0.2), fov = 38.0),       // from their left
    Placement(pos = Triple(-0.8, 0.90, 1.6), at = Triple(0.0, 0.62, 0.1), fov = 30.0),      // close on head and hands
    Placement(pos = Triple(-1.8, 0.45, 1.3), at = Triple(0.0, 0.48, 0.2), fov = 40.0),      // from their right, low
)

/** Looks at the one behind the drum kit, as [STANDING_LOOKS]: they follow whoever the cast seats there. */
val KIT_LOOKS: List<Placement> = listOf(
    Placement(pos = Triple(1.2, 1.0, 3.1), at = Triple(0.0, 0.95, 0.4), fov = 40.0),        // over the kick drum
    Placement(pos = Triple(-1.1, 2.2, -1.5), at = Triple(0.0, 0.85, 0.7), fov = 55.0),      // over the shoulder, down on the kit
    Placement(pos = Triple(2.4, 1.25, 0.7), at = Triple(0.0, 0.95, 0.4), fov = 38.0),       // from their left
)

/** Looks at the one at the marimba, as [STANDING_LOOKS]: they follow whoever the cast puts there. */
val MARIMBA_LOOKS: List<Placement> = listOf(
    Placement(pos = Triple(0.2, 2.2, 2.3), at = Triple(0.0, 0.90, 0.5), fov = 42.0),        // down on the bars
    // along the bars, low, from before the rhythm guitarist (in Der Schmetterling's places): his guitar at the
    // picture's edge, and the marimba's player is seen (from beside him he stood before them, and the camera in his
    // guitar)
    Placement(pos = Triple(1.6, 0.95, 2.1), at = Triple(0.0, 1.05, 0.5), fov = 38.0),
    Placement(pos = Triple(-0.8, 1.5, 2.2), at = Triple(0.0, 1.25, 0.2), fov = 32.0),
)

/**
 * The looks at [player] who stands: [KIT_LOOKS] where they are the drummer ([kit], the cast's), [MARIMBA_LOOKS] where
 * they play the [marimba] (the cast's), else [STANDING_LOOKS].
 */
fun looksOf(player: Player, kit: Player?, marimba: Player?): List<Placement> = when (player) {
    kit -> KIT_LOOKS
    marimba -> MARIMBA_LOOKS
    else -> STANDING_LOOKS
}

/** The stadium shot: from far back and high in the audience, the whole stage small above a field of held-up lights. */
/**
 * Further back, lower and looking higher (from 11 m up 46 m off, looking down at the ground before the stage, until
 * 2026-12-11), now the theatre is shallow: the stage in the picture's middle and the land behind it above (the
 * maintainer: "the FOH camera angle could be further back and lower, but aiming higher so that the stage gets more
 * centered vertically and more of the vista would be visible").
 */
val STADIUM: Placement = Placement(pos = Triple(4.0, 9.4, 56.0), at = Triple(0.0, 3.0, 0.0), fov = 30.0)

/**
 * The reverse total: from behind the drummer, over his left shoulder, the band from the back and the audience's
 * lights before it (the maintainer, 2026-11-17: "so the crowd can be seen for longer").
 *
 * Wider and looking a little up (it looked down, 40 degrees high, until 2026-12-11), so the land and the sky over the
 * theatre fill the upper half of the picture (the maintainer: "we need a different camera angle ... so we can also
 * show some 'stuff' of the vista when looking from the stage").
 */
val REVERSE: Placement = Placement(pos = Triple(1.1, 2.4, -4.6), at = Triple(-0.8, 3.3, 12.0), fov = 52.0)

/**
 * The stage from elsewhere. The looks from a side stand far enough back and near enough to the middle that nobody
 * hides another: from further out, the player at that end stood before the two behind them (the maintainer,
 * 2026-11-22: "we need to watch out that all band members are fully visible"). Each has a twin from the floor.
 */
val ANGLES: List<Placement> = listOf(
    Placement(pos = Triple(-3.8, 1.4, 9.0), at = Triple(0.3, 1.0, 0.4), fov = 40.0),        // from the left
    Placement(pos = Triple(0.0, 5.6, 7.4), at = Triple(0.0, 0.6, 0.6), fov = 38.0),         // from above
    Placement(pos = Triple(4.2, 1.5, 9.0), at = Triple(-0.3, 1.0, 0.4), fov = 40.0),        // from the right
    Placement(pos = Triple(0.0, 0.45, 6.6), at = Triple(0.0, 1.5, 0.0), fov = 44.0),        // from the floor
    STADIUM,                                                                                // from far back in the audience
    // more from the floor (the maintainer, 2026-11-21: "we could have more and different floor-shots"), a hand's
    // breadth over the mirror floor, so half the picture is the band's reflection; all of them stand outside where the
    // trumpet player strolls (her big loop comes to 4.75 m before the stage's middle and 3.6 m to either side). After
    // the ones above, which the keys and the looks' pinned choices know by their place in the list.
    Placement(pos = Triple(-3.8, 0.30, 9.0), at = Triple(0.3, 1.3, 0.4), fov = 42.0),       // from the floor, from the left
    Placement(pos = Triple(4.2, 0.30, 9.0), at = Triple(-0.3, 1.3, 0.4), fov = 42.0),       // from the floor, from the right
    // (at 12.5, behind the front lamp, so the band's shadows show; it stood at 10.5, where the lamp now stands)
    Placement(pos = Triple(0.6, 0.25, 12.5), at = Triple(0.0, 1.1, 0.0), fov = 29.0),       // from the floor, far and wide
    Placement(pos = Triple(-1.4, 0.20, 6.0), at = Triple(0.3, 1.7, 0.0), fov = 50.0),       // from the floor, looking up steeply
    // from further away, so the surroundings left and right of the stage are in the picture (the maintainer,
    // 2026-11-22: "a wide total ... one angle from left ... and one from the right mirrored")
    Placement(pos = Triple(0.0, 2.6, 19.0), at = Triple(0.0, 2.2, 0.0), fov = 35.0),        // the wide total
    Placement(pos = Triple(-5.5, 2.2, 18.0), at = Triple(3.0, 3.0, -8.0), fov = 35.0),      // wide, from the left
    Placement(pos = Triple(5.5, 2.2, 18.0), at = Triple(-3.0, 3.0, -8.0), fov = 35.0),      // wide, from the right
)

/**
 * The players in the order the camera tries them, and the keys 1 to 6 choose them. A choice of the show, not of the
 * stage plot: it names the members (one of the three orders, KLANG-00544), and a seed's choice goes by it, so it
 * stays as it is.
 */
val ORDER: List<Player> = listOf(Player.Wucht, Player.Skalpell, Player.Sirene, Player.Beben, Player.Klaue, Player.Rune)
