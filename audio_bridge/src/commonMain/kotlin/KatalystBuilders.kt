/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_bridge

import io.peekandpoke.klang.audio_bridge.constants.AUTHORED_LIMITER_ATTACK_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.AUTHORED_LIMITER_LOOKAHEAD_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.BODY_WET
import io.peekandpoke.klang.audio_bridge.constants.COMPRESSOR_ATTACK_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.COMPRESSOR_KNEE_DB
import io.peekandpoke.klang.audio_bridge.constants.COMPRESSOR_LOOKAHEAD_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.COMPRESSOR_RATIO
import io.peekandpoke.klang.audio_bridge.constants.COMPRESSOR_RELEASE_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.COMPRESSOR_THRESHOLD_DB
import io.peekandpoke.klang.audio_bridge.constants.DELAY_FEEDBACK
import io.peekandpoke.klang.audio_bridge.constants.DELAY_TIME_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.DELAY_WET
import io.peekandpoke.klang.audio_bridge.constants.DISTORT_AMOUNT
import io.peekandpoke.klang.audio_bridge.constants.DUCK_DEPTH
import io.peekandpoke.klang.audio_bridge.constants.DUCK_RELEASE_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.FILTER_PASSES
import io.peekandpoke.klang.audio_bridge.constants.FILTER_Q
import io.peekandpoke.klang.audio_bridge.constants.LIMITER_KNEE_DB
import io.peekandpoke.klang.audio_bridge.constants.LIMITER_RATIO
import io.peekandpoke.klang.audio_bridge.constants.LIMITER_RELEASE_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.LIMITER_THRESHOLD_DB
import io.peekandpoke.klang.audio_bridge.constants.PHASER_CENTER_HZ
import io.peekandpoke.klang.audio_bridge.constants.PHASER_RATE_HZ
import io.peekandpoke.klang.audio_bridge.constants.PHASER_SWEEP_HZ
import io.peekandpoke.klang.audio_bridge.constants.PHASER_WET
import io.peekandpoke.klang.audio_bridge.constants.REVERB_SIZE
import io.peekandpoke.klang.audio_bridge.constants.REVERB_WET
import io.peekandpoke.klang.audio_bridge.constants.SLOT_UNSET
import io.peekandpoke.klang.audio_bridge.constants.VOWEL_WET

/*
 * The Katalyst's builders, ONE set for both doors (KLANG-00314 (kotlin typed doors), rollout S5): the chain's
 * [KatalystBuilder], its stage builders and the modulators' builders, with TYPED member knobs (every value a
 * [KatalystKnobDsl], a number through `.kat`). The KlangScript door (`klangscript-libs`, `KatalystBuilders.kt` there)
 * adds `internal`, renamed `@KlangScript.Function` variants (`scriptReverb`, the script word in `name = "reverb"`) that
 * convert their `Any` arguments (`toKatalystKnob`) and call these members; the user-facing text of each knob lives on
 * that variant (KSP reads KDoc only from its own module), a member carries a one-line pointer.
 *
 *     Kat { it.eq { e -> e.band(freq = 300.kat, q = 0.8.kat, db = 2.kat) }.reverb(wet = 0.15.kat, size = 3.kat) }   // Kotlin
 *     Kat(k => k.eq(e => e.band(freq = 300, q = 0.8, db = 2.0)).reverb(0.15, 3))                                   // KlangScript
 *
 * Every stage parameter is non-null with the bare stage's default SYMBOL (the constants in
 * `constants/BusEffectDefaults.kt`, the same ones the [KatalystStageDsl] data classes read), so an omitted argument is
 * exactly what the bare stage carries; the script door substitutes the same symbol for its `null`. The one nullable
 * parameter is the reverb's `lowpass`, whose bare-stage value IS `null` (the engine's sample-rate relation, no wire
 * constant), not a stand-in for a default.
 */

// ── The chain ────────────────────────────────────────────────────────────────

/**
 * Builder for a [KatalystDsl] chain, handed to the `configure` lambda of `Kat.build(...)` / `Kat(...)`. Every stage
 * knob APPENDS one stage, in written order (the order IS the chain), and returns a new builder. The text of each
 * knob is on its script variant (`klangscript-libs`, `KatalystBuilders.kt`).
 */
data class KatalystBuilder(val node: KatalystDsl = KatalystDsl(emptyList())) {

    /** Appends [stage] as it is: the one primitive every stage knob ends in. */
    fun append(stage: KatalystStageDsl): KatalystBuilder = copy(node = KatalystDsl(node.stages + stage))

