/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.lights

import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// The lights' plan: what the lamps do at a moment, as numbers only. Which mood when, where the front lamp comes up
// and in which colour, where the stroboscope runs, how a lamp flickers. The lamps themselves are in Lights.

/** The stroboscope's two levels: the front lamp between the flashes, and the other lamps meanwhile. */
object Strobe {
    /** The front lamp between the flashes: it stays on a little. */
    const val LOW = 0.22

    /** The other lamps while it flashes: this share of their light. */
    const val REST = 0.35
}

/**
 * Whether a lamp's shadow is drawn this frame: [intensity] is the lamp's light, [made] whether its shadow was ever
 * drawn. A dark lamp throws no shadow, and drawing one means drawing the whole band once more. Once it must be
 * drawn all the same: every lit surface reads every lamp's shadow, and without one to read nothing lit is drawn at
 * all (seen 2026-11-16: what three.js puts in an unmade shadow's place does not fit the shader, and the browser
 * refuses the drawing).
 */
fun shadowDrawn(intensity: Double, made: Boolean): Boolean {
    // NaN-guard: an intensity that is no number (?front=x) is not above 0
    return intensity > 0.0 || !made
}

/** Which lamps a lamp belongs to: the ones behind the band, the fill from the front, the one low at the front. */
enum class LampGroup {
    BACK,
    FILL,
    FRONT;

    /**
     * The share of its light a lamp of this group gives, with the front lamp at [front] (0 to 1) and the
     * stroboscope running or not ([strobing]): the lamps behind go down most when the front lamp comes up.
     */
    fun share(front: Double, strobing: Boolean): Double = when (this) {
        FRONT -> front
        BACK -> if (strobing) Strobe.REST else 1 - 0.9 * front
        FILL -> if (strobing) Strobe.REST else 1 - 0.6 * front
    }
}

/** Where a lamp behind the band hangs: one of the two main ones at the sides, or the one between them. */
enum class BackPlace {
    OUTER,
    INNER,
}

/**
 * Which of the lamps behind the band are on. Mostly all three; for a while only the two at the sides, or only the
 * one between them (the maintainer, 2026-11-17: "sometimes only the two others or only the inner one").
 */
enum class BackRig {
    ALL,
    OUTER,
    INNER;

    /**
     * The share of its light a lamp at [place] gives in this rig. The inner one alone is turned up. It lights the
     * middle of the stage: the two guitarists at the sides stand in the dark then, as the drummer does while only
     * the outer two are on.
     */
    fun share(place: BackPlace): Double = when (this) {
        ALL -> 1.0
        OUTER -> if (place == BackPlace.OUTER) 1.0 else 0.0
        INNER -> if (place == BackPlace.INNER) INNER_ALONE else 0.0
    }

    companion object {
        /** The inner lamp's light when it is the only one behind, against its light among the three. */
        const val INNER_ALONE = 1.4
    }
}

/** The rigs at a moment: going over [from] one [to] the next, by [share] (0: all the first). */
class BackRigMix(val from: BackRig, val to: BackRig, val share: Double) {
    /** The share of its light a lamp at [place] gives just now. */
    fun share(place: BackPlace): Double = from.share(place) + (to.share(place) - from.share(place)) * share
}

/**
 * The front lamp's colours: each time it comes up it has one of them, the seed's choice; the stroboscope is
 * always the cold blue. The amber is a deep one (a paler one looked like a building site's lamp, the maintainer,
 * 2026-11-16). ?fcolor=ff1408 sets one.
 */
object FrontColors {
    const val AMBER = 0xff8420
    const val RED = 0xff1408
    const val BLUE = 0x8fb8ff
    const val VIOLET = 0xc428ff

    /** The show's choice, by the seed. */
    val SHOW: List<Int> = listOf(AMBER, RED, BLUE, RED, AMBER, VIOLET)

    /**
     * By hand, to try the colours: the key f turns the front lamp on in the first of them, f again in the next, and
     * after the last gives the lamp back to the show.
     */
    val TRY: List<Int> = listOf(AMBER, RED, BLUE, VIOLET)
}

/**
 * One of the two main lamps behind in a mood: its [color], and where it seems to hang, off its first place ([offset]:
 * x, y, z in metres).
 */
data class MoodLamp(
    val color: Int,
    val offset: Triple<Double, Double, Double>,
    /** Its colour under a time of day ([WorldLight.moodColor]): by day, at twilight, by night. */
    val day: Int = color,
    val twilight: Int = color,
    val night: Int = color,
)

