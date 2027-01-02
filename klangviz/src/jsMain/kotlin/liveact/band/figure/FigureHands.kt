/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.hand.Basis
import io.peekandpoke.klang.viz.liveact.band.hand.HAND_EASE
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.hand.easedShare
import io.peekandpoke.klang.viz.liveact.band.hand.handBasis
import io.peekandpoke.klang.viz.liveact.band.hand.heldShare
import io.peekandpoke.klang.viz.liveact.band.hand.towards
import io.peekandpoke.klang.viz.liveact.hands.HandBodies
import io.peekandpoke.klang.viz.liveact.hands.PlacedHand
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.Quaternion
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.Vector3

/**
 * A figure's two hands with fingers (KLANG-00495), drawn where the figure's hands are: the jointed hands of the
 * hands' page ([HandBodies]: capsules of dark lacquer, bronze joints), in place of the figure's own mittens, which are
 * hidden (their bone made tiny: the skin it carries shrinks into the wrist). They are the figure's, not an
 * instrument's: the band keeps them for as long as it plays, from song to song, whatever the figure plays.
 *
 * Each hand is held to the figure's hand bone (where the mitten was), its palm as the mitten's was turned, in the pose
 * the player has it hold this frame ([hold]; relaxed where it says nothing), eased over [HAND_EASE] seconds at the
 * quickest. A player who has a hand hold something turns that bone so the hand is turned as the thing asks
 * ([mount]): a stick, a mallet, the trumpet; what it holds then goes with the hand, wherever another pose takes the
 * bone ([heldFrame]).
 *
 * A string player says besides where it wants each hand on its instrument ([want]: the wrist, where the fingers go and
 * the palm faces, the pose, and how far: less while an idle skill takes the hand away): the fingers must be on the
 * strings, wherever the arm is. Once the figure is posed at last ([place]: after the looks, the hair and the breath),
 * each hand is drawn as far as the player has it on the instrument ([heldShare]: all of it while the figure's wrist
 * is where the player put it, less the farther away it is; none while the instrument is still to come, [arrived]) at
 * the wrist the player wished, and for the rest as the hand held to its bone: the fingers stay on their strings
 * where the arm, moved by the breath after it was solved, is off by a little ([PINNED] at most). How far a hand is
 * on the instrument changes over [HAND_EASE] seconds at the quickest, so it never jumps; the frame goes between the
 * two hands' turns the short way round (a slerp).
 * Known limit: a figure going from one strung instrument straight to another (none of today's scores has one) would
 * see its fingers turn in one frame to the next instrument's grip, nearly at the share they held the old one's, ease
 * off it over [HAND_EASE], and take it again as it comes (KLANG-00495, review of 2026-11-28).
 *
 * The hand is drawn as the player's wish has it, however far that bends from the forearm: the mitten was held within
 * a wrist's bend (`StringPlayer.aim`; the maintainer, 2026-11-16: "bent further it looked broken"), the jointed hand,
 * its wrist a bronze ball, reads well bent (KLANG-00495, the screenshots of 2026-11-28), and the fingers must stay on
 * the strings.
 *
 * The hands stand in the figure's scene, in the world's measure, made at their first placing (after the first song's
 * instruments: three.js numbers what is made in order); they are freed with the scene.
 */
class FigureHands(private val rig: Rig) {

    /** What the player wants of one hand this frame: in the world, [wrist], where the fingers go and the palm faces. */
    class Wish(val wrist: Vector3, val along: Vector3, val palm: Vector3, val pose: HandPose, val share: Double)

    /** The hand's bones, the figure's size: a hand as long as a person's of the figure's measure. */
    val skeleton = HandSkeleton(length = HandSkeleton.DEFAULT_LENGTH * rig.s)

    /**
     * How far what the hands are to hold has come (0 still to come, 1 in its place): an instrument that comes at a
     * change of song floats down into place, and the hands take it only as it gets there. Set by the band.
     */
    var arrived: Double = 1.0

    /** The hands' drawings: made at the first placing. */
    private var bodies: HandBodies? = null

    /** What is drawn of the hands, beside the figure in its scene; null before the first placing. */
    val drawn: Object3D? get() = bodies?.group

    /** This frame's wishes and holds, by side; none where the player said nothing. */
    private val wishes = mutableMapOf<Side, Wish>()
    private val holds = mutableMapOf<Side, HandPose>()

    /** How far each hand was on the instrument when last drawn, and when that was (the show's clock); none before. */
    private val held = mutableMapOf<Side, Double>()
    private var placedAt = Double.NaN

