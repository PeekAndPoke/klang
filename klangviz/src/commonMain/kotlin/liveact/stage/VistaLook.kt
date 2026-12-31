/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Follower
import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
import io.peekandpoke.klang.viz.liveact.theatre.TheatreLights

/**
 * What lies behind the fence (`?vista=ocean`, [Switch.Vista], KLANG-00509): the dark surface behind the band as made
 * ([Wall]), or the surface opened into a land seen in depth, in mist ([Ocean], [Peaks], [Woods], [Ruins]; the
 * maintainer, 2026-12-11: "The 'wall' behind the fence could turn transparent to show the scenery"), or into [Spaceship],
 * or each land in turn ([Tour], the new look's). [word] is its name in the address, [kind] its number in the shader (0
 * the wall; the tour has none, it shows one land at a time). [around]: the surrounding round the audience that belongs
 * to the land (the maintainer, 2026-12-11: "the surroundings left and right needing to become one with the vista"): its
 * trees for the forest, its ruined theatre for the ruins, standing stones on the cliffs and the heights; none for the wall,
 * the spaceship and the tour.
 *
 * The eight lands have one name each, used everywhere (the maintainer, 2026-12-29: "we need a common naming of the
 * vistas"): the Ocean, the Peaks, the Dead Woods, the Ruins, the Desert, the Garden, the Shadow Theatre, the Spaceship; the
 * table is in `klangviz/ref/scenery.md`. Older notes say the sea, the forest, the abbey, the twin, space.
 */
enum class VistaLook(val word: String, val kind: Int, val around: Surrounding?) {
    /** The dark surface as made. */
    Wall("wall", 0, null),

    /**
     * A sea all round beyond a little shore, a path of light on it under the moon, stacks, an arch and headlands of
     * layered stone worn by the sea, a lighthouse turning its beam on the left headland (KLANG-00528).
     */
    Ocean("ocean", 1, Surrounding.Stones),

    /** Ridge behind ridge of mountains, paler the farther, a sea of cloud in the valleys. */
    Peaks("peaks", 2, Surrounding.Stones),

    /** Tall bare trunks in a misty wood, rank behind rank, light falling in shafts. */
    Woods("woods", 3, Surrounding.Forest),

    /** What is left of a very old Roman theatre, claimed back by the meadow. */
    Ruins("ruins", 4, Surrounding.Ruins),

    /**
     * Space all round, through the glass of a dome: indigo gas with a band of gold dust, stars, a white dwarf beside
     * where the night's moon stands, a huge planet of pale gold cloud low on the left (a red one until 2026-12-29), another
     * ship before it, a small moon, now and then a shooting star; the dome's ribs of worn metal
     * end in a ring short of the top, the crown open; inside it a dark deck, a lit bar at the foot from rib to rib, none
     * across a rib (until 2026-12-15 a ring of lights where the plateau ends) (the maintainer,
     * 2026-12-13, after the concept art "the void cathedral": "the idea stands", and of its
     * architecture: "not too bad ... maybe we start from there"). Nothing grows round the audience there; on the
     * [Tour] last (the maintainer, 2026-12-14: "add the spaceship to the vistas by default"; until then it was left out
     * as another world, not a land on this one).
     */
    Spaceship("ship", 5, null),

    /**
     * The desert (KLANG-00519, a first rough land): dunes behind each other, paler the farther, and far off behind the
     * stage, a kilometre away, a giant statue with a staff, flat as a paper cut, its cloth streaming in the wind (the maintainer,
     * 2026-12-13: "the desert and giant statue vista would need a statue 1km far away or so which should also be
     * lit"); standing stones round the audience. On the [Tour] before space.
     */
    Desert("desert", 6, Surrounding.Stones),

    /**
     * The shadow theatre (KLANG-00565; the maintainer, 2026-12-19: "a mirror of the theater behind the fence, but
     * with cold colors", then: "only the theater to complete the circle"): the theatre's other half behind the fence,
     * its stands, walls and doorways mirrored along the line through the stage's middle, so the two halves close the
     * circle round the stage; its stone cold, cold flames where the theatre's fires stand, a crowd of cold lights that
     * move slightly, less than the theatre's own; before its first row a low wall of old blocks with two bowls of cold fire,
     * behind its rim dark firs, two hills in the mist and a cold moon. Nothing of its own round the
     * audience. On the [Tour] after the desert, before space.
     */
    ShadowTheatre("shadow", 7, null),

    /**
     * The garden (KLANG-00576), the desert's counterpart (the maintainer, 2026-12-30: "the opposite is a blossoming garden where
     * the heroine is a kind woman / mother statue"): she stands where the warrior stands, as tall, in a blossoming meadow, a
     * brook from her feet, his broken temple whole; standing stones round the audience, as there. On the [Tour] right after the desert.
     */
    Garden("garden", 8, Surrounding.Stones),

