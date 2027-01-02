/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.theatre.TheatreLights
import kotlin.math.cos
import kotlin.math.sin

/**
 * A land's sheet (KLANG-00537): every fact about it that others read, in one place, so shared code asks the sheet
 * ([VistaLook.sheet]). What is drawn there is the land's drawing (`FarLand`), not here. What differs from land to land has
 * no default, so a new land does not compile before it is decided; the defaults are what nearly every land has.
 *
 * @property around the surrounding round the audience that belongs to the land; null: none
 * @property floorEdge which edge the theatre's floor has while the land is open (the stage's `FLOOR_EDGE_GLSL` draws
 *   them): 0 the plateau as made, 1 the cliff over the sea, 2 the dark surface close behind the fence
 * @property grade the land's palette
 * @property clouds the clouds in its sky; null: none
 * @property lightsGround whether its horizon lights the ground at the fence ([GroundLight])
 * @property light the sun or the moon in its sky
 * @property sun where that stands
 * @property crag the large near shape at each end of the fence (`PlaceShapes`); null: none
 * @property offers what the land offers the band's shadows, the fence and the surroundings ([SceneryManager] goes by it)
 * @property lights what burns at the theatre's aisles while the land is shown (KLANG-00526)
 * @property onTour whether the [VistaLook.Tour] shows it; one that is not (a land still being tried out) is seen only
 *   when it is chosen; asked of the lands alone, not of the wall and the tour
 */
