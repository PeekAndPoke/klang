/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * The one place that the [Desert] and the [Garden] are two answers to, so the two are known as a pair (KLANG-00537): where the
 * statue stands and how tall, the temple beside it, the two spots farther off (his pyramids, her trees), the blocks right
 * outside the fence, and the box and the way of the light in the air. What only one of them has stands in its own file: what
 * is broken, sunk, blown or in blossom.
 */
internal object TwinPlace {

    /** A spot in the world: how far off and round (radians, to the right of straight behind the stage), and how high what stands there. */
    open class Spot(val r: Double, val round: Double, val high: Double) {
        val x: Double get() = r * sin(round)
        val z: Double get() = -r * cos(round)
    }

    /** How far off the statue stands, in metres, and how far round to the left of straight behind the stage (radians). */
    const val STATUE_R = 1000.0
    const val STATUE_ROUND = -0.28

    /** Where the statue stands. */
    val STATUE_X = STATUE_R * sin(STATUE_ROUND)
    val STATUE_Z = -STATUE_R * cos(STATUE_ROUND)

    /**
     * How tall the statue stands, from its feet to the top of its head, in metres: nothing else there reaches half of
     * it. It stands on the ground itself; until 2026-12-30 on a plinth, 21 m high, then 10.5 (the maintainer: "remove
     * the foot under the statue ... or make it less bulky").
     */
    const val STATUE_HIGH = 135.0

    /**
     * The two spots farther off than the statue, to the right of straight behind the stage. The desert's pyramids stood at 1700
     * and 2400 m until 2026-12-17, when the dunes grew and hid them (the maintainer: "the pyramid in the dessert needs a new home").
     */
    val NEARER = Spot(r = 1150.0, round = 0.3, high = 67.0)
    val FARTHER = Spot(r = 1550.0, round = 0.5, high = 52.0)

    /** The temple's two rows of columns (how far toward the stage from the statue), and the columns of a row (x from the first). */
    val ROWS = listOf(-5.0, 25.0)
    const val COLUMNS = 7
    const val COLUMN_FIRST = 72.0
    const val COLUMN_STEP = 13.0

    /** A whole column, in metres. */
    const val COLUMN_HIGH = 38.0

    /** The temple's floor: how high, how wide (along its rows) and deep, and where its middle lies, to the right and toward the stage. */
    const val TEMPLE_FLOOR = 3.0
    const val TEMPLE_WIDE = COLUMN_STEP * COLUMNS + 12.0
    const val TEMPLE_DEEP = 46.0
    const val TEMPLE_X = COLUMN_FIRST + COLUMN_STEP * 3
    const val TEMPLE_Z = 10.0

    /** The temple's top: its floor, a whole column, a beam (4 m) on it. */
    const val TEMPLE_TOP = TEMPLE_FLOOR + COLUMN_HIGH + 4.0

    /**
     * How the carved blocks lie before the fence's back, and how wide one is, in metres. So they lie in the desert, half sunk; in
     * the garden at the same places, but level.
     */
    val BLOCKS = listOf(
        Lies(x = -24.0, y = 0.45, z = -20.5, turn = 0.35, roll = -0.14),
        Lies(x = -15.0, y = 0.05, z = -25.0, turn = -0.25, tip = 0.12, roll = 0.10),
        Lies(x = 15.5, y = -0.10, z = -22.5, turn = 0.30, tip = -0.25, roll = 0.06),
        Lies(x = 24.5, y = 0.50, z = -21.0, turn = -0.40, roll = 0.16),
        Lies(x = 35.0, y = 0.20, z = -26.0, turn = 0.20, roll = -0.10),
    )
    const val BLOCK_WIDE = 4.2

    /** Stands [part] where the statue stands, facing the stage's middle. */
    fun stand(part: Mesh) {
        part.position.set(STATUE_X, 0.0, STATUE_Z)
        part.rotation.y = atan2(-STATUE_X, -STATUE_Z)
        part.frustumCulled = false
    }

    /** The temple's floor. */
    fun templeFloor(): BufferGeometry = farBox(wide = TEMPLE_WIDE, high = TEMPLE_FLOOR, deep = TEMPLE_DEEP).also {
        it.translate(x = TEMPLE_X, y = TEMPLE_FLOOR / 2, z = TEMPLE_Z)
    }

    /** Column [i] of the row at [z], standing [high]. */
    fun templeColumn(i: Int, z: Double, high: Double): BufferGeometry = farCylinder(top = 2.0, bottom = 2.4, high = high, sides = 10).also {
        it.translate(x = COLUMN_FIRST + COLUMN_STEP * i, y = TEMPLE_FLOOR + high / 2, z = z)
    }

    /**
     * The light in the air there, which stands over the ridge behind the stage: its box, its way and its shadows are the
     * same, how thick the air is ([thick]) and of what colour ([light]) is each land's own. [thick] finds `in_` at hand: 1
     * inside the box, 0 at its edges and round the stage.
     */
    fun air(thick: String, light: String) = AirPlace(
        slope = 0.10,
        wide = 800.0,
        top = 240.0,
        front = -45.0,
        back = -1450.0,
        shadeX = 820.0,
        shadeFoot = -148.0,
        shadeTop = 242.0,
        texel = 0.8,
        from = 3000.0,
        near = 4.0,
        // the light comes over the ridges and through the air beyond them, here more and there less (no finer: a slice
        // is some 50 m deep out there, and finer gaps came out as even stripes over the hills)
        gaps = """
  vec2 sway = across + vec2(0.8 * uVistaTime, 0.0);
  gaps = mix(0.42, 1.0, smoothstep(0.30, 0.66, vNoise(sway / vec2(34.0, 110.0) + 40.0)));""",
        // the shadows lie on the ground too, less and less of them toward the fence
        ground = """
    float near = smoothstep(4.0, 60.0, vPastFloor(p.xz, 2.0)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 200.0, abs(p.x)) * step(AIR_LOW.z, p.z);
    k = near > 0.0 ? mix(1.0, mix(0.62, 1.0, airPast(p)), near) : 1.0;""",
        thick = """
  float in_ = smoothstep(60.0, 220.0, length(p.xz)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 240.0, abs(p.x));
  in_ *= smoothstep(AIR_LOW.z, AIR_LOW.z + 300.0, p.z) * smoothstep(AIR_HIGH.y, AIR_HIGH.y - 90.0, p.y);$thick""",
        light = light,
    )
}
