/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.skills

import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.theatre.CrowdLight
import io.peekandpoke.klang.viz.liveact.triggers.ChanceInSlots
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.kraft.addons.registry.AddonRegistry.Companion.addons
import io.peekandpoke.kraft.addons.registry.addons
import io.peekandpoke.kraft.addons.threejs.ThreeJsAddon
import io.peekandpoke.kraft.addons.threejs.threeJs
import io.peekandpoke.kraft.components.NoProps
import io.peekandpoke.kraft.components.PureComponent
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.testing.TestBed
import io.peekandpoke.kraft.testing.eventually
import io.peekandpoke.kraft.vdom.VDom
import kotlinx.html.Tag
import kotlinx.html.div
import kotlin.time.Duration.Companion.seconds

private var loaded: ThreeJsAddon? = null

@Suppress("TestFunctionName")
private fun Tag.GazeThreeCatcher() = comp { GazeThreeCatcher(it) }

private class GazeThreeCatcher(ctx: NoProps) : PureComponent(ctx) {
    private val three by subscribingTo(addons.threeJs)

    override fun VDom.render() {
        loaded = three
        div { }
    }
}

private suspend fun withThree(block: suspend (ThreeJsAddon) -> Unit) {
    TestBed.preact(appSetup = { addons { threeJs() } }, view = { GazeThreeCatcher() }) {
        block(eventually(timeout = 5.seconds) { loaded.shouldNotBeNull() })
    }
}

class CrowdGazeLookSpec : StringSpec({

    "the crowd gaze tells where it lay at another moment, so a head lets go of it slowly as it wanders off" {
        withThree { three ->
            Three.addon = three
            checkGazeAtWhen()
        }
    }
})

/** The crowd gaze's look tells where it lay a moment before, as it lies now (three.js loaded). */
private fun checkGazeAtWhen() {
    // always in use, from spot to spot every 2 s; four spots round the stage
    val gaze = CrowdGaze(
        timing = ChanceInSlots(
            every = 10.0, chance = 1.0, least = 8.0, most = 8.0, earliest = 0.0, reserve = 9.0, rise = 0.5, fall = 0.5,
        ),
        spotLeast = 2.0,
        spotMost = 2.0,
        move = 0.8,
    )
    val spots = listOf(
        CrowdLight(x = 20.0, y = 1.0, z = 0.0, seed = 0.0, group = 0.0),
        CrowdLight(x = 0.0, y = 1.0, z = 20.0, seed = 1.0, group = 0.0),
        CrowdLight(x = -20.0, y = 1.0, z = 0.0, seed = 2.0, group = 0.0),
        CrowdLight(x = 0.0, y = 1.0, z = -20.0, seed = 3.0, group = 0.0),
    )
    val places = LookPlaces(camera = vec(0.0, 2.0, 10.0), eyes = { vec() }, crowd = spots, nowhere = { vec() })
    val roll: (Double) -> Double = { index -> (index * 0.618034) % 1.0 }

    fun lookAt(t: Double): Look = lookAt(who = Player.Sirene, skills = listOf(gaze), t = t, roll = roll, places = places).single()

    for (t in listOf(3.0, 4.4, 5.2)) {
        val look = lookAt(t)
        val atWhen = look.atWhen.shouldNotBeNull()

        withClue("now, at $t s") {
            atWhen(t).distanceTo(look.at) shouldBe (0.0 plusOrMinus 1e-9)
        }

        withClue("a moment before $t s, where it lay then") {
            atWhen(t - 1.0).distanceTo(lookAt(t - 1.0).at) shouldBe (0.0 plusOrMinus 1e-9)
        }
    }
}
