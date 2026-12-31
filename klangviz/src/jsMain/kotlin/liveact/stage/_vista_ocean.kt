/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.toFixed
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * How steep the sea's big swell is (vWater): the slope of its long rollers (the maintainer, 2026-12-14: "the waves can
 * still be much bigger"); and how bright the foam on their crests.
 */
private const val WAVES = 0.45
private const val FOAM = 0.35

/**
 * How far out before the waterline the breakers rise (vWater), in metres. Cost: three noises for a pixel of water within
 * it (one of them the beach's before); with
 * `?bench=sea` from the front within 0.4 ms a frame of before.
 */
private const val BREAKERS = 230.0

/** The waves on the swell (vWater): how steep, and how much darker their troughs are than their crests. */
private const val SWELL = 0.22
private const val SWELL_SHADE = 0.35

/**
 * The sun's path on the water (vWater): how wide (the spread of the small waves' slopes it is mirrored in), how
 * bright its steady sheen, and how bright the sparks flashing in it.
 */
private const val GLITTER_WIDE = 0.16
private const val GLITTER_SHEEN = 0.7
private const val GLITTER_SPARK = 7.0

/**
 * The big waves over them (vWater; the maintainer, 2026-12-17: "bigger waves on top of the ones already there, but
 * the big ones should be further spaces apart"): some 150 m from crest to crest, each crest narrow with a wide flat
 * trough between two; how steep, and how much darker the water between them is than their crests.
 */
private const val BIG = 0.9
private const val BIG_SHADE = 0.3

/**
 * The surf round the sea's rocks (KLANG-00528): `vSeaSurf(at, wave)`, how white the water is at [at] (x, z) for the wave's
 * phase [wave]: a band about [SURF_REACH] metres out from each rock standing in the water (its waterline taken as its
 * ellipse cut in to [SURF_INSIDE], about where the notch and the ragged line leave it, so the clefts fill with foam),
 * torn, swelling as each wave comes in. One line a rock, made from [SeaRocks.ALL]; the water nearer the middle than
 * any rock ([SURF_NEAREST] m) skips them.
 */
private const val SURF_REACH = 9.0
private const val SURF_INSIDE = 0.7
private val SURF_NEAREST: Double
    get() = SeaRocks.ALL.filter { it.foot == 0.0 }.minOf { hypot(it.x, it.z) - SeaRocks.spread(it) } - SURF_REACH

private val SURF_GLSL: String
    get() {
        val lines = SeaRocks.ALL.filter { it.foot == 0.0 }.joinToString("\n") { rock ->
            "  d = min(d, vEllipseOut(at, vec2(${rock.x.toFixed(1)}, ${rock.z.toFixed(1)}), " +
                "vec2(${cos(rock.turn).toFixed(4)}, ${sin(rock.turn).toFixed(4)}), " +
                "vec2(${(rock.wide * SURF_INSIDE).toFixed(1)}, ${(rock.deep * SURF_INSIDE).toFixed(1)})));"
        }

        return """
// how far [at] lies outside the ellipse round [c], its long axis along [axis], [size] its half lengths: in metres, about
float vEllipseOut(vec2 at, vec2 c, vec2 axis, vec2 size) {
  vec2 q = at - c;
  vec2 local = vec2(dot(q, axis), dot(q, vec2(-axis.y, axis.x)));
  return (length(local / size) - 1.0) * min(size.x, size.y);
}

float vSeaSurf(vec2 at, float wave) {
  if (length(at) < ${SURF_NEAREST.toFixed(1)}) {
    return 0.0;
  }
  float d = 1e4;
$lines
  float band = 1.0 - smoothstep(0.0, ${SURF_REACH.toFixed(1)}, d);
  float torn = smoothstep(0.3, 0.7, vNoise(at * 0.3 + uVistaTime * 0.4));
  return band * band * torn * (0.5 + 0.5 * sin(wave - d * 0.25));
}"""
    }

