/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

/** The five digits of a hand: the thumb and the four fingers ([webXr]: the name WebXR gives it). */
enum class Digit(val webXr: String) {
    Thumb("thumb"),
    Index("index-finger"),
    Middle("middle-finger"),
    Ring("ring-finger"),
    Little("pinky-finger");

    companion object {
        /** The four fingers, from the index to the little finger. */
        val FINGERS: List<Digit> = listOf(Index, Middle, Ring, Little)
    }
}

/**
 * The 25 joints of a hand, as WebXR Hand Input names them (the only common set with a metacarpal for each finger and
 * the thumb's bones named rightly; a superset of MediaPipe's 21 landmarks; verified in three.js 0.186's
 * `XRHandPrimitiveModel.js`). As in WebXR, a joint lies at the base of the bone it is named after: a finger's
 * metacarpal joint at its carpometacarpal joint (CMC) in the palm, its proximal at the knuckle (MCP), its
 * intermediate at the middle joint (PIP), its distal at the last joint (DIP), its tip at the end of the finger. The
 * thumb has no intermediate: its metacarpal joint is the saddle (CMC), its proximal the MCP, its distal the IP.
 *
 * [digit]: whose joint it is (none for the wrist); [parent]: the joint before it toward the wrist (none for the
 * wrist); the bone of a joint runs from its parent to it.
 */
enum class HandJoint(val webXrName: String, val digit: Digit?, val parent: HandJoint?) {
    Wrist("wrist", null, null),

    ThumbMetacarpal("thumb-metacarpal", Digit.Thumb, Wrist),
    ThumbProximal("thumb-phalanx-proximal", Digit.Thumb, ThumbMetacarpal),
    ThumbDistal("thumb-phalanx-distal", Digit.Thumb, ThumbProximal),
    ThumbTip("thumb-tip", Digit.Thumb, ThumbDistal),

    IndexMetacarpal("index-finger-metacarpal", Digit.Index, Wrist),
    IndexProximal("index-finger-phalanx-proximal", Digit.Index, IndexMetacarpal),
    IndexIntermediate("index-finger-phalanx-intermediate", Digit.Index, IndexProximal),
    IndexDistal("index-finger-phalanx-distal", Digit.Index, IndexIntermediate),
    IndexTip("index-finger-tip", Digit.Index, IndexDistal),

    MiddleMetacarpal("middle-finger-metacarpal", Digit.Middle, Wrist),
    MiddleProximal("middle-finger-phalanx-proximal", Digit.Middle, MiddleMetacarpal),
    MiddleIntermediate("middle-finger-phalanx-intermediate", Digit.Middle, MiddleProximal),
    MiddleDistal("middle-finger-phalanx-distal", Digit.Middle, MiddleIntermediate),
    MiddleTip("middle-finger-tip", Digit.Middle, MiddleDistal),

    RingMetacarpal("ring-finger-metacarpal", Digit.Ring, Wrist),
    RingProximal("ring-finger-phalanx-proximal", Digit.Ring, RingMetacarpal),
    RingIntermediate("ring-finger-phalanx-intermediate", Digit.Ring, RingProximal),
    RingDistal("ring-finger-phalanx-distal", Digit.Ring, RingIntermediate),
    RingTip("ring-finger-tip", Digit.Ring, RingDistal),

    LittleMetacarpal("pinky-finger-metacarpal", Digit.Little, Wrist),
    LittleProximal("pinky-finger-phalanx-proximal", Digit.Little, LittleMetacarpal),
    LittleIntermediate("pinky-finger-phalanx-intermediate", Digit.Little, LittleProximal),
    LittleDistal("pinky-finger-phalanx-distal", Digit.Little, LittleIntermediate),
    LittleTip("pinky-finger-tip", Digit.Little, LittleDistal);

    companion object {
        /** A digit's joints from the palm to its tip: four for the thumb, five for a finger. */
        fun of(digit: Digit): List<HandJoint> = entries.filter { it.digit == digit }

        /** A digit's tip. */
        fun tipOf(digit: Digit): HandJoint = of(digit).last()
    }
}
