/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.instruments.worked
import io.peekandpoke.klang.viz.liveact.band.instruments.drums.DRUM_GLOW_COLOR
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Blending
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.depthWrite
import io.peekandpoke.klang.workshop.threejs.scale
import io.peekandpoke.klang.workshop.threejs.set
import io.peekandpoke.klang.workshop.threejs.toneMapped
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.MeshBasicMaterial
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.utils.jsObject
import kotlinx.browser.document
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The drummer's riser, built into [scene] (KLANG-00478; the maintainer, 2026-11-21: "The drum pedestal now looks
 * pretty 'generic' compared with the rest of the scene", and of the idea built here: "i like version A"): a low
 * six-sided plinth of satin black stone, a flat side toward the audience, its top edge cut off, a few bold gold lines
 * on its sides in the manner of the lines on the band, and under it, in a narrow gap, a warm glow that also lies on
 * the floor around it and beats with the bass drum ([light]).
 *
 * It has stood on many stages (the maintainer, 2026-12-29, "engravings or signs of use", after pictures by Gemini):
 * three slabs with their seams, worn where feet have gone, the edges rubbed bare, and a bronze plate with its screws
 * on each corner; all drawn by the shader ([TOP_WORK], [SIDE_WORK]).
 *
 * It mirrors nothing itself: the stone only catches the lamps' highlights. The mirror floor shows it as it shows
 * everything. The gold lines are worked out on the sides and go as they get thinner than a pixel, so from afar the
 * plinth is its shape and its glow, and nothing flickers.
 *
 * Its top is [Stage.RISER] high and holds the kit as the box before it did. Everything it makes is in the scene and is
 * freed with it.
 *
 * Cost: the wear is two to three looks at `klWear` a pixel (see `WEAR_GLSL`), on the plinth's pixels only; no draw more.
 */
class Riser(scene: Scene) {
    /** The plinth and its glow: what stands on the floor (the stage darkens the floor under it). */
    val body: Group = Three.addon.createGroup()

    /** The glow in the gap under the plinth, and the same light where it lies on the floor around it. */
    private val gap: MeshBasicMaterial
    private val pool: MeshBasicMaterial

    init {
        // the stone, its top and its sides: six flat sides, each shaded as one plane
        fun stone(): MeshStandardMaterial = Three.addon.createMeshStandardMaterial(
            jsObject {
                color = 0x08090c
                roughness = STONE_ROUGH
                metalness = 0.0
            },
        ).also { it.asDynamic().flatShading = true }

        val top = stone()
        val sides = stone()

        top.worked(key = "riser-top", functions = PLATE, work = TOP_WORK)
        sides.worked(key = "riser-sides", functions = PLATE + GOLD_LINES, work = SIDE_WORK, place = "vec3(uv, 0.0)")

        // the sides, from the gap up to where the top edge is cut off
        val wall = Three.addon.createMesh(side(top = RADIUS, bottom = RADIUS, height = SIDE_HIGH, open = true), sides)
        wall.position.y = GAP + SIDE_HIGH / 2

        // the cut-off edge and the top
        val edge = Three.addon.createMesh(side(top = RADIUS - CHAMFER, bottom = RADIUS, height = CHAMFER, open = false), top)
        edge.position.y = GAP + SIDE_HIGH + CHAMFER / 2

        // the foot the plinth stands on, set in: the gap around it glows
        gap = Three.addon.createMeshBasicMaterial(jsObject { color = GLOW_COLOR })
        gap.toneMapped = false

        val foot = Three.addon.createMesh(side(top = RADIUS - SET_IN, bottom = RADIUS - SET_IN, height = GAP, open = true), gap)
        foot.position.y = GAP / 2

        for (part in listOf(wall, edge)) {
            part.castShadow = true
            part.receiveShadow = true
        }

        body.add(wall)
        body.add(edge)
        body.add(foot)
        // six sides of one length would be as deep as wide: it is pressed flatter, as the kit needs it
        body.scale.set(1.0, 1.0, DEPTH / (RADIUS * sqrt(3.0)))
        body.position.set(0.0, 0.0, MIDDLE_Z)
        scene.add(body)

        // the glow on the floor around the plinth: soft and warm, along its six sides ([poolAt]), added to what is there
        pool = Three.addon.createMeshBasicMaterial(jsObject {
            color = GLOW_COLOR
            transparent = true
        })
        pool.asDynamic().map = pool()
        pool.asDynamic().blending = Blending.AdditiveBlending
        pool.depthWrite = false
        pool.toneMapped = false

        val onFloor = Three.addon.createMesh(Three.addon.createPlaneGeometry(1.0, 1.0), pool)
        onFloor.rotation.x = -PI / 2
        onFloor.scale.set(2 * RADIUS + 2 * REACH, DEPTH + 2 * REACH, 1.0)
        onFloor.position.set(0.0, POOL_Y, MIDDLE_Z)
        scene.add(onFloor)
    }

