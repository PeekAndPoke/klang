/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.dress

import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.CompiledShader
import io.peekandpoke.klang.workshop.threejs.SkinnedMesh
import io.peekandpoke.klang.workshop.threejs.set
import io.peekandpoke.klang.workshop.threejs.uniform

/**
 * The muscles under a body's skin, for the lacquer to draw their fibres (`?fibres=0.5`; the maintainer, 2026-12-30:
 * "use the normals on the suites to 'draw' muscle fibers, like in these anatomy exhibitions? Configurable by
 * strength"): each a line on the resting body from where it begins ([from]) to where it takes hold ([to]), four numbers
 * each (x, y, z in metres and, in [from], how wide its belly is). The shader ([MUSCLE_GLSL]) gives every place of the
 * skin to its nearest muscle. The left side only: the right one is its mirror.
 */
internal class Muscles(
    val from: Array<Double>,
    val to: Array<Double>,
    /** The heights of the neck's joint, the wrist's and the ankle's, and how far out the wrist hangs, in metres. */
    val ends: Ends,
    /** The first and the last of the hair's bones in the skeleton, which move no skin; -1 and -1 where there are none. */
    val hair: Pair<Int, Int>,
) {
    class Ends(val neck: Double, val wrist: Double, val ankle: Double, val wristOut: Double)

    /** Puts the fibres into the lacquer's [shader] (after the lacquer's own changes: it needs their `vRest`), [strength] strong. */
    fun into(shader: CompiledShader, strength: Double) {
        shader.uniforms["uKlFibres"] = uniform(strength)
        shader.uniforms["uKlFrom"] = uniform(from)
        shader.uniforms["uKlTo"] = uniform(to)
        shader.uniforms["uKlEnds"] = uniform(arrayOf(ends.neck, ends.wrist, ends.ankle, ends.wristOut))
        shader.uniforms["uKlHair"] = uniform(arrayOf(hair.first.toDouble(), hair.second.toDouble()))
        shader.vertexShader = shader.vertexShader
            .replaceFirst("varying vec3 vRest;", "varying vec3 vRest;\nvarying vec3 vRestN;\nvarying float vKlSkin;\nuniform vec2 uKlHair;")
            .replaceFirst("vRest = position;", "vRest = position;\nvRestN = normal;\n$MUSCLE_SKIN")
        shader.fragmentShader = shader.fragmentShader
            .replaceFirst("#include <clearcoat_pars_fragment>", "#include <clearcoat_pars_fragment>\n$MUSCLE_GLSL")
            .replaceFirst("#include <normal_fragment_maps>", "#include <normal_fragment_maps>$MUSCLE_NORMAL")
            .replaceFirst("#include <clearcoat_normal_fragment_begin>", "#include <clearcoat_normal_fragment_begin>$MUSCLE_COAT")
            .replaceFirst("#include <lights_physical_fragment>", "#include <lights_physical_fragment>$MUSCLE_GLOSS")
    }

    companion object {
        /** One muscle: its two ends (each a place on a stock body, see [Place]) and its belly's half width in metres. */
        private class Muscle(val from: Place, val to: Place, val wide: Double)

        /**
         * A place on the stock body (Beben's, 1.9 m): [share] of the way along [limb], then so far out (x), up (y) and
         * ahead (z), in metres. On the trunk the way is from the hips' height to the neck's, x and z from the middle.
         */
        private class Place(val limb: Limb, val share: Double, val x: Double, val z: Double, val y: Double = 0.0)

        private enum class Limb(val a: String, val b: String) {
            // (a bone's name is that of the joint at its far end: "elbowL" begins at the shoulder)
            Trunk("kneeL", "neck"),
            Arm("elbowL", "wristL"),
            Forearm("wristL", "handL"),
            Thigh("kneeL", "ankleL"),
            Shin("ankleL", "toeL"),
        }

        private fun trunk(up: Double, x: Double, z: Double) = Place(limb = Limb.Trunk, share = up, x = x, z = z)
        private fun arm(at: Double, x: Double, z: Double, y: Double = 0.0) = Place(limb = Limb.Arm, share = at, x = x, z = z, y = y)
        private fun fore(at: Double, x: Double, z: Double) = Place(limb = Limb.Forearm, share = at, x = x, z = z)
        private fun thigh(at: Double, x: Double, z: Double) = Place(limb = Limb.Thigh, share = at, x = x, z = z)
        private fun shin(at: Double, x: Double, z: Double) = Place(limb = Limb.Shin, share = at, x = x, z = z)

        private val ALL = listOf(
            // the chest, a fan from the breastbone to the upper arm
            Muscle(trunk(0.92, 0.012, 0.13), arm(0.10, -0.02, 0.06), 0.040),
            Muscle(trunk(0.78, 0.010, 0.15), arm(0.18, -0.03, 0.06), 0.042),
            Muscle(trunk(0.65, 0.016, 0.15), arm(0.25, -0.04, 0.06), 0.040),
            // the belly, three pairs and a long one, and the slanting muscles beside it
            Muscle(trunk(0.56, 0.036, 0.15), trunk(0.45, 0.034, 0.15), 0.036),
            Muscle(trunk(0.42, 0.034, 0.15), trunk(0.31, 0.033, 0.15), 0.035),
            Muscle(trunk(0.28, 0.033, 0.14), trunk(0.17, 0.031, 0.14), 0.034),
            Muscle(trunk(0.14, 0.031, 0.13), trunk(-0.08, 0.016, 0.12), 0.032),
            Muscle(trunk(0.60, 0.150, 0.07), trunk(0.42, 0.080, 0.13), 0.030),
            Muscle(trunk(0.48, 0.150, 0.04), trunk(0.26, 0.078, 0.12), 0.032),
            Muscle(trunk(0.34, 0.140, 0.02), trunk(0.06, 0.070, 0.11), 0.036),
            // the back: the hood from the neck to the shoulder, the wings, the shoulder blade, the pillars
            Muscle(trunk(1.10, 0.030, -0.04), arm(0.0, -0.04, -0.03, 0.06), 0.034),
            Muscle(trunk(0.94, 0.010, -0.10), arm(0.0, -0.05, -0.07, 0.02), 0.036),
            Muscle(trunk(0.60, 0.010, -0.11), trunk(0.88, 0.110, -0.10), 0.036),
            Muscle(trunk(0.80, 0.060, -0.11), arm(0.10, -0.01, -0.06), 0.032),
            Muscle(trunk(0.40, 0.030, -0.11), arm(0.24, -0.05, -0.05), 0.052),
            Muscle(trunk(0.20, 0.060, -0.10), arm(0.32, -0.06, -0.03), 0.050),
            Muscle(trunk(0.02, 0.030, -0.10), trunk(0.40, 0.030, -0.11), 0.028),
            Muscle(trunk(0.98, 0.020, 0.07), trunk(1.22, 0.060, 0.00), 0.020),
            // the arm: the shoulder's cap in three, the two heads before and behind
            Muscle(arm(0.0, -0.03, 0.05, 0.04), arm(0.48, 0.035, 0.03), 0.030),
            Muscle(arm(0.0, 0.01, 0.00, 0.06), arm(0.52, 0.060, 0.00), 0.032),
            Muscle(arm(0.0, -0.03, -0.05, 0.04), arm(0.48, 0.035, -0.03), 0.030),
            Muscle(arm(0.28, 0.000, 0.06), arm(1.02, 0.000, 0.05), 0.034),
            Muscle(arm(0.28, 0.030, -0.05), arm(0.98, 0.020, -0.04), 0.032),
            Muscle(arm(0.30, -0.040, -0.04), arm(0.98, -0.020, -0.04), 0.030),
            Muscle(arm(0.52, 0.055, 0.02), arm(1.00, 0.045, 0.02), 0.020),
            // the forearm, four long ones that run out into the wrist
            Muscle(arm(0.92, 0.045, 0.03), fore(0.85, 0.030, 0.03), 0.026),
            Muscle(fore(0.02, -0.030, 0.03), fore(0.92, -0.010, 0.03), 0.028),
            Muscle(fore(0.02, 0.035, -0.03), fore(0.92, 0.020, -0.03), 0.028),
            Muscle(fore(0.04, -0.030, -0.03), fore(0.92, -0.015, -0.03), 0.025),
            // the hip and the thigh
            Muscle(trunk(0.06, 0.020, -0.10), thigh(0.24, 0.080, -0.05), 0.060),
            Muscle(trunk(0.17, 0.090, -0.05), thigh(0.05, 0.100, 0.00), 0.040),
            Muscle(trunk(0.12, 0.120, 0.04), thigh(0.40, 0.090, 0.01), 0.026),
            Muscle(thigh(0.04, 0.020, 0.09), thigh(0.93, 0.000, 0.07), 0.036),
            Muscle(thigh(0.18, 0.080, 0.05), thigh(0.95, 0.045, 0.05), 0.040),
            Muscle(thigh(0.42, -0.050, 0.06), thigh(0.98, -0.040, 0.05), 0.036),
            Muscle(trunk(0.10, 0.110, 0.08), thigh(0.55, -0.070, 0.02), 0.018),
            Muscle(thigh(0.04, -0.050, 0.05), thigh(0.55, -0.080, 0.00), 0.036),
            Muscle(thigh(0.18, 0.040, -0.09), thigh(1.02, 0.045, -0.04), 0.036),
            Muscle(thigh(0.18, -0.030, -0.09), thigh(1.02, -0.040, -0.04), 0.036),
            // the shin and the calf
            Muscle(shin(-0.03, -0.030, -0.05), shin(0.58, -0.012, -0.05), 0.036),
            Muscle(shin(-0.03, 0.030, -0.05), shin(0.54, 0.012, -0.05), 0.034),
            Muscle(shin(0.48, 0.000, -0.05), shin(0.96, 0.000, -0.05), 0.024),
            Muscle(shin(0.04, 0.020, 0.05), shin(0.95, -0.008, 0.05), 0.024),
            Muscle(shin(0.04, 0.050, 0.00), shin(0.95, 0.030, 0.00), 0.024),
            Muscle(shin(0.06, -0.045, 0.02), shin(0.95, -0.030, 0.02), 0.024),
        )

        /** How many muscles a side has: the shader's count. */
        val COUNT = ALL.size

        /** The stock body's trunk from the hip joint to the neck, in metres: what the widths and offsets are given for. */
        private const val STOCK = 0.528

        /** The muscles under [body]'s suit for fibres [fibres] strong; null where there are to be none (0), and in a hair's part. */
        fun under(body: DressedBody, fibres: Double): Muscles? =
            if (fibres > 0.0 && body.cloth != ClothPattern.Strands) body.muscles else null

        /**
         * The muscles of the body [mesh] wears, or null where its skeleton has not the band's joints: each
         * end put where it is on the stock body by this one's joints and size, then on the nearest point of its skin.
         */
        fun of(mesh: SkinnedMesh): Muscles? {
            val skeleton = mesh.asDynamic().skeleton ?: return null
            val joints = HashMap<String, Triple<Double, Double, Double>>()

            skeleton.bones.unsafeCast<Array<dynamic>>().forEachIndexed { i, bone ->
                val m = skeleton.boneInverses[i].clone().invert().elements

                joints[bone.name.unsafeCast<String>()] =
                    Triple(m[12].unsafeCast<Double>(), m[13].unsafeCast<Double>(), m[14].unsafeCast<Double>())
            }

            val neck = joints["neck"] ?: return null
            val hip = joints["kneeL"] ?: return null
            val wrist = joints["handL"] ?: return null
            val ankle = joints["toeL"] ?: return null
            val names = skeleton.bones.unsafeCast<Array<dynamic>>().map { it.name.unsafeCast<String>() }
            val hair = names.indexOfFirst { it.startsWith("hair") } to names.indexOfLast { it.startsWith("hair") }
            val size = (neck.second - hip.second) / STOCK

            // (the skin's points on the left side, without the hair's)
            val at = mesh.asDynamic().geometry.getAttribute("position")
            val bones = mesh.asDynamic().geometry.getAttribute("skinIndex")
            val weights = mesh.asDynamic().geometry.getAttribute("skinWeight")

            fun hairy(i: Int): Boolean = (0..3).sumOf { k ->
                val bone = bones.getComponent(i, k).unsafeCast<Double>()

                if (bone >= hair.first && bone <= hair.second) weights.getComponent(i, k).unsafeCast<Double>() else 0.0
            } >= 0.5

            val skin = (0 until at.count.unsafeCast<Int>()).filterNot { hairy(it) }.map {
                Triple(at.getX(it).unsafeCast<Double>(), at.getY(it).unsafeCast<Double>(), at.getZ(it).unsafeCast<Double>())
            }.filter { it.first >= 0.0 }

            fun put(place: Place): Triple<Double, Double, Double> {
                val a = joints[place.limb.a] ?: neck
                val b = joints[place.limb.b] ?: neck
                val trunk = place.limb == Limb.Trunk
                val x = (if (trunk) 0.0 else a.first + (b.first - a.first) * place.share) + place.x * size
                val y = a.second + (b.second - a.second) * place.share + place.y * size
                val z = a.third + (b.third - a.third) * place.share + place.z * size

                // (a height off counts more: an end slides round its limb to the skin, not along it)
                return skin.minByOrNull { (sx, sy, sz) ->
                    (sx - x) * (sx - x) + 3.0 * (sy - y) * (sy - y) + (sz - z) * (sz - z)
                } ?: Triple(x, y, z)
            }

            val from = ALL.flatMap { put(it.from).toList() + it.wide * size }
            val to = ALL.flatMap { put(it.to).toList() + 0.0 }

            return Muscles(
                from = from.toTypedArray(),
                to = to.toTypedArray(),
                ends = Ends(neck = neck.second, wrist = wrist.second, ankle = ankle.second, wristOut = wrist.first),
                hair = hair,
            )
        }
    }
}

