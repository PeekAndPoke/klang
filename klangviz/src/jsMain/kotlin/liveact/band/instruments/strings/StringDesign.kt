/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

// What a strung instrument says of itself: its name, its shape, its strings and tuning, how it is played and how it
// hangs, and its ornaments. The guitars and the basses each give theirs (see Guitar, Bass); the cast says who plays
// which (see `StringSeat`).

/**
 * An outline, seen from the front with the neck to the right (x along the neck, y across, in the figure's measure),
 * as [points] a curve goes through: a body's from the neck pocket's lower corner round the body to its upper corner,
 * a head's from the nut round the head and back. The curve is smooth through every point except the [corners] (each
 * one of the [points]): there it turns sharply, to the tip of a horn or a blade. It is closed by a straight line from
 * the last point back to the first (under the neck, where a body's is). Each instrument has its own (none is a
 * maker's model).
 */
class BodyOutline(val points: List<Pair<Double, Double>>, val corners: Set<Pair<Double, Double>> = emptySet()) {
    init {
        require(points.size >= 3) { "An outline needs three points at least" }
        require(points.containsAll(corners)) { "A corner must be one of the outline's points: ${corners - points.toSet()}" }
    }

    /**
     * The outline as the points of its edge, from the first point to the last: [steps] points on each stretch between
     * two of its [points] (a smooth curve through them, as three.js's `SplineCurve` draws one, broken at each corner).
     */
    fun contour(steps: Int): List<Pair<Double, Double>> {
        val ends = listOf(0) + points.indices.filter { it in 1 until points.size - 1 && points[it] in corners } + (points.size - 1)
        val out = mutableListOf(points[0])

        for ((from, to) in ends.zipWithNext()) {
            val run = points.subList(from, to + 1)

            if (run.size == 2) {
                out.add(run[1])

                continue
            }

            val divisions = steps * (run.size - 1)

            for (d in 1..divisions) {
                out.add(splineAt(run = run, t = d.toDouble() / divisions))
            }
        }

        return out
    }

    private companion object {
        /** The point at [t] (0 to 1) along a smooth curve through [run]: uniform Catmull-Rom, as three.js's `SplineCurve`. */
        fun splineAt(run: List<Pair<Double, Double>>, t: Double): Pair<Double, Double> {
            val last = run.size - 1
            val p = last * t
            val i = minOf(p.toInt(), last - 1)
            val w = p - i
            val p0 = run[maxOf(i - 1, 0)]
            val p1 = run[i]
            val p2 = run[i + 1]
            val p3 = run[minOf(i + 2, last)]

            return Pair(
                catmullRom(w = w, a = p0.first, b = p1.first, c = p2.first, d = p3.first),
                catmullRom(w = w, a = p0.second, b = p1.second, c = p2.second, d = p3.second),
            )
        }

        fun catmullRom(w: Double, a: Double, b: Double, c: Double, d: Double): Double {
            val v0 = (c - a) * 0.5
            val v1 = (d - b) * 0.5
            val w2 = w * w

            return (2 * b - 2 * c + v0 + v1) * w2 * w + (-3 * b + 3 * c - 2 * v0 - v1) * w2 + v0 * w + b
        }
    }
}

/**
 * A strung instrument and how it is played. [name]: its model's name (`E-Guitar A`, `Bass B`); [scale]: from the nut
 * to the bridge; [bodyHalfLength] and [bodyHalfWidth]: the body's half length and half width; [strings]: how many;
 * [neck]: the neck's width; [tilt]: the neck's tilt; how the right hand plays: [swing] how far it goes through the
 * strings, [tau] how quickly (in seconds), [arm] the share of the swing the arm does (the rest is the wrist); [hang]:
 * how low it hangs from the trunk; [outline]: the body's outline; [pickups]: where the pickups sit along it; [knobs]:
 * where the knobs sit on the body; [head]: the head's outline, from the nut; [ornaments]: its gold (none unless
 * given); [tuning]: its strings' notes, by which the left hand finds each note's string and fret; [fretboard]: the
 * board on its neck, its wood, its frets and its inlays (see [Fretboard]).
 */
