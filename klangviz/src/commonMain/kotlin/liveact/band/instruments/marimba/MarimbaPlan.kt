/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import io.peekandpoke.klang.viz.liveact.Timed
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.song.Note
import kotlin.math.abs

// Which hand of the marimba player plays which note, and where its two mallets land: plain arithmetic on her notes
// and the bars' places, so it has a spec (KLANG-00451). The player turns the places into the figure's vectors. All
// places are in the figure's own measures.

/** How far apart a hand's two mallet heads are when it plays one note or none, in the figure's measure: two bars or so. */
const val MALLETS_APART = 0.11

/** Notes that begin within this many seconds of each other sound together: one blow. */
private const val TOGETHER = 0.03

/** How high above the bars the mallet rides that does not play. */
private const val RIDE = 0.045

/** How wide a hand's two mallets open at most: an octave in the middle of the instrument. */
private const val REACH = 0.36

/** For how many seconds after a hand's blow its mallets are in the other hand's way. */
private const val IN_THE_WAY = 0.6

/** A hand's single notes less than this many seconds apart are a run: the step's way picks the mallet. */
private const val RUN = 0.6

/**
 * For how many seconds after a blow the hand is still where it played: later, the plan counts it as back at her middle
 * (the player itself moves the hand from one blow on to the next).
 */
private const val STAYS = 1.5

/**
 * How far from a bar's own place, along the bar, a hand's mallet lands while the other hand's is on the same bar, in
 * the figure's measure: each hand in its own lane, so two heads never strike one spot (the maintainer, 2026-12-17,
 * of the morse in "Noch seltsamere Dinge": "she hits the same spot with two mallets, making the 'merge'. So the
 * planer must include logic to avoid mallet-collisions"). The farther lane is for the hand that reaches further
 * across to the bar: the left hand's on her right, the right hand's on her left.
 */
const val SIDE_BY_SIDE = 0.04

/**
 * Which of a hand's mallets a blow lands on the bars: the inner one (the one nearer her middle), the outer one, or
 * both (two notes at once).
 */
enum class Landing { INNER, OUTER, BOTH }

/**
 * A place, or the way from one place to another, in the marimba player's own space: [x] to her left (where the low
 * notes lie), [y] up, [z] ahead of her.
 */
data class MarimbaPoint(val x: Double, val y: Double, val z: Double)

/**
 * One blow of one hand, with its two mallets: when ([t]), how hard ([v]), which hand ([side]), with which of its
 * mallets ([lands]), and where. [at] is the place between the two heads and [half] the way from there to the outer
 * mallet's head (the inner one's is as far the other way). Where the hand plays one note, the mallet that plays it
 * lands on the bar and the other one rides beside it, above the bars. [barX] is where across the instrument ([x] of
 * the place, as the bar's place gives it) the bar lies that the playing mallet struck: where both played, the inner
 * one's.
 */
data class MalletBlow(
    override val t: Double,
    val v: Double,
    val side: Side,
    val lands: Landing,
    val at: MarimbaPoint,
    val half: MarimbaPoint,
    val barX: Double,
) : Timed

/**
 * Where the hands were before the first note known, where the song has forgotten its past: the hand that played
 * [last], and each hand's last blow ([blows]). The hands go on from there, so no note that is still known changes
 * hands, and each hand's list begins with its last blow forgotten: the mallet stays where that blow left it. As a
 * song begins: the right hand counts as the one that played last (so the left one begins), and no hand has played.
 */
data class HandsBefore(val last: Side = Side.R, val blows: Map<Side, MalletBlow> = emptyMap())

/**
 * The hands' plan, begun from [before]: every blow in order ([blows]), and each hand's blows in order ([byHand]),
 * each hand's list beginning with its last blow forgotten where it has one.
 */
