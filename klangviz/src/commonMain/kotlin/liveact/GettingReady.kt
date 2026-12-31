/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

/**
 * How far the show has got ready before its first picture (KLANG-00580): [share] of all of it, 0 to 1, and the [part] that is
 * under way. [failed]: the band's figures could not be loaded, and there will be no show.
 */
data class Readiness(val share: Double, val part: Part, val failed: Boolean = false) {

    /**
     * What is made before the show, in the order in which it is done, but that the figures load while the stage is made. [weight]:
     * its share of the way, by about how long it takes on a slow machine (measured with the processor slowed six times).
     */
    enum class Part(val weight: Double) {
        /** The band's figures are fetched and read. */
        Figures(20.0),

        /** The stage, its surroundings and the lands behind the fence are made. */
        Stage(25.0),

        /** The band is dressed and takes its instruments. */
        Band(5.0),

        /** The graphics card makes its programs. */
        Shaders(30.0),

        /** Each land is drawn once, unseen. */
        Pictures(20.0),
    }

    companion object {
        /** Nothing is done yet. */
        val NONE = Readiness(share = 0.0, part = Part.entries.first())
    }
}

/**
 * Adds up what is done of each [Readiness.Part] and tells [tell] the whole ([Readiness]), which never goes back; told only
 * where it has moved by [STEP] or another part is under way, so a page is not drawn anew for nothing.
 */
class GettingReady(private val tell: (Readiness) -> Unit) {

    private val done = Readiness.Part.entries.associateWith { 0.0 }.toMutableMap()

    private var told: Readiness = Readiness.NONE

    /** [part] is done as far as [share], 0 to 1; less than it was before counts nothing. */
    fun done(part: Readiness.Part, share: Double = 1.0) {
        // (after a failure nothing goes on.) NaN-guard: a share of no number fails the comparison and counts nothing
        if (told.failed || !(share > done.getValue(part))) {
            return
        }

        done[part] = share.coerceAtMost(1.0)

        val now = Readiness(
            share = done.entries.sumOf { (of, way) -> of.weight * way } / WHOLE,
            part = done.entries.firstOrNull { it.value < 1.0 }?.key ?: Readiness.Part.entries.last(),
        )

        if (now.share - told.share >= STEP || now.part != told.part || done.values.all { it >= 1.0 }) {
            told = now
            tell(now)
        }
    }

    /** The show cannot get ready any more. */
    fun failed() {
        told = told.copy(failed = true)
        tell(told)
    }

    companion object {
        /** How far the whole must have moved to be told again. */
        const val STEP = 0.005

        private val WHOLE = Readiness.Part.entries.sumOf { it.weight }
    }
}
