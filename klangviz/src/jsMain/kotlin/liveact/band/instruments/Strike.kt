/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments

import io.peekandpoke.klang.viz.liveact.Timed
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.around
import io.peekandpoke.klang.viz.liveact.band.figure.FigureHands
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.figure.asVec3
import io.peekandpoke.klang.viz.liveact.band.figure.asVector3
import io.peekandpoke.klang.viz.liveact.band.hand.HandPose
import io.peekandpoke.klang.viz.liveact.band.hand.HeldLine
import io.peekandpoke.klang.viz.liveact.band.hand.gripBasis
import io.peekandpoke.klang.viz.liveact.band.hand.heldLine
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.smooth
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.applyAxisAngle
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.crossVectors
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.dot
import io.peekandpoke.klang.workshop.threejs.getWorldPosition
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.klang.workshop.threejs.lengthSq
import io.peekandpoke.klang.workshop.threejs.lerp
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Striking with a stick or a mallet: where its tip is between two hits, and the arm that holds it. Shared by
// everyone who hits something.

/** How far the wrist snaps down into a hit, in radians against the forearm ([strokeAt]'s bend as the tip lands). */
const val HIT_SNAP = 0.14

/** One hit of one hand: when, where the tip lands (in the figure's space), and how hard (0 to 1). */
interface Stroke : Timed {
    val at: Vector3
    val v: Double
}

/** A stick at one moment: where its [tip] is, how the wrist is bent, how high it is lifted, and where it aims. */
class StickPose(val tip: Vector3, val bend: Double, val lift: Double, val aim: Vector3)

/**
 * A stick at [t], for one hand's hits [list] (sorted by time): where its tip is and how the wrist is bent. On the
 * head at each hit; after it a small bounce, idling low; before the next the wind-up, and on the way the tip
 * travels to the next place.
 *
 * [rest]: where the tip idles when there is no hit at all. [home]: a place in front of this arm's shoulder; the tip
 * is pulled back toward it as it rises. [height]: a full stroke's height. [windup]: how long before a hit it
 * starts, in seconds. [hover]: the idle height, as a share of [height].
 */
fun strokeAt(
    list: List<Stroke>,
    t: Double,
    rest: Vector3,
    home: Vector3,
    height: Double,
    windup: Double = 0.34,
    hover: Double = 0.16,
): StickPose {
    val (before, after) = list.around(t)
    val from = before?.at ?: rest
    val to = after?.at ?: from
    val gap = if (before != null && after != null) after.t - before.t else 1.0
    val since = if (before != null) t - before.t else 9.0
    val until = if (after != null) after.t - t else 9.0

    val move = if (from === to) 1.0 else smooth((gap - until) / max(0.05, gap * 0.8))
    val aim = from.clone().lerp(to, move)

    val window = min(gap, windup)
    val p = if (after != null && until < window) 1 - until / window else 0.0
    val strength = if (after != null) 0.45 + 0.55 * after.v else 0.0
    val idle = hover * (1 - exp(-since / 0.05))
    val lift = idle * (1 - p * p * p * p) + strength * min(1.0, window / windup) * sin(PI * p * p)

    val toward = vec(home.x - aim.x, 0.0, home.z - aim.z)

    if (toward.lengthSq() < 1e-6) {
        toward.set(0.0, 0.0, -1.0)
    }

    toward.normalize()

    val tip = aim.clone().add(vec(0.0, height * lift, 0.0)).addScaledVector(toward, 0.18 * height * lift)
    // the wrist's bend against the forearm: cocked up a little in the wind-up, snapped down a little into the hit
    val snap = max(exp(-since / 0.06), p.pow(8))
    val bend = 0.42 * lift - HIT_SNAP * snap

    return StickPose(tip = tip, bend = bend, lift = lift, aim = aim)
}

