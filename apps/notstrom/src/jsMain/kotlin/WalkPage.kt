/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.band.figure.WalkStyle
import io.peekandpoke.klang.viz.liveact.band.figure.Walker
import io.peekandpoke.klang.viz.liveact.band.members.Members
import io.peekandpoke.klang.viz.liveact.walk.BenchCamera
import io.peekandpoke.klang.viz.liveact.walk.PLAIN_SPEED
import io.peekandpoke.klang.viz.liveact.walk.TrackShape
import io.peekandpoke.klang.viz.liveact.walk.WalkBench
import io.peekandpoke.klang.viz.liveact.walk.WalkTrack
import io.peekandpoke.klang.viz.liveact.walk.freeCadence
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
fun Tag.WalkPage() = comp {
    WalkPage(it)
}

/**
 * The walk's page (`/dev/walk`, [Nav.devWalk], KLANG-00500): one member walking a straight line, a circle or a
 * running track as the walk model has it ([WalkBench]), to judge by eye whether the feet stay on the floor, neither
 * sinking nor floating, and how they roll.
 *
 * At the left a panel: who walks, the shape, the speed, the steps free (as fast as the speed asks) or to a beat (as
 * Sirene steps: a stride every bar, the step as long as the speed asks), the clock's speed (slow motion) and a pause
 * (the space key), the marks on the points held on the floor, and the walk's style on sliders (the sneak and the
 * elbows, how bent the knees and the elbows stay, start at the member's own). The camera turns with a drag and comes
 * nearer with the wheel; it goes with the figure, eases after it or stands ([BenchCamera]). It starts on the straight
 * line with the camera going along, so only the walk's cycle moves (the maintainer, 2026-11-29). The way back: "Back"
 * or Escape.
 */
class WalkPage(ctx: NoProps) : PureComponent(ctx) {

    private var player: Player by value(Player.Sirene)
    private var shape: TrackShape by value(TrackShape.Straight)
    private var camera: BenchCamera by value(BenchCamera.With)
    private var speed: Double by value(1.0)
    private var toBeat: Boolean by value(false)
    private var bpm: Double by value(120.0)
    private var slow: Double by value(1.0)
    private var playing: Boolean by value(true)
    private var marks: Boolean by value(true)
    private var style: WalkStyle by value(styleOf(Player.Sirene))

    /** The walk's course; made anew for another shape. */
    private var track: WalkTrack = WalkTrack(TrackShape.Straight)

    /** The walk's time where the clock was last set, and the page's time then, in seconds. */
    private var base = 0.0
    private var setAt = 0.0

    private val onKey: (Event) -> Unit = { event ->
        val key = (event as? KeyboardEvent)?.takeUnless { it.ctrlKey || it.metaKey || it.altKey }?.key

        when (key) {
            "Escape" -> back()
            " " -> {
                event.preventDefault()
                setClock(clock())
                playing = !playing
            }
        }
    }

    init {
        lifecycle {
            onMount {
                window.addEventListener("keydown", onKey)
                setClock(0.0)
                restep()
            }

            onUnmount {
                window.removeEventListener("keydown", onKey)
            }
        }
    }

    private fun pageNow(): Double = window.performance.now() / 1000.0

    /** The walk's time now: standing, or going on at the clock's speed. */
    private fun clock(): Double = if (playing) base + (pageNow() - setAt) * slow else base

    private fun setClock(t: Double) {
        base = t
        setAt = pageNow()
    }

    /** The strides a second for the speed: free, or a stride every bar of the beat (four beats). */
    private fun cadence(): Double = if (toBeat) bpm / 60.0 / 4.0 else freeCadence(speed = speed, s = 1.0)

    /**
     * The figure goes at the speed and steps at the cadence, from as soon as the walk allows (`Walker.safeFrom`):
     * so nothing shown moves, a foot already down least of all; a stop keeps the steps going in place
     * ([WalkTrack.change]).
     */
    private fun restep() {
        val from = Walker.safeFrom(style = style, course = track, t = clock())

        track.change(t = from, speed = speed, cadence = cadence())
    }

    private fun back() {
        router.navToUri("/${window.location.search}")
    }

