/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.toFixed
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * What the light in a land's air ([LandAir]) is there: where it lies, where its light comes from, how thick it is and of
 * what colour. The numbers are metres.
 *
 * - [slope]: how steeply the light falls, its rise for each metre back; from straight behind the stage.
 * - The air's box: [wide] to either side, up to [top], from [front] behind the fence back to [back].
 * - The shadow's picture: [shadeX] to either side, across the light from [shadeFoot] to [shadeTop], a texel [texel] wide.
 *   All of the box (`LandAirSpec`), so with another [slope] other numbers. Seen from [from] off, where nothing stands
 *   before it; a thing's own shadow begins [near] behind it.
 * - Pieces of GLSL, in the functions of [LandAir] that have what they name at hand. [gaps]: sets `gaps`, how much of the light
 *   comes through what is not drawn (`across`: the place as the light sees it). [ground]: sets `k`, how bright the light
 *   makes the ground at `p`. [thick]: sets `thick`, how thick the air is at `p`, for each metre. [light]: sets `light`, `mist`
 *   (the mist's own colour), `mixed` (how much of the light takes it on) and `shade` (what the air gives without the light).
 */
internal class AirPlace(
    val slope: Double,
    val wide: Double,
    val top: Double,
    val front: Double,
    val back: Double,
    val shadeX: Double,
    val shadeFoot: Double,
    val shadeTop: Double,
    val texel: Double,
    val from: Double,
    val near: Double,
    val gaps: String,
    val ground: String,
    val thick: String,
    val light: String,
) {
    /** The light's height over the horizon, in radians. */
    val high = atan(slope)

    val shadeWide = (2 * shadeX / texel).roundToInt()
    val shadeTall = ((shadeTop - shadeFoot) / texel).roundToInt()

    /** The numbers in GLSL; `AIR_TO`: the way toward the light, how far along it a place lies is what the shadow's picture holds. */
    fun numbers(): String = """
const vec3 AIR_TO = vec3(0.0, ${sin(high).toFixed(5)}, ${(-cos(high)).toFixed(5)});
const vec3 AIR_LOW = vec3(${(-wide).toFixed(1)}, 0.0, ${back.toFixed(1)});
const vec3 AIR_HIGH = vec3(${wide.toFixed(1)}, ${top.toFixed(1)}, ${front.toFixed(1)});
const vec2 AIR_SHADE_LOW = vec2(${(-shadeX).toFixed(1)}, ${shadeFoot.toFixed(1)});
const vec2 AIR_SHADE_HIGH = vec2(${shadeX.toFixed(1)}, ${shadeTop.toFixed(1)});
const vec2 AIR_SHADE_SIZE = vec2($shadeWide.0, $shadeTall.0);
const float AIR_NEAR = ${near.toFixed(1)};"""
}
