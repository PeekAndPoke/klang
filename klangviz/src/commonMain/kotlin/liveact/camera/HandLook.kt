/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import kotlin.math.exp

// The close shots of a player's hands (KLANG-00498): which hands, from where, with which lens, by the instrument
// played. Shown only right after a portrait of the same player (the maintainer, 2026-11-28: "First establish the
// person filmed and then maybe the hand or hands, but not out of the blue shot on the hands").

/** Which of a player's hands a close shot aims at: the left, the right, or between the two. */
enum class HandAim {
    Left,
    Right,
    Both,
}

/**
 * A close shot of a player's hands: the camera looks at [aim], from [from] (metres, in the player's own space: x to
 * their left, y up, z ahead of them) against where the hands are as the shot begins, through the lens [fov]
 * (degrees). [words]: what it shows, for the line at the top.
 */
data class HandLook(
    val aim: HandAim,
    val from: Triple<Double, Double, Double>,
    val fov: Double,
    val words: String,
)

/**
 * The same close shot for one who plays the other way round (a left-handed guitarist, who frets with the right hand):
 * the other hand, from the other side.
 */
fun HandLook.mirrored(): HandLook = copy(
    aim = when (aim) {
        HandAim.Left -> HandAim.Right
        HandAim.Right -> HandAim.Left
        HandAim.Both -> HandAim.Both
    },
    from = Triple(-from.first, from.second, from.third),
)

/**
 * The close shots of the hands of one who plays a strung instrument (a guitar, the bass), right-handed (a left-handed
 * player has them [mirrored]): the fretting hand on the neck, from before them on its side; the picking hand at the
 * strings, from before them on its side; both, the whole instrument between them.
 */
val STRING_HANDS: List<HandLook> = listOf(
    HandLook(aim = HandAim.Left, from = Triple(0.30, 0.18, 0.72), fov = 30.0, words = "the fretting hand"),
    HandLook(aim = HandAim.Right, from = Triple(-0.32, 0.20, 0.68), fov = 30.0, words = "the picking hand"),
    HandLook(aim = HandAim.Both, from = Triple(0.20, 0.15, 1.15), fov = 34.0, words = "both hands"),
)

/**
 * The drummer's hands: the sticks from his right, and down on the kit over his left shoulder (from before him the
 * cymbals stand in the way).
 */
val DRUM_HANDS: List<HandLook> = listOf(
    HandLook(aim = HandAim.Both, from = Triple(-0.95, 0.45, 0.55), fov = 36.0, words = "the sticks"),
    HandLook(aim = HandAim.Both, from = Triple(0.70, 0.60, -0.45), fov = 40.0, words = "the sticks, over his shoulder"),
)

/** The marimba player's hands: the mallets over the bars, from before her and above, and along the bars. */
val MARIMBA_HANDS: List<HandLook> = listOf(
    HandLook(aim = HandAim.Both, from = Triple(0.05, 0.85, 0.60), fov = 38.0, words = "the mallets"),
    HandLook(aim = HandAim.Both, from = Triple(0.95, 0.35, 0.40), fov = 34.0, words = "the mallets, along the bars"),
)

/**
 * The trumpet player's hands: the fingers on the valves, from before her on her right, and both hands from her left,
 * a little behind them (from before her the bell stands in the way).
 */
val TRUMPET_HANDS: List<HandLook> = listOf(
    HandLook(aim = HandAim.Right, from = Triple(-0.45, 0.06, 0.55), fov = 30.0, words = "the valves"),
    HandLook(aim = HandAim.Both, from = Triple(0.55, 0.15, -0.05), fov = 32.0, words = "the hands on the trumpet"),
)

/**
 * Where a close shot aims, following the hands softly (the maintainer, 2026-11-28: the camera "steady", the aim
 * "follows softly"): each frame it goes part of the way to where the hands are, so that over [EASE] seconds it has
 * gone most of the way (a stick that comes down and goes up again hardly moves it). A new shot, or a moment that does
 * not follow on from the last (the time went back, or jumped further than [GAP]), starts where the hands are.
 *
 * Remembers the last frame, so a moment shows what came before it: a departure from the camera's rule that the same
 * moment always has the same picture, as far as the aim's lag (under a second); a still (one frame) aims at the hands.
 */
class SoftAim {
    private var shot: Any? = null
    private var last: Double = Double.NaN
    private var aim: Vec3 = Vec3.ZERO

    /** Where the hands were as the shot began (or began anew): the camera stands against it. */
    var start: Vec3 = Vec3.ZERO
        private set

    /** Where the aim is at [t] for the shot [of] (told apart by identity), the hands being at [hands] now. */
    fun next(of: Any, t: Double, hands: Vec3): Vec3 {
        val since = t - last

        // NaN-guard: where the time or the aim so far is no number, the shot starts anew (the comparisons are false)
        val fresh = of !== shot || !(since >= 0.0) || !(since <= GAP) || !(aim.x == aim.x)

        if (fresh) {
            start = hands
        }

        aim = if (fresh) hands else aim + (hands - aim) * (1 - exp(-since / EASE))
        shot = of
        last = t

        return aim
    }

    companion object {
        /** In how many seconds the aim goes nearly two thirds of the way to where the hands are. */
        const val EASE = 0.8

        /** A moment more than this many seconds after the last does not follow on from it. */
        const val GAP = 0.5
    }
}
