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
import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.warehouse.ReverbUnits
import io.peekandpoke.klang.audio_be.warehouse.SizedBuffers
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystBuilder
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.times
import io.peekandpoke.klang.common.infra.KlangMap
import io.peekandpoke.klang.common.infra.klangMapOf
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * `Kat.level(attack, release)` (`KatalystKnobDsl.Level`, `KatalystPathMeter`, KLANG-00497, the maintainer's redesign of
 * 2026-11-29): the loudness of what enters the path the knob is written in, built and run as a host runs a chain.
 *
 * **The oracle is written here**, from the decision, not from the code: per block the peak of the path's input over
 * both sides (the larger), a one-pole step `y += c * (peak - y)` with `c = 1 - exp(-128 / (t * fs))`, `t` the attack
 * while the peak is above `y`, else the release; from 0; a non-finite step keeps `y`. The knob is observed through
 * `times(0).plus(Kat.level())`: the bus scrubbed to 0, then the level as an offset, which glides over one block (a
 * modulated knob), so the block's last frame is the block's value.
 */
class KatalystLevelSpec : StringSpec({

    val blockFrames = 128

    fun build(dsl: KatalystDsl, sampleRate: Int = 48000): KatalystChain = KatalystChainBuilder.build(
        dsl = dsl,
        sampleRate = sampleRate,
        blockFrames = blockFrames,
        rings = SizedBuffers.forRings(sampleRate),
        reverbs = ReverbUnits(sampleRate),
    )

    /** A chain whose output IS the level of its input: the bus scrubbed to 0, then the level added. */
    fun reader(attack: Double = 0.005, release: Double = 0.25): KatalystDsl =
        Kat { it.times(0.0.kat).plus(Kat.level(attack = attack.kat, release = release.kat)) }

    /** One block of input per side, as a function of the absolute frame. */
    class Input(val left: (Int) -> Double, val right: (Int) -> Double)

    fun sine(amp: Double, hz: Double = 440.0, rate: Int = 48000): (Int) -> Double = { n -> amp * sin(2.0 * PI * hz * n / rate) }

    fun dc(v: Double): (Int) -> Double = { v }

    val silent: (Int) -> Double = { 0.0 }

    /**
     * Runs [chain] over [inputs] (one per block) and returns both sides of every block's output. [params] is the owner's
     * map of a block, applied before it (null: none, the chain's own values, applied once).
     */
    fun run(chain: KatalystChain, inputs: List<Input>, params: ((Int) -> KlangMap<Double>?)? = null): Pair<DoubleArray, DoubleArray> {
        val ctx = KatalystContext(blockFrames = blockFrames, mixBuffer = StereoBuffer(blockFrames))
        val left = DoubleArray(inputs.size * blockFrames)
        val right = DoubleArray(inputs.size * blockFrames)

        chain.applyParams(null)

        for (b in inputs.indices) {
            if (params != null) {
                chain.applyParams(params(b))
            }

            for (f in 0 until blockFrames) {
                ctx.mixBuffer.left[f] = inputs[b].left(b * blockFrames + f)
                ctx.mixBuffer.right[f] = inputs[b].right(b * blockFrames + f)
            }

            chain.process(ctx)
            ctx.mixBuffer.left.copyInto(destination = left, destinationOffset = b * blockFrames)
            ctx.mixBuffer.right.copyInto(destination = right, destinationOffset = b * blockFrames)
        }

        return left to right
    }

    /** The decision's follower over [inputs], block by block (the class KDoc). */
    fun oracle(
        inputs: List<Input>,
        attack: Double = 0.005,
        release: Double = 0.25,
        rate: Int = 48000,
        releaseOf: (Int) -> Double = { release },
    ): DoubleArray {
        val out = DoubleArray(inputs.size)
        var y = 0.0

        for (b in inputs.indices) {
            var peak = 0.0

            for (f in 0 until blockFrames) {
                val n = b * blockFrames + f

                for (x in doubleArrayOf(inputs[b].left(n), inputs[b].right(n))) {
                    if (abs(x) > peak) {
                        peak = abs(x)
                    }
                }
            }

            val t = if (peak > y) attack else releaseOf(b)
            val c = if (t > 0.0) 1.0 - exp(-blockFrames / (t * rate)) else 1.0
            val next = y + c * (peak - y)

            if (next.isFinite()) {
                y = next
            }

            out[b] = y
        }

        return out
    }

    fun blockEnds(side: DoubleArray, blocks: Int): DoubleArray = DoubleArray(blocks) { side[it * blockFrames + blockFrames - 1] }

    "the follower: the block peak of the larger side, rising with the attack and falling with the release, from 0" {
        // Left a sine at 0.6, right one at 0.8 (the larger side), 60 blocks; then silence; then DC at 0.3.
        val inputs = List(60) { Input(sine(0.6), sine(0.8)) } +
            List(240) { Input(silent, silent) } +
            List(60) { Input(dc(0.3), dc(0.3)) }
        val (left, right) = run(build(reader()), inputs)
        val want = oracle(inputs)
        val got = blockEnds(left, inputs.size)

        for (b in inputs.indices) {
            withClue("block $b: the level ${got[b]} against the follower's ${want[b]}") {
                got[b] shouldBe (want[b] plusOrMinus 1e-12)
            }
        }

        withClue("one value for both sides") { blockEnds(right, inputs.size).toList() shouldBe got.toList() }
        withClue("a full-scale-ish sine reads its peak: 0.8 within 1 percent after 60 blocks of 5 ms attack") {
            got[59] shouldBe (0.8 plusOrMinus 0.008)
        }
    }

    "the times are seconds at any sample rate: 63 percent of a rise in 5 ms, of a fall in 250 ms, within one block" {
        for (rate in listOf(48000, 44100)) {
            val blockSeconds = blockFrames.toDouble() / rate
            val rise = 400
            val inputs = List(rise) { Input(dc(1.0), dc(1.0)) } + List(400) { Input(silent, silent) }
            val got = blockEnds(run(build(reader(), sampleRate = rate), inputs).first, inputs.size)
            val up = (0 until rise).first { got[it] >= 1.0 - exp(-1.0) }
            val down = (rise until inputs.size).first { got[it] <= exp(-1.0) * got[rise - 1] } - rise
            val upSeconds = (up + 1) * blockSeconds
            val downSeconds = (down + 1) * blockSeconds

            println("level at $rate Hz: 63 percent of the rise after ${upSeconds * 1000} ms, of the fall after ${downSeconds * 1000} ms")

            withClue("$rate Hz: the rise reaches 63 percent within a block of 5 ms ($upSeconds s)") {
                abs(upSeconds - 0.005) shouldBeLessThan blockSeconds
            }
            withClue("$rate Hz: the fall reaches 37 percent within a block of 250 ms ($downSeconds s)") {
                abs(downSeconds - 0.25) shouldBeLessThan blockSeconds
            }
        }
    }

    "a stage glides it over one block, as every modulated knob: linear from the last block's value to this one's" {
        val inputs = List(40) { Input(dc(0.7), dc(0.7)) }
        val (left, _) = run(build(reader(attack = 0.02)), inputs)
        val want = oracle(inputs, attack = 0.02)

        for (b in 1 until inputs.size) {
            val step = (want[b] - want[b - 1]) / blockFrames

            for (f in 0 until blockFrames) {
                withClue("block $b, frame $f: one block's glide") {
                    left[b * blockFrames + f] shouldBe (want[b] - step * (blockFrames - 1 - f) plusOrMinus 1e-12)
                }
            }
        }
    }

    "a NaN in the bus is passed over and an infinite one holds the follower: nothing latches" {
        val nan: (Int) -> Double = { Double.NaN }
        val inf: (Int) -> Double = { Double.POSITIVE_INFINITY }
        val inputs = List(10) { Input(sine(0.5), sine(0.5)) } +
            listOf(Input(nan, sine(0.5))) +
            List(5) { Input(sine(0.5), sine(0.5)) } +
            listOf(Input(nan, nan)) +
            List(5) { Input(sine(0.5), sine(0.5)) } +
            listOf(Input(inf, sine(0.5))) +
            List(30) { Input(sine(0.5), sine(0.5)) }
        val got = blockEnds(run(build(reader()), inputs).first, inputs.size)
        val want = oracle(inputs)

        for (b in inputs.indices) {
            withClue("block $b") {
                got[b].isFinite() shouldBe true
                got[b] shouldBe (want[b] plusOrMinus 1e-12)
            }
        }
    }

    "level hears what ENTERS its path: the chain's input before its stages, a branch's the bus at the split" {
        // The top path: an offset after the input is the path's own sound, and the level does not hear it.
        val top = blockEnds(run(build(Kat { it.plus(0.5.kat).plus(Kat.level()) }), List(200) { Input(silent, silent) }).first, 200)

        withClue("the top chain's level hears the silent input, not its own 0.5: the output stays 0.5") {
            top.all { it == 0.5 } shouldBe true
        }

        // A branch: its input is the bus as it reaches the split, the parent's offset included.
        val branch = Kat { it.plus(0.5.kat).superimpose({ b -> b.times(0.0.kat).plus(Kat.level()) }) }
        val inputs = List(200) { Input(silent, silent) }
        val got = blockEnds(run(build(branch), inputs).first, 200)
        val want = oracle(List(200) { Input(dc(0.5), dc(0.5)) })

        for (b in 0 until 200) {
            withClue("block $b: the branch hears the 0.5 at the split") { got[b] shouldBe (0.5 + want[b] plusOrMinus 1e-12) }
        }
    }

    "a reset puts it back at 0: the next block rises from silence with the attack" {
        val chain = build(reader())
        val inputs = List(100) { Input(dc(0.9), dc(0.9)) }

        run(chain, inputs)
        chain.reset()

        val after = blockEnds(run(chain, inputs).first, 100)
        val want = oracle(inputs)

        for (b in 0 until 100) {
            withClue("block $b after the reset") { after[b] shouldBe (want[b] plusOrMinus 1e-12) }
        }
    }

    "inside an oversampling region: the same loudness and the same times as outside" {
        val inputs = List(200) { Input(sine(0.8), sine(0.8)) } + List(200) { Input(silent, silent) }
        val outside = blockEnds(run(build(reader()), inputs).first, inputs.size)
        val region = Kat { it.oversampleBy(4) { r -> r.times(0.0.kat).plus(Kat.level()) } }
        val inside = blockEnds(run(build(region), inputs).first, inputs.size)

        // Past the converters' settling: the body's meter reads the converted bus (its peak a hair over the base rate's
        // between samples), its follower steps at the cylinder's block rate.
        for (b in 20 until inputs.size) {
            withClue("block $b: inside ${inside[b]}, outside ${outside[b]}") {
                inside[b] shouldBe (outside[b] plusOrMinus 0.01 * outside[b] + 1e-6)
            }
        }
    }

    "a noise added in the path is never heard by its own level; in a branch after it, it is, and holds that level up" {
        // The decision's two cases, measured: a level written in the path that adds the noise hears only what entered
        // it (the notes), so it falls after them at any gain; a level in a branch after the noise hears the noise.
        val inputs = List(100) { Input(sine(0.5), sine(0.5)) } + List(400) { Input(silent, silent) }
        val dry = oracle(inputs)

        for (g in listOf(0.01, 0.1, 1.0, 10.0)) {
            val samePath = Kat { it.plus(Kat.whitenoise().mul(g.kat)).times(0.0.kat).plus(Kat.level()) }
            val same = blockEnds(run(build(samePath), inputs).first, 500)
            // Two branches after the noise: one scrubbed to 0, one reading its level; the sum is that level.
            val branchAfter = Kat {
                it.plus(Kat.whitenoise().mul(g.kat)).parallel({ b -> b.times(0.0.kat) }, { b -> b.times(0.0.kat).plus(Kat.level()) })
            }
            val after = blockEnds(run(build(branchAfter), inputs).first, 500)

            println("level feedback, noise gain $g, a second after the notes: same path ${same[475]}, branch after ${after[475]}")

            for (b in inputs.indices) {
                withClue("gain $g, block $b: the same path's level is the notes' alone") { same[b] shouldBe (dry[b] plusOrMinus 1e-12) }
            }

            withClue("gain $g: the branch after the noise hears it and stays up a second after the notes") {
                abs(after[475]) shouldBeGreaterThan 0.5 * g
            }
        }
    }

    "a chain without a level measures nothing: no meter is built" {
        val chain = build(Kat { it.times(0.5.kat).plus(Kat.sine(1.0.kat)) })

        withClue("no follower in a chain without a level") { (chain.meterForTest == null) shouldBe true }
        withClue("one per level, in its own path") {
            val nested = build(Kat { it.plus(Kat.level()).superimpose({ b -> b.plus(Kat.level()).plus(Kat.level(release = 1.kat)) }) })

            nested.meterForTest?.followers shouldBe 1
        }
        withClue("a time constant of 0 or less follows at once") {
            val inputs = List(10) { Input(dc(0.4), dc(0.4)) }
            val got = blockEnds(run(build(reader(attack = 0.0)), inputs).first, 10)

            got.all { it == 0.4 } shouldBe true
        }
    }

    // ── Behaviours the review of the redesign found unbound (rows, then their mutants) ──────────────────────────────

    val steps = List(40) { Input(sine(0.6), sine(0.6)) } + List(120) { Input(silent, silent) } + List(40) { Input(dc(0.9), dc(0.9)) }

    "the follower steps once per block whatever the resolves: a NEW owner map every block, against the oracle" {
        val reader = Kat { it.times(0.0.kat).plus(Kat.level(release = Kat.param("rel", 0.25))) }
        val got = blockEnds(run(build(reader), steps, params = { klangMapOf("rel" to 0.25) }).first, steps.size)
        val want = oracle(steps)

        for (b in steps.indices) {
            withClue("block $b: one step a block") { got[b] shouldBe (want[b] plusOrMinus 1e-12) }
        }
    }

    "a time written through a Kat.param moved while playing: the formula from that block on" {
        val reader = Kat { it.times(0.0.kat).plus(Kat.level(release = Kat.param("rel", 0.25))) }
        val release: (Int) -> Double = { b -> if (b < 60) 0.25 else 1.0 }
        val got = blockEnds(run(build(reader), steps, params = { klangMapOf("rel" to release(it)) }).first, steps.size)
        val want = oracle(steps, releaseOf = release)

        for (b in steps.indices) {
            withClue("block $b: the release in force") { got[b] shouldBe (want[b] plusOrMinus 1e-12) }
        }
    }

    "one follower per level: two levels in one path, each its own times" {
        val two = Kat {
            it.times(0.0.kat).plus(Kat.level(attack = 0.002.kat, release = 0.1.kat))
                .plus(Kat.level(attack = 0.05.kat, release = 1.0.kat).times(4.kat))
        }
        val got = blockEnds(run(build(two), steps).first, steps.size)
        val one = oracle(steps, attack = 0.002, release = 0.1)
        val other = oracle(steps, attack = 0.05, release = 1.0)

        for (b in steps.indices) {
            withClue("block $b: want1 + 4 * want2") { got[b] shouldBe (one[b] + 4.0 * other[b] plusOrMinus 1e-12) }
        }
    }

    "a time at -1 or NaN follows at once; at +Inf it never moves" {
        for (t in listOf(-1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val attackRow = blockEnds(run(build(reader(attack = t)), steps).first, steps.size)
            val releaseRow = blockEnds(run(build(reader(release = t)), steps).first, steps.size)
            val wantAttack = oracle(steps, attack = t)
            val wantRelease = oracle(steps, release = t)

            for (b in steps.indices) {
                withClue("attack $t, block $b") { attackRow[b] shouldBe (wantAttack[b] plusOrMinus 1e-12) }
                withClue("release $t, block $b") { releaseRow[b] shouldBe (wantRelease[b] plusOrMinus 1e-12) }
            }
        }

        withClue("+Inf attack: the level never leaves 0") {
            blockEnds(run(build(reader(attack = Double.POSITIVE_INFINITY)), steps).first, steps.size).all { it == 0.0 } shouldBe true
        }
        withClue("-1 attack: the first block is the peak itself") {
            blockEnds(run(build(reader(attack = -1.0)), steps).first, 1)[0] shouldBe (0.6 plusOrMinus 1e-3)
        }
    }

    "the left side's negative half counts: left DC -0.6, right 0.2 reads 0.6" {
        val inputs = List(100) { Input(dc(-0.6), dc(0.2)) }
        val got = blockEnds(run(build(reader()), inputs).first, inputs.size)
        val want = oracle(inputs)

        withClue("the follower over 0.6") { got[99] shouldBe (want[99] plusOrMinus 1e-12) }
        withClue("it reached 0.6") { got[99] shouldBe (0.6 plusOrMinus 1e-9) }
    }

    "after a long silence the follower is exactly 0, never a subnormal" {
        val inputs = List(4) { Input(dc(1.0), dc(1.0)) } + List(30000) { Input(silent, silent) }
        val got = blockEnds(run(build(reader()), inputs).first, inputs.size)

        withClue("80 s after the step: exactly 0") { got.last() shouldBe 0.0 }
        withClue("and every block between holds no subnormal") {
            got.all { it == 0.0 || abs(it) >= 1e-300 } shouldBe true
        }
    }

    "a stepless region is inlined: a level in it reads the OUTER path's input, as does one in a stepless region in a region" {
        val quiet = List(100) { Input(silent, silent) }
        val oneStep = Kat { it.plus(0.5.kat).oversampleBy(1) { r -> r.times(0.0.kat).plus(Kat.level()) } }
        val stepless = blockEnds(run(build(oneStep), quiet).first, 100)

        withClue("oversampleBy(1): the outer input, silence, so 0 + 0") { stepless.all { it == 0.0 } shouldBe true }

        val twoX = Kat { it.plus(0.5.kat).oversampleBy(2) { r -> r.times(0.0.kat).plus(Kat.level()) } }
        val lifted = blockEnds(run(build(twoX), quiet).first, 100)

        withClue("oversampleBy(2), the control: the body's own input, the 0.5") { lifted[99] shouldBe (0.5 plusOrMinus 1e-3) }

        val inner = Kat { it.oversampleBy(4) { o -> o.plus(0.5.kat).oversampleAtLeast(4) { r -> r.times(0.0.kat).plus(Kat.level()) } } }
        val nested = blockEnds(run(build(inner), quiet).first, 100)

        withClue("oversampleAtLeast(4) inside a 4x region: the outer body's input, silence") {
            nested.all { abs(it) < 1e-12 } shouldBe true
        }
    }

    "a duck written in a branch is built by the outermost chain: its level is a follower of the OUTER path" {
        val chain = build(Kat { it.plus(0.5.kat).superimpose({ b -> b.duck(cylinder = 1.kat, depth = Kat.level()) }) })

        withClue("the outer path's meter holds the duck's level") { chain.meterForTest?.followers shouldBe 1 }
    }

    "in a band: a level on its ONE processor hears the unsplit bus; with two processors, or inside a superimpose, the band" {
        // The maintainer's rule (2026-11-29): a band's single processor sits in the band's chain behind the split EQ, so
        // the path's entrance is the unsplit bus; two processors are a path each, and a superimpose (or parallel) inside
        // the band makes a path whose entrance is the band. A 5 kHz sine at 0.8, split at 1000 Hz: the low band holds next
        // to nothing of it, the unsplit bus reads 0.8.
        val high = List(200) { Input(sine(0.8, hz = 5000.0), sine(0.8, hz = 5000.0)) }
        val reads: (KatalystBuilder) -> KatalystBuilder = { m -> m.times(0.0.kat).plus(Kat.level()) }
        val mute: (KatalystBuilder) -> KatalystBuilder = { m -> m.times(0.0.kat) }
        val one = Kat { it.bands { b -> b.band(reads).cut(1000.0).band(mute) } }
        val two = Kat { it.bands { b -> b.band(reads).band(mute).cut(1000.0).band(mute) } }
        val inside = Kat { it.bands { b -> b.band { m -> m.superimpose(reads) }.cut(1000.0).band(mute) } }

        val oneLevel = blockEnds(run(build(one), high).first, 200)[199]
        val twoLevel = blockEnds(run(build(two), high).first, 200)[199]
        val insideLevel = blockEnds(run(build(inside), high).first, 200)[199]

        println("a level in a band: one processor $oneLevel, two processors $twoLevel, inside a superimpose $insideLevel")

        withClue("one processor: the unsplit bus, 0.8 ($oneLevel)") { oneLevel shouldBe (0.8 plusOrMinus 0.01) }
        withClue("two processors: the band ($twoLevel)") { twoLevel shouldBeLessThan 0.01 }
        withClue("inside a superimpose: the band ($insideLevel)") { insideLevel shouldBeLessThan 0.01 }
    }
})
