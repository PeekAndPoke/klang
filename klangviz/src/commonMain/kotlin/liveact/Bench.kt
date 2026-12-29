/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.peekandpoke.klang.viz.liveact.stage.VistaLook
import kotlin.math.round

/** What a [Bench] step leaves out of the picture, to see what it costs: [word] names it in the table. */
enum class BenchCut(val word: String) {
    None("as it is"),
    HalfPixels("half pixels"),
    NoMirror("no mirror"),
    LowShadows("low shadows"),
    NoFog("no fog"),
    Least("all four"),
}

/** One step of a [Bench]: the land shown and what is left out. */
data class BenchStep(val vista: VistaLook, val cut: BenchCut)

/**
 * The measuring run (`?bench`, [Switch.Bench]): what a frame costs in each land, as it is and with one part of the
 * picture left out at a time ([BenchCut]), so the parts' costs can be told apart (the maintainer, 2026-12-17:
 * "Wherever we can save on performance"). The frame rate cannot say it: the screen caps it, and a frame a little
 * over the screen's time halves it.
 *
 * Each step is shown for [settle] ms first (programs compile, pictures are made anew), then every frame's cost is
 * taken for [measure] ms ([took]: the whole frame, until the card is done with it, [FrameCost]), and the mean is the
 * step's line; below it the processor's share (until the frame's work is handed to the card), so a floor no cut
 * moves can be told as the processor's or the card's. The live act asks each frame whether the step changed ([frame]) and turns the picture to [current].
 */
class Bench(
    lands: List<VistaLook>,
    private val settle: Double = SETTLE_MS,
    private val measure: Double = MEASURE_MS,
) {
    /** The steps, land by land, each land with every cut. */
    val steps: List<BenchStep> = lands.flatMap { land -> BenchCut.entries.map { BenchStep(vista = land, cut = it) } }

    private val means = ArrayList<Double>()
    private val cpuMeans = ArrayList<Double>()
    private var startedAt = Double.NaN
    private var measuring = false
    private var sum = 0.0
    private var cpuSum = 0.0
    private var count = 0

    /** The step shown now; null before the first frame and when all are done. */
    val current: BenchStep? get() = if (startedAt.isNaN()) null else steps.getOrNull(means.size)

    /** Whether every step is measured. */
    val done: Boolean get() = means.size >= steps.size

    /** A frame begins at [nowMs] on the page's clock: true where the step changed, so the picture turns to [current]. */
    fun frame(nowMs: Double): Boolean {
        // NaN-guard: no time moves nothing
        if (done || nowMs != nowMs) {
            return false
        }

        if (startedAt.isNaN()) {
            startedAt = nowMs

            return true
        }

        val since = nowMs - startedAt

        measuring = since >= settle

        if (since < settle + measure) {
            return false
        }

        // NaN-guard: a step in which no frame was measured has no mean, and shows as "-"
        means.add(if (count > 0) sum / count else Double.NaN)
        cpuMeans.add(if (count > 0) cpuSum / count else Double.NaN)
        sum = 0.0
        cpuSum = 0.0
        count = 0
        measuring = false
        startedAt = nowMs

        return true
    }

    /**
     * A frame took [ms] to the end, [cpu] ms of it until its work was handed to the card: counted while the step is
     * measured, not while it settles.
     */
    fun took(ms: Double, cpu: Double = 0.0) {
        // NaN-guard: a frame without a time is not counted
        if (!measuring || done || !ms.isFinite() || !cpu.isFinite()) {
            return
        }

        sum += ms
        cpuSum += cpu
        count++
    }

    /** Where the run stands, for the line at the top: "bench 3 of 42: peaks, no fog". */
    fun line(): String = current?.let { "bench ${means.size + 1} of ${steps.size}: ${it.vista.word}, ${it.cut.word}" } ?: "bench"

    /**
     * The table so far: a line for each land, a column for each cut, the frame's mean cost in ms; [head] above it
     * (the machine's pixels and the picture's qualities, which the costs depend on).
     */
    fun table(head: String): String {
        val cuts = BenchCut.entries
        val first = "land".padEnd(LAND_WIDE) + cuts.joinToString("") { it.word.padStart(CUT_WIDE) }
        val lines = steps.map { it.vista }.distinct().flatMap { land ->
            listOf(land.word to means, "  cpu" to cpuMeans).map { (name, from) ->
                name.padEnd(LAND_WIDE) + cuts.joinToString("") { cut ->
                    val mean = from.getOrNull(steps.indexOf(BenchStep(vista = land, cut = cut)))

                    (if (mean != null && mean.isFinite()) oneDecimal(mean) else "-").padStart(CUT_WIDE)
                }
            }
        }

        return (listOf(head, "ms a frame, to the end; below each land the processor's share", first) + lines).joinToString("\n")
    }

    /** [x] with one decimal, the same on every platform. */
    private fun oneDecimal(x: Double): String {
        val tenths = round(x * 10).toInt()

        return "${tenths / 10}.${tenths % 10}"
    }

    companion object {
        const val SETTLE_MS = 2000.0
        const val MEASURE_MS = 2500.0
        private const val LAND_WIDE = 8
        private const val CUT_WIDE = 13

        /**
         * The lands `?bench=` asks for ([text]): the one named (`?bench=peaks`), else the closed wall and every land.
         */
        fun lands(text: String?): List<VistaLook> {
            val all = VistaLook.entries.filter { it != VistaLook.Tour }

            return all.filter { it == VistaLook.named(text) }.ifEmpty { all }
        }
    }
}
