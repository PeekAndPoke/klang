/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

// The sky's own light over the theatre of stone (KLANG-00509): a band of light along the horizon that fades into the
// dark above and follows the time of day, so the theatre's rim, the ruins and the trees stand against something, and
// "day" is not a lamp in a cellar. (Until then the sky was a night sky in every world.) Kept dim on purpose: this
// show's day is a late, dusty one, never a bright noon.

/**
 * The sky at one time of day: the colour along the [horizon] and straight up at the [zenith] (red, green, blue, each
 * 0 to 1, laid over the dark), how bright the stars are against it ([stars], 0 to 1), and where along the horizon
 * the light is strongest ([toward]: -1 behind the stage, where this show's sun stands; 1 behind the audience, where
 * the moon is; 0 all round alike), and how much of it is the stage as it was made ([made], 0 to 1), whose sky has no
 * light of its own.
 */
data class SkyColors(
    val horizon: Triple<Double, Double, Double>,
    val zenith: Triple<Double, Double, Double>,
    val stars: Double,
    val toward: Double,
    val made: Double,
)

/** The sky's light at a time of day. */
object SkyLight {
    /**
     * The sky at [world]. With no time of day (the stage as it was made) there is no band and the stars are as they
     * were.
     * - By day: a warm, dusty band behind the stage, a deep blue above, the stars faint.
     * - At night: a thin cold band, strongest under the moon.
     * - In the ember: a dull red low behind the stage.
     * - With the ghosts: next to nothing, the sky steps back for them.
     */
    fun at(world: WorldTime): SkyColors = SkyColors(
        horizon = Triple(
            WorldLight.blend(world, made = 0.0, day = 0.380, night = 0.040, ember = 0.190, ghosts = 0.012),
            WorldLight.blend(world, made = 0.0, day = 0.255, night = 0.058, ember = 0.036, ghosts = 0.016),
            WorldLight.blend(world, made = 0.0, day = 0.165, night = 0.110, ember = 0.014, ghosts = 0.026),
        ),
        zenith = Triple(
            WorldLight.blend(world, made = 0.0, day = 0.040, night = 0.003, ember = 0.016, ghosts = 0.0),
            WorldLight.blend(world, made = 0.0, day = 0.058, night = 0.005, ember = 0.003, ghosts = 0.0),
            WorldLight.blend(world, made = 0.0, day = 0.105, night = 0.012, ember = 0.003, ghosts = 0.0),
        ),
        stars = WorldLight.blend(world, made = 1.0, day = 0.22, night = 1.0, ember = 0.6, ghosts = 0.5),
        toward = WorldLight.blend(world, made = 0.0, day = -1.0, night = 0.7, ember = -1.0, ghosts = 0.0),
        made = WorldLight.blend(world, made = 1.0, day = 0.0, night = 0.0, ember = 0.0, ghosts = 0.0),
    )
}
