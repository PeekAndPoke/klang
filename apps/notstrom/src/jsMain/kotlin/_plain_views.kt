/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.apps.common.BrowserCheck
import io.peekandpoke.klang.apps.common.FrameStats
import io.peekandpoke.klang.apps.common.MachineScore
import io.peekandpoke.klang.audio_engine.KlangBenchmark
import io.peekandpoke.klang.viz.liveact.Readiness
import io.peekandpoke.ultra.html.css
import io.peekandpoke.ultra.html.onChange
import io.peekandpoke.ultra.html.onClick
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.button
import kotlinx.html.div
import kotlinx.html.input
import kotlinx.html.label
import kotlinx.html.span
import kotlinx.html.title
import org.w3c.dom.HTMLInputElement
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Notstrom's few views. The screens before the show look through the fence (the maintainer chose it, 2026-12-11):
// the wall behind it lit by a lamp on the floor, breathing, warm amber for what leads
// (a screen's kicker, the meters), a pale pill for the one action, quiet links for the others. The backdrop's
// layers are drawn by the page's own CSS (`index_template.html`, the `ns-` classes); these views place them.

/** A screen's leading line: a test's name, the result's verdict. */
private const val LEAD_SIZE = "clamp(calc(20 * var(--u)), 2.6vw, calc(44 * var(--u)))"

/** The amber of what leads: a kicker, a meter's lit marks, the progress. */
const val AMBER = "#e3a067"

/**
 * How the wall behind the fence is lit on a screen: its lamp's [glow] (1 as made; the start's 0.88 since the
 * torches), and whether anything on it moves ([moving]: the lamp's breathing and flicker, the torches' flames). The
 * machine test's walls are still: the picture test's lies over the
 * stage while its frames are counted, and a moving layer over it is drawn anew with every frame (with the band's
 * blurred shadows on it as well, it took a machine of 60 frames a second down to 6 in the test, 2026-12-11; the
 * shadows are gone from every screen since, the maintainer's wish); the sound test times the engine on the page's
 * own thread, which nothing moving should share (its level meter stands still too).
 */
enum class ScreenLight(val glow: Double, val moving: Boolean) {
    // a little darker since the torches stand before it (the maintainer, 2026-12-11)
    Start(glow = 0.88, moving = true),
    Sound(glow = 0.68, moving = false),
    Picture(glow = 0.9, moving = false),
    Result(glow = 0.82, moving = true),
}

/** The gap from the leading line to the body, and between the body's parts. */
private const val BODY_GAP = "calc(18 * var(--u))"

/** The gap above the action (the screen's button). */
private const val ACTION_GAP = "calc(44 * var(--u))"

/**
 * A screen before the show, over the whole page: the band's mark at the top ([mark], placed by the page's size, the
 * same on every screen, so nothing jumps between them), and [content] below it, its middle at 60 percent of the
 * height: a grid keeps the mark's band (and a little air) free above, and below it a band that puts the middle row's
 * centre there. Content taller than the room starts right under the mark ("safe" centring) and runs on down.
 * [marked] false leaves the mark out, and the content where it stands with it (the quiet line on the black while the
 * show gets ready).
 */
fun FlowContent.notstromScreen(marked: Boolean = true, light: ScreenLight = ScreenLight.Start, content: FlowContent.() -> Unit) {
    val top = "calc(${markBottom()} + 4vh)"

    div {
        css {
            put("position", "absolute")
            put("inset", "0")
            put("z-index", "10")
            put("background", "#020308")
            put("display", "grid")
            // the middle row's centre at 60vh: (top + 100vh - bottom) / 2 = 60vh; on a short window (under 900px) the
            // bottom row gives its room to the words, so what a screen holds fits without scrolling
            put("grid-template-rows", "$top 1fr max(0px, min(calc($top - 20vh), calc(100vh - 760px)))")
            put("overflow", "hidden")
            // the backdrop's blends stay inside the screen, never with the stage drawn under it
            put("isolation", "isolate")
        }

        // the quiet line on the black while the show gets ready has no wall: the black stays black
        if (marked) {
            backdrop(light)
            mark()
        }

        div {
            css {
                put("grid-row", "2")
                put("align-self", "safe center")
                put("justify-self", "center")
                put("display", "flex")
                put("flex-direction", "column")
                put("align-items", "center")
                put("padding", "0 calc(16 * var(--u))")
                put("text-align", "center")
            }

            content()
        }
    }
}

