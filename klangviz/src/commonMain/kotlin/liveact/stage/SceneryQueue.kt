/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.lights.SceneSkill
import io.peekandpoke.klang.viz.liveact.lights.WorldVisits

/**
 * The song's scenery as the stage uses it (KLANG-00502, `Score.scenery`): a song's is handed over with the show's
 * time it is due from ([hand]), and it is used from the first moment at or after that where no visit of the scenery
 * before runs nor turns back ([WorldVisits.clear]), so a visit seen keeps its world and the ghosts their colour. The
 * first song's is handed over due from the start (no time at all) and taken at once, as no scenery has a visit.
 */
class SceneryQueue {
    /** The scenery in use: none until the first one is taken. */
    private var used: List<SceneSkill> = emptyList()

    /** The scenery handed over and the show's time from which it is due, until it is taken. */
    private var next: Pair<List<SceneSkill>, Double>? = null

    /** [scenery] is the song's from the show's time [from] (seconds) on, in place of one handed over and not yet taken. */
    fun hand(scenery: List<SceneSkill>, from: Double) {
        next = scenery to from
    }

    /** The scenery in use at the show's time [t] of the show of [seed], taking the one handed over where it is due. */
    fun at(t: Double, seed: Int): List<SceneSkill> {
        next?.let { (scenery, from) ->
            // NaN-guard: at a time of no number the comparison is false, and the scenery waits for a time that is one
            if (t >= from && WorldVisits.clear(t = t, seed = seed, scenery = used)) {
                used = scenery
                next = null
            }
        }

        return used
    }
}
