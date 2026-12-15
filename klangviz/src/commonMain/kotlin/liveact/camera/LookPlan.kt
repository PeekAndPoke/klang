/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.hash01
import kotlin.math.floor
import kotlin.math.min

// The camera's choice of a look and of the kind of a round: plain arithmetic on the times the players play, going on
// from the looks the camera has begun, so it has a spec (KLANG-00451). Where a look puts the camera, and how it moves
// between them, the choreography works out.

// A round in bars: where the looks begin, where the way back begins, where the circle begins. The circle takes the
// round's last 32 bars (it took 24: the maintainer, 2026-11-21, "the 360 around the band has to be a bit slower").
internal const val FIRST = 34
internal const val BACK = 43

/**
 * How long one look lasts, in bars: the camera judges who plays over that long, and a stroller's notes are kept from it
 * that long before she sets off (`StringStroller`), so no look on her begins and then swings round her as she walks.
 */
internal const val LOOK_BARS = 3
internal const val CIRCLE = 16
internal const val ROUND = 48

/** The reverse total begins and ends, in bars. */
internal const val REVERSE_FROM = 32
internal const val REVERSE_TO = 44

/** Where the two looks of a round's first half begin, in bars. */
internal const val EARLY = 12

/** How many looks a round can have: three late, two early. */
internal const val LOOKS_A_ROUND = 5

/** The bar of a round at which its look number [i] begins: 0 to 2 are the late three, 3 and 4 the early two. */
internal fun opens(i: Int): Int = if (i < 3) FIRST + LOOK_BARS * i else EARLY + LOOK_BARS * (i - 3)

/** The kind of a round of the choreography. [key] is its name in a page's switches (`?move=circle`). */
enum class RoundKind(val key: String) {
    /** Three looks in a row, with a cut between them. */
    Looks("looks"),

    /** One slow way round one player. */
    Arc("arc"),

    /** One slow flight right round the whole band. */
    Circle("circle"),

    /** Out over the audience to the mixing desk far back, and back in. */
    Flight("flight"),

    /** A long look from behind the drummer at the audience. */
    Reverse("reverse"),

    /** A slow way along the back of the crowd, high over their heads, looking at the stage ([CrowdArc]). */
    Crowd("crowd");

    companion object {
        /** The kind named [key]; null where there is none. */
        fun of(key: String?): RoundKind? = entries.firstOrNull { it.key == key }
    }
}

/**
 * The camera's rounds under a show, and what its choice of a look goes by all through it: the show's [seed], a [bar]
 * in seconds, the looks at each player ([looks]), the players who play seldom ([seldom], in this order: when one of
 * them plays in a round's first look, that look is theirs), the one who strolls ([strolls]: the camera never goes
 * round her) and the kind every round is made ([force]; null: the seed decides).
 */
