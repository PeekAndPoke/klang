/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_bridge

import io.peekandpoke.klang.audio_bridge.constants.BROWN_LEAK_DEFAULT
import io.peekandpoke.klang.audio_bridge.constants.CRACKLE_CHAOS_DEFAULT
import io.peekandpoke.klang.audio_bridge.constants.DUST_BIPOLAR_DEFAULT
import io.peekandpoke.klang.audio_bridge.constants.DUST_DENSITY_DEFAULT
import io.peekandpoke.klang.audio_bridge.constants.DUST_TAIL_DEFAULT
import io.peekandpoke.klang.audio_bridge.constants.LEVEL_ATTACK_SECONDS_DEFAULT
import io.peekandpoke.klang.audio_bridge.constants.LEVEL_RELEASE_SECONDS_DEFAULT
import io.peekandpoke.klang.audio_bridge.constants.NOISE_TILT_DEFAULT

/**
 * The typed Kotlin `Kat`: the KlangScript object `Kat` (`Katalyst`) word for word, for Kotlin
 * (KLANG-00314 (kotlin typed doors), Q46, rollout S5). Same function words, same parameter names, order and
 * defaults, the same builders and shapes; every value parameter is a [KatalystKnobDsl] (a number enters as `0.5.kat`).
 *
 * ```kotlin
 * Kat { it.reverb(wet = 0.2.kat, size = 4.kat).gain(1.2.kat) }   // script: Kat(k => k.reverb(0.2, 4).gain(1.2))
 * Kat.sine(0.7.kat) { it.phase(0.25.kat) }                         // script: Kat.sine(0.7, x => x.phase(0.25))
 * Kat.perlin(rate = 0.0031.kat, octaves = 8.kat)
 * ```
 *
 * The full text of each door lives once, in the KDoc of the KlangScript door (`KlangScriptKatalyst` and the script
 * knobs in `KatalystBuilders.kt`, module `klangscript-libs`); the builders themselves live here
 * ([KatalystBuilder] and the rest, `KatalystBuilders.kt`).
 */
object Kat {

    override fun toString(): String = "[Kat]"

    /** The Katalyst's open slots, the same objects as the script's `Kat.slot`. */
    val slot: KatalystDsl.Slots = KatalystDsl.Slots

    /**
     * Builds a chain: [configure] receives an empty [KatalystBuilder] and appends stages in written order. No lambda is
     * the empty chain. Script door: `Katalyst.build(configure)`.
     */
    fun build(configure: ((KatalystBuilder) -> KatalystBuilder)? = null): KatalystDsl =
        KatalystBuilder(KatalystDsl(emptyList())).configured(configure).node

    /** `Kat { ... }`, the call form of [build]. Script door: `Katalyst(configure)`. */
    operator fun invoke(configure: ((KatalystBuilder) -> KatalystBuilder)? = null): KatalystDsl = build(configure)

    /** The historical cylinder chain with every stage as a slot. Script door: `Katalyst.classic()`. */
    fun classic(): KatalystDsl = KatalystDsl.classic

    /** A named parameter slot with a default value. Script door: `Katalyst.param(name, default, description)`. */
    fun param(name: String, default: Double, description: String = ""): KatalystKnobDsl.Param =
        KatalystKnobDsl.Param(name = name, default = default, description = description)

    /**
     * Returns [f] as it is, a function from a chain builder to a chain builder, typed: a rig part as a value
     * (`Kat.fn { it.drive(0.3.kat).shape("tube") }`), the twin of `Ign.fn`. Script door: `Katalyst.fn(f)`.
     */
    fun fn(f: (KatalystBuilder) -> KatalystBuilder): (KatalystBuilder) -> KatalystBuilder = f

    // ── Modulators ───────────────────────────────────────────────────────────
    //
    // `freq` is required (a bus has no note to default to); `phase` and the square's `duty` are knobs on the builder.

    /** A sine modulator. Script door: `Katalyst.sine(freq, configure)`, knob `phase`. */
    fun sine(freq: KatalystKnobDsl, configure: ((KatalystSineBuilder) -> KatalystSineBuilder)? = null): KatalystKnobDsl.Sine =
        KatalystSineBuilder(KatalystKnobDsl.Sine(freq = freq)).configured(configure).node

    /** A rising sawtooth modulator. Script door: `Katalyst.saw(freq, configure)`, knob `phase`. */
    fun saw(freq: KatalystKnobDsl, configure: ((KatalystSawBuilder) -> KatalystSawBuilder)? = null): KatalystKnobDsl.Saw =
        KatalystSawBuilder(KatalystKnobDsl.Saw(freq = freq)).configured(configure).node

    /** A falling ramp modulator. Script door: `Katalyst.ramp(freq, configure)`, knob `phase`. */
    fun ramp(freq: KatalystKnobDsl, configure: ((KatalystRampBuilder) -> KatalystRampBuilder)? = null): KatalystKnobDsl.Ramp =
        KatalystRampBuilder(KatalystKnobDsl.Ramp(freq = freq)).configured(configure).node

