/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.peekandpoke.klang.viz.liveact.band.instruments.bass.Bass
import io.peekandpoke.klang.viz.liveact.band.instruments.guitar.Guitar
import kotlin.math.abs
import kotlin.math.pow

/** Every model the band has, by name. */
private val DESIGNS = listOf(Guitar.A, Guitar.B, Guitar.C, Guitar.D, Bass.A, Bass.B)

/** How much of the body at the least lies between the neck's start and the pickup at the neck, in its own measure. */
private const val PICKUP_CLEAR = 0.003

/** Whether [p] lies inside the closed edge [edge] (crossings of a ray to the right). */
private fun inside(edge: List<Pair<Double, Double>>, p: Pair<Double, Double>): Boolean {
    var inside = false

    for ((a, b) in (edge + edge.first()).zipWithNext()) {
        if ((a.second > p.second) != (b.second > p.second)) {
            val x = a.first + (p.second - a.second) / (b.second - a.second) * (b.first - a.first)

            if (p.first < x) {
                inside = !inside
            }
        }
    }

    return inside
}

/** The models' outlines and what lies on them: a check for the future, for whoever draws a new model. */
class StringDesignSpec : StringSpec({

    "the edge of an outline goes through every point, so many points to a stretch" {
        val outline = BodyOutline(listOf(0.0 to 0.0, 1.0 to 1.0, 2.0 to 0.0, 3.0 to 1.0))
        val edge = outline.contour(steps = 3)

        edge.size shouldBe 10
        edge[0] shouldBe (0.0 to 0.0)
        edge[3].first shouldBe (1.0 plusOrMinus 1e-12)
        edge[3].second shouldBe (1.0 plusOrMinus 1e-12)
        edge[6].first shouldBe (2.0 plusOrMinus 1e-12)
        edge[9].first shouldBe (3.0 plusOrMinus 1e-12)
        edge[9].second shouldBe (1.0 plusOrMinus 1e-12)
    }

    "at a corner the edge turns sharply: the stretches on both sides of it are each a curve of their own" {
        // through four points, with a corner at the third: a curve through the first three, a straight line on
        val points = listOf(0.0 to 0.0, 1.0 to 0.5, 2.0 to 0.0, 3.0 to 1.0)
        val elsewhere = points.dropLast(1) + (3.0 to -1.0)
        val sharp = BodyOutline(points, corners = setOf(2.0 to 0.0)).contour(steps = 4)

        sharp.size shouldBe 10
        sharp[8].first shouldBe (2.0 plusOrMinus 1e-12)
        sharp[8].second shouldBe (0.0 plusOrMinus 1e-12)
        sharp[9] shouldBe (3.0 to 1.0)
        // the curve up to the corner does not know where the edge goes after it; without the corner it does
        BodyOutline(elsewhere, corners = setOf(2.0 to 0.0)).contour(steps = 4).take(9) shouldBe sharp.take(9)
        BodyOutline(elsewhere).contour(steps = 4)[7] shouldNotBe BodyOutline(points).contour(steps = 4)[7]
    }

    "every model has a name of its own: it keys the program of its gold body, which two models must not share" {
        val names = DESIGNS.map { it.name }

        names.toSet().size shouldBe names.size
    }

    "every model's pickups, bridge and knobs lie on its body, and its quake's trace and its claw's scratches and cuts across it" {
        for (design in DESIGNS) {
            val body = design.outline.contour(steps = 3)
            val bridge = StringDesign.BRIDGE
            val onBody = design.pickups.map { it to 0.0 } + design.knobs + listOf(bridge to 0.0) +
                design.pickups.flatMap { x -> listOf(x to design.neck * 0.625, x to -design.neck * 0.625) }
            val trace = design.ornaments.quake?.let { q ->
                listOf(q.from to q.y + q.bow, q.to to q.y + q.bow, q.at to q.y + q.height, q.at to q.y - q.height)
            }.orEmpty()
            val claws = design.ornaments.claws.flatMap { listOf(it.from, it.to) }
            val cuts = design.ornaments.cuts.flatMap { listOf(it.from, it.to) }

            for (p in onBody + trace + claws + cuts) {
                withClue("${design.name}: $p") {
                    inside(body, p) shouldBe true
                }
            }
        }
    }

    "every model's tuners stand along its head's lower edge, within the head's length" {
        for (design in DESIGNS) {
            val head = design.head.contour(steps = 3)

            for (i in 0 until design.strings) {
                val along = 0.03 + 0.14 * (i + 0.7) / (design.strings + 0.6)

                withClue("${design.name}: tuner $i") {
                    inside(head, along to -0.02) shouldBe true
                }
            }
        }
    }

    "a board's frets lie where the fretting hand reaches them: by equal temperament, the twelfth halfway, a finger between two" {
        for (design in DESIGNS) {
            val board = design.fretboard
            val neck = Neck(scale = design.scale)

            withClue(design.name) {
                board.fretAt(0) shouldBe 0.0
                board.fretAt(12) shouldBe (0.5 plusOrMinus 1e-12)
                board.fretAt(24) shouldBe (0.75 plusOrMinus 1e-12)

                for (n in 1..board.frets) {
                    (board.fretAt(n) * design.scale) shouldBe (neck.fretAt(n) plusOrMinus 1e-12)
                }

                // every fret the hand plays is on the board, and each finger presses between the fret before and its own
                (design.tuning.frets <= board.frets) shouldBe true

                for (n in 1..design.tuning.frets) {
                    neck.stopAt(n) shouldBeGreaterThan neck.fretAt(n - 1)
                    neck.stopAt(n) shouldBeLessThan neck.fretAt(n)
                }
            }
        }
    }

    "every neck runs under its whole board, a little past the last fret over the body, and clears the pickup at the neck" {
        for (design in DESIGNS) {
            val board = design.fretboard
            val end = design.nut - board.end * design.scale
            val lastFret = design.nut - board.fretAt(board.frets) * design.scale

            withClue(design.name) {
                design.nut shouldBe (StringDesign.BRIDGE + design.scale plusOrMinus 1e-12)
                end shouldBeLessThan lastFret
                // the neck reaches into the body's pocket, and on to the board's end where that lies further
                design.neckFrom shouldBeLessThanOrEqual end
                design.neckFrom shouldBeLessThanOrEqual design.bodyHalfLength - StringDesign.POCKET
                design.neckFrom shouldBeGreaterThan design.pickups.max() + StringDesign.PICKUP_HALF + PICKUP_CLEAR
            }
        }
    }

    "every inlay lies within its cell, between its two frets, and on the board" {
        for (design in DESIGNS) {
            val board = design.fretboard
            val half = design.neck / design.scale / 2

            for (mark in board.marks(halfWidth = half)) {
                val n = Fretboard.MARKED.first { board.fretAt(it) > mark.along }

                withClue("${design.name}: the mark in the cell of fret $n") {
                    (mark.along - mark.halfAlong) shouldBeGreaterThan board.fretAt(n - 1)
                    (mark.along + mark.halfAlong) shouldBeLessThan board.fretAt(n)
                    (abs(mark.across) + mark.halfAcross) shouldBeLessThan half
                    mark.round shouldBeLessThan minOf(mark.halfAlong, mark.halfAcross) + 1e-12
                }
            }
        }
    }

    "dots mark the cells of frets 3, 5, 7, 9, 15, 17, 19 and 21, two side by side the twelfth's; blocks one in each" {
        val board = Fretboard(inlay = Inlay.Dots)
        val dots = board.marks(halfWidth = 0.03)
        val cells = dots.map { mark -> Fretboard.MARKED.first { board.fretAt(it) > mark.along } }

        cells shouldBe listOf(3, 5, 7, 9, 12, 12, 15, 17, 19, 21)
        dots.filter { it.across != 0.0 }.map { it.across } shouldBe listOf(-Fretboard.TWELFTH_APART, Fretboard.TWELFTH_APART)

        val blocks = Fretboard(inlay = Inlay.Blocks).marks(halfWidth = 0.03)

        blocks.size shouldBe Fretboard.MARKED.size
        // a block is shorter as its cell is: the cells get shorter toward the body
        blocks.zipWithNext().all { (a, b) -> b.halfAlong < a.halfAlong } shouldBe true
    }

    "Rune's board spells her name in Morse code, a sign to a cell from the nut on: a dash lies across, a dot is round" {
        val board = Guitar.D.fretboard
        val marks = board.marks(halfWidth = Guitar.D.neck / Guitar.D.scale / 2)
        val signs = Fretboard.MARKED.joinToString("") { n ->
            val inCell = marks.filter { it.along > board.fretAt(n - 1) && it.along < board.fretAt(n) }

            when {
                inCell.all { it.halfAcross > it.halfAlong } -> "-"
                inCell.all { it.halfAcross == it.halfAlong } -> "."
                else -> "?"
            }
        }

        // R .-. U ..- N -. E .
        signs shouldBe ".-." + "..-" + "-." + "."
        shouldThrow<IllegalArgumentException> { Inlay.Morse(word = "RUNES") }
        shouldThrow<IllegalArgumentException> { Inlay.Morse(word = "RUNE?") }
    }

    "Sirene's guitar and Rune's share the body and the head, and differ in their details" {
        val sirene = Guitar.B
        val rune = Guitar.D

        rune.outline shouldBe sirene.outline
        rune.head shouldBe sirene.head
        rune.scale shouldBe sirene.scale
        rune.pickups shouldBe sirene.pickups
        // the details: the board's wood and inlays, the hardware's metal, the knobs
        sirene.fretboard.wood shouldBe BoardWood.ROSEWOOD
        rune.fretboard.wood shouldBe BoardWood.EBONY
        sirene.fretboard.inlay shouldBe Inlay.Blocks
        (rune.fretboard.inlay is Inlay.Morse) shouldBe true
        sirene.ornaments.goldHardware shouldBe true
        rune.ornaments.goldHardware shouldBe false
        rune.knobs.size shouldBe 1
        sirene.knobs.size shouldBe 2
    }

    "every fretboard is darker than the neck it lies on" {
        // the neck's wood as three.js takes it: each of its sRGB channels made linear, then its luminance
        fun linear(channel: Int): Double = (channel / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }

        val hex = BoardWood.NECK
        val neck = 0.2126 * linear(hex shr 16 and 0xff) + 0.7152 * linear(hex shr 8 and 0xff) + 0.0722 * linear(hex and 0xff)

        for (wood in BoardWood.entries) {
            val (r, g, b) = wood.rgb

            withClue(wood) {
                (0.2126 * r + 0.7152 * g + 0.0722 * b) shouldBeLessThan neck
            }
        }
    }
})
