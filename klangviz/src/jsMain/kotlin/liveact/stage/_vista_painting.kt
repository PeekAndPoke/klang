/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.theatre.Sky
import io.peekandpoke.klang.viz.liveact.theatre.TheatreTiers
import io.peekandpoke.klang.viz.liveact.toFixed
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

// What lies behind the fence where the wall has opened ([VistaLook], KLANG-00509), as the surface behind draws it
// ([Fence]). Not a picture on the surface: for each point of it the eye's ray goes on through it, and the land is
// worked out where the ray meets it, layer by layer at its own distance (upright layers, as the far land of [Fence]
// has them, and for the sea its level water), so it moves against the fence as the camera moves, as a land far off
// does. Everything farther lies deeper in the mist; the sky above is the sky's own (SkyLight), so the surface's top
// edge does not show against it (over the open ground, where the sky is the night sky as made, it has no light of its
// own either); the sun is the one that glows behind the drummer.
//
// The wall opens ([vistaOpen]) from the top down in ragged patches, as mist thins, across its whole width.

/**
 * How far the plateau the theatre stands on reaches from the stage's middle, in metres (KLANG-00509, round 1): the
 * floor's edge with the wall; the sea cuts it nearer (CLIFF_BEHIND), every other land ends it at the surface behind
 * the fence (floorEdge).
 */
internal const val PLATEAU = 90.0

/**
 * How far behind the fence's mesh the plateau ends where the sea lies round the theatre, in metres (the maintainer,
 * 2026-12-14: "bring the cliff behind the fence closer to the fence"; since 2026-12-16 its shore runs down to the
 * water from there, [SHORE_GLSL]): its plateau is the disc of [PLATEAU] cut by a circle this much wider than the
 * fence's curve round the same middle, so behind the fence the edge runs along it, and beside and behind the stands
 * the plateau reaches as far as ever (`vPastFloor`, Stage's floor). The peaks had it too, till the same day: "get rid
 * of this fuzzy cliff line" (a plain with hills now).
 */
internal const val CLIFF_BEHIND = 20.0

/**
 * How steep the sea's big swell is (vWater): the slope of its long rollers (the maintainer, 2026-12-14: "the waves can
 * still be much bigger"); and how bright the foam on their crests.
 */
private const val WAVES = 0.45
private const val FOAM = 0.6

/** The waves on the swell (vWater): how steep, and how much darker their troughs are than their crests. */
private const val SWELL = 0.32
private const val SWELL_SHADE = 0.35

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
  return band * band * torn * (0.5 + 0.5 * sin(wave + d * 0.25));
}"""
    }

/** The circle that cuts the sea's plateau behind the fence ([CLIFF_BEHIND]): its radius. */
internal const val CLIFF_R = Fence.CURVE + CLIFF_BEHIND

/** The radius of the dark surface behind the fence's mesh, in metres (Fence's back), round the fence's middle. */
internal const val BACK_R = Fence.CURVE + Fence.MESH_Z - Fence.BACK_Z

/**
 * Where the theatre's own floor ends (KLANG-00517: a land never lights the theatre), for the floor disc (Stage) and
 * the painted floor beyond it alike, so the two meet without a step. `vPastFloor(at, edge)`: how far a point at x, z
 * (in metres) lies past that edge, below zero on the theatre's floor; [edge] which edge: 0 the plateau's (a disc of
 * [PLATEAU]), 1 the sea's cliff (that disc cut [CLIFF_BEHIND] behind the fence), 2 every other land's (the forest,
 * the peaks, the abbey, the desert, space), the dark surface behind the fence ([BACK_R]: their floor runs on from
 * there, the maintainer, 2026-12-14:
 * "a gradient for the floor into the woods", and for the peaks "from the black before the fence into the peaks
 * land"; in space the sun's rays run out from there).
 */
internal val FLOOR_EDGE_GLSL = """
float vPastFloor(vec2 at, float edge) {
  float plateau = length(at) - ${PLATEAU.toFixed(1)};
  float fence = length(at - vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)}));
  return edge < 0.5 ? plateau : (edge < 1.5 ? max(plateau, fence - ${CLIFF_R.toFixed(1)}) : fence - ${BACK_R.toFixed(1)});
}"""

/**
 * The sea's shore (KLANG-00528; the maintainer, 2026-12-16: "the ocean scene needs a little shore behind the fence...
 * now the water is a little too close to the stage"): past the plateau's edge (the sea's, [FLOOR_EDGE_GLSL]'s 1) the
 * ground rises in a grassy berm, then runs down, grass falling gently, then a bank of rock, then a beach of pebbles
 * going under the water, the waterline wandering (only outward: the shore never begins inside the floor's edge);
 * `vShore(at)` the ground's height at [at] (x, z), in metres (below the sea's level out at sea).
 * Read by the shore's mesh ([Sea]) and by the water, whose surf breaks where the shore comes up under it. After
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
  // a grassy berm first, rising a little, so the shore shows from the stage over the floor's edge
  float h = ${SHORE_BERM.toFixed(1)} * smoothstep(0.0, 12.0, p) * (1.0 - smoothstep(18.0, ${SHORE_BANK.toFixed(1)}, p));
  h -= ${SHORE_FALL.toFixed(3)} * p;
  h -= ${SHORE_BANK_DROP.toFixed(1)} * smoothstep(${SHORE_BANK.toFixed(1)}, ${(SHORE_BANK + 10.0).toFixed(1)}, p);
  h -= ${SHORE_BEACH_DROP.toFixed(1)} * smoothstep(${SHORE_BEACH.toFixed(1)}, ${(SHORE_BEACH + 22.0).toFixed(1)}, p);
  // lumps of rock and tussocks, more on the bank
  // (rising from nothing at the shore's start, so it meets the floor's level without a step)
  float lumps = 0.25 + 0.6 * smoothstep(${(SHORE_BANK - 4.0).toFixed(1)}, ${(SHORE_BANK + 8.0).toFixed(1)}, p);
  h += lumps * smoothstep(0.0, 4.0, p) * vNoise(at * 0.18);
  return h;
}"""