class StringDesign(
    val name: String,
    val scale: Double,
    val bodyHalfLength: Double,
    val bodyHalfWidth: Double,
    val strings: Int,
    val neck: Double,
    val tilt: Double,
    val swing: Double,
    val tau: Double,
    val hang: Double,
    val arm: Double,
    val outline: BodyOutline,
    val pickups: List<Double>,
    val knobs: List<Pair<Double, Double>>,
    val head: BodyOutline,
    val tuning: Tuning,
    val ornaments: Ornaments = Ornaments.NONE,
    val fretboard: Fretboard = Fretboard(),
) {
    /** Where the nut lies along the body, in the design's own measure: a [scale] on from the [BRIDGE]. */
    val nut: Double get() = BRIDGE + scale

    /**
     * Where the neck starts along the body, in the design's own measure: [POCKET] inside the body's end, or nearer
     * the bridge where its fretboard runs on further over the body (the neck runs under the whole board).
     */
    val neckFrom: Double get() = minOf(bodyHalfLength - POCKET, nut - fretboard.end * scale)

    companion object {
        /** Where the bridge lies along the body, from the body's middle, in the design's own measure. */
        const val BRIDGE = -0.10

        /** How far the neck reaches into the body's pocket, from the body's end. */
        const val POCKET = 0.10

        /** Half a pickup's length along the body. */
        const val PICKUP_HALF = 0.011
    }
}

/**
 * The wood of a fretboard's face: its colour, linear red, green and blue ([rgb]), and how rough it is. Darker than
 * the neck's own wood ([NECK], its back and sides), as a board of a harder, darker wood glued onto a lighter neck is.
 */
enum class BoardWood(val rgb: Triple<Double, Double, Double>, val roughness: Double) {
    /** Ebony: all but black, close-grained, with a little sheen. */
    EBONY(rgb = Triple(0.0050, 0.0042, 0.0037), roughness = 0.40),

    /** Rosewood: a warm dark brown with red in it, open-pored, duller than ebony. */
    ROSEWOOD(rgb = Triple(0.0160, 0.0062, 0.0035), roughness = 0.55);

    companion object {
        /** The neck's own wood under the board (sRGB, as a material's colour is given): a dark brown, mahogany say. */
        const val NECK: Int = 0x2a1c12
    }
}

/** The shape of a fretboard's position marks, inlaid in gold (see [Fretboard.marks]). */
sealed interface Inlay {
    /** A round dot in each marked cell, two side by side at the twelfth. */
    data object Dots : Inlay

    /** A block across most of the board in each marked cell, shorter as the cells get shorter; one at the twelfth too. */
    data object Blocks : Inlay

    /**
     * Dots and dashes: the marked cells, from the nut on, spell [word] in Morse code, one sign to a cell (letters are
     * not set apart: the word is for whoever knows it is there). A dash lies across the board, three dots long; a dot
     * at the twelfth is two dots side by side, as on any board.
     */
    class Morse(val word: String) : Inlay {
        /** The word's signs, in order: true for a dash. */
        val signs: List<Boolean> = word.uppercase().flatMap { letter ->
            val code = MORSE[letter] ?: throw IllegalArgumentException("No Morse code for '$letter'")

            code.map { it == '-' }
        }

        init {
            require(signs.size == Fretboard.MARKED.size) {
                "'$word' has ${signs.size} signs in Morse code, the board ${Fretboard.MARKED.size} marked cells"
            }
        }

        companion object {
            /** The letters in Morse code (International Morse, ITU-R M.1677). */
            val MORSE: Map<Char, String> = mapOf(
                'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.", 'G' to "--.",
                'H' to "....", 'I' to "..", 'J' to ".---", 'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.",
                'O' to "---", 'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-", 'U' to "..-",
                'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--", 'Z' to "--..",
            )
        }
    }
}

/**
 * One inlay on a fretboard, in scales (the nut to the bridge is 1): its middle [along] the board from the nut and
 * [across] it from the middle, its half length [halfAlong] and half width [halfAcross], and how round its corners are
 * ([round], at most the smaller half: a dot is as round as it is wide).
 */
