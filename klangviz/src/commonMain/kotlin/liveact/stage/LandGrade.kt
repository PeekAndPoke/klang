/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/**
 * A land's own colour in its sky: toward which colour its mist ([mist]), its sky low over the horizon ([low]) and its
 * sky high up ([high]) are turned, each as bright as the hour made it. The hour's sky is one for all lands, a warm
 * grey, and a land that takes it as it is looks black and white (the maintainer, 2026-12-21: "the landscapes need to
 * step up a bit in color. At least the ones that now appear 'black and white'", and: "The stage is very colorful and
 * has to stay the center of attention"): so a part of the way only, and the sun keeps its own warm colour against it.
 * A product would not do: the hour's colours are warm, and a blue share of them is a grey.
 *
 * Where the stage has no sky of its own (as made: black, its mist a moonlit grey) only that mist is turned, by a
 * little.
 *
 * Cost: nothing in the picture; a few products and three small triples a frame where the land's sky is handed over
 * (`Fence.vista`), on the lands that have a grade.
 */
data class LandGrade(val mist: Tone = Tone.none, val low: Tone = Tone.none, val high: Tone = Tone.none) {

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
        /** A land that takes the hour's sky as it is. */
        val none = LandGrade()

        /** The sea: a blue green haze over the water, the sky bluer the higher ("The ocean scenes needs more color"). */
        private val sea = LandGrade(
            mist = Tone(red = 0.60, green = 1.00, blue = 1.15, share = 0.6),
            low = Tone(red = 0.42, green = 0.95, blue = 1.60, share = 0.85),
            high = Tone(red = 0.10, green = 0.58, blue = 2.50, share = 1.0),
        )

        /** The peaks: a blue haze in the valleys and a bluer sky ("could also go a little more into the blue direction"). */
        private val peaks = LandGrade(
            mist = Tone(red = 0.66, green = 0.97, blue = 1.40, share = 0.65),
            low = Tone(red = 0.45, green = 0.94, blue = 1.70, share = 0.85),
            high = Tone(red = 0.10, green = 0.55, blue = 2.60, share = 1.0),
        )

        /**
         * The desert: a blue sky ("The sky over the desert is also still too grey"); its mist as it is, a warm dust
         * along the horizon, since the dunes fade into it and their grade is settled.
         */
        private val desert = LandGrade(
            low = Tone(red = 0.55, green = 0.95, blue = 1.50, share = 0.75),
            high = Tone(red = 0.12, green = 0.60, blue = 2.40, share = 1.0),
        )

        /**
         * The shadow theatre: cold at every hour ("Basically a mirror of the theater behind the fence, but with cold
         * colors"). Its mist and its sky took the day's warm beige, and the cold was gone.
         */
        private val twin = LandGrade(
            mist = Tone(red = 0.50, green = 0.90, blue = 1.70, share = 0.85),
            low = Tone(red = 0.42, green = 0.88, blue = 1.90, share = 0.9),
            high = Tone(red = 0.20, green = 0.65, blue = 2.40, share = 1.0),
        )

        /** The grade of the land [look]: the sea's, the peaks', the desert's and the shadow theatre's, else none. */
        fun of(look: VistaLook): LandGrade = when (look) {
            VistaLook.Sea -> sea
            VistaLook.Peaks -> peaks
            VistaLook.Desert -> desert
            VistaLook.Twin -> twin
            VistaLook.Wall, VistaLook.Forest, VistaLook.Abbey, VistaLook.Space, VistaLook.Tour -> none
        }
    }
}
