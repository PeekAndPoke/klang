/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.figure

import io.peekandpoke.klang.viz.liveact.X_AXIS
import io.peekandpoke.klang.viz.liveact.Y_AXIS
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.asSkinnedMesh
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.klang.workshop.threejs.lengthSq
import io.peekandpoke.klang.workshop.threejs.worldToLocal
import kotlin.math.max
import kotlin.math.min

/**
 * The legs and feet of [rig] as the walk model needs them ([WalkBody], KLANG-00500): the left hip, knee and ankle at rest,
 * and the sole measured from the skin itself (the foot's bone has no tip in the figures' files): every point of the
 * skin that goes mostly with the left foot's bone, seen along the foot from the ankle; the lowest of them is the sole,
 * the farthest back and ahead near it its heel and its tip. Where the skin has no such points: the plain figure's
 * foot in the figure's size.
 */
fun walkBodyOf(rig: Rig): WalkBody {
    val pivot = rig.restStart("hips")
    val hip = rig.restStart("kneeL")
    // the shin's bone starts at the knee
    val knee = rig.restStart("ankleL")
    val ankle = rig.ankle.getValue(Side.L)
    val ahead = vec(0.0, 1.0, 0.0).applyQuaternion(rig.restTurn("toeL"))

    ahead.y = 0.0

    if (ahead.lengthSq() < 1e-8) {
        ahead.set(0.0, 0.0, 1.0)
    }

    ahead.normalize()

    val points = mutableListOf<Pair<Double, Double>>()

    rig.root.updateWorldMatrix(updateParents = true, updateChildren = true)
    rig.root.traverse { o ->
        val mesh = o.asSkinnedMesh ?: return@traverse
        val skeleton: dynamic = mesh.asDynamic().skeleton
        val bones: dynamic = skeleton.bones
        val count = bones.length.unsafeCast<Int>()
        val foot = (0 until count).firstOrNull { bones[it].name.unsafeCast<String>() == "toeL" } ?: return@traverse
        val attributes: dynamic = mesh.asDynamic().geometry.attributes
        val position: dynamic = attributes.position
        val index: dynamic = attributes.skinIndex
        val weight: dynamic = attributes.skinWeight

        if (index == null || weight == null) {
            return@traverse
        }

        val n = position.count.unsafeCast<Int>()
        val p = vec()

        for (i in 0 until n) {
            var w = 0.0

            if (index.getX(i).unsafeCast<Int>() == foot) {
                w += weight.getX(i).unsafeCast<Double>()
            }

            if (index.getY(i).unsafeCast<Int>() == foot) {
                w += weight.getY(i).unsafeCast<Double>()
            }

            if (index.getZ(i).unsafeCast<Int>() == foot) {
                w += weight.getZ(i).unsafeCast<Double>()
            }

            if (index.getW(i).unsafeCast<Int>() == foot) {
                w += weight.getW(i).unsafeCast<Double>()
            }

            if (w < FOOT_SHARE) {
                continue
            }

            // at rest the skin is where it was made: the mesh's own place, in the world, in the figure's space
            p.set(position.getX(i).unsafeCast<Double>(), position.getY(i).unsafeCast<Double>(), position.getZ(i).unsafeCast<Double>())
            mesh.localToWorld(p)
            rig.root.worldToLocal(p)

            val along = (p.x - ankle.x) * ahead.x + (p.z - ankle.z) * ahead.z

            points.add(Pair(along, p.y))
        }
    }

    val s = rig.s

    if (points.size < MIN_POINTS) {
        return WalkBody(
            s = s,
            hipsPivot = Point3(x = pivot.x, y = pivot.y, z = pivot.z),
            hip = Point3(x = hip.x, y = hip.y, z = hip.z),
            knee = Point3(x = knee.x, y = knee.y, z = knee.z),
            ankle = Point3(x = ankle.x, y = ankle.y, z = ankle.z),
            heelBack = PLAIN_HEEL * s,
            tipAhead = PLAIN_TIP * s,
            ballAhead = PLAIN_TIP * s,
            soleY = 0.0,
        )
    }

    val sole = points.minOf { it.second }
    val near = points.filter { it.second < sole + SOLE_BAND * s }
    val heel = max(0.0, -near.minOf { it.first })
    val tip = max(0.0, near.maxOf { it.first })

    return WalkBody(
        s = s,
        hipsPivot = Point3(x = pivot.x, y = pivot.y, z = pivot.z),
        hip = Point3(x = hip.x, y = hip.y, z = hip.z),
        knee = Point3(x = knee.x, y = knee.y, z = knee.z),
        ankle = Point3(x = ankle.x, y = ankle.y, z = ankle.z),
        heelBack = heel,
        tipAhead = tip,
        ballAhead = tip,
        soleY = min(sole, ankle.y),
    )
}

/**
 * The left arm of [rig] as a walk swings it ([WalkArm]): the shoulder at rest, the upper arm and the forearm from the
 * bones' starts (the bone `elbowL` starts at the shoulder, `wristL` at the elbow, `handL` at the wrist).
 */
fun walkArmOf(rig: Rig): WalkArm {
    val shoulder = rig.restStart("elbowL")
    val elbow = rig.restStart("wristL")
    val wrist = rig.restStart("handL")

    return WalkArm(
        shoulder = Point3(x = shoulder.x, y = shoulder.y, z = shoulder.z),
        upper = shoulder.distanceTo(elbow),
        fore = elbow.distanceTo(wrist),
    )
}

/** How much of a skin's point must go with the foot's bone for it to count as the foot's. */
private const val FOOT_SHARE = 0.5

/** Fewer points of the foot than this: no foot measured. */
private const val MIN_POINTS = 12

/** How high above the lowest point the sole's points lie, in the figure's size. */
private const val SOLE_BAND = 0.012

/** The plain figure's foot: how far its sole reaches behind the ankle and ahead of it, in its size. */
private const val PLAIN_HEEL = 0.05
private const val PLAIN_TIP = 0.18

/**
 * [rig] walking as [pose] has it (from [Walker.at]), standing at [spot]: the root there, the hips moved and the body
 * answering ([walkHips]), each leg reaching its ankle with the knee ahead, each foot turned as the pose has it
 * (pointing its way, pitched about the ankle). Starts from the rest pose. The arms are the caller's: they hang where
 * the caller puts them, swinging with [WalkPose.swing].
 *
 * The figure's root must hang in the world itself (or in a group that is neither moved nor turned): the spot and the
 * feet are places in the world, the feet's turns world turns.
 */
fun Rig.walk(pose: WalkPose, spot: FloorSpot) {
    root.position.set(spot.x, 0.0, spot.z)
    root.rotation.y = spot.heading
    reset()
    update()
    walkHips(rig = this, motion = pose.hips, shoulders = -HipMotion.SHOULDERS * pose.swing)

    for ((side, foot) in pose.feet) {
        val name = "toe$side"

        foot(side, vec(foot.ankle.x, foot.ankle.y, foot.ankle.z), dir(0.2 * side.sign, 0.0, 1.0))

        // the foot's bone as it is at rest against the figure, turned to point the foot's way and pitched: toes up
        // turn the bone about the figure's left axis backward (three.js: about x, positive tips ahead down)
        val wanted = quat().setFromAxisAngle(Y_AXIS, foot.yaw)
            .multiply(quat().setFromAxisAngle(X_AXIS, -foot.pitch))
            .multiply(restTurn(name))
        val now = bone(name).getWorldQuaternion(quat())

        turnWorld(name, wanted.multiply(now.invert()))
    }
}
