/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.sound

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class WaveTrailSpec : StringSpec({

    val sampleRate = 48000.0
    val frame = 1.0 / 60.0

    /** A sound that never comes round: two low tones that share no length, [count] samples of it. */
    fun sound(count: Int): FloatArray = FloatArray(count) { i ->
        (0.5 * sin(2.0 * PI * 31.0 * i / sampleRate) + 0.4 * sin(2.0 * PI * 47.3 * i / sampleRate + 1.0)).toFloat()
    }

    /** The player's newest 2048 samples of [sound] as its sample [end] is the next to come. */
    fun newest(sound: FloatArray, end: Int): FloatArray = sound.copyOfRange(end - 2048, end)

    /** The player's newest 2048 samples at the time [t] of a tone of [hz]. */
    fun tone(hz: Double, t: Double): FloatArray =
        FloatArray(2048) { i -> sin(2.0 * PI * hz * (t - (2047 - i) / sampleRate)).toFloat() }

    /** A trail fed [frames] frames of a tone of [hz]. */
    fun fed(hz: Double, frames: Int): WaveTrail {
        val trail = WaveTrail()

        for (n in 1..frames) {
            trail.feed(samples = tone(hz = hz, t = n * frame), sampleRate = sampleRate, dt = frame)
        }

        return trail
    }

    /** The largest swing the trail holds. */
    fun WaveTrail.swing(): Double = (0 until 120).maxOf { abs(at(it / 320.0)) }

    "a low tone comes through nearly whole, as a wave of its own length along the trail" {
        val trail = fed(hz = 20.0, frames = 60)

        trail.swing() shouldBeGreaterThan 0.85
        trail.swing() shouldBeLessThan 1.0

        // it comes round every 50 ms of age: the same value one length of the wave on, the other way round half way
        for (age in listOf(0.01, 0.02, 0.03, 0.05, 0.1, 0.2)) {
            trail.at(age + 0.05) shouldBe (trail.at(age) plusOrMinus 0.02)
            trail.at(age + 0.025) shouldBe (-trail.at(age) plusOrMinus 0.02)
        }
    }

    "a high tone hardly comes through: from row to row it were noise" {
        fed(hz = 1000.0, frames = 60).swing() shouldBeLessThan 0.02
    }

    "the frames join sample by sample, however unevenly they come: the same trail as from even frames" {
        val sound = sound(count = 20000)
        val even = WaveTrail()
        val uneven = WaveTrail()

        // (both hear the same sound up to the same sample; the frames' own time says a sixtieth each time, which is
        // 800 samples: right for the one, up to 190 samples off for the other)
        for (end in listOf(4000, 4800, 5600, 6400, 7200, 8000, 8800)) {
            even.feed(samples = newest(sound = sound, end = end), sampleRate = sampleRate, dt = frame)
        }

        for (end in listOf(4000, 4650, 5600, 6210, 7200, 7990, 8800)) {
            uneven.feed(samples = newest(sound = sound, end = end), sampleRate = sampleRate, dt = frame)
        }

        uneven.lag shouldBe (even.lag plusOrMinus 1e-9)
        uneven.values.toList() shouldBe even.values.toList()
        even.swing() shouldBeGreaterThan 0.3
    }

    "the first frame takes all it is handed, later ones only what is new" {
        val sound = sound(count = 20000)
        val trail = WaveTrail()

        trail.feed(samples = newest(sound = sound, end = 4000), sampleRate = sampleRate, dt = frame)

        // 2048 samples are thirteen steps and a bit: so far the trail is filled, and no further
        abs(trail.values[12].toDouble()) shouldBeGreaterThan 0.0
        trail.values[13] shouldBe 0f

        // the same samples once more: nothing new, the trail stays
        val was = trail.values.toList()

        trail.feed(samples = newest(sound = sound, end = 4000), sampleRate = sampleRate, dt = 0.0)

        trail.values.toList() shouldBe was
    }

    "between two values the trail only ages: what is read lies as much further back as the sound went on" {
        val sound = sound(count = 20000)
        val trail = WaveTrail()

        trail.feed(samples = newest(sound = sound, end = 4000), sampleRate = sampleRate, dt = frame)

        val lag = trail.lag
        val was = listOf(0.005, 0.01, 0.02).map { trail.at(it) }

        // 40 samples on: less than what is left of a step (2048 samples are thirteen steps of 150 and 98), so no new value
        trail.feed(samples = newest(sound = sound, end = 4040), sampleRate = sampleRate, dt = 40 / sampleRate)

        trail.lag shouldBe (lag + 40 / sampleRate plusOrMinus 1e-9)
        listOf(0.005, 0.01, 0.02).map { trail.at(it + 40 / sampleRate) }.zip(was).forEach { (now, before) ->
            now shouldBe (before plusOrMinus 1e-6)
        }
        // (and the wave is not flat there: 40 samples further back it reads another value)
        abs(trail.at(0.01) - was[1]) shouldBeGreaterThan 1e-4
    }

    "a frame whose time says too much, its end found all the same: nothing is made up" {
        val sound = sound(count = 20000)
        val right = WaveTrail()
        val wrong = WaveTrail()

        for (trail in listOf(right, wrong)) {
            trail.feed(samples = newest(sound = sound, end = 4000), sampleRate = sampleRate, dt = frame)
        }

        // 1950 samples on; the one frame's time says so, the other's says 2880 (more than the samples hold)
        right.feed(samples = newest(sound = sound, end = 5950), sampleRate = sampleRate, dt = 1950 / sampleRate)
        wrong.feed(samples = newest(sound = sound, end = 5950), sampleRate = sampleRate, dt = 0.06)

        wrong.lag shouldBe (right.lag plusOrMinus 1e-9)
        wrong.values.toList() shouldBe right.values.toList()
    }

    "a frame longer than the samples hold: the trail runs on through what was missed" {
        val sound = sound(count = 20000)
        val trail = WaveTrail()

        trail.feed(samples = newest(sound = sound, end = 4000), sampleRate = sampleRate, dt = frame)

        val was = trail.at(0.01)

        // a tenth of a second on, 4800 samples: 2048 of them heard, 2752 missed
        trail.feed(samples = newest(sound = sound, end = 8800), sampleRate = sampleRate, dt = 0.1)

        // what was 10 ms old is 110 ms old now, the missed stretch lies flat before it, and the new wave is in front
        trail.at(0.11) shouldBe (was plusOrMinus 0.02)
        trail.at(0.06) shouldBe (trail.at(0.08) plusOrMinus 1e-6)
        abs(trail.at(0.01) - trail.at(0.03)) shouldBeGreaterThan 0.01
    }

    "without a wave the trail runs on and what is new of it dies away" {
        val trail = fed(hz = 20.0, frames = 60)
        val old = trail.at(0.05)

        repeat(3) { trail.rest(dt = frame) }

        // what was 50 ms old is three frames older now, as it was
        trail.at(0.05 + 3 * frame) shouldBe (old plusOrMinus 0.01)

        repeat(60) { trail.rest(dt = frame) }

        trail.swing() shouldBeLessThan 0.01
    }

    "cleared, the trail starts anew, and a time that is no number changes nothing" {
        val trail = fed(hz = 20.0, frames = 60)
        val was = trail.at(0.02)

        trail.feed(samples = tone(hz = 20.0, t = 5.0), sampleRate = sampleRate, dt = Double.NaN)
        trail.rest(dt = Double.NaN)
        trail.at(0.02) shouldBe was

        trail.clear()
        trail.swing() shouldBe 0.0
        trail.lag shouldBe 0.0

        // and takes all it is handed again, as the first time
        trail.feed(samples = tone(hz = 20.0, t = 5.0), sampleRate = sampleRate, dt = frame)
        abs(trail.values[12].toDouble()) shouldBeGreaterThan 0.0
    }

    "nothing is read beyond what the trail holds" {
        val trail = fed(hz = 20.0, frames = 60)

        trail.at(-0.01) shouldBe 0.0
        trail.at(1.0) shouldBe 0.0
        trail.at(Double.NaN) shouldBe 0.0
    }
})