/** The wall behind the fence, lit as [light] says: the layers of the page's CSS, one over the other, under the words. */
private fun FlowContent.backdrop(light: ScreenLight) {
    div(classes = if (light.moving) "ns-wall ns-flicker" else "ns-wall") {
        css {
            put("opacity", "${light.glow}")
            put("--glow", "${light.glow}")
        }
    }

    if (light.moving) {
        // the lamp's light slowly up and down: the wall once more, its own opacity breathing
        div(classes = "ns-wall ns-breathe") {}
    }

    div(classes = "ns-wire") {}
    div(classes = "ns-lit") {}
    div(classes = "ns-floor") {}
    div(classes = "ns-edge") {}

    torch(side = "ns-torch-l", moving = light.moving)
    torch(side = "ns-torch-r", moving = light.moving)

    div(classes = "ns-vignette") {}
}

/**
 * One of the two torches on the floor before the fence, like the show's (the maintainer, 2026-12-11): its glow, the
 * flame, the cup's lit rim, the cup, the pole, its foot and its shadow from the lamp in the middle, drawn by the page's
 * CSS (`ns-torch`). The flame flickers only where the wall moves ([moving]): the machine test's screens stay still.
 */
private fun FlowContent.torch(side: String, moving: Boolean) {
    div(classes = "ns-torch $side") {
        div(classes = "ns-torch-glow") {}
        div(classes = if (moving) "ns-torch-flame ns-flame-moving" else "ns-torch-flame") {}
        div(classes = "ns-torch-rim") {}
        div(classes = "ns-torch-cup") {}
        div(classes = "ns-torch-pole") {}
        div(classes = "ns-torch-foot") {}
        div(classes = "ns-torch-shadow") {}
    }
}

/**
 * A screen's kicker: a short line in amber capitals above what leads it (the programme's name, the test's step); after
 * it, where there is a [release], the app's version as it is written: the first part of the release's name
 * (`v0.9.5.3-<revision>`), the whole name when the mouse rests on it.
 */
fun FlowContent.kicker(text: String, release: String? = null) {
    div {
        css {
            put("font-size", "max(10px, calc(12 * var(--u)))")
            put("letter-spacing", "0.32em")
            put("text-transform", "uppercase")
            put("color", AMBER)
            put("margin-bottom", "calc(12 * var(--u))")
        }
        +text

        if (release != null) {
            +" "
            span {
                css { put("text-transform", "none") }
                title = release
                +release.substringBefore('-')
            }
        }
    }
}

/** A small diamond, the chain link's: [lit] filled in amber, else its outline only. */
fun FlowContent.diamond(lit: Boolean, size: Int = 9) {
    div {
        css {
            put("width", "calc($size * var(--u))")
            put("height", "calc($size * var(--u))")
            put("box-sizing", "border-box")
            put("transform", "rotate(45deg) scaleY(1.15)")
            put("border", "1.2px solid $AMBER")
            put("background", if (lit) AMBER else "transparent")
            put("flex", "none")
        }
    }
}

/** A quiet action: underlined words, for what stands beside the screen's one button. */
fun FlowContent.quietLink(text: String, onClick: () -> Unit) {
    button(classes = "ns-quiet") {
        css {
            put("padding", "calc(12 * var(--u)) calc(4 * var(--u))")
            put("font", "inherit")
            put("font-size", "max(10px, calc(16 * var(--u)))")
            put("letter-spacing", "0.02em")
            put("background", "transparent")
            put("border", "0")
            put("cursor", "pointer")
        }
        onClick { onClick() }

        +text
    }
}

