/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches
import io.peekandpoke.klang.viz.liveact.lights.GhostLight
import io.peekandpoke.klang.viz.liveact.lights.WorldLook
import io.peekandpoke.klang.viz.liveact.theatre.TheatreLook

/**
 * The variants of the band's look chosen while the show plays (KLANG-00478): what stands behind the band ([stage]),
 * the floor ([floor]), the haze behind the fence ([haze]), where Sirene's eyes glow under the front lamp ([eyes]),
 * what the band's bodies are made of ([skin]), the two worlds' time of day ([world]) and the ghosts' colour
 * ([ghosts]; no key, it shows in the ghosts world only), the other world in the mirror floor ([underworld]), what
 * surrounds the stage and the audience ([around]; no key: an app's controls choose it), whether the audience stands
 * in a theatre of stone ([theatre]; no key), and what lies behind the fence ([vista]; b). A later variant joins
 * them here, with its key and its line.
 *
 * They start as the address asks ([of]); a key turns one of them over ([nextStage], the key m; [nextFloor], the key
 * p; [nextHaze], the key h; [nextEyes], the key i; [nextSkin], the key l; [nextWorld], the key n; [nextUnderworld],
 * the key v), and the line at the top says the new one in a few words for a moment ([stageLine], [floorLine],
 * [hazeLine], [eyesLine], [skinLine], [worldLine], [underworldLine]). The key x flips all of them at once between the
 * look as made and the new look ([NEW], [LookFlip]).
 */
