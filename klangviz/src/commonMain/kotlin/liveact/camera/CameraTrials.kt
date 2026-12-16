/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.Switch
import io.peekandpoke.klang.viz.liveact.Switches

/**
 * The camera's tools for trials, as the address asks (KLANG-00547; each switch's entry in [Switch] says what it does):
 * read once, handed to the view, which makes of them what it did of the switches. The words stay words here: the
 * view reads them as before (a camera's place by its numbers, a side to see a head from, which stops the show with
 * an error at the frame that looks for a side it does not know).
 *
 * [still]: no choreography (`?still`). [move]: the kind of every round (`?move=circle`), null where the address
 * names none. [view]: the fixed camera (`?view=side`), `front` where none or an empty one is named. [cam]: where the
 * camera is held (`?cam=1.2,1.7,2.6`), null where it is not; [at]: what it looks at then (`?at=`), `0,1,0` where none
 * or an empty one is named. [head]: whose head is looked at (`?head=sirene`), null where none is; with it [from]
 * (`side` where none or an empty one), [down] (0 m), [far] (1.2 m) and [outline]. [shadowsOnly]: the band drawn as
 * its shadows only (`?shadowsonly`).
 */
data class CameraTrials(
    val still: Boolean = false,
    val move: String? = null,
    val view: String = FRONT,
    val cam: String? = null,
    val at: String = AT,
    val head: String? = null,
    val from: String = FROM,
    val down: Double = 0.0,
    val far: Double = 1.2,
    val outline: Boolean = false,
    val shadowsOnly: Boolean = false,
) {
    companion object {
        /** The fixed camera where the address names none: no fixed camera. */
        const val FRONT = "front"

        /** What a held camera looks at where the address names nothing. */
        const val AT = "0,1,0"

        /** The side a head is seen from where the address names none. */
        const val FROM = "side"

        /** The camera's tools for trials the address's [switches] ask for. */
        fun of(switches: Switches): CameraTrials = CameraTrials(
            still = switches.has(Switch.Still),
            move = switches[Switch.Move],
            view = switches[Switch.View].takeUnless { it.isNullOrEmpty() } ?: FRONT,
            cam = switches[Switch.Cam],
            at = switches[Switch.At].takeUnless { it.isNullOrEmpty() } ?: AT,
            head = switches[Switch.Head],
            from = switches[Switch.From].takeUnless { it.isNullOrEmpty() } ?: FROM,
            down = switches.double(Switch.Down) ?: 0.0,
            far = switches.double(Switch.Far) ?: 1.2,
            outline = switches.has(Switch.Outline),
            shadowsOnly = switches.has(Switch.ShadowsOnly),
        )
    }
}
