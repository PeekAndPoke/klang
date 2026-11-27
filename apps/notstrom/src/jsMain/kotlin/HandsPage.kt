/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.viz.liveact.band.hand.Digit
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset
import io.peekandpoke.klang.viz.liveact.band.hand.HandShape
import io.peekandpoke.klang.viz.liveact.hands.HandsBench
import io.peekandpoke.kraft.components.Component
import io.peekandpoke.kraft.components.Ctx
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.routing.Router.Companion.router
import io.peekandpoke.kraft.vdom.VDom
import io.peekandpoke.ultra.html.css
import io.peekandpoke.ultra.html.onClick
import io.peekandpoke.ultra.html.onInput
import kotlinx.browser.window
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.Tag
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.input
import kotlinx.html.label
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent
import kotlin.math.roundToInt

@Suppress("FunctionName")
fun Tag.HandsPage(preset: HandPreset?) = comp(HandsPage.Props(preset = preset)) {
    HandsPage(it)
}

/**
 * The hands' page (`/dev/hands`, [Nav.devHands], KLANG-00495): both hands drawn from their bones alone ([HandsBench]), to judge the
 * bones, the joints' limits and the presets by eye before a hand goes into the band. No sound, no test.
 *
 * At the left a panel: which hand the sliders shape (the right, the left or both), whether the left hand mirrors the
 * right one (at first it does), whether the joints' frames are shown, a button for each preset ([HandPreset]), and a
 * slider for each number of the shape ([HandShape]): the thumb's opposition and flex, each finger's curl, hook and
 * spread, the hand's cup and grip, and the last joints' ratio. The camera turns with a drag and comes nearer with the
 * wheel. The way back to the show: a quiet "Back" at the top right, or the Escape key ([back]).
 *
 * [Props.preset]: the preset both hands start in (the path's `/dev/hands/fist`), else the relaxed one.
 */
class HandsPage(ctx: Ctx<Props>) : Component<HandsPage.Props>(ctx) {

    data class Props(val preset: HandPreset?)

    /** Which hand the sliders and the presets shape. */
    private enum class Editing(val label: String) {
        Right("Right"),
        Left("Left"),
        Both("Both"),
    }

    private val start: HandShape = (props.preset ?: HandPreset.Relaxed).shape

    private var right: HandShape by value(start)
    private var left: HandShape by value(start)
    private var editing: Editing by value(Editing.Right)
    private var mirror: Boolean by value(true)
    private var frames: Boolean by value(false)

    private val onKey: (Event) -> Unit = { event ->
        val key = (event as? KeyboardEvent)?.takeUnless { it.ctrlKey || it.metaKey || it.altKey }?.key

        if (key == "Escape") {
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

    /** To the show, the address's switches kept (`?dev`). */
    private fun back() {
        router.navToUri("/${window.location.search}")
    }

    /** The shape the sliders show: the left hand's where only it is shaped, else the right one's. */
    private fun shown(): HandShape = if (editing == Editing.Left && !mirror) left else right

    /** [change] made to the hand or hands being shaped; a mirrored left hand follows the right one. */
    private fun edit(change: (HandShape) -> HandShape) {
        when {
            mirror -> {
                right = change(right)
                left = right
            }

            editing == Editing.Right -> right = change(right)
            editing == Editing.Left -> left = change(left)
            else -> {
                right = change(right)
                left = change(left)
            }
        }
    }

    override fun VDom.render() {
        div {
            css {
                put("position", "absolute")
                put("inset", "0")
                put("overflow", "hidden")
                put("font-family", PAGE_FONTS)
                put("color", "#c8d0de")
            }

            HandsBench(right = right.pose(), left = left.pose(), frames = frames)

            panel()

            div {
                css {
                    put("position", "absolute")
                    put("top", "16px")
                    put("right", "16px")
                    put("z-index", "20")
                }

                plainButton(text = "Back", primary = false) { back() }
            }
        }
    }

    /** The panel at the left: the hand, the presets and the sliders. */
    private fun FlowContent.panel() {
        val shape = shown()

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

            div {
                css {
                    put("font-size", "18px")
                    put("font-weight", "700")
                    put("letter-spacing", "0.12em")
                    put("color", "#e8ecf4")
                    put("margin-bottom", "12px")
                }
                +"HANDS"
            }

            heading("Shape")
            row {
                for (choice in Editing.entries) {
                    chip(text = choice.label, marked = editing == choice, dimmed = mirror && choice != Editing.Right) {
                        editing = choice
                    }
                }
            }
            plainCheckbox(text = "Left mirrors the right", checked = mirror) { on ->
                mirror = on

                if (on) {
                    left = right
                }
            }
            plainCheckbox(text = "Joint frames", checked = frames) { frames = it }

            heading("Presets")
            row {
                for (preset in HandPreset.entries) {
                    chip(text = preset.label, marked = false, dimmed = false) {
                        edit { preset.shape }
                    }
                }
            }

            heading("Thumb")
            slider(label = "opposition", value = shape.thumb.opposition, min = 0.0) { v ->
                edit { it.copy(thumb = it.thumb.copy(opposition = v)) }
            }
            slider(label = "flex", value = shape.thumb.flex, min = 0.0) { v ->
                edit { it.copy(thumb = it.thumb.copy(flex = v)) }
            }

            for (digit in Digit.FINGERS) {
                val finger = shape.finger(digit)

                heading(digit.name)
                slider(label = "curl", value = finger.curl, min = 0.0) { v ->
                    edit { it.withFinger(digit = digit, shape = it.finger(digit).copy(curl = v)) }
                }
                slider(label = "hook", value = finger.hook, min = 0.0) { v ->
                    edit { it.withFinger(digit = digit, shape = it.finger(digit).copy(hook = v)) }
                }
                slider(label = "spread", value = finger.spread, min = -1.0) { v ->
                    edit { it.withFinger(digit = digit, shape = it.finger(digit).copy(spread = v)) }
                }
            }

            heading("Hand")
            slider(label = "cup", value = shape.cup, min = 0.0) { v -> edit { it.copy(cup = v) } }
            slider(label = "grip", value = shape.grip, min = 0.0) { v -> edit { it.copy(grip = v) } }
            slider(label = "DIP / PIP", value = shape.dipRatio, min = 0.0) { v -> edit { it.copy(dipRatio = v) } }
        }
    }

    /** A small heading in the panel. */
    private fun FlowContent.heading(text: String) {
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
    private fun FlowContent.row(content: FlowContent.() -> Unit) {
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
    private fun FlowContent.chip(text: String, marked: Boolean, dimmed: Boolean, onClick: () -> Unit) {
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

    /** A slider for one number of the shape, from [min] to 1 in hundredths, with its value beside it. */
    private fun FlowContent.slider(label: String, value: Double, min: Double, onChange: (Double) -> Unit) {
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
                attributes["min"] = "${(min * 100).roundToInt()}"
                attributes["max"] = "100"
                attributes["step"] = "1"
                this.value = "${(value * 100).roundToInt()}"
                css {
                    put("flex", "1")
                    put("min-width", "0")
                }
                onInput { event ->
                    val hundredths = (event.target as? HTMLInputElement)?.value?.toIntOrNull()

                    if (hundredths != null) {
                        onChange(hundredths / 100.0)
                    }
                }
            }

            div {
                css {
                    put("width", "36px")
                    put("text-align", "right")
                    put("font-variant-numeric", "tabular-nums")
                }
                +"${(value * 100).roundToInt() / 100.0}"
            }
        }
    }
}
