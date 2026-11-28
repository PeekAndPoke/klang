/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.ultra.html.css
import io.peekandpoke.ultra.html.onClick
import io.peekandpoke.ultra.html.onInput
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.input
import kotlinx.html.label
import org.w3c.dom.HTMLInputElement
import kotlin.math.roundToInt

// The quiet controls of the pages for working on the band (/dev/..., Nav): a panel at the left with headings, rows of
// small buttons and sliders, and the page's title.

/** The panel at the left, over the picture, scrolling where it is long. */
fun FlowContent.benchPanel(content: FlowContent.() -> Unit) {
    div {
        css {
            put("position", "absolute")
            put("top", "0")
            put("left", "0")
            put("bottom", "0")
            put("width", "300px")
            put("max-width", "80vw")
            put("overflow-y", "auto")
            put("padding", "16px 18px 24px 18px")
            put("box-sizing", "border-box")
            put("background", "rgba(2, 3, 8, 0.72)")
            put("font-size", "13px")
            put("z-index", "15")
        }

        content()
    }
}

/** The page's title at the top of the panel. */
fun FlowContent.benchTitle(text: String) {
    div {
        css {
            put("font-size", "18px")
            put("font-weight", "700")
            put("letter-spacing", "0.12em")
            put("color", "#e8ecf4")
            put("margin-bottom", "12px")
        }
        +text.uppercase()
    }
}

/** A small heading in the panel. */
fun FlowContent.benchHeading(text: String) {
    div {
        css {
            put("margin", "14px 0 6px 0")
            put("font-size", "11px")
            put("letter-spacing", "0.14em")
            put("color", "#8a93a8")
        }
        +text.uppercase()
    }
}

/** Things side by side, wrapping. */
fun FlowContent.benchRow(content: FlowContent.() -> Unit) {
    div {
        css {
            put("display", "flex")
            put("flex-wrap", "wrap")
            put("gap", "6px")
            put("margin-bottom", "8px")
        }

        content()
    }
}

/** A small button: [marked] where it is the choice made, [dimmed] where it does nothing now. */
fun FlowContent.benchChip(text: String, marked: Boolean, dimmed: Boolean, onClick: () -> Unit) {
    button {
        css {
            put("padding", "5px 10px")
            put("font", "inherit")
            put("font-size", "12px")
            put("border-radius", "5px")
            put("cursor", "pointer")
            put("color", if (marked) "#020308" else "#e8ecf4")
            put("background", if (marked) "#e8ecf4" else "transparent")
            put("border", "1px solid #6b7385")
            put("opacity", if (dimmed) "0.45" else "1")
        }
        onClick { onClick() }

        +text
    }
}

/**
 * A slider for one number, from [min] to [max] in steps of [step], with its value beside it ([digits] after the
 * point); [onChange] gets the new value as it is dragged.
 */
fun FlowContent.benchSlider(
    label: String,
    value: Double,
    min: Double,
    max: Double,
    step: Double,
    digits: Int,
    onChange: (Double) -> Unit,
) {
    val steps = ((max - min) / step).roundToInt()

    label {
        css {
            put("display", "flex")
            put("align-items", "center")
            put("gap", "8px")
            put("margin", "2px 0")
        }

        div {
            css {
                put("width", "76px")
                put("color", "#a8b0c0")
            }
            +label
        }

        input(type = InputType.range) {
            attributes["min"] = "0"
            attributes["max"] = "$steps"
            attributes["step"] = "1"
            this.value = "${((value - min) / step).roundToInt()}"
            css {
                put("flex", "1")
                put("min-width", "0")
            }
            onInput { event ->
                val at = (event.target as? HTMLInputElement)?.value?.toIntOrNull()

                if (at != null) {
                    onChange(min + at * step)
                }
            }
        }

        div {
            css {
                put("width", "44px")
                put("text-align", "right")
                put("font-variant-numeric", "tabular-nums")
            }
            +value.asFixed(digits)
        }
    }
}

/** [this] with [digits] after the point (half away from zero), as the panel shows it. */
fun Double.asFixed(digits: Int): String = asDynamic().toFixed(digits) as String
