/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.measures.Placement
import io.peekandpoke.klang.viz.liveact.song.RecordedEvent
import io.peekandpoke.klang.viz.liveact.song.Recording
import io.peekandpoke.klang.viz.liveact.song.Song
import kotlin.math.floor

/** The recording's pace: a bar of some 1.64 s, a round of some 79 s. */
private const val RPM = 36.5
private const val BAR = 240.0 / (RPM * 4)

/** A round's looks in the order they are shown: the early two first. */
private val SHOWN = listOf(3, 4, 0, 1, 2)

/** The cast's: the marimba and the trumpet play seldom, and the frontwoman strolls. */
private val SELDOM = listOf(Player.Rune, Player.Sirene)

/** The looks at [player] as Der Schmetterling's cast seats the band: Wucht at the kit, Rune at the marimba (CameraSheetSpec too). */
internal fun castLooksOf(player: Player): List<Placement> = looksOf(player = player, kit = Player.Wucht, marimba = Player.Rune)

private fun rounds(
    seed: Int = 0,
    force: RoundKind? = null,
    arcless: Set<Player> = emptySet(),
    memory: CameraMemory = CameraMemory.NONE,
    after: Double = 0.0,
) = Rounds(
    seed = seed,
    memory = memory,
    after = after,
    bar = BAR,
    looks = Player.entries.associateWith { castLooksOf(it) },
    seldom = SELDOM,
    strolls = Player.Sirene,
    force = force,
    arcless = arcless,
)

private fun look(rounds: Rounds, n: Int, i: Int, now: Double, playsAt: (Player) -> List<Double>, before: LookPlan = LookPlan()) =
    chooseLook(rounds = rounds, n = n, i = i, now = now, playsAt = playsAt, before = before)

private fun kind(rounds: Rounds, n: Int, now: Double, playsAt: (Player) -> List<Double>, before: LookPlan = LookPlan()) =
    chooseKind(rounds = rounds, n = n, now = now, playsAt = playsAt, before = before)

/** What a look shows, so two can be compared: the player (null for the stage) and the placement or the close shot. */
private fun Subject.seen(): Pair<Player?, Any> = when (this) {
    is Subject.Angle -> null to angle
    is Subject.OnPlayer -> player to look
    is Subject.OnHands -> player to look
}

/** The song as far as it is known: [players] each play a note every quarter second from [from] to [to]. */
private fun playing(vararg players: Player, from: Double, to: Double): (Player) -> List<Double> = { player ->
    if (player in players) {
        (0 until ((to - from) * 4).toInt()).map { from + it * 0.25 }
    } else {
        emptyList()
    }
}

/** The first round whose looks [looks] the seed does not give to the stage from another angle. */
private fun Rounds.withPlayers(vararg looks: Int): Int = (0 until 100).first { n -> looks.all { chance(n = n, i = it, salt = 1) >= 0.2 } }

/**
 * Six players for six minutes, each in stretches of four seconds in which they play a note every half second or
 * rest: most of them in about half of the stretches, the two who play seldom in a fifth.
 */
private fun band(): List<RecordedEvent> {
    val out = mutableListOf<RecordedEvent>()

    for (player in Player.entries) {
        val share = if (player in SELDOM) 0.2 else 0.55

        for (k in 0 until 720) {
            val t = k * 0.5

            if (hash01(floor(t / 4) * 3.7 + player.ordinal * 11.3) < share) {
                out.add(RecordedEvent(t = t, d = 0.2, tags = listOf(player.key)))
            }
        }
    }

    return out
}