    /**
     * The riser's own light for this frame: at [level] of the stage's own light (0 to 1: a show's light coming up, a
     * dark world), beating with the bass drum, last hit [sinceKick] seconds ago (null: not hit yet).
     */
    fun light(level: Double, sinceKick: Double?) {
        val beat = if (sinceKick == null || sinceKick < 0.0) 0.0 else exp(-sinceKick / BEAT_FADE)
        val share = level.coerceIn(0.0, 1.0)

        gap.color.setHex(GLOW_COLOR).scale(share * (GAP_REST + (GAP_BEAT - GAP_REST) * beat))
        pool.color.setHex(GLOW_COLOR).scale(share * (POOL_REST + (POOL_BEAT - POOL_REST) * beat))
    }

    /** One six-sided ring of the plinth: [top] and [bottom] its radii, a flat side toward the audience. */
    private fun side(top: Double, bottom: Double, height: Double, open: Boolean) = Three.addon.createCylinderGeometry(
        radiusTop = top,
        radiusBottom = bottom,
        height = height,
        radialSegments = 6,
        heightSegments = 1,
        openEnded = open,
        thetaStart = PI / 6,
        thetaLength = 2 * PI,
    )

    /**
     * The picture of the glow on the floor ([poolAt] over the floor the picture covers): nothing far inside (the plinth
     * stands there), brightest at its outline and fading out around it, all round its six sides.
     */
    private fun pool() = Three.addon.createCanvasTexture(
        (document.createElement("canvas") as HTMLCanvasElement).also { canvas ->
            canvas.width = POOL_PIXELS
            canvas.height = POOL_PIXELS

            val g = canvas.getContext("2d") as CanvasRenderingContext2D
            val image = g.createImageData(POOL_PIXELS.toDouble(), POOL_PIXELS.toDouble())
            val data = image.data.asDynamic()

            for (j in 0 until POOL_PIXELS) {
                for (i in 0 until POOL_PIXELS) {
                    val x = ((i + 0.5) / POOL_PIXELS * 2 - 1) * (RADIUS + REACH)
                    val z = ((j + 0.5) / POOL_PIXELS * 2 - 1) * (DEPTH / 2 + REACH)
                    val k = 4 * (j * POOL_PIXELS + i)

                    data[k] = 255
                    data[k + 1] = 255
                    data[k + 2] = 255
                    data[k + 3] = (255 * poolAt(x = x, z = z)).roundToInt()
                }
            }

            g.putImageData(image, 0.0, 0.0)
        },
    )