data class LandSheet(
    val around: Surrounding?,
    val floorEdge: Double,
    val grade: LandGrade,
    val clouds: Clouds?,
    val lightsGround: Boolean,
    val sun: SunPlace,
    val light: SkyLight = SkyLight.Sun,
    val crag: Crag? = null,
    val offers: SceneryOffers = SceneryOffers.ALL,
    val lights: TheatreLights = TheatreLights.Fire,
    val onTour: Boolean = true,
) {
    /**
     * A land's own clouds: from what thickness of the clouds' picture a cloud begins ([from]; the higher, the fewer clouds)
     * and how much of the sky a whole cloud hides ([cover]). The sea's are the ones the maintainer judged (2026-12-20:
     * "Clouds are fine like this").
     */
    data class Clouds(val from: Double, val cover: Double)

    /**
     * A crag of rock, in metres: how [high] and how [wide] it is, how much of its width it has lost at its top ([narrow], 0 to
     * 1), how far its top leans ([lean]).
     */
    data class Crag(val high: Double, val wide: Double, val narrow: Double, val lean: Double)

    /**
     * Where a land's light stands, at every hour: [round] radians round from straight behind the stage, to the right for more,
     * and [high] radians over the horizon. Never in the middle: until 2027-01-02 it stood there in every land, over the
     * drummer's head, and each land had to be darkened for it (the maintainer: "The human eye does not like staring at the
     * sun"). So it stands behind the land's motif, or toward the picture's edge, or outside of it.
     */
    data class SunPlace(val round: Double, val high: Double) {
        /** The way there, one long: x to the right as the audience sees it, y up, z toward the audience. */
        val way: Triple<Double, Double, Double> = Triple(sin(round) * cos(high), sin(high), -cos(round) * cos(high))
    }

    /** What stands in a land's sky. */
    enum class SkyLight {
        /** The hour's sun or moon, a glow with no edge. */
        Sun,

        /** The same as a disc with an edge in a halo, as it stands over the open sea. */
        Disc,

        /** A cold moon behind thin cloud, whatever the hour's light is. */
        ColdMoon,
    }

    /** The sheets, one for each land. */
    companion object {
        /** No land: the closed wall, and the tour, which is each of its lands in turn. */
        val none = LandSheet(
            around = null,
            floorEdge = 0.0,
            grade = LandGrade.none,
            clouds = null,
            lightsGround = false,
            sun = SunPlace(round = 0.0, high = 0.05),
        )

        /** The sea: deep teal and amber. */
        val ocean = LandSheet(
            around = Surrounding.Stones,
            floorEdge = 1.0,
            grade = LandGrade(
                mist = LandGrade.Tone(red = 0.42, green = 1.00, blue = 1.05, share = 0.75),
                low = LandGrade.Tone(red = 0.36, green = 0.98, blue = 1.10, share = 0.9),
                high = LandGrade.Tone(red = 0.10, green = 0.72, blue = 1.15, share = 1.0),
                glow = LandGrade.Tone(red = 2.30, green = 1.02, blue = 0.26, share = 1.0),
                glowBright = 2.6,
                dusk = 1.0,
                calm = 2.6,
            ),
            clouds = Clouds(from = 0.47, cover = 0.85),
            lightsGround = true,
            // low over the sea behind the arch, seen through it, its path on the water beside the band
            sun = SunPlace(round = 0.27, high = 0.028),
            light = SkyLight.Disc,
            crag = Crag(high = 26.0, wide = 7.5, narrow = 0.35, lean = 0.8),
        )

        /** The peaks: cold blue and copper. */
        val peaks = LandSheet(
            around = Surrounding.Stones,
            floorEdge = 2.0,
            grade = LandGrade(
                mist = LandGrade.Tone(red = 0.55, green = 0.92, blue = 1.50, share = 0.75),
                low = LandGrade.Tone(red = 0.50, green = 0.85, blue = 1.70, share = 0.85),
                high = LandGrade.Tone(red = 0.16, green = 0.55, blue = 1.90, share = 1.0),
                glow = LandGrade.Tone(red = 2.35, green = 0.98, blue = 0.27, share = 1.0),
                glowBright = 3.0,
                dusk = 1.0,
                calm = 2.6,
            ),
            clouds = Clouds(from = 0.47, cover = 0.85),
            lightsGround = true,
            // behind the great peak on the right
            sun = SunPlace(round = 0.35, high = 0.06),
            crag = Crag(high = 17.0, wide = 6.5, narrow = 0.7, lean = 1.8),
        )

        /** The forest: blue green and rust; its glow low and weak, a fire behind the mist more than a sky. */
        val woods = LandSheet(
            around = Surrounding.Forest,
            floorEdge = 2.0,
            grade = LandGrade(
                mist = LandGrade.Tone(red = 0.44, green = 1.02, blue = 1.10, share = 0.9),
                low = LandGrade.Tone(red = 0.38, green = 1.00, blue = 1.10, share = 0.95),
                high = LandGrade.Tone(red = 0.15, green = 0.80, blue = 1.15, share = 1.0),
                glow = LandGrade.Tone(red = 1.75, green = 1.00, blue = 0.55, share = 0.75),
                glowBright = 0.95,
                // (the wood's warm light stands in its air, in beams (`LandAir`): over all of the haze too, the middle was one brown)
                glowHeld = 0.35,
                dusk = 0.6,
                calm = 2.6,
            ),
            clouds = Clouds(from = 0.47, cover = 0.85),
            lightsGround = true,
            // behind the great tree
            sun = SunPlace(round = 0.22, high = 0.045),
        )

        /** The ruins: night blue and a late orange. */
        val ruins = LandSheet(
            around = Surrounding.Ruins,
            floorEdge = 2.0,
            grade = LandGrade(
                mist = LandGrade.Tone(red = 0.55, green = 0.85, blue = 1.50, share = 0.75),
                low = LandGrade.Tone(red = 0.45, green = 0.75, blue = 1.70, share = 0.9),
                high = LandGrade.Tone(red = 0.14, green = 0.45, blue = 1.90, share = 1.0),
                glow = LandGrade.Tone(red = 2.30, green = 0.92, blue = 0.30, share = 0.95),
                glowBright = 2.4,
                dusk = 0.9,
                calm = 2.6,
            ),
            clouds = Clouds(from = 0.47, cover = 0.85),
            lightsGround = true,
            // behind the old tree and the columns
            sun = SunPlace(round = -0.31, high = 0.075),
        )

        /**
         * The desert: dusty violet and ochre; its mist stays the hour's own warm dust, since its dunes fade into it. Its
         * clouds are fewer and thinner, so its sky stays hot.
         */
        val desert = LandSheet(
            around = Surrounding.Stones,
            floorEdge = 2.0,
            grade = LandGrade(
                low = LandGrade.Tone(red = 0.90, green = 0.78, blue = 1.40, share = 0.75),
                high = LandGrade.Tone(red = 0.34, green = 0.46, blue = 1.90, share = 1.0),
                glow = LandGrade.Tone(red = 1.80, green = 1.05, blue = 0.45, share = 0.9),
                glowBright = 2.2,
                dusk = 0.8,
                calm = 2.0,
            ),
            clouds = Clouds(from = 0.53, cover = 0.6),
            lightsGround = true,
            // behind the warrior, as far round as he stands (`TwinPlace.STATUE_ROUND`): a halo round him
            sun = SunPlace(round = -0.28, high = 0.1),
        )

        /** The garden: a deep blue green evening and a rose light, the blossom's own colour. */
        val garden = LandSheet(
            around = Surrounding.Stones,
            floorEdge = 2.0,
            grade = LandGrade(
                mist = LandGrade.Tone(red = 0.60, green = 0.86, blue = 0.92, share = 0.95),
                low = LandGrade.Tone(red = 0.42, green = 0.88, blue = 1.02, share = 1.0),
                high = LandGrade.Tone(red = 0.06, green = 0.60, blue = 1.05, share = 1.0),
                glow = LandGrade.Tone(red = 2.30, green = 1.08, blue = 0.70, share = 1.0),
                glowBright = 2.2,
                dusk = 0.9,
                calm = 2.1,
            ),
            clouds = Clouds(from = 0.49, cover = 0.75),
            lightsGround = true,
            // outside the picture on the right, so its light comes in from the side
            sun = SunPlace(round = 0.55, high = 0.08),
        )

        /**
         * The shadow theatre: cold at every hour ("Basically a mirror of the theater behind the fence, but with cold
         * colors"). Its mist and its sky took the day's warm beige, and the cold was gone. It stands on the plateau as made.
         */
        val shadowTheatre = LandSheet(
            around = null,
            floorEdge = 0.0,
            grade = LandGrade(
                mist = LandGrade.Tone(red = 0.50, green = 0.90, blue = 1.70, share = 0.85),
                low = LandGrade.Tone(red = 0.42, green = 0.88, blue = 1.90, share = 0.9),
                high = LandGrade.Tone(red = 0.62, green = 0.60, blue = 2.10, share = 1.0),
                glow = LandGrade.Tone(red = 0.52, green = 1.00, blue = 1.45, share = 1.0),
                glowBright = 1.5,
            ),
            clouds = null,
            lightsGround = true,
            // behind the firs on the right
            sun = SunPlace(round = 0.28, high = 0.1),
            light = SkyLight.ColdMoon,
        )

        /**
         * The spaceship: nothing opaque stands in the void, and the fog never comes in over it, so no screen; no fence (its
         * fine lit wires looked like aliasing as the camera turned, the maintainer, 2026-12-13), nothing round the audience,
         * no open fire; no air, no haze and no clouds, and its deck has its own lights, no horizon to be lit by.
         */
        val spaceship = LandSheet(
            around = null,
            floorEdge = 2.0,
            grade = LandGrade.none,
            clouds = null,
            lightsGround = false,
            // (no land light: space has a white dwarf of its own, `_vista_spaceship.kt`)
            sun = SunPlace(round = 0.00, high = 0.05),
            offers = SceneryOffers(screen = false, fence = false, surroundings = false),
            lights = TheatreLights.BlueCrystals,
        )
    }
}
