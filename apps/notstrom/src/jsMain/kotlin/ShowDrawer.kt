/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.apps.common.Song
import io.peekandpoke.klang.viz.liveact.Oversampling
import io.peekandpoke.klang.viz.liveact.Picture
import io.peekandpoke.klang.viz.liveact.PicturePreset
import io.peekandpoke.klang.viz.liveact.frameCostWords
import io.peekandpoke.klang.viz.liveact.lights.ShadowQuality
import io.peekandpoke.klang.viz.liveact.stage.FogQuality
import io.peekandpoke.klang.viz.liveact.stage.LookFlip
import io.peekandpoke.klang.viz.liveact.stage.LookGroup
import io.peekandpoke.klang.viz.liveact.stage.ReflectionQuality
import io.peekandpoke.kraft.components.Component
import io.peekandpoke.kraft.components.Ctx
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.vdom.VDom
import io.peekandpoke.ultra.html.css
import io.peekandpoke.ultra.html.onClick
import io.peekandpoke.ultra.html.onInput
import io.peekandpoke.ultra.html.onKeyDown
import io.peekandpoke.ultra.html.onKeyUp
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.Tag
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.span
import kotlinx.html.title
import org.w3c.dom.HTMLElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.Node
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent
import kotlin.math.roundToInt

@Suppress("FunctionName")
fun Tag.ShowDrawer(
    picture: Picture,
    release: String,
    dev: Boolean,
    song: Song,
    volume: Double,
    onVolume: (Double) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) = comp(
    ShowDrawer.Props(
        picture = picture,
        release = release,
        dev = dev,
        song = song,
        volume = volume,
        onVolume = onVolume,
        onPrevious = onPrevious,
        onNext = onNext,
        onBack = onBack,
    )
) {
    ShowDrawer(it)
}

/**
 * The drawer at the bottom of the window while the show plays, shown and hidden as [DrawerShowing] decides. With a
 * mouse: a move brings it, and it goes again 3 s after the last move (while the pointer rests on it, it stays: a
 * visitor reading it does not move); the mouse pointer hides with it. With a touch screen (or a pen): a tap on the
 * stage brings it, another tap on the stage hides it (that tap does nothing else in the show), taps in the drawer
 * keep it, and it goes by itself 10 s after the last touch on it, so a drawer left open does not stay over the show.
 * Mouse and touch are told apart by the pointer events' kind: a tap also sends the browser's emulated mouse events,
 * which would hold the drawer for ever as a mouse resting on it. It holds its rows (and with `?dev` the look, below).
 *
 * The first is the picture: its level of detail, the four presets ([PicturePreset], KLANG-00492: fog, shadows and
 * reflections), the one the settings make marked, else "Custom" lit (shown, not chosen); then the live act's
 * oversampling (not part of the presets), its steps (0.5x to
 * 4x) with the one in use marked, the fog on the floor, its qualities (off, low, high) likewise, the lamps' shadows
 * (low, high), and the mirror floor's reflections (off, low, mid, high), each following the real state (the test's
 * choice, the keys o and g, the live act's own step down), where a choice is the visitor's and holds
 * ([Props.picture]); and the frames a second the live act counts (read once a second while the drawer is shown,
 * nothing while it is hidden).
 * Before them the song: its title and its tempo ([Props.song], [tempoLine]) between "Previous song" and "Next song"
 * ([Props.onPrevious], [Props.onNext]: the show of the other song begins; KLANG-00481).
 * The second: the way back to the start page ([Props.onBack]: the show ends there, as its stage goes; the maintainer,
 * 2026-11-21: "a button in the drawer that goes back to the start page"); a button for fullscreen, whose label follows
 * the page's real state (also when fullscreen was entered by the choice before the show, or left with Esc); the volume, 0 to 100 percent, as the show has it ([Props.volume]: full at first, kept from song to song)
 * ([Props.onVolume] is told a gain from 0 to 1); and at its end, small and quiet, the [Props.release]. On a narrow
 * window a row wraps within itself, a group of buttons too, so nothing runs past the window's edge.
 *
 * With `?dev` ([Props.dev], [DEV]), for whoever works on the show: below the two rows a third part, the look, with
 * each of its variants as a group of buttons ([LookGroup]: `Stage (m)  [Wall] [Fence]`), the one in use marked, a
 * variant that does nothing now (the haze before the wall, the underworld without the mirror or with the reflections off)
 * dimmed with the reason, and
 * a quiet line with the show's other keys; the oversampling and the fog name their keys too. A choice there is taken
 * as the key would take it, with its line at the top ([Picture.chooseLook], [Picture.flipLook]). The drawer then
 * takes at most about a third of the window's height and scrolls within itself where it needs more.
 *
 * The live act listens for clicks and keys on the whole window: what is clicked or typed in the drawer goes no
 * further while it is shown, so it reaches the show neither as a pause nor as a camera key. With `?dev` the show's
 * single keys (letters, digits) go on to it all the same, so the look's keys work while the drawer is open; the space,
 * Enter and the arrows stay with the drawer's controls ([DrawerShowing.passesKey]). When it hides it gives the
 * keyboard's focus back, so no hidden control takes the keys (an arrow on the volume, Space on fullscreen) and the
 * live act's keys work again.
 *
 * No pause, by design: a live act has none (the maintainer, 2026-11-19: "it is a liveact and there is no pause... when
 * you miss something you missed it"; KLANG-00474, won't implement).
 */