class LookPlanSpec : StringSpec({

    "a look that has begun stays, whatever the song forgets" {
        val r = rounds()
        val n = r.withPlayers(0)
        val a = r.begins(n = n, i = 0)
        val begun = look(r, n = n, i = 0, now = a, playsAt = playing(Player.Wucht, Player.Beben, from = a - 10, to = a + 20))
        // the song has forgotten the notes of the look, and knows only what comes after it
        val forgotten = playing(Player.Wucht, Player.Beben, from = a + 3 * BAR + 1, to = a + 40)

        begun.what.player shouldNotBe null

        withClue("the plan after the look began") {
            begun.plan.begun.keys shouldBe setOf(n * LOOKS_A_ROUND)
        }

        withClue("the look begun, asked again after the song forgot its notes") {
            look(r, n = n, i = 0, now = a + 20, playsAt = forgotten, before = begun.plan).what.seen() shouldBe begun.what.seen()
        }

        // without what was carried over: nobody plays then, as far as the song knows, so the stage from an angle
        look(r, n = n, i = 0, now = a + 20, playsAt = forgotten).what.player shouldBe null
    }

    "a look not yet begun is not kept: it is chosen anew from what the song knows by then" {
        val r = rounds()
        val n = r.withPlayers(0)
        val a = r.begins(n = n, i = 0)
        val early = look(r, n = n, i = 0, now = a - 1, playsAt = playing(from = 0.0, to = 0.0))

        early.what.player shouldBe null

        withClue("the plan before the look begins") {
            early.plan.begun shouldBe emptyMap()
        }

        look(r, n = n, i = 0, now = a - 0.5, playsAt = playing(Player.Wucht, from = a - 10, to = a + 20), before = early.plan)
            .what.player shouldBe Player.Wucht
    }

    "a look after another shows someone else, the look before as it was kept, and asking for it keeps that one too" {
        val r = rounds()
        val n = r.withPlayers(0, 1)
        val a = r.begins(n = n, i = 0)
        val b = r.begins(n = n, i = 1)
        // the one the second look tries first, who also plays in the first look alone, and another one
        val tried = ORDER[floor(r.chance(n = n, i = 1, salt = 4) * ORDER.size).toInt()]
        val other = if (tried == Player.Wucht) Player.Beben else Player.Wucht
        val known: (Player) -> List<Double> = { player ->
            when (player) {
                tried -> playing(tried, from = a - 10, to = a + 20)(player)
                other -> playing(other, from = b, to = b + 20)(player)
                else -> emptyList()
            }
        }
        val first = look(r, n = n, i = 0, now = a, playsAt = known)
        val second = look(r, n = n, i = 1, now = b, playsAt = known)

        first.what.player shouldBe tried

        withClue("the second look's player") {
            second.what.player shouldBe other
        }

        withClue("the plan after the second look") {
            second.plan.begun.keys shouldBe setOf(n * LOOKS_A_ROUND, n * LOOKS_A_ROUND + 1)
        }

        second.plan.begun.getValue(n * LOOKS_A_ROUND).seen() shouldBe first.what.seen()

        // the song has forgotten the first look's notes when the second one begins
        val forgotten = playing(tried, other, from = b, to = b + 20)

        withClue("the second look, after the song forgot the first look's notes") {
            look(r, n = n, i = 1, now = b, playsAt = forgotten, before = first.plan).what.player shouldBe other
        }

        // without what was carried over, nobody was shown before it, as far as the song knows
        look(r, n = n, i = 1, now = b, playsAt = forgotten).what.player shouldBe tried
    }

    "an arc goes round the player of the round's first look, never round the one who strolls nor round the stage, and stays" {
        val r = rounds(force = RoundKind.Arc)
        val n = r.withPlayers(0)
        val a = r.begins(n = n, i = 0)
        val drums = playing(Player.Wucht, from = a - 10, to = a + 20)

        withClue("an arc round the one who strolls") {
            kind(r, n = n, now = a, playsAt = playing(Player.Sirene, from = a - 10, to = a + 20)).what shouldBe RoundKind.Looks
        }

        withClue("an arc round the stage") {
            kind(r, n = n, now = a, playsAt = playing(from = 0.0, to = 0.0)).what shouldBe RoundKind.Looks
        }

        withClue("an arc round one whose arc has no room in the song's places") {
            kind(rounds(force = RoundKind.Arc, arcless = setOf(Player.Wucht)), n = n, now = a, playsAt = drums).what shouldBe RoundKind.Looks
        }

        val begun = kind(r, n = n, now = a, playsAt = drums)

        begun.what shouldBe RoundKind.Arc

        withClue("the arc, asked again after the song forgot the first look's notes") {
            kind(r, n = n, now = a + 20, playsAt = playing(from = 0.0, to = 0.0), before = begun.plan).what shouldBe RoundKind.Arc
        }
    }

    "the camera remembers: no kind of round twice in three rounds, and every kind comes about as often as its share" {
        val counts = mutableMapOf<RoundKind, Int>()
        var all = 0

        for (seed in 0 until 20) {
            val r = rounds(seed = seed)
            val kinds = (0 until 200).map { r.drawn(it) }

            kinds.windowed(3).forEachIndexed { n, three ->
                withClue("seed $seed, rounds $n to ${n + 2}: $three") {
                    three.toSet().size shouldBe 3
                }
            }

            kinds.forEach { counts[it] = (counts[it] ?: 0) + 1 }
            all += kinds.size
        }

        for (kind in RoundKind.entries) {
            val share = (counts[kind] ?: 0).toDouble() / all

            withClue("the share of $kind: $share") {
                (share > 0.10 && share < 0.28) shouldBe true
            }
        }

        // the weights still tell: looks more often than the reverse total
        withClue("looks ${counts[RoundKind.Looks]} against the reverse total ${counts[RoundKind.Reverse]} of $all") {
            ((counts[RoundKind.Looks] ?: 0) - (counts[RoundKind.Reverse] ?: 0) > all / 40) shouldBe true
        }
    }

    "the angles remember too: in the order shown none comes again within the next seven drawn, each about as often" {
        val counts = IntArray(ANGLES.size)
        var all = 0

        for (seed in 0 until 20) {
            val r = rounds(seed = seed)
            val drawn = (0 until 200).flatMap { n -> SHOWN.filter { r.isAngle(n = n, i = it) }.map { i -> r.angle(n = n, i = i) } }

            drawn.windowed(ANGLES.size - ANGLE_CHOICE + 1).forEachIndexed { k, row ->
                withClue("seed $seed, draws $k on: $row") {
                    row.toSet().size shouldBe row.size
                }
            }

            drawn.forEach { counts[it]++ }
            all += drawn.size
        }

        for (a in ANGLES.indices) {
            val share = counts[a].toDouble() / all

            withClue("the share of angle $a: ${counts[a]} of $all") {
                (share > 0.5 / ANGLES.size && share < 1.5 / ANGLES.size) shouldBe true
            }
        }
    }

    "an angle is the seed's, the same however it is asked, in order, out of order, again" {
        fun all(r: Rounds) = (0 until 30).flatMap { n -> (0 until LOOKS_A_ROUND).map { i -> r.angle(n = n, i = i) } }

        val inOrder = all(rounds(seed = 5))
        val asked = listOf(29 to 4, 3 to 1, 17 to 0, 0 to 2, 3 to 1)
        val late = rounds(seed = 5).let { r -> asked.map { (n, i) -> r.angle(n = n, i = i) } }

        late shouldBe asked.map { (n, i) -> inOrder[n * LOOKS_A_ROUND + i] }
    }

    "past the draws' last round the angles begin again as they began, the seed's angle looks with them" {
        val r = rounds(seed = 3)

        for (n in 0 until 4) {
            for (i in 0 until LOOKS_A_ROUND) {
                r.isAngle(n = DRAWN_ROUNDS + n, i = i) shouldBe r.isAngle(n = n, i = i)
                r.angle(n = DRAWN_ROUNDS + n, i = i) shouldBe r.angle(n = n, i = i)
            }
        }
    }

    "in a quiet passage the camera never cuts from an angle to the same angle" {
        val quiet: (Player) -> List<Double> = { emptyList() }

        for (seed in 0 until 40) {
            val r = rounds(seed = seed)
            val seen = (0 until 60).flatMap { n ->
                SHOWN.map { i -> (look(r, n = n, i = i, now = 0.0, playsAt = quiet).what as Subject.Angle).angle }
            }

            seen.zipWithNext().forEachIndexed { k, (a, b) ->
                withClue("seed $seed, looks $k and ${k + 1}") { (a === b) shouldBe false }
            }
        }
    }

    "the memory carries over: the next song goes on from what the last one showed, not with the order it began with" {
        val first = rounds(seed = 2)
        // the first song ends some way into its tenth round
        val end = first.begins(n = 9, i = 1)
        val memory = first.memoryAt(end)
        val kinds = (0 until 10).map { first.drawn(it) }

        // how many rounds ago: the last round counts 1
        memory.kinds[kinds[9]] shouldBe 1
        memory.kinds[kinds[8]] shouldBe 2

        // the next song: its first two rounds show neither of the last song's last two kinds, nor its first angles
        // the angles drawn last
        val next = rounds(seed = 2, memory = memory, after = end + 30.0)
        val shownAngles = (0..9).flatMap { n -> SHOWN.filter { first.isAngle(n = n, i = it) }.map { n to it } }
            .filter { (n, i) -> first.begins(n = n, i = i) <= end }
            .map { (n, i) -> first.angle(n = n, i = i) }
        val nextAngles = (0 until 10).flatMap { n ->
            SHOWN.filter { next.isAngle(n = n, i = it) }.map { i -> next.angle(n = n, i = i) }
        }

        (next.drawn(0) in kinds.takeLast(2)) shouldBe false
        (next.drawn(1) in kinds.takeLast(1)) shouldBe false
        (shownAngles + nextAngles).windowed(ANGLES.size - ANGLE_CHOICE + 1).forEach { row ->
            withClue("across the songs: $row") { row.toSet().size shouldBe row.size }
        }

        // without it every song would begin as the first did; with it, not
        (0 until 10).map { next.drawn(it) } shouldNotBe kinds
        (0 until 10).map { rounds(seed = 2, after = end + 30.0).drawn(it) } shouldBe kinds

        // and on: what the last song had and this one did not draw is older by the rounds this one showed
        val further = next.memoryAt(next.begins(n = 2, i = 0))
        val missed = RoundKind.entries.filter { it in memory.kinds && it != next.drawn(0) && it != next.drawn(1) && it != next.drawn(2) }

        for (kind in missed) {
            further.kinds[kind] shouldBe memory.kinds.getValue(kind) + 3
        }

        // and the angles: one the last song showed and this one did not draw yet is older by this one's draws
        val until = next.begins(n = 2, i = 0)
        val drawnHere = (0 until 4).flatMap { n -> SHOWN.map { n to it } }
            .filter { (n, i) -> next.isAngle(n = n, i = i) && next.begins(n = n, i = i) <= until }
            .map { (n, i) -> next.angle(n = n, i = i) }

        for ((a, ago) in memory.angles) {
            if (a !in drawnHere) {
                withClue("angle $a, $ago draws ago, then ${drawnHere.size} draws here") {
                    further.angles[a] shouldBe ago + drawnHere.size
                }
            }
        }
    }

    "a crafted camera (a film of its own) counts its shots as the rounds do: its angles as drawn, its moves as kinds" {
        val given = CameraMemory(kinds = mapOf(RoundKind.Arc to 2, RoundKind.Flight to 1), angles = mapOf(4 to 1, 3 to 5))
        val film = CameraFilm(
            cues = listOf(
                Cue(bar = 0, shot = CueShot.Total),
                Cue(bar = 2, shot = CueShot.Angle(choices = listOf(ANGLES[3]))),
                Cue(bar = 4, shot = CueShot.Reverse),
                Cue(bar = 8, shot = CueShot.Angle(choices = listOf(ANGLES[1]))),
                Cue(bar = 10, shot = CueShot.Portrait(Player.Rune)),
            ),
            length = 12,
        )
        val r = Rounds(
            seed = 1,
            bar = BAR,
            looks = Player.entries.associateWith { castLooksOf(it) },
            seldom = SELDOM,
            strolls = Player.Sirene,
            memory = given,
            after = 100.0,
            film = film,
        )

        // nine bars in: two angles drawn (3, then 1), the reverse total in the first round, which has begun
        val memory = r.memoryAt(100.0 + 9 * BAR)

        memory.angles shouldBe mapOf(1 to 1, 3 to 2, 4 to 3)
        memory.kinds shouldBe mapOf(RoundKind.Reverse to 1, RoundKind.Arc to 3, RoundKind.Flight to 2)

        // before the song, nothing of it
        r.memoryAt(99.0) shouldBe given
    }

    "a film counted over its repeats and rounds: the seed's choice of angle, a later round's move, a round of only looks" {
        val film = CameraFilm(
            cues = listOf(
                Cue(bar = 0, shot = CueShot.Angle(choices = listOf(ANGLES[5], ANGLES[7]))),
                Cue(bar = 20, shot = CueShot.Reverse),
            ),
            length = 30,
        )
        val r = Rounds(
            seed = 1,
            bar = BAR,
            looks = Player.entries.associateWith { castLooksOf(it) },
            seldom = SELDOM,
            strolls = Player.Sirene,
            after = 100.0,
            film = film,
        )

        // a hundred bars in, rounds 0 to 2 begun: the angle cues numbered 0, 2, 4 and 6 (bars 0, 30, 60, 90) pick by
        // hash01(index * 91.3 + 5 * 37.9 + 0.618 + 7) = 0.63, 0.43, 0.05, 0.83 of two: 7, 5, 5, 7 (worked out by
        // hand); the reverse totals at bars 20, 50 and 80, the last in round 1; round 2 (bars 96 on) is only looks
        val memory = r.memoryAt(100.0 + 100 * BAR)

        memory.angles shouldBe mapOf(7 to 1, 5 to 2)
        memory.kinds shouldBe mapOf(RoundKind.Reverse to 2, RoundKind.Looks to 1)
    }

    "a film under a bar of no length counts nothing (and does not hang)" {
        val given = CameraMemory(kinds = mapOf(RoundKind.Arc to 2), angles = mapOf(4 to 1))
        val film = CameraFilm(cues = listOf(Cue(bar = 0, shot = CueShot.Reverse)), length = 4)

        listOf(0.0, -1.0, Double.NaN).forEach { bar ->
            val r = Rounds(
                seed = 1,
                bar = bar,
                looks = Player.entries.associateWith { castLooksOf(it) },
                seldom = SELDOM,
                strolls = Player.Sirene,
                memory = given,
                after = 100.0,
                film = film,
            )

            withClue("bar $bar") {
                r.memoryAt(200.0) shouldBe given
            }
        }
    }

    "before the rounds begin nothing is shown: the memory goes on as it was given" {
        val given = CameraMemory(kinds = mapOf(RoundKind.Arc to 2), angles = mapOf(4 to 1))
        val r = rounds(seed = 1, memory = given)

        r.memoryAt(r.start - 1.0) shouldBe given
        r.memoryAt(Double.NaN) shouldBe given
    }

    "a round's kind is the seed's, the same however it is asked: in order, out of order, again" {
        val inOrder = rounds(seed = 3).let { r -> (0 until 40).map { r.drawn(it) } }
        val late = rounds(seed = 3).let { r -> listOf(39, 5, 20).map { r.drawn(it) } }

        late shouldBe listOf(inOrder[39], inOrder[5], inOrder[20])
        rounds(seed = 3).drawn(-1) shouldBe RoundKind.Looks
        rounds(seed = 4).let { r -> (0 until 40).map { r.drawn(it) } } shouldNotBe inOrder
    }

    "a flight right after the camera flew on its own is looks; what is forced stays" {
        val r = rounds()
        val n = (0 until 100).first { r.drawn(it) == RoundKind.Flight }
        val a = r.begins(n = n, i = 0)
        val drums = playing(Player.Wucht, from = a - 10, to = a + 20)

        chooseKind(rounds = r, n = n, now = a, playsAt = drums, before = LookPlan()).what shouldBe RoundKind.Flight
        chooseKind(rounds = r, n = n, now = a, playsAt = drums, before = LookPlan(), flown = true).what shouldBe RoundKind.Looks

        withClue("a round made a flight") {
            chooseKind(rounds = rounds(force = RoundKind.Flight), n = n, now = a, playsAt = drums, before = LookPlan(), flown = true)
                .what shouldBe RoundKind.Flight
        }

        withClue("another kind, flown or not") {
            val other = (0 until 100).first { r.drawn(it) == RoundKind.Reverse }

            chooseKind(rounds = r, n = other, now = a, playsAt = drums, before = LookPlan(), flown = true).what shouldBe RoundKind.Reverse
        }
    }

    "the camera's own flight: a round whose flight would leave within a round after it is no flight, and none after a round's flight" {
        val r = rounds()
        val n = 3
        val leaves = r.leaves(n)
        val tiny = 1e-6

        withClue("a take-off a round before the round's flight would leave, and just before it") {
            flownBefore(rounds = r, n = n, retreats = listOf(leaves - r.length)) shouldBe true
            flownBefore(rounds = r, n = n, retreats = listOf(leaves - tiny)) shouldBe true
        }

        withClue("a take-off longer ago, or at the moment the flight leaves, or after") {
            flownBefore(rounds = r, n = n, retreats = listOf(leaves - r.length - tiny)) shouldBe false
            flownBefore(rounds = r, n = n, retreats = listOf(leaves)) shouldBe false
            flownBefore(rounds = r, n = n, retreats = emptyList()) shouldBe false
        }

        val onlyN: (Int) -> Boolean = { it == n }

        withClue("after round $n's flight left, for a round: no take-off") {
            roundFlewBefore(rounds = r, t = leaves, isFlight = onlyN) shouldBe true
            roundFlewBefore(rounds = r, t = leaves + r.length - tiny, isFlight = onlyN) shouldBe true
        }

        withClue("before it left, a round after, or a round that is no flight") {
            roundFlewBefore(rounds = r, t = leaves - tiny, isFlight = onlyN) shouldBe false
            roundFlewBefore(rounds = r, t = leaves + r.length, isFlight = onlyN) shouldBe false
            roundFlewBefore(rounds = r, t = leaves + 1.0, isFlight = { false }) shouldBe false
            roundFlewBefore(rounds = r, t = Double.NaN, isFlight = { true }) shouldBe false
        }
    }

    "the song before's last flight counts: no round flight and no take-off before her within a round after it" {
        val r = rounds(after = 100.0)
        val n = 3
        val leaves = r.leaves(n)
        val tiny = 1e-6

        withClue("a round's flight within a round after it is no flight") {
            flownBefore(rounds = r, n = n, retreats = emptyList(), before = leaves - r.length) shouldBe true
            flownBefore(rounds = r, n = n, retreats = emptyList(), before = leaves - tiny) shouldBe true
            flownBefore(rounds = r, n = n, retreats = emptyList(), before = leaves - r.length - tiny) shouldBe false
            flownBefore(rounds = r, n = n, retreats = emptyList(), before = leaves) shouldBe false
        }

        val none: (Int) -> Boolean = { false }
        val flew = 150.0

        withClue("she does not send it out within a round after it") {
            roundFlewBefore(rounds = r, t = flew, isFlight = none, before = flew) shouldBe true
            roundFlewBefore(rounds = r, t = flew + r.length - tiny, isFlight = none, before = flew) shouldBe true
            roundFlewBefore(rounds = r, t = flew + r.length, isFlight = none, before = flew) shouldBe false
            roundFlewBefore(rounds = r, t = flew - tiny, isFlight = none, before = flew) shouldBe false
            roundFlewBefore(rounds = r, t = Double.NaN, isFlight = none, before = flew) shouldBe false
        }
    }

    "the last take-off goes to the next song: the latest of the song before's, hers and the rounds' own" {
        val r = rounds(after = 100.0)
        val n = 3
        val leaves = r.leaves(n)
        val onlyN: (Int) -> Boolean = { it == n }
        val none: (Int) -> Boolean = { false }

        withClue("a round's own flight, once it left") {
            lastFlight(rounds = r, t = leaves + 1.0, before = 10.0, retreats = emptyList(), isFlight = onlyN) shouldBe leaves
            lastFlight(rounds = r, t = leaves - 1.0, before = 10.0, retreats = emptyList(), isFlight = onlyN) shouldBe 10.0
        }

        withClue("hers, when later than the round's; one after the moment asked does not count") {
            lastFlight(rounds = r, t = leaves + 5.0, before = 10.0, retreats = listOf(leaves + 2.0), isFlight = onlyN) shouldBe leaves + 2.0
            lastFlight(rounds = r, t = leaves + 1.0, before = 10.0, retreats = listOf(leaves + 2.0), isFlight = onlyN) shouldBe leaves
        }

        withClue("the song before's, when it is the latest") {
            lastFlight(rounds = r, t = leaves + 1.0, before = leaves + 0.5, retreats = emptyList(), isFlight = onlyN) shouldBe leaves + 0.5
        }

        withClue("a song with a film flies no rounds of its own: the song before's and hers only") {
            val film = Rounds(
                seed = 0,
                bar = BAR,
                looks = Player.entries.associateWith { castLooksOf(it) },
                seldom = SELDOM,
                strolls = Player.Sirene,
                after = 100.0,
                film = CameraFilm(cues = listOf(Cue(bar = 0, shot = CueShot.Total)), length = 4),
            )

            lastFlight(rounds = film, t = film.leaves(n) + 1.0, before = 10.0, retreats = emptyList(), isFlight = onlyN) shouldBe 10.0
        }

        withClue("nothing new: the song before's stays, and so it does under no time") {
            lastFlight(rounds = r, t = leaves + 1.0, before = 10.0, retreats = emptyList(), isFlight = none) shouldBe 10.0
            lastFlight(rounds = r, t = Double.NaN, before = 10.0, retreats = listOf(leaves), isFlight = onlyN) shouldBe 10.0
            lastFlight(rounds = r, t = leaves + 1.0, before = Double.NEGATIVE_INFINITY, retreats = emptyList(), isFlight = none) shouldBe
                Double.NEGATIVE_INFINITY
        }
    }

    "the memory passes the song before's last take-off on, with rounds or a film" {
        val given = CameraMemory(kinds = mapOf(RoundKind.Arc to 2), angles = mapOf(4 to 1), flew = 42.0)
        val r = rounds(seed = 1, memory = given)

        r.memoryAt(r.start + 3 * r.length).flew shouldBe 42.0

        val film = Rounds(
            seed = 1,
            bar = BAR,
            looks = Player.entries.associateWith { castLooksOf(it) },
            seldom = SELDOM,
            strolls = Player.Sirene,
            memory = given,
            after = 100.0,
            film = CameraFilm(cues = listOf(Cue(bar = 0, shot = CueShot.Reverse)), length = 4),
        )

        film.memoryAt(100.0 + 9 * BAR).flew shouldBe 42.0
    }

    "the draws repeat after their last round, so a clock without an end asks for no more" {
        val r = rounds(seed = 2)

        r.drawn(DRAWN_ROUNDS + 7) shouldBe r.drawn(7)
        r.drawn(Int.MAX_VALUE) shouldBe r.drawn(Int.MAX_VALUE % DRAWN_ROUNDS)
    }

    "the plan in a round keeps the looks of that round and of the one before" {
        val plan = LookPlan(begun = (0 until 3 * LOOKS_A_ROUND).associateWith { Subject.Angle(STADIUM) })

        withClue("the looks kept in round 2") {
            plan.inRound(2).begun.keys shouldBe (LOOKS_A_ROUND until 3 * LOOKS_A_ROUND).toSet()
        }

        plan.inRound(1) shouldBe plan
        plan.inRound(0) shouldBe plan
    }

    "a song that grows and forgets: every look, once begun, and every round's kind, once its first look has, are the whole song's" {
        // read as the app reads a song while it plays: fourteen seconds ahead of what is heard, kept sixteen behind it
        val events = band()
        val whole = Song(Recording(rpm = RPM, events = events))
        val wholeAt: (Player) -> List<Double> = { whole.times(listOf(it.key)) }
        var compared = 0
        var forgot = 0
        var kinds = 0
        val shown = mutableSetOf<Player?>()

        for (seed in listOf(0, 7)) {
            val r = rounds(seed = seed)
            val song = Song(rpm = RPM)
            val known: (Player) -> List<Double> = { song.times(listOf(it.key)) }
            var plan = LookPlan()
            var now = -14.0

            while (now < r.start + 4 * r.length) {
                song.forget(before = now - 16.0)
                song.add(events.filter { it.t >= now + 13.3 && it.t < now + 14.0 })

                if (now >= r.start) {
                    val n = floor((now - r.start) / r.length).toInt()

                    plan = plan.inRound(n)

                    val roundKind = kind(r, n = n, now = now, playsAt = known, before = plan)

                    plan = roundKind.plan

                    for (i in listOf(3, 4, 0, 1, 2)) {
                        val kept = look(r, n = n, i = i, now = now, playsAt = known, before = plan)

                        plan = kept.plan

                        if (now >= r.begins(n = n, i = i)) {
                            val all = look(r, n = n, i = i, now = now, playsAt = wholeAt)

                            compared++
                            shown.add(all.what.player)

                            // (the song as it is known now, without what was carried over)
                            if (look(r, n = n, i = i, now = now, playsAt = known).what.seen() != all.what.seen()) {
                                forgot++
                            }

                            withClue("seed $seed, round $n, look $i at $now") {
                                kept.what.seen() shouldBe all.what.seen()
                            }
                        }
                    }

                    if (now >= r.begins(n = n, i = 0)) {
                        kinds++

                        withClue("seed $seed, the kind of round $n at $now") {
                            roundKind.what shouldBe kind(r, n = n, now = now, playsAt = wholeAt).what
                        }
                    }
                }

                now += 0.7
            }
        }

        // (many a look was asked for after the song had forgotten its notes, every player was shown, and the stage)
        compared shouldBeGreaterThan 500
        forgot shouldBeGreaterThan 100
        kinds shouldBeGreaterThan 50
        shown shouldBe (Player.entries + null).toSet()
    }

    "the choice itself, over the whole song: who is shown, by which look, and each round's kind (a change here changes the picture)" {
        val whole = Song(Recording(rpm = RPM, events = band()))
        val wholeAt: (Player) -> List<Double> = { whole.times(listOf(it.key)) }

        fun chosen(seed: Int): List<String> = (0 until 4).map { n ->
            val r = rounds(seed = seed)
            val now = r.start + (n + 1) * r.length
            val looks = (0 until LOOKS_A_ROUND).joinToString(separator = " ") { i ->
                when (val what = look(r, n = n, i = i, now = now, playsAt = wholeAt).what) {
                    is Subject.Angle -> "stage/${ANGLES.indexOf(what.angle)}"
                    is Subject.OnPlayer -> "${what.player.name}/${castLooksOf(what.player).indexOf(what.look)}"
                    is Subject.OnHands -> "${what.player.name}/hands"
                }
            }

            "${kind(r, n = n, now = now, playsAt = wholeAt).what.name}: $looks"
        }

        chosen(seed = 0) shouldBe listOf(
            "Reverse: Klaue/0 Sirene/2 Beben/3 Skalpell/0 Beben/1",
            "Crowd: Rune/0 Wucht/0 Skalpell/1 Skalpell/0 Klaue/3",
            "Circle: stage/5 stage/0 Skalpell/0 stage/10 Skalpell/1",
            "Looks: Beben/0 stage/4 Beben/3 Rune/2 Klaue/0",
        )
        chosen(seed = 7) shouldBe listOf(
            "Flight: Sirene/2 Rune/0 stage/1 Skalpell/3 Klaue/0",
            "Crowd: Klaue/2 stage/0 stage/7 Skalpell/3 Beben/3",
            "Reverse: Skalpell/2 stage/10 Skalpell/1 Skalpell/2 Beben/2",
            "Flight: stage/4 Beben/2 Klaue/2 Beben/0 Klaue/2",
        )

        // where both who play seldom play as a round begins, its first look is one of the two, by the roll, in the
        // order they were handed in
        val both = playing(Player.Rune, Player.Sirene, from = 0.0, to = 1000.0)
        val r = rounds(seed = 0)

        (0 until 8).joinToString(separator = " ") { n ->
            look(r, n = n, i = 0, now = r.begins(n = n, i = 0), playsAt = both).what.player?.name ?: "stage"
        } shouldBe "Rune Rune stage Rune Sirene stage Sirene Sirene"
    }
})