class Rounds(
    val seed: Int,
    val bar: Double,
    val looks: Map<Player, List<Placement>>,
    val seldom: List<Player>,
    val strolls: Player?,
    val force: RoundKind? = null,
    /** The moment on the show's clock at which the song begins: 0 for a show's first song. */
    val after: Double = 0.0,
    /** Whose arc has no room where the band is placed in this song: a round whose first look is theirs is no arc. */
    val arcless: Set<Player> = emptySet(),
    /** How much weight each kind of round has where the seed draws one (the song's camera sheet, [CameraSheet.kinds]). */
    val kinds: Map<RoundKind, Double> = CameraSheet.KIND_WEIGHTS,
    /** What the camera showed in the songs before ([CameraMemory]): the draws go on from it. */
    val memory: CameraMemory = CameraMemory.NONE,
    /**
     * The song's own film, where its camera is crafted (Kokon's): it is shown in place of the rounds, and what it
     * shows counts for what comes after as the rounds' draws do ([memoryAt]).
     */
    val film: CameraFilm? = null,
    /** The close shots of each player's hands ([HandLook]); none for a player not named. */
    val hands: Map<Player, List<HandLook>> = emptyMap(),
    /** The chance that a look which follows a portrait shows the same player's hands ([CameraSheet.handsAfter]). */
    val handsAfter: Double = 0.0,
) {
    /** How much weight [kind] has; none where the sheet does not name it. */
    fun weightOf(kind: RoundKind): Double = kinds[kind] ?: 0.0

    /** A round, in seconds. */
    val length: Double = ROUND * bar

    /** The song starts after the count-in; the rounds begin up to twelve bars later, by the seed. */
    val start: Double = after + (2 + floor(chance(n = 0, i = 0, salt = 9) * 13)) * bar

    /** A number from 0 to 1 that belongs to the round [n], the look [i] and a purpose [salt], under this seed. */
    fun chance(n: Int, i: Int, salt: Int): Double {
        return hash01(n * 127.1 + i * 311.7 + salt * 74.7 + seed * 0.618)
    }

    /** When the look number [i] of round [n] begins, in seconds. */
    fun begins(n: Int, i: Int): Double = start + n * length + opens(i) * bar

    /** When the flight of round [n] would leave the total, in seconds, were the round a flight. */
    fun leaves(n: Int): Double = start + n * length + Flight.OUT * bar

    /** The kinds the seed drew for the rounds so far ([drawn]): worked out once, the same whenever asked. */
    private val draws = mutableListOf<RoundKind>()

    /**
     * The round each kind was last drawn in, by its ordinal ([NEVER]: never); a kind the songs before drew counts
     * from before round 0, as many rounds back as the [memory] says.
     */
    private val lastDrawn = IntArray(RoundKind.entries.size) { k -> memory.kinds[RoundKind.entries[k]]?.let { -it } ?: NEVER }

    /**
     * The kind the seed draws for round [n], before the song has its say ([chooseKind]): one of the [KIND_CHOICE]
     * kinds that waited longest since the seed last drew them, by their weights ([kinds]; a kind without weight is
     * never drawn, and where none has any, every round is looks) (the maintainer,
     * 2026-11-26: "sort by how long they have not been used, and pick randomly from the 3-5 that have recently not
     * been used", KLANG-00489). So no kind comes twice in three rounds. It goes by what the seed drew, not by what the
     * round became (an arc without room is looks): what cannot be shown is not drawn first again and again. Worked out
     * from round 0 on and kept, so a round is the same kind however it is asked. Before the first round: looks. The
     * draws repeat after [DRAWN_ROUNDS] rounds (some nine days of a show), so a clock without an end asks for no
     * more; there the memory starts over.
     */
    fun drawn(n: Int): RoundKind {
        if (n < 0) {
            return RoundKind.Looks
        }

        val m = n % DRAWN_ROUNDS

        while (draws.size <= m) {
            val kind = draw(draws.size)

            lastDrawn[kind.ordinal] = draws.size
            draws.add(kind)
        }

        return draws[m]
    }

    /** The kind round [n] draws, the rounds before it drawn ([draws], [lastDrawn]). */
    private fun draw(n: Int): RoundKind {
        // the longest waited first; a kind never drawn waited longest; between kinds that waited as long the seed
        // decides
        // (a weight of no number is none: the comparison is false)
        val waiting = RoundKind.entries.filter { weightOf(it) > 0.0 }.sortedWith(
            compareByDescending<RoundKind> { kind -> lastDrawn[kind.ordinal].let { if (it == NEVER) Int.MAX_VALUE else n - it } }
                .thenBy { kind -> chance(n = n, i = kind.ordinal, salt = 11) },
        ).take(KIND_CHOICE)

        if (waiting.isEmpty()) {
            return RoundKind.Looks
        }

        var x = chance(n = n, i = 0, salt = 7) * waiting.sumOf { weightOf(it) }

        for (kind in waiting) {
            x -= weightOf(kind)

            if (x < 0) {
                return kind
            }
        }

        return waiting.last()
    }

    /**
     * The looks that are the stage from another angle by the seed ([isAngle]), as their places in the order they are
     * shown ([slotOf]).
     */
    private val angleSlots = mutableListOf<Int>()

    /** The angle each of [angleSlots] shows, by its place in [ANGLES]. */
    private val angleDraws = mutableListOf<Int>()

    /** The angle draw each angle was last drawn in, by its place in [ANGLES] ([NEVER]: never; see [lastDrawn]). */
    private val lastAngle = IntArray(ANGLES.size) { a -> memory.angles[a]?.let { -it } ?: NEVER }

    /** The next look the angle draws have not looked at yet, by its place in the order shown ([slotOf]). */
    private var angleCursor = 0

    /** Whether the seed makes the look number [i] of round [n] the stage from another angle: about one look in five. */
    fun isAngle(n: Int, i: Int): Boolean = chance(n = if (n < 0) n else n % DRAWN_ROUNDS, i = i, salt = 1) < ANGLE_SHARE

    /**
     * Which angle the look number [i] of round [n] shows, by its place in [ANGLES]: one of the [ANGLE_CHOICE] that
     * waited longest since the seed last drew them, as the kinds of rounds are drawn ([drawn]; the maintainer,
     * 2026-11-26, KLANG-00489). The draws go by the looks the seed makes angles ([isAngle]), in the order they are
     * shown. A look that shows an angle only because nobody plays then draws nothing: it takes one of those that
     * waited longest, never the draw's next to come, and the next such look another one, so a quiet passage does not
     * cut from an angle to the same angle. Worked out from round 0 on and kept, the same however asked; after
     * [DRAWN_ROUNDS] rounds the memory starts over, as the kinds' does (there a quiet look may show the angle the
     * first draw shows next).
     */
    fun angle(n: Int, i: Int): Int {
        val slot = slotOf(n = if (n < 0) 0 else n % DRAWN_ROUNDS, i = i.coerceIn(0, LOOKS_A_ROUND - 1))

        drawAnglesThrough(slot)

        val at = angleSlots.binarySearch(slot)

        if (at >= 0) {
            return angleDraws[at]
        }

        // from the draws before this look only (later ones may be drawn already, by a look asked for first)
        val k = -at - 1
        val next = nextDraw(k)
        val choices = ANGLES.indices
            .sortedWith(compareByDescending<Int> { a -> waitedBefore(a = a, k = k) }.thenBy { a -> angleTie(k = k, a = a) })
            .filter { it != next }
            .take(ANGLE_CHOICE)
        // the looks since the draw before take the choices in turn
        val previous = if (k > 0) angleSlots[k - 1] else -1

        return choices[(slot - previous - 1) % choices.size]
    }

    /** The look number [i] of round [n] by its place in the order the looks are shown: the early two first. */
    private fun slotOf(n: Int, i: Int): Int = n * LOOKS_A_ROUND + if (i >= 3) i - 3 else i + 2

    /** The round of the look at [slot] ([slotOf]). */
    private fun roundOf(slot: Int): Int = slot / LOOKS_A_ROUND

    /** The number of the look at [slot] in its round ([slotOf]). */
    private fun lookOf(slot: Int): Int = (slot % LOOKS_A_ROUND).let { if (it < 2) it + 3 else it - 2 }

    /** How many angle draws [a] had waited before the draw [k], from the draws themselves ([Int.MAX_VALUE]: never). */
    private fun waitedBefore(a: Int, k: Int): Int {
        for (j in k - 1 downTo 0) {
            if (angleDraws[j] == a) {
                return k - j
            }
        }

        return memory.angles[a]?.let { it + k } ?: Int.MAX_VALUE
    }

    /** Between angles that waited as long before the draw [k], the seed decides: the smaller, the earlier. */
    private fun angleTie(k: Int, a: Int): Double = hash01(k * 53.3 + a * 17.9 + seed * 0.618 + 3.1)

    /** The angle of the draw [k], drawn where it is not yet; none where the draws end before it. */
    private fun nextDraw(k: Int): Int? {
        while (angleDraws.size <= k && angleCursor < DRAWN_ROUNDS * LOOKS_A_ROUND) {
            drawAnglesThrough(angleCursor)
        }

        return angleDraws.getOrNull(k)
    }

    /** The angle draws of every look up to [slot], each from the ones before it. */
    private fun drawAnglesThrough(slot: Int) {
        while (angleCursor <= slot) {
            val n = roundOf(angleCursor)
            val i = lookOf(angleCursor)

            if (isAngle(n = n, i = i)) {
                val k = angleDraws.size
                val waiting = waitingAngles(k)
                val a = waiting[floor(chance(n = n, i = i, salt = 2) * waiting.size).toInt().coerceIn(0, waiting.size - 1)]

                lastAngle[a] = k
                angleSlots.add(angleCursor)
                angleDraws.add(a)
            }

            angleCursor++
        }
    }

    /** The [ANGLE_CHOICE] angles that waited longest before the angle draw [k]; between angles that waited as long, the seed decides. */
    private fun waitingAngles(k: Int): List<Int> = ANGLES.indices.sortedWith(
        compareByDescending<Int> { a -> lastAngle[a].let { if (it == NEVER) Int.MAX_VALUE else k - it } }
            .thenBy { a -> angleTie(k = k, a = a) },
    ).take(ANGLE_CHOICE)

    /**
     * What the camera has shown by [t] (seconds on the show's clock), for the song that comes next ([memory]): the
     * kinds of the rounds begun by then, and the angles of the looks the seed made angles that began by then, each on
     * top of what this song was given. How long ago counts in rounds for the kinds, in angle draws for the angles. Where
     * the song has a [film], its shots count the same way (the maintainer, 2026-12-13: "i would also count it's
     * shots... same rule everywhere", [filmMemoryAt]).
     */
    fun memoryAt(t: Double): CameraMemory {
        if (film != null) {
            return filmMemoryAt(film = film, t = t)
        }

        // NaN-guard: no time, nothing begun (and no clock runs to infinity: the rounds are held to the draws')
        val begun = if (t >= start) {
            min(DRAWN_ROUNDS.toDouble(), floor((t - start) / length) + 1.0).toInt()
        } else {
            0
        }

        if (begun <= 0) {
            return memory
        }

        drawn(begun - 1)
        drawAnglesThrough(begun * LOOKS_A_ROUND - 1)

        val kinds = RoundKind.entries.mapNotNull { kind ->
            val last = (begun - 1 downTo 0).firstOrNull { draws[it] == kind }

            when {
                last != null -> kind to begun - last
                memory.kinds[kind] != null -> kind to memory.kinds.getValue(kind) + begun
                else -> null
            }
        }.toMap()

        // the draws come in the order shown: those begun by then are the first ones
        val shown = angleSlots.indexOfFirst { begins(n = roundOf(it), i = lookOf(it)) > t }.let { if (it < 0) angleSlots.size else it }
        val angles = ANGLES.indices.mapNotNull { a ->
            val last = (shown - 1 downTo 0).firstOrNull { angleDraws[it] == a }

            when {
                last != null -> a to shown - last
                memory.angles[a] != null -> a to memory.angles.getValue(a) + shown
                else -> null
            }
        }.toMap()

        return CameraMemory(kinds = kinds, angles = angles, flew = memory.flew)
    }

    /**
     * What the song's [film] has shown by [t] ([memoryAt]): each cue on the stage from an angle counts as an angle drawn
     * (the one the seed picks in it, as the camera does), each cue round a player as an arc, the reverse total and the
     * crowd as theirs, in the round of the song it began in (the rounds counted from the song's start, as long as
     * the rounds'); a round in which none of these began was one of looks (totals, portraits, hands), and counts as
     * [RoundKind.Looks] (the maintainer, 2026-12-13: "same rule everywhere").
     */
    private fun filmMemoryAt(film: CameraFilm, t: Double): CameraMemory {
        // NaN-guard: no time, nothing begun (and a clock run to infinity holds to the draws' rounds)
        val until = if (t >= after) min(t, after + DRAWN_ROUNDS * length) else return memory

        // (and a bar of no length, or none at all, would never get past the clock: nothing is counted)
        if (!(bar > 0.0) || !bar.isFinite() || film.cues.isEmpty()) {
            return memory
        }

        val begun = floor((until - after) / length).toInt() + 1
        val kindsAt = mutableMapOf<RoundKind, Int>()
        val moved = mutableSetOf<Int>()
        val drawnAngles = mutableListOf<Int>()
        var index = 0

        while (true) {
            val repeat = index / film.cues.size
            val cue = film.cues[index % film.cues.size]
            val at = after + (repeat * film.length + cue.bar) * bar

            if (at > until) {
                break
            }

            val round = floor((at - after) / length).toInt()

            when (val shot = cue.shot) {
                is CueShot.Angle -> {
                    val a = ANGLES.indexOf(shot.choices[film.pick(seed = seed, index = index, size = shot.choices.size)])

                    if (a >= 0) {
                        drawnAngles.add(a)
                    }
                }

                is CueShot.Round -> {
                    kindsAt[RoundKind.Arc] = round
                    moved.add(round)
                }

                CueShot.Reverse -> {
                    kindsAt[RoundKind.Reverse] = round
                    moved.add(round)
                }

                CueShot.Crowd -> {
                    kindsAt[RoundKind.Crowd] = round
                    moved.add(round)
                }

                CueShot.Total, is CueShot.Portrait, is CueShot.Hands, CueShot.DollyBack -> {}
            }

            index++
        }

        // the last round of only looks
        (begun - 1 downTo 0).firstOrNull { it !in moved }?.let { kindsAt[RoundKind.Looks] = it }

        val kinds = RoundKind.entries.mapNotNull { kind ->
            val last = kindsAt[kind]

            when {
                last != null -> kind to begun - last
                memory.kinds[kind] != null -> kind to memory.kinds.getValue(kind) + begun
                else -> null
            }
        }.toMap()
        val angles = ANGLES.indices.mapNotNull { a ->
            val last = drawnAngles.lastIndexOf(a)

            when {
                last >= 0 -> a to drawnAngles.size - last
                memory.angles[a] != null -> a to memory.angles.getValue(a) + drawnAngles.size
                else -> null
            }
        }.toMap()

        return CameraMemory(kinds = kinds, angles = angles, flew = memory.flew)
    }
}

