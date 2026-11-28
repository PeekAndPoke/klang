/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.hand.Basis
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HandPreset
import io.peekandpoke.klang.viz.liveact.band.hand.HandSkeleton
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.hand.handBasis
import io.peekandpoke.klang.viz.liveact.band.hand.towards
import io.peekandpoke.klang.viz.liveact.disposeTree
import io.peekandpoke.klang.viz.liveact.hands.HandBodies
import io.peekandpoke.klang.viz.liveact.hands.PlacedHand
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.kraft.addons.threejs.js.Vector3

/**
 * A string player's two hands with fingers (KLANG-00495), drawn where the figure's hands are: the jointed hands of
 * the hands' page ([HandBodies]: capsules of dark lacquer, bronze joints), in place of the figure's own mittens,
 * which are hidden (their bone made tiny: the skin it carries shrinks into the wrist). They are the figure's, not an
 * instrument's: the band keeps them for as long as the figure plays a strung instrument, from song to song.
 *
 * Each frame the player says where it wants each hand on the instrument ([want]: the wrist, where the fingers go and
 * the palm faces, the pose, and how far: less while an idle skill takes the hand away); once the figure is posed at
 * last ([place]: after the looks, the hair and the breath), each hand is drawn at the figure's wrist, as far as the
 * player has it there ([heldShare]: all of it while the wrist is where the player put it, less the farther away it
 * is; none while the instrument is still to come, [arrived]), and for the rest as a relaxed hand along the figure's
 * own hand bone, its palm as the mitten's was turned. How far a hand is on the instrument changes over [HAND_EASE]
 * seconds at the quickest, so it never jumps; the frame goes between the two hands' turns the short way round (a
 * slerp). Known limit: a figure going from one strung instrument straight to another (none of today's scores has
 * one) would see its fingers turn in one frame to the next instrument's grip, nearly at the share they held the old
 * one's, ease off it over [HAND_EASE], and take it again as it comes (KLANG-00495, review of 2026-11-28).
 *
 * The hand is drawn as the player's wish has it, however far that bends from the forearm: the mitten was held within
 * a wrist's bend (`StringPlayer.aim`; the maintainer, 2026-11-16: "bent further it looked broken"), the jointed hand,
 * its wrist a bronze ball, reads well bent (KLANG-00495, the screenshots of 2026-11-28), and the fingers must stay on
 * the strings.
 *
 * The hands stand in the figure's scene, in the world's measure; [dispose] takes them out and frees them.
 */
class StringHands(private val rig: Rig) {

    /** What the player wants of one hand this frame: in the world, [wrist], where the fingers go and the palm faces. */
    class Wish(val wrist: Vector3, val along: Vector3, val palm: Vector3, val pose: HandPose, val share: Double)

    /** The hand's bones, the figure's size: a hand as long as a person's of the figure's measure. */
    val skeleton = HandSkeleton(length = HandSkeleton.DEFAULT_LENGTH * rig.s)

    /**
     * How far the instrument the hands play has come (0 still to come, 1 in its place): an instrument that comes at a
     * change of song floats down into place, and the hands take it only as it gets there. Set by the band.
     */
    var arrived: Double = 1.0

    private val bodies = HandBodies(skeleton)

    /** This frame's wishes, by side; none where the player said nothing. */
    private val wishes = mutableMapOf<Side, Wish>()

    /** How far each hand was on the instrument when last drawn, and when that was (the show's clock); none before. */
    private val held = mutableMapOf<Side, Double>()
    private var placedAt = Double.NaN

    /** A hand on the instrument as the player wished it: its frame and its pose. */
    private class Target(val basis: Basis, val pose: HandPose)

    /** What each hand last held on the instrument (see [placed]); none before. */
    private val last = mutableMapOf<Side, Target>()

    /** Kept, so the frames' turns are not made anew per hand and frame. */
    private val matrix = mat4()
    private val freeTurn = quat()
    private val wishTurn = quat()