data class LookVariants(
    val stage: StageLook = StageLook.Wall,
    val floor: FloorLook = FloorLook.Plain,
    val haze: HazeLook = HazeLook.Whole,
    val eyes: EyesLook = EyesLook.Face,
    val skin: SkinLook = SkinLook.Suit,
    val world: WorldLook = WorldLook.Off,
    val ghosts: GhostLight = GhostLight.Cold,
    val underworld: UnderworldLook = UnderworldLook.Off,
    val around: AroundLook = AroundLook.Off,
    val theatre: TheatreLook = TheatreLook.Open,
    val vista: VistaLook = VistaLook.Wall,
) {
    /** The next of the stage's looks, after the last the first again. */
    fun nextStage(): LookVariants = copy(stage = StageLook.entries[(stage.ordinal + 1) % StageLook.entries.size])

    /** The next of the floors, after the last the first again. */
    fun nextFloor(): LookVariants = copy(floor = FloorLook.entries[(floor.ordinal + 1) % FloorLook.entries.size])

    /** The other of the haze's looks. */
    fun nextHaze(): LookVariants = copy(haze = HazeLook.entries[(haze.ordinal + 1) % HazeLook.entries.size])

    /** The other place for Sirene's eyes. */
    fun nextEyes(): LookVariants = copy(eyes = EyesLook.entries[(eyes.ordinal + 1) % EyesLook.entries.size])

    /** The other of the bodies' skins. */
    fun nextSkin(): LookVariants = copy(skin = SkinLook.entries[(skin.ordinal + 1) % SkinLook.entries.size])

    /** The next time of day (off, day, twilight, night, ember, ghosts, glow, drift), after the last off again. */
    fun nextWorld(): LookVariants = copy(world = WorldLook.entries[(world.ordinal + 1) % WorldLook.entries.size])

    /**
     * The next land behind the fence (the wall, the sea, the peaks, the forest, the abbey, space, the desert, the tour), after the
     * tour the wall again (the maintainer, 2026-12-12: "a hotkey to toggle the scenery").
     */
    fun nextVista(): LookVariants = copy(vista = VistaLook.entries[(vista.ordinal + 1) % VistaLook.entries.size])

    /** The other of the mirror's worlds: the stage, or the underworld. */
    fun nextUnderworld(): LookVariants =
        copy(underworld = UnderworldLook.entries[(underworld.ordinal + 1) % UnderworldLook.entries.size])

    /**
     * Whether the haze gives way to the band's shadows: where it is chosen and the fence stands (only the fence has the
     * haze).
     */
    val partsHaze: Boolean
        get() = haze == HazeLook.Parts && stage == StageLook.Mesh

    /**
     * Whether the mirror is drawn with the reflections at [reflections]: where the mirror floor is chosen and the
     * reflections are on, at every fog.
     */
    fun mirrors(reflections: ReflectionQuality): Boolean = floor == FloorLook.Mirror && reflections != ReflectionQuality.Off

    /**
     * Whether the mirror shows the underworld with the reflections at [reflections]: where it is chosen and the mirror
     * is drawn ([mirrors]).
     */
    fun underworlds(reflections: ReflectionQuality): Boolean = underworld == UnderworldLook.On && mirrors(reflections)

    /** What stands behind the band, in a word: the wall, or the fence (`?stage=mesh`). */
    val stageWord: String
        get() = when (stage) {
            StageLook.Wall -> "wall"
            StageLook.Mesh -> "fence"
        }

    /** The line shown for a moment when the stage's look is turned over: `stage: fence`. */
    fun stageLine(): String = "stage: $stageWord"

    /**
     * The line shown for a moment when the floor is turned over, with the reflections at [reflections]: `floor:
     * mirror`, and where the mirror is chosen but not drawn, why (`floor: mirror (reflections off)`).
     */
    fun floorLine(reflections: ReflectionQuality): String {
        val held = if (floor == FloorLook.Mirror && !mirrors(reflections)) " ($REFLECTIONS_OFF)" else ""

        return "floor: ${floor.word}$held"
    }

    /**
     * The line shown for a moment when the haze is turned over, with the fog at [fog]: `haze: parts`, and where the
     * parting is chosen but nothing parts, why ([hazeHeld]): before the wall (`haze: parts (with the fence only)`), with
     * no haze at all (`haze: parts (no haze at fog off)`), or with a land behind (`haze: parts (not with a land behind)`).
     */
    fun hazeLine(fog: FogQuality): String {
        val held = if (haze == HazeLook.Parts) hazeHeld(fog) else null

        return "haze: ${haze.word}${held.inBrackets()}"
    }

    /**
     * Why the haze's look does nothing with the fog at [fog], whichever is chosen: before the wall
     * (`with the fence only`), with no haze at all (`no haze at fog off`), or with a land behind the fence, the tour's
     * too, whose mist is its own and the haze gives way to (`not with a land behind`); null where it shows.
     */
    fun hazeHeld(fog: FogQuality): String? = when {
        stage != StageLook.Mesh -> "with the fence only"
        fog == FogQuality.Off -> "no haze at fog off"
        vista != VistaLook.Wall -> "not with a land behind"
        else -> null
    }

    /** The line shown for a moment when Sirene's eyes are turned over: `eyes: shadow`. */
    fun eyesLine(): String = "eyes: ${eyes.word}"

    /** The line shown for a moment when the bodies' skin is turned over: `skin: lacquer`. */
    fun skinLine(): String = "skin: ${skin.word}"

    /**
     * The line shown for a moment when the time of day is turned over: `world: night`, and before the wall, what of it
     * only the fence shows (`world: night (sun, haze, cold world with the fence only)`).
     */
    fun worldLine(): String {
        val held = when {
            world == WorldLook.Off || stage == StageLook.Mesh -> ""
            world == WorldLook.Ghosts -> " (glow and figures with the fence only)"
            else -> " (sun, haze, cold world with the fence only)"
        }

        return "world: ${world.word}$held"
    }

    /**
     * The line shown for a moment when the ghosts' colour is chosen: `ghosts: red`, and outside the ghosts world, why
     * it does nothing ([ghostsHeld]: `ghosts: red (in the ghosts world only)`).
     */
    fun ghostsLine(): String = "ghosts: ${ghosts.word}${ghostsHeld().inBrackets()}"

    /** Why the ghosts' colour does nothing: the world is not the ghosts (`in the ghosts world only`); null where it shows. */
    fun ghostsHeld(): String? = if (world == WorldLook.Ghosts) null else "in the ghosts world only"

    /**
     * The line shown for a moment when the underworld is turned over, with the reflections at [reflections]:
     * `underworld: on`, and where it is chosen but not shown, why ([mirrorHeld]: `underworld: on (reflections off)`).
     */
    fun underworldLine(reflections: ReflectionQuality): String {
        val held = if (underworld == UnderworldLook.On) mirrorHeld(reflections) else null

        return "underworld: ${underworld.word}${held.inBrackets()}"
    }

    /**
     * What lies behind the fence as the line at the top says it when the key b turns it over (`behind: forest`), and
     * why a land does not show before the wall (`with the fence only`).
     */
    fun vistaLine(): String {
        val held = if (vista != VistaLook.Wall && stage != StageLook.Mesh) "with the fence only" else null

        return "behind: ${vista.word}${held.inBrackets()}"
    }

    /**
     * Why a look of the mirror (the underworld) does not show with the reflections at [reflections]: no mirror floor
     * (`with the mirror floor only`), or the reflections off (`reflections off`); null where the mirror is drawn.
     */
    fun mirrorHeld(reflections: ReflectionQuality): String? = when {
        floor != FloorLook.Mirror -> "with the mirror floor only"
        !mirrors(reflections) -> REFLECTIONS_OFF
        else -> null
    }

    /** A reason as a line ends with it: ` (with the fence only)`; nothing where there is none. */
    private fun String?.inBrackets(): String = if (this == null) "" else " ($this)"

    companion object {
        /** Why the mirror is not drawn where it is chosen: the reflections are off ([ReflectionQuality.Off]). */
        const val REFLECTIONS_OFF = "reflections off"

        /**
         * The band's new look as a whole (KLANG-00478; `?look=new`, the key x): the fence, the mirror floor, the haze
         * giving way to the shadows, Sirene's eyes in her shadow, the lacquer, and the time of day drifting from day
         * to night and back. The underworld stays off: it is a moment of a show, called by its own key. The
         * surroundings by turns. The audience in the theatre of stone, and behind the fence the lands in turn (since
         * 2026-12-11).
         */
        val NEW = LookVariants(
            stage = StageLook.Mesh,
            floor = FloorLook.Mirror,
            haze = HazeLook.Parts,
            eyes = EyesLook.Shadow,
            skin = SkinLook.Lacquer,
            world = WorldLook.Drift,
            ghosts = GhostLight.Cold,
            underworld = UnderworldLook.Off,
            around = AroundLook.Turns,
            theatre = TheatreLook.Tiers,
            vista = VistaLook.Tour,
        )

        /** Whether the address asks for the new look as a whole: `?look=new`. */
        fun asksNew(switches: Switches): Boolean = switches[Switch.Look] == "new"

        /**
         * The variants the address asks for (`?stage=mesh`, `?floor=mirror`, `?haze=parts`, `?eyes=shadow`,
         * `?skin=lacquer`, `?world=night`, `?ghosts=red`, `?underworld=on`, `?around=ruins`,
         * `?theatre=tiers`, `?vista=sea`), each over the look as made, or with `?look=new` over [NEW]
         * (`?look=new&world=night`: the new look at night). A variant's switch counts where it is given at all, also
         * empty or with another word (`?look=new&stage` is the wall).
         */
        fun of(switches: Switches): LookVariants {
            val base = if (asksNew(switches)) NEW else LookVariants()

            return LookVariants(
                stage = if (switches.has(Switch.Stage)) StageLook.of(switches) else base.stage,
                floor = if (switches.has(Switch.Floor)) FloorLook.of(switches) else base.floor,
                haze = if (switches.has(Switch.Haze)) HazeLook.of(switches) else base.haze,
                eyes = if (switches.has(Switch.Eyes)) EyesLook.of(switches) else base.eyes,
                skin = if (switches.has(Switch.Skin)) SkinLook.of(switches) else base.skin,
                world = if (switches.has(Switch.World)) WorldLook.of(switches) else base.world,
                ghosts = if (switches.has(Switch.Ghosts)) GhostLight.of(switches) else base.ghosts,
                underworld = if (switches.has(Switch.Underworld)) UnderworldLook.of(switches) else base.underworld,
                around = if (switches.has(Switch.Around)) AroundLook.of(switches) else base.around,
                theatre = if (switches.has(Switch.Theatre)) TheatreLook.of(switches) else base.theatre,
                vista = if (switches.has(Switch.Vista)) VistaLook.of(switches) else base.vista,
            )
        }
    }
}