/** How deep the groove between two muscles is, in metres, and how wide a bundle of fibres and a thread in it are. */
private const val GROOVE = 0.0045
private const val BUNDLE = 0.0080
private const val THREAD = 0.0028

/** How steep a bundle's and a thread's sides are, as a slope. */
private const val BUNDLE_SLOPE = 0.42
private const val THREAD_SLOPE = 0.22

/** How much of the fibres the clear coat over them shows: it lies on them, smoother. */
private const val COAT_BENDS = 0.7

/**
 * The fibres' shape as the slope of a height over the skin, at full strength: `klFibre(p, n, px)` at the place [p] of
 * the resting body, whose skin looks toward `n` there, a pixel `px` metres wide. Every place belongs to its nearest
 * muscle, nearness counted in that muscle's own width, a spindle that is widest at the belly; between two muscles lies
 * a groove, along the body's middle another (the breastbone, the spine). The fibres run the muscle's length side by
 * side and draw together at its ends; they fade before they get finer than the pixels, and `w` says how steep those are
 * that faded. None on the head, the hands, the feet and the hair. The slope is worked out, not taken from pixel to pixel:
 * that showed as steps of two pixels.
 *
 * `klBend` bends a normal by that slope, as three.js does with a bump map, so it follows the body in every pose.
 *
 * Cost: at every pixel of a body the distance to about half of the muscles (the others are ruled out by their height),
 * only with the fibres on; none in the floor's mirror, whose eye lies below the floor. Some 2 ms a frame more on the
 * development machine at 1600 by 900 with the band in front view (3 ms with all 45 at every pixel, the mirror too). Not tried: which muscle is nearest, made
 * once into a picture or a grid.
 */
