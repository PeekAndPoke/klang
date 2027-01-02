/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.FarScene
import io.peekandpoke.klang.viz.liveact.stage.VistaLook
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import kotlin.math.abs

/** The light in a land's air (KLANG-00575): what no still shows at once when a number is tuned. */
class LandAirSpec : StringSpec({

    "the shadow's picture holds all of the air, and the land reads a place where the light's view drew it" {
        withThree { three ->
            Three.addon = three

            val airs = VistaLook.LANDS.mapNotNull {
                FarScene.landOf(look = it, uniforms = uniformsOf("uVistaTime" to uniform(0.0)), seed = 7)
            }.filter { it.air != null }

            airs.isEmpty() shouldBe false

            for (land in airs) {
                val place = land.air!!.place
                val eye: dynamic = place.eye()
                val across = acrossOf(place.numbers())

                eye.updateMatrixWorld(true)

                for (x in listOf(-place.wide, place.wide)) {
                    for (y in listOf(0.0, place.top)) {
                        for (z in listOf(place.front, place.back)) {
                            val seen = three.create<dynamic>("Vector3", x, y, z).project(eye)
                            val right = seen.x.unsafeCast<Double>()
                            val up = seen.y.unsafeCast<Double>()

                            withClue("${land.look}, corner $x, $y, $z: seen at $right, $up") {
                                (abs(right) < 1 && abs(up) < 1) shouldBe true

                                val (aside, high) = across(x, y, z)

                                // (five places behind the point in the shader's numbers, over some 100 m)
                                aside shouldBe (right * place.shadeX plusOrMinus 0.01)
                                high shouldBe
                                    (place.shadeFoot + (up + 1) / 2 * (place.shadeTop - place.shadeFoot) plusOrMinus 0.01)
                            }
                        }
                    }
                }
            }
        }
    }
})

/** The shader's own `airAcross`, run here: its GLSL is plain arithmetic, so it reads as JavaScript. */
private fun acrossOf(numbers: String): (Double, Double, Double) -> Pair<Double, Double> {
    val body = numbers.substringAfter("vec2 airAcross(vec3 p) {").substringBefore("}")
        .replace("float ", "var ")
        .replace("vec2(", "Array.of(")
    val acrossHere: dynamic = js("Function")("p", body)

    return { x, y, z ->
        val place = js("({})")

        place.x = x
        place.y = y
        place.z = z

        val at: dynamic = acrossHere(place)

        at[0].unsafeCast<Double>() to at[1].unsafeCast<Double>()
    }
}
