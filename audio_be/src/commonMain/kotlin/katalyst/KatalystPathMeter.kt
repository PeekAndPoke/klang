/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.katalyst

import io.peekandpoke.klang.audio_be.StereoBuffer
import io.peekandpoke.klang.audio_be.utils.flushState
import io.peekandpoke.klang.audio_be.utils.timeConstantCoeff

/**
 * What `Kat.level()` reads (`KatalystKnobDsl.Level`, KLANG-00497, the maintainer's redesign of 2026-11-29): the
 * loudness of what ENTERS one path of a chain. One meter per path, built with it (`KatalystChainBuilder`): the top
 * chain, each `parallel` / `superimpose` / `plus` branch, each region body. Every `level` knob compiled in that path takes a
 * follower here ([addFollower]); a path without one gets no meter, so it scans nothing.
 *
 * **Per block**, before the path's stages run and before its knobs tick (`KatalystChain.process`), the chain hands the
 * meter its input ([measure]): the block's PEAK over both sides, the larger one, so a full-scale sine reads 1. A branch's
 * input is its copy of the bus at the split and a region body's the converted bus: both are there before the path
 * runs, so a knob reads its own block's input, no delay. Then each `level` instruction reads its follower's next value
 * ([follow], as the knob program runs: running twice gives the same) and the program's tick stores it ([commit]): one
 * step per block the path processes.
 *
 * **The follower is the engine's one smoother law** (`timeConstantCoeff`, `utils/time_constant.kt`: the compressor, the
 * ducker, the envelope de-click): `y += c * (peak - y)` once per block, `c = 1 - exp(-blockFrames / (t * fs))`, with `t`
 * the attack while the peak is above `y`, else the release. That is the value a per-sample one-pole of time constant
 * `t` reaches at the block's end for a block held at the peak, so the times hold at any block size and rate: `t` covers
 * 63 percent of a step. A `t` not above 0 (0, negative, NaN) follows at once, `+Inf` never moves.
 *
 * **NaN-guards**: the peak scan compares, so a NaN sample is passed over; a step whose result is not finite (an
 * infinite bus, a NaN time's coefficient) keeps the value it had, so nothing latches. [reset] puts every follower and
 * the peak at 0: a chain's first block, a reset, a cylinder's next life and a swap's arriving chain start from silence
 * and rise with their attack. A step's result is flushed (`flushState`), so a follower that has fallen through the
 * normal range after a long silence reads exactly 0, never a subnormal. Allocation-free after the build; [measure],
 * [follow] and [commit] take and return no double.
 */
internal class KatalystPathMeter(
    /**
     * The path's knob ticks a second, `sampleRate / blockFrames` of the knobs' clock (the cylinder's, also inside a
     * region): the rate a follower steps at. Fixed at build, so no double crosses a call per block (V8).
     */
    private val blocksPerSecond: Double,
) {

    /** The followers' values, one per `level` instruction of the path, and the block's peak in the last slot. */
    private var values = DoubleArray(1)

    /** How many `level` instructions took a follower here. */
    var followers: Int = 0
        private set

    /** True when a `level` knob in the path reads this meter: the chain then measures its input every block. */
    val inUse: Boolean get() = followers > 0

    /** Build time: a follower for one `level` instruction, its index into [follow] and [commit]. */
    fun addFollower(): Int {
        val index = followers

        followers++
        values = DoubleArray(followers + 1)

        return index
    }

    /** The block's peak over both sides of [bus] (the path's input), the larger side; a NaN sample is passed over. */
    fun measure(bus: StereoBuffer, frames: Int) {
        val l = bus.left
        val r = bus.right
        var peak = 0.0

        for (i in 0 until frames) {
            val a = l[i]
            val b = r[i]

            if (a > peak) {
                peak = a
            } else if (-a > peak) {
                peak = -a
            }

            if (b > peak) {
                peak = b
            } else if (-b > peak) {
                peak = -b
            }
        }

        values[followers] = peak
    }

    /**
     * Follower [index]'s value after this block's step towards the block's peak, into [registers]`[outIndex]`, the
     * follower itself untouched (a run, see [commit]): the attack [registers]`[attackReg]` while the peak is above it,
     * else the release [registers]`[releaseReg]`, each a time in seconds, at [blocksPerSecond] steps a second (the class
     * KDoc's law). Indices and the knob program's registers, so no double crosses the call (V8).
     */
    fun follow(index: Int, registers: DoubleArray, attackReg: Int, releaseReg: Int, outIndex: Int) {
        val v = values
        val y = v[index]
        val peak = v[followers]
        val t = if (peak > y) registers[attackReg] else registers[releaseReg]
        // `t` not above 0 (0, negative, NaN) follows at once; the shared law takes the rest, +Inf giving 0.
        val c = if (t > 0.0) timeConstantCoeff(timeSeconds = t, sampleRate = blocksPerSecond) else 1.0
        val next = y + c * (peak - y)

        // NaN-guard: a finite `x - x` is 0, a non-finite one NaN. A non-finite step keeps the value it had; a finite
        // one is flushed, so a long silence ends on an exact 0 rather than a subnormal.
        if (next - next == 0.0) {
            registers[outIndex] = next.flushState()
        } else {
            registers[outIndex] = y
        }
    }

    /** The program's tick: follower [index] takes the value [follow] left in [registers]`[outIndex]`, one step a block. */
    fun commit(index: Int, registers: DoubleArray, outIndex: Int) {
        values[index] = registers[outIndex]
    }

    /** Test seam: follower [index]'s value as it stands. */
    fun value(index: Int): Double = values[index]

    /** Every follower and the peak back to 0 (the class KDoc). */
    fun reset() {
        values.fill(0.0)
    }
}