/**
 * A small quiet note under a screen's actions, above the stage's edge (the warning of the sound and the flashing; it
 * stood at the screen's foot, under the edge, until the maintainer wanted nothing there, 2026-12-11).
 */
fun FlowContent.footNote(text: String) {
    div {
        css {
            put("margin-top", "calc(22 * var(--u))")
            put("text-align", "center")
            put("font-size", "max(10px, calc(13 * var(--u)))")
            put("color", "#a3abbd")
        }
        +text
    }
}

/**
 * [content] (a screen) seen by [share], from 0 to 1, while the show's opening fades it ([OpeningFade]); it takes no
 * clicks then. Nothing at all where nothing of it is seen.
 */
fun FlowContent.faded(share: Double, content: FlowContent.() -> Unit) {
    if (share <= 0.0) {
        return
    }

    div {
        css {
            put("position", "absolute")
            put("inset", "0")
            put("z-index", "10")
            put("opacity", "$share")
            put("pointer-events", "none")
        }

        content()
    }
}

/**
 * The black over the stage while the show's opening fades it ([OpeningFade]), seen by [share], from 0 to 1. The stage
 * under it keeps its size and is really drawn; the black takes no clicks.
 */
fun FlowContent.blackLayer(share: Double) {
    if (share <= 0.0) {
        return
    }

    div {
        css {
            put("position", "absolute")
            put("inset", "0")
            put("background", "#020308")
            put("opacity", "$share")
            put("pointer-events", "none")
        }
    }
}

/** The leading line of a screen. */
fun FlowContent.leadLine(text: String) {
    div {
        css {
            put("font-size", LEAD_SIZE)
            put("font-weight", "600")
            put("letter-spacing", "0.02em")
            put("color", "#e6eaf2")
            put("text-shadow", "0 2px calc(24 * var(--u)) rgba(0,0,0,0.8)")
        }
        +text
    }
}

/** The songs of a programme by their [titles], in the order they are played, on one line between diamonds. */
fun FlowContent.songList(titles: List<String>) {
    div {
        css {
            put("display", "flex")
            put("flex-wrap", "wrap")
            put("justify-content", "center")
            put("align-items", "center")
            put("column-gap", "calc(18 * var(--u))")
            put("row-gap", "calc(6 * var(--u))")
            put("font-size", "clamp(max(11px, calc(17 * var(--u))), 1.5vw, calc(22 * var(--u)))")
            put("letter-spacing", "0.03em")
            put("color", "#e6eaf2")
        }

        titles.forEachIndexed { index, title ->
            if (index > 0) {
                diamond(lit = false)
            }

            div { +title }
        }
    }
}

/** Body text, under the leading line or a part before; [color] where it stands out (a result, a problem). */
fun FlowContent.bodyText(color: String = "#8a93a8", content: FlowContent.() -> Unit) {
    div {
        css {
            put("margin-top", BODY_GAP)
            put("max-width", "36em")
            put("font-size", "max(10px, calc(16 * var(--u)))")
            put("color", color)
        }

        content()
    }
}

/**
 * A screen's action: a pill to press, [primary] pale with the lamp's halo and a play mark, else outlined. The one
 * that starts the show is the primary one.
 */