class ShowDrawer(ctx: Ctx<Props>) : Component<ShowDrawer.Props>(ctx) {

    data class Props(
        val picture: Picture,
        val release: String,
        val dev: Boolean,
        /** The song that plays: its title and its tempo stand in the first row. */
        val song: Song,
        /** The volume as the show has it now, 0 to 1 (kept from one song to the next). */
        val volume: Double,
        val onVolume: (Double) -> Unit,
        val onPrevious: () -> Unit,
        val onNext: () -> Unit,
        val onBack: () -> Unit,
    )

    private var shown: Boolean by value(false)

    private var fullscreen: Boolean by value(isFullscreen())

    /** The volume, in percent. */
    private var volume: Int by value((props.volume.coerceIn(0.0, 1.0) * 100).roundToInt())

    /** The samples drawn for each pixel now, as the live act tells. */
    private val samples: Double by subscribingTo(props.picture.samples)

    /** The fog's quality now, as the live act tells. */
    private val fog: FogQuality by subscribingTo(props.picture.fog)

    /** The shadows' quality now, as the live act tells. */
    private val shadows: ShadowQuality by subscribingTo(props.picture.shadows)

    /** Whether the reflections are drawn now, as the live act tells. */
    private val reflections: ReflectionQuality by subscribingTo(props.picture.reflections)

    /** The look now, as the live act tells (shown with `?dev`). */
    private val look: LookFlip by subscribingTo(props.picture.look)

    /** The frames a second, as last read (while the drawer is shown). */
    private var fps: Int by value(0)

    /** What a frame cost on the processor and the card, in words, as last read with [fps]. */
    private var cost: String by value("")

    /** Reads the frame rate once a second while the drawer is shown. */
    private var fpsTimer: Int? = null

    /** When the drawer is shown and hidden. */
    private val showing = DrawerShowing()

    /** Asks [showing] four times a second, while the drawer is shown, whether its time has come. */
    private var dueTimer: Int? = null

    /** The click of a tap that hid the drawer: the show does not take it. */
    private var swallowClick = false

    /** A mouse moved: over the drawer, or over the stage. */
    private val onPointerMove: (Event) -> Unit = { event ->
        if (kindOf(event) == MOUSE) {
            showing.mouseMoved(now = window.performance.now(), onDrawer = onDrawer(event))
            follow()
        }
    }

    /** A touch or a pen came down: on the drawer, or on the stage. */
    private val onPointerDown: (Event) -> Unit = { event ->
        // only the click of this very tap is swallowed, never a later one
        swallowClick = false

        if (kindOf(event) != MOUSE) {
            swallowClick = showing.tapped(now = window.performance.now(), onDrawer = onDrawer(event))
            follow()
        }
    }

    /** The mouse left the drawer (also out of the window): it rests on it no more. */
    private val onPointerLeave: (Event) -> Unit = { event ->
        if (kindOf(event) == MOUSE) {
            showing.mouseMoved(now = window.performance.now(), onDrawer = false)
            follow()
        }
    }

    /** The click of a tap that hid the drawer goes no further: the live act listens for clicks on the window. */
    private val onClickFirst: (Event) -> Unit = { event ->
        if (swallowClick) {
            swallowClick = false
            event.stopPropagation()
            event.preventDefault()
        }
    }

