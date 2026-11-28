/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

// Going from one hand to another: a pose part of the way to another, and the frame of a hand from where its fingers
// go and where its palm faces (a hand on a figure, KLANG-00495).

/**
 * This pose [share] of the way to [to]: every angle in between, 0 this one, 1 [to] (held there). NaN-guard: a share
 * of no number is none.
 */
fun HandPose.towards(to: HandPose, share: Double): HandPose {
    // NaN-guard: a share of no number is none
    val w = if (share != share) 0.0 else share.coerceIn(0.0, 1.0)

    fun mix(a: Double, b: Double): Double = a * (1.0 - w) + b * w

    fun finger(a: FingerPose, b: FingerPose) = FingerPose(
        metacarpalFlex = mix(a.metacarpalFlex, b.metacarpalFlex),
        mcpFlex = mix(a.mcpFlex, b.mcpFlex),
        mcpAbduction = mix(a.mcpAbduction, b.mcpAbduction),
        pipFlex = mix(a.pipFlex, b.pipFlex),
        dipFlex = mix(a.dipFlex, b.dipFlex),
    )

    return HandPose(
        thumb = ThumbPose(
            cmcRadial = mix(thumb.cmcRadial, to.thumb.cmcRadial),
            cmcPalmar = mix(thumb.cmcPalmar, to.thumb.cmcPalmar),
            cmcRotation = mix(thumb.cmcRotation, to.thumb.cmcRotation),
            mcpFlex = mix(thumb.mcpFlex, to.thumb.mcpFlex),
            ipFlex = mix(thumb.ipFlex, to.thumb.ipFlex),
        ),
        index = finger(index, to.index),
        middle = finger(middle, to.middle),
        ring = finger(ring, to.ring),
        little = finger(little, to.little),
    )
}

/**
 * The frame of a hand whose fingers go [along] and whose palm faces [palm] (the wrist's frame, [HandSkeleton]): y
 * along, z the palm's part at right angles to it, x = y cross z (a proper frame, for either hand). Null where [along]
 * has no length, or the palm lies along it (or either is no number).
 */
fun handBasis(along: Vec3, palm: Vec3): Basis? {
    val length = along.length()

    // NaN-guard: a direction of no number gives no frame (the comparisons here and below are false for NaN)
    if (!(length > MIN_LENGTH)) {
        return null
    }

    val y = along * (1.0 / length)
    val across = palm - y * palm.dot(y)
    val width = across.length()

    if (!(width > MIN_LENGTH)) {
        return null
    }

    val z = across * (1.0 / width)

    return Basis(x = y.cross(z), y = y, z = z)
}

/** Below this a direction has no length to speak of. */
private const val MIN_LENGTH = 1e-9
