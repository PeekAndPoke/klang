/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.peekandpoke.klang.viz.liveact.Timed
import io.peekandpoke.klang.viz.liveact.lastIndexAt
import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * How much a player plays, and where they begin to play more, read from their part: what the body goes by (the
 * maintainer, 2026-12-31: "I would like the players to nod more when they play more, and when they start a passage with
 * more notes, there should be more emphasis on the starting that part").
 *
 * [plays]: the part's notes, sorted by time; what sounds together counts once. [beat]: a beat, in seconds; [from]: the
 * song's first beat. Only the notes a few seconds round a moment are asked, so a song that is known a stretch at a time
 * gives the same answers as one known whole.
 *
 * Cost: the passages are found once for each plan of the part; a frame counts the notes of five seconds.
 */
class Playing(plays: List<Timed>, private val beat: Double, private val from: Double) {

    private class Moment(override val t: Double) : Timed

    /** A passage's start: at [t], and how much more is played from there, [size], above 0 up to 1. */
    class Start(override val t: Double, val size: Double) : Timed

    private val moments: List<Moment> = buildList {
        for (play in plays) {
            if (isEmpty() || play.t - last().t > TOGETHER) {
                add(Moment(play.t))
            }
        }
    }

    /**
     * Where a passage with more notes begins, sorted: a note with clearly more notes in the bar after it than in the
     * bar before, the clearest within a bar either side; the first after a pause too.
     */
    val starts: List<Start> = passages()

    /**
     * How busily the player plays at [t], 0 (hardly) to 1 (a fast run), by the notes a second over [REACH] seconds either
     * side. It goes by the doublings, as an ear does, and has no step at a note.
     */
    fun lively(t: Double): Double {
        // NaN-guard: at no time nobody plays
        if (t != t) {
            return 0.0
        }

        var notes = 0.0
        var i = moments.lastIndexAt(t + REACH)

        while (i >= 0 && moments[i].t > t - REACH) {
            notes += 0.5 + 0.5 * cos(PI * (moments[i].t - t) / REACH)
            i--
        }

        // (the weights of an even row of notes come to REACH times the notes a second)
        val rate = notes / REACH

        return if (rate <= FEW) 0.0 else min(1.0, ln(rate / FEW) / ln(MANY / FEW))
    }

    /**
     * What the start of a passage does to the body at [t]: a little up before it (down to -[WIND_UP]), down into it right on its
     * first note (up to 1), and slowly out of it over the next beats; 0 away from any.
     */
    fun accent(t: Double): Double = nearStarts(t) { x ->
        when {
            x < -DROP -> -WIND_UP * smooth((x + LIFT) / (LIFT - DROP))
            x < 0 -> -WIND_UP + (1 + WIND_UP) * smooth((x + DROP) / DROP)
            else -> 1 - smooth(x / OUT)
        }
    }

    /** How much deeper the nods go at [t] since a passage began, 0 to 1: all through its first bar, fading over the next three. */
    fun fresh(t: Double): Double = min(1.0, nearStarts(t) { x -> smooth((x + DROP) / DROP) * (1 - smooth((x - 4) / 12)) })

    /** The sum of [shape] (of the beats since a start) over the starts near [t], each by its size. */
    private fun nearStarts(t: Double, shape: (Double) -> Double): Double {
        // NaN-guard: at no time nothing begins
        if (t != t) {
            return 0.0
        }

        var sum = 0.0
        var i = starts.lastIndexAt(t + LIFT * beat)

        while (i >= 0 && starts[i].t > t - 16 * beat) {
            sum += starts[i].size * shape((t - starts[i].t) / beat)
            i--
        }

        return sum
    }

    private fun passages(): List<Start> {
        val bar = 4 * beat
        val more = moments.indices.map { i -> moreFrom(i) }

        return moments.indices.mapNotNull { i ->
            val own = more[i]

            if (own < LEAST) {
                return@mapNotNull null
            }

            var clearest = true
            var j = i - 1

            while (clearest && j >= 0 && moments[i].t - moments[j].t < bar) {
                clearest = more[j] < own
                j--
            }

            j = i + 1

            while (clearest && j < moments.size && moments[j].t - moments[i].t < bar) {
                clearest = more[j] <= own
                j++
            }

            if (clearest) Start(t = moments[i].t, size = min(1.0, SMALLEST + (1 - SMALLEST) * (own - LEAST) / (MOST - LEAST))) else null
        }
    }

    /**
     * How much more is played in the bar from the note [i] on than in the bar before it, in doublings; less where the note is off
     * the beat (of a run's first notes the one on the beat begins it). 0 where the bar after has next to nothing. Notes on the beat
     * but for a hair, as a recording has them, are all alike: else that hair would choose among equals, and not the first.
     */
    private fun moreFrom(i: Int): Double {
        val t = moments[i].t
        val after = count(from = t, until = t + 4 * beat) / 4.0
        val before = count(from = t - 4 * beat, until = t) / 4.0

        if (after < 0.75) {
            return 0.0
        }

        val beats = (t - this.from) / beat

        return max(0.0, ln((after + 0.5) / (before + 0.5)) / ln(2.0) - OFF_BEAT * max(0.0, abs(beats - round(beats)) - ON_BEAT))
    }

    /** The notes from [from] on and before [until] (a hair early, so a note played on the border counts to what it begins). */
    private fun count(from: Double, until: Double): Int =
        moments.lastIndexAt(until - TOGETHER / 2) - moments.lastIndexAt(from - TOGETHER / 2)

    companion object {
        /** Notes this close (seconds) sound together. */
        private const val TOGETHER = 0.03

        /** How far either side of a moment the notes count, in seconds. */
        const val REACH = 2.4

        /** The notes a second of one who hardly plays, and of a fast run: 0 and 1 of [lively]. */
        private const val FEW = 1.5
        private const val MANY = 15.0

        /** How many doublings more a passage begins with at the least, and with how many it is as large as it gets. */
        private const val LEAST = 0.45
        private const val MOST = 1.8

        /** The size of the smallest. */
        private const val SMALLEST = 0.4

        /** How much less a note counts per beat it lies off the beat, and how far off still is on it (in beats). */
        private const val OFF_BEAT = 0.5
        private const val ON_BEAT = 0.05

        /** The accent, in beats: from when the body comes up, from when it drops, and how long it takes out of it; how far up. */
        private const val LIFT = 1.75
        private const val DROP = 0.55
        private const val OUT = 3.0
        const val WIND_UP = 0.35
    }
}

/**
 * What a player plays just now ([plan]), through a change of song too: whoever keeps their instrument is not eased from outside
 * there, and the next song's part begins with a long pause, so without this a body bent over a run would snap upright in one
 * frame. From the change on ([changes]) the body goes over from the part before to the new one within [EASE] seconds.
 */
class PlayingNow {
    private var now: Playing? = null
    private var before: Playing? = null
    private var changed: Double = 0.0

    /** The part as planned anew. */
    fun plan(playing: Playing) {
        now = playing
    }

    /** At [at] (seconds, the show's) another song's part takes over: the next [plan]. */
    fun changes(at: Double) {
        before = now
        changed = at
    }

    /** See [Playing.lively]. */
    fun lively(t: Double): Double = eased(t) { it.lively(t) }

    /** See [Playing.accent]. */
    fun accent(t: Double): Double = eased(t) { it.accent(t) }

    /** See [Playing.fresh]. */
    fun fresh(t: Double): Double = eased(t) { it.fresh(t) }

    /** How far the body has gone over from the part before at [t], 0 to 1; 1 where there was none. */
    private fun share(t: Double): Double = if (before == null) 1.0 else smooth((t - changed) / EASE)

    /**
     * A movement that goes by more than the part (the beat, the sound), which a change of song makes begin anew all the same: it
     * goes over from where it was in the last frame before.
     */
    inner class Carried {
        private var held: Double = 0.0

        /** The movement at [t], where it would be at [value]. Once a frame. */
        fun at(t: Double, value: Double): Double {
            val share = share(t)

            if (share >= 1) {
                held = value
            }

            return held + (value - held) * share
        }
    }

    private fun eased(t: Double, of: (Playing) -> Double): Double {
        val here = now?.let(of) ?: 0.0
        val share = share(t)
        val there = before?.takeIf { share < 1 }?.let(of) ?: return here

        return there + (here - there) * share
    }

    companion object {
        /** How long the body takes from the part before to the new one, in seconds. */
        const val EASE = 1.6
    }
}
