/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.sprudel.pattern

import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.SprudelPattern
import io.peekandpoke.klang.sprudel.SprudelPattern.QueryContext
import io.peekandpoke.klang.sprudel.SprudelPatternEvent
import io.peekandpoke.klang.sprudel._bindPoly
import io.peekandpoke.klang.sprudel._bindSqueeze
import io.peekandpoke.klang.sprudel._fmap
import io.peekandpoke.klang.sprudel._squeezeJoin
import io.peekandpoke.klang.sprudel.lang.PatternMapperFn
import io.peekandpoke.klang.sprudel.lang.add
import io.peekandpoke.klang.sprudel.lang.bite
import io.peekandpoke.klang.sprudel.lang.chord
import io.peekandpoke.klang.sprudel.lang.compress
import io.peekandpoke.klang.sprudel.lang.degradeBy
import io.peekandpoke.klang.sprudel.lang.degradeByWith
import io.peekandpoke.klang.sprudel.lang.drop
import io.peekandpoke.klang.sprudel.lang.early
import io.peekandpoke.klang.sprudel.lang.earlyInCycle
import io.peekandpoke.klang.sprudel.lang.euclid
import io.peekandpoke.klang.sprudel.lang.fast
import io.peekandpoke.klang.sprudel.lang.fastGap
import io.peekandpoke.klang.sprudel.lang.focus
import io.peekandpoke.klang.sprudel.lang.gain
import io.peekandpoke.klang.sprudel.lang.inside
import io.peekandpoke.klang.sprudel.lang.iter
import io.peekandpoke.klang.sprudel.lang.jux
import io.peekandpoke.klang.sprudel.lang.late
import io.peekandpoke.klang.sprudel.lang.linger
import io.peekandpoke.klang.sprudel.lang.n
import io.peekandpoke.klang.sprudel.lang.note
import io.peekandpoke.klang.sprudel.lang.off
import io.peekandpoke.klang.sprudel.lang.pick
import io.peekandpoke.klang.sprudel.lang.pickOut
import io.peekandpoke.klang.sprudel.lang.pickReset
import io.peekandpoke.klang.sprudel.lang.pickRestart
import io.peekandpoke.klang.sprudel.lang.ply
import io.peekandpoke.klang.sprudel.lang.press
import io.peekandpoke.klang.sprudel.lang.pressBy
import io.peekandpoke.klang.sprudel.lang.rev
import io.peekandpoke.klang.sprudel.lang.revv
import io.peekandpoke.klang.sprudel.lang.s
import io.peekandpoke.klang.sprudel.lang.segment
import io.peekandpoke.klang.sprudel.lang.seq
import io.peekandpoke.klang.sprudel.lang.shuffle
import io.peekandpoke.klang.sprudel.lang.sine
import io.peekandpoke.klang.sprudel.lang.slow
import io.peekandpoke.klang.sprudel.lang.squeeze
import io.peekandpoke.klang.sprudel.lang.stack
import io.peekandpoke.klang.sprudel.lang.stretchBy
import io.peekandpoke.klang.sprudel.lang.struct
import io.peekandpoke.klang.sprudel.lang.swing
import io.peekandpoke.klang.sprudel.lang.swingBy
import io.peekandpoke.klang.sprudel.lang.take
import io.peekandpoke.klang.sprudel.lang.tweak
import io.peekandpoke.klang.sprudel.lang.tweaks
import io.peekandpoke.klang.sprudel.lang.voicing
import io.peekandpoke.klang.sprudel.lang.zoom
import io.peekandpoke.klang.sprudel.sampleAt
import io.peekandpoke.klang.sprudel.withSpansOnGrid
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * A note meant for a bar line (or any grid line) lands exactly on it, after any stretch, and so every structure that
 * works per cycle or per slot sees it in its own cycle and slot (KLANG-00505, KLANG-00506).
 *
 * Time is fixed-point ([CycleTime.T] ticks per cycle), so a place whose denominator does not divide T is rounded, by
 * half a tick at most. A stretch by f (slow, rev(n), a cut, a zoom) multiplies that rounding by f, so a note meant
 * for a bar line used to land up to f / 2 ticks before or after it: a whole-cycle query then found it in the cycle
 * before, `seq` and `<...>` lost it, `ply` made a stray of the tail, struct and euclid took the previous note. Now
 * every stretching map snaps the event it maps back onto the musical grid ([CycleTime.snapToGrid], slack f + 1).
 *
 * The oracle is the law, written here and not read from the code: step `k` of `steps` stretched over `N` cycles
 * begins at `k * N / steps` cycles. Where that place is a grid line the onset must be there to the tick (tolerance
 * 0); elsewhere it may sit up to `N / 2` ticks from it, and the tolerance says so.
 *
 * Every query here is one whole cycle (or a run of whole cycles), unfiltered, as the engine asks
 * (`KlangPattern.queryEvents`, KLANG-00450). A window that starts or ends inside a cycle keeps the pattern classes'
 * own edge behaviour and is not checked here.
 *
 * A check for the future: it guards behaviour we keep.
 */
