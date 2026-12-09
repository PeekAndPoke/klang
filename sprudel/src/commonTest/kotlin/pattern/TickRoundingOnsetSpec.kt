/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.sprudel.pattern

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.common.math.CycleTime
import io.peekandpoke.klang.sprudel.SprudelPattern
import io.peekandpoke.klang.sprudel.SprudelPattern.QueryContext
import io.peekandpoke.klang.sprudel.SprudelPatternEvent
import io.peekandpoke.klang.sprudel._bindPoly
import io.peekandpoke.klang.sprudel._bindSqueeze
import io.peekandpoke.klang.sprudel._fmap
import io.peekandpoke.klang.sprudel._squeezeJoin
import io.peekandpoke.klang.sprudel.lang.PatternMapperFn
import io.peekandpoke.klang.sprudel.lang.bite
import io.peekandpoke.klang.sprudel.lang.drop
import io.peekandpoke.klang.sprudel.lang.early
import io.peekandpoke.klang.sprudel.lang.euclid
import io.peekandpoke.klang.sprudel.lang.fast
import io.peekandpoke.klang.sprudel.lang.fastGap
import io.peekandpoke.klang.sprudel.lang.focus
import io.peekandpoke.klang.sprudel.lang.gain
import io.peekandpoke.klang.sprudel.lang.late
import io.peekandpoke.klang.sprudel.lang.ply
import io.peekandpoke.klang.sprudel.lang.rev
import io.peekandpoke.klang.sprudel.lang.segment
import io.peekandpoke.klang.sprudel.lang.seq
import io.peekandpoke.klang.sprudel.lang.sine
import io.peekandpoke.klang.sprudel.lang.slow
import io.peekandpoke.klang.sprudel.lang.squeeze
import io.peekandpoke.klang.sprudel.lang.stretchBy
import io.peekandpoke.klang.sprudel.lang.struct
import io.peekandpoke.klang.sprudel.lang.take
import io.peekandpoke.klang.sprudel.lang.tweak
import io.peekandpoke.klang.sprudel.lang.tweaks
import io.peekandpoke.klang.sprudel.lang.zoom
import io.peekandpoke.klang.sprudel.sampleAt
import kotlin.math.abs
import kotlin.math.floor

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

        // Every part of the tweaks row lies inside its whole. (Snap, then clip, and clip, then snap, give the same events
        // here and under a one-tick nudge; the nudge leaves slivers outside their whole either way: KLANG-00507)
        val tweaked = seq("0").tweak("x").slow(17.0).tweaks(mapOf<String, PatternMapperFn>("x" to { p -> p.ply(17) }))
        val outside = (0 until 17).flatMap { c -> tweaked.queryArc(c.toDouble(), c + 1.0) }
            .filter { it.part.begin < it.whole.begin || it.part.end > it.whole.end }

        if (outside.isNotEmpty()) {
            findings += "tweaks: ${outside.size} part(s) outside their whole, first ${outside.first().part} in ${outside.first().whole}"
        }

        // stretchBy(17): step 0 lasts 1 / 17 cycle (rounded); stretched by 17 it ends exactly on the next bar line
        val stretched = src.stretchBy(17.0).queryArc(0.0, 1.0).filter { it.isOnset && it.whole.begin == CycleTime.ZERO }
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
        val sample = sine.stretchBy(4.0).queryArc(from = CycleTime(T + 1.0), to = CycleTime(T + 2.0))
        val inverted = sample.filter { it.whole.end <= it.whole.begin || it.part.end <= it.part.begin }

        if (sample.isEmpty() || inverted.isNotEmpty()) {
            findings += "sine.stretchBy(4) sampled at T + 1: ${sample.size} events, ${inverted.size} end at or before their begin"
        }

        // The same on the bar line itself: the end would snap onto the begin and leave an empty event
        val onLine = sine.stretchBy(4.0).queryArc(from = CycleTime.ONE, to = CycleTime(T + 1.0))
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
                val gains = pattern.queryArc(c.toDouble(), c + 1.0).filter { it.isOnset }.sortedBy { it.part.begin }.map { it.data.gain }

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
        .filter { it.isOnset && it.whole.begin.ticks >= from && it.whole.begin.ticks < to }
        .map { it.toOnset() }

/** Every onset each whole-cycle query returns, unfiltered: what the scheduler would play. */
private fun everyOnsetCycleByCycle(pattern: SprudelPattern, cycles: Int): List<Onset> = (0 until cycles).flatMap { c ->
    pattern.queryArc(from = CycleTime(c * T), to = CycleTime((c + 1) * T))
        .filter { it.isOnset }
        .map { it.toOnset() }
}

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
        val events = pattern.queryArc(from = CycleTime(from), to = CycleTime(to))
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
