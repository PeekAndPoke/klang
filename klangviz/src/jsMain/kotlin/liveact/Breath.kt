/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import kotlinx.browser.window
import kotlinx.coroutines.awaitAnimationFrame

/**
 * Lets the page breathe while the show gets ready: long work is cut into pieces, and [piece] is called between them. It waits
 * for the next frame once [MOST_MS] were worked on end, so the browser draws the progress and answers.
 */
internal class Breath {
    private var since = window.performance.now()

    /** A piece is done: goes on at once, or in the next frame. */
    suspend fun piece() {
        if (window.performance.now() - since >= MOST_MS) {
            frame()
        }
    }

    /** Waits for the next frame. */
    suspend fun frame() {
        window.awaitAnimationFrame()
        since = window.performance.now()
    }

    companion object {
        /** How long is worked on end, in milliseconds. */
        const val MOST_MS = 12.0
    }
}