/**
 * The shore's shape ([SHORE_GLSL]), in metres out from the plateau's edge: how high its berm rises, how much the grass
 * falls each metre, where the bank begins and how far it drops, where the beach begins going under and how far it
 * drops in all; how far the waterline wanders outward. The water meets it some [SHORE_BEACH] + 6 to 20 m out.
 */
internal const val SHORE_BERM = 2.0
internal const val SHORE_FALL = 0.06
internal const val SHORE_BANK = 30.0
internal const val SHORE_BANK_DROP = 5.0
internal const val SHORE_BEACH = 46.0
internal const val SHORE_BEACH_DROP = 4.0
internal const val SHORE_WANDER = 14.0

/** The farthest the shore reaches from the stage's middle, under the water: the plateau, the whole shore, its wander. */
internal const val SHORE_FARTHEST = PLATEAU + SHORE_BEACH + 22.0 + SHORE_WANDER

/** Which edge of the theatre's floor ([FLOOR_EDGE_GLSL]) goes with the land [look] while it is open. */
internal fun floorEdge(look: VistaLook): Double = when (look) {
    VistaLook.Sea -> 1.0
    VistaLook.Peaks, VistaLook.Forest, VistaLook.Abbey, VistaLook.Space, VistaLook.Desert -> 2.0
    VistaLook.Wall, VistaLook.Tour -> 0.0
}

/**
 * The dome over the theatre afloat in space ([VistaLook.Space]): its radius round the stage's middle, in metres (wide
 * enough that every camera stands inside it); how many ribs rise from its rim; each rib's half width, in metres; how
 * high up they end, in a ring, as an angle over the horizon from the middle (radians: the crown above stays open, the
 * sky always seen); and how bright the deck inside it is (its blue a little more).
 */
internal const val DOME = 150.0
internal const val RIBS = 16.0
internal const val RIB = 1.4
internal const val CROWN = 1.05

internal const val SPACE_DECK = 0.012

/**
 * How high space's dome is, as a share of its radius [DOME] (the maintainer, 2026-12-14: "maybe 75%"; 2026-12-15: "The
 * spaceships 'roof' is still too high", so a half).
 */
internal const val DOME_HIGH = 0.5

/**
 * The sun's rays on space's deck, behind the stage (the maintainer, 2026-12-14): each line's half width, in metres, and
 * how bright it is, in the crowd's warm light.
 */
internal const val SUN_RAY = 0.35
internal const val SUN_LIGHT = 0.9

/** The planet in space ([VistaLook.Space]): how large it looks, its radius as an angle (radians). */
internal const val PLANET = 0.10

/** How often a shooting star may cross space ([VistaLook.Space]): one span in two of so many seconds has one. */
internal const val METEOR = 9.0

/**
 * The lands' random numbers and noise (`vHash`, `vNoise`, `vFbm`): no derivatives, so a vertex shader can take them too
 * (the peaks' ground is lifted by them in its vertex shader, so the ground and the ridges' feet follow one law on the
 * card; the sin hash in floats is not the same number as in doubles, [VistaNoise]).
 */
internal val NOISE_GLSL = """
float vHash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float vNoise(vec2 p) {
  vec2 i = floor(p);
  vec2 f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(mix(vHash(i), vHash(i + vec2(1.0, 0.0)), f.x), mix(vHash(i + vec2(0.0, 1.0)), vHash(i + vec2(1.0, 1.0)), f.x), f.y);
}
float vFbm(vec2 p) { return 0.55 * vNoise(p) + 0.3 * vNoise(p * 2.1 + 3.1) + 0.15 * vNoise(p * 4.3 + 7.7); }"""

/**
 * The shader's part (after [Fence]'s `SUN_GLOW`, whose sun it uses): `vistaOpen(world)`, how far the wall is open at a
 * place of the surface (0 to 1), and `vLand(eye, dir, sun, cover)`, the far scene's pass of the land its program is
 * made for (`VISTA`).
 */