/**
 * What the camera showed in the songs before (KLANG-00489; the maintainer, 2026-12-13: "I think it should carry
 * over. But 'crafted' choreographies like in Kokon need to win still."): for each kind of round, how many rounds ago
 * it was last drawn ([kinds], 1: the last round), and for each angle, by its place in [ANGLES], how many angle draws
 * ago ([angles]); one not named was never drawn. So the next song does not begin with the order the last one did.
 * [flew]: when the camera last took off for the mixing desk, on the show's clock (a round's flight or the one before
 * the one who strolls; long ago where it never has): the next song does not fly out again right after it.
 */
data class CameraMemory(
    val kinds: Map<RoundKind, Int> = emptyMap(),
    val angles: Map<Int, Int> = emptyMap(),
    val flew: Double = Double.NEGATIVE_INFINITY,
) {
    companion object {
        /** The memory of a show's first song: nothing shown yet. */
        val NONE = CameraMemory()
    }
}

/** Never drawn ([Rounds]). */
private const val NEVER = Int.MIN_VALUE

/** The share of looks the seed makes the stage from another angle ([Rounds.isAngle]): about one in five. */
internal const val ANGLE_SHARE = 0.2

/**
 * From how many of the angles that waited longest an angle is drawn ([Rounds.angle]): the maintainer's "3-5", so no
 * angle comes again within the next seven drawn.
 */
