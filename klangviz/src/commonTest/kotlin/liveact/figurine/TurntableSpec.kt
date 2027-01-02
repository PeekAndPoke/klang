/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.figurine

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

private fun Turntable.run(seconds: Double) {
    repeat((seconds * 60).toInt()) { step(1.0 / 60) }
}

class TurntableSpec : StringSpec({

    "left alone it turns from the first moment, one round in 16 seconds" {
        val table = Turntable(start = 0.5)

        table.run(4.0)
        table.angle shouldBe (0.5 + PI / 2 plusOrMinus 1e-6)
    }

    "a hand holds it still, a drag to the right turns it to the right, and it goes only while it is held" {
        val table = Turntable()

        table.grab()
        table.run(5.0)
        table.angle shouldBe 0.0

        table.drag(100.0)
        val turned = table.angle
        turned shouldBeGreaterThan 0.5

        table.drag(-100.0)
        table.angle shouldBe (0.0 plusOrMinus 1e-9)

        table.release()
        table.drag(100.0)
        table.angle shouldBe (0.0 plusOrMinus 1e-9)
    }

    "let go it stands for a moment, then comes up to its pace without a jerk" {
        val table = Turntable()

        table.grab()
        table.drag(50.0)
        table.release()

        val from = table.angle

        table.run(1.4)
        table.angle shouldBe (from plusOrMinus 1e-9)

        var before = 0.0

        repeat(180) {
            val at = table.angle

            table.step(1.0 / 60)

            val pace = (table.angle - at) * 60

            withClue("the pace goes up by little: $before, then $pace") {
                abs(pace - before) shouldBeLessThan 0.02
            }
            before = pace
        }

        before shouldBe (2 * PI / 16 plusOrMinus 1e-6)
    }

    "a page that slept does not spin it, and no number turns nothing" {
        val table = Turntable()

        table.step(3600.0)
        table.angle shouldBeLessThan 0.1

        val at = table.angle

        table.step(Double.NaN)
        table.grab()
        table.drag(Double.NaN)
        table.angle shouldBe at
    }

    "from the figure's distance all of what turns is in the picture, and it fills it, wide or high" {
        val fov = 24.0

        for ((radius, height) in listOf(0.5 to 2.0, 1.2 to 1.6, 2.0 to 0.5)) {
            for (aspect in listOf(0.5, 1.0, 1.8)) {
                val away = figureDistance(radius = radius, height = height, fov = fov, aspect = aspect)
                val up = tan(fov * PI / 360)

                // the farthest out in the picture that a point of the cylinder's edge comes, 1 at the picture's edge
                val most = (0..360).maxOf { degree ->
                    val a = degree * PI / 180
                    val far = away - radius * cos(a)

                    maxOf(height / 2 / far / up, abs(radius * sin(a)) / far / (up * aspect))
                }

                withClue("radius $radius, height $height, aspect $aspect") {
                    most shouldBe (1.0 plusOrMinus 0.002)
                }
            }
        }
    }

    "a box turned about its middle reaches as far as its corners" {
        turningRadius(width = 3.0, depth = 4.0) shouldBe (2.5 plusOrMinus 1e-9)
    }
})
