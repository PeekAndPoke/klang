/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.marimba

import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.X_AXIS
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.Z_AXIS
import io.peekandpoke.klang.viz.liveact.around
import io.peekandpoke.klang.viz.liveact.band.Place
import io.peekandpoke.klang.viz.liveact.band.figure.FigureHands
import io.peekandpoke.klang.viz.liveact.band.figure.HipMotion
import io.peekandpoke.klang.viz.liveact.band.figure.Mover
import io.peekandpoke.klang.viz.liveact.band.figure.Playing
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.figure.Traits
import io.peekandpoke.klang.viz.liveact.band.figure.walkHips
import io.peekandpoke.klang.viz.liveact.band.hand.HandJoint
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset
import io.peekandpoke.klang.viz.liveact.band.hand.HeldLine
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.instruments.GlowFlash
import io.peekandpoke.klang.viz.liveact.band.instruments.HIT_SNAP
import io.peekandpoke.klang.viz.liveact.band.instruments.StickHold
import io.peekandpoke.klang.viz.liveact.band.instruments.StickPose
import io.peekandpoke.klang.viz.liveact.band.instruments.Stroke
import io.peekandpoke.klang.viz.liveact.band.instruments.elbowFor
import io.peekandpoke.klang.viz.liveact.band.instruments.gripStick
import io.peekandpoke.klang.viz.liveact.band.instruments.holdStick
import io.peekandpoke.klang.viz.liveact.band.instruments.strokeAt
import io.peekandpoke.klang.viz.liveact.band.skills.CountIn
import io.peekandpoke.klang.viz.liveact.band.skills.CrossedMallets
import io.peekandpoke.klang.viz.liveact.band.skills.IDLE_MARGIN
import io.peekandpoke.klang.viz.liveact.band.skills.IdleInUse
import io.peekandpoke.klang.viz.liveact.band.skills.NeckStretch
import io.peekandpoke.klang.viz.liveact.band.skills.Skill
import io.peekandpoke.klang.viz.liveact.beyond
import io.peekandpoke.klang.viz.liveact.lastIndexAt
import io.peekandpoke.klang.viz.liveact.smooth
import io.peekandpoke.klang.viz.liveact.song.Note
import io.peekandpoke.klang.viz.liveact.song.Part
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.cross
import io.peekandpoke.klang.workshop.threejs.dot
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.lengthSq
import io.peekandpoke.klang.workshop.threejs.lerp
import io.peekandpoke.klang.workshop.threejs.lerpVectors
import io.peekandpoke.klang.workshop.threejs.quaternion
import io.peekandpoke.kraft.addons.threejs.js.Color
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// The marimba player: stands behind a marimba and plays notes with four mallets, two in each hand. Which bar is hit
// follows the note, so the player moves along the instrument with the tune. All places are in the figure's own
// measures.

/**
 * One blow of one hand as the figure plays it: the plan's [MalletBlow] with its places as the figure's vectors. [at] is
 * the place between the two heads and [half] the way from there to the outer mallet's head.
 */
private class MalletHit(
    override val t: Double,
    override val v: Double,
    override val at: Vector3,
    val half: Vector3,
    /** Whether the blow lands the hand's inner mallet (alone or with the outer one). */
    val inner: Boolean,
) : Stroke

/**
 * The marimba player of [show]: the figure [rig] behind a marimba, playing [notes] (sorted by time) with four
 * mallets, two in each hand: a single note with either mallet of a hand, notes that sound together with as many
 * mallets as they need (which hand plays which: [planMarimba]). She moves with the music by her [traits], her chance
 * drawn under [seed].
 *
 * [skills]: the member's skills, as their sheet equips them (none unless given): of them the pose itself acts two,
 * each only where the sheet has it. She crosses her mallets below her head for a moment before a phrase and after it
 * ([CrossedMallets]), and her head counts in the last bar before a phrase ([CountIn]). [arrives]: when she is at her
 * place (her walk-in's end): before her first note the mallets cross and the head counts only from then on.
 * [idles]: the member's idle skills in use at a time
 * (see `idlesAt`; none unless given): of them she shows a stretch of the neck ([NeckStretch]). Her idle skills keep
 * clear of the crossed mallets and the rise to play (see [idleMargin]). [hands]: the figure's hands with fingers, each
 * round its two mallets in the Stevens grip ([STEVENS]; KLANG-00495).
 */