/**
 * The arm [side] of [rig] holds a stick whose tip is at [tip] (the figure's space). The hand stays in line with
 * the forearm but for the wrist's [bend]: the forearm and the stick are one long bone from the elbow to the tip,
 * the upper arm and that bone reach for the tip, and the wrist lies on that bone. The stick is [length] long, held at
 * [grip] of its length from the tip; [reach] is how far the hand holds it from the tip (unless given, that far: a
 * hand with two mallets reaches for the place between their heads, [tip], from a little nearer). [pole] (a world
 * direction) is where the elbow bends to.
 *
 * A hand with fingers holds the stick ahead of its wrist ([lead]: how far, along the stick; see [StickHold]): the
 * forearm and the stick are then one bone from the elbow to the tip that much longer. What comes back is the place on
 * the stick that far ahead of the wrist, where the fingers hold it (in the world); the hand takes the stick there with
 * [gripStick], which places the arm anew, and the player sets the stick from there.
 *
 * [elbow] (in the world, from [elbowFor]): where the elbow stays, unless the arm reaches for the tip as a whole. A
 * drummer's elbow hardly moves in a stroke (the maintainer, 2026-12-14: "move the elbow forward and it looks like
 * stabbing, move it backwards and it looks like cutting"): the forearm turns about it and the wrist cocks, and the
 * forearm and the stick point at [tip] from there, as far as they are long.
 */
fun holdStick(
    rig: Rig,
    side: Side,
    tip: Vector3,
    bend: Double,
    length: Double,
    pole: Vector3,
    grip: Double = 0.72,
    reach: Double = length * grip,
    lead: Double = 0.0,
    elbow: Vector3? = null,
): Vector3 {
    val tipWorld = rig.root.localToWorld(tip.clone())
    val arm = ArmToTip(rig = rig, side = side, tipWorld = tipWorld, bend = bend, held = reach + lead, pole = pole)
    // a given elbow is kept at the upper arm's length from the shoulder (a blend of two elbows lies short of it), and
    // the arm bends toward it itself, so the arm's reach puts the elbow exactly there
    val bent = if (elbow == null) {
        arm.elbow
    } else {
        arm.shoulder.clone().add(elbow.clone().sub(arm.shoulder).normalize().multiplyScalar(arm.upper))
    }
    val bendTo = if (elbow == null) pole else bent.clone().sub(arm.shoulder)
    val reached = if (elbow == null) arm.reached else bent.clone().addScaledVector(tipWorld.clone().sub(bent).normalize(), arm.whole)
    val fore = arm.fore
    val off = arm.off

    val along = reached.clone().sub(bent).normalize()
    val axis = vec().crossVectors(along, Y_AXIS)

    if (axis.lengthSq() > 1e-6) {
        along.applyAxisAngle(axis.normalize(), -off)
    }

    rig.hand(side, bent.clone().addScaledVector(along, fore), bendTo)

    val hand = rig.bone("hand$side")
    val at = hand.getWorldPosition(vec())
    val d = reached.clone().sub(at).normalize()
    val points = vec(0.0, 1.0, 0.0).applyQuaternion(hand.getWorldQuaternion(quat()))

    rig.turnWorld("hand$side", quat().setFromUnitVectors(points, d))

    return at.addScaledVector(d, lead)
}

/**
 * Where the elbow of the arm [side] of [rig] is while that arm holds a stick with its tip at [tip] (the figure's
 * space), as [holdStick] reaches for it with the same [bend], [length], [pole], [grip], [reach] and [lead]: in the
 * world, the figure as it is posed now. A drummer asks it for the tip down on the head, and keeps the elbow there
 * through the stroke ([holdStick]'s elbow).
 */
fun elbowFor(
    rig: Rig,
    side: Side,
    tip: Vector3,
    bend: Double,
    length: Double,
    pole: Vector3,
    grip: Double = 0.72,
    reach: Double = length * grip,
    lead: Double = 0.0,
): Vector3 {
    val tipWorld = rig.root.localToWorld(tip.clone())

    return ArmToTip(rig = rig, side = side, tipWorld = tipWorld, bend = bend, held = reach + lead, pole = pole).elbow
}

