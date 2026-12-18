/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.peekandpoke.klang.viz.liveact.lights.GhostLight
import io.peekandpoke.klang.viz.liveact.lights.ShadowQuality
import io.peekandpoke.klang.viz.liveact.lights.WorldCourse
import io.peekandpoke.klang.viz.liveact.lights.WorldLook
import io.peekandpoke.klang.viz.liveact.stage.AroundCourse
import io.peekandpoke.klang.viz.liveact.stage.AroundLook
import io.peekandpoke.klang.viz.liveact.stage.EyesLook
import io.peekandpoke.klang.viz.liveact.stage.FloorLook
import io.peekandpoke.klang.viz.liveact.stage.FogQuality
import io.peekandpoke.klang.viz.liveact.stage.HazeLook
import io.peekandpoke.klang.viz.liveact.stage.LookFlip
import io.peekandpoke.klang.viz.liveact.stage.LookVariants
import io.peekandpoke.klang.viz.liveact.stage.ReflectionQuality
import io.peekandpoke.klang.viz.liveact.stage.SkinLook
import io.peekandpoke.klang.viz.liveact.stage.StageLook
import io.peekandpoke.klang.viz.liveact.stage.UnderworldLook

/**
 * Every switch a page's address can give the live act ([Switches]), with what it does. [key] is its name in the
 * address (`?nosky`, `?t=62.1`); the keys stay as they are, the maintainer and the test plans use them. A switch is
 * read only through its entry here, so a new one is listed before it can be read.
 */
enum class Switch(val key: String) {
    // The show

    /**
     * `?seed=7`: the performance's seed, a whole number ([Show.seed]). Read by the demo page: without it a new seed
     * is drawn every time, or 0 where [Time] freezes the show.
     */
    Seed("seed"),

    /** `?t=62.1`: the show frozen at that time, in seconds, for stills ([Show.frozen]); what is no number runs. */
    Time("t"),

    /**
     * `?t=120&lead=4,30`: the frozen show plays the last 4 seconds before its time, 30 frames to a second of the show,
     * and stands then ([Lead]): to compare a second come to at different frame rates. Read by the demo page.
     */
    Lead("lead"),

    /** `?test`: the demo page plays the test notes instead of the recorded song. */
    Test("test"),

    /**
     * `?meet=rune`: the demo page shows "Meet the Band" instead of the show: the band round a hexagon of fence panels,
     * one member at a time at the front in the light of a lamp on the floor, their true self in the shadow behind; a
     * member's name (`sirene`, `rune`, ...) brings them to the front first, any other value, or none, Sirene. The left
     * and right arrow keys turn the carousel to the member before or after.
     */
    Meet("meet"),

    // The picture

    /**
     * `?bench`: the measuring run ([Bench]): every land in turn, as it is and with one part of the picture left out
     * at a time, and a table of what a frame costs in each; `?bench=peaks` one land only. Best with `still`.
     */
    Bench("bench"),

    /** `?nohud`: the line of text at the top left (what the camera does) is hidden and not written. */
    NoHud("nohud"),

    /**
     * `?quality=medium`: the picture's level of detail, one of low, medium, high or max ([PicturePreset]): it sets the
     * fog, the shadows and the reflections, each of which its own switch overrides (`?quality=high&fog=low`; one
     * that names none leaves the quality's); without it, or with another word, each is as its own switch or its
     * default says. The oversampling is not part of it ([Oversample]).
     */
    Quality("quality"),

    /**
     * `?oversample=2`: the picture starts drawn with that many samples for each pixel shown: 0.5, 1, 2 or 4 (the key o
     * steps through them, [Oversampling]); any other value is 1.
     */
    Oversample("oversample"),

    /** `?sharp`: the picture keeps the screen's own pixels and does not get coarser when the frames get slow. */
    Sharp("sharp"),

    /**
     * `?soft`: the picture is drawn from the start with the fewest pixels it goes down to when the frames get slow (a
     * plain screen's one for each of the page's, or the screen's own where it has fewer: `Sharpness.leastFor`), and
     * stays so. At 1x and 0.5x only; with oversampling above 1x the picture keeps the screen's own pixels, as it does
     * without the switch. [Sharp] wins over it. Notstrom's picture test draws so: the pixels the show may settle at.
     */
    Soft("soft"),