    /**
     * Which way each mitten's palm faced in its own bone's frame: at rest the arms hang, the palms toward the thighs
     * (the figure's x is to its left: the left palm faces -x).
     */
    private val palmInBone: Map<Side, Vector3> = Side.entries.associateWith { side ->
        vec(-side.sign, 0.0, 0.0).applyQuaternion(rig.restTurn("hand$side").invert())
    }

    init {
        (rig.root.parent ?: error("The figure stands in no scene")).add(bodies.group)
        // none drawn until they are first placed
        bodies.updatePlaced(hands = emptyList(), frames = false)
    }

    /** The player wants the [side] hand as [wish] says, this frame. */
    fun want(side: Side, wish: Wish) {
        wishes[side] = wish
    }

    /**
     * Both hands drawn where the figure has them now, at [t] (the show's clock; call it once the figure is posed at
     * last), and the mittens hidden. The wishes are used up: next frame the player says anew.
     */
    fun place(t: Double) {
        rig.update()

        val since = t - placedAt
        val hands = Side.entries.map { side -> placed(side = side, since = since) }

        bodies.updatePlaced(hands = hands, frames = false)
        wishes.clear()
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
     * hand last held.
     */
    private fun placed(side: Side, since: Double): PlacedHand {
        val name = "hand$side"
        val wrist = rig.at(name)
        val turn = rig.bone(name).getWorldQuaternion(quat())
        val freeAlong = rig.axisOf(name)
        val freePalm = palmInBone.getValue(side).clone().applyQuaternion(turn)
        val free = handBasis(along = freeAlong.asVec3(), palm = freePalm.asVec3()) ?: Basis.IDENTITY
        val wish = wishes[side]
        val wished = wish?.let { handBasis(along = it.along.asVec3(), palm = it.palm.asVec3()) }
        val want = if (wish == null || wished == null) {
            0.0
        } else {
            heldShare(wanted = wish.share * arrived, miss = wrist.distanceTo(wish.wrist), s = rig.s)
        }
        val before = held[side]
        val on = easedShare(before = before, want = want, since = since)
        val now = if (wish != null && wished != null) Target(basis = wished, pose = wish.pose) else null
        val target = if (now == null) {
            last[side]
        } else {
            now.also { last[side] = it }
        }

        held[side] = on

        val basis = if (target == null) free else between(from = free, to = target.basis, share = on)
        val pose = if (target == null) RELAXED else RELAXED.towards(to = target.pose, share = on)

        return PlacedHand(pose = pose, side = side, origin = wrist.asVec3(), basis = basis)
    }

    /** The frame [share] of the way from [from] to [to], turned the short way round. */
    private fun between(from: Basis, to: Basis, share: Double): Basis {
        freeTurn.setFromRotationMatrix(matrix.makeBasis(from.x.asVector3(), from.y.asVector3(), from.z.asVector3()))
        wishTurn.setFromRotationMatrix(matrix.makeBasis(to.x.asVector3(), to.y.asVector3(), to.z.asVector3()))
        freeTurn.slerp(wishTurn, share)

        val along = vec(0.0, 1.0, 0.0).applyQuaternion(freeTurn)
        val palm = vec(0.0, 0.0, 1.0).applyQuaternion(freeTurn)

        return handBasis(along = along.asVec3(), palm = palm.asVec3()) ?: to
    }

    /** Takes the hands out of the scene and frees what they hold; the mittens show again from the next frame on. */
    fun dispose() {
        bodies.group.parent?.remove(bodies.group)
        bodies.group.disposeTree()
    }

    private companion object {
        /** How small a mitten's bone is made: the skin it carries shrinks into the wrist (not to nothing: its normals). */
        const val HIDDEN = 0.01

        /** A hand off the instrument. */
        val RELAXED: HandPose = HandPreset.Relaxed.shape.pose()

        fun Vector3.asVec3(): Vec3 = Vec3(x = x, y = y, z = z)

        fun Vec3.asVector3(): Vector3 = vec(x, y, z)
    }
}
