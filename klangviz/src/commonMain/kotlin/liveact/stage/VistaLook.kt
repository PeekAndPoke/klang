/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches
import io.peekandpoke.klang.viz.liveact.lights.SkyColors

/**
 * What lies behind the fence (`?vista=sea`, [Switch.Vista], KLANG-00509): the dark surface behind the band as made
 * ([Wall]), or the surface opened into a land seen in depth, in mist ([Sea], [Peaks], [Forest], [Abbey]; the
 * maintainer, 2026-12-11: "The 'wall' behind the fence could turn transparent to show the scenery"). [word] is its
 * name in the address, [kind] its number in the shader (0 the wall).
 */
enum class VistaLook(val word: String, val kind: Int) {
    /** The dark surface as made. */
    Wall("wall", 0),

    /** A sea far below, a path of light on it under the sun, dark headlands to either side. */
    Sea("sea", 1),

    /** Ridge behind ridge of mountains, paler the farther, a sea of cloud in the valleys. */
    Peaks("peaks", 2),

    /** Tall bare trunks in a misty wood, rank behind rank, light falling in shafts. */
    Forest("forest", 3),

    /** The ruin of an abbey in the mist, its great window lit from behind. */
    Abbey("abbey", 4);

    companion object {
        /** What the address asks for: `?vista=` one of the words; any other value, or none, [Wall]. */
        fun of(switches: Switches): VistaLook = entries.firstOrNull { it.word == switches[Switch.Vista] } ?: Wall
    }
}

/**
 * How far the wall behind the fence is open, frame by frame ([follow]), and which land it shows ([shown]): the one
 * chosen, or while the wall closes, the one it closes over. One asked for by the address is open from the first frame.
 */
class VistaOpening {
    /** How far the wall is open, 0 (closed) to 1; below 0 before the first frame. */
    var open: Double = -1.0
        private set

    /** The land the opened wall shows: the last one chosen ([VistaLook.Wall] before any was). */
    var shown: VistaLook = VistaLook.Wall
        private set

    /** The wall [dt] seconds on, with [chosen] chosen now; gives how far it is open. */
    fun follow(chosen: VistaLook, dt: Double): Double {
        val wanted = chosen != VistaLook.Wall

        if (wanted) {
            shown = chosen
        }

        open = if (open < 0.0) {
            if (wanted) 1.0 else 0.0
        } else {
            Vista.follow(from = open, open = wanted, dt = dt)
        }

        return open
    }
}

/**
 * How the wall opens and closes, and the mist's colour the land behind it lies in.
 */
object Vista {
    /** How long the wall takes to open all the way (or to close), in seconds. */
    const val OPENING = 6.0

    /**
     * How far the wall is open after [dt] seconds more, from [from] (0 closed, 1 open), going toward [open]: evenly,
     * all the way in [OPENING] seconds.
     */
    fun follow(from: Double, open: Boolean, dt: Double): Double {
        val step = dt / OPENING

        return if (open) {
            minOf(1.0, from + step)
        } else {
            maxOf(0.0, from - step)
        }
    }

    /**
     * The mist's colour (red, green, blue) at the time of day [sky] says: its band along the horizon, brighter (the
     * mist is lit from within by the light it scatters); where the sky has no band (the stage as made), a cold
     * moonlit grey.
     */
    fun mist(sky: SkyColors): Triple<Double, Double, Double> {
        val (r, g, b) = sky.horizon

        if (r + g + b < 1e-6) {
            return MOONLIT
        }

        return Triple(r * GAIN, g * GAIN, b * GAIN)
    }

    /** How much brighter the mist is than the sky's band. */
    const val GAIN = 1.1

    /** The mist where the sky has no band. */
    val MOONLIT = Triple(0.055, 0.072, 0.11)
}
