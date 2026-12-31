/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.theatre.Heading
import io.peekandpoke.klang.viz.liveact.theatre.Sky
import io.peekandpoke.klang.viz.liveact.theatre.TheatreTiers
import io.peekandpoke.klang.viz.liveact.toFixed
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor

/**
 * The dome over the theatre afloat in space ([VistaLook.Spaceship]): its radius round the stage's middle, in metres (wide
 * enough that every camera stands inside it); how many ribs rise from its rim; each rib's half width, in metres; how
 * high up they end, in a ring, as an angle over the horizon from the middle (radians: the crown above stays open, the
 * sky always seen); and how bright the deck inside it is (its blue a little more).
 */
internal const val DOME = 150.0
internal const val RIBS = 16.0
internal const val RIB = 2.1
internal const val CROWN = 1.05

/** How round the corners of the dome's windows are, where a rib meets the sill at the foot or the ring: metres. */
internal const val WINDOW_ROUND = 4.0

/** How high the sill at the dome's foot stands under the windows, in metres: room for the running light on it. */
internal const val SILL = 0.44

internal const val SPACE_DECK = 0.016

/**
 * What makes the dome's windows read as windows of a vessel and not as screens (the maintainer, 2026-12-19: "less
 * like giant screens but really like windows of a vessel ... 1. Real frames 2. Faint reflections (need to cheap)
 * 3. Some hints of the ships outside"; the windows stay as big as they are: "Imagine an advanced civ has such a
 * material"):
 * - [FRAME_DEEP]: how deep a frame is, in metres, from its inner face (where the running lights are) out to the
 *   glass: its side face shows from every camera off the dome's middle.
 * - [GLASS_MIRROR]: how much of the lit lines on the deck and of the crowd's lights the glass mirrors, seen straight
 *   on (more at a flat angle).
 * - The vessel's outer ring beyond the glass: [RING_HIGH] m over the deck, [RING_WIDE] m off its axis, half as wide
 *   as [RING_BAND] m, with [RING_PARTS] hull plates round it. Near enough that it moves against the stars as the
 *   camera does.
 */
internal const val FRAME_DEEP = 4.0

/** The running light round each window: half its width, in metres, and how strong it is (it was 0.12 and 2.0). */
internal const val PANE_LIGHT_WIDE = 0.07
internal const val PANE_LIGHT = 0.30
internal const val GLASS_MIRROR = 0.3
internal const val RING_HIGH = 260.0
internal const val RING_WIDE = 560.0
internal const val RING_BAND = 13.0
internal const val RING_PARTS = 96.0

/**
 * Where the white dwarf stands: as high as the night's moon, in the middle of the window the moon stands in or beside
 * (the ribs stand a step apart, one straight ahead). The moon itself stands over a stair that runs all the way down
 * ([Sky.MOON]), and the dome has a rib at every such stair, so the dwarf at the moon's own place stood behind a rib
 * (the maintainer, 2026-12-19: "the sun/moon now sits directly behind the window-frame").
 */
internal val DWARF: Heading = Heading.of(
    round = (floor(atan2(Sky.MOON.x, Sky.MOON.z) / (2 * PI / RIBS)) + 0.5) * (2 * PI / RIBS),
    high = Sky.MOON.height,
)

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
internal const val SUN_LIGHT = 0.42

/** The planet in space ([VistaLook.Spaceship]): how large it looks, its radius as an angle (radians). */
internal const val PLANET = 0.25

/** How far round to either side of straight behind the stage the far vessels fly, in hundredths of a radian. */
internal const val VESSEL_WAY = 130.0

/**
 * A far vessel's jump (the maintainer, 2026-12-30: "just like the birds over the ocean sometimes diving into the water,
 * can we rarely have one of the far space ships do a "hyper jump""): its drive flares up for [JUMP_FLARE] seconds, in
 * [JUMP_LEAP] seconds it is drawn out into a streak [JUMP_FAR] hundredths of a radian ahead, and it is gone; [JUMP_AWAY]
 * seconds after it left, one drops out of a jump in its place, so there are always as many. The only quick thing about
 * them: the vessels stay slow.
 */
internal const val JUMP_FLARE = 3.5
internal const val JUMP_LEAP = 0.55
internal const val JUMP_FAR = 34.0
internal const val JUMP_AWAY = 26.0

/** How often a shooting star may cross space ([VistaLook.Spaceship]): one span in two of so many seconds has one. */
internal const val METEOR = 9.0

