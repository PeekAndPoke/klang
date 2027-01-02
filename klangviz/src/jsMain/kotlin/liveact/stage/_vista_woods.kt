/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/**
 * The forest's own code after [VISTA_GLSL], for its programs only: its ground (`vLand`) and the trees [Woods]'s cards draw
 * (`vStem`, `vFir`, `vFirCard`), with the mist they fade into.
 */
internal val VISTA_WOODS_GLSL = """$VISTA_GLSL

// the forest all round, a dead wood on flat ground (the maintainer, 2026-12-12: no cliff, "a flat surface where
// the trees stand on far into the distance ... fainter and fainter ... undurchdringlich"): the plateau runs on level
// into it, rank behind rank of bare stems from just behind the fence, each paler, until only the fog is left; their
// tops broken off under an open sky; light falling in beams through the mist from behind the great tree, eyes low on the right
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

// the wood's little colour (the maintainer, 2026-12-19: "the forest needs some color, just a little to get of that
// monochrome"): what a stem's bark, the moss on its foot and on the ground, and a conifer's needles keep of the light
// on them; a tint only, so the wood stays a wood in mist. Cost: a noise for a stem's pixel, a product each elsewhere
const vec3 WOOD_BARK = vec3(1.07, 0.97, 0.87);
const vec3 WOOD_MOSS = vec3(0.85, 1.02, 0.83);
const vec3 WOOD_NEEDLES = vec3(0.72, 1.0, 0.84);

// how thick the wood's mist is, in metres: what lies this far off is two thirds gone
const float WOOD_MIST = 90.0;

// the same for the stems themselves, thinner: the light in the air ([LandAir]) lies over them too, and in both mists the
// far ones were gone and the beams had nothing dark to stand against (the maintainer, 2026-12-30: "the trees further
// back need to be drawn "stronger"")
const float STEM_MIST = 190.0;

// the wood's ground at [at], [t] m along the eye's ray, at the stage's level: out of the theatre's dark at the fence's foot
// into [far_], the far mist the trees fade into too, over half the wood's mist (vFloorBeyond)
vec3 vWoodGround(float t, vec2 at, vec3 far_) {
  // (mossy where it is near; the theatre's own floor before it is not the wood's and keeps its colour)
  return vFloorBeyond(t, at, far_ * mix(WOOD_MOSS, vec3(1.0), 0.6 * vMisty(t, WOOD_MIST * 0.5)), WOOD_MIST * 0.5, 2.0);
}

// one bare branch of a stem at [across] m from its (leaning) middle and [y] m up: how far outside it the point is;
// [b]: to which side it grows (-1 or 1; 0: none), from how high, how steeply it rises, how long; [thick] it is
float vBough(float across, float y, vec4 b, float thick) {
  float reach = across * b.x;
  float bough = abs(y - b.y - reach * b.z) / sqrt(1.0 + b.z * b.z) - thick * (1.0 - 0.6 * reach / b.w);
  return max(bough, max(-reach, reach - b.w)) + (1.0 - abs(b.x)) * 1e3;
}

// one dead stem of the wood ([Woods]'s cards), one of its rank [i] at [r] m round the stage's middle: at [x] m
// across from its foot and [y] m up its card, [world] that point; its light times how much of the pixel it covers, and
// that cover. Tall, their tops out of every camera's sight, so only the stems are seen, as standing before a forest
// (the maintainer, 2026-12-12: "much taller ... and a bit denser ... you only see the stems not the crowns ... some
// more branches, not a lot, some")
// Its own numbers come from its card's corners ([Woods]'s CARD_VERTEX): [size] how wide it is and how it leans, [b0] to
// [b2] and [thick] its branches (vBough)
vec4 vStem(vec3 world, float x, float y, float px, float i, float r, vec2 size, vec4 b0, vec4 b1, vec4 b2, vec3 thick) {
  float flare = 1.0 + 0.6 * exp(-max(y, 0.0) * 0.8);
  float wide = size.x;
  float lean = size.y;
  // thinning a little as it rises, out of sight above
  float d = abs(x - lean * y) - wide * flare * (1.0 - 0.3 * smoothstep(0.0, 60.0, y));
  // up to three bare branches, each to one side, reaching up and out, the higher ones shorter
  d = min(d, vBough(x - lean * y, y, b0, thick.x));
  d = min(d, vBough(x - lean * y, y, b1, thick.y));
  d = min(d, vBough(x - lean * y, y, b2, thick.z));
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
  vec3 c = mix(uVistaMist * 0.05, far_, vMisty(r, STEM_MIST));
  // a little colour (the maintainer, 2026-12-19: "just a little to get of that monochrome"): the bark warm, moss
  // green on a stem's lowest metres, higher here and lower there; less of both the farther it stands in the mist
  float mossy = smoothstep(5.5, 0.5, y - 3.0 * vNoise(vec2(round_ * 0.3, i * 7.0 + 3.0)));
  c *= mix(mix(WOOD_BARK, WOOD_MOSS, mossy), vec3(1.0), 0.6 * vMisty(r, STEM_MIST));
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
// ([crown]: how wide, how many tiers, how they droop, its lean; [trunk]: from where to where the crown reaches,
// whether it is old, its tone: worked out at its card's corners, [Woods]'s CARD_VERTEX); [px] a pixel's size there
float vFir(float x, float y, float h, vec2 id, float cell, float px, vec4 crown, vec4 trunk) {
  float wide = crown.x;
  float tiers = crown.y;
  float droop = crown.z;
  float tilt = crown.w;
  float old = trunk.z;
  float xs = x - tilt * y;
  float ax = abs(xs);
  float from = trunk.x;
  float to = trunk.y;
  // the trunk ends where the crown does: a broken top's bare trunk above it read from afar as a pole, "fat lines" and
  // not trees (the maintainer, 2026-12-12)
  float d = max(ax - wide * 0.06 * (1.0 - 0.6 * clamp(y / h, 0.0, 1.0)), max(y - to, -y));
  float tall = (to - from) / tiers;
  float t0 = floor((y - from) / tall);
  float side = xs < 0.0 ? 0.0 : 1.0;
  // (a conifer narrows upward and its card does not: beside the widest its three tiers here can reach there is
  // nothing, and their random numbers are not drawn; KLANG-00551, way 9)
  float widest = wide * 0.5 * 1.155 * pow(clamp(1.0 - (t0 - 1.0) / tiers, 0.0, 1.0), 0.85);
  if (ax - max(widest, wide * 0.06) > px) {
    return ax - max(widest, wide * 0.06);
  }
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

// one conifer of the wood ([Woods]'s cards), the [id]th of its rank [i] at [r] m, [h] m tall, in a cell [cell] m wide:
// at [x] m across from its foot and [y] m up its card, [world] that point; its light times how much of the pixel it
// covers, and that cover. The maintainer, 2026-12-12, from the stage toward the audience: "it would be fine to see
// full trees ... the conifers ... in different rows and some taller behind the first row ... fake depth ... trees
// further away and fading into grey"
vec4 vFirCard(vec3 world, float x, float y, float px, float id, float i, float r, float h, float cell, vec4 crown, vec4 trunk) {
  float d = vFir(x, y, h, vec2(id, i * 13.0 + 100.0), cell, px, crown, trunk);
  // the edge's softness from the pixel's size up the card ([px]), which runs on smoothly
  float k = clamp(0.5 - d / (px + 1e-4), 0.0, 1.0);
  if (k <= 0.0) {
    return vec4(0.0);
  }
  // its own tone: as if it stood a little nearer or farther than its rank
  float tone = trunk.w;
  vec3 dir = normalize(world - cameraPosition);
  // a gentler mist than the stems': each rank a clear step paler than the one before it, fading into the sky right
  // behind it, not the horizon's brighter one: the far ranks melt into the sky over them instead of standing lighter
  vec3 c = mix(uVistaMist * 0.05, vSkyClouds(dir, vSun()), vMisty(r * (0.8 + 0.4 * tone), 480.0));
  // (its needles a dark green, less of it the farther it stands: see WOOD_NEEDLES)
  c *= mix(WOOD_NEEDLES, vec3(1.0), 0.6 * vMisty(r * (0.8 + 0.4 * tone), 480.0));
  // the foot into the ground it stands on
  c = mix(c, vWoodGround(length(world.xz - cameraPosition.xz), world.xz, vWoodFar(dir, vSun())), smoothstep(6.0, 0.0, y));
  return vec4(c * k, k);
}

// the wood's own pass draws only its ground, level with the stage, all the way into the fog; the trees
// and the eyes between them are [Woods]'s, drawn over it far to near (KLANG-00516, step 2), the light in the air [LandAir]'s
vec3 vLand(vec3 eye, vec3 dir, vec3 sun, out float cover) {
  cover = 0.0;
  if (dir.y < -0.0005) {
    cover = 1.0;
    float t = -eye.y / dir.y;
    return vWoodGround(t, eye.xz + dir.xz * t, vWoodFar(dir, sun));
  }
  return vec3(0.0);
}"""
