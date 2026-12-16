/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.notstrom

import io.peekandpoke.klang.viz.liveact.band.figure.CapturedPose
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.workshop.threejs.lerp
import io.peekandpoke.klang.workshop.threejs.quaternion

/** The bones of the arms: the ones named after the joints from the shoulder to the fingers. */
private fun isArm(bone: String): Boolean = ARM_BONES.any { bone.startsWith(it) }

private val ARM_BONES = listOf("shoulder", "elbow", "wrist", "hand", "finger", "thumb")

/**
 * Sets [rig] between the poses [a] and [b] as `blend` does, the arms ([isArm]) [arms] of the way to [b] and the rest
 * of the body [body] of it.
 */
internal fun blendApart(rig: Rig, a: CapturedPose, b: CapturedPose, body: Double, arms: Double) {
    for ((name, bone) in rig.bones) {
        bone.quaternion.copy(a.turns.getValue(name)).slerp(b.turns.getValue(name), if (isArm(name)) arms else body)
    }

    rig.bone("hips").position.copy(a.hips).lerp(b.hips, body)
    rig.update()
}
