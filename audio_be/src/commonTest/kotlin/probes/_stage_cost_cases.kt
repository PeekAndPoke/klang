/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.probes

import io.peekandpoke.klang.audio_be.ignitor.IgnitorRegistry
import io.peekandpoke.klang.audio_be.ignitor.builtInSources
import io.peekandpoke.klang.audio_bridge.IgnitorDsl
import io.peekandpoke.klang.audio_bridge.Kat
import io.peekandpoke.klang.audio_bridge.KatalystBuilder
import io.peekandpoke.klang.audio_bridge.classic
import io.peekandpoke.klang.audio_bridge.kat
import io.peekandpoke.klang.audio_bridge.optimize
import io.peekandpoke.klang.audio_bridge.times
import kotlin.math.pow
import kotlin.random.Random

// The rows of the stage cost table (KLANG-00420, probe 7): the controls, every source alone, the stage probe's whole
// catalogue ([stageProbeCases], built the same way), and a few whole voices for scale.

/** The family of the source rows. */
const val COST_SOURCE: String = "source"

/** The stage name of the plain sine, the row every other row is also quoted against. */
const val COST_SINE: String = "sine"

/** The note the sources and voices play: middle C, a non-integral frequency (audio/ref/performance.md). */
const val COST_NOTE_HZ: Double = 261.6255653005986

/** The control rows' stage names, the [StageCostCase.baseline] of every other row. */
const val COST_CONTROL_COPY: String = "plain block copy"
const val COST_CONTROL_KATALYST: String = "katalyst empty chain"
const val COST_CONTROL_SILENCE: String = "ignitor silence"
const val COST_CONTROL_SAMPLE_LEAF: String = "ignitor sample leaf"

private fun control(stage: String, knobs: String, probe: ProbeStage): StageCostCase =
    StageCostCase(family = "control", stage = stage, knobs = knobs, baseline = null, probe = probe)

/** A source alone, bare (no `classic()`), playing a held [COST_NOTE_HZ], over the silence control's harness. */
private fun source(stage: String, knobs: String, tree: IgnitorDsl, params: Map<String, Double> = emptyMap()): StageCostCase =
    StageCostCase(
        family = COST_SOURCE,
        stage = stage,
        knobs = knobs,
        baseline = COST_CONTROL_SILENCE,
        probe = ignitorProbeStage(tree = tree, params = params, freqHz = COST_NOTE_HZ),
    )

/** A whole voice: [tree] with the note's slots [params], playing a held [COST_NOTE_HZ]. */
private fun voice(stage: String, knobs: String, tree: IgnitorDsl, params: Map<String, Double>): StageCostCase =
    StageCostCase(
        family = "voice",
        stage = stage,
        knobs = knobs,
        baseline = COST_CONTROL_SILENCE,
        probe = ignitorProbeStage(tree = tree, params = params, freqHz = COST_NOTE_HZ),
    )

/** Two seconds of seeded white noise at 48 kHz: the PCM of the sample-voice rows (it never runs out in a long render). */
private val costSamplePcm: DoubleArray = Random(0xBEEF).let { rng -> DoubleArray(2 * PROBE_SAMPLE_RATE) { rng.nextDouble() * 2.0 - 1.0 } }

/** A semitone up: a playback rate that is not a whole number, so the playhead interpolates. */
private val semitoneUp: Double = 2.0.pow(1.0 / 12.0)

