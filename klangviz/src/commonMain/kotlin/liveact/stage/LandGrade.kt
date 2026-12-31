/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.lights.SkyColors

/**
 * A land's sky at an hour, as its shaders take it ([LandGrade.of]): the [mist] between its things, its sky [low] over
 * the horizon and [high] up, and the [glow] along the horizon (black: none).
 */
data class LandSky(
    val mist: Triple<Double, Double, Double>,
    val low: Triple<Double, Double, Double>,
    val high: Triple<Double, Double, Double>,
    val glow: Triple<Double, Double, Double>,
)

/**
 * A land's palette (`klangviz/ref/style.md`, "Colour makes the depth"): two main colours, one cool and one warm, which
 * meet at the horizon. The hour's sky is one for all lands, a warm grey, and a land that takes it as it is looks black
 * and white; so [of] turns it into the land's own, each part about as bright as the hour made it:
 * - [mist], [low], [high]: the cool side, the haze between the things, the sky over the horizon and straight up;
 * - [glow]: the warm side, the light low over the horizon, which the farthest things take on; as warm as the hour lets it
 *   be (by night little, the moon is cold), [glowBright] times as bright as the mist;
 * - [calm]: how strongly a bright hour is held back, so the land stays darker than the stage at every hour.
 * - [dusk]: how much light of its own the land's sky has where the stage as made has none (black): a late dusk.
 *
 * Cost: a few products a frame where the land's sky is handed over (`Fence.vista`); in the picture two exponentials, a power
 * and two square roots for a pixel of sky (`vGlowAt`), and as much again for one of land in the haze (`vHaze`).
 */
