/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

/**
 * The lengths of one digit's bones, each a share of the hand's length (the wrist crease to the middle fingertip), from
 * one joint's centre to the next: the [metacarpal] (CMC to MCP), the [proximal] phalanx (MCP to PIP; the thumb's MCP
 * to IP), the [middle] phalanx (PIP to DIP; none for the thumb, 0) and the [distal] phalanx (DIP to the tip; the
 * thumb's IP to its tip).
 */
data class DigitBones(val metacarpal: Double, val proximal: Double, val middle: Double, val distal: Double) {

    /** The phalanges together: the digit's length from its knuckle (MCP) to its tip. */
    val phalanges: Double get() = proximal + middle + distal
}

/** The bones of the five digits, each a share of the hand's length ([DigitBones]). */
data class HandProportions(
    val thumb: DigitBones,
    val index: DigitBones,
    val middle: DigitBones,
    val ring: DigitBones,
    val little: DigitBones,
) {
    fun of(digit: Digit): DigitBones = when (digit) {
        Digit.Thumb -> thumb
        Digit.Index -> index
        Digit.Middle -> middle
        Digit.Ring -> ring
        Digit.Little -> little
    }

    companion object {
        /**
         * The link lengths of Buchholz, Armstrong and Goldstein, "Anthropometric data for describing the kinematics of
         * the human hand", Ergonomics 35(3), 1992, as shares of the hand's length. To verify: these numbers were
         * written down from memory (KLANG-00495); two searches for the paper's table (2026-11-27, webq) did not
         * reach it. A plausibility check: the middle finger's bones add up to 0.928, so its CMC lies 0.072 of the
         * hand (some 14 mm of a 19 cm hand) beyond the wrist, inside the carpus where the capitate meets it.
         */
        val BUCHHOLZ = HandProportions(
            thumb = DigitBones(metacarpal = 0.251, proximal = 0.196, middle = 0.0, distal = 0.158),
            index = DigitBones(metacarpal = 0.374, proximal = 0.265, middle = 0.143, distal = 0.097),
            middle = DigitBones(metacarpal = 0.373, proximal = 0.277, middle = 0.170, distal = 0.108),
            ring = DigitBones(metacarpal = 0.336, proximal = 0.259, middle = 0.165, distal = 0.107),
            little = DigitBones(metacarpal = 0.295, proximal = 0.206, middle = 0.117, distal = 0.093),
        )
    }
}