    /**
     * Each land in turn ([LANDS]), the next whenever the fog stood thick before one that was seen (the maintainer,
     * 2026-12-11: "Can we fade between them or swap them when the stage backdrop turn opaque?"); the change itself
     * passes through the closed wall (the maintainer, 2026-12-19: "Yes move through the default world").
     */
    Tour("tour", -1, null);

    /**
     * What this scenery offers ([SceneryOffers], the [SceneryManager] goes by it): space no screen for the band's
     * shadows and the ghosts (nothing opaque stands in the void, and the fog never comes in over it), no fence (its
     * fine lit wires looked like aliasing as the camera turned, the maintainer, 2026-12-13) and nothing round the
     * audience; everything else all of it (a land's fog thickens into the screen; the tour is each of its lands in
     * turn).
     */
    val offers: SceneryOffers
        get() = when (this) {
            Spaceship -> SceneryOffers(screen = false, fence = false, surroundings = false)
            Wall, Ocean, Peaks, Woods, Ruins, Desert, ShadowTheatre, Garden, Tour -> SceneryOffers.ALL
        }

    /**
     * What burns at the theatre's aisles while this land is shown ([TheatreLights], KLANG-00526): glowing crystals on
     * the space ship (no open fire there), fire everywhere else.
     */
    val lights: TheatreLights
        get() = when (this) {
            Spaceship -> TheatreLights.BlueCrystals
            Wall, Ocean, Peaks, Woods, Ruins, Desert, ShadowTheatre, Garden, Tour -> TheatreLights.Fire
        }

    /**
     * Which edge the theatre's floor has while this land is open (the stage's `FLOOR_EDGE_GLSL` draws them): 0 the
     * plateau as made (the shadow theatre stands on it), 1 the cliff over the sea, 2 the dark surface close behind
     * the fence.
     */
    val floorEdge: Double
        get() = when (this) {
            Ocean -> 1.0
            Peaks, Woods, Ruins, Spaceship, Desert, Garden -> 2.0
            Wall, ShadowTheatre, Tour -> 0.0
        }

    companion object {
        /**
         * The lands, in the order the [Tour] shows them; each drawn all round the theatre, by the far scene (KLANG-00516:
         * the ruins too since step 4, until then painted behind the fence only).
         */
        val LANDS = listOf(Ocean, Peaks, Woods, Ruins, Desert, Garden, ShadowTheatre, Spaceship)

        /** The words the lands had in the address until 2026-12-29: old links still open their land. */
        private val OLD_WORDS = mapOf("sea" to Ocean, "forest" to Woods, "abbey" to Ruins, "twin" to ShadowTheatre, "space" to Spaceship)

        /** What the address asks for: `?vista=` one of the words, or an old one; any other value, or none, [Wall]. */
        fun of(switches: Switches): VistaLook = named(switches[Switch.Vista]) ?: Wall

        /** The one called [word] in the address, by its name or its old one; null where none is. */
        fun named(word: String?): VistaLook? = entries.firstOrNull { it.word == word } ?: OLD_WORDS[word]
    }
}

/**
 * How far the wall behind the fence is open, frame by frame ([follow]), and which land it shows ([shown]): the one
 * chosen, or while the wall closes, the one it closes over; on the [VistaLook.Tour] each land in turn, the next asked
 * for once the fog has stood thick all the way ([Vista.SWAP_AT]) after the land was seen through thin fog
 * ([Vista.SEEN_BELOW]). A land changes only while the wall is closed (the maintainer, 2026-12-19: a change "passes
 * through the default world"): a land asked for while another is open waits ([changing]), the wall closes over the
 * one shown, the waiting one takes its place once it is shut, and the wall opens onto it. One asked for by the
 * address is open from the first frame.
 *
 * A [Follower]: a settling frame forgets the way it came (the land shown, the tour's lands seen) and takes the first
 * frame's state anew, as a page opened at that moment does; so the tour begins with its first land again.
 */
class VistaOpening : Follower {
    /** How far the wall is open, 0 (closed) to 1; below 0 before the first frame. */
    var open: Double = -1.0
        private set

    /** The land the opened wall shows: the last one chosen ([VistaLook.Wall] before any was). */
    var shown: VistaLook = VistaLook.Wall
        private set

    /**
     * Whether the land shown was seen through thin fog, the wall open all the way, since it came: only then does the
     * tour move on.
     */
    private var seen = false

    /**
     * Whether the band's shadows and the ghosts were let go while the land shown was seen: on the tour a land with no
     * screen for them gives way only to a wish for them after that, not to the one still standing from before it came.
     */
    private var calm = false