data class LandGrade(
    val mist: Tone = Tone.none,
    val low: Tone = Tone.none,
    val high: Tone = Tone.none,
    val glow: Tone = Tone.none,
    val glowBright: Double = 0.0,
    val dusk: Double = 0.0,
    val calm: Double = 0.0,
) {

    /** The land's sky at the hour [sky] says. */
    fun of(sky: SkyColors): LandSky {
        val haze = Vista.mist(sky)
        val own = dusk * sky.made
        // the brighter the hour, the more of it is held back; a dark one stays as it is
        val held = 1.0 / (1.0 + calm * (0.3 * haze.first + 0.55 * haze.second + 0.15 * haze.third))
        val cold = sky.toward.coerceIn(0.0, 1.0)
        val warmth = glow.copy(share = glow.share * (1.0 - NIGHT_COLD * cold))
        val (r, g, b) = warmth.of(haze)
        val bright = glowBright * (1.0 - NIGHT_DIM * cold) * held

        return LandSky(
            mist = scaled(mist.of(haze), by = held),
            low = scaled(low.of(lit(sky.horizon, by = own * DUSK_LOW)), by = held),
            high = scaled(high.of(lit(sky.zenith, by = own * DUSK_HIGH)), by = held),
            glow = scaled(Triple(r, g, b), by = bright),
        )
    }

    /** [colour], [by] times as bright. */
    private fun scaled(colour: Triple<Double, Double, Double>, by: Double): Triple<Double, Double, Double> =
        Triple(colour.first * by, colour.second * by, colour.third * by)

    /** [colour] with a grey light [by] more. */
    private fun lit(colour: Triple<Double, Double, Double>, by: Double): Triple<Double, Double, Double> =
        Triple(colour.first + by, colour.second + by, colour.third + by)

    /** A colour to turn toward ([red], [green], [blue]; only their ratio counts) and how far, 0 (not at all) to 1. */
    data class Tone(val red: Double, val green: Double, val blue: Double, val share: Double) {
        /** [colour] turned toward this tone by its [share], as bright as it was ([brightness]). */
        fun of(colour: Triple<Double, Double, Double>): Triple<Double, Double, Double> {
            val own = brightness(red, green, blue)

            // NaN-guard: a tone of no brightness or no number turns nothing
            if (!(own > 0.0) || !(share > 0.0)) {
                return colour
            }

            val by = brightness(colour.first, colour.second, colour.third) / own
            val far = share.coerceAtMost(1.0)

            return Triple(
                colour.first + (red * by - colour.first) * far,
                colour.second + (green * by - colour.second) * far,
                colour.third + (blue * by - colour.third) * far,
            )
        }

        companion object {
            /** No tone: the colour stays as it is. */
            val none = Tone(red = 1.0, green = 1.0, blue = 1.0, share = 0.0)

            /** How bright a colour is to the eye, linear. */
            fun brightness(red: Double, green: Double, blue: Double): Double = 0.3 * red + 0.55 * green + 0.15 * blue
        }
    }

    companion object {
        /** How much of a glow's warmth, and of its brightness, the night takes (its light is the moon's). */
        const val NIGHT_COLD = 1.2
        const val NIGHT_DIM = 0.35

        /** How bright a late dusk stands over the horizon and straight up, where a land has one ([dusk] 1). */
        const val DUSK_LOW = 0.085
        const val DUSK_HIGH = 0.022

        /** A land that takes the hour's sky as it is. */
        val none = LandGrade()

        /** The sea: deep teal and amber. */
        private val ocean = LandGrade(
            mist = Tone(red = 0.42, green = 1.00, blue = 1.05, share = 0.75),
            low = Tone(red = 0.36, green = 0.98, blue = 1.10, share = 0.9),
            high = Tone(red = 0.10, green = 0.72, blue = 1.15, share = 1.0),
            glow = Tone(red = 2.30, green = 1.02, blue = 0.26, share = 1.0),
            glowBright = 2.6,
            dusk = 1.0,
            calm = 2.6,
        )

        /** The peaks: cold blue and copper. */
        private val peaks = LandGrade(
            mist = Tone(red = 0.55, green = 0.92, blue = 1.50, share = 0.75),
            low = Tone(red = 0.50, green = 0.85, blue = 1.70, share = 0.85),
            high = Tone(red = 0.16, green = 0.55, blue = 1.90, share = 1.0),
            glow = Tone(red = 2.35, green = 0.98, blue = 0.27, share = 1.0),
            glowBright = 3.0,
            dusk = 1.0,
            calm = 2.6,
        )

        /** The forest: blue green and rust; its glow low and weak, a fire behind the mist more than a sky. */
        private val woods = LandGrade(
            mist = Tone(red = 0.44, green = 1.02, blue = 1.10, share = 0.9),
            low = Tone(red = 0.38, green = 1.00, blue = 1.10, share = 0.95),
            high = Tone(red = 0.15, green = 0.80, blue = 1.15, share = 1.0),
            glow = Tone(red = 1.75, green = 1.00, blue = 0.55, share = 0.75),
            glowBright = 0.95,
            dusk = 0.6,
            calm = 2.6,
        )

        /** The ruins: night blue and a late orange. */
        private val ruins = LandGrade(
            mist = Tone(red = 0.55, green = 0.85, blue = 1.50, share = 0.75),
            low = Tone(red = 0.45, green = 0.75, blue = 1.70, share = 0.9),
            high = Tone(red = 0.14, green = 0.45, blue = 1.90, share = 1.0),
            glow = Tone(red = 2.30, green = 0.92, blue = 0.30, share = 0.95),
            glowBright = 2.4,
            dusk = 0.9,
            calm = 2.6,
        )

        /** The desert: dusty violet and ochre; its mist stays the hour's own warm dust, since its dunes fade into it. */
        private val desert = LandGrade(
            low = Tone(red = 0.90, green = 0.78, blue = 1.40, share = 0.75),
            high = Tone(red = 0.34, green = 0.46, blue = 1.90, share = 1.0),
            glow = Tone(red = 1.80, green = 1.05, blue = 0.45, share = 0.9),
            glowBright = 2.2,
            dusk = 0.8,
            calm = 2.0,
        )

        /**
         * The shadow theatre: cold at every hour ("Basically a mirror of the theater behind the fence, but with cold
         * colors"). Its mist and its sky took the day's warm beige, and the cold was gone.
         */
        private val shadowTheatre = LandGrade(
            mist = Tone(red = 0.50, green = 0.90, blue = 1.70, share = 0.85),
            low = Tone(red = 0.42, green = 0.88, blue = 1.90, share = 0.9),
            high = Tone(red = 0.62, green = 0.60, blue = 2.10, share = 1.0),
            glow = Tone(red = 0.52, green = 1.00, blue = 1.45, share = 1.0),
            glowBright = 1.5,
        )

        /** The garden: a fresh blue green and a rose gold; the mist cool and light, so the meadow stays green in it. */
        private val garden = LandGrade(
            mist = Tone(red = 0.50, green = 1.02, blue = 0.86, share = 0.95),
            low = Tone(red = 0.34, green = 0.98, blue = 0.98, share = 1.0),
            high = Tone(red = 0.08, green = 0.72, blue = 1.15, share = 1.0),
            glow = Tone(red = 2.25, green = 1.12, blue = 0.52, share = 1.0),
            glowBright = 2.4,
            dusk = 0.9,
            calm = 1.7,
        )

        /** The grade of the land [look]; the closed wall, the tour and space (no air, no haze) have none. */
        fun of(look: VistaLook): LandGrade = when (look) {
            VistaLook.Ocean -> ocean
            VistaLook.Peaks -> peaks
            VistaLook.Woods -> woods
            VistaLook.Ruins -> ruins
            VistaLook.Desert -> desert
            VistaLook.ShadowTheatre -> shadowTheatre
            VistaLook.Garden -> garden
            VistaLook.Wall, VistaLook.Spaceship, VistaLook.Tour -> none
        }
    }
}