    /**
     * `?shadows=low`: how finely the lamps' shadows are drawn: low or high ([ShadowQuality]); any other value is as
     * [Quality] says, else high, the shadows as they were made.
     */
    Shadows("shadows"),

    /**
     * `?reflections=low`: how the mirror floor's reflections are drawn: off, low, mid or high ([ReflectionQuality]),
     * where the look has the mirror floor ([Floor]); `on` is mid, any other value as [Quality] says, else mid, at every
     * fog.
     */
    Reflections("reflections"),

    // The camera

    /** `?still`: no camera choreography, the wide view only (or the fixed look [View], [Cam] or [Head] ask for). */
    Still("still"),

    /**
     * `?move=circle`: every round of the camera's choreography is of that kind: looks, arc, circle, flight, crowd or
     * reverse; another name gives looks, an empty one leaves the choice to the show.
     */
    Move("move"),

    /**
     * `?view=side`: a fixed camera: side, stadium, reverse (the reverse total, from behind the drummer), or a player's
     * name (`?view=sirene`); front, empty or another name: no fixed camera.
     */
    View("view"),

    /** `?cam=1.2,1.7,2.6`: the camera held at that place (x, y, z in metres), looking at [At]. */
    Cam("cam"),

    /** `?at=1.7,0.95,0.4`: with [Cam], what the camera looks at (x, y, z in metres); 0,1,0 without it. */
    At("at"),

    /**
     * `?head=sirene`: a close look at one player's head (a player's name), under a plain inspection light, to judge
     * the head's shape; no part of the show.
     */
    Head("head"),

    /**
     * `?from=front`: with [Head], the side the head is seen from: side (without it), front, back or threequarter;
     * another name stops the show with an error.
     */
    From("from"),

    /** `?down=0.3`: with [Head], how far below the head the camera looks, in metres (0 without it). */
    Down("down"),

    /** `?far=1.8`: with [Head], how far off the camera stands, in metres (1.2 without it). */
    Far("far"),

    /** `?outline`: with [Head], the bare shape, black on white: no light, no stage, no instrument, nobody else. */
    Outline("outline"),

    /**
     * `?shadowsonly`: the band and everything it plays are not drawn, but still throw their shadows: a still of the
     * shadows alone on the surface behind the fence, nobody before them (the band's shirts, 2026-12-11).
     */
    ShadowsOnly("shadowsonly"),

    // The band

    /**
     * `?warm=1`: everyone's eyes held at that warmth, from 0 (at rest) to 1 (their full colour), to look at them;
     * what is no number leaves the eyes to the playing.
     */
    Warm("warm"),

    /** `?snakes`: Medusa's snakes, her hair as only her shadow has it, are drawn as well, to look at them. */
    Snakes("snakes"),

    /** `?nosnakes`: no snakes at all, not even in her shadow. */
    NoSnakes("nosnakes"),

    /**
     * `?straight=1`: the string players held straightened up from their instruments by that share, from 0 (as they
     * play) to 1 (fully up), instead of now and then.
     */
    Straight("straight"),

    /**
     * `?eyes=shadow`: where Sirene's eyes glow while the front lamp is on ([EyesLook]): shadow, in the head of her
     * shadow on the wall or behind the fence; any other value, or none, in her face as she was made. The key i turns
     * it over while the show plays ([LookVariants]).
     */
    Eyes("eyes"),

    /**
     * `?skin=lacquer`: what the band's bodies are made of ([SkinLook]): lacquer, deep black lacquer with each member's
     * pattern as thin gold that only catches the light, and the instruments lacquered and polished; any other value,
     * or none, the dark suit with its glitter as it was made. The key l turns it over while the show plays
     * ([LookVariants]).
     */
    Skin("skin"),

    // The lights

    /** `?rig=inner`: the back lamps' rig held all through: all, outer or inner; another name leaves it to the show. */
    Rig("rig"),