internal const val ANGLE_CHOICE = 5

/** After how many rounds the seed's draws repeat ([Rounds.drawn]): about nine days of rounds of 79 s. */
internal const val DRAWN_ROUNDS = 10_000

/**
 * From how many of the kinds that waited longest a round's kind is drawn ([Rounds.drawn]): all but the two drawn
 * last, so no kind comes twice in three rounds.
 */
internal const val KIND_CHOICE = 4

/**
 * The looks the camera has begun, by round and number ([begun], the key `n * LOOKS_A_ROUND + i`): what each one
 * shows stays, whatever the song forgets or learns. The plan of nothing yet is the one the camera begins with.
 */
data class LookPlan(val begun: Map<Int, Subject> = emptyMap()) {
    /** The plan in round [n]: the looks of the rounds before the last are of no use any more. */
    fun inRound(n: Int): LookPlan {
        val from = (n - 1) * LOOKS_A_ROUND

        return if (begun.keys.all { it >= from }) this else LookPlan(begun = begun.filterKeys { it >= from })
    }
}

/** What the camera chose ([what]), and the plan that goes on from it ([plan]), to be given as `before` the next time. */
data class Chosen<T>(val what: T, val plan: LookPlan)

/**
 * What the look number [i] of round [n] shows (0, 1, 2 the late three, 3 and 4 the early two): a player who plays
 * then, the stage from another angle, or (by the sheet's chance, [Rounds.handsAfter], never the first of a row) the
 * hands of the player the look before showed, where they still play, by [playsAt] (when a player begins a note,
 * sorted, as far as the song is known at [now], seconds), going on from the plan [before].
 *
 * It is chosen from the notes known, and kept once the look has begun (at [now] or before): a song played live
 * forgets those notes while the round still asks for its looks (the way back from the last look goes on long after
 * the first). A look not yet begun is chosen anew each time, from what the song knows by then.
 */
