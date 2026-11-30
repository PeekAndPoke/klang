/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.katalyst

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.peekandpoke.klang.audio_be.Oversampler
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.ignitor.BrownNoiseOracle
import io.peekandpoke.klang.audio_be.ignitor.CrackleOracle
import io.peekandpoke.klang.audio_be.ignitor.DustOracle
import io.peekandpoke.klang.audio_be.ignitor.PinkNoiseOracle
import io.peekandpoke.klang.audio_be.ignitor.WhiteNoiseOracle
import io.peekandpoke.klang.audio_be.warehouse.ReverbUnits
import io.peekandpoke.klang.audio_be.warehouse.SizedBuffers
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystBuilder
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.times
import io.peekandpoke.klang.common.infra.KlangMap
import io.peekandpoke.klang.common.infra.klangMapOf
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The chain's source stages (`KatalystNoiseEffect`, KLANG-00497): `Kat.whitenoise`, `pinknoise`, `brownnoise`, `dust`
 * and `crackle` on a chain, built and run as a host runs them (`KatalystChainBuilder`, `KatalystChain.process`).
 *
 * **The oracles are written in the tests**: the noise laws in `_noise_law_oracles.kt` (the voice's `NoiseLawSpec` holds
 * the voice to the same ones). A source is STEADY (the maintainer's redesign of 2026-11-29): it renders its noise every
 * block from the first, with no gate. Left and right each replay the stream the stage was seeded with
 * (`katalystSourceSeed`: the host, the source's ordinal, the side), so the compare is bit for bit.
 */
class KatalystNoiseEffectSpec : StringSpec({

    val blockFrames = 128
    val frames = 128

    fun build(dsl: KatalystDsl, sampleRate: Int = 48000, host: Int = 3): KatalystChain = KatalystChainBuilder.build(
        dsl = dsl,
        sampleRate = sampleRate,
        blockFrames = blockFrames,
        rings = SizedBuffers.forRings(sampleRate),
        reverbs = ReverbUnits(sampleRate),
        noiseHost = host,
    )

    /** The chain of one source and nothing else. */
    fun chainOf(source: KatalystBuilder): KatalystDsl = source.node

    class Out(val left: DoubleArray, val right: DoubleArray)

    /**
     * Runs [chain] for [blocks] blocks, the bus filled with [input] before each block (the source drops it). [params]
     * gives the owner's map of a block, applied before it as an owner's commit does (null: no owner, the chain's own
     * values); [stopped] the host's stop signal of a block (`KatalystContext.stopped`).
     */
    fun run(
        chain: KatalystChain,
        blocks: Int,
        params: (Int) -> KlangMap<Double>? = { null },
        input: Double = 0.25,
        ctx: KatalystContext = KatalystContext(blockFrames = blockFrames, mixBuffer = StereoBuffer(blockFrames)),
        stopped: (Int) -> Boolean = { false },
    ): Out {
        val left = DoubleArray(blocks * blockFrames)
        val right = DoubleArray(blocks * blockFrames)

        for (b in 0 until blocks) {
            ctx.mixBuffer.left.fill(input)
            ctx.mixBuffer.right.fill(-input)
            ctx.stopped = stopped(b)
            chain.applyParams(params(b))
            chain.process(ctx)
            ctx.mixBuffer.left.copyInto(destination = left, destinationOffset = b * blockFrames)
            ctx.mixBuffer.right.copyInto(destination = right, destinationOffset = b * blockFrames)
        }

        return Out(left, right)
    }

    /** The expected output of one side over [blocks] blocks: the noise oracle's blocks, one after the other. */
    fun expected(blocks: Int, noise: (block: Int) -> DoubleArray): DoubleArray {
        val out = DoubleArray(blocks * blockFrames)

        for (b in 0 until blocks) {
            noise(b).copyInto(destination = out, destinationOffset = b * blockFrames)
        }

        return out
    }

    fun sameBits(clue: String, got: DoubleArray, want: DoubleArray) {
        withClue("$clue: frames") { got.size shouldBe want.size }

        for (i in got.indices) {
            if (got[i].toBits() != want[i].toBits()) {
                withClue("$clue: frame $i (block ${i / blockFrames})") { got[i] shouldBe want[i] }
            }
        }
    }

    fun seed(host: Int, ordinal: Int, side: Int): Random = Random(katalystSourceSeed(host = host, ordinal = ordinal, side = side))

    /** One source kind: its door, and its oracle as a block function over the stream [rng] at [rate]. */
    class Kind(val name: String, val door: KatalystBuilder, val oracle: (rng: Random, rate: Double) -> (Int) -> DoubleArray)

    val kinds = listOf(
        Kind("whitenoise()", Kat.whitenoise()) { rng, rate ->
            WhiteNoiseOracle(rng).let { o -> { _ -> o.block(frames = frames, color = 0.0, sampleRate = rate) } }
        },
        Kind("whitenoise(-0.6)", Kat.whitenoise(color = (-0.6).kat)) { rng, rate ->
            WhiteNoiseOracle(rng).let { o -> { _ -> o.block(frames = frames, color = -0.6, sampleRate = rate) } }
        },
        Kind("pinknoise()", Kat.pinknoise()) { rng, _ -> PinkNoiseOracle(rng).let { o -> { _ -> o.block(frames = frames) } } },
        Kind("brownnoise()", Kat.brownnoise()) { rng, rate ->
            BrownNoiseOracle(rng).let { o -> { _ -> o.block(frames = frames, leak = 0.02, sampleRate = rate) } }
        },
        Kind("brownnoise(0.2)", Kat.brownnoise(leak = 0.2.kat)) { rng, rate ->
            BrownNoiseOracle(rng).let { o -> { _ -> o.block(frames = frames, leak = 0.2, sampleRate = rate) } }
        },
        Kind("dust()", Kat.dust()) { rng, rate ->
            DustOracle(rng).let { o -> { _ -> o.block(frames = frames, density = 0.2, tail = 1.0, bipolar = 0.0, sampleRate = rate) } }
        },
        Kind("dust(0.9, 3, 1)", Kat.dust(density = 0.9.kat, tail = 3.kat, bipolar = 1.kat)) { rng, rate ->
            DustOracle(rng).let { o -> { _ -> o.block(frames = frames, density = 0.9, tail = 3.0, bipolar = 1.0, sampleRate = rate) } }
        },
        Kind("crackle()", Kat.crackle()) { rng, _ -> CrackleOracle(rng).let { o -> { _ -> o.block(frames = frames, chaos = 1.5) } } },
        Kind("crackle(1.95)", Kat.crackle(chaos = 1.95.kat)) { rng, _ ->
            CrackleOracle(rng).let { o -> { _ -> o.block(frames = frames, chaos = 1.95) } }
        },
    )

    "each noise's law on both sides, each its own stream, from the first sample, at 48 and 44.1 kHz" {
        val blocks = 40

        for (rate in listOf(48000, 44100)) {
            for (kind in kinds) {
                val out = run(build(chainOf(kind.door), sampleRate = rate), blocks)
                val left = kind.oracle(seed(host = 3, ordinal = 0, side = 0), rate.toDouble())
                val right = kind.oracle(seed(host = 3, ordinal = 0, side = 1), rate.toDouble())

                sameBits("${kind.name} at $rate Hz, left", out.left, expected(blocks, left))
                sameBits("${kind.name} at $rate Hz, right", out.right, expected(blocks, right))
            }
        }
    }

    "left and right differ, a render repeats, and another host, the output, or a second source plays another stream" {
        val blocks = 30
        val one = run(build(chainOf(Kat.pinknoise()), host = 3), blocks)
        val again = run(build(chainOf(Kat.pinknoise()), host = 3), blocks)
        val otherCylinder = run(build(chainOf(Kat.pinknoise()), host = 4), blocks)
        val output = run(build(chainOf(Kat.pinknoise()), host = KATALYST_MASTER_NOISE_HOST), blocks)

        withClue("left and right are two streams") { one.left.toList() shouldNotBe one.right.toList() }
        withClue("the same chain on the same host renders the same bits") {
            again.left.toList() shouldBe one.left.toList()
            again.right.toList() shouldBe one.right.toList()
        }
        withClue("another cylinder plays another hiss") { otherCylinder.left.toList() shouldNotBe one.left.toList() }
        withClue("the output plays another hiss") { output.left.toList() shouldNotBe one.left.toList() }

        // Two sources in one chain: the second is ordinal 1 on the same host, its own pair of streams.
        val two = run(build(Kat { it.plus(Kat.whitenoise()).plus(Kat.whitenoise()) }), blocks, input = 0.0)
        val first = expected(blocks, noise = kinds[0].oracle(seed(host = 3, ordinal = 0, side = 0), 48000.0))
        val second = expected(blocks, noise = kinds[0].oracle(seed(host = 3, ordinal = 1, side = 0), 48000.0))
        // `plus` is `parallel(dry, signal)`, summed: (0 + first) is the first plus; then (that) + second.
        val want = DoubleArray(first.size) { (0.0 + first[it]) + second[it] }

        sameBits("two whitenoise sources, left", two.left, want)
    }

    "a knob from the cylinder's state: a Kat.param read through the owner's map, a non-finite value reads as the default" {
        val blocks = 30
        val dsl = chainOf(Kat.whitenoise(color = Kat.param("hiss.color", 0.0)))
        val written = run(build(dsl), blocks, params = { klangMapOf("hiss.color" to -0.8) })
        val tilted = WhiteNoiseOracle(seed(host = 3, ordinal = 0, side = 0))

        sameBits("color written -0.8", written.left, expected(blocks) { tilted.block(frames = frames, color = -0.8, sampleRate = 48000.0) })

        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY)) {
            val hum = build(chainOf(Kat.brownnoise(leak = Kat.param("hum.leak", 0.3))))
            val unset = run(hum, blocks, params = { klangMapOf("hum.leak" to bad) })
            val walk = BrownNoiseOracle(seed(host = 3, ordinal = 0, side = 0))

            // A non-finite write is unset, and an unset knob is the stage's default, the Ignitor slot's 0.02 (the
            // Katalyst rule; the param's own default, 0.3, is what it reads while nothing writes it).
            sameBits("leak written $bad", unset.left, expected(blocks) { walk.block(frames = frames, leak = 0.02, sampleRate = 48000.0) })
        }

        val unwritten = run(build(chainOf(Kat.brownnoise(leak = Kat.param("hum.leak", 0.3)))), blocks, params = { klangMapOf() })
        val walk = BrownNoiseOracle(seed(host = 3, ordinal = 0, side = 0))

        sameBits(
            "leak not written: the param's default",
            unwritten.left,
            expected(blocks) { walk.block(frames = frames, leak = 0.3, sampleRate = 48000.0) },
        )

        // A non-finite CONSTANT reads as the stage's default (the Ignitor slot's value): chaos 1.5.
        val nan = run(build(chainOf(Kat.crackle(chaos = Double.NaN.kat))), blocks)
        val map = CrackleOracle(seed(host = 3, ordinal = 0, side = 0))

        sameBits("chaos NaN", nan.left, expected(blocks) { map.block(frames = frames, chaos = 1.5) })

        // Every dust knob at once, each one non-finite, each read as its own default (0.2, 1, 0).
        val dust = run(
            build(chainOf(Kat.dust(density = Double.NaN.kat, tail = Double.NEGATIVE_INFINITY.kat, bipolar = Double.NaN.kat))),
            blocks,
        )
        val pops = DustOracle(seed(host = 3, ordinal = 0, side = 0))

        sameBits(
            "dust all non-finite",
            dust.left,
            expected(blocks) { pops.block(frames = frames, density = 0.2, tail = 1.0, bipolar = 0.0, sampleRate = 48000.0) },
        )
    }

    "the owner's map moves a Kat.param knob after block 0: each block reads the value its block's map holds" {
        val blocks = 30
        val colors = DoubleArray(30) { b -> if (b < 10) -0.8 else if (b < 20) 0.6 else 0.0 }
        val maps = colors.map { klangMapOf("hiss.color" to it) }
        val out = run(build(chainOf(Kat.whitenoise(color = Kat.param("hiss.color", 0.0)))), blocks, params = { maps[it] })
        val o = WhiteNoiseOracle(seed(host = 3, ordinal = 0, side = 0))

        sameBits(
            "color -0.8, then 0.6, then 0",
            out.left,
            expected(blocks) { b -> o.block(frames = frames, color = colors[b], sampleRate = 48000.0) },
        )
    }

    "a modulator on a source knob moves it per block: the colour as 0.4 times a sine, the block values written out here" {
        // The EIGHTH clock (an eighth of a cycle per block) and a phase of 0.3: block k reads
        // 0.4 * sin(2 pi (k mod 8 / 8 + 0.3)), never exactly 0, so the tilt's branch never flips on a rounding.
        val blocks = 24
        val lfo = Kat.sine(EIGHTH_HZ.kat) { it.phase(0.3.kat) }.times(0.4.kat)
        val out = run(build(chainOf(Kat.whitenoise(color = lfo))), blocks)
        val o = WhiteNoiseOracle(seed(host = 3, ordinal = 0, side = 0))
        val want = expected(blocks) { b -> o.block(frames = frames, color = 0.4 * handSine((b % 8) * 0.125 + 0.3), sampleRate = 48000.0) }

        for (i in want.indices) {
            withClue("frame $i (block ${i / blockFrames})") { out.left[i] shouldBe (want[i] plusOrMinus 1e-9) }
        }

        // Engagement: the same noise at a colour held at the first block's value differs from block 1 on.
        val held = WhiteNoiseOracle(seed(host = 3, ordinal = 0, side = 0))
        val fixed = expected(blocks) { held.block(frames = frames, color = 0.4 * handSine(0.3), sampleRate = 48000.0) }

        withClue("a held colour renders other samples") {
            (blockFrames until 3 * blockFrames).any { abs(out.left[it] - fixed[it]) > 1e-6 } shouldBe true
        }
    }

    "a reset clears the noise's own state; the stream runs on" {
        val blocks = 30
        val chain = build(chainOf(Kat.brownnoise(leak = 0.01.kat)))
        val rng = seed(host = 3, ordinal = 0, side = 0)
        val first = run(chain, blocks)

        chain.reset()

        val second = run(chain, blocks)
        val o1 = BrownNoiseOracle(rng)

        sameBits("before the reset", first.left, expected(blocks) { o1.block(frames = frames, leak = 0.01, sampleRate = 48000.0) })

        // After the reset: a fresh walk (state 0) on the SAME stream, continuing where the first life stopped.
        val o2 = BrownNoiseOracle(rng)

        sameBits("after the reset", second.left, expected(blocks) { o2.block(frames = frames, leak = 0.01, sampleRate = 48000.0) })

        // Crackle reseeds its map from the stream at a reset, two draws, as at its build.
        val crackle = build(chainOf(Kat.crackle()))
        val crng = seed(host = 3, ordinal = 0, side = 0)
        val c1 = CrackleOracle(crng)

        sameBits("crackle, before", run(crackle, blocks).left, expected(blocks) { c1.block(frames = frames, chaos = 1.5) })
        crackle.reset()

        val c2 = CrackleOracle(crng)

        sameBits("crackle, after", run(crackle, blocks).left, expected(blocks) { c2.block(frames = frames, chaos = 1.5) })
    }

    "a source is steady: it holds no tail, declares none, sounds on silence as an offset does, and is no endless tail" {
        // As an authored offset (`plus(0.1)`): the cylinder's silence scan keeps it while its noise sounds, and a swap's
        // leaving chain holding one is cut at the fade's end; unlike one, a stopped engine does not hold it.
        val chain = build(Kat { it.plus(Kat.whitenoise()).plus(Kat.dust()) })
        val ctx = KatalystContext(blockFrames = blockFrames, mixBuffer = StereoBuffer(blockFrames))

        chain.declaresTail shouldBe false
        chain.applyParams(null)

        for (b in 0 until 50) {
            chain.process(ctx)

            withClue("block $b") { chain.hasTail() shouldBe false }
        }

        chain.soundsOnSilence() shouldBe true
        // Not endless at a stop: a source fades out at the stop (the maintainer, 2026-11-29), so it holds no 20 s.
        chain.sustainsItself() shouldBe false
        chain.holdsSource shouldBe true

        withClue("inside a parallel branch and a region too") {
            val nested = build(Kat { it.parallel({ b -> b }, { b -> b.oversampleBy(2) { r -> r.plus(Kat.pinknoise()) } }) })

            nested.soundsOnSilence() shouldBe true
        }
        withClue("a chain without a source does not") {
            build(Kat { it.gain(0.5.kat) }).soundsOnSilence() shouldBe false
            build(Kat { it.gain(0.5.kat) }).holdsSource shouldBe false
        }
    }

    "k.plus(signal) is the bus as it is plus the noise, sample for sample, and the input is never dropped from the dry side" {
        val blocks = 30
        val out = run(build(Kat { it.plus(Kat.pinknoise()) }), blocks, input = 0.25)
        val o = PinkNoiseOracle(seed(host = 3, ordinal = 0, side = 0))
        val noise = expected(blocks) { o.block(frames = frames) }

        sameBits("bus plus pink, left", out.left, DoubleArray(noise.size) { (0.0 + 0.25) + noise[it] })

        // The source alone REPLACES the bus: a non-finite input is dropped, the output is the noise.
        val alone = run(build(chainOf(Kat.pinknoise())), blocks, input = Double.NaN)

        sameBits("a NaN input is dropped", alone.left, noise)
    }

    "inside oversampleBy(4) the noise is rendered at the base rate and lifted: the region's round trip of the base noise" {
        val blocks = 40
        val inside = run(build(Kat { it.oversampleBy(4) { r -> r.plus(Kat.whitenoise()) } }), blocks, input = 0.0)

        // The oracle: the base-rate noise lifted by a fresh 4x up conversion from the base rate, then the region's down
        // conversion; the dry branch is 0 + 0 here.
        val base = WhiteNoiseOracle(seed(host = 3, ordinal = 0, side = 0))
        val up = Oversampler(stages = 2)
        val down = Oversampler(stages = 2)
        val fast = blockFrames * 4
        val want = DoubleArray(blocks * blockFrames)
        val work = DoubleArray(fast)

        for (b in 0 until blocks) {
            val n = base.block(frames = frames, color = 0.0, sampleRate = 48000.0)

            up.upsample(source = n, offset = 0, length = blockFrames, work = work)

            for (i in 0 until fast) {
                work[i] = 0.0 + work[i]
            }

            down.decimate(work = work, target = want, offset = b * blockFrames, length = blockFrames)
        }

        sameBits("whitenoise in a 4x region", inside.left, want)
    }

    "inside a region a noise keeps its level and its sound per second: white, pink and dust within 0.1 dB of outside" {
        val blocks = 800

        fun rmsDb(a: DoubleArray, from: Int = 40 * blockFrames): Double {
            var s = 0.0

            // past the opening and the converters' settling
            for (i in from until a.size) {
                s += a[i] * a[i]
            }

            return 20.0 * log10(sqrt(s / (a.size - from)))
        }

        for (kind in listOf(kinds[0], kinds[2], kinds[6])) {
            val outside = run(build(Kat { it.plus(kind.door) }), blocks, input = 0.0)
            val inside = run(build(Kat { it.oversampleBy(4) { r -> r.plus(kind.door) } }), blocks, input = 0.0)
            val diff = rmsDb(inside.left) - rmsDb(outside.left)

            withClue("${kind.name}: level inside minus outside, $diff dB") {
                diff shouldBe (0.0 plusOrMinus 0.1)
            }
        }

        // The wrong variant, rendered here: white noise drawn at the REGION's rate and brought down by the region's
        // converter loses the power above the base band, about 6 dB at 4x. The 0.1 dB rows above would see it.
        val o = WhiteNoiseOracle(Random(5))
        val down = Oversampler(stages = 2)
        val wrongOut = DoubleArray(800 * blockFrames)
        val plain = WhiteNoiseOracle(Random(5))
        val outsideRef = DoubleArray(800 * blockFrames)

        for (b in 0 until 800) {
            val fastBlock = o.block(4 * blockFrames, 0.0, 4 * 48000.0)

            down.decimate(work = fastBlock, target = wrongOut, offset = b * blockFrames, length = blockFrames)
            plain.block(frames = frames, color = 0.0, sampleRate = 48000.0)
                .copyInto(destination = outsideRef, destinationOffset = b * blockFrames)
        }

        val wrongDiff = rmsDb(wrongOut) - rmsDb(outsideRef)

        withClue("the wrong variant reads $wrongDiff dB") { wrongDiff shouldBeLessThan -5.0 }
    }

    "a source inside a parallel branch and inside a region sounds every block, from the first" {
        val nested = build(Kat { it.parallel({ b -> b }, { b -> b.oversampleBy(2) { r -> r.plus(Kat.whitenoise()) } }) })
        val out = run(nested, 200, input = 0.0)

        for (from in listOf(0, 50, 190)) {
            withClue("blocks $from to ${from + 10}") {
                (from * blockFrames until (from + 10) * blockFrames).maxOf { abs(out.left[it]) } shouldBeGreaterThan 0.01
            }
        }
    }

    // ── The stop (the maintainer, 2026-11-29: "noise fades out at stop"), the expectation written from the decision ──

    "at a stop the noise fades out over 50 ms to an exact 0 and draws nothing; at a resume it fades in again, the stream on" {
        // Stopped from block 20 to block 100, then running again. The fade is linear per sample, 1 / (0.05 * 48000) a
        // sample, from where it stands; at 0 the stage draws nothing, so the stream continues where it stopped.
        val stop: (Int) -> Boolean = { it in 20 until 100 }
        val out = run(build(chainOf(Kat.whitenoise())), 140, stopped = stop)
        val o = WhiteNoiseOracle(seed(host = 3, ordinal = 0, side = 0))
        val want = DoubleArray(140 * blockFrames)
        val step = 1.0 / (0.05 * 48000)
        var g = 1.0

        for (b in 0 until 140) {
            if (stop(b) && g == 0.0) {
                continue
            }

            val n = o.block(frames = frames, color = 0.0, sampleRate = 48000.0)

            for (f in 0 until blockFrames) {
                if (!stop(b) && g == 1.0) {
                    want[b * blockFrames + f] = n[f]
                } else {
                    g = (g + if (stop(b)) -step else step).coerceIn(0.0, 1.0)
                    want[b * blockFrames + f] = n[f] * g
                }
            }
        }

        sameBits("stopped at block 20, running again at block 100", out.left, want)

        withClue("an exact 0 from 2400 samples after the stop's first frame until the resume") {
            (20 * blockFrames + 2400 until 100 * blockFrames).all { out.left[it] == 0.0 && out.right[it] == 0.0 } shouldBe true
        }
        withClue("the fade is a ramp, not a cut: the largest sample step in the fade is the steady noise's own") {
            val steadyStep = (1 until 20 * blockFrames).maxOf { abs(out.left[it] - out.left[it - 1]) }
            val fadeStep = (20 * blockFrames until 20 * blockFrames + 2500).maxOf { abs(out.left[it] - out.left[it - 1]) }

            fadeStep shouldBeLessThan steadyStep * 1.05
            out.left[20 * blockFrames + 1200] shouldNotBe 0.0
        }
    }

    "after a reset a first block that is stopped is exact 0, and a running block after it ramps up from 0" {
        // A chain's second life (chains are cached by key, every landing resets the arriving one): ten running blocks,
        // a reset, a stopped first block (exact zeros, no draw), then running blocks that fade in from 0.
        val chain = build(chainOf(Kat.whitenoise()))
        val rng = seed(host = 3, ordinal = 0, side = 0)
        val o = WhiteNoiseOracle(rng)

        run(chain, 10)
        repeat(10) { o.block(frames = frames, color = 0.0, sampleRate = 48000.0) }
        chain.reset()

        val out = run(chain, 6, stopped = { it == 0 })
        val want = DoubleArray(6 * blockFrames)
        val step = 1.0 / (0.05 * 48000)
        var g = 0.0

        for (b in 1 until 6) {
            val n = o.block(frames = frames, color = 0.0, sampleRate = 48000.0)

            for (f in 0 until blockFrames) {
                g = (g + step).coerceIn(0.0, 1.0)
                want[b * blockFrames + f] = n[f] * g
            }
        }

        withClue("the stopped first block after the reset: exact zeros") {
            (0 until blockFrames).all { out.left[it] == 0.0 && out.right[it] == 0.0 } shouldBe true
        }

        sameBits("the running blocks after it ramp up from 0, the stream on", out.left, want)
    }

    "inside a region the stop's fade takes the same 50 ms, and a source in a parallel branch hears the stop" {
        for ((label, dsl) in listOf(
            "4x region" to Kat { it.oversampleBy(4) { r -> r.plus(Kat.whitenoise()) } },
            "parallel branch" to Kat { it.superimpose({ Kat.whitenoise() }) },
        )) {
            val out = run(build(dsl), 80, input = 0.0, stopped = { it >= 20 })

            withClue("$label: sounding before the stop") {
                (10 * blockFrames until 20 * blockFrames).maxOf { abs(out.left[it]) } shouldBeGreaterThan 0.1
            }
            withClue("$label: sounding halfway through the fade") {
                (20 * blockFrames + 1000 until 20 * blockFrames + 1300).maxOf { abs(out.left[it]) } shouldBeGreaterThan 0.05
            }
            withClue("$label: silent once the fade and the converters are done") {
                // The region's converters ring out under 1e-7 (measured 2.8e-8), a parallel branch is exact 0.
                (20 * blockFrames + 2600 until 80 * blockFrames).maxOf { abs(out.left[it]) } shouldBeLessThan 1e-6
            }
        }
    }
})
