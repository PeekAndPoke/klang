/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.apps.common.BuiltInSongs
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.Fingered
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.FrettingHand
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.Neck
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.StringPlan
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.Tuning
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.planStrings
import io.peekandpoke.klang.viz.liveact.hands.FrettingBench
import io.peekandpoke.kraft.components.NoProps
import io.peekandpoke.kraft.components.PureComponent
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.routing.Router.Companion.router
import io.peekandpoke.kraft.vdom.VDom
import io.peekandpoke.ultra.html.css
import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.html.FlowContent
import kotlinx.html.Tag
import kotlinx.html.div
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

@Suppress("FunctionName")
fun Tag.GuitarHandPage() = comp {
    GuitarHandPage(it)
}

/**
 * The guitar hand's page (`/dev/guitar-hand`, [Nav.devGuitarHand], KLANG-00495 step 3.3): a guitar's neck and the left
 * hand that frets it ([FrettingBench], [FrettingHand]), playing Der Schmetterling's melody guitar (the tag
 * [PART], Skalpell's part) without sound: the song is read first ([readPart], the part's first round: [CYCLES] cycles), then
 * planned as the band plans it ([planStrings] on the guitar's [Tuning.GUITAR]).
 *
 * At the left a panel: play and pause (the space key), the speed, the time (a slider to go anywhere), what the hand
 * does now (the note, its string and fret, the finger, the hand's position), and three sliders to tune the wrist's
 * place by eye. The camera turns with a drag and comes nearer with the wheel. The way back: "Back" or Escape.
 */
class GuitarHandPage(ctx: NoProps) : PureComponent(ctx) {

    private val scope = MainScope()

    /** How many cycles of the song are read so far. */
    private var read: Int by value(0)

    /** What went wrong reading the song; null while nothing did. */
    private var problem: String? by value(null)

    /** The part as planned, once read. */
    private var plucks: List<Fingered>? by value(null)

    private var across: Double by value(FrettingHand.WRIST_ACROSS)
    private var behind: Double by value(FrettingHand.WRIST_BEHIND)
    private var tilt: Double by value(FrettingHand.TILT)

    /** The hand for the plucks and the wrist's place as the sliders have them, made anew only when they change. */
    private var hand: FrettingHand? = null
    private var handKey: List<Any?>? = null

    private val neck = Neck(frets = Tuning.GUITAR.frets)

    /** The hand's bones: one for every hand the sliders make, so the bench keeps its drawing. */
    private val skeleton = HandSkeleton()

    private var playing: Boolean by value(false)
    private var speed: Double by value(0.5)

    /** The part's time where the clock was last set ([setClock]), and the page's time then, in seconds. */
    private var base = 0.0
    private var setAt = 0.0

    /** Redraws the panel's lines a few times a second while it plays. */
    private var ticker: Int? = null

    private val onKey: (Event) -> Unit = { event ->
        val key = (event as? KeyboardEvent)?.takeUnless { it.ctrlKey || it.metaKey || it.altKey }?.key

        when (key) {
            "Escape" -> back()
            " " -> {
                event.preventDefault()
                toggle()
            }
        }
    }

    init {
        lifecycle {
            onMount {
                window.addEventListener("keydown", onKey)
                ticker = window.setInterval({ tick() }, TICK_MS)
                scope.launch { load() }
            }

            onUnmount {
                window.removeEventListener("keydown", onKey)
                ticker?.let { window.clearInterval(it) }
                ticker = null
                scope.cancel()
            }
        }
    }

    /** Reads the song and plans the part; the clock then stands a little before its first note. */
    private suspend fun load() {
        try {
            val song = BuiltInSongs.derSchmetterling
            val strums = readPart(song = song, tags = listOf(PART), cycles = CYCLES) { read = it }
            val planned = planStrings(
                strums = strums,
                now = Double.NEGATIVE_INFINITY,
                before = StringPlan(),
                tuning = Tuning.GUITAR,
                bar = 60.0 / song.rpm,
            ).plucks

            setClock((planned.firstOrNull()?.t ?: 0.0) - LEAD_IN)
            plucks = planned
        } catch (e: CancellationException) {
            // the page went while it read: nothing went wrong
            throw e
        } catch (e: Throwable) {
            console.warn("The guitar hand's page: the song could not be read", e)
            problem = "The song could not be read: ${e.message ?: e::class.simpleName}"
        }
    }

    /** While it plays: the panel drawn anew, and the clock stopped at the part's end. */
    private fun tick() {
        if (!playing) {
            return
        }

        val ready = plucks

        if (ready != null && clock() >= endOf(ready)) {
            setClock(endOf(ready))
            playing = false
        }

        triggerRedraw()
    }

    /** Where the clock ends for [ready]: a little past its last note. */
    private fun endOf(ready: List<Fingered>): Double = (ready.lastOrNull()?.t ?: 0.0) + LEAD_IN

    /** The page's time, in seconds. */
    private fun pageNow(): Double = window.performance.now() / 1000.0

    /** The part's time now: standing, or going on at the speed. */
    private fun clock(): Double = if (playing) base + (pageNow() - setAt) * speed else base