fun FlowContent.actionButton(text: String, primary: Boolean = true, disabled: Boolean = false, onClick: () -> Unit) {
    button(classes = if (primary && !disabled) "ns-start" else null) {
        this.disabled = disabled
        css {
            put("display", "inline-flex")
            put("align-items", "center")
            put("justify-content", "center")
            put("gap", "calc(14 * var(--u))")
            put("min-width", "calc(180 * var(--u))")
            put("padding", if (primary) "calc(20 * var(--u)) calc(52 * var(--u)) calc(20 * var(--u)) calc(44 * var(--u))" else "calc(18 * var(--u)) calc(36 * var(--u))")
            put("font", "inherit")
            put("font-size", "max(11px, calc(19 * var(--u)))")
            put("font-weight", "600")
            put("letter-spacing", "0.02em")
            put("border-radius", "calc(999 * var(--u))")
            put("cursor", if (disabled) "default" else "pointer")

            if (primary) {
                put("color", "#120a05")
                put("background", if (disabled) "#6b7385" else "#f1ece4")
                put("border", "0")
            } else {
                put("color", "#e8ecf4")
                put("background", "rgba(4,5,10,0.55)")
                put("border", "1px solid rgba(230,234,242,0.35)")
            }
        }
        onClick { onClick() }

        if (primary) {
            // the play mark: a triangle of borders
            div {
                css {
                    put("width", "0")
                    put("height", "0")
                    put("border-top", "calc(8 * var(--u)) solid transparent")
                    put("border-bottom", "calc(8 * var(--u)) solid transparent")
                    put("border-left", "calc(13 * var(--u)) solid #120a05")
                }
            }
        }

        +text
    }
}

/** The screen's actions, side by side, [ACTION_GAP] under what stands above them ([gap] where that is closer). */
fun FlowContent.actions(gap: String = ACTION_GAP, content: FlowContent.() -> Unit) {
    div {
        css {
            put("margin-top", gap)
            put("display", "flex")
            put("justify-content", "center")
            put("align-items", "center")
            // three buttons on the start screen: on a narrow window they go onto a second line
            put("flex-wrap", "wrap")
            put("gap", "calc(16 * var(--u))")
        }

        content()
    }
}

/** A small flat button, for the drawer: [primary] light on dark, else outlined. */
fun FlowContent.plainButton(text: String, primary: Boolean = true, disabled: Boolean = false, onClick: () -> Unit) {
    button {
        this.disabled = disabled
        css {
            put("padding", "calc(8 * var(--u)) calc(20 * var(--u))")
            put("font", "inherit")
            put("font-size", "max(10px, calc(15 * var(--u)))")
            put("border-radius", "calc(6 * var(--u))")
            put("cursor", if (disabled) "default" else "pointer")

            if (primary) {
                put("color", "#020308")
                put("background", if (disabled) "#6b7385" else "#e8ecf4")
                put("border", "0")
            } else {
                put("color", "#e8ecf4")
                put("background", "transparent")
                put("border", "1px solid #6b7385")
            }
        }
        onClick { onClick() }

        +text
    }
}

/** The studio's warning outside desktop Chrome ([BrowserCheck]), with its two answers. */
fun FlowContent.browserWarning(asked: BrowserCheck.Warning, onContinue: () -> Unit, onNotNow: () -> Unit) {
    leadLine(asked.headline)
    bodyText { +asked.text }

    actions {
        actionButton(text = BrowserCheck.CONTINUE, onClick = onContinue)
        actionButton(text = BrowserCheck.NOT_NOW, primary = false, onClick = onNotNow)
    }
}

/** The sound test as it runs: the round and the voices the engine renders, climbing, with a bar to the full mark. */
fun FlowContent.soundTest(progress: KlangBenchmark.Progress?) {
    val voices = progress?.activeVoices ?: 0
    val round = progress?.let { min(it.currentIteration + 1, it.totalIterations) } ?: 1
    val rounds = progress?.totalIterations ?: 1

    kicker("The machine test · 1 of 2")
    leadLine("Checking the sound")
    levelMeter(share = voices.toDouble() / MachineScore.FULL_VOICES)

    div {
        css {
            put("margin-top", BODY_GAP)
            put("display", "flex")
            put("align-items", "baseline")
            put("gap", "calc(12 * var(--u))")
            put("font-variant-numeric", "tabular-nums")
        }

        div {
            css {
                put("font-size", "clamp(calc(48 * var(--u)), 5vw, calc(72 * var(--u)))")
                put("font-weight", "700")
                put("line-height", "1")
                put("color", "#e6eaf2")
            }
            +"$voices"
        }

        div {
            css {
                put("font-size", "max(11px, calc(19 * var(--u)))")
                put("color", "#c9cfdb")
            }
            +"PS, the engine's power"
        }
    }

    marks(lit = round, of = rounds, gap = "calc(10 * var(--u))", size = 12)
    bodyText(color = "#a3abbd") { +"Round $round of $rounds" }
    bodyText(color = "#c9cfdb") { +"How many voices this machine's engine renders in time." }
}

