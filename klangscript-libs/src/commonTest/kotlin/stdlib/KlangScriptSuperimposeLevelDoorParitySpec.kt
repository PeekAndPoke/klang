/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.script.stdlib

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.peekandpoke.klang.audio_bridge.IgnitorDsl
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystBuilder
import io.peekandpoke.klang.audio_bridge.KatalystDsl
import io.peekandpoke.klang.audio_bridge.KatalystKnobDsl
import io.peekandpoke.klang.audio_bridge.KatalystStageDsl
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.superimpose
import io.peekandpoke.klang.script.klangScript
import io.peekandpoke.klang.script.runtime.KlangScriptTypeError

/**
 * `superimpose(...)` on both hosts and both doors, and `Kat.level()` inside a chain (KLANG-00497, the maintainer's redesign of
 * 2026-11-29): `k.superimpose(a, b)` is exactly `k.parallel(dry => dry, a, b)`, a `Parallel` stage whose FIRST branch is
 * empty; `x.superimpose(a)` on a voice is `x.parallel(d => d, a)`. Each against the node WRITTEN OUT here, never through a
 * builder, so a door that dropped the dry branch or wired the wrong node cannot look right on both sides.
 */
class KlangScriptSuperimposeLevelDoorParitySpec : StringSpec({

    fun ks(code: String): Any? {
        val engine = klangScript()
        engine.execute("""import * from "stdlib"""")

        return engine.execute(code).value
    }

    fun c(value: Double): KatalystKnobDsl = KatalystKnobDsl.Constant(value)

    fun chainOf(vararg stages: KatalystStageDsl): KatalystDsl = KatalystDsl(stages.toList())

    val empty = KatalystDsl(emptyList())

    "k.superimpose(a, b) is a Parallel whose first branch is empty, then a and b, on both doors" {
        val written = chainOf(
            KatalystStageDsl.Gain(gain = c(0.8)),
            KatalystStageDsl.Parallel(
                branches = listOf(
                    empty,
                    chainOf(KatalystStageDsl.Gain(gain = c(0.5))),
                    chainOf(KatalystStageDsl.PinkNoise, KatalystStageDsl.Times(other = c(0.1))),
                ),
            ),
        )

        ks("Katalyst(k => k.gain(0.8).superimpose(b => b.gain(0.5), b => Kat.pinknoise().mul(0.1)))") shouldBe written
        KatalystBuilder().gain(0.8.kat).superimpose({ it.gain(0.5.kat) }, { Kat.pinknoise().mul(0.1.kat) }).node shouldBe written
        withClue("the same as the parallel written out with a dry branch") {
            ks("Katalyst(k => k.gain(0.8).parallel(d => d, b => b.gain(0.5), b => Kat.pinknoise().mul(0.1)))") shouldBe written
        }
    }

    "one branch is still a Parallel (the dry and the branch); no branch is the chain as it is" {
        val one = chainOf(
            KatalystStageDsl.Parallel(branches = listOf(empty, chainOf(KatalystStageDsl.WhiteNoise(color = c(0.0))))),
        )

        ks("Katalyst(k => k.superimpose(b => Kat.whitenoise()))") shouldBe one
        KatalystBuilder().superimpose({ Kat.whitenoise() }).node shouldBe one
        ks("Katalyst(k => k.gain(0.5).superimpose())") shouldBe chainOf(KatalystStageDsl.Gain(gain = c(0.5)))
        KatalystBuilder().gain(0.5.kat).superimpose().node shouldBe chainOf(KatalystStageDsl.Gain(gain = c(0.5)))
    }

    "a level in a superimpose's branch: Kat.level() and Katalyst.level() are the same node, with times off their defaults" {
        val written = chainOf(
            KatalystStageDsl.Parallel(
                branches = listOf(
                    empty,
                    chainOf(
                        KatalystStageDsl.WhiteNoise(color = c(0.0)),
                        KatalystStageDsl.Times(
                            other = KatalystKnobDsl.Times(left = KatalystKnobDsl.Level(attack = c(0.01), release = c(0.5)), right = c(0.1)),
                        ),
                    ),
                ),
            ),
        )

        ks("Katalyst(k => k.superimpose(b => Kat.whitenoise().mul(Kat.level(0.01, 0.5).mul(0.1))))") shouldBe written
        ks("Katalyst(k => k.superimpose(b => Kat.whitenoise().mul(Katalyst.level(0.01, 0.5).mul(0.1))))") shouldBe written
    }

    "the refusals: superimpose refuses each bad branch as parallel does, its own door named where parallel names its" {
        listOf("5", "b => 3", "null", "b => null").forEach { branch ->
            val asSuperimpose = shouldThrow<KlangScriptTypeError> { ks("Katalyst(k => k.superimpose($branch))") }.message
            val asParallel = shouldThrow<KlangScriptTypeError> { ks("Katalyst(k => k.parallel($branch))") }.message

            // The same text, the door's name and its example aside (each door shows a branch of its own kind).
            fun plain(message: String?): String? = message?.replace(Regex("`[^`]*`"), "`example`")

            withClue("superimpose($branch): $asSuperimpose") {
                plain(asSuperimpose) shouldBe plain(asParallel?.replace("Katalyst parallel", "Katalyst superimpose"))
            }
        }

        withClue("a branch that returns no builder is named by the door") {
            shouldThrow<KlangScriptTypeError> { ks("Katalyst(k => k.superimpose(b => 3))") }.message shouldContain "Katalyst superimpose"
        }

        withClue("a voice's superimpose the same, naming its own door") {
            shouldThrow<KlangScriptTypeError> { ks("Ignitor.saw().superimpose(x => 3)") }.message shouldContain "Ignitor superimpose"
        }
    }

    "the voice's superimpose is its parallel with the signal itself first, on both doors" {
        val saw = ks("Ignitor.saw()") as IgnitorDsl
        val written = IgnitorDsl.Parallel(branches = listOf(saw, IgnitorDsl.Times(left = saw, right = IgnitorDsl.Constant(0.3))))

        ks("Ignitor.saw().superimpose(x => x.mul(0.3))") shouldBe written
        saw.superimpose({ IgnitorDsl.Times(left = it, right = IgnitorDsl.Constant(0.3)) }) shouldBe written
        ks("Ignitor.saw().superimpose()") shouldBe saw
    }
})
