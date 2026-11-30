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
import io.peekandpoke.klang.audio_bridge.IgnitorDsl
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystBuilder
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.KatalystKnobDsl
import io.peekandpoke.klang.audio_bridge.KatalystStageDsl
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.range
import io.peekandpoke.klang.script.klangScript
import io.peekandpoke.klang.script.runtime.KlangScriptTypeError
import io.peekandpoke.klang.script.runtime.NativeObjectValue

/**
 * The chain's noise doors (KLANG-00497): `Kat.whitenoise(color)`, `pinknoise()`, `brownnoise(leak)`,
 * `dust(density, tail, bipolar)`, `crackle(chaos)` and `k.plus(signal)` / `k.add(signal)`, the script door against the
 * Kotlin door against the stages WRITTEN OUT here, with literal numbers: the defaults are the Ignitor slots' values
 * (0, 0.02, 0.2, 1, 0, 1.5), a door wired to the wrong stage or field cannot look right on both sides, and
 * `plus(signal)` is the parallel of an empty branch and the signal's chain. The error rows run on JS too.
 */
class KlangScriptKatalystNoiseDoorParitySpec : StringSpec({

    fun ks(code: String): Any? {
        val engine = klangScript()
        engine.execute("""import * from "stdlib"""")
        val result = engine.execute(code)
        result.shouldBeInstanceOf<NativeObjectValue<*>>()

        return result.value
    }

    fun c(value: Double): KatalystKnobDsl = KatalystKnobDsl.Constant(value)

    fun chainOf(vararg stages: KatalystStageDsl): KatalystDsl = KatalystDsl(stages.toList())

    /** One door: its script call, its Kotlin call, and the one stage it must hold, written out. */
    data class Row(val script: String, val kotlin: () -> KatalystBuilder, val stage: KatalystStageDsl)

    val rows = listOf(
        // The bare doors: the Ignitor slots' defaults, as numbers.
        Row("Kat.whitenoise()", { Kat.whitenoise() }, KatalystStageDsl.WhiteNoise(color = c(0.0))),
        Row("Kat.pinknoise()", { Kat.pinknoise() }, KatalystStageDsl.PinkNoise),
        Row("Kat.brownnoise()", { Kat.brownnoise() }, KatalystStageDsl.BrownNoise(leak = c(0.02))),
        Row("Kat.dust()", { Kat.dust() }, KatalystStageDsl.Dust(density = c(0.2), tail = c(1.0), bipolar = c(0.0))),
        Row("Kat.crackle()", { Kat.crackle() }, KatalystStageDsl.Crackle(chaos = c(1.5))),
        // Each knob off its default, positionally, in the Ignitor's order (positional on purpose: the order is the row).
        Row("Kat.whitenoise(-0.3)", { Kat.whitenoise((-0.3).kat) }, KatalystStageDsl.WhiteNoise(color = c(-0.3))),
        Row("Kat.brownnoise(0.07)", { Kat.brownnoise(0.07.kat) }, KatalystStageDsl.BrownNoise(leak = c(0.07))),
        Row(
            "Kat.dust(0.6, 2.5, 1)",
            { Kat.dust(0.6.kat, 2.5.kat, 1.kat) },
            KatalystStageDsl.Dust(density = c(0.6), tail = c(2.5), bipolar = c(1.0)),
        ),
        Row("Kat.crackle(1.9)", { Kat.crackle(1.9.kat) }, KatalystStageDsl.Crackle(chaos = c(1.9))),
        // Named, one at a time: the others keep their defaults.
        Row(
            "Kat.dust(tail = 3)",
            { Kat.dust(tail = 3.kat) },
            KatalystStageDsl.Dust(density = c(0.2), tail = c(3.0), bipolar = c(0.0)),
        ),
        Row(
            "Kat.dust(bipolar = 1)",
            { Kat.dust(bipolar = 1.kat) },
            KatalystStageDsl.Dust(density = c(0.2), tail = c(1.0), bipolar = c(1.0)),
        ),
        Row("Kat.whitenoise(color = 0.5)", { Kat.whitenoise(color = 0.5.kat) }, KatalystStageDsl.WhiteNoise(color = c(0.5))),
        // A slot and an expression on a knob.
        Row(
            """Kat.brownnoise(Kat.param("hum", 0.01))""",
            { Kat.brownnoise(Kat.param("hum", 0.01)) },
            KatalystStageDsl.BrownNoise(leak = KatalystKnobDsl.Param("hum", 0.01)),
        ),
        Row(
            "Kat.crackle(Kat.sine(0.2).range(1.2, 1.8))",
            { Kat.crackle(Kat.sine(0.2.kat).range(from = 1.2.kat, to = 1.8.kat)) },
            KatalystStageDsl.Crackle(
                chaos = KatalystKnobDsl.Range(inner = KatalystKnobDsl.Sine(freq = c(0.2)), from = c(1.2), to = c(1.8)),
            ),
        ),
    )

    "every noise door is a chain of its one source stage, on both doors, against the stage written out" {
        for (row in rows) {
            val want = chainOf(row.stage)

            withClue("${row.script}, script") { (ks(row.script) as KatalystBuilder).node shouldBe want }
            withClue("${row.script}, Kotlin") { row.kotlin().node shouldBe want }
            withClue("${row.script}, Katalyst spelled out") {
                (ks(row.script.replaceFirst("Kat.", "Katalyst.")) as KatalystBuilder).node shouldBe want
            }
        }
    }

    "the chain's doors shape a noise, on both doors: the source stays at the head, the stages follow it" {
        val want = chainOf(
            KatalystStageDsl.PinkNoise,
            KatalystStageDsl.Eq(
                sections = listOf(IgnitorDsl.EqSection.Highpass(freq = IgnitorDsl.Constant(2000.0), q = IgnitorDsl.Constant(0.707))),
            ),
            KatalystStageDsl.Times(other = c(0.002)),
        )

        (ks("Kat.pinknoise().highpass(2000).mul(0.002)") as KatalystBuilder).node shouldBe want
        Kat.pinknoise().highpass(freq = 2000.kat).mul(0.002.kat).node shouldBe want
    }

    "k.plus(signal) and k.add(signal) are the bus as it is beside the signal's chain, on both doors" {
        val signal = chainOf(KatalystStageDsl.PinkNoise, KatalystStageDsl.Times(other = c(0.002)))
        val want = chainOf(
            KatalystStageDsl.Gain(gain = c(0.8)),
            KatalystStageDsl.Parallel(branches = listOf(KatalystDsl(emptyList()), signal)),
        )

        for (word in listOf("plus", "add")) {
            withClue("$word, script") {
                ks("Katalyst(k => k.gain(0.8).$word(Kat.pinknoise().mul(0.002)))") shouldBe want
            }
            withClue("$word, named, script") {
                ks("Katalyst(k => k.gain(0.8).$word(other = Kat.pinknoise().mul(0.002)))") shouldBe want
            }
        }

        withClue("plus, Kotlin") { Kat { it.gain(0.8.kat).plus(Kat.pinknoise().mul(0.002.kat)) } shouldBe want }
        withClue("add, Kotlin") { Kat { it.gain(0.8.kat).add(Kat.pinknoise().mul(0.002.kat)) } shouldBe want }
        withClue("the parallel it is, Kotlin") {
            Kat { it.gain(0.8.kat).parallel({ b -> b }, { _ -> Kat.pinknoise().mul(0.002.kat) }) } shouldBe want
        }
        withClue("the script variant from Kotlin") {
            KatalystBuilder().gain(0.8.kat).scriptPlus(Kat.pinknoise().mul(0.002.kat)).node shouldBe want
            KatalystBuilder().gain(0.8.kat).scriptAdd(Kat.pinknoise().mul(0.002.kat)).node shouldBe want
        }

        // A knob is still a knob: the arithmetic stage, not a parallel.
        ks("Katalyst(k => k.plus(0.25))") shouldBe chainOf(KatalystStageDsl.Plus(other = c(0.25)))
        ks("Katalyst(k => k.add(Kat.param(\"off\", 0.1)))") shouldBe
            chainOf(KatalystStageDsl.Plus(other = KatalystKnobDsl.Param("off", 0.1)))
    }

    "the doors refuse what a chain knob refuses, and plus refuses what is neither a knob nor a signal" {
        val ignitorParam = "an Ignitor param in a Katalyst chain; use Kat.param"

        listOf(
            """Kat.whitenoise(Ign.param("c", 0))""",
            """Kat.brownnoise(leak = Ign.param("l", 0.02))""",
            """Kat.dust(tail = Ign.slot.tail)""",
            """Kat.crackle(Ign.param("ch", 1.5))""",
        ).forEach { script ->
            withClue(script) { shouldThrow<KlangScriptTypeError> { ks(script) }.message shouldBe ignitorParam }
        }

        val notAKnob = "a Katalyst knob takes a number, a Kat.param or a Kat expression; got"

        listOf(
            "Kat.whitenoise(Ign.sine(1))",
            "Kat.dust(\"many\")",
        ).forEach { script ->
            withClue(script) {
                shouldThrow<KlangScriptTypeError> { ks(script) }.message shouldContain notAKnob
            }
        }

        // A signal where a knob is asked for: the knob doors say what a signal is and where it goes.
        val signalNotKnob =
            "a Katalyst knob takes a number, a Kat.param or a Kat expression; got a signal (a chain): add a signal with plus or superimpose"

        listOf(
            "Katalyst(k => k.mul(Kat.pinknoise()))",
            "Katalyst(k => k.gain(Kat.brownnoise()))",
            "Kat.whitenoise(Kat.dust())",
        ).forEach { script ->
            withClue(script) { shouldThrow<KlangScriptTypeError> { ks(script) }.message shouldBe signalNotKnob }
        }

        // An Ignitor door handed a chain's signal names what it got.
        withClue("Ign.sine().mul(Kat.pinknoise())") {
            shouldThrowAny { ks("Ign.sine(220).mul(Kat.pinknoise())") }.message shouldContain "got a signal (a chain)"
        }

        // plus's own refusal names both things it takes, and a finished chain by name: it is not a signal.
        val plusTakes = "Katalyst plus takes a number, a Kat.param, a Kat expression or a signal " +
            "(what Kat.pinknoise() and its siblings give, with the doors after them)"

        listOf(
            "Katalyst(k => k.plus(Ign.whitenoise()))" to "a sound",
            "Katalyst(k => k.add(\"hiss\"))" to "a string",
            "Katalyst(k => k.plus(Katalyst(b => b.gain(2))))" to "a finished chain (a Katalyst(...) value), which is not a signal",
        ).forEach { (script, got) ->
            withClue(script) {
                shouldThrow<KlangScriptTypeError> { ks(script) }.message shouldBe "$plusTakes; got $got"
            }
        }

        withClue("a script error on the script variant called from Kotlin too") {
            shouldThrow<KlangScriptTypeError> { KatalystBuilder().scriptPlus(IgnitorDsl.WhiteNoise()) }
        }
        withClue("minus takes no signal: it stays knob-only") {
            shouldThrow<KlangScriptTypeError> { ks("Katalyst(k => k.minus(Kat.pinknoise()))") }
        }
    }
})