/** The table's rows: the controls, the sources, the catalogue, the whole voices. */
fun stageCostCases(): List<StageCostCase> = buildList {
    add(control(stage = COST_CONTROL_COPY, knobs = "no engine, copy in and out", probe = copyProbeStage()))
    add(control(stage = COST_CONTROL_KATALYST, knobs = "no stage", probe = katalystProbeStage(dsl = KatalystBuilder().node)))
    add(control(stage = COST_CONTROL_SILENCE, knobs = "silence node", probe = ignitorProbeStage(tree = IgnitorDsl.Silence, freqHz = COST_NOTE_HZ)))
    add(control(stage = COST_CONTROL_SAMPLE_LEAF, knobs = "bare sample leaf", probe = ignitorProbeStage(tree = IgnitorDsl.Sample)))

    addAll(sourceCostCases())

    add(
        StageCostCase(
            family = "ignitor",
            stage = "classic() all off",
            knobs = "adsr.on=0",
            baseline = COST_CONTROL_SAMPLE_LEAF,
            probe = ignitorProbeStage(tree = IgnitorDsl.Sample.classic(), params = mapOf("adsr.on" to 0.0)),
        ),
    )

    for (case in stageProbeCases()) {
        add(
            StageCostCase(
                family = case.family,
                stage = case.stage,
                knobs = case.knobs,
                baseline = if (case.family == "katalyst") COST_CONTROL_KATALYST else COST_CONTROL_SAMPLE_LEAF,
                probe = case.probe,
            ),
        )
    }

    addAll(filterEnvelopeCostCases())
    addAll(voiceCostCases())
    addAll(soloCostCases())
    addAll(bandsCostCases())
}

/**
 * Kokon's master `bands` (three bands at 120 and 5000 Hz, a gain, a distort and a gain), as written and after the
 * optimizer's pass: the cost of the split eleven songs' masters pay, a standing row (KLANG-00497 measured a wrap of a
 * band's single processor against it, 8 percent on V8, and undid the wrap).
 */
fun bandsCostCases(): List<StageCostCase> = buildList {
    val kokon = KatalystBuilder().bands { b ->
        b.band { it.mul(1.0.kat) }.cut(120.0)
            .band { it.distort(amount = 0.15.kat, shape = "soft").mul(0.95.kat) }.cut(5000.0)
            .band { it.mul(1.0.kat) }
    }.node

    for ((knobs, dsl) in listOf("as written" to kokon, "after the pass" to kokon.optimize())) {
        add(
            StageCostCase(
                family = "katalyst",
                stage = "bands (Kokon's master)",
                knobs = knobs,
                baseline = COST_CONTROL_KATALYST,
                probe = katalystProbeStage(dsl = dsl),
            ),
        )
    }
}

/**
 * A held voice on a cylinder at a solo/mute multiplier of 1 and of 0.25 (a held partial solo); the row set once
 * separates the scheduler's per-block `setGainMultiplier(double)` (KLANG-00497, review
 * round 2: `audio/ref/performance.md`). Then a noise times `Kat.level()` against the same noise steady.
 */