    /**
     * Appends the classic block ([KatalystDsl.classic]), AT MOST ONCE per builder: a builder that already holds the
     * block as a contiguous run is returned unchanged. The script knob `classic` has the reason.
     */
    fun classic(): KatalystBuilder {
        if (node.stages.containsInOrder(KatalystDsl.classic.stages)) {
            return this
        }

        return copy(node = KatalystDsl(node.stages + KatalystDsl.classic.stages))
    }

    /** Appends a resonant body; [material] is a [BodyMaterials] index or a slot carrying one (script knob `body`). */
    fun body(
        wet: KatalystKnobDsl = BODY_WET.kat,
        material: KatalystKnobDsl = SLOT_UNSET.kat,
        configure: ((KatalystBodyBuilder) -> KatalystBodyBuilder)? = null,
    ): KatalystBuilder = append(
        KatalystBodyBuilder(KatalystStageDsl.Body(material = material, wet = wet)).configured(configure).node,
    )

    /** [body] with the material by NAME, through [BodyMaterials.indexOf], the script knob's lookup (unknown = `none`). */
    fun body(
        wet: KatalystKnobDsl = BODY_WET.kat,
        material: String,
        configure: ((KatalystBodyBuilder) -> KatalystBodyBuilder)? = null,
    ): KatalystBuilder = body(wet = wet, material = BodyMaterials.indexOf(material).kat, configure = configure)

    /** Appends a formant bank; [vowel] is a [VowelBands] index or a slot carrying one (script knob `vowel`). */
    fun vowel(
        wet: KatalystKnobDsl = VOWEL_WET.kat,
        vowel: KatalystKnobDsl = SLOT_UNSET.kat,
        configure: ((KatalystVowelBuilder) -> KatalystVowelBuilder)? = null,
    ): KatalystBuilder = append(
        KatalystVowelBuilder(KatalystStageDsl.Vowel(vowel = vowel, wet = wet)).configured(configure).node,
    )

    /** [vowel] by NAME (`"a"`, `"soprano:o"`), through [VowelBands.indexOf], the script knob's lookup (unknown = `none`). */
    fun vowel(
        wet: KatalystKnobDsl = VOWEL_WET.kat,
        vowel: String,
        configure: ((KatalystVowelBuilder) -> KatalystVowelBuilder)? = null,
    ): KatalystBuilder = vowel(wet = wet, vowel = VowelBands.indexOf(vowel).kat, configure = configure)

    /** Appends a cylinder delay (script knob `delay`). */
    fun delay(
        wet: KatalystKnobDsl = DELAY_WET.kat,
        time: KatalystKnobDsl = DELAY_TIME_SECONDS.kat,
        feedback: KatalystKnobDsl = DELAY_FEEDBACK.kat,
        configure: ((KatalystDelayBuilder) -> KatalystDelayBuilder)? = null,
    ): KatalystBuilder = append(
        KatalystDelayBuilder(KatalystStageDsl.Delay(wet = wet, time = time, feedback = feedback)).configured(configure).node,
    )

    /**
     * Appends a cylinder reverb (script knob `reverb`). [lowpass] `null` is the bare stage's own value, the engine's
     * fixed damping (no wire constant, see [KatalystStageDsl.Reverb]).
     */
    fun reverb(
        wet: KatalystKnobDsl = REVERB_WET.kat,
        size: KatalystKnobDsl = REVERB_SIZE.kat,
        lowpass: KatalystKnobDsl? = null,
    ): KatalystBuilder = append(KatalystStageDsl.Reverb(wet = wet, size = size, lowpass = lowpass))

    /** Appends a cylinder phaser; a bare one is silent (wet 0) (script knob `phaser`). */
    fun phaser(
        wet: KatalystKnobDsl = PHASER_WET.kat,
        rate: KatalystKnobDsl = PHASER_RATE_HZ.kat,
        center: KatalystKnobDsl = PHASER_CENTER_HZ.kat,
        sweep: KatalystKnobDsl = PHASER_SWEEP_HZ.kat,
        configure: ((KatalystPhaserBuilder) -> KatalystPhaserBuilder)? = null,
    ): KatalystBuilder = append(
        KatalystPhaserBuilder(
            KatalystStageDsl.Phaser(rate = rate, wet = wet, center = center, sweep = sweep),
        ).configured(configure).node,
    )

