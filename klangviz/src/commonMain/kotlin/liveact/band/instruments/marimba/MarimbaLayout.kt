/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import kotlin.math.min

/**
 * Where the bars of a marimba from [low] to [high] lie across it, at the figure's size [s] (KLANG-00487): the naturals
 * side by side, low notes at x > 0 (the player's left), each other note on the far row half a bar on from the natural
 * below it, the bars as wide as fits so many naturals ([width]). The three.js marimba (`Marimba`) builds its bars by
 * it, and the specs of the hands' plan (`planMarimba`) lay their marimbas out by it, so both stay alike.
 *
 * [low] and [high] are naturals (the marimba widens its range to whole naturals first).
 */
class MarimbaLayout(val low: Int, val high: Int, val s: Double) {

    /** The naturals from [low] to [high], low to high. */
    val naturals: List<Int> = (low..high).filter { isNatural(it) }

    /** How wide a bar is: at most [MOST_WIDTH], narrower where many naturals have to fit into [ROOM]. */
    val width: Double = min(MOST_WIDTH * s, ROOM * s / naturals.size)

    /** How far it is from the middle of the lowest natural to the middle of the highest. */
    val span: Double = width * (naturals.size - 1)

    /** Where the bar of [midi] (from [low] to [high]) lies among the naturals: a natural's place, or half a bar on. */
    fun index(midi: Int): Double = if (isNatural(midi)) {
        naturals.indexOf(midi).toDouble()
    } else {
        naturals.indexOf(midi - 1) + 0.5
    }

    /** Where across the marimba the middle of the bar of [midi] lies (from [low] to [high]; the low notes at x > 0). */
    fun x(midi: Int): Double = span / 2 - index(midi) * width

    /** The note [midi] on the bars: its own, or the same note as many octaves nearer as it takes where it lies beyond them. */
    fun fold(midi: Int): Int {
        var m = midi

        while (m < low) {
            m += 12
        }

        while (m > high) {
            m -= 12
        }

        return m
    }

    companion object {
        /** The widest a bar is, in metres at size 1. */
        const val MOST_WIDTH = 0.058

        /** The room the naturals have at most, in metres at size 1. */
        const val ROOM = 1.25

        /** Whether [midi] is a natural (a white key's note). */
        fun isNatural(midi: Int): Boolean = ((midi % 12) + 12) % 12 in NATURALS

        private val NATURALS = setOf(0, 2, 4, 5, 7, 9, 11)
    }
}