class TickRoundingOnsetSpec : StringSpec({

    "slow(N) of N steps: every step exactly on its bar line, asked cycle by cycle and as one query, N in 1..128" {
        val findings = mutableListOf<String>()

        for (n in 1..128) {
            val law = (0 until n).map { k -> Expected(cycles = k.toDouble(), value = k) }

            checkBothWays(label = "N=$n", pattern = seq(numbers(n)).slow(n.toDouble()), cycles = n, law = law, tolerance = 0.0, findings)
        }

        findings.shouldBeEmpty()
    }

    "slow(N) of 6 x N steps: every step exactly on its sixth, N in 1..128" {
        val findings = mutableListOf<String>()

        for (n in 1..128) {
            val steps = 6 * n
            val law = (0 until steps).map { k -> Expected(cycles = k / 6.0, value = k) }

            val pattern = seq(numbers(steps)).slow(n.toDouble())

            checkBothWays(label = "N=$n", pattern = pattern, cycles = n, law = law, tolerance = 0.0, findings = findings)
        }

        findings.shouldBeEmpty()
    }

    "slow(N) of 64 x N steps: every step exactly on its 1/64, N in 17, 19, 23" {
        // 64 x N does not divide T for these N, so each step is rounded before the stretch; 1/64 is a grid line
        val findings = mutableListOf<String>()

        for (n in listOf(17, 19, 23)) {
            val steps = 64 * n
            val law = (0 until steps).map { k -> Expected(cycles = k / 64.0, value = k) }

            checkLaw(label = "N=$n", found = everyHit(seq(numbers(steps)).slow(n.toDouble()), n), law = law, tolerance = 0.0, findings)
        }

        findings.shouldBeEmpty()
    }

    "the engine's asking (queryEvents, one whole cycle at a time) gets every step of 52 steps under slow(52) on its bar line" {
        // What klang's PatternCycles does per cycle; klang cannot see sprudel, so the row lives here
        val n = 52
        val pattern = seq(numbers(n)).slow(n.toDouble())
        val found = (0 until n).flatMap { c ->
            // Everything a cycle's answer holds is scheduled: PatternCycles cuts nothing on a cycle border
            pattern.queryEvents(fromCycles = c.toDouble(), toCycles = c + 1.0, cps = 1.0 / 3.0)
                .map { Onset(begin = floor(it.startCycles * T + 0.5), value = null) }
        }
        val findings = mutableListOf<String>()

        checkLaw(
            label = "queryEvents",
            found = found,
            law = (0 until n).map { Expected(cycles = it.toDouble(), value = null) },
            tolerance = 0.0,
            findings = findings,
        )

        findings.shouldBeEmpty()
    }

    "fast(N) of N steps over N cycles: every step once, N in 1..32" {
        val findings = mutableListOf<String>()

        for (n in 1..32) {
            val perCycle = n * n
            val law = (0 until perCycle * n).map { j -> Expected(cycles = j.toDouble() / perCycle, value = j % n) }
            val pattern = seq(numbers(n)).fast(n.toDouble())

            checkBothWays(label = "N=$n", pattern = pattern, cycles = n, law = law, tolerance = 2.0, findings)
        }

        findings.shouldBeEmpty()
    }

    "non-integer factors: slow(1.5), slow(2.7) and fast(1.3) of 13 steps" {
        val findings = mutableListOf<String>()

        // (label, pattern, cycles, step length in cycles); no step begins exactly at the last cycle's end
        val cases = listOf(
            Triple("slow(1.5)", seq(numbers(13)).slow(1.5), 10) to 1.5 / 13,
            Triple("slow(2.7)", seq(numbers(13)).slow(2.7), 20) to 2.7 / 13,
            Triple("fast(1.3)", seq(numbers(13)).fast(1.3), 7) to 1.0 / (13 * 1.3),
        )

        for ((case, stepCycles) in cases) {
            val (label, pattern, cycles) = case
            val count = floor(cycles / stepCycles).toInt() + 1
            val law = (0 until count).map { j -> Expected(cycles = j * stepCycles, value = j % 13) }
                .filter { it.cycles < cycles }

            checkBothWays(label = label, pattern = pattern, cycles = cycles, law = law, tolerance = 4.0, findings)
        }

        findings.shouldBeEmpty()
    }

    "nested steps under slow(7) and slow(13): [0 1 2] 3 4 5 6 7 8 9 10" {
        val findings = mutableListOf<String>()
        // Within one source cycle: 0, 1, 2 share the first of nine steps, 3..10 take one step each
        val positions = listOf(0.0, 1.0 / 27, 2.0 / 27) + (1..8).map { it / 9.0 }

        for (n in listOf(7, 13)) {
            val sourceCycles = 3
            val law = (0 until sourceCycles).flatMap { s ->
                positions.mapIndexed { v, pos -> Expected(cycles = (s + pos) * n, value = v) }
            }
            val pattern = seq("[0 1 2] 3 4 5 6 7 8 9 10").slow(n.toDouble())

            checkBothWays(label = "slow($n)", pattern = pattern, cycles = sourceCycles * n, law = law, tolerance = n / 2.0 + 2.0, findings)
        }

        findings.shouldBeEmpty()
    }

    "slow(N).rev(N) of N and of 6 x N steps: every step exactly in its reversed slot, N in 1..64" {
        val findings = mutableListOf<String>()

        for (n in 1..64) {
            for (steps in listOf(n, 6 * n)) {
                val blocks = 3
                // rev(n) plays each block of n cycles backwards: step j starts where step steps - 1 - j would end
                val law = (0 until blocks).flatMap { b ->
                    (0 until steps).map { i ->
                        Expected(
                            cycles = b * n + i * n.toDouble() / steps,
                            value = steps - 1 - i,
                            endCycles = b * n + (i + 1) * n.toDouble() / steps,
                        )
                    }
                }
                val found = everyHit(seq(numbers(steps)).slow(n.toDouble()).rev(n), blocks * n)

                checkLaw(label = "slow($n).rev($n) of $steps", found = found, law = law, tolerance = 0.0, findings)
            }
        }

        findings.shouldBeEmpty()
    }

    "slow(N).rev() of N steps: each cycle's step on its bar line, N in 2..40" {
        val findings = mutableListOf<String>()

        for (n in 2..40) {
            // rev() reverses each cycle; a step that fills the cycle stays where it is
            val law = (0 until n).map { c -> Expected(cycles = c.toDouble(), value = c) }

            checkLaw(label = "N=$n", found = everyHit(seq(numbers(n)).slow(n.toDouble()).rev(), n), law = law, tolerance = 0.0, findings)
        }

        findings.shouldBeEmpty()
    }

    "rev(n) of 13 steps and of n steps, n in 2..40: every onset of each whole cycle once" {
        val findings = mutableListOf<String>()

        for (n in 2..40) {
            for (steps in listOf(13, n)) {
                val cycles = 2 * n
                // rev(n) is fast(n).rev().slow(n): every cycle plays the steps backwards
                val law = (0 until cycles).flatMap { c ->
                    (0 until steps).map { j -> Expected(cycles = c + j.toDouble() / steps, value = steps - 1 - j) }
                }

                checkLaw(
                    label = "rev($n) of $steps",
                    found = everyHit(seq(numbers(steps)).rev(n), cycles),
                    law = law,
                    tolerance = n / 2.0 + 2.0,
                    findings = findings,
                )
            }
        }

        findings.shouldBeEmpty()
    }

    "per-cycle structures over slow(N): ply(2), euclid(3, 8), struct(1 1) and segment(2) hit each cycle's step, N in 2..40" {
        val findings = mutableListOf<String>()

        for (n in 2..40) {
            val base = seq(numbers(n)).slow(n.toDouble())
            val cases = listOf(
                Triple("ply(2)", base.ply(2), listOf(0.0, 0.5)),
                Triple("euclid(3, 8)", base.euclid(3, 8), listOf(0.0, 3.0 / 8, 6.0 / 8)),
                Triple("struct(1 1)", base.struct("1 1"), listOf(0.0, 0.5)),
                Triple("segment(2)", base.segment(2), listOf(0.0, 0.5)),
            )

            for ((label, pattern, positions) in cases) {
                // Every hit of cycle c carries step c, at its place, and nothing else sounds (no stray tail)
                val law = (0 until n).flatMap { c -> positions.map { pos -> Expected(cycles = c + pos, value = c) } }

                checkLaw(label = "N=$n $label", found = everyHit(pattern, n), law = law, tolerance = 0.0, findings)
            }
        }

        findings.shouldBeEmpty()
    }

    "a stretched pattern inside a sequence: seq(x.slow(9), 99) and <[0 .. 8]/9 99> keep every step in its cycle" {
        val findings = mutableListOf<String>()
        val x = seq(numbers(9))

        checkLaw(
            label = "seq(x.slow(9), 99)",
            found = everyHit(seq(x.slow(9.0), seq("99")), 9),
            law = (0 until 9).flatMap { c -> listOf(Expected(cycles = c.toDouble(), value = c), Expected(cycles = c + 0.5, value = 99)) },
            tolerance = 0.0,
            findings = findings,
        )

        checkLaw(
            label = "<[0 .. 8]/9 99>",
            found = everyHit(seq("<[0 1 2 3 4 5 6 7 8]/9 99>"), 18),
            law = (0 until 9).flatMap { k -> listOf(Expected(cycles = 2.0 * k, value = k), Expected(cycles = 2.0 * k + 1, value = 99)) },
            tolerance = 0.0,
            findings = findings,
        )

        findings.shouldBeEmpty()
    }

    "slow(2).ply(2).late(0.25) has exactly its 8 onsets over 4 cycles" {
        val findings = mutableListOf<String>()
        val law = (0 until 4).flatMap { c ->
            listOf(Expected(cycles = c + 0.25, value = c % 2), Expected(cycles = c + 0.75, value = c % 2))
        }

        checkLaw(label = "late", found = everyHit(seq("0 1").slow(2.0).ply(2).late(0.25), 4), law = law, tolerance = 0.0, findings)

        findings.shouldBeEmpty()
    }

    "cuts keep exactly their steps: take, drop and zoom of n steps, n in 2..40, exact where the place is a grid line" {
        val findings = mutableListOf<String>()
        val cycles = 3

        for (n in 2..40) {
            val source = seq(numbers(n))

            for (k in 1 until n) {
                fun law(kept: Int, firstValue: Int) = (0 until cycles).flatMap { c ->
                    (0 until kept).map { j ->
                        Expected(cycles = c + j.toDouble() / kept, value = firstValue + j, endCycles = c + (j + 1.0) / kept)
                    }
                }

                // A cut stretches by n / kept; its places j / kept are grid lines when kept divides the grid
                fun tolerance(kept: Int) = if (CycleTime.GRID_LINES.toInt() % kept == 0) 0.0 else n / 2.0 + 2.0

                val cases = listOf(
                    Triple("take($k)", source.take(k.toDouble()), k to 0),
                    Triple("zoom(0, $k/$n)", source.zoom(0.0, k.toDouble() / n), k to 0),
                    Triple("drop($k)", source.drop(k.toDouble()), (n - k) to k),
                    Triple("drop(-$k)", source.drop(-k.toDouble()), (n - k) to 0),
                    Triple("zoom($k/$n, 1)", source.zoom(k.toDouble() / n, 1.0), (n - k) to k),
                )

                for ((label, pattern, keep) in cases) {
                    val (kept, first) = keep

                    checkLaw(
                        label = "n=$n $label",
                        found = everyHit(pattern, cycles),
                        law = law(kept = kept, firstValue = first),
                        tolerance = tolerance(kept),
                        findings = findings,
                    )
                }
            }
        }

        findings.shouldBeEmpty()
    }

    "every stretching site puts a stretched step back on its bar line: 17 steps stretched by 17" {
        // Each site maps the steps k / 17 (rounded, 17 does not divide T) out by 17, onto the bar lines k. Without its
        // snap a step lands up to 8.5 ticks off its bar line; with it, exactly on it. _bindSqueeze and
        // PickSqueezePattern squeeze into the outer event's part, which a whole-cycle query keeps within one cycle
        // unless stretchBy has lengthened it: their rows are "a stretchBy source under ply, squeeze and zoom"
        val src = seq(numbers(17))
        // Each step starts on its bar line and ends on the next, whole and part alike
        val bars = (0 until 17).map { k -> Expected(cycles = k.toDouble(), value = k, endCycles = k + 1.0) }
        val outer = seq("0").slow(17.0)
        val findings = mutableListOf<String>()

        // label, onsets, law
        val cases = listOf(
            Triple("fast(1/17)", everyHit(src.fast(1.0 / 17), 17), bars),
            Triple("focus(0, 17)", everyHit(src.focus(0.0, 17.0), 17), bars),
            Triple("bite(1, an index 17 cycles long)", everyHit(src.bite(1, outer), 17), bars),
            Triple("_squeezeJoin (_focusSpan) into an event 17 cycles long", everyHit(outer._fmap { src }._squeezeJoin(), 17), bars),
            Triple("_bindPoly of 17 inner steps over 1 outer step", everyHit(seq("0")._bindPoly { src }, 17), bars),
            Triple(
                "tweaks (TweaksPattern) on an event 17 cycles long",
                everyHit(seq("0").tweak("x").slow(17.0).tweaks(mapOf<String, PatternMapperFn>("x" to { p -> p.ply(17) })), 17),
                (0 until 17).map { k -> Expected(cycles = k.toDouble(), value = 0, endCycles = k + 1.0) },
            ),
        )

        for ((label, found, law) in cases) {
            checkLaw(label = label, found = found, law = law, tolerance = 0.0, findings = findings)
        }

        // stretchBy(17): step 0 lasts 1 / 17 cycle (rounded); stretched by 17 it ends exactly on the next bar line
        val stretched = src.stretchBy(17.0).queryArc(0.0, 1.0).partsInsideWholes().filter { it.isOnset && it.whole.begin == CycleTime.ZERO }
        val ends = stretched.map { it.whole.end to it.part.end }

        if (ends != listOf(CycleTime.ONE to CycleTime.ONE)) {
            findings += "stretchBy(17): step 0 ends (whole to part) at ${ends.map { it.first.ticks to it.second.ticks }}, the law says $T"
        }

        // fastGap(1/17), one query of 17 cycles: source cycle c spreads over [c, c + 17), step k on bar line c + k
        val gapped = onsetsIn(src.fastGap(1.0 / 17), from = 0.0, to = 17 * T)
        val offBar = gapped.filter { it.begin != floor(it.begin / T) * T }

        if (gapped.size != (1..17).sum() || offBar.isNotEmpty()) {
            findings += "fastGap(1/17): ${gapped.size} onsets (the law says ${(1..17).sum()}), off a bar line: ${offBar.take(3)}"
        }

        findings.shouldBeEmpty()
    }

    "stretchBy keeps every onset where it is: each step once per cycle, also a few ticks before a bar line" {
        // stretchBy stretches the end only. A begin a few ticks before a bar line must not be snapped onto it, or the
        // step would be an onset in two whole-cycle queries (the one it starts in, and the next)
        val findings = mutableListOf<String>()
        val cycles = 16
        // (label, pattern, steps per cycle, how early in cycles)
        val cases = listOf(
            Triple("seq(4).early(1e-8).stretchBy(8)", seq("0 1 2 3").early(1e-8).stretchBy(8.0), 4 to 1e-8),
            Triple("seq(2).early(1e-8).stretchBy(17)", seq("0 1").early(1e-8).stretchBy(17.0), 2 to 1e-8),
            Triple("seq(4).early(5e-9).stretchBy(4)", seq("0 1 2 3").early(5e-9).stretchBy(4.0), 4 to 5e-9),
        )

        for ((label, pattern, shape) in cases) {
            val (steps, early) = shape
            // Step j of cycle c starts a few ticks before c + j / steps; inside [0, cycles) that is j >= 1 of cycle 0,
            // and every step of cycles 1 .. cycles - 1, and step 0 of cycle `cycles`
            val law = (0..cycles * steps).map { i -> Expected(cycles = i.toDouble() / steps - early, value = i % steps) }
                .filter { it.cycles >= 0.0 && it.cycles < cycles }

            checkLaw(label = label, found = everyHit(pattern, cycles), law = law, tolerance = 1.0, findings = findings)
        }

        // A one-tick sample one tick after a bar line, stretched by 4, would have its end snapped back onto the line,
        // before its begin; the end then stays unsnapped
        val sample = sine.stretchBy(4.0).queryArc(from = CycleTime(T + 1.0), to = CycleTime(T + 2.0)).partsInsideWholes()
        val inverted = sample.filter { it.whole.end <= it.whole.begin || it.part.end <= it.part.begin }

        if (sample.isEmpty() || inverted.isNotEmpty()) {
            findings += "sine.stretchBy(4) sampled at T + 1: ${sample.size} events, ${inverted.size} end at or before their begin"
        }

        // The same on the bar line itself: the end would snap onto the begin and leave an empty event
        val onLine = sine.stretchBy(4.0).queryArc(from = CycleTime.ONE, to = CycleTime(T + 1.0)).partsInsideWholes()
        val empty = onLine.filter { it.whole.end <= it.whole.begin || it.part.end <= it.part.begin }

        if (onLine.isEmpty() || empty.isNotEmpty()) {
            findings += "sine.stretchBy(4) sampled at T: ${onLine.size} events, ${empty.size} end at or before their begin"
        }

        findings.shouldBeEmpty()
    }

    "a compressing map snaps nothing: a step 8 ticks before a bar line stays 2 ticks before its line under fast(4)" {
        // fast(4) compresses; its slack is 0, so a value a few ticks off a grid line stays where it is
        val pattern = seq("0 1").early(8.0 / T).fast(4.0)
        // Step j of the fast pattern starts at j / 8 cycle minus 2 ticks; j = 0 lies before the query, j = 8 inside
        val found = everyHit(pattern, 1).sortedBy { it.begin }
        val want = (1..8).map { j -> j * T / 8 - 2.0 to j % 2 }

        found.map { it.begin to it.value } shouldBe want
    }

    "a stretchBy source under ply, squeeze and zoom: each note once, on its bar line" {
        // stretchBy(17) makes each cycle's event 17 cycles long, so ply and squeeze stretch into it (_bindSqueeze,
        // PickSqueezePattern) and need their snap
        val findings = mutableListOf<String>()
        val src = seq(numbers(17))
        val cycles = 36
        val oncePerBar = (0 until cycles).map { c -> Expected(cycles = c.toDouble(), value = 0) }

        checkLaw(
            label = "stretchBy(17).ply(17).zoom(0, 17)",
            found = everyHit(seq("0").stretchBy(17.0).ply(17).zoom(0.0, 17.0), cycles),
            law = oncePerBar,
            tolerance = 0.0,
            findings = findings,
        )

        checkLaw(
            label = "stretchBy(17).squeeze(17 steps)",
            found = everyHit(seq("0").stretchBy(17.0).squeeze(listOf(src)), cycles),
            law = (0 until cycles).map { c -> Expected(cycles = c.toDouble(), value = 0, endCycles = c + 1.0) },
            tolerance = 0.0,
            findings = findings,
        )

        checkLaw(
            label = "stretchBy(17).squeeze(17 steps).zoom(0, 17)",
            found = everyHit(seq("0").stretchBy(17.0).squeeze(listOf(src)).zoom(0.0, 17.0), cycles),
            law = oncePerBar,
            tolerance = 0.0,
            findings = findings,
        )

        checkLaw(
            label = "stretchBy(17).ply(17)",
            found = everyHit(seq("0").stretchBy(17.0).ply(17), 3),
            law = (0 until 3).map { c -> Expected(cycles = c.toDouble(), value = 0, endCycles = c + 1.0) },
            tolerance = 0.0,
            findings = findings,
        )

        findings.shouldBeEmpty()
    }

    "compressing maps snap nothing: a step 8 ticks before a line, compressed by 4, stays 2 ticks before its line" {
        // Every site that stretches also compresses with a factor under 1; there its slack is 0. Snapped, these onsets
        // would land exactly on a line (rev(4) reverses, so its onsets sit 8 ticks after a line)
        val p = seq("0 1").early(8.0 / T)
        val cases = listOf(
            "zoom(0, 4)" to everyHit(p.zoom(0.0, 4.0), 1),
            "slow(0.25)" to everyHit(p.slow(0.25), 1),
            "_squeezeJoin (_focusSpan) into quarters" to everyHit(seq("0 0 0 0")._fmap { p }._squeezeJoin(), 1),
            "focus(0, 0.25)" to everyHit(p.focus(0.0, 0.25), 1),
            "bite into quarters" to everyHit(p.bite(1, seq("0 0 0 0")), 1),
            "tweaks on quarters" to everyHit(seq("0 0 0 0").tweak("x").tweaks(mapOf<String, PatternMapperFn>("x" to { _ -> p })), 1),
            "fastGap(4)" to everyHit(p.fastGap(4.0), 2),
            "rev(4)" to everyHit(p.rev(4), 4),
            "_bindPoly of 2 inner steps under 4 outer steps" to everyHit(seq("0 0 0 0")._bindPoly { seq("0 1").early(4.0 / T) }, 1),
            "_bindSqueeze into quarters" to everyHit(seq("0 0 0 0")._bindSqueeze { p }, 1),
            "squeeze (PickSqueezePattern) into quarters" to everyHit(seq("0 0 0 0").squeeze(listOf(p)), 1),
        )
        val findings = mutableListOf<String>()
        val eighth = T / 8

        for ((label, found) in cases) {
            // Distance to the nearest 1/8 line: 2 ticks (8 for rev(4)), never 0
            val offsets = found.map { abs(it.begin - floor(it.begin / eighth + 0.5) * eighth) }

            if (found.isEmpty() || offsets.any { it == 0.0 || it > 8.0 }) {
                findings += "$label: onsets ${found.size}, distances to the nearest 1/8 line $offsets"
            }
        }

        findings.shouldBeEmpty()
    }

    "withSpansOnGrid snaps an event as a unit and drops a sliver" {
        val event = seq("0").queryArc(0.0, 1.0).first()
        fun span(from: Double, to: Double) = CycleTimeSpan(begin = CycleTime(from), end = CycleTime(to))
        fun snapped(part: CycleTimeSpan, whole: CycleTimeSpan, query: CycleTimeSpan, slack: Double = 18.0) =
            event.withSpansOnGrid(part = part, whole = whole, slack = slack, query = query)?.let { it.part to it.whole }

        // Both ends a few ticks off the bar lines: whole and part go onto them
        snapped(part = span(T - 5, 2 * T), whole = span(T - 5, 2 * T + 7), query = span(0.0, 2 * T)) shouldBe
            (span(T, 2 * T) to span(T, 2 * T))
        // A sliver at the end of a query, cut from a step that begins 5 ticks early: dropped, the next query brings it
        snapped(part = span(T - 5, T), whole = span(T - 5, 3 * T), query = span(0.0, T)) shouldBe null
        // A sliver at the start of a query, cut from a step that ends 5 ticks late: dropped, the query before had it
        snapped(part = span(T, T + 5), whole = span(0.0, T + 5), query = span(T, 2 * T)) shouldBe null
        // A point sample inside a long event, on a bar line: what the one-tick query holds, in the snapped whole
        snapped(part = span(T - 2, T + 3), whole = span(5.0, 3 * T), query = span(T, T + 1)) shouldBe (span(T, T + 1) to span(0.0, 3 * T))
        // A point sample at the event's own begin (a one-tick query stretched by 17), the whole a few ticks early: kept
        snapped(part = span(T - 3, T + 14), whole = span(T - 3, 3 * T), query = span(T, T + 1)) shouldBe (span(T, T + 1) to span(T, 3 * T))
        // A point sample at the event's last tick, where the stretched part snaps onto the line the whole ends at
        snapped(part = span(3 * T - 4, 3 * T), whole = span(T, 3 * T), query = span(3 * T - 1, 3 * T)) shouldBe
            (span(3 * T - 1, 3 * T) to span(T, 3 * T))
        // A collapsed part is what the query holds of the snapped whole, at most as long as it was
        snapped(part = span(T - 2, T + 3), whole = span(0.0, 3 * T), query = span(T - 2, T + 30)) shouldBe
            (span(T - 2, T + 3) to span(0.0, 3 * T))
        // A collapsed part never reaches past the snapped whole's end, even in a query that goes on
        snapped(part = span(T - 15, T + 10), whole = span(0.0, T + 15), query = span(T - 15, T + 40)) shouldBe
            (span(T - 15, T) to span(0.0, T))
        // A point sample on the line the event ends at belongs to the event after it
        snapped(part = span(T - 3, T + 2), whole = span(0.0, T + 4), query = span(T, T + 1)) shouldBe null
        // A tiny whole stays as it is
        snapped(part = span(T - 2, T + 3), whole = span(T - 2, T + 3), query = span(T, T + 1)) shouldBe
            (span(T - 2, T + 3) to span(T - 2, T + 3))
        // An empty whole snaps like any span, its part too
        snapped(part = span(T - 3, T - 3), whole = span(T - 3, T - 3), query = span(T, T + 1)) shouldBe (span(T, T) to span(T, T))
        // Slack 0 snaps nothing
        snapped(part = span(T - 5, T), whole = span(T - 5, 3 * T), query = span(0.0, T), slack = 0.0) shouldBe
            (span(T - 5, T) to span(T - 5, 3 * T))
    }

    "a sliver never becomes a note: press, pressBy, ply, euclid and struct on top of every stretching site and cut" {
        // KLANG-00507. Each source puts steps a few ticks before or after a grid line (17 does not divide T, or a
        // one-tick nudge), so a whole-cycle query cuts a sliver at its edge. The snap puts the whole on the line and
        // drops the sliver, so a consumer on top sees each note once, in its own cycle, exactly on its place
        val findings = mutableListOf<String>()
        val x17 = seq(numbers(17))
        val late = x17.late(1.0 / 17)
        val outer = seq("0").slow(17.0)

        // A cycle's plain notes: (offset in the cycle, value, length)
        val bars: (Int) -> List<Note> = { c -> listOf(Note(0.0, c % 17, 1.0)) }
        val firstTwo: (Int) -> List<Note> = { _ -> listOf(Note(0.0, 16, 0.5), Note(0.5, 0, 0.5)) }
        val zero: (Int) -> List<Note> = { _ -> listOf(Note(0.0, 0, 1.0)) }
        val quarters: (Int) -> List<Note> = { c -> listOf(Note(0.0, c % 4, 1.0)) }
        val sites = listOf(
            Triple("slow(17)", x17.slow(17.0), bars),
            Triple("fast(1/17)", x17.fast(1.0 / 17), bars),
            Triple("focus(0, 17)", x17.focus(0.0, 17.0), bars),
            Triple("bite(1, an index 17 cycles long)", x17.bite(1, outer), bars),
            Triple("_squeezeJoin into an event 17 cycles long", outer._fmap { x17 }._squeezeJoin(), bars),
            Triple("_bindPoly of 17 inner steps over 1 outer step", seq("0")._bindPoly { x17 }, bars),
            Triple("slow(17).rev(17)", x17.slow(17.0).rev(17), { c: Int -> listOf(Note(0.0, 16 - c % 17, 1.0)) }),
            Triple("_bindSqueeze into a stretchBy(17) event", seq("0").stretchBy(17.0)._bindSqueeze { x17 }, zero),
            Triple("squeeze (PickSqueezePattern) into a stretchBy(17) event", seq("0").stretchBy(17.0).squeeze(listOf(x17)), zero),
            Triple(
                "tweaks on an event 17 cycles long",
                seq("0").tweak("x").slow(17.0).tweaks(mapOf<String, PatternMapperFn>("x" to { p -> p.ply(17) })),
                zero,
            ),
            Triple("take(2) of 17 steps one step late", late.take(2), firstTwo),
            Triple("drop(-15) of 17 steps one step late", late.drop(-15), firstTwo),
            Triple("drop(15) of 17 steps one step late", late.drop(15), { _: Int -> listOf(Note(0.0, 14, 0.5), Note(0.5, 15, 0.5)) }),
            Triple("zoom(0, 2/17) of 17 steps one step late", late.zoom(0.0, 2.0 / 17), firstTwo),
            Triple("zoom(0, 0.25) of a step one tick early", seq("0 1 2 3").early(1.0 / T).zoom(0.0, 0.25), zero),
            Triple(
                "linger(0.25) of a step one tick early",
                seq("0 1 2 3").early(1.0 / T).linger(0.25),
                { _: Int -> (0 until 4).map { j -> Note(j / 4.0, 0, 0.25) } },
            ),
            Triple(
                "drop(1) of a step one tick early",
                seq("0 1 2 3").early(1.0 / T).drop(1),
                { _: Int -> (1..3).map { v -> Note((v - 1) / 3.0, v, 1 / 3.0) } },
            ),
            Triple("slow(4) of a step one tick early", seq("0 1 2 3").early(1.0 / T).slow(4.0), quarters),
            Triple("slow(4) of a step one tick late", seq("0 1 2 3").late(1.0 / T).slow(4.0), quarters),
        )

        for ((site, pattern, plain) in sites) {
            for ((suffix, consumer, make) in sliverConsumers) {
                checkNotes(
                    label = site + suffix,
                    pattern = consumer(pattern),
                    cycles = 34,
                    plain = plain,
                    make = make,
                    tolerance = 0.0,
                    findings = findings,
                )
            }
        }

        findings.shouldBeEmpty()
    }

    "a sliver never becomes a note at the sites that need a nudge to make one" {
        // _squeezeJoin, _bindPoly, tweaks, rev(n), fastGap, _bindSqueeze and PickSqueezePattern map a query edge and a
        // step's place the same way, so 17 plain steps leave no sliver there; a nudge of a tick does. The nudge,
        // stretched, may land past the snap's slack (up to 30 ticks off the line); the count and the values are exact
        val findings = mutableListOf<String>()
        val early = seq(numbers(17)).early(1.0 / T)
        val late = seq(numbers(17)).late(1.0 / T)
        val outer = seq("0").slow(17.0)
        val bars: (Int) -> List<Note> = { c -> listOf(Note(0.0, c % 17, 1.0)) }
        val zero: (Int) -> List<Note> = { _ -> listOf(Note(0.0, 0, 1.0)) }
        // rev(17) of one cycle of steps: every cycle reversed, step by step
        val steps: (Int) -> List<Note> = { _ -> (0 until 17).map { j -> Note(j / 17.0, 16 - j, 1 / 17.0) } }
        val sites = listOf(
            Triple("_squeezeJoin of 17 steps one tick early", outer._fmap { early }._squeezeJoin(), bars),
            Triple("_bindPoly of 17 steps one tick early", seq("0")._bindPoly { early }, bars),
            Triple(
                "tweaks of 17 steps one tick early",
                seq("0").tweak("x").slow(17.0).tweaks(mapOf<String, PatternMapperFn>("x" to { _ -> early })),
                bars,
            ),
            Triple("rev(17) of 17 steps one tick late", late.rev(17), steps),
            Triple(
                "_bindSqueeze of 4 steps one tick early into a stretchBy(4) event",
                seq("0").stretchBy(4.0)._bindSqueeze { seq("0 1 2 3").early(1.0 / T) },
                zero,
            ),
            Triple(
                "squeeze (PickSqueezePattern) of 4 steps one tick early into a stretchBy(4) event",
                seq("0").stretchBy(4.0).squeeze(listOf(seq("0 1 2 3").early(1.0 / T))),
                zero,
            ),
        )

        for ((site, pattern, plain) in sites) {
            // No ply on top: a note the nudge keeps off its line really crosses the bar line, and ply squeezes into each
            // part of it (the same with any note that crosses a bar line)
            for ((suffix, consumer, make) in sliverConsumers.filter { it.first in listOf("", ".press()") }) {
                checkNotes(
                    label = site + suffix,
                    pattern = consumer(pattern),
                    cycles = 34,
                    plain = plain,
                    make = make,
                    tolerance = 30.0,
                    findings = findings,
                )
            }
        }

        // fastGap(1/17) of 17 steps one tick late: one onset per whole cycle, and (the invariant) no part outside its whole
        val gapped = everyHit(late.fastGap(1.0 / 17), 34)

        if (gapped.size != 34) {
            findings += "fastGap(1/17) of 17 steps one tick late: ${gapped.size} onsets, the law says 34"
        }

        findings.shouldBeEmpty()
    }

    "the cases of KLANG-00507: each note once, with its value" {
        // A source one step late (late(1 / 17)) adds a rounding that the stretch by 17 carries past the snap's slack, so
        // a place may lie up to 20 ticks off its line (and no snap moves it); the count and the values are exact
        val findings = mutableListOf<String>()
        val late = seq(numbers(17)).late(1.0 / 17)
        val stretched: (Int) -> List<Note> = { c -> listOf(Note(0.0, (c + 16) % 17, 1.0)) }
        val firstTwo: (Int) -> List<Note> = { _ -> listOf(Note(0.0, 16, 0.5), Note(0.5, 0, 0.5)) }
        val pressed = sliverConsumers.first { it.first == ".press()" }
        val pressedBy0 = sliverConsumers.first { it.first == ".pressBy(0)" }
        val plied = sliverConsumers.first { it.first == ".ply(2)" }
        val euclid = sliverConsumers.first { it.first == ".euclid(3, 8)" }
        val struct = sliverConsumers.first { it.first == ".struct(1 1 1 1)" }

        // label, pattern, cycles, plain notes, consumer's law, tolerance in ticks
        val cases = listOf(
            Case("late(1/17).slow(17).pressBy(0.5)", late.slow(17.0).pressBy(0.5), 36, stretched, pressed.third, 20.0),
            Case("late(1/17).slow(17).press()", late.slow(17.0).press(), 36, stretched, pressed.third, 20.0),
            Case("late(1/17).fast(1/17).press()", late.fast(1.0 / 17).press(), 36, stretched, pressed.third, 20.0),
            Case("late(1/17).focus(0, 17).press()", late.focus(0.0, 17.0).press(), 36, stretched, pressed.third, 20.0),
            Case("late(1/17).bite(1, slow(17)).press()", late.bite(1, seq("0").slow(17.0)).press(), 36, stretched, pressed.third, 20.0),
            Case("late(1/17).take(2).ply(2)", late.take(2).ply(2), 4, firstTwo, plied.third, 0.0),
            Case("late(1/17).take(2).pressBy(0)", late.take(2).pressBy(0), 4, firstTwo, pressedBy0.third, 0.0),
            Case(
                "late(1/17).slow(17).rev(17).euclid(3, 8)",
                late.slow(17.0).rev(17).euclid(3, 8),
                34,
                { c -> listOf(Note(0.0, (32 - c % 17) % 17, 1.0)) },
                euclid.third,
                20.0,
            ),
            Case(
                "early(1/T).zoom(0, 0.25)",
                seq("0 1 2 3").early(1.0 / T).zoom(0.0, 0.25),
                8,
                { _ -> listOf(Note(0.0, 0, 1.0)) },
                { it },
                0.0,
            ),
            Case(
                "early(1/T).linger(0.25)",
                seq("0 1 2 3").early(1.0 / T).linger(0.25),
                8,
                { _ -> (0 until 4).map { j -> Note(j / 4.0, 0, 0.25) } },
                { it },
                0.0,
            ),
            Case(
                "early(1/T).slow(4).pressBy(0)",
                seq("0 1 2 3").early(1.0 / T).slow(4.0).pressBy(0),
                8,
                { c -> listOf(Note(0.0, c % 4, 1.0)) },
                pressedBy0.third,
                0.0,
            ),
            Case(
                "late(1/T).slow(4).struct(1 1 1 1)",
                seq("0 1 2 3").late(1.0 / T).slow(4.0).struct("1 1 1 1"),
                8,
                { c -> listOf(Note(0.0, c % 4, 1.0)) },
                struct.third,
                0.0,
            ),
        )

        for (case in cases) {
            checkNotes(
                label = case.label,
                pattern = case.pattern,
                cycles = case.cycles,
                plain = case.plain,
                make = case.make,
                tolerance = case.tolerance,
                findings = findings,
            )
        }

        // The tweak one tick late inside a step 17 cycles long lands 17 ticks late, so off its line, and stays one note
        val tweaked = seq("0").tweak("x").slow(17.0).tweaks(mapOf<String, PatternMapperFn>("x" to { p -> p.ply(17).late(1.0 / T) }))

        checkNotes(
            label = "tweaks, its ply(17) one tick late",
            pattern = tweaked,
            cycles = 17,
            plain = { _ -> listOf(Note(0.0, 0, 1.0)) },
            make = { it },
            tolerance = 30.0,
            findings = findings,
        )

        findings.shouldBeEmpty()
    }

    "a point sample at a note's own begin finds the note: every stretching site and cut" {
        // KLANG-00507 round 1: sampleAt asks one tick; stretched, that tick collapses onto the note's begin line, and
        // it must be kept (no other query brings it back), while a sliver at a query edge is dropped
        val findings = mutableListOf<String>()
        val x17 = seq(numbers(17))
        val late = x17.late(1.0 / 17)
        val early4 = seq("0 1 2 3").early(1.0 / T)
        val late4 = seq("0 1 2 3").late(1.0 / T)
        val outer = seq("0").slow(17.0)
        val patterns = listOf(
            "slow(17)" to x17.slow(17.0),
            "late(1/17).slow(17)" to late.slow(17.0),
            "late(1/17).fast(1/17)" to late.fast(1.0 / 17),
            "late(1/17).focus(0, 17)" to late.focus(0.0, 17.0),
            "late(1/17).bite(1, slow(17))" to late.bite(1, outer),
            "late(1/17).slow(17).rev(17)" to late.slow(17.0).rev(17),
            "late(1/17).take(2)" to late.take(2),
            "late(1/17).drop(15)" to late.drop(15),
            "late(1/17).drop(-15)" to late.drop(-15),
            "late(1/17).zoom(0, 2/17)" to late.zoom(0.0, 2.0 / 17),
            "early(1/T).slow(4)" to early4.slow(4.0),
            "late(1/T).slow(4)" to late4.slow(4.0),
            "early(1/T).zoom(0, 0.25)" to early4.zoom(0.0, 0.25),
            "early(1/T).linger(0.25)" to early4.linger(0.25),
            "early(1/T).drop(1)" to early4.drop(1),
            "_squeezeJoin of 17 steps one tick early" to outer._fmap { x17.early(1.0 / T) }._squeezeJoin(),
            "_bindPoly of 17 steps one tick early" to seq("0")._bindPoly { x17.early(1.0 / T) },
            "rev(17) of 17 steps one tick late" to x17.late(1.0 / T).rev(17),
            "fastGap(1/17) of 17 steps one tick late" to x17.late(1.0 / T).fastGap(1.0 / 17),
            "_bindSqueeze into a stretchBy(4) event" to seq("0").stretchBy(4.0)._bindSqueeze { early4 },
            "squeeze into a stretchBy(4) event" to seq("0").stretchBy(4.0).squeeze(listOf(early4)),
            "tweaks of 17 steps one tick early" to seq("0").tweak("x").slow(17.0)
                .tweaks(mapOf<String, PatternMapperFn>("x" to { _ -> x17.early(1.0 / T) })),
        )

        for ((label, pattern) in patterns) {
            val misses = (0 until 34).flatMap { c ->
                pattern.queryArc(c.toDouble(), c + 1.0).partsInsideWholes().filter { it.isOnset }.mapNotNull { onset ->
                    val sample = pattern.sampleAt(onset.whole.begin, QueryContext.empty)

                    if (sample?.data?.value != onset.data.value) "${onset.whole.begin.ticks / T}: ${sample?.data?.value}" else null
                }
            }

            if (misses.isNotEmpty()) {
                findings += "$label: ${misses.size} onset(s) sampled at their begin find another value, first ${misses.take(3)}"
            }
        }

        // Three ticks after a bar line, under a window: the widened query stays in its cycle (the window of the cycle
        // before is not this one's)
        val windowed = seq("0 1 2 3").slow(4.0).zoom(0.0, 0.25)

        for (k in -2 until 9) {
            val sample = windowed.sampleAt(CycleTime(k * T + 3), QueryContext.empty)?.data?.value?.asDouble?.toInt()

            if (sample != ((k % 4) + 4) % 4) {
                findings += "slow(4).zoom(0, 0.25) sampled 3 ticks after $k: $sample, the law says ${((k % 4) + 4) % 4}"
            }
        }

        // Bar lines and half bars of the two cases the review found void
        val slowed = late.slow(17.0)
        val taken = late.take(2)

        for (c in 0 until 19) {
            val bar = slowed.sampleAt(c.toDouble(), QueryContext.empty)?.data?.value?.asDouble?.toInt()

            if (bar != (c + 16) % 17) {
                findings += "late(1/17).slow(17) sampled at $c: $bar, the law says ${(c + 16) % 17}"
            }

            val first = taken.sampleAt(c.toDouble(), QueryContext.empty)?.data?.value?.asDouble?.toInt()
            val second = taken.sampleAt(c + 0.5, QueryContext.empty)?.data?.value?.asDouble?.toInt()

            if (first != 16 || second != 0) {
                findings += "late(1/17).take(2) sampled at $c and ${c + 0.5}: $first and $second, the law says 16 and 0"
            }
        }

        findings.joinToString(separator = "\n") shouldBe ""
    }

    "a control under every snap site gives every onset its gain: late, early and iter controls" {
        // The gain an onset takes is the value of the control's note that covers it, as the control's own
        // whole-cycle query (the battery's law) places it
        val findings = mutableListOf<String>()
        val controls = listOf(
            "late(0.25)" to seq("1 2 3 4").late(0.25),
            "early(0.25)" to seq("1 2 3 4").early(0.25),
            "iter(4)" to seq("1 2 3 4").iter(4),
        )
        val sites = listOf<Pair<String, (SprudelPattern) -> SprudelPattern>>(
            "slow(4)" to { p -> p.slow(4.0) },
            "fast(1/4)" to { p -> p.fast(0.25) },
            "focus(0, 4)" to { p -> p.focus(0.0, 4.0) },
            "bite(1, slow(4))" to { p -> p.bite(1, seq("0").slow(4.0)) },
            "slow(4).rev(4)" to { p -> p.slow(4.0).rev(4) },
            "_squeezeJoin into an event 4 cycles long" to { p -> seq("0").slow(4.0)._fmap { p }._squeezeJoin() },
            "_bindPoly" to { p -> seq("0")._bindPoly { p } },
            "fastGap(1/4)" to { p -> p.fastGap(0.25) },
            "take(2)" to { p -> p.take(2) },
            "drop(1)" to { p -> p.drop(1) },
            "drop(-1)" to { p -> p.drop(-1) },
            "zoom(0, 0.5)" to { p -> p.zoom(0.0, 0.5) },
            "linger(0.5)" to { p -> p.linger(0.5) },
        )

        for ((cName, control) in controls) {
            for ((sName, site) in sites) {
                val stretched = site(control)
                val pattern = seq("0 1 2 3").gain(stretched)
                var wrong = 0
                var first = ""

                for (c in 0 until 16) {
                    val notes = stretched.queryArc(c.toDouble(), c + 1.0).partsInsideWholes()

                    for (onset in pattern.queryArc(c.toDouble(), c + 1.0).partsInsideWholes().filter { it.isOnset }) {
                        val t = onset.whole.begin
                        val want = notes.firstOrNull { it.part.begin <= t && t < it.part.end }?.data?.value?.asDouble

                        if (onset.data.gain != want) {
                            wrong++
                            if (first.isEmpty()) first = "at ${t.ticks / T}: ${onset.data.gain}, the law says $want"
                        }
                    }
                }

                if (wrong > 0) {
                    findings += "$cName.$sName: $wrong onset(s) with a wrong gain, first $first"
                }
            }
        }

        findings.joinToString(separator = "\n") shouldBe ""
    }

    "zoom and linger strike a note when its start lies in the window: bar-crossing sources, negative cycles" {
        // KLANG-00507, the maintainer's decision of 2026-12-10. The oracle is the window law, worked out here from the
        // source's notes and not from the code: output cycle k shows the source's window [k + s, k + e), each note
        // mapped by t -> k + (t - k - s) / (e - s), whole and part alike; press and ply(2) act on each shown piece
        val findings = mutableListOf<String>()
        // (label, steps, slow, values)
        val sources = listOf(
            Triple("seq(0 1 2 3).slow(3)", seq("0 1 2 3").slow(3.0), 4 to 3.0),
            Triple("seq(0 1).slow(4)", seq("0 1").slow(4.0), 2 to 4.0),
        )
        val windows = listOf(0.25 to 0.75, 0.0 to 0.5, 0.0 to 0.25)

        for ((sLabel, source, shape) in sources) {
            val (steps, stretch) = shape

            for ((from, to) in windows) {
                val shown = { k: Int -> windowNotes(steps = steps, stretch = stretch, from = from, to = to, k = k) }

                for ((cLabel, consumer, pieces) in windowConsumers) {
                    checkWindowLaw(
                        label = "$sLabel.zoom($from, $to)$cLabel",
                        pattern = consumer(source.zoom(from, to)),
                        shown = shown,
                        pieces = pieces,
                        findings = findings,
                    )
                }
            }

            // linger(0.25) is zoom(0, 0.25), fast by 4, its first cycle looped: quarter j of every cycle shows zoom cycle j
            val lingered = { k: Int ->
                (0 until 4).flatMap { j ->
                    windowNotes(steps = steps, stretch = stretch, from = 0.0, to = 0.25, k = j).map { it.scaled(0.25, k.toDouble()) }
                }
            }

            // Not press: an atom's part is its whole cycle whatever the query (AtomicPattern), so press after a
            // window that cuts a note mid-cycle strikes the pressed half even where the cut part does not reach it
            for ((cLabel, consumer, pieces) in windowConsumers.filter { it.first != ".press()" }) {
                checkWindowLaw(
                    label = "$sLabel.linger(0.25)$cLabel",
                    pattern = consumer(source.linger(0.25)),
                    shown = lingered,
                    pieces = pieces,
                    findings = findings,
                )
            }
        }

        findings.joinToString(separator = "\n") shouldBe ""
    }

    "point sampling through a stretch: every onset gets its control value (slow(9), rev(9), rev(11), rev(13), rev(3))" {
        val control = seq("1 2 3 4 5 6 7 8 9")
        // (label, pattern, cycles, the gains of one cycle's onsets in time order)
        val cases = listOf(
            // Cycle c holds step c of the control, value c + 1, under both onsets
            Triple("slow(9)", seq("0 1").gain(control.slow(9.0)), 9) to { c: Int -> listOf(c + 1.0, c + 1.0) },
            // rev(n) of a one-cycle control plays it backwards every cycle: 9 at 0, 5 at 1/2, (9, 6, 3 at the thirds)
            Triple("rev(9)", seq("0 1").gain(control.rev(9)), 22) to { _: Int -> listOf(9.0, 5.0) },
            Triple("rev(11)", seq("0 1").gain(control.rev(11)), 22) to { _: Int -> listOf(9.0, 5.0) },
            Triple("rev(13)", seq("0 1").gain(control.rev(13)), 22) to { _: Int -> listOf(9.0, 5.0) },
            Triple("rev(3)", seq("0 1 2").gain(control.rev(3)), 3) to { _: Int -> listOf(9.0, 6.0, 3.0) },
        )
        val findings = mutableListOf<String>()

        for ((case, want) in cases) {
            val (label, pattern, cycles) = case

            for (c in 0 until cycles) {
                val gains = pattern.queryArc(c.toDouble(), c + 1.0).partsInsideWholes()
                    .filter { it.isOnset }
                    .sortedBy { it.part.begin }
                    .map { it.data.gain }

                if (gains != want(c)) {
                    findings += "$label, cycle $c: gains $gains, the law says ${want(c)}"
                }
            }
        }

        findings.shouldBeEmpty()
    }

    "a point sample of a continuous signal through slow(8) is never snapped empty" {
        // A point sample is one tick wide; through slow(8) it is 8 ticks around the place, and at a grid line both
        // ends lie within the slack of that line. Snapped to it, the sample would be empty and find nothing
        val pattern = sine.slow(8.0)
        val places = (0 until 8).flatMap { c -> listOf(c.toDouble(), c + 0.5) }
        val missing = places.filter { at -> pattern.sampleAt(at, QueryContext.empty) == null }

        missing.shouldBeEmpty()
    }

    "structures with slots off the grid over a stretched source: struct and euclid of 13, 17 slots under slow(9)" {
        val findings = mutableListOf<String>()
        val ones13 = (0 until 13).joinToString(" ") { "1" }
        val ones17 = (0 until 17).joinToString(" ") { "1" }
        val nine = seq(numbers(9)).slow(9.0)
        val seventeen = seq(numbers(17)).slow(9.0)

        // 9 steps over 9 cycles: the steps start on bar lines, the slots (k / 13) meet them only there
        val p1 = everyHit(nine.struct(ones13), 18)
        checkSlots(label = "struct x13 over slow(9) of 9", found = p1, slots = 13, steps = 9, stretch = 9, findings = findings)

        if (p1.size != 13 * 18) {
            findings += "struct x13 over slow(9) of 9: ${p1.size} hits, the law says ${13 * 18}"
        }

        val p2 = everyHit(nine.euclid(5, 13), 18)
        checkSlots(label = "euclid(5, 13) over slow(9) of 9", found = p2, slots = 13, steps = 9, stretch = 9, findings = findings)

        if (p2.size != 5 * 18) {
            findings += "euclid(5, 13) over slow(9) of 9: ${p2.size} hits, the law says ${5 * 18}"
        }

        // 17 steps over 9 cycles: a step's start (9j / 17) meets a slot k / 17 off the grid, so no snap decides it.
        // These pass under T = 691891200 by how the roundings fall, not by design; they guard against a regression
        // (under the old T the snap alone gave 6 and 12 wrong values here)
        val p4 = everyHit(seventeen.euclid(17, 17), 18)
        checkSlots(label = "euclid(17, 17) over slow(9) of 17", found = p4, slots = 17, steps = 17, stretch = 9, findings = findings)

        if (p4.size != 17 * 18) {
            findings += "euclid(17, 17) over slow(9) of 17: ${p4.size} hits, the law says ${17 * 18}"
        }

        // struct and segment ask the source for a window that starts at the slot; where a step starts there off the
        // grid, the hit can go silent (16 of 306, at HEAD and now; KLANG-00506 "Known limit"). What is checked: no hit
        // carries a wrong value, none sits off its slot, none is doubled
        val p6 = everyHit(seventeen.struct(ones17), 18)
        checkSlots(label = "struct x17 over slow(9) of 17", found = p6, slots = 17, steps = 17, stretch = 9, findings = findings)

        val p7 = everyHit(seventeen.segment(17), 18)
        checkSlots(label = "segment(17) over slow(9) of 17", found = p7, slots = 17, steps = 17, stretch = 9, findings = findings)

        findings.shouldBeEmpty()
    }

    "a note a tick early inside a seq or a fastGap is struck once, in its slot (KLANG-00508)" {
        assertSoftly {
            // A step one tick early leaves a piece of its note in the slot before. Compressed, part and whole of that piece
            // round apart; the flag decided where the piece was made keeps it the one onset of the note. The slots (k / n
            // of a cycle) each onset rounds to are checked, so a note struck twice or in the wrong slot is seen
            val x4 = seq("0 1 2 3")
            val early = x4.early(1.0 / T)
            val x17early = seq(numbers(17)).early(1.0 / T).fastGap(2.0)

            // seq(early, x4): early's cycle holds its steps 1 to 3 and the first tick of the next cycle's step 0
            val earlyFirst = (0 until 8).flatMap { c -> listOf(1, 2, 3, 4, 4, 5, 6, 7).map { 8 * c + it } }
            val earlyLast = (0 until 8).flatMap { c -> listOf(0, 1, 2, 3, 5, 6, 7, 8).map { 8 * c + it } }
            val gap = (0 until 8).flatMap { c -> (1..17).map { 34 * c + it } }

            slotsOf(everyOnsetCycleByCycle(seq(early, x4), 8), 8) shouldBe earlyFirst
            slotsOf(everyOnsetCycleByCycle(seq(x4, early), 8), 8) shouldBe earlyLast
            slotsOf(everyOnsetCycleByCycle(x17early, 8), 34) shouldBe gap
            // stretchBy keeps every begin, so it carries the flag: the same onsets
            slotsOf(everyOnsetCycleByCycle(seq(early, x4).stretchBy(2.0), 8), 8) shouldBe earlyFirst
            slotsOf(everyOnsetCycleByCycle(x17early.stretchBy(2.0), 8), 34) shouldBe gap
            // Half-cycle queries: the next step 0 of the fastGap lies on a part rounded to zero length, at the half's line
            val halves = (0 until 16).flatMap { h ->
                x17early.queryArc(from = CycleTime(h * T / 2), to = CycleTime((h + 1) * T / 2)).filter { it.isOnset }.map { it.toOnset() }
            }

            slotsOf(halves, 34) shouldBe gap
        }
    }

    "rev and revv decide which piece holds the onset (KLANG-00508)" {
        assertSoftly {
            // seq("0").slow(2) is one note over two cycles. rev reflects each cycle: in cycle 0 the piece is [0, 1) of a
            // whole [-1, 1), no onset; in cycle 1 the piece [1, 2) begins its whole [1, 3). revv negates time: the note
            // [-2, 0) becomes [0, 2), its onset in cycle 0
            val note = seq("0").slow(2.0)

            everyOnsetCycleByCycle(note.rev(), 4).map { it.begin / T to it.end / T } shouldBe listOf(1.0 to 3.0, 3.0 to 5.0)
            // (+ 0.0: a negated 0 is -0.0, which the browser keeps and a boxed equals tells apart from 0.0)
            everyOnsetCycleByCycle(note.revv(), 4).map { it.begin / T + 0.0 to it.end / T + 0.0 } shouldBe listOf(0.0 to 2.0, 2.0 to 4.0)

            // The piece that holds the onset is the one that begins the whole: a carried flag would put it on the other
            fun onsetPieces(pattern: SprudelPattern): List<Double> = (0 until 4).flatMap { c ->
                pattern.queryArc(c.toDouble(), c + 1.0).filter { it.isOnset }.map { it.part.begin.ticks / T + 0.0 }
            }

            onsetPieces(note.rev()) shouldBe listOf(1.0, 3.0)
            onsetPieces(note.revv()) shouldBe listOf(0.0, 2.0)
        }
    }

    "the cases of KLANG-00508: each note once, in its slot" {
        assertSoftly {
            val x17 = seq(numbers(17))
            val tick = 1.0 / T

            // K1: a window that holds no note's start strikes nothing
            everyOnsetCycleByCycle(seq("0 1 2 3").slow(4.0).zoom(0.25, 0.75).fast(0.5).late(7 * tick), 34).size shouldBe 0
            // K2: 17 steps a tick late, the first squeezed into 1/17 of a cycle, twice per cycle: 12 notes over 4 cycles
            everyOnsetCycleByCycle(x17.late(tick).fastGap(1.0 / 17).fast(2.0), 4).size shouldBe 12
            // K3: each stretched step plied twice, a tick late: two notes a cycle, one per half
            slotsOf(everyOnsetCycleByCycle(x17.slow(17.0).ply(2).late(tick), 34), 2) shouldBe (0 until 68).toList()
            // K5: struct of 13 over the reflected stretch: a hit in every slot
            val ones13 = (0 until 13).joinToString(" ") { "1" }

            slotsOf(everyOnsetCycleByCycle(x17.slow(17.0).rev(17).struct(ones13), 34), 13) shouldBe (0 until 442).toList()
        }
    }

    "a stretched selector keeps the piece just before its boundary, and a slot reads the note at its start (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val early = seq("0 1 2 3").early(tick)
            // Every spelling of the same 17-cycle stretch plays the same (KLANG-00508, review round 2)
            val selectors = listOf(
                "slow(17)" to seq("0").slow(17.0),
                "fast(1/17)" to seq("0").fast(1.0 / 17),
                "focus(0, 17)" to seq("0").focus(0.0, 17.0),
                "bite(1, a 17-cycle index)" to seq("0").bite(1, seq("0").slow(17.0)),
            )

            for ((spelling, selector) in selectors) {
                withClue(spelling) {
                    // Four notes a cycle, a tick early under a 17-cycle selector, the whole a tick late: every quarter once
                    slotsOf(everyOnsetCycleByCycle(selector.pick(listOf(early)).late(tick), 34), 4) shouldBe (0 until 136).toList()
                    // reset and restart strike twice where the selector starts, as the exact reference does: two more over
                    // 34 cycles
                    for (picked in listOf(selector.pickReset(listOf(early)), selector.pickRestart(listOf(early)))) {
                        val slots = slotsOf(everyOnsetCycleByCycle(picked.late(tick), 34), 4)

                        slots.size shouldBe 138
                        slots.toSet() shouldBe (0 until 136).toSet()
                    }
                }
            }

            // A sample a tick before a snapped note's end still reads that note, whatever the spelling of the stretch
            for (stretched in listOf(seq("1 2 3 4").fast(1.0 / 3), seq("1 2 3 4").slow(3.0))) {
                stretched.sampleAt(0.75 - tick, QueryContext.empty)?.data?.value?.asDouble shouldBe 1.0
            }

            // Two notes over 17 cycles, a tick late, struck four times a cycle: each slot plays the note that sits at its
            // start, not the tick the note before left there
            val struck = everyOnsetCycleByCycle(seq("0 1").slow(17.0).late(tick).struct("1 1 1 1"), 34)

            slotsOf(struck, 4) shouldBe (0 until 136).toList()
            struck.sortedBy { it.begin }.map { it.value } shouldBe (0 until 136).map { slot -> (slot / 34) % 2 }
        }
    }

    "a carried onset survives every later bind and control: p, p.add(1), p.late(0.25) and p.fast(2) strike alike (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val x4 = seq("0 1 2 3")
            val p = seq(x4.early(tick), x4)

            // (begin in ticks, value) of every onset, cycle by cycle, those that begin in [from, to) cycles
            fun strikes(pattern: SprudelPattern, cycles: Int, from: Double, to: Double): List<Pair<Double, Int?>> =
                everyOnsetCycleByCycle(pattern, cycles).filter { it.begin >= from * T && it.begin < to * T }
                    .map { it.begin to it.value }.sortedWith(compareBy({ it.first }, { it.second }))

            val plain = strikes(p, 6, 1.0, 5.0)

            // p itself: 32 strikes over 4 cycles, each within a tick of its eighth. The early half plays x4's notes 1 to 3
            // and the head of its next cycle's 0, so a cycle strikes 1 2 3 0 0 1 2 3 at its eighths 1 2 3 4 4 5 6 7
            plain shouldStrikeLike (1..4).flatMap { c ->
                listOf(1 to 1, 2 to 2, 3 to 3, 4 to 0, 4 to 0, 5 to 1, 6 to 2, 7 to 3).map { (k, v) -> c * T + k * T / 8 to v }
            }

            strikes(p.add(1), 6, 1.0, 5.0) shouldBe plain.map { (begin, value) -> begin to value?.plus(1) }
            strikes(p.late(0.25), 6, 1.25, 5.25) shouldBe plain.map { (begin, value) -> begin + T / 4 to value }
            // early(1/8) cuts the query inside the steps, where the compression rounds a head into its first tick: the head
            // keeps the tick before its place in the query that holds it, so a start may land one tick early (the
            // maintainer, 2026-12-11). No note is lost or added
            strikes(p.early(0.125), 6, 0.875, 4.875) shouldStrikeLike plain.map { (begin, value) -> begin - T / 8 to value }
            // fast(2) halves every place, to within a tick (a one-tick head keeps its tick)
            strikes(p.fast(2.0), 3, 0.5, 2.5) shouldStrikeLike plain.map { (begin, value) -> round(begin / 2) to value }
        }
    }

    "a nudge moves notes, it does not remove them: stretched notes under a nudge of 1 and 3 ticks (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T

            // Notes every 1.5 cycles, values 0 and 1 in turn; nudged early, the note at 0 leaves cycle 0, the one at 12 joins
            for ((label, pattern) in listOf(
                "slow(3).early(1 tick)" to seq("0 1").slow(3.0).early(tick),
                "slow(3).early(3 ticks)" to seq("0 1").slow(3.0).early(3 * tick),
            )) {
                val found = everyOnsetCycleByCycle(pattern, 13)

                withClue(label) {
                    found.map { round(it.begin / (1.5 * T)).toInt() } shouldBe (1..8).toList()
                    found.map { it.value } shouldBe (1..8).map { it % 2 }
                }
            }

            // late(0.5) first: the same places, the values the other way round
            val late = everyOnsetCycleByCycle(seq("0 1").late(0.5).slow(3.0).early(3 * tick), 13)

            late.map { round(it.begin / (1.5 * T)).toInt() } shouldBe (1..8).toList()
            late.map { it.value } shouldBe (1..8).map { (it + 1) % 2 }
        }
    }

    "euclid on a pattern is struct with the same rhythm, a rest at a step's start included (KLANG-00508)" {
        assertSoftly {
            fun strikes(pattern: SprudelPattern) = everyOnsetCycleByCycle(pattern, 2).map { it.begin to it.value }

            strikes(seq("0 ~ 1 ~").euclid(3, 5)) shouldBe strikes(seq("0 ~ 1 ~").struct("1(3,5)"))
            // The step at 0.4 starts in the rest: no hit there
            strikes(seq("0 ~ 1 ~").euclid(3, 5)).map { it.first / T to it.second } shouldBe listOf(0.0 to 0, 1.0 to 0)
            // Every step of 3 in 8 starts in a rest of "~ 0" three times a cycle
            strikes(seq("~ 0").fast(3.0).euclid(3, 8)) shouldBe emptyList()
        }
    }

    "a slot never drops a whole note, however short: 8000 notes a cycle under struct, segment and euclid (KLANG-00508)" {
        assertSoftly {
            val fine = seq((0 until 8000).joinToString(" "))

            everyOnsetCycleByCycle(fine.struct("1 1 1 1"), 1).map { it.value } shouldBe listOf(0, 2000, 4000, 6000)
            everyOnsetCycleByCycle(fine.segment(4), 1).map { it.value } shouldBe listOf(0, 2000, 4000, 6000)
            everyOnsetCycleByCycle(fine.euclid(3, 8), 1).map { it.value } shouldBe listOf(0, 3000, 6000)
        }
    }

    "a cut never makes a start: a note cut by a patterned factor or an arithmetic control strikes once (KLANG-00508)" {
        assertSoftly {
            // One note over two cycles, cut at every half cycle by the bind of a patterned factor and by an arithmetic control
            everyOnsetCycleByCycle(seq("0").slow("2 2"), 4).map { it.begin / T } shouldBe listOf(0.0, 2.0)
            everyOnsetCycleByCycle(seq("0").slow(2.0).add("0 0"), 4).map { it.begin / T } shouldBe listOf(0.0, 2.0)
        }
    }

    "what a stretch asks outward strikes in one query only, and a slot plays no empty piece (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val x19 = seq(numbers(19))

            // 19 notes over 17 cycles, reflected: each note once (the outward query hands two queries the same begin)
            everyOnsetCycleByCycle(x19.slow(17.0).rev(17), 34).map { it.begin }.toSet().size shouldBe 38
            everyOnsetCycleByCycle(x19.slow(17.0).rev(17), 34).size shouldBe 38
            // 34 notes squeezed into 17 cycles and reflected in a second voice: the squeeze asks outward too, so the note
            // a 17th early at each cycle start is found (136 strikes, as main and the exact reference)
            val x34early = seq(numbers(34)).early(1.0 / 17)
            everyOnsetCycleByCycle(seq("0").stretchBy(17.0)._bindSqueeze { x34early }.jux({ q -> q.rev() }), 34).size shouldBe 136
            everyOnsetCycleByCycle(seq("0").stretchBy(17.0).squeeze(listOf(x34early)).jux({ q -> q.rev() }), 34).size shouldBe 136
            // fastGap leaves the next cycle's first note an empty piece at the half: struct strikes no note there
            val gapped = everyOnsetCycleByCycle(seq("0 1 2 3").early(tick).fastGap(2.0).struct("1 1 1 1"), 4)
            gapped.map { round(it.begin * 4 / T).toInt() } shouldBe (0 until 4).flatMap { c -> listOf(4 * c, 4 * c + 1) }
            // A query that starts a sixteenth into the cycle strikes what whole cycles strike, each note once
            val p = seq(seq("0 1 2 3").early(tick), seq("0 1 2 3"))
            val shifted = (-1 until 4).flatMap { c ->
                p.queryArc(from = CycleTime((c + 0.125) * T), to = CycleTime((c + 1.125) * T)).filter { it.isOnset }
                    .map { it.toOnset() }
            }.filter { it.begin >= 0.125 * T - 1.5 && it.begin < 3.125 * T - 1.5 }
            val whole = everyOnsetCycleByCycle(p, 4).filter { it.begin >= 0.125 * T - 1.5 && it.begin < 3.125 * T - 1.5 }

            // (where the query's edge cuts a head, the start may land one tick early: the maintainer, 2026-12-11; the window
            // reaches a tick and a half back for that)
            shifted.map { it.begin to it.value }.sortedWith(compareBy({ it.first }, { it.second })) shouldStrikeLike
                whole.map { it.begin to it.value }.sortedWith(compareBy({ it.first }, { it.second }))
        }
    }

    "a head never rounds to nothing: an op that splits the query, a shift after fast, a one-tick note (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val x4 = seq("0 1 2 3")
            val p = seq(x4.early(tick), x4)
            val p3 = seq(x4.early(tick), x4, x4)
            val z6 = seq(seq("0 1 2 3").early(3 * tick), seq("4 5 6 7")).fast(3.0)

            // Review round 3, MAJOR 1: an op that splits p's query at the step's edge strikes what p strikes (main and the
            // exact reference agree)
            for ((label, pattern, count) in listOf(
                Triple("p.late(\"0 0\")", p.late("0 0"), 272), Triple("p.slow(\"1 1\")", p.slow("1 1"), 272),
                Triple("p.iter(2)", p.iter(2), 272), Triple("p3.slow(\"1 1 1\")", p3.slow("1 1 1"), 408),
            )) {
                withClue(label) { everyOnsetCycleByCycle(pattern, 34).size shouldBe count }
            }
            // A window shifted by a quarter in every second half: note 3 of the early half is struck once
            everyOnsetCycleByCycle(p3.late("0 0.25"), 34).size shouldBe 408
            // MAJOR 2: fast's rounding empties a head at the query's edge; a constant shift moves notes, it removes none
            everyOnsetCycleByCycle(z6.late(0.25), 34).size shouldBe 816
            everyOnsetCycleByCycle(z6.early(0.125), 34).size shouldBe 816
            everyOnsetCycleByCycle(z6.late("0 0"), 34).size shouldBe 816
            // A one-tick note under a compression strikes once a cycle in whole, half and third queries
            val one = seq("9").compress(0.0, tick)

            for (k in listOf(1, 2, 3)) {
                val strikes = (0 until 8).flatMap { c ->
                    (0 until k).flatMap { j -> one.fast(3.0).queryArc(c + j.toDouble() / k, c + (j + 1.0) / k) }
                }.count { it.isOnset }

                withClue("one-tick note under fast(3), $k queries a cycle") { strikes shouldBe 24 }
            }
            // A one-tick note at a step's start that is also the query's begin
            everyOnsetCycleByCycle(seq(one, x4, x4), 8).size shouldBe 72
        }
    }

    "no event has a zero-length part: every compression keeps a one-tick start, an empty note stays silent (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val one = seq("9").compress(0.0, tick)
            val x4 = seq("0 1 2 3")
            val q = seq(x4.late(tick), x4)
            val p3 = seq(x4.early(tick), x4, x4)

            fun strikes(pattern: SprudelPattern, cycles: Int, k: Int = 1): Int = (0 until cycles).sumOf { c ->
                (0 until k).sumOf { j -> pattern.queryArc(c + j.toDouble() / k, c + (j + 1.0) / k).count { it.isOnset } }
            }

            // A one-tick note squeezed into a third (PickSqueeze), tweaked into a third (Tweaks), under rev(3)'s fast half
            // (TempoModifier), in swing's compressed half, and under fastGap in sixth queries: one strike per note
            strikes(seq("0 0 0").squeeze(listOf(one)), 8) shouldBe 24
            strikes(seq("0 0 0").tweak("x").tweaks(mapOf<String, PatternMapperFn>("x" to { _ -> one })), 8) shouldBe 24
            strikes(one.rev(3), 9) shouldBe 9
            strikes(seq(one, one).swingBy(0.75, 1), 8) shouldBe 16
            strikes(seq(one, one).fastGap(3.0), 8, k = 6) shouldBe 16
            // The next note's head, a tick early, squeezed onto the end of a selector's event keeps the tick before it
            strikes(seq("0 0 0").squeeze(listOf(x4.early(tick))), 8) shouldBe 96
            // A cut piece rounded empty is dropped, so a reflection never makes it a strike
            strikes(q.rev(), 34) shouldBe 272
            strikes(q.fast(3.0).rev(), 12) shouldBe 288
            strikes(seq(x4, x4.late(tick), x4).rev(), 34) shouldBe 408
            // A note of zero length on purpose stays silent
            strikes(seq("0@0 1"), 8) shouldBe 8
            strikes(seq("0").compress(0.5, 0.5), 8) shouldBe 0
            // A stretch's snap that leaves a start empty inside its query keeps one tick of it
            strikes(p3.slow(2.0), 34) shouldBe 204
            strikes(p3.linger(0.5), 34) shouldBe 408
        }
    }

    "a snap never strikes a cut inside its query, and nothing rounds a note away (KLANG-00508, review round 4)" {
        assertSoftly {
            val tick = 1.0 / T
            val x4 = seq("0 1 2 3")
            val p = seq(x4.early(tick), x4)

            // An inner cut (late's query split) is the rest of a note struck before, though the snap moves the note's start
            everyOnsetCycleByCycle(x4.early(tick).late("0 0 0 0").slow(2.0), 16).size shouldBe 32
            everyOnsetCycleByCycle(x4.late(tick).late("0 0 0 0").rev(2), 16).size shouldBe 64
            // A swing of 1 compresses the off-beat half to nothing: those notes are gone, not brought back as ticks
            everyOnsetCycleByCycle(seq("0 1 2 3 4 5 6 7").swingBy(1.0, 4), 16).size shouldBe 64
            everyOnsetCycleByCycle(seq("0 1 2 3 4 5 6 7").swingBy(-1.0, 4), 16).size shouldBe 64
            // stretchBy under 0.5 keeps one tick of a one-tick piece
            everyOnsetCycleByCycle(p.stretchBy(0.25).fast(2.0), 16).size shouldBe 256
            everyOnsetCycleByCycle(seq(p.stretchBy(0.25), x4), 16).size shouldBe 192
            // A shift within the cycle keeps every note it moves past the cycle's start once
            everyOnsetCycleByCycle(x4.earlyInCycle(0.125), 16).size shouldBe 48
        }
    }

    "tweaks keeps a snapped head, shuffle keeps a cut no start, a split query finds what a whole one does (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val x4 = seq("0 1 2 3")
            val x17 = seq((0 until 17).joinToString(" "))

            fun strikes(pattern: SprudelPattern, cycles: Int, k: Int): Int = (0 until cycles).sumOf { c ->
                (0 until k).sumOf { j -> pattern.queryArc(c + j.toDouble() / k, c + (j + 1.0) / k).count { it.isOnset } }
            }
            fun tw(f: Double, inner: SprudelPattern) =
                seq("0").tweak("x").slow(f).tweaks(mapOf<String, PatternMapperFn>("x" to { _ -> inner }))

            // A stretched tweak whose snap clamps a head empty keeps a tick of it, so the note is struck
            strikes(tw(2.0, x4.early(tick).late("0 0 0 0")), 16, k = 1) shouldBe 32
            strikes(tw(3.0, x4.early(tick).late("0 0 0 0")), 16, k = 1) shouldBe 22
            // shuffle cuts each slot from its source: a cut never makes a start
            strikes(seq("0 1 2").shuffle(4), 8, k = 1) shouldBe 24
            // An empty start on the begin of a half-cycle query keeps its tick
            strikes(x4.early(tick).late("0 0 0 0").fastGap(0.5), 16, k = 2) shouldBe 32
            // take and drop ask outward: the head a tick early at the window's end is found in half-cycle queries too
            strikes(x17.early(tick).take(4), 17, k = 2) shouldBe 85
            strikes(seq((0 until 19).joinToString(" ")).early(tick).drop(3), 17, k = 2) shouldBe 272
        }
    }

    "a squeeze strikes each pressed note once in its query, and zoom finds a head a tick before the line (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val x17 = seq((0 until 17).joinToString(" "))

            fun strikes(pattern: SprudelPattern, cycles: Int, k: Int = 1, from: Int = 0): Int = (from until cycles).sumOf { c ->
                (0 until k).sumOf { j -> pattern.queryArc(c + j.toDouble() / k, c + (j + 1.0) / k).count { it.isOnset } }
            }

            // A note pressed out of a cut piece (linger, bite, a patterned late) is struck once, though the piece that
            // hands it back begins after it
            strikes(seq("0 1").slow(3.0).linger(0.25).press(), 34) shouldBe 34
            strikes(seq("0 1 2").bite(4, "0 2 1 3").press(), 34) shouldBe 136
            strikes(seq("0 1 2").late("0 0.25").press(), 34) shouldBe 102
            // ... and once only where the outer pieces reach past a third-cycle query
            strikes(seq("0 1 2").bite(4, "0 2 1 3").press(), 34, k = 3) shouldBe 136
            // Every note of a chord, a stack or a layer strikes, and two identical notes of one outer piece strike twice
            strikes(note("[c,e,g]").press(), 8) shouldBe 24
            strikes(s("bd, bd").press(), 8) shouldBe 16
            strikes(n("[0,2] 1 2").bite(4, "0 2 1 3").press(), 34) shouldBe 204
            // Two notes with one whole and no value, handed back by differently cut outer pieces, strike each
            strikes(stack(note("c"), note("e").late("0 0 0 0.25")).press(), 8) shouldBe 24
            // A note that begins at a half-cycle query's end is the next query's
            strikes(seq("[0,1]").press(), 8, k = 2) shouldBe 16
            // Every layer and every stacked voice strikes (the spec pins what fix B gave back)
            strikes(s("[bd,hh]").press(), 8) shouldBe 16
            strikes(stack(note("c e"), note("g a")).press(), 8) shouldBe 32
            // Only the first outer piece that holds a note's begin strikes it: a patterned late cuts one note into pieces
            strikes(note("c").late("0 0 0 0").press(), 8) shouldBe 8
            strikes(n("0 1").late("0 0 0 0 0 0 0 0").press(), 8) shouldBe 16
            strikes(s("bd").late("0 0").pressBy(0.25), 8) shouldBe 8
            // press over the pieces swing, stretchBy and focus leave
            strikes(seq("0 1 2 3 4 5 6 7").late(1.0 / 16).swing(4).press(), 7, from = 1) shouldBe 48
            strikes(seq("0 1 2 3 4 5 6").late(1.0 / 17).swingBy(1.0 / 3, 4).press(), 8) shouldBe 56
            strikes(seq("<0 1> [2 3] 4").late(1.0 / 17).late("0 0 0 0 0").stretchBy(0.5).press(), 8) shouldBe 32
            strikes(x17.late(1.0 / 17).focus(0.25, 0.75).press(), 8) shouldBe 272
            // zoom keeps a window a tick wide, so the head a tick before the next cycle is found
            strikes(seq("0 1 2 3").zoom(0.0, 2.0 / 17).early(tick), 34) shouldBe 34
            strikes(seq("<0 1> [2 3] 4").zoom(0.0, 2.0 / 17).early(tick), 17) shouldBe 17
        }
    }

    "a stretched note a tick late strikes once under rev and revv, and no empty piece reaches rev (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T
            val x4 = seq("0 1 2 3")
            val q = seq(x4.late(tick), x4)

            // A stretched note a tick late ends a tick into the next cycle, which holds an empty tail of it: no strike
            everyOnsetCycleByCycle(x4.late(tick).slow(2.0).rev(), 34).size shouldBe 68
            everyOnsetCycleByCycle(q.inside(2.0, { b -> b.rev() }), 34).size shouldBe 272
            everyOnsetCycleByCycle(x4.late(tick).slow(2.0).revv(), 34).size shouldBe 68
            everyOnsetCycleByCycle(q.slow(2.0).revv(), 34).size shouldBe 136
            // A path without a bind: fastGap keeps only what its query owns, so no empty piece reaches the reflection
            everyOnsetCycleByCycle(x4.late(tick).late("0 0 0 0").fastGap(0.5).rev(), 16).size shouldBe 32
        }
    }

    "a fine slot (under two grid lines) is clipped, not swept: every slot strikes (KLANG-00508)" {
        assertSoftly {
            val strikes = seq("0 1").fast(3000.0).struct(seq("1").fast(4480.0)).queryArc(0.0, 1.0).count { it.isOnset }

            strikes shouldBe 4480
        }
    }

    "a slot starts with the note meant to be at its start: the rounding dust at a slot's edges is swept (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T

            // The value of each onset, and of every piece, cycle by cycle over 4 cycles
            fun onsetValues(pattern: SprudelPattern): List<Int?> = (0 until 4).flatMap { c ->
                pattern.queryArc(c.toDouble(), c + 1.0).filter { it.isOnset }.map { it.data.value?.asDouble?.toInt() }
            }

            fun pieces(pattern: SprudelPattern): List<String> = (0 until 4).flatMap { c ->
                pattern.queryArc(c.toDouble(), c + 1.0).map { "${it.data.value?.asDouble?.toInt()} ${it.part == it.whole}" }
            }

            val inTime = List(4) { listOf(0, 1) }.flatten()

            // Dust at a slot's start: a tick late, each slot begins with a tick of the note before
            val late = seq("0 1").late(tick)

            onsetValues(late.struct("1 1")) shouldBe inTime
            onsetValues(late.euclid(2, 2)) shouldBe inTime
            onsetValues(late.segment(2)) shouldBe inTime
            // Dust at a slot's end: a tick early, each slot ends with a tick of the note after; the note fills its slot
            val early = seq("0 1").early(tick)

            pieces(early.struct("1 1")) shouldBe inTime.map { "$it true" }
            pieces(early.segment(2)) shouldBe inTime.map { "$it true" }
            // Dust before a rest: the note that ended a tick into the second slot does not strike there
            onsetValues(seq("0 ~").late(tick).struct("1 1")) shouldBe List(4) { 0 }
            // A slot shorter than two grid lines keeps its short pieces: they are the music, not dust
            val fine = seq("0 1").fast(4480.0).struct(seq("1").fast(4480.0)).queryArc(0.0, 1.0)

            fine.size shouldBe 2 * 4480
            fine.count { it.isOnset } shouldBe 4480
            // euclid reads the note that sounds at its step's start: 19 notes squeezed into 17 cycles hand in pieces that
            // lie before the step as well, which it passes by
            val squeezed = seq("0").slow(17.0)._fmap { seq((0 until 19).joinToString(" ")) }._squeezeJoin().euclid(3, 8)
            val hits = everyOnsetCycleByCycle(squeezed, 17)

            // (the hit in eighth k sits in note k * 19 / 136, counted in whole notes)
            hits.size shouldBe 51
            slotsOf(hits, 8) shouldBe (0 until 17).flatMap { c -> listOf(0, 3, 6).map { 8 * c + it } }
            hits.map { it.value } shouldBe slotsOf(hits, 8).map { k -> k * 19 / 136 }
        }
    }

    "every voice of a stack reaches a slot's edge, and a split query strikes a euclid hit once (KLANG-00508)" {
        assertSoftly {
            val tick = 1.0 / T

            fun strikes(pattern: SprudelPattern, cycles: Int): Int = (0 until cycles).sumOf { c ->
                pattern.queryArc(c.toDouble(), c + 1.0).count { it.isOnset }
            }

            // A voice a tick late reaches back to the slot's begin, though another voice begins on it
            strikes(stack(seq("0 1"), seq("2 3").late(tick)).struct("1 1"), 8) shouldBe 32
            strikes(n("0 2 4 7").off(1.0 / 8, { pattern -> pattern.add(12) }).zoom(0.0, 2.0 / 17).struct("1 1 1 1"), 17) shouldBe 136
            // ... but a piece never reaches over the next piece of its own voice: a note shorter than a grid line at the
            // slot's end keeps its piece (the slot's whole is the slot, so only the first piece strikes)
            val tiny = seq("0@6720 1").struct("1").queryArc(0.0, 1.0).sortedBy { it.part.begin }
            tiny.map { it.data.value?.asDouble?.toInt() to it.isOnset } shouldBe listOf(0 to true, 1 to false)
            tiny[0].part.end shouldBe tiny[1].part.begin
            // A hit's whole is its whole step, so the query split under slow(3) does not strike it again at its edge
            strikes(seq("0 1").euclid(2, 2).slow(3.0), 24) shouldBe 16
            strikes(note("[c,e,g] [d,f] a").euclid(5, 8).slow(3.0), 24) shouldBe 88
            strikes(note("[c,e,g] [d,f] a").struct("1(5,8)").slow(3.0), 24) shouldBe 88
            strikes(stack(seq("0 1"), seq("2 3")).euclid(2, 2).slow(3.0), 24) shouldBe 32
        }
    }

    "every place that cuts a piece decides its onset: tweaks, voicing, degrade and the picks (KLANG-00508)" {
        assertSoftly {
            // Each pattern cuts a note that started before the piece (a stretched event, a shifted selector, a half-cycle
            // part). A cut that carried the onset of the uncut piece would strike the note again where the cut begins
            val findings = mutableListOf<String>()
            val cycles = (0 until 4).map { it.toDouble() to it + 1.0 }

            fun struck(label: String, pattern: SprudelPattern, queries: List<Pair<Double, Double>>): List<Double> =
                queries.flatMap { (from, to) -> pattern.queryArc(from, to).filter { it.isOnset } }.map { event ->
                    if (event.part.begin != event.whole.begin) {
                        findings += "$label: an onset on a piece ${event.part} of the whole ${event.whole}"
                    }

                    event.whole.begin.ticks / T
                }.sorted()

            val tweaked = seq("0").tweak("x").slow(2.0).tweaks(mapOf<String, PatternMapperFn>("x" to { p -> p }))

            struck("tweaks over a note two cycles long", tweaked, cycles) shouldBe listOf(0.0, 2.0)
            struck("degradeBy(0) of a note two cycles long, asked at once", seq("0").slow(2.0).degradeBy(0.0), listOf(0.0 to 2.0)) shouldBe
                listOf(0.0)
            struck("voicing of a chord half a cycle late", chord("C").late(0.5).voicing(), cycles)
            struck("pickOut of two steps under one", seq("0").pickOut(listOf(seq("0 1"))), cycles) shouldBe listOf(0.0, 1.0, 2.0, 3.0)
            val shifted = seq("0").slow(2.0).late(0.5)

            struck("pickReset under a shifted long selector", shifted.pickReset(listOf(seq("0"))), cycles) shouldBe
                listOf(0.5, 1.5, 2.5, 3.5)
            struck("pickRestart under a shifted long selector", shifted.pickRestart(listOf(seq("0"))), cycles)
            // The restart cuts the inner note at the selector piece's begin and makes a new whole there: 0 and 2 strike too
            val restarted = seq("0").slow(2.0).pickRestart(listOf(seq("0").late(0.5)))

            struck("pickRestart of a late note under a long selector", restarted, cycles) shouldBe listOf(0.0, 0.5, 1.5, 2.0, 2.5, 3.5)
            // A randomness of two steps a cycle cuts each kept note in half; only the first half begins the note
            struck("degradeByWith a two-step randomness", seq("0").slow(2.0).degradeByWith(seq("1 1"), 0.5), cycles) shouldBe
                listOf(0.0, 2.0)

            findings.shouldBeEmpty()
        }
    }
})