    /** Appends the cylinder compressor; [lookahead] is a plain number fixed with the chain (script knob `compressor`). */
    fun compressor(
        threshold: KatalystKnobDsl = COMPRESSOR_THRESHOLD_DB.kat,
        ratio: KatalystKnobDsl = COMPRESSOR_RATIO.kat,
        knee: KatalystKnobDsl = COMPRESSOR_KNEE_DB.kat,
        attack: KatalystKnobDsl = COMPRESSOR_ATTACK_SECONDS.kat,
        release: KatalystKnobDsl = COMPRESSOR_RELEASE_SECONDS.kat,
        lookahead: Double = COMPRESSOR_LOOKAHEAD_SECONDS,
    ): KatalystBuilder = append(
        KatalystStageDsl.Compressor(
            threshold = threshold,
            ratio = ratio,
            knee = knee,
            attack = attack,
            release = release,
            lookahead = lookahead,
        ),
    )

    /**
     * Appends a limiter: a [KatalystStageDsl.Compressor] with the limiter numbers as its defaults (the preset lives
     * HERE, once, for both doors; `constants/MasterLimiterDefaults.kt`). The stage does not know it was a limiter
     * (script knob `limiter`).
     *
     * Without a [lookahead] (the default, 0) it is not a brick wall: the reduction rises over the [attack] (1 ms by
     * default), so the first milliseconds of an onset pass over the threshold. A lookahead closes the gain before the
     * onset arrives, and makes the cylinder or the playback late by that much, uncompensated.
     */
    fun limiter(
        threshold: KatalystKnobDsl = LIMITER_THRESHOLD_DB.kat,
        ratio: KatalystKnobDsl = LIMITER_RATIO.kat,
        knee: KatalystKnobDsl = LIMITER_KNEE_DB.kat,
        attack: KatalystKnobDsl = AUTHORED_LIMITER_ATTACK_SECONDS.kat,
        release: KatalystKnobDsl = LIMITER_RELEASE_SECONDS.kat,
        lookahead: Double = AUTHORED_LIMITER_LOOKAHEAD_SECONDS,
    ): KatalystBuilder = compressor(
        threshold = threshold,
        ratio = ratio,
        knee = knee,
        attack = attack,
        release = release,
        lookahead = lookahead,
    )

    /**
     * Appends a distortion of the bus mix; [shape] is a NAME through [DistortionShapes.indexOf], the script knob's
     * lookup (unknown = `soft`), a plain value fixed with the chain, the form the script offers (script knob
     * `distort`).
     */
    fun distort(
        amount: KatalystKnobDsl = DISTORT_AMOUNT.kat,
        shape: String = DistortionShapes.names[DistortionShapes.SOFT_INDEX],
    ): KatalystBuilder = append(
        KatalystStageDsl.Distort(amount = amount, shape = DistortionShapes.indexOf(shape).toInt()),
    )

    /** Appends a sidechain duck; an omitted [cylinder] is the "never set" marker, no ducking (script knob `duck`). */
    fun duck(
        cylinder: KatalystKnobDsl = SLOT_UNSET.kat,
        depth: KatalystKnobDsl = DUCK_DEPTH.kat,
        release: KatalystKnobDsl = DUCK_RELEASE_SECONDS.kat,
    ): KatalystBuilder = append(KatalystStageDsl.Duck(cylinder = cylinder, depth = depth, release = release))

    /**
     * Appends the mix equalizer, its sections from a [KatalystEqBuilder] (a section refuses a Kat expression at build
     * time, Q49) (script knob `eq`).
     */
    fun eq(configure: ((KatalystEqBuilder) -> KatalystEqBuilder)? = null): KatalystBuilder =
        append(KatalystStageDsl.Eq(sections = KatalystEqBuilder().configured(configure).sections))

    // ── The voice's filters and its shaper, at the bus position (KLANG-00467, cylinder amp step 1) ───────────────────
    //
    // The Ignitor's words and argument order, so a voice chain ports word for word. Each filter door appends ONE `eq`
    // stage holding that filter's sections, the sections the voice's optimizer fuses a plain filter into (decision D1
    // of KLANG-00466): no new filter stage. A section knob takes a number or a `Kat.param` (Q49); `passes` is a plain
    // number fixed with the chain (D2), and a slot `q` with more than one pass is refused (D3). No `analog`,
    // `humanize`, `env` or `adsr`: they belong to a note (D4).

