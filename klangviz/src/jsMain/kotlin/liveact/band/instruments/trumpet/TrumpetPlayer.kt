/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.trumpet

import io.peekandpoke.klang.viz.liveact.COMFORTABLE_YAW
import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.X_AXIS
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.Z_AXIS
import io.peekandpoke.klang.viz.liveact.around
import io.peekandpoke.klang.viz.liveact.band.Place
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.band.figure.FigureHands
import io.peekandpoke.klang.viz.liveact.band.figure.Gait
import io.peekandpoke.klang.viz.liveact.band.figure.HipMotion
import io.peekandpoke.klang.viz.liveact.band.figure.Mover
import io.peekandpoke.klang.viz.liveact.band.figure.Playing
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.figure.Traits
import io.peekandpoke.klang.viz.liveact.band.figure.WalkKind
import io.peekandpoke.klang.viz.liveact.band.figure.blend
import io.peekandpoke.klang.viz.liveact.band.figure.capture
import io.peekandpoke.klang.viz.liveact.band.figure.strollHips
import io.peekandpoke.klang.viz.liveact.band.figure.walkHips
import io.peekandpoke.klang.viz.liveact.band.figure.asVec3
import io.peekandpoke.klang.viz.liveact.band.figure.asVector3
import io.peekandpoke.klang.viz.liveact.band.hand.Basis
import io.peekandpoke.klang.viz.liveact.band.hand.Digit
import io.peekandpoke.klang.viz.liveact.band.hand.HandJoint
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.hand.HeldLine
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.hand.gripBasis
import io.peekandpoke.klang.viz.liveact.band.hand.heldLine
import io.peekandpoke.klang.viz.liveact.band.hand.reach
import io.peekandpoke.klang.viz.liveact.band.hand.towards
import io.peekandpoke.klang.viz.liveact.band.instruments.GlowFlash
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.transposedTimes
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.CASINGS_X
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.CASINGS_Y
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.FINGERS_UP
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.MIDDLE_TIP
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.OPEN
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.RELAXED
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.ROUND
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.ROUND_LINE
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.ROUND_LINE_LEFT
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.TIP_ROUND
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.VALVES
import io.peekandpoke.klang.viz.liveact.band.instruments.trumpet.TrumpetHands.VALVE_FINGERS
import io.peekandpoke.klang.viz.liveact.band.skills.Look
import io.peekandpoke.klang.viz.liveact.comfortableYaw
import io.peekandpoke.klang.viz.liveact.headReach
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.measures.HOME
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.smooth
import io.peekandpoke.klang.viz.liveact.song.Note
import io.peekandpoke.klang.viz.liveact.song.Part
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.Quaternion
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.crossVectors
import io.peekandpoke.klang.workshop.threejs.dot
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.getWorldPosition
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.klang.workshop.threejs.lerp
import io.peekandpoke.klang.workshop.threejs.quaternion
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// The trumpet player, who plays a tune of held notes (which of a song's parts that is, the cast says): raises the
// trumpet to the lips before a phrase, fingers the valves on every note, points the bell higher for a high note and
// lets it sink between phrases. The bell lights up at each note and fades. All places are in the figure's own measures.

/** How far from the middle line each foot is set when she walks, in her own measure. */
private const val NARROW = 0.045

/**
 * How far her trunk goes forward where she begins to play more (radians, see [Playing.accent]), and her hips down (a share of
 * their height).
 */
private const val ACCENT = 0.08
private const val ACCENT_KNEES = 0.022

/** The hands with fingers on the trumpet (KLANG-00495): the poses and the places they go by. */
internal object TrumpetHands {
    /** The right hand on the valves (see [HandPreset.Valves]); each fingertip then reaches for its cap. */
    val VALVES: HandPose = HandPreset.Valves.shape.pose()

    /** The fingers on the three valves, from the first. */
    val VALVE_FINGERS: List<Digit> = listOf(Digit.Index, Digit.Middle, Digit.Ring)

    /** A hand round the valves' casings (see [HandPreset.Stick]), and the line its fingers leave for them. */
    val ROUND: HandPose = HandPreset.Stick.shape.pose()
    private val UNIT = HandSkeleton(length = 1.0)
    val ROUND_LINE: HeldLine = UNIT.heldLine(pose = ROUND, side = Side.R) ?: error("No line round the casings")
    val ROUND_LINE_LEFT: HeldLine = UNIT.heldLine(pose = ROUND, side = Side.L) ?: error("No line round the casings")