class InlayMark(val along: Double, val across: Double, val halfAlong: Double, val halfAcross: Double, val round: Double)

/**
 * The board on a neck (KLANG-00518; the maintainer, 2026-12-15: "the guitars that Sirene and Rune play need real
 * fretboards"): its face of [wood], darker than the neck; [frets] fret wires of nickel, placed as on any fretted
 * instrument by equal temperament (each fret a twelfth root of 2 nearer the bridge than the one before, the rule the
 * fretting hand plays by: `Neck.fretAt`), so the fingers press between them; position marks of the [inlay]'s shape in
 * the cells before frets 3, 5, 7, 9, 12, 15, 17, 19 and 21 ([MARKED]); a nut at its end before the head. The board
 * runs on a little past its last fret ([PAST]), over the body. All drawn on the neck (see `markNeck`), the nut with
 * the hardware: no draw of its own.
 */
class Fretboard(
    val wood: BoardWood = BoardWood.EBONY,
    val inlay: Inlay = Inlay.Dots,
    val frets: Int = FRETS,
) {
    init {
        require(frets >= MARKED.last()) { "A board of $frets frets has no cell for the mark at ${MARKED.last()}" }
    }

    /** Where fret [n] lies from the nut, in scales: by equal temperament, as the fretting hand reaches it. */
    fun fretAt(n: Int): Double = UNIT.fretAt(n)

    /** Where the board ends, from the nut, in scales: a little past its last fret. */
    val end: Double get() = fretAt(frets) + PAST

    /**
     * The inlays, on a board [halfWidth] wide each side of its middle (in scales): one or two in each marked cell, as
     * the [inlay] says, each in the middle between its two frets.
     */
    fun marks(halfWidth: Double): List<InlayMark> = MARKED.flatMapIndexed { i, n ->
        val from = fretAt(n - 1)
        val cell = fretAt(n) - from
        val middle = from + cell / 2

        fun dots(r: Double): List<InlayMark> = if (n == 12) {
            listOf(-TWELFTH_APART, TWELFTH_APART).map { across ->
                InlayMark(along = middle, across = across, halfAlong = r, halfAcross = r, round = r)
            }
        } else {
            listOf(InlayMark(along = middle, across = 0.0, halfAlong = r, halfAcross = r, round = r))
        }

        when (val shape = inlay) {
            Inlay.Dots -> dots(DOT)

            Inlay.Blocks -> {
                val along = BLOCK_ALONG * cell
                val across = BLOCK_ACROSS * halfWidth

                listOf(
                    InlayMark(along = middle, across = 0.0, halfAlong = along, halfAcross = across, round = BLOCK_ROUND * along),
                )
            }

            is Inlay.Morse -> if (shape.signs[i]) {
                listOf(
                    InlayMark(along = middle, across = 0.0, halfAlong = MORSE_DOT, halfAcross = 3 * MORSE_DOT, round = MORSE_DOT),
                )
            } else {
                dots(MORSE_DOT)
            }
        }
    }

    companion object {
        /** The frets on every board: 21, so the board ends before the neck's pickup. */
        const val FRETS = 21

        /** The frets whose cells (between the fret before and them) carry a mark. */
        val MARKED: List<Int> = listOf(3, 5, 7, 9, 12, 15, 17, 19, 21)

        /** How far the board runs on past its last fret, in scales. */
        const val PAST = 0.006

        /** A dot's radius, in scales; how far each of the twelfth's two dots lies from the middle. */
        const val DOT = 0.0065
        const val TWELFTH_APART = 0.016

        /**
         * A block's half length, as a share of its cell; its half width, as a share of the board's; how round its
         * corners are, as a share of its half length.
         */
        const val BLOCK_ALONG = 0.30
        const val BLOCK_ACROSS = 0.62
        const val BLOCK_ROUND = 0.25

        /** A Morse dot's radius, in scales: a dash is as wide, and three of them long. */
        const val MORSE_DOT = 0.0055

        /** A neck one scale long, to measure the frets by in scales. */
        private val UNIT = Neck(scale = 1.0)
    }
}