    private val onFullscreenChange: (Event) -> Unit = { fullscreen = isFullscreen() }

    init {
        lifecycle {
            onMount {
                window.addEventListener("pointermove", onPointerMove)
                window.addEventListener("pointerdown", onPointerDown)
                // before the live act's own listener on the window
                window.addEventListener("click", onClickFirst, true)
                dom?.addEventListener("pointerleave", onPointerLeave)
                document.addEventListener("fullscreenchange", onFullscreenChange)
                pointer()
            }

            onUnmount {
                window.removeEventListener("pointermove", onPointerMove)
                window.removeEventListener("pointerdown", onPointerDown)
                window.removeEventListener("click", onClickFirst, true)
                dom?.removeEventListener("pointerleave", onPointerLeave)
                document.removeEventListener("fullscreenchange", onFullscreenChange)
                dueTimer?.let { window.clearInterval(it) }
                dueTimer = null
                fpsTimer?.let { window.clearInterval(it) }
                fpsTimer = null
                document.documentElement?.asDynamic()?.style?.cursor = ""
            }
        }
    }

    /** Whether [event] happened on the drawer (its buttons, the volume) rather than on the stage. */
    private fun onDrawer(event: Event): Boolean {
        val target = event.target as? Node ?: return false

        return dom?.contains(target) == true
    }

    /** Shows or hides the drawer as [showing] has it now, with what goes with that. */
    private fun follow() {
        if (showing.shown == shown) {
            return
        }

        shown = showing.shown

        if (shown) {
            pointer()
            readFps()
            fpsTimer = window.setInterval({ readFps() }, FPS_MS)
            dueTimer = window.setInterval({
                showing.due(now = window.performance.now())
                follow()
            }, DUE_MS)
        } else {
            pointer()
            letGoOfFocus()
            fpsTimer?.let { window.clearInterval(it) }
            fpsTimer = null
            dueTimer?.let { window.clearInterval(it) }
            dueTimer = null
        }
    }

    /** The keyboard's focus leaves the drawer, where one of its controls had it. */
    private fun letGoOfFocus() {
        val drawer = dom ?: return
        val focused = document.activeElement as? HTMLElement ?: return

        if (drawer.contains(focused)) {
            focused.blur()
        }
    }

    /** The frame rate the live act counted last, in whole frames. */
    private fun readFps() {
        val now = props.picture.fps()

        // NaN-guard: a rate that is no number shows as none
        fps = if (now == now) now.roundToInt() else 0

        // the frame's cost beside the rate: how much room is left under it (the maintainer, 2026-12-13)
        val (cpu, gpu) = props.picture.cost()

        cost = frameCostWords(cpuMs = cpu, gpuMs = gpu)
    }

    /** The mouse pointer is shown with the drawer, and hidden over the stage without it. */
    private fun pointer() {
        document.documentElement?.asDynamic()?.style?.cursor = if (shown) "" else "none"
    }