    /**
     * `?fcolor=ff8800`: the front lamp's colour, as a hexadecimal number (no #), unless a colour is tried by hand;
     * what is no such number is black.
     */
    FrontColor("fcolor"),

    /**
     * `?front=1`: the front lamp held at that level, from 0 to 1, and never strobing; what is no number (`?front`)
     * reaches the lamp as no number (NaN), as in the prototype.
     */
    Front("front"),

    /** `?nostrobe`: the front lamp never strobes (it does while the bass drum runs fast). */
    NoStrobe("nostrobe"),

    // The stage and the theatre

    /** `?nosky`: no night sky over the theatre. */
    NoSky("nosky"),

    /**
     * `?fog=low`: how finely the fog on the floor is drawn: off, low or high (0, 2 or 4 level sheets, [FogQuality]);
     * any other value is as [Quality] says, else high (also the former `medium` and `xhigh`).
     */
    Fog("fog"),

    /**
     * `?stage=mesh`: what stands behind the band ([StageLook]): mesh, a wire-mesh fence with a dark surface behind
     * it, a haze between the two in place of the fog on the floor, and a low glow behind the drummer; any other
     * value, or none, the wall as it was made. The key m turns it over while the show plays ([LookVariants]).
     */
    Stage("stage"),

    /**
     * `?floor=mirror`: the floor ([FloorLook]): mirror, polished dark stone that mirrors the stage, drawn where the
     * reflections are on ([Reflections]); any other value, or none, the floor as it was made. The key p turns it over
     * while the show plays ([LookVariants]).
     */
    Floor("floor"),

    /**
     * `?haze=parts`: the haze behind the fence ([HazeLook]): parts, it draws back where the front lamp throws the
     * band's shadows on the surface behind; any other value, or none, the haze as it was made. Only with the fence
     * ([Stage]). The key h turns it over while the show plays ([LookVariants]).
     */
    Haze("haze"),

    /**
     * `?world=night`: the two worlds' time of day ([WorldLook]): day, twilight, night, ember, ghosts (the stage dark, all the
     * light in the haze behind the fence, the band's shadows pale figures in it; its colour: [Ghosts]) or drift (from
     * day to night and back on its own, a round in about four minutes); it drives the sun behind the drummer, the
     * haze, the lamps, the lacquer and, behind the fence, a cold world seen through the band's shadows. Any other value, or none, off: the
     * stage as it was made. The key n steps through them while the show plays ([LookVariants]).
     */
    World("world"),

    /**
     * `?ghosts=red`: with [World] at ghosts, its colour ([GhostLight]): cold (a moonlit blue white), red (a deep red,
     * the figures pale rose) or green (a sea green with a violet depth); any other value, or none, cold. No key: an
     * app's controls choose it ([LookVariants]).
     */
    Ghosts("ghosts"),

    /** `?drift=30`: with [World] at drift, one round from day to night and back in that many seconds (240 without it). */
    Drift("drift"),

    /**
     * `?opening=ember`: the show opens in that world ([WorldLook.opening]): before the song (the wait for the click,
     * the walk-in) the stage stands in it from its first frame, and when the song begins it turns slowly to the time
     * of day of [World] ([WorldCourse]). Only where [World] is not off, and
     * only in a show seen before its song (not with [Time] at 0 or later). A world's word (ember, night, day); off,
     * any other value, or none: no opening.
     */
    Opening("opening"),

    /**
     * `?underworld=on`: the mirror floor shows the other world ([UnderworldLook]): its reflection turns cold, darker
     * and stiller, the sun in it a cold white moon, and Sirene's eyes, while they are in her shadow, shine in her
     * reflection too. Only where the mirror floor is drawn ([Floor]); any other value, or none, off. The key v turns it
     * over while the show plays, fading in over 2 s and out over 3 s ([LookVariants]).
     */
    Underworld("underworld"),

    /**
     * `?around=ruins`: what surrounds the stage and the audience ([AroundLook]): large dark shapes lit from below,
     * left and right of the stage behind the fence and as a horizon round the audience. forest, ruins or stones: that
     * one all through; off: none; turns, or any other value: they come by turns, the forest first, the next each time
     * the ghosts visit, when the stage is all but dark ([AroundCourse]). Without it, the new look ([Look]) has them by
     * turns and the look as made none. No key: an app's controls choose it ([LookVariants]).
     */
    Around("around"),

