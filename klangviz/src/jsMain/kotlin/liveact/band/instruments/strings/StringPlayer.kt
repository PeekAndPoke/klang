/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.Timed
import io.peekandpoke.klang.viz.liveact.X_AXIS
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.Z_AXIS
import io.peekandpoke.klang.viz.liveact.around
import io.peekandpoke.klang.viz.liveact.band.figure.FigureHands
import io.peekandpoke.klang.viz.liveact.band.figure.HipMotion
import io.peekandpoke.klang.viz.liveact.band.figure.Mover
import io.peekandpoke.klang.viz.liveact.band.figure.Playing
import io.peekandpoke.klang.viz.liveact.band.figure.PlayingNow
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.figure.Traits
import io.peekandpoke.klang.viz.liveact.band.figure.Wander
import io.peekandpoke.klang.viz.liveact.band.figure.WanderClock
import io.peekandpoke.klang.viz.liveact.band.figure.walkHips
import io.peekandpoke.klang.viz.liveact.band.hand.HandJoint
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.instruments.GlowFlash
import io.peekandpoke.klang.viz.liveact.band.members.Bearing
import io.peekandpoke.klang.viz.liveact.band.members.Lap
import io.peekandpoke.klang.viz.liveact.band.skills.BrowWipe
import io.peekandpoke.klang.viz.liveact.band.skills.CapTug
import io.peekandpoke.klang.viz.liveact.band.skills.FretGlance
import io.peekandpoke.klang.viz.liveact.band.skills.HandGoal
import io.peekandpoke.klang.viz.liveact.band.skills.HeadScratch
import io.peekandpoke.klang.viz.liveact.band.skills.IdleInUse
import io.peekandpoke.klang.viz.liveact.band.skills.IdleSkill
import io.peekandpoke.klang.viz.liveact.band.skills.Look
import io.peekandpoke.klang.viz.liveact.band.skills.NeckScratch
import io.peekandpoke.klang.viz.liveact.band.skills.NeckStretch
import io.peekandpoke.klang.viz.liveact.band.skills.ShakeOut
import io.peekandpoke.klang.viz.liveact.band.skills.Skill
import io.peekandpoke.klang.viz.liveact.band.skills.Slouch
import io.peekandpoke.klang.viz.liveact.band.skills.StickTwirl
import io.peekandpoke.klang.viz.liveact.band.skills.Straighten
import io.peekandpoke.klang.viz.liveact.band.skills.TuneUp
import io.peekandpoke.klang.viz.liveact.band.skills.browHand
import io.peekandpoke.klang.viz.liveact.band.skills.capHand
import io.peekandpoke.klang.viz.liveact.band.skills.capTugAt
import io.peekandpoke.klang.viz.liveact.band.skills.scratchHand
import io.peekandpoke.klang.viz.liveact.comfortableYaw
import io.peekandpoke.klang.viz.liveact.headReach
import io.peekandpoke.klang.viz.liveact.lastIndexAt
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.smooth
import io.peekandpoke.klang.viz.liveact.song.Part
import io.peekandpoke.klang.viz.liveact.song.Strum
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.Quaternion
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.angleTo
import io.peekandpoke.klang.workshop.threejs.applyAxisAngle
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.crossVectors
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.dot
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.getWorldPosition
import io.peekandpoke.klang.workshop.threejs.lerp
import io.peekandpoke.klang.workshop.threejs.matrixWorld
import io.peekandpoke.klang.workshop.threejs.quaternion
import io.peekandpoke.klang.workshop.threejs.transformDirection
import io.peekandpoke.klang.workshop.threejs.worldToLocal
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

// The string players: a bass or a guitar on a strap. The fretting hand is where a player's would be for the note (the
// string and the fret of the instrument's real tuning, see Tuning), the strumming hand plucks (bass) or strums down
// and up (guitar) on every note; the strings light up when played. A right-handed player strums with the right hand,
// a left-handed one with the left, on a mirrored instrument.
// All places are in the figure's own measures; the instrument hangs from the trunk and moves with it.

/** One pluck or strum, as this player plays it (see [planStrings]): where the hands go for it and which strings sound. */
private class Pluck(
    override val t: Double,
    val v: Double,
    val d: Double,
    /** How long its note is held (its gate): how its strings' light falls. */
    val g: Double,
    /** The strings that sound, the lowest is 0. */
    val strings: List<Int>,
    /** Where each of [strings] is stopped, from the nut along the neck (0: open): up to there it sounds. */
    val stops: List<Double>,
    /** Where the strumming hand plays across the strings: the middle of those that sound. */
    val pick: Double,
    /** How wide the strumming hand goes through them: 1 for several strings, less for one. */
    val wide: Double,
    /** Which way the strumming hand goes through the strings: 1 down, -1 up. */
    val way: Double,
) : Timed

/** The strumming hand's place at one moment: where across the strings it [pick]s, and how [wide]. */
private class PickPlace(val pick: Double, val wide: Double)

/**
 * The strumming hand's idle skills in use in one frame ([idle]), and what it would do without them: the [wrist]'s
 * place, where the hand [points] and where the elbow bends to ([pole]), all in the world; and how the [arm]'s bones
 * were turned before the hand was placed (see `StringPlayer.arm`), to place it again from there.
 */
private class IdleHand(
    val idle: List<IdleInUse>,
    val wrist: Vector3,
    val points: Vector3,
    val pole: Vector3,
    val arm: List<Quaternion>,
)


/**
 * A string player: a strung instrument of the [design] (a bass, a guitar) on a strap, played by [rig].
 *
 * [notes]: sorted by time, one per pluck or strum; the nod goes by the [show]'s tempo. [traits]: how the player
 * moves with the music, with the show's chance under [seed] (the player's own; the prototype's fallback is 4, the
 * band gives each player one of their own). `update`'s `sits` (0 to 1) has the player sit cross-legged on the floor,
 * the instrument in the lap. [bearing]: how the player carries themselves over the instrument, the
 * member's own (see [Bearing]), or a plain one where none is given; [outline]: the body's
 * outline, the [design]'s own unless given; [looks]: where the member's skills ask the head to look at a time (see
 * `lookAt`, the last in rank first; none unless given): the head comes up from the instrument and turns to each as
 * far as it is asked, each over the ones before it;
 * [idles]: the member's idle skills in use at a time, in the order of rank (see `idlesAt`; none unless given): the
 * strumming hand leaves the strings for them (a scratch of the head, a tug at the cap, a wipe of the brow, a slouch),
 * the fretting hand leaves the neck (a shake out, a peg to tune), each hand's over the ones after it; a slouch
 * settles the body, the head leans in to tune, and dips into a wipe of the brow or with a tug at the cap;
 * [skills]: the member's skills, as their sheet equips them (none unless given): of them the pose itself acts the
 * look at the fretting hand ([FretGlance]) and the straightening up from the instrument ([Straighten]; `?straight=1`
 * holds everyone straight, to look at the pose);
 * [hand]: the hand that strums, the member's own (`Member.hand`; the right unless given), the other frets. A
 * left-handed player is the right-handed one's mirror: the instrument is built mirrored (see [StrungInstrument]), and
 * the pose goes by [mirror].
 */