fun chooseLook(
    rounds: Rounds,
    n: Int,
    i: Int,
    now: Double,
    playsAt: (Player) -> List<Double>,
    before: LookPlan,
): Chosen<Subject> {
    val key = n * LOOKS_A_ROUND + i
    val kept = before.begun[key]

    if (kept != null) {
        return Chosen(what = kept, plan = before)
    }

    val chosen = choose(rounds = rounds, n = n, i = i, now = now, playsAt = playsAt, before = before)

    if (now >= rounds.begins(n = n, i = i)) {
        return Chosen(what = chosen.what, plan = LookPlan(begun = chosen.plan.begun + (key to chosen.what)))
    }

    return chosen
}

/**
 * What kind the round [n] is: the kind the seed drew for it ([Rounds.drawn]: none twice in three rounds), unless
 * the song says otherwise. An arc needs a player who stays at their place (the one who strolls turns about: the
 * camera would swing with her) and whose arc has room ([Rounds.arcless]). A flight is looks where the camera has
 * just [flown] to the mixing desk on its own (before the one who strolls), so it does not fly out again right after.
 * Asks for the round's first look as [chooseLook] does, with the same arguments.
 */
fun chooseKind(
    rounds: Rounds,
    n: Int,
    now: Double,
    playsAt: (Player) -> List<Double>,
    before: LookPlan,
    flown: Boolean = false,
): Chosen<RoundKind> {
    val kind = rounds.force ?: rounds.drawn(n).let { if (it == RoundKind.Flight && flown) RoundKind.Looks else it }
    val first = chooseLook(rounds = rounds, n = n, i = 0, now = now, playsAt = playsAt, before = before)
    val player = first.what.player
    val arcless = kind == RoundKind.Arc && (player == null || player == rounds.strolls || player in rounds.arcless)

    return Chosen(what = if (arcless) RoundKind.Looks else kind, plan = first.plan)
}

