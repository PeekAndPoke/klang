/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.ultra.html.css
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.html.FlowContent
import kotlinx.html.div
import kotlinx.html.span
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement

// The band's mark on the screens before the show: the name MØRTSTØN as a banner in the upper part of the page, and
// `powered by klangmotor` close under it, right-aligned to the N, the two read as one mark. The name is set in the
// band's font, served with the page ([NAME_FONTS]); the credit in the page's system fonts. What the placing needs of
// each is measured once in the page (after the band's font has loaded, [whenNameFontReady]), so the credit's right
// edge meets the name's on every machine.

/** The page's fonts (as index_template.html sets them for the body). */
const val PAGE_FONTS = "system-ui, -apple-system, \"Segoe UI\", sans-serif"

/** The band's font (the maintainer, 2026-12-11: New Rocker), served with the page; the page's own where it did not load. */
const val NAME_FONT = "New Rocker"

/** The name's fonts, the band's first. */
const val NAME_FONTS = "\"$NAME_FONT\", $PAGE_FONTS"

/** How long the page waits for the band's font before it shows itself without it, in milliseconds. */
private const val NAME_FONT_WAIT_MS = 2500

/**
 * The fonts the name is drawn and measured in: [NAME_FONTS] where the band's font had loaded when the page showed
 * itself, else the page's own for this visit (a font that comes later would swap in under a mark placed without it).
 */
private var nameFonts: String = PAGE_FONTS

/**
 * Calls [then] once the band's font has loaded (the mark measures it once, at its first drawing), or after
 * [NAME_FONT_WAIT_MS] where it has not, or at once where the browser cannot tell.
 */
fun whenNameFontReady(then: () -> Unit) {
    var done = false

    fun once(loaded: Boolean) {
        if (!done) {
            done = true

            if (loaded) {
                nameFonts = NAME_FONTS
            }

            then()
        }
    }

    val fonts = document.asDynamic().fonts

    // where the browser cannot tell, the name asks for the band's font all the same, and is measured with it
    if (fonts == null || fonts == undefined || fonts.load == undefined) {
        once(loaded = true)

        return
    }

    // the load gives the faces it loaded: none where the font is not there
    fonts.load("1em \"$NAME_FONT\"").then(
        { faces: dynamic -> once(loaded = (faces?.length as? Number)?.toInt()?.let { it > 0 } == true) },
        { _: dynamic -> once(loaded = false) },
    )
    window.setTimeout({ once(loaded = false) }, NAME_FONT_WAIT_MS)
}

/**
 * The name's size: about three quarters of the window's width from its first letter to its last, but no more than the
 * window's height allows (the screens under it must fit without scrolling), within bounds.
 */
private const val NAME_SIZE = "clamp(40px, min(10.6vw, 17vh), 260px)"

/** The name's letter-spacing, of its size. */
private const val NAME_SPACING = 0.08

/** The band's name, as the mark measures it. */
private const val NAME = "MØRTSTØN"

/** The name's weight: the band's font has one, its regular (a bold of it would only be faked by the browser). */
private const val NAME_WEIGHT = 400

/** The credit's size, of the name's; never under [CREDIT_LEAST], so a small window can still read it. */
private const val CREDIT_SIZE = 0.085

/** The credit's smallest size. */
private const val CREDIT_LEAST = "13px"

/** The credit's letter-spacing, of its own size. */
private const val CREDIT_SPACING = 0.1

/** Where the name's capitals begin, from the top: a share of the window's height. */
private const val NAME_TOP_VH = 17.0

/**
 * Where the screens' layout takes the name's capitals to begin, from the top: the name's place before it moved down
 * (the maintainer, 2026-12-11: "move the header down a bit but keep all other elements in place"), so the screens'
 * words stay where they were ([markBottom]).
 */
private const val LAYOUT_TOP_VH = 14.0

/** The gap from the name's baseline to the top of the credit's tall letters, of the name's cap height. */
private const val CREDIT_GAP = 0.14

/**
 * What the placing needs of the page's fonts, each of the font's size: the line's ascent and descent, the height of a
 * capital (and of the credit's tall letters), how far the name's ink reaches under its baseline (the band's font
 * swings its N's tail low), how far the name's last letter's ink stays short of its advance on the right, and how far
 * the r's ink runs past its own. Measured on a canvas, once; where the browser does not tell, values of a common sans.
 */