class StringPlayer(
    private val show: Show,
    private val rig: Rig,
    private val design: StringDesign,
    private var part: Part<Strum>,
    traits: Traits,
    private val seed: Double = 4.0,
    bearing: Bearing? = null,
    private val outline: BodyOutline = design.outline,
    private val looks: (Double) -> List<Look> = { emptyList() },
    private var idles: (Double) -> List<IdleInUse> = { emptyList() },
    skills: List<Skill> = emptyList(),
    hand: Side = Side.R,
    private val lap: Lap = Lap.OnThigh,
    /**
     * The figure's hands with fingers, which this player places on the instrument each frame (see [FigureHands]): the
     * figure's, kept by the band for the whole show and freed with the scene.
     */
    private val hands: FigureHands,
    /**
     * How far the head takes a look at a time, whose place lies at a yaw off the way the figure faces (radians):
     * as far as a head takes a look there unless given (`headReach`); on a stroll with the instrument the stroll's
     * (see `StringStroller.reach`: one the figure turns away from is let go slowly).
     */
    private val headReachOf: (look: Look, yaw: Double, t: Double) -> Double = { look, yaw, _ -> headReach(angle = yaw, behind = look.behind) },
    /**
     * How far the player is held straightened up, 0 to 1 (`?straight=1`, the band's tools for trials as the live act
     * read them, `BandTrials.straight`); null: now and then, as [skills] say.
     */
    private val heldStraight: Double?,
) {
    private val mover = Mover(show = show, seed = seed, traits = traits)

    /** How the player wanders about their place as they stand and play (see [Wander]). */
    private val wander = Wander(seed = seed, s = rig.s)
    private val wanderClock = WanderClock()

    /**
     * How far the stage has gone dark for the glow, 0 to 1 (`WorldLook.Glow`): every string glows a little then, and
     * a plucked one flashes ([GlowFlash]).
     */
    var glow: Double = 0.0
        set(value) {
            // NaN-guard: a share of no number is no glow
            field = if (value != value) 0.0 else value.coerceIn(0.0, 1.0)
        }

    /** The hand that strums (or plucks), and the one that frets. */
    private val strumming: Side = hand
    private val fretting: Side = hand.other

    /**
     * The pose's mirror: 1 for a right-handed player, -1 for a left-handed one. Every way to a side (x in the figure's
     * space) and every turn about an upright or a forward axis that goes with the hands is taken by it, so that a
     * left-handed player is the right-handed one's mirror. What goes with the beat (the sway, the step from leg to
     * leg) is no hand's, and stays as it is.
     */
    private val mirror: Double = fretting.sign

    /** The bones of the strumming arm, from the shoulder to the hand: what placing the hand turns. */
    private val arm: List<String> = listOf("elbow$strumming", "wrist$strumming", "hand$strumming")

    /** How the trunk leans (back is negative), how much the head goes, how far the hips dip on the beat. */
    private val lean: Double = bearing?.lean ?: 0.06
    private val bang: Double = bearing?.bang ?: 0.2
    private val bounce: Double = bearing?.bounce ?: 0.03
    private val step: Double = bearing?.step ?: 0.0
    private val ahead: Double = bearing?.ahead ?: Bearing.AHEAD
    private val hunch: Double = bearing?.hunch ?: 0.6

    /** When the player straightens up from the instrument, where their sheet has it; never without. */
    private val straighten: Straighten? = skills.filterIsInstance<Straighten>().firstOrNull()

    /** When the player looks at their fretting hand, where their sheet has it; never without. */
    private val fretGlance: FretGlance? = skills.filterIsInstance<FretGlance>().firstOrNull()

    private val s = rig.s

    /** The instrument on the strap (see [StrungInstrument]). */
    val instrument: StrungInstrument = StrungInstrument(rig = rig, design = design, outline = outline, hand = strumming)

    private val bridge = instrument.bridge
    private val nut = instrument.nut

    /**
     * The neck as the fretting hand meets it (see [FrettingHand]): the instrument's own, in the figure's measure
     * taken as metres (a figure of the plain size has a guitar's neck of real measures), see [neckToWorld].
     */
    private val neck = Neck(
        scale = design.scale,
        strings = design.strings,
        frets = design.tuning.frets,
        nutSpread = instrument.spread / s,
        bridgeSpread = instrument.spread / s,
        nutWidth = design.neck,
        heelWidth = design.neck,
        height = (instrument.stringsAt - instrument.board) / s,
        depth = instrument.neckDeep / s,
    )

    /** The fretting hand for the part as planned (see [planned]), made anew with each plan. */
    private var frettingHand: FrettingHand = FrettingHand(plucks = emptyList(), neck = neck)

    /**
     * Where the pick strikes in the strumming hand's own frame ([PICK]; the wrist's frame, the figure's size): at the
     * thumb's tip, where it holds the pick against the index (the pick's own reach is taken in height, [PICK_AT]).
     */
    private val pickInHand: Vec3 = hands.skeleton.forward(pose = PICK, side = strumming)[HandJoint.ThumbTip].position

    /** The fretting arm's forearm, from the elbow to the wrist. */
    private val forearm: Double = rig.restStart("hand$fretting").distanceTo(rig.restStart("wrist$fretting"))

    /** How much is played, for the body (see [Playing]), made anew with each plan. */
    private val playing = PlayingNow()
    private val nods = playing.Carried()
    private val headNods = playing.Carried()
    private val swaying = playing.Carried()
    private val stepping = playing.Carried()

    private var notes: List<Pluck> = emptyList()
        set(value) {
            field = value
            playing.plan(Playing(plays = value, beat = 60 / show.bpm, from = show.songStart))
            frettingHand = FrettingHand(plucks = planned.plucks, neck = neck)
            reach = NoteLight.reach(
                starts = DoubleArray(value.size) { value[it].t },
                // (as far back as a string's swing rings on, which outlasts its light)
                lasts = DoubleArray(value.size) { NoteLight.lasts(held = value[it].g, damp = StringSwing.RINGS_ON) },
            )
        }

    /** This frame's strings, the lowest first: how bright, how far swinging, and where stopped (see [StrungInstrument.play]). */
    private val lit = DoubleArray(design.strings)
    private val ringing = DoubleArray(design.strings)
    private val stops = DoubleArray(design.strings)

    /** This frame's strings whose last pluck has been met in the look back: its swing rings on from that one. */
    private val plucked = BooleanArray(design.strings)

    /** For each of [notes], the latest moment it or any before it is still lit or ringing ([NoteLight.reach]): where a look back stops. */
    private var reach: DoubleArray = DoubleArray(0)

    /**
     * The last plan (see [planStrings]): what was played stays held as it was, and where the song has forgotten its
     * past, the plucks begin with the last one forgotten: the hands stay where it left them.
     */
    private var planned: StringPlan = StringPlan()

    /** This frame's strumming hand, where an idle skill at the head is in use: placed again in [afterPose]. */
    private var idleHand: IdleHand? = null

    init {
        part.refresh()
        notes = fingered(strums = part.events, now = Double.NEGATIVE_INFINITY)
    }

    /**
     * Goes on with another [part] and its [idles]: the next song's, on the same instrument (KLANG-00481: who keeps
     * their instrument at a change of song keeps this very player). Nothing of the part before is kept, the hands
     * begin anew; only the body goes over from it from [t] on (see [PlayingNow]).
     */
    fun take(part: Part<Strum>, idles: (Double) -> List<IdleInUse>, t: Double) {
        playing.changes(at = t)
        this.part = part
        this.idles = idles
        planned = StringPlan()
        idleHand = null
        part.refresh()
        notes = fingered(strums = part.events, now = Double.NEGATIVE_INFINITY)
    }

    /**
     * Where the hands are for each of [strums], as far as the song is known at [now]: how each is held and which
     * way the strumming hand goes is the plan's ([planStrings]), what was played staying as it was; where the hands are
     * for it follows from that.
     */
    private fun fingered(strums: List<Strum>, now: Double): List<Pluck> {
        val k = design

        planned = planStrings(strums = strums, now = now, before = planned, tuning = k.tuning, bar = show.bar)

        /** Where the [string] lies across the instrument, as the strings are drawn ([StrungInstrument.spread]). */
        fun acrossOf(string: Double): Double = (0.5 - string / (k.strings - 1)) * instrument.spread

        return planned.plucks.map { pluck ->
            val n = pluck.strum
            val grip = pluck.grip
            // the strings that sound: each note's own
            val sounding = grip.stops.map { it.string }.ifEmpty { listOf(0) }
            val stopped = grip.stops.map { neck.fretAt(it.fret) }.ifEmpty { listOf(0.0) }
            // the strumming hand plays at the middle of the strings that sound; one string is picked, several are strummed
            val mid = sounding.sum().toDouble() / sounding.size

            Pluck(
                t = n.t,
                v = n.v,
                d = n.d,
                g = n.g,
                strings = sounding,
                stops = stopped,
                pick = acrossOf(mid),
                wide = if (sounding.size > 1) WIDE_STRUMMED else WIDE_PICKED,
                way = pluck.way,
            )
        }
    }

    /** The strumming hand's place across the strings at [t]: it stays on a note and changes to the next just before it sounds. */
    private fun pickAt(t: Double): PickPlace {
        val (before, after) = notes.around(t)
        val from = before ?: after
        val to = after ?: before

        if (from == null || to == null) {
            return PickPlace(pick = 0.0, wide = 1.0)
        }

        val gap = max(0.02, to.t - from.t)
        val window = min(gap * 0.9, 0.32)                             // unhurried: the hand glides to the next note
        val move = if (after != null && before != null) smooth(1 - (after.t - t) / window) else 1.0

        fun mix(a: Double, b: Double): Double = a + (b - a) * move

        return PickPlace(
            pick = mix(from.pick, to.pick),
            wide = mix(from.wide, to.wide),
        )
    }

    /** The strumming hand's place across the strings at [t], -1 (above them) to 1 (below): through them at each note. */
    private fun strumAt(t: Double): Double {
        val (before, after) = notes.around(t)
        // the hand takes its time where it has it: between two notes it swings through the whole gap, slowing down
        // toward each side and turning there, and does not snap to the side and wait (KLANG-00499: that looked
        // choppy). Never quicker than the design's own stroke, and before or after a long gap never slower than
        // STROKE_SLOWEST of them: there it does rest at the side
        val gap = if (before != null && after != null) after.t - before.t else Double.POSITIVE_INFINITY
        val tau = (gap * STROKE_SHARE).coerceIn(design.tau, design.tau * STROKE_SLOWEST)

        fun one(n: Pluck): Double = n.way * (0.4 + 0.6 * n.v) * tanh((t - n.t) / tau)

        return when {
            before != null && after != null ->
                one(before) + (one(after) - one(before)) * smooth((t - before.t) / (after.t - before.t))
            before != null -> one(before)
            after != null -> one(after)
            else -> -0.5
        }
    }

    /**
     * The player at [t]: the strings' light, the body with the beat, the instrument on the trunk, both hands. [hips]:
     * how the hips move as the player walks (the walk-in, see `walkInHips`); the arms hold the instrument as ever.
     */
    fun update(t: Double, hips: HipMotion = HipMotion.NONE, sits: Double = 0.0, wanders: Double = 0.0) {
        // NaN-guard: a share of no number is standing
        val seated = if (sits != sits) 0.0 else sits.coerceIn(0.0, 1.0)
        val upright = 1 - seated

        if (part.refresh()) {
            notes = fingered(strums = part.events, now = t)
        }

        val k = design

        var energy = 0.0
        // a string's light goes by how long its note is held (NoteLight): full at the pluck, falling at once toward a
        // glow over the note's length, and a quicker fall from where the note ends (the next one at the latest), as the
        // hand damps it
        // and it swings as its note rings, up to where its brightest note stops it; and rings on for a moment after
        // its last pluck's end (StringSwing.RINGS_ON), stopped where its brightest note stops it, else where that pluck was
        lit.fill(0.0)
        ringing.fill(0.0)
        stops.fill(0.0)
        plucked.fill(false)
        var i = notes.lastIndexAt(t)

        // back as far as any note is still lit or ringing: a long note's light outlasts the four seconds the look back once was
        while (i >= 0 && reach[i] > t) {
            val n = notes[i]
            val age = t - n.t
            val next = notes.getOrNull(i + 1)
            // held for its gate, and not past the next pluck, as a hand damps the string for it
            val held = min(n.g, if (next != null) next.t - n.t else 9.0)
            val level = NoteLight.level(age = age, held = held)

            if (age < NoteLight.WINDOW) {
                energy += n.v * exp(-age / 0.25)
            }

            for ((at, string) in n.strings.withIndex()) {
                val bright = n.v * level * GlowFlash.boost(age = age, share = glow)

                // (the look goes back in time: the first note met on a string is its last pluck)
                if (!plucked[string]) {
                    plucked[string] = true
                    ringing[string] = n.v * NoteLight.level(age = age, held = held, damp = StringSwing.RINGS_ON)
                    stops[string] = n.stops[at]
                }

                if (bright > lit[string]) {
                    lit[string] = bright
                    ringing[string] = max(ringing[string], n.v * level)
                    stops[string] = n.stops[at]
                }
            }

            i--
        }

        instrument.play(t = t, lit = lit, ringing = ringing, stops = stops, least = STRINGS_GLOW * glow)

        // how busy the player is, for the body: by the notes of the last and the next moments, never by a single
        // stroke (see busyAt); the strings' light and the eyes go by each note as ever (energy)
        val busy = notes.busyAt(t) { it.v }
        val lively = playing.lively(t)
        // (one who stays upright over the instrument bows less into it)
        val accent = playing.accent(t) * (0.5 + 0.5 * hunch)
        // what the member does with the hands, the body and the head while the part pauses (see [strummingGoal],
        // [frettingGoal]), and how far a slouch settles the body
        val idle = idles(t)
        val settle = idle.filter { it.skill is Slouch }.maxOfOrNull { it.share } ?: 0.0
        // tuning up: how far the head leans in to listen
        val tune = idle.filter { it.skill is TuneUp }.maxOfOrNull { it.share } ?: 0.0

        // the body: knees giving on the beat, the trunk leaning, the head going with the beat
        val beat = show.beatAt(t)
        // how much he is playing drives the body, less so for a steady player
        val live = 0.35 + 0.65 * busy
        val drive = live + (1 - live) * mover.traits.steady
        val nodded = mover.nod(beat = beat, lively = lively, fresh = playing.fresh(t)) * drive
        val nod = nods.at(t = t, value = nodded)
        // (of a sudden burst of sound the body takes only a little: on a slow song the burst is the player's own
        // stroke, and the body would jerk with the strumming hand)
        val body = nod + BURST_SHARE * mover.burst()
        val parts = mover.parts
        val headNod = headNods.at(t = t, value = nodded * parts.head)
        val sway = swaying.at(t = t, value = sin(PI * beat / 2) * drive * parts.sway)

        // one who stands and plays wanders a little about their place and turns a little (see [Wander]): the whole
        // figure goes, with the instrument and the hands, and the feet stay on the floor and step after it. The
        // root was put at its place for this frame before (the walk-in's `enter`), so this is on top of that
        // NaN-guard: a share of no number is standing still
        val roams = (if (wanders != wanders) 0.0 else wanders.coerceIn(0.0, 1.0)) * upright
        // (only while they play: one who pauses makes the step under way and stands, see [WanderClock])
        val roamBeat = wanderClock.at(beat = beat, busy = busy > WANDER_BUSY)
        val roam = wander.at(roamBeat)

        if (roams > 0) {
            val by = vec(roam.x, 0.0, roam.z).applyAxisAngle(Y_AXIS, rig.root.rotation.y).multiplyScalar(roams)

            rig.root.position.add(by)
            rig.root.rotation.y += roam.turn * roams
        }

        rig.reset()
        rig.update()
        // one who dances from leg to leg: the weight goes over one leg, then the other, two beats on each; it dwells
        // on a leg and crosses over quickly, the hips tilt with it, and the free leg comes up onto its toes
        val over = sin(PI * beat / 2)
        val weight = stepping.at(t = t, value = step * drive * over / (0.35 + 0.65 * abs(over)))

        // (one who sits does not go from leg to leg, and no knee gives: what is left is the trunk's)
        rig.moveHips(
            vec(
                (0.03 * sway + 0.065 * weight) * s * upright,
                -(0.04 + bounce * body * parts.knees + ACCENT_KNEES * accent) * rig.pelvis.y * upright,
                0.0,
            )
        )

        if (seated > 0) {
            // sitting cross-legged on the floor: the pelvis comes down to just above it and a little back, where
            // the weight of one who sits is
            rig.moveHips(vec(0.0, -(rig.pelvis.y - SIT_HIGH * rig.height) * seated, -SIT_BACK * s * seated))
        }

        if (step > 0) {
            rig.turn("hips", Z_AXIS, -0.06 * weight * upright)
            rig.turn("belly", Z_AXIS, 0.05 * weight * upright)
        }

        if (settle > 0) {
            // a slouch: the weight settles, down and over the leg on the strumming side, the hips tilting with it
            rig.moveHips(vec(-SETTLE_OVER * s * settle * mirror, -SETTLE_DOWN * rig.pelvis.y * settle, 0.0))
            rig.turn("hips", Z_AXIS, SETTLE_TILT * settle * mirror)
            rig.turn("belly", Z_AXIS, -SETTLE_TILT * settle * mirror)
        }

        walkHips(rig = rig, motion = hips)

        // now and then the player straightens up from the instrument: the back comes up (a little past upright, and
        // not forward of where a player who leans back already is), the chest opens, the head lifts and looks out
        val up = heldStraight
            ?: straighten?.at(t = t, roll = { index -> show.own(index, seed) })
            ?: 0.0
        val straight = min(lean, 0.0) - 0.05

        // (one who sits bends a little further over the instrument in the lap)
        // and with a lot to play they hunch over the instrument, now more, now less (the maintainer, 2026-12-31: "maybe the
        // guitar player should hunch over the guitar a little when playing a lot"), not while they are straightened up
        val hunched = hunch * smooth((lively - HUNCH_FROM) / (HUNCH_ALL - HUNCH_FROM)) *
            (0.7 + 0.3 * show.drift(t * HUNCH_PACE, seed + 31)) * (1 - up)
        val bend = (straight - lean) * up + 0.04 * body * parts.trunk + HUNCH_BELLY * hunched + ACCENT * accent
        val opens = -0.06 * up + HUNCH_CHEST * hunched
        val sways = -0.05 * sway

        rig.turn("belly", X_AXIS, lean + bend + SIT_BEND * seated)
        rig.turn("chest", X_AXIS, opens)
        rig.turn("chest", Z_AXIS, sways)
        // the chest turned a little toward the neck
        rig.turn("chest", Y_AXIS, 0.18 * mirror)

        if (settle > 0) {
            // and the shoulders drop: the chest sinks a little forward
            rig.turn("chest", X_AXIS, SETTLE_SINK * settle)
        }

        // where the member's skills ask the head to look (a glance at the camera every now and then): the head comes
        // up from the instrument and turns to each look as far as it is asked, each over the ones before it, and
        // goes back. Without a look the head is turned toward the neck. A stare (a still look) calms the head's nod
        // and its wander as far as it is taken, as the trumpet player's does
        var look = 0.0
        var calm = 0.0
        var yaw = 0.35 * mirror
        var pitch = 0.0

        for (asked in looks(t)) {
            val eye = rig.root.worldToLocal(asked.at.clone())
            val from = rig.height + 0.10 * s
            var toward = atan2(eye.x, eye.z)
            var share = asked.share

            // nobody looks at a camera behind their back: the head would have to turn right round. At one who stands
            // behind (another member) the look goes over the shoulder, and not at all at one straight behind
            share *= headReachOf(asked, toward, t)

            if (asked.behind) {
                // toward one of the band the head turns as far as a neck turns comfortably, no farther (as the eye
                // contact and the trumpet player's looks at the band do)
                toward = comfortableYaw(toward)
            } else {
                // any other only as far as a head turns (a look held a while out of sight, see `Look.atWhen`, never
                // turns it further; as the trumpet player's)
                toward = max(-Rig.MOST_YAW, min(Rig.MOST_YAW, toward))
            }

            yaw += (toward - 0.18 * mirror - yaw) * share     // the chest is turned 0.18 already
            pitch += (atan2(eye.y - from, hypot(eye.x, eye.z)) - pitch) * share
            look = max(look, share)

            if (asked.still) {
                calm = max(calm, share)
            }
        }

        val held = headNod * (1 - 0.7 * calm)

        rig.turn("neck", X_AXIS, (bang * 0.4 * held + HUNCH_NECK * hunched) * (1 - 0.7 * look))

        val down = bang * held + ACCENT_HEAD * accent * (1 - calm)

        // (a look goes where it is asked however the trunk is bent below it)
        val bowed = (HUNCH_BELLY + HUNCH_CHEST) * hunched + ACCENT * accent

        rig.turn("head", X_AXIS, (0.12 - 0.18 * up + down) * (1 - 0.8 * look) - pitch - bowed * look)

        // the wander fades out as the head takes a look and back in as it lets go, never switched at once (a switch
        // at half a look gave the head's way back a jolt)
        val still = max(0.8 * calm, smooth((look - 0.3) / 0.4))

        mover.apply(rig = rig, t = t, calm = still)

        rig.turn("head", Y_AXIS, yaw)

        val dip = headDipOf(idle)

        if (dip > 0) {
            // into the arm that wipes the brow, or with the tug at the cap
            rig.turn("head", X_AXIS, dip)
        }

        for (side in Side.entries) {
            val sign = side.sign
            val foot = rig.ankle.getValue(side).clone()

            foot.x += 0.07 * sign * s
            // (one who wanders lifts the free leg another height each time, see [Wander.spring])
            foot.y += 0.035 * s * max(0.0, -weight * sign) * upright * (1 - roams + roams * wander.spring(side = side, beat = beat))

            if (roams > 0) {
                // the foot stands where it stepped to, and steps on when its turn comes
                val stepped = wander.foot(side = side, beat = roamBeat, x = foot.x, z = foot.z)

                foot.x += (stepped.x - foot.x) * roams
                foot.z += (stepped.z - foot.z) * roams
                foot.y += stepped.lift * roams
            }

            if (seated > 0) {
                // the legs crossed close before the body: each ankle past the middle, one before the other, just
                // above the floor (the one of the fretting side before the other: a left-handed player sits as the
                // right-handed one's mirror); the knees lie out to the sides, a little up (the maintainer chose this seat of
                // five, 2026-11-24: "the lower legs need to be pulled closer to the body")
                val crossed = vec(-SIT_CROSS * sign * s, SIT_ANKLE * s, (SIT_REACH + (if (side == fretting) SIT_STAGGER else 0.0)) * s)

                foot.lerp(crossed, seated)
            }

            val knee = rig.dir(0.3 * sign + (SIT_KNEE_OUT - 0.3) * sign * seated, SIT_KNEE_UP * seated, 1.0 - (1.0 - SIT_KNEE_FORE) * seated)

            rig.foot(side, rig.root.localToWorld(foot), knee)

            if (seated > 0) {
                // the foot of one who sits lies on its side, the toes on past the other shin: not held as for standing
                val name = "toe$side"
                val laid = rig.dir(-0.9 * sign, -0.15, 0.4)

                rig.update()
                rig.point(name, rig.axisOf(name).lerp(laid, seated))
            }
        }

        // the instrument hangs from the trunk: before the hip on the strumming side, its neck up and toward the
        // fretting hand
        val waist = rig.bone("chest").getWorldPosition(vec())
        // (in the lap of one who sits it lies flatter: the neck points less far up; the maintainer, 2026-11-23:
        // "they need to be held at a more natural angle... flatter angle")
        val lapTilt = when (lap) {
            Lap.OnThigh -> SIT_TILT
            Lap.Between -> SIT_TILT_BETWEEN
        }
        // and it rests against the trunk, so it goes along with it, turning where it rests (on the thigh at its waist,
        // between the legs about its middle): the neck rocks with the chest's sway, the body leans with the bend of the
        // back (the maintainer, 2026-12-30: "the guitars have to follow their upper body movements slightly"). What the
        // trunk was turned by above, without where it rests
        val trunkRoll = sways + mover.chestRoll(t = t, calm = still)
        val trunkLean = bend + opens + SETTLE_SINK * settle + mover.chestLean(t = t, calm = still)
        val follows = SIT_FOLLOWS * seated
        val tilt = k.tilt + (lapTilt - k.tilt) * seated + trunkRoll * mirror * follows
        val axisX = rig.dir(cos(tilt) * mirror, sin(tilt), 0.16).normalize()
        val face = rig.dir(0.0, 0.22 - trunkLean * follows, 1.0)
        val axisZ = face.addScaledVector(axisX, -face.dot(axisX)).normalize()
        val axisY = vec().crossVectors(axisZ, axisX)
        val at = waist.clone()
            .addScaledVector(rig.dir(mirror, 0.0, 0.0), -0.13 * s)
            .addScaledVector(rig.dir(0.0, 1.0, 0.0), k.hang * s)
            .addScaledVector(rig.dir(0.0, 0.0, 1.0), ahead * s)

        if (seated > 0) {
            when (lap) {
                // on the thigh of the strumming side, where the body is narrowest: the waist of its lower edge sits
                // on the leg (the maintainer, 2026-11-23: "the indentation at the bottom of the guitar has to rest on
                // the leg"). The waist: of the lower edge's points about the body's middle the one nearest the
                // strings (the outline in the instrument's own measure; a left-handed instrument is mirrored across
                // its neck)
                Lap.OnThigh -> {
                    val lower = outline.points.filter { (along, across) ->
                        across * mirror < 0 && abs(along) < SIT_WAIST_WITHIN * k.bodyHalfLength
                    }
                    val waist = lower.maxByOrNull { (_, across) -> across * mirror }

                    if (waist != null) {
                        // the thigh as the figure holds it now: a point along it from the hip toward the knee, and
                        // above its middle line by about half its thickness (each figure's own leg, however it sits:
                        // the maintainer, 2026-11-24, of Klaue's: "it still cuts through the leg too much")
                        rig.update()

                        val thigh = rig.at("knee$strumming").lerp(rig.at("ankle$strumming"), SIT_THIGH_ALONG)

                        thigh.y += SIT_THIGH_OVER * s
                        // (and a little before the body, so the instrument does not stand in the trunk: the
                        // maintainer, 2026-11-24: "a little further away from their upper body... just a little")
                        thigh.addScaledVector(rig.dir(0.0, 0.0, 1.0), SIT_THIGH_BEFORE * s)

                        val rested = thigh
                            .addScaledVector(axisX, -waist.first * s)
                            .addScaledVector(axisY, -waist.second * mirror * s)

                        at.lerp(rested, seated)
                    }
                }

                // between the legs: the body stands in the lap before the trunk, on its lowest point
                Lap.Between -> {
                    val lowest = outline.points.minOf { (along, across) -> axisX.y * along * s - abs(axisY.y * across * s) }
                    val rested = rig.root.localToWorld(vec(-SIT_LAP_OUT * mirror * s, SIT_LAP_HIGH * rig.height, SIT_LAP_FORE * s))

                    rested.y -= lowest
                    at.lerp(rested, seated)
                }
            }

            // in the lap of one who sits the instrument may lie on the legs and sink into them, but it never goes
            // into the floor (the maintainer, 2026-11-23: "they can touch the legs and even sink into them ... but
            // they must not enter the floor"): it is lifted by as much as its body's lowest point would lie below
            // a level a little over the floor (SIT_CLEAR). The body's outline in the instrument's own measure, either way up (a left-handed one is
            // mirrored across its neck), and half its depth
            val floor = rig.root.getWorldPosition(vec()).y + SIT_CLEAR * s
            var lowest = Double.POSITIVE_INFINITY

            for ((along, across) in outline.points) {
                val reach = axisX.y * along * s - abs(axisY.y * across * s) - abs(axisZ.y) * SIT_BODY_DEEP * s

                lowest = min(lowest, at.y + reach)
            }

            if (lowest < floor) {
                at.y += (floor - lowest) * seated
            }
        }

        instrument.group.position.copy(at)
        instrument.group.quaternion.setFromRotationMatrix(mat4().makeBasis(axisX, axisY, axisZ))
        // across the strings toward the lowest one, up as it is played: for a left-handed player the instrument is
        // mirrored across its neck (see [StrungInstrument]), its y the other way
        axisY.multiplyScalar(mirror)

        fun place(x: Double, y: Double, z: Double): Vector3 =
            at.clone().addScaledVector(axisX, x).addScaledVector(axisY, y).addScaledVector(axisZ, z)

        if (tune > 0) {
            // tuning up: the head leans in toward the head of the neck, and tilts as if listening
            rig.faceTo(place(nut + PEG * s, 0.0, 0.0), TUNE_LOOK * tune)
            rig.turn("head", Z_AXIS, TUNE_TILT * tune * mirror)
        }

        // the fretting hand: on the neck as its fingers play the part (see [FrettingHand]: one finger per fret, each
        // pressing its string while its note is held), the arm reaching for its wrist; the elbow goes partly where
        // the forearm runs on into the hand, so the wrist is not bent sharply
        instrument.group.updateWorldMatrix(updateParents = true, updateChildren = false)

        val fingered = frettingHand.at(t)
        val wristFret = neckToWorld(fingered.wrist)
        val fretAlong = neckDirToWorld(fingered.basis.y)
        val fretPalm = neckDirToWorld(fingered.basis.z)
        val inLine = wristFret.clone().addScaledVector(fretAlong, -forearm).sub(rig.at("elbow$fretting")).normalize()
        val fretPole = rig.dir(0.4 * mirror, -1.0, -0.3).lerp(inLine, IN_LINE)

        // now and then, with a lot to play, a look at that hand: only as far as no other look has the head
        val glance = (fretGlance?.timing?.inUse(t = t, roll = fretGlance.own { index -> show.own(index, seed) }) ?: 0.0) *
            smooth((lively - GLANCE_FROM) / 0.2) * (1 - look) * (1 - up)

        if (glance > 0) {
            // (where the hand is over a moment, not at each instant: the head does not whip along as it shifts)
            var wrist = Vec3(x = 0.0, y = 0.0, z = 0.0)

            for (i in -2..2) {
                wrist += frettingHand.wristWhen(t + i * GLANCE_STEP) * ((3 - abs(i)) / 9.0)
            }

            rig.faceTo(target = neckToWorld(wrist), w = GLANCE * glance)
        }

        // the idle skills that take the fretting hand off the neck, each with how far
        val fretGoals = if (idle.isEmpty()) {
            emptyList()
        } else {
            val peg = place(nut + PEG * s, -0.04 * s, 0.0)

            idle.mapNotNull { used -> frettingGoal(used = used, peg = peg)?.let { goal -> goal to used.share } }
        }

        if (fretGoals.isEmpty()) {
            rig.hand(side = fretting, target = wristFret, pole = fretPole)
            aim(fretting, fretAlong, 0.75)
        } else {
            // the fretting hand leaves the neck for what the idle skills ask, each over the ones after it on the sheet
            val wrist = wristFret.clone()
            val pole = fretPole.clone()
            val points = fretAlong.clone()

            for ((goal, w) in fretGoals.asReversed()) {
                goal.blend(wrist = wrist, pole = pole, w = w)
                points.lerp(goal.points, w).normalize()
            }

            rig.hand(fretting, wrist, pole)
            aim(fretting, points, 0.75)
        }

        hands.want(
            side = fretting,
            wish = FigureHands.Wish(
                wrist = wristFret,
                along = fretAlong,
                palm = fretPalm,
                pose = fingered.pose,
                share = 1 - (fretGoals.maxOfOrNull { it.second } ?: 0.0),
            ),
        )

        val pickPlace = pickAt(t)

        // the strumming hand: over the strings between the bridge and the neck, through them on every note
        var strum = strumAt(t)

        if (tune > 0) {
            // tuning up: the strumming hand plucks a string softly now and then
            strum += pluckOf(idle)
        }

        // the strumming hand holds a pick between the thumb and the index (see [PICK]): the hand hangs across the
        // strings, the fingers down toward the highest string and a little toward the neck, the palm toward the
        // instrument's face, and the pick (at the thumb's tip) at the strings. A guitarist strums from the
        // wrist: the arm takes the pick only part of the way ([StringDesign.arm]), the hand turns for the rest
        val onStrings = place(x = bridge + 0.13 * s, y = pickPlace.pick - strum * k.swing * pickPlace.wide * s, z = PICK_AT * s)
        val byArm = place(x = bridge + 0.13 * s, y = pickPlace.pick - strum * k.swing * pickPlace.wide * k.arm * s, z = PICK_AT * s)
        val strumAlong = axisX.clone().multiplyScalar(PICK_TOWARD_NECK).addScaledVector(axisY, -1.0).normalize()
        val strumPalm = axisZ.clone().multiplyScalar(-1.0)
        val strumThumb = vec().crossVectors(strumAlong, strumPalm)
        val wristStrum = byArm.clone()
            .addScaledVector(strumThumb, -pickInHand.x)
            .addScaledVector(strumAlong, -pickInHand.y)
            .addScaledVector(strumPalm, -pickInHand.z)
        val turn = quat().setFromUnitVectors(
            byArm.clone().sub(wristStrum).normalize(),
            onStrings.clone().sub(wristStrum).normalize(),
        )

        strumAlong.applyQuaternion(turn)
        strumPalm.applyQuaternion(turn)

        idleHand = null
        hands.want(
            side = strumming,
            wish = FigureHands.Wish(
                wrist = wristStrum,
                along = strumAlong,
                palm = strumPalm,
                pose = PICK,
                share = 1 - (idle.filter { strummingGoal(it) != null }.maxOfOrNull { it.share } ?: 0.0),
            ),
        )

        if (idle.isEmpty()) {
            rig.hand(strumming, wristStrum, rig.dir(-0.9 * mirror, -0.1, -0.7))
            aim(strumming, strumAlong, 0.80)
        } else {
            // the strumming hand leaves the strings for what the idle skills ask (see [placeIdleHand]); where one of
            // them is at the head, the hand is placed again once the head is held at last (see [afterPose])
            val hand = IdleHand(
                idle = idle,
                wrist = wristStrum,
                points = strumAlong.clone(),
                pole = rig.dir(-0.9 * mirror, -0.1, -0.7),
                arm = arm.map { name -> rig.bone(name).quaternion.clone() },
            )

            placeIdleHand(hand)

            if (idle.any { atHead(it.skill) }) {
                idleHand = hand
            }
        }

        rig.eyes?.let { eyes ->
            eyes.emissiveIntensity = 2 + 13 * min(1.6, energy)
        }
    }

    /**
     * Places the strumming hand again where an idle skill at the head is in use this frame, from the head as it is
     * held at last (eye contact turns it after the poses): call it once everything that turns a head has done so. The
     * arm is put back as it was before the hand was first placed, and placed anew, so the hand is where one placing
     * from this head would put it. Nothing where no idle skill at the head is in use.
     */
    fun afterPose() {
        val hand = idleHand ?: return

        for ((name, turn) in arm.zip(hand.arm)) {
            rig.bone(name).quaternion.copy(turn)
        }

        rig.update()
        placeIdleHand(hand)
    }

    /**
     * The strumming hand where the idle skills of [hand] ask, each over the ones after it on the sheet: the first in
     * rank has the hand where it is all there. A goal at the head is taken from the head as it is posed now.
     */
    private fun placeIdleHand(hand: IdleHand) {
        val wrist = hand.wrist.clone()
        val points = hand.points.clone()
        val pole = hand.pole.clone()

        for (used in hand.idle.asReversed()) {
            val goal = strummingGoal(used) ?: continue
            val w = used.share

            goal.blend(wrist = wrist, pole = pole, w = w)
            points.lerp(goal.points, w).normalize()
        }

        rig.hand(strumming, wrist, pole)
        aim(strumming, points, 0.80)
    }

    /**
     * A hand of [side] points toward [toward] (a world direction), but a wrist only bends so far: never more than
     * [most] radians off the line of its forearm (bent further it looked broken, the maintainer, 2026-11-16).
     */
    private fun aim(side: Side, toward: Vector3, most: Double) {
        val hand = rig.bone("hand$side").getWorldPosition(vec())
        val forearm = hand.sub(rig.bone("wrist$side").getWorldPosition(vec())).normalize()
        val want = toward.clone().normalize()
        val angle = forearm.angleTo(want)

        if (angle > most) {
            val axis = vec().crossVectors(forearm, want).normalize()

            want.copy(forearm).applyAxisAngle(axis, most)
        }

        rig.point("hand$side", want)
    }

    /**
     * Where the strumming hand goes for the idle skill [used], at the time of its use: at the head (as the head is
     * posed now) for a scratch, a tug at the cap and a wipe of the brow; before the strings for a slouch. Null for a
     * skill that leaves the strumming hand where it is (or that a string player does not show).
     */
    private fun strummingGoal(used: IdleInUse): HandGoal? {
        return when (val skill = used.skill) {
            is HeadScratch -> scratchHand(rig = rig, side = strumming, since = used.since)

            is CapTug -> capHand(rig = rig, side = strumming, since = used.since, rise = skill.timing.rise)

            is BrowWipe -> browHand(rig = rig, side = strumming, since = used.since, rise = skill.timing.rise)

            is Slouch -> {
                // the hand off the strings, hanging limp before the body of the instrument
                val wrist = instrument.group.position.clone()
                    .addScaledVector(rig.dir(-mirror, 0.0, 0.0), SLOUCH_ASIDE * s)
                    .addScaledVector(rig.dir(0.0, 1.0, 0.0), SLOUCH_UP * s)
                    .addScaledVector(rig.dir(0.0, 0.0, 1.0), SLOUCH_AHEAD * s)

                HandGoal(
                    wrist = wrist,
                    points = rig.dir(0.0, -1.0, 0.25),
                    pole = rig.dir(-0.9 * mirror, -0.3, -0.5),
                    round = vec(),
                    drop = vec(),
                )
            }

            is ShakeOut, is TuneUp, is NeckStretch, is StickTwirl, is NeckScratch -> null
        }
    }

    /**
     * Where the fretting hand goes for the idle skill [used], at the time of its use: hanging out beside the neck and
     * shaken loosely for a shake out; at a tuning peg ([peg], in the world) for tuning. Null for a skill that leaves
     * the fretting hand on the neck (or that a string player does not show).
     */
    private fun frettingGoal(used: IdleInUse, peg: Vector3): HandGoal? {
        return when (used.skill) {
            is ShakeOut -> {
                // the hand hangs out beside the neck, below it, and shakes loosely from the wrist
                val shake = sin(2 * PI * SHAKE_RATE * used.since)
                val wrist = rig.at("elbow$fretting")
                    .addScaledVector(rig.dir(mirror, 0.0, 0.0), (SHAKE_OUT + SHAKE_WRIST * shake) * s)
                    .addScaledVector(rig.dir(0.0, 1.0, 0.0), -SHAKE_DOWN * s)
                    .addScaledVector(rig.dir(0.0, 0.0, 1.0), SHAKE_AHEAD * s)

                HandGoal(
                    wrist = wrist,
                    points = rig.dir(mirror * SHAKE_FLOP * sin(2 * PI * SHAKE_RATE * used.since + 1.0), -1.0, 0.2),
                    pole = rig.dir(0.8 * mirror, -0.5, -0.4),
                    round = rig.dir(0.3 * mirror, 0.0, 1.0).multiplyScalar(0.06 * s),
                    drop = vec(),
                )
            }

            is TuneUp -> {
                // the hand under the head of the neck, the fingers at a peg, turning it a little to and fro (across the
                // strings toward the lowest, and the turn, mirrored with the instrument)
                val along = vec(1.0, 0.0, 0.0).applyQuaternion(instrument.group.quaternion)
                val across = vec(0.0, 1.0, 0.0).applyQuaternion(instrument.group.quaternion).multiplyScalar(mirror)
                val wrist = peg.clone().addScaledVector(across, -0.07 * s).addScaledVector(along, -0.03 * s)
                val points = peg.clone().sub(wrist).applyAxisAngle(along, mirror * TURN * sin(2 * PI * TURN_RATE * used.since))

                HandGoal(
                    wrist = wrist,
                    points = points,
                    pole = rig.dir(0.7 * mirror, -1.0, -0.2),
                    round = rig.dir(0.0, 0.3, 1.0).multiplyScalar(0.06 * s),
                    drop = vec(),
                )
            }

            is HeadScratch, is Slouch, is CapTug, is BrowWipe, is NeckStretch, is StickTwirl, is NeckScratch -> null
        }
    }

    /**
     * A place in the neck's frame ([Neck]: the figure's measure, taken as metres) in the world, as the instrument is
     * held now: the neck's x runs from the nut toward the body, its y across toward the highest string (the lower
     * one as it is played), its z out of the fretboard.
     */
    private fun neckToWorld(p: Vec3): Vector3 =
        instrument.group.localToWorld(vec(nut - p.x * s, -p.y * s, instrument.board + p.z * s))

    /** A direction in the neck's frame (see [neckToWorld]) in the world, one long (a left-handed instrument's mirrored). */
    private fun neckDirToWorld(d: Vec3): Vector3 = vec(-d.x, -d.y, d.z).transformDirection(instrument.group.matrixWorld)

    /** Whether the idle [skill] takes the strumming hand to the head: placed again from the head held at last. */
    private fun atHead(skill: IdleSkill): Boolean = skill is HeadScratch || skill is CapTug || skill is BrowWipe

    /** How far the head dips at the time of the idle skills [idle] (radians): into a wipe of the brow, with a tug at the cap. */
    private fun headDipOf(idle: List<IdleInUse>): Double {
        var dip = 0.0

        for (used in idle) {
            val skill = used.skill

            if (skill is BrowWipe) {
                dip = max(dip, BROW_DIP * used.share)
            }

            if (skill is CapTug) {
                dip = max(dip, CAP_DIP * used.share * capTugAt(since = used.since, rise = skill.timing.rise))
            }
        }

        return dip
    }

    /** The soft plucks while tuning (see [TuneUp]): where the strumming hand is across the strings, as by [strumAt]. */
    private fun pluckOf(idle: List<IdleInUse>): Double {
        var pluck = 0.0

        for (used in idle) {
            if (used.skill is TuneUp) {
                for (at in PLUCKS) {
                    val d = (used.since - at) / PLUCK_TIME

                    pluck += PLUCK * used.share * exp(-d * d)
                }
            }
        }

        return pluck
    }

    private companion object {
        /** The strumming hand's pose: a pick between the thumb and the index (see [HandPreset.Pick]). */
        val PICK: HandPose = HandPreset.Pick.shape.pose()

        /**
         * The pick: how high over the instrument's middle it strikes (the strings lie at [StrungInstrument.stringsAt]:
         * the pick is the thumb's tip's thickness over them), and how far the strumming hand's fingers point toward
         * the neck as they hang down across the strings (against 1 down).
         */
        const val PICK_AT = 0.035
        const val PICK_TOWARD_NECK = 0.35

        /** How brightly a string that is not played glows where the stage has gone dark for the glow, of a played one's light. */
        const val STRINGS_GLOW = 0.12

        /** How busy a player is at least (see `busyAt`) to wander about their place: below it they stand. */
        const val WANDER_BUSY = 0.05

        /**
         * How wide the strumming hand goes through the strings, as a share of the design's swing: over several strings,
         * and on one (KLANG-00499: 1 over several was a little too much by eye).
         */
        const val WIDE_STRUMMED = 0.8
        const val WIDE_PICKED = 0.36

        /**
         * How long a stroke takes: its time constant as a share of the gap between its two notes (at 0.3 the hand is
         * at 93 percent of its side halfway, about a pendulum's swing), and the slowest it gets, in the design's own
         * strokes (see [StringDesign.tau]).
         */
        const val STROKE_SHARE = 0.3
        const val STROKE_SLOWEST = 3.5

        /** How far the fretting arm's elbow goes to where the forearm runs on into the hand (0 not at all, 1 all the way). */
        const val IN_LINE = 0.5

        /** How much of a sudden burst of sound goes into the body (the trunk and the knees), 0 to 1. */
        const val BURST_SHARE = 0.25

        /** How far the trunk and the head go down where a passage begins (radians), and the hips (a share of their height). */
        const val ACCENT = 0.17
        const val ACCENT_HEAD = 0.18
        const val ACCENT_KNEES = 0.036

        /**
         * Hunching over the instrument: how lively the playing is where it begins and where it is all there (see [Playing.lively]),
         * how far the belly, the chest and the neck bend (radians), and how fast it goes up and down in between.
         */
        const val HUNCH_FROM = 0.5
        const val HUNCH_ALL = 0.8
        const val HUNCH_BELLY = 0.05
        const val HUNCH_CHEST = 0.10
        const val HUNCH_NECK = 0.06
        const val HUNCH_PACE = 0.12

        /** The look at the fretting hand: from how lively a playing on, and how far the head goes there. */
        const val GLANCE_FROM = 0.2
        const val GLANCE = 0.65

        /** The hand's way is evened out over two of these steps either side, in seconds. */
        const val GLANCE_STEP = 0.15

        /**
         * Sitting cross-legged on the floor (KLANG-00481; the maintainer, 2026-11-23: "ok cross-legged"), in the
         * figure's sizes: how high the pelvis is over the floor (a share of the figure's height) and how far back it
         * goes; how far the trunk bends over the instrument (radians); where the ankles lie (how far past the middle
         * each one crosses, how high, how far before the body, and how much further the left one); and where the
         * knees point (out to the side, up a little, and forward).
         */
        const val SIT_HIGH = 0.115
        const val SIT_BACK = 0.06
        const val SIT_BEND = 0.10
        const val SIT_CROSS = 0.12
        const val SIT_ANKLE = 0.09
        const val SIT_REACH = 0.27
        const val SIT_STAGGER = 0.10
        const val SIT_KNEE_OUT = 1.0
        const val SIT_KNEE_UP = 0.12
        const val SIT_KNEE_FORE = 0.30

        /**
         * Where an instrument in the lap rests: on the thigh of the strumming side as the figure holds it, this share
         * of the way from the hip to the knee, and this far above the thigh's middle line (in the figure's size:
         * about half the thigh's thickness) and this far before it, away from the trunk; and how far from the body's middle along the neck the instrument's
         * waist is looked for (a share of the body's half length).
         */
        const val SIT_THIGH_ALONG = 0.45
        const val SIT_THIGH_OVER = 0.115
        const val SIT_THIGH_BEFORE = 0.06
        const val SIT_WAIST_WITHIN = 0.4

        /** How much of the trunk's sway and bend an instrument in the lap goes along with, 0 to 1. */
        const val SIT_FOLLOWS = 0.7

        /** How far up the neck of an instrument in the lap points, in radians (standing it is the design's own tilt). */
        const val SIT_TILT = 0.16

        /**
         * An instrument held between the legs ([Lap.Between]): how far up its neck points (radians), and where its
         * body stands in the lap: so far to the strumming side of the body's middle (less than nothing: a little
         * to the fretting side, where it leans on that leg; the maintainer, 2026-11-23: "a bit more in the center ...
         * and rest on their left leg slightly"), its lowest point so high over
         * the floor (a share of the figure's height), so far before the body.
         */
        const val SIT_TILT_BETWEEN = 0.62
        const val SIT_LAP_OUT = -0.05
        const val SIT_LAP_HIGH = 0.075
        const val SIT_LAP_FORE = 0.20

        /**
         * How far over the floor the instrument's body stays in the lap of one who sits (about half a thigh: it lies
         * on the legs and sinks into them a little, not through them; at 0.012 it went "a little too much through the
         * legs", the maintainer, 2026-11-23), and half the body's depth.
         */
        const val SIT_CLEAR = 0.075
        const val SIT_BODY_DEEP = 0.03

        /**
         * A slouch: how far the hips go over the leg on the strumming side and down (a share of their height), how
         * far they tilt, how far the chest sinks.
         */
        const val SETTLE_OVER = 0.03
        const val SETTLE_DOWN = 0.02
        const val SETTLE_TILT = 0.04
        const val SETTLE_SINK = 0.06

        /**
         * A slouch: where the hanging hand's wrist is, from the instrument's middle: to the strumming side, up and
         * ahead.
         */
        const val SLOUCH_ASIDE = 0.10
        const val SLOUCH_UP = 0.10
        const val SLOUCH_AHEAD = 0.10

        /** Tuning up: the peg, so far past the nut; how far the head turns to it and tilts; the peg turned so far, so often. */
        const val PEG = 0.10
        const val TUNE_LOOK = 0.5
        const val TUNE_TILT = 0.12
        const val TURN = 0.35
        const val TURN_RATE = 0.8

        /** Tuning up: the soft plucks, so many seconds into the use, each so long, so far across the strings. */
        val PLUCKS = listOf(1.6, 2.9)
        const val PLUCK_TIME = 0.12
        const val PLUCK = 0.5

        /**
         * The fretting hand shaken out: where it hangs, from the shoulder, so far out, down and ahead; how far the
         * wrist goes and the hand flops with each shake, and how many shakes a second.
         */
        const val SHAKE_OUT = 0.10
        const val SHAKE_DOWN = 0.40
        const val SHAKE_AHEAD = 0.20
        const val SHAKE_WRIST = 0.012
        const val SHAKE_FLOP = 0.6
        const val SHAKE_RATE = 5.0

        /** How far the head dips into a wipe of the brow, and with a tug at the cap (radians). */
        const val BROW_DIP = 0.12
        const val CAP_DIP = 0.08
    }
}