internal val VISTA_GLSL = """
uniform float uVista, uOpen, uVistaTime;
uniform vec3 uVistaMist, uSkyLow, uSkyHigh;
$TOOLBOX_GLSL
// the eyes in the dead wood, a pair each: how far round, how high, how far off, how open (WoodEyes)
uniform vec4 uWoodEyes[${WoodEyes.PAIRS}];

$NOISE_GLSL

float vistaOpen(vec3 world) {
  if (uOpen <= 0.0 || uVista < 0.5) {
    return 0.0;
  }
  float n = 0.55 * vFbm(world.xy * 0.18) + 0.45 * (1.0 - clamp(world.y / 18.0, 0.0, 1.0));
  float u = uOpen * 1.25 - 0.1;
  // open across the fence's whole width (to 23 m until 2026-12-11, the shapes beside the stage then stood there; the
  // abbey's ends stayed closed until KLANG-00516 step 4, when it came to be drawn all round)
  return smoothstep(n - 0.12, n + 0.12, u);
}

// how much of the pixel a shape covers whose edge is [d] (inside where d < 0)
float vCover(float d) { return clamp(0.5 - d / (fwidth(d) + 1e-4), 0.0, 1.0); }

// how deep in the mist a thing [dist] m off lies, for mist that hides all at some [thick] metres
float vMisty(float dist, float thick) { return 1.0 - exp(-dist / thick); }
${FLOOR_EDGE_GLSL}
$SHORE_GLSL

// the theatre's own dark ([Stage.DARK] in linear light): what the scene's distance fog lays over everything from 9 to
// 22 m off the eye, whatever land is open (KLANG-00517)
const vec3 THEATRE_DARK = vec3(${Stage.darkLinear().joinToString { it.toFixed(5) }});

// the theatre's own floor [t] m from the eye, as its distance fog has it: lit near the eye (as the mist lights it,
// roughly), going into the theatre's dark from 9 to 22 m
vec3 vTheatreFloor(float t) {
  return mix(uVistaMist * 0.08, THEATRE_DARK, clamp((t - 9.0) / 13.0, 0.0, 1.0));
}

// the land's floor at [at], [t] m from the eye: the theatre's own as far as its floor reaches (to its [edge],
// FLOOR_EDGE_GLSL; the scene's fog lays that floor dark), so the picture behind the fence and the floor before it meet
// without a step, and the band round the eye meets the floor's edge without one; past that edge it comes up out of the
// dark into the land's own [ground] over some [thick] m, a gradient with no edge. The land never lights the theatre's
// floor (the maintainer, KLANG-00517: the forest's bright ground lay as a band all round the stage and behind the
// fence)
vec3 vFloorBeyond(float t, vec2 at, vec3 ground, float thick, float edge) {
  return mix(vTheatreFloor(t), ground, vMisty(max(vPastFloor(at, edge), 0.0), thick));
}

// the sky in the direction [dir]: the sky's own colours, the mist's glow low over the horizon, the sun
vec3 vSky(vec3 dir, vec3 sun) {
  float up = max(dir.y, 0.0);
  float band = 0.45 * exp(-up * 6.0) + 0.55 * exp(-up * 1.9);
  vec3 c = mix(uSkyHigh, uSkyLow, band) + uVistaMist * exp(-up * 9.0);
  float s = max(dot(dir, sun), 0.0);
  c += uSunGlow * (2.5 * pow(s, 1800.0) + 0.5 * pow(s, 120.0) + 0.1 * pow(s, 18.0));
  return c;
}

// a silhouette of [dist] m off in the mist, its edge caught by the light where [rim] says
vec3 vShape(float dist, float thick, float rim) {
  vec3 dark = uVistaMist * 0.05 + uSunGlow * 0.04 * rim;
  return mix(dark, uVistaMist * 0.95, vMisty(dist, thick));
}

// the sun (or the moon), where it glows on the surface behind the drummer, as far off as the sky; the wall and the band
// round the eye take the same one
vec3 vSun() { return normalize(vec3(0.0, (uSunAt.y - 1.0) / 20.0 + 0.03, -1.0)); }

// where along a ring the point [at] is, in metres from straight behind the drummer, and its angle from there
vec2 vRound(vec3 at, float r) {
  float ang = atan(at.x, -at.z);
  return vec2(ang * r, ang);
}

// 2: the peaks: their sky only; the ground, the hills and the ridges stand in the far scene ([Peaks])
vec3 vPeaksLand(vec3 eye, vec3 dir, out float cover) {
  cover = 0.0;
  return vec3(0.0);
}

// 1: the sea all round the plateau, below its shore: open water to a flat horizon, the moon's path on it behind the
// drummer (the shore, the rocks and the lighthouse are [Sea]'s things)
const float SEA = ${Sea.LEVEL.toFixed(1)};

$SURF_GLSL

vec3 vWater(vec3 eye, vec3 dir, vec3 sun, out float t) {
  t = (SEA - eye.y) / dir.y;
  vec2 at = eye.xz + dir.xz * t;
  // the swell, calmer to the eye the farther it lies; big long waves rolling in under the smaller ones (the
  // maintainer, 2026-12-14: "show bigger waves")
  float calm = exp(-t / 700.0);
  // the big swell: long rollers coming in from behind, their crests a line across the sea
  float roll = at.y * 0.018 + at.x * 0.006 + uVistaTime * 0.28 + 0.8 * sin(at.x * 0.011);
  // and the waves on it, some 45 m from crest to crest, steep, their crests bent by a noise (the maintainer,
  // 2026-12-16: "the waves can still be bigger")
  float wave = at.y * 0.14 + at.x * 0.035 + uVistaTime * 0.9 + 2.0 * vNoise(at * 0.012);
  vec2 slope = calm * (${WAVES.toFixed(2)} * vec2(0.3 * cos(roll), cos(roll))
    + ${SWELL.toFixed(2)} * vec2(0.25 * cos(wave), cos(wave))
    + 0.10 * vec2(sin(at.x * 0.07 + uVistaTime * 0.5), sin(at.y * 0.11 - uVistaTime * 0.4))
    + 0.05 * vec2(sin(at.x * 0.31 + at.y * 0.2 + uVistaTime * 1.1), sin(at.y * 0.37 - at.x * 0.13 + uVistaTime * 0.9)));
  vec3 n = normalize(vec3(-slope.x, 1.0, -slope.y));
  vec3 r = reflect(dir, n);
  r.y = abs(r.y);
  float fresnel = 0.04 + 0.96 * pow(1.0 - max(-dot(dir, n), 0.0), 5.0);
  vec3 water = uVistaMist * 0.05 + vSky(r, sun) * fresnel;
  // the troughs darker than the crests, so a wave shows its height
  water *= 1.0 - ${SWELL_SHADE.toFixed(2)} * calm * (0.5 - 0.5 * sin(wave));
  // foam breaking along the rollers' crests, torn by a noise, fading with the swell into the distance
  float crest = max(smoothstep(0.75, 0.98, sin(roll)), 0.7 * smoothstep(0.88, 0.99, sin(wave)))
    * smoothstep(0.35, 0.75, vNoise(at * vec2(0.05, 0.2) + uVistaTime * 0.1));
  water += (uVistaMist * 0.6 + uSunGlow * 0.15) * crest * calm * ${FOAM.toFixed(2)};
  // the surf breaking white round the rocks' feet and up the beach, as each wave comes in
  // (the shore lies under the water only so far out: past it, the beach is not worked out)
  float beach = 0.0;
  if (length(at) < ${SHORE_FARTHEST.toFixed(1)}) {
    beach = smoothstep(SEA - 1.6, SEA, vShore(at)) * smoothstep(0.25, 0.65, vNoise(at * 0.2 + uVistaTime * 0.3));
  }
  float surf = max(vSeaSurf(at, wave), beach * (0.55 + 0.45 * sin(wave)));
  water += (uVistaMist * 0.7 + uSunGlow * 0.2) * surf * (0.4 + 0.6 * calm);
  // the moon's path: a glitter of small waves under it
  float glint = pow(max(dot(r, sun), 0.0), 220.0) * (0.6 + 0.8 * vNoise(at * vec2(0.6, 0.15) + uVistaTime * 0.7));
  water += uSunGlow * glint * 3.0;
  water = mix(water, uVistaMist * 0.9, vMisty(t, 900.0));
  // a mist lying on the water toward the horizon
  return water + uVistaMist * 0.35 * exp(-abs(dir.y) * 60.0);
}

vec3 vSeaLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  vec3 land = vec3(0.0);
  float a = 0.0;
  if (dir.y < -0.0005) {
    float t;
    land = vWater(eye, dir, sun, t);
    a = 1.0;
  }
  // the shore, the rocks and the lighthouse stand in the far scene ([Sea])
  cover = a;
  return land;
}

// 3: the forest all round, a dead wood on flat ground (the maintainer, 2026-12-12: no cliff, "a flat surface where
// the trees stand on far into the distance ... fainter and fainter ... undurchdringlich"): the plateau runs on level
// into it, rank behind rank of bare stems from just behind the fence, each paler, until only the fog is left; their
// tops broken off under an open sky; light falling in shafts behind the drummer, eyes low on the right
vec3 vFog() { return uVistaMist * vec3(0.75, 1.0, 1.08); }

// what everything in the wood fades into the farther it lies, looking along [dir]: the sky's own colour at the horizon
// that way, so far off the ground, the last stems and the sky are one tone, and the wood has no end (the maintainer,
// 2026-12-12: "the forest floor has to fade into grey like the trees do ... the horizon line almost merges between
// ground and sky")
vec3 vWoodFar(vec3 dir, vec3 sun) {
  vec2 flat_ = dir.xz / max(length(dir.xz), 1e-4);
  // the wood's sky is the sky all round the stadium (PlaceBand draws it there), so behind the audience too the wood
  // fades into it (the maintainer, 2026-12-12: "The vista should be all around the stadium, so the background color
  // (sky) should be the same")
  return vSky(vec3(flat_.x, 0.0, flat_.y), sun);
}

// how thick the wood's mist is, in metres: what lies this far off is two thirds gone
const float WOOD_MIST = 90.0;

// the wood's ground at [at], [t] m along the eye's ray, at the stage's level: out of the theatre's dark at the fence's foot
// into [far_], the far mist the trees fade into too, over half the wood's mist (vFloorBeyond)
vec3 vWoodGround(float t, vec2 at, vec3 far_) {
  return vFloorBeyond(t, at, far_, WOOD_MIST * 0.5, 2.0);
}

// one dead stem of the wood ([Wood]'s cards), the [id]th of its rank [i] at [r] m round the stage's middle: at [x] m
// across from its foot and [y] m up its card, [world] that point; its light times how much of the pixel it covers, and
// that cover. Tall, their tops out of every camera's sight, so only the stems are seen, as standing before a forest
// (the maintainer, 2026-12-12: "much taller ... and a bit denser ... you only see the stems not the crowns ... some
// more branches, not a lot, some")
vec4 vStem(vec3 world, float x, float y, float px, float id, float i, float r) {
  float flare = 1.0 + 0.6 * exp(-max(y, 0.0) * 0.8);
  float wide = 0.2 + 0.4 * vHash(vec2(id, i + 3.0));
  float lean = (vHash(vec2(id, i + 6.0)) - 0.5) * 0.06;
  // thinning a little as it rises, out of sight above
  float d = abs(x - lean * y) - wide * flare * (1.0 - 0.3 * smoothstep(0.0, 60.0, y));
  // up to three bare branches, each to one side, reaching up and out, the higher ones shorter
  for (int b = 0; b < 3; b++) {
    float fb = float(b);
    float side = vHash(vec2(id, i + 20.0 + fb)) < 0.5 ? -1.0 : 1.0;
    float from = 4.0 + fb * 6.0 + 4.0 * vHash(vec2(id, i + 30.0 + fb));
    float reach = (x - lean * y) * side;
    // each branch its own: how steeply it rises (from some 20 to 55 degrees), how long, how thick (the maintainer,
    // 2026-12-12: "individual for each tree ... slight differences in angles")
    float rise = 0.35 + 1.05 * vHash(vec2(id, i + 50.0 + fb));
    float long_ = (2.6 - fb * 0.5) * (0.6 + 0.7 * vHash(vec2(id, i + 60.0 + fb)));
    float thick = 0.05 + 0.05 * vHash(vec2(id, i + 70.0 + fb));
    float bough = abs(y - from - reach * rise) / sqrt(1.0 + rise * rise) - thick * (1.0 - 0.6 * reach / long_);
    bough = max(bough, max(-reach, reach - long_)) + step(vHash(vec2(id, i + 40.0 + fb)), 0.55) * 1e3;
    d = min(d, bough);
  }
  float round_ = atan(world.x, -world.z) * r;
  // standing on the ground: nothing below it; and gone into the sky above some 8 to 30 m, each stretch of the rank at
  // a height of its own, so the sky stays open over the wood in the total (the maintainer, 2026-12-12: "fade them out
  // toward the top"; the boundary: "in the total the sky should always be visible")
  float fadeAt = 8.0 + 8.0 * vNoise(vec2(round_ * 0.08, i * 5.0));
  // softened by the pixel's size up the card ([px]), which runs on smoothly
  float k = clamp(0.5 - d / (px + 1e-4), 0.0, 1.0) * step(0.0, y) * (1.0 - smoothstep(fadeAt, fadeAt + 8.0 + 0.04 * r, y));
  // most of a card is empty: its colour only where it covers anything
  if (k <= 0.0) {
    return vec4(0.0);
  }
  vec3 dir = normalize(world - cameraPosition);
  vec3 far_ = vWoodFar(dir, vSun());
  vec3 c = mix(uVistaMist * 0.05, far_, vMisty(r, WOOD_MIST));
  // their feet go into the ground they stand on, its colour at their distance, not the far mist's (the maintainer,
  // 2026-12-12: the bright feet "should fade better into the ground"), the ground's mist counted from the eye as the
  // ground's own is; over their lowest few metres only (over 9 m they got "too faint too fast on their lower end"),
  // and fully, so no foot ends in an edge; how high it reaches changes along the wood, so the feet do not end on one
  // straight line ("These need to either fully fade to the ground color and need to be round")
  float footHigh = 2.5 + 3.5 * vNoise(vec2(round_ * 0.6, i * 3.0 + 11.0));
  c = mix(c, vWoodGround(length(world.xz - cameraPosition.xz), world.xz, far_), smoothstep(footHigh, 0.0, y));
  return vec4(c * k, k);
}

// one conifer [h] m tall, the one with the numbers [id], at [x] m across from its foot and [y] m up: how far outside
// it the point is (below 0 inside). The painter's conifer (Around's `conifer`), each its own: a slender spruce with
// drooping tiers, a broader fir with level ones, or an old one, sparse, a tier gone here and there, its top often
// broken off; its tiers, their reach to either side, its lean and its bare foot its own
float vFir(float x, float y, float h, vec2 id, float cell) {
  float kind = vHash(id);
  float spruce = step(kind, 0.5);
  float old = step(0.75, kind);
  float fir = 1.0 - spruce - old;
  float slender = spruce * mix(0.28, 0.36, vHash(id + 1.3)) + fir * mix(0.38, 0.48, vHash(id + 1.3))
    + old * mix(0.3, 0.42, vHash(id + 1.3));
  float wide = h * slender;
  float tiers = old > 0.5 ? 5.0 + floor(4.0 * vHash(id + 2.1)) : 7.0 + floor(5.0 * vHash(id + 2.1));
  float droop = spruce * mix(0.25, 0.6, vHash(id + 3.7)) + fir * mix(-0.1, 0.15, vHash(id + 3.7))
    + old * mix(0.3, 0.7, vHash(id + 3.7));
  // symmetric by tendency, as the painter's: a slight lean, each tier nearly the same to either side
  float tilt = (vHash(id + 4.9) - 0.5) * 0.03;
  float foot = old > 0.5 ? mix(0.12, 0.25, vHash(id + 5.3)) : mix(0.04, 0.14, vHash(id + 5.3));
  float broken = old * step(0.4, vHash(id + 6.1));
  float xs = x - tilt * y;
  float ax = abs(xs);
  float from = h * foot;
  float to = h * (1.0 - 0.12 * broken);
  // the trunk ends where the crown does: a broken top's bare trunk above it read from afar as a pole, "fat lines" and
  // not trees (the maintainer, 2026-12-12)
  float d = max(ax - wide * 0.06 * (1.0 - 0.6 * clamp(y / h, 0.0, 1.0)), max(y - to, -y));
  float tall = (to - from) / tiers;
  float t0 = floor((y - from) / tall);
  float side = xs < 0.0 ? 0.0 : 1.0;
  // this tier, the one below (whose top reaches up into it) and the one above (which hangs down into it)
  for (int k = -1; k <= 1; k++) {
    float t = t0 + float(k);

    if (t < 0.0 || t >= tiers) {
      continue;
    }

    vec2 tid = id + vec2(t * 7.1, side * 3.3);
    // a tier gone loses both sides, as the painter's conifer does: one side only left a seam down the trunk
    float gone = old * step(vHash(id + vec2(t * 7.1, 0.7)), 0.25) * step(0.5, t);
    float below = from + t * tall;
    float f = 1.0 - t / tiers;
    float short_ = 1.0 - old * 0.5 * step(vHash(tid + 1.9), 0.15);
    vec2 tier = id + vec2(t * 7.1, 0.0);
    // its reach kept within its cell's neighbours, so no tree is cut off at a cell's edge
    float reach = wide * 0.5 * pow(f, 0.85) * mix(0.85, 1.1, vHash(tier + 1.1)) * mix(0.95, 1.05, vHash(tid + 1.1)) * short_;
    reach = min(reach, cell * 0.75);
    // the lower tiers hang the most, those near the top reach out almost level
    float hang = droop * tall * mix(0.8, 1.2, vHash(tier + 2.3)) * mix(0.95, 1.05, vHash(tid + 2.3)) * (0.2 + 0.8 * f);
    float out_ = ax / max(reach, 1e-3);
    float tipY = below + tall * 0.15 - hang;
    // above its upper edge (from its tip up to the trunk), below its underside (from the trunk down to its tip),
    // past its tip
    float upper = y - (tipY + (below + tall * 1.35 - tipY) * (1.0 - out_));
    float lower = (below - hang * out_) - y;
    d = min(d, max(max(upper, lower), ax - reach) + gone * 1e3);
  }
  return d;
}

// one conifer of the wood ([Wood]'s cards), the [id]th of its rank [i] at [r] m, [h] m tall, in a cell [cell] m wide:
// at [x] m across from its foot and [y] m up its card, [world] that point; its light times how much of the pixel it
// covers, and that cover. The maintainer, 2026-12-12, from the stage toward the audience: "it would be fine to see
// full trees ... the conifers ... in different rows and some taller behind the first row ... fake depth ... trees
// further away and fading into grey"
vec4 vFirCard(vec3 world, float x, float y, float px, float id, float i, float r, float h, float cell) {
  float d = vFir(x, y, h, vec2(id, i * 13.0 + 100.0), cell);
  // the edge's softness from the pixel's size up the card ([px]), which runs on smoothly
  float k = clamp(0.5 - d / (px + 1e-4), 0.0, 1.0);
  if (k <= 0.0) {
    return vec4(0.0);
  }
  // its own tone: as if it stood a little nearer or farther than its rank
  float tone = vHash(vec2(id, i + 97.0));
  vec3 dir = normalize(world - cameraPosition);
  // a gentler mist than the stems': each rank a clear step paler than the one before it, fading into the sky right
  // behind it, not the horizon's brighter one: the far ranks melt into the sky over them instead of standing lighter
  vec3 c = mix(uVistaMist * 0.05, vSky(dir, vSun()), vMisty(r * (0.8 + 0.4 * tone), 480.0));
  // the foot into the ground it stands on
  c = mix(c, vWoodGround(length(world.xz - cameraPosition.xz), world.xz, vWoodFar(dir, vSun())), smoothstep(6.0, 0.0, y));
  return vec4(c * k, k);
}

// the wood's own pass draws only its ground, level with the stage, all the way into the fog; the trees, the light
// falling through them and the eyes between them are [Wood]'s, drawn over it far to near (KLANG-00516, step 2)
vec3 vForestLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    return vWoodGround(t, eye.xz + dir.xz * t, vWoodFar(dir, sun));
  }
  return vec3(0.0);
}

// 5: space all round, seen through the glass of a dome: a nebula of magenta and deep blue, stars, a white dwarf where
// the moon would be, a red planet low on the left, now and then a shooting star; the dome's dark ribs with cool
// running lights rise from its rim and end in a ring of light short of the top, the crown open (the sky always seen, no
// roof), a lit bar at the foot from rib to rib; inside it a dark deck (VistaLook.Space)
// the gas, made once into the toolbox's picture (NEBULA_GLSL); the noise for the stars' random numbers
$NOISE3_GLSL

// a layer of stars: one at most in each cell of a grid [k] cells to the radian, [share] of the cells without one;
// each a soft point a pixel or two wide, of its own brightness and colour (most white, some warm, some blue),
// twinkling a little
vec3 vStarLayer(vec3 dir, float k, float share) {
  vec3 p = dir * k;
  vec3 cell = floor(p);
  float h = vHash3(cell);
  if (h < share) {
    return vec3(0.0);
  }
  // at least 0.3 of a cell from its edges, where a star of the widest is under 1 percent of its peak: none is cut
  vec3 at = vec3(vHash3(cell + 1.3), vHash3(cell + 2.7), vHash3(cell + 4.1)) * 0.4 + 0.3;
  float d = length(fract(p) - at) / k;
  float b = 0.25 + 0.75 * vHash3(cell + 8.9);
  // as wide as a star of the coarse layer at most, narrower in a finer one
  float wide = 2.2e-6 * min(1.0, (90.0 / k) * (90.0 / k));
  float hue = vHash3(cell + 5.5);
  vec3 tint = hue < 0.15 ? vec3(1.0, 0.78, 0.55) : (hue > 0.85 ? vec3(0.65, 0.78, 1.0) : vec3(0.88, 0.92, 1.0));
  return tint * b * exp(-d * d / wide) * (0.85 + 0.15 * sin(uVistaTime * (1.0 + 3.0 * h) + h * 60.0));
}

// a planet, large and low behind the stage on the left, lit by the white dwarf where the night's moon stands (the
// maintainer, 2026-12-15: "the lighting of the planet has to match the position where the 'sun' ... stands"; the
// dwarf so far off that its light comes along one direction), its night side turned away from it: a red desert
// world, no ring (the maintainer, 2026-12-15: "I also would somehow prefer Mars of Saturn (which is too clichee i
// find)"): rust and ochre plains with darker lands, a white cap at its pole, a thin dusty rim of air on its day side;
// its light and how much of the pixel it covers
vec4 vPlanet(vec3 dir) {
  vec3 at = normalize(vec3(-0.42, 0.14, -0.9));
  vec3 light = normalize(vec3(${Sky.MOON.x.toFixed(4)}, ${Sky.MOON.y.toFixed(4)}, ${Sky.MOON.z.toFixed(4)}));
  float sinR = sin(${PLANET.toFixed(3)});
  float cosA = dot(dir, at);
  // the pixel's place on the planet's disc, 0 in its middle, 1 at its edge, and the planet's normal there (the planet
  // so far off that its disc is flat to the eye; its near side faces the eye, along -at)
  vec3 o = (dir - at * cosA) / sinR;
  float q = length(o);
  float aa = fwidth(q) + 1e-4;
  float inside = (1.0 - smoothstep(1.0 - aa, 1.0, q)) * step(0.0, cosA);
  vec3 nrm = normalize(o - at * sqrt(max(1.0 - q * q, 0.0)));
  // its lands, worked out on the sphere (no seam): broad plains, darker uplands, finer marks the farther in
  float land = vNoise3(nrm * 2.3 + 1.7) * 0.65 + vNoise3(nrm * 6.1 + 4.2) * 0.35;
  vec3 ground = mix(vec3(0.20, 0.075, 0.035), vec3(0.30, 0.14, 0.065), smoothstep(0.30, 0.62, land));
  ground = mix(ground, vec3(0.10, 0.05, 0.035), smoothstep(0.62, 0.80, land) * 0.7);
  // the cap at its pole, its edge ragged
  float lat = dot(nrm, normalize(vec3(0.2, 1.0, 0.15)));
  float cap = smoothstep(0.84, 0.88, lat + 0.05 * (vNoise3(nrm * 9.0) - 0.5));
  ground = mix(ground, vec3(0.42, 0.40, 0.39), cap);
  float sun = smoothstep(-0.1, 0.45, dot(nrm, light));
  vec3 planet = ground * (0.04 + 0.9 * sun);
  planet += vec3(1.0, 0.60, 0.40) * pow(1.0 - max(dot(nrm, -at), 0.0), 3.0) * 0.22 * sun;
  return vec4(planet * inside, inside);
}

// now and then a shooting star: in one span of [METEOR] seconds in two, high in the sky, a short streak that fades
float vMeteor(vec3 dir) {
  float cell = floor(uVistaTime / ${METEOR.toFixed(1)});
  float s = uVistaTime - cell * ${METEOR.toFixed(1)};
  float on = step(0.5, vHash(vec2(cell, 3.3))) * step(s, 0.9);
  // mostly over the stage's side, where most eyes look
  vec3 from = normalize(vec3(vHash(vec2(cell, 1.1)) * 2.0 - 1.0, 0.35 + 0.5 * vHash(vec2(cell, 2.2)), -0.2 - 0.8 * vHash(vec2(cell, 4.4))));
  vec3 way = normalize(cross(from, vec3(0.0, 1.0, 0.0)) * (vHash(vec2(cell, 5.5)) < 0.5 ? -1.0 : 1.0) + vec3(0.0, -0.4, 0.0));
  vec3 head = normalize(from + way * s * 0.5);
  vec3 tail = normalize(from + way * max(s - 0.25, 0.0) * 0.5);
  vec3 seg = head - tail;
  float u = clamp(dot(dir - tail, seg) / max(dot(seg, seg), 1e-8), 0.0, 1.0);
  float d = length(dir - (tail + seg * u));
  return on * exp(-d * d / 1.5e-6) * u * (1.0 - s / 0.9) * step(0.0, dot(dir, from));
}

vec3 vSpaceLand(vec3 eye, vec3 dir, out float cover) {
  vec3 c = vNebulaAt(dir, uVistaTime);
  vec3 stars = vStarLayer(dir, 90.0, 0.93) + 0.5 * vStarLayer(dir, 220.0, 0.97) + 2.5 * vStarLayer(dir, 28.0, 0.985);
  c += (stars + vec3(0.9, 0.95, 1.0) * 1.5 * vMeteor(dir)) * (1.0 - 0.6 * clamp(length(c) * 3.0, 0.0, 1.0));
  // the white dwarf where the night's moon stands (Sky.MOON, where the flight's stop looks up): a hard white disc and
  // a wide cold glare
  vec3 toDwarf = normalize(vec3(${Sky.MOON.x.toFixed(4)}, ${Sky.MOON.y.toFixed(4)}, ${Sky.MOON.z.toFixed(4)}));
  float a = acos(clamp(dot(dir, toDwarf), -1.0, 1.0));
  float disc = 1.0 - smoothstep(0.030, 0.034, a);
  c += vec3(0.9, 0.95, 1.0) * (disc * 3.0 + 0.5 * exp(-a * 16.0) + 0.12 * exp(-a * 3.5));
  // the planet before all of it
  vec4 planet = vPlanet(dir);
  c = c * (1.0 - planet.a) + planet.rgb;
  vec3 lit = vec3(0.6, 0.8, 1.0);
  // (all worked out for every pixel and only then chosen between: a derivative inside a branch is not defined)
  // where the ray leaves the dome, a half sphere round the stage's middle with its foot on the deck, flattened to
  // DOME_HIGH of its width (the maintainer, 2026-12-14: "the roof of the spaceship is too high, maybe 75%", then a
  // half); worked out on the sphere it is when its height is stretched back
  vec3 squash = vec3(1.0, 1.0 / ${DOME_HIGH.toFixed(3)}, 1.0);
  vec3 se = eye * squash;
  vec3 sd = dir * squash;
  float sa = dot(sd, sd);
  float b = dot(se, sd);
  float q = dot(se, se) - ${(DOME * DOME).toFixed(1)};
  float out_ = (-b + sqrt(max(b * b - sa * q, 0.0))) / sa;
  vec3 on = eye + dir * out_;
  float up = asin(clamp(on.y / ${(DOME * DOME_HIGH).toFixed(1)}, -1.0, 1.0));
  // the ribs, along the dome's meridians, as wide all the way up, with a running light along each edge
  float step_ = 6.2831853 / ${RIBS.toFixed(1)};
  float off = abs(mod(atan(on.x, -on.z) + step_ * 0.5, step_) - step_ * 0.5) * length(on.xz);
  float px = fwidth(off) + 1e-4;
  float rib = (1.0 - smoothstep(${RIB.toFixed(2)} - px, ${RIB.toFixed(2)} + px, off)) * step(up, ${CROWN.toFixed(3)});
  float edgeLight = (1.0 - smoothstep(0.12, 0.12 + px, abs(off - ${(RIB - 0.2).toFixed(2)}))) * rib;
  // the ring where the ribs end, short of the top, and the band at the dome's foot
  float across = abs(up - ${CROWN.toFixed(3)}) * ${DOME.toFixed(1)};
  float qx = fwidth(across) + 1e-4;
  float ring = 1.0 - smoothstep(${RIB.toFixed(2)} - qx, ${RIB.toFixed(2)} + qx, across);
  float ringLight = 1.0 - smoothstep(0.15, 0.15 + qx, abs(across - ${(RIB * 0.5).toFixed(2)}));
  float fx = fwidth(on.y) + 1e-4;
  float foot = 1.0 - smoothstep(2.5 - fx, 2.5 + fx, on.y);
  float frame = max(max(rib, ring), foot);
  // just over the deck, a bar of the running lights' own width and light from each rib's edge light across the
  // wide gap to the next rib, none across a rib between its own two lights; the sun's rays on the deck run into it
  // (the maintainer, 2026-12-15: "the same thickness as the vertical lines to avoid aliassing ... the same color",
  // and 2026-12-16: "not in between them. So the short distance must not have them, but the long one does"; upright
  // on the dome as the ribs' lights are, so it is as thick on the screen, never a deck line seen edge on)
  float between_ribs = smoothstep(${(RIB - 0.32).toFixed(2)} - px, ${(RIB - 0.32).toFixed(2)} + px, off);
  float footBar = (1.0 - smoothstep(0.24 - fx, 0.24 + fx, on.y)) * between_ribs;
  // the glass darkens a little what lies behind it, below the ring only: the crown is open
  vec3 dome = c * (1.0 - 0.1 * step(up, ${CROWN.toFixed(3)}));
  dome = mix(dome, vec3(0.008, 0.009, 0.013), frame) + lit * 2.0 * max(max(edgeLight, ringLight * ring), footBar);
  // the deck, dark, where the ray meets it before the dome (its ring of lights where the plateau ends crossed the sun's
  // rays: the maintainer, 2026-12-15, "can the light ring connect with the vertical bars instead of crossing the sun
  // rays?"; now the bars from rib to rib above)
  float down = -eye.y / min(dir.y, -1e-4);
  vec3 hit = eye + dir * down;
  float r = length(hit.xz);
  // (the deck on the plateau is the theatre's floor, beyond it the deck's own dark: vFloorBeyond)
  vec3 dark = vec3(${SPACE_DECK.toFixed(3)}, ${SPACE_DECK.toFixed(3)}, ${(SPACE_DECK * 1.6).toFixed(4)});
  vec3 deckFloor = vFloorBeyond(down, hit.xz, dark, 20.0, 2.0);
  vec3 deck = deckFloor;
  // the sun's rays behind the stage: lit lines out from the stage's middle along the deck, one at each of the
  // audience's aisles' angles all the way round, so the crowd's half of the sun is made whole behind the band (the
  // maintainer, 2026-12-14: "the lit lines that complete the sun together with the audience"); a pulse of light
  // runs out along them, and they fade toward the dome's foot; the
  // theatre's floor ends at the surface behind the fence here too (floorEdge), so they run out from there
  float sector = ${(PI / TheatreTiers.LOWER).toFixed(5)};
  float across_ = abs(mod(atan(hit.x, hit.z) + sector * 0.5, sector) - sector * 0.5) * r;
  float ax = fwidth(across_) + 1e-4;
  float sunRay = 1.0 - smoothstep(${SUN_RAY.toFixed(2)} - ax, ${SUN_RAY.toFixed(2)} + ax, across_);
  float halo = exp(-across_ / ${(SUN_RAY * 4.0).toFixed(2)}) * 0.25;
  float pulse = 0.7 + 0.3 * sin(r * 0.08 - uVistaTime * 1.2);
  // each runs to the dome's foot, into a rib's foot between its two running lights, where the bars from rib to rib
  // end (the rays stand at the aisles' angles, the ribs at the same: 2 x LOWER of each)
  float reach = mix(1.0, 0.25, smoothstep(20.0, ${DOME.toFixed(1)}, r));
  deck += vec3(1.0, 0.78, 0.45) * ${SUN_LIGHT.toFixed(2)} * (sunRay + halo) * pulse * reach;
  float onDeck = step(dir.y, 0.0) * step(down, out_);
  cover = 1.0;
  return mix(dome, deck, onDeck);
}

// 4: the abbey's land: the plateau running out into a misty meadow (the hills and the ruin are [Abbey]'s things)
// how thick the mist lies low over the meadow toward the horizon, all round (the ruin's card lays its own over its
// stones)
float vAbbeyMist(vec3 dir) { return 0.45 * exp(-abs(dir.y) * 40.0); }

vec3 vAbbeyLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    // (the mist on the meadow only: the land never lights the theatre's floor, KLANG-00517)
    return vFloorBeyond(t, eye.xz + dir.xz * t, vShape(t, 120.0, 0.0) + uVistaMist * vAbbeyMist(dir), 30.0, 2.0);
  }
  // (in the air over the meadow, all round: a veil, it covers as much as it shines, so the band and the wall agree)
  cover = vAbbeyMist(dir);
  return uVistaMist * cover;
}

// 6: the desert: its sky only; the sand, the statue and the ruins stand in the far scene ([Desert])
vec3 vDesertLand(vec3 eye, vec3 dir, out float cover) {
  cover = 0.0;
  return vec3(0.0);
}

// a land drawn all round the theatre (every land), seen from [eye] along [dir]: its light,
// already times how much of the pixel it covers, and that cover ([cover]); where it covers nothing, the sky
// (every program is made for one land, `VISTA` its kind ([VistaLook.kind]), and holds only that land's code,
// KLANG-00515; the closed wall and the tour none; a land's things are its [FarLand]'s, the forest's trees [Wood]'s cards)
vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
#if VISTA == 1
  return vSeaLand(eye, dir, sun, cover);
#elif VISTA == 2
  return vPeaksLand(eye, dir, cover);
#elif VISTA == 3
  return vForestLand(eye, dir, sun, cover);
#elif VISTA == 4
  return vAbbeyLand(eye, dir, sun, cover);
#elif VISTA == 5
  return vSpaceLand(eye, dir, cover);
#elif VISTA == 6
  return vDesertLand(eye, dir, cover);
#else
  cover = 0.0;
  return vec3(0.0);
#endif
}
"""