internal val MUSCLE_GLSL: String = """
uniform float uKlFibres;
uniform vec4 uKlFrom[${Muscles.COUNT}];
uniform vec4 uKlTo[${Muscles.COUNT}];
uniform vec4 uKlEnds;
varying vec3 vRestN;
varying float vKlSkin;
vec4 klFibre(vec3 p, vec3 n, float px) {
  float mirror = p.x < 0.0 ? -1.0 : 1.0;
  p.x *= mirror;
  n.x *= mirror;
  // the head (the cut rises outward, over the shoulders), the hands, the feet and the hair are left as they are
  float up = p.y - 1.5 * max(p.x - 0.05, 0.0) - uKlEnds.x;
  float body = 1.0 - smoothstep(0.05, 0.10, up);
  body *= mix(1.0, smoothstep(uKlEnds.y - 0.01, uKlEnds.y + 0.04, p.y), smoothstep(uKlEnds.w - 0.055, uKlEnds.w - 0.041, p.x));
  body *= smoothstep(uKlEnds.z, uKlEnds.z + 0.05, p.y) * smoothstep(0.5, 0.9, vKlSkin);
  if (body <= 0.0) {
    return vec4(0.0);
  }
  float best = 1e3;
  float next = 1e3;
  vec3 bestUp = vec3(0.0);
  vec3 nextUp = vec3(0.0);
  vec3 bestOff = vec3(0.0);
  vec3 bestWay = vec3(0.0, 1.0, 0.0);
  float bestT = 0.0;
  float bestW = 0.03;
  float wide = 0.03;
  float own = 0.0;
  for (int i = 0; i < ${Muscles.COUNT}; i++) {
    vec3 a = uKlFrom[i].xyz;
    vec3 way = uKlTo[i].xyz - a;
    // (one whose height alone puts it farther than the second nearest so far can be neither)
    if (abs(p.y - a.y - 0.5 * way.y) - 0.5 * abs(way.y) > next * uKlFrom[i].w) {
      continue;
    }
    float t = clamp(dot(p - a, way) / dot(way, way), 0.0, 1.0);
    vec3 off = p - a - way * t;
    float w = uKlFrom[i].w * (0.42 + 0.58 * sin(3.14159 * (0.08 + 0.84 * t)));
    float far = length(off);
    float d = far / w;
    if (d < best) {
      next = best;
      nextUp = bestUp;
      best = d;
      bestUp = off / (max(far, 1e-4) * w);
      bestOff = off;
      bestWay = way;
      bestT = t;
      bestW = w;
      wide = uKlFrom[i].w;
      own = float(i);
    } else if (d < next) {
      next = d;
      nextUp = off / (max(far, 1e-4) * w);
    }
  }
  // across the winner, in metres at its belly's width, and along it
  vec3 side = normalize(cross(bestWay, n)) * (wide / bestW);
  float across = dot(bestOff, side);
  float along = bestT * length(bestWay);
  // the groove: 0 on the border to the next muscle, 1 well inside; softer the wider a pixel is
  float reach = 0.55 + px * 60.0;
  float u = clamp((next - best) / reach, 0.0, 1.0);
  float inside = u * u * (3.0 - 2.0 * u);
  vec3 slope = ${GROOVE.toFixed(4)} * 6.0 * u * (1.0 - u) / reach * (nextUp - bestUp);
  float trunk = step(uKlEnds.z * 6.0, p.y);
  float m = clamp(p.x / 0.016, 0.0, 1.0);
  slope.x += trunk * ${(GROOVE * 0.7).toFixed(4)} * 6.0 * m * (1.0 - m) / 0.016;
  // bundles, and finer threads in them, each a little its own way
  float s = across / ${BUNDLE.toFixed(4)} + 0.25 * sin(along * 38.0 + own * 2.1) + own * 0.37;
  float f = across / ${THREAD.toFixed(4)} + 0.35 * sin(along * 61.0 + s) + own * 0.61;
  float deep = 0.55 + 0.45 * fract(sin(floor(s + 0.5) * 12.9898 + own * 7.7) * 43758.5453);
  float seenB = 1.0 - smoothstep(0.14, 0.34, px / ${BUNDLE.toFixed(4)});
  float seenT = 1.0 - smoothstep(0.14, 0.34, px / ${THREAD.toFixed(4)});
  float bundles = seenB * deep * ${BUNDLE_SLOPE.toFixed(2)} * sin(6.28318 * s);
  float threads = seenT * ${THREAD_SLOPE.toFixed(2)} * sin(6.28318 * f);
  slope -= side * inside * (bundles + threads);
  slope.x *= mirror;
  // (and how steep the fibres are that are too fine to be seen here)
  float unseen = inside * ((1.0 - seenB) * ${BUNDLE_SLOPE.toFixed(2)} + (1.0 - seenT) * ${THREAD_SLOPE.toFixed(2)});
  return vec4(slope, 0.5 * unseen) * body;
}
vec3 klBend(vec3 n, vec3 eye, vec2 dh, float face) {
  vec3 dx = dFdx(eye);
  vec3 dy = dFdy(eye);
  vec3 r1 = cross(dy, n);
  vec3 r2 = cross(n, dx);
  float det = dot(dx, r1) * face;
  return normalize(abs(det) * n - sign(det) * (dh.x * r1 + dh.y * r2));
}""".trimIndent()

