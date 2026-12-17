/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.song.Note
import io.peekandpoke.klang.viz.liveact.song.RecordedEvent
import io.peekandpoke.klang.viz.liveact.song.Recording
import io.peekandpoke.klang.viz.liveact.song.Song
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow

/**
 * A marimba of bars 0.05 apart, the low notes at x > 0 (the middle c at 0.6, the c above at 0): the naturals on the
 * near row (z 0.5), the others on the far one. A note above the highest bar (84) lies on the bar an octave lower.
 */
private fun place(midi: Int): MarimbaPoint {
    if (midi > 84) {
        return place(midi - 12)
    }

    return MarimbaPoint(x = (72 - midi) * 0.05, y = 0.9, z = if (MarimbaLayout.isNatural(midi)) 0.5 else 0.8)
}

/** Whether [midi] is a natural: a bar of the near row. */

private fun note(t: Double, midi: Int, v: Double = 1.0) = Note(t = t, midi = midi, v = v, d = 0.1)

/**
 * A marimba laid out as the show lays one out ([MarimbaLayout], the three.js marimba's own), from [low] to [high] (both
 * naturals): the naturals side by side, each other note on the far row half a bar on, the bars as wide as the show makes
 * them for so many naturals ([width]). A note beyond the bars lies on the bar octaves nearer. The show lays a recording
 * out from its lowest note to its highest (at least from middle c to the c above), a live song up to 96 (it has not
 * said its highest note yet): 48 to 84 is a recording's, 60 to 96 a live song's.
 */
private class ShowMarimba(low: Int, high: Int) {
    private val layout = MarimbaLayout(low = low, high = high, s = 1.0)

    /** How wide a bar is. */
    val width = layout.width

    /** Where a mallet lands on the bar of [midi]. */
    fun place(midi: Int): MarimbaPoint {
        val m = layout.fold(midi)

        return MarimbaPoint(x = layout.x(m), y = 0.9, z = if (MarimbaLayout.isNatural(m)) 0.5 else 0.8)
    }

    /** The hands' plan for [notes] on this marimba, as a song begins. */
    fun plan(notes: List<Note>) =
        planMarimba(notes = notes, before = HandsBefore(), place = this::place, barWidth = width, s = 1.0)
}

/** Marimbas as the show lays them out, for recordings and live songs of several ranges. */
private val SHOW_MARIMBAS = listOf(48 to 84, 57 to 96, 60 to 96, 59 to 96, 45 to 96, 36 to 84)

/** What [checkHands] counted. */
private data class HandsChecked(val nearRiding: Int, val bothRiding: Int, val runSteps: Int)

/**
 * Checks each blow of the plan, on bars [width] wide: wherever the other hand's inner mallet rides (its last blow,
 * still in the way, was with the outer one), the struck bar lies at least half a bar on this hand's side of it, and
 * where this hand's inner mallet rides too, the two ride a bar or more apart, each on its own hand's side; and a
 * hand's step in a run (a step of up to its mallets' distance, less than 0.6 s after its last blow) moves it with the
 * melody by at most the step, on one bar not at all.
 */
private fun MarimbaPlan.checkHands(width: Double): HandsChecked {
    val lastOf = mutableMapOf<Side, MalletBlow>()
    var nearRiding = 0
    var bothRiding = 0
    var runSteps = 0

    for (b in blows) {
        val there = lastOf[b.side.other]

        if (there != null && there.lands == OUTER && b.t - there.t < 0.6) {
            val riding = there.at.x - there.half.x
            // how far the struck bar lies on this hand's side of the riding mallet
            val room = (riding - b.barX) * there.side.sign

            nearRiding++

            withClue("the ${b.side} hand at ${b.t} strikes ${b.barX}, the other's inner mallet rides at $riding") {
                (room >= width / 2 - 1e-12) shouldBe true
            }

            if (b.lands == OUTER) {
                val own = b.at.x - b.half.x

                bothRiding++

                withClue("at ${b.t} the ${b.side} hand's inner mallet rides at $own, the other's at $riding") {
                    ((riding - own) * there.side.sign >= width - 1e-12) shouldBe true
                }
            }
        }

        val mine = lastOf[b.side]

        if (mine != null && b.t - mine.t < 0.6 && abs(b.barX - mine.barX) <= MALLETS_APART) {
            val step = abs(b.barX - mine.barX)
            val way = if (b.barX > mine.barX) 1.0 else -1.0
            val along = (b.at.x - mine.at.x) * way

            runSteps++

            withClue("the ${b.side} hand from ${mine.t} to ${b.t}: a step of $step, the hand moves $along along") {
                (along <= step + 1e-12) shouldBe true

                if (step < 1e-12) {
                    b.at.x shouldBe (mine.at.x plusOrMinus 1e-12)
                }
            }
        }

        lastOf[b.side] = b
    }

    return HandsChecked(nearRiding = nearRiding, bothRiding = bothRiding, runSteps = runSteps)
}

