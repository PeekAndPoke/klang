/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.common.logging.BrowserConsoleListener
import io.peekandpoke.klang.common.logging.KlangLog
import io.peekandpoke.klang.common.logging.LogLevel
import io.peekandpoke.kraft.addons.browserdetect.browserDetect
import io.peekandpoke.kraft.addons.registry.addons
import io.peekandpoke.kraft.addons.threejs.threeJs
import io.peekandpoke.kraft.kraftApp
import io.peekandpoke.kraft.routing.RouterComponent
import io.peekandpoke.kraft.vdom.preact.PreactVDomEngine
import kotlinx.browser.document

// Notstrom's page: the band's app alone (NotstromApp), and its pages for working on the band (Nav, by path). The
// address's switches (`?seed=7&nostrobe`) are the live act's: see Switch in klangviz for the list of them all. Its line
// of text at the top shows only with `?dev`.

private val kraft = kraftApp {
    addons {
        threeJs()
        browserDetect()
    }

    routing {
        usePathStrategy()
        mountNav()
    }
}

fun main() {
    // the engine's messages, its audio output's stutter among them (KLANG-00578), to the browser's console
    BrowserConsoleListener.least = LogLevel.Info
    KlangLog.addListener(BrowserConsoleListener)

    // the mark measures the band's font at its first drawing: the app comes once the font is there
    whenNameFontReady {
        kraft.mount(selector = "#app", engine = PreactVDomEngine()) {
            RouterComponent()
        }

        // the page's own "Loading" line, shown while this script came: the app is there now
        document.getElementById("loading")?.remove()
    }
}