    override fun VDom.render() {
        div {
            css {
                put("position", "fixed")
                put("left", "0")
                put("right", "0")
                put("bottom", "0")
                put("z-index", "20")
                put("display", "flex")
                put("flex-direction", "column")
                put("align-items", "center")
                put("padding", "0 16px 4px")
                put("background", "rgba(2, 3, 8, 0.86)")
                put("border-top", "1px solid #1b2030")
                put("color", "#c8cfdc")
                put("font-size", "15px")
                put("opacity", if (shown) "1" else "0")
                put("transform", if (shown) "translateY(0)" else "translateY(100%)")
                // hidden, it catches no click meant for the stage
                put("pointer-events", if (shown) "auto" else "none")
                // hidden, its controls cannot be reached by Tab either (after the slide out)
                put("visibility", if (shown) "visible" else "hidden")
                put("transition", if (shown) "opacity 0.3s, transform 0.3s" else "opacity 0.3s, transform 0.3s, visibility 0s 0.3s")

                // with the look's controls: at most about a third of the window, scrolling within itself beyond
                if (props.dev) {
                    put("max-height", "34vh")
                    put("overflow-y", "auto")
                }
            }

            // what happens in the drawer stays in it: the live act's window listeners hear none of it
            onClick { it.stopPropagation() }
            onKeyDown {
                if (shown && !passes(it)) {
                    it.stopPropagation()
                }
            }
            onKeyUp {
                if (shown && !passes(it)) {
                    it.stopPropagation()
                }
            }

            // three sections, a thin line between them (the maintainer, 2026-12-13: "divide it into horizontal
            // sections", the options denser): the song; the picture; the way back, the window and the sound
            section(first = true) {
                // the song: the one before, what plays, the one after
                smallButton(text = "‹ Previous") { props.onPrevious() }

                span {
                    css {
                        put("color", "#d7dbe6")
                        put("white-space", "nowrap")
                    }
                    +props.song.title
                }

                span {
                    css {
                        put("color", "#8a93a8")
                        put("font-size", "13px")
                        put("font-variant-numeric", "tabular-nums")
                        put("white-space", "nowrap")
                    }
                    +tempoLine(props.song)
                }

                smallButton(text = "Next ›") { props.onNext() }
            }

            section {
                // the picture's detail: a preset, or custom where the fog, shadows and reflections are none of them
                val preset = PicturePreset.matching(fog = fog, shadows = shadows, reflections = reflections)

                field(label = "Quality", key = null) {
                    segmented(
                        options = PicturePreset.entries.map { presetLabel(it) to (it == preset) } + ("Custom" to (preset == null)),
                        // custom is not chosen: it is what the settings beside make where they are no preset
                        fixed = setOf(PicturePreset.entries.size),
                    ) { i -> props.picture.choosePreset(PicturePreset.entries[i]) }
                }

                field(label = "Oversampling", key = "o") {
                    segmented(options = Picture.STEPS.map { Oversampling.label(it) to (it == samples) }) { i ->
                        props.picture.choose(Picture.STEPS[i])
                    }
                }

                field(label = "Fog", key = "g") {
                    segmented(options = FogQuality.entries.map { fogLabel(it) to (it == fog) }) { i ->
                        props.picture.chooseFog(FogQuality.entries[i])
                    }
                }

                field(label = "Shadows", key = null) {
                    segmented(options = ShadowQuality.entries.map { shadowsLabel(it) to (it == shadows) }) { i ->
                        props.picture.chooseShadows(ShadowQuality.entries[i])
                    }
                }

                field(label = "Reflections", key = null) {
                    segmented(options = ReflectionQuality.entries.map { reflectionsLabel(it) to (it == reflections) }) { i ->
                        props.picture.chooseReflections(ReflectionQuality.entries[i])
                    }
                }

                field(label = "Frame", key = null) {
                    div {
                        css {
                            put("padding", "3px 0")
                            put("color", "#8a93a8")
                            put("font-size", "13px")
                            put("font-variant-numeric", "tabular-nums")
                            put("white-space", "nowrap")
                        }
                        +"$fps fps, $cost"
                    }
                }
            }

            section {
                // the way back, the window and the sound
                smallButton(text = "Back to start") { props.onBack() }

                smallButton(text = if (fullscreen) "Leave fullscreen" else "Enter fullscreen") {
                    if (fullscreen) {
                        leaveFullscreen()
                    } else {
                        enterFullscreen()
                    }
                }

                label {
                    css {
                        put("display", "flex")
                        put("align-items", "center")
                        put("gap", "10px")
                        put("font-size", "13px")
                    }

                    +"Volume"

                    input(type = InputType.range) {
                        attributes["min"] = "0"
                        attributes["max"] = "100"
                        attributes["step"] = "1"
                        value = "$volume"
                        css {
                            put("width", "140px")
                            put("max-width", "40vw")
                        }
                        onInput { event ->
                            val percent = (event.target as? HTMLInputElement)?.value?.toIntOrNull()?.coerceIn(0, 100)

                            if (percent != null) {
                                volume = percent
                                props.onVolume(percent / 100.0)
                            }
                        }
                    }

                    div {
                        css {
                            put("width", "3em")
                            put("white-space", "nowrap")
                            put("font-variant-numeric", "tabular-nums")
                        }
                        +"$volume %"
                    }
                }

                div {
                    css {
                        put("color", "#6b7385")
                        put("font-size", "12px")
                        put("white-space", "nowrap")
                    }
                    +props.release
                }
            }

            if (props.dev) {
                looks()
            }
        }
    }