/**
 * The sea's shore (KLANG-00528; the maintainer, 2026-12-16: "the ocean scene needs a little shore behind the fence...
 * now the water is a little too close to the stage"): past the plateau's edge (the sea's, [FLOOR_EDGE_GLSL]'s 1) the
 * ground runs down, a dry turf falling steadily, then a bank of rock, then a long beach of sand
 * going under the water, the waterline wandering (only outward: the shore never begins inside the floor's edge);
 * `vShore(at)` the ground's height at [at] (x, z), in metres (below the sea's level out at sea).
 * Read by the shore's mesh ([Ocean]) and by the water, whose surf breaks where the shore comes up under it. After
 * [NOISE_GLSL] and [FLOOR_EDGE_GLSL].
 */
internal val SHORE_GLSL = """
float vShoreOut(vec2 at) {
  // how far out from the edge, the waterline wandering with it, outward only
  return vPastFloor(at, 1.0) - ${SHORE_WANDER.toFixed(1)} * vNoise(at * 0.025);
}

float vShore(vec2 at) {
  float p = vShoreOut(at);
  if (p <= 0.0) {
    return 0.0;
  }
  // falling from the floor's edge on, steeper than the eye looks down from the stage, so the turf never stands
  // before the water (a berm rose here first, to show the shore: from the total it hid the whole sea)
  float h = -${SHORE_FALL.toFixed(3)} * p;
  h -= ${SHORE_BANK_DROP.toFixed(1)} * smoothstep(${SHORE_BANK.toFixed(1)}, ${SHORE_BEACH.toFixed(1)}, p);
  // the beach: a long even slope of sand, down under the water
  h -= ${SHORE_BEACH_FALL.toFixed(3)} * max(p - ${SHORE_BEACH.toFixed(1)}, 0.0);
  // lumps of rock and tussocks, more on the bank, few on the sand
  // (rising from nothing at the shore's start, so it meets the floor's level without a step)
  float lumps = (0.25 + 0.6 * smoothstep(${(SHORE_BANK - 4.0).toFixed(1)}, ${(SHORE_BANK + 8.0).toFixed(1)}, p))
    * (1.0 - 0.8 * smoothstep(${SHORE_BEACH.toFixed(1)}, ${(SHORE_BEACH + 10.0).toFixed(1)}, p));
  h += lumps * smoothstep(0.0, 4.0, p) * vNoise(at * 0.18);
  return h;
}"""

/**
 * The shore's shape ([SHORE_GLSL]), in metres out from the plateau's edge: how much the turf falls each metre (and
 * the whole shore with it), where the bank of rock begins and how far it drops, where the beach begins below it
 * and how much more the sand falls each metre; how far the waterline wanders outward. Every part falls steeper than
 * the band's total looks down over the floor's edge (some 0.06 a metre), so from there the shore lies out of sight
 * below the water (the maintainer, 2026-12-17: "lower the water level, so that we can have a beach downwards from
 * the stage to the water. But the beach must not obstruct the view in the total camera view").
 */
internal const val SHORE_FALL = 0.10
internal const val SHORE_BANK = 14.0
internal const val SHORE_BANK_DROP = 5.0
internal const val SHORE_BEACH = 26.0
internal const val SHORE_BEACH_FALL = 0.13
internal const val SHORE_WANDER = 14.0

/** How far out from the plateau's edge the sand goes under the water (before the waterline's wander), in metres. */
internal const val SHORE_WATERLINE = (-Ocean.LEVEL - SHORE_BANK_DROP + SHORE_BEACH_FALL * SHORE_BEACH) / (SHORE_FALL + SHORE_BEACH_FALL)

/** The farthest the shore reaches from the stage's middle, under the water: the plateau, the whole shore, its wander. */
internal const val SHORE_FARTHEST = PLATEAU + SHORE_WATERLINE + 12.0 + SHORE_WANDER