private const val T = CycleTime.T

/** Where the law puts an onset, in cycles, and the value it carries. */
private data class Expected(val cycles: Double, val value: Int?, val endCycles: Double? = null)

/**
 * An onset as found: its whole's start and end in ticks, its value, and whether its part ends where the whole ends
 * or, for a whole that reaches past the query, where the query ends (a part mapped back on its own way fails it).
 */
private data class Onset(val begin: Double, val value: Int?, val end: Double = Double.NaN, val partEndsRight: Boolean = true)

private fun numbers(n: Int): String = (0 until n).joinToString(" ")

/** The onsets of [pattern] asked for `[from, to)` (ticks) that begin inside that window. */
private fun onsetsIn(pattern: SprudelPattern, from: Double, to: Double): List<Onset> =
    pattern.queryArc(from = CycleTime(from), to = CycleTime(to))
        .partsInsideWholes()
        .filter { it.isOnset && it.whole.begin.ticks >= from && it.whole.begin.ticks < to }
        .map { it.toOnset() }

/** Every onset each whole-cycle query returns, unfiltered: what the scheduler would play. */
private fun everyOnsetCycleByCycle(pattern: SprudelPattern, cycles: Int): List<Onset> = (0 until cycles).flatMap { c ->
    pattern.queryArc(from = CycleTime(c * T), to = CycleTime((c + 1) * T))
        .partsInsideWholes()
        .filter { it.isOnset }
        .map { it.toOnset() }
}