/**
 * Whether round [n]'s flight would follow the camera's own flight to the mixing desk too closely: one of [retreats]
 * (when it took off before the one who strolls, in seconds) began within a round before the round's flight would
 * leave ([Rounds.leaves]), or the song before's last take-off ([before], [CameraMemory.flew]) did. A take-off at
 * or after that moment changes nothing: the round keeps its kind (KLANG-00489).
 */
fun flownBefore(rounds: Rounds, n: Int, retreats: List<Double>, before: Double = Double.NEGATIVE_INFINITY): Boolean {
    val leaves = rounds.leaves(n)
    val within = { at: Double -> at >= leaves - rounds.length && at < leaves }

    return within(before) || retreats.any(within)
}

/**
 * Whether a round's own flight left the total within a round before [t] (this round's or the one before's;
 * [isFlight] says whether a round is a flight), or the song before's last take-off did ([before],
 * [CameraMemory.flew]): the camera does not take off before the one who strolls right after it (KLANG-00489).
 */
fun roundFlewBefore(rounds: Rounds, t: Double, isFlight: (Int) -> Boolean, before: Double = Double.NEGATIVE_INFINITY): Boolean {
    // NaN-guard: no time, no flight before it
    if (t != t) {
        return false
    }

    if (t >= before && t - before < rounds.length) {
        return true
    }

    return roundFlights(rounds = rounds, t = t, isFlight = isFlight).any()
}

/**
 * When the camera last took off for the mixing desk by [t], on the show's clock, as far as a round back matters: the
 * song before's last take-off ([before]), one of its own before the one who strolls ([retreats]), or a round's own
 * flight, this round's or the one before's ([isFlight] says whether a round is a flight). A song with a film
 * ([Rounds.film]) flies no rounds of its own and passes [before] on. It goes to the next song in [CameraMemory.flew];
 * long ago where it never has.
 */
