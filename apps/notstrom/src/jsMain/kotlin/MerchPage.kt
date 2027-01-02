/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.viz.liveact.figurine.ActionFigure
import io.peekandpoke.kraft.components.NoProps
import io.peekandpoke.kraft.components.PureComponent
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.routing.Router.Companion.router
import io.peekandpoke.kraft.vdom.VDom
import io.peekandpoke.ultra.html.css
import io.peekandpoke.ultra.html.onClick
import kotlinx.browser.window
import kotlinx.html.FlowContent
import kotlinx.html.Tag
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.img
import kotlinx.html.title
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

@Suppress("FunctionName")
fun Tag.MerchPage() = comp {
    MerchPage(it)
}

/**
 * The merch page (`/merch`, [Nav.merch]): the band's action figures ([FIGURES]) and shirts ([SHIRTS]), each in a grid with
 * its name and a price label, and a small note that nothing is for sale yet. Pretend: no cart, nothing charged.
 *
 * A click on a shirt's picture opens its pictures over the page, one per cut: the next and the one before by the arrows
 * at its sides or the arrow keys, closed by Escape, by a click beside the picture or by the cross. A click on an action
 * figure opens the figure itself the same way, turning ([ActionFigure]); the arrows go to the next member's. The way back to
 * the start screen: "Back" at the top left, or Escape while nothing is open.
 */
class MerchPage(ctx: NoProps) : PureComponent(ctx) {

    /** The shirt whose pictures are open; null while none is. */
    private var open: Shirt? by value(null)

    /** Which of the open shirt's pictures is shown. */
    private var at: Int by value(0)

    /** The action figure that is open; null while none is. At most one of this and [open] is. */
    private var figure: Figure? by value(null)

    /** How much of the open figure has loaded, 0 to 1, and whether it could not be made. */
    private var loaded: Double by value(0.0)
    private var failed: Boolean by value(false)

    private val onKey: (Event) -> Unit = { event ->
        val key = (event as? KeyboardEvent)?.takeUnless { it.ctrlKey || it.metaKey || it.altKey }?.key

        if (open == null && figure == null) {
            // not a held key's repeat: the Escape that closed the pictures does not also leave the page
            if (key == "Escape" && !event.repeat) {
                back()
            }
        } else {
            when (key) {
                "Escape" -> close()
                "ArrowRight" -> step(by = 1)
                "ArrowLeft" -> step(by = -1)
                else -> Unit
            }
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

    private fun show(shirt: Shirt) {
        open = shirt
        at = 0
    }

    private fun show(figure: Figure) {
        loaded = 0.0
        failed = false
        this.figure = figure
    }

    private fun close() {
        open = null
        figure = null
    }

    private fun step(by: Int) {
        open?.let { shirt -> at = pictureStep(at = at, by = by, count = shirt.pictures.size) }
        figure?.let { shown ->
            figure = FIGURES[pictureStep(at = FIGURES.indexOf(shown), by = by, count = FIGURES.size)]
        }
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
                    put("max-width", "1100px")
                    put("margin", "0 auto")
                    put("padding", "72px 16px 64px 16px")
                    put("display", "flex")
                    put("flex-direction", "column")
                    put("align-items", "center")
                    put("text-align", "center")
                }

                leadLine("Merch")
                bodyText { +"The band as action figures, each on a base of their own. Click one to turn it." }

                grid {
                    for (each in FIGURES) {
                        product(picture = each.picture, name = each.name, words = each.words, price = FIGURE_PRICE) { show(each) }
                    }
                }

                gap()
                bodyText { +"Shirts with the band's shadows, as they fall on the wall behind the band." }

                grid {
                    for (shirt in SHIRTS) {
                        product(picture = shirt.thumbnail, name = shirt.name, words = null, price = SHIRT_PRICE) { show(shirt) }
                    }

                    marimba()
                }

                bodyText(color = "#6b7385") { +NOT_FOR_SALE }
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

            open?.let { gallery(it) }
            figure?.let { turning(it) }
        }
    }

    /** The room between the figures and the shirts. */
    private fun FlowContent.gap() {
        div {
            css {
                put("height", "56px")
            }
        }
    }

