/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_engine

import io.peekandpoke.klang.audio_be.JsAudioBackend
import io.peekandpoke.klang.audio_bridge.AudioContext
import io.peekandpoke.klang.audio_bridge.AudioContextOptions
import io.peekandpoke.klang.common.logging.LogArea
import io.peekandpoke.klang.common.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.await
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.js.json
import kotlin.time.Duration.Companion.milliseconds

private val log = Logger(area = LogArea.Engine, source = "KlangPlayer")

/** How long [resolveBestSampleRate] waits for its context to close; one that never says so must not hold the start up. */
internal const val CLOSE_TIMEOUT_MS = 1_000

/**
 * Create a KlangPlayer for JS. Suspends until the audio backend has completed warmup.
 *
 * It runs at the options' sample rate as given: the caller asks [resolveBestSampleRate] for it, once. Asked again here,
 * it opened and closed one more audio output right before the real one (KLANG-00578).
 */
actual suspend fun klangPlayer(
    options: KlangPlayer.Options,
): KlangPlayer {
    log.info("Using sample rate ${options.sampleRate}")

    val player = KlangPlayer(
        options = options,
        backendFactory = { config -> JsAudioBackend(config) },
        fetcherDispatcher = Dispatchers.Default,
        backendDispatcher = Dispatchers.Default,
        callbackDispatcher = Dispatchers.Default,
    )

    player.backendReady.await()
    return player
}

/**
 * The sample rate the browser runs at when asked for [desired]: read from an AudioContext opened for it, which is closed
 * before this returns, or given up on after [CLOSE_TIMEOUT_MS], so the player's own does not open while this one still
 * holds the device (KLANG-00578).
 * [open] makes the context, the browser's own rate when asked for none; the specs pass their own.
 */
suspend fun resolveBestSampleRate(
    desired: Int,
    open: (rate: Int?) -> AudioContext = ::openAudioContext,
): Int {
    return try {
        // Try to create a context with the desired rate.
        // If the browser supports this and the hardware allows it, it will work.
        readRateAndClose(open(desired))
    } catch (e: CancellationException) {
        throw e
    } catch (e: dynamic) {
        log.warn("Could not create an AudioContext at $desired Hz, trying the browser's own rate", e)

        // Fallback: Create a default context and see what the browser prefers
        try {
            readRateAndClose(open(null))
        } catch (e2: CancellationException) {
            throw e2
        } catch (e2: dynamic) {
            log.warn("Could not create a default AudioContext either, taking 48000 Hz", e2)

            // Absolute fallback ... safe bet as most hardware run natively on 48000
            48000
        }
    }
}

private fun openAudioContext(rate: Int?): AudioContext = when (rate) {
    null -> AudioContext()
    else -> AudioContext(json("sampleRate" to rate).unsafeCast<AudioContextOptions>())
}

/** The rate is known even where the close fails or takes too long: that is only said in the log. */
private suspend fun readRateAndClose(ctx: AudioContext): Int {
    val rate = ctx.sampleRate.toInt()

    try {
        val closed = withTimeoutOrNull(CLOSE_TIMEOUT_MS.milliseconds) {
            ctx.close().await()
            true
        }

        if (closed == null) {
            log.warn("The AudioContext that read the sample rate did not close within $CLOSE_TIMEOUT_MS ms")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: dynamic) {
        log.warn("The AudioContext that read the sample rate did not close", e)
    }

    return rate
}