fun lastFlight(rounds: Rounds, t: Double, before: Double, retreats: List<Double>, isFlight: (Int) -> Boolean): Double {
    // NaN-guard: no time, nothing new
    if (t != t) {
        return before
    }

    val flights = if (rounds.film == null) roundFlights(rounds = rounds, t = t, isFlight = isFlight) else emptyList()
    val own = (retreats.filter { it <= t } + flights).maxOrNull()

    // NaN-guard: a [before] that is no number gives way to any take-off of its own (it never comes: all are moments)
    return if (own != null && !(own <= before)) own else before
}

/** The moments the flights of this round and the one before left the total, those that left by [t] and less than a round ago. */
private fun roundFlights(rounds: Rounds, t: Double, isFlight: (Int) -> Boolean): List<Double> {
    val n = floor((t - rounds.start) / rounds.length).toInt()

    return (n - 1..n)
        .filter { m -> m >= 0 && t >= rounds.leaves(m) && t - rounds.leaves(m) < rounds.length && isFlight(m) }
        .map { rounds.leaves(it) }
}

/** The look number [i] of round [n], chosen from what is known (see [chooseLook]); the look before it as it is kept. */
private fun choose(
    rounds: Rounds,
    n: Int,
    i: Int,
    now: Double,
    playsAt: (Player) -> List<Double>,
    before: LookPlan,
): Chosen<Subject> {
    val a = rounds.begins(n = n, i = i)
    val b = a + LOOK_BARS * rounds.bar
    // the first of its row of looks: nobody was shown right before it
    val leads = i == 0 || i == 3

    fun <T> pick(list: List<T>, salt: Int): T = list[floor(rounds.chance(n = n, i = i, salt = salt) * list.size).toInt() % list.size]

    // after a portrait, by the sheet's chance, the same player's hands, where they still play: first the player, then
    // their hands, never the hands out of the blue (the maintainer, 2026-11-28)
    if (!leads && rounds.handsAfter > 0.0 && rounds.chance(n = n, i = i, salt = 6) < rounds.handsAfter) {
        val previous = chooseLook(rounds = rounds, n = n, i = i - 1, now = now, playsAt = playsAt, before = before)
        val portrait = previous.what as? Subject.OnPlayer
        val theirs = portrait?.let { rounds.hands[it.player] }.orEmpty()

        if (portrait != null && theirs.isNotEmpty() && plays(times = playsAt(portrait.player), a = a, b = b) > 2) {
            return Chosen(what = Subject.OnHands(player = portrait.player, look = pick(theirs, 7)), plan = previous.plan)
        }
    }

    // about one look in five is the stage from another angle, the one that waited long
    if (rounds.isAngle(n = n, i = i)) {
        return Chosen(what = Subject.Angle(ANGLES[rounds.angle(n = n, i = i)]), plan = before)
    }

    // the players who play seldom: when one of them does, the round's first look is theirs
    val rare = rounds.seldom.filter { plays(times = playsAt(it), a = a, b = b) > 2 }
    var player: Player? = if (rare.isNotEmpty() && i == 0) pick(rare, 3) else null
    // else someone who plays just then, and not the one the look before showed
    val previous = if (!leads) chooseLook(rounds = rounds, n = n, i = i - 1, now = now, playsAt = playsAt, before = before) else null
    val plan = previous?.plan ?: before
    val shown = previous?.what?.player
    val first = floor(rounds.chance(n = n, i = i, salt = 4) * ORDER.size).toInt()

    for (k in ORDER.indices) {
        if (player != null) {
            break
        }

        val candidate = ORDER[(first + k) % ORDER.size]

        if (candidate != shown && plays(times = playsAt(candidate), a = a, b = b) > 3) {
            player = candidate
        }
    }

    if (player == null) {
        return Chosen(what = Subject.Angle(ANGLES[rounds.angle(n = n, i = i)]), plan = plan)
    }

    return Chosen(what = Subject.OnPlayer(player, pick(rounds.looks.getValue(player), 5)), plan = plan)
}

/** How many of [times] (sorted) lie between [a] and [b]. */
private fun plays(times: List<Double>, a: Double, b: Double): Int {
    var n = 0

    for (t in times) {
        if (t >= a && t < b) {
            n++
        } else if (t >= b) {
            break
        }
    }

    return n
}