    /** The middle fingertip of the valves' hand, in its wrist's frame of a hand 1 long. */
    val MIDDLE_TIP: Vec3 = UNIT.forward(pose = VALVES, side = Side.R)[HandJoint.MiddleTip].position

    /** The other hand's poses: at rest, and open (raised high). */
    val RELAXED: HandPose = HandPreset.Relaxed.shape.pose()
    val OPEN: HandPose = HandPreset.Open.shape.pose()

    /**
     * How far up the way from the wrist to the middle fingertip goes, for one across (from the right): the wrist a
     * little below the caps, beside the casings, the fingers arching up and over onto them.
     */
    const val FINGERS_UP = 0.3

    /** How far above a cap's top a fingertip's middle is (its roundness), in the figure's measure. */
    const val TIP_ROUND = 0.006

    /** Where the middle valve's casing is held, in the trumpet's space (the figure's measure). */
    const val CASINGS_X = 0.192
    const val CASINGS_Y = -0.02
}

/**
 * The arm she holds out for the camera to land on her hand (see `Falcon`): which way from her shoulder (to her left,
 * up, ahead: the figure's space), how far of her arm's length (not quite straight: the elbow hangs), and how far the
 * hand opens. More ahead and a little higher than at first (0.78, 0.02, 0.62; the maintainer, 2026-11-29).
 */
private const val GLOVE_SIDE = 0.50
private const val GLOVE_UP = 0.22
private const val GLOVE_AHEAD = 0.84
private const val GLOVE_REACH = 0.82
private const val GLOVE_OPEN = 0.6

/**
 * The raised arm before a phrase: it starts to go up [FROM] s before the first note, takes [RISE] s to get there,
 * and is down again [UNTIL] s before the note, coming down over [FALL] s.
 */
private object Raise {
    const val FROM = 4.2
    const val RISE = 0.8
    const val UNTIL = 1.1
    const val FALL = 0.8
}

/**
 * The frontwoman with her trumpet. [part]: her notes, sorted by time, as far as the song is known; the beat for the nod is the [show]'s.
 * [traits] and [seed] make her [Mover] (the prototype's fallback seed is 3; the band gives her her own). [looks]:
 * where her skills ask the head to look at a time (see `lookAt`, the last in rank first; none unless given): the
 * head turns to each as far as it is asked, each over the ones before it, only as far as she is free to look (never
 * with the trumpet at her lips, see [freeToLook]) and, but for a look at one behind her, as far as the place is in
 * sight. [camera]: where the camera is (a live vector the show keeps, as her skills' looks at it have it; where it
 * is not given, where the total stands): on a stroll to it she stares at it (see [StrollHome.stareAt]), over all her
 * other looks. [gait]: how she walks, how much her hips move (see [Gait]; as her stroll had them before there were
 * gaits unless given), on each kind of walk as much as its modifier says (see [StrollHome.hipsAt]). [others]: where
 * the others stand in the stage plot: she visits them on some strolls, as [visits] has it (the plot's arrangement;
 * see [StrollRoute]). [hands]: the figure's hands with fingers (KLANG-00495): playing, the right one's index, middle
 * and ring fingertips on the three valves, pressing as they go down, the left one round the valves' casings; between
 * phrases the right one round the casings, the trumpet hanging from it, and the left one open while she raises that
 * arm.
 */