/** A row of [of] diamonds, the first [lit] of them filled: the rounds, a score's tenths. */
fun FlowContent.marks(lit: Int, of: Int, gap: String = "calc(5 * var(--u))", size: Int = 9) {
    div {
        css {
            put("margin-top", "calc(14 * var(--u))")
            put("display", "flex")
            put("justify-content", "center")
            put("gap", gap)
        }

        repeat(of) { index ->
            diamond(lit = index < lit, size = size)
        }
    }
}

/** The sound test's level: a row of bars that pulse, lit in amber up to [share] (0 to 1) of the row. */
private fun FlowContent.levelMeter(share: Double) {
    val bars = 24
    val lit = (bars * share.coerceIn(0.0, 1.0)).roundToInt()

    div {
        css {
            put("margin-top", "calc(26 * var(--u))")
            put("display", "flex")
            put("align-items", "flex-end")
            put("gap", "calc(7 * var(--u))")
            put("height", "calc(90 * var(--u))")
        }

        repeat(bars) { index ->
            // a still pattern of heights, so the row looks like a level, not a ramp
            val high = 22 + 66 * abs(sin(index * 0.9) * cos(index * 0.37))

            div {
                css {
                    put("width", "calc(6 * var(--u))")
                    put("height", "calc(${high.roundToInt()} * var(--u))")
                    put("border-radius", "calc(3 * var(--u))")
                    put("background", if (index < lit) AMBER else "rgba(227,160,103,0.25)")
                }
            }
        }
    }
}

/**
 * The picture test as it runs, [tenths] of it done (0 to 10): the stage is drawn behind this screen, not seen. Where
 * it is [paused] (the window lost the focus, or the page is hidden: nothing is drawn then), it says so and how to go on.
 */
fun FlowContent.pictureTest(tenths: Int, paused: Boolean) {
    kicker("The machine test · 2 of 2")
    leadLine("Checking the picture")
    progressBar(share = tenths / 10.0)
    bodyText(color = "#c9cfdb") {
        +if (paused) {
            "Paused while this window is in the background. Click here to go on."
        } else {
            "How fast this machine draws the stage, for a few seconds."
        }
    }
}

/**
 * Everything before the show (or, with a [kicker], before the picture test) as it gets ready: [what] is under way, one bar
 * over all of it.
 */
fun FlowContent.gettingReady(share: Double, what: String, kicker: String? = null) {
    kicker?.let { kicker(it) }
    leadLine("Getting ready")
    bodyText { +what }
    progressBar(share = share)
}

/** What is under way while the show gets ready, in the page's words. */
fun wordsFor(part: Readiness.Part): String = when (part) {
    Readiness.Part.Figures -> "The band is on its way"
    Readiness.Part.Stage -> "The stage and its lands are built"
    Readiness.Part.Band -> "The band tunes its instruments"
    Readiness.Part.Shaders -> "The lights are set"
    Readiness.Part.Pictures -> "A last look around"
}

/** A thin bar, filled to [share] (0 to 1). */
fun FlowContent.progressBar(share: Double) {
    div {
        css {
            put("margin-top", BODY_GAP)
            put("width", "18em")
            put("max-width", "100%")
            put("height", "calc(3 * var(--u))")
            put("border-radius", "2px")
            put("background", "rgba(227,160,103,0.2)")
        }

        div {
            css {
                put("height", "100%")
                put("border-radius", "2px")
                put("width", "${(100.0 * share.coerceIn(0.0, 1.0)).roundToInt()}%")
                put("background", AMBER)
                put("box-shadow", "0 0 calc(10 * var(--u)) rgba(232,140,60,0.8)")
            }
        }
    }
}