    /** The land asked for in place of the one shown, waiting for the wall to close over it; none: no change. */
    var waiting: VistaLook? = null
        private set

    /**
     * Whether another land waits to take the place of the one shown: the wall closes all the way first, so a land
     * never changes while it is seen.
     */
    val changing: Boolean
        get() = waiting != null

    /**
     * The wall [dt] seconds on, with [chosen] chosen now and the fog before it [veil] thick ([VistaVeil]); gives how
     * far it is open. It closes while a land waits ([changing]) and opens again onto it. [shadows]: how far the band's
     * shadows or the ghosts are wished for now (0 to 1): on the tour, a land with no screen for them (space) gives way
     * to the next for them (see [tour]). [settle]: as on the first frame, whatever came before.
     */
    fun follow(chosen: VistaLook, dt: Double, veil: Double = 0.0, shadows: Double = 0.0, settle: Boolean = false): Double {
        if (settle) {
            open = -1.0
            shown = VistaLook.Wall
            seen = false
            calm = false
            waiting = null
        }

        val wanted = chosen != VistaLook.Wall
        val first = open < 0.0

        if (chosen == VistaLook.Tour) {
            tour(veil = veil, first = first, shadows = shadows)
        } else if (wanted) {
            toward(land = chosen, first = first)
        } else {
            // the wall closes over the land shown
            waiting = null
        }

        open = if (first) {
            if (wanted) 1.0 else 0.0
        } else {
            Vista.follow(from = open, open = wanted && waiting == null, dt = dt)
        }

        return open
    }

    /**
     * The tour at rest on [land]: the wall open onto it, nothing waiting, and the land not seen yet (it moves on as
     * the tour does once it was seen through thin fog). For a settle that keeps the tour's land ([SceneryManager]).
     */
    fun hold(land: VistaLook) {
        open = 1.0
        shown = land
        seen = false
        calm = false
        waiting = null
    }

    /**
     * [land] in place of the one shown: at once where none is seen (the [first] frame, or the wall closed), else once
     * the wall has closed ([changing] till then). The land shown asked for again: nothing waits, the wall opens again
     * from where it is.
     */
    private fun toward(land: VistaLook, first: Boolean) {
        if (land == shown) {
            waiting = null

            return
        }

        if (first || open <= 0.0) {
            shown = land
            seen = false
            calm = false
            waiting = null
        } else {
            waiting = land
        }
    }

    /**
     * The tour's land with the fog [veil] thick: the first to begin with; the next asked for where the fog hides a land
     * that was seen, which comes through the closed wall as a chosen one does. A land with no screen for the band's
     * shadows and the ghosts (space) never has its fog come for them, so it would stay for good (the maintainer,
     * 2026-12-15: "the space scene ... seems as if it never goes away once it is shown"): there, a new wish for them
     * once it was seen without one ([shadows] above 0) asks for the next land. So space stays as long as another land,
     * till the light plan next asks for the shadows.
     */
    private fun tour(veil: Double, first: Boolean, shadows: Double) {
        val waits = waiting

        if (shown !in VistaLook.LANDS) {
            // from the wall (the one land not on the tour): to its first, once the wall is closed where one is seen
            toward(land = VistaLook.LANDS[0], first = first)

            if (shown !in VistaLook.LANDS) {
                return
            }
        } else if (waits != null) {
            // the next land waiting (or a land chosen while one was seen, which the tour now goes on from): it comes
            // once the wall is closed
            toward(land = waits, first = first)

            return
        }

        // seen only with the wall open all the way (open from the first frame): a land come through the closed wall
        // with the fog thin is not seen while the wall still opens, or a wish for the shadows then would pass it by
        if (veil < Vista.SEEN_BELOW && (first || open >= 1.0)) {
            seen = true
        }

        // NaN-guard: a wish of no number asks for nothing (every comparison with it is false)
        val wished = shadows > 0.0

        if (seen && !wished) {
            calm = true
        }

        val next = VistaLook.LANDS[(VistaLook.LANDS.indexOf(shown) + 1) % VistaLook.LANDS.size]

        if (calm && wished && !shown.offers.screen) {
            waiting = next

            return
        }

        if (seen && veil >= Vista.SWAP_AT) {
            waiting = next
        }
    }
}

/**
 * The fog before the land: thick while the band's shadows or the ghosts are shown, so they have something to fall on
 * (in the open air they would be lost); thinning when they have gone, so the land shows (the maintainer,
 * 2026-12-11: "The fog can be dense when the shadow / ghosts are shown, otherwise it might thin out to give way to
 * the look into the landscape").
 */
