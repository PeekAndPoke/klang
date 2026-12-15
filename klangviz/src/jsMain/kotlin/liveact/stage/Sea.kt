/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.kraft.addons.threejs.js.Mesh

/**
 * The sea (`?vista=sea`) in the far scene, a [FarLand] (KLANG-00516, step 4c): the water, the moon's path on it and
 * the lighthouse are the pass's (they have no outline of their own); what stands up out of the sea is cards on rings
 * round the stage ([FarRing]), far to near, each drawing its outline where the eye meets it: the low skerries far out,
 * the two giant rocks framing the view, the tall stacks nearer, and last the plateau's own rim, the edge the theatre's
 * floor ends at above the cliff (its card only carries it: the edge is worked out along the eye's ray, as the painting
 * did, for the disc cut behind the fence is no ring round the middle).
 */
internal class Sea(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Sea

    /** The rings, far to near, in one draw. */
    val rings: Mesh

    init {
        val ringLook = farMaterial(uniforms = uniforms, look = look, vertex = FAR_RING_VERTEX, fragment = FRAGMENT, draw = FarDraw.OVER)

        rings = Three.addon.createMesh(farRings(rings = RINGS, round = ROUND), ringLook)
        rings.frustumCulled = false
        rings.renderOrder = 1
    }

    override val things = listOf(rings)

    companion object {
        /** The sea's level, in metres: far below the plateau (the shaders' `SEA` is made from it). */
        const val LEVEL = -9.0

        /** The rings' numbers ([FarRing.id]): the skerries, the rocks, the stacks, the rim. */
        const val SKERRIES = 0
        const val ROCKS = 1
        const val STACKS = 2
        const val RIM = 3

        /** How far out the two giant rocks stand, and how high they rise, in metres. */
        const val ROCKS_R = 220.0
        const val ROCKS_HIGH = 55.0

        /** How many steps round a ring has. */
        private const val ROUND = 256

        /**
         * The rings, far to near: the skerries at 320 m (8 m at most), the rocks, the stacks at 160 m (34 m at most), and
         * the rim's carrier just past the plateau's edge, reaching far down, so every look past the edge or onto the
         * floor before it meets it.
         */
        val RINGS = listOf(
            FarRing(id = SKERRIES, r = 320.0, foot = LEVEL - 1.0, top = LEVEL + 10.0),
            FarRing(id = ROCKS, r = ROCKS_R, foot = LEVEL - 1.0, top = LEVEL + ROCKS_HIGH + 8.0),
            FarRing(id = STACKS, r = 160.0, foot = LEVEL - 1.0, top = LEVEL + 36.0),
            FarRing(id = RIM, r = PLATEAU + 2.0, foot = -200.0, top = 3.0),
        )

        /** The sea's things' shader code: a row of stacks, the rocks and the rim, each where the eye meets its ring. */
        val SEA_GLSL = """
// a ring of [r] m of stacks standing in the sea, one in a cell of [cellM] m now and then (more often in front), from
// [low] to [high] m tall, met at [at]: their light, and how much of the pixel they cover ([k])
vec3 vStacks(vec3 at, float r, float cellM, float low, float high, float seed, out float k) {
  float ang = atan(at.x, -at.z);
  // a whole number of cells round the ring, so it closes without a seam behind the audience
  float n = floor(6.2831853 * r / cellM);
  float step_ = 6.2831853 / n;
  float base = floor(ang / step_);
  // the nearest stack of the cell and its neighbours, so the distance runs on smoothly across a cell's edge
  float d = 1e4;
  float top = SEA;
  for (int j = -1; j <= 1; j++) {
    float cell = base + float(j);
    float id = mod(cell, n);
    float middle = (id + 0.5) * step_;
    middle = middle > 3.1415927 ? middle - 6.2831853 : middle;
    float there = step(mix(0.45, 0.8, smoothstep(0.5, 2.2, abs(middle))), vHash(vec2(id, seed)));
    float mid = (cell + 0.3 + 0.4 * vHash(vec2(id, seed + 1.0))) * step_;
    float tall = low + (high - low) * vHash(vec2(id, seed + 2.0));
    float wide = cellM * (0.1 + 0.12 * vHash(vec2(id, seed + 3.0)));
    float up = clamp((at.y - SEA) / tall, 0.0, 1.0);
    // the top's notches from noise round the circle: no seam
    float itsTop = SEA + tall - 2.0 * vNoise(at.xz * 0.7 + seed);
    float itsD = max(abs(ang - mid) * r - wide * (1.0 - 0.35 * up), at.y - itsTop) + (1.0 - there) * 1e3;
    if (itsD < d) {
      d = itsD;
      top = itsTop;
    }
  }
  k = vCover(d) * step(SEA - 0.5, at.y);
  return vShape(r, 900.0, 0.4 * exp(-max(top - at.y, 0.0) * 0.4));
}

// the two giant rocks some 35 degrees to either side of straight behind the drummer, met at [at] on their ring of
// [r] m: broad humps, steep toward the view, their outline broken by noise round the circle (the maintainer,
// 2026-12-12: "the ocean framed by two hills ... giant rocks that stick out of the ocean"); how much of the pixel they
// cover ([k])
vec3 vRocks(vec3 at, float r, out float k) {
  float ang = atan(at.x, -at.z);
  // across the rock, -1 to 1: its inner flank (toward the view) steeper than its outer
  float side = sign(ang);
  float across = (abs(ang) - 0.62) / 0.3;
  float shape = 1.0 - pow(abs(across), across < 0.0 ? 1.4 : 2.6);
  // each its own height, the outline sinking below the sea past its ends (no edge to cut)
  float top = SEA + ${ROCKS_HIGH.toFixed(1)} * (0.55 + 0.45 * vNoise(vec2(side * 3.0, 1.0))) * shape;
  top += 5.0 * vFbm(at.xz * 0.05) - 2.5;
  float d = at.y - top;
  k = vCover(d) * step(SEA - 0.5, at.y);
  return vShape(r, 900.0, 0.35 * exp(-max(top - at.y, 0.0) * 0.3));
}

// how far a look from [eye] along [dir] goes, level, before it leaves the circle of [r] m round [c]; 1e9 where it
// never does
float vRingExit(vec3 eye, vec3 dir, float r, vec2 c) {
  vec2 o = eye.xz - c;
  vec2 d = dir.xz;
  float a = dot(d, d);
  float b = dot(o, d);
  float disc = b * b - a * (dot(o, o) - r * r);
  float t = (-b + sqrt(max(disc, 0.0))) / max(a, 1e-6);
  return (a < 1e-6 || disc < 0.0 || t <= 0.0) ? 1e9 : t;
}

// the sea's plateau seen from [eye] along [dir], as far as its edge (cut behind the fence, CLIFF_BEHIND): its floor
// running out level to the edge, and along the edge low lumps of rock, their tops catching the light, [lumpy] tall;
// how much of the pixel it covers ([k]). Its cliff is never seen from on it: a look past the edge below the floor's
// level has met the floor before (the maintainer, 2026-12-12: from the total the cliff "still looks like a small hill
// or wall")
vec3 vRim(vec3 eye, vec3 dir, float lumpy, out float k) {
  // the edge where the look leaves the plateau: the disc of PLATEAU m, cut behind the fence (CLIFF_BEHIND)
  float out_ = min(vRingExit(eye, dir, ${PLATEAU.toFixed(1)}, vec2(0.0)),
    vRingExit(eye, dir, ${CLIFF_R.toFixed(1)}, vec2(0.0, ${Fence.CURVE_MIDDLE_Z.toFixed(1)})));
  vec3 missed = vec3(eye.x + dir.x + 1e-3, dir.y < 0.0 ? -1e4 : 1e4, eye.z + dir.z);
  vec3 rim = out_ < 1e8 ? eye + dir * out_ : missed;
  vec2 round_ = normalize(rim.xz);
  // low, so the edge does not stand before the land (the maintainer, 2026-12-12: "too high ... should be flatter. The
  // stony edge is nice though"): the small stony detail kept, the large lumps cut down
  float lumps = lumpy * (0.2 + 1.0 * pow(vNoise(round_ * 40.0 + 3.0), 2.0) + 0.5 * vNoise(round_ * 140.0 + 9.0));
  float onRim = rim.y - lumps;
  k = vCover(onRim);
  // the plateau's stones along its edge, the tops catching the light
  vec3 rock = uVistaMist * 0.22 + uSunGlow * 0.12 * exp(-max(-onRim, 0.0) * 1.2);
  if (rim.y < 0.0) {
    // the floor, where the look meets it: the theatre's own, as the floor before the fence has it (vTheatreFloor)
    rock = vTheatreFloor(-eye.y / min(dir.y, -1e-4));
  }
  return rock;
}"""

        val FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
$SEA_GLSL
varying vec3 vWorld;
varying vec3 vRing;
void main() {
  float k;
  vec3 c;
  if (vRing.x < ${SKERRIES}.5) {
    c = vStacks(vWorld, vRing.y, 40.0, 3.0, 8.0, 11.0, k);
  } else if (vRing.x < ${ROCKS}.5) {
    c = vRocks(vWorld, vRing.y, k);
  } else if (vRing.x < ${STACKS}.5) {
    c = vStacks(vWorld, vRing.y, 26.0, 14.0, 34.0, 3.0, k);
  } else {
    c = vRim(cameraPosition, normalize(vWorld - cameraPosition), 0.3, k);
  }
  if (k <= 0.0) {
    discard;
  }
  gl_FragColor = vec4(c * k, k);
}"""
    }
}