    /**
     * The look's variants with `?dev`, each a group of buttons ([LookGroup.all]), wrapping; below them the front lamp
     * by hand (the key f), which throws the band's shadows, the show's other keys in a quiet line, and a link to the
     * dev index ([Nav.devIndex]), the hands' page ([Nav.devHands]), the guitar hand's ([Nav.devGuitarHand]) and the
     * walk's ([Nav.devWalk]), each in a tab of its own.
     */
    private fun FlowContent.looks() {
        div {
            css {
                put("display", "flex")
                put("flex-wrap", "wrap")
                put("justify-content", "center")
                put("align-items", "center")
                put("gap", "8px 22px")
                put("align-self", "stretch")
                put("padding", "10px 0")
                put("border-top", "1px solid #1b2030")
            }

            for (variant in LookGroup.all(look = look, fog = fog, reflections = reflections)) {
                field(label = variant.label, key = variant.key, note = variant.held) {
                    segmented(
                        options = variant.options.map { it.label to it.marked },
                        dimmed = variant.held != null,
                    ) { i ->
                        val option = variant.options[i]

                        if (option.flips) {
                            props.picture.flipLook()
                        } else {
                            props.picture.chooseLook(option.to)
                        }
                    }
                }
            }

            div {
                title = FRONT_HINT

                field(label = "Front lamp", key = "f") {
                    smallButton(text = "Next") { props.picture.tryFront() }
                }
            }
        }

        div {
            css {
                put("color", "#6b7385")
                put("font-size", "12px")
                put("text-align", "center")
            }
            +OTHER_KEYS
        }

        // the pages for working on the band (KLANG-00495), each in a tab of its own: the show plays on here
        div {
            css {
                put("display", "flex")
                put("justify-content", "center")
                put("gap", "16px")
                put("font-size", "12px")
            }

            val pages = listOf(
                Nav.devIndex to "Dev",
                Nav.devHands to "The hands' page",
                Nav.devGuitarHand to "The guitar hand",
                Nav.devWalk to "The walk",
            )

            for ((page, title) in pages) {
                a(href = "${page.pattern}?$DEV", target = "_blank") {
                    css {
                        put("color", "#8a93a8")
                    }
                    +title
                }
            }
        }
    }

    /**
     * A control's [label], and with `?dev` the [key] that does the same while the show plays, small beside it (none
     * where it has no key).
     */
    private fun FlowContent.keyed(label: String, key: String?) {
        +label

        if (props.dev && key != null) {
            span {
                css {
                    put("color", "#6b7385")
                    put("margin-left", "4px")
                    put("text-transform", "none")
                    put("letter-spacing", "0")
                }
                +"($key)"
            }
        }
    }

    /**
     * Whether a key pressed in the drawer goes on to the show: with `?dev` the show's single keys do
     * ([DrawerShowing.passesKey]); without it, none.
     */
    private fun passes(event: KeyboardEvent): Boolean =
        props.dev && DrawerShowing.passesKey(key = event.key, modified = event.ctrlKey || event.altKey || event.metaKey)

    /**
     * A section of the drawer: its parts side by side, centred, wrapping where the window is narrow; a thin line above
     * it but the [first].
     */
    private fun FlowContent.section(first: Boolean = false, content: FlowContent.() -> Unit) {
        div {
            css {
                put("display", "flex")
                put("flex-wrap", "wrap")
                put("justify-content", "center")
                put("align-items", "center")
                put("gap", "8px 22px")
                put("align-self", "stretch")
                put("padding", "10px 0")

                if (!first) {
                    put("border-top", "1px solid #1b2030")
                }
            }

            content()
        }
    }

    /**
     * One setting: its [label] in small capitals (and with `?dev` its [key]) above its control; a [note] quietly beside
     * the label, as why a look's variant does nothing now (also its tooltip).
     */
    private fun FlowContent.field(label: String, key: String?, note: String? = null, content: FlowContent.() -> Unit) {
        div {
            css {
                put("display", "flex")
                put("flex-direction", "column")
                put("align-items", "flex-start")
                put("gap", "4px")
            }
            note?.let { title = "Does nothing now: $it" }

            div {
                css {
                    put("font-size", "10px")
                    put("letter-spacing", "0.14em")
                    put("text-transform", "uppercase")
                    put("color", "#8a93a8")
                }
                keyed(label = label, key = key)

                note?.let {
                    span {
                        css {
                            put("margin-left", "8px")
                            put("color", "#6b7385")
                            put("font-style", "italic")
                            put("text-transform", "none")
                            put("letter-spacing", "0")
                        }
                        +it
                    }
                }
            }

            content()
        }
    }

