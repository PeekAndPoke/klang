/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.viz.liveact.band.Player

// The merch page (MerchPage): its words and its shirts, as a plain list. Pretend for now: no cart, nothing charged.

/** The start screen's quiet button to the merch page, and the page's name. */
const val BUY_MERCH = "Buy Merch"

/** The small note under the shirts: the shop is pretend. */
const val NOT_FOR_SALE = "Not for sale yet. The shirts and the figures are mock-ups, nothing here can be bought or charged."

/** The price each shirt is labelled with (a label only). */
const val SHIRT_PRICE = "29 EUR"

/** The price each action figure is labelled with (a label only). */
const val FIGURE_PRICE = "89 EUR"

/** What the open action figure says of itself. */
const val FIGURE_SAYS = "Drag to turn. The small switch on the back turns the eyes off and on."

/** What stands in an action figure's place where it could not be made. */
const val FIGURE_FAILED = "The figure did not load. Please reload the page."

/**
 * An action figure of [player] (the maintainer, 2027-01-01: "We need 'action figures' of the musicians in the shop"): on a
 * round base, with what they play in the band. Its picture is a still of the turning figure the shop opens.
 */
data class Figure(val player: Player) {
    val name: String get() = player.name

    /** "Action figure with lead guitar". */
    val words: String get() = "Action figure with " + playsIn(player).lowercase()

    /** The still in the shop's grid (`src/jsMain/resources/shop-pictures`). */
    val picture: String get() = "shop-pictures/figure-${player.key}.jpg"
}

/** Where the shirts' pictures lie, beside the page (`src/jsMain/resources/shirts`); the thumbnails in `thumbs/`. */
const val SHIRTS_DIR = "shirts/"

/**
 * The shop's one instrument, for fun (the maintainer, 2026-12-11): Rune's marimba with wings, out of stock at a
 * price no one pays. Its picture is drawn, not taken from the show; it lies in `src/jsMain/resources/shop-pictures`
 * (not `merch/`: a folder at the page's own path would be served instead of the page).
 */
object FlyingMarimba {
    const val NAME = "The Flying Marimba"
    const val PRICE = "9999.99 EUR"
    const val STOCK = "Out of stock"
    const val PICTURE = "shop-pictures/flying-marimba.svg"

    /** What the picture shows, for those who cannot see it (the name stands under it already). */
    const val PICTURE_SAYS = "A marimba with wings, flying"
}

/** What of a member's shadow a shirt carries: its key in the file names, and its words in the shirt's name. */
enum class ShirtPart(val key: String, val words: String) {
    /** The whole shadow, as it falls on the wall behind the band. */
    Full(key = "full", words = "shadow tee"),

    /** The shadow from the waist up. */
    Waist(key = "waist", words = "waist up"),

    /** The shadow close: head and chest. */
    Chest(key = "chest", words = "close"),

    /**
     * The whole wall, Sirene close to the lamp and so towering over the band's shadows, Wucht between her lower legs
     * (the maintainer, 2026-12-17: "what is really projected onto the wall when Sirene moves forward on the stage"):
     * with empty hands, looking at us, her eyes in her shadow.
     */
    Giant(key = "giant", words = "towering"),

    /** The same with a guitar. */
    GiantGuitar(key = "giant-guitar", words = "towering, guitar"),

    /** The same with her trumpet, turned away. */
    GiantTrumpet(key = "giant-trumpet", words = "towering, trumpet"),
}

/** A shirt's colour, its key in the file names and its word in the shirt's name. */
enum class ShirtColour(val key: String) {
    White(key = "white"),
    Black(key = "black"),

    /**
     * The back wall's own colour under the band's dark shadows (the maintainer, 2026-12-17: "The shirt colors could be
     * the back wall colors").
     */
    Slate(key = "slate"),

    /** The back wall's colour in the red ghost world. */
    Red(key = "red"),
}

/** The colours there are of [part]: white and black, but the whole wall on the wall's own colours. */
fun shirtColoursOf(part: ShirtPart): List<ShirtColour> = when (part) {
    ShirtPart.Full, ShirtPart.Waist, ShirtPart.Chest -> listOf(ShirtColour.White, ShirtColour.Black)
    ShirtPart.Giant, ShirtPart.GiantGuitar, ShirtPart.GiantTrumpet -> listOf(ShirtColour.Slate, ShirtColour.Red)
}

/** A shirt's cut: each shirt has a picture of each. */
enum class ShirtCut(val key: String, val words: String) {
    Unisex(key = "unisex", words = "Unisex"),
    Women(key = "women", words = "Women"),
}

/** One of a shirt's pictures: where it lies and what it shows. */
data class ShirtPicture(val src: String, val caption: String)

/** A shirt: [player]'s shadow, [part] of it, on [colour]. */
data class Shirt(val player: Player, val part: ShirtPart, val colour: ShirtColour) {

    /** The shirt's name: "Sirene, shadow tee, white". */
    val name: String get() = "${player.name}, ${part.words}, ${colour.key}"

    /** The shirt's pictures, one per cut, in [ShirtCut]'s order. */
    val pictures: List<ShirtPicture>
        get() = ShirtCut.entries.map { cut -> ShirtPicture(src = SHIRTS_DIR + file(cut), caption = cut.words) }

    /** The small picture in the shop's grid: the unisex cut's. */
    val thumbnail: String get() = SHIRTS_DIR + "thumbs/" + file(ShirtCut.Unisex)

    private fun file(cut: ShirtCut): String = "${player.key}-${part.key}-${colour.key}-${cut.key}.jpg"
}

/** The band in the shop's order. */
val MERCH_BAND: List<Player> = listOf(Player.Skalpell, Player.Beben, Player.Sirene, Player.Wucht, Player.Rune, Player.Klaue)

/**
 * What of [player]'s shadow there is on shirts: the whole shadow for everyone, for Sirene also waist up, close, and
 * towering over the band on the whole wall.
 */
fun shirtPartsOf(player: Player): List<ShirtPart> = when (player) {
    Player.Sirene -> listOf(
        ShirtPart.Full, ShirtPart.Waist, ShirtPart.Chest, ShirtPart.Giant, ShirtPart.GiantGuitar, ShirtPart.GiantTrumpet,
    )
    Player.Wucht, Player.Beben, Player.Skalpell, Player.Rune, Player.Klaue -> listOf(ShirtPart.Full)
}

/** The shop's shirts: each member, each part of their shadow, each of its colours ([shirtColoursOf]). */
val SHIRTS: List<Shirt> = MERCH_BAND.flatMap { player ->
    shirtPartsOf(player).flatMap { part ->
        shirtColoursOf(part).map { colour -> Shirt(player = player, part = part, colour = colour) }
    }
}

/** The shop's action figures: one of each member. */
val FIGURES: List<Figure> = MERCH_BAND.map { Figure(it) }

/** The picture [by] steps from [at] among [count] pictures, round at both ends (0 where there are none). */
fun pictureStep(at: Int, by: Int, count: Int): Int {
    if (count <= 0) {
        return 0
    }

    return ((at + by) % count + count) % count
}