/**
 * The sea's own code after [VISTA_GLSL], for its programs only: the open water all round the plateau,
 * `vWater`, `vSeaSurf` and `vLand`.
 */
internal val VISTA_OCEAN_GLSL = """$VISTA_GLSL
$SHORE_GLSL
// the sea all round the plateau, below its shore: open water to a flat horizon, the moon's path on it behind the
// drummer (the shore, the rocks and the lighthouse are [Ocean]'s things)
const float SEA = ${Ocean.LEVEL.toFixed(1)};

$SURF_GLSL

// the sea's colour (the maintainer, 2026-12-21: "The ocean scenes needs more color... it is too monochrome"): the
// water's own body, a deep blue green seen where the eye looks down into it (near, and on a wave's face turned to
// the eye), as bright as the hour's light; and what the mirrored sky keeps on the water, a little colder than the sky
// above. The sun's path stays the sun's colour. Cost: two products and a dot for a pixel of water
const vec3 SEA_BODY = vec3(0.045, 0.300, 0.340);
const vec3 SEA_MIRROR = vec3(0.86, 0.99, 1.08);

vec3 vWater(vec3 eye, vec3 dir, vec3 sun, out float t) {
  t = (SEA - eye.y) / dir.y;
  vec2 at = eye.xz + dir.xz * t;
  // the swell, calmer to the eye the farther it lies; big long waves rolling in under the smaller ones (the
  // maintainer, 2026-12-14: "show bigger waves")
  float calm = exp(-t / 700.0);
  // the big swell: long rollers coming in from behind, their crests a line across the sea. All three trains run
  // toward +z (time is taken off the phase): in from the open sea behind the band, where the eye mostly is (the
  // maintainer, 2026-12-17: "the waves move away from the shore, so the direction needs to be inverted")
  float roll = at.y * 0.018 + at.x * 0.006 - uVistaTime * 0.28 + 0.8 * sin(at.x * 0.011);
  // and the waves on it, some 45 m from crest to crest, steep, their crests bent by a noise (the maintainer,
  // 2026-12-16: "the waves can still be bigger")
  float wave = at.y * 0.14 + at.x * 0.035 - uVistaTime * 0.9 + 2.0 * vNoise(at * 0.012);
  // and the big ones, far apart: a narrow crest and a wide trough (the height goes as the square of a raised sine)
  float big = at.y * 0.042 + at.x * 0.011 - uVistaTime * 0.45 + 1.5 * vNoise(at * 0.006);
  float high = 0.5 + 0.5 * sin(big);
  vec2 slope = calm * (${WAVES.toFixed(2)} * vec2(0.3 * cos(roll), cos(roll))
    + ${BIG.toFixed(2)} * high * cos(big) * vec2(0.26, 1.0)
    + ${SWELL.toFixed(2)} * vec2(0.25 * cos(wave), cos(wave))
    + 0.10 * vec2(sin(at.x * 0.07 + uVistaTime * 0.5), sin(at.y * 0.11 - uVistaTime * 0.4))
    + 0.05 * vec2(sin(at.x * 0.31 + at.y * 0.2 + uVistaTime * 1.1), sin(at.y * 0.37 - at.x * 0.13 + uVistaTime * 0.9)));
  vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));
  vec3 r = reflect(dir, n);
  r.y = abs(r.y);
  float fresnel = 0.04 + 0.96 * pow(1.0 - clamp(-dot(dir, n), 0.0, 1.0), 5.0);
  vec3 water = SEA_BODY * dot(uVistaMist, vec3(0.3, 0.55, 0.15)) * (1.0 - fresnel) + vSky(r, sun) * SEA_MIRROR * fresnel;
  // the troughs darker than the crests, so a wave shows its height
  water *= 1.0 - ${SWELL_SHADE.toFixed(2)} * calm * (0.5 - 0.5 * sin(wave));
  water *= 1.0 - ${BIG_SHADE.toFixed(2)} * calm * (1.0 - high * high);
  // foam breaking along the rollers' crests, torn by a noise, fading with the swell into the distance
  float crest = max(max(smoothstep(0.75, 0.98, sin(roll)), 0.7 * smoothstep(0.88, 0.99, sin(wave))), smoothstep(0.9, 0.995, sin(big)))
    * smoothstep(0.35, 0.75, vNoise(at * vec2(0.05, 0.2) + uVistaTime * 0.1));
  water += (uVistaMist * 0.6 + uLandGlow * 0.3) * crest * calm * ${FOAM.toFixed(2)};
  // the surf breaking white round the rocks' feet as each wave comes in, and the breakers before the beach
  // (the shore lies under the water only so far out: past it, the beach is not worked out)
  float beach = 0.0;
  if (length(at) < ${(SHORE_FARTHEST + BREAKERS).toFixed(1)}) {
    // (breakers: white lines a wave apart running up to the beach, thin where they rise, spread and torn behind, far
    // enough out that the stadium sees them over the beach; the last one lies out on the sand)
    float out_ = vShoreOut(at) - ${SHORE_WATERLINE.toFixed(1)};
    float back = fract(out_ / 46.0 + uVistaTime * 0.045 + 0.6 * vNoise(at * 0.012));
    float line = smoothstep(0.0, 0.03, back) * exp(-back * 3.5);
    float torn = smoothstep(0.25, 0.7, vNoise(at * vec2(0.022, 0.10) + uVistaTime * 0.05) + 0.25 * exp(-back * 12.0));
    beach = line * torn * (1.0 - smoothstep(90.0, ${BREAKERS.toFixed(1)}, out_)) * smoothstep(-6.0, 4.0, out_);
    beach = max(beach, (1.0 - smoothstep(0.0, 8.0, out_)) * (0.4 + 0.6 * torn));
  }
  float surf = max(vSeaSurf(at, wave), beach);
  water += (uVistaMist * 3.6 + uLandGlow * 1.1) * surf * (0.4 + 0.6 * calm);
  // the sun's (or the moon's) path on the water: every small wave is a mirror that shows it where its face leans
  // the right way, so the path is as wide as the waves are steep, and it glitters as they pass
  // (the maintainer, 2026-12-17: "a sun ... that has a real glimmering reflection on the water")
  vec3 half_ = normalize(sun - dir);
  vec2 lean = -half_.xz / max(half_.y, 0.05) - slope * 0.6;
  float path = exp(-dot(lean, lean) / ${(2.0 * GLITTER_WIDE * GLITTER_WIDE).toFixed(4)});
  // the sparks: small cells that flash and go out, finer than the waves, each in its own time
  float sparks = smoothstep(0.62, 0.9, vNoise(at * vec2(1.7, 0.55) + uVistaTime * vec2(0.9, 2.3)))
    * (0.4 + 1.6 * vNoise(at * vec2(5.3, 1.9) - uVistaTime * vec2(2.9, 1.7)));
  // (in the horizon's light too: the show's lights turn the sun's glow up and down, the path stays)
  float glitter = ${GLITTER_SHEEN.toFixed(2)} + ${GLITTER_SPARK.toFixed(2)} * sparks;
  water += (uSunGlow * 0.6 + uLandGlow * 0.5) * path * glitter * (1.0 - 0.5 * vMisty(t, 900.0));
  // the haze: the farthest water takes on the horizon's light, so sea and sky meet in one colour
  return mix(water, vHaze(dir, sun, t, 1100.0), vMisty(t, 1500.0));
}

vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  vec3 land = vec3(0.0);
  float a = 0.0;
  if (dir.y < -0.0005) {
    float t;
    land = vWater(eye, dir, sun, t);
    a = 1.0;
  }
  // the shore, the rocks and the lighthouse stand in the far scene ([Ocean])
  cover = a;
  return land;
}"""
