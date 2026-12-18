/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.measures.LOOK_BARS

/** The recording's pace: a bar of some 1.64 s. */
private const val BAR = 240.0 / (36.5 * 4)

private fun rounds(
    seed: Int = 0,
    handsAfter: Double = 1.0,
    hands: Map<Player, List<HandLook>> = Player.entries.associateWith { STRING_HANDS },
    kinds: Map<RoundKind, Double> = CameraSheet.KIND_WEIGHTS,
) = Rounds(
    seed = seed,
    bar = BAR,
    looks = Player.entries.associateWith { castLooksOf(it) },
    seldom = emptyList(),
    strolls = null,
    kinds = kinds,
    hands = hands,
    handsAfter = handsAfter,
)

/** A note every second, for longer than the rounds the specs ask for (400 rounds of some 79 s). */
private val NOTES: List<Double> = (0 until 33_000).map { it.toDouble() }

/** Everyone plays a note every second, all the time. */
private val everyone: (Player) -> List<Double> = { NOTES }

/** [player] plays [inside] notes in the look number [i] of round [n] (and all the time elsewhere), the others all the time. */
private fun Rounds.only(player: Player, inside: Int, n: Int, i: Int): (Player) -> List<Double> {
    val a = begins(n = n, i = i)
    val b = a + LOOK_BARS * bar
    val theirs = (NOTES.filter { it < a || it >= b } + (0 until inside).map { a + 0.1 * (it + 1) }).sorted()

    return { if (it == player) theirs else NOTES }
}

/** The look [i] of round [n], with the whole song known. */
private fun Rounds.look(n: Int, i: Int, playsAt: (Player) -> List<Double> = everyone): Subject =
    chooseLook(rounds = this, n = n, i = i, now = start + (n + 1) * length, playsAt = playsAt, before = LookPlan()).what

/** The rounds among the first [count] whose look [i] is a portrait. */
private fun Rounds.portraitsAt(i: Int, count: Int = 200): List<Int> = (0 until count).filter { look(n = it, i = i) is Subject.OnPlayer }

class CameraSheetSpec : StringSpec({

    "after a portrait, the next look may show the same player's hands" {
        val r = rounds()

        for (i in listOf(0, 1, 3)) {
            val ns = r.portraitsAt(i)

            ns.size shouldBeGreaterThan 10

            for (n in ns) {
                withClue("round $n, look ${i + 1}") {
                    val portrait = r.look(n = n, i = i)
                    val next = r.look(n = n, i = i + 1).shouldBeInstanceOf<Subject.OnHands>()

                    next.player shouldBe portrait.player
                    (next.look in STRING_HANDS) shouldBe true
                }
            }
        }
    }

    "never the hands out of the blue: not as the first of a row, nor after the stage or after the hands" {
        val r = rounds()

        for (n in 0 until 200) {
            withClue("round $n") {
                (r.look(n = n, i = 0) is Subject.OnHands) shouldBe false
                (r.look(n = n, i = 3) is Subject.OnHands) shouldBe false

                for (i in listOf(1, 2, 4)) {
                    if (r.look(n = n, i = i) is Subject.OnHands) {
                        r.look(n = n, i = i - 1).shouldBeInstanceOf<Subject.OnPlayer>()
                    }
                }
            }
        }
    }

    "the look after the hands shows someone else" {
        val r = rounds()

        for (n in r.portraitsAt(0)) {
            val hands = r.look(n = n, i = 1)

            withClue("round $n") {
                r.look(n = n, i = 2).player shouldNotBe hands.player
            }
        }
    }

    "the hands only where the player still plays in the look's time: three notes or more" {
        val r = rounds()

        for (n in r.portraitsAt(0).take(20)) {
            val player = checkNotNull(r.look(n = n, i = 0).player)

            withClue("round $n") {
                (r.look(n = n, i = 1, playsAt = r.only(player = player, inside = 0, n = n, i = 1)) is Subject.OnHands) shouldBe false
                (r.look(n = n, i = 1, playsAt = r.only(player = player, inside = 2, n = n, i = 1)) is Subject.OnHands) shouldBe false
                (r.look(n = n, i = 1, playsAt = r.only(player = player, inside = 3, n = n, i = 1)) is Subject.OnHands) shouldBe true
            }
        }
    }

    "the seed picks among the player's close shots" {
        val r = rounds()
        val picked = r.portraitsAt(0).map { (r.look(n = it, i = 1) as Subject.OnHands).look }.toSet()

        picked shouldBe STRING_HANDS.toSet()
    }

    "where the player has no close shots, there are no hands" {
        val none = rounds(hands = emptyMap())

        for (m in none.portraitsAt(0)) {
            (none.look(n = m, i = 1) is Subject.OnHands) shouldBe false
        }
    }

    "without the sheet's chance there are no hands; with some, about as often as it says" {
        val off = rounds(handsAfter = 0.0)

        for (n in 0 until 200) {
            for (i in 0 until LOOKS_A_ROUND) {
                (off.look(n = n, i = i) is Subject.OnHands) shouldBe false
            }
        }

        val some = rounds(handsAfter = 0.4)
        val after = some.portraitsAt(0, count = 380)
        val share = after.count { some.look(n = it, i = 1) is Subject.OnHands } / after.size.toDouble()

        share shouldBeGreaterThan 0.3
        share shouldBeLessThan 0.5
    }

    "a kind of round without weight is never drawn; with none at all every round is looks" {
        val noFlight = rounds(kinds = CameraSheet.KIND_WEIGHTS - RoundKind.Flight + (RoundKind.Circle to 0.0))
        val drawn = (0 until 300).map { noFlight.drawn(it) }

        (RoundKind.Flight in drawn) shouldBe false
        (RoundKind.Circle in drawn) shouldBe false
        drawn.toSet() shouldBe setOf(RoundKind.Arc, RoundKind.Reverse, RoundKind.Looks, RoundKind.Crowd)

        val nothing = rounds(kinds = mapOf(RoundKind.Flight to Double.NaN))

        (0 until 20).map { nothing.drawn(it) }.toSet() shouldBe setOf(RoundKind.Looks)
    }

    "only one kind with weight: every round is that kind" {
        val circles = rounds(kinds = mapOf(RoundKind.Circle to 1.0))

        (0 until 20).map { circles.drawn(it) }.toSet() shouldBe setOf(RoundKind.Circle)
    }
})
