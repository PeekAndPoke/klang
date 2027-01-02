/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.X_AXIS
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.Z_AXIS
import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

// How a player moves with the music apart from playing: the nod and the wandering.

/**
 * A player's character: how they move with the music apart from playing. Each player has one of their own, so no
 * two move alike, and a little chance in everything, so nobody moves like a machine.
 */
data class Traits(
    /** How deep the nod is. */
    val depth: Double = 1.0,
    /** How much each of the bar's four beats counts. */
    val beats: List<Double> = listOf(1.0, 0.5, 0.8, 0.5),
    /** Late (lazy) or early (eager), in beats. */
    val lag: Double = 0.0,
    /** How round the nod is, in beats (more is smoother). */
    val soft: Double = 0.10,
    /** How much a nod's depth and timing vary. */
    val chance: Double = 0.3,
    /** How often a nod is a faint one, 0 to 1: none is left out, or two in a row look as if they had stopped. */
    val faint: Double = 0.0,
    /** How far the head turns, the head tilts and the trunk leans as they wander, in radians. */
    val look: Double = 0.10,
    val tilt: Double = 0.05,
    val lean: Double = 0.02,
    /** How little the sound's energy changes the movement: 0 follows it fully, 1 is always the same. */
    val steady: Double = 0.0,
    /** The head goes all the way only in fits; null: always. */
    val fits: Fits? = null,
    /** Which parts of the body take the beat, each a factor. */
    val parts: Parts = Parts(),
) {
    /** [every]: how long a mood lasts, in beats. [share]: how much of the time is a fit, 0 to 1. [calm]: the head's share between fits. */
    data class Fits(val every: Double, val share: Double, val calm: Double)

    /** [head]: the nod itself. [trunk]: leaning into it. [knees]: giving on the beat. [sway]: the hips going from side to side. */
    data class Parts(val head: Double = 1.0, val trunk: Double = 1.0, val knees: Double = 1.0, val sway: Double = 1.0)
}

/**
 * How one player moves with the music, apart from playing: the nod and a slow wandering of head and trunk, by
 * their [traits], with the [show]'s chance under [seed] (each player's own).
 */
class Mover(private val show: Show, private val seed: Double, val traits: Traits = Traits()) {

    /** The parts' shares just now: the head's changes with the fits ([nod] sets it). */
    var parts: Traits.Parts = traits.parts
        private set

    /**
     * One beat's nod at [beat]: round on both sides, down a little faster than up. The [livelier] the playing, the more the
     * lesser beats count too, so a fast run is nodded on every beat.
     *
     * Where the beat is quicker than [QUICK] the bar's second and fourth have half the nod of the beat before, however lively the
     * playing: full nods that quick make the figures look small, and none there at all looks like half the song's tempo (the
     * maintainer, 2027-01-01).
     */
    private fun one(index: Int, beat: Double, livelier: Double): Double {
        val c = traits
        val mine = show.own(index, seed)

        val full = if (show.own(index, seed + 7) < c.faint) FAINT else 1.0
        val between = show.bpm > QUICK && index.mod(2) == 1
        val counts = c.beats[(if (between) index - 1 else index).mod(4)]
        val share = if (between) IN_BETWEEN else 1.0
        val weight = share * (counts + (1 - counts) * EVERY_BEAT * livelier) * (1 - c.chance * 0.6 + c.chance * 1.2 * mine)
        val phase = beat - index - c.lag - (show.own(index, seed + 3) - 0.5) * 0.12 * c.chance

        return full * weight * exp(-(phase * phase) / (if (phase < 0) 0.030 else 0.110))
    }