/**
 * One line of single notes 0.15 s apart, from g below middle c to the d above the c above (55 to 74): it wanders by
 * steps of up to four half tones, so the two hands play it in turn, close together.
 */
private fun denseLine(): List<Note> {
    var midi = 64

    return (0 until 240).map { k ->
        midi = (midi + (hash01(k * 1.3 + 0.7) * 9).toInt() - 4).coerceIn(55, 74)

        note(t = k * 0.15, midi = midi)
    }
}

private fun plan(notes: List<Note>, before: HandsBefore = HandsBefore(), barWidth: Double = 0.05) =
    planMarimba(notes = notes, before = before, place = ::place, barWidth = barWidth, s = 1.0)

private fun MarimbaPlan.sides() = blows.map { it.side }

private fun MarimbaPlan.lands() = blows.map { it.lands }

/** Which mallets the [side]'s hand played with, in order. */
private fun MarimbaPlan.lands(side: Side) = blows.filter { it.side == side }.map { it.lands }

private val INNER = Landing.INNER
private val OUTER = Landing.OUTER

/** A line of single notes as two hands play it, 0.15 s apart: the left hand's [low], the right hand's [high], in turn. */
private fun twoHands(low: List<Int>, high: List<Int>): List<Note> =
    (0 until 20).flatMap { k ->
        listOf(note(t = k * 0.3, midi = low[k % low.size]), note(t = k * 0.3 + 0.15, midi = high[k % high.size]))
    }

/**
 * A line of single notes as two hands play it: the left hand's tune wanders round middle c by steps of one or two bars,
 * the right hand's an octave above, the two in turn, twice over.
 */
private fun twoHandLine(): List<Note> =
    twoHands(low = listOf(60, 62, 64, 65, 64, 62, 60, 59, 57, 59), high = listOf(72, 74, 76, 77, 79, 77, 76, 74, 72, 71))

/** As [twoHandLine], but each hand's tune turns at every note: up a bar or two, down one, and on. */
private fun zigzagLine(): List<Note> =
    twoHands(low = listOf(60, 62, 61, 63, 62, 63, 61, 62, 60, 61), high = listOf(72, 74, 73, 75, 74, 75, 73, 74, 72, 73))

/** One event of the song's tune ([midi]), as the recorder writes it. */
private fun lead(t: Double, midi: Int) =
    RecordedEvent(t = t, d = 0.1, tags = listOf("lead"), freq = 440.0 * 2.0.pow((midi - 69) / 12.0))

/** When the [k]th moment of [tune] is. */
private fun moment(k: Int) = 0.5 + k * 0.15

/**
 * A tune of 180 moments 0.15 s apart, each doubled 2 ms later as a part doubled left and right is: single notes that
 * wander, now and then a leap across the instrument, a chord on every fifth moment, a pause of five moments in every
 * forty (longer than a hand stays in the other's way); and a kick between, which is not hers.
 */