    /**
     * The choices of one setting as one strip of small buttons joined, the chosen one (the second of each pair) filled;
     * those at the places in [fixed] only show (not chosen by hand, as custom); [dimmed] faint where it does nothing now
     * (it can still be chosen). [onChoose] with a choice's place.
     */
    private fun FlowContent.segmented(
        options: List<Pair<String, Boolean>>,
        fixed: Set<Int> = emptySet(),
        dimmed: Boolean = false,
        onChoose: (Int) -> Unit,
    ) {
        div {
            css {
                put("display", "inline-flex")
                put("opacity", if (dimmed) "0.45" else "1")
                put("border", "1px solid #3a4152")
                put("border-radius", "6px")
                put("overflow", "hidden")
            }

            options.forEachIndexed { i, (text, chosen) ->
                val shows = i in fixed

                button {
                    css {
                        put("padding", "3px 10px")
                        put("font", "inherit")
                        put("font-size", "13px")
                        put("border", "0")
                        put("cursor", if (shows) "default" else "pointer")

                        if (i > 0) {
                            put("border-left", "1px solid #3a4152")
                        }

                        when {
                            chosen -> {
                                put("color", "#020308")
                                put("background", "#e8ecf4")
                            }

                            shows -> {
                                put("color", "#5c6478")
                                put("background", "transparent")
                            }

                            else -> {
                                put("color", "#c8cfdc")
                                put("background", "transparent")
                            }
                        }
                    }

                    if (shows) {
                        disabled = true
                    } else {
                        onClick { onChoose(i) }
                    }

                    +text
                }
            }
        }
    }

    /** A small quiet button of the drawer's (the song, the way back, the window). */
    private fun FlowContent.smallButton(text: String, onClick: () -> Unit) {
        button {
            css {
                put("padding", "4px 12px")
                put("font", "inherit")
                put("font-size", "13px")
                put("color", "#e8ecf4")
                put("background", "transparent")
                put("border", "1px solid #3a4152")
                put("border-radius", "6px")
                put("cursor", "pointer")
                put("white-space", "nowrap")
            }
            onClick { onClick() }

            +text
        }
    }

    /** A shadow quality's label on its button: `Low`, `High`. */
    private fun shadowsLabel(quality: ShadowQuality): String = when (quality) {
        ShadowQuality.Low -> "Low"
        ShadowQuality.High -> "High"
    }

    /** A preset's label on its button: `Low`, `Medium`, `High`, `Max`. */
    private fun presetLabel(preset: PicturePreset): String = when (preset) {
        PicturePreset.Low -> "Low"
        PicturePreset.Medium -> "Medium"
        PicturePreset.High -> "High"
        PicturePreset.Max -> "Max"
    }

    /** The reflections' label on their button: `Off`, `Low`, `Mid`, `High`. */
    private fun reflectionsLabel(quality: ReflectionQuality): String = when (quality) {
        ReflectionQuality.Off -> "Off"
        ReflectionQuality.Low -> "Low"
        ReflectionQuality.Mid -> "Mid"
        ReflectionQuality.High -> "High"
    }

    /** A fog's label on its button: `Off`, `Low`, `High`. */
    private fun fogLabel(quality: FogQuality): String = when (quality) {
        FogQuality.Off -> "Off"
        FogQuality.Low -> "Low"
        FogQuality.High -> "High"
    }

    private companion object {
        /** What the front lamp's button does, as its tooltip. */
        const val FRONT_HINT = "The front lamp by hand, so the band's shadows stand behind them: amber, red, blue, " +
            "violet, then back to the show's own"

        /** The show's other keys, in a quiet line below the look's controls with `?dev`. */
        const val OTHER_KEYS = "Other keys: q total camera, 1 to 6 players, 0 back to the show's camera, " +
            "the right arrow skips the walk-in"

        /** How often the drawer asks whether its time to go has come, while it is shown, in milliseconds. */
        const val DUE_MS = 250

        /** A pointer event's kind for a mouse (the others: `touch`, `pen`). */
        const val MOUSE = "mouse"

        /** The kind of pointer that sent [event]: [MOUSE], `touch` or `pen`; a mouse where it does not say. */
        fun kindOf(event: Event): String = event.asDynamic().pointerType as? String ?: MOUSE

        /** How often the frame rate is read while the drawer is shown, in milliseconds. */
        const val FPS_MS = 1000
    }
}
