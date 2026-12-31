/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_engine

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.audio_bridge.AudioContext
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlin.js.Promise
import kotlin.js.json

/** [resolveBestSampleRate] (KLANG-00578): one context, closed before the rate is handed on. */
class ResolveBestSampleRateSpec : StringSpec({

    fun context(rate: Int, close: () -> Promise<Unit>): AudioContext =
        json("sampleRate" to rate, "close" to close).unsafeCast<AudioContext>()

    "the rate is handed on only once the context has closed, and one context is opened" {
        val opened = mutableListOf<Int?>()
        var closeNow: () -> Unit = {}
        val closing = Promise<Unit> { resolve, _ -> closeNow = { resolve(Unit) } }

        val rate = async {
            resolveBestSampleRate(desired = 48000, open = { asked ->
                opened.add(asked)
                context(rate = 48000, close = { closing })
            })
        }

        delay(50)
        opened shouldContainExactly listOf(48000)
        rate.isCompleted shouldBe false

        closeNow()
        rate.await() shouldBe 48000
        opened shouldContainExactly listOf(48000)
    }

    "a context that never closes does not hold the start up" {
        val never = Promise<Unit> { _, _ -> }

        resolveBestSampleRate(desired = 48000, open = { context(rate = 44100, close = { never }) }) shouldBe 44100
    }

    "a close that fails keeps the rate, and opens no second context" {
        var opened = 0

        val rate = resolveBestSampleRate(desired = 48000, open = {
            opened++
            context(rate = 48000, close = { Promise.reject(IllegalStateException("no")) })
        })

        rate shouldBe 48000
        opened shouldBe 1
    }

    "a rate the browser refuses falls back to its own, then to 48000" {
        resolveBestSampleRate(desired = 96000, open = { asked ->
            if (asked != null) {
                throw IllegalStateException("not supported")
            }

            context(rate = 44100, close = { Promise.resolve(Unit) })
        }) shouldBe 44100

        resolveBestSampleRate(desired = 96000, open = { throw IllegalStateException("no audio") }) shouldBe 48000
    }
})