class TrumpetPlayer(
    private val show: Show,
    val rig: Rig,
    private val hands: FigureHands,
    private val part: Part<Note>,
    traits: Traits,
    seed: Double = 3.0,
    private val looks: (Double) -> List<Look> = { emptyList() },
    private val camera: Vector3 = HOME.pos.clone(),
    private val gait: Gait = Gait(hips = 1.0),
    others: Map<Player, Place>,
    visits: StrollRoute.Visits,
    /**
     * Her place in the song. At a change of song she is made while her figure is somewhere else and held some other
     * way: what she takes from it (where she stands to play, how her head rests, how high her chin is) is taken at
     * this place, standing at rest.
     */
    place: Place,
) {

    /** How far the stage has gone dark for the glow, 0 to 1 (`WorldLook.Glow`): each hit flashes then ([GlowFlash]). */
    var glow: Double = 0.0
        set(value) {
            // NaN-guard: a share of no number is no glow
            field = if (value != value) 0.0 else value.coerceIn(0.0, 1.0)
        }

    /**
     * Where she is and how she walks: [at] her place on the stage, [turn] which way she faces, [speed] how fast she
     * goes, [going] 0 standing to 1 walking, [hips] the kind of walk's modifier on her hips (see [WalkKind]). Put
     * from outside by her walk-in, or her own (her place, her strolls).
     */
    class Walk(val at: Vector3, val turn: Double, val speed: Double, val going: Double = 0.0, val hips: Double = WalkKind.Stroll.hips)

    /**
     * What sounds at a moment: the [note] (null without any), whether it [sounding] (fading shortly after it ends),
     * how [high] it is (0 her lowest to 1 her highest), and how hard it is blown ([blow]).
     */
    class Sound(val note: Note?, val sounding: Double, val high: Double, val blow: Double)

    private val mover = Mover(show = show, seed = seed, traits = traits)

    /** Her strolls (see [Stroller]): her route, at its own pace, and the strolls as last planned. */
    private val stroller: Stroller
    private val bpm: Double = show.bpm

    /** The beats that lie before her song began, on the show's clock at her song's tempo: her beat counts from there. */
    private val beatsBefore: Double = show.songStart * bpm / 60

    /** When her song began, on the show's clock. */
    private val songFrom: Double = show.songStart
    private val s: Double = rig.s

    /**
     * The last plan (see [planTrumpet]): where the song has forgotten its past, the next one goes on from until when
     * she played and from her last note of it.
     */
    private var planned: TrumpetPlan = TrumpetPlan()

    /** How much she plays, for the body (see [Playing]), made anew with each plan. */
    private var playing: Playing = Playing(plays = emptyList(), beat = 60 / bpm, from = songFrom)

    /** Her notes, as far as the song is known: the plan's. */
    private val notes: List<Note> get() = planned.notes

    /** Her lowest and her highest note so far: of those known, and of those the song has forgotten. */
    private val lowest: Int get() = planned.lowest
    private val highest: Int get() = planned.highest

    /** The trumpet she plays (see [Trumpet]). */
    val trumpet: Trumpet = Trumpet(rig)

    private val headRest: Quaternion

    /** Where she stands to play. */
    val home: Vector3

    /** Which way she faces at her place. */
    val homeTurn: Double

    /** Where a phrase begins: a note after more than six seconds of silence (and her first note). */
    val phrases: List<Double> get() = planned.phrases

    init {
        val held = capture(rig)
        val stoodAt = rig.root.position.clone()
        val stoodTurned = rig.root.rotation.y

        rig.root.position.set(place.x, place.y, place.z)
        rig.root.rotation.y = place.turn
        rig.reset()
        rig.update()
        headRest = rig.bone("head").getWorldQuaternion(quat())

        home = rig.root.position.clone()
        homeTurn = rig.root.rotation.y
        val chin = rig.bone("head").getWorldPosition(vec()).y

        // the figure is where it was, held as it was
        rig.root.position.copy(stoodAt)
        rig.root.rotation.y = stoodTurned
        blend(rig = rig, a = held, b = held, w = 0.0)

        // the stretches in which she has nothing to play and strolls about the front of the stage: from a little
        // after a phrase to well before the next, so she is back in her place in time
        stroller = Stroller(
            seed = show.seed,
            home = home,
            homeTurn = homeTurn,
            s = s,
            closest = Stroller.closestToCamera(home = home, chin = chin, s = s, height = rig.height),
            others = others,
            visits = visits,
        )

        part.refresh()
        plan(now = Double.NEGATIVE_INFINITY)
    }

    /**
     * Her phrases and her strolls, from the notes as far as they are known at [now] (see [planTrumpet]: a stroll
     * that has begun stays).
     */
    private fun plan(now: Double) {
        planned = planTrumpet(notes = part.events, now = now, before = planned)
        playing = Playing(plays = planned.notes, beat = 60 / bpm, from = songFrom)
        // the same stroll as before keeps what was worked out for it; one whose end changed goes on from where the
        // one it replaces had her (see [StrollHome])
        stroller.plan(times = planned.strolls, now = now)
    }

    /**
     * Her place on the stage at [t], which way she walks, how fast, and how far she has walked in this stroll: her way
     * through the front of the stage (see [StrollRoute]: out from her place, about, back to it, and there she waits a
     * while before the next round), and in time a planned way home, so she is at her place, facing the front, as the
     * stroll ends (see [StrollHome], [Stroller]).
     */
    fun walkAt(t: Double): Walk {
        val walk = stroller.walkAt(t)

        if (walk.at.z <= reach) {
            return walk
        }

        val held = walk.at.clone().also { it.z = reach }

        return Walk(at = held, turn = walk.turn, speed = walk.speed, going = walk.going, hips = walk.hips)
    }

    /**
     * How near the audience she may walk, a place along z in metres (no limit as made): her way goes no farther,
     * she waits there until it comes back. Set each frame by the show (the stage's `shadowReach`: she does not step
     * over the front lamp while the dark shadows show).
     */
    var reach: Double = Double.POSITIVE_INFINITY

    /** What sounds at [t]: the note, whether it sounds (fading shortly after it ends), how high it is, how hard it is blown. */
    fun soundAt(t: Double): Sound {
        val (before, after) = notes.around(t)
        val sounding = when {
            before != null && t < before.t + before.d -> 1.0
            before != null -> exp(-(t - before.t - before.d) / 0.08)
            else -> 0.0
        }
        val note = if (before != null && (sounding > 0.05 || after == null)) before else after ?: before
        val high = if (note != null) (note.midi - lowest).toDouble() / max(1, highest - lowest) else 0.5

        return Sound(note = note, sounding = sounding, high = high, blow = if (before != null) before.v * sounding else 0.0)
    }

    /**
     * Her stare at the [camera] on a stroll to it at [t] (see [StrollHome.stareAt]), as a still look, last so that it
     * lies over all her other looks; also as it is let go after the stroll's end. Null where there is none.
     */
    private fun stareAt(t: Double): Look? = stroller.stareLook(t = t, camera = camera)

    /**
     * Her look at one she visits on a stroll at [t] (see [Stroller.visitLook]): at their eyes, about, from their place
     * in the stage plot; one behind her she looks at over her shoulder. Null where she visits nobody.
     */
    private fun visitLook(t: Double): Look? = stroller.visitLook(t)

    /** A [look] as far as she takes it ([share]), toward [yaw]: off the way she faces, as far as a head turns. */
    private class Turn(val look: Look, val share: Double, val yaw: Double)

    /**
     * The looks her skills ask for at [t], as far as she takes each: as far as she is free to look ([freeToLook]),
     * and as far as the place is in sight where she stands and faces ([walk]); a look at one behind her goes over
     * her shoulder, and lets go where they are straight behind her. Where she turns away from a look on a stroll,
     * the head lets go of it slowly, over [Stroller.LOOK_LET_GO] seconds, as a look falls ([Stroller.reach]: by where
     * she stood and faced over those seconds, from her own way, [walkAt]); not where she is put from outside ([put]), whose
     * way before is not hers to know. Straight behind her it lets go all the same.
     */
    private fun looksAt(t: Double, walk: Walk, put: Boolean): List<Turn> {
        val free = freeToLook(notes = notes, t = t)

        if (free <= 0) {
            return emptyList()
        }

        // where she stood and faced a moment ago, at fixed times (so the head lets go smoothly as t goes on): worked
        // out only where she has looks, and once for all of them (see [Stroller.reach])
        val past = HashMap<Int, Walk>()

        fun yawOf(look: Look, from: Walk): Double {
            val off = atan2(look.at.x - from.at.x, look.at.z - from.at.z) - from.turn

            return atan2(sin(off), cos(off))
        }

        return (looks(t) + listOfNotNull(visitLook(t), stareAt(t))).map { look ->
            val yaw = yawOf(look = look, from = walk)
            val reach = if (put) {
                headReach(angle = yaw, behind = look.behind)
            } else {
                stroller.reach(look = look, yaw = yaw, t = t, past = past)
            }
            val share = look.share * free * reach

            // (toward one of the band no farther than a neck turns comfortably)
            Turn(look = look, share = share, yaw = if (look.behind) comfortableYaw(yaw) else max(-Rig.MOST_YAW, min(Rig.MOST_YAW, yaw)))
        }.filter { it.share > 0 }
    }

    /**
     * [put]: where she is put from outside (her walk-in); else she is at her place, or strolling. [hips]: the hips'
     * motion where it is given from outside (her walk-in, as her legs step it there: see `walkInHips`); else her
     * stroll's, by her [gait] and the kind of walk. [calls]: how far she holds her left arm out for the camera to
     * land on her hand, 0 to 1 (see `Falcon`): not while that hand is at the trumpet.
     */
    fun update(t: Double, put: Walk? = null, hips: HipMotion? = null, calls: Double = 0.0) {
        if (part.refresh()) {
            plan(now = t)
        }

        val (before, after) = notes.around(t)

        // is a note sounding, how high is it, and is the trumpet up: up from a little before a phrase to a little after
        val now = soundAt(t)
        val sounding = now.sounding
        val note = now.note
        // the body goes with the tune as a whole, never with a single note: how high she plays and how hard she blows
        // are taken over a good half second round this moment, so a new note cannot jerk her
        var high = 0.0
        var breath = 0.0
        var weights = 0.0

        for (i in -6..6) {
            val weight = (7 - abs(i)).toDouble()
            val then = soundAt(t + i * 0.06)

            high += weight * then.high
            breath += weight * then.blow
            weights += weight
        }

        high /= weights
        breath /= weights

        val up = trumpetUp(notes = notes, t = t)
        val blow = now.blow

        // strolling: the whole figure goes along her way and turns into it; the legs step by the way made
        val walk = put ?: walkAt(t)
        // placed before the looks: a look may go by where she stands and faces (`LookPlaces.nowhere`)
        rig.root.position.copy(walk.at)
        rig.root.rotation.y = walk.turn

        // where her skills ask the head to look, each as far as she may: a stare calms the nod and the wander
        val turns = looksAt(t = t, walk = walk, put = put != null)
        val calm = turns.filter { it.look.still }.maxOfOrNull { it.share } ?: 0.0

        val beat = t * bpm / 60 - beatsBefore
        val nod = mover.nod(beat = beat, lively = playing.lively(t), fresh = playing.fresh(t)) * (1 - 0.7 * up) * (1 - 0.7 * calm)
        val body = nod + mover.burst()
        // (into the knees and the trunk: the trumpet stays at the lips)
        val accent = playing.accent(t)
        val parts = mover.parts
        val sway = sin(PI * beat / 2) * parts.sway
        val back = up * (0.08 + 0.16 * high) + 0.04 * breath

        val going = walk.going
        // she walks in time: a step every two beats, so two steps a bar; a step is as long as her pace asks for. And she
        // dances a little as she goes: the hips dip on every beat, sway onto the standing leg, turn with the legs and
        // drop on the swinging leg's side, as much as her gait and the kind of walk have them (see [HipMotion]); the
        // shoulders turn against the legs, the arms swing wide
        // (a step no longer than 0.8 of her size: it was 0.5, and on the big loop along the front and on her way to
        // the camera, where she walks faster, her feet covered only two thirds of the ground and she glided)
        val stride = beat / 4
        val step = min(0.8 * s, walk.speed * 0.6 * 4 * 60 / bpm)
        val swing = cos(2 * PI * stride)                        // 1 as the left foot lands ahead
        val dip = going * (0.5 + 0.5 * cos(2 * PI * beat))      // 1 on the beat
        val motion = hips ?: strollHips(rig = rig, stride = stride, going = going, amount = gait.hipsWith(walk.hips), hollow = gait.hollow)

        rig.reset()
        rig.update()
        rig.moveHips(
            vec(
                0.025 * sway * s * (1 - going),
                -(0.010 + 0.014 * body * parts.knees * (1 - 0.6 * going) + 0.008 * breath + ACCENT_KNEES * accent) * rig.pelvis.y -
                    0.010 * s * dip,
                -0.02 * back * s,
            )
        )
        walkHips(rig = rig, motion = motion, shoulders = -HipMotion.SHOULDERS * going * swing)
        // the frontman stands tall: chest out, head up, hardly a bend in the knees
        rig.turn("belly", X_AXIS, -0.03 - 0.5 * back + 0.025 * body * parts.trunk + ACCENT * accent)
        rig.turn("chest", X_AXIS, -0.35 * back)
        rig.turn("chest", Z_AXIS, -0.04 * sway)
        // she plays across the stage, not at the audience: the bell is beside her face, never before it
        rig.turn("chest", Y_AXIS, 0.30 * up)
        rig.turn("head", Y_AXIS, 0.38 * up)
        rig.turn("head", X_AXIS, -0.04 * (1 - up) + 0.09 * nod * parts.head - 0.45 * back)
        mover.apply(rig = rig, t = t, calm = 0.8 * calm)

        if (turns.isNotEmpty()) {
            // the chest turns a little with the looks, the face the rest of the way, each over the ones before
            var chest = 0.0

            for (turn in turns) {
                chest += (0.3 * turn.yaw - chest) * turn.share
            }

            rig.turn("chest", Y_AXIS, chest)

            for (turn in turns) {
                rig.faceTo(target = turn.look.at, w = turn.share, most = if (turn.look.behind) COMFORTABLE_YAW else Rig.MOST_YAW)
            }
        }

        for (side in Side.entries) {
            val sign = side.sign
            val foot = rig.ankle.getValue(side).clone()

            // standing, the feet are a little apart; walking, they come close to one line, the more the faster she
            // goes: a narrow, elegant step (the maintainer, 2026-11-16: "legs closer together ... more elegant",
            // "standing in one place stays as is")
            foot.x += (sign * NARROW * s - foot.x) * going + 0.06 * sign * s * (1 - going)

            // a step: on the floor the foot goes back under her, then it lifts and swings ahead
            val phase = ((stride + (if (side == Side.L) 0.0 else 0.5)) % 1.0 + 1) % 1.0
            val air: Double? = if (phase < 0.6) null else (phase - 0.6) / 0.4

            foot.z += going * step * (if (air == null) 0.5 - phase / 0.6 else -0.5 + air)
            foot.y += going * (if (air == null) 0.0 else 0.07 * s * sin(PI * air))
            rig.foot(side, rig.root.localToWorld(foot), rig.dir(0.3 * sign, 0.0, 1.0))
        }

        // the trumpet: at the lips, pointing where the face points; lowered before the chest between phrases
        val head = rig.bone("head")
        val turned = head.getWorldQuaternion(quat()).multiply(headRest.clone().invert())
        val lips = head.getWorldPosition(vec()).add(rig.dir(0.0, 0.045, 0.100).multiplyScalar(0.110 * s).applyQuaternion(turned))
        val ahead = rig.dir(0.0, -0.20, 1.0).applyQuaternion(turned)
        // between phrases, standing, the right arm hangs loose, nearly straight, and the trumpet hangs from the hand beside her
        // thigh, the bell down: nothing is held up
        val hip = rig.bone("hips").getWorldPosition(vec())
        val hang = rig.dir(-0.03, -0.97, 0.22).normalize()
        val shoulderR = rig.bone("elbowR").getWorldPosition(vec())
        val loose = shoulderR.clone()
            .addScaledVector(rig.dir(1.0, 0.0, 0.0), -0.11 * s)
            .addScaledVector(rig.dir(0.0, 1.0, 0.0), -0.93 * rig.armLength)
            .addScaledVector(rig.dir(0.0, 0.0, 1.0), (0.07 + 0.13 * going * swing) * s)
            .addScaledVector(rig.dir(0.0, 1.0, 0.0), 0.05 * s * going * abs(swing))
            // walking, the forearm comes up a little: only a little on this arm, it carries the trumpet
            .addScaledVector(rig.dir(0.0, 1.0, 0.0), 0.045 * s * going)
            .addScaledVector(rig.dir(0.0, 0.0, 1.0), 0.04 * s * going)
        val hangUp = rig.dir(0.0, 0.22, 0.97)
        val hangY = hangUp.addScaledVector(hang, -hangUp.dot(hang)).normalize()
        val hangZ = vec().crossVectors(hang, hangY)
        val resting = loose.clone()
            .addScaledVector(hang, -0.17 * s)
            .addScaledVector(hangY, -0.035 * s)
            .addScaledVector(hangZ, -0.085 * s)
        val at = resting.lerp(lips, up)
        val axisX = hang.clone().lerp(ahead, up).normalize()
        val upward = rig.dir(0.0, 1.0, 0.0)
        val axisY = upward.addScaledVector(axisX, -upward.dot(axisX)).normalize()
        val axisZ = vec().crossVectors(axisX, axisY)

        trumpet.group.position.copy(at)
        trumpet.group.quaternion.setFromRotationMatrix(mat4().makeBasis(axisX, axisY, axisZ))

        fun place(x: Double, y: Double, z: Double): Vector3 =
            at.clone().addScaledVector(axisX, x * s).addScaledVector(axisY, y * s).addScaledVector(axisZ, z * s)

        // the right hand on the valves from the right, the left hand round them from the left and below; elbows out.
        // Z points to the player's right when the trumpet points ahead. The valves go down with the note's fingering
        // first: the fingertips press them
        trumpet.press(note = note, sounding = sounding)

        val tops = trumpet.valveTops().map { top ->
            at.clone().addScaledVector(axisX, top.x).addScaledVector(axisY, top.y + TIP_ROUND * s).addScaledVector(axisZ, top.z)
        }
        // the hand turned so the middle fingertip, as the valves' hand holds it, comes onto the middle cap from the
        // right and a little below, the palm toward the valves
        val valveHand = gripBasis(
            held = MIDDLE_TIP,
            along = axisZ.clone().multiplyScalar(-1.0).addScaledVector(axisY, FINGERS_UP).asVec3(),
            palm = axisY.clone().multiplyScalar(-1.0).asVec3(),
        ) ?: Basis.IDENTITY
        val wristR = tops[1].clone().sub((valveHand * (MIDDLE_TIP * hands.skeleton.length)).asVector3())
        // between phrases the hand is round the valves' casings from the right, the fingers' ring along them, the
        // palm toward them: the arm reaches for the wrist where that hand is, and the hand is held so to its bone
        val roundR = gripBasis(
            held = ROUND_LINE.along,
            along = axisY.asVec3(),
            palm = axisZ.clone().multiplyScalar(-1.0).asVec3(),
        ) ?: Basis.IDENTITY
        val onCasingsR = place(CASINGS_X, CASINGS_Y, 0.0).sub((roundR * ROUND_LINE.at * hands.skeleton.length).asVector3())

        rig.hand(
            side = Side.R,
            target = onCasingsR.lerp(wristR, smooth(up)),
            pole = rig.dir(-0.9, -0.5, 0.1).lerp(rig.dir(-0.3, -0.3, -1.0), 1 - up),
        )
        hands.mount(side = Side.R, basis = roundR)

        // playing, each of the three fingers reaches for its cap's top; between phrases the hand is round the
        // valves' casings, and the trumpet hangs from it
        var fingers = VALVES

        for ((finger, top) in VALVE_FINGERS.zip(tops)) {
            val toward = valveHand.transposedTimes(top.clone().sub(wristR).asVec3())

            fingers = hands.skeleton.reach(finger = finger, target = toward, from = fingers).pose
        }

        hands.want(
            side = Side.R,
            wish = FigureHands.Wish(
                wrist = wristR,
                along = valveHand.y.asVector3(),
                palm = valveHand.z.asVector3(),
                pose = fingers,
                share = smooth(up),
            ),
        )
        hands.hold(side = Side.R, pose = ROUND)

        // hanging, the trumpet is where the hand really is (the arm may not reach where it was meant to hang): its
        // casings in the fingers' ring, whatever her build
        if (up < 1) {
            rig.update()

            val (wrist, held) = hands.heldFrame(Side.R)
            val inHand = wrist.add((held * ROUND_LINE.at * hands.skeleton.length).asVector3())

            val shift = inHand.sub(place(CASINGS_X, CASINGS_Y, 0.0)).multiplyScalar(1 - smooth(up))

            trumpet.group.position.add(shift)
            // what is placed on the trumpet from here on (the left hand) goes by where it hangs now
            at.add(shift)
        }

        val grip = place(0.20, -0.02, 0.0)
        // the left hand comes to the trumpet only to play; else that arm hangs
        val hanging = hip.clone()
            .addScaledVector(rig.dir(1.0, 0.0, 0.0), rig.shoulder.getValue(Side.L).x + 0.05 * s)
            .addScaledVector(rig.dir(0.0, 1.0, 0.0), -0.10 * s)
            .addScaledVector(rig.dir(0.0, 0.0, 1.0), (0.04 + 0.03 * sway * (1 - going) - 0.20 * going * swing) * s)
            .addScaledVector(rig.dir(0.0, 1.0, 0.0), 0.07 * s * going * abs(swing))
            .addScaledVector(rig.dir(1.0, 0.0, 0.0), 0.04 * s * going)
            // walking, the forearm comes up: more on this arm, the free one (the maintainer, 2026-11-18: "bend up
            // her forearms a little ... more on the arm that is free than on the one carrying something")
            .addScaledVector(rig.dir(0.0, 1.0, 0.0), 0.11 * s * going)
            .addScaledVector(rig.dir(0.0, 0.0, 1.0), 0.09 * s * going)
        // playing, the left hand round the valves' casings from the left, the fingers' ring along them, the palm to them
        val casings = place(CASINGS_X, CASINGS_Y, 0.0)
        val round = gripBasis(
            held = ROUND_LINE_LEFT.along,
            along = axisY.asVec3(),
            palm = axisZ.asVec3(),
        ) ?: Basis.IDENTITY
        val onCasings = casings.clone().sub((round * ROUND_LINE_LEFT.at * hands.skeleton.length).asVector3())
        val wristL = hanging.clone().lerp(onCasings, up)
        // before she starts to play again after a silence, she raises the left arm high for a moment: here I come
        // (a first pose asked of a body from outside, to try that out: the maintainer, 2026-11-16). It is up from
        // Raise.FROM seconds before the phrase's first note and down again in time for the hand to take the trumpet.
        val next = phrases.firstOrNull { start -> start > t - 0.2 }
        val toPhrase = if (next == null) 99.0 else next - t
        val raised = smooth((Raise.FROM - toPhrase) / Raise.RISE) * smooth((toPhrase - Raise.UNTIL) / Raise.FALL)
        val shoulderL = rig.bone("elbowL").getWorldPosition(vec())
        val aloft = shoulderL.clone().addScaledVector(rig.dir(0.22, 0.95, 0.16).normalize(), 0.97 * rig.armLength)

        wristL.lerp(aloft, raised)

        // she calls the camera back to her hand (see `Falcon`): the left arm out to her side and a little ahead, at
        // the height of her shoulder, the elbow down, the hand open. Not while that hand plays, nor raised high
        // NaN-guard: a share of no number is no call
        val called = (if (calls != calls) 0.0 else calls.coerceIn(0.0, 1.0)) * (1 - up) * (1 - raised)
        val glove = rig.dir(GLOVE_SIDE, GLOVE_UP, GLOVE_AHEAD).normalize()
        val held = shoulderL.clone().addScaledVector(glove, GLOVE_REACH * rig.armLength)

        wristL.lerp(held, called)
        rig.hand(
            Side.L,
            wristL,
            rig.dir(0.9, -0.6, 0.1).lerp(rig.dir(0.3, -0.3, -1.0), 1 - up).lerp(rig.dir(1.0, -0.3, -0.4), raised)
                .lerp(rig.dir(0.2, -1.0, -0.3), called),
        )

        when {
            called > 0.5 -> rig.point("handL", glove)
            raised > 0.5 -> rig.point("handL", aloft.clone().sub(shoulderL))
            up > 0.5 -> rig.point("handL", grip.clone().sub(wristL))
            else -> Unit
        }

        hands.want(
            side = Side.L,
            wish = FigureHands.Wish(
                wrist = onCasings,
                along = round.y.asVector3(),
                palm = round.z.asVector3(),
                pose = ROUND,
                share = up * (1 - raised),
            ),
        )
        // the hand raised high is open: here I come
        hands.hold(side = Side.L, pose = RELAXED.towards(to = OPEN, share = max(raised, GLOVE_OPEN * called)))

        // the bell's light fades as the strings' does: an exponential fall from the note's start, a quicker one from
        // where it ends (the next note at the latest)
        var bell = 0.0

        if (before != null) {
            val age = t - before.t
            val held = min(before.d, if (after != null) after.t - before.t else 9.0)

            val flash = GlowFlash.boost(age = age, share = glow)

            bell = max(0.6, before.v) * exp(-age / 0.25 - max(0.0, age - held) / 0.06) * flash
        }

        trumpet.glow(bell)
        rig.eyes?.let { eyes -> eyes.emissiveIntensity = 2 + 14 * blow }
    }
}
