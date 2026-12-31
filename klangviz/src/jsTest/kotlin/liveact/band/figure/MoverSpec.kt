/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.band.members.Members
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
})