/**
 * The arm [side] of [rig] reaching for a tip at [tipWorld] as one bone from the elbow to the tip: the forearm, and
 * the stick held [held] ahead of the wrist with the wrist bent by [bend]; the elbow bending toward [pole]. Where the
 * shoulder is ([shoulder]) and how long the upper arm and the forearm are ([upper], [fore]); how long that bone is
 * ([whole]), how far it turns off the forearm ([off]), and where the elbow ([elbow]) and the tip as reached
 * ([reached]) are, in the world.
 */
private class ArmToTip(rig: Rig, side: Side, tipWorld: Vector3, bend: Double, held: Double, pole: Vector3) {
    val shoulder: Vector3 = rig.at("elbow$side")
    val upper: Double
    val fore: Double
    val whole: Double
    val off: Double
    val elbow: Vector3
    val reached: Vector3

    init {
        val elbowNow = rig.at("wrist$side")

        upper = shoulder.distanceTo(elbowNow)

        fore = elbowNow.distanceTo(rig.at("hand$side"))
        whole = sqrt(fore * fore + held * held + 2 * fore * held * cos(bend))
        off = asin(min(1.0, max(-1.0, held * sin(bend) / whole)))

        val line = tipWorld.clone().sub(shoulder)
        val far = min(max(line.length(), abs(upper - whole) + 1e-3), (upper + whole) * 0.999)

        line.normalize()

        val cosine = (upper * upper + far * far - whole * whole) / (2 * upper * far)
        val out = pole.clone().addScaledVector(line, -pole.dot(line)).normalize()

        elbow = shoulder.clone().addScaledVector(line, upper * cosine).addScaledVector(out, upper * sqrt(max(0.0, 1 - cosine * cosine)))
        reached = shoulder.clone().addScaledVector(line, far)
    }
}

/**
 * How the [side] hand of [hands] holds a stick, a mallet or the like in [pose] (the figure's hands with fingers,
 * KLANG-00495): along [line], in the wrist's frame (unless given, the line the curled fingers leave for a stick, see
 * [heldLine]). [lead]: how far ahead of the wrist along that line the hand holds it, at the fulcrum (see [holdStick]).
 */
class StickHold(
    val hands: FigureHands,
    val side: Side,
    val pose: HandPose,
    val line: HeldLine = hands.skeleton.heldLine(pose = pose, side = side) ?: error("The pose leaves no line for a stick"),
) {
    val lead: Double = line.at.dot(line.along)
}

/**
 * The hand of [hold] takes its stick at [grip] (in the world: the place on the stick where the hand holds it, at its
 * fulcrum), the stick going [along] (in the world, toward its tip), the palm turned as near toward [palm] (a world
 * direction) as that allows ([gripBasis]): the arm reaches for the wrist where such a hand has it, the elbow bending
 * toward [pole], and the hand is held to its bone so turned ([FigureHands.mount]), in the hold's pose. What comes
 * back is where the hand holds the stick as the arm could reach it: [grip] where it reaches the wrist; the stick goes
 * through there. Where the frame cannot be made (the palm's wish along the stick), the hand is left as it is and
 * [grip] comes back.
 */
fun gripStick(rig: Rig, hold: StickHold, grip: Vector3, along: Vector3, palm: Vector3, pole: Vector3): Vector3 {
    val basis = gripBasis(held = hold.line.along, along = along.asVec3(), palm = palm.asVec3()) ?: return grip
    val inHand = (basis * hold.line.at).asVector3()
    val side = hold.side

    rig.hand(side = side, target = grip.clone().sub(inHand), pole = pole)
    hold.hands.mount(side = side, basis = basis)
    hold.hands.hold(side = side, pose = hold.pose)

    return rig.at("hand$side").add(inHand)
}
