/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

/**
 * A finger's shape in three numbers: [curl], the gradual closing of all its joints together (0 straight, 1 closed
 * as far as it goes); [hook], the knuckle (MCP) held straight while the middle joint (PIP) bends (0 none, 1 the full
 * hook); [spread], the finger away from the middle finger (-1 pressed toward it, 0 beside it, 1 as far away as it
 * goes; the middle finger's away is toward the index). The two synergies of Santello, Flanders and Soechting 1998,
 * "Postural hand synergies for tool use" (J Neurosci, PMC6793309): the first, a gradual closing, and the second, a
 * hook, explain some 84 % of the grasps they recorded.
 */
data class FingerShape(val curl: Double = 0.0, val hook: Double = 0.0, val spread: Double = 0.0)

/**
 * The thumb's shape in two numbers: [opposition], the thumb brought round in front of the palm, its pad turned
 * toward the fingers (0 out to the side in the palm's plane, 1 fully opposed); [flex], its MCP and IP bent and the
 * metacarpal brought across the palm (0 straight, 1 as far as they go).
 */
data class ThumbShape(val opposition: Double = 0.0, val flex: Double = 0.0)

/**
 * A hand's shape: a few numbers that make its pose ([pose]). Each finger's [FingerShape] and the [thumb]'s
 * [ThumbShape]; for the whole hand [cup] (the metacarpals bent toward the palm at their bases, mostly the ring's and
 * the little finger's: the hollow of a fist) and [grip] (every finger and the thumb closed further, the rest of the
 * way: 0 as each says, 1 all closed), and [dipRatio], how far each last joint (DIP) bends for its middle joint (PIP).
 *
 * Every number is held within its range (0 to 1; a spread -1 to 1; a [dipRatio] 0 to 1); one of no number is 0 (a
 * [dipRatio] of no number is [DIP_RATIO]).
 */
