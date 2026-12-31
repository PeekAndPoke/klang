/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.kraft.addons.threejs.js.CanvasTexture
import io.peekandpoke.kraft.addons.threejs.js.TextureFilter
import io.peekandpoke.kraft.addons.threejs.js.TextureWrapping
import kotlinx.browser.document
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement

/** The clouds' picture: its size, in pixels each way. */
internal const val CLOUDS_PIXELS = 512

/** The name under which the lands' shaders read the clouds' picture ([SKY_CLOUDS_GLSL]). */
internal const val CLOUDS_UNIFORM = "uClouds"

/**
 * The clouds' picture for the card ([paintClouds]): it goes on where it began, to every side, and its rows lie as
 * they were painted (not turned over, as a picture from a canvas is by default), so toward the sun is toward
 * smaller v on the card as in [SkyClouds].
 */
internal fun cloudsTexture(size: Int = CLOUDS_PIXELS): CanvasTexture = Three.addon.createCanvasTexture(paintClouds(size)).also {
    it.wrapS = TextureWrapping.RepeatWrapping
    it.wrapT = TextureWrapping.RepeatWrapping
    it.asDynamic().flipY = false
    // read as painted, no smaller copies: the sky reads it larger than painted nearly everywhere (the wisps at most
    // some two of its dots to a pixel, low over the horizon, where the finest of them is eight dots long), and a
    // smaller copy picked for a pixel at a conifer's outline or on the horizon, where the card cannot tell how far
    // apart its neighbours read, were a seam of mean cloud there
    it.asDynamic().generateMipmaps = false
    it.minFilter = TextureFilter.LinearFilter
}

/**
 * The clouds' picture ([SkyClouds]), painted once: red how thick the billows are, green the wisps, blue how much of
 * the sun's light the billows catch (from the billows of the row [SkyClouds.SUNWARD] nearer the sun). It goes on where it
 * began, to every side. Cost: some 0.1 s of the page's time each time a fence is built, never in a frame.
 */
internal fun paintClouds(size: Int = CLOUDS_PIXELS): HTMLCanvasElement {
    val canvas = document.createElement("canvas") as HTMLCanvasElement

    canvas.width = size
    canvas.height = size

    val g = canvas.getContext("2d") as CanvasRenderingContext2D
    val image = g.createImageData(size.toDouble(), size.toDouble())
    val data = image.data.asDynamic()

    val billows = DoubleArray(size * size) { i ->
        SkyClouds.billows(u = (i % size + 0.5) / size, v = (i / size + 0.5) / size)
    }
    // (the row that much nearer the sun: toward smaller v, going on where the picture began)
    val rows = (SkyClouds.SUNWARD * size).toInt().coerceAtLeast(1)

    for (y in 0 until size) {
        for (x in 0 until size) {
            val at = (y * size + x) * 4
            val sunward = billows[((y - rows + size) % size) * size + x]

            data[at] = (billows[y * size + x] * 255.0).toInt()
            data[at + 1] = (SkyClouds.wisps(u = (x + 0.5) / size, v = (y + 0.5) / size) * 255.0).toInt()
            data[at + 2] = (SkyClouds.lit(here = billows[y * size + x], sunward = sunward) * 255.0).toInt()
            data[at + 3] = 255
        }
    }

    g.putImageData(image, 0.0, 0.0)

    return canvas
}

/**
 * How the clouds lie (`vSkyClouds`): how much of the picture a step of 1 on the sky's ceiling is, how low the
 * ceiling bends toward the horizon (the smaller, the farther the clouds reach before they meet it), over how much
 * more than the thickness it begins at a cloud is whole, and how fast the billows and the wisps drift, in pictures a
 * second.
 */
private const val CLOUD_SCALE = 0.05
private const val CLOUD_BEND = 0.14
private const val CLOUD_SOFT = 0.07
private const val CLOUD_DRIFT = 0.0016
private const val WISP_DRIFT = 0.0027

