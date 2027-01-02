/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.kraft.addons.threejs.js.Camera
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * What the light in a land's air ([LandAir]) is there: where it lies, where its light comes from, how thick it is and of
 * what colour. The numbers are metres.
 *
 * - [slope]: how steeply the light falls, its rise for each metre back; [round]: from how far round it comes, the land's own
 *   ([LandSheet.sun]).
 * - The air's box: [wide] to either side, up to [top], from [front] behind the fence back to [back].
 * - The shadow's picture: [shadeX] to either side, across the light from [shadeFoot] to [shadeTop], a texel [texel] wide:
 *   all of the box and a little more, worked out from it. Seen from [from] off, where nothing stands
 *   before it; a thing's own shadow begins [near] behind it.
 * - Pieces of GLSL, in the functions of [LandAir] that have what they name at hand. [gaps]: sets `gaps`, how much of the light
 *   comes through what is not drawn (`across`: the place as the light sees it). [ground]: sets `k`, how bright the light
 *   makes the ground at `p`. [thick]: sets `thick`, how thick the air is at `p`, for each metre. [light]: sets `light`, `mist`
 *   (the mist's own colour), `mixed` (how much of the light takes it on) and `shade` (what the air gives without the light).
 */
internal class AirPlace(
    val slope: Double,
    val round: Double,
    val wide: Double,
    val top: Double,
    val front: Double,
    val back: Double,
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

    /** The box's corners as the light sees them: how far to the side and how high. */
    private val corners = listOf(-wide, wide).flatMap { x ->
        listOf(0.0, top).flatMap { y ->
            listOf(front, back).map { z ->
                (x * cos(round) + z * sin(round)) to (y * cos(high) - (x * sin(round) - z * cos(round)) * sin(high))
            }
        }
    }

    val shadeX = corners.maxOf { (x, _) -> abs(x) } + SHADE_MORE * wide
    val shadeFoot = corners.minOf { (_, y) -> y } - SHADE_MORE * top
    val shadeTop = corners.maxOf { (_, y) -> y } + SHADE_MORE * top

    val shadeWide = (2 * shadeX / texel).roundToInt()
    val shadeTall = ((shadeTop - shadeFoot) / texel).roundToInt()

    /** The light's own view, which draws the shadow's picture: against the light, from beyond the last things; its right is our left. */
    fun eye(): Camera {
        val eye = Three.addon.create<Camera>("OrthographicCamera", -shadeX, shadeX, shadeTop, shadeFoot, 1.0, from * 1.5)

        eye.position.set(from * cos(high) * sin(round), from * sin(high), -from * cos(high) * cos(round))
        eye.asDynamic().lookAt(0.0, 0.0, 0.0)

        return eye
    }

    /** The numbers in GLSL; `AIR_TO`: the way toward the light, how far along it a place lies is what the shadow's picture holds. */
    fun numbers(): String = """
const vec3 AIR_TO = vec3(${(cos(high) * sin(round)).toFixed(5)}, ${sin(high).toFixed(5)}, ${(-cos(high) * cos(round)).toFixed(5)});
// a place as the light sees it: how far to its side, and how high
vec2 airAcross(vec3 p) {
  float away = p.x * ${sin(round).toFixed(5)} - p.z * ${cos(round).toFixed(5)};
  float aside = -p.x * ${cos(round).toFixed(5)} - p.z * ${sin(round).toFixed(5)};
  return vec2(aside, p.y * ${cos(high).toFixed(5)} - away * ${sin(high).toFixed(5)});
}
const vec3 AIR_LOW = vec3(${(-wide).toFixed(1)}, 0.0, ${back.toFixed(1)});
const vec3 AIR_HIGH = vec3(${wide.toFixed(1)}, ${top.toFixed(1)}, ${front.toFixed(1)});
const vec2 AIR_SHADE_LOW = vec2(${(-shadeX).toFixed(4)}, ${shadeFoot.toFixed(4)});
const vec2 AIR_SHADE_HIGH = vec2(${shadeX.toFixed(4)}, ${shadeTop.toFixed(4)});
const vec2 AIR_SHADE_SIZE = vec2($shadeWide.0, $shadeTall.0);
const float AIR_NEAR = ${near.toFixed(1)};"""

    private companion object {
        /** How much more than the box the shadow's picture holds to each side, a share of the box. */
        const val SHADE_MORE = 0.03
    }
}
