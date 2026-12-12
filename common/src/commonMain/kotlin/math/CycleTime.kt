/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.common.math

import io.peekandpoke.klang.common.math.CycleTime.Companion.T
import io.peekandpoke.klang.common.math.CycleTime.Companion.ofCycles
import io.peekandpoke.klang.common.math.CycleTime.Companion.ofSubdivision
import kotlin.jvm.JvmInline
import kotlin.math.abs
import kotlin.math.floor

/**
 * Nearest-integer rounding for tick snapping. Uses native [floor] (half-up) rather than
 * `kotlin.math.round` (round-half-to-even), which on Kotlin/JS is hand-implemented with tie
 * branches and was a measurable hot path. `floor(x + 0.5)`:
 * - is faster (one add + native floor),
 * - rounds to nearest so exact subdivisions land right — e.g. `1.0/3.0` is `0.3333…` just *below*
 *   a true third, so plain `floor` would truncate `T/3` one tick low; `floor(x+0.5)` lands on `T/3`,
 * - never yields `-0.0` (floor of any value ≥ -0.5 is `+0.0`), keeping `== ZERO` checks robust.
 * Ties round half-up; musically irrelevant (the snapping itself is the fixed-point approximation).
 */
private fun roundTicks(x: Double): Double = floor(x + 0.5)

/**
 * Musical time, measured in **ticks** of a cycle, read on the tick grid.
 *
 * One cycle = [T] ticks. This replaces the former `Rational` on the timing hot path: with a single shared
 * resolution, `plus`/`minus`/`compareTo` become plain arithmetic, with **no gcd, no division**, which is where the
 * BigInt-backed `Rational` spent almost all of its time on Kotlin/JS.
 *
 * ### Doubles inside, ticks outside (the tick doubles experiment, exp/tick-doubles)
 * The value is stored as a plain [Double] that need not be a whole number of ticks: [scaleBy] and [divBy] do not
 * round, so a chain of compressions and stretches keeps its fraction of a tick instead of rounding at every step.
 * Everything that reads the value sees it rounded to the nearest tick:
 * - [ticks], [toCycles] and [toDouble] give the rounded value;
 * - [compareTo], [coerceAtLeast], [coerceAtMost] and the cycle helpers decide on the rounded value;
 * - [isSameTick] is equality on the rounded value.
 *
 * A value class cannot override `equals` (Kotlin 2.4 reserves it for value classes), so `==` on two [CycleTime]s
 * compares the raw doubles and can tell apart two values a fraction of a tick apart. Compare times with
 * [isSameTick], never with `==`. [CycleTimeSpan] has an `equals` on rounded ticks.
 *
 * Session length: IEEE-754 represents every integer up to 2^53 exactly, and 2^53 / [T] is about 40300 cycles:
 * 5.6 hours of playing at 2 cycles per second, 11.2 hours at 1 cycle per second. Past that a tick is no longer
 * exact. The fraction of a tick a value keeps shrinks as the value grows: near 2^52 ticks (about 20000 cycles) a
 * double holds no fraction at all. Rounding is applied where a value is first put on the tick grid ([ofCycles],
 * [ofSubdivision]) and wherever it is read.
 *
 * As a [JvmInline] value class this compiles to a bare `number` on JS (no boxing, unlike `Long`) and
 * a primitive `double` on JVM, so the abstraction is zero-cost on the hot path.
 *
 * ### Exactness envelope
 * `T = 2^10 * 3^3 * 5^2 * 7 * 11 * 13 * 17 * 19 = 223480857600` (KLANG-00506, times 17 * 19 in the tick doubles
 * experiment) represents exactly: dyadic subdivisions down to 1/1024, thirds, ninths and 1/27, fifths and 1/25,
 * sevenths, elevenths, thirteenths, 17ths, 19ths, and every product of these (1/6, 1/12, 1/18, 1/36, 1/45, 1/52,
 * 1/99, 1/105, 1/143, 1/323 ...). Other subdivisions (a prime of 23 or more, 7^2, 11^2, 13^2, 17^2, 19^2, 3^4, 5^3,
 * dyadic finer than 1/1024) are **read rounded to the nearest tick**, a fraction of a
 * microsecond at any tempo. Where a stretch would magnify that rounding, [snapToGrid] puts the result back on the
 * musical grid.
 */