    /**
     * Appends a lowpass of the bus mix: one [KatalystStageDsl.Eq] stage holding the voice's lowpass sections, a
     * `passes` cascade on the voice's q ladder ([filterSections]). A Kat expression, and a slot [q] with more than one
     * pass, are an [IllegalArgumentException] (script knob `lowpass`).
     */
    fun lowpass(
        freq: KatalystKnobDsl,
        q: KatalystKnobDsl = FILTER_Q.kat,
        configure: ((KatalystFilterBuilder) -> KatalystFilterBuilder)? = null,
    ): KatalystBuilder = append(
        KatalystStageDsl.Eq(
            sections = filterSections(
                door = "lowpass",
                freq = freq,
                q = q,
                passes = KatalystFilterBuilder().configured(configure).passes,
            ) { f, stageQ -> IgnitorDsl.EqSection.Lowpass(freq = f, q = stageQ) },
        ),
    )

    /** [lowpass]'s twin: a highpass of the bus mix, the voice's highpass sections (script knob `highpass`). */
    fun highpass(
        freq: KatalystKnobDsl,
        q: KatalystKnobDsl = FILTER_Q.kat,
        configure: ((KatalystFilterBuilder) -> KatalystFilterBuilder)? = null,
    ): KatalystBuilder = append(
        KatalystStageDsl.Eq(
            sections = filterSections(
                door = "highpass",
                freq = freq,
                q = q,
                passes = KatalystFilterBuilder().configured(configure).passes,
            ) { f, stageQ -> IgnitorDsl.EqSection.Highpass(freq = f, q = stageQ) },
        ),
    )

    /** Appends a bandpass of the bus mix: one `eq` stage holding the voice's bandpass section (script knob `bandpass`). */
    fun bandpass(freq: KatalystKnobDsl, q: KatalystKnobDsl = FILTER_Q.kat): KatalystBuilder = append(
        KatalystStageDsl.Eq(
            sections = filterSections(door = "bandpass", freq = freq, q = q, passes = FILTER_PASSES) { f, stageQ ->
                IgnitorDsl.EqSection.Bandpass(freq = f, q = stageQ)
            },
        ),
    )

    /** Appends a notch of the bus mix: one `eq` stage holding the voice's notch section (script knob `notch`). */
    fun notch(freq: KatalystKnobDsl, q: KatalystKnobDsl = FILTER_Q.kat): KatalystBuilder = append(
        KatalystStageDsl.Eq(
            sections = filterSections(door = "notch", freq = freq, q = q, passes = FILTER_PASSES) { f, stageQ ->
                IgnitorDsl.EqSection.Notch(freq = f, q = stageQ)
            },
        ),
    )

    /**
     * Appends the waveshaper alone, the curve at unity drive ([KatalystStageDsl.Shape]); [shape] is a NAME through
     * [DistortionShapes.indexOf], the script knob's lookup (unknown = `soft`), fixed with the chain (script knob
     * `shape`).
     */
    fun shape(shape: String = DistortionShapes.names[DistortionShapes.SOFT_INDEX]): KatalystBuilder =
        append(KatalystStageDsl.Shape(shape = DistortionShapes.indexOf(shape).toInt()))

    /**
     * Appends the bit crusher at the bit depth [bits] ([KatalystStageDsl.Crush], the voice's `crush` law; below 1 bit
     * and not finite the bus passes, from 1024 bits on it is silence), a number, a `Kat.param` or a Kat expression,
     * read once per block. Required, as on the voice (script knob `crush`).
     */
    fun crush(bits: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Crush(bits = bits))

    /**
     * Appends the sample-rate reducer, each taken sample held for [factor] sample periods ([KatalystStageDsl.Coarse],
     * the voice's `coarse` law; outside a region at 1 or less nothing is held; inside one the periods are the base
     * rate's, so `coarse(1)` holds one base period and `coarse(0.5)` half of one; at or below 0 the bus passes and the
     * hold starts afresh), a number, a `Kat.param` or a Kat expression, read once per block. Required, as on the voice
     * (script knob `coarse`).
     */
    fun coarse(factor: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Coarse(factor = factor))

