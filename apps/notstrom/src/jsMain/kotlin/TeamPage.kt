/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.kraft.components.NoProps
import io.peekandpoke.kraft.components.PureComponent
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.routing.Router.Companion.router
import io.peekandpoke.kraft.vdom.VDom
import io.peekandpoke.ultra.html.css
import kotlinx.browser.window
import kotlinx.html.FlowContent
import kotlinx.html.Tag
import kotlinx.html.div
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

@Suppress("FunctionName")
fun Tag.TeamPage() = comp {
    TeamPage(it)
}

/**
 * The team's page (`/meet-the-team`, [Nav.team]; the maintainer, 2026-12-17: "Three cards in a row, no border around
 * the cards"): the people behind the band ([TEAM]), three cards to a row, each a shadow for a picture, a name, a role
 * and a line. An open position's shadow is only an outline: nobody stands there yet. The way back to the start
 * screen: "Back" at the top left, or Escape.
 */
class TeamPage(ctx: NoProps) : PureComponent(ctx) {

    private val onKey: (Event) -> Unit = { event ->
        val key = (event as? KeyboardEvent)?.takeUnless { it.ctrlKey || it.metaKey || it.altKey }?.key

        if (key == "Escape" && !event.repeat) {
            back()
        }
    }

    init {
        lifecycle {
            onMount {
                window.addEventListener("keydown", onKey)
            }

            onUnmount {
                window.removeEventListener("keydown", onKey)
            }
        }
    }

    private fun back() {
        router.navToUri(Nav.start().withQueryParams(router.current().matchedRoute.queryParams))
    }

    override fun VDom.render() {
        div {
            css {
                put("position", "absolute")
                put("inset", "0")
                put("overflow-y", "auto")
                put("font-family", PAGE_FONTS)
                put("background", "#020308")
                put("color", "#c8d0de")
            }

            div {
                css {
                    put("max-width", "1000px")
                    put("margin", "0 auto")
                    put("padding", "72px 16px 64px 16px")
                    put("display", "flex")
                    put("flex-direction", "column")
                    put("align-items", "center")
                    put("text-align", "center")
                }

                leadLine(JOIN_THE_BAND)
                bodyText { +TEAM_SAYS }

                div {
                    css {
                        put("margin-top", "44px")
                        put("width", "100%")
                        put("display", "grid")
                        // three to a row; fewer where the window is narrow
                        put("grid-template-columns", "repeat(auto-fit, minmax(min(100%, 260px), 1fr))")
                        put("gap", "48px 28px")
                    }

                    for (member in TEAM) {
                        card(member)
                    }
                }
            }

            div {
                css {
                    put("position", "fixed")
                    put("top", "16px")
                    put("left", "16px")
                    put("z-index", "20")
                }

                plainButton(text = "Back", primary = false) { back() }
            }
        }
    }

    /** One card, without a border: the shadow, the name, the role, the line. */
    private fun FlowContent.card(member: TeamMember) {
        div {
            css {
                put("display", "flex")
                put("flex-direction", "column")
                put("align-items", "center")
            }

            shadow(open = member.open)

            div {
                css {
                    put("margin-top", "16px")
                    put("font-size", "18px")
                    put("color", "#e8ecf4")
                }
                +member.name
            }

            div {
                css {
                    put("margin-top", "6px")
                    put("font-size", "12px")
                    put("letter-spacing", "0.12em")
                    put("text-transform", "uppercase")
                    put("color", if (member.open) "#6b7385" else AMBER)
                }
                +member.role
            }

            div {
                css {
                    put("margin-top", "10px")
                    put("max-width", "260px")
                    put("font-size", "14px")
                    put("line-height", "1.5")
                    put("color", "#8a93a8")
                }
                +member.says
            }
        }
    }

    /**
     * A card's picture: a shadow on a lit wall, head and shoulders, as the band's fall behind it; with two eyes where
     * somebody is there, and only an outline where the place is [open].
     */
    private fun FlowContent.shadow(open: Boolean) {
        val ink = if (open) "transparent" else "#05060c"
        val line = if (open) "1px dashed rgba(138, 147, 168, 0.55)" else "0"

        div {
            css {
                put("position", "relative")
                put("width", "148px")
                put("height", "148px")
                put("border-radius", "50%")
                put("overflow", "hidden")
                put("background", if (open) "#0b0e18" else "radial-gradient(circle at 50% 38%, #39415a 0%, #1b2030 62%, #10131f 100%)")
            }

            // the head
            div {
                css {
                    put("position", "absolute")
                    put("left", "50%")
                    put("top", "26px")
                    put("width", "46px")
                    put("height", "56px")
                    put("margin-left", "-23px")
                    put("border-radius", "50%")
                    put("box-sizing", "border-box")
                    put("background", ink)
                    put("border", line)
                    put("filter", if (open) "none" else "blur(1.2px)")
                }
            }

            // the shoulders
            div {
                css {
                    put("position", "absolute")
                    put("left", "50%")
                    put("top", "90px")
                    put("width", "112px")
                    put("height", "120px")
                    put("margin-left", "-56px")
                    put("border-radius", "50% 50% 0 0 / 38% 38% 0 0")
                    put("box-sizing", "border-box")
                    put("background", ink)
                    put("border", line)
                    put("filter", if (open) "none" else "blur(1.6px)")
                }
            }

            if (!open) {
                for (side in listOf(-1, 1)) {
                    div {
                        css {
                            put("position", "absolute")
                            put("left", "calc(50% + ${side * 9 - 3}px)")
                            put("top", "50px")
                            put("width", "6px")
                            put("height", "3px")
                            put("border-radius", "50%")
                            put("background", AMBER)
                            put("box-shadow", "0 0 6px 1px rgba(227, 160, 103, 0.7)")
                        }
                    }
                }
            }
        }
    }
}
