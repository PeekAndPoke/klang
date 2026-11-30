/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.katalyst

import com.sun.management.ThreadMXBean
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.warehouse.ReverbUnits
import io.peekandpoke.klang.audio_be.warehouse.SizedBuffers
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.times
import io.peekandpoke.klang.common.infra.klangMapOf
import java.lang.management.ManagementFactory
import kotlin.math.abs

/**
 * The chain's source stages (KLANG-00497) allocate nothing in `process`, measured on the JVM by the bytes this thread
 * allocates (`ThreadMXBean`), the [KatalystKnobModulatorAllocationSpec] way: ten runs of 1,000 blocks, the fewest bytes
 * of the runs from the fifth on must be 0. The chain holds all five noises, one inside a 4x region (the lift), one with
 * a modulated knob and one with a slot, and a noise times `Kat.level()` in a `superimpose` (the path meter and its
 * follower); the input flips between 0.5 and silence every 200 blocks, so the follower's attack and release both run.
 * V8 is the JS cost probe's (`KLANG_PROBE_JS_ALLOC`).
 */
class KatalystNoiseAllocationSpec : StringSpec({

    val mx = ManagementFactory.getThreadMXBean() as ThreadMXBean

    fun bytes(): Double = mx.currentThreadAllocatedBytes.toDouble()

    "10,000 blocks of a chain with every source and a level follower rising and falling allocate nothing" {
        val dsl = Kat {
            it.plus(Kat.whitenoise(color = Kat.sine(0.3.kat).times(0.5.kat)))
                .plus(Kat.pinknoise().highpass(freq = 2000.kat))
                .plus(Kat.brownnoise(leak = Kat.param("leak", 0.02)))
                .oversampleBy(4) { r -> r.plus(Kat.dust(density = 0.9.kat, tail = 3.kat, bipolar = 1.kat)) }
                .plus(Kat.crackle())
                .superimpose({ Kat.whitenoise().mul(Kat.level()) })
                .times(0.1.kat)
        }
        val chain = KatalystChainBuilder.build(
            dsl = dsl,
            sampleRate = 48000,
            blockFrames = 128,
            rings = SizedBuffers.forRings(48000),
            reverbs = ReverbUnits(48000),
        )
        val ctx = KatalystContext(blockFrames = 128, mixBuffer = StereoBuffer(128))
        var block = 0
        var heard = 0.0
        var fewest = Double.MAX_VALUE

        chain.applyParams(klangMapOf("leak" to 0.05))

        for (run in 0 until 10) {
            val b0 = bytes()

            for (i in 0 until 1000) {
                val input = if ((block / 200) % 2 == 0) 0.5 else 0.0

                ctx.mixBuffer.left.fill(input)
                ctx.mixBuffer.right.fill(input)
                chain.process(ctx)
                heard += abs(ctx.mixBuffer.left[64])
                block++
            }

            val b1 = bytes()

            if (run >= 4) {
                fewest = minOf(fewest, b1 - b0)
            }
        }

        withClue("the fewest bytes a run of 1,000 blocks took was $fewest") { fewest shouldBe 0.0 }
        withClue("the sources really sounded (sum of a sample per block: $heard)") { heard shouldBeGreaterThan 1.0 }
    }
})
