/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.SkyClouds
import io.peekandpoke.klang.viz.liveact.stage.cloudsTexture
import io.peekandpoke.klang.viz.liveact.stage.paintClouds
import org.w3c.dom.CanvasRenderingContext2D
import kotlin.math.abs

class SkyCloudsPictureSpec : StringSpec({

    "the picture holds the field row by row, and a place is lit where the billows thin out toward smaller v" {
        val size = 256
        val canvas = paintClouds(size)
        val data = (canvas.getContext("2d") as CanvasRenderingContext2D)
            .getImageData(0.0, 0.0, size.toDouble(), size.toDouble()).data.asDynamic()
        // (the step toward the sun, 6 of 512 rows: 3 of these)
        val rows = 3
        var lit = 0
        var shaded = 0

        for (y in 0 until size) {
            for (x in 0 until size) {
                val red = data[(y * size + x) * 4].unsafeCast<Int>()
                val blue = data[(y * size + x) * 4 + 2].unsafeCast<Int>()
                val sunward = data[(((y - rows + size) % size) * size + x) * 4].unsafeCast<Int>()

                abs(red - (SkyClouds.billows(u = (x + 0.5) / size, v = (y + 0.5) / size) * 255.0).toInt()) shouldBeLessThanOrEqual 1

                // thinner toward the sun by more than the rounding: lit; thicker: in shade
                // as lit as the billows here and three rows nearer the sun say
                val u = (x + 0.5) / size
                val v = (y + 0.5) / size
                val light = SkyClouds.lit(here = SkyClouds.billows(u = u, v = v), sunward = SkyClouds.billows(u = u, v = v - 3.0 / size))

                abs(blue - (light * 255.0).toInt()) shouldBeLessThanOrEqual 2

                if (red - sunward > 3) {
                    blue shouldBeGreaterThan 127
                    lit++
                }

                if (sunward - red > 3) {
                    (255 - blue) shouldBeGreaterThan 127
                    shaded++
                }
            }
        }

        lit shouldBeGreaterThan 1000
        shaded shouldBeGreaterThan 1000
    }

    "on the card its rows lie as painted and it goes on to every side" {
        withThree { three ->
            Three.addon = three

            val texture = cloudsTexture(size = 16)

            // (turned over, toward the sun were toward larger v, and every cloud lit from behind)
            texture.asDynamic().flipY.unsafeCast<Boolean>() shouldBe false
            // (three.js's RepeatWrapping)
            texture.asDynamic().wrapS.unsafeCast<Int>() shouldBe 1000
            texture.asDynamic().wrapT.unsafeCast<Int>() shouldBe 1000
            // (and no smaller copies of it)
            texture.asDynamic().generateMipmaps.unsafeCast<Boolean>() shouldBe false
            texture.dispose()
        }
    }
})
