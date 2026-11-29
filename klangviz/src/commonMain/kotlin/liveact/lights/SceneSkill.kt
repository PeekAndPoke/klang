/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.peekandpoke.klang.viz.liveact.stage.WorldLook

/**
 * What the stage can do in a song (KLANG-00502; the maintainer, 2026-11-29: "the 'worlds' should be somehow scenery
 * skills"): the stage's counterpart of a member's skills (`Skill`), plain data, listed on the song's score
 * (`Score.scenery`). A song without one does not have it, as a member without a skill does not do it.
 *
 * What a scene skill does is its own; when it acts is its timing's. For now there is one timing, by chance in the
 * visits' rounds ([WorldVisits]); a cue at a bar of the song, as the camera's film has (`CameraFilm`), is the other
 * kind a song may want later (the light of Kokon's held breath, say).
 */
sealed interface SceneSkill

/**
 * A world that visits (the maintainer, 2026-11-29, of the glow: "make it a scene lighting skill"): now and then, where
 * the world drifts, the stage turns to [world] for a while and back to where the drift is ([WorldVisits]). Which of a
 * song's visits comes in a round goes by the show's seed, each as often as its [weight] says against the others.
 *
 * Only a world that is a place to go: not [WorldLook.Off] (the stage as made, no world) and not [WorldLook.Drift]
 * (what the visits leave and come back to).
 */
data class WorldVisit(val world: WorldLook, val weight: Double = 1.0) : SceneSkill {
    init {
        require(world != WorldLook.Off && world != WorldLook.Drift) { "No visit of the world '${world.word}'" }
        // NaN-guard: a weight of no number fails the comparison and is refused
        require(weight > 0.0 && weight.isFinite()) { "A visit's weight is a number above 0: $weight" }
    }

    companion object {
        /**
         * The ghosts (KLANG-00478; the maintainer, 2026-11-21: "would be nice if they would appear in the three
         * different colors, but not too often"): the stage dark, all the light behind the fence, in their three
         * colours in turn ([WorldVisits.light]).
         */
        val GHOSTS = WorldVisit(world = WorldLook.Ghosts)

        /** The glow: almost dark, and the band's hands, strings and markings glow (`WorldLook.Glow`). */
        val GLOW = WorldVisit(world = WorldLook.Glow)
    }
}
