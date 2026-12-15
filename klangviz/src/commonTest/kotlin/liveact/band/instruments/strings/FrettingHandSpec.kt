/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.hand.Digit
import io.peekandpoke.klang.viz.liveact.band.hand.HandJoint
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.song.Strum
import io.peekandpoke.klang.viz.liveact.song.Wobble
import kotlin.math.abs

private val neck = Neck()
private val skeleton = HandSkeleton()

/** A pluck at [t] held [held] seconds, in the hand position [position], of [stops], with [wobble]. */
private fun pluck(t: Double, position: Int, vararg stops: Stop, held: Double = 0.5, wobble: Wobble = Wobble.NONE) = Fingered(
    strum = Strum(t = t, d = held, midi = 40, v = 1.0, all = listOf(40), wobble = wobble),
    grip = Grip(position = position, stops = stops.toList()),
    way = 1.0,
)

/** Where [finger]'s tip is in the neck's frame, for the hand [at]. */
private fun tipOf(at: FretHand, finger: Digit): Vec3 =
    at.wrist + at.basis * skeleton.forward(pose = at.pose, side = Side.L)[HandJoint.tipOf(finger)].position

/** Where a fingertip goes to press [stop]: on the string, the pad's thickness above the board. */
private fun pressOf(stop: Stop): Vec3 = neck.pressAt(stop) + Vec3(x = 0.0, y = 0.0, z = neck.height + FrettingHand.PAD)

