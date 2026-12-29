/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.dress

import io.peekandpoke.klang.viz.liveact.smooth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Sirene's eyes in her shadow (`?eyes=shadow`, KLANG-00478): where the front lamp would throw her eyes onto the
 * surface that takes the band's shadows, and how they come up there and go.
 *
 * The lamp throws a point onto an upright surface (the wall, or the surface behind the fence: both stand across the
 * stage, at one place along z) where the line from the lamp through the point meets it: the lamp's place plus the way
 * from the lamp to the point, [scale] times over. So her shadow and the eyes in it are [scale] times her size, and
 * move with her as her shadow does.
 *
 * They come by a share from 0 (none in her shadow) to 1 (there in full): the shadow's eyes fade in over the last
 * [CROSS] of it ([wall]), eased. Her face keeps its eyes all the while: the shadow's are more eyes, not hers gone over
 * (the maintainer, 2026-12-21: "Sirene must always keep her real eyes. Even when the shadows / ghosts show
 * 'additional' eyes"; until then her face's eyes went out as the shadow's came, the wish of 2026-11-20).
 *
 * They come only while she looks away from the surface that takes her shadow ([facing]; the maintainer,
 * 2026-11-21: "the eyes should only appear in the shadows when Sirene looks away from the fence / backdrop ... no
 * matter where the camera is"; before that it went by the camera). Turned toward it, there are none in her shadow, also
 * while the lamp is on. That goes for her head and for her body ([turnedAway]): on her way to the fence she may look
 * back over her shoulder, and seen from the audience that is still her back (the maintainer, 2026-12-29: "when ... she
 * moves towards the fence, back to the camera, then there should be no 'eyes' in the ghosts").
 */
object EyesInShadow {
    /** The share of the way the shadow's eyes take to fade in, at its end. */
    const val CROSS = 0.6

    /**
     * She looks a way while her face points no more than [TOWARD] off it, and no more once it points more than
     * [AWAY] off it, both in radians (75 and 88 degrees), seen from above; between the two it stays as it was, so
     * the eyes do not flutter where she stands at the edge. Wide on purpose: she looks away from the surface behind
     * her wherever she does not look toward it (they were 50 and 65 while the rule went by the camera, and the eyes
     * came only sometimes).
     */
    const val TOWARD = 75 * PI / 180
    const val AWAY = 88 * PI / 180

    /**
     * The same two for her body ([turnedAway]): walking across the stage, her side to the audience, she still counts
     * as looking away from the fence while her head does; past [BODY_AWAY] her back is to the audience. In radians
     * (95 and 110 degrees).
     */
    const val BODY_TOWARD = 95 * PI / 180
    const val BODY_AWAY = 110 * PI / 180

    /**
     * Whether she looks a given way (for the eyes: straight away from the surface behind her): her face points along
     * ([faceX], [faceZ]) and the way is ([toX], [toZ]), both across the stage and along it (how long they are does
     * not count). [was]: whether
     * she did the frame before; it stays where the two are between [toward] and [away] apart ([TOWARD] and [AWAY]
     * unless given), or where a way has no length or is no number.
     */
    fun facing(
        was: Boolean,
        faceX: Double,
        faceZ: Double,
        toX: Double,
        toZ: Double,
        toward: Double = TOWARD,
        away: Double = AWAY,
    ): Boolean {
        val lengths = hypot(faceX, faceZ) * hypot(toX, toZ)

        // NaN-guard: a way of no number or no length says nothing
        if (lengths != lengths || lengths <= 0.0) {
            return was
        }

        val cosine = (faceX * toX + faceZ * toZ) / lengths

        return when {
            cosine >= cos(toward) -> true
            cosine < cos(away) -> false
            else -> was
        }
    }

    /**
     * Whether her body is turned away from the surface behind her, by the way it points ([bodyX], [bodyZ]) against the
     * way straight away from the surface ([toX], [toZ]); [was]: whether it was the frame before (see [facing]).
     */
    fun turnedAway(was: Boolean, bodyX: Double, bodyZ: Double, toX: Double, toZ: Double): Boolean =
        facing(was = was, faceX = bodyX, faceZ = bodyZ, toX = toX, toZ = toZ, toward = BODY_TOWARD, away = BODY_AWAY)

    /**
     * How many times its way from the lamp a point at [eyeZ] is thrown, by a lamp at [lampZ], onto a surface at
     * [planeZ] (all along z, in metres): more than 1 where the surface lies behind the point, seen from the lamp.
     * Null where the lamp throws no shadow of the point there: the surface before the point or behind the lamp, or
     * the point level with the lamp (no finite number).
     */
    fun scale(lampZ: Double, eyeZ: Double, planeZ: Double): Double? {
        val k = (planeZ - lampZ) / (eyeZ - lampZ)

        // no finite number (the point level with the lamp, or NaN), or the surface not behind the point
        if (!k.isFinite() || k <= 1.0) {
            return null
        }

        return k
    }

    /**
     * Whether her eyes want to be in her shadow (1) or in her face (0): with the front lamp on ([on], 0 or 1), or in a
     * ghost ([ghosts] from a half on), but not where the stage has gone dark for the glow ([dark] from a half on), and
     * only as far as the scenery behind lets the band's shadows show ([screen], 0 to 1: never onto a land still seen,
     * never into space).
     */
    fun shown(on: Double, ghosts: Double, dark: Double, screen: Double): Double {
        val inGhost = if (ghosts >= 0.5) 1.0 else 0.0
        // where the stage has gone dark for the glow there is no shadow to be in: the eyes stay in her face
        val lit = if (dark >= 0.5) 0.0 else 1.0

        // NaN-guard: a screen of no number lets them nowhere
        val allowed = if (screen > 0.0) screen.coerceAtMost(1.0) else 0.0

        return maxOf(on, inGhost) * lit * allowed
    }

    /** How brightly her eyes shine in her shadow at [share] of the crossing: not at all up to 1 - [CROSS], fully at 1. */
    fun wall(share: Double): Double = smooth((share - (1.0 - CROSS)) / CROSS)
}