    override fun VDom.render() {
        div {
            css {
                put("position", "absolute")
                put("inset", "0")
                put("overflow", "hidden")
                put("font-family", PAGE_FONTS)
                put("color", "#c8d0de")
                put("background", "#262a34")
            }

            WalkBench(
                player = player,
                track = track,
                style = style,
                marks = marks,
                camera = camera,
                models = MODELS,
                version = pageRelease(),
                clock = { clock() },
            )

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

    private fun FlowContent.panel() {
        benchPanel {
            benchTitle("Walk")
            div {
                css {
                    put("color", "#a8b0c0")
                    put("margin-bottom", "8px")
                }
                +"The walk model (KLANG-00500): the feet held on the floor, rolling over heel and ball. Marks: orange the heel, green the flat sole, blue the ball. A change of speed comes after a step or so: a foot already down never moves."
            }

            benchHeading("Who")
            benchRow {
                for (p in Player.entries) {
                    benchChip(text = p.name, marked = player == p, dimmed = false) {
                        player = p

                        // each walks with their own knees and elbows (their gait's)
                        val gait = Members.of(p).character.gait

                        style = style.copy(sneak = gait.sneak, elbows = gait.elbows)
                    }
                }
            }

            benchHeading("Where")
            benchRow {
                for (choice in TrackShape.entries) {
                    benchChip(text = choice.label, marked = shape == choice, dimmed = false) {
                        val now = clock()

                        shape = choice
                        track = WalkTrack(choice)
                        setClock(now)
                        restep()
                    }
                }
            }
            benchRow {
                for (choice in BenchCamera.entries) {
                    benchChip(text = choice.label, marked = camera == choice, dimmed = false) { camera = choice }
                }
            }
            benchSlider(label = "speed m/s", value = speed, min = 0.0, max = 2.2, step = 0.05, digits = 2) {
                speed = it
                restep()
            }
            benchRow {
                benchChip(text = "Free steps", marked = !toBeat, dimmed = false) {
                    toBeat = false
                    restep()
                }
                benchChip(text = "To the beat", marked = toBeat, dimmed = false) {
                    toBeat = true
                    restep()
                }
                benchChip(text = "Plain speed", marked = false, dimmed = false) {
                    speed = PLAIN_SPEED
                    restep()
                }
            }

            if (toBeat) {
                benchSlider(label = "bpm", value = bpm, min = 60.0, max = 180.0, step = 1.0, digits = 0) {
                    bpm = it
                    restep()
                }
            }

            benchHeading("Clock")
            benchRow {
                benchChip(text = if (playing) "Pause" else "Play", marked = playing, dimmed = false) {
                    setClock(clock())
                    playing = !playing
                }

                for (choice in SLOW) {
                    benchChip(text = "${choice}x", marked = slow == choice, dimmed = false) {
                        setClock(clock())
                        slow = choice
                    }
                }
            }
            benchRow {
                benchChip(text = "Marks", marked = marks, dimmed = false) { marks = !marks }
            }

            benchHeading("Style (to tune by eye)")
            benchSlider(label = "heel strike", value = style.strike, min = 0.0, max = 0.8, step = 0.01, digits = 2) {
                style = style.copy(strike = it)
            }
            benchSlider(label = "push off", value = style.push, min = 0.0, max = 1.0, step = 0.01, digits = 2) {
                style = style.copy(push = it)
            }
            benchSlider(label = "lift", value = style.lift, min = 0.0, max = 0.2, step = 0.005, digits = 3) {
                style = style.copy(lift = it)
            }
            benchSlider(label = "width", value = style.width, min = 0.0, max = 0.2, step = 0.005, digits = 3) {
                style = style.copy(width = it)
            }
            benchSlider(label = "stance", value = style.stance, min = 0.5, max = 0.75, step = 0.01, digits = 2) {
                style = style.copy(stance = it)
            }
            benchSlider(label = "heel off", value = style.heelOff, min = 0.2, max = 0.9, step = 0.01, digits = 2) {
                style = style.copy(heelOff = it)
            }
            benchSlider(label = "over foot", value = style.plantAt, min = 0.2, max = 0.7, step = 0.01, digits = 2) {
                style = style.copy(plantAt = it)
            }
            benchSlider(label = "hips", value = style.hips, min = 0.0, max = 2.0, step = 0.05, digits = 2) {
                style = style.copy(hips = it)
            }
            benchSlider(label = "sneak", value = style.sneak, min = 0.0, max = 1.0, step = 0.01, digits = 2) {
                style = style.copy(sneak = it)
            }
            benchSlider(label = "elbows", value = style.elbows, min = 0.0, max = 1.0, step = 0.01, digits = 2) {
                style = style.copy(elbows = it)
            }
            benchRow {
                benchChip(text = "Style back to its defaults", marked = false, dimmed = false) { style = styleOf(player) }
            }
        }
    }

    private companion object {
        /** The walk's style for [player]: the defaults, with their own knees and elbows (their gait's). */
        fun styleOf(player: Player): WalkStyle {
            val gait = Members.of(player).character.gait

            return WalkStyle(sneak = gait.sneak, elbows = gait.elbows)
        }

        /** Where the figures lie, beside the page (as the show's `NotstromApp.MODELS`). */
        const val MODELS = "liveact/notstrom/"

        val SLOW = listOf(0.1, 0.25, 0.5, 1.0)
    }
}