    companion object {
        /** Where the plinth's middle stands along z, and how deep it is front to back, in metres (as the box was). */
        const val MIDDLE_Z = -1.75
        const val DEPTH = 2.3

        /** From the middle to a corner, in metres: its corners point left and right. */
        const val RADIUS = 1.62

        /** The gap under the plinth that glows, how far its foot is set in, and how much of the top edge is cut off. */
        const val GAP = 0.03
        const val SET_IN = 0.14
        const val CHAMFER = 0.05

        /** How high the sides are between the gap and the cut-off edge: the top is [Stage.RISER] high. */
        const val SIDE_HIGH = Stage.RISER - GAP - CHAMFER

        /**
         * The glow's colour, the kick's and the snare's own highlight (`DRUM_GLOW_COLOR`; the maintainer, 2026-12-16,
         * of the deeper orange it had: "This orange color does not mix well with the rest of the very nicely looking
         * stage ... the lights below the riser and the highlight have the same color as the highlights on the
         * bassdrum"); how bright it is in the gap between two hits and at a hit: an ember under the stone, not a lamp
         * (the maintainer, 2026-11-21: "the glow ring around the riser is too much").
         */
        const val GLOW_COLOR = DRUM_GLOW_COLOR
        const val GAP_REST = 0.07
        const val GAP_BEAT = 0.30

        /**
         * How rough the stone is: matt, so a lamp that shines on a side straight on (the low front lamp) does not
         * turn the whole side into one bright plate (the maintainer, 2026-11-21: "It looks as if the riser is
         * self-illuminating ... we have to make sure that it does not fight Sirene's dress when she walks around").
         */
        const val STONE_ROUGH = 0.9

        /**
         * The glow on the floor: how far it reaches around the plinth (metres; 0.6 until the maintainer, 2026-12-16:
         * "reach out a little too far. The edge is also a little to soft for that polished ground"), how bright at
         * rest and at a hit.
         */
        const val REACH = 0.35
        const val POOL_REST = 0.0
        const val POOL_BEAT = 0.05
        const val POOL_Y = 0.006

        /** How fast a hit's light goes, in seconds to 1/e. */
        const val BEAT_FADE = 0.14

        /**
         * The gold of the lines (linear red, green, blue): an old, dull gold, quieter than the lines on the band, which
         * stand right before it. They have no light of their own: they show only where a lamp finds them.
         */
        private const val GOLD = "0.42, 0.29, 0.10"

        /**
         * The gold lines on a side, 0 to 1, from the side's own coordinates (x: round the plinth, 0 to 1 over its six
         * sides; y: up the side, 0 to 1): a line near the foot, one near the top, and between them a zigzag, two
         * peaks to a side. The lines are some 1.4 cm wide; where one gets thinner than a pixel it goes, so nothing
         * flickers from afar.
         */
        private val GOLD_LINES = """
float riserLineAt(vec2 at) {
  float wide = ${RADIUS.toFixed(3)};
  float high = ${SIDE_HIGH.toFixed(3)};
  float f = fract(at.x * 6.0);
  float y = at.y * high;
  float zig = 0.07 + (high - 0.14) * abs(2.0 * fract(f * 2.0) - 1.0);
  float slope = (high - 0.14) * 4.0 / wide;
  float d = min(min(abs(y - 0.035), abs(y - (high - 0.035))), abs(y - zig) / sqrt(1.0 + slope * slope));
  float w = 0.007;
  float aa = max(fwidth(d), 1e-5);
  return (1.0 - smoothstep(w - aa, w + aa, d)) * clamp(w / aa, 0.0, 1.0);
}
"""

        /** The plates on the corners: how far they reach from a corner, along a side and in over the top, in metres. */
        const val PLATE_SIDE = 0.15
        const val PLATE_TOP = 0.20

        /** Dark bronze (linear): the plates, and the stone's edge where it is rubbed bare is paler stone. */
        private const val PLATE_METAL = "0.040, 0.029, 0.017"
        private const val BARE_STONE = "0.026, 0.024, 0.022"

        /**
         * A corner's plate, laid over the stone: `klPlate(d, a, b)`: [d] how far inside the plate's edge a place is (below
         * 0: outside), `a` and `b` its distances from the two screws, in metres. Dark along its edge, where it stands
         * off the stone, brighter just inside; the screws as dark rings with a bright head.
         */
        private val PLATE = """
void klPlate(float d, float a, float b, float worn, inout vec3 color, inout float rough, inout float metal) {
  float aa = max(fwidth(d), 1e-5);
  float on = smoothstep(-aa, aa, d);
  float s = min(a, b);
  float sa = max(fwidth(s), 1e-5);
  float seen = clamp(0.016 / sa - 1.0, 0.0, 1.0);
  color *= 1.0 - 0.7 * (1.0 - smoothstep(0.0, 0.012 + aa, abs(d))) * (1.0 - on);
  vec3 plate = vec3($PLATE_METAL) * (0.65 + 0.8 * worn) * (1.0 + 1.2 * (1.0 - smoothstep(0.004, 0.010 + aa, d)));
  plate *= 1.0 - 0.85 * seen * (1.0 - smoothstep(0.018 - sa, 0.018 + sa, s));
  plate += seen * vec3($PLATE_METAL) * 1.4 * (1.0 - smoothstep(0.013 - sa, 0.013 + sa, s));
  color = mix(color, plate, on);
  rough = mix(rough, 0.62 - 0.2 * worn, on);
  metal = mix(metal, 0.55, on);
}
"""

        /**
         * The top and its cut-off edge: three slabs with a dark seam between them, worn paler where feet and stands
         * have gone, the edge rubbed bare in places, a plate on each corner (`p`: metres from the plinth's middle, the
         * corners [RADIUS] out, before it is pressed to its depth).
         */
        private val TOP_WORK = """
  float worn = klWear(p, 0.42) * 0.65 + klWear(p + 3.1, 0.11) * 0.35;
  klColor *= 0.66 + 0.36 * smoothstep(0.20, 0.85, worn);
  klRough = 0.95 - 0.22 * smoothstep(0.35, 0.8, worn);
  float seam = abs(abs(p.x) - 0.54);
  float sa = max(fwidth(seam), 1e-5);
  klColor *= 1.0 - 0.8 * (1.0 - smoothstep(0.007 - sa, 0.007 + sa, seam)) * clamp(0.014 / sa, 0.0, 1.0);
  // the edge, and a ragged strip of the top beside it
  float a = atan(p.z, p.x);
  float k = floor(a / ${(PI / 3).toFixed(6)}) + 0.5;
  float toSide = ${((RADIUS - CHAMFER) * sqrt(3.0) / 2).toFixed(4)} - length(p.xz) * cos(a - k * ${(PI / 3).toFixed(6)});
  float chip = klWear(p * vec3(1.0, 0.4, 1.0) + 7.0, 0.075);
  float bare = smoothstep(0.42, 0.60, chip + 0.10 - 7.0 * max(toSide, 0.0));
  klColor = mix(klColor, vec3($BARE_STONE) * (0.6 + 0.8 * worn), bare);
  // the plates
  float c = floor(a / ${(PI / 3).toFixed(6)} + 0.5) * ${(PI / 3).toFixed(6)};
  vec2 q = vec2(cos(c) * p.x + sin(c) * p.z, abs(-sin(c) * p.x + cos(c) * p.z));
  // (along the stone's edge it ends where the plate on the side does)
  float reach = 0.5 * (${RADIUS.toFixed(3)} - q.x) + 0.8660254 * q.y;
  float inside = min(q.x - ${(RADIUS - PLATE_TOP).toFixed(3)}, ${PLATE_SIDE.toFixed(3)} - reach);
  klPlate(inside, length(q - vec2(${(RADIUS - 0.12).toFixed(3)}, 0.045)), 1.0, worn, klColor, klRough, klMetal);
"""

        /** The sides: the gold lines let into the stone, a little rubbed out where it is worn, and the corners' plates. */
        private val SIDE_WORK = """
  float along = p.x * 6.0;
  float f = fract(along);
  vec3 at = vec3(along * ${RADIUS.toFixed(3)}, p.y * ${SIDE_HIGH.toFixed(3)}, 0.0);
  float worn = klWear(at, 0.24);
  klColor *= 0.7 + 0.7 * worn;
  float low = smoothstep(0.42, 0.62, klWear(at + 5.0, 0.09) + 0.12 - 5.0 * min(at.y, ${SIDE_HIGH.toFixed(3)} - at.y));
  klColor = mix(klColor, vec3($BARE_STONE) * 0.8, low);
  float gold = riserLineAt(p.xy) * (0.55 + 0.45 * smoothstep(0.2, 0.5, worn));
  klColor = mix(klColor, vec3($GOLD), gold);
  klRough = mix(klRough, 0.55, gold);
  klMetal = mix(klMetal, 0.35, gold);
  vec2 q = vec2(min(f, 1.0 - f) * ${RADIUS.toFixed(3)}, at.y);
  klPlate(${PLATE_SIDE.toFixed(3)} - q.x, length(q - vec2(0.10, 0.06)), length(q - vec2(0.10, ${(SIDE_HIGH - 0.06).toFixed(3)})), worn,
    klColor, klRough, klMetal);
"""

        /** How many pixels a side the picture of the glow on the floor has. */
        const val POOL_PIXELS = 128

        /** How far inside the plinth's outline the glow on the floor begins to rise, in metres (the plinth covers it). */
        const val POOL_IN = 0.3

        /**
         * How quickly the glow falls off outside the outline: to about a third every so many metres, a crisp edge
         * on the polished floor; the last of it goes softly before [REACH].
         */
        const val POOL_FALL = 0.08

        /**
         * How bright the glow on the floor is at [x], [z] (metres from the plinth's middle, across and front to back), 0
         * to 1: by the distance to the plinth's outline as it stands on the floor (six sides, pressed to [DEPTH]), so it
         * follows the six sides (the maintainer, 2026-12-15: "it has to match the shape of the podest. With soft edges
         * and rounded corners"). Brightest on the outline, rising from [POOL_IN] inside it; outside it falls off
         * quickly ([POOL_FALL]) and is gone [REACH] out; round the corners outside, as a distance is.
         */
        fun poolAt(x: Double, z: Double): Double {
            val d = outlineDistance(x = abs(x), z = abs(z))

            // NaN-guard: a place of no number has no glow (every comparison with it is false)
            if (!(d > -POOL_IN && d < REACH)) {
                return 0.0
            }

            val rise = if (d < 0.0) 1.0 + d / POOL_IN else 1.0
            val out = max(d, 0.0)
            // a quick fall, and the last of it eased to nothing over the outer third of the reach
            val tail = smooth(((REACH - out) / (REACH / 3)).coerceIn(0.0, 1.0))

            return rise * exp(-out / POOL_FALL) * tail
        }

        /**
         * The signed distance from [x], [z] (both at least 0: a quarter of the plinth, the rest mirrored) to the plinth's
         * outline on the floor, in metres: below 0 inside. The outline's corners in that quarter: (RADIUS, 0) to the
         * left and right, (RADIUS / 2, DEPTH / 2) at the front.
         */
        fun outlineDistance(x: Double, z: Double): Double {
            val slant = toSegment(x = x, z = z, ax = RADIUS, az = 0.0, bx = RADIUS / 2, bz = DEPTH / 2)
            val front = toSegment(x = x, z = z, ax = RADIUS / 2, az = DEPTH / 2, bx = 0.0, bz = DEPTH / 2)
            // inside: behind the front side and behind the slanted one (its outward normal (DEPTH / 2, RADIUS / 2))
            val inside = z <= DEPTH / 2 && (DEPTH / 2) * (x - RADIUS) + (RADIUS / 2) * z <= 0.0
            val d = min(slant, front)

            return if (inside) -d else d
        }

        /** How far [x], [z] is from the segment from ([ax], [az]) to ([bx], [bz]). */
        private fun toSegment(x: Double, z: Double, ax: Double, az: Double, bx: Double, bz: Double): Double {
            val ex = bx - ax
            val ez = bz - az
            val along = (((x - ax) * ex + (z - az) * ez) / (ex * ex + ez * ez)).coerceIn(0.0, 1.0)

            return hypot(x - ax - along * ex, z - az - along * ez)
        }

        /** Eased from 0 to 1 and back flat at both ends. */
        private fun smooth(u: Double): Double = u * u * (3 - 2 * u)
    }
}