/** A mood: the two main lamps behind, the [left] one and the [right] one. */
data class Mood(val left: MoodLamp, val right: MoodLamp)

/** The moods at a moment: going over [from] one [to] the next, by [share] (0: all the first). */
class MoodMix(val from: Mood, val to: Mood, val share: Double)

/**
 * How much the front lamp is on ([level], 0 to 1), and whether it [strobing]. [shadows]: how far it asks for the band's
 * big shadows, 0 to 1, and with them for the fog that hides the land: as far as it is on, but a stroboscope asks for
 * none of its own (the maintainer, 2026-12-29: "sometimes the background becomes opaque only very briefly ... Only the
 * strobo, but not the opaque background and shadows / ghosts"); one that falls into a stretch of shadows leaves them. (Where
 * the wall stands closed its flashes still throw the band's shadows on it, as any lamp does.)
 */
data class FrontLight(val level: Double, val strobing: Boolean, val shadows: Double = level) {
    companion object {
        val off = FrontLight(level = 0.0, strobing = false)
    }
}

/** A stretch of time, [from] and [to] in seconds. */
data class Run(val from: Double, val to: Double)

/**
 * Where the bass drum runs: eight hits or more in a row, each less than a quarter of a second after the one
 * before (a double sounding at once counts once). The stroboscope is on for just these stretches. [kicks]: when
 * the bass drum is hit, sorted.
 */
fun bassDrumRuns(kicks: List<Double>): List<Run> {
    val single = kicks.filterIndexed { i, k -> i == 0 || k - kicks[i - 1] > 0.03 }
    val runs = mutableListOf<Run>()
    var first = 0

    for (i in 1..single.size) {
        if (i == single.size || single[i] - single[i - 1] >= 0.25) {
            if (i - first >= 8) {
                runs.add(Run(from = single[first], to = single[i - 1]))
            }

            first = i
        }
    }

    return runs
}

/**
 * The lamps are analog: old stage lamps on a tired supply. Each one's brightness wanders slowly on its own,
 * breathes a little, shivers faintly, and now and then sags for a moment as if something else drew current; none
 * is ever quite steady and no two do the same.
 *
 * The factor on a lamp's light at [t], for the lamp's own number [own] (see [LightPlan.own]).
 */
fun lampFlicker(t: Double, own: Double): Double {
    val wander = 0.060 * sin(t * 0.23 + own) + 0.040 * sin(t * 0.61 + own * 2.3) + 0.025 * sin(t * 1.37 + own * 0.7)
    val shiver = 0.012 * sin(t * 9.1 + own * 3.1) + 0.008 * sin(t * 14.7 + own * 1.9)
    // a sag: a dip of a sixth, about every twenty seconds, at its own moment per lamp
    val phase = ((t + own * 5.3) % 19.7 + 19.7) % 19.7
    val sag = if (phase < 1.2) 0.16 * sin(PI * phase / 1.2).pow(2) else 0.0

    return 1 + wander + shiver - sag
}

/**
 * The lights' plan for one [show]: the moods, the front lamp, the stroboscope. [kick]: the song's tag of the kick (the
 * score's, see `DrumTags`): where it runs fast, the stroboscope flashes. [opens]: whether the show opens
 * (`?opening=night`, [WorldLook.opens]): then the front lamp lights the walk-in ([frontAt]). [trials]: the lamps'
 * tools for trials (`?rig=`, `?fcolor=`, `?front=`, `?nostrobe`), none where the show decides.
 */