/**
 * The invariant of every query in this battery (KLANG-00507): each part lies inside its whole. A part outside it is a
 * sliver that a consumer on top (press, ply, struct) turns into a note of its own.
 */
private fun List<SprudelPatternEvent>.partsInsideWholes(): List<SprudelPatternEvent> {
    val outside = firstOrNull { it.part.begin < it.whole.begin || it.part.end > it.whole.end }

    check(outside == null) { "a part outside its whole: ${outside?.part} in ${outside?.whole}" }

    return this
}

/** A case of the KLANG-00507 rows: a pattern, how many cycles to ask, its plain notes per cycle, what its consumer makes of them. */
private data class Case(
    val label: String,
    val pattern: SprudelPattern,
    val cycles: Int,
    val plain: (Int) -> List<Note>,
    val make: (List<Note>) -> List<Note>,
    val tolerance: Double,
)

/** The consumers on top of the KLANG-00507 rows: label suffix, the consumer, what it makes of a cycle's plain notes. */
private val sliverConsumers = listOf<Triple<String, (SprudelPattern) -> SprudelPattern, (List<Note>) -> List<Note>>>(
    Triple("", { p -> p }, { notes -> notes }),
    Triple(".press()", { p -> p.press() }, { notes -> notes.map { it.secondHalf() } }),
    Triple(".pressBy(0.5)", { p -> p.pressBy(0.5) }, { notes -> notes.map { it.secondHalf() } }),
    Triple(".pressBy(0)", { p -> p.pressBy(0) }, { notes -> notes }),
    Triple(".ply(2)", { p -> p.ply(2) }, { notes -> notes.flatMap { listOf(it, it.secondHalf()) } }),
    Triple(".euclid(3, 8)", { p -> p.euclid(3, 8) }, { notes -> listOf(0.0, 3 / 8.0, 6 / 8.0).map { s -> notes.covering(s) } }),
    Triple(".struct(1 1 1 1)", { p -> p.struct("1 1 1 1") }, { notes -> (0 until 4).map { j -> notes.covering(j / 4.0) } }),
)