private class MarkFont(
    val ascent: Double,
    val descent: Double,
    val cap: Double,
    val inkBelow: Double,
    val nBearing: Double,
    val creditAscent: Double,
    val creditDescent: Double,
    val creditTall: Double,
    val rOverhang: Double,
) {
    /** Where the capitals begin in a line of height 1 (the font's line centred in it), of the size. */
    val capTop: Double get() = (1 - ascent - descent) / 2 + ascent - cap

    /** Where the baseline lies in a line of height 1, of the size. */
    val baseline: Double get() = (1 - ascent - descent) / 2 + ascent

    /** Where the credit's tall letters begin in its line of height 1, of its size. */
    val creditTallTop: Double get() = (1 - creditAscent - creditDescent) / 2 + creditAscent - creditTall

    companion object {
        val measured: MarkFont by lazy { measure() }

        private fun measure(): MarkFont {
            val ctx = (document.createElement("canvas") as HTMLCanvasElement).getContext("2d") as? CanvasRenderingContext2D
                ?: return fallback

            // the name's values in the name's fonts, the credit's in the page's
            fun of(fonts: String, weight: Int, text: String, read: (dynamic) -> Double?): Double? {
                ctx.font = "$weight 1000px $fonts"

                // NaN-guard: what the browser does not tell is no number
                return read(ctx.measureText(text).asDynamic())?.takeIf { it == it }?.div(1000)
            }

            fun advance(m: dynamic): Double? = (m.width as? Number)?.toDouble()
            fun right(m: dynamic): Double? = (m.actualBoundingBoxRight as? Number)?.toDouble()

            return MarkFont(
                ascent = of(nameFonts, NAME_WEIGHT, "N") { (it.fontBoundingBoxAscent as? Number)?.toDouble() } ?: fallback.ascent,
                descent = of(nameFonts, NAME_WEIGHT, "N") { (it.fontBoundingBoxDescent as? Number)?.toDouble() } ?: fallback.descent,
                cap = of(nameFonts, NAME_WEIGHT, "N") { (it.actualBoundingBoxAscent as? Number)?.toDouble() } ?: fallback.cap,
                inkBelow = of(nameFonts, NAME_WEIGHT, NAME) { (it.actualBoundingBoxDescent as? Number)?.toDouble()?.coerceAtLeast(0.0) }
                    ?: fallback.inkBelow,
                nBearing = of(nameFonts, NAME_WEIGHT, NAME) { m -> advance(m)?.let { a -> right(m)?.let { a - it } } } ?: fallback.nBearing,
                creditAscent = of(PAGE_FONTS, 400, "k") { (it.fontBoundingBoxAscent as? Number)?.toDouble() } ?: fallback.creditAscent,
                creditDescent = of(PAGE_FONTS, 400, "k") { (it.fontBoundingBoxDescent as? Number)?.toDouble() } ?: fallback.creditDescent,
                creditTall = of(PAGE_FONTS, 400, "k") { (it.actualBoundingBoxAscent as? Number)?.toDouble() } ?: fallback.creditTall,
                rOverhang = of(PAGE_FONTS, 400, "r") { m -> advance(m)?.let { a -> right(m)?.let { it - a } } } ?: fallback.rOverhang,
            )
        }

        /** A common sans, where the browser tells nothing. */
        private val fallback = MarkFont(
            ascent = 0.93,
            descent = 0.24,
            cap = 0.73,
            inkBelow = 0.0,
            nBearing = 0.08,
            creditAscent = 0.93,
            creditDescent = 0.24,
            creditTall = 0.76,
            rOverhang = 0.0,
        )
    }
}

/** Where the screens' layout takes the mark to end (the credit's lowest ink, the mark at [LAYOUT_TOP_VH]), as CSS. */
fun markBottom(): String {
    val font = MarkFont.measured
    val credit = "max($CREDIT_LEAST, $CREDIT_SIZE * $NAME_SIZE)"

    return "calc(${LAYOUT_TOP_VH}vh + ${font.cap * (1 + CREDIT_GAP) + font.inkBelow} * $NAME_SIZE + " +
        "${font.creditTall + font.creditDescent * 0.8} * $credit)"
}

/**
 * The mark: the name with its capitals' top at [NAME_TOP_VH] of the height, its letters centred (the N's tail left
 * out); the credit under it, its tall
 * letters [CREDIT_GAP] of the cap height below the name's lowest ink, its right edge on the N's ink. Each line's last
 * letter-spacing is taken back by a negative margin, and the N's side bearing and the r's overhang (as the font has
 * them) are given to the credit, so the two right edges meet.
 */
fun FlowContent.mark() {
    val font = MarkFont.measured
    // the credit's margins, in the name's size and the credit's own (em): its top from the name's line end to where its
    // tall letters are to begin; its right with its letter-spacing taken back, the N's bearing and the r's overhang
    val creditTop = "calc(${font.baseline + font.inkBelow + CREDIT_GAP * font.cap - 1} * $NAME_SIZE - ${font.creditTallTop}em)"
    val creditRight = "calc(${font.nBearing} * $NAME_SIZE + ${font.rOverhang - CREDIT_SPACING}em)"

    div {
        css {
            put("position", "absolute")
            put("top", "calc(${NAME_TOP_VH}vh - ${font.capTop} * $NAME_SIZE)")
            put("left", "50%")
            // centred by the letters' box, which leaves the N's tail out (it swings far past the N's advance): the
            // letters read centred, the tail hangs over (the maintainer, 2026-12-11; centred by the ink they sat left)
            put("transform", "translateX(-50%)")
            put("display", "flex")
            put("flex-direction", "column")
            put("align-items", "flex-end")
            put("font-family", PAGE_FONTS)
            put("font-size", NAME_SIZE)
            put("line-height", "1")
            put("white-space", "nowrap")
        }

        div {
            css {
                put("font-family", nameFonts)
                put("font-weight", "$NAME_WEIGHT")
                put("letter-spacing", "${NAME_SPACING}em")
                put("margin-right", "-${NAME_SPACING}em")
                put("color", "#e8ecf4")
            }
            // the two Ø as eyes behind the fence, warm (the welcome screen's look, 2026-12-11)
            +"M"
            span(classes = "ns-eye") { +"Ø" }
            +"RTST"
            span(classes = "ns-eye") { +"Ø" }
            +"N"
        }

        div {
            css {
                put("font-size", "max($CREDIT_LEAST, ${CREDIT_SIZE}em)")
                put("font-weight", "400")
                put("letter-spacing", "${CREDIT_SPACING}em")
                put("margin-top", creditTop)
                put("margin-right", creditRight)
                put("color", "#8a93a8")
            }
            +"powered by klangmotor"
        }
    }
}