    /** The part's time set to [t] from now on. */
    private fun setClock(t: Double) {
        base = t
        setAt = pageNow()
    }

    /** Plays or pauses; played at the part's end, it plays from the start again. */
    private fun toggle() {
        val ready = plucks

        setClock(clock())

        if (!playing && ready != null && clock() >= endOf(ready)) {
            setClock((ready.firstOrNull()?.t ?: 0.0) - LEAD_IN)
        }

        playing = !playing
    }

    /** To the show, the address's switches kept (`?dev`). */
    private fun back() {
        router.navToUri("/${window.location.search}")
    }

    /** The hand for [plucks] with the wrist where the sliders have it. */
    private fun handFor(plucks: List<Fingered>): FrettingHand {
        val key = listOf(plucks, across, behind, tilt)
        val made = hand

        if (made != null && handKey == key) {
            return made
        }

        return FrettingHand(
            plucks = plucks,
            neck = neck,
            skeleton = skeleton,
            wristAcross = across,
            wristBehind = behind,
            tilt = tilt,
        ).also {
            hand = it
            handKey = key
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
                put("background", "#262a34")
            }

            val ready = plucks

            if (ready != null) {
                FrettingBench(hand = handFor(ready), neck = neck, clock = { clock() })
            }

            panel(ready)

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

    /** The panel at the left: reading, or the controls and what the hand does. */
    private fun FlowContent.panel(ready: List<Fingered>?) {
        benchPanel {
            benchTitle("Guitar hand")
            div {
                css {
                    put("color", "#a8b0c0")
                    put("margin-bottom", "8px")
                }
                +"Der Schmetterling, the melody guitar (Skalpell), the left hand alone. No sound."
            }

            val trouble = problem

            when {
                trouble != null -> div { +trouble }
                ready == null -> div { +"Reading the song: cycle $read of $CYCLES" }
                else -> controls(ready)
            }
        }
    }

    private fun FlowContent.controls(ready: List<Fingered>) {
        val now = clock()
        val end = endOf(ready)

        benchHeading("Play")
        benchRow {
            benchChip(text = if (playing) "Pause" else "Play", marked = playing, dimmed = false) { toggle() }
            benchChip(text = "From the start", marked = false, dimmed = false) {
                setClock((ready.firstOrNull()?.t ?: 0.0) - LEAD_IN)
                triggerRedraw()
            }
        }
        benchRow {
            for (choice in SPEEDS) {
                benchChip(text = "${choice}x", marked = speed == choice, dimmed = false) {
                    setClock(clock())
                    speed = choice
                }
            }
        }
        benchSlider(label = "time", value = now.coerceIn(0.0, end), min = 0.0, max = end, step = 0.01, digits = 1) {
            setClock(it)
            triggerRedraw()
        }

        benchHeading("Now")

        val i = ready.indexOfLast { it.t <= now }
        val pluck = ready.getOrNull(i)

        if (pluck == null) {
            div { +"Before the first note" }
        } else {
            val stops = pluck.grip.stops.joinToString(", ") { stop ->
                val finger = if (stop.fret == 0) "open" else "finger ${stop.fret - pluck.grip.position + 1}"

                "${STRING_NAMES.getOrElse(stop.string) { "string ${stop.string}" }} fret ${stop.fret} ($finger)"
            }

            div { +"Note ${i + 1} of ${ready.size}: ${pluck.strum.all.joinToString(" ") { noteName(it) }}" }
            div { +stops.ifEmpty { "(left out)" } }
            div { +"Hand in position ${pluck.grip.position}" }
        }

        benchHeading("Wrist (to tune by eye)")
        benchSlider(label = "across", value = across, min = 0.0, max = 0.2, step = 0.001, digits = 3) { across = it }
        benchSlider(label = "behind", value = behind, min = -0.04, max = 0.14, step = 0.001, digits = 3) { behind = it }
        benchSlider(label = "tilt", value = tilt, min = 0.0, max = 1.6, step = 0.01, digits = 2) { tilt = it }
    }

    private companion object {
        /** The melody guitar's tag in Der Schmetterling. */
        const val PART = "guitar1"

        /**
         * How many cycles are read. The song has no end: these are its count-in (2 cycles) and the melody guitar's
         * first round (it plays 160 cycles, rests 64 and plays 32); after that its arrangement repeats, though not note
         * for note.
         */
        const val CYCLES = 258

        /** The clock starts this long before the first note, and runs this long past the last. */
        const val LEAD_IN = 1.0

        val SPEEDS = listOf(0.1, 0.25, 0.5, 1.0)

        /** How often the panel's lines are drawn anew while it plays, in milliseconds. */
        const val TICK_MS = 100

        /** The guitar's strings by name, the lowest first. */
        val STRING_NAMES = listOf("E", "A", "D", "G", "B", "e")

        private val NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

        /** A midi note's name with its octave (60 is C4). */
        fun noteName(midi: Int): String {
            val pitch = ((midi % 12) + 12) % 12

            return "${NAMES[pitch]}${(midi - pitch) / 12 - 1}"
        }
    }
}