/** Checks every whole-cycle query of [pattern] over [cycles] against the notes [make] makes of each cycle's [plain] notes. */
private fun checkNotes(
    label: String,
    pattern: SprudelPattern,
    cycles: Int,
    plain: (Int) -> List<Note>,
    make: (List<Note>) -> List<Note>,
    tolerance: Double,
    findings: MutableList<String>,
) {
    val law = (0 until cycles).flatMap { c -> make(plain(c)).map { Expected(cycles = c + it.offset, value = it.value) } }

    checkLaw(label = label, found = everyHit(pattern, cycles), law = law, tolerance = tolerance, findings = findings)
}

/** A plain note of a law: its offset in its cycle and its length, in cycles, and its value. */
private data class Note(val offset: Double, val value: Int, val length: Double) {
    fun secondHalf(): Note = Note(offset = offset + length / 2, value = value, length = length / 2)
}

/** The note a structure's hit at [slot] (an offset in the cycle) takes: the one that covers the slot, its value. */
private fun List<Note>.covering(slot: Double): Note =
    Note(offset = slot, value = first { slot >= it.offset && slot < it.offset + it.length }.value, length = 0.0)

private fun SprudelPatternEvent.toOnset() = Onset(
    begin = whole.begin.ticks,
    value = data.value?.asDouble?.toInt(),
    end = whole.end.ticks,
    partEndsRight = part.end.ticks == whole.end.ticks,
)