data class MarimbaPlan(
    val before: HandsBefore,
    val blows: List<MalletBlow>,
    val byHand: Map<Side, List<MalletBlow>>,
) {
    /**
     * What the hands carry on to the next plan, where the song now begins at [from] (the time of the first note it
     * still knows; infinity where it knows none): of the blows that went, the hand of the last one and each hand's
     * last one; where nothing of a hand went, what this plan began from.
     */
    fun carryOn(from: Double): HandsBefore {
        // what the song has forgotten since this plan: the hands go on from the last of it
        val gone = blows.filter { it.t < from }
        val blowsBefore = before.blows.toMutableMap()

        for (side in Side.entries) {
            gone.lastOrNull { it.side == side }?.let { blowsBefore[side] = it }
        }

        return HandsBefore(last = gone.lastOrNull()?.side ?: before.last, blows = blowsBefore)
    }
}

/**
 * Which hand plays which of [notes] (sorted by time, as far as the song knows them), going on from [before]: a
 * single note with one of a hand's mallets, the hands in turn but never crossing over each other; notes that sound
 * together with as many mallets as they need, shared between the hands by [malletShare].
 *
 * Which of its two mallets a hand plays a single note with (the maintainer, 2026-11-26: "Rune (or any Marimba player)
 * when equipped with four mallets actually needs to use all four"; the rule, 2026-12-15):
 * - in a run (the hand's last blow was one note, less than [RUN] seconds ago), the mallet on the side the step goes
 *   to: from the inner mallet the outer one only for a step outward, from the outer one the inner one only for a step
 *   inward, else the same one again (so the hand never moves past the note, and back against the melody by at most
 *   its mallets' distance less the step: a zigzag takes both mallets in turn, a scale one mallet); on the same bar,
 *   the same one again. A leap needs no rule of its own: for a step beyond half the mallets' distance the rule below
 *   gives the same mallet;
 * - else by where the bar lies: the outer mallet for a bar further out than the hand is, the inner one for a bar
 *   nearer her middle, so the hand moves less. Where the hand played less than [STAYS] seconds ago, it is where that
 *   blow left it; else the plan counts it as back at her middle.
 * - the outer mallet does not play where the inner one would then ride beyond the other hand's inner mallet, or
 *   within half a bar of it where that one played, within a whole bar where it rides too, while that hand is in the
 *   way (within [IN_THE_WAY] seconds of its blow): the hand plays with its inner one there. So two riding inner
 *   mallets are never closer than a bar (review round 3: half a bar let the zones the hand choice keeps by each of
 *   them overlap, and a note handed to the hand that played last could be struck under the other's riding mallet).
 *
 * Which hand plays a single note: the hands in turn, but where the other hand is in the way and the note lies on its
 * side of its inner mallet, the other hand plays it. Where that inner mallet played, a note up to half a bar beyond
 * it is still this hand's; where it rides above the bars (its hand played with the outer one), a note is this hand's
 * only at least half a bar on this hand's side of it (review round 2: else this hand struck under the riding mallet,
 * and the riding hand, taking the next note in its run with the inner mallet the clash guard left it, lurched a
 * mallet's width past that note). A note the other hand takes so lies within half a bar of its inner mallet, or on
 * its side of it, and where this hand's inner mallet rides too, that one is a bar or more further on: so no hand
 * strikes within half a bar of the other's riding mallet, whichever hand the note goes to.
 *
 * Where a hand plays a bar the other hand played less than [STAYS] seconds ago, its mallet lands [SIDE_BY_SIDE] to
 * its own side along the bar, not on the bar's place itself: two hands on one bar (a note repeated hand to hand, a
 * roll) strike side by side, as a player's do, and their heads never meet.
 *
 * So both mallets of a hand take turns in a line of single notes that turns, and the hands in turn make all four go,
 * as a player with four mallets in the Stevens grip does. Like the hands, the choice is told from the notes alone: from
 * the two hands' last blows (carried on in [before] where the song forgot them), and nothing else.
 *
 * [place] gives where a mallet lands on the bar of a note (its midi number): notes that lie on one bar have the same
 * place, and no two bars share one. [barWidth] is how wide a bar is, [s] the figure's measure. What comes back is
 * the plan, its places as [place] gives them.
 */