    /**
     * The nod at [beat] (in beats), from 0 to about 1, in a fast run played loud well above it: as strong as the sound's energy
     * over the last second and a half, so it never follows a single loud moment. And as deep as the player plays much
     * ([lively], see [Playing.lively]), deeper still where a passage has just begun ([fresh], see [Playing.fresh]).
     */
    fun nod(beat: Double, lively: Double, fresh: Double): Double {
        val c = traits
        val livelier = lively * lively

        c.fits?.let { fits ->
            // a slow mood, wandering between -1 and 1: above its threshold it is a fit, eased in and out
            val mood = show.drift(beat / fits.every, seed + 21)
            // (a fast run is one too)
            val fit = max(min(1.0, max(0.0, (mood - (1 - 2 * fits.share)) / 0.3)), smooth((lively - 0.7) / 0.3))

            parts = parts.copy(head = traits.parts.head * (fits.calm + (1 - fits.calm) * fit * fit * (3 - 2 * fit)))
        }

        // rounded: the mean over a short stretch round this moment, so nothing in it is abrupt
        var sum = 0.0

        for (k in -2..2) {
            val b = beat + k * c.soft / 2
            val index = floor(b).toInt()

            sum += (3 - abs(k)) * max(one(index - 1, b, livelier), max(one(index, b, livelier), one(index + 1, b, livelier)))
        }

        return c.depth * (sum / 9) * (0.12 + 1.05 * strength()) * (NOD_LEAST + NOD_LIVELY * lively + NOD_FRESH * fresh)
    }

    /** How strong the movement is right now: the sound's energy, or for a steady player mostly a fixed amount. */
    fun strength(): Double {
        val live = min(1.25, max(0.0, (show.energy.slow - 0.12) / 0.5))

        return live + (0.85 - live) * traits.steady
    }

    /**
     * What a sudden burst of sound adds, for the body only (trunk and knees): the head never jerks with it (the
     * maintainer, 2026-11-15: "the body can move like this but the nods are too much").
     */
    fun burst(): Double = traits.depth * 0.25 * show.energy.burst * strength() * (1 - traits.steady)

    /**
     * The slow wandering at [t] (seconds): the head looks about and tilts, the trunk leans; applied on top of the
     * pose. [calm]: how much less of it there is just now (0: all of it, 1: none), as while a member stares.
     */
    fun apply(rig: Rig, t: Double, calm: Double = 0.0) {
        val c = traits
        val alive = alive(calm)

        rig.turn("head", Y_AXIS, c.look * alive * show.drift(t * 0.23, seed + 11))
        rig.turn("head", Z_AXIS, c.tilt * alive * show.drift(t * 0.31, seed + 12))
        rig.turn("chest", Z_AXIS, chestRoll(t = t, calm = calm))
        rig.turn("chest", X_AXIS, chestLean(t = t, calm = calm))
    }

    /** How far the wandering tilts the chest to a side at [t] (radians round the figure's Z), as [apply] turns it. */
    fun chestRoll(t: Double, calm: Double): Double = traits.lean * alive(calm) * show.drift(t * 0.13, seed + 13)

    /** How far it leans the chest forward at [t] (radians round the figure's X), as [apply] turns it. */
    fun chestLean(t: Double, calm: Double): Double = traits.lean * 0.6 * alive(calm) * show.drift(t * 0.17, seed + 14)

    /** How strong the wandering is: more while the music is loud, and less the more [calm] the member is. */
    private fun alive(calm: Double): Double = (0.5 + 0.5 * min(1.0, show.energy.slow / 0.6)) * (1 - calm)

    private companion object {
        /** How deep the nod is of one who hardly plays, how much a fast run adds, and how much a passage's beginning (see [nod]). */
        const val NOD_LEAST = 0.65
        const val NOD_LIVELY = 0.85
        const val NOD_FRESH = 0.3

        /** Above this pace, in beats a minute, the nods between the strong beats are only [IN_BETWEEN] as deep. */
        const val QUICK = 100.0
        const val IN_BETWEEN = 0.5

        /** How deep a faint nod is beside a full one. */
        const val FAINT = 0.6

        /** How far a fast run lifts the bar's lesser beats to its strongest, 0 to 1. */
        const val EVERY_BEAT = 0.7
    }
}