    /** A triangle modulator. Script door: `Katalyst.tri(freq, configure)`, knob `phase`. */
    fun tri(freq: KatalystKnobDsl, configure: ((KatalystTriBuilder) -> KatalystTriBuilder)? = null): KatalystKnobDsl.Tri =
        KatalystTriBuilder(KatalystKnobDsl.Tri(freq = freq)).configured(configure).node

    /** A square modulator. Script door: `Katalyst.square(freq, configure)`, knobs `duty`, `phase`. */
    fun square(
        freq: KatalystKnobDsl,
        configure: ((KatalystSquareBuilder) -> KatalystSquareBuilder)? = null,
    ): KatalystKnobDsl.Square = KatalystSquareBuilder(KatalystKnobDsl.Square(freq = freq)).configured(configure).node

    /** A Perlin noise modulator. Script door: `Katalyst.perlin(rate, octaves, persistence)`. */
    fun perlin(
        rate: KatalystKnobDsl,
        octaves: KatalystKnobDsl = 1.0.kat,
        persistence: KatalystKnobDsl = 0.5.kat,
    ): KatalystKnobDsl.PerlinNoise = KatalystKnobDsl.PerlinNoise(rate = rate, octaves = octaves, persistence = persistence)

    /** A Berlin noise modulator. Script door: `Katalyst.berlin(rate, octaves, persistence)`. */
    fun berlin(
        rate: KatalystKnobDsl,
        octaves: KatalystKnobDsl = 1.0.kat,
        persistence: KatalystKnobDsl = 0.5.kat,
    ): KatalystKnobDsl.BerlinNoise = KatalystKnobDsl.BerlinNoise(rate = rate, octaves = octaves, persistence = persistence)

    // ── The loudness of the path (KLANG-00497) ───────────────────────────────────────────────────────────────────

    /**
     * The loudness of what enters the path this knob is written in, [KatalystKnobDsl.Level]: smoothed, rising with
     * [attack] and falling with [release] (seconds, 63 percent of a step). A noise that goes with the notes:
     * `k.superimpose({ Kat.whitenoise().mul(Kat.level().times(0.2.kat)) })`. Script door: `Katalyst.level(attack, release)`.
     */
    fun level(
        attack: KatalystKnobDsl = LEVEL_ATTACK_SECONDS_DEFAULT.kat,
        release: KatalystKnobDsl = LEVEL_RELEASE_SECONDS_DEFAULT.kat,
    ): KatalystKnobDsl.Level = KatalystKnobDsl.Level(attack = attack, release = release)

    // ── Sources: the Ignitor's audio noises, each a chain of its own (KLANG-00497) ─────────────────────────────────
    //
    // The Ignitor's words, parameters and order; each default is the value the Ignitor's slot stands for, a constant
    // here (a bus has no voice slot to read). Each returns a chain BUILDER whose one stage is the source, so the chain's
    // doors shape it and `k.superimpose(...)` or `k.plus(...)` adds it to a bus. Steady as written; one that goes with the
    // notes multiplies by [level]: `k.superimpose({ Kat.pinknoise().highpass(2000.kat).mul(Kat.level().times(0.5.kat)) })`.

    /** White noise as a chain, [KatalystStageDsl.WhiteNoise]. Script door: `Katalyst.whitenoise(color)`. */
    fun whitenoise(color: KatalystKnobDsl = NOISE_TILT_DEFAULT.kat): KatalystBuilder =
        KatalystBuilder().append(KatalystStageDsl.WhiteNoise(color = color))

    /** Pink noise as a chain, [KatalystStageDsl.PinkNoise]. Script door: `Katalyst.pinknoise()`. */
    fun pinknoise(): KatalystBuilder = KatalystBuilder().append(KatalystStageDsl.PinkNoise)

    /** Brown noise as a chain, [KatalystStageDsl.BrownNoise]. Script door: `Katalyst.brownnoise(leak)`. */
    fun brownnoise(leak: KatalystKnobDsl = BROWN_LEAK_DEFAULT.kat): KatalystBuilder =
        KatalystBuilder().append(KatalystStageDsl.BrownNoise(leak = leak))

    /** Dust as a chain, [KatalystStageDsl.Dust]. Script door: `Katalyst.dust(density, tail, bipolar)`. */
    fun dust(
        density: KatalystKnobDsl = DUST_DENSITY_DEFAULT.kat,
        tail: KatalystKnobDsl = DUST_TAIL_DEFAULT.kat,
        bipolar: KatalystKnobDsl = DUST_BIPOLAR_DEFAULT.kat,
    ): KatalystBuilder = KatalystBuilder().append(KatalystStageDsl.Dust(density = density, tail = tail, bipolar = bipolar))

    /** Crackle as a chain, [KatalystStageDsl.Crackle]. Script door: `Katalyst.crackle(chaos)`. */
    fun crackle(chaos: KatalystKnobDsl = CRACKLE_CHAOS_DEFAULT.kat): KatalystBuilder =
        KatalystBuilder().append(KatalystStageDsl.Crackle(chaos = chaos))
}
