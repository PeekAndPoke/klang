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
import io.peekandpoke.klang.audio_bridge.range
import io.peekandpoke.klang.common.infra.klangMapOf
import java.lang.management.ManagementFactory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * The chain's `crush` and `coarse` (KLANG-00503) allocate nothing in `process`, measured on the JVM by the bytes this
 * thread allocates (`ThreadMXBean`), the [KatalystNoiseAllocationSpec] way: ten runs of 1,000 blocks, the fewest bytes
 * of the runs from the fifth on must be 0. Both stages with a slot, both with a modulated knob that crosses their
 * bypass values every few blocks, and both inside a 4x region. V8 is the JS cost probe's (`KLANG_PROBE_JS_ALLOC`).
 */
class KatalystCrushCoarseAllocationSpec : StringSpec({

    val mx = ManagementFactory.getThreadMXBean() as ThreadMXBean

    fun bytes(): Double = mx.currentThreadAllocatedBytes.toDouble()

    "10,000 blocks of crush and coarse, slotted, modulated across their bypass values and in a region, allocate nothing" {
        val dsl = Kat {
            it.crush(Kat.param("bits", 5.0))
                .coarse(Kat.param("factor", 3.0))
                .crush(Kat.sine(3.kat).range(from = 0.kat, to = 9.kat))
                .coarse(Kat.sine(2.kat).range(from = (-1).kat, to = 7.kat))
                .oversampleBy(4) { r -> r.crush(4.kat).coarse(4.5.kat) }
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

        chain.applyParams(klangMapOf("bits" to 6.0, "factor" to 2.5))

        for (run in 0 until 10) {
            val b0 = bytes()

            for (i in 0 until 1000) {
                for (k in 0 until 128) {
                    val x = 0.5 * sin(2.0 * PI * 0.01 * (block * 128 + k))

                    ctx.mixBuffer.left[k] = x
                    ctx.mixBuffer.right[k] = -x
                }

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
        withClue("the stages passed sound (sum of a sample per block: $heard)") { heard shouldBeGreaterThan 1.0 }
    }
})