/**
 * Checks [pattern] against [law] asked twice: one whole cycle at a time (the scheduler's way) and as one query over
 * all [cycles]. An onset a query returns from outside its own window is a finding too, and so is an event whose
 * part is empty.
 */
private fun checkBothWays(
    label: String,
    pattern: SprudelPattern,
    cycles: Int,
    law: List<Expected>,
    tolerance: Double,
    findings: MutableList<String>,
) {
    val byCycle = mutableListOf<Onset>()

    for (c in 0 until cycles) {
        val from = c * T
        val to = (c + 1) * T
        val events = pattern.queryArc(from = CycleTime(from), to = CycleTime(to)).partsInsideWholes()
        val onsets = events.filter { it.isOnset }
        val strays = onsets.count { it.whole.begin.ticks < from || it.whole.begin.ticks >= to }
        val empties = events.count { it.part.end <= it.part.begin }

        if (strays > 0) {
            findings += "$label, cycle $c: $strays onset(s) outside the window asked"
        }

        if (empties > 0) {
            findings += "$label, cycle $c: $empties event(s) with an empty part"
        }

        byCycle += onsetsIn(pattern = pattern, from = from, to = to)
    }

    checkLaw(label = "$label, cycle by cycle", found = byCycle, law = law, tolerance = tolerance, findings = findings)

    val whole = onsetsIn(pattern = pattern, from = 0.0, to = cycles * T)

    checkLaw(label = "$label, one query", found = whole, law = law, tolerance = tolerance, findings = findings)
}