    /** What the shop shows ([products]), as many to a row as the window takes. */
    private fun FlowContent.grid(products: FlowContent.() -> Unit) {
        div {
            css {
                put("margin-top", "36px")
                put("width", "100%")
                put("display", "grid")
                put("grid-template-columns", "repeat(auto-fill, minmax(220px, 1fr))")
                put("gap", "28px 20px")
            }

            products()
        }
    }

    /** The Flying Marimba ([FlyingMarimba]): a picture, its name, its price, and that there is none. */
    private fun FlowContent.marimba() {
        div {
            css {
                put("display", "flex")
                put("flex-direction", "column")
                put("align-items", "center")
            }

            img(src = FlyingMarimba.PICTURE, alt = FlyingMarimba.PICTURE_SAYS) {
                css {
                    put("display", "block")
                    put("width", "100%")
                    put("aspect-ratio", "1200 / 1400")
                    put("object-fit", "cover")
                    put("border-radius", "6px")
                    put("background", "#1b2030")
                    put("opacity", "0.85")
                }
                attributes["loading"] = "lazy"
            }

            div {
                css {
                    put("margin-top", "10px")
                    put("font-size", "16px")
                    put("color", "#e8ecf4")
                }
                +FlyingMarimba.NAME
            }

            div {
                css {
                    put("margin-top", "2px")
                    put("font-size", "14px")
                    put("color", "#8a93a8")
                    put("font-variant-numeric", "tabular-nums")
                }
                +FlyingMarimba.PRICE
            }

            div {
                css {
                    put("margin-top", "6px")
                    put("padding", "2px 10px")
                    put("border", "1px solid $AMBER")
                    put("border-radius", "999px")
                    put("font-size", "12px")
                    put("letter-spacing", "0.12em")
                    put("text-transform", "uppercase")
                    put("color", AMBER)
                }
                +FlyingMarimba.STOCK
            }
        }
    }

    /** One thing in the shop: its [picture] (a button that opens it), its [name], the [words] under it if any, and the [price] label. */
    private fun FlowContent.product(picture: String, name: String, words: String?, price: String, onOpen: () -> Unit) {
        div {
            css {
                put("display", "flex")
                put("flex-direction", "column")
                put("align-items", "center")
            }

            button {
                css {
                    put("display", "block")
                    put("width", "100%")
                    put("padding", "0")
                    put("border", "0")
                    put("border-radius", "6px")
                    put("overflow", "hidden")
                    put("background", "#1b2030")
                    put("cursor", "zoom-in")
                }
                title = name
                attributes["aria-label"] = listOfNotNull(name, words, "open").joinToString(", ")
                onClick { onOpen() }

                img(src = picture, alt = listOfNotNull(name, words).joinToString(", ")) {
                    css {
                        put("display", "block")
                        put("width", "100%")
                        put("aspect-ratio", "1200 / 1400")
                        put("object-fit", "cover")
                    }
                    attributes["loading"] = "lazy"
                }
            }

            div {
                css {
                    put("margin-top", "10px")
                    put("font-size", "16px")
                    put("color", "#e8ecf4")
                }
                +name
            }

            words?.let {
                div {
                    css {
                        put("margin-top", "2px")
                        put("font-size", "14px")
                    }
                    +it
                }
            }

            div {
                css {
                    put("margin-top", "2px")
                    put("font-size", "14px")
                    put("color", "#8a93a8")
                    put("font-variant-numeric", "tabular-nums")
                }
                +price
            }
        }
    }

    /** [shirt]'s pictures over the page: the one shown, its caption, the arrows and the cross. */
    private fun FlowContent.gallery(shirt: Shirt) {
        val pictures = shirt.pictures
        val picture = pictures.getOrNull(at) ?: pictures.firstOrNull() ?: return

        overlay(what = if (pictures.size > 1) "picture" else null) {
            img(src = picture.src, alt = "${shirt.name}, ${picture.caption}") {
                css {
                    put("display", "block")
                    put("max-width", "min(92vw, 720px)")
                    put("max-height", "calc(100vh - 120px)")
                    put("aspect-ratio", "1200 / 1400")
                    put("border-radius", "6px")
                    put("cursor", "default")
                }
                onClick { event -> event.stopPropagation() }
            }

            caption(text = "${shirt.name}, ${picture.caption.lowercase()}", under = "${at + 1} of ${pictures.size}")
        }
    }

