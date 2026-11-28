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
import kotlinx.browser.window
import kotlinx.html.FlowContent
import kotlinx.html.Tag
import kotlinx.html.div
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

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

        benchPanel {
            benchTitle("Hands")

            benchHeading("Shape")
            benchRow {
                for (choice in Editing.entries) {
                    benchChip(text = choice.label, marked = editing == choice, dimmed = mirror && choice != Editing.Right) {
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

            benchHeading("Presets")
            benchRow {
                for (preset in HandPreset.entries) {
                    benchChip(text = preset.label, marked = false, dimmed = false) {
                        edit { preset.shape }
                    }
                }
            }

            benchHeading("Thumb")
            benchSlider(label = "opposition", value = shape.thumb.opposition, min = 0.0, max = 1.0, step = 0.01, digits = 2) { v ->
                edit { it.copy(thumb = it.thumb.copy(opposition = v)) }
            }
            benchSlider(label = "flex", value = shape.thumb.flex, min = 0.0, max = 1.0, step = 0.01, digits = 2) { v ->
                edit { it.copy(thumb = it.thumb.copy(flex = v)) }
            }

            for (digit in Digit.FINGERS) {
                val finger = shape.finger(digit)

                benchHeading(digit.name)
                benchSlider(label = "curl", value = finger.curl, min = 0.0, max = 1.0, step = 0.01, digits = 2) { v ->
                    edit { it.withFinger(digit = digit, shape = it.finger(digit).copy(curl = v)) }
                }
                benchSlider(label = "hook", value = finger.hook, min = 0.0, max = 1.0, step = 0.01, digits = 2) { v ->
                    edit { it.withFinger(digit = digit, shape = it.finger(digit).copy(hook = v)) }
                }
                benchSlider(label = "spread", value = finger.spread, min = -1.0, max = 1.0, step = 0.01, digits = 2) { v ->
                    edit { it.withFinger(digit = digit, shape = it.finger(digit).copy(spread = v)) }
                }
            }

            benchHeading("Hand")
            benchSlider(label = "cup", value = shape.cup, min = 0.0, max = 1.0, step = 0.01, digits = 2) { v -> edit { it.copy(cup = v) } }
            benchSlider(label = "grip", value = shape.grip, min = 0.0, max = 1.0, step = 0.01, digits = 2) { v ->
                edit { it.copy(grip = v) }
            }
            benchSlider(label = "DIP / PIP", value = shape.dipRatio, min = 0.0, max = 1.0, step = 0.01, digits = 2) { v ->
                edit { it.copy(dipRatio = v) }
            }
        }
    }

}