/**
 * Every [law] entry is found exactly once, in order, within [tolerance] ticks of its place (rounded to the nearest
 * tick, so 0 means exact) and with its value.
 */
private fun checkLaw(
    label: String,
    found: List<Onset>,
    law: List<Expected>,
    tolerance: Double,
    findings: MutableList<String>,
) {
    if (found.size != law.size) {
        findings += "$label: ${found.size} onsets, the law says ${law.size}"

        return
    }

    val sorted = found.sortedBy { it.begin }

    for (i in law.indices) {
        val want = floor(law[i].cycles * T + 0.5)
        val got = sorted[i]

        if (abs(got.begin - want) > tolerance || got.value != law[i].value) {
            findings += "$label: onset $i is ${got.value} at ${got.begin} ticks, the law says ${law[i].value} at $want"

            return
        }

        val endCycles = law[i].endCycles ?: continue
        val wantEnd = floor(endCycles * T + 0.5)

        if (abs(got.end - wantEnd) > tolerance || !got.partEndsRight) {
            findings += "$label: onset $i ends at ${got.end} ticks (part ends right: ${got.partEndsRight}), the law says $wantEnd"

            return
        }
    }
}

/** Onsets of [pattern] in every whole cycle up to [cycles], as (whole begin in ticks, the value as an Int). */
private fun everyHit(pattern: SprudelPattern, cycles: Int): List<Onset> = everyOnsetCycleByCycle(pattern, cycles)

