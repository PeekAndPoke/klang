/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.band.Cast
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.figure.asVec3
import io.peekandpoke.klang.viz.liveact.band.figure.asVector3
import io.peekandpoke.klang.viz.liveact.band.hand.Vec3
import io.peekandpoke.klang.viz.liveact.band.members.Members
import io.peekandpoke.klang.viz.liveact.measures.Shot
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion

/**
 * The close shots of the hands of everyone in [cast], by what they play (KLANG-00498); a strung instrument's mirrored
 * for one who plays it left-handed (their sheet's hand, `Member.hand`: Klaue).
 */
fun handLooksOf(cast: Cast): Map<Player, List<HandLook>> = buildMap {
    put(cast.drums.player, DRUM_HANDS)
    cast.marimba?.let { put(it.player, MARIMBA_HANDS) }
    cast.trumpet?.let { put(it.player, TRUMPET_HANDS) }
    cast.strings.forEach { seat ->
        put(seat.player, if (Members.of(seat.player).hand == Side.L) STRING_HANDS.map { it.mirrored() } else STRING_HANDS)
    }
}

/**
 * The camera on the hands of the players whose figures are [rigs] (KLANG-00498): it stands where the look puts it
 * against where the hands were as the shot began (and the player's turn then), and its aim follows them softly
 * ([SoftAim]).
 */
class HandShots(private val rigs: Map<Player, Rig>) {
    private val aim = SoftAim()

    /** Where the camera stands, and the hands' place as the shot began that it was set for (none yet). */
    private val stands = vec()
    private var standsFor: Vec3? = null

    /** The close shot [subject] at [t]. */
    fun shot(subject: Subject.OnHands, t: Double): Shot {
        val rig = rigs.getValue(subject.player)
        val look = subject.look
        val hands = when (look.aim) {
            HandAim.Left -> rig.at("handL")
            HandAim.Right -> rig.at("handR")
            HandAim.Both -> rig.at("handL").add(rig.at("handR")).multiplyScalar(0.5)
        }
        val at = aim.next(of = subject, t = t, hands = hands.asVec3())

        // set as the shot begins, and kept: a player who turns meanwhile does not swing the camera round
        if (aim.start !== standsFor) {
            stands.copy(aim.start.asVector3()).add(vec(look.from).applyQuaternion(rig.root.getWorldQuaternion(quat())))
            standsFor = aim.start
        }

        return Shot(pos = stands.clone(), at = at.asVector3(), fov = look.fov)
    }
}