/** In the vertex shader: how much of a corner is skin, not hair (Rune's tail is a part of her body's mesh). */
private const val MUSCLE_SKIN = "vKlSkin = 1.0;\n#ifdef USE_SKINNING\n" +
    "vKlSkin -= dot(skinWeight, step(vec4(uKlHair.x - 0.5), skinIndex) * step(skinIndex, vec4(uKlHair.y + 0.5)));\n#endif"

/** After three.js's normal: the fibres' slope here from pixel to pixel, and the normal bent by it. */
internal val MUSCLE_NORMAL = """
vec3 klRx = dFdx(vRest);
vec3 klRy = dFdy(vRest);
vec4 klSlope = vec4(0.0);
if (cameraPosition.y > 0.0) {
  klSlope = klFibre(vRest, normalize(vRestN), max(length(klRx), length(klRy))) * uKlFibres;
}
vec2 klDh = vec2(dot(klSlope.xyz, klRx), dot(klSlope.xyz, klRy));
normal = klBend(normal, -vViewPosition, klDh, faceDirection);"""

/** After three.js's clear coat's normal: the same, smoother. */
internal val MUSCLE_COAT = """
clearcoatNormal = klBend(clearcoatNormal, -vViewPosition, klDh * ${COAT_BENDS.toFixed(2)}, faceDirection);"""

/**
 * After the physical material's numbers: where the fibres stand steep, or are too fine to be seen one by one, metal and
 * coat are duller, so a bent pixel shows a sheen and does not spark.
 */
internal val MUSCLE_GLOSS = """
float klDull = clamp((length(klSlope.xyz) + klSlope.w) * 0.35, 0.0, 0.35);
material.roughness = min(material.roughness + klDull, 1.0);
material.clearcoatRoughness = min(material.clearcoatRoughness + klDull, 1.0);"""
