/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * The sound's wave as it was over the last moments, its low end only: what the shadow theatre's crowd moves by (the
 * maintainer, 2026-12-20: "displace the individual audience member by the value according to their position in the
 * audience ... really on the osc data the music-player produces ... And this wave moves backwards through the
 * crowd"). A light `age` seconds of sound away from the stage reads the wave as it was that long ago ([values], the
 * newest first, [RATE] of them a second, the newest of them [lag] old), so the wave runs outward through the crowd as
 * the sound does.
 *
 * Only the low end (up to about [CUTOFF] Hz, two plain one-step filters in a row): the whole wave swings hundreds of
 * times a second, which from row to row is noise; its low end is some rows long and reads as a wave.
 *
 * Each frame [feed] takes what is new of the player's wave. The player hands out its newest samples whole, most of
 * them heard before, so the new stretch is found by where the last frame's end lies in them ([fresh]): the frames
 * join sample by sample, however unevenly they come. Where there is no wave, [rest].
 *
 * Cost: a frame's worth of samples through two sums each (some 800 at 60 frames a second), the trail moved up once
 * for each new value (some five times 128), and the search: a few compares where the frames' time is right, up to
 * some 2000 where the last frame's end is not found at all (a recording's stand-in wave never is). No allocation.
 */
class WaveTrail {

    /** The wave's low end, the newest first: `values[i]` is how it was `lag + i / RATE` seconds ago. */
    val values = FloatArray(SIZE)

    /**
     * How old the newest of the [values] is, in seconds: less than one step. The values lie a whole step apart in
     * the sound itself, whatever the frames do; a reader takes this off the age it asks for ([at] does).
     */
    var lag = 0.0
        private set

    /** The two filters' values as of the last sample taken. */
    private var low = 0.0
    private var lower = 0.0

    /** The end of the last frame's samples, by which the next frame's new stretch is found; none after a jump. */
    private val tail = FloatArray(TAIL)
    private var joined = false

    /**
     * Takes what is new of the wave: [samples] are the player's newest, the last of them now, [sampleRate] of them a
     * second; about [dt] seconds went by since the last frame (the frames' own time: a guess, [fresh] finds the true
     * stretch). The first time, and after [clear] or [rest], all of [samples] are new.
     */
    fun feed(samples: FloatArray, sampleRate: Double, dt: Double) {
        // NaN-guard: a rate or a time that is no number is no wave
        if (!(sampleRate > 0.0) || !(dt >= 0.0) || samples.size < TAIL) {
            return
        }

        val guess = (dt * sampleRate).roundToInt()
        val found = if (joined) fresh(samples = samples, guess = guess) else samples.size
        // (the last frame's end not found: what the frames' time says, as far as the samples hold it)
        val new = if (found >= 0) found else guess.coerceIn(0, samples.size)
        val each = sampleRate / RATE
        val keep = 1.0 - exp(-2.0 * PI * CUTOFF / sampleRate)
        // (how many samples the newest value is old)
        var since = lag * sampleRate

        // the end not found and more went by than the samples hold (a slow frame, a hitch): the trail runs on through
        // what was missed, on its last value, so the wave keeps its pace
        if (found < 0 && guess > samples.size) {
            since += guess - samples.size

            while (since >= each) {
                since -= each
                push(lower)
            }
        }

        for (i in samples.size - new until samples.size) {
            val sample = samples[i].toDouble()

            // NaN-guard: a sample that is no number adds nothing
            if (sample.isFinite()) {
                low += keep * (sample - low)
                lower += keep * (low - lower)
            }

            since += 1.0

            if (since >= each) {
                since -= each
                push(lower)
            }
        }

        lag = since / sampleRate

        for (i in 0 until TAIL) {
            tail[i] = samples[samples.size - TAIL + i]
        }

        joined = true
    }

    /** No wave this frame ([dt] seconds went by): the trail runs on, what is new of it dying away. */
    fun rest(dt: Double) {
        // NaN-guard: a time that is no number is no time
        if (!(dt > 0.0)) {
            return
        }

        var since = lag * RATE + dt * RATE

        while (since >= 1.0) {
            since -= 1.0
            low *= REST
            lower *= REST
            push(lower)
        }

        lag = since / RATE
        joined = false
    }

    /**
     * The wave's low end as it was [age] seconds ago, read between its values; nothing beyond what the trail holds.
     * For the specs: the crowd's shader reads [values] and [lag] the same way between the trail's ends (`waveAt` in
     * `Crowd.VERTEX`; beyond an end it holds the end's value, which no light reaches: `TwinSpec`).
     */
    fun at(age: Double): Double {
        val place = (age - lag) * RATE

        // NaN-guard: an age that is no number is beyond the trail
        if (!(age >= 0.0) || place >= SIZE - 1) {
            return 0.0
        }

        if (place <= 0.0) {
            return values[0].toDouble()
        }

        val i = place.toInt()
        val f = place - i

        return values[i] + (values[i + 1] - values[i]) * f
    }

    /**
     * How many of [samples] are new since the last frame: the last frame's end ([tail]) is looked for in them, from
     * where [guess] says it lies outward, up to [SEARCH] samples either way. Where it is not found (a frame so long
     * that its end has left the samples, or a wave that is not the one it was), -1.
     */
    private fun fresh(samples: FloatArray, guess: Int): Int {
        val most = samples.size - TAIL
        val near = guess.coerceIn(0, most)

        for (off in 0..SEARCH) {
            if (near + off <= most && endsAt(samples = samples, new = near + off)) {
                return near + off
            }

            if (off > 0 && near - off >= 0 && endsAt(samples = samples, new = near - off)) {
                return near - off
            }
        }

        return -1
    }

    /** Whether the last frame's end lies in [samples] with [new] samples after it. */
    private fun endsAt(samples: FloatArray, new: Int): Boolean {
        val from = samples.size - new - TAIL

        for (i in TAIL - 1 downTo 0) {
            if (samples[from + i] != tail[i]) {
                return false
            }
        }

        return true
    }

    /** One more value at the front; the oldest falls off. */
    private fun push(value: Double) {
        for (i in SIZE - 1 downTo 1) {
            values[i] = values[i - 1]
        }

        values[0] = value.toFloat()
    }

    /** Starts anew, nothing heard yet: for a jump in time, and while nobody moves by the wave. */
    fun clear() {
        values.fill(0f)
        low = 0.0
        lower = 0.0
        lag = 0.0
        joined = false
    }

    companion object {
        /** How many values the trail holds and how many a second: 0.4 s, the crowd's depth at `Crowd.TWIN_WAVE_SPEED`. */
        const val SIZE = 128
        const val RATE = 320.0

        /** Up to about what pitch the wave is kept, in Hz. */
        const val CUTOFF = 80.0

        /** What is left of the last value a step later where there is no wave ([rest]). */
        const val REST = 0.9

        /** How many samples of a frame's end are kept to find it again, and how far off the guess it is looked for. */
        private const val TAIL = 16
        private const val SEARCH = 1000
    }
}