fun soloCostCases(): List<StageCostCase> = buildList {
    val hiss = KatalystBuilder().plus(Kat.whitenoise().mul(0.1.kat)).node

    add(
        StageCostCase(
            family = "voice",
            stage = "voice on a cylinder",
            knobs = "multiplier=1, gain=0.5",
            baseline = COST_CONTROL_COPY,
            probe = cylinderVoiceProbeStage(multiplier = 1.0, gain = 0.5),
        ),
    )
    add(
        StageCostCase(
            family = "voice",
            stage = "voice on a cylinder",
            knobs = "multiplier=0.25, set once",
            baseline = COST_CONTROL_COPY,
            probe = cylinderVoiceProbeStage(multiplier = 0.25, setEveryBlock = false),
        ),
    )

    for (multiplier in listOf(1.0, 0.25)) {
        add(
            StageCostCase(
                family = "voice",
                stage = "voice on a cylinder",
                knobs = "multiplier=$multiplier",
                baseline = COST_CONTROL_COPY,
                probe = cylinderVoiceProbeStage(multiplier = multiplier),
            ),
        )
    }

    // A cylinder whose chain holds a source, after its voice (KLANG-00497): the per-block stamp's scan of the mix, against
    // the same chain alone; the silent stretches of a sparse dust are the scan's full length.
    val dust = KatalystBuilder().superimpose({ Kat.dust(density = 0.02.kat) }).node

    add(
        StageCostCase(
            family = "voice",
            stage = "source cylinder after its voice",
            knobs = "superimpose dust(0.02), the voice for one block",
            baseline = COST_CONTROL_COPY,
            probe = cylinderVoiceProbeStage(multiplier = 1.0, chain = dust, voiceBlocks = 1),
        ),
    )
    add(
        StageCostCase(
            family = "katalyst",
            stage = "source cylinder after its voice",
            knobs = "superimpose dust(0.02), the chain alone",
            baseline = COST_CONTROL_KATALYST,
            probe = katalystProbeStage(dsl = dust),
        ),
    )

    // A noise times `Kat.level()` (the path meter and its follower, KLANG-00497), against the same noise steady.
    add(
        StageCostCase(
            family = "katalyst",
            stage = "level",
            knobs = "superimpose whitenoise * level * 0.1",
            baseline = COST_CONTROL_KATALYST,
            probe = katalystProbeStage(dsl = KatalystBuilder().superimpose({ Kat.whitenoise().mul(Kat.level().times(0.1.kat)) }).node),
        ),
    )
    // The same chain built at 44.1 kHz: the follower's block rate is non-integral there (344.53 per second), fixed at build.
    add(
        StageCostCase(
            family = "katalyst",
            stage = "level",
            knobs = "superimpose whitenoise * level * 0.1, built at 44.1 kHz",
            baseline = COST_CONTROL_KATALYST,
            probe = katalystProbeStage(
                dsl = KatalystBuilder().superimpose({ Kat.whitenoise().mul(Kat.level().times(0.1.kat)) }).node,
                sampleRate = 44100,
            ),
        ),
    )
    add(
        StageCostCase(
            family = "katalyst",
            stage = "level",
            knobs = "superimpose whitenoise * 0.1 (steady, the control)",
            baseline = COST_CONTROL_KATALYST,
            probe = katalystProbeStage(dsl = hiss),
        ),
    )
}

/**
 * The filter envelope's rows (KLANG-00432, L4-02): the stage probe's catalogue has the lowpass without one. Over the
 * sample leaf in `classic()` with its envelope off, as the catalogue's rows; the render is one held note of a second, so
 * "held" spends it in the sustain after 110 ms and "moving" sweeps through all of it (a decay of one second).
 */
fun filterEnvelopeCostCases(): List<StageCostCase> = buildList {
    val tree = IgnitorDsl.Sample.classic()
    val adsrOff = mapOf("adsr.on" to 0.0)

    fun row(knobs: String, params: Map<String, Double>) {
        add(
            StageCostCase(
                family = "ignitor",
                stage = "lowpass env",
                knobs = knobs,
                baseline = COST_CONTROL_SAMPLE_LEAF,
                probe = ignitorProbeStage(tree = tree, params = adsrOff + params),
            ),
        )
    }

    val moving = mapOf("lpf.freq" to 1000.0, "lpf.env" to 48.0, "lpf.attack" to 0.001, "lpf.decay" to 1.0, "lpf.sustain" to 0.0)

    row(knobs = "freq=1000 env=24, default times (held)", params = mapOf("lpf.freq" to 1000.0, "lpf.env" to 24.0))
    row(knobs = "freq=1000 env=48 a=0.001 d=1 s=0 (moving)", params = moving)
    row(knobs = "freq=1000 env=48 a=0.001 d=1 s=0 analog=1 (moving)", params = moving + mapOf("analog" to 1.0))
}

