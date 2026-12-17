/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.files

import kotlinx.browser.window
import kotlinx.coroutines.await
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import kotlin.js.Promise

/**
 * The live act's files, fetched once a page and kept in memory (the maintainer, 2026-12-17: "The band's figures are
 * loaded multiple times. Before the benchmark, when the show start, when going to 'meet the band'... So can we keep
 * them in local memory once they are loaded and reuse them from there?"): [local] gives an address of the file's
 * bytes in this page's memory, to hand to a loader in the file's place. Every use still reads the bytes into shapes
 * of its own, so each may free its shapes when it ends, as before.
 *
 * What is kept is the browser's own promise of a file, so a fetch belongs to the page and not to whoever asked first:
 * one who leaves while it runs (the measuring run, skipped) does not stop it, and the next to ask waits for the same
 * one. A file that could not be fetched is not kept: the next to ask fetches it again.
 *
 * Kept for as long as the page lives, and never given back: one copy of each file asked for (the six figures and the
 * statue, some 4.5 MB), no more however often the show starts, as a page asks for one folder and one release only.
 */
object FetchedFiles {
    private val kept = mutableMapOf<String, Promise<String>>()

    /** An address in this page's memory of the file at [url]: fetched now, or as it was kept. It throws where it cannot be fetched. */
    suspend fun local(url: String): String {
        val asked = kept[url] ?: fetch(url).also { made ->
            kept[url] = made
            // a file that could not be fetched is not kept
            made.catch { kept.remove(url) }
        }

        return asked.await()
    }

    private fun fetch(url: String): Promise<String> = window.fetch(url)
        .then { answer ->
            if (!answer.ok) {
                error("The file '$url' could not be fetched: ${answer.status} ${answer.statusText}")
            }

            answer.blob()
        }
        .then { bytes -> URL.createObjectURL(bytes.unsafeCast<Blob>()) }
}