@Suppress("MemberVisibilityCanBePrivate")
@JvmInline
value class CycleTime(private val raw: Double) : Comparable<CycleTime> {

    /** The value in whole ticks: the stored double rounded to the nearest tick. */
    val ticks: Double get() = roundTicks(raw)

    // --- Arithmetic on the stored doubles (no rounding) ---

    operator fun plus(other: CycleTime): CycleTime = CycleTime(raw + other.raw)
    operator fun minus(other: CycleTime): CycleTime = CycleTime(raw - other.raw)
    operator fun unaryMinus(): CycleTime = CycleTime(-raw)

    /** Scales by an integer factor. */
    operator fun times(n: Int): CycleTime = CycleTime(raw * n)

    // --- Comparisons on the rounded ticks ---

    override operator fun compareTo(other: CycleTime): Int = ticks.compareTo(other.ticks)

    /** Equality on the tick grid: true when both values round to the same tick. Use this, never `==`. */
    fun isSameTick(other: CycleTime): Boolean = ticks == other.ticks

    /** Scales by an arbitrary factor (tempo: fast/slow/zoom). Keeps the fraction of a tick. */
    fun scaleBy(factor: Double): CycleTime = CycleTime(raw * factor)

    /** Divides by an arbitrary factor. Keeps the fraction of a tick. */
    fun divBy(factor: Double): CycleTime = CycleTime(raw / factor)

    /** Dimensionless ratio of two durations (e.g. mapping outer time into an inner step). */
    fun ratioTo(other: CycleTime): Double = raw / other.raw

    /**
     * The grid line within [slack] ticks of this value, or this value itself when no line is that close.
     *
     * What it is for: a stretch by a factor f (slow, rev(n), a cut or a zoom under a cycle, a bind into a span longer
     * than a cycle) maps an inner time back out by multiplying it with f. A note meant for a bar line can then land a
     * few ticks before or after it, and every per-cycle structure after it (seq, `<...>`, ply, struct, euclid,
     * segment, a bind) puts it in the wrong cycle or the wrong step. The stretching sites therefore map an event back
     * and then call this with [stretchSlack] of their factor.
     *
     * The grid has [GRID_LINES] lines per cycle, [GRID] ticks apart. A place k / n with n not dividing [GRID_LINES]
     * is at least [GRID] / n ticks from every line, so it is never pulled onto one by mistake as long as
     * n < [GRID] / slack.
     *
     * Why explicit and not inside [scaleBy]/[divBy]: most scaling compresses (fast, a seq step, a squeeze) and needs
     * no snap; only the call that knows it stretches knows its factor and therefore the slack. A snap hidden in the
     * arithmetic would move values that were exact.
     *
     * A [slack] of 0 or less returns this value unchanged. From a slack of [GRID] / 2 on (a stretch by about 16.6
     * million or more) every value goes to its nearest line; harmless, as an end then moves by at most about 1e-4 cycle.
     */
    fun snapToGrid(slack: Double): CycleTime {
        if (slack <= 0.0) {
            return this
        }

        val line = floor(raw / GRID + 0.5) * GRID

        // NaN ticks fail the comparison and stay as they are
        return if (abs(raw - line) <= slack) CycleTime(line + 0.0) else this
    }

    // --- Min / max without boxing (value class through Comparable would box) ---

    fun coerceAtLeast(other: CycleTime): CycleTime = if (ticks >= other.ticks) this else other
    fun coerceAtMost(other: CycleTime): CycleTime = if (ticks <= other.ticks) this else other

    // --- Cycle-boundary helpers (the cycle is decided on the rounded ticks) ---

    /** The integer cycle index containing this time (floor of cycles). */
    fun cycleIndex(): Int = floor(ticks / T).toInt()

    /** Snaps down to the start of the containing cycle. */
    fun floorToCycle(): CycleTime = CycleTime(floor(ticks / T) * T)

    /** Snaps up to the next cycle boundary (or stays, if already on one). */
    fun ceilToCycle(): CycleTime {
        val cycles = ticks / T
        val f = floor(cycles)
        return CycleTime((if (cycles == f) f else f + 1.0) * T)
    }

    /** The position within the current cycle, in [0, 1) cycles (it keeps the fraction of a tick). */
    fun fracOfCycle(): CycleTime = CycleTime(raw - floor(ticks / T) * T)

    /** Modulo by a span (e.g. wrapping into a loop length). Result has the sign of [span]. */
    fun modCycles(span: CycleTime): CycleTime {
        val r = raw % span.raw
        val wrapped = if (roundTicks(r) < 0.0) r + span.raw else r

        // A remainder a fraction of a tick under the span reads as the span: it is the start of the next loop
        return CycleTime(if (roundTicks(wrapped) >= span.ticks && span.ticks > 0.0) wrapped - span.raw else wrapped)
    }

    // --- Conversions ---

    /** Position in cycles as a Double (for the audio bridge: startCycles / durationCycles), on the tick grid. */
    fun toCycles(): Double = ticks / T

    /** Alias of [toCycles], the position in cycles as a Double. */
    fun toDouble(): Double = ticks / T

    override fun toString(): String = "CycleTime(${ticks / T} cycles, $ticks ticks)"

    companion object {
        /**
         * Ticks per cycle: 2^10 * 3^3 * 5^2 * 7 * 11 * 13 * 17 * 19 (KLANG-00506, times 17 * 19 in the tick doubles
         * experiment). Highly composite: exact tuplets up to 19 and their products, dyadic down to 1/1024. Before
         * KLANG-00506 it was 110100480 (2^20 * 3 * 5 * 7), then 691891200 (without 17 and 19).
         */
        const val T: Double = 223480857600.0

        /**
         * Lines per cycle of the musical grid that [snapToGrid] snaps to: 6720 = 2^6 * 3 * 5 * 7, so every
         * subdivision down to 1/64, the triplets, quintuplets and septuplets and their products are lines.
         */
        const val GRID_LINES: Double = 6720.0

        /** Ticks between two grid lines: [T] / [GRID_LINES] = 33256080. */
        const val GRID: Double = T / GRID_LINES

        /**
         * The slack for [snapToGrid] after a stretch by [factor]: f + 1 ticks when the factor stretches (f > 1),
         * covering the f / 2 ticks of a magnified rounding with room to spare; 0, no snap, when it does not.
         */
        fun stretchSlack(factor: Double): Double = if (factor > 1.0) factor + 1.0 else 0.0

        val ZERO = CycleTime(0.0)
        val ONE = CycleTime(T)
        val HALF = CycleTime(T / 2.0)
        val QUARTER = CycleTime(T / 4.0)

        /** From a fractional cycle position (Double bridge). Rounds to the nearest tick. */
        fun ofCycles(cycles: Double): CycleTime = CycleTime(roundTicks(cycles * T))

        /** From a whole cycle index — exact. */
        fun ofCycleIndex(index: Int): CycleTime = CycleTime(index * T)

        /**
         * Position of step [i] of [n] equal subdivisions (i/n of a cycle). Exact when n divides [T] (see the
         * exactness envelope: 1/1024, 1/27, 1/25, 1/7, 1/11, 1/13 and their products), else rounded to the nearest
         * tick.
         */
        fun ofSubdivision(i: Int, n: Int): CycleTime = CycleTime(roundTicks(i.toDouble() * T / n))
    }
}