    /** How far each hand held what the player last had it hold, and that pose; none before. */
    private val holding = mutableMapOf<Side, Double>()
    private val lastHold = mutableMapOf<Side, HandPose>()

    /**
     * A hand on the instrument as the player wished it: its frame and its pose, and [shift], how far the wished wrist
     * was from the figure's (the world): the hand is drawn there, not at the figure's wrist (see [placed]).
     */
    private class Target(val basis: Basis, val pose: HandPose, val shift: Vector3)

    /** What each hand last held on the instrument (see [placed]); none before. */
    private val last = mutableMapOf<Side, Target>()

    /** Kept, so the frames' turns are not made anew per hand and frame. */
    private val matrix = mat4()
    private val freeTurn = quat()
    private val wishTurn = quat()

    /**
     * How each hand's frame is turned in its own bone's frame, as the mitten was: the hand along the bone, the palm as
     * the mitten's faced (at rest the arms hang, the palms toward the thighs; the figure's x is to its left: the left
     * palm faces -x).
     */
    private val inBone: Map<Side, Quaternion> = Side.entries.associateWith { side ->
        val palm = vec(-side.sign, 0.0, 0.0).applyQuaternion(rig.restTurn("hand$side").invert())
        val basis = handBasis(along = Vec3.Y, palm = palm.asVec3()) ?: Basis.IDENTITY

        turnOf(basis)
    }

    /** The player wants the [side] hand as [wish] says, this frame. */
    fun want(side: Side, wish: Wish) {
        wishes[side] = wish
    }

    /** The [side] hand holds [pose] this frame, where it is held to its bone; relaxed where nothing is said. */
    fun hold(side: Side, pose: HandPose) {
        holds[side] = pose
    }

    /**
     * Turns the figure's [side] hand bone, where it is, so that the hand held to it is turned as [basis] (in the
     * world): the hand's frame of [HandSkeleton], y along it toward the fingers, z out of the palm.
     */
    fun mount(side: Side, basis: Basis) {
        val name = "hand$side"
        val bone = turnOf(basis).multiply(inBone.getValue(side).clone().invert())
        val now = rig.bone(name).getWorldQuaternion(quat())

        rig.turnWorld(name, bone.multiply(now.invert()))
    }

    /** The [side] hand where it is held to its bone, as the figure is posed now: its wrist and its frame (the world). */
    fun heldFrame(side: Side): Pair<Vector3, Basis> {
        val name = "hand$side"
        val turn = rig.bone(name).getWorldQuaternion(quat()).multiply(inBone.getValue(side))

        return rig.at(name) to basisOf(turn)
    }

    /** How far the hands glow, 0 to 1, in the colour of the figure's eyes (see [HandBodies.glow]): taken at the next [place]. */
    var glow: Double = 0.0

    /** The glow's colour for a figure without eyes. */
    private val white = Three.addon.createColor(0xffffff)

    /**
     * Both hands drawn where the figure has them now, at [t] (the show's clock; call it once the figure is posed at
     * last), and the mittens hidden. The wishes and holds are used up: next frame the player says anew.
     */
    fun place(t: Double) {
        rig.update()

        val drawn = bodies ?: HandBodies(skeleton).also { made ->
            (rig.root.parent ?: error("The figure stands in no scene")).add(made.group)
            bodies = made
        }
        val since = t - placedAt
        val hands = Side.entries.map { side -> placed(side = side, since = since) }

        drawn.updatePlaced(hands = hands, frames = false)
        drawn.glow(color = rig.eyeColor ?: white, share = glow)
        wishes.clear()
        holds.clear()
        placedAt = t

        for (side in Side.entries) {
            val bone = rig.bone("hand$side")

            bone.scale.set(HIDDEN, HIDDEN, HIDDEN)
            bone.updateWorldMatrix(updateParents = false, updateChildren = true)
        }
    }