    /**
     * Appends gain without a curve, by the voice's drive law ([driveGain], `10^(amount * 1.2)`): a [times] stage. A
     * number is folded here, at or below 0 or not finite to exactly 1.0, unity, as the voice's `drive` passes its
     * input through there; any other knob multiplies by [driveGainKnob], the same law read while the chain runs
     * (script knob `drive`). Its edges differ from the voice's, as [driveGainKnob] says: a gain too large to be finite
     * is unity through a number and the safe ceiling through a knob, and a non-finite value written over a finite
     * default is unity, where a voice falls back to its default.
     */
    fun drive(amount: KatalystKnobDsl): KatalystBuilder {
        if (amount is KatalystKnobDsl.Constant) {
            val value = amount.value
            // NaN-guard on a value the author can write: a non-finite amount is unset, and the voice's drive passes
            // its input through for it, as for an amount at or below 0 (`audio/ref/off-values.md`, the `drive` row).
            val gain = if (value > 0.0 && value.isFinite()) driveGain(value) else 1.0

            return times(gain.kat)
        }

        return times(driveGainKnob(amount))
    }

    /** Appends make-up gain, the group fader; unity is the stage's identity, not a tuned constant (script knob `gain`). */
    fun gain(gain: KatalystKnobDsl = 1.0.kat): KatalystBuilder = append(KatalystStageDsl.Gain(gain = gain))

    // ── Arithmetic: the Ignitor's operators on the bus ───────────────────────────────────────────────────────────
    //
    // One typed function per word (as the Ignitor's arithmetic since rollout S4), and the script's aliases (`add`,
    // `sub`, `mul`, `negate`, `power`) as one-line typed delegates to their main word, so a script ports word for word.
    // Plain functions, no operators: `k + x` would read as arithmetic on the builder.

    /** Appends a [KatalystStageDsl.Plus] stage (script knob `plus`, alias `add`). */
    fun plus(other: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Plus(other = other))

    /**
     * Adds a SIGNAL to the bus, `parallel({ it }, { other })` (KLANG-00497): the bus as it is plus the bus run through
     * [other]. A chain headed by a source (`Kat.pinknoise()` and the stages that shape it) ignores the bus it is given,
     * so that is the bus plus the noise; any other chain is the bus plus the bus through it (a `gain(0.5)` adds half the
     * bus again). The twin of the voice's `x.plus(signal)`; the script's `plus` takes a knob or a signal on one door
     * (script knob `plus`, alias `add`).
     */
    fun plus(other: KatalystBuilder): KatalystBuilder = parallel({ it }, { other })

    /** Appends a [KatalystStageDsl.Minus] stage (script knob `minus`, alias `sub`). */
    fun minus(other: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Minus(other = other))

    /** Appends a [KatalystStageDsl.Times] stage (script knob `times`, alias `mul`). */
    fun times(other: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Times(other = other))

    /** Appends a [KatalystStageDsl.Div] stage (script knob `div`). */
    fun div(other: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Div(other = other))

    /** Flips the polarity: a [times] by -1 (script knob `neg`, alias `negate`). */
    fun neg(): KatalystBuilder = times((-1.0).kat)

    /** Alias for [plus], the script's `add`. */
    fun add(other: KatalystKnobDsl): KatalystBuilder = plus(other)

    /** Alias for [plus] with a signal, the script's `add`. */
    fun add(other: KatalystBuilder): KatalystBuilder = plus(other)

    /** Alias for [minus], the script's `sub`. */
    fun sub(other: KatalystKnobDsl): KatalystBuilder = minus(other)

    /** Alias for [times], the script's `mul`. */
    fun mul(other: KatalystKnobDsl): KatalystBuilder = times(other)

    /** Alias for [neg], the script's `negate`. */
    fun negate(): KatalystBuilder = neg()

    /** Alias for [pow], the script's `power`. */
    fun power(exp: KatalystKnobDsl): KatalystBuilder = pow(exp)

    /** Appends the [KatalystStageDsl.Abs] stage (script knob `abs`). */
    fun abs(): KatalystBuilder = append(KatalystStageDsl.Abs)

    /** Appends a [KatalystStageDsl.Pow] stage (script knob `pow`, alias `power`). */
    fun pow(exp: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Pow(exp = exp))

    /**
     * The bus, but at least [other]: a floor is the per-sample MAXIMUM, so this builds [KatalystStageDsl.Max]. Do not
     * "correct" the crossing (guardrail, `CLAUDE.md`) (script knob `min`).
     */
    fun min(other: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Max(other = other))

    /**
     * The bus, but at most [other]: a cap is the per-sample MINIMUM, so this builds [KatalystStageDsl.Min]. Do not
     * "correct" the crossing (guardrail, `CLAUDE.md`) (script knob `max`).
     */
    fun max(other: KatalystKnobDsl): KatalystBuilder = append(KatalystStageDsl.Min(other = other))

