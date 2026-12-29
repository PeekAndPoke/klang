/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.peekandpoke.klang.viz.liveact.band.dress.INLAY_GLSL
import io.peekandpoke.klang.viz.liveact.band.instruments.worked
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.CompiledShader
import io.peekandpoke.klang.workshop.threejs.onBeforeCompile
import io.peekandpoke.klang.workshop.threejs.set
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import kotlin.math.floor

// An instrument's gold (KLANG-00478; the maintainer, 2026-11-21: "would also be nice if they have ornaments or
// similar"): thin lines drawn by the shader in the instrument's own measure, never modelled, in the manner of the
// lines on the band and on the drummer's riser. A dull old gold, a little quieter than the band's lines, with no light
// of its own: it shows where a lamp or the lacquer's room finds it. Where a line gets thinner than a pixel it fades
// (`klLine`, see INLAY_GLSL), so from afar the instrument is its shape and nothing flickers.

/**
 * A quake's trace across an instrument's body (Beben's: his name means quake), in the body's own measure: from
 * [from] to [to] along the body (x), about the line [y] across it, which bends by [bow] toward the strings at its two
 * ends. A straight line that breaks into a few big peaks at [at] (it rises within some [rise] before and dies away
 * over some [fall] after) and lies straight again: the peaks are [period] apart along it and at most [height] high,
 * the calm ones [calm] of that.
 *
 * Kept simple on purpose: a fine seismograph's trace with a peak every 8 mm, trembling as he played, flickered as the
 * camera moved (the maintainer, 2026-11-21: "it aliases too much when the camera moves, so we need something more
 * simple"). A few long strokes and a bolder line hold still; the trace does not move.
 */
class QuakeTrace(
    val from: Double,
    val to: Double,
    val y: Double,
    val bow: Double,
    val at: Double,
    val rise: Double,
    val fall: Double,
    val height: Double,
    val period: Double,
    val calm: Double,
)

/**
 * A scratch of a claw across an instrument's body (Klaue's: his name means claw), in the body's own measure: from
 * [from] to [to] (x and y), bent by [bow] to its left on the way. It begins broad, where the claw dug in, and runs
 * out to a point.
 */
class ClawMark(val from: Pair<Double, Double>, val to: Pair<Double, Double>, val bow: Double)

/**
 * A cut into an instrument's body (Skalpell's: his name means scalpel), straight and thin, in the body's own measure:
 * from [from] to [to] (x and y).
 */
class Cut(val from: Pair<Double, Double>, val to: Pair<Double, Double>)

/**
 * The gold an instrument wears: a thin line along the body's [edge] (on its rounded edge, just off the face), a
 * [quake]'s trace across the body, the scratches of [claws] or the [cuts] across it, and [goldHardware] (the bridge, the knobs, the
 * tuners and the nut) in place of the dark steel. The fretboard's inlays are gold on every instrument (see
 * [Fretboard]).
 */
class Ornaments(
    val edge: Boolean = false,
    val quake: QuakeTrace? = null,
    val claws: List<ClawMark> = emptyList(),
    val cuts: List<Cut> = emptyList(),
    val goldHardware: Boolean = false,
) {
    companion object {
        /** No gold but the fretboard's inlays. */
        val NONE = Ornaments()
    }
}

/**
 * The gold, linear red, green, blue: an old, dull gold, a little quieter than the band's lines (`WorldLight.gold`);
 * how rough and how metallic it is. Never emissive.
 */
internal val ORNAMENT_GOLD_RGB = Triple(0.50, 0.35, 0.12)
private val ORNAMENT_GOLD = ORNAMENT_GOLD_RGB.toList().joinToString(", ") { it.toFixed(3) }
internal const val ORNAMENT_GOLD_ROUGH = 0.45
internal const val ORNAMENT_GOLD_METAL = 0.7

/** How far below the face the line along the edge lies on the rounded edge, and its half width there (in depth). */
private const val EDGE_DROP = 0.0013
private const val EDGE_HALF = 0.00035

/** The quake's trace: its half width. */
private const val QUAKE_HALF = 0.0016

