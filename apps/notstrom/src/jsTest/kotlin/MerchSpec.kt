/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.Player

class MerchSpec : StringSpec({

    "22 shirts: each member's shadow in white and black, Sirene's also waist up, close, and towering in the wall's colours" {
        SHIRTS.size shouldBe 22
        SHIRTS.distinct().size shouldBe 22

        SHIRTS.map { it.name } shouldBe listOf(
            "Skalpell, shadow tee, white",
            "Skalpell, shadow tee, black",
            "Beben, shadow tee, white",
            "Beben, shadow tee, black",
            "Sirene, shadow tee, white",
            "Sirene, shadow tee, black",
            "Sirene, waist up, white",
            "Sirene, waist up, black",
            "Sirene, close, white",
            "Sirene, close, black",
            "Sirene, towering, slate",
            "Sirene, towering, red",
            "Sirene, towering, guitar, slate",
            "Sirene, towering, guitar, red",
            "Sirene, towering, trumpet, slate",
            "Sirene, towering, trumpet, red",
            "Wucht, shadow tee, white",
            "Wucht, shadow tee, black",
            "Rune, shadow tee, white",
            "Rune, shadow tee, black",
            "Klaue, shadow tee, white",
            "Klaue, shadow tee, black",
        )
    }

    "every member of the band is in the shop" {
        SHIRTS.map { it.player }.toSet() shouldBe Player.entries.toSet()
    }

    "each shirt has two pictures, unisex then women, and the unisex one as its thumbnail" {
        val shirt = Shirt(player = Player.Sirene, part = ShirtPart.Waist, colour = ShirtColour.Black)

        shirt.pictures shouldBe listOf(
            ShirtPicture(src = "shirts/sirene-waist-black-unisex.jpg", caption = "Unisex"),
            ShirtPicture(src = "shirts/sirene-waist-black-women.jpg", caption = "Women"),
        )
        shirt.thumbnail shouldBe "shirts/thumbs/sirene-waist-black-unisex.jpg"

        for (each in SHIRTS) {
            each.pictures.size shouldBe 2
            each.pictures.map { it.src }.distinct().size shouldBe 2
        }

        SHIRTS.flatMap { it.pictures }.map { it.src }.distinct().size shouldBe 44
    }

    "the gallery steps round at both ends" {
        pictureStep(at = 0, by = 1, count = 2) shouldBe 1
        pictureStep(at = 1, by = 1, count = 2) shouldBe 0
        pictureStep(at = 0, by = -1, count = 2) shouldBe 1
        pictureStep(at = 2, by = -1, count = 3) shouldBe 1
        pictureStep(at = 0, by = 1, count = 0) shouldBe 0
    }

    "one action figure of each member, each with what they play and a picture of its own" {
        FIGURES.map { it.player }.toSet() shouldBe Player.entries.toSet()
        FIGURES.size shouldBe Player.entries.size

        Figure(Player.Rune).words shouldBe "Action figure with marimba"
        Figure(Player.Rune).picture shouldBe "shop-pictures/figure-rune.jpg"
    }
})