private fun tune(): List<RecordedEvent> {
    val out = mutableListOf<RecordedEvent>()
    var midi = 66

    for (k in 0 until 180) {
        val t = moment(k)
        val chance = hash01(k * 1.7 + 0.3)

        out.add(RecordedEvent(t = t + 0.07, d = 0.1, tags = listOf("kick")))

        if (k % 40 in 30..34) {
            continue
        }

        midi = when {
            chance < 0.15 -> 50 + (chance * 200).toInt()
            else -> (midi + (chance * 7).toInt() - 3).coerceIn(48, 84)
        }

        val notes = when {
            k % 10 == 0 -> listOf(midi, midi + 4, midi + 7, midi + 12)
            k % 5 == 0 -> listOf(midi, midi + 4, midi + 7)
            else -> listOf(midi)
        }

        for ((i, m) in notes.withIndex()) {
            out.add(lead(t = t + i * 0.004, midi = m))
            out.add(lead(t = t + i * 0.004 + 0.002, midi = m))
        }
    }

    return out
}

class MarimbaPlanSpec : StringSpec({

    "single notes: the hands play in turn, the left one first" {
        val p = plan(listOf(note(0.0, 60), note(0.5, 72), note(1.0, 62), note(1.5, 71)))

        withClue("hands in turn") {
            p.sides() shouldBe listOf(Side.L, Side.R, Side.L, Side.R)
        }

        p.byHand.getValue(Side.L).map { it.t } shouldBe listOf(0.0, 1.0)
        p.byHand.getValue(Side.R).map { it.t } shouldBe listOf(0.5, 1.5)
    }

    "a single note is never played across the other hand: the hand on its side plays it" {
        // the right hand is at 0.4 (midi 64) when the left one's turn asks for midi 74, to the right of it (x -0.1):
        // the right hand plays it; then the right hand's turn asks for midi 50, left of the left hand: the left plays it
        val p = plan(listOf(note(0.0, 60), note(0.2, 64), note(0.4, 74), note(0.6, 60), note(0.8, 50)))

        withClue("no crossing") {
            p.sides() shouldBe listOf(Side.L, Side.R, Side.R, Side.L, Side.L)
        }
    }

    "the other hand is in the way for 0.6 seconds after its blow, and its inner mallet within half a bar is not" {
        // as before, but the leap comes a second after the right hand's blow: the left hand may cross
        plan(listOf(note(0.0, 60), note(0.2, 64), note(1.2, 74))).sides() shouldBe listOf(Side.L, Side.R, Side.L)

        // midi 65 lies 0.05 right of the right hand's mallet on 64: within half a bar of 0.12, the left hand plays it
        plan(listOf(note(0.0, 60), note(0.2, 64), note(0.4, 65)), barWidth = 0.12).sides() shouldBe
            listOf(Side.L, Side.R, Side.L)
        // and with bars of 0.05 it is beyond: the right hand plays it
        plan(listOf(note(0.0, 60), note(0.2, 64), note(0.4, 65))).sides() shouldBe listOf(Side.L, Side.R, Side.R)
    }

    "one note: the mallet that plays lands on the bar, the other one rides beside it, above the bars" {
        // the left hand on middle c with its outer mallet, the right one on the c above with its inner one, and the
        // left hand on d in its run with its inner one
        val p = plan(listOf(note(0.0, 60, v = 0.7), note(0.3, 72), note(0.5, 62)))
        val (outerLeft, innerRight, innerLeft) = p.blows

        p.lands() shouldBe listOf(OUTER, INNER, INNER)

        // the outer mallet on the bar (0.6): the inner one rides further in (to the right) and above
        outerLeft.v shouldBe 0.7
        outerLeft.half shouldBe MarimbaPoint(x = 0.055, y = -0.0225, z = 0.0)
        outerLeft.at.x shouldBe (0.545 plusOrMinus 1e-12)
        outerLeft.at.y shouldBe (0.9225 plusOrMinus 1e-12)
        outerLeft.at.z shouldBe 0.5
        outerLeft.barX shouldBe (0.6 plusOrMinus 1e-12)
        // the inner mallet on the bar: the outer one rides further out and above
        innerRight.half shouldBe MarimbaPoint(x = -0.055, y = 0.0225, z = 0.0)
        innerRight.at.x shouldBe (-0.055 plusOrMinus 1e-12)
        innerLeft.half shouldBe MarimbaPoint(x = 0.055, y = 0.0225, z = 0.0)
        innerLeft.at.x shouldBe (0.555 plusOrMinus 1e-12)
        innerLeft.at.y shouldBe (0.9225 plusOrMinus 1e-12)
        innerLeft.barX shouldBe (0.5 plusOrMinus 1e-12)
    }

    "four mallets: in a line of single notes that turns, each hand plays with both of its mallets, in turn" {
        // (the maintainer, 2026-11-26: "Rune (or any Marimba player) when equipped with four mallets actually needs
        // to use all four")
        val p = plan(zigzagLine())

        p.sides() shouldBe List(20) { listOf(Side.L, Side.R) }.flatten()

        for (side in Side.entries) {
            val lands = p.lands(side)

            withClue("the $side hand's mallets in turn: $lands") {
                lands.toSet() shouldBe setOf(INNER, OUTER)
                lands.zipWithNext().all { (a, b) -> a != b } shouldBe true
            }
        }
    }

    "a run: a step outward goes to the outer mallet, a step inward to the inner one; on one bar, the same mallet again" {
        // each hand steps by two bars, 0.3 s apart: the left hand begins with its outer mallet (low c, far out), the
        // right one with its inner (the c above, at her middle). The left hand steps in (the inner mallet), out (the
        // outer one), then plays the same bar again (the same one); the right hand steps out twice (the outer mallet,
        // and again the outer one: a scale keeps the mallet), then in (the inner one)
        val p = plan(
            listOf(
                note(0.0, 48), note(0.15, 72), note(0.3, 50), note(0.45, 74),
                note(0.6, 48), note(0.75, 76), note(0.9, 48), note(1.05, 74),
            )
        )

        p.sides() shouldBe listOf(Side.L, Side.R, Side.L, Side.R, Side.L, Side.R, Side.L, Side.R)
        p.lands(Side.L) shouldBe listOf(OUTER, INNER, OUTER, OUTER)
        p.lands(Side.R) shouldBe listOf(INNER, OUTER, OUTER, INNER)
    }

    "a run never moves the hand past its note, nor back against the melody further than its mallets are apart" {
        // (review round 1: taking the other mallet whatever the step's way threw the hand a mallet's width beyond the
        // note, 0.21 every other note in this line.) Each step of a hand moves its middle with the melody by at most
        // the step (the same mallet: exactly the step), and against it by at most the mallets' distance less the step
        // (the other mallet, on the side the melody went to)
        val p = plan(twoHandLine())

        for (side in Side.entries) {
            for ((a, b) in p.blows.filter { it.side == side }.zipWithNext()) {
                val step = abs(b.barX - a.barX)
                val way = if (b.barX > a.barX) 1.0 else -1.0
                val along = (b.at.x - a.at.x) * way

                withClue("the $side hand from ${a.t} to ${b.t}: a run of a step of $step, the hand moves $along along") {
                    (b.t - a.t < 0.6 && step <= MALLETS_APART) shouldBe true
                    (along <= step + 1e-12) shouldBe true
                    (along >= step - MALLETS_APART - 1e-12) shouldBe true
                }
            }
        }
    }

    "a run lasts less than 0.6 seconds, and out of it the hand is at its middle, not on its bar" {
        // the left hand plays d above the c above (x -0.1) with its inner mallet, its middle at -0.045; the right hand
        // plays far out; then the left hand takes c sharp (x -0.05), a step outward
        fun left(t: Double) = plan(listOf(note(0.0, 74), note(0.3, 84), note(t, 73))).lands(Side.L)

        // within 0.6 s, a run: the outer mallet
        left(0.59) shouldBe listOf(INNER, OUTER)
        // just over 0.6 s later, no run: the bar lies further in than the hand's middle, the inner mallet
        left(0.61) shouldBe listOf(INNER, INNER)
        // a second later the hand is still at its middle (-0.045), not on its bar (-0.1): the bar lies further in
        left(1.0) shouldBe listOf(INNER, INNER)
    }

    "a single note out of a run goes to the mallet by where its bar lies: the outer one further out, the inner one nearer her middle" {
        // as a song begins, the hand is at her middle: the left hand's first note on its own side, the outer mallet;
        // one right of her middle, the inner one
        plan(listOf(note(0.0, 60))).lands() shouldBe listOf(OUTER)
        plan(listOf(note(0.0, 76))).lands() shouldBe listOf(INNER)

        // a second after the left hand's blow on middle c (0.6, its hand's middle at 0.545), it is still there: e
        // (0.4) lies further in, the inner mallet; a (0.75) further out, the outer one
        plan(listOf(note(0.0, 60), note(0.3, 76), note(1.0, 64))).lands(Side.L) shouldBe listOf(OUTER, INNER)
        plan(listOf(note(0.0, 60), note(0.3, 76), note(1.0, 57))).lands(Side.L) shouldBe listOf(OUTER, OUTER)

        // two seconds after, the hand is back at her middle: e lies further out than that, the outer mallet
        plan(listOf(note(0.0, 60), note(0.3, 76), note(2.0, 64))).lands(Side.L) shouldBe listOf(OUTER, OUTER)

        // a leap within 0.6 s (low d, 0.5 further out) needs no rule of its own: the step's way and the bar's place
        // give the same mallet, the outer one again
        plan(listOf(note(0.0, 60), note(0.15, 76), note(0.3, 50))).lands(Side.L) shouldBe listOf(OUTER, OUTER)
    }

    "the outer mallet does not play where the inner one would ride beyond the other hand's inner mallet, nor near it" {
        // the left hand on middle c with its outer mallet, its inner one at 0.49; the right hand takes e flat (0.45),
        // then e in its run: its outer mallet on e (0.4) would have its inner one ride at 0.51, beyond the left hand's:
        // the inner mallet plays it. (Not d, 0.5: since review round 2 a note under the left hand's riding mallet is
        // the left hand's.)
        val p = plan(listOf(note(0.0, 60), note(0.15, 63), note(0.3, 64)))

        p.sides() shouldBe listOf(Side.L, Side.R, Side.R)
        p.lands() shouldBe listOf(OUTER, INNER, INNER)

        // where the left hand's blow lies over 0.6 s back, it is not in the way: the run goes to the outer mallet
        plan(listOf(note(0.0, 60), note(0.65, 63), note(0.8, 64))).lands() shouldBe listOf(OUTER, INNER, OUTER)

        // nor within a bar of it where it rides: the right hand takes e (0.4), then f (0.35) in its run; its outer
        // mallet on f would have its inner one ride at 0.46, 0.03 short of the left hand's riding one (0.49). That is
        // more than half a bar of 0.05 but less than a whole one (review round 3: two riding inner mallets keep a
        // bar apart): the inner mallet plays it
        plan(listOf(note(0.0, 60), note(0.15, 64), note(0.3, 65))).lands() shouldBe listOf(OUTER, INNER, INNER)

        // where the other hand's inner mallet played, half a bar is enough: the left hand plays d (0.5) in its run
        // with its inner mallet; the right hand on e (0.4) steps out to f sharp (0.3), and its outer mallet would
        // have its inner one ride at 0.41, 0.09 short of the left hand's. With bars of 0.1 that is more than half a
        // bar: the outer mallet plays it
        val played = plan(listOf(note(0.0, 60), note(0.15, 64), note(0.3, 62), note(0.45, 66)), barWidth = 0.1)

        played.sides() shouldBe listOf(Side.L, Side.R, Side.L, Side.R)
        played.lands() shouldBe listOf(OUTER, INNER, INNER, OUTER)
    }

    "a note under the other hand's riding mallet is that hand's: it plays it, and its run does not lurch" {
        // (review round 2: the right hand struck d (0.5) between the left hand's two mallets, under its inner one
        // riding at 0.49; the left hand's repeat of c, on the same bar, then went to the inner mallet, as the clash
        // guard asked, and its middle lurched from 0.545 to 0.655.) The left hand on middle c with its outer mallet;
        // d lies within half a bar of its riding inner one: the left hand plays it, a step inward, with the inner
        // mallet; c again, a step outward, with the outer one. Its middle moves 0.01 and back
        val p = plan(listOf(note(0.0, 60), note(0.15, 62), note(0.3, 60)))

        p.sides() shouldBe listOf(Side.L, Side.L, Side.L)
        p.lands() shouldBe listOf(OUTER, INNER, OUTER)
        p.blows.map { it.at.x }.zip(listOf(0.545, 0.555, 0.545)).forEach { (x, expected) ->
            x shouldBe (expected plusOrMinus 1e-12)
        }
    }

    "a note handed to the hand that played last does not land under the other's riding mallet" {
        // (review round 3: the guard kept two riding inner mallets only half a bar apart.) A live song's marimba,
        // 57 to 96, bars of 1.25 / 24. The left hand plays a (69) with its outer mallet, its inner one riding at
        // 0.124; the right hand f (77). Before, the right hand took f with its outer mallet, its inner one riding at
        // 0.084, 0.04 from the left hand's; c sharp (73, at 0.104) then went to the right hand, struck 0.02 from the
        // left hand's riding mallet, and the left hand's a again lurched 0.11. Now the right hand plays f with its
        // inner mallet (with the outer one, the inner one would ride within a bar of the left hand's), the left hand
        // takes c sharp with its inner one and a again with its outer one: back where it was
        val marimba = ShowMarimba(low = 57, high = 96)
        val p = marimba.plan(listOf(note(0.0, 69), note(0.15, 77), note(0.3, 73), note(0.45, 69)))

        p.sides() shouldBe listOf(Side.L, Side.R, Side.L, Side.L)
        p.lands() shouldBe listOf(OUTER, INNER, INNER, OUTER)
        p.blows[3].at.x shouldBe (p.blows[0].at.x plusOrMinus 1e-12)

        val checked = p.checkHands(width = marimba.width)

        withClue("checked $checked") {
            (checked.nearRiding > 0) shouldBe true
        }
    }

    "however close the hands play, no hand strikes under the other's riding mallet, and no run lurches past its note" {
        // a dense line on marimbas as the show lays them out, the hands in turn, close together (see checkHands): no
        // hand strikes within half a bar of the other's riding inner mallet, two riding inner mallets keep a bar
        // apart, and a hand's step in a run moves it with the melody by at most the step, on one bar not at all
        var nearRiding = 0
        var bothRiding = 0

        for ((low, high) in SHOW_MARIMBAS) {
            val marimba = ShowMarimba(low = low, high = high)
            val p = marimba.plan(denseLine())

            withClue("the marimba from $low to $high, bars of ${marimba.width}") {
                val checked = p.checkHands(width = marimba.width)

                // the line is a dense one for both hands: all four mallets play, and most steps are a run's
                p.blows.map { it.side to it.lands }.toSet() shouldBe
                    setOf(Side.L to INNER, Side.L to OUTER, Side.R to INNER, Side.R to OUTER)
                checked.runSteps shouldBeGreaterThan 100

                nearRiding += checked.nearRiding
                bothRiding += checked.bothRiding
            }
        }

        // an inner mallet rides near the other hand now and then, and now and then both do (on some of the layouts:
        // on 45 to 96 and 36 to 84 the dense line never brings a riding mallet near the other hand)
        nearRiding shouldBeGreaterThan 0
        bothRiding shouldBeGreaterThan 0
    }

    "the mallets are told from the notes alone: the same notes, the same mallets, however the plan is asked" {
        val notes = twoHandLine()
        val whole = plan(notes)

        plan(notes) shouldBe whole

        // planned anew from any note on, going on from what the plan before carries on: the same mallets
        for (k in listOf(1, 7, 20, 33)) {
            val from = notes[k].t
            val rest = plan(notes.drop(k), before = plan(notes.take(k)).carryOn(from = from))

            withClue("from note $k") {
                rest.blows shouldBe whole.blows.drop(k)
            }
        }
    }

    "notes that sound together are one moment, shared between the hands: the low ones for the left" {
        // c, e, g, c within 30 ms: the left hand takes c and e, its mallets across them; the right hand g and c
        val p = plan(listOf(note(0.0, 60, v = 0.5), note(0.01, 64, v = 0.9), note(0.02, 67), note(0.025, 72, v = 0.3)))

        p.blows.map { it.t } shouldBe listOf(0.0, 0.0)
        p.blows.map { it.v } shouldBe listOf(1.0, 1.0)
        p.sides() shouldBe listOf(Side.L, Side.R)
        p.lands() shouldBe listOf(Landing.BOTH, Landing.BOTH)

        // the left hand: between e (0.4) and c (0.6), the way to the outer one (c, further left)
        p.blows[0].at.x shouldBe (0.5 plusOrMinus 1e-12)
        p.blows[0].half.x shouldBe (0.1 plusOrMinus 1e-12)
        // the right hand: between g (0.25) and c (0), the way to the outer one (c, further right)
        p.blows[1].at.x shouldBe (0.125 plusOrMinus 1e-12)
        p.blows[1].half.x shouldBe (-0.125 plusOrMinus 1e-12)

        // one note for each hand: each plays it with its inner mallet, the outer one riding further out
        val (left, right) = plan(listOf(note(0.0, 60), note(0.0, 72))).blows

        left.lands shouldBe INNER
        left.at.x shouldBe (0.655 plusOrMinus 1e-12)
        left.half shouldBe MarimbaPoint(x = 0.055, y = 0.0225, z = 0.0)
        right.lands shouldBe INNER
        right.at.x shouldBe (-0.055 plusOrMinus 1e-12)
        right.half shouldBe MarimbaPoint(x = -0.055, y = 0.0225, z = 0.0)

        // a note 30 ms after the first is a moment of its own
        plan(listOf(note(0.0, 60), note(0.03, 72))).blows.map { it.t } shouldBe listOf(0.0, 0.03)
    }

    "one note from hand to hand: each hand lands in its own lane along the bar, so two heads never strike one spot" {
        // (the maintainer, 2026-12-17, of the morse in "Noch seltsamere Dinge": "she hits the same spot with two
        // mallets, making the 'merge'")
        // (a d right of her middle: the left hand reaches it with its inner mallet, and so does the right one)
        val p = plan((0 until 6).map { note(it * 0.2, 74) })
        val bar = place(74)

        p.sides() shouldBe listOf(Side.L, Side.R, Side.L, Side.R, Side.L, Side.R)
        // the first blow finds the bar free; then, the bar lying on her right, the left hand reaches further across
        // to it: its lane lies farther from her, the right one's nearer
        (bar.x < 0) shouldBe true
        p.blows.map { it.at.z - bar.z }.zip(listOf(0.0, -0.04, 0.04, -0.04, 0.04, -0.04)).forEach { (got, want) ->
            got shouldBe (want plusOrMinus 1e-12)
        }

        // on her left it is the right hand that reaches across: the lanes the other way round (a note far to her
        // left first, so that the right hand comes to the bar at all)
        val low = plan(listOf(note(0.0, 60)) + (1 until 6).map { note(it * 0.2, 71) })
        val lowBar = place(71)
        val lanes = low.blows.filter { it.barX == lowBar.x && it.at.z != lowBar.z }

        (lowBar.x > 0) shouldBe true
        lanes.map { it.side }.toSet() shouldBe setOf(Side.L, Side.R)
        lanes.forEach { (it.at.z - lowBar.z) shouldBe ((if (it.side == Side.R) 0.04 else -0.04) plusOrMinus 1e-12) }

        // every blow still strikes that bar, and no two blows in a row land nearer than a mallet's head is wide
        p.blows.forEach { it.barX shouldBe bar.x }
        p.blows.zipWithNext().forEach { (a, b) -> (abs(a.at.z - b.at.z) >= 0.039) shouldBe true }

        // a bar the other hand left long ago is free again: the bar's own place
        plan(listOf(note(0.0, 74), note(2.0, 74))).blows.map { it.at.z } shouldBe listOf(bar.z, bar.z)

        // and the other hand on the bar beside it shares nothing
        plan(listOf(note(0.0, 74), note(0.2, 76))).blows.map { it.at.z } shouldBe listOf(bar.z, bar.z)
    }

    "notes that lie on one bar are one note: a note doubled an octave above the bars" {
        // 86 lies on the bar of 74: one note, the left hand's as the first of all
        val p = plan(listOf(note(0.0, 74), note(0.01, 86)))

        p.sides() shouldBe listOf(Side.L)
        p.blows.single().half.x shouldBe 0.055
    }

    "a plan goes on from what the one before carries on: the hand that played last, and each hand's last blow" {
        val notes = listOf(note(0.0, 60), note(0.5, 72), note(1.0, 62), note(1.5, 71), note(2.0, 60))
        val whole = plan(notes)
        val (l0, r05, l1, r15, l2) = whole.blows

        // forgotten before 1.2: the left hand played last; each hand's list begins with its last blow forgotten
        val carried = whole.carryOn(from = 1.2)

        carried shouldBe HandsBefore(last = Side.L, blows = mapOf(Side.L to l1, Side.R to r05))

        val rest = plan(notes.drop(3), before = carried)

        rest.blows shouldBe listOf(r15, l2)
        rest.byHand.getValue(Side.L) shouldBe listOf(l1, l2)
        rest.byHand.getValue(Side.R) shouldBe listOf(r05, r15)

        // forgotten before 1.8: only the right hand's blow went; the left hand keeps what it carried
        rest.carryOn(from = 1.8) shouldBe HandsBefore(last = Side.R, blows = mapOf(Side.L to l1, Side.R to r15))

        // all of it forgotten: the last blows of all; and a plan of nothing carries on what it was given
        whole.carryOn(from = Double.POSITIVE_INFINITY) shouldBe HandsBefore(last = Side.L, blows = mapOf(Side.L to l2, Side.R to r15))
        plan(emptyList(), before = carried).carryOn(from = Double.POSITIVE_INFINITY) shouldBe carried
        l0.side shouldBe Side.L
    }

    "a song that grows and forgets is played as the whole song: every note known keeps its hand and its place" {
        val events = tune()
        val whole = plan(Song(Recording(rpm = 30.0, events = events)).notesOf("lead"))
        val song = Song(rpm = 30.0)
        var planned: MarimbaPlan? = null
        var until = 0.0
        var steps = 0

        // as the player does it whenever the song has changed: plan anew from what the last plan carries on, and
        // compare with the whole reading: the blows of the notes known, and each hand's list from its last blow
        // forgotten. [how]: what changed the song since the last plan
        fun step(how: String) {
            val notes = song.notesOf("lead")
            val from = notes.firstOrNull()?.t ?: Double.POSITIVE_INFINITY
            val next = plan(notes, before = planned?.carryOn(from = from) ?: HandsBefore())
            val cut = min(from, until)

            planned = next
            steps++

            withClue("forgetting: step $steps ($how), the song from $from to $until") {
                next.blows shouldBe whole.blows.filter { it.t >= from && it.t < until }

                for (side in Side.entries) {
                    val hand = whole.byHand.getValue(side)

                    next.byHand.getValue(side) shouldBe
                        listOfNotNull(hand.lastOrNull { it.t < cut }) + hand.filter { it.t >= from && it.t < until }
                }
            }
        }

        for (n in 0 until 20) {
            // the song grows by nine moments, cut in the pause between two
            until = moment(9 * (n + 1)) - 0.075

            val more = events.filter { it.t >= moment(9 * n) - 0.075 && it.t < until }

            fun forget() {
                when (n) {
                    // once, all of it is forgotten: none of her notes is left, and the hands go on from the last of them
                    12 -> song.forget(before = until)
                    // else it forgets what lies three seconds behind, just after a moment's first note (on every fifth
                    // forget, a chord: the song is cut before it)
                    else -> song.forget(before = moment(9 * n - 11) + 0.003)
                }
            }

            if (n % 2 == 1) {
                // as the show does it: it forgets and adds in one go, and the player plans once
                forget()
                song.add(more)
                step(how = "forgot and added in one go")
            } else {
                song.add(more)
                step(how = "added")
                forget()
                step(how = "forgot")
            }
        }

        steps shouldBe 30
        whole.blows.size shouldBe whole.blows.count { it.t < until }
    }
})
