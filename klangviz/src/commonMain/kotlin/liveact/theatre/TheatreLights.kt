/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.theatre

import io.peekandpoke.klang.viz.liveact.Follower

/**
 * What burns at the theatre's aisles, as the land behind the fence has it (KLANG-00526; the maintainer, 2026-12-15:
 * "On the space ship the lanterns in the audience must not be fires. Open fire on a spaceship, not a good idea. I think
 * some blue or orange glowing crystals would be nice ... Also the lighting of the theater has to react to the color of
 * the torches"): fire in an iron basket ([Fire], every land but space, its light the warm orange it always had), or a
 * cluster of glowing crystals in it, [crystals] their colour at full strength (red, green, blue, 0 to 1), which the
 * stone, the walls and the water take on.
 */
data class TheatreLights(val crystals: Triple<Double, Double, Double>?) {
    companion object {
        /** Fire, as it always burned. */
        val Fire = TheatreLights(crystals = null)

        /** Crystals glowing a cool blue, the space ship's own light (the maintainer, 2026-12-15: "start with blue"). */
        val BlueCrystals = TheatreLights(crystals = Triple(0.35, 0.65, 1.0))
    }
}

/**
 * How far the theatre's lights have turned to crystals, frame by frame ([follow]): the fires stand before the fence, in
 * plain view, where no fog hides a change, so the flames die down while the crystals grow, over [TURN] seconds, and
 * the light on the stone and the water turns with them (the review of 2026-12-15: a cut in one frame was seen in every
 * wide shot). [share] 0 is fire, 1 crystals; [hue] the crystals' colour, kept while they go, so they fade in their own.
 * A [Follower]: it steps by the show's time, and a settling frame (the first, a jump in time) is where it is asked to
 * be at once.
 */
class TheatreLightsFade : Follower {
    /** 0 fire, 1 crystals. */
    var share: Double = 0.0
        private set

    /** The colour of the crystals coming or going (none before any were asked for). */
    var hue: Triple<Double, Double, Double>? = null
        private set

    /** One frame [dt] seconds on, toward [to]; [to] at once where it [settle]s (its first frame too). */
    fun follow(to: TheatreLights, dt: Double, settle: Boolean = false) {
        val wanted = to.crystals

        if (wanted != null) {
            hue = wanted
        }

        val goal = if (wanted != null) 1.0 else 0.0

        if (settle) {
            share = goal

            return
        }

        // NaN-guard: a frame of no number moves nothing (every comparison with it is false, so the step is 0)
        val step = if (dt > 0.0) dt / TURN else 0.0

        share = if (share < goal) minOf(goal, share + step) else maxOf(goal, share - step)
    }

    companion object {
        /** How long the change from fire to crystals, or back, takes, in seconds. */
        const val TURN = 2.0
    }
}
