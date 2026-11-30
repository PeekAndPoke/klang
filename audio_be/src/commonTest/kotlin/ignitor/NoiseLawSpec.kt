/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.ignitor

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.audio_be.AudioBuffer
import kotlin.random.Random

/**
 * **The voice's five noises render their laws bit for bit** (KLANG-00497): white, pink, brown, dust and crackle against
 * the oracles written out in `_noise_law_oracles.kt`, the same seed, block after block, at three rates, with knobs on
 * and off their defaults and knobs that change from block to block (a knob is read once per block, at its start).
 *
 * This is the proof that moving the laws into `NoiseCore`, the one home both hosts run, left the voice's samples where
 * they were: it ran green on the ignitors as they were before the move, and on the move. The compare is of the bits
 * (`toBits`), so not even a rounding may move.
 */
class NoiseLawSpec : StringSpec({

    val blockFrames = 128
    val blocks = 6
    val rates = listOf(44100, 48000, 96000)

    /** A knob that reads one value per block, from [values] in turn: not block-constant, so it is rendered. */
    class StepKnob(private val values: DoubleArray) : Ignitor {
        private var block = 0

        override fun generate(buffer: AudioBuffer, freqHz: Double, ctx: IgniteContext) {
            val v = values[block % values.size]

            block++

            for (i in ctx.offset until ctx.windowEnd) {
                buffer[i] = v
            }
        }
    }

    fun render(node: Ignitor, sampleRate: Int, blocks: Int = 6): List<DoubleArray> {
        val ctx = IgniteContext(
            sampleRate = sampleRate,
            voiceDurationFrames = sampleRate,
            gateEndFrame = sampleRate,
            scratchBuffers = ScratchBuffers(blockFrames),
            random = Random(1),
        )

        return List(blocks) { b ->
            val buffer = AudioBuffer(blockFrames)

            ctx.updateOffsetAndLength(offset = 0, length = blockFrames)
            ctx.voiceElapsedFrames = b * blockFrames
            node.generate(buffer, 220.0, ctx)
            buffer
        }
    }

    /**
     * [node] rendered over a WINDOW inside each block, frames [offset] until [offset] + [length], as a voice that starts
     * or ends inside a block renders: the samples outside it must stay as they were (NaN here).
     */
    fun renderWindow(node: Ignitor, offset: Int, length: Int, blocks: Int = 4): List<DoubleArray> {
        val ctx = IgniteContext(
            sampleRate = 48000,
            voiceDurationFrames = 48000,
            gateEndFrame = 48000,
            scratchBuffers = ScratchBuffers(blockFrames),
            random = Random(1),
        )

        return List(blocks) { b ->
            val buffer = AudioBuffer(blockFrames) { Double.NaN }

            ctx.updateOffsetAndLength(offset = offset, length = length)
            ctx.voiceElapsedFrames = b * blockFrames
            node.generate(buffer, 220.0, ctx)
            buffer
        }
    }

    fun assertSame(label: String, got: List<DoubleArray>, want: (block: Int) -> DoubleArray) {
        for (b in got.indices) {
            val w = want(b)

            for (i in 0 until blockFrames) {
                withClue("$label, block $b, sample $i") { got[b][i].toBits() shouldBe w[i].toBits() }
            }
        }
    }

    "white noise: the flat draw at color 0, the one-pole tilt off it, a color that moves between blocks" {
        val colors = listOf(0.0, -0.7, 0.5, -1.0, 1.0, 3.0, -3.0)

        for (rate in rates) {
            for (color in colors) {
                val got = render(Ignitors.whiteNoise(rng = Random(11), color = ConstantIgnitor(color)), rate)
                val oracle = WhiteNoiseOracle(Random(11))

                assertSame("color $color at $rate Hz", got) { oracle.block(blockFrames, color, rate.toDouble()) }
            }

            val moving = doubleArrayOf(0.0, -0.4, 0.0, 0.8, -0.2, 0.0)
            val got = render(Ignitors.whiteNoise(rng = Random(12), color = StepKnob(moving)), rate)
            val oracle = WhiteNoiseOracle(Random(12))

            assertSame("a moving color at $rate Hz", got) { b -> oracle.block(blockFrames, moving[b], rate.toDouble()) }
        }
    }

    "pink noise: Kellet's cascade per sample" {
        for (rate in rates) {
            val got = render(Ignitors.pinkNoise(Random(21)), rate)
            val oracle = PinkNoiseOracle(Random(21))

            assertSame("pink at $rate Hz", got) { oracle.block(blockFrames) }
        }
    }

    "brown noise: the leaky walk with the leak scaled to the rate, a leak that moves between blocks" {
        for (rate in rates) {
            for (leak in listOf(0.02, 0.3, 0.0, -0.5, 2.0)) {
                val got = render(Ignitors.brownNoise(rng = Random(31), leak = ConstantIgnitor(leak)), rate)
                val oracle = BrownNoiseOracle(Random(31))

                assertSame("leak $leak at $rate Hz", got) { oracle.block(blockFrames, leak, rate.toDouble()) }
            }

            val moving = doubleArrayOf(0.02, 0.1, 0.005, 0.5, 0.02, 0.2)
            val got = render(Ignitors.brownNoise(rng = Random(32), leak = StepKnob(moving)), rate)
            val oracle = BrownNoiseOracle(Random(32))

            assertSame("a moving leak at $rate Hz", got) { b -> oracle.block(blockFrames, moving[b], rate.toDouble()) }
        }
    }

    "dust: the default path, the tail and the bipolar path, and knobs that move between blocks" {
        // (density, tail, bipolar): the defaults' byte-identical path, then each knob off its default, then out of range
        val cases = listOf(
            Triple(0.2, 1.0, 0.0),
            Triple(0.9, 1.0, 0.0),
            Triple(0.9, 3.0, 0.0),
            Triple(0.9, 1.0, 1.0),
            Triple(0.9, 0.4, 1.0),
            Triple(1.7, -2.0, 0.6),
            Triple(-0.3, 1.0, 0.0),
        )

        for (rate in rates) {
            for ((density, tail, bipolar) in cases) {
                val node = Ignitors.dust(
                    rng = Random(41),
                    density = ConstantIgnitor(density),
                    tail = ConstantIgnitor(tail),
                    bipolar = ConstantIgnitor(bipolar),
                )
                // 60 blocks: at the default density (40 impulses a second) that holds a few impulses at every rate
                val got = render(node, rate, blocks = 60)
                val oracle = DustOracle(Random(41))

                assertSame("dust($density, $tail, $bipolar) at $rate Hz", got) {
                    oracle.block(blockFrames, density = density, tail = tail, bipolar = bipolar, sampleRate = rate.toDouble())
                }

                if (density > 0.0) {
                    withClue("dust($density, $tail, $bipolar) at $rate Hz holds impulses, not zeros against zeros") {
                        got.any { block -> block.any { it != 0.0 } } shouldBe true
                    }
                }
            }

            val densities = doubleArrayOf(0.9, 0.1, 1.0, 0.0, 0.5, 0.9)
            val tails = doubleArrayOf(1.0, 2.0, 1.0, 0.5, 4.0, 1.0)
            val bipolars = doubleArrayOf(0.0, 1.0, 1.0, 0.0, 0.6, 0.0)
            val node = Ignitors.dust(rng = Random(42), density = StepKnob(densities), tail = StepKnob(tails), bipolar = StepKnob(bipolars))
            val got = render(node, rate)
            val oracle = DustOracle(Random(42))

            assertSame("moving dust knobs at $rate Hz", got) { b ->
                oracle.block(blockFrames, density = densities[b], tail = tails[b], bipolar = bipolars[b], sampleRate = rate.toDouble())
            }
        }
    }

    "crackle: the map from its two seed draws, chaos on and off its default, above its bound, and moving" {
        for (rate in rates) {
            for (chaos in listOf(1.5, 1.0, 1.95, 2.0, 2.7, -1.0)) {
                val got = render(Ignitors.crackle(Random(51), ConstantIgnitor(chaos)), rate)
                val oracle = CrackleOracle(Random(51))

                assertSame("chaos $chaos at $rate Hz", got) { oracle.block(blockFrames, chaos) }
            }

            val moving = doubleArrayOf(1.5, 1.9, 1.1, 2.0, 1.5, 0.5)
            val got = render(Ignitors.crackle(Random(52), StepKnob(moving)), rate)
            val oracle = CrackleOracle(Random(52))

            assertSame("a moving chaos at $rate Hz", got) { b -> oracle.block(blockFrames, moving[b]) }
        }
    }

    "each noise rendered in a window inside its blocks writes the window only, the law's draws in it and nothing outside" {
        val offset = 37
        val length = 50

        fun check(label: String, got: List<DoubleArray>, want: () -> DoubleArray) {
            for (b in got.indices) {
                val w = want()

                for (i in 0 until blockFrames) {
                    val inside = i >= offset && i < offset + length

                    withClue("$label, block $b, sample $i") {
                        if (inside) {
                            got[b][i].toBits() shouldBe w[i - offset].toBits()
                        } else {
                            got[b][i].isNaN() shouldBe true
                        }
                    }
                }
            }
        }

        val white = WhiteNoiseOracle(Random(61))
        check("white -0.5", renderWindow(Ignitors.whiteNoise(rng = Random(61), color = ConstantIgnitor(-0.5)), offset, length)) {
            white.block(length, -0.5, 48000.0)
        }

        val pink = PinkNoiseOracle(Random(62))
        check("pink", renderWindow(Ignitors.pinkNoise(Random(62)), offset, length)) { pink.block(length) }

        val brown = BrownNoiseOracle(Random(63))
        check("brown", renderWindow(Ignitors.brownNoise(rng = Random(63), leak = ConstantIgnitor(0.1)), offset, length)) {
            brown.block(length, 0.1, 48000.0)
        }

        val dustNode = Ignitors.dust(
            rng = Random(64),
            density = ConstantIgnitor(1.0),
            tail = ConstantIgnitor(2.0),
            bipolar = ConstantIgnitor(1.0),
        )
        val dust = DustOracle(Random(64))
        check("dust", renderWindow(dustNode, offset, length)) {
            dust.block(length, density = 1.0, tail = 2.0, bipolar = 1.0, sampleRate = 48000.0)
        }

        val plainDust = DustOracle(Random(65))
        check("dust plain", renderWindow(Ignitors.dust(rng = Random(65), density = ConstantIgnitor(1.0)), offset, length)) {
            plainDust.block(length, density = 1.0, tail = 1.0, bipolar = 0.0, sampleRate = 48000.0)
        }

        val crackle = CrackleOracle(Random(66))
        check("crackle", renderWindow(Ignitors.crackle(Random(66), ConstantIgnitor(1.7)), offset, length)) { crackle.block(length, 1.7) }
    }
})
