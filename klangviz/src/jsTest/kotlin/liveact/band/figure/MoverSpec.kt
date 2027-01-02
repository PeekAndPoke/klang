/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.band.members.Members
import io.peekandpoke.klang.viz.liveact.song.Song
import io.peekandpoke.klang.viz.liveact.sound.RecordedMusic
import kotlin.math.max

class MoverSpec : StringSpec({

    // The maintainer, 2026-12-31: "the nods sometimes set in and the almost stop. There should be more continuity": one
    // player's nod fell to a third within a bar, another's was left out two or three beats in a row.
    "whoever plays on evenly nods on: no bar's nods fall to under half of the bar's before" {
        for ((player, member) in Members.ALL) {
            for (seed in 1..4) {
                val character = member.character
                val mover = Mover(show = Show(seed = seed), seed = character.seed, traits = character.traits)

                // (the mean over a bar of the head's nod, in steps of an eighth of a beat)
                val bars = List(300) { bar ->
                    (0 until 32).sumOf { step ->
                        val nod = mover.nod(beat = bar * 4 + step / 8.0, lively = 0.75, fresh = 0.0)

                        nod * mover.parts.head
                    } / 32
                }

                for (i in 1 until bars.size) {
                    withClue("$player, show $seed, bar $i: ${bars[i - 1]}, then ${bars[i]}") {
                        bars[i] / max(1e-9, bars[i - 1]) shouldBeGreaterThan 0.5
                    }
                }
            }
        }
    }

    // The maintainer, 2027-01-01: "the nods are a bit too fast, which makes the figures look small", and of none on the beats
    // between: "Is it possible to have half intensity nods inbetween?"
    "at a quick beat every beat has its nod, the bar's second and fourth half as deep, in a fast run too" {
        for ((player, member) in Members.ALL) {
            val character = member.character
            // (without a song the beat is 120 a minute)
            val mover = Mover(show = Show(seed = 3), seed = character.seed, traits = character.traits)

            for (lively in listOf(0.2, 1.0)) {
                // the deepest moment round each beat, and the highest the head comes before the next
                val deep = List(400) { beat -> (-4..4).maxOf { mover.nod(beat = beat + it / 16.0, lively = lively, fresh = 0.0) } }
                val up = List(400) { beat -> (4..12).minOf { mover.nod(beat = beat + it / 16.0, lively = lively, fresh = 0.0) } }
                val strong = deep.filterIndexed { i, _ -> i % 2 == 0 }.average()
                val between = deep.filterIndexed { i, _ -> i % 2 == 1 }.average()

                withClue("$player, lively $lively: $between beside $strong, up to ${up.average()}") {
                    (between / strong in 0.42..0.58) shouldBe true
                    between shouldBeGreaterThan 2 * up.average()
                }
            }
        }
    }

    "at a slow beat a headbanger's nods between are his own, nearly as deep as the strong ones" {
        // Kokon's pace, 76 beats a minute
        val slow = RecordedMusic(song = Song(rpm = 19.0, startsAt = 0.0), loudness = null)
        val character = Members.of(Player.Klaue).character
        val mover = Mover(show = Show(seed = 3, music = slow), seed = character.seed, traits = character.traits)
        val deep = List(400) { beat -> (-4..4).maxOf { mover.nod(beat = beat + it / 16.0, lively = 0.2, fresh = 0.0) } }
        val strong = deep.filterIndexed { i, _ -> i % 2 == 0 }.average()
        val between = deep.filterIndexed { i, _ -> i % 2 == 1 }.average()

        between / strong shouldBeGreaterThan 0.75
    }
})
