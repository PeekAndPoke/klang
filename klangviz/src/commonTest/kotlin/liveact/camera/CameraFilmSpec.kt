/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.peekandpoke.klang.viz.liveact.band.Player

class CameraFilmSpec : StringSpec({

    val film = CameraFilm(
        length = 20,
        cues = listOf(
            Cue(bar = 0, shot = CueShot.Total),
            Cue(bar = 4, shot = CueShot.Portrait(Player.Rune)),
            Cue(bar = 8, shot = CueShot.Hands(Player.Rune)),
            Cue(bar = 12, shot = CueShot.DollyBack),
        ),
    )

    "the film is at the cue whose bar came last, as far through it as the bars say" {
        val start = film.at(0.0).shouldNotBeNull()

        start.cue shouldBe film.cues[0]
        start.index shouldBe 0
        start.u shouldBe 0.0

        val mid = film.at(6.0).shouldNotBeNull()

        mid.cue shouldBe film.cues[1]
        mid.index shouldBe 1
        mid.u shouldBe (0.5 plusOrMinus 1e-12)

        film.at(7.999).shouldNotBeNull().cue shouldBe film.cues[1]
        film.at(8.0).shouldNotBeNull().cue shouldBe film.cues[2]
    }

    "the last cue lasts to the film's end" {
        val end = film.at(16.0).shouldNotBeNull()

        end.cue shouldBe film.cues[3]
        end.u shouldBe (0.5 plusOrMinus 1e-12)
    }

    "where the song plays on, the film begins again, its cues counted on" {
        val again = film.at(26.0).shouldNotBeNull()

        again.cue shouldBe film.cues[1]
        again.index shouldBe 5
        again.u shouldBe (0.5 plusOrMinus 1e-12)
    }

    "before the song, or at a moment of no number, there is no cue (NaN-guard)" {
        film.at(-0.5).shouldBeNull()
        film.at(Double.NaN).shouldBeNull()
    }

    "the cue before is the one before it, at its end, also across a repeat; the first has none" {
        film.before(0).shouldBeNull()

        val before = film.before(2).shouldNotBeNull()

        before.cue shouldBe film.cues[1]
        before.index shouldBe 1
        before.u shouldBe 1.0

        film.before(4).shouldNotBeNull().cue shouldBe film.cues[3]
    }

    "a cue's chances lie between 0 and 1, and differ by cue and purpose" {
        for (index in 0 until 50) {
            for (salt in 1..5) {
                film.chance(seed = 7, index = index, salt = salt) shouldBeGreaterThanOrEqual 0.0
                film.chance(seed = 7, index = index, salt = salt) shouldBeLessThan 1.0
            }
        }

        film.chance(seed = 7, index = 3, salt = 1) shouldNotBe film.chance(seed = 7, index = 4, salt = 1)
        film.chance(seed = 7, index = 3, salt = 1) shouldNotBe film.chance(seed = 7, index = 3, salt = 2)
        film.chance(seed = 7, index = 3, salt = 1) shouldNotBe film.chance(seed = 8, index = 3, salt = 1)
    }

    "a film shows a player's hands only right after a portrait of them" {
        shouldThrow<IllegalArgumentException> {
            CameraFilm(length = 8, cues = listOf(Cue(bar = 0, shot = CueShot.Hands(Player.Rune))))
        }
        shouldThrow<IllegalArgumentException> {
            CameraFilm(
                length = 8,
                cues = listOf(Cue(bar = 0, shot = CueShot.Total), Cue(bar = 4, shot = CueShot.Hands(Player.Rune))),
            )
        }
        shouldThrow<IllegalArgumentException> {
            CameraFilm(
                length = 8,
                cues = listOf(
                    Cue(bar = 0, shot = CueShot.Portrait(Player.Klaue)),
                    Cue(bar = 4, shot = CueShot.Hands(Player.Rune)),
                ),
            )
        }
    }

    "a film begins at bar 0, its cues in order, the last before its end" {
        shouldThrow<IllegalArgumentException> { CameraFilm(length = 8, cues = emptyList()) }
        shouldThrow<IllegalArgumentException> { CameraFilm(length = 8, cues = listOf(Cue(bar = 1, shot = CueShot.Total))) }
        shouldThrow<IllegalArgumentException> {
            CameraFilm(length = 8, cues = listOf(Cue(bar = 0, shot = CueShot.Total), Cue(bar = 0, shot = CueShot.Reverse)))
        }
        shouldThrow<IllegalArgumentException> {
            CameraFilm(length = 8, cues = listOf(Cue(bar = 0, shot = CueShot.Total), Cue(bar = 8, shot = CueShot.Reverse)))
        }
    }

    "a cue on the stage has an angle to choose from" {
        shouldThrow<IllegalArgumentException> { CueShot.Angle(choices = emptyList()) }
    }
})