    // ── Composition: groups of stages as values (rollout S6) ──────────────────────────────────────────────────────
    //
    // The script variants (`scriptSerial`, `scriptParallel`, `scriptBlend`, `scriptBands`) wrap every stage, branch and
    // band processor in the script's check (`runStage`) before handing it here, so these members only invoke them.

    /** Runs the chain through [stages] in series, first to last: `serial(a, b)` is `b(a(this))` (script knob `serial`). */
    fun serial(vararg stages: (KatalystBuilder) -> KatalystBuilder): KatalystBuilder =
        stages.fold(this) { builder, stage -> stage(builder) }

    /**
     * Runs the bus through [branches] side by side and sums them, each branch given an EMPTY builder; no branch is the
     * chain as it is, one branch its stages in place (script knob `parallel`).
     */
    fun parallel(vararg branches: (KatalystBuilder) -> KatalystBuilder): KatalystBuilder {
        val built = branches.map { branch -> branch(KatalystBuilder()).node }

        return when (built.size) {
            0 -> this
            1 -> copy(node = KatalystDsl(node.stages + built[0].stages))
            else -> append(KatalystStageDsl.Parallel(branches = built))
        }
    }

    /**
     * The bus as it is, with what each of [transforms] makes of it summed on top: exactly `parallel({ it }, *transforms)`,
     * a [KatalystStageDsl.Parallel] whose first branch is empty (KLANG-00497, the maintainer 2026-11-29). The same idea
     * as sprudel's `superimpose` (the pattern as it is plus what each transform makes of it); not sprudel's `layer`,
     * which gives the copies without the original. No node of its own, nothing on the wire; a plain sum, the dry at full
     * level (a dry/wet mix is [blend]'s). With no transform it is the chain as it is. A noise that goes with the notes:
     * `superimpose({ Kat.whitenoise().mul(Kat.level().times(0.2.kat)) })` (script knob `superimpose`).
     */
    fun superimpose(vararg transforms: (KatalystBuilder) -> KatalystBuilder): KatalystBuilder = parallel({ it }, *transforms)

    /**
     * A dry/wet blend, the linear law: the bus times `1 - wet` beside [branch]'s stages (from an empty builder) times
     * [wet]. A plain number, as the script takes it (recorded asymmetry with the Ignitor's, which takes a slot or a
     * signal); one that is not finite reads as 0, the dry bus (script knob `blend`).
     */
    fun blend(wet: Double, branch: (KatalystBuilder) -> KatalystBuilder): KatalystBuilder {
        // NaN-guard on a value the author can write: an unset blend is no blend. The one guard, for both doors.
        val share = if (wet.isFinite()) wet else 0.0
        val processed = branch(KatalystBuilder())

        return append(
            KatalystStageDsl.Parallel(
                branches = listOf(
                    KatalystDsl.of(KatalystStageDsl.Gain(gain = (1.0 - share).kat)),
                    processed.gain(share.kat).node,
                ),
            ),
        )
    }

    /**
     * Splits the bus into frequency bands from this position, the bands from a [KatalystBandsBuilder] (`band`, `cut`),
     * the Linkwitz-Riley crossover in `BandsBuilders.kt`; no [configure], or no `cut`, is the one band, its stages in
     * place (script knob `bands`). A `Kat.level()` written directly on a band's ONE processor hears the unsplit bus;
     * with two processors, or inside a `superimpose` within the band, it hears the band (KLANG-00497).
     */
    fun bands(configure: ((KatalystBandsBuilder) -> KatalystBandsBuilder)? = null): KatalystBuilder =
        copy(node = KatalystDsl(node.stages + KatalystBandsBuilder().configured(configure).split()))

    /**
     * Runs [body]'s stages in an oversampling REGION at the incoming rate times [factor] (1x to 2x, 4x to 8x), the bus
     * converted up once where it enters and down once at the end: `k.oversampleBy(4) { it.distort(0.5.kat).eq(...) }`.
     * The body is given an EMPTY builder, the bus at this position, as a `parallel` branch is. [factor] is fixed with
     * the chain, rounded down to a power of two, 1 or less is no region, and the rate stops at 16x
     * ([KatalystStageDsl.OversampleBy]; script knob `oversampleBy`). Twin: [oversampleAtLeast].
     */
    fun oversampleBy(factor: Int, body: (KatalystBuilder) -> KatalystBuilder): KatalystBuilder =
        append(KatalystStageDsl.OversampleBy(factor = factor, body = body(KatalystBuilder()).node))