class MarimbaPlayer(
    private val show: Show,
    private val rig: Rig,
    private val hands: FigureHands,
    private val part: Part<Note>,
    traits: Traits,
    seed: Double = 2.0,
    skills: List<Skill> = emptyList(),
    private val arrives: Double = Double.NEGATIVE_INFINITY,
    private val idles: (Double) -> List<IdleInUse> = { emptyList() },
    /** Her place in the song, where the marimba stands; unless given, where her figure stands now. */
    private val home: Place? = null,
) {

    /** How far the stage has gone dark for the glow, 0 to 1 (`WorldLook.Glow`): each hit flashes then ([GlowFlash]). */
    var glow: Double = 0.0
        set(value) {
            // NaN-guard: a share of no number is no glow
            field = if (value != value) 0.0 else value.coerceIn(0.0, 1.0)
        }

    private val white: Color = Three.addon.createColor(0xffffff)

    /** Her crossed mallets, where her sheet has them. */
    private val crossing: CrossedMallets? = crossingOf(skills)

    /** Her count in, where her sheet has it. */
    private val counting: CountIn? = skills.filterIsInstance<CountIn>().firstOrNull()

    private val mover = Mover(show = show, seed = seed, traits = traits)
    private val s: Double = rig.s

    /** Her notes, sorted by time, as far as the song is known. */
    private var notes: List<Note> = emptyList()

    /** How much she plays, for the body (see [Playing]), made anew with each plan. */
    private var playing: Playing = Playing(plays = emptyList(), beat = 60 / show.bpm, from = show.songStart)

    /** Which hand plays which note. */
    private var byHand: Map<Side, List<MalletHit>> = emptyMap()

    /**
     * The last plan of the hands (see [planMarimba]): where the song has forgotten its past, the next plan goes on from
     * what it carries on ([MarimbaPlan.carryOn]), so no note that is still known changes hands.
     */
    private var planned: MarimbaPlan? = null

    /** The marimba she plays, built to the range of her notes, and her mallets (see [Marimba]). */
    val marimba: Marimba

    /** Where a hand's mallets idle when it has nothing to play: the place between their two heads. */
    private val rests: Map<Side, Vector3>

    /**
     * How each hand holds its two mallets: both come out of the hand ahead, along its fingers, from one place a little
     * into the palm under the middle finger's knuckle (between the thumb and the index the inner one, between the
     * middle and the ring finger the outer one), and spread from there as the blow asks.
     */
    private val holds: Map<Side, StickHold> = Side.entries.associateWith { side ->
        val knuckle = hands.skeleton.forward(pose = STEVENS, side = side)[HandJoint.MiddleProximal].position

        StickHold(
            hands = hands,
            side = side,
            pose = STEVENS,
            line = HeldLine(at = knuckle + Vec3.Z * (INTO_PALM * hands.skeleton.length), along = Vec3.Y),
        )
    }

    /** From there to the outer mallet's head, as the hand holds the two when both idle. */
    private val restHalves: Map<Side, Vector3> = Side.entries.associateWith { side -> vec(side.sign * MALLETS_APART / 2 * s, 0.0, 0.0) }

    init {
        part.refresh()
        notes = part.events
        marimba = Marimba(rig = rig, notes = notes, grows = part.grows, home = home)
        rests = mapOf(
            Side.L to vec(0.14 * s, marimba.height + 0.012 * s, marimba.near + 0.08 * s),
            Side.R to vec(-0.14 * s, marimba.height + 0.012 * s, marimba.near + 0.08 * s),
        )
        plan()
    }

    /** Which hand plays which note, from the notes as far as they are known. */
    private fun plan() {
        notes = part.events
        playing = Playing(plays = notes, beat = 60 / show.bpm, from = show.songStart)

        // what the song has forgotten since the last plan: the hands go on from the last of it
        val before = planned?.carryOn(from = notes.firstOrNull()?.t ?: Double.POSITIVE_INFINITY) ?: HandsBefore()
        val next = planMarimba(
            notes = notes,
            before = before,
            place = { midi -> marimba.barOf(midi).place },
            barWidth = marimba.width,
            s = s,
        )

        planned = next
        byHand = next.byHand.mapValues { (_, blows) ->
            blows.map { blow ->
                MalletHit(
                    t = blow.t,
                    v = blow.v,
                    at = vec(blow.at.x, blow.at.y, blow.at.z),
                    half = vec(blow.half.x, blow.half.y, blow.half.z),
                    inner = blow.lands != Landing.OUTER,
                )
            }
        }
    }

    /**
     * Half the way between the two mallet heads of [side]'s hand at [t]: as its blow before asks, on the way to what
     * the next one asks, as the hand itself travels (see [strokeAt]).
     */
    private fun halfAt(side: Side, t: Double): Vector3 {
        val (before, after) = byHand.getValue(side).around(t)
        val from = before?.half ?: restHalves.getValue(side)
        val to = after?.half ?: from
        val gap = if (before != null && after != null) after.t - before.t else 1.0
        val until = if (after != null) after.t - t else 9.0

        return from.clone().lerp(to, smooth((gap - until) / max(0.05, gap * 0.8)))
    }

    /**
     * The marimba player and her marimba at [t] (seconds). [hips]: how her hips move as she walks (the walk-in, see
     * `walkInHips`); the arms hang with the mallets as ever.
     */
    fun update(t: Double, hips: HipMotion = HipMotion.NONE) {
        if (part.refresh()) {
            plan()
        }

        // how much is played feeds the eyes
        var energy = 0.0
        val (last, coming) = notes.around(t)

        var i = notes.lastIndexAt(t)

        while (i >= 0 && notes[i].t > t - 1.2) {
            val n = notes[i]

            energy += n.v * exp(-(t - n.t) / 0.3)
            i--
        }

        // the bars just hit glow and fade; the marimba hovers, and the mallets follow it
        marimba.answer(t = t, notes = notes, glow = glow)
        // and the mallets glow with the hands, in the colour of her eyes
        marimba.glowMallets(color = rig.eyeColor ?: white, share = glow)

        val hover = marimba.hoverAt(t)

        // is she playing: up from well before a phrase to a little after it; between phrases she relaxes, the
        // arms hanging with the mallets down beside her, standing upright
        val until = if (coming != null) coming.t - t else 99.0
        val since = if (last != null) t - last.t else 99.0
        // into position a few cycles ahead: the arms start to rise three cycles before her first note and she stands
        // ready, mallets over the bars, a good cycle before it
        val cycle = 240 / show.bpm
        val up = max(smooth(1 - (until - READY * cycle) / (RISE * cycle)), 1 - smooth((since - DONE) / FALL))
        // where she has the skill, she crosses her mallets below her head for a moment before a phrase and after
        // it: they rise from there to play (as above, from three cycles before the note) and come down into it when
        // she is done (as above, all down 2.6 s after the last note). How far the crossed mallets show: as far as
        // they are crossed and she is not playing; 0 where they are not
        val crossed = crossing?.at(t = t, plays = notes, rises = (READY + RISE) * cycle, falls = DONE + FALL, arrives = arrives) ?: 0.0
        val bones = crossed * (1 - up)

        // how far each hand's heads are pulled back toward the shoulder as they rise (the stroke's own, see strokeAt):
        // where they land is that much further out
        val pulls = mutableMapOf<Side, Vector3>()
        val strokes = listOf(Side.L, Side.R).associateWith { side ->
            val shoulder = rig.shoulder.getValue(side)
            val pose = strokeAt(
                list = byHand.getValue(side),
                t = t,
                rest = rests.getValue(side),
                home = vec(shoulder.x, 0.0, 0.22 * s),
                height = 0.20 * s,
                windup = 0.26,
                hover = 0.25,
            )

            pulls[side] = vec((pose.tip.x - pose.aim.x) * up, 0.0, (pose.tip.z - pose.aim.z) * up)
            pose.tip.y += hover

            val down = vec(shoulder.x + 0.05 * side.sign * s, rig.pelvis.y - 0.34 * s, 0.14 * s)

            pose.tip.lerpVectors(down, pose.tip, up)
            pose.aim.x *= up

            StickPose(tip = pose.tip, bend = pose.bend * up, lift = pose.lift, aim = pose.aim)
        }
        // each hand's two mallets: wide as its blows ask while she plays, nearly closed while the arms hang
        val halves = listOf(Side.L, Side.R).associateWith { side ->
            val half = halfAt(side, t)

            half.set(half.x * (0.3 + 0.7 * up), half.y * up, half.z * up)
        }

        keepApart(t = t, strokes = strokes, halves = halves)

        val left = strokes.getValue(Side.L)
        val right = strokes.getValue(Side.R)

        // the body and the arms are two things: the arms reach for the notes, and the body stays where it is as long
        // as they can. Only where the playing moves out of easy reach does the body follow, by what is beyond it, and
        // slowly: it goes by where the hands play over some five seconds, the nearer moments counting more, and not
        // by each note; and it starts and ends softly. (Over two seconds, and from a hard edge, the weight went from
        // leg to leg too hectically: the maintainer, 2026-11-17.)
        val middle = (left.aim.x + right.aim.x) / 2
        var region = 0.0
        var counted = 0.0

        for (step in -WEIGH_STEPS..WEIGH_STEPS) {
            val counts = 0.5 + 0.5 * cos(PI * step / (WEIGH_STEPS + 1))

            for (side in listOf(Side.L, Side.R)) {
                val rest = rests.getValue(side)

                region += counts * strokeAt(list = byHand.getValue(side), t = t + step * WEIGH_STEP, rest = rest, home = rest, height = 0.0).aim.x
                counted += counts
            }
        }

        region *= up / counted

        val beyond = beyond(x = region, easy = 0.20 * s, soft = 0.08 * s)
        val stance = (0.07 + 0.10 * up) * s
        val reach = stance + rig.ankle.getValue(Side.L).x
        val shift = max(-1.0, min(1.0, beyond / reach)) * reach
        // -1 on the right leg, 1 on the left
        val weight = shift / (stance + rig.ankle.getValue(Side.L).x)
        val nod = mover.nod(beat = show.beatAt(t), lively = playing.lively(t), fresh = playing.fresh(t))
        val body = nod + mover.burst()
        // (behind the crossed mallets she stays still)
        val accent = playing.accent(t) * (1 - bones)
        // she sways from side to side with the rest of the band, once in four beats as the string players do (the
        // maintainer, 2026-12-29: standing still she "breaks the flow"): less while she does not play, not at all once
        // her weight is a little over one leg (the other could not reach the floor) or behind the crossed mallets. The hands
        // go by the bars, so the mallets land where they did
        val sway = sin(PI * show.beatAt(t) / 2) * (0.35 + 0.65 * up) * smooth(1 - abs(weight) / 0.3) * (1 - bones) * mover.parts.sway

        rig.reset()
        rig.update()
        rig.moveHips(
            vec(
                shift + SWAY * s * sway,
                -(0.015 + 0.03 * up + 0.010 * body * mover.parts.knees - 0.02 * abs(weight)) * rig.pelvis.y,
                0.0,
            )
        )
        rig.turn("hips", Z_AXIS, -0.05 * weight)
        walkHips(rig = rig, motion = hips)
        rig.turn("belly", X_AXIS, 0.02 + 0.11 * up + 0.02 * body * mover.parts.trunk + ACCENT * accent)
        rig.turn("belly", Z_AXIS, 0.04 * weight)
        rig.turn("chest", Y_AXIS, 0.22 * (middle - shift) / s)
        rig.turn("chest", Z_AXIS, -SWAY_CHEST * sway)
        rig.turn("head", X_AXIS, 0.04 + 0.18 * up + 0.08 * nod * mover.parts.head + ACCENT_HEAD * accent)
        mover.apply(rig, t)
        rig.turn("head", Y_AXIS, 0.5 * (middle - shift) / s)

        if (bones > 0) {
            // the mallets crossed below her head: the head up, level and still, looking straight ahead
            rig.faceTo(rig.root.localToWorld(vec(0.0, rig.height + 0.10 * s, 4.0 * s)), bones)
        }

        // the count in: a small nod on each beat of the last bar before a phrase
        val count = counting?.at(t = t, plays = notes, beat = 60 / show.bpm, arrives = arrives) ?: 0.0

        if (count > 0) {
            rig.turn("head", X_AXIS, COUNT_NOD * count)
        }

        // the neck stretched: the head tilts ear to shoulder, to one side and the other, the neck a little with it
        var stretch = 0.0

        for (used in idles(t)) {
            if (used.skill is NeckStretch) {
                stretch += STRETCH * used.share * sin(2 * PI * used.since / STRETCH_EVERY)
            }
        }

        if (stretch != 0.0) {
            rig.turn("neck", Z_AXIS, STRETCH_NECK * stretch)
            rig.turn("head", Z_AXIS, (1 - STRETCH_NECK) * stretch)
        }

        for (side in listOf(Side.L, Side.R)) {
            val foot = rig.ankle.getValue(side).clone()

            foot.x += stance * side.sign
            // the leg without the weight rests on its toes a little
            foot.y += 0.025 * s * max(0.0, -weight * side.sign)
            rig.foot(side, rig.root.localToWorld(foot), rig.dir(0.25 * side.sign, 0.0, 1.0))
        }

        for (side in listOf(Side.L, Side.R)) {
            val hand = strokes.getValue(side)
            val half = halves.getValue(side)
            val hold = holds.getValue(side)
            val held = marimba.malletLength * GRIP
            // the hand holds both: it reaches for the place between the two heads, each of them about a mallet's hold
            // away. Each mallet is then set from its head, so the head is where the blow asks whatever the angle
            // between the two; only where the hand holds the shaft gives a little
            val out = rig.dir(0.6 * side.sign, -1.0, -0.5)
            val reach = sqrt(max(0.25 * held * held, held * held - half.lengthSq()))
            // the elbow stays where it is as the heads land: the forearm and the wrist strike, as the drummer's do
            // (the maintainer, 2026-12-19: "The elbows must stay in place and only the forearm should move.
            // Currently it looks a little like stabbing"). It is where the arm has it with the heads down on the
            // bars, and goes with the arm's reach for the lifted heads only a little
            val landing = hand.tip.clone().sub(pulls.getValue(side)).also { it.y = min(it.y, hand.aim.y + hover) }

            fun elbowAt(at: Vector3, wrist: Double): Vector3 = elbowFor(
                rig = rig,
                side = side,
                tip = at,
                bend = wrist,
                length = marimba.malletLength,
                pole = out,
                reach = reach,
                lead = hold.lead,
            )

            val elbow = elbowAt(at = landing, wrist = -HIT_SNAP * up).lerp(elbowAt(at = hand.tip, wrist = hand.bend), ELBOW_GOES)
            val grip = holdStick(
                rig = rig,
                side = side,
                tip = hand.tip,
                bend = hand.bend,
                length = marimba.malletLength,
                pole = out,
                reach = reach,
                lead = hold.lead,
                elbow = elbow,
            )
            val heads = listOf(1.0, -1.0).map { way -> rig.root.localToWorld(hand.tip.clone().addScaledVector(half, way)) }
            // the hand takes the mallets with the arm bent toward that elbow, so it stays there
            val pole = if (bones > 0) {
                crossMallets(side = side, grip = grip, heads = heads, share = bones)
            } else {
                elbow.clone().sub(rig.at("elbow$side"))
            }
            // the fingers round the two: the hand along the way between them, the palm on the side of their plane
            // that faces down
            val between = heads[0].clone().add(heads[1]).multiplyScalar(0.5).sub(grip).normalize()
            val palm = heads[0].clone().sub(grip).cross(heads[1].clone().sub(grip))

            if (palm.dot(rig.dir(0.0, -1.0, 0.0)) < 0) {
                palm.multiplyScalar(-1.0)
            }

            if (palm.lengthSq() < 1e-12) {
                palm.copy(rig.dir(0.0, -1.0, 0.0))
            }

            val at = gripStick(rig = rig, hold = hold, grip = grip, along = between, palm = palm, pole = pole)

            for ((mallet, head) in marimba.mallets.getValue(side).zip(heads)) {
                val along = head.clone().sub(at).normalize()

                mallet.position.copy(head).addScaledVector(along, -marimba.malletLength / 2)
                mallet.quaternion.setFromUnitVectors(Y_AXIS, along)
            }
        }

        val eyes = rig.eyes

        if (eyes != null) {
            eyes.emissiveIntensity = 2 + 12 * min(1.6, energy)
        }
    }

    /**
     * Keeps the two hands' mallets from reaching through each other at [t] ([malletsYield]): where the inner heads
     * come nearer than [BETWEEN_HANDS] across the instrument, or past each other, an inner mallet that does not play
     * closes up toward its hand's outer one (the hand's place between the two heads in [strokes] and its [halves]
     * are changed in place: the outer head stays where it is), and for what is still missing a hand between its
     * blows stays back on its own side. The plan keeps blows apart only for a moment after each ([planMarimba]); a
     * hand stays where it struck, its idle mallet as wide as ever, and travels to its next bar from then on.
     */
    private fun keepApart(t: Double, strokes: Map<Side, StickPose>, halves: Map<Side, Vector3>) {
        fun inner(side: Side): Double = strokes.getValue(side).tip.x - halves.getValue(side).x

        // how free a hand's inner mallet is to give way, and ([whole]) the hand with both
        fun free(side: Side, whole: Boolean = false): Double =
            innerFreeAt(blows = byHand.getValue(side), t = t) { whole || it.inner }

        val gives = malletsYield(
            leftInner = inner(Side.L),
            rightInner = inner(Side.R),
            leftFree = free(Side.L),
            rightFree = free(Side.R),
            gap = BETWEEN_HANDS * s,
        )

        for ((side, by) in listOf(Side.L to gives.left, Side.R to gives.right)) {
            val half = halves.getValue(side)
            val wide = half.length()
            val across = if (wide > 0.0) abs(half.x) / wide else 0.0

            // (mallets one behind the other across the bars cannot give way along them: less and less as they turn
            // that way, so nothing sets in at once; the hand's waiting below takes what is left)
            val turned = smooth((across - 0.15) / 0.1)

            if (by <= 0.0 || turned <= 0.0) {
                continue
            }

            // toward the outer head, at most until the two heads are [CLOSED] apart
            val move = min(by * turned / across, max(0.0, 2 * wide - CLOSED * s)) / 2
            val toOuter = half.clone().multiplyScalar(1 / wide)

            strokes.getValue(side).tip.addScaledVector(toOuter, move)
            half.addScaledVector(toOuter, -move)
        }

        // what closing up could not give: a hand between its blows waits on its own side of the other hand. It sets
        // out for its next bar as soon as it has struck, and on the way it went through a hand still playing there
        val waits = malletsYield(
            leftInner = inner(Side.L),
            rightInner = inner(Side.R),
            leftFree = free(side = Side.L, whole = true),
            rightFree = free(side = Side.R, whole = true),
            gap = BETWEEN_HANDS * s,
        )

        strokes.getValue(Side.L).tip.x += waits.left
        strokes.getValue(Side.R).tip.x -= waits.right
    }

    /**
     * The hand of [side] takes its mallets [share] of the way (0 to 1) from where they are ([grip], the hand, and the
     * two [heads], all in the world; changed in place) to the crossed mallets below her head: the hand low before
     * the chest on its own side, its two mallets nearly closed so they read as one bone, pointing up across to the
     * other side, the heads out past the other shoulder; the other hand's the mirror, so the two bones cross in an X
     * right below her chin, the left one a little before the right. On the way there and back the heads swing up on
     * their own side first, before the body, so the two hands' never meet. What comes back is where the elbow bends
     * to as the arm reaches for the hand's place: low on its own side.
     */
    private fun crossMallets(side: Side, grip: Vector3, heads: List<Vector3>, share: Double): Vector3 {
        val shoulder = rig.shoulder.getValue(side)
        val ahead = shoulder.z + (SKULL_AHEAD + (if (side == Side.L) SKULL_APART else 0.0)) * s
        val hand = vec(side.sign * SKULL_HAND_X * s, shoulder.y - SKULL_HAND_DOWN * s, ahead)
        val bone = vec(-side.sign * SKULL_ACROSS, SKULL_RISE, -SKULL_BACK).normalize()
        val middle = hand.clone().addScaledVector(bone, marimba.malletLength * GRIP)
        // on the way: up on its own side, before the body
        val via = vec(side.sign * SKULL_VIA_X * s, shoulder.y - SKULL_VIA_DOWN * s, ahead + SKULL_VIA_AHEAD * s)
        val b = share
        val c = 1 - b

        for ((head, way) in heads.zip(listOf(1.0, -1.0))) {
            val crossed = rig.root.localToWorld(middle.clone().add(vec(0.0, 0.0, way * SKULL_CLOSED * s)))
            val swing = rig.root.localToWorld(via.clone())

            head.multiplyScalar(c * c).addScaledVector(swing, 2 * b * c).addScaledVector(crossed, b * b)
        }

        grip.lerp(rig.root.localToWorld(hand), b).addScaledVector(rig.dir(0.0, 0.0, 1.0), SKULL_GRIP_AHEAD * s * sin(PI * b))

        return rig.dir(0.6 * side.sign, -1.0, -0.5).lerp(rig.dir(side.sign * 1.0, -1.0, -0.2), b).normalize()
    }

    companion object {
        /** How far the trunk and the head go down where she begins to play more (radians, see [Playing.accent]). */
        private const val ACCENT = 0.08
        private const val ACCENT_HEAD = 0.16

        /** The crossed mallets of [skills] (a member's), where they have them; null where not. */
        private fun crossingOf(skills: List<Skill>): CrossedMallets? = skills.filterIsInstance<CrossedMallets>().firstOrNull()

        /**
         * How far from her notes an idle skill's use keeps (see `idleAt`), at [bpm] beats a minute, where her
         * [skills] (her sheet's) have her cross her mallets ([CrossedMallets]): clear of the rise to play before a
         * phrase and the fall after it, of the crossing on top of them, and the common margin past them; but never
         * more than [IDLE_MARGIN_MOST]. The cap gives up a little: at a slow tempo (below about 136 beats a minute) a
         * use may run into the start of the crossing or the rise. It keeps a use within what a song played live is known
         * around now (see `IdleSkill`), so that no use is cut off halfway.
         */
        fun idleMargin(bpm: Double, skills: List<Skill>): Double {
            val crossing = crossingOf(skills)
            val into = if (crossing != null) crossing.hold + crossing.move else 0.0
            val out = if (crossing != null) crossing.hold + crossing.lower else 0.0
            val before = (READY + RISE) * 240 / bpm + into
            val after = DONE + FALL + out

            return min(IDLE_MARGIN_MOST, max(before, after) + IDLE_MARGIN)
        }

        /**
         * The most an idle skill's use of hers keeps from her notes, in seconds: with her longest use (a stretch of the
         * neck, 4.5 s) it stays within the fourteen seconds a song played live is known ahead.
         */
        const val IDLE_MARGIN_MOST = 9.0

        /** Where along a mallet the hand holds it, from its head, as a share of its length. */
        private const val GRIP = 0.80

        /** How much of the arm's reach for the lifted heads the elbow takes in a stroke: almost none (as the drummer's). */
        private const val ELBOW_GOES = 0.1

        /** How far apart across the instrument the two hands' inner heads stay at least, as a share of her scale. */
        private const val BETWEEN_HANDS = 0.035

        /** How near a hand's two heads come at most where its inner mallet gives way, as a share of her scale. */
        private const val CLOSED = 0.03

        /** Two mallets in a hand: the Stevens grip (see [HandPreset.Stevens]). */
        private val STEVENS: HandPose = HandPreset.Stevens.shape.pose()

        /** How far into the palm from the middle finger's knuckle the mallets come out of it, a share of its length. */
        private const val INTO_PALM = 0.12

        /**
         * When she is up to play: ready over the bars [READY] cycles before a note, rising to it over the [RISE]
         * cycles before that; after a note she stays up [DONE] seconds and comes down over [FALL] seconds.
         */
        private const val READY = 1.2
        private const val RISE = 1.8
        private const val DONE = 1.4
        private const val FALL = 1.2

        /** How the body weighs where the hands play: this many moments either side of now, this many seconds apart. */
        private const val WEIGH_STEPS = 6
        private const val WEIGH_STEP = 0.45

        /**
         * The crossed mallets (see [crossMallets]), in the figure's measure: the hand so far out from her middle and
         * down from the shoulder, so far ahead of the shoulder (the left one so much further, so the bones lie one
         * before the other); the bone so much across for so much up and so much back toward the shoulder; a hand's
         * two heads so far apart (before and behind each other: nearly closed). On the way the heads swing by a place
         * so far out, down from the shoulder and further ahead, and the hand goes so far ahead of the straight way.
         */
        private const val SKULL_HAND_X = 0.09
        private const val SKULL_HAND_DOWN = 0.06
        private const val SKULL_AHEAD = 0.14
        private const val SKULL_APART = 0.035
        private const val SKULL_ACROSS = 0.85
        private const val SKULL_RISE = 0.45
        private const val SKULL_BACK = 0.15
        private const val SKULL_CLOSED = 0.012
        private const val SKULL_VIA_X = 0.26
        private const val SKULL_VIA_DOWN = 0.02
        private const val SKULL_VIA_AHEAD = 0.12
        private const val SKULL_GRIP_AHEAD = 0.06

        /** How far she sways to a side: the hips, as a share of her scale, and the chest's lean with them (radians). */
        private const val SWAY = 0.03
        private const val SWAY_CHEST = 0.05

        /** How far the head goes down in a nod of the count in (radians, at its deepest). */
        private const val COUNT_NOD = 0.12

        /**
         * The neck stretched: how far the head tilts to a side (radians), how much of it is the neck's, and how long
         * one stretch takes, to one side, the other, and back to the middle (a use as long shows one).
         */
        private const val STRETCH = 0.35
        private const val STRETCH_NECK = 0.4
        private const val STRETCH_EVERY = 4.5
    }
}