class LightPlan(
    private val show: Show,
    private val kick: String,
    private val opens: Boolean = false,
    private val trials: LightTrials = LightTrials(),
) {

    /** Where the bass drum runs fast: the stroboscope's stretches. */
    val runs: List<Run>
        get() {
            val kicks = show.times(kick)

            // the same list as long as the song has not grown
            if (kicks !== runsOf) {
                runsOf = kicks
                found = bassDrumRuns(kicks)
            }

            return found
        }

    private var runsOf: List<Double>? = null
    private var found: List<Run> = emptyList()

    /**
     * The bar the plan goes by: the first song's, for the whole show. A show that goes on with another song
     * (`Show.take`) has another bar then; the plan's rounds keep the one they began with, so no mood, rig or lamp
     * jumps at the change (the plan's time is the show's clock, which runs on).
     */
    private val bar0: Double = show.bar

    /** The moods in the order they come, as far as asked for: the show opens in the first. */
    private val order = mutableListOf(0)

    /** A lamp's own number under the show's seed, from its [lampSeed]: what makes its flicker its own. */
    fun own(lampSeed: Double): Double = lampSeed + (show.seed % 97) * 0.37

    /** The [k]th mood of the show. */
    fun moodOf(k: Int): Mood {
        while (order.size <= k) {
            val n = order.size
            val pick = 1 + floor(hash01(n * 12.9 + show.seed * 0.71 + 3.3) * (MOODS.size - 1)).toInt() % (MOODS.size - 1)
            order.add(if (pick == order[n - 1]) 1 + pick % (MOODS.size - 1) else pick)
        }

        return MOODS[order[max(0, k)]]
    }

    /**
     * How many of its round's last bars the [k]th mood takes to go over into the next: one of [TURNS], the seed's
     * choice, so some changes come quickly and some creep in, hardly noticed (the maintainer, 2026-11-21: "In general
     * sometimes the mood changes can be more subtle and more slowly").
     */
    fun turnOf(k: Int): Int = TURNS[floor(hash01(k * 5.7 + show.seed * 0.39 + 8.1) * TURNS.size).toInt() % TURNS.size]

    /** The moods at [t]: the one that holds, going over into the next in its round's last bars ([turnOf]). */
    fun moodAt(t: Double): MoodMix {
        val x = max(0.0, t) / bar0
        val k = floor(x / ROUND).toInt()
        val turn = turnOf(k)
        val u = smooth((x - k * ROUND - (ROUND - turn)) / turn)

        return MoodMix(from = moodOf(k), to = moodOf(k + 1), share = u)
    }

    /** The rigs in the order they come, as far as asked for: the show opens with all the lamps. */
    private val rigs = mutableListOf(BackRig.ALL)

    /**
     * The [k]th rig of the show, the seed's choice. Never the same few lamps twice in a row: all of them come on
     * between. The chance picks all the lamps half the time and each of the two others a quarter; with that rule
     * it comes to three rigs in five with all the lamps, and one in five each with only the outer two and only the
     * inner one.
     */
    fun rigOf(k: Int): BackRig {
        while (rigs.size <= k) {
            val n = rigs.size
            val chance = hash01(n * 7.3 + show.seed * 0.53 + 1.9)
            val pick = when {
                chance < 0.5 -> BackRig.ALL
                chance < 0.75 -> BackRig.OUTER
                else -> BackRig.INNER
            }

            rigs.add(if (pick == rigs[n - 1]) BackRig.ALL else pick)
        }

        return rigs[max(0, k)]
    }

    /** `?rig=outer` (or inner, or all): the rig held all through, to look at it; null where the show decides. */
    private val held: BackRig? = trials.rig

    /**
     * The rigs at [t]: the one that holds, going over into the next in its last bars. Before the song: the first.
     * With `?rig=` the one held.
     */
    fun rigAt(t: Double): BackRigMix {
        if (held != null) {
            return BackRigMix(from = held, to = held, share = 0.0)
        }

        val x = max(0.0, t) / bar0
        val k = floor(x / (RIG_HOLD + RIG_TURN)).toInt()
        val u = smooth((x - k * (RIG_HOLD + RIG_TURN) - RIG_HOLD) / RIG_TURN)

        return BackRigMix(from = rigOf(k), to = rigOf(k + 1), share = u)
    }

    /**
     * The front lamp's colour at [t]; [tried]: the colour tried by hand (an index into [FrontColors.TRY]), -1 for none.
     * While it lights the opening ([opens]), the red.
     */
    fun frontColor(t: Double, tried: Int): Int {
        if (tried >= 0) {
            return FrontColors.TRY[tried]
        }

        val chosen = trials.frontColor

        if (chosen != null) {
            // as parseInt(..., 16) in the prototype; what is no number is black, as three.js makes of NaN
            // (LightTrials reads it so)
            return chosen
        }

        if (opens && t < OPENING_FADE) {
            return FrontColors.RED
        }

        val turn = floor((t / bar0 + (show.seed * 7.0) % 40) / 40)
        val colors = FrontColors.SHOW

        return colors[floor(hash01(turn * 9.7 + show.seed * 1.3 + 0.4) * colors.size).toInt() % colors.size]
    }

    /**
     * How much the front lamp is on at [t] (0 to 1), and whether it strobes. The light changes sides now and then:
     * for eight bars in every forty the lamps behind go down and the one lamp low at the front comes up, so the band
     * throws big shadows up the wall. It comes and goes slowly ([SHADOW_FADE]), half of each way before and half
     * after the eight bars' ends. Where in the song, the seed decides. Not before [FIRST_SHADOWS]: a stretch that
     * would begin earlier is left out whole, and so is a stroboscope's.
     *
     * Where the show opens ([opens]) it is the opening's light as well: full on, red, while the band walks in, so
     * they come in as red figures on a dark stage with their big shadows behind them, and down again over
     * [OPENING_FADE] as the song begins (the maintainer picked this mood for the walk-in from stills, 2026-11-21:
     * "i like this mood ... the left one": the night with the red front lamp full on). It is the one time the
     * shadows show before [FIRST_SHADOWS].
     *
     * [waiting]: before the click. [trying]: a colour is tried by hand (the key f), the lamp is full on.
     */
    fun frontAt(t: Double, waiting: Boolean, trying: Boolean): FrontLight {
        if (waiting) {
            return FrontLight.off
        }

        if (trying) {
            return FrontLight(level = 1.0, strobing = false)
        }

        val asked = trials.front

        if (asked != null) {
            // as parseFloat in the prototype: what is no number stays no number (LightTrials reads it so)
            return FrontLight(level = asked, strobing = false)
        }

        if (t < 0) {
            return if (opens) FrontLight(level = 1.0, strobing = false) else FrontLight.off
        }

        // the opening's light goes down as the song begins
        if (opens && t < OPENING_FADE) {
            return FrontLight(level = smooth(1 - t / OPENING_FADE), strobing = false)
        }

        // and as a stroboscope, while the bass drum runs fast (see runs): it flashes on the sixteenths (about ten a
        // second, the maintainer's choice, 2026-11-16: the eighths were too slow). Not from black to full: between the
        // flashes the front lamp stays on a little and the other lamps stay at Strobe.REST of their light (all off
        // and full on was too hard, the maintainer, 2026-11-16). Flashing this fast over the whole picture can
        // trigger seizures in people with photosensitive epilepsy: a public showing needs a warning before it.
        // ?nostrobe switches it off.
        if (!trials.noStrobe && strobes(runs = runs, t = t)) {
            val sixteenth = (show.beatAt(t) * 4).mod(1.0)

            return FrontLight(level = if (sixteenth < 0.28) 1.0 else Strobe.LOW, strobing = true, shadows = stretchAt(t))
        }

        return FrontLight(level = stretchAt(t), strobing = false)
    }

    /** How far the front lamp is up at [t] in its eight bars of forty, 0 to 1 (see [frontAt]). */
    private fun stretchAt(t: Double): Double {
        val bar = bar0
        val x = ((t / bar + (show.seed * 7.0) % 40) % 40 + 40) % 40
        // each way takes this long, and never more than four bars: at a fast tempo the lamp still stands full for
        // four of its eight
        val fade = min(SHADOW_FADE, 4 * bar)
        // seconds since the stretch's first bar (x at 26) and until its last bar's end (x at 34)
        val since = (x - 26) * bar
        val left = (34 - x) * bar

        // when the stretch this moment lies in began to rise: one that began too early is left out whole, so the
        // lamp never comes up in the middle of its stretch
        if (t - (since + fade / 2) < FIRST_SHADOWS) {
            return 0.0
        }

        return smooth(since / fade + 0.5) * smooth(left / fade + 0.5)
    }

    companion object {
        /**
         * The front lamp stays dark until this much of the song has passed, in seconds: its big shadows, and with
         * them the haze's clearings and Sirene's eyes in her shadow, are a revelation and came too early (the
         * maintainer, 2026-11-20: "they come to early... let at least 45 seconds of the song pass then we can show
         * it"). The key f and `?front` are not held back.
         */
        const val FIRST_SHADOWS = 45.0

        /**
         * How long the front lamp takes to come up, and to go down again, in seconds (the maintainer, 2026-11-21:
         * "The shadows on the back must fade slower in and out ... creepy slow"; it was one second each way).
         */
        const val SHADOW_FADE = 8.0

        /**
         * Whether the stroboscope flashes at [t]: inside one of the bass drum's [runs] (a little before and after),
         * but only a run that begins at [FIRST_SHADOWS] or later.
         */
        fun strobes(runs: List<Run>, t: Double): Boolean =
            runs.any { it.from >= FIRST_SHADOWS && t >= it.from - 0.02 && t < it.to + 0.08 }

        /**
         * A mood's round, in bars: it holds, and over the round's last bars it goes over into another, as many of
         * them as one of [TURNS] says ([turnOf]): in 4 bars as it always did, or more slowly in 8 or in 16.
         */
        const val ROUND = 28
        val TURNS: List<Int> = listOf(4, 8, 16)

        /**
         * How long the front lamp takes to go down when the song begins, where it lit the walk-in ([frontAt]), in
         * seconds (the maintainer, 2026-11-21: "The change in mood after the walkin is too sudden"; it was 8).
         * The world turns from the opening's to the look's own in the same time ([WorldCourse.TURN_SECONDS]).
         */
        const val OPENING_FADE = 20.0

        /**
         * A rig (which lamps behind are on) stays for [RIG_HOLD] bars; over the next [RIG_TURN] it goes over into
         * another. Its round is not the moods': so the two fall together differently each time.
         */
        const val RIG_HOLD = 14
        const val RIG_TURN = 2

        /**
         * The moods: the colours of the two main lamps behind (the left one, the right one), and where each seems to
         * hang, off its first place (x, y, z in metres): as if other lamps of the rig had been turned on, so the
         * shadows lie a little differently. A mood's round is [ROUND] bars; over its last bars it goes over into
         * another, the seed's choice, never the same again at once. The show opens in the first.
         *
         * Under a time of day each mood has three more pairs of colours, a set of lamps for each time (the
         * maintainer, 2026-11-23: with the day's orange light behind the fog "we need lights on the stage that also
         * signal daylight. I think we need three sets: daylight, night, twilight"): by day the pale, warm light of a
         * sun (straw, cream, amber, a pale sky), at twilight the dusk's (orange and rust against slate and a greyed violet),
         * by night cold ones (smoke blues, a teal, a greyed violet). The stage as made keeps its own.
         *
         * Pigments, not neon (`klangviz/ref/style.md`; the maintainer, 2026-12-29, of the violet and pink floor: "it
         * looks to much like generic AI color scheme"): in each mood one lamp leads and the other answers, darker and
         * duller, and no colour stands at the edge of what a screen can show.
         */
        val MOODS: List<Mood> = listOf(
            // smoke blue against oxblood
            mood(
                left = 0x5f8cb4, right = 0xb03424, l = Triple(0.0, 0.0, 0.0), r = Triple(0.0, 0.0, 0.0),
                day = 0xffe2b0 to 0xfff4dc, twilight = 0xe07848 to 0x5a6c98, night = 0x4a78b8 to 0x6a6a9c,
            ),
            // ember: one lamp of amber, the other hardly there
            mood(
                left = 0x6a4650, right = 0xf08a30, l = Triple(1.2, 0.5, 0.6), r = Triple(-0.8, -0.4, 0.3),
                day = 0xfff0d0 to 0xffc878, twilight = 0x7a5668 to 0xf07a38, night = 0x54608c to 0x5a94b8,
            ),
            // verdigris and tungsten
            mood(
                left = 0x3c8472, right = 0xf4b46c, l = Triple(-1.0, -0.5, 0.9), r = Triple(1.1, 0.6, -0.4),
                day = 0xd6e2ea to 0xffd9a0, twilight = 0xc05c4c to 0xf4a850, night = 0x3c8088 to 0x5a6ca4,
            ),
            // slate all over
            mood(
                left = 0x3c6090, right = 0x86a8bc, l = Triple(0.8, 0.8, -0.5), r = Triple(-1.3, 0.3, 0.8),
                day = 0xd6e6f0 to 0xfff1d6, twilight = 0x5470a0 to 0xa07088, night = 0x365c9c to 0x5c92b8,
            ),
            // coals all over
            mood(
                left = 0xb03420, right = 0xe0782c, l = Triple(-0.7, -0.6, 0.4), r = Triple(0.9, -0.5, 0.7),
                day = 0xffb45a to 0xffe0a8, twilight = 0xcc4a30 to 0xf08c3c, night = 0x506898 to 0x9c5c74,
            ),
            // ember and slate, the sides swapped
            mood(
                left = 0xe88038, right = 0x4c7096, l = Triple(1.4, 0.2, 0.2), r = Triple(-1.4, 0.2, 0.2),
                day = 0xfff4dc to 0xffe2b0, twilight = 0x606c9c to 0xe87c48, night = 0x6c689c to 0x4a78b8,
            ),
        )

        private fun mood(
            left: Int,
            right: Int,
            l: Triple<Double, Double, Double>,
            r: Triple<Double, Double, Double>,
            day: Pair<Int, Int>,
            twilight: Pair<Int, Int>,
            night: Pair<Int, Int>,
        ): Mood = Mood(
            left = MoodLamp(color = left, offset = l, day = day.first, twilight = twilight.first, night = night.first),
            right = MoodLamp(color = right, offset = r, day = day.second, twilight = twilight.second, night = night.second),
        )
    }
}
