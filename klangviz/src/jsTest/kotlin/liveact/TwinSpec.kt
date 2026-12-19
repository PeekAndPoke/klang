/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.stage.Twin
import io.peekandpoke.klang.viz.liveact.theatre.Crowd
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf

/**
 * The shadow theatre's wiring (KLANG-00565): it draws with the theatre's shaders, which read the theatre's uniform
 * names, so [Twin] hands them the land's uniforms under those names. No spec runs the shaders (the renderer is a
 * stand-in), and a name that came to nothing would only fail on the card, when the land is first drawn.
 */
class TwinSpec : StringSpec({

    "the theatre's shaders get the land's time and sky under their own names, and a light of their own" {
        withThree { three ->
            Three.addon = three

            val time = uniform(0.0)
            val low = uniform(vec(0.0, 0.0, 0.0))
            val high = uniform(vec(0.0, 0.0, 0.0))
            val uniforms = uniformsOf("uVistaTime" to time, "uSkyLow" to low, "uSkyHigh" to high)
            val twin = Twin(uniforms)
            val shared = uniforms.asDynamic()

            (shared["uTime"] === time) shouldBe true
            (shared["uHorizon"] === low) shouldBe true
            (shared["uZenith"] === high) shouldBe true

            for (own in listOf("uLevel", "uFireHue", "uCrystal")) {
                withClue(own) {
                    (shared[own] != undefined && shared[own].value != undefined) shouldBe true
                }
            }

            // every thing mirrored along z and drawn with the theatre's shaders in their shadow form
            twin.things.size shouldBe 8

            // the lights are drawn over the horizon's shapes, whatever the camera's place: the one card of the far
            // picture's see-through things comes first
            val orders = twin.things.map { it.renderOrder.toInt() }.filter { it != 0 }

            orders shouldBe listOf(Twin.HORIZON_ORDER, Twin.LIGHTS_ORDER, Twin.LIGHTS_ORDER)
            (Twin.HORIZON_ORDER < Twin.LIGHTS_ORDER) shouldBe true

            // the crowd hears the bass drum's hits under the name the stage writes them to
            // (three of them, in a vector the stage sets; no hit yet)
            shared[Crowd.KICK_AGES].value.z.unsafeCast<Double>() shouldBe Crowd.NO_KICK

            // the horizon's shadow shows nothing until the surroundings hand their pictures over
            shared[Twin.AROUND_SHOWN].value.unsafeCast<Double>() shouldBe 0.0
            (shared[Twin.AROUND_NEAR] != undefined && shared[Twin.AROUND_DEEP] != undefined) shouldBe true
            (shared[Twin.AROUND_PICK].value != undefined) shouldBe true
            twin.things.forEach { thing ->
                thing.scale.z shouldBe -1.0
                thing.asDynamic().material.defines.TWIN.unsafeCast<Int>() shouldBe 1
                (thing.asDynamic().material.uniforms === uniforms) shouldBe true
            }
        }
    }
})
