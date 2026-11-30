/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.voices

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.audio_be.AudioBuffer
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.cylinders.Cylinders
import io.peekandpoke.klang.audio_be.ignitor.IgnitorRegistry
import io.peekandpoke.klang.audio_be.ignitor.PhasePools
import io.peekandpoke.klang.audio_be.ignitor.ScratchBuffers
import io.peekandpoke.klang.audio_be.ignitor.registerDefaults
import io.peekandpoke.klang.audio_be.katalyst.KatalystRegistry
import io.peekandpoke.klang.audio_bridge.Ign
import io.peekandpoke.klang.audio_bridge.IgnitorDsl
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.ScheduledVoice
import io.peekandpoke.klang.audio_bridge.VoiceData
import io.peekandpoke.klang.audio_bridge.distort
import io.peekandpoke.klang.audio_bridge.ign
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.mul
import io.peekandpoke.klang.audio_bridge.oversampleBy
import kotlin.random.Random

/**
 * `Kat.level()` under a voice that HANDS OVER above the base rate (KLANG-00497; the hand-over is KLANG-00214 step 3b,
 * `VoiceHandOverSpec`'s rig): the cylinder's rate buses are summed into the mix before a path's input is measured, so a
 * level in the top path of a base-rate chain hears the handed-over voice as it hears the same voice converting down
 * itself. The recorded limit: in a chain HEADED by a region the top path measures the base-rate mix alone (the rate
 * buses meet inside the head region), so its level hears nothing of such a voice; a reader after the head region does.
 */
class LevelHandOverSpec : StringSpec({

    val sampleRate = 48000
    val blockFrames = 128

    /** A tree that ENDS in a 2x region: its gain inside the body, so it hands over at 2x. */
    val handing: IgnitorDsl = Ign.saw().oversampleBy(2.ign) { it.distort(0.6.ign, "tube").mul(0.5.ign) }

    /** The same sound, its gain after the region: the voice converts down itself and lands at the base rate. */
    val converting: IgnitorDsl = Ign.saw().oversampleBy(2.ign) { it.distort(0.6.ign, "tube") }.mul(0.5.ign)

    fun voice(tree: IgnitorDsl): Voice {
        val registry = IgnitorRegistry().apply {
            registerDefaults()
            register("tree", tree)
        }
        val factory = VoiceFactory(sampleRate = sampleRate, blockFrames = blockFrames, scratchBuffers = ScratchBuffers(blockFrames))

        return factory.makeVoice(
            scheduled = ScheduledVoice(
                playbackId = "test",
                data = VoiceData.empty.copy(sound = "tree", freqHz = 220.0),
                startTime = 1000.0 / sampleRate,
                gateEndTime = 1.0,
                playbackStartTime = 0.0,
            ),
            backendStartTimeSec = 0.0,
            playbackCtx = PlaybackCtx(playbackId = "test", ignitorRegistry = registry, phasePools = PhasePools(Random(1))),
            getSample = { null },
        ) ?: error("makeVoice returned null")
    }

    /** Cylinder 0 running [chain] under [tree]'s voice, [blocks] blocks; the left side of the cylinders' mix. */
    fun render(chain: KatalystDsl, tree: IgnitorDsl, blocks: Int): DoubleArray {
        val katalysts = KatalystRegistry()
        val cylinders = Cylinders(
            blockFrames = blockFrames,
            sampleRate = sampleRate,
            silentBlocksBeforeTailCheck = 10,
            katalysts = katalysts,
        )
        val ctx = Voice.RenderContext(
            cylinders = cylinders,
            sampleRate = sampleRate,
            blockFrames = blockFrames,
            voiceBuffer = AudioBuffer(blockFrames),
            scratchBuffers = ScratchBuffers(blockFrames),
        )
        val v = voice(tree)
        val mix = StereoBuffer(blockFrames)
        val out = DoubleArray(blocks * blockFrames)

        katalysts.register("chain", chain)
        cylinders.requestChain(cylinder = 0, name = "chain")

        repeat(blocks) { block ->
            ctx.blockStart = (block * blockFrames).toDouble()
            cylinders.clearAll()
            v.render(ctx)
            mix.clear()
            cylinders.processAndMix(mix, ctx.blockStart)
            mix.left.copyInto(destination = out, destinationOffset = block * blockFrames)
        }

        return out
    }

    fun at(out: DoubleArray, block: Int): Double = out[block * blockFrames + blockFrames - 1]

    /** The chain whose output is its top path's level. */
    val reader = Kat { it.times(0.0.kat).plus(Kat.level()) }

    "a level hears a voice handed over above the base rate: the rate buses are summed in before the read" {
        val handed = render(chain = reader, tree = handing, blocks = 120)
        val converted = render(chain = reader, tree = converting, blocks = 120)

        println("level under a 2x hand-over at block 100: handed ${at(handed, 100)}, converting ${at(converted, 100)}")

        withClue("it hears the voice") { at(converted, 100) shouldBeGreaterThan 0.1 }

        for (b in 10 until 120) {
            withClue("block $b: as its converting twin") { at(handed, b) shouldBe (at(converted, b) plusOrMinus 1e-9) }
        }
    }

    "the recorded limit: in a chain headed by a region the top path's level hears nothing of a 2x voice; after the head it does" {
        val headed = Kat { it.oversampleBy(2) { r -> r.gain(1.0.kat) }.times(0.0.kat).plus(Kat.level()) }
        val top = render(chain = headed, tree = handing, blocks = 120)

        withClue("the top path measures the base-rate mix alone: 0") { (10 until 120).all { at(top, it) == 0.0 } shouldBe true }

        // A reader in a superimpose after the head region: its input is the bus at the split, the voice converted down.
        val after = Kat {
            it.oversampleBy(2) { r -> r.gain(1.0.kat) }
                .parallel({ b -> b.times(0.0.kat) }, { b -> b.times(0.0.kat).plus(Kat.level()) })
        }
        val behind = render(chain = after, tree = handing, blocks = 120)
        val converted = render(chain = reader, tree = converting, blocks = 120)

        println("a chain headed by a 2x region at block 100: top ${at(top, 100)}, after the head ${at(behind, 100)}")

        withClue("after the head the level hears the voice (${at(behind, 100)})") {
            at(behind, 100) shouldBe (at(converted, 100) plusOrMinus 0.01)
        }
    }
})
