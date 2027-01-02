/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.measures.Placement
import kotlin.math.floor

// The camera operator's sheet for one song (KLANG-00498, the camera of KLANG-00479's step 7): what the camera does and
// how often, as plain data on the song's score. Free-style, the camera's rounds draw their kinds by weights and follow
// a portrait with the player's hands by a chance; a song with a film plays its cues instead (the maintainer,
// 2026-11-28: "Some songs might need a full camera choreography, like Kokon, while other like Schmetterling will need
// more of a free-style camera cuts").

/**
 * What the camera does in one song. [kinds]: how much weight each kind of round has where the rounds draw one
 * ([Rounds.drawn]); a kind with none, or not named, is never drawn. [handsAfter]: the chance (0 to 1) that a look
 * which follows a portrait shows the same player's hands up close ([HandLook]), where they still play. [film]: the
 * song's own cues, played instead of the rounds; null: free-style.
 */
data class CameraSheet(
    val kinds: Map<RoundKind, Double> = KIND_WEIGHTS,
    val handsAfter: Double = HANDS_AFTER,
    val film: CameraFilm? = null,
) {
    companion object {
        /**
         * How often a look after a portrait shows that player's hands: three times in five (the maintainer, 2027-01-01: "we need
         * more often closeups of the hands playing and or single musicians. Not too much but a bit more often"; until then
         * two in five in one song and never in the others).
         */
        const val HANDS_AFTER = 0.6

        /**
         * The weights of the kinds of rounds. Looks, where single players are shown three times more in a row, weighs the most
         * (the same wish; it was 0.25): with the memory ([Rounds.drawn]) that makes about one round in four looks.
         */
        val KIND_WEIGHTS: Map<RoundKind, Double> = mapOf(
            RoundKind.Circle to 0.2,
            RoundKind.Arc to 0.2,
            RoundKind.Flight to 0.2,
            RoundKind.Reverse to 0.15,
            RoundKind.Looks to 0.6,
            RoundKind.Crowd to 0.15,
        )
    }
}

/** What one cue of a film shows. Each is cut to, but for [DollyBack]; the seed picks inside it where it has a choice. */
sealed interface CueShot {
    /** What it shows, in words (for the line at the top). */
    val words: String

    /** The total, as it drifts. */
    data object Total : CueShot {
        override val words: String get() = "total"
    }

    /** The stage from one of [choices] (the seed picks; at least one), never quite still. */
    data class Angle(val choices: List<Placement>) : CueShot {
        init {
            require(choices.isNotEmpty()) { "A cue on the stage has at least one angle to choose from" }
        }

        override val words: String get() = "the stage from elsewhere"
    }

    /** One of [player]'s looks (the seed picks), never quite still. */
    data class Portrait(val player: Player) : CueShot {
        override val words: String get() = player.key
    }

    /** A close shot of [player]'s hands (the seed picks which): after a portrait of them, as in the rounds. */
    data class Hands(val player: Player) : CueShot {
        override val words: String get() = "the hands of ${player.key}"
    }

    /** The slow way round [player] over the cue, from the side the seed picks; a portrait where it has no room. */
    data class Round(val player: Player) : CueShot {
        override val words: String get() = "arc round ${player.key}"
    }

    /** The reverse total, from behind the drummer, hovering. */
    data object Reverse : CueShot {
        override val words: String get() = "reverse total"
    }

    /** Along the back of the crowd over the cue, from where to where the seed picks. */
    data object Crowd : CueShot {
        override val words: String get() = "along the back of the crowd"
    }

    /**
     * From where the cue before left the camera back to the total by the dolly zoom, over the cue; a cut where that
     * looks away, or where the cue before is on the hands.
     */
    data object DollyBack : CueShot {
        override val words: String get() = "dolly back to the total"
    }
}

/** A cue of a film: from [bar] of the song (counted from 0, where the song begins) [shot], until the next cue. */
data class Cue(val bar: Int, val shot: CueShot)

/** Where a film is at a moment: the cue number [index] (counted on over the film's repeats), [u] of the way through it. */
data class CueAt(val index: Int, val cue: Cue, val u: Double)

/**
 * A song's camera, cue by cue ([cues], by their bars, the first at bar 0), over [length] bars; where the song plays
 * on, the film begins again. A cue on a player's hands comes only right after a portrait of them.
 */
data class CameraFilm(val cues: List<Cue>, val length: Int) {
    init {
        require(cues.isNotEmpty() && cues.first().bar == 0) { "A film begins with a cue at bar 0" }
        require(cues.zipWithNext().all { (a, b) -> a.bar < b.bar }) { "A film's cues follow each other bar by bar" }
        require(cues.last().bar < length) { "A film's last cue begins before its end" }
        // first the player, then the hands (the maintainer, 2026-11-28)
        require(
            cues.zipWithNext().all { (a, b) -> b.shot !is CueShot.Hands || a.shot == CueShot.Portrait(b.shot.player) } &&
                cues.first().shot !is CueShot.Hands,
        ) { "A film shows a player's hands only right after a portrait of them" }
    }

    /** Where the film is at [bar] of the song (bars, as a number); null before the song begins or where it is no number. */
    fun at(bar: Double): CueAt? {
        // NaN-guard: no time, no cue (the comparison is false)
        if (!(bar >= 0.0)) {
            return null
        }

        val repeat = floor(bar / length).toInt()
        val within = bar - repeat * length
        val i = cues.indexOfLast { it.bar <= within }
        val ends = cues.getOrNull(i + 1)?.bar ?: length
        val cue = cues[i]

        return CueAt(index = repeat * cues.size + i, cue = cue, u = ((within - cue.bar) / (ends - cue.bar)).coerceIn(0.0, 1.0))
    }

    /** The cue before the one numbered [index] (see [CueAt.index]), as [at] gives it at its very end; null for the first. */
    fun before(index: Int): CueAt? {
        if (index <= 0) {
            return null
        }

        val i = index - 1

        return CueAt(index = i, cue = cues[i % cues.size], u = 1.0)
    }

    /** A number from 0 to 1 that belongs to the cue numbered [index] and a purpose [salt], under [seed]. */
    fun chance(seed: Int, index: Int, salt: Int): Double = hash01(index * 91.3 + salt * 37.9 + seed * 0.618 + 7.0)

    /** Which of [size] choices (at least one) the cue numbered [index] shows under [seed] (a look, an angle, the hands). */
    fun pick(seed: Int, index: Int, size: Int): Int {
        require(size > 0) { "a cue picks from at least one choice" }

        return floor(chance(seed = seed, index = index, salt = 5) * size).toInt().coerceIn(0, size - 1)
    }
}