/** A claw's scratch: its half width where it is broadest. Bold, as the quake's trace is: a fine line would flicker. */
private const val CLAW_HALF = 0.0034

/** A cut's half width at its middle; it runs out to a point at both ends. */
private const val CUT_HALF = 0.0018

/** How metallic the gold in a body's engraving is: less than the hardware, so that it reads in the dark lacquer. */
private const val ENGRAVED_METAL = 0.3

/**
 * Draws the body's gold ([ornaments]) and its signs of use (the lacquer rubbed through along the edges in places, dulled
 * where the pick and the hand go) onto [material], a body's (its outline cut from a slab, in the body's own
 * measure: the face at [top] along z). [key] names the program (the design's name: its gold lies where its outline
 * does).
 */
internal fun ornamentBody(material: MeshStandardMaterial, ornaments: Ornaments, top: Double, key: String) {
    val trace = ornaments.quake
    val lines = buildList {
        if (ornaments.edge) {
            add("klLine(abs(p.z - ${(top - EDGE_DROP).toFixed(5)}), ${EDGE_HALF.toFixed(5)})")
        }

        if (trace != null) {
            add("step(${(top - 0.0005).toFixed(5)}, p.z) * klLine(klQuakeDistance(p.xy), ${QUAKE_HALF.toFixed(5)})")
        }

        for (cut in ornaments.cuts) {
            val (ax, ay) = cut.from
            val (bx, by) = cut.to

            add(
                "step(${(top - 0.0005).toFixed(5)}, p.z) * klCut(p.xy, vec2(${ax.toFixed(5)}, ${ay.toFixed(5)}), " +
                    "vec2(${bx.toFixed(5)}, ${by.toFixed(5)}))"
            )
        }

        for (claw in ornaments.claws) {
            val (ax, ay) = claw.from
            val (bx, by) = claw.to

            add(
                "step(${(top - 0.0005).toFixed(5)}, p.z) * klClaw(p.xy, vec2(${ax.toFixed(5)}, ${ay.toFixed(5)}), " +
                    "vec2(${bx.toFixed(5)}, ${by.toFixed(5)}), ${claw.bow.toFixed(5)})"
            )
        }
    }
    val gold = lines.fold("0.0") { all, line -> "max($all, $line)" }
    val functions = INLAY_GLSL + "\n" + (trace?.let { quakeGlsl(it) } ?: "") + (if (ornaments.claws.isEmpty()) "" else CLAW_GLSL) +
        (if (ornaments.cuts.isEmpty()) "" else CUT_GLSL) + "\nfloat klOrnament(vec3 p) { return $gold; }"

    material.worked(
        key = "strung-body-$key",
        functions = functions,
        work = """
  float worn = klWear(p, 0.055) * 0.6 + klWear(p + 0.7, 0.017) * 0.4;
  // the rounded edge, and the upper part of the side below it
  float edge = smoothstep(0.03, 0.30, 1.0 - abs(n.z)) * smoothstep(${(top * 0.5).toFixed(4)}, ${(top * 0.8).toFixed(4)}, p.z);
  // most where the arm lies over the body, on its upper edge behind the strings
  float arm = smoothstep(0.0, 0.08, p.y) * (1.0 - smoothstep(-0.02, 0.12, p.x));
  float bare = edge * smoothstep(0.46, 0.56, worn + 0.20 * arm);
  float pick = 1.0 - smoothstep(0.5, 1.0, length((p.xy - vec2(-0.01, -0.035)) / vec2(0.10, 0.045)));
  klRough += 0.22 * smoothstep(0.3, 0.7, worn) + 0.18 * pick;
  klColor = mix(klColor, vec3(0.27, 0.135, 0.055), bare);
  klRough = mix(klRough, 0.6, bare);
  float gold = klOrnament(p) * (0.7 + 0.3 * smoothstep(0.25, 0.5, worn));
  klColor = mix(klColor, vec3($ORNAMENT_GOLD), gold);
  klRough = mix(klRough, ${ORNAMENT_GOLD_ROUGH.toFixed(3)}, gold);
  klMetal = mix(klMetal, ${ENGRAVED_METAL.toFixed(3)}, gold);
""",
    )
}

