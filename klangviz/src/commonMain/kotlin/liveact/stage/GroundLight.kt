/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/**
 * The land's light on the ground at the fence, from behind the stage outward (the maintainer, 2026-12-29, of the black
 * strip between the stage and the land: "Yes the black gap can be lighted. But must turn dark again when the fence turns
 * opaque"). An exception to "a land never lights the theatre" (KLANG-00517), and only there: the shaders end it before
 * the stage's rim (`GROUND_LIGHT_GLSL`).
 */
object GroundLight {
    /** How much of the light along the horizon, of the sky over it and of the mist lies on the ground. */
    const val GLOW = 0.17
    const val SKY = 0.36
    const val MIST = 0.10

    /** How far the wall is open before any of it falls on the theatre's side: the wall opens from its top down. */
    const val FROM = 0.5

    /** The light's colour, as the land's [sky] is at the hour. */
    fun of(sky: LandSky): Triple<Double, Double, Double> = Triple(
        GLOW * sky.glow.first + SKY * sky.low.first + MIST * sky.mist.first,
        GLOW * sky.glow.second + SKY * sky.low.second + MIST * sky.mist.second,
        GLOW * sky.glow.third + SKY * sky.low.third + MIST * sky.mist.third,
    )

    /**
     * How much of the land's light comes through the fence, 0 to 1: with the wall [open] that far (0 to 1) and the fog
     * before the land as thick as [veil] (0 to 1); none while either hides the land.
     */
    fun through(open: Double, veil: Double): Double {
        val wide = (open - FROM) / (1.0 - FROM)

        // NaN-guard: no number lets no light through
        if (!(wide > 0.0) || !(veil < 1.0)) {
            return 0.0
        }

        val x = wide.coerceAtMost(1.0)

        return x * x * (3.0 - 2.0 * x) * (1.0 - veil.coerceAtLeast(0.0))
    }
}