class FrettingHandSpec : StringSpec({

    "the twelfth fret halves the string; a finger stops it just behind its fret; the strings fan out from low to high" {
        neck.fretAt(12) shouldBe (neck.scale / 2 plusOrMinus 1e-9)
        neck.stopAt(0) shouldBe 0.0
        neck.stopAt(5) shouldBeGreaterThan neck.fretAt(4)
        neck.stopAt(5) shouldBeLessThan neck.fretAt(5)
        (neck.fretAt(5) - neck.stopAt(5)) shouldBeLessThan (neck.stopAt(5) - neck.fretAt(4))
        neck.stringAt(0, 0.0) shouldBe (-neck.nutSpread / 2 plusOrMinus 1e-12)
        neck.stringAt(5, 0.0) shouldBe (neck.nutSpread / 2 plusOrMinus 1e-12)
        neck.stringAt(5, neck.scale) shouldBe (neck.bridgeSpread / 2 plusOrMinus 1e-12)
        neck.stringAt(2, 0.1) shouldBeLessThan neck.stringAt(3, 0.1)
    }

    "one finger per fret: each fret of the position its own finger, every fingertip on its stop on the middle strings" {
        // the outer strings are not reached by every finger yet (see FrettingHand: the wrist does not roll)
        for (position in listOf(3, 5, 9, 12)) {
            for (string in 1..3) {
                FrettingHand.FINGERS.forEachIndexed { k, finger ->
                    val stop = Stop(string = string, fret = position + k)
                    val at = FrettingHand(plucks = listOf(pluck(1.0, position, stop)), neck = neck, skeleton = skeleton).at(1.01)

                    withClue("position $position, $stop") {
                        at.pressed shouldBe mapOf(stop to finger)
                        tipOf(at, finger).distanceTo(pressOf(stop)) shouldBeLessThan 0.002
                    }
                }
            }
        }
    }

    "an open string needs no finger: nothing is pressed, every fingertip stays above the strings" {
        val at = FrettingHand(plucks = listOf(pluck(1.0, 3, Stop(string = 2, fret = 0))), neck = neck, skeleton = skeleton).at(1.01)

        at.pressed shouldBe emptyMap()

        for (finger in FrettingHand.FINGERS) {
            withClue(finger) { tipOf(at, finger).z shouldBeGreaterThan neck.height + FrettingHand.PAD }
        }
    }

    "a finger with nothing to do hovers above the strings while another presses" {
        val at = FrettingHand(plucks = listOf(pluck(1.0, 5, Stop(string = 1, fret = 5))), neck = neck, skeleton = skeleton).at(1.01)

        for (finger in listOf(Digit.Middle, Digit.Ring, Digit.Little)) {
            withClue(finger) { tipOf(at, finger).z shouldBeGreaterThan neck.height + FrettingHand.PAD + FrettingHand.LIFT / 2 }
        }
    }

    "a finger lets go once its note is no longer held" {
        val hand = FrettingHand(
            plucks = listOf(pluck(1.0, 5, Stop(string = 1, fret = 6), held = 0.2), pluck(2.0, 5, Stop(string = 0, fret = 5))),
            neck = neck,
            skeleton = skeleton,
        )

        hand.at(1.1).pressed shouldBe mapOf(Stop(string = 1, fret = 6) to Digit.Middle)
        hand.at(1.5).pressed shouldBe emptyMap()
        hand.at(2.0).pressed shouldBe mapOf(Stop(string = 0, fret = 5) to Digit.Index)
    }

    "the hand stays in its position, and slides to the next one just before its note" {
        val hand = FrettingHand(
            plucks = listOf(pluck(1.0, 1, Stop(string = 0, fret = 1)), pluck(2.0, 7, Stop(string = 0, fret = 7))),
            neck = neck,
            skeleton = skeleton,
        )
        val low = hand.wristAt(1.0).x
        val high = hand.wristAt(7.0).x

        hand.at(1.5).wrist.x shouldBe (low plusOrMinus 1e-12)
        hand.at(1.5).position shouldBe 1.0
        hand.at(2.0 - FrettingHand.SHIFT / 2).wrist.x shouldBeGreaterThan low
        hand.at(2.0 - FrettingHand.SHIFT / 2).wrist.x shouldBeLessThan high
        hand.at(2.0).wrist.x shouldBe (high plusOrMinus 1e-12)
        hand.at(2.0).position shouldBe 7.0
    }

    "between quick notes the note before a move is still held for a while before the hand goes" {
        val slot = 60.0 / 34.5 / 16
        val stop = Stop(string = 1, fret = 8)
        val hand = FrettingHand(
            plucks = listOf(pluck(1.0, 7, stop, held = slot * 0.97), pluck(1.0 + slot, 5, Stop(string = 1, fret = 5))),
            neck = neck,
            skeleton = skeleton,
        )
        // most of the way into the half of the slot the note is held
        val early = hand.at(1.0 + slot * 0.45)

        early.pressed shouldBe mapOf(stop to Digit.Middle)
        early.position shouldBe 7.0
    }

    "before its pluck a finger comes down toward its stop" {
        val stop = Stop(string = 1, fret = 6)
        val hand = FrettingHand(
            plucks = listOf(pluck(1.0, 5, Stop(string = 0, fret = 5), held = 0.1), pluck(2.0, 5, stop)),
            neck = neck,
            skeleton = skeleton,
        )
        val waiting = tipOf(hand.at(1.5), Digit.Middle).distanceTo(pressOf(stop))
        val coming = tipOf(hand.at(2.0 - FrettingHand.LEAD / 2), Digit.Middle).distanceTo(pressOf(stop))

        coming shouldBeLessThan waiting
        coming shouldBeGreaterThan 0.0005
    }

    "no fingertip jumps: not at a pluck, nor where a press ends, in a quick legato line that moves and changes strings" {
        // sixteenths as the melody guitar plays them (34.5 cycles a minute), held 0.97 of their slot
        val slot = 60.0 / 34.5 / 16
        val line = listOf(
            5 to Stop(string = 1, fret = 5), 5 to Stop(string = 1, fret = 7), 5 to Stop(string = 2, fret = 5),
            5 to Stop(string = 2, fret = 7), 5 to Stop(string = 2, fret = 7), 5 to Stop(string = 3, fret = 6),
            5 to Stop(string = 3, fret = 0), 7 to Stop(string = 1, fret = 7), 7 to Stop(string = 2, fret = 9),
            7 to Stop(string = 1, fret = 10), 7 to Stop(string = 2, fret = 8), 5 to Stop(string = 1, fret = 5),
        )
        val plucks = line.mapIndexed { k, (position, stop) -> pluck(1.0 + k * slot, position, stop, held = slot * 0.97) }
        val hand = FrettingHand(plucks = plucks, neck = neck, skeleton = skeleton)
        // the plucks, the gates' ends, the leads' and the shifts' starts, and a dense sweep over the whole line (which
        // takes in where a shortened release and lead meet)
        val marks = plucks.flatMap { listOf(it.t, it.t + slot * 0.97, it.t - FrettingHand.LEAD, it.t - FrettingHand.SHIFT) }
        val sweep = (0 until 2000).map { 0.9 + it * (plucks.last().t + 0.3 - 0.9) / 2000 }
        val moments = marks + sweep

        for (moment in moments) {
            val before = hand.at(moment - 1e-7)
            val after = hand.at(moment + 1e-7)

            for (finger in FrettingHand.FINGERS) {
                withClue("$finger at $moment") {
                    tipOf(before, finger).distanceTo(tipOf(after, finger)) shouldBeLessThan 0.001
                }
            }
        }
    }

    "between two quick notes on the same stop the finger hardly lifts" {
        val slot = 60.0 / 34.5 / 16
        val stop = Stop(string = 2, fret = 6)
        val hand = FrettingHand(
            plucks = listOf(pluck(1.0, 5, stop, held = slot * 0.97), pluck(1.0 + slot, 5, stop, held = slot * 0.97)),
            neck = neck,
            skeleton = skeleton,
        )
        val between = hand.at(1.0 + slot * 0.985)

        between.pressed shouldBe emptyMap()
        tipOf(between, Digit.Middle).distanceTo(pressOf(stop)) shouldBeLessThan 0.001
    }

    "a finger wanted on another string next leaves its stop in time, and the stop is no longer lit" {
        val first = Stop(string = 1, fret = 5)
        val hand = FrettingHand(
            plucks = listOf(pluck(1.0, 5, first, held = 1.0), pluck(2.0, 5, Stop(string = 3, fret = 5))),
            neck = neck,
            skeleton = skeleton,
        )

        hand.at(1.9).pressed shouldBe mapOf(first to Digit.Index)
        hand.at(2.0 - FrettingHand.LEAD / 2).pressed shouldBe emptyMap()
    }

    "a time of no number shows the hand before the first note, pressing nothing" {
        val at = FrettingHand(
            plucks = listOf(pluck(1.0, 5, Stop(string = 0, fret = 5)), pluck(2.0, 9, Stop(string = 0, fret = 9))),
            neck = neck,
            skeleton = skeleton,
        ).at(Double.NaN)

        at.position shouldBe 5.0
        at.pressed shouldBe emptyMap()
    }

    "the hand rocks along the string while a note with a vibrato is held, and stands still without one (KLANG-00485)" {
        val stop = Stop(string = 2, fret = 5)
        val vibrato = Wobble(vibrato = 0.3, vibratoRate = 5.0)
        val rocking = FrettingHand(plucks = listOf(pluck(1.0, 5, stop, held = 1.0, wobble = vibrato)), neck = neck, skeleton = skeleton)
        val still = FrettingHand(plucks = listOf(pluck(1.0, 5, stop, held = 1.0)), neck = neck, skeleton = skeleton)
        val rest = still.at(1.5).wrist
        // a rock and a quarter in at 5 Hz, the swell in: the hand at its furthest
        val furthest = 1.0 + 1.25 / 5.0
        val far = rocking.at(furthest)

        // a rock of a millimetre at least, so the checks below see it
        FretWiggle.size(vibrato) shouldBeGreaterThan 0.001
        (far.wrist.x - rest.x) shouldBe (FretWiggle.size(vibrato) plusOrMinus 1e-9)
        far.wrist.y shouldBe (rest.y plusOrMinus 1e-12)
        far.wrist.z shouldBe (rest.z plusOrMinus 1e-12)
        // the finger stays on its stop, and its tip rolls only a share of the way with the hand
        far.pressed shouldBe mapOf(stop to Digit.Index)
        (tipOf(far, Digit.Index).x - tipOf(still.at(furthest), Digit.Index).x) shouldBe
            (FretWiggle.ROLL * FretWiggle.size(vibrato) plusOrMinus 0.0005)

        for (t in listOf(1.2, 1.5, 1.8)) {
            withClue(t) { still.at(t).wrist.x shouldBe (rest.x plusOrMinus 1e-12) }
        }

        // not before the note, and not after it is held: at crests of the rock (0.95 s and 2.25 s, a quarter of a
        // rock off the note's start at 5 Hz), where a rocking hand would be at its furthest
        rocking.at(0.95).wrist.x shouldBe (rest.x plusOrMinus 1e-12)
        rocking.at(2.25).wrist.x shouldBe (rest.x plusOrMinus 1e-12)
    }

    "the hand stands still once the note's gate ends, though the next pluck is still to come (KLANG-00485)" {
        val stop = Stop(string = 2, fret = 5)
        val vibrato = Wobble(vibrato = 0.3, vibratoRate = 5.0)
        val hand = FrettingHand(
            plucks = listOf(pluck(1.0, 5, stop, held = 0.5, wobble = vibrato), pluck(2.0, 5, stop, held = 0.5)),
            neck = neck,
            skeleton = skeleton,
        )
        val rest = hand.wristAt(5.0).x

        // a crest of the rock while the note is held (1.15 s), and one after its gate, before the next pluck (1.75 s)
        abs(hand.at(1.15).wrist.x - rest) shouldBe (FretWiggle.size(vibrato) plusOrMinus 1e-9)
        hand.at(1.75).wrist.x shouldBe (rest plusOrMinus 1e-12)
    }

    "a note on an open string does not rock the hand: no finger stops it" {
        val open = FrettingHand(
            plucks = listOf(pluck(1.0, 5, Stop(string = 2, fret = 0), held = 1.0, wobble = Wobble(vibrato = 0.5, tremolo = 1.0))),
            neck = neck,
            skeleton = skeleton,
        )
        val rest = open.wristAt(5.0).x

        for (t in listOf(1.2, 1.25, 1.3, 1.5)) {
            withClue(t) { abs(open.at(t).wrist.x - rest) shouldBeLessThan 1e-12 }
        }
    }
})