fun planMarimba(
    notes: List<Note>,
    before: HandsBefore,
    place: (Int) -> MarimbaPoint,
    barWidth: Double,
    s: Double,
): MarimbaPlan {
    val hands = Side.entries.associateWith { side -> listOfNotNull(before.blows[side]).toMutableList() }
    val all = mutableListOf<MalletBlow>()
    var last = before.last
    val where = before.blows.toMutableMap()

    /** Where the [side]'s inner mallet is at [t] where it is in the other hand's way (its last blow is recent). */
    fun innerInTheWay(side: Side, t: Double): Double? {
        val there = where[side] ?: return null

        return if (t - there.t < IN_THE_WAY) there.at.x - there.half.x else null
    }

    /** Which of the [hand]'s two mallets plays the one bar at [at] at [t] (see the rule above). */
    fun malletFor(hand: Side, at: MarimbaPoint, t: Double): Landing {
        val mine = where[hand]
        val since = if (mine != null) t - mine.t else Double.POSITIVE_INFINITY
        val single = mine != null && mine.lands != Landing.BOTH
        val step = if (mine != null) abs(at.x - mine.barX) else Double.POSITIVE_INFINITY
        val inRun = single && since < RUN
        // where the hand is: where its last blow left it, or back at her middle
        val from = if (mine != null && since < STAYS) mine.at.x else 0.0
        val chosen = when {
            // a run on one bar: the same mallet again (the bars' places are exact, and neighbours lie half a bar
            // apart or more)
            mine != null && inRun && step < barWidth / 4 -> mine.lands
            // a run: the mallet on the side the step goes to; from the inner one, the outer one only for a step
            // outward, from the outer one, the inner one only for a step inward
            mine != null && inRun -> if ((at.x - mine.barX) * hand.sign > 0) Landing.OUTER else Landing.INNER
            // by where the bar lies: further out than the hand, the outer one
            (at.x - from) * hand.sign > 0 -> Landing.OUTER
            else -> Landing.INNER
        }

        if (chosen != Landing.OUTER) {
            return chosen
        }

        // the outer mallet plays only where the inner one, riding a mallet's interval further in, stays on this
        // hand's side of the other hand's inner mallet, at least half a bar from it, a whole bar where that one
        // rides too (its hand played with the outer mallet)
        val other = innerInTheWay(side = hand.other, t = t) ?: return Landing.OUTER
        val riding = at.x - hand.sign * MALLETS_APART * s
        val margin = if (where[hand.other]?.lands == Landing.OUTER) barWidth else barWidth / 2

        return if ((riding - other) * hand.sign < margin) Landing.INNER else Landing.OUTER
    }

    /** The [hand] plays the [struck] bars (one or two) at [t], as hard as [v], with the mallets [lands] names. */
    fun blow(hand: Side, struck: List<MarimbaPoint>, t: Double, v: Double, lands: Landing) {
        val half = when (lands) {
            // the inner mallet plays one note: the outer one rides beside it, further out and above the bars
            Landing.INNER -> MarimbaPoint(x = hand.sign * MALLETS_APART / 2 * s, y = RIDE / 2 * s, z = 0.0)
            // the outer mallet plays one note: the inner one rides beside it, further in and above the bars (the way
            // to the outer head goes down to the bar)
            Landing.OUTER -> MarimbaPoint(x = hand.sign * MALLETS_APART / 2 * s, y = -RIDE / 2 * s, z = 0.0)
            // two: the outer mallet takes the bar further out (the left hand's lower one, the right hand's higher).
            // (Halving is exact, and a sum of two is the same either way round, so the order of the sum changes no
            // bit. The `0.0 +` is the vector the figure's sum began with: it keeps even the sign of a zero as that
            // sum gave it, since 0.0 + -0.0 is 0.0.)
            Landing.BOTH -> {
                val (inner, outer) = struck.sortedBy { it.x * hand.sign }

                MarimbaPoint(
                    x = 0.0 + outer.x * 0.5 + inner.x * -0.5,
                    y = 0.0 + outer.y * 0.5 + inner.y * -0.5,
                    z = 0.0 + outer.z * 0.5 + inner.z * -0.5,
                )
            }
        }
        // the bar the playing mallet strikes (where both play, the inner one's)
        val bar = when (lands) {
            Landing.OUTER -> struck.single()
            Landing.INNER, Landing.BOTH -> struck.minBy { it.x * hand.sign }
        }
        // the middle between the heads: from the bar the outer mallet plays, back by the half; from the inner one's
        // bar, on by it
        val at = when (lands) {
            Landing.OUTER -> MarimbaPoint(x = bar.x - half.x, y = bar.y - half.y, z = bar.z - half.z)
            Landing.INNER, Landing.BOTH -> MarimbaPoint(x = bar.x + half.x, y = bar.y + half.y, z = bar.z + half.z)
        }
        val hit = MalletBlow(t = t, v = v, side = hand, lands = lands, at = at, half = half, barX = bar.x)

        all.add(hit)
        hands.getValue(hand).add(hit)
        where[hand] = hit
        last = hand
    }

    var i = 0

    while (i < notes.size) {
        // what sounds together is one moment
        var end = i + 1

        while (end < notes.size && notes[end].t - notes[i].t < TOGETHER) {
            end++
        }

        val together = notes.subList(i, end)
        val t = together.first().t

        i = end

        // (notes that lie on one bar, as a note doubled an octave beyond the bars does, are one note)
        val struck = together.map { place(it.midi) }.distinct()
        val v = together.maxOf { it.v }

        if (struck.size == 1) {
            // one note: the hands play in turn, but never crossing over each other
            val at = struck.single()
            var hand = last.other
            val other = hand.other
            // where the other hand's inner mallet is, the one nearest this hand (its blow's middle less the way to its
            // outer one)
            val recent = innerInTheWay(side = other, t = t)
            // how far beyond it the note may lie: half a bar where it played, and half a bar short of it where it
            // rides above the bars (its hand played with the outer mallet), so that no hand strikes under it
            val slack = if (where[other]?.lands == Landing.OUTER) -barWidth / 2 else barWidth / 2

            // the left hand is on the side of the low notes (x > 0): it never plays to the right of the right hand's
            // mallets, nor between them, nor under the right hand's riding inner mallet; the right hand the same way
            // round. (A note so handed over never lands under the riding inner mallet of this hand either: two riding
            // inner mallets keep a bar apart, see malletFor.)
            if (recent != null && ((hand == Side.L && at.x < recent - slack) || (hand == Side.R && at.x > recent + slack))) {
                hand = other
            }

            // the other hand's mallet still on this bar: this one lands beside it, in its own lane along the bar
            val shared = where[hand.other]?.let { t - it.t < STAYS && abs(it.barX - at.x) < barWidth / 4 } ?: false
            // (the farther lane for the hand that reaches further across to the bar: the left hand's on her right, the
            // right hand's on her left. Its shaft lies flatter across the instrument, and from the nearer lane the
            // other hand's shaft, coming steeper, lay through its head)
            val farther = if (at.x < 0) Side.L else Side.R
            val lane = if (hand == farther) SIDE_BY_SIDE else -SIDE_BY_SIDE
            val spot = if (shared) at.copy(z = at.z + lane * s) else at

            blow(hand = hand, struck = listOf(spot), t = t, v = v, lands = malletFor(hand = hand, at = at, t = t))

            continue
        }

        // several: shared between the hands, the low ones for the left (the low notes lie at x > 0)
        val share = malletShare(places = struck.map { -it.x }, reach = REACH * s)

        for ((hand, mine) in listOf(Side.L to share.low, Side.R to share.high)) {
            // (a hand with one note of the moment plays it with its inner mallet, the one towards the other hand's)
            if (mine.isNotEmpty()) {
                val lands = if (mine.size == 2) Landing.BOTH else Landing.INNER

                blow(hand = hand, struck = mine.map { struck[it] }, t = t, v = v, lands = lands)
            }
        }
    }

    return MarimbaPlan(before = before, blows = all, byHand = hands)
}