/**
 * Space's own code after [VISTA_GLSL], for its programs only: the stars, the planet, the shooting stars and
 * the dome with its deck (`vLand`). Nothing stands there ([Spaceship]): its pass draws it whole.
 *
 * Cost: before the planet's noises were kept to its disc, some 1 ms a frame more than the red planet and the plain
 * frames before it (2026-12-29, the development machine, 1600 by 900, from the front by day).
 */
internal val VISTA_SPACESHIP_GLSL = """$VISTA_GLSL

// space all round, seen through the glass of a dome: indigo gas with gold dust in it, stars, a white dwarf
// beside where the moon would be, a planet of pale gold cloud low on the left with another ship before it, a small moon,
// now and then a shooting star; the dome's ribs, worn metal with thin warm running lights, rise from its rim
// and end in a ring of light short of the top, the crown open (the sky always seen, no
// roof), a lit bar at the foot from rib to rib; inside it a dark deck (VistaLook.Spaceship)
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

// the land's motif, a planet, large and low behind the stage on the left, lit by the white dwarf (DWARF) (the
// maintainer, 2026-12-15: "the lighting of the planet has to match the position where the 'sun' ... stands"; the
// dwarf so far off that its light comes along one direction): a world of pale gold cloud in bands, drawn out and
// curled where two bands pass each other, its shaded side indigo as the sky, no ring ("too clichee"). A red desert
// world a third as large until 2026-12-29. Its light and how much of the pixel it covers
vec4 vPlanet(vec3 dir) {
  vec3 at = normalize(vec3(-0.30, 0.085, -0.95));
  vec3 light = normalize(vec3(${DWARF.x.toFixed(4)}, ${DWARF.y.toFixed(4)}, ${DWARF.z.toFixed(4)}));
  float sinR = sin(${PLANET.toFixed(3)});
  float cosA = dot(dir, at);
  // the pixel's place on the planet's disc, 0 in its middle, 1 at its edge, and the planet's normal there (the planet
  // so far off that its disc is flat to the eye; its near side faces the eye, along -at)
  vec3 o = (dir - at * cosA) / sinR;
  float q = length(o);
  float aa = fwidth(q) + 1e-4;
  float inside = (1.0 - smoothstep(1.0 - aa, 1.0, q)) * step(0.0, cosA);
  // (its noises only on its disc; nothing below asks the pixels beside it)
  if (inside <= 0.0) {
    return vec4(0.0);
  }
  vec3 nrm = normalize(o - at * sqrt(max(1.0 - q * q, 0.0)));
  // its bands across a tilted axis, worked out on the sphere (no seam)
  vec3 axis = normalize(vec3(0.42, 1.0, 0.18));
  float lat = dot(nrm, axis);
  float curl = vNoise3(nrm * vec3(2.2, 7.0, 2.2)) - 0.5;
  float wisp = vNoise3(nrm * vec3(4.0, 34.0, 4.0) + vec3(0.0, curl * 5.0, 2.0)) - 0.5;
  float along = lat * 15.0 + 0.9 * curl + 0.45 * wisp;
  // (cut rather than blended, a far thing drawn in few strokes: a broad band, a narrow dark one now and then)
  float bands = smoothstep(-0.35, 0.35, sin(along)) * 0.6 + smoothstep(-0.2, 0.2, sin(along * 2.3 + 1.0)) * 0.4;
  float dark = smoothstep(0.82, 0.95, sin(along * 0.61 + 0.6));
  vec3 ground = mix(vec3(0.150, 0.094, 0.056), vec3(0.340, 0.232, 0.112), bands);
  ground = mix(ground, vec3(0.085, 0.048, 0.034), 0.75 * dark) * (0.92 + 0.4 * wisp);
  float sun = smoothstep(-0.05, 0.85, dot(nrm, light));
  vec3 planet = mix(vec3(0.012, 0.014, 0.038), ground, sun);
  // (its air, lit where it is day, and the edge falling back into the dark)
  float edge = 1.0 - clamp(dot(nrm, -at), 0.0, 1.0);
  planet *= 1.0 - 0.55 * edge * edge;
  planet += vec3(0.85, 0.62, 0.34) * pow(edge, 4.0) * 0.16 * sun;
  // (a thin line of air round its night side, so the whole round is read)
  planet += vec3(0.10, 0.13, 0.30) * pow(edge, 6.0) * 0.5 * (1.0 - sun);
  return vec4(planet * inside, inside);
}

// a small moon of it, off to the right, grey, lit from the same side
vec4 vSmallMoon(vec3 dir) {
  vec3 at = normalize(vec3(0.135, 0.120, -0.95));
  vec3 light = normalize(vec3(${DWARF.x.toFixed(4)}, ${DWARF.y.toFixed(4)}, ${DWARF.z.toFixed(4)}));
  float cosA = dot(dir, at);
  vec3 o = (dir - at * cosA) / 0.021;
  float q = length(o);
  float aa = fwidth(q) + 1e-4;
  float inside = (1.0 - smoothstep(1.0 - aa, 1.0, q)) * step(0.0, cosA);
  // (its noises only on its disc; nothing below asks the pixels beside it)
  if (inside <= 0.0) {
    return vec4(0.0);
  }
  vec3 nrm = normalize(o - at * sqrt(max(1.0 - q * q, 0.0)));
  float sun = smoothstep(0.25, 0.95, dot(nrm, light));
  vec3 grey = vec3(0.24, 0.22, 0.20) * (0.65 + 0.6 * vNoise3(nrm * 5.6 + 11.0));
  return vec4(mix(vec3(0.010, 0.012, 0.030), grey, sun) * inside, inside);
}

// how far [p] lies outside the edge from [a] to [b], whose inside is on the right of the way
float vEdge(vec2 p, vec2 a, vec2 b) {
  vec2 way = normalize(b - a);
  return dot(p - a, vec2(-way.y, way.x));
}

// another ship, drifting low before the planet: a long hull drawn out to its bow, cut in a few dark planes, its upper
// ones in the dwarf's light, a few lit windows. In angles round (x, from straight behind the stage) and up (y),
// hundredths of a radian; its light and how much of the pixel it covers
vec4 vOtherShip(vec3 dir) {
  vec2 p = vec2(atan(dir.x, -dir.z), asin(clamp(dir.y, -1.0, 1.0))) * 100.0;
  p -= vec2(-37.0 + 1.5 * sin(uVistaTime * 0.011), 3.4 + 0.3 * sin(uVistaTime * 0.07));
  p = vec2(0.995 * p.x - 0.0998 * p.y, 0.0998 * p.x + 0.995 * p.y);
  // (the hull from its stern, cut aslant, to the bow; the bridge far back on it; a fin under the stern)
  float hull = max(max(vEdge(p, vec2(-17.0, 1.5), vec2(-3.0, 1.9)), vEdge(p, vec2(-3.0, 1.9), vec2(21.0, -0.5))),
    max(vEdge(p, vec2(21.0, -0.5), vec2(5.0, -1.5)), max(vEdge(p, vec2(5.0, -1.5), vec2(-15.5, -1.0)),
      vEdge(p, vec2(-15.5, -1.0), vec2(-17.0, 1.5)))));
  float bridge = max(max(vEdge(p, vec2(-13.5, 1.4), vec2(-12.2, 3.6)), vEdge(p, vec2(-12.2, 3.6), vec2(-8.6, 3.3))),
    max(vEdge(p, vec2(-8.6, 3.3), vec2(-3.2, 1.7)), 1.4 - p.y));
  float fin = max(max(vEdge(p, vec2(-7.0, -1.0), vec2(-12.5, -3.0)), vEdge(p, vec2(-12.5, -3.0), vec2(-14.6, -2.8))),
    max(vEdge(p, vec2(-14.6, -2.8), vec2(-14.0, -1.0)), p.y + 0.9));
  float d = min(hull, min(bridge, fin));
  float px = fwidth(p.y) + 1e-4;
  float k = clamp(0.5 - d / px, 0.0, 1.0);
  // its planes: over the long edge that runs from stern to bow it lies in the light, under it in shade; the bridge's
  // sloping front is its lightest
  float ridge = p.y - (0.55 - 0.045 * p.x);
  float upper = clamp(0.5 + ridge / px, 0.0, 1.0);
  float slope = clamp(0.5 - (bridge) / px, 0.0, 1.0);
  float front = clamp(0.5 + (p.x + 9.4 + 0.5 * (p.y - 1.4)) / px, 0.0, 1.0);
  vec3 c = mix(vec3(0.011, 0.012, 0.022), vec3(0.046, 0.040, 0.042), upper);
  c = mix(c, mix(vec3(0.030, 0.028, 0.034), vec3(0.074, 0.060, 0.050), front), slope * (1.0 - clamp(0.5 - hull / px, 0.0, 1.0)));
  // (the hull's long sides in three lengths, each a tone of its own)
  c *= 1.0 - 0.22 * clamp(0.5 + (p.x - 7.0 - p.y) / px, 0.0, 1.0) + 0.16 * clamp(0.5 - (p.x + 6.5 + p.y) / px, 0.0, 1.0);
  // the edge toward the light, drawn thin
  c += vec3(0.30, 0.22, 0.13) * smoothstep(-0.16 - px, -0.02, d) * upper * 0.8;
  // a few windows, in two short groups, not a row from end to end
  float cell = floor(p.x * 1.9);
  vec2 pane = vec2((fract(p.x * 1.9) - 0.5) / 1.9, p.y - 0.02 + 0.045 * p.x);
  float group = step(-10.5, p.x) * step(p.x, -5.0) + step(2.5, p.x) * step(p.x, 5.6);
  float window = exp(-dot(pane, pane) * 170.0) * step(0.35, vHash(vec2(cell, 6.0))) * group;
  c += vec3(1.0, 0.72, 0.38) * 0.6 * window;
  return vec4(c * k, k);
}

// a vessel far off on its way, [size] hundredths of a radian long, its bow toward +x: [p] from its middle, [px] a
// pixel; a long wedge, its upper planes in the light, a tower far back, two lit windows and the drive's cold glow,
// [burn] times as bright
vec4 vVessel(vec2 p, float size, float px, float burn) {
  p /= size;
  px /= size;
  // (nothing of it so far out: most of the sky)
  if (p.x > 0.6 || p.x < -1.6 || abs(p.y) > 0.4) {
    return vec4(0.0);
  }
  float bow = clamp(0.5 - p.x, 0.0, 1.0);
  float hull = max(abs(p.y) - (p.y > 0.0 ? 0.075 : 0.05) * min(bow * 1.6, 1.0), abs(p.x) - 0.5);
  float tower = max(max(abs(p.x + 0.30) - 0.07 + 0.35 * (p.y - 0.06), p.y - 0.14), 0.02 - p.y);
  float k = clamp(0.5 - min(hull, tower) / px, 0.0, 1.0);
  vec3 c = mix(vec3(0.012, 0.013, 0.022), vec3(0.075, 0.066, 0.062), clamp(0.5 + (p.y - 0.012) / px, 0.0, 1.0));
  float soft = 0.0002 + px * px;
  vec2 w1 = p - vec2(-0.08, 0.0);
  vec2 w2 = p - vec2(0.12, -0.004);
  c += vec3(1.0, 0.72, 0.38) * 0.5 * (exp(-dot(w1, w1) / soft) + exp(-dot(w2, w2) / soft)) * 0.0002 / soft;
  vec2 stern = p + vec2(0.53, 0.0);
  float trail = exp(-abs(stern.y) * 60.0) * exp(stern.x * 7.0) * step(stern.x, 0.0);
  vec3 drive = vec3(0.45, 0.70, 1.0) * (0.5 * exp(-dot(stern, stern) * 700.0) + 0.16 * trail) * burn;
  return vec4(c * k + drive * (1.0 - k), k);
}

// the light of a vessel's jump: [p] from its middle, its bow toward +x, [px] a pixel, [s] seconds since it leapt. Leaving, its
// streak runs ahead, faster and faster, its end after it, and closes in a small flash; coming, it runs in from astern and
// slows down
vec3 vJump(vec2 p, float px, float s) {
  bool comes = s > ${(JUMP_AWAY / 2).toFixed(1)};
  float t = comes ? s - ${(JUMP_AWAY - JUMP_LEAP).toFixed(2)} : s;
  if (t < 0.0 || t > 2.0 || abs(p.y) > 6.0) {
    return vec3(0.0);
  }
  float a = clamp(t / ${JUMP_LEAP.toFixed(2)}, 0.0, 1.0);
  float b = clamp((t - 0.22) / ${JUMP_LEAP.toFixed(2)}, 0.0, 1.0);
  float head = ${JUMP_FAR.toFixed(1)} * (comes ? -pow(1.0 - a, 3.0) : a * a * a);
  float tail = ${JUMP_FAR.toFixed(1)} * (comes ? -pow(1.0 - b, 3.0) : b * b * b);
  // (as bright all in all however wide a pixel is)
  float wide = 0.045 + 0.8 * px;
  float along = clamp((p.x - tail) / max(head - tail, 1e-3), 0.0, 1.0);
  float off = length(vec2(p.x - mix(tail, head, along), p.y)) / wide;
  float streak = exp(-off * off) * along * sqrt(along) * step(1e-3, head - tail) * 0.07 / wide;
  // the flash: where it is gone, or where it is there again; a point with two thin rays
  vec2 f = p - vec2(comes ? 0.0 : ${JUMP_FAR.toFixed(1)}, 0.0);
  float since = t - ${JUMP_LEAP.toFixed(2)};
  float flash = since < 0.0 ? 0.0 : exp(-since * 5.0) * (1.0 - smoothstep(1.0, 1.4, since));
  float star = exp(-dot(f, f) * 5.0) + 0.5 * exp(-abs(f.x) * 1.1 - abs(f.y) / wide) + 0.3 * exp(-abs(f.y) * 1.8 - abs(f.x) / wide);
  return vec3(0.62, 0.82, 1.0) * (2.2 * streak + (comes ? 0.8 : 1.6) * flash * star);
}

// the vessels on their ways across the sky behind the stage, a few and very slow (the maintainer, 2026-12-29: "it needs
// to be pretty slow otherwise the scale might read as tiny"): each its height, its length and how fast, all on the
// same slight slant. Each jumps now and then, one of them about once in a minute (JUMP_FLARE); the two that fly together
// one after the other
void vVessels(vec3 dir, inout vec3 c) {
  vec2 at = vec2(atan(dir.x, -dir.z), asin(clamp(dir.y, -1.0, 1.0))) * 100.0;
  float px = fwidth(at.y) + 1e-4;
  for (int i = 0; i < 4; i++) {
    // (height, length, hundredths of a radian a second and its way, where it starts)
    vec4 way = i == 0 ? vec4(17.0, 4.6, 0.26, 78.0) : i == 1 ? vec4(19.4, 2.4, 0.26, 73.0)
      : i == 2 ? vec4(9.0, 3.2, -0.19, 128.0) : vec4(27.0, 6.5, -0.32, 40.0);
    float x = mod(way.w + way.z * uVistaTime, ${(2 * VESSEL_WAY).toFixed(1)}) - ${VESSEL_WAY.toFixed(1)};
    vec2 p = at - vec2(x, way.x + 0.04 * x);
    p = vec2(p.x * sign(way.z) + 0.04 * p.y * sign(way.z), p.y - 0.04 * p.x);
    // (it jumps every so many seconds, and how far into that it starts; the lowest, the one the total sees, the most often)
    vec2 jumps = i == 0 ? vec2(167.0, 98.6) : i == 1 ? vec2(167.0, 97.5) : i == 2 ? vec2(139.0, 60.0) : vec2(211.0, 100.0);
    float s = mod(uVistaTime + jumps.y, jumps.x) - ${JUMP_FLARE.toFixed(1)};
    // its drive flares up before the leap and dies down after it came
    float flare = s < ${JUMP_AWAY.toFixed(1)} ? smoothstep(${(-JUMP_FLARE).toFixed(1)}, 0.0, s) : exp(${JUMP_AWAY.toFixed(1)} - s);
    float there = 1.0 - smoothstep(0.0, 0.12, s) * step(s, ${JUMP_AWAY.toFixed(1)});
    vec4 vessel = vVessel(p, way.y, px, 1.0 + 5.0 * flare * flare) * there;
    vessel.rgb += vJump(p, px, s);
    // (it comes out of the dark and goes into it, far round to the sides)
    float seen = 1.0 - smoothstep(${(VESSEL_WAY * 0.75).toFixed(1)}, ${(VESSEL_WAY * 0.97).toFixed(1)}, abs(x));
    c = c * (1.0 - vessel.a * seen) + vessel.rgb * seen;
  }
}

// the worn metal of the frames: [round_] m across from the rib's middle, [high] m along it; plates
// with seams, scratches that show the bright metal; [seed] the frame's own
vec3 vMetal(float round_, float high, float seed) {
  float part = floor(high / 9.0);
  float seam = abs(fract(high / 9.0) - 0.5) * 9.0;
  float cut = vCover(4.44 - seam);
  float rubbed = vNoise(vec2(round_ * 1.7 + seed * 7.0, high * 0.23)) * vNoise(vec2(round_ * 5.3 + 9.0, high * 0.9) + seed);
  vec3 c = vec3(0.036, 0.031, 0.027) * (0.75 + 0.5 * vHash(vec2(part, seed)));
  // (the raised middle of the frame, a step lighter)
  c *= 1.0 + 0.5 * vCover(abs(round_) - ${(RIB * 0.55).toFixed(2)});
  c += vec3(0.060, 0.041, 0.023) * smoothstep(0.30, 0.66, rubbed);
  return c * (1.0 - 0.7 * cut);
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

// how deep inside a window's pane the place [on] of the dome lies, in metres (below 0: on a rib, the sill, the ring
// or in a corner's round; above the ring the crown is open, and it is how far above the ring)
float vPaneDeep(vec3 on) {
  float up = asin(clamp(on.y / ${(DOME * DOME_HIGH).toFixed(1)}, -1.0, 1.0));
  float step_ = 6.2831853 / ${RIBS.toFixed(1)};
  float off = abs(mod(atan(on.x, -on.z) + step_ * 0.5, step_) - step_ * 0.5) * length(on.xz);
  float below = (${CROWN.toFixed(3)} - up) * ${DOME.toFixed(1)} - ${RIB.toFixed(2)};
  vec2 inPane = vec2(off - ${RIB.toFixed(2)}, min(on.y - ${SILL.toFixed(2)}, below));
  float deep = ${WINDOW_ROUND.toFixed(1)} - length(max(vec2(${WINDOW_ROUND.toFixed(1)}) - inPane, 0.0));
  return up <= ${CROWN.toFixed(3)} ? deep : (up - ${CROWN.toFixed(3)}) * ${DOME.toFixed(1)} - ${RIB.toFixed(2)};
}

// the vessel's outer ring beyond the glass: a flat band round the vessel's axis, high over the deck and a little
// tilted, dark hull plates with seams, small lights along its inner edge, its plates toward the white dwarf lit;
// its light and how much of the pixel it covers
vec4 vOuterRing(vec3 eye, vec3 dir, vec3 toDwarf) {
  vec3 axis = normalize(vec3(0.16, 1.0, 0.10));
  vec3 middle = vec3(0.0, ${RING_HIGH.toFixed(1)}, 0.0);
  float t = dot(axis, middle - eye) / max(dot(axis, dir), 1e-4);
  vec3 p = eye + dir * t - middle;
  float r = length(p);
  float across = abs(r - ${RING_WIDE.toFixed(1)});
  // (its edge no softer than the band is wide: far off along the ring's plane a pixel spans the whole sky)
  float px = min(fwidth(across), ${(RING_BAND * 0.5).toFixed(1)}) + 1e-4;
  float band = (1.0 - smoothstep(${RING_BAND.toFixed(1)} - px, ${RING_BAND.toFixed(1)} + px, across)) * step(0.0, dot(axis, dir));
  float round_ = atan(p.x, p.z) * ${(RING_PARTS / (2 * PI)).toFixed(4)};
  float part = floor(round_);
  float along = fract(round_);
  // the seams between the plates, and a line along the band's middle
  float seam = 1.0 - 0.5 * (1.0 - smoothstep(0.0, 0.06, min(along, 1.0 - along)));
  seam *= 1.0 - 0.4 * (1.0 - smoothstep(0.0, 1.2, across));
  float day = max(dot(normalize(p), toDwarf), 0.0);
  vec3 hull = vec3(0.012, 0.014, 0.019) * (0.6 + 0.8 * vHash(vec2(part, 7.7))) * seam;
  hull += vec3(0.9, 0.95, 1.0) * 0.05 * day * day;
  // a small light on some plates, at the inner edge
  float lamp = step(0.72, vHash(vec2(part, 2.9)));
  vec2 from = vec2((along - 0.5) * ${(2 * PI * RING_WIDE / RING_PARTS).toFixed(2)}, r - ${(RING_WIDE - RING_BAND * 0.7).toFixed(1)});
  float glow = exp(-dot(from, from) / (1.5 + px * px * 2.0));
  hull += mix(vec3(1.0, 0.78, 0.45), vec3(0.6, 0.8, 1.0), step(0.5, vHash(vec2(part, 5.1)))) * 0.8 * lamp * glow;
  return vec4(hull * band, band);
}

vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  vec3 c = vNebulaAt(dir, uVistaTime);
  vec3 stars = vStarLayer(dir, 90.0, 0.93) + 0.5 * vStarLayer(dir, 220.0, 0.97) + 2.5 * vStarLayer(dir, 28.0, 0.985);
  c += (stars + vec3(0.9, 0.95, 1.0) * 1.5 * vMeteor(dir)) * (1.0 - 0.6 * clamp(length(c) * 3.0, 0.0, 1.0));
  // the white dwarf, in the window beside where the night's moon stands (DWARF): a hard white disc and a wide cold
  // glare
  vec3 toDwarf = normalize(vec3(${DWARF.x.toFixed(4)}, ${DWARF.y.toFixed(4)}, ${DWARF.z.toFixed(4)}));
  float a = acos(clamp(dot(dir, toDwarf), -1.0, 1.0));
  float disc = 1.0 - smoothstep(0.030, 0.034, a);
  c += vec3(0.9, 0.95, 1.0) * (disc * 3.0 + 0.5 * exp(-a * 16.0) + 0.12 * exp(-a * 3.5));
  // the planet before all of it
  vec4 planet = vPlanet(dir);
  c = c * (1.0 - planet.a) + planet.rgb;
  vec4 little = vSmallMoon(dir);
  c = c * (1.0 - little.a) + little.rgb;
  vVessels(dir, c);
  vec4 ship = vOtherShip(dir);
  c = c * (1.0 - ship.a) + ship.rgb;
  // and the vessel's own outer ring before the planet and the stars
  vec4 outer = vOuterRing(eye, dir, toDwarf);
  c = c * (1.0 - outer.a) + outer.rgb;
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
  // the ring where the ribs end, short of the top, and the sill at the dome's foot
  float across = abs(up - ${CROWN.toFixed(3)}) * ${DOME.toFixed(1)};
  float qx = fwidth(across) + 1e-4;
  float ring = 1.0 - smoothstep(${RIB.toFixed(2)} - qx, ${RIB.toFixed(2)} + qx, across);
  float fx = fwidth(on.y) + 1e-4;
  float foot = 1.0 - smoothstep(${SILL.toFixed(2)} - fx, ${SILL.toFixed(2)} + fx, on.y);
  // the frame round each window, its corners rounded: how deep inside a pane the point lies, from the rib beside
  // it and from the sill or the ring above, whichever is nearer, and in a corner from the round that fills it
  // (the maintainer, 2026-12-17: "The space-ship is a pressurized vessel and should not have any such corner any
  // where. They need to be rounded, not too much though"); above the ring the crown is open
  float below = (${CROWN.toFixed(3)} - up) * ${DOME.toFixed(1)} - ${RIB.toFixed(2)};
  vec2 inPane = vec2(off - ${RIB.toFixed(2)}, min(on.y - ${SILL.toFixed(2)}, below));
  float deep = ${WINDOW_ROUND.toFixed(1)} - length(max(vec2(${WINDOW_ROUND.toFixed(1)}) - inPane, 0.0));
  float dx = fwidth(deep) + 1e-4;
  float framed = max(1.0 - smoothstep(-dx, dx, deep), max(rib, foot));
  float frame = mix(ring, max(framed, ring), step(up, ${CROWN.toFixed(3)}));
  // one running light round each window, in the frame a hand's width off the glass, round the corners with it: up
  // each rib's edge, along the ring, and just over the deck from rib to rib, where the sun's rays on the deck run
  // into it; none across a rib between its own two lights (the maintainer, 2026-12-15: "the same thickness as the
  // vertical lines to avoid aliassing ... the same color", and 2026-12-16: "not in between them. So the short
  // distance must not have them, but the long one does"; upright on the dome, so it is as thick on the screen)
  // (dimmer and thinner since 2026-12-20: at full strength and 24 cm it made a bright outline round each pane, which
  // "shouts 'screen'", the maintainer)
  float paneLight = (1.0 - smoothstep(${PANE_LIGHT_WIDE.toFixed(2)}, ${PANE_LIGHT_WIDE.toFixed(2)} + dx, abs(deep + 0.2)))
    * step(up, ${CROWN.toFixed(3)});
  // the glass lies FRAME_DEEP further out than the frames' inner faces: where the ray leaves that wider dome
  float q2 = dot(se, se) - ${((DOME + FRAME_DEEP) * (DOME + FRAME_DEEP)).toFixed(1)};
  vec3 on2 = eye + dir * ((-b + sqrt(max(b * b - sa * q2, 0.0))) / sa);
  float deep2 = vPaneDeep(on2 * ${(DOME / (DOME + FRAME_DEEP)).toFixed(5)});
  // a frame's side face: where the look passes the inner face's edge but meets the frame before the glass. It
  // faces back along the look's way across the dome; lit where that is toward the white dwarf, whose light falls
  // in through the window beside it, and a little by its own running light
  float ex = min(fwidth(deep2), 0.5) + 1e-4;
  float reveal = (1.0 - frame) * (1.0 - smoothstep(-ex, ex, deep2));
  vec3 out3 = normalize(on * vec3(1.0, ${(1.0 / (DOME_HIGH * DOME_HIGH)).toFixed(3)}, 1.0));
  vec3 sideways = dir - out3 * dot(dir, out3);
  float faces = max(dot(-normalize(sideways + vec3(1e-5)), toDwarf), 0.0);
  vec3 side = vec3(0.022, 0.025, 0.033) + vec3(0.9, 0.95, 1.0) * 0.10 * faces + lit * 0.015;
  // the glass darkens a little what lies behind it, below the ring only: the crown is open; and it mirrors the
  // inside faintly (one mirrored ray, no pass of its own), more at a flat angle
  float glass = step(up, ${CROWN.toFixed(3)});
  vec3 back = reflect(dir, -out3);
  // the crowd's lights, where the mirrored look comes down among them (seldom: the dome's glass leans over the deck)
  float fall = (6.0 - on2.y) / min(back.y, -1e-4);
  vec2 seenAt = on2.xz + back.xz * fall;
  float far_ = length(seenAt);
  float crowd = smoothstep(18.0, 28.0, far_) * (1.0 - smoothstep(54.0, 66.0, far_)) * smoothstep(-6.0, 6.0, seenAt.y);
  crowd *= 0.45 + 0.55 * vNoise(seenAt * 0.35);
  // and the sun's rays on the deck below the glass, which is what the glass above them mirrors: the same lines
  // (see the deck below), upside down in the pane
  vec2 deckAt = on2.xz - back.xz * (on2.y / min(back.y, -1e-4));
  float deckFar = length(deckAt);
  float sector_ = ${(PI / TheatreTiers.LOWER).toFixed(5)};
  float beside = abs(mod(atan(deckAt.x, deckAt.y) + sector_ * 0.5, sector_) - sector_ * 0.5) * deckFar;
  float bx = min(fwidth(beside), ${(SUN_RAY * 6.0).toFixed(2)}) + 1e-4;
  float rayLine = 1.0 - smoothstep(${SUN_RAY.toFixed(2)} - bx, ${SUN_RAY.toFixed(2)} + bx, beside);
  rayLine += exp(-beside / ${(SUN_RAY * 4.0).toFixed(2)}) * 0.25;
  rayLine *= (0.7 + 0.3 * sin(deckFar * 0.08 - uVistaTime * 1.2)) * mix(1.0, 0.25, smoothstep(20.0, ${DOME.toFixed(1)}, deckFar));
  rayLine *= smoothstep(60.0, 72.0, deckFar) * step(deckFar, ${DOME.toFixed(1)});
  float flat_ = pow(1.0 - clamp(dot(dir, out3), 0.0, 1.0), 4.0);
  vec3 mirrored = vec3(1.0, 0.85, 0.6) * crowd + vec3(1.0, 0.78, 0.45) * ${SUN_LIGHT.toFixed(2)} * rayLine;
  mirrored *= step(back.y, 0.0);
  vec3 dome = c * (1.0 - 0.1 * glass) + mirrored * glass * (${GLASS_MIRROR.toFixed(3)} + 0.5 * flat_);
  dome = mix(dome, side, reveal);
  // the frames: worn metal, warm from the stage's light below, and a bright worn edge all round each window
  float rib_ = floor(atan(on.x, -on.z) / step_ + 0.5);
  float beside_ = mod(atan(on.x, -on.z) + step_ * 0.5, step_) - step_ * 0.5;
  vec3 metal = vMetal(mix(on.y * 0.8 + 3.0, beside_ * length(on.xz), rib), mix(atan(on.x, -on.z) * ${DOME.toFixed(1)}, on.y, rib), rib_);
  metal *= 0.55 + 0.9 * exp(-max(on.y, 0.0) / 26.0);
  float lip = smoothstep(-1.1, -0.2, deep) * step(up, ${CROWN.toFixed(3)});
  metal += vec3(0.10, 0.070, 0.036) * lip * (0.5 + 0.9 * vNoise(vec2(on.y * 0.8 + off, atan(on.x, -on.z) * 60.0)));
  dome = mix(dome, metal, frame) + vec3(1.0, 0.74, 0.42) * ${PANE_LIGHT.toFixed(2)} * paneLight;
  // the deck, dark, where the ray meets it before the dome (its ring of lights where the plateau ends crossed the sun's
  // rays: the maintainer, 2026-12-15, "can the light ring connect with the vertical bars instead of crossing the sun
  // rays?"; now the bars from rib to rib above)
  float down = -eye.y / min(dir.y, -1e-4);
  vec3 hit = eye + dir * down;
  float r = length(hit.xz);
  // (the deck on the plateau is the theatre's floor, beyond it the deck's own dark: vFloorBeyond)
  vec3 dark = vec3(${SPACE_DECK.toFixed(3)}, ${SPACE_DECK.toFixed(3)}, ${(SPACE_DECK * 1.6).toFixed(4)});
  vec3 deckFloor = vFloorBeyond(down, hit.xz, dark, 20.0, 2.0);
  // (its plates: rings and spokes of seams, each plate a tone of its own)
  float ringAt = r / 9.0;
  float spoke = atan(hit.x, hit.z) * ${(TheatreTiers.LOWER * 4 / PI).toFixed(4)};
  float seams = max(vCover(4.40 - abs(fract(ringAt) - 0.5) * 9.0), vCover((0.49 - abs(fract(spoke) - 0.5)) * r * 0.1));
  float plate = 0.7 + 0.6 * vHash(vec2(floor(ringAt), floor(spoke)));
  vec3 deck = deckFloor * mix(1.0, plate * (1.0 - 0.6 * seams), smoothstep(16.0, 30.0, r));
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
}"""