/** Every source node, bare: the built-in sounds' own trees ([builtInSources]) and the nodes no built-in uses. */
fun sourceCostCases(): List<StageCostCase> = buildList {
    val sources = builtInSources()

    fun builtIn(name: String, knobs: String = "bare", params: Map<String, Double> = emptyMap()) {
        add(source(stage = name, knobs = knobs, tree = sources.getValue(name), params = params))
    }

    builtIn("sine")
    add(source(stage = "sine", knobs = "partial bank, harmonics=4", tree = IgnitorDsl.Sine(harmonics = IgnitorDsl.Constant(4.0))))
    builtIn("saw")
    add(source(stage = "square node", knobs = "bare (not the built-in square)", tree = IgnitorDsl.Square()))
    builtIn("square", knobs = "bare (pulze, duty .5)")
    builtIn("pulze", knobs = "bare (raw pulse)")
    builtIn("tri")
    builtIn("ramp")
    builtIn("zawtooth")
    builtIn("zamp")
    builtIn("impulse")

    for (name in listOf("supersaw", "supersine", "supersquare", "supertri", "superramp", "superpluck")) {
        builtIn(name, knobs = "voices=8 (default)")
        builtIn(name, knobs = "voices=1", params = mapOf("voices" to 1.0))
        builtIn(name, knobs = "voices=16", params = mapOf("voices" to 16.0))
    }

    builtIn("whitenoise")
    builtIn("brownnoise")
    builtIn("pinknoise")
    builtIn("perlinnoise")
    builtIn("berlinnoise")
    builtIn("dust")
    builtIn("crackle")
    builtIn("pluck")

    for ((knobs, rate) in listOf("rate=1" to 1.0, "rate=2^(1/12)" to semitoneUp)) {
        add(
            StageCostCase(
                family = COST_SOURCE,
                stage = "sample playhead",
                knobs = knobs,
                baseline = COST_CONTROL_SILENCE,
                probe = sampleVoiceProbeStage(tree = IgnitorDsl.Sample, pcm = costSamplePcm, rate = rate),
            ),
        )
    }
}

/** A few whole voices for scale: the built-in voice shape (`source.pregain().classic()`) as `sound("saw")` builds it. */
fun voiceCostCases(): List<StageCostCase> = buildList {
    val sources = builtInSources()
    val saw = IgnitorRegistry.builtInVoice(sources.getValue("saw"))
    val supersaw = IgnitorRegistry.builtInVoice(sources.getValue("supersaw"))
    val adsrOff = mapOf("adsr.on" to 0.0)

    add(voice(stage = "saw voice", knobs = "everything off (adsr.on=0)", tree = saw, params = adsrOff))
    add(voice(stage = "saw voice", knobs = "adsr (default)", tree = saw, params = emptyMap()))
    add(voice(stage = "saw voice", knobs = "lpf=1000 + adsr", tree = saw, params = mapOf("lpf.freq" to 1000.0)))
    add(voice(stage = "supersaw voice", knobs = "lpf=1000 + adsr, voices=8", tree = supersaw, params = mapOf("lpf.freq" to 1000.0)))

    // The pitch stages, which the stage probe cannot run (they bend a pitch, they take no input): each alone on the saw voice.
    add(voice(stage = "saw voice", knobs = "fm depth=100 (adsr.on=0)", tree = saw, params = adsrOff + mapOf("fm.depth" to 100.0)))
    add(voice(stage = "saw voice", knobs = "vibrato 0.5 st (adsr.on=0)", tree = saw, params = adsrOff + mapOf("vibrato.semitones" to 0.5)))
    add(voice(stage = "saw voice", knobs = "penv 12 st (adsr.on=0)", tree = saw, params = adsrOff + mapOf("penv.semitones" to 12.0)))
    add(voice(stage = "saw voice", knobs = "accelerate 12 st (adsr.on=0)", tree = saw, params = adsrOff + mapOf("accelerate" to 12.0)))

    add(
        StageCostCase(
            family = "voice",
            stage = "sample instrument",
            knobs = "adsr (default), rate=2^(1/12)",
            baseline = COST_CONTROL_SILENCE,
            probe = sampleVoiceProbeStage(tree = IgnitorRegistry.SAMPLE_INSTRUMENT, pcm = costSamplePcm, rate = semitoneUp),
        ),
    )
}