data class HandShape(
    val thumb: ThumbShape = ThumbShape(),
    val index: FingerShape = FingerShape(),
    val middle: FingerShape = FingerShape(),
    val ring: FingerShape = FingerShape(),
    val little: FingerShape = FingerShape(),
    val cup: Double = 0.0,
    val grip: Double = 0.0,
    val dipRatio: Double = DIP_RATIO,
) {
    /** A finger's shape; the thumb has its own ([thumb]). */
    fun finger(digit: Digit): FingerShape = when (digit) {
        Digit.Thumb -> error("The thumb has a shape of its own")
        Digit.Index -> index
        Digit.Middle -> middle
        Digit.Ring -> ring
        Digit.Little -> little
    }

    /** The shape with [digit]'s [shape] in place of its own; the thumb has its own ([thumb]). */
    fun withFinger(digit: Digit, shape: FingerShape): HandShape = when (digit) {
        Digit.Thumb -> error("The thumb has a shape of its own")
        Digit.Index -> copy(index = shape)
        Digit.Middle -> copy(middle = shape)
        Digit.Ring -> copy(ring = shape)
        Digit.Little -> copy(little = shape)
    }

    /**
     * The pose this shape makes, held within [limits]:
     *
     * - a finger closes by its curl and the hand's grip together (`closed = curl + grip * (1 - curl)`): its knuckle
     *   bends `closed * (1 - hook)` of its range, its middle joint `closed + hook * (1 - closed)` of its range, its
     *   last joint [dipRatio] of the middle one's angle (Lin, Wu and Huang 2000, as cited by Neff and Seidel 2006:
     *   about 2/3);
     * - its metacarpal bends [cup] of its range at the base;
     * - it stands beside its neighbours, parallel to the middle finger, at spread 0 ([HandSkeleton.FAN] undone), and
     *   spread 1 takes it the whole of its abduction range further away;
     * - the thumb goes from out to the side ([THUMB_OPEN_RADIAL], [THUMB_OPEN_PALMAR]) to opposed
     *   ([THUMB_OPPOSED_RADIAL], [THUMB_OPPOSED_PALMAR]) by its opposition, turning about its own axis by up to
     *   [THUMB_OPPOSITION_TURN] as it goes (the coupled axial turn, to verify); it bends by its flex and the hand's grip
     *   together, its MCP and IP each that share of their range, and the metacarpal comes [THUMB_FLEX_SWING] across
     *   the palm with them.
     */
    fun pose(limits: HandLimits = HandLimits.DEFAULT): HandPose {
        val grip = share(this.grip)
        val k = if (dipRatio != dipRatio) DIP_RATIO else dipRatio.coerceIn(0.0, 1.0) // NaN-guard: the usual ratio

        fun fingerPose(digit: Digit): FingerPose {
            val shape = finger(digit)
            val range = limits.finger(digit)
            val curl = share(shape.curl)
            val hook = share(shape.hook)
            val closed = curl + grip * (1.0 - curl)
            val pip = range.pipFlex.max * (closed + hook * (1.0 - closed))
            val spread = signedShare(shape.spread)

            return FingerPose(
                metacarpalFlex = range.metacarpalFlex.max * share(cup),
                mcpFlex = range.mcpFlex.max * closed * (1.0 - hook),
                mcpAbduction = -HandSkeleton.FAN.getValue(digit) + spread * range.mcpAbduction.max * AWAY.getValue(digit),
                pipFlex = pip,
                dipFlex = k * pip,
            )
        }

        val opposition = share(thumb.opposition)
        val flex = share(thumb.flex)
        val bent = flex + grip * (1.0 - flex)

        return limits.clamp(
            HandPose(
                thumb = ThumbPose(
                    cmcRadial = lerp(from = THUMB_OPEN_RADIAL, to = THUMB_OPPOSED_RADIAL, share = opposition) - bent * THUMB_FLEX_SWING,
                    cmcPalmar = lerp(from = THUMB_OPEN_PALMAR, to = THUMB_OPPOSED_PALMAR, share = opposition),
                    cmcRotation = opposition * THUMB_OPPOSITION_TURN,
                    mcpFlex = bent * limits.thumb.mcpFlex.max,
                    ipFlex = bent * limits.thumb.ipFlex.max,
                ),
                index = fingerPose(Digit.Index),
                middle = fingerPose(Digit.Middle),
                ring = fingerPose(Digit.Ring),
                little = fingerPose(Digit.Little),
            )
        )
    }

    companion object {
        /** How far a last joint (DIP) bends for its middle joint (PIP): about 2/3 (Lin, Wu and Huang 2000). */
        const val DIP_RATIO = 0.67

        /** Which way is away from the middle finger, for each finger: radial (+1) or ulnar (-1). */
        val AWAY: Map<Digit, Double> = mapOf(
            Digit.Index to 1.0,
            Digit.Middle to 1.0,
            Digit.Ring to -1.0,
            Digit.Little to -1.0,
        )

        /** The thumb out to the side, at opposition 0: radially from the index line, and out of the palm's plane. */
        val THUMB_OPEN_RADIAL = deg(45.0)
        val THUMB_OPEN_PALMAR = deg(10.0)

        /** The thumb fully opposed, at opposition 1: nearer the index line, and far out of the palm's plane. */
        val THUMB_OPPOSED_RADIAL = deg(20.0)
        val THUMB_OPPOSED_PALMAR = deg(55.0)

        /**
         * The thumb's metacarpal's axial turn at full opposition: some 60 degrees (from memory, to verify: put down in
         * the research as Santello et al.'s, the exact source not named yet; [HandLimits.DEFAULT]).
         */
        val THUMB_OPPOSITION_TURN = deg(60.0)

        /** How far the thumb's metacarpal comes across the palm as it bends fully. To tune by eye. */
        val THUMB_FLEX_SWING = deg(30.0)

        /** [x] held to 0 to 1. NaN-guard: no number is 0. */
        private fun share(x: Double): Double = if (x != x) 0.0 else x.coerceIn(0.0, 1.0)

        /** [x] held to -1 to 1. NaN-guard: no number is 0. */
        private fun signedShare(x: Double): Double = if (x != x) 0.0 else x.coerceIn(-1.0, 1.0)

        private fun lerp(from: Double, to: Double, share: Double): Double = from + (to - from) * share
    }
}
