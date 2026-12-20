/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.skills

import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.theatre.CrowdLight
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Where a member's head is asked to look at one moment, and how much: [share] from 0 (not at all) to 1 (all the
 * way), toward [at], a place in the world. [at] may be a live vector (the camera's place, which the show keeps up to
 * date): it is read when the head turns. [behind]: the place may lie behind the member (another member), and the
 * head turns toward it as far as a neck turns comfortably (`COMFORTABLE_YAW`), over the shoulder (not at one
 * straight behind); else the look lets go where the place is out of sight (see `headReach`). [still]: a stare, which
 * calms the nod and the wander while it lasts, as far as it is taken (the trumpet player's whole nod; a string
 * player's head's). [atWhen]: where a look that wanders lay at another moment (seconds on the show's clock), so that
 * a head lets go of it slowly where it wanders out of sight, as it lets go of one it turns away from (see
 * `Stroller.reach`); null for one that stays (the maintainer, 2026-12-16: "The backward movement has to always be
 * slower than the movement turning to"). The camera is the known exception: it moves on a flight, and a look at it
 * has no past of its own yet, so a camera that flies out of sight is still let go as fast as it goes (KLANG-00533,
 * the architecture round on the band's motion). How the head turns to it is the pose's own.
 */
class Look(
    val share: Double,
    val at: Vector3,
    val behind: Boolean = false,
    val still: Boolean = false,
    val atWhen: ((Double) -> Vector3)? = null,
)

/**
 * Where a look can go, built once by the band: the [camera]'s place (the vector the show keeps up to date), where a
 * member's eyes are now ([eyes], read when it is asked), the [crowd]'s spots (see [crowdSpots]), and where a member
 * looks who looks at nothing ([nowhere]: a place on the way down to the floor before them, as they stand and face
 * now: it reads the figure's root when it is asked, so a pose places its figure before it asks for its looks).
 */
class LookPlaces(
    val camera: Vector3,
    val eyes: (Player) -> Vector3,
    val crowd: List<CrowdLight>,
    val nowhere: (Player) -> Vector3,
)

/**
 * Where the skills of [who] ([skills], their sheet's) ask the head to look at [t]: one look for each timed skill in
 * use (see [usesAt]), the last on the sheet first, so each turns the head over the ones before it and the first on
 * the sheet has it (the rank, see [Skill]). Empty where none is in use. [roll]: the member's own chance under the
 * show's seed (`Show.own` with the member's salt); [places]: where a look can go.
 *
 * Only the skills that act in a player's pose answer here. The eye contact acts after the poses, where the two
 * look at each other (see `eyeContact`).
 */
fun lookAt(who: Player, skills: List<Skill>, t: Double, roll: (Double) -> Double, places: LookPlaces): List<Look> {
    return usesAt(skills = skills, t = t, roll = roll).asReversed().mapNotNull { used ->
        when (val skill = used.skill) {
            is CameraGlance -> Look(share = used.share, at = places.camera)

            is CameraStare -> Look(share = used.share, at = places.camera, still = true)

            is InwardStare -> Look(share = used.share, at = places.nowhere(who), still = true)

            is BandGlance -> Look(share = used.share, at = places.eyes(skill.whom(t = t, roll = roll, who = who)), behind = true)

            is CrowdScan -> when {
                places.crowd.isEmpty() -> null
                else -> {
                    // as high as the crowd's spots lie on average: over the heads of the middle rows
                    val high = places.crowd.sumOf { it.y } / places.crowd.size

                    // the use this moment lies in: a head that asks where the look lay a moment ago (`atWhen`) asks
                    // before the use began too, and is told where the pass begins
                    val span = skill.timing.spanAt(t = t, roll = skill.own(roll))

                    // where the scan lies at a moment: within its use; before it where it begins, after it where it ends
                    fun scanAt(at: Double): Vector3 {
                        val within = if (span == null) at else at.coerceIn(span.start, span.endInclusive)
                        val angle = (skill.angleAt(t = within, roll = roll) ?: 0.0) * PI / 180

                        return vec(x = skill.off * sin(angle), y = high, z = skill.off * cos(angle))
                    }

                    Look(share = used.share, at = scanAt(t), atWhen = ::scanAt)
                }
            }

            is CrowdGaze -> when {
                places.crowd.isEmpty() -> null
                else -> {
                    // where the gaze lies at a moment: on its way from one spot to the next, or on one
                    fun gazeAt(at: Double): Vector3 {
                        val move = skill.spotAt(t = at, roll = roll, spots = places.crowd.size)
                        val from = places.crowd[move.from]
                        val to = places.crowd[move.to]
                        val w = move.share

                        return vec(x = from.x + (to.x - from.x) * w, y = from.y + (to.y - from.y) * w, z = from.z + (to.z - from.z) * w)
                    }

                    Look(share = used.share, at = gazeAt(t), atWhen = ::gazeAt)
                }
            }
        }
    }
}