/** A cut as GLSL: `klCut(p, a, b)`, how much of the place `p` is the cut from `a` to `b`, broadest at its middle. */
private val CUT_GLSL = """
float klCut(vec2 p, vec2 a, vec2 b) {
  vec2 ab = b - a;
  float t = clamp(dot(p - a, ab) / dot(ab, ab), 0.0, 1.0);
  float wide = ${CUT_HALF.toFixed(5)} * sqrt(4.0 * t * (1.0 - t));
  return wide < 0.0002 ? 0.0 : klLine(length(p - a - ab * t), wide);
}
"""

/**
 * A claw's scratch as GLSL: `klClaw(p, a, b, bow)`, how much of the place `p` (the body's x and y) is the scratch from
 * `a` to `b`: a bent stroke, broad soon after its start and running out to a point.
 */
private val CLAW_GLSL = """
float klClaw(vec2 p, vec2 a, vec2 b, float bow) {
  vec2 ab = b - a;
  float t = clamp(dot(p - a, ab) / dot(ab, ab), 0.0, 1.0);
  vec2 n = normalize(vec2(-ab.y, ab.x));
  vec2 c = a + ab * t + n * bow * 4.0 * t * (1.0 - t);
  float wide = ${CLAW_HALF.toFixed(5)} * smoothstep(0.0, 0.12, t) * pow(1.0 - t, 0.7);
  return wide < 0.0002 ? 0.0 : klLine(length(p - c), wide);
}
"""

/**
 * The quake's trace as GLSL: `klQuakeDistance(p)`, how far the place `p` (the body's x and y) is from the trace. The
 * trace is a line through its peaks, every one of them [QuakeTrace.period] along, the next one on the other side,
 * each as high as the burst there is strong, a little more or less by chance.
 */
private fun quakeGlsl(q: QuakeTrace): String {
    val last = floor((q.to - q.from) / q.period)

    return """
float klQuakeHash(float i) { return fract(sin(i * 12.9898 + 4.1) * 43758.5453); }
vec2 klQuakePeak(float i) {
  float x = ${q.from.toFixed(5)} + i * ${q.period.toFixed(5)};
  float a = x - ${q.at.toFixed(5)};
  float burst = a < 0.0 ? exp(-(a * a) / ${(q.rise * q.rise).toFixed(7)}) : exp(-a / ${q.fall.toFixed(5)});
  float strong = ${q.calm.toFixed(4)} + ${(1 - q.calm).toFixed(4)} * burst;
  float u = (x - ${q.from.toFixed(5)}) / ${(q.to - q.from).toFixed(5)} - 0.5;
  float side = mod(i, 2.0) < 0.5 ? 1.0 : -1.0;
  float h = klQuakeHash(i);
  float lift = ${q.height.toFixed(5)} * strong * (0.55 + 0.45 * h);
  return vec2(x, ${q.y.toFixed(5)} + ${q.bow.toFixed(5)} * 4.0 * u * u + side * lift);
}
float klQuakeDistance(vec2 p) {
  if (p.x < ${(q.from - 0.01).toFixed(5)} || p.x > ${(q.to + 0.01).toFixed(5)}) { return 1.0; }
  float i = floor((p.x - ${q.from.toFixed(5)}) / ${q.period.toFixed(5)});
  float d = 1.0;
  for (int k = -1; k <= 1; k++) {
    float j = clamp(i + float(k), 0.0, ${(last - 1).toFixed(1)});
    vec2 a = klQuakePeak(j);
    vec2 ab = klQuakePeak(j + 1.0) - a;
    float t = clamp(dot(p - a, ab) / dot(ab, ab), 0.0, 1.0);
    d = min(d, length(p - a - ab * t));
  }
  return d;
}
"""
}

/** A fret's half width, in scales (the nut to the bridge): some 2.2 mm wide on a guitar, as fret wire is. */
private const val FRET_HALF = 0.0017

/** The frets' nickel, linear, how rough and how metallic: light enough to read on the dark board. */
private const val FRET_COLOR = "0.55, 0.55, 0.57"
private const val FRET_ROUGH = 0.30
private const val FRET_METAL = 0.6