    /**
     * Runs [body]'s stages in an oversampling REGION at [factor] times the base rate AT LEAST: only the missing 2x
     * steps are taken, and at or above the floor nothing is converted ([KatalystStageDsl.OversampleAtLeast]; script
     * knob `oversampleAtLeast`). At the head of a chain it sets the cylinder's rate. [factor] and [body] as in
     * [oversampleBy], the twin.
     */
    fun oversampleAtLeast(factor: Int, body: (KatalystBuilder) -> KatalystBuilder): KatalystBuilder =
        append(KatalystStageDsl.OversampleAtLeast(factor = factor, body = body(KatalystBuilder()).node))
}

/**
 * True when [other] appears in this list as a contiguous run, which is what "the classic block is already in this
 * builder" means. Content equality, not identity: a chain hand-built from the same stages is the same chain
 * everywhere else in the Katalyst, so it must be here too.
 *
 * A plain double loop over two short lists, run once per `classic()` call at construction time and never on an audio
 * path.
 */
private fun List<KatalystStageDsl>.containsInOrder(other: List<KatalystStageDsl>): Boolean {
    if (other.isEmpty() || other.size > size) {
        return false
    }

    for (start in 0..(size - other.size)) {
        var matches = true

        for (i in other.indices) {
            if (this[start + i] != other[i]) {
                matches = false
                break
            }
        }

        if (matches) {
            return true
        }
    }

    return false
}

/**
 * The sections of one chain filter door: [passes] sections of one kind (built by [section]) at [freq], each with its
 * q on the voice's Butterworth ladder ([passesLadderRel], the function the voice's optimizer expands a cascade with),
 * so a chain filter is the voice's fused filter section for section. One pass is one section with [q] as given; the
 * middle stage of an odd cascade has a ladder factor of exactly 1.0 and keeps [q] itself, as the optimizer passes it
 * through there.
 *
 * [freq] and [q] go through [toEqSectionKnob] (a number or a `Kat.param`; a Kat expression is refused, Q49). A slot
 * [q] with more than one pass is refused too (decision D3 of KLANG-00466): every stage of a cascade has its own q, and
 * a section holds a number or a slot, never a slot times a factor. [passes] is rounded and coerced by [coercePasses]
 * (1 to 16, not finite is one pass).
 */
private fun filterSections(
    door: String,
    freq: KatalystKnobDsl,
    q: KatalystKnobDsl,
    passes: Double,
    section: (freq: IgnitorDsl, q: IgnitorDsl) -> IgnitorDsl.EqSection,
): List<IgnitorDsl.EqSection> {
    val sectionFreq = freq.toEqSectionKnob(knob = door, param = "freq")
    val sectionQ = q.toEqSectionKnob(knob = door, param = "q")
    val n = coercePasses(passes)

    if (n == 1) {
        return listOf(section(sectionFreq, sectionQ))
    }

    if (sectionQ !is IgnitorDsl.Constant) {
        throw IllegalArgumentException(
            "Katalyst eq $door(q = ...) with more than one pass takes a number; got a Kat.param",
        )
    }

    return List(n) { k ->
        val rel = passesLadderRel(k = k, n = n)
        val stageQ = if (rel == 1.0) sectionQ else IgnitorDsl.Constant(sectionQ.value * rel)

        section(sectionFreq, stageQ)
    }
}

// ── The stage builders ───────────────────────────────────────────────────────

/**
 * Builder for `k.lowpass(freq, q, configure)` and `k.highpass(freq, q, configure)` on a chain. Knob: `passes`, a plain
 * number fixed with the chain (the voice's is a slot knob read per note; decision D2 of KLANG-00466). `bandpass` and
 * `notch` have no knob on a chain, so they have no builder.
 */
data class KatalystFilterBuilder(val passes: Double = FILTER_PASSES) {

    /**
     * Cascade count, rounded and coerced to 1..16 when the chain is built; the text is on the script knob `passes`
     * (`scriptPasses` in `klangscript-libs`).
     */
    fun passes(n: Double): KatalystFilterBuilder = copy(passes = n)
}

/** Builder for a [KatalystStageDsl.Body] stage. Knob: `floor`. */
data class KatalystBodyBuilder(val node: KatalystStageDsl.Body) {

    /** Minimum dry share kept in the mix; the text is on the script knob `floor` (`scriptFloor` in `klangscript-libs`). */
    fun floor(floor: KatalystKnobDsl): KatalystBodyBuilder = copy(node = node.copy(floor = floor))
}