    /** [shown] over the page, turning: the figure itself ([ActionFigure]), what it is, the arrows to the others and the cross. */
    private fun FlowContent.turning(shown: Figure) {
        overlay(what = "figure") {
            div {
                css {
                    put("position", "relative")
                    put("width", "min(92vw, 900px)")
                    put("height", "calc(100vh - 150px)")
                    put("border-radius", "6px")
                    put("overflow", "hidden")
                    // the screens' own unit, for the bar
                    put("--u", "1px")
                }
                onClick { event -> event.stopPropagation() }

                ActionFigure(
                    player = shown.player,
                    score = SHOW_SCORE,
                    models = MODELS,
                    version = pageRelease(),
                    onFigures = { count, of -> loaded = count.toDouble() / of },
                    onFailed = { failed = true },
                )

                if (failed || loaded < 1.0) {
                    div {
                        css {
                            put("position", "absolute")
                            put("inset", "0")
                            put("display", "flex")
                            put("flex-direction", "column")
                            put("align-items", "center")
                            put("justify-content", "center")
                            put("pointer-events", "none")
                        }

                        if (failed) {
                            bodyText { +FIGURE_FAILED }
                        } else {
                            progressBar(share = loaded)
                        }
                    }
                }
            }

            caption(text = "${shown.name}. ${shown.words}, $FIGURE_PRICE", under = FIGURE_SAYS)
        }
    }

    /**
     * Over the page: [content], and round it the cross and, where there is more than one [what] ("picture"), the arrows to the
     * one before and the next. A click beside it all closes it.
     */
    private fun FlowContent.overlay(what: String?, content: FlowContent.() -> Unit) {
        div {
            css {
                put("position", "fixed")
                put("inset", "0")
                put("z-index", "30")
                put("background", "rgba(2, 3, 8, 0.92)")
                put("display", "flex")
                put("flex-direction", "column")
                put("align-items", "center")
                put("justify-content", "center")
                put("padding", "16px")
                put("box-sizing", "border-box")
            }
            onClick { close() }

            content()

            if (what != null) {
                arrow(left = true, what = what) { step(by = -1) }
                arrow(left = false, what = what) { step(by = 1) }
            }

            button {
                css {
                    put("position", "absolute")
                    put("top", "16px")
                    put("right", "16px")
                    put("width", "44px")
                    put("height", "44px")
                    put("padding", "0")
                    put("border", "0")
                    put("background", "transparent")
                    put("color", "#c8d0de")
                    put("font", "inherit")
                    put("font-size", "30px")
                    put("line-height", "1")
                    put("cursor", "pointer")
                }
                title = "Close"
                attributes["aria-label"] = "Close"
                onClick { event ->
                    event.stopPropagation()
                    close()
                }

                +"×"
            }
        }
    }

    /** The words below what is open: [text], and [under] it smaller. */
    private fun FlowContent.caption(text: String, under: String) {
        div {
            css {
                put("margin-top", "14px")
                put("font-size", "16px")
                put("color", "#e8ecf4")
                put("text-align", "center")
            }
            onClick { event -> event.stopPropagation() }

            +text
            div {
                css {
                    put("margin-top", "2px")
                    put("font-size", "14px")
                    put("color", "#8a93a8")
                }
                +under
            }
        }
    }

    /** A large quiet arrow at the overlay's edge: the [what] before (left) or the next (right). */
    private fun FlowContent.arrow(left: Boolean, what: String, onStep: () -> Unit) {
        button {
            css {
                put("position", "absolute")
                put("top", "50%")
                put(if (left) "left" else "right", "max(12px, 2vw)")
                put("transform", "translateY(-50%)")
                put("width", "60px")
                put("height", "60px")
                put("padding", "0 0 4px 0")
                put("border-radius", "50%")
                put("border", "1px solid rgba(107, 115, 133, 0.6)")
                put("background", "rgba(2, 3, 8, 0.35)")
                put("color", "#c8d0de")
                put("font", "inherit")
                put("font-size", "34px")
                put("line-height", "1")
                put("cursor", "pointer")
            }
            title = if (left) "The $what before" else "The next $what"
            attributes["aria-label"] = if (left) "The $what before" else "The next $what"
            onClick { event ->
                event.stopPropagation()
                onStep()
            }

            +(if (left) "‹" else "›")
        }
    }

    private companion object {
        /** Where the figures lie, beside the page (as the show's `NotstromApp.MODELS`). */
        const val MODELS = "liveact/notstrom/"
    }
}