/**
 * Draws the [design]'s fretboard (see [Fretboard]) onto [material], its neck's: the board's wood on its face, the
 * frets in nickel and the inlays in gold. The neck's `uv` says where on it a place is, in scales (the nut to the
 * bridge is 1): x from the nut toward the body, y across from the middle; anywhere but on the board's face y is far
 * out (see `fretboardUv`), where the neck keeps its own wood. Its program is keyed by the board's code.
 */
internal fun markNeck(material: MeshStandardMaterial, design: StringDesign) {
    val board = design.fretboard
    val (r, g, b) = board.wood.rgb
    val wood = "vec3(${r.toFixed(4)}, ${g.toFixed(4)}, ${b.toFixed(4)})"
    // the most of any one inlay: GLSL's max takes two at a time
    val inlays = board.marks(halfWidth = design.neck / design.scale / 2)
        .map { m ->
            "klInlay(f - vec2(${m.along.toFixed(5)}, ${m.across.toFixed(5)}), " +
                "vec2(${m.halfAlong.toFixed(5)}, ${m.halfAcross.toFixed(5)}), ${m.round.toFixed(5)}, fw)"
        }
        .reduce { all, one -> "max($all, $one)" }
    val functions = INLAY_GLSL + "\n" + """
float klInlay(vec2 p, vec2 h, float r, float fw) {
  vec2 q = abs(p) - h + r;
  float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
  return clamp(0.5 - d / fw, 0.0, 1.0) * min(1.0, 2.0 * min(h.x, h.y) / fw);
}
float klInlays(vec2 f) {
  float fw = max(length(fwidth(f)), 1e-5);
  return $inlays;
}
float klFrets(vec2 f) {
  float n = floor(-12.0 * log2(max(1.0 - f.x, 1e-4)) + 0.5);
  float at = 1.0 - exp2(-n / 12.0);
  return klLine(abs(f.x - at), ${FRET_HALF.toFixed(5)}) * step(0.5, n) * step(n, ${board.frets}.5);
}
"""
    // on the board's face: its wood, then the frets, then the inlays over them (an inlay lies between two frets)
    val onBoard = "float klBoard = step(abs(vKlFret.y), 0.5);\n" +
        "float klMark = klBoard * klInlays(vKlFret);\n" +
        "float klFret = klBoard * klFrets(vKlFret) * (1.0 - klMark);\n"
    val colour = "#include <color_fragment>\n$onBoard" +
        "diffuseColor.rgb = mix(mix(mix(diffuseColor.rgb, $wood, klBoard), vec3($FRET_COLOR), klFret), " +
        "vec3($ORNAMENT_GOLD), klMark);"
    val roughness = "#include <roughnessmap_fragment>\n" +
        "roughnessFactor = mix(mix(mix(roughnessFactor, ${board.wood.roughness.toFixed(3)}, klBoard), " +
        "${FRET_ROUGH.toFixed(3)}, klFret), ${ORNAMENT_GOLD_ROUGH.toFixed(3)}, klMark);"
    val metalness = "#include <metalnessmap_fragment>\nmetalnessFactor = mix(mix(metalnessFactor, ${FRET_METAL.toFixed(3)}, klFret), " +
        "${ORNAMENT_GOLD_METAL.toFixed(3)}, klMark);"
    // the program is keyed by all the board's code: two boards drawn alike (the same wood, inlays and frets on a
    // neck as wide for its scale) share one, and a board drawn otherwise never takes another's
    val key = "strung-board:" + functions + colour + roughness + metalness

    material.onBeforeCompile(key) { shader: CompiledShader ->
        shader.vertexShader = shader.vertexShader
            .replaceFirst("#include <common>", "#include <common>\nvarying vec2 vKlFret;")
            .replaceFirst("#include <begin_vertex>", "#include <begin_vertex>\nvKlFret = uv;")
        shader.fragmentShader = shader.fragmentShader
            .replaceFirst("#include <common>", "#include <common>\nvarying vec2 vKlFret;\n$functions")
            .replaceFirst("#include <color_fragment>", colour)
            .replaceFirst("#include <roughnessmap_fragment>", roughness)
            .replaceFirst("#include <metalnessmap_fragment>", metalness)
    }
}
