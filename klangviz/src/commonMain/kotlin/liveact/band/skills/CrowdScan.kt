/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.skills

import io.peekandpoke.klang.viz.liveact.triggers.ChanceInSlots

/**
 * A slow scan of the crowd, at the moments its [timing] gives (KLANG-00566; the maintainer, 2026-12-20: "where she
 * slowly scans through the audience, left to right or right to left"): the head goes in one even pass over the
 * audience, from [wide] degrees to one side of straight ahead of the stage to [wide] degrees to the other, looking
 * [off] metres out from the stage's middle. Which way, the roll of the use's slot decides, so it is the same all
 * through a use and on every screen. One use is one pass: it begins as the use begins and ends as it ends.
 */
data class CrowdScan(
    override val timing: ChanceInSlots,
    val wide: Double,
    val off: Double,
) : TimedSkill {
    init {
        require(wide > 0 && wide <= 90) { "a scan goes from the stage out over the crowd, to 90 degrees a side at most: $wide" }
        require(off > 0) { "the scan looks out from the stage: $off m" }
    }

    override val rolls: Double get() = 16000.0

    /**
     * Where the scan looks at [t], in degrees from straight ahead of the stage, the audience's left negative (as
     * [crowdSpots] counts them): from one end to the other evenly over the use [t] lies in; null where the skill is
     * not in use. It goes by the time and the roll alone. [roll]: the member's own chance (see [usesAt]).
     */
    fun angleAt(t: Double, roll: (Double) -> Double): Double? {
        val own = own(roll)
        val span = timing.spanAt(t = t, roll = own) ?: return null

        if (t !in span) {
            return null
        }

        val through = (t - span.start) / (span.endInclusive - span.start)
        val way = if (own(timing.slotOf(t) + 0.5) < 0.5) 1.0 else -1.0

        return way * wide * (2 * through - 1)
    }
}