/**
 * Hits of a structure with [slots] equal slots per cycle over [steps] steps stretched across [stretch] cycles: each
 * onset sits exactly on a slot, at most once, and carries the step the law puts there. Step j covers
 * `[j * stretch / steps, (j + 1) * stretch / steps)`, so slot k of cycle c carries `(c * slots + k) * steps / (slots *
 * stretch)` rounded down, in whole numbers, modulo steps (a step's start that meets a slot belongs to that step).
 */
private fun checkSlots(
    label: String,
    found: List<Onset>,
    slots: Int,
    steps: Int,
    stretch: Int,
    findings: MutableList<String>,
) {
    val seen = mutableSetOf<Int>()

    for (onset in found) {
        val slot = floor(onset.begin * slots / T + 0.5).toInt()
        val place = floor(slot * T / slots + 0.5)

        // The slot's own start may be a tick from the nearest tick of k / slots (the structure rounds its own way)
        if (abs(onset.begin - place) > 1.0) {
            findings += "$label: an onset at ${onset.begin} ticks is not on a slot (nearest $place)"

            continue
        }

        if (!seen.add(slot)) {
            findings += "$label: slot $slot has two onsets"

            continue
        }

        // The source repeats every stretch cycles
        val want = (slot * steps / (slots * stretch)) % steps

        if (onset.value != want) {
            findings += "$label: slot $slot carries ${onset.value}, the law says $want"
        }
    }
}

/** A shown piece of a note under the window law: its whole and its part, in cycles, and its value. */
private data class Piece(val wholeBegin: Double, val wholeEnd: Double, val partBegin: Double, val partEnd: Double, val value: Int) {
    fun scaled(factor: Double, offset: Double): Piece =
        Piece(wholeBegin * factor + offset, wholeEnd * factor + offset, partBegin * factor + offset, partEnd * factor + offset, value)
}

/**
 * The window law of zoom: the notes `steps` steps stretched over `stretch` cycles show in output cycle [k] as
 * the window `[k + from, k + to)` mapped by `t -> k + (t - k - from) / (to - from)`, whole and part alike.
 */
private fun windowNotes(steps: Int, stretch: Double, from: Double, to: Double, k: Int): List<Piece> {
    val length = stretch / steps
    val windowBegin = k + from
    val windowEnd = k + to
    val d = to - from
    fun map(t: Double) = k + (t - k - from) / d

    return (floor(windowBegin / length).toInt()..floor((windowEnd - 1e-9) / length).toInt()).mapNotNull { j ->
        val begin = j * length
        val end = begin + length
        val partBegin = maxOf(begin, windowBegin)
        val partEnd = minOf(end, windowEnd)

        if (partEnd <= partBegin) null else Piece(map(begin), map(end), map(partBegin), map(partEnd), ((j % steps) + steps) % steps)
    }
}

/** The consumers on top of the window-law rows: suffix, consumer, the pieces it makes of one shown piece. */
private val windowConsumers = listOf<Triple<String, (SprudelPattern) -> SprudelPattern, (Piece) -> List<Piece>>>(
    Triple("", { p -> p }, { listOf(it) }),
    Triple(".press()", { p -> p.press() }, { piece -> piece.halves().filter { it.wholeBegin > piece.wholeBegin } }),
    // ply squeezes into each shown part (a piece of a note that crosses a bar line makes notes of its own)
    Triple(".ply(2)", { p -> p.ply(2) }, { it.partHalves() }),
)

/** The two halves of a piece's whole, each with what of the piece's part lies in it. */
private fun Piece.halves(): List<Piece> {
    val mid = (wholeBegin + wholeEnd) / 2

    return listOf(wholeBegin to mid, mid to wholeEnd).mapNotNull { (b, e) ->
        val pb = maxOf(b, partBegin)
        val pe = minOf(e, partEnd)

        if (pe <= pb) null else Piece(b, e, pb, pe, value)
    }
}

/** The two halves of a piece's part, each a note of its own. */
private fun Piece.partHalves(): List<Piece> {
    val mid = (partBegin + partEnd) / 2

    return listOf(Piece(partBegin, mid, partBegin, mid, value), Piece(mid, partEnd, mid, partEnd, value))
}

/** Checks the onsets of [pattern] in whole cycles -4 to 7 against the pieces whose part begins where their whole does. */
private fun checkWindowLaw(
    label: String,
    pattern: SprudelPattern,
    shown: (Int) -> List<Piece>,
    pieces: (Piece) -> List<Piece>,
    findings: MutableList<String>,
) {
    val law = (-4 until 8).flatMap { k -> shown(k).flatMap(pieces) }
        .filter { abs(it.partBegin - it.wholeBegin) < 1e-9 }
        .map { Expected(cycles = it.wholeBegin, value = it.value) }
        .sortedWith(compareBy({ it.cycles }, { it.value }))
    val found = (-4 until 8).flatMap { c ->
        pattern.queryArc(from = CycleTime(c * T), to = CycleTime((c + 1) * T)).partsInsideWholes()
            .filter { it.isOnset }
            .map { it.toOnset() }
    }.sortedWith(compareBy({ it.begin }, { it.value }))

    checkLaw(label = label, found = found, law = law, tolerance = 2.0, findings = findings)
}

/** The same notes in the same order, each start within one tick of the expected one (KLANG-00508). */
private infix fun List<Pair<Double, Int?>>.shouldStrikeLike(expected: List<Pair<Double, Int?>>) {
    map { it.second } shouldBe expected.map { it.second }
    zip(expected).filter { (found, meant) -> abs(found.first - meant.first) > 1.0 } shouldBe emptyList()
}

/** The slot (k / [n] of a cycle, counted from cycle 0) each onset lies in, sorted; an onset more than 2 ticks off it fails. */
private fun slotsOf(onsets: List<Onset>, n: Int): List<Int> = onsets.map { onset ->
    val slot = round(onset.begin * n / T)

    check(abs(onset.begin - slot * T / n) <= 2.0) { "an onset ${onset.begin - slot * T / n} ticks off slot $slot of $n" }
    slot.toInt()
}.sorted()
