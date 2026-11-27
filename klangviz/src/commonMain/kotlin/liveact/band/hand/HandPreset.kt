/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.hand

/**
 * The hand's shapes to start from ([shape]), each for something the band does with its hands. Plain data, a first
 * guess to tune by eye on the hands' page: each thumb was placed by a small search for the spot its grip asks for
 * (over the middle phalanges in the fist, beside the index's last bone for the pick); the grips follow the sources
 * named in KLANG-00495.
 */
enum class HandPreset(val label: String, val shape: HandShape) {
    /** Flat and open, the fingers a little apart, the thumb out to the side. */
    Open(
        label = "Open",
        shape = HandShape(
            index = FingerShape(spread = 0.3),
            middle = FingerShape(spread = 0.0),
            ring = FingerShape(spread = 0.3),
            little = FingerShape(spread = 0.4),
        ),
    ),

    /**
     * At rest, hanging: each finger a little more bent than the one before it toward the little finger (the
     * relaxed cascade), the thumb half round.
     */
    Relaxed(
        label = "Relaxed",
        shape = HandShape(
            thumb = ThumbShape(opposition = 0.35, flex = 0.2),
            index = FingerShape(curl = 0.22, spread = 0.1),
            middle = FingerShape(curl = 0.3),
            ring = FingerShape(curl = 0.36, spread = 0.1),
            little = FingerShape(curl = 0.42, spread = 0.15),
            cup = 0.3,
        ),
    ),

    /** Closed: every finger curled into the palm, the thumb across the index and the middle finger. */
    Fist(
        label = "Fist",
        shape = HandShape(
            thumb = ThumbShape(opposition = 0.95, flex = 0.45),
            index = FingerShape(curl = 1.0),
            middle = FingerShape(curl = 1.0),
            ring = FingerShape(curl = 1.0),
            little = FingerShape(curl = 1.0),
            cup = 1.0,
        ),
    ),

    /**
     * A drum stick in the matched grip (Yamaha's drum lessons): the fulcrum between the thumb's pad and the index's
     * second joint, the other three wrapped round the stick, its butt across the palm.
     */
    Stick(
        label = "Stick",
        shape = HandShape(
            thumb = ThumbShape(opposition = 0.25, flex = 0.4),
            index = FingerShape(curl = 0.6, hook = 0.1),
            middle = FingerShape(curl = 0.75),
            ring = FingerShape(curl = 0.8),
            little = FingerShape(curl = 0.85),
            cup = 0.6,
        ),
    ),

    /**
     * Two marimba mallets in the Stevens grip: the outer mallet between the middle and the ring finger, held by the
     * ring and the little finger wrapped round it; the inner mallet's end in the palm, pinched by the thumb and the
     * index.
     */
    Stevens(
        label = "Stevens",
        shape = HandShape(
            thumb = ThumbShape(opposition = 0.45, flex = 0.3),
            index = FingerShape(curl = 0.5, spread = 0.2),
            middle = FingerShape(curl = 0.45, spread = 0.6),
            ring = FingerShape(curl = 0.9, spread = 0.4),
            little = FingerShape(curl = 0.95),
            cup = 0.5,
        ),
    ),

    /**
     * A plectrum between the thumb's pad and the side of the curled index's last bone (the key pinch: the thumb
     * close to the index, hardly opposed), the other fingers loosely bent and a little apart.
     */
    Pick(
        label = "Pick",
        shape = HandShape(
            thumb = ThumbShape(opposition = 0.05, flex = 0.6),
            index = FingerShape(curl = 0.75),
            middle = FingerShape(curl = 0.45),
            ring = FingerShape(curl = 0.5, spread = 0.2),
            little = FingerShape(curl = 0.55, spread = 0.3),
            cup = 0.3,
        ),
    ),

    /**
     * A trumpet's valves (JMU Brass Pedagogy): the index, middle and ring fingertips down on the three caps, the
     * fingers arched, the little finger resting above; the thumb round under the lead pipe.
     */
    Valves(
        label = "Valves",
        shape = HandShape(
            thumb = ThumbShape(opposition = 0.9, flex = 0.25),
            index = FingerShape(curl = 0.45),
            middle = FingerShape(curl = 0.45),
            ring = FingerShape(curl = 0.45),
            little = FingerShape(curl = 0.2, spread = 0.3),
            cup = 0.2,
            dipRatio = 0.4,
        ),
    ),
}
