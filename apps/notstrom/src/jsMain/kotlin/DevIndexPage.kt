/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset
import io.peekandpoke.klang.viz.liveact.lights.WorldLook
import io.peekandpoke.kraft.components.NoProps
import io.peekandpoke.kraft.components.PureComponent
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.vdom.VDom
import io.peekandpoke.ultra.html.css
import kotlinx.html.FlowContent
import kotlinx.html.Tag
import kotlinx.html.a
import kotlinx.html.div

@Suppress("FunctionName")
fun Tag.DevIndexPage() = comp {
    DevIndexPage(it)
}

/**
 * The index of the pages for working on the band (`/dev`, [Nav.devIndex]): every page under [Nav.DEV_BASE], the show
 * opened with the switches we use most (the drawer's controls, no speed test, each world of light from the first
 * frame), and every switch of the address this app passes on to the live act ([Switch], the app's own beside it). A
 * link that is a page of its own is named here, so a new dev page gets its line in [pages]. "Meet the Band" has a path
 * of its own ([Nav.band], `/band`), not a dev page, so it is not listed here (the demo page's `?meet` is not read here).
 */
class DevIndexPage(ctx: NoProps) : PureComponent(ctx) {

    override fun VDom.render() {
        div {
            css {
                put("position", "absolute")
                put("inset", "0")
                put("overflow-y", "auto")
                put("font-family", PAGE_FONTS)
                put("font-size", "14px")
                put("color", "#c8d0de")
                put("background", "#262a34")
                put("padding", "24px 16px 48px 16px")
                put("box-sizing", "border-box")
            }

            div {
                css {
                    put("max-width", "760px")
                    put("margin", "0 auto")
                }

                benchTitle("Dev")
                div {
                    css {
                        put("color", "#a8b0c0")
                        put("margin-bottom", "16px")
                    }
                    +"The pages for working on the band, and the show opened with its switches."
                }

                pages()
                show()
                switches()
            }
        }
    }

    private fun FlowContent.pages() {
        section("Pages")
        link(href = Nav.devHands.pattern, text = "The hands", note = "both hands from their bones, the shape on sliders")
        div {
            css {
                put("margin", "2px 0 8px 16px")
                put("color", "#8a93a8")
            }
            +"In a preset: "

            HandPreset.entries.forEachIndexed { i, preset ->
                if (i > 0) {
                    +" · "
                }

                a(href = "${Nav.DEV_BASE}/hands/${preset.name.lowercase()}") {
                    css {
                        put("color", "#9fc0ff")
                    }
                    +preset.label
                }
            }
        }
        link(
            href = Nav.devGuitarHand.pattern,
            text = "The guitar hand",
            note = "a neck and the left hand playing Der Schmetterling's melody",
        )
        link(href = Nav.devWalk.pattern, text = "The walk", note = "one member walking round, the feet held on the floor (KLANG-00500)")
    }

    private fun FlowContent.show() {
        section("The show")
        link(href = "/?$DEV", text = "The show with the drawer's controls", note = "?$DEV")
        link(href = "/?$DEV&$NO_TEST", text = "Without the speed test", note = "?$DEV&$NO_TEST")
        div {
            css {
                put("margin", "6px 0 8px 0")
            }
            +"A world of light from the start: "

            WorldLook.entries.filter { it != WorldLook.Off }.forEachIndexed { i, world ->
                if (i > 0) {
                    +" · "
                }

                // the opening too: else the show stands in the night until the song begins
                a(href = "/?$DEV&$NO_TEST&${Switch.World.key}=${world.word}&${Switch.Opening.key}=${world.word}") {
                    css {
                        put("color", "#9fc0ff")
                    }
                    +world.word
                }
            }
        }
    }

    private fun FlowContent.switches() {
        section("Every switch of the address")
        div {
            css {
                put("color", "#a8b0c0")
                put("margin-bottom", "6px")
            }
            +"Each is written after the question mark, several joined by &; what each does is in Switch.kt (klangviz). "
            +"Not here: the ones the app decides itself (t, nohud, nostrobe) and the demo page's own (meet, test)."
        }
        div {
            css {
                put("font-family", "ui-monospace, monospace")
                put("font-size", "12px")
                put("line-height", "1.7")
                put("color", "#c8d0de")
            }
            +(listOf(DEV, NO_TEST) + taken().map { it.key }).joinToString("  ")
        }
    }

    /** The live act's switches this app passes on: not the ones it decides itself, not the demo page's own. */
    private fun taken(): List<Switch> =
        Switch.entries.filter { it.key !in APP_SWITCHES && it != Switch.Meet && it != Switch.Test }

    private fun FlowContent.section(text: String) {
        div {
            css {
                put("margin", "22px 0 8px 0")
            }
            benchHeading(text)
        }
    }

    private fun FlowContent.link(href: String, text: String, note: String) {
        div {
            css {
                put("margin", "4px 0")
            }
            a(href = href) {
                css {
                    put("color", "#9fc0ff")
                    put("font-weight", "600")
                }
                +text
            }
            div {
                css {
                    put("display", "inline")
                    put("color", "#8a93a8")
                    put("margin-left", "8px")
                }
                +note
            }
        }
    }
}