    /**
     * The [side] hand as it is drawn now: at the figure's wrist, as far as the player has it on the instrument, that
     * share eased from the last frame's, [since] seconds ago ([easedShare]); a frame without a wish eases off what the
     * hand last held. The rest of it is the hand held to its bone, holding what the player has it hold, eased alike.
     */
    private fun placed(side: Side, since: Double): PlacedHand {
        val (wrist, free) = heldFrame(side)
        val freePose = freePose(side = side, since = since)
        val wish = wishes[side]
        val wished = wish?.let { handBasis(along = it.along.asVec3(), palm = it.palm.asVec3()) }
        val want = if (wish == null || wished == null) {
            0.0
        } else {
            heldShare(wanted = wish.share * arrived, miss = wrist.distanceTo(wish.wrist), s = rig.s)
        }
        val before = held[side]
        val on = easedShare(before = before, want = want, since = since)
        val now = if (wish != null && wished != null) {
            val miss = wrist.distanceTo(wish.wrist)
            // no farther than [PINNED]: an arm the player takes off the instrument, toward an idle skill, is not
            // followed by a hand left behind on the neck. NaN-guard: a miss of no number moves nothing
            val most = PINNED * rig.s
            val k = if (!(miss >= 0.0)) 0.0 else if (miss > most) most / miss else 1.0
            val shift = vec().addScaledVector(wish.wrist, k).addScaledVector(wrist, -k)

            Target(basis = wished, pose = wish.pose, shift = shift)
        } else {
            null
        }
        val target = if (now == null) {
            last[side]
        } else {
            now.also { last[side] = it }
        }

        held[side] = on

        val basis = if (target == null) free else between(from = free, to = target.basis, share = on)
        val pose = if (target == null) freePose else freePose.towards(to = target.pose, share = on)
        // on the instrument the hand is where the player wished it, as far as it is held there: the arm was solved
        // for that wrist, but the breath, which comes after, widens the chest and moves the shoulders and the arms
        // with it, up to about a centimetre (measured in a show, 2026-12-06), as far as from one string to the next
        // (the maintainer, 2026-12-06: "the fingers move away from the string they hold down"); the hand stands off
        // the forearm by that much at most
        val origin = if (target == null) wrist else wrist.clone().addScaledVector(target.shift, on)

        return PlacedHand(pose = pose, side = side, origin = origin.asVec3(), basis = basis)
    }

    /**
     * The pose of the [side] hand where it is held to its bone: relaxed, as far toward what the player has it hold as
     * that has come ([arrived]), eased over [HAND_EASE] seconds; a frame without a hold eases off the last one.
     */
    private fun freePose(side: Side, since: Double): HandPose {
        val hold = holds[side]
        val pose = if (hold == null) {
            lastHold[side]
        } else {
            hold.also { lastHold[side] = it }
        }
        val share = easedShare(before = holding[side], want = if (hold == null) 0.0 else arrived, since = since)

        holding[side] = share

        return if (pose == null) RELAXED else RELAXED.towards(to = pose, share = share)
    }

    /** The frame [share] of the way from [from] to [to], turned the short way round. */
    private fun between(from: Basis, to: Basis, share: Double): Basis {
        freeTurn.setFromRotationMatrix(matrix.makeBasis(from.x.asVector3(), from.y.asVector3(), from.z.asVector3()))
        wishTurn.setFromRotationMatrix(matrix.makeBasis(to.x.asVector3(), to.y.asVector3(), to.z.asVector3()))
        freeTurn.slerp(wishTurn, share)

        return basisOf(freeTurn)
    }

    /** The turn whose frame is [basis]. */
    private fun turnOf(basis: Basis): Quaternion =
        quat().setFromRotationMatrix(matrix.makeBasis(basis.x.asVector3(), basis.y.asVector3(), basis.z.asVector3()))

    /** The frame of the turn [turn]. */
    private fun basisOf(turn: Quaternion): Basis {
        val along = vec(0.0, 1.0, 0.0).applyQuaternion(turn)
        val palm = vec(0.0, 0.0, 1.0).applyQuaternion(turn)

        return handBasis(along = along.asVec3(), palm = palm.asVec3()) ?: Basis.IDENTITY
    }

    private companion object {
        /** How small a mitten's bone is made: the skin it carries shrinks into the wrist (not to nothing: its normals). */
        const val HIDDEN = 0.01

        /**
         * The farthest a hand on the instrument is drawn from the figure's wrist, toward where the player wished it,
         * in the figure's measure (metres of the plain figure): the breath moves the arm by up to about a centimetre.
         */
        const val PINNED = 0.015

        /** A hand that holds nothing. */
        val RELAXED: HandPose = HandPreset.Relaxed.shape.pose()
    }
}

/** This three.js vector as a hand's. */
internal fun Vector3.asVec3(): Vec3 = Vec3(x = x, y = y, z = z)

/** This hand's vector as a three.js one. */
internal fun Vec3.asVector3(): Vector3 = vec(x, y, z)
