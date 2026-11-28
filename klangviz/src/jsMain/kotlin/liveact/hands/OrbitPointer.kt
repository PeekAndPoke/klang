/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.hands

import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.MouseEvent

/**
 * A bench's camera turned by the pointer: a drag (a mouse, a pen or one finger) turns the [orbit], the wheel brings it
 * nearer or farther. [listenTo] an element to begin, and again with `on = false` to end.
 */
internal class OrbitPointer(var orbit: Orbit) {

    /** Where the pointer that turns the camera was last, while it is down; NaN while none is. */
    private var dragX = Double.NaN
    private var dragY = Double.NaN

    /**
     * Which pointer turns the camera, while one does: the first one down. Another (a second finger) is not listened
     * to, so two fingers on the screen do not pull the camera to and fro.
     */
    private var dragging: Int? = null

    /** The element listened on, while one is. */
    private var box: HTMLElement? = null

    private val onPointerDown: (Event) -> Unit = { event ->
        val id = pointerIdOf(event)

        // the same pointer down again (its up was missed) starts its drag anew; another pointer is not listened to
        if (dragging == null || dragging == id) {
            val e = event.unsafeCast<MouseEvent>()

            dragging = id
            dragX = e.clientX.toDouble()
            dragY = e.clientY.toDouble()
            // the drag goes on outside the box; a pointer the browser does not know (a made-up one) is not captured
            runCatching { box?.asDynamic()?.setPointerCapture(id) }
        }
    }

    private val onPointerMove: (Event) -> Unit = { event ->
        if (dragging != null && pointerIdOf(event) == dragging) {
            val e = event.unsafeCast<MouseEvent>()
            val x = e.clientX.toDouble()
            val y = e.clientY.toDouble()

            orbit = orbit.dragged(dx = x - dragX, dy = y - dragY)
            dragX = x
            dragY = y
        }
    }

    /** The pointer that turns the camera is up, cancelled or lost its capture: the drag ends; another's does nothing. */
    private val onPointerUp: (Event) -> Unit = { event ->
        if (pointerIdOf(event) == dragging) {
            dragging = null
            dragX = Double.NaN
            dragY = Double.NaN
        }
    }

    private val onWheel: (Event) -> Unit = { event ->
        event.preventDefault()
        orbit = orbit.zoomed(delta = (event.asDynamic().deltaY as? Number)?.toDouble() ?: 0.0)
    }

    /** The pointer's and the wheel's listeners on [element], added ([on]) or taken away. */
    fun listenTo(element: HTMLElement, on: Boolean) {
        val pointer = listOf(
            "pointerdown" to onPointerDown,
            "pointermove" to onPointerMove,
            "pointerup" to onPointerUp,
            "pointercancel" to onPointerUp,
            "lostpointercapture" to onPointerUp,
        )

        if (on) {
            box = element

            for ((type, listener) in pointer) {
                element.addEventListener(type, listener)
            }

            // the wheel's default (scrolling the page) is taken back, which a passive listener could not
            element.addEventListener("wheel", onWheel, js("({ passive: false })"))
        } else {
            for ((type, listener) in pointer) {
                element.removeEventListener(type, listener)
            }

            element.removeEventListener("wheel", onWheel)
            box = null
            dragging = null
        }
    }

    private companion object {
        /** A pointer event's pointer id; 0 where the event names none. */
        fun pointerIdOf(event: Event): Int = (event.asDynamic().pointerId as? Number)?.toInt() ?: 0
    }
}