class VistaVeil : Follower {
    /** How thick the fog is, 0 (thin, the land shows) to 1 (a screen); below 0 before the first frame. */
    var thick: Double = -1.0
        private set

    /**
     * The fog [dt] seconds on, with the shadows or the ghosts shown [shown] that far (0 to 1); gives how thick. On the
     * first frame, and where it [settle]s, as thick as they ask at once.
     */
    fun follow(shown: Double, dt: Double, settle: Boolean = false): Double {
        val wanted = Vista.veilFor(shown)

        thick = if (settle || thick < 0.0) wanted else Vista.veil(from = thick, toward = wanted, dt = dt)

        return thick
    }
}

/**
 * How the wall opens and closes, the mist's colour the land behind it lies in, and how thick the fog before the land
 * is.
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
     * mist is lit from within by the light it scatters); as far as it is the stage as made, whose sky has no band, a
     * cold moonlit grey, so the mist goes from the one to the other without going dark between them.
     */
    fun mist(sky: SkyColors): Triple<Double, Double, Double> {
        val (r, g, b) = sky.horizon

        return Triple(
            r * GAIN + MOONLIT.first * sky.made,
            g * GAIN + MOONLIT.second * sky.made,
            b * GAIN + MOONLIT.third * sky.made,
        )
    }

    /** How long the fog takes to come in all the way, in seconds: quicker than the front lamp rises. */
    const val VEIL_IN = 2.0

    /** How long the fog takes to thin all the way, in seconds: slowly, the land coming out of it. */
    const val VEIL_OUT = 8.0

    /**
     * How far the shadows' showing thickens the fog: the fog is all the way in when they are shown this share of the
     * way, so it stands thick before they are seen.
     */
    const val VEIL_AHEAD = 1.0 / 3.0

    /**
     * How thick the fog wants to be with the shadows or the ghosts shown [shown] that far (0 to 1): all the way at
     * [VEIL_AHEAD] and over; none where they are not shown (a share of no number counts as none).
     */
    fun veilFor(shown: Double): Double {
        // NaN-guard: a share of no number shows nothing
        if (!(shown > 0.0)) {
            return 0.0
        }

        return minOf(1.0, shown / VEIL_AHEAD)
    }

    /**
     * How thick the fog is after [dt] seconds more, from [from], going toward [toward] (0 to 1): coming in evenly,
     * all the way in [VEIL_IN] seconds; thinning evenly, all the way in [VEIL_OUT].
     */
    fun veil(from: Double, toward: Double, dt: Double): Double {
        return if (toward > from) {
            minOf(toward, from + dt / VEIL_IN)
        } else {
            maxOf(toward, from - dt / VEIL_OUT)
        }
    }

    /** How thin the fog must have been for the land to count as seen: the tour moves on only from a land seen. */
    const val SEEN_BELOW = 0.2

    /**
     * How thick the fog must stand before a land that was seen for the tour to ask for the next: all the way, the land
     * hidden whole. The change itself passes through the closed wall ([VistaOpening]).
     */
    const val SWAP_AT = 1.0

    /**
     * How long the surrounding round the audience takes to fade out, and the next to fade in, in seconds
     * ([AroundSwap]).
     */
    const val SWAP_FADE = 2.0

    /** How much brighter the mist is than the sky's band. */
    const val GAIN = 1.1

    /** The mist where the sky has no band. */
    val MOONLIT = Triple(0.055, 0.072, 0.11)
}

/**
 * Which surrounding stands round the audience, frame by frame, where the land behind the fence asks for its own
 * ([VistaLook.around]): a new one never comes in one frame. The one standing fades out over [Vista.SWAP_FADE] seconds,
 * then the wanted one fades in as long. [shown]: the one standing; [share]: how far it is there (0 to 1), to be
 * multiplied into its presence. A [Follower]: on its first frame, and on a settling one, the wanted one stands in
 * full at once.
 */
class AroundSwap : Follower {
    var shown: Surrounding? = null
        private set

    var share: Double = 1.0
        private set

    private var started = false

    /** Holds [surrounding] in full at once: where no land asks for its own, the surroundings turn as they always did. */
    fun hold(surrounding: Surrounding?) {
        started = true
        shown = surrounding
        share = 1.0
    }

    /** The surrounding [dt] seconds on, with [wanted] wanted now; where it [settle]s, [wanted] in full at once. */
    fun follow(wanted: Surrounding?, dt: Double, settle: Boolean = false) {
        if (settle || !started) {
            started = true
            shown = wanted
            share = 1.0

            return
        }

        val step = dt / Vista.SWAP_FADE

        if (wanted == shown) {
            share = minOf(1.0, share + step)
        } else {
            share = maxOf(0.0, share - step)

            if (share <= 0.0) {
                shown = wanted
            }
        }
    }
}