/**
 * The choices made right before the show starts, one under the other, in the body's size and close above the button
 * that starts it: without the stroboscope, and fullscreen. [strobe] true: the stroboscope flashes; [fullscreen] true:
 * the show starts in fullscreen.
 */
fun FlowContent.showOptions(
    strobe: Boolean,
    fullscreen: Boolean,
    onStrobe: (Boolean) -> Unit,
    onFullscreen: (Boolean) -> Unit,
    onTestAgain: (() -> Unit)? = null,
) {
    div {
        css {
            put("margin-top", "calc(20 * var(--u))")
            put("display", "flex")
            put("flex-wrap", "wrap")
            put("justify-content", "center")
            put("align-items", "center")
            put("gap", "calc(14 * var(--u))")
        }

        // short (the maintainer, 2026-12-11); the start screen's note says the show flashes
        toggle(text = "No flashing lights", checked = !strobe) { onStrobe(!it) }
        toggle(text = "Use fullscreen", checked = fullscreen, onChange = onFullscreen)
        // a kept result's quiet way to measure anew, in this row: the start's button stays alone in the middle (the
        // maintainer, 2026-12-11)
        onTestAgain?.let { again -> quietLink(text = TEST_AGAIN, onClick = again) }
    }
}

/** A choice before the show: a checkbox with its [text] in a pill, told of each change. */
private fun FlowContent.toggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    label {
        css {
            put("display", "flex")
            put("align-items", "center")
            put("gap", "calc(12 * var(--u))")
            put("padding", "calc(12 * var(--u)) calc(20 * var(--u))")
            put("border-radius", "calc(999 * var(--u))")
            put("border", "1px solid rgba(230,234,242,0.25)")
            put("background", "rgba(4,5,10,0.6)")
            put("color", "#c9cfdb")
            put("font-size", "max(10px, calc(15 * var(--u)))")
            put("cursor", "pointer")
        }

        input(type = InputType.checkBox) {
            this.checked = checked
            css {
                put("accent-color", AMBER)
                put("width", "calc(18 * var(--u))")
                put("height", "calc(18 * var(--u))")
                put("margin", "0")
            }
            onChange { event -> onChange((event.target as? HTMLInputElement)?.checked == true) }
        }

        +text
    }
}

/** A checkbox with its [text], told of each change. */
fun FlowContent.plainCheckbox(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    label {
        css {
            put("display", "flex")
            put("align-items", "center")
            put("gap", "calc(8 * var(--u))")
            put("color", "#8a93a8")
            put("font-size", "max(10px, calc(16 * var(--u)))")
            put("cursor", "pointer")
        }

        input(type = InputType.checkBox) {
            this.checked = checked
            onChange { event -> onChange((event.target as? HTMLInputElement)?.checked == true) }
        }

        +text
    }
}

/**
 * The tests' result: the sentence, the three numbers (under the picture's its frames and the quality chosen,
 * [quality]; when it was measured, [measured], is their tooltip: no line of its own, so nothing stands below the
 * stage's edge, the maintainer, 2026-12-11), the choices made before the show ([options], with a kept result's way to
 * test again), and the button that starts it. All of it a little smaller than the other screens' words ([RESULT_U]),
 * so it keeps its distance from the name above.
 */
fun FlowContent.testResult(
    voices: Int,
    frames: FrameStats,
    score: MachineScore,
    quality: String,
    measured: String? = null,
    options: FlowContent.() -> Unit,
    onStart: () -> Unit,
) {
    div {
        css {
            put("--u", RESULT_U)
            put("display", "flex")
            put("flex-direction", "column")
            put("align-items", "center")
        }

        resultBody(voices = voices, frames = frames, score = score, quality = quality, measured = measured)
        options()

        actions(gap = "calc(20 * var(--u))") {
            actionButton(text = "Start the show", onClick = onStart)
        }
    }
}

/**
 * The result's unit of size: the page's base unit (`--u0`, `index_template.html`'s `:root`, where `--u` is set to it)
 * times 0.88 (the maintainer, 2026-12-11: "make the content a little smaller, so that the distance between the header
 * and 'this machine' gets a bit bigger").
 */