/** Builder for a [KatalystStageDsl.Vowel] stage. Knob: `floor`. */
data class KatalystVowelBuilder(val node: KatalystStageDsl.Vowel) {

    /** Minimum dry share kept between the formants; the text is on the script knob `floor` (`scriptFloor` in `klangscript-libs`). */
    fun floor(floor: KatalystKnobDsl): KatalystVowelBuilder = copy(node = node.copy(floor = floor))
}

/** Builder for a [KatalystStageDsl.Delay] stage. Knob: `cap`. */
data class KatalystDelayBuilder(val node: KatalystStageDsl.Delay) {

    /** Level the recirculating signal saturates toward; the text is on the script knob `cap` (`scriptCap` in `klangscript-libs`). */
    fun cap(cap: KatalystKnobDsl): KatalystDelayBuilder = copy(node = node.copy(cap = cap))
}

/** Builder for a [KatalystStageDsl.Phaser] stage. Knob: `floor`. */
data class KatalystPhaserBuilder(val node: KatalystStageDsl.Phaser) {

    /** Minimum dry coefficient of the wet/dry law; the text is on the script knob `floor` (`scriptFloor` in `klangscript-libs`). */
    fun floor(floor: KatalystKnobDsl): KatalystPhaserBuilder = copy(node = node.copy(floor = floor))
}

// ── The modulators' builders ─────────────────────────────────────────────────
//
// Handed to the `configure` lambda of the modulator doors (`Kat.sine(freq, configure)` and the rest): the Ignitor's
// oscillator builders' shape with only the knobs a bus LFO keeps (`phase` on every periodic shape, `duty` on the
// square). The noises (`Kat.perlin`, `Kat.berlin`) are flat and have no builder.

/** Builder for a [KatalystKnobDsl.Sine], handed to the `configure` lambda of `Kat.sine(...)`. Knob: `phase`. */
data class KatalystSineBuilder(val node: KatalystKnobDsl.Sine) {

    /** Where in its cycle the sine is read; the text is on the script knob `phase` (`scriptPhase` in `klangscript-libs`). */
    fun phase(phase: KatalystKnobDsl): KatalystSineBuilder = copy(node = node.copy(phase = phase))
}

/** Builder for a [KatalystKnobDsl.Saw], handed to the `configure` lambda of `Kat.saw(...)`. Knob: `phase`. */
data class KatalystSawBuilder(val node: KatalystKnobDsl.Saw) {

    /** Where in its cycle the saw is read; the text is on the script knob `phase` (`scriptPhase` in `klangscript-libs`). */
    fun phase(phase: KatalystKnobDsl): KatalystSawBuilder = copy(node = node.copy(phase = phase))
}

/** Builder for a [KatalystKnobDsl.Ramp], handed to the `configure` lambda of `Kat.ramp(...)`. Knob: `phase`. */
data class KatalystRampBuilder(val node: KatalystKnobDsl.Ramp) {

    /** Where in its cycle the ramp is read; the text is on the script knob `phase` (`scriptPhase` in `klangscript-libs`). */
    fun phase(phase: KatalystKnobDsl): KatalystRampBuilder = copy(node = node.copy(phase = phase))
}

/** Builder for a [KatalystKnobDsl.Tri], handed to the `configure` lambda of `Kat.tri(...)`. Knob: `phase`. */
data class KatalystTriBuilder(val node: KatalystKnobDsl.Tri) {

    /** Where in its cycle the triangle is read; the text is on the script knob `phase` (`scriptPhase` in `klangscript-libs`). */
    fun phase(phase: KatalystKnobDsl): KatalystTriBuilder = copy(node = node.copy(phase = phase))
}

/** Builder for a [KatalystKnobDsl.Square], handed to the `configure` lambda of `Kat.square(...)`. Knobs: `duty`, `phase`. */
data class KatalystSquareBuilder(val node: KatalystKnobDsl.Square) {

    /** The share of each cycle spent high; the text is on the script knob `duty` (`scriptDuty` in `klangscript-libs`). */
    fun duty(width: KatalystKnobDsl): KatalystSquareBuilder = copy(node = node.copy(duty = width))

    /** Where in its cycle the square is read; the text is on the script knob `phase` (`scriptPhase` in `klangscript-libs`). */
    fun phase(phase: KatalystKnobDsl): KatalystSquareBuilder = copy(node = node.copy(phase = phase))
}