/**
 * Each land's own clouds, by its kind ([VistaLook.kind]): from what thickness of the picture a cloud begins (the
 * higher, the fewer clouds) and how much of the sky a whole cloud hides. The sea's are the ones the maintainer
 * judged (2026-12-20: "Clouds are fine like this"); the peaks, the woods and the ruins have the same, the desert
 * fewer and thinner, so its sky stays hot. Space and the shadow theatre have none.
 */
private val CLOUDS_BY_LAND: Map<Int, Pair<Double, Double>> = mapOf(
    VistaLook.Ocean.kind to (0.47 to 0.85),
    VistaLook.Peaks.kind to (0.47 to 0.85),
    VistaLook.Woods.kind to (0.47 to 0.85),
    VistaLook.Ruins.kind to (0.47 to 0.85),
    VistaLook.Desert.kind to (0.53 to 0.6),
    VistaLook.Garden.kind to (0.49 to 0.75),
)

private val CLOUDS_DEFINES: String = CLOUDS_BY_LAND.entries.mapIndexed { i, (kind, clouds) ->
    "${if (i == 0) "#if" else "#elif"} VISTA == $kind\n" +
        "#define CLOUD_FROM ${clouds.first.toFixed(2)}\n#define CLOUD_COVER ${clouds.second.toFixed(2)}"
}.joinToString("\n") + "\n#endif"

/**
 * A land's sky with its clouds (`vSkyClouds(dir, sun)`; after `vSky`): the clouds lie on a flat ceiling high over the
 * land, so they grow small and crowd together toward the horizon, which is what makes a sky wide; they drift by the
 * show's time. Lands without clouds get `vSky` back.
 *
 * Cost: two reads of one picture ([paintClouds]) for a pixel whose reader looks above the horizon (the wall's
 * surface while it is open, the band round the eye; land in front of the sky pays them too, the reader knows only
 * afterwards how much of the sky shows), and for a pixel of the forest's far conifers, which fade into the sky behind
 * them; none below the horizon; nothing worked out anew in a frame but where to read; no clouds in what the water
 * mirrors.
 */
internal val SKY_CLOUDS_GLSL = """
uniform sampler2D $CLOUDS_UNIFORM;
$CLOUDS_DEFINES

vec3 vSkyClouds(vec3 dir, vec3 sun) {
  vec3 sky = vSky(dir, sun);
#ifdef CLOUD_FROM
  // (none below the horizon, and nothing read there)
  if (dir.y <= 0.0) {
    return sky;
  }
  float up = dir.y;
  // where the eye's ray meets the ceiling; toward the sun is toward smaller y here, as the picture is lit
  vec2 at = dir.xz / (up + ${CLOUD_BEND.toFixed(3)}) * ${CLOUD_SCALE.toFixed(3)};
  vec4 big = texture2D($CLOUDS_UNIFORM, at + uVistaTime * vec2(${CLOUD_DRIFT.toFixed(4)}, ${(CLOUD_DRIFT * 0.3).toFixed(5)}));
  vec4 fine = texture2D($CLOUDS_UNIFORM, at * 2.3 + uVistaTime * vec2(${WISP_DRIFT.toFixed(4)}, ${(-WISP_DRIFT * 0.4).toFixed(5)}));
  float thick = big.r * 0.72 + fine.g * 0.28;
  float k = smoothstep(CLOUD_FROM, CLOUD_FROM + ${CLOUD_SOFT.toFixed(2)}, thick);
  // into the haze over the horizon
  k *= 1.0 - exp(-up * 22.0);
  float s = max(dot(dir, sun), 0.0);
  // a cloud's own shade and its lit side, in the sky's colours; nearer the sun its light is the sun's
  vec3 shade = mix(uSkyHigh, uSkyLow, 0.35) * 0.7;
  vec3 bright = uSkyLow * 1.9 + uVistaMist * 0.4 + uSunGlow * (0.12 + 0.9 * pow(s, 5.0));
  vec3 cloud = mix(shade, bright, smoothstep(0.3, 0.8, big.b) * (1.0 - 0.3 * k));
  // its thin edge shines where the sun stands behind it
  cloud += (uSunGlow * 1.6 + uSkyLow * 0.6) * pow(s, 10.0) * (1.0 - k);
  return mix(sky, cloud, k * CLOUD_COVER);
#else
  return sky;
#endif
}"""
