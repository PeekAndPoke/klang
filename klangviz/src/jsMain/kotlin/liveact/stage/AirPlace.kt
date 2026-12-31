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
    val look: VistaLook,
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

    companion object {
        /**
         * The Dead Woods. The light was at 0.20 until the maintainer, 2026-12-30 ("the "sun" stands too high"); now over the
         * land's own glow, seen between the trees.
         */
        val WOODS = AirPlace(
            look = VistaLook.Woods,
            slope = 0.08,
            wide = 95.0,
            top = 42.0,
            front = -11.0,
            back = -125.0,
            shadeX = 100.0,
            shadeFoot = -13.0,
            shadeTop = 43.0,
            texel = 0.09765625,
            from = 700.0,
            near = 0.7,
            // the wood goes on far behind the trees drawn here, denser and denser: the light comes through its gaps only
            gaps = """
  vec2 sway = across + vec2(0.10 * uVistaTime, 0.0);
  float gap = 0.62 * vNoise(sway / vec2(2.8, 7.0) + 40.0) + 0.38 * vNoise(sway / vec2(1.1, 2.6) + 90.0);
  gaps = smoothstep(0.44, 0.66, gap);""",
            // patches of light near by (gone by 75 m, where they grow thin and grainy), none on the theatre's floor nor
            // right at its edge, where the two grounds are one
            ground = """
    float near = smoothstep(75.0, 40.0, length(p.xz)) * smoothstep(1.0, 8.0, vPastFloor(p.xz, 2.0));
    k = near > 0.0 ? mix(1.0, mix(0.70, 1.15, airLit(p)), near) : 1.0;""",
            // banks as high as a house that drift along the wood; it begins behind the fence and has no edge anywhere
            thick = """
  vec2 q = vec2(p.x + 0.55 * uVistaTime + 0.7 * p.y, p.z + 1.3 * p.y);
  float big = vNoise(q / 21.0);
  float small = vNoise(vec2(q.x + 0.3 * uVistaTime, q.y - 0.12 * uVistaTime) / 7.0 + 31.0);
  float bank = smoothstep(0.40, 0.70, 0.66 * big + 0.34 * small) * exp(-p.y / 8.0) * mix(0.45, 1.0, smoothstep(0.0, 2.0, p.y));
  float in_ = smoothstep(14.0, 26.0, length(p.xz)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 30.0, abs(p.x));
  in_ *= smoothstep(AIR_LOW.z, AIR_LOW.z + 30.0, p.z) * smoothstep(AIR_HIGH.y, AIR_HIGH.y - 14.0, p.y);
  thick = in_ * (0.0042 * exp(-p.y / 26.0) + 0.016 * bank);""",
            light = """
  light = uLandGlow * vec3(3.1, 3.1, 3.0) + uSunGlow;
  mist = vFog();
  mixed = 0.28;
  shade = mist * 0.22;""",
        )

        /**
         * The Desert: dust in the evening's light, which stands over the ridge behind the stage; the statue, the temple's
         * columns, the obelisks and the pyramids throw their shadows through it toward the stage, a kilometre long. The sand
         * throws none: so flat a light on dunes would lay all of them in shade, and the maintainer likes them golden.
         */
        val DESERT = AirPlace(
            look = VistaLook.Desert,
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
            // the light comes over the ridges and through the dust beyond them, here more and there less (no finer: a slice
            // is some 50 m deep out there, and finer gaps came out as even stripes over the hills)
            gaps = """
  vec2 sway = across + vec2(0.8 * uVistaTime, 0.0);
  gaps = mix(0.42, 1.0, smoothstep(0.30, 0.66, vNoise(sway / vec2(34.0, 110.0) + 40.0)));""",
            // the shadows lie on the sand too, less and less of them toward the fence
            ground = """
    float near = smoothstep(4.0, 60.0, vPastFloor(p.xz, 2.0)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 200.0, abs(p.x)) * step(AIR_LOW.z, p.z);
    k = near > 0.0 ? mix(1.0, mix(0.62, 1.0, airPast(p)), near) : 1.0;""",
            // dust as high as the statue's knees, drifting along the ground's wind
            thick = """
  vec2 q = vec2(p.x - 1.6 * uVistaTime + 0.7 * p.y, p.z - 3.4 * uVistaTime + 1.3 * p.y);
  float big = vNoise(q / 170.0);
  float small = vNoise(q / 52.0 + vec2(31.0, 0.02 * uVistaTime));
  float bank = smoothstep(0.38, 0.72, 0.66 * big + 0.34 * small) * exp(-p.y / 34.0);
  float in_ = smoothstep(60.0, 220.0, length(p.xz)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 240.0, abs(p.x));
  in_ *= smoothstep(AIR_LOW.z, AIR_LOW.z + 300.0, p.z) * smoothstep(AIR_HIGH.y, AIR_HIGH.y - 90.0, p.y);
  thick = in_ * (0.00020 * exp(-p.y / 95.0) + 0.0005 * bank);""",
            light = """
  light = uLandGlow * vec3(2.9, 2.5, 3.1) + uSunGlow;
  mist = uVistaMist * vec3(1.05, 0.97, 0.85);
  mixed = 0.28;
  shade = mist * 0.3;""",
        )

        /**
         * The Ruins: the light stands low behind the hills, just over the old theatre's meadow, and the columns and the tree throw
         * long shadows through the evening mist and over the grass.
         */
        val RUINS = AirPlace(
            look = VistaLook.Ruins,
            slope = 0.10,
            wide = 95.0,
            top = 36.0,
            front = -11.0,
            back = -135.0,
            shadeX = 100.0,
            shadeFoot = -15.0,
            shadeTop = 37.0,
            texel = 0.09765625,
            from = 700.0,
            near = 0.7,
            // the light comes past the pines and the hills behind the meadow, in a few wide beams
            gaps = """
  vec2 sway = across + vec2(0.08 * uVistaTime, 0.0);
  float gap = 0.7 * vNoise(sway / vec2(5.5, 16.0) + 40.0) + 0.3 * vNoise(sway / vec2(2.2, 7.0) + 90.0);
  gaps = mix(0.35, 1.0, smoothstep(0.34, 0.62, gap));""",
            // the columns' and the tree's shadows on the meadow and its grass, none on the theatre's floor
            ground = """
    float near = smoothstep(90.0, 55.0, length(p.xz)) * smoothstep(1.0, 8.0, vPastFloor(p.xz, 2.0));
    k = near > 0.0 ? mix(1.0, mix(0.55, 1.1, airPast(p)), near) : 1.0;""",
            // ground mist, no higher than the steps in most places, drifting in banks; a thin haze up to the columns' heads
            thick = """
  vec2 q = vec2(p.x + 0.45 * uVistaTime + 0.7 * p.y, p.z + 1.3 * p.y);
  float big = vNoise(q / 24.0);
  float small = vNoise(vec2(q.x + 0.25 * uVistaTime, q.y - 0.1 * uVistaTime) / 8.0 + 31.0);
  float bank = smoothstep(0.38, 0.70, 0.66 * big + 0.34 * small) * exp(-p.y / 3.5);
  float in_ = smoothstep(16.0, 30.0, length(p.xz)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 30.0, abs(p.x));
  in_ *= smoothstep(AIR_LOW.z, AIR_LOW.z + 30.0, p.z) * smoothstep(AIR_HIGH.y, AIR_HIGH.y - 14.0, p.y);
  thick = in_ * (0.0016 * exp(-p.y / 9.0) + 0.0085 * bank);""",
            light = """
  light = uLandGlow * vec3(3.4, 2.7, 2.2) + uSunGlow;
  mist = uVistaMist;
  mixed = 0.12;
  shade = mist * 0.22;""",
        )

        /**
         * The Garden: the Desert's light and box, since she stands where the warrior stands; a thin morning mist in the
         * hollows of the meadow in place of the dust.
         */
        val GARDEN = AirPlace(
            look = VistaLook.Garden,
            slope = DESERT.slope,
            wide = DESERT.wide,
            top = DESERT.top,
            front = DESERT.front,
            back = DESERT.back,
            shadeX = DESERT.shadeX,
            shadeFoot = DESERT.shadeFoot,
            shadeTop = DESERT.shadeTop,
            texel = DESERT.texel,
            from = DESERT.from,
            near = DESERT.near,
            gaps = DESERT.gaps,
            ground = DESERT.ground,
            thick = """
  vec2 q = vec2(p.x - 1.4 * uVistaTime + 0.7 * p.y, p.z + 1.3 * p.y);
  float bank = smoothstep(0.40, 0.72, 0.66 * vNoise(q / 170.0) + 0.34 * vNoise(q / 52.0 + 31.0)) * exp(-p.y / 16.0);
  float in_ = smoothstep(60.0, 220.0, length(p.xz)) * smoothstep(AIR_HIGH.x, AIR_HIGH.x - 240.0, abs(p.x));
  in_ *= smoothstep(AIR_LOW.z, AIR_LOW.z + 300.0, p.z) * smoothstep(AIR_HIGH.y, AIR_HIGH.y - 90.0, p.y);
  thick = in_ * (0.00012 * exp(-p.y / 80.0) + 0.0008 * bank);""",
            light = """
  light = uLandGlow * vec3(2.9, 2.6, 2.3) + uSunGlow;
  mist = uVistaMist;
  mixed = 0.2;
  shade = mist * 0.28;""",
        )

        /** Every land that has such air. */
        val ALL = listOf(WOODS, DESERT, RUINS, GARDEN)

        /** [part] of each place, in GLSL, each for its own land's programs (`VISTA`). */
        fun each(part: (AirPlace) -> String): String =
            ALL.joinToString("") { "#if VISTA == ${it.look.kind}\n${part(it).trim('\n')}\n#endif\n" }.trimEnd('\n')
    }
}
