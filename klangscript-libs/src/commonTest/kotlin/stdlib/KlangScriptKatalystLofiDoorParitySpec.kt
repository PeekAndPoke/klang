/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.script.stdlib

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.throwables.shouldThrowAny
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.peekandpoke.klang.audio_bridge.Ign
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystBuilder
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.KatalystKnobDsl
import io.peekandpoke.klang.audio_bridge.KatalystStageDsl
import io.peekandpoke.klang.audio_bridge.coarse
import io.peekandpoke.klang.audio_bridge.crush
import io.peekandpoke.klang.audio_bridge.ign
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.range
import io.peekandpoke.klang.audio_bridge.times
import io.peekandpoke.klang.script.klangScript
import io.peekandpoke.klang.script.runtime.KlangScriptTypeError
import io.peekandpoke.klang.script.runtime.NativeObjectValue
import io.peekandpoke.klang.script.runtime.toObjectOrNull

/**
 * The chain's `crush(bits)` and `coarse(factor)` (KLANG-00503) from KlangScript and from Kotlin: the Ignitor's words and
 * parameter names, required as on the voice. Every row compares the script call, the Kotlin call and the stage WRITTEN
 * OUT here with literal numbers, so a door wired to the wrong stage or field cannot look right on both sides. The
 * parameter names are checked against the voice's doors by a named call on each host. The error rows run on JS too.
 */
class KlangScriptKatalystLofiDoorParitySpec : StringSpec({

    fun ks(code: String): KatalystDsl {
        val engine = klangScript()
        engine.execute("""import * from "stdlib"""")
        val result = engine.execute(code)
        result.shouldBeInstanceOf<NativeObjectValue<*>>()

        return result.value.shouldBeInstanceOf<KatalystDsl>()
    }

    fun c(value: Double): KatalystKnobDsl = KatalystKnobDsl.Constant(value)

    fun chainOf(vararg stages: KatalystStageDsl): KatalystDsl = KatalystDsl(stages.toList())

    "each door from the script and from Kotlin builds the same chain, the stage written out" {
        listOf(
            Triple("k.crush(4)", { b: KatalystBuilder -> b.crush(4.kat) }, chainOf(KatalystStageDsl.Crush(bits = c(4.0)))),
            Triple(
                "k.crush(bits = 6.5)",
                { b: KatalystBuilder -> b.crush(bits = 6.5.kat) },
                chainOf(KatalystStageDsl.Crush(bits = c(6.5))),
            ),
            Triple("k.coarse(3)", { b: KatalystBuilder -> b.coarse(3.kat) }, chainOf(KatalystStageDsl.Coarse(factor = c(3.0)))),
            Triple(
                "k.coarse(factor = 2.7)",
                { b: KatalystBuilder -> b.coarse(factor = 2.7.kat) },
                chainOf(KatalystStageDsl.Coarse(factor = c(2.7))),
            ),
            Triple(
                "k.gain(0.5).crush(4).coarse(8)",
                { b: KatalystBuilder -> b.gain(0.5.kat).crush(4.kat).coarse(8.kat) },
                chainOf(
                    KatalystStageDsl.Gain(gain = c(0.5)),
                    KatalystStageDsl.Crush(bits = c(4.0)),
                    KatalystStageDsl.Coarse(factor = c(8.0)),
                ),
            ),
            Triple(
                "k.oversampleBy(4, r => r.crush(4).coarse(4))",
                { b: KatalystBuilder -> b.oversampleBy(4) { r -> r.crush(4.kat).coarse(4.kat) } },
                chainOf(
                    KatalystStageDsl.OversampleBy(
                        factor = 4,
                        body = chainOf(KatalystStageDsl.Crush(bits = c(4.0)), KatalystStageDsl.Coarse(factor = c(4.0))),
                    ),
                ),
            ),
        ).forEach { (call, kotlin, expected) ->
            withClue(call) {
                val script = ks("Katalyst(k => $call)")

                script shouldBe Kat { kotlin(it) }
                script shouldBe expected
            }
        }
    }

    "a Kat.param, a Kat expression and a modulator are the knob, from both doors" {
        ks("""Katalyst(k => k.crush(Kat.param("bits", 6)))""") shouldBe
            chainOf(KatalystStageDsl.Crush(bits = KatalystKnobDsl.Param("bits", 6.0)))
        Kat { it.crush(Kat.param("bits", 6.0)) } shouldBe chainOf(KatalystStageDsl.Crush(bits = KatalystKnobDsl.Param("bits", 6.0)))

        val doubled = KatalystKnobDsl.Times(KatalystKnobDsl.Param("hold", 2.0), c(2.0))

        ks("""Katalyst(k => k.coarse(Kat.param("hold", 2).times(2)))""") shouldBe chainOf(KatalystStageDsl.Coarse(factor = doubled))
        Kat { it.coarse(Kat.param("hold", 2.0).times(2.kat)) } shouldBe chainOf(KatalystStageDsl.Coarse(factor = doubled))

        ks("Katalyst(k => k.coarse(Kat.sine(0.5).range(2, 8)))") shouldBe
            Kat { it.coarse(Kat.sine(0.5.kat).range(from = 2.kat, to = 8.kat)) }
    }

    "the script variants called from Kotlin build the same" {
        KatalystBuilder().scriptCrush(5).node shouldBe chainOf(KatalystStageDsl.Crush(bits = c(5.0)))
        KatalystBuilder().scriptCoarse(5).node shouldBe chainOf(KatalystStageDsl.Coarse(factor = c(5.0)))
    }

    "the parameter words are the voice's on both hosts: bits and factor, by name" {
        val engine = klangScript()
        engine.execute("""import * from "stdlib"""")

        engine.execute("Ign.saw().crush(bits = 4)").toObjectOrNull<Any>() shouldBe Ign.saw().crush(4.ign)
        engine.execute("Ign.saw().coarse(factor = 3)").toObjectOrNull<Any>() shouldBe Ign.saw().coarse(3.ign)
        ks("Katalyst(k => k.crush(bits = 4))") shouldBe chainOf(KatalystStageDsl.Crush(bits = c(4.0)))
        ks("Katalyst(k => k.coarse(factor = 3))") shouldBe chainOf(KatalystStageDsl.Coarse(factor = c(3.0)))
    }

    "the doors refuse what a chain knob refuses, and an argument is required, as on the voice" {
        withClue("an Ignitor param") {
            shouldThrow<KlangScriptTypeError> { ks("""Katalyst(k => k.crush(Ign.param("b", 4)))""") }
                .message shouldBe "an Ignitor param in a Katalyst chain; use Kat.param"
        }

        val notAKnob = "a Katalyst knob takes a number, a Kat.param or a Kat expression; got"

        listOf(
            "Katalyst(k => k.crush(Ign.sine(1)))",
            "Katalyst(k => k.coarse(\"four\"))",
        ).forEach { script ->
            withClue(script) {
                shouldThrow<KlangScriptTypeError> { ks(script) }.message shouldContain notAKnob
            }
        }

        withClue("a signal where a knob is asked for") {
            shouldThrow<KlangScriptTypeError> { ks("Katalyst(k => k.crush(Kat.pinknoise()))") }.message shouldContain
                "got a signal (a chain)"
        }

        listOf("Katalyst(k => k.crush())", "Katalyst(k => k.coarse())").forEach { script ->
            withClue(script) {
                shouldThrowAny { ks(script) }
            }
        }
    }
})
