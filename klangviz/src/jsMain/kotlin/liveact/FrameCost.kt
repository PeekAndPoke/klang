/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import kotlinx.browser.window
import kotlin.js.Promise

/**
 * What a frame costs, besides how many come a second: to see how much room is left under 60 fps, where the frame
 * rate alone says only that the frame was done in time (the maintainer, 2026-12-13).
 *
 * - `cpu`: from the start of the live act's frame until the frame's work is handed over, the draw calls three.js makes
 *   after it included (a microtask runs when the browser's frame callback has returned).
 * - `gpu`: what the card took, by its own clock (`EXT_disjoint_timer_query_webgl2`), from one frame's start to the
 *   next: all that was drawn between, the mirror's picture too. Only where asked ([LiveAct.Props.cardClock]), and not
 *   every browser offers the clock; then no gpu.
 *
 * - the whole frame, to its end ([whole], the measuring run's, [Bench]): the cpu's time and the wait until the card
 *   has drawn it all, forced by reading one pixel back. It holds every frame up, so only where asked; but it is the
 *   one number that is true on every card and not capped by the screen.
 *
 * Cpu and gpu are the mean of the frames since [read] last, in milliseconds; NaN where none was measured.
 */
internal class FrameCost(private val gl: dynamic, cardClock: Boolean, private val whole: ((whole: Double, cpu: Double) -> Unit)? = null) {

    // only where asked: the card's clock was suspected of slowing Apple's cards ([LiveAct.Props.cardClock])
    private val clock: dynamic = if (cardClock) gl.getExtension("EXT_disjoint_timer_query_webgl2") else null

    /** The queries asked and not read yet, oldest first: the card answers a frame or a few later. */
    private val waiting = ArrayDeque<dynamic>()
    private var running: dynamic = null

    private val pixel: dynamic = js("new Uint8Array(4)")

    private var cpuSum = 0.0
    private var cpuCount = 0
    private var gpuSum = 0.0
    private var gpuCount = 0

    /** Whether the card's clock is there: without it, only the cpu is measured. */
    val hasGpu: Boolean get() = clock != null

    /** The live act's frame begins: the cpu's watch starts, and the card's clock closes the last frame and starts. */
    fun begin() {
        val started = window.performance.now()

        Promise.resolve(Unit).then {
            val cpu = window.performance.now() - started

            cpuSum += cpu
            cpuCount++

            whole?.let { tell ->
                // one pixel read back: the call returns only when the card has drawn all that was handed over
                gl.readPixels(0, 0, 1, 1, gl.RGBA, gl.UNSIGNED_BYTE, pixel)
                tell(window.performance.now() - started, cpu)
            }
        }

        if (clock == null) {
            return
        }

        collect()

        if (running != null) {
            gl.endQuery(clock.TIME_ELAPSED_EXT)
            waiting.addLast(running)
        }

        // a few unanswered at most: a card that never answers fills no list
        if (waiting.size > MAX_WAITING) {
            gl.deleteQuery(waiting.removeFirst())
        }

        val query = gl.createQuery()

        gl.beginQuery(clock.TIME_ELAPSED_EXT, query)
        running = query
    }

    /** The means since the last reading, in ms (NaN where none), and the sums start anew. */
    fun read(): Pair<Double, Double> {
        val cpu = if (cpuCount > 0) cpuSum / cpuCount else Double.NaN
        val gpu = if (gpuCount > 0) gpuSum / gpuCount else Double.NaN

        cpuSum = 0.0
        cpuCount = 0
        gpuSum = 0.0
        gpuCount = 0

        return cpu to gpu
    }

    /** Frames the live act did not count (a hidden page, a pause): the sums start anew, as the frame rate's do. */
    fun forget() {
        read()
    }

    /** The queries left running or waiting are given back, with the live act. */
    fun dispose() {
        if (clock == null) {
            return
        }

        if (running != null) {
            gl.endQuery(clock.TIME_ELAPSED_EXT)
            gl.deleteQuery(running)
        }
        running = null

        while (waiting.isNotEmpty()) {
            gl.deleteQuery(waiting.removeFirst())
        }
    }

    /** The answers the card has given, oldest first; a time the card spoilt (the clock jumped) is left out. */
    private fun collect() {
        while (waiting.isNotEmpty()) {
            val query = waiting.first()

            if (gl.getQueryParameter(query, gl.QUERY_RESULT_AVAILABLE) != true) {
                return
            }

            waiting.removeFirst()

            val spoilt = gl.getParameter(clock.GPU_DISJOINT_EXT) == true
            val ns = (gl.getQueryParameter(query, gl.QUERY_RESULT) as Number).toDouble()

            gl.deleteQuery(query)

            if (!spoilt) {
                gpuSum += ns / 1e6
                gpuCount++
            }
        }
    }

    private companion object {
        const val MAX_WAITING = 8
    }
}

/**
 * What a frame cost in words, as the show's drawer and the live act's line at the top show it: "cpu 3.1 ms, gpu 9.8 ms"
 * ([FrameCost], [Picture.cost]).
 */
fun frameCostWords(cpuMs: Double, gpuMs: Double): String {
    // NaN-guard: what was not measured shows as "-", and no gpu at all where the card has no clock
    val cpu = if (cpuMs.isFinite()) "cpu ${cpuMs.toFixed(1)} ms" else "cpu - ms"

    return if (gpuMs.isFinite()) "$cpu, gpu ${gpuMs.toFixed(1)} ms" else cpu
}