    /**
     * `?theatre=tiers`: the audience stands in a theatre of stone ([TheatreLook], KLANG-00509): in sections between
     * stairs that run up the slope and a walkway half way up, the bare stone of the ways pale in the moon. Any other
     * value open: the lights all over the ground, as it was made; none, the look's own (the new look's the theatre of
     * stone, since 2026-12-11). No key.
     */
    Theatre("theatre"),

    /**
     * `?vista=sea`: the surface behind the fence opens into a land seen in depth, in mist ([VistaLook], KLANG-00509):
     * sea, peaks, forest, abbey or desert, or `space` (the theatre afloat in space), or `tour`, each land in turn (the new
     * look's). Any other value the wall: the dark surface as made; none, the look's own. The key b steps through them.
     */
    Vista("vista"),

    // The look as a whole

    /**
     * `?look=new`: the band's new look as a whole ([LookVariants.NEW]): the fence, the mirror floor, the haze giving
     * way to the shadows, Sirene's eyes in her shadow, the lacquer and the drifting time of day. A switch of a single
     * variant beside it wins (`?look=new&world=night`). Any other value, or none, the look as it was made. The key x
     * flips between the two while the show plays ([LookFlip]).
     */
    Look("look"),
}

/**
 * The switches a show can be given, as a page's address gives them (`?seed=7&t=62.1&still`): what is frozen, what
 * is left out, where the camera stands. All of them are for trying things out and for stills; a show without any
 * is the show as it is meant. Each is read through its entry in [Switch], the list of them all.
 *
 * They are read once, at the edge (KLANG-00547): the page (the seed, the frozen time, [Show]) and the live act where
 * it is given them, into plain values: the look ([LookFlip]), the picture's qualities, the opening
 * ([WorldLook.opening]) and the tools for trials ([Trials]). No part of the show is handed the bag itself.
 */
data class Switches(private val values: Map<String, String> = emptyMap()) {
    fun has(switch: Switch): Boolean = switch.key in values

    operator fun get(switch: Switch): String? = values[switch.key]

    fun double(switch: Switch): Double? = values[switch.key]?.toDoubleOrNull()

    /** Three numbers with commas between them (`cam=1,2,3`); null where there are not three. */
    fun triple(switch: Switch): Triple<Double, Double, Double>? {
        val parts = values[switch.key]?.split(",")?.mapNotNull { it.toDoubleOrNull() } ?: return null

        return if (parts.size == 3) Triple(parts[0], parts[1], parts[2]) else null
    }

    companion object {
        /**
         * The switches of a query string (`?a=1&b`, with or without the question mark). Keys and values are
         * percent-decoded: the router writes a comma as `%2C` when it carries the switches to another page (the show's
         * own path, 2026-12-11), and `cam=0%2C1.7%2C9` must read as `0,1.7,9`.
         */
        fun parse(query: String): Switches {
            val pairs = query.removePrefix("?").split("&").filter { it.isNotEmpty() }.associate { part ->
                decoded(part.substringBefore("=")) to decoded(part.substringAfter("=", missingDelimiterValue = ""))
            }

            return Switches(pairs)
        }

        /** [text] with its `%XX` escapes as the UTF-8 bytes they stand for; a broken escape is kept as written. */
        internal fun decoded(text: String): String {
            if ('%' !in text) {
                return text
            }

            val bytes = mutableListOf<Byte>()
            var i = 0

            while (i < text.length) {
                val code = if (text[i] == '%' && i + 2 < text.length && text[i + 1].isHex() && text[i + 2].isHex()) {
                    text.substring(i + 1, i + 3).toInt(radix = 16)
                } else {
                    null
                }

                if (code != null) {
                    bytes += code.toByte()
                    i += 3
                } else {
                    bytes += text[i].toString().encodeToByteArray().toList()
                    i += 1
                }
            }

            return bytes.toByteArray().decodeToString()
        }

        private fun Char.isHex(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
    }
}