private const val RESULT_U = "calc(0.88 * var(--u0))"

/** The result's kicker, its sentence and its three numbers. */
private fun FlowContent.resultBody(voices: Int, frames: FrameStats, score: MachineScore, quality: String, measured: String?) {
    kicker("This machine")
    leadLine(score.verdict)

    // the three numbers side by side, the score in the middle and warm; no lines round them (the maintainer, 2026-12-11)
    div {
        css {
            put("margin-top", "calc(20 * var(--u))")
            put("display", "grid")
            // the score's column only as wide as it needs, the outer two sharing the rest alike (so the score stays in
            // the middle and the details keep to one line where the room allows)
            put("grid-template-columns", "minmax(0, 1fr) auto minmax(0, 1fr)")
            // between the torches (a quarter of the width out from the middle, `ns-torch`), clear of their cups and
            // a little more: the outer numbers ran into them (the maintainer, 2026-12-13)
            put("width", "min(900px, 92vw, var(--ns-between-torches))")
            // four rows the columns share (subgrid): the labels, the numbers (centred in theirs), the diamonds and the
            // details each on one line across the three (the maintainer, 2026-12-11), though the score's number is the
            // bigger
            put("grid-template-rows", "repeat(4, auto)")
            put("row-gap", "calc(8 * var(--u))")
        }

        measured?.let {
            attributes["title"] = it
            attributes["aria-label"] = it
        }

        resultColumn(label = "Sound", value = score.sound.roundToInt(), detail = "$voices PS")
        // the score's tier in place of "of 100" (the maintainer, 2026-12-11)
        resultColumn(label = "Score", value = score.combined, detail = score.tier, main = true)
        // the picture's detail with the picture the show starts with (trimmed by the maintainer, 2026-12-11)
        resultColumn(label = "Picture", value = score.picture.roundToInt(), detail = "${frames.fps.roundToInt()} fps, $quality")
    }
}

/** The quiet button in a kept result's row of choices: both tests run again, and their result is kept instead. */
const val TEST_AGAIN = "Run the machine test again"

/**
 * One of the result's numbers: its [label], its [value] (of 100) big with ten diamonds under it, its [detail]; [main]:
 * the score, warm, its detail its tier in amber capitals.
 */
private fun FlowContent.resultColumn(label: String, value: Int, detail: String, main: Boolean = false) {
    div {
        css {
            put("display", "grid")
            put("grid-row", "span 4")
            put("grid-template-rows", "subgrid")
            put("justify-items", "center")
            put("align-items", "start")
            // little at the sides: the room between the torches goes to the details, on one line where it can
            put("padding", "calc(14 * var(--u)) calc(4 * var(--u))")
            put("font-variant-numeric", "tabular-nums")
        }

        div {
            css {
                put("font-size", "max(10px, calc(12 * var(--u)))")
                put("letter-spacing", "0.24em")
                put("text-transform", "uppercase")
                put("color", "#a3abbd")
            }
            +label
        }

        div {
            css {
                put("font-size", if (main) "clamp(calc(52 * var(--u)), 5vw, calc(76 * var(--u)))" else "clamp(calc(40 * var(--u)), 3.8vw, calc(56 * var(--u)))")
                put("font-weight", "700")
                // centred in the row the three share (the maintainer, 2026-12-11: on one baseline it looked odd)
                put("line-height", "1")
                put("align-self", "center")
                put("color", if (main) "#f3c9a0" else "#e6eaf2")
            }
            +"$value"
        }

        marks(lit = (value / 10.0).roundToInt(), of = 10)

        div {
            css {
                if (main) {
                    // the tier: in the kicker's amber capitals
                    put("font-size", "max(10px, calc(13 * var(--u)))")
                    put("letter-spacing", "0.2em")
                    put("text-transform", "uppercase")
                    put("color", AMBER)
                } else {
                    put("font-size", "max(10px, calc(14 * var(--u)))")
                    put("color", "#a3abbd")
                }
            }
            +detail
        }
    }
}
