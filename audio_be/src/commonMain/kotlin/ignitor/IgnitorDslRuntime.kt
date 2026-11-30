/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_be.ignitor

import io.peekandpoke.klang.audio_be.AudioBackendContext
import io.peekandpoke.klang.audio_be.DistortionCore
import io.peekandpoke.klang.audio_be.DistortionShape
import io.peekandpoke.klang.audio_be.Oversampler
import io.peekandpoke.klang.audio_be.declickSettleSeconds
import io.peekandpoke.klang.audio_be.distortionShapeAt
import io.peekandpoke.klang.audio_be.filters.DEFAULT_DC_BLOCK_COEFF
import io.peekandpoke.klang.audio_be.filters.butterworthQLadder
import io.peekandpoke.klang.audio_be.filters.eqSectionSpec
import io.peekandpoke.klang.audio_be.warehouse.NoteRingLease
import io.peekandpoke.klang.audio_be.warehouse.NoteRings
import io.peekandpoke.klang.audio_bridge.AdsrCurve
import io.peekandpoke.klang.audio_bridge.AdsrCurves
import io.peekandpoke.klang.audio_bridge.DistortionShapes
import io.peekandpoke.klang.audio_bridge.IgnitorDsl
import io.peekandpoke.klang.audio_bridge.LfoShapes
import io.peekandpoke.klang.audio_bridge.VoiceData
import io.peekandpoke.klang.audio_bridge.childNodes
import io.peekandpoke.klang.audio_bridge.coercePasses
import io.peekandpoke.klang.audio_bridge.coerceSinePartials
import io.peekandpoke.klang.audio_bridge.constants.FILTER_ENV_ATTACK_SEC
import io.peekandpoke.klang.audio_bridge.constants.FILTER_ENV_DECAY_SEC
import io.peekandpoke.klang.audio_bridge.constants.FILTER_ENV_DEPTH_SEMITONES
import io.peekandpoke.klang.audio_bridge.constants.FILTER_ENV_RELEASE_SEC
import io.peekandpoke.klang.audio_bridge.constants.FILTER_ENV_SUSTAIN_LEVEL
import io.peekandpoke.klang.audio_bridge.constants.MOD_ENV_CURVE
import io.peekandpoke.klang.audio_bridge.constants.TREMOLO_EDGE_SECONDS
import io.peekandpoke.klang.audio_bridge.constants.VIBRATO_RANGE_FROM
import io.peekandpoke.klang.audio_bridge.constants.VIBRATO_RANGE_TO
import io.peekandpoke.klang.audio_bridge.constants.VIBRATO_RATE_HZ
import io.peekandpoke.klang.audio_bridge.constants.VIBRATO_SEMITONES
import io.peekandpoke.klang.audio_bridge.hasClassicRange
import io.peekandpoke.klang.common.infra.KlangMap
import io.peekandpoke.klang.common.math.semitones
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Walks the DSL tree and produces a runtime [Ignitor] instance.
 *
 * [ignitorParams] provides runtime overrides from [VoiceData.ignitorParams][io.peekandpoke.klang.audio_bridge.VoiceData.ignitorParams].
 * Only [IgnitorDsl.Param] leaf nodes read overrides; the tree structure IS the recipe.
 *
 * **Memoisation contract:**
 *
 * During a single `toExciter` call, every signal-producing DSL node is converted to a runtime
 * Ignitor exactly once, keyed by `(object identity, accumulated pitch mod, detune context)`.
 * Two references to the same DSL node with the same mod chain share one [MemoizingIgnitor].
 * Two references with different mod chains (e.g., `s + s.vibrato(...)`) produce independent
 * Ignitors — each with its own phase accumulator. The DETUNE CONTEXT (ledger D13, redesigned
 * 2026-08-30) makes sharing never cross a `detune` boundary: `s + s.detune(12)` builds two
 * honest instances (the overlay semantics — the instrument transposed), because one shared
 * stateful instance called at two frequencies per window double-advances its state. The
 * identity FOLD is the flip side: a pitch-free subtree (no [IgnitorDsl.Freq] consumer) folds
 * the detune away and STAYS shared — forking noise would decorrelate it (two instances draw
 * different rng), and detune is a pitch op on a signal that has no pitch.
 *
 * **Pitch-mod bubbling:**
 *
 * Pitch-mod DSL nodes ([IgnitorDsl.Vibrato], [IgnitorDsl.Accelerate], [IgnitorDsl.PitchEnvelope],
 * [IgnitorDsl.Fm], [IgnitorDsl.PitchMod], [IgnitorDsl.PitchModSemitones]) do not become Ignitor wrappers. Instead,
 * they produce a mod Ignitor (ratio-space, 1.0 = no change) that is accumulated and passed down to the source
 * oscillator via [ModApplyingIgnitor]. Insert effects and binary ops pass the mod through transparently.
 */
fun IgnitorDsl.buildExciter(
    ignitorParams: KlangMap<Double>? = null,
    soundIndex: Int = 0,
    phasePools: PhasePools? = null,
    cylinder: Int = 0,
    random: Random,
    freqHz: Double = 0.0,
    sampleRate: Int = DEFAULT_BUILD_SAMPLE_RATE,
    blockFrames: Int = AudioBackendContext.RENDER_QUANTUM_FRAMES,
    /** The voice's sample playhead, the runtime of every [IgnitorDsl.Sample] leaf in this tree; null
     *  (every voice that is not a sample) builds that leaf as silence. See [IgnitorBuildCache.sampleSource]. */
    sampleSource: Ignitor? = null,
    /** The warehouse's shelf of per-note rings the tree's rings are rented from (KLANG-00429, L5-03); null (a build
     *  outside a voice: specs, tools) allocates them. What was rented comes back in [BuiltIgnitor.noteRings]. */
    noteRings: NoteRings? = null,
): BuiltIgnitor {
    val cache = IgnitorBuildCache(
        soundIndex = soundIndex, phasePools = phasePools, cylinder = cylinder, random = random, freqHz = freqHz,
        baseSampleRate = sampleRate, baseBlockFrames = blockFrames, sampleSource = sampleSource, noteRings = noteRings,
    )
    val built = buildIgnitor(ignitorParams, cache)
    val lease = cache.noteRingLeaseIfMade

    // The lease the build made on its first rent rides out with the root, for the voice to give back; a tree that
    // rented nothing made none and hands its root back as built.
    return if (lease == null) built else built.copy(noteRings = lease)
}

/**
 * The sample rate a build assumes when the caller does not say, a test/tool convenience. Several build-time
 * consumers read it: the drift lane of a filter with `humanize = true` derives its time constants from it
 * (`analogDriftStepRate`), the tremolo's LFO edges are sized in samples from it (`TREMOLO_EDGE_SECONDS`), the
 * declick's settle time is counted at it, and an oversampling region's body builds at a multiple of it. (The Ignitor phaser builds its kernel at this rate too, but only as a
 * placeholder: it binds the context's rate at the first block, before the kernel runs.)
 *
 * Every path that RENDERS A VOICE passes the backend's own rate, through
 * `IgnitorRegistry.createExciter`. One caller does NOT, and it renders no voice: [toExciter],
 * the signal-only convenience, does not forward the parameter at all. (Until 2026-10-12 the Katalyst's
 * knob coercion was a second one; a chain knob is a `KatalystKnobDsl` since, and never builds an Ignitor.)
 */
const val DEFAULT_BUILD_SAMPLE_RATE: Int = 44100

/**
 * Signal-only convenience over [buildExciter], for callers that do not need the build's findings
 * (see [BuiltIgnitor]). The production path goes through [buildExciter], because voice lifetime
 * needs the release tail.
 */
fun IgnitorDsl.toExciter(
    ignitorParams: KlangMap<Double>? = null,
    soundIndex: Int = 0,
    phasePools: PhasePools? = null,
    cylinder: Int = 0,
    random: Random,
): Ignitor = buildExciter(ignitorParams = ignitorParams, soundIndex = soundIndex, phasePools = phasePools, cylinder = cylinder, random = random).ignitor

/**
 * Identity-based cache for DSL → Ignitor conversion, keyed on `(DSL node identity, mod
 * identity, detune context)`.
 *
 * Two references to the same DSL node with the same accumulated mod AND the same enclosing
 * detune chain share one Ignitor. Different mods, or different detune contexts (ledger D13),
 * produce independent entries — each with its own state.
 *
 * Also carries the per-call [soundIndex] so `IgnitorDsl.Variants` nodes can dispatch
 * without threading the value through every recursive call, and the current [detuneContext]
 * for the same reason (the Detune arm pushes/pops it around its inner build).
 */
internal class IgnitorBuildCache(
    val soundIndex: Int = 0,
    /** Per-playback unison phase pools; null → stateless banded fallback. Carried here (like
     *  [soundIndex]) so the value reaches the super-oscillator branches without threading a
     *  parameter through every recursive call. */
    val phasePools: PhasePools? = null,
    /** The voice's cylinder ([VoiceData.cylinder]), half of the pool key. */
    val cylinder: Int = 0,
    /** The voice's random stream (see [IgniteContext.random]) — build-time consumers (noise,
     *  supersaw jitter) capture it here; generate-time constructions (drift) read the SAME
     *  instance from the context. Carried like [soundIndex] to reach the source branches
     *  without threading a parameter through every recursive call. */
    val random: Random,
    /** The frequency the subtree being built runs at: the note's, times the ratio of every `detune` above it (the
     *  Detune arm sets it around its inner, NaN where that ratio has no build-time value). Build-time control-rate
     *  reads need it ([FreqIgnitor] answers with it), which is how a pitch-relative release such as
     *  `Ignitor.freq().recip().mul(200)` resolves for voice lifetime, at the pitch the envelope will run at (audit
     *  L5-06). Carried here like [soundIndex] rather than threaded through every arm. */
    var freqHz: Double = 0.0,
    /** The backend's sample rate. See [DEFAULT_BUILD_SAMPLE_RATE] for what the default means. Inside an oversampling
     *  region the build reads [sampleRate], the region's. */
    val baseSampleRate: Int = DEFAULT_BUILD_SAMPLE_RATE,
    /** The backend's block size. Pinned to 128 everywhere (it is a tone parameter, see
     *  [AudioBackendContext.RENDER_QUANTUM_FRAMES]). Inside an oversampling region the build reads [blockFrames]. */
    val baseBlockFrames: Int = AudioBackendContext.RENDER_QUANTUM_FRAMES,
    /** The voice's sample playhead (phase 3 step 7): the runtime of the [IgnitorDsl.Sample] leaf. The engine
     *  resolves the sample and builds the playhead from the voice's playback fields (`VoiceFactory`), before the
     *  build, so its drift lane draws first; carried here like [soundIndex] to reach the leaf. Null builds the
     *  leaf as silence. */
    val sampleSource: Ignitor? = null,
    /** The warehouse's shelf of per-note rings (KLANG-00429, L5-03); null allocates every ring. See [noteRingLease]. */
    private val noteRings: NoteRings? = null,
) {
    /** The lease [noteRingLease] made, null until a node asked for one. */
    var noteRingLeaseIfMade: NoteRingLease? = null
        private set

    /**
     * The voice's lease on the note-ring shelf, made on the first call (a voice that rents nothing makes none), or null
     * without a shelf. A node that builds a per-note ring (the Karplus strings, the shimmer) rents it through this, and
     * the voice gives every such ring back when it ends (`Voice.giveBackNoteRings`).
     */
    fun noteRingLease(): NoteRingLease? {
        val shelf = noteRings ?: return null

        return noteRingLeaseIfMade ?: NoteRingLease(shelf).also { noteRingLeaseIfMade = it }
    }

    /** The detune scope at the current recursion point — null at the root.
     *  Identity-compared as part of the cache key (pushed/popped by the Detune build arm). */
    var detuneContext: DetuneContext? = null

    /** The oversampling region at the current recursion point, null outside every region (KLANG-00214 (oversampling
     *  regions)). Identity-compared as part of the cache key, set by the region arms and the 1x rule for sources
     *  ([inRegion]). */
    var region: RegionScope? = null

    /** The region's rate in 2x steps from the base rate, 0 outside every region. */
    val regionStages: Int get() = region?.stages ?: 0

    /** The rate the build is at: the backend's, times the region's factor inside one. Read by the build-time consumers
     *  of a rate (a `humanize` filter's drift lane, the tremolo's edges). */
    val sampleRate: Int get() = baseSampleRate shl regionStages

    /** The block size the build is at: the backend's, times the region's factor inside one (a memo's cache, a drift
     *  lane's step). */
    val blockFrames: Int get() = baseBlockFrames shl regionStages

    /** Builds [block] in [scope] (null: outside every region), then returns to the scope it was in. */
    inline fun <T> inRegion(scope: RegionScope?, block: () -> T): T {
        val saved = region
        region = scope

        try {
            return block()
        } finally {
            region = saved
        }
    }

    private val dslKeys = ArrayList<IgnitorDsl>()
    private val modKeys = ArrayList<Ignitor?>()
    private val ctxKeys = ArrayList<DetuneContext?>()

    /**
     * The region each entry was built in, made on the first entry built inside one (KLANG-00214 (oversampling regions)),
     * padded with null for the entries before it: a voice without a region allocates nothing for it, and a missing
     * list reads as "outside every region". A fourth list grown on every build cost about 150 B per voice on the JVM
     * and 240 B on V8 (the allocation check's note cases, 2026-11-04).
     */
    private var regionKeys: ArrayList<RegionScope?>? = null
    private val values = ArrayList<BuiltIgnitor>()

    inline fun getOrPut(key: IgnitorDsl, mod: Ignitor?, compute: () -> BuiltIgnitor): BuiltIgnitor {
        // Snapshot: the entry must be FILED under the context it was looked up in, even if
        // compute() misbehaves with the mutable field (review round 1 hardening).
        val ctx = detuneContext
        val scope = region

        for (i in dslKeys.indices) {
            if (dslKeys[i] === key && modKeys[i] === mod && ctxKeys[i] === ctx && regionKeys?.get(i) === scope) {
                val existing = values[i]

                onShared(i)

                // The tail rides along with the cached value on purpose — see [BuiltIgnitor].
                return existing
            }
        }

        val v = compute()
        val regions = regionKeys

        if (regions != null) {
            regions.add(scope)
        } else if (scope != null) {
            regionKeys = ArrayList<RegionScope?>(dslKeys.size + 1).also { made ->
                repeat(dslKeys.size) { made.add(null) }
                made.add(scope)
            }
        }

        dslKeys.add(key)
        modKeys.add(mod)
        ctxKeys.add(ctx)
        values.add(v)

        return v
    }

    /** The fm wrappers of this build, created on the first fm under a pitch node: a voice without one pays nothing. */
    private var carrierFreqMods: ArrayList<CarrierFreqMod>? = null

    /**
     * The one [CarrierFreqMod] of fm [node] under the outer [mod]. A second visit of the same fm under the same mod
     * (`let f = x.fm(m); f + f`) builds its modulator under the SAME wrapper, so the build cache keeps the modulator
     * one instance (one let, one signal), as it is when no pitch node sits above the fm. Keyed by the node, so two fms
     * sharing one modulator let get one modulator each, and by the mod, so the same fm under two pitch nodes gets one
     * modulator per pitch node. Not by the detune scope: the modulator's own cache key carries it, and the fm pins the
     * wrapper right before each render. Build time only.
     *
     * The mod is part of the modulator's key, the house rule for every pitch node (`n.vibrato() + n` forks `n` on HEAD
     * too). So under a pitch node above the fm, two shapes that HEAD built as ONE instance become two: a modulator let
     * also used outside the fm (`x.fm(n).vibrato(...) + n`), and a modulator let shared by two fms, even at the same
     * ratio. Bit for bit the same for draw-free oscillators; a noise or a drifting oscillator decorrelates, and the
     * second instance takes its own draws from the voice rng. With no pitch node above the fm the one instance stays,
     * rendered once per ratio (the memo's freq-key residue).
     */
    fun carrierFreqMod(node: IgnitorDsl, mod: Ignitor): CarrierFreqMod {
        val known = carrierFreqMods ?: ArrayList<CarrierFreqMod>().also { carrierFreqMods = it }

        for (i in known.indices) {
            if (known[i].fmNode === node && known[i].mod === mod) {
                return known[i]
            }
        }

        val made = CarrierFreqMod(mod = mod, fmNode = node)

        known.add(made)

        return made
    }

    /**
     * Entry [i] was reached a second time: its memo now has two consumers and caches per block, and its freq key is
     * resolved here, at the share, not at every wrap: resolving at every wrap made a voice build about five times
     * slower (16-layer tree, 15 to 77 us; measured 2026-10-07), and only a shared memo reads the key.
     */
    fun onShared(i: Int) {
        val memo = values[i].ignitor as? MemoizingIgnitor ?: return

        memo.incConsumers(blockFrames)
        resolveFreqKey(i, memo)
    }

    /**
     * A subtree with no [IgnitorDsl.Freq] consumer and no pitch mod renders the same at any freq, so its memo drops the
     * freq key (KLANG-00278 (shared modulator memo rate)). The mod is excluded because the memo wraps it too, and a
     * vibrato's knobs may read `Freq` where the subtree does not.
     */
    fun isFreqInvariant(node: IgnitorDsl, mod: Ignitor?): Boolean = mod == null && !usesMusicalFreq(node)

    private fun resolveFreqKey(i: Int, memo: MemoizingIgnitor) {
        if (!memo.freqInvariant && isFreqInvariant(dslKeys[i], modKeys[i])) {
            memo.markFreqInvariant()
        }
    }

    // ── The D13 fold predicate, identity-memoized per build ─────────────────────────────────

    private val freqWalkKeys = ArrayList<IgnitorDsl>()
    private val freqWalkAnswers = ArrayList<Boolean>()

    /**
     * True when the subtree contains a consumer of the MUSICAL frequency — the [IgnitorDsl.Freq]
     * leaf. Every note-pitched consumer defaults its freq param to that leaf (`Ignitor.sine()` is
     * caught while `Ignitor.sine(5)`'s `Constant(5.0)` is not — and since `Fm.freq` joined that
     * convention there is NO special case left: the house rule is that runtime code never
     * consumes the freq argument except to forward it, so freq-dependence is always visible
     * structurally; see `IgnitorDslWalk`'s KDoc).
     *
     * [IgnitorDsl.Variants] resolves through the SAME pick as the build, so the decision
     * matches the subtree actually built. A nested [IgnitorDsl.Detune] answers with its INNER
     * only: if that folds, the nested semitones is never built and its Freq could never be
     * consumed; if it forks, the answer is true regardless.
     *
     * Answers are memoized by node identity for the build's lifetime — a shared-`let` diamond
     * would otherwise be walked exponentially (the optimizer guards the same hazard with a
     * seen-set; the build itself is immune via the identity cache).
     *
     * Known-conservative direction (recorded, accepted): wave/super oscillators — and since
     * the freq-param change, `Fm` — re-anchor their OWN param reads to the RESOLVED frequency,
     * so a `Freq` leaf inside e.g. an absolute-freq sine's analog slot (or an absolute-freq
     * fm's depth) resolves to the constant, not the note — the predicate still answers
     * true and forks a subtree the detune provably cannot reach. A detune is never LOST in
     * that direction. The reverse direction is the dangerous one: a NEW node whose runtime
     * consumed the freq ARGUMENT without a Freq leaf would fold its detune away silently — the
     * round-1 Fm bug, retired by giving Fm a `freq = Freq` param and stating the convention in
     * `childNodes`' KDoc; `DetuneForkSpec`'s FM rows pin it.
     */
    fun usesMusicalFreq(node: IgnitorDsl): Boolean {
        if (node is IgnitorDsl.Freq) {
            return true
        }

        // The usual count and knob leaves read no frequency: answered before the memo, whose lists allocate on their
        // first use per build (the counted sources ask about their counts at every build, tidy-up step 10).
        if (node is IgnitorDsl.Constant || node is IgnitorDsl.Param) {
            return false
        }

        if (node is IgnitorDsl.Detune) {
            return usesMusicalFreq(node.inner)
        }

        if (node is IgnitorDsl.Variants) {
            return usesMusicalFreq(node.pick(soundIndex))
        }

        for (i in freqWalkKeys.indices) {
            if (freqWalkKeys[i] === node) {
                return freqWalkAnswers[i]
            }
        }

        val answer = node.childNodes().any { usesMusicalFreq(it) }
        freqWalkKeys.add(node)
        freqWalkAnswers.add(answer)
        return answer
    }
}

/**
 * Identity token for one detune scope (ledger D13). The Detune build arm mints one per visit
 * and [IgnitorBuildCache.getOrPut] compares it by IDENTITY as part of the key; the chain
 * structure is implicit in the minting discipline (a nested detune mints inside its parent's
 * scope), nothing ever walks it, so the token carries no fields. A re-visit of the same
 * Detune node mints a fresh token only when the cache let the visit through: same
 * (node, mod, outer context) re-visits are stopped there, while a different MOD chain
 * legitimately mints a second scope (`d + d.vibrato(...)` was two instances before D13 too,
 * keyed by mod identity).
 */
internal class DetuneContext

/** What an empty [IgnitorDsl.Variants] plays: silence. A leaf, so the build and the fold predicate need nothing else. */
private val EMPTY_VARIANTS_SILENCE: IgnitorDsl = IgnitorDsl.Constant(0.0)

/** The one Variants pick rule, shared by the build dispatch and the D13 fold predicate so the
 *  two can never judge different subtrees (review round 1). An empty `Ignitor.variants()` is user input that both
 *  doors accept and the wire carries, and this runs at note-on on the audio thread, so it is coerced to silence,
 *  never asserted (`/code-style` §21). */
private fun IgnitorDsl.Variants.pick(soundIndex: Int): IgnitorDsl {
    if (children.isEmpty()) {
        return EMPTY_VARIANTS_SILENCE
    }

    return children[soundIndex.mod(children.size)]
}

/** A spine latency that started at minus infinity (`buildRaw`) as 0 when no timed child set it. */
private fun timedOrZero(latency: Double): Double = if (latency == Double.NEGATIVE_INFINITY) 0.0 else latency

/**
 * Recursive tree walker.
 *
 * @param accumulatedMod ratio-space mod Ignitor accumulated from outer pitch-mod wrappers (null = no mod).
 */
internal fun IgnitorDsl.buildIgnitor(
    ignitorParams: KlangMap<Double>?,
    cache: IgnitorBuildCache,
    accumulatedMod: Ignitor? = null,
): BuiltIgnitor {
    // ── Leaves: direct return, no cache. Note the ignitorParams lookup: an `.ignp(...)` override is
    //    folded into the leaf HERE, so any later read of this node (including the build-time
    //    release read in the Adsr arm) sees the overridden value with no second lookup rule. ──
    //
    //    A NON-FINITE override reads as UNSET and takes the slot's authored default. That is the
    //    general rule for every wire number (`/dsl-design` section 4), applied once, at the one
    //    place a slot resolves, rather than per slot name. Two reasons it is general: the bag is
    //    an open `KlangMap<Double>` that any frontend may fill, so no name is safer than
    //    another; and a NaN that gets in multiplies through the rest of the tree and the voice
    //    never recovers. Sprudel alone can deliver one through a string atom (`"NaN"` and
    //    `"Infinity"` both parse) or an overflowing power. The Katalyst's own `SLOT_UNSET` slots
    //    do NOT pass through here: they resolve in `KatalystKnob` off
    //    `katalystParams`, where non-finite is the DECLARED off state and stays readable as such.
    when (this) {
        is IgnitorDsl.Param -> return BuiltIgnitor(ParamIgnitor(name, resolvedValue(ignitorParams)))

        is IgnitorDsl.Constant -> return BuiltIgnitor(ConstantIgnitor(value))
        is IgnitorDsl.Freq -> return BuiltIgnitor(FreqIgnitor)
        is IgnitorDsl.Progress -> return BuiltIgnitor(ProgressIgnitor)
        is IgnitorDsl.Elapsed -> return BuiltIgnitor(ElapsedIgnitor)
        else -> { /* fall through */
        }
    }

    // ── Inside an oversampling region a SOURCE stays at the base rate (maintainer, 2026-10-31; KLANG-00214
    //    (oversampling regions) section 10): it is built outside every region, renders in the voice's context and is
    //    converted up once, to the region's rate, where it enters. Its pitch modulation is built outside every region
    //    too (the pitch arms below). The stages around it run at the region's rate. ──
    val scope = cache.region

    if (scope != null && isSource()) {
        val atBase = cache.inRegion(null) { buildIgnitor(ignitorParams, cache, accumulatedMod) }
        // The phase twins of what the input ran through before the outermost region (see [RegionScope.inputOversamplers]).
        // A source runs through no oversampler and has no latency of its own: its arm builds its knobs only.
        val twins = scope.inputOversamplers.orEmpty()
        // Its latency in the body counts from the region's input (see [RegionScope.inputDelay]): usually earlier.
        val relative = scope.relativeLatency(baseDelay = twins.sumOf { Oversampler.groupDelaySamples(stages = it) })

        return atBase.copy(
            ignitor = LiftedSourceIgnitor(source = atBase.ignitor.phaseTwins(stages = twins), oversampler = Oversampler(stages = scope.stages)),
            latencySamples = relative,
            // aligned: the same cascade as the input, so a `parallel` can twin it exactly
            oversamplers = if (isAlignedWithRegionInput(relative)) emptyList() else null,
        )
    }

    // ── Optimizer marker: a registration-time hint, invisible at render. Dissolve it. ──
    if (this is IgnitorDsl.OptimizerHint) {
        return inner.buildIgnitor(ignitorParams, cache, accumulatedMod)
    }

    // ── Variants: dispatch on cache.soundIndex, no cache entry for this node itself. ──
    if (this is IgnitorDsl.Variants) {
        return pick(cache.soundIndex).buildIgnitor(ignitorParams, cache, accumulatedMod)
    }

    // ── Pitch-mod nodes: absorb into mod, descend. No cache entry for this node itself; its mod is memoized (`combineMods`).
    //    Inside an oversampling region the mod is built outside every region (`inRegion(null)`): only sources read it,
    //    and they render at the base rate, in the voice's context (KLANG-00214 (oversampling regions) section 10); the
    //    bent child is built where the node stands.
    //    The five with a switch knob are GATED first (pitch pipeline step 0; `pitchModSemitones` at a literal mod, 7a):
    //    off, the walk descends with the UNCHANGED mod and builds nothing of the node (see `gatedOff`, "a gated PITCH
    //    arm"; a build-time walk over the DSL, the detune fold predicate, still sees its knobs). `PitchMod` is not
    //    gated (`audio/ref/off-values.md`). ──
    when (this) {
        is IgnitorDsl.Vibrato -> {
            // GATE ROW `vibrato` (audio/ref/off-values.md): off at a FINITE leaf depth <= 0 only. A non-finite
            // depth stays built and renders the node's default depth, as before the gate (see `gatedOffWhenFinite`).
            if (semitones.gatedOffWhenFinite(ignitorParams = ignitorParams) { it <= 0.0 }) {
                return inner.buildIgnitor(ignitorParams, cache, accumulatedMod)
            }

            // A composition since pitch pipeline 7b (`vibratoModIgnitor`). Build order is rng draw order: rate, then
            // semitones, as before; then the range and the phase (7c), which build nothing at their literal defaults.
            val combined = cache.inRegion(null) {
                val ranged = hasBuiltRange(ignitorParams = ignitorParams)
                val vibMod = vibratoModIgnitor(
                    rate = this.rate.finiteLiteralOr(ignitorParams = ignitorParams, cache = cache, fallback = VIBRATO_RATE_HZ),
                    semitones = this.semitones.finiteLiteralOr(ignitorParams = ignitorParams, cache = cache, fallback = VIBRATO_SEMITONES),
                    rangeFrom = if (ranged) rangeFrom.finiteLiteralOr(ignitorParams = ignitorParams, cache = cache, fallback = VIBRATO_RANGE_FROM) else null,
                    rangeTo = if (ranged) rangeTo.finiteLiteralOr(ignitorParams = ignitorParams, cache = cache, fallback = VIBRATO_RANGE_TO) else null,
                    phase = vibratoPhase(ignitorParams = ignitorParams, cache = cache),
                )
                cache.combineMods(accumulatedMod, vibMod, node = this)
            }
            return inner.buildIgnitor(ignitorParams, cache, combined)
        }

        is IgnitorDsl.Accelerate -> {
            // GATE ROW `accelerate`: off at a leaf amount == 0, or non-finite (the runtime reads that as 0).
            if (semitones.gatedOff(ignitorParams = ignitorParams) { it == 0.0 }) {
                return inner.buildIgnitor(ignitorParams, cache, accumulatedMod)
            }

            val combined = cache.inRegion(null) {
                val accelMod = accelerateModIgnitor(this.semitones.buildIgnitor(ignitorParams, cache).ignitor)
                cache.combineMods(accumulatedMod, accelMod, node = this)
            }
            return inner.buildIgnitor(ignitorParams, cache, combined)
        }

        is IgnitorDsl.PitchEnvelope -> {
            // GATE ROW `pitch envelope`: off at a leaf amount == 0, or non-finite (the runtime reads that as 0).
            if (semitones.gatedOff(ignitorParams = ignitorParams) { it == 0.0 }) {
                return inner.buildIgnitor(ignitorParams, cache, accumulatedMod)
            }

            // Build order IS rng draw order: attack, decay, release, semitones as before, then the
            // sustain in the slot the anchor had (the dropped `curve` was a leaf and drew nothing).
            // The three curves are read leaf-only (`adsrCurveKnob`) and build nothing.
            // The release is NOT reported as a tail: a pitch release never extends the voice.
            val combined = cache.inRegion(null) {
                val peMod = pitchEnvelopeModIgnitor(
                    attack = this.attack.buildIgnitor(ignitorParams, cache).ignitor,
                    decay = this.decay.buildIgnitor(ignitorParams, cache).ignitor,
                    release = this.release.buildIgnitor(ignitorParams, cache).ignitor,
                    semitones = this.semitones.buildIgnitor(ignitorParams, cache).ignitor,
                    sustain = this.sustain.buildIgnitor(ignitorParams, cache).ignitor,
                    attackCurve = this.attackCurve.adsrCurveKnob(ignitorParams, MOD_ENV_CURVE),
                    decayCurve = this.decayCurve.adsrCurveKnob(ignitorParams, MOD_ENV_CURVE),
                    releaseCurve = this.releaseCurve.adsrCurveKnob(ignitorParams, MOD_ENV_CURVE),
                )
                cache.combineMods(accumulatedMod, peMod, node = this)
            }
            return inner.buildIgnitor(ignitorParams, cache, combined)
        }

        is IgnitorDsl.PitchMod -> {
            val combined = cache.inRegion(null) {
                val userMod = this.mod.buildIgnitor(ignitorParams, cache).ignitor
                val ratioMod = deviationToRatioIgnitor(userMod)
                cache.combineMods(accumulatedMod, ratioMod, node = this)
            }
            return inner.buildIgnitor(ignitorParams, cache, combined)
        }

        is IgnitorDsl.PitchModSemitones -> {
            // GATE ROW `pitchModSemitones`: off at a leaf mod == 0, or non-finite (the bare voice, as accelerate and
            // the pitch envelope read theirs). A signal mod is never gated; its NaN sample reads as ratio 0.
            if (mod.gatedOff(ignitorParams = ignitorParams) { it == 0.0 }) {
                return inner.buildIgnitor(ignitorParams, cache, accumulatedMod)
            }

            val combined = cache.inRegion(null) {
                val userMod = this.mod.buildIgnitor(ignitorParams, cache).ignitor
                val ratioMod = semitonesToRatioIgnitor(userMod)
                cache.combineMods(accumulatedMod, ratioMod, node = this)
            }
            return inner.buildIgnitor(ignitorParams, cache, combined)
        }

        is IgnitorDsl.Fm -> {
            // GATE ROW `fm`: off at a leaf depth == 0, or non-finite (the runtime reads that as 0). Not <= 0: a
            // negative depth renders. Gated, the modulator is not built, so its release tail is not counted.
            if (depth.gatedOff(ignitorParams = ignitorParams) { it == 0.0 }) {
                return carrier.buildIgnitor(ignitorParams, cache, accumulatedMod)
            }

            // Decision D1 (pitch pipeline step 3b): every pitch mod that reaches the carrier reaches the modulator too,
            // so the operator moves as one and the ratio stays exact. The modulator builds under the outer mod,
            // read through a [CarrierFreqMod] at the carrier's frequency (its KDoc says why; one per fm node and
            // outer mod). A pitch node means what it wraps (the placement rule, maintainer, 2026-10-09): one on
            // the carrier only does not reach the modulator, one on the modulator stays the modulator's own.
            val modulatorPitch = if (accumulatedMod != null) cache.carrierFreqMod(node = this, mod = accumulatedMod) else null
            val modulatorBuilt = cache.inRegion(null) { modulator.buildIgnitor(ignitorParams, cache, modulatorPitch) }
            val combined = cache.inRegion(null) {
                val fmMod = FmModIgnitor(
                    modulator = modulatorBuilt.ignitor,
                    ratio = this.ratio.buildIgnitor(ignitorParams, cache).ignitor,
                    depth = this.depth.buildIgnitor(ignitorParams, cache).ignitor,
                    attack = this.attack.buildIgnitor(ignitorParams, cache).ignitor,
                    decay = this.decay.buildIgnitor(ignitorParams, cache).ignitor,
                    sustain = this.sustain.buildIgnitor(ignitorParams, cache).ignitor,
                    release = this.release.buildIgnitor(ignitorParams, cache).ignitor,
                    freq = this.freq.buildIgnitor(ignitorParams, cache).ignitor,
                    modulatorPitch = modulatorPitch,
                )
                cache.combineMods(accumulatedMod, fmMod, node = this)
            }
            val carrierBuilt = carrier.buildIgnitor(ignitorParams, cache, combined)
            // The modulator is not on the amplitude spine, but the old `maxReleaseSec` counted it
            // (`maxOf(carrier, modulator)`). Keep counting it: over-counting only over-allocates
            // lifetime, whereas dropping it would silently shorten voices that render fine today.
            return carrierBuilt.copy(
                releaseTailSec = maxTail(a = carrierBuilt.releaseTailSec, b = modulatorBuilt.releaseTailSec),
            )
        }

        else -> { /* fall through to cache+memoize path */
        }
    }

    // ── A gated-off AMPLITUDE stage IS its inner (audit L5-04): asked here, in front of the cache, as the pitch arms
    //    above are, so the node takes no cache entry, no `buildRaw` and no copy of its inner's answer; the inner is
    //    built with the unchanged mod, exactly where `buildRaw` built it (a leaf query draws nothing). The rows are
    //    `gatedOffInner`'s. A switched-off envelope is its inner too, plus the release tail it still reports. ──
    val offInner = gatedOffInner(ignitorParams = ignitorParams)

    if (offInner != null) {
        return offInner.buildIgnitor(ignitorParams, cache, accumulatedMod)
    }

    if (this is IgnitorDsl.Adsr && on.switchedOff(ignitorParams = ignitorParams)) {
        val built = inner.buildIgnitor(ignitorParams, cache, accumulatedMod)
        val tail = release.offEnvelopeTail(ignitorParams = ignitorParams)

        return if (tail == null) built else built.copy(releaseTailSec = maxTail(a = built.releaseTailSec, b = tail))
    }

    // ── Everything else: identity-cache + MemoizingIgnitor wrap. ──
    return cache.getOrPut(this, accumulatedMod) {
        val raw = buildRaw(ignitorParams, cache, accumulatedMod)
        val ignitor = raw.ignitor
        // A FOLDED Detune hands back its child's already-memoized ignitor — wrapping it again
        // would stack a second per-block cache on the same node (double delegation, one more
        // allocation per note-on). Aliasing the child's memo is correct because it behaves
        // exactly like sharing the child directly: a later reference to either node
        // incConsumers() the ONE memo, and if a caller ever presents a different freq (the fm
        // MODULATOR door can — E8), the memo's freq key keeps it honest, same as any share.
        // The memo's freq key is resolved at the first share (`IgnitorBuildCache.onShared`).
        raw.copy(ignitor = if (ignitor is MemoizingIgnitor) ignitor else MemoizingIgnitor(ignitor))
    }
}

/**
 * The mod a pitch-mod [node] hands down to the child it bends: its own [newMod] times the [existing] mods of the pitch-mod
 * nodes around it, behind ONE [MemoizingIgnitor] that caches per block (review round 1, B-1). Every pitched source
 * under the node applies the mod ([applyMod]), and without the memo each one generated it: a vibrato's LFO, an fm
 * modulator and any LFO in their knobs advanced once per SOURCE per block (a vibrato over two pitched sources ran at
 * twice its rate, each source on alternate blocks). It caches even for a single source: the copy writes the same
 * samples the delegate would, and counting readers to skip it cost more code than the copy costs time (review round 2).
 *
 * The memo drops its freq key when the node's knobs read no `Freq` and neither does [existing]: a detuned source
 * under the mod calls it at another freq. A mod whose knobs read `Freq` (FM, whose `freq` defaults to the note, or a
 * vibrato whose depth reads `Ignitor.freq()`) keeps the key: sources at one pitch share it, a source detuned under it
 * renders it again (the second residue of KLANG-00278 (shared modulator memo rate)).
 */
private fun IgnitorBuildCache.combineMods(existing: Ignitor?, newMod: Ignitor, node: IgnitorDsl): Ignitor {
    val memo = MemoizingIgnitor(if (existing != null) existing * newMod else newMod)
    // A [CarrierFreqMod] (the mod above an fm, as the fm's modulator reads it) ignores the frequency it is called with,
    // so it is freq-invariant for one pin, one carrier pitch: without this clause a pitch node inside a modulator kept
    // its freq key and rendered twice per block over a forking detune (step 3b, review round 1, A MAJOR 1). Not across
    // a re-pin within the block: in the author rule's shape (an fm whose carrier holds two pitches) under a mod that
    // reads the note, the second pitch's modulator reads the first pitch's outer mod (its KDoc; review round 2, MINOR 1).
    val outerInvariant = existing == null || existing is CarrierFreqMod || (existing is MemoizingIgnitor && existing.freqInvariant)
    // The knobs are every child but the first: every pitch-mod node lists the child it bends (`inner`, FM's
    // `carrier`) first. By position, not identity: a knob may be the inner node itself (`x.pitchMod(x)`).
    val children = node.childNodes()
    val knobsReadFreq = (1 until children.size).any { usesMusicalFreq(children[it]) }

    if (outerInvariant && !knobsReadFreq) {
        memo.markFreqInvariant()
    }

    memo.cachePerBlock(blockFrames)

    return memo
}

private fun applyMod(source: Ignitor, mod: Ignitor?): Ignitor =
    if (mod != null) ModApplyingIgnitor(inner = source, mod = mod) else source

// ═════════════════════════════════════════════════════════════════════════════════════════════
// The build-time GATE (KLANG-00210 (signal flow redesign) section 5, phase 3 step 2)
// ═════════════════════════════════════════════════════════════════════════════════════════════

/**
 * **THE RULE.** At voice build, a stage whose gating knob is a build-time constant and resolves
 * to the UNSET sentinel or to that stage's OFF value is NOT BUILT: the arm returns the inner.
 * A knob that is not a build-time constant (an LFO on the amount) stays unconditional, because it
 * can move within a note and no single build-time answer is correct for the whole note.
 *
 * Why it exists: a slotted tail (phase 3's `classic()`) declares every stage of the retired voice
 * strip, and a pattern writes two of them. Without the gate the other seven each pay a scratch
 * render and a buffer copy per block per voice at their off value, and a nine-stage tail with
 * nothing written costs more than ten times a bare saw. With the gate a plain `sound("saw")` IS a
 * bare saw. The measurements have ONE home, the gate's entry of 2026-09-20 in
 * `audio/ref/memory-history.md`, so that a re-measurement never has to be chased through comments.
 *
 * **It is also a NaN GUARDRAIL, and that is the half a reviewer must not weaken.** `SLOT_UNSET`
 * is `Double.NaN`, and the [IgnitorDsl.Param] leaf above reads a NON-FINITE OVERRIDE as unset and
 * hands back the slot's DEFAULT, so a slot whose default IS the sentinel resolves to NaN at the
 * leaf, and nothing downstream of it is a second line of defence (a NaN cutoff is substituted by
 * `bilinearK`'s guard, a NaN amount multiplies straight through). The `!isFinite()` arm below is
 * what keeps that NaN out of the DSP, for EVERY gated stage and without a per-stage rule, which
 * is why it sits here and not in each arm's own comparison. `IgnitorGateSpec` pins it.
 *
 * **Restricted to the two LEAVES on purpose.** The query has to be answered BEFORE the stage is
 * built, and building a knob subtree in order to ask it would move that subtree's BUILD-TIME rng
 * draws in front of the inner's. Several nodes take theirs in a property initialiser, which is
 * construction: `crackle` seeds its chaotic map with two, `perlin` and `berlin` a permutation
 * table and a start position, and the sample ignitor's `AnalogDrift` lane three. Moving those is
 * the same class of hazard step 1 found in `perVoiceCutoffOffsetMul`, and it is silent (the other
 * sources capture the stream and draw at GENERATE time instead, where build order cannot reach
 * them). A [IgnitorDsl.Param] or [IgnitorDsl.Constant] leaf provably draws nothing, needs no cache
 * entry and is the exact shape the plan's rule names. `controlRateValueOrNull` would fold
 * pointwise EXPRESSIONS over those leaves too, which is strictly stronger, but telling a draw-free
 * expression from a drawing one needs a new walker, so that strength stays unused here.
 *
 * **What the leaf restriction does NOT cover, stated because it is a real consequence and it was
 * chosen.** A gated-off stage is not built at all, so its SIBLING knobs are not built either: a
 * `perlin` in a gated filter's `q`, or in a gated tremolo's `rate`, no longer takes its build-time
 * draws, and every drawing node after it in the build order shifts. That is not the query's doing,
 * it is what "the stage does not exist" means. `IgnitorGateSpec` pins the chosen behaviour so
 * nobody "fixes" it by accident, and no tree in the corpus has a drawing sibling under a gated
 * stage (the whole-corpus render of 2026-09-20).
 *
 * Three options were on the table, not two, and this is the one taken:
 *  1. **Do not gate when a sibling could draw.** Rejected, and it is the worst of the three: a
 *     filter whose cutoff is UNSET would then be BUILT because its `q` happens to draw, and
 *     `bilinearK`'s guard would silently substitute 1 kHz. That is the step-1 defect on the stage
 *     the gate exists for.
 *  2. **Gate, but still build the knob subtrees in declaration order and discard them.** This
 *     reproduces the rng stream exactly, since the draws sit in property initialisers, and costs
 *     nothing per block. NOT taken, and not because it is free: `buildIgnitor` CACHES every
 *     non-leaf build, so a discarded knob subtree that is also referenced on the live spine (a
 *     `let`-bound LFO, which is how people write them) is reached a second time through
 *     `IgnitorBuildCache.getOrPut`, which calls `incConsumers()` and flips that node's
 *     [MemoizingIgnitor] from pure delegation to a per-block cache plus a buffer copy, for every
 *     block of the voice. It also reintroduces per-note-on allocation on the OFF path, which is
 *     the path the gate exists to make cheap. Worth revisiting in step 3, when every filter cutoff
 *     becomes an unset-default slot and the case stops being hypothetical.
 *  3. **Gate, and let the siblings go with the stage.** Taken. Simple, and the consequence is
 *     visible in a spec row rather than lurking.
 *
 * **A gated PITCH arm, two consequences more (pitch pipeline step 0, 2026-10-07).** Both follow
 * from the walk descending with the UNCHANGED mod, and both make the gated build equal the tree
 * without the node where the ungated build did not:
 *  - **The inner SHARES.** A built pitch arm builds its inner under a NEW mod (`combineMods` mints
 *    one per visit), so the inner's cache key differs from the same node built anywhere else.
 *    Gated, the inner hits the cache entry of the same node elsewhere under that mod: `s +
 *    s.vibrato(5, 0)` builds one `s`, read twice, exactly like `s + s` (D13: one `let` is one
 *    signal). For a source with per-instance dice (a supersaw, a pluck) two different copies
 *    become one doubled, measured +4.6 to +7.0 dB.
 *  - **The inner mods lose an outer FREQ KEY.** `combineMods` keeps a mod's freq key when its knobs
 *    read `Freq` (fm always does) and hands it to every pitch mod inside. Ungated, a detuned layer
 *    under the inner mod renders it twice per block; gated, once.
 * Accepted and named (coordinator, 2026-10-07). One qualification: the arm builds NOTHING, but a
 * build-time walk over the DSL still sees its knobs: the detune fold predicate (`usesMusicalFreq`)
 * reads a gated fm's `freq` and modulator, so a detune above it forks where the tree without the
 * node would fold. `IgnitorGateSpec` pins the two consequences.
 *
 * Cost: the query builds nothing and boxes nothing: it reads the DSL leaf ([leafKnobValue], the
 * one resolver the `Param` arm of [buildIgnitor] uses too). Until the audit (L5-04) it built the leaf
 * (`BuiltIgnitor`, `ParamIgnitor`, a boxed `Double`) about 25 times per classic voice, and the
 * amplitude rows asked it inside `buildRaw`, behind a cache entry; they are asked in front of the
 * cache now ([gatedOffInner]). Nothing here runs per block.
 *
 * @param isOff the stage's own off test, applied to a FINITE value only. The off values are one
 *   table and it lives in `audio/ref/off-values.md`; each call site below carries its row.
 */
private inline fun IgnitorDsl.gatedOff(
    ignitorParams: KlangMap<Double>?,
    isOff: (Double) -> Boolean,
): Boolean {
    if (!isLeafKnob()) {
        return false
    }

    val value = leafKnobValue(ignitorParams)

    return !value.isFinite() || isOff(value)
}

/** True for the two LEAVES a build-time knob query reads ([gatedOff] says why only these). */
private fun IgnitorDsl.isLeafKnob(): Boolean = this is IgnitorDsl.Param || this is IgnitorDsl.Constant

/**
 * A leaf knob's value for this note, read off the DSL leaf, nothing built: a [IgnitorDsl.Param]'s through
 * [resolvedValue], a [IgnitorDsl.Constant]'s own. Only for a node [isLeafKnob] says yes to; any other node reads NaN.
 */
private fun IgnitorDsl.leafKnobValue(ignitorParams: KlangMap<Double>?): Double = when (this) {
    is IgnitorDsl.Param -> resolvedValue(ignitorParams)
    is IgnitorDsl.Constant -> value
    else -> Double.NaN
}

/**
 * A slot's value for this note: the bag's override when it is finite, else the slot's default. THE one home of the
 * unset rule for a slot: the `Param` arm of [buildIgnitor] builds this value, and the gate's queries read it
 * ([leafKnobValue]).
 */
private fun IgnitorDsl.Param.resolvedValue(ignitorParams: KlangMap<Double>?): Double {
    val override = ignitorParams?.get(name)

    // NaN-guard on a value the author can write: a non-finite slot was never set.
    return if (override != null && override.isFinite()) override else default
}

/**
 * The knob's build-time value, or `null` when it is not a build-time constant and the stage must
 * therefore be built unconditionally. The leaf restriction and its reason live in [gatedOff].
 */
private fun IgnitorDsl.buildTimeKnobValue(ignitorParams: KlangMap<Double>?): Double? =
    if (isLeafKnob()) leafKnobValue(ignitorParams) else null

/**
 * The inner of an AMPLITUDE stage the gate switches off for this note, or null when the node is not one (audit L5-04:
 * asked in front of the build cache, so a gated-off stage costs its leaf query and nothing else). Each row is its line
 * of the off-value table, `audio/ref/off-values.md`. Not here: the pitch arms (gated in [buildIgnitor]'s pitch block),
 * the envelope (it still reports a tail, [buildIgnitor]), and the unity `mul` (it asks the BUILT survivor,
 * `survivesUnityFold`, so it stays in `buildRaw`).
 */
private fun IgnitorDsl.gatedOffInner(ignitorParams: KlangMap<Double>?): IgnitorDsl? = when (this) {
    // GATE ROW `the four SVF filters`: unset cutoff only. See `gatedOffWhenUnset`.
    is IgnitorDsl.Lowpass -> inner.takeIf { freq.gatedOffWhenUnset(ignitorParams) }
    is IgnitorDsl.Highpass -> inner.takeIf { freq.gatedOffWhenUnset(ignitorParams) }
    is IgnitorDsl.Bandpass -> inner.takeIf { freq.gatedOffWhenUnset(ignitorParams) }
    is IgnitorDsl.Notch -> inner.takeIf { freq.gatedOffWhenUnset(ignitorParams) }
    // GATE ROW `onepole`: at or below 0.0, or unset (see its arm in `buildRaw`).
    is IgnitorDsl.OnePoleLowpass -> inner.takeIf { freq.gatedOff(ignitorParams) { it <= 0.0 } }
    // GATE ROW `distort` (the fused node): at or below 0.0, or unset (see its arm in `buildRaw`).
    is IgnitorDsl.Distort -> inner.takeIf { amount.gatedOff(ignitorParams) { it <= 0.0 } }
    // GATE ROW `drive`: at or below 0.0, or unset (see its arm in `buildRaw`).
    is IgnitorDsl.Drive -> inner.takeIf { amount.gatedOff(ignitorParams) { it <= 0.0 } }
    // GATE ROW `crush`: below 1.0, or unset (see its arm in `buildRaw`).
    is IgnitorDsl.Crush -> inner.takeIf { bits.gatedOff(ignitorParams) { it < 1.0 } }
    // GATE ROW `coarse`: at or below 1.0, or unset (see its arm in `buildRaw`).
    is IgnitorDsl.Coarse -> inner.takeIf { factor.gatedOff(ignitorParams) { it <= 1.0 } }
    // GATE ROW `tremolo`: depth at or below 0.0, or unset (see its arm in `buildRaw`).
    is IgnitorDsl.Tremolo -> inner.takeIf { depth.gatedOff(ignitorParams) { it <= 0.0 } }
    // GATE ROW `shimmer` (audit L4-09): wet at or below 0.0, or unset. A fold: the node is a bit-exact bypass at a wet
    // of 0 or less (its C4 contract, and the Kotlin door `Ignitor.shimmer(wet: Double)` returns its input there), and
    // a non-finite wet mixes at the dry coefficient 1 and the wet 0 (`WetDryMix`), the dry alone. Gated, the node does
    // not allocate its grain ring (sized to its pitches since L5-03, up to 96,000 samples times the region's factor),
    // which it did at every note.
    is IgnitorDsl.Shimmer -> inner.takeIf { wet.gatedOff(ignitorParams) { it <= 0.0 } }
    else -> null
}

/**
 * The child a stage gated off for this note IS, or null when the stage is built or is no gated stage: the amplitude rows
 * ([gatedOffInner]), the switched-off envelope (`Adsr.on`) and the unity `mul` over a signal (`Times`, and the bare
 * `Affine` the optimizer folds `.mul(k)` into), each asked exactly as [buildIgnitor] and `buildRaw` ask it. For
 * `GraphCensus` (KLANG-00433 Decide 6), so its count of what a note builds keeps no second copy of the rows. The pitch
 * arms are not here (the census models them, `gatedPitchChild`). [isSignal] answers the unity row's survivor question,
 * which the build asks of the BUILT side (`survivesUnityFold`) and the census of the DSL (its `isScalar`).
 */
internal fun IgnitorDsl.gatedStageChild(ignitorParams: KlangMap<Double>?, isSignal: (IgnitorDsl) -> Boolean): IgnitorDsl? {
    val amplitude = gatedOffInner(ignitorParams = ignitorParams)

    if (amplitude != null) {
        return amplitude
    }

    return when (this) {
        is IgnitorDsl.Adsr -> inner.takeIf { on.switchedOff(ignitorParams = ignitorParams) }

        // The right side first, as `buildRaw` asks it: a unity right over a block-constant left is built, the left
        // side is not asked then
        is IgnitorDsl.Times -> when {
            right.gatedOffAtUnity(ignitorParams) -> left.takeIf(isSignal)
            left.gatedOffAtUnity(ignitorParams) -> right.takeIf(isSignal)
            else -> null
        }

        is IgnitorDsl.Affine -> inner.takeIf {
            IgnitorDsl.Affine.isAbsentAddend(pre) && IgnitorDsl.Affine.isAbsentAddend(add) &&
                mul.gatedOffAtUnity(ignitorParams) && isSignal(inner)
        }

        else -> null
    }
}

/**
 * The `vibrato` row of the gate: off at a FINITE off value only; a non-finite knob keeps the stage.
 *
 * **Why the vibrato differs from the other four pitch arms.** The gate reads a non-finite knob as
 * unset, and for most gated stages unset IS off (`mul` and the envelope's `on` are the other two
 * exceptions, for their own reasons). The vibrato reads a non-finite literal
 * depth as unset too, but unset there is the node's DEFAULT depth (`VIBRATO_SEMITONES`, stated once
 * in `PitchModDefaults.kt`; since pitch pipeline 7b the arm substitutes it at build,
 * [finiteLiteralOr], where the node it replaced read it per block with `finiteOr`), not 0. So a
 * non-finite depth renders a vibrato, and gating it off would change the sound instead of folding
 * a stage that writes exactly 1.0. Accelerate, the pitch envelope and FM read a non-finite switch
 * as 0, so for them [gatedOff]'s non-finite arm IS a fold. `pitchModSemitones` (7a) is off at a
 * non-finite literal too, but there the gate is NOT a fold: built, NaN and -Infinity read as the
 * ratio 0 and +Infinity as `SAFE_MAX` (its row in `audio/ref/off-values.md`). There is no NaN hazard
 * to guard here either: the runtime already substitutes. Decided 2026-10-07 (coordinator, pitch
 * pipeline step 0).
 */
private inline fun IgnitorDsl.gatedOffWhenFinite(
    ignitorParams: KlangMap<Double>?,
    isOff: (Double) -> Boolean,
): Boolean {
    val value = buildTimeKnobValue(ignitorParams) ?: return false

    return value.isFinite() && isOff(value)
}

/**
 * A vibrato knob, built; a LITERAL ([IgnitorDsl.Param] or [IgnitorDsl.Constant] leaf) that is not finite builds the
 * node's default [fallback] instead (pitch pipeline 7b). The vibrato read a non-finite rate or depth as its default
 * before it was composed (`finiteOr`, once per block), and its gate keeps a non-finite literal depth BUILT for that
 * reason ([gatedOffWhenFinite]); the composition reads its knobs per sample and has no such read, so the literal case
 * keeps the default here, at build. A signal is built as it is (the edge rules: the `vibrato` row of
 * `audio/ref/off-values.md`). Leaf-only, so asking draws nothing ([gatedOff]'s KDoc).
 */
private fun IgnitorDsl.finiteLiteralOr(ignitorParams: KlangMap<Double>?, cache: IgnitorBuildCache, fallback: Double): Ignitor {
    val literal = buildTimeKnobValue(ignitorParams)

    if (literal != null && !literal.isFinite()) {
        return ConstantIgnitor(fallback)
    }

    return buildIgnitor(ignitorParams, cache).ignitor
}

/**
 * True when the vibrato builds its `range(from, to)` (pitch pipeline 7c); false at the default swing, which builds NO
 * range: both knobs LITERALS ([IgnitorDsl.Param] or [IgnitorDsl.Constant] leaves, a `classic()` slot included) that read
 * `VIBRATO_RANGE_FROM` and `VIBRATO_RANGE_TO` once a non-finite literal has taken its default. A built `range(-1, 1)` is
 * not the identity in floating point (`-1 + (x + 1) * 1` rounds), so this is what keeps the default on the unranged
 * vibrato's bits. When built, a non-finite literal bound reads as its default ([finiteLiteralOr], the vibrato's rule for
 * its other knobs); a signal is built as it is (the edge rules: the `vibrato` row of `audio/ref/off-values.md`).
 * Leaf-only, so asking draws nothing.
 */
private fun IgnitorDsl.Vibrato.hasBuiltRange(ignitorParams: KlangMap<Double>?): Boolean {
    val from = rangeFrom.buildTimeKnobValue(ignitorParams)?.let { if (it.isFinite()) it else VIBRATO_RANGE_FROM }
    val to = rangeTo.buildTimeKnobValue(ignitorParams)?.let { if (it.isFinite()) it else VIBRATO_RANGE_TO }

    return !(from == VIBRATO_RANGE_FROM && to == VIBRATO_RANGE_TO)
}

/**
 * The vibrato LFO's `phase` input (pitch pipeline 7c), built; null for a LITERAL ([IgnitorDsl.Param] or
 * [IgnitorDsl.Constant] leaf, a `classic()` slot included) of 0 or a non-finite one, which builds no input, so the
 * sine renders exactly as without the knob (the oscillators' `phase` reads a non-finite offset as 0 too, `PhaseOffset`).
 * Any other value or a signal is the sine's own `phase` input: the oscillators' unit and law, one word per concept.
 */
private fun IgnitorDsl.Vibrato.vibratoPhase(ignitorParams: KlangMap<Double>?, cache: IgnitorBuildCache): Ignitor? {
    val literal = phase.buildTimeKnobValue(ignitorParams)

    if (literal != null && (literal == 0.0 || !literal.isFinite())) {
        return null
    }

    return phase.buildIgnitor(ignitorParams, cache).ignitor
}

/**
 * The `mul` row of the gate: a factor of EXACTLY 1.0 is not built.
 *
 * **Unset is NOT off here, and that is the one deliberate asymmetry in the table.** Every other
 * gated knob steers a stage that would take a NaN into the DSP unguarded, which is why [gatedOff]
 * switches those off on any non-finite value. A multiply is different in both directions: its own
 * `safeOut` already turns a non-finite factor into an exact zero rather than into NaN, so there is
 * nothing to guard; and a multiply is ARITHMETIC, not a stage, so it also sits in parameter
 * positions where a non-finite coefficient is a value the graph is meant to sanitise, not an
 * absence (`AffineIgnitorSpec`'s non-finite rows and the C5 non-finite-q row pin exactly that).
 * The consequence for the slot side: a `mul` slot must default to a safe literal such as `1.0`,
 * never to `SLOT_UNSET`, or an unwritten one silences the voice. `Slots.pregain` does.
 *
 * The caller must also check [survivesUnityFold] on the side that would survive. See there.
 */
private fun IgnitorDsl.gatedOffAtUnity(ignitorParams: KlangMap<Double>?): Boolean {
    val value = buildTimeKnobValue(ignitorParams) ?: return false

    return value == 1.0
}

/**
 * May this built side survive a unity fold alone, with its multiply removed?
 *
 * Only if it is a SIGNAL. What the fold drops is the multiply's `safeOut`, and whether that scrub
 * was doing work depends entirely on where the multiply sits:
 *
 *  - in a PARAMETER position the survivor is a control-rate expression, and the scrub is the thing
 *    that keeps a non-finite coefficient inside the engine's range. `q = param("res", +Inf).mul(1)`
 *    resolved to `SAFE_MAX` and then to the filter's q ceiling; folded, it stays `+Inf` and lands
 *    on the q fallback instead. Do NOT fold.
 *  - on the AUDIO spine the survivor is an oscillator, a filter or an envelope, and the scrub only
 *    fires on a sample that is already NaN or past `SAFE_MAX`. Fold.
 *
 * **The second bullet is a claim about the ENGINE, not a hope, and it had to be made true.** Round
 * 2 of this step's review found the counter-example inside the same change: `AdsrIgnitor` is not
 * block-constant, so it folds, and a non-finite `sustain` or `expK` (a knob removed in step
 * 3c) used to multiply NaN into every sample. Before the fold `TimesIgnitor`'s scrub turned that into silence; after it the NaN
 * would travel, and "a later stage guards it" is false for a unity `mul` placed after an envelope
 * at the END of a tail (an authored `adsr(...).mul(slot)`; `classic()` itself places no pregain, and
 * the built-ins place theirs at the SOURCE, in front of every stage). The fix is at the source, in `AdsrIgnitor`'s own read (see
 * its `finiteOr`), not a clamp bolted back onto the multiply.
 *
 * **A rule for NEW nodes, not an audited invariant, and here is the known exception.** A node that
 * can emit a non-finite sample from finite input owes a substitution at its own read, the way the
 * envelope now does. The FEEDBACK sources do not obey it and must not be made to: `Pluck` and
 * `SuperPluck` write `delayLine[writePos] = filtered * feedbackVal` with `feedback` read raw off
 * `Slots.feedback`, so `ignp("feedback", 10)` diverges geometrically to an infinity and the fractional
 * read turns it into NaN. That divergence is authored character and the Motor stays raw, so the
 * rule is "a new node owes it", not "every node has it". `note("c3").sound("pluck").ignp("feedback", 10)`
 * is unguarded with or without this fold; what the fold contributes is that the built-ins' unity
 * `pregain` (placed on every built-in's source since phase 3 step 6) does not MASK it by scrubbing
 * the NaN to silence on its way out.
 *
 * `isBlockConstant` is exactly the parameter/signal distinction, structural and computed once at
 * construction: it is true for the leaves and for pointwise combinators over them, false for
 * everything that makes a signal. The pregain case (a saw, an adsr) folds; a coefficient never
 * does.
 *
 * The two doors differ here and it is deliberate: the hand-authoring `Ignitor.mul(Double)`
 * short-circuits at unity unconditionally, control-rate survivor included, because a Kotlin caller
 * writing a literal `1.0` has said "no multiply" rather than "a coefficient of one". The DSL door
 * cannot read intent that way, because the 1.0 it sees may be a slot nobody wrote.
 */
private fun Ignitor.survivesUnityFold(): Boolean = !isBlockConstant

/**
 * The gate for a stage whose only off state is an ABSENCE: the four filters. A lowpass at 20 kHz
 * is not "off", which is why the rule is "unset" and not a number. There is no numeric off short
 * of Nyquist, and picking one would silently delete a filter somebody meant.
 *
 * "Unset" here is ANY non-finite value, not only the `SLOT_UNSET` spelling: that is the house rule
 * for every wire number (`/dsl-design` section 4), and `SLOT_UNSET` is simply the value we WRITE.
 */
private fun IgnitorDsl.gatedOffWhenUnset(ignitorParams: KlangMap<Double>?): Boolean =
    gatedOff(ignitorParams) { false }


/**
 * The five cutoff-envelope knobs of a filter node, resolved at BUILD into the runtime's
 * [FilterEnvDef].
 *
 * **Why build time and not per block.** The retired voice strip also resolved its filter envelope
 * once per voice, at note-on, and the tree kept that contract, so a per-block read would be a new
 * capability. It is also what lets the depth stay
 * the envelope's SWITCH: `SvfIgnitor` decides `hasEnv` at construction and a whole branch of its
 * block loop with it.
 *
 * **Leaf-only, through [buildTimeKnobValue], and that is load-bearing for the rng.** A
 * [IgnitorDsl.Param] or [IgnitorDsl.Constant] leaf provably draws nothing, so asking these five
 * moves no draw. Anything else has no build-time answer and the knob's own default stands, which
 * is the same answer the house gives a non-finite value (`/dsl-design` section 4: a non-finite
 * wire number reads as unset). The fallbacks are the shared constants, the same ones the door
 * fills with and the same ones the voice strip's filter envelope used.
 *
 * **The DEPTH's fallback is 0, and that is a sharper edge than the other four.** A stage knob
 * that cannot be read falls back to a usable time; a depth that cannot be read falls back to the
 * OFF value, so `lowpass(800, x => x.env(Ignitor.param("e", 24).max(36)))` renders a static filter with no
 * warning at all. It is the honest answer here (an unreadable depth is not a depth) and the
 * alternative, substituting 7 semitones for an expression the author wrote, would invent a sweep
 * nobody asked for. Both filter-node KDocs say it out loud; the editor diagnostic of step 11 is
 * where it should become visible instead of silent.
 */
private fun filterEnvDef(
    env: IgnitorDsl,
    attack: IgnitorDsl,
    decay: IgnitorDsl,
    sustain: IgnitorDsl,
    release: IgnitorDsl,
    attackCurve: IgnitorDsl,
    decayCurve: IgnitorDsl,
    releaseCurve: IgnitorDsl,
    ignitorParams: KlangMap<Double>?,
): FilterEnvDef {
    val authoredDepth = env.filterEnvKnob(ignitorParams, 0.0)

    // THE SLOT-LAYER FILL (phase 3 step 5, maintainer 2026-09-25): an UNSET depth slot the bag did not
    // write takes the shared depth when any of the four STAGE knobs is written, the strip's `depth ?: 7`.
    // See `writtenIn` for what "written" means, and `slotLayerDepth` for the whole rule.
    val depth = slotLayerDepth(authoredDepth = authoredDepth, env = env, attack = attack, decay = decay, sustain = sustain, release = release, ignitorParams = ignitorParams)

    // The depth is the switch: with no sweep the four stage knobs are inert, and not reading
    // them keeps a filter without an envelope exactly as cheap to build as it was.
    if (depth == 0.0) {
        return FilterEnvDef.NONE
    }

    return FilterEnvDef(
        depth = depth,
        attack = attack.filterEnvKnob(ignitorParams, FILTER_ENV_ATTACK_SEC),
        decay = decay.filterEnvKnob(ignitorParams, FILTER_ENV_DECAY_SEC),
        sustain = sustain.filterEnvKnob(ignitorParams, FILTER_ENV_SUSTAIN_LEVEL),
        release = release.filterEnvKnob(ignitorParams, FILTER_ENV_RELEASE_SEC),
        // Index knobs since step 3c, read the same leaf-only way: no build, no draw.
        attackCurve = attackCurve.adsrCurveKnob(ignitorParams, MOD_ENV_CURVE),
        decayCurve = decayCurve.adsrCurveKnob(ignitorParams, MOD_ENV_CURVE),
        releaseCurve = releaseCurve.adsrCurveKnob(ignitorParams, MOD_ENV_CURVE),
    )
}

/**
 * **The compound fill for the filter envelope, answered at the SLOT layer** (phase 3 step 5; decided by
 * the maintainer 2026-09-25, `audio/ref/off-values.md`'s neighbourhood). The rule's
 * text has one home, `/dsl-design` section 4; this is what a SLOTTED filter does under it.
 *
 * A slotted filter (`classic()`'s) never calls the door per note, so the door's fill, which reads
 * "named against null" at call time, never happens. The same question is asked here one layer down,
 * against the note's bag: when the depth knob is an UNSET slot (a [IgnitorDsl.Param] whose DEFAULT is
 * non-finite, the `SLOT_UNSET` sentinel `classic()` places, and which the bag did NOT write) and ANY of
 * the four stage knobs is a `Param` the bag DID write, the depth is [FILTER_ENV_DEPTH_SEMITONES]
 * instead of "no envelope". It carries over the retired strip's `depth ?: 7`, reached from a
 * pattern that writes only `lpf.attack`.
 *
 * What does NOT switch it on, each pinned by a row of `FilterSlotLayerFillSpec`:
 *  - a WRITTEN depth, an explicit 0 included: an explicit value is never overwritten by a fill (the
 *    retired strip kept `lpf(env = 0)` static too);
 *  - an AUTHORED depth default, 0 included: `Ignitor.param("e", 0)` is the author saying "no sweep", and an
 *    authored default is never filled (round 1 of step 5's review found the first cut filling it);
 *  - an authored stage default alone: a stage `Param` whose default is a real number but that the bag
 *    did not write (`Ignitor.param("fa", 0.02)`) is not "written";
 *  - a non-finite value in the bag: it reads as unset, as it does at the `Param` leaf;
 *  - a CONSTANT depth: a door-filled or an authored constant is an explicit value, never a question.
 *
 * Five map lookups per filter per note-on at most, and nothing per block.
 */
private fun slotLayerDepth(
    authoredDepth: Double,
    env: IgnitorDsl,
    attack: IgnitorDsl,
    decay: IgnitorDsl,
    sustain: IgnitorDsl,
    release: IgnitorDsl,
    ignitorParams: KlangMap<Double>?,
): Double {
    // Only an UNSET depth slot is a question: a `Param` whose DEFAULT is the non-finite sentinel,
    // as `classic()` places it, and which the bag did not write. An authored default (0 or any other
    // number) and a written value are answers already. (An unset, unwritten slot always resolves to
    // 0 here, `filterEnvKnob`'s fallback, so no separate "depth is 0" test is needed.)
    if (env !is IgnitorDsl.Param || env.default.isFinite() || env.writtenIn(ignitorParams)) {
        return authoredDepth
    }

    val aStageIsWritten = attack.writtenIn(ignitorParams) || decay.writtenIn(ignitorParams) ||
        sustain.writtenIn(ignitorParams) || release.writtenIn(ignitorParams)

    return if (aStageIsWritten) FILTER_ENV_DEPTH_SEMITONES else authoredDepth
}

/**
 * Is this knob WRITTEN by the note: a [IgnitorDsl.Param] whose name the bag holds a FINITE value for.
 * Finite-in-the-bag only (maintainer, 2026-09-25): an authored default never counts, and a non-finite
 * value is unset, the rule the `Param` leaf applies to every slot.
 */
private fun IgnitorDsl.writtenIn(ignitorParams: KlangMap<Double>?): Boolean =
    this is IgnitorDsl.Param && ignitorParams?.get(name)?.isFinite() == true

/** One cutoff-envelope knob: its build-time value, or [fallback] when it has none. See [filterEnvDef]. */
private fun IgnitorDsl.filterEnvKnob(
    ignitorParams: KlangMap<Double>?,
    fallback: Double,
): Double = buildTimeKnobValue(ignitorParams)?.takeIf { it.isFinite() } ?: fallback

// ── The knobs read ONCE at voice build (phase 3 step 3b, 2026-09-25) ──
//
// A waveshaper's shape, a region's factor, and a tremolo's shape are chosen once per note, as
// they always were: the shaper and the region's oversampler are built with the stage, and the shape picks the
// LFO's oscillator. They are knobs so that `classic()` can fill
// them from slots. Each is read the leaf-only way [filterEnvDef] reads its knobs: a `Param` or
// `Constant` leaf gives its value, and anything else has no build-time answer, takes the knob's
// default and is NOT BUILT, so asking moves no rng draw. None of them is a gate: they choose HOW a
// stage renders, never WHETHER it exists.

/**
 * The waveshaper a `shape` knob selects: `DistortionShapes.indexAt`'s rule, so a non-finite,
 * negative or past-the-end index is `soft`, as an unknown name is. A non-leaf is `soft`.
 */
private fun IgnitorDsl.distortionShapeKnob(ignitorParams: KlangMap<Double>?): DistortionShape =
    distortionShapeAt(buildTimeKnobValue(ignitorParams) ?: DistortionShapes.SOFT_INDEX.toDouble())

/**
 * The oversampler STAGES a region's factor knob asks for, through the one conversion
 * ([Oversampler.factorOf], then [Oversampler.factorToStages]): a factor of 1 or less, a non-finite
 * one and a non-leaf are all 0 stages, no region.
 */
private fun IgnitorDsl.oversampleStagesKnob(ignitorParams: KlangMap<Double>?): Int =
    Oversampler.factorToStages(Oversampler.factorOf(buildTimeKnobValue(ignitorParams) ?: 0.0))

/**
 * The cascade count a filter's `passes` knob asks for (phase 3 step 5, the `lpf.passes` / `hpf.passes`
 * slots of `classic()`): through [coercePasses], the one coercion, so it ROUNDS, bounds to
 * 1..`FILTER_MAX_PASSES` and reads a non-finite value as one pass, exactly as the retired strip read sprudel's
 * `lpf(passes = ...)`. A non-leaf has no build-time answer and is one pass.
 */
private fun IgnitorDsl.passesKnob(ignitorParams: KlangMap<Double>?): Int =
    coercePasses(buildTimeKnobValue(ignitorParams) ?: 1.0)

/** The LFO waveform a tremolo `shape` knob selects, as its index in [LfoShapes] (`indexAt`'s rule); a non-leaf is `sine`. */
private fun IgnitorDsl.lfoShapeIndexKnob(ignitorParams: KlangMap<Double>?): Int =
    LfoShapes.indexAt(buildTimeKnobValue(ignitorParams) ?: LfoShapes.SINE_INDEX.toDouble())

/**
 * The tremolo's LFO: the oscillator of the shape at [lfoShapeIndex] (an index into [LfoShapes.names]),
 * running at [rate] with no analog drift. The square, sawtooth and ramp get a soft edge of
 * [TREMOLO_EDGE_SECONDS] (`flankSamples` on the square, `resetSamples` on the other two); the sine and
 * the triangle have no edge. The edges are the plain shape (`bandLimit = false`): an edge thousands of samples long needs
 * no box, and the LFO stays what it was. Shielded from pitch modulation: a vibrato on the voice must not move it.
 */
private fun tremoloLfo(lfoShapeIndex: Int, rate: Ignitor, sampleRate: Int): Ignitor {
    val analog = ConstantIgnitor(0.0)
    val edgeSamples = TREMOLO_EDGE_SECONDS * sampleRate

    // Each catalogue name picks its oscillator (the LFO shape `triangle` is the oscillator `tri`); `sine` is also
    // every index `indexAt` falls back to.
    val lfo = when (LfoShapes.names[lfoShapeIndex]) {
        "triangle" -> Ignitors.tri(freq = rate, analog = analog)
        "square" -> Ignitors.pulze(freq = rate, duty = ConstantIgnitor(0.5), analog = analog, flankSamples = edgeSamples, bandLimit = false)
        "sawtooth" -> Ignitors.saw(freq = rate, analog = analog, resetSamples = edgeSamples, bandLimit = false)
        "ramp" -> Ignitors.ramp(freq = rate, analog = analog, resetSamples = edgeSamples, bandLimit = false)
        else -> Ignitors.sine(freq = rate, analog = analog)
    }

    return ModBlockingIgnitor(lfo)
}

/**
 * The tremolo's gain: [tremoloLfo] mapped by `range(1 - depth, 1)`, so the gain is `1 - depth * (1 - level)` with
 * `level = (osc + 1) / 2`. The `Tremolo` arm multiplies it into the signal. The rate is read per block (the
 * oscillator's frequency); a block-constant depth per block, a signal depth per sample (`range`'s signal-bound path).
 *
 * Every depth is floored at 0 (`1 - max(depth, 0)`), so any depth at or below 0 passes the signal unchanged
 * (the gain is exactly 1), whatever spelled it: a leaf the gate did not catch, arithmetic, a signal, a variant, a
 * hint. For a block-constant depth the floor and `1 - depth` fold to one value per block and `range` keeps its
 * constant-bound path.
 *
 * **A voice-constant depth (a slot leaf or a literal, the `classic()` tremolo) is folded HERE, at build, into one
 * [ConstantIgnitor]** (engine follow-up 31, 2026-10-15): the same two laws on the same operands (`maxLaw`, then
 * `minusLaw`, what `MaxIgnitor` and `MinusIgnitor` compute per block), so the gain is bit for bit the same. Kept for
 * V8: built as nodes, `range` read the bound through `MinusIgnitor.controlRateValue`, which called
 * `MaxIgnitor.controlRateValue` at a site V8 left out of the voice's inlining budget, and the non-integral floored
 * depth crossed it as a heap number every block. Do not unfold it. Any other depth (a signal, arithmetic, a
 * variant) keeps the nodes.
 */
internal fun tremoloGain(rate: Ignitor, depth: Ignitor, lfoShapeIndex: Int, sampleRate: Int): Ignitor {
    val from = if (depth is ParamIgnitor || depth is ConstantIgnitor) {
        ConstantIgnitor(minusLaw(a = 1.0, b = maxLaw(a = depth.controlRateValue(0.0), b = 0.0)))
    } else {
        ConstantIgnitor(1.0).minus(depth.max(ConstantIgnitor(0.0)))
    }

    return tremoloLfo(lfoShapeIndex = lfoShapeIndex, rate = rate, sampleRate = sampleRate).range(from = from, to = ConstantIgnitor(1.0))
}

/**
 * The tremolo's gain with its swing placed by `range(from, to)` (the node's `rangeFrom` / `rangeTo`, in the -1..1
 * language of the Ignitor `range`): the LFO's -1 maps to `1 + depth * from`, its +1 to `1 + depth * to`, so the gain
 * is `1 + depth * m` with `m` the LFO laid onto from..to. The depth is floored at 0 as in [tremoloGain]; the range is
 * raw (no clamp, `(0, 2)` swings twice the depth upward). The `Tremolo` arm calls this only off the default
 * `(-1, 0)`, which builds [tremoloGain] itself, the classic computation bit for bit.
 */
internal fun tremoloGainInRange(
    rate: Ignitor, depth: Ignitor, from: Ignitor, to: Ignitor, lfoShapeIndex: Int, sampleRate: Int, blockFrames: Int,
): Ignitor {
    val max = depth.max(ConstantIgnitor(0.0))
    // Both bounds read the floored depth: a signal depth is floored once per block and shared (a memo of two readers).
    val floored = if (max.isBlockConstant) max else MemoizingIgnitor(max).also { it.incConsumers(blockFrames) }
    val one = ConstantIgnitor(1.0)

    return tremoloLfo(lfoShapeIndex = lfoShapeIndex, rate = rate, sampleRate = sampleRate).range(from = one + floored * from, to = one + floored * to)
}

/**
 * The curve an envelope's curve knob selects (phase 3 step 3c): `AdsrCurves.curveAt`'s rule, so a
 * non-finite, negative or past-the-end index is [fallback], as a non-leaf is. The fallback is the
 * reading envelope's OWN default: [AdsrCurve.Default] on the chain `adsr`, `MOD_ENV_CURVE` on the
 * filter and pitch envelopes.
 */
private fun IgnitorDsl.adsrCurveKnob(
    ignitorParams: KlangMap<Double>?,
    fallback: AdsrCurve,
): AdsrCurve = buildTimeKnobValue(ignitorParams)?.let { AdsrCurves.curveAt(it, fallback) } ?: fallback

/**
 * The envelope row of the gate: the ADSR's `on` switch is OFF only when it is a build-time leaf at
 * exactly `0.0` (either sign). **Unset is NOT off**, the second asymmetry in the table after `mul`:
 * a non-finite value, a non-zero value and a non-leaf all leave the envelope ON, because the classic
 * envelope is built by default and only an explicit `adsrOff` switches it off. Exactly `0.0` rather
 * than `<= 0.0` because this is a FLAG, not an amount: the house flag rule is "non-zero is on"
 * (`coerceFlag` on the script door, `isTruthy` in sprudel), so a negative value is on there too.
 */
private fun IgnitorDsl.switchedOff(ignitorParams: KlangMap<Double>?): Boolean {
    val value = buildTimeKnobValue(ignitorParams) ?: return false

    return value == 0.0
}

/**
 * The release tail a switched-OFF envelope still reports, so the voice keeps the lifetime the
 * envelope would have given it (as the strip's `adsrOff` did).
 *
 * Leaf-only, the build-time knobs' rule, and it differs from the ON path in one case on purpose.
 * The ON path asks the BUILT release (`controlRateValueOrNull`), which also folds a pointwise
 * expression over leaves (`pRel.mul(2)`). An OFF envelope builds no knob subtree, and building the
 * release only to ask it would take that subtree's rng draws and register it in the build cache
 * (the gate's recorded hazard, `gatedOff`'s KDoc), so a NON-LEAF release on an off envelope reports
 * no tail: the voice then lives as long as the rest of the voice says. `classic()` places a slot, a
 * leaf, so the case that matters for step 6 is covered. A non-finite release reports none either,
 * the ON path's rule.
 */
private fun IgnitorDsl.offEnvelopeTail(ignitorParams: KlangMap<Double>?): Double? =
    buildTimeKnobValue(ignitorParams)?.takeIf { it.isFinite() }

/**
 * The filter's per-voice humanization, or null when the node does not carry it.
 *
 * The DRAW ORDER lives in [buildFilterHumanization]; this function only resolves the `analog`
 * amount that decides whether anything is drawn at all, and it resolves it the same leaf-only
 * way [filterEnvDef] resolves its knobs, so asking the question moves no draw either. A
 * modulated `analog` therefore humanizes nothing: there is no build-time answer, and the retired strip
 * had no such case to match (its `analog` was one number off the voice's bag).
 *
 * A GATED-OFF filter never reaches here, which is the rule "the stage does not exist" applied to
 * its draws as well: the gate's arm returns the inner before this runs.
 */
private fun IgnitorDsl.filterHumanization(
    humanize: Boolean,
    ignitorParams: KlangMap<Double>?,
    cache: IgnitorBuildCache,
): FilterHumanization? {
    if (!humanize) {
        return null
    }

    val analogValue = buildTimeKnobValue(ignitorParams) ?: 0.0

    return buildFilterHumanization(analog = analogValue, sampleRate = cache.sampleRate, blockFrames = cache.blockFrames, rng = cache.random)
}

/**
 * Builds the raw (non-memoised) Ignitor for a non-pitch-mod, non-leaf DSL node.
 *
 * Source nodes apply [accumulatedMod] via [ModApplyingIgnitor].
 * Insert effects, binary ops, and other wrappers pass [accumulatedMod] through to their children.
 *
 * Also reports the subtree's release tail (see [BuiltIgnitor]), absorbed from signal-path children
 * only. The absorb happens inside the local `withMod` helper, not per arm.
 */
private fun IgnitorDsl.buildRaw(
    ignitorParams: KlangMap<Double>?,
    cache: IgnitorBuildCache,
    accumulatedMod: Ignitor?,
): BuiltIgnitor {
    // Release tails are absorbed from the SIGNAL SPINE only, and the split already exists in every
    // arm below: `withMod()` marks a signal-carrying edge (pitch mod propagates along it), `noMod()`
    // a parameter position. Doing the absorb HERE, once, means no arm has to remember and a new node
    // type cannot forget. Accepted rough edge: seven arms treat a parameter operand as signal for
    // pitch-mod reasons (Pow.exp, Div/Mod.right, Clamp/Range bounds, Lerp.t, Select.cond), so their
    // tails are absorbed too. That over-counts, which only over-allocates lifetime — harmless, and
    // the opposite direction (under-counting) is what truncates.
    var spineTail: Double? = null

    // Does this subtree gate its own OUTPUT (see [BuiltIgnitor.gatesOutput])? Absorbed along the same
    // signal edges as the tail, for the same reason: a tremolo in a PARAMETER position (an LFO on a
    // cutoff) silences nothing. The seven over-counting arms named above over-count here too, which
    // only switches the silence culler off for a voice that did not need it: harmless.
    var spineGatesOutput = false

    // Does THIS node end the voice in a built amplitude envelope (see [BuiltIgnitor.endsInEnvelope])?
    // Set by the `Adsr` arm when it builds, and by a stage that is NOT built (a gate row) from its
    // inner, because such a node IS its inner. Never absorbed from a child of a built stage: an
    // envelope under a later stage does not end the voice.
    var builtEnvelope = false

    // The last child `withMod` built, so a pass-through can hand its answer on.
    var lastChildEndsInEnvelope = false

    // How late the signal spine is, exact (see [BuiltIgnitor.latencySamples]): the latest of the signal children,
    // absorbed along the same edges as the tail, plus what THIS node adds ([ownLatency], set by the region arm).
    // It starts at minus infinity, so the first timed child sets it and a negative latency (a source inside a region,
    // earlier than the region's input) is kept; read as 0 with no timed signal child. Not a second flag beside it: every
    // local the helpers here capture is a heap cell per node built (a `var spineSeen` cost about 190 B per voice on the
    // JVM and 380 B on V8, the allocation check's note cases, 2026-11-04).
    var spineLatency = Double.NEGATIVE_INFINITY
    var ownLatency = 0.0

    // Which oversamplers the signal spine ran through (see [BuiltIgnitor.oversamplers]): merged from the same signal
    // children, plus THIS node's own ([ownOversampler], its stage count, set by the region arm; 0 for none).
    var spineOversamplers: List<Int>? = emptyList()
    var ownOversampler = 0

    /** [withMod] with the child's whole answer, for an arm that needs more than its signal (the `Parallel` arm). */
    fun IgnitorDsl.withModBuilt(mod: Ignitor? = accumulatedMod): BuiltIgnitor {
        val built = buildIgnitor(ignitorParams, cache, mod)
        spineTail = maxTail(a = spineTail, b = built.releaseTailSec)
        spineGatesOutput = spineGatesOutput || built.gatesOutput
        lastChildEndsInEnvelope = built.endsInEnvelope
        // A block-constant child (a constant, a slot, a constant expression) has no time: it takes no part, so its 0 does
        // not hide a source's earlier latency inside a region.
        if (!built.ignitor.isBlockConstant) {
            spineLatency = maxOf(spineLatency, built.latencySamples)
        }
        spineOversamplers = mergeOversamplers(a = spineOversamplers, b = built.oversamplers)
        return built
    }

    fun IgnitorDsl.withMod(mod: Ignitor? = accumulatedMod): Ignitor = withModBuilt(mod).ignitor

    /** A node that IS its inner (the detune's two branches), [BuiltIgnitor.endsInEnvelope] included. */
    fun IgnitorDsl.passThrough(): Ignitor {
        val ignitor = withMod()
        builtEnvelope = lastChildEndsInEnvelope

        return ignitor
    }

    fun IgnitorDsl.noMod(): Ignitor = buildIgnitor(ignitorParams, cache).ignitor

    /**
     * An oscillator's `phase` input: null for the literal 0 (the default), so the oscillator builds no [PhaseOffset]
     * and renders exactly as before the knob existed; anything else is built like every other parameter, last.
     */
    fun IgnitorDsl.phaseInput(): Ignitor? = if (this == IgnitorDsl.Constant(0.0)) null else noMod()

    /**
     * Builds a PITCHED source: applies [accumulatedMod] as before when the source's own `freq`
     * slot is musically derived, and otherwise shields it from pitch modulation entirely
     * ([ModBlockingIgnitor]).
     *
     * Ledger W13. `usesMusicalFreq` is the same predicate D13's detune fold uses, but asked of the
     * oscillator's OWN freq slot rather than of a whole subtree — that per-source question is
     * exactly what W13 flagged as missing. A detuned arm still answers yes (its freq is the `Freq`
     * leaf, forked under a detune context), so vibrato keeps moving detuned voices; a hand-rolled
     * `Ignitor.sine(5)` LFO answers no, and so does a fixed-pitch body resonance.
     *
     * Every pitched source arm below goes through here. A new oscillator that calls the bare
     * [applyMod] instead silently reopens W13 — [ModBlockingIgnitor]'s KDoc is the forcing note.
     */
    fun pitchedSource(freq: IgnitorDsl, source: Ignitor): Ignitor {
        if (!cache.usesMusicalFreq(freq)) {
            return ModBlockingIgnitor(source)
        }

        return applyMod(source, accumulatedMod)
    }

    // The amplitude GATE ROWS named at the arms below are asked in front of the build cache (`gatedOffInner`, the
    // envelope's switch in `buildIgnitor`, audit L5-04): an arm here builds its stage ON. Only the unity `mul` is
    // asked here, because it needs the built survivor.
    val ignitor = when (this) {
        is IgnitorDsl.Param, is IgnitorDsl.Constant, is IgnitorDsl.Freq, is IgnitorDsl.Progress, is IgnitorDsl.Elapsed ->
            error("Leaf DSL nodes must be built in buildIgnitor, not buildRaw")

        is IgnitorDsl.Vibrato, is IgnitorDsl.Accelerate, is IgnitorDsl.PitchEnvelope, is IgnitorDsl.Fm, is IgnitorDsl.PitchMod,
        is IgnitorDsl.PitchModSemitones ->
            error("Pitch-mod DSL nodes must be absorbed in buildIgnitor, not buildRaw")

        is IgnitorDsl.Variants ->
            error("Variants DSL nodes must be absorbed in buildIgnitor, not buildRaw")

        is IgnitorDsl.OptimizerHint ->
            error("OptimizerHint DSL nodes must be absorbed in buildIgnitor, not buildRaw")

        // ── Sources: apply accumulated mod ──

        // Literal defaults build the plain sine, bit-identical to before the partial banks existed;
        // any bank knob set builds the bank (a Param included: its value is only known at voice build).
        is IgnitorDsl.Sine -> if (isPlainSine()) {
            pitchedSource(freq, Ignitors.sine(freq = freq.noMod(), analog = analog.noMod(), phase = phase.phaseInput()))
        } else {
            pitchedSource(
                freq,
                Ignitors.sinePartials(
                    freq = freq.noMod(), analog = analog.noMod(), fundamental = fundamental.noMod(),
                    harmonics = harmonics.noMod(), harmonicsRolloff = harmonicsRolloff.noMod(), octaves = octaves.noMod(), octavesRolloff = octavesRolloff.noMod(),
                    suboctaves = suboctaves.noMod(), suboctavesRolloff = suboctavesRolloff.noMod(), analogSpread = analogSpread.noMod(), phase = phase.phaseInput(),
                    countsAtBuild = !cache.usesMusicalFreq(harmonics) && !cache.usesMusicalFreq(octaves) && !cache.usesMusicalFreq(suboctaves),
                    // the first SINE_MAX_PARTIALS in list order; the rest are not built, their knob subtrees included
                    partials = partials.take(coerceSinePartials(partials.size)).map { p ->
                        Ignitors.SinePartial(ratio = p.ratio.noMod(), gain = p.gain.noMod(), phase = p.phase.noMod())
                    },
                ),
            )
        }
        is IgnitorDsl.Saw -> pitchedSource(
            freq,
            Ignitors.saw(
                freq = freq.noMod(), analog = analog.noMod(), resetSamples = resetSamples, shapeMax = shapeMax, phase = phase.phaseInput(),
            ),
        )
        is IgnitorDsl.Square -> pitchedSource(freq, Ignitors.square(freq = freq.noMod(), analog = analog.noMod(), phase = phase.phaseInput()))
        is IgnitorDsl.Tri -> pitchedSource(freq, Ignitors.tri(freq = freq.noMod(), analog = analog.noMod(), phase = phase.phaseInput()))
        is IgnitorDsl.Ramp -> pitchedSource(
            freq,
            Ignitors.ramp(
                freq = freq.noMod(), analog = analog.noMod(), resetSamples = resetSamples, shapeMax = shapeMax, phase = phase.phaseInput(),
            ),
        )
        is IgnitorDsl.Zawtooth -> pitchedSource(freq, Ignitors.zawtooth(freq = freq.noMod(), analog = analog.noMod(), phase = phase.phaseInput()))
        is IgnitorDsl.Zamp -> pitchedSource(freq, Ignitors.zamp(freq = freq.noMod(), analog = analog.noMod(), phase = phase.phaseInput()))
        is IgnitorDsl.Pulze -> pitchedSource(
            freq,
            Ignitors.pulze(
                freq = freq.noMod(), duty = duty.noMod(), analog = analog.noMod(),
                flankSamples = flankSamples, riseFlank = riseFlank, fallFlank = fallFlank, phase = phase.phaseInput(),
            ),
        )
        is IgnitorDsl.RawPulze -> pitchedSource(freq, Ignitors.rawPulze(freq = freq.noMod(), duty = duty.noMod(), analog = analog.noMod(), phase = phase.phaseInput()))
        is IgnitorDsl.Impulse -> pitchedSource(freq, Ignitors.impulse(freq = freq.noMod(), analog = analog.noMod(), phase = phase.phaseInput()))
        is IgnitorDsl.Silence -> applyMod(Ignitors.silence(), accumulatedMod)
        // The voice's sample (step 7): a playhead, pitched by `phaseMod` like every source. Silence without one.
        is IgnitorDsl.Sample -> applyMod(cache.sampleSource ?: Ignitors.silence(), accumulatedMod)

        // Noise sources ignore phaseMod — skip ModApplyingIgnitor to avoid wasting cycles.
        is IgnitorDsl.WhiteNoise -> Ignitors.whiteNoise(cache.random, color.noMod())
        is IgnitorDsl.BrownNoise -> Ignitors.brownNoise(rng = cache.random, leak = leak.noMod())
        is IgnitorDsl.PinkNoise -> Ignitors.pinkNoise(cache.random)
        is IgnitorDsl.PerlinNoise -> Ignitors.perlinNoise(rng = cache.random, rate = rate.noMod(), octaves = octaves.noMod(), persistence = persistence.noMod())
        is IgnitorDsl.BerlinNoise -> Ignitors.berlinNoise(rng = cache.random, rate = rate.noMod(), octaves = octaves.noMod(), persistence = persistence.noMod())
        is IgnitorDsl.Dust -> Ignitors.dust(rng = cache.random, density = density.noMod(), tail = tail.noMod(), bipolar = bipolar.noMod())
        is IgnitorDsl.Crackle -> Ignitors.crackle(cache.random, chaos.noMod())

        is IgnitorDsl.SuperSaw -> pitchedSource(
            freq,
            Ignitors.superSaw(
                freq = freq.noMod(), voices = voices.noMod(), detune = spread.noMod(), analog = analog.noMod(), analogSpread = analogSpread.noMod(),
                rng = cache.random,
                sideAtten = sideAtten, gainJitter = gainJitter, spreadPower = spreadPower,
                centerJitterScale = centerJitterScale,
                phasePool = phasePool, drawTries = drawTries, kMin = kMin, kMax = kMax,
                poolSize = poolSize, refreshEvery = refreshEvery, selection = selection, warmup = warmup,
                phasePools = cache.phasePools, cylinder = cache.cylinder, phase = phase.phaseInput(),
                countsAtBuild = !cache.usesMusicalFreq(voices),
            ),
        )

        is IgnitorDsl.SuperSine -> pitchedSource(
            freq,
            Ignitors.superSine(
                freq = freq.noMod(), voices = voices.noMod(), detune = spread.noMod(), analog = analog.noMod(), analogSpread = analogSpread.noMod(),
                rng = cache.random,
                sideAtten = sideAtten, gainJitter = gainJitter, spreadPower = spreadPower,
                centerJitterScale = centerJitterScale,
                phasePool = phasePool, drawTries = drawTries, kMin = kMin, kMax = kMax,
                poolSize = poolSize, refreshEvery = refreshEvery, selection = selection, warmup = warmup,
                phasePools = cache.phasePools, cylinder = cache.cylinder, phase = phase.phaseInput(),
                countsAtBuild = !cache.usesMusicalFreq(voices),
            ),
        )

        is IgnitorDsl.SuperSquare -> pitchedSource(
            freq,
            Ignitors.superSquare(
                freq = freq.noMod(), voices = voices.noMod(), detune = spread.noMod(), analog = analog.noMod(), analogSpread = analogSpread.noMod(),
                rng = cache.random,
                sideAtten = sideAtten, gainJitter = gainJitter, spreadPower = spreadPower,
                centerJitterScale = centerJitterScale,
                phasePool = phasePool, drawTries = drawTries, kMin = kMin, kMax = kMax,
                poolSize = poolSize, refreshEvery = refreshEvery, selection = selection, warmup = warmup,
                phasePools = cache.phasePools, cylinder = cache.cylinder, phase = phase.phaseInput(),
                countsAtBuild = !cache.usesMusicalFreq(voices),
            ),
        )

        is IgnitorDsl.SuperTri -> pitchedSource(
            freq,
            Ignitors.superTri(
                freq = freq.noMod(), voices = voices.noMod(), detune = spread.noMod(), analog = analog.noMod(), analogSpread = analogSpread.noMod(),
                rng = cache.random,
                sideAtten = sideAtten, gainJitter = gainJitter, spreadPower = spreadPower,
                centerJitterScale = centerJitterScale,
                phasePool = phasePool, drawTries = drawTries, kMin = kMin, kMax = kMax,
                poolSize = poolSize, refreshEvery = refreshEvery, selection = selection, warmup = warmup,
                phasePools = cache.phasePools, cylinder = cache.cylinder, phase = phase.phaseInput(),
                countsAtBuild = !cache.usesMusicalFreq(voices),
            ),
        )

        is IgnitorDsl.SuperRamp -> pitchedSource(
            freq,
            Ignitors.superRamp(
                freq = freq.noMod(), voices = voices.noMod(), detune = spread.noMod(), analog = analog.noMod(), analogSpread = analogSpread.noMod(),
                rng = cache.random,
                sideAtten = sideAtten, gainJitter = gainJitter, spreadPower = spreadPower,
                centerJitterScale = centerJitterScale,
                phasePool = phasePool, drawTries = drawTries, kMin = kMin, kMax = kMax,
                poolSize = poolSize, refreshEvery = refreshEvery, selection = selection, warmup = warmup,
                phasePools = cache.phasePools, cylinder = cache.cylinder, phase = phase.phaseInput(),
                countsAtBuild = !cache.usesMusicalFreq(voices),
            ),
        )

        is IgnitorDsl.Pluck -> pitchedSource(
            freq,
            Ignitors.karplusStrong(
                freq = freq.noMod(),
                feedback = feedback.noMod(),
                brightness = brightness.noMod(),
                pickPosition = pickPosition.noMod(),
                stiffness = stiffness.noMod(),
                analog = analog.noMod(),
                rng = cache.random,
                noteRings = cache.noteRingLease(),
            ),
        )

        is IgnitorDsl.SuperPluck -> pitchedSource(
            freq,
            Ignitors.superKarplusStrong(
                freq = freq.noMod(),
                voices = voices.noMod(),
                detune = spread.noMod(),
                feedback = feedback.noMod(),
                brightness = brightness.noMod(),
                pickPosition = pickPosition.noMod(),
                stiffness = stiffness.noMod(),
                analog = analog.noMod(),
                analogSpread = analogSpread.noMod(),
                rng = cache.random,
                countsAtBuild = !cache.usesMusicalFreq(voices),
                noteRings = cache.noteRingLease(),
            ),
        )

        // ── Arithmetic: pass mod to both children ──

        is IgnitorDsl.Plus -> left.withMod() + right.withMod()

        // An oversampling region (KLANG-00214 (oversampling regions) sections 10 and 11). The factor is read once,
        // leaf-only, rounded down to a power of two (`oversampleStagesKnob`); `oversampleBy` adds its steps to the rate the
        // region is in, `oversampleAtLeast` is a floor. The rate stops at [REGION_MAX_STAGES] (16x).
        //
        // No step to take: no region, the body on the input in this scope, as if the region were not written. Otherwise
        // the input is built here, at the incoming rate, and the body in a new [RegionScope]. The body's tail and gate are
        // the region's; its latency counts from the region's input in the region's samples ([RegionScope.inputDelay]), so
        // it is divided down, and the region adds its round trip's. The region reports its oversampler as one of `steps`
        // stages, so a `parallel` beside it twins it exactly; a body that runs oversamplers of its own, or reads a signal
        // not aligned with its input, reports none (`null`), and a `parallel` around it pads whole samples instead.
        //
        // Written here, in the arm, not in a local function: a local of `buildRaw` that a local function captures is a
        // heap cell on EVERY node of every voice build, region or not (`ownLatency` and `ownOversampler` cost about 480 B
        // per voice on the JVM that way, the allocation check's note cases, 2026-11-04).
        is IgnitorDsl.OversampleBy, is IgnitorDsl.OversampleAtLeast -> {
            val relative = this is IgnitorDsl.OversampleBy
            val regionInner: IgnitorDsl
            val regionBody: IgnitorDsl
            val regionFactor: IgnitorDsl

            if (this is IgnitorDsl.OversampleBy) {
                regionInner = inner
                regionBody = body
                regionFactor = factor
            } else {
                val atLeast = this as IgnitorDsl.OversampleAtLeast

                regionInner = atLeast.inner
                regionBody = atLeast.body
                regionFactor = atLeast.factor
            }

            val current = cache.regionStages
            val asked = regionFactor.oversampleStagesKnob(ignitorParams)
            val target = (if (relative) current + asked else maxOf(current, asked)).coerceAtMost(REGION_MAX_STAGES).coerceAtLeast(current)
            val steps = target - current

            if (steps == 0) {
                // The body IS the node here, as a gated-off stage is its inner: its envelope answer passes on.
                val signal = regionBody.withRegionInput(regionInner).withMod()
                builtEnvelope = lastChildEndsInEnvelope

                signal
            } else {
                val innerBuilt = regionInner.withModBuilt()
                val outer = cache.region
                val inputDelay = (outer?.inputDelay ?: 0.0) + innerBuilt.latencySamples / (1 shl current)
                val holder = RegionInputHolder()
                val scope = RegionScope(
                    stages = target,
                    input = holder,
                    outer = outer,
                    inputDelay = inputDelay,
                    inputOversamplers = if (outer == null) innerBuilt.oversamplers else outer.inputOversamplers,
                )
                val bodyBuilt = cache.inRegion(scope) {
                    regionBody.buildIgnitor(ignitorParams, cache, accumulatedMod)
                }

                spineTail = maxTail(a = spineTail, b = bodyBuilt.releaseTailSec)
                spineGatesOutput = spineGatesOutput || bodyBuilt.gatesOutput
                ownLatency = Oversampler.groupDelaySamples(stages = steps, firstStage = current) + bodyBuilt.latencySamples / (1 shl steps)
                ownOversampler = steps

                if (bodyBuilt.oversamplers?.isEmpty() != true) {
                    spineOversamplers = null
                }

                OversampleRegionIgnitor(
                    inner = innerBuilt.ignitor,
                    body = bodyBuilt.ignitor,
                    oversampler = Oversampler(stages = steps, firstStage = current),
                    input = holder,
                )
            }
        }

        // Where a region's input enters its body: `up` regions out from here. The innermost reads its holder as it is;
        // an outer one is converted up to this rate, and its latency counts from this region's input, as a source's
        // does. One that points past every region (or is read by a source or as a pitch modulation, both built outside
        // every region) is silence.
        is IgnitorDsl.RegionInput -> {
            var scope = cache.region
            var hops = up

            while (scope != null && hops > 0) {
                scope = scope.outer
                hops--
            }

            val here = cache.region

            when {
                scope == null || here == null || up < 0 -> Ignitors.silence()
                scope === here -> RegionInputIgnitor(scope.input)
                else -> {
                    val steps = here.stages - scope.stages
                    ownLatency = here.relativeLatency(baseDelay = scope.inputDelay)

                    if (!isAlignedWithRegionInput(ownLatency)) {
                        spineOversamplers = null
                    }

                    OuterRegionInputIgnitor(holder = scope.input, oversampler = Oversampler(stages = steps, firstStage = scope.stages))
                }
            }
        }

        // Branches side by side, summed, every branch matched in phase to the others, so an oversampled branch does not
        // comb against a dry one. The branches share their input by identity (the door hands every branch the same
        // node), so the build cache builds it once. When every branch knows its oversamplers, each one gets an unshaped
        // round trip of every oversampler it lacks against their union (the phase twins, see
        // [BuiltIgnitor.oversamplers]), and the node reports that union and its delay. Otherwise every earlier branch
        // is delayed by whole samples to the latest one ([spineLatency] after the branches), which matches the bass
        // and the mids only. An empty list (the doors never write one) is silence, as an empty sum is.
        is IgnitorDsl.Parallel -> {
            val built = branches.map { it.withModBuilt() }
            val lists = built.mapNotNull { it.oversamplers }
            val union = if (lists.size == built.size) Oversampler.unionOf(lists) else null

            val padded = if (union != null) {
                spineOversamplers = union
                spineLatency = union.sumOf { Oversampler.groupDelaySamples(stages = it, firstStage = cache.regionStages) }

                built.map {
                    it.ignitor.phaseTwins(stages = Oversampler.missingFrom(have = it.oversamplers.orEmpty(), union = union), firstStage = cache.regionStages)
                }
            } else {
                val latest = timedOrZero(spineLatency)
                // Rounded here and only here: the pad is whole samples, the latencies it compares are exact.
                built.map { it.ignitor.delayedBy((latest - it.latencySamples).roundToInt()) }
            }

            if (padded.isEmpty()) Ignitors.silence() else padded.reduce { sum, next -> sum + next }
        }

        // GATE ROW `mul`: a factor of EXACTLY 1.0 over a SIGNAL is not built, and the signal is
        // returned (unset is deliberately NOT off here, and a control-rate survivor never folds;
        // see `gatedOffAtUnity` and `survivesUnityFold`). This is the row that folds a placed
        // `.mul(Ignitor.slot.pregain)` away at unity, which identity demands rather than merely allows:
        // the built-ins carried no pregain until phase 3 step 6 placed it on their sources, so
        // KEEPING a unity multiply would be the change, not removing it. (A registered tree renders
        // optimized, where a bare `x.mul(k)` is the `Affine` arm below.) The right side is asked
        // first, because `x.mul(k)` is where a knob is written.
        is IgnitorDsl.Times -> when {
            right.gatedOffAtUnity(ignitorParams) -> {
                val survivor = left.withMod()
                val survivorEnds = lastChildEndsInEnvelope

                if (survivor.survivesUnityFold()) {
                    builtEnvelope = survivorEnds
                    survivor
                } else {
                    survivor * right.withMod()
                }
            }

            left.gatedOffAtUnity(ignitorParams) -> {
                // The gated side is a leaf, so building it after the survivor draws nothing and
                // the authored left-then-right order is unobservable.
                val survivor = right.withMod()
                val survivorEnds = lastChildEndsInEnvelope

                if (survivor.survivesUnityFold()) {
                    builtEnvelope = survivorEnds
                    survivor
                } else {
                    left.withMod() * survivor
                }
            }

            else -> left.withMod() * right.withMod()
        }

        // The same `mul` row, on the node the OPTIMIZER folds a bare `.mul(k)` into: every
        // registered tree renders optimized, so `Times` alone would leave the row unable to fire
        // on the shipping path. Only a BARE multiply qualifies (no pre-add, no add), and then the
        // whole node is the identity `safeOut(1.0 * (x + -0.0)) + -0.0`. The absent-addend test
        // has one home, on the node whose encoding it is.
        is IgnitorDsl.Affine -> {
            val bareUnity = IgnitorDsl.Affine.isAbsentAddend(pre) &&
                    IgnitorDsl.Affine.isAbsentAddend(add) &&
                    mul.gatedOffAtUnity(ignitorParams)
            val survivor = inner.withMod()
            val survivorEnds = lastChildEndsInEnvelope

            if (bareUnity && survivor.survivesUnityFold()) {
                builtEnvelope = survivorEnds
                survivor
            } else {
                survivor.affine(pre = pre.withMod(), mul = mul.withMod(), add = add.withMod())
            }
        }

        is IgnitorDsl.Div -> left.withMod().div(right.withMod())
        is IgnitorDsl.Minus -> left.withMod().minus(right.withMod())
        is IgnitorDsl.Neg -> inner.withMod().neg()
        is IgnitorDsl.Abs -> inner.withMod().abs()
        is IgnitorDsl.Pow -> base.withMod().pow(exp.withMod())
        is IgnitorDsl.Min -> left.withMod().min(right.withMod())
        is IgnitorDsl.Max -> left.withMod().max(right.withMod())
        is IgnitorDsl.Clamp -> inner.withMod().clamp(lo = lo.withMod(), hi = hi.withMod())
        is IgnitorDsl.Exp -> inner.withMod().exp()
        is IgnitorDsl.Log -> inner.withMod().log()
        is IgnitorDsl.Sqrt -> inner.withMod().sqrt()
        is IgnitorDsl.Sign -> inner.withMod().sign()
        is IgnitorDsl.Tanh -> inner.withMod().tanh()
        is IgnitorDsl.Lerp -> left.withMod().lerp(other = right.withMod(), t = t.withMod())
        is IgnitorDsl.Range -> inner.withMod().range(from = from.withMod(), to = to.withMod())
        is IgnitorDsl.Floor -> inner.withMod().floor()
        is IgnitorDsl.Ceil -> inner.withMod().ceil()
        is IgnitorDsl.Round -> inner.withMod().round()
        is IgnitorDsl.Frac -> inner.withMod().frac()
        is IgnitorDsl.Mod -> left.withMod().mod(right.withMod())
        is IgnitorDsl.Recip -> inner.withMod().recip()
        is IgnitorDsl.Sq -> inner.withMod().sq()
        is IgnitorDsl.Select -> cond.withMod().select(whenTrue = whenTrue.withMod(), whenFalse = whenFalse.withMod())

        // ── Frequency: pass mod through ──

        is IgnitorDsl.Detune -> {
            // Ledger D13 (redesigned 2026-08-30): sharing never crosses a detune boundary — the
            // inner subtree builds under a CHILD detune context, so `s + s.detune(12)` becomes
            // two honest instances (the overlay: the instrument transposed) instead of one
            // instance double-advanced at two freqs per window. The runtime wrapper is
            // unchanged: multiplying the freq ARGUMENT is what scopes detune to musical
            // frequencies (Freq-derived pitches move; an `Ignitor.sine(5)` LFO ignores the
            // argument and stays put).
            if (cache.usesMusicalFreq(inner)) {
                // The inner runs at the detuned pitch, so its build-time reads of `Freq` (a pitch-relative release
                // tail) are answered there (audit L5-06: read at the note, a release under `detune(-12)` was cut in
                // mid-release). A ratio with no build-time value (a modulated detune) makes the pitch NaN, so such a
                // tail has no static answer: the voice falls back to the rule for a tree without one (the voice
                // envelope's release) and keeps its teardown fade (the Adsr arm's `endsInEnvelope`). A tail that does
                // not read `Freq` is untouched either way. The semitones are a leaf read here, in the outer context
                // they are built in below, so the build of them is the one `noMod` finds.
                val outerFreqHz = cache.freqHz
                val ratio = semitones.buildTimeKnobValue(ignitorParams)?.semitones() ?: Double.NaN
                val outer = cache.detuneContext
                cache.detuneContext = DetuneContext()
                cache.freqHz = outerFreqHz * ratio
                // A detune scales the freq argument, not the amplitude: it hands on its inner's
                // `endsInEnvelope` (`passThrough`), in both branches.
                val forked = inner.passThrough()
                cache.freqHz = outerFreqHz
                cache.detuneContext = outer

                // Semitones is built OUTSIDE the child context — it controls the detune, it is
                // not detuned by it.
                forked.detune(semitones.noMod())
            } else {
                // The identity fold — semantically load-bearing, not perf: this subtree has no
                // musical-frequency consumer, so a pitch shift of it IS it, and forking would
                // DECORRELATE noise (a second instance draws different rng). Build shared, in
                // the unchanged context, no DetuneIgnitor — the wrap site below reuses the
                // child's own memo instead of stacking a second one.
                inner.passThrough()
            }
        }

        // ── Filters: pass mod through to inner ──

        is IgnitorDsl.Lowpass -> {
            // C5: `passes` cascades the stage with the Butterworth q ladder (relative
            // factors — the modulated q scales every stage coherently). passes = 1 is the
            // untouched single-stage path, bit-identical. `analog` is handed to EVERY stage,
            // so its drive character compounds with the slope (documented, not a bug).
            // Build order IS rng draw order, and this arm's is: the INNER first (the house
            // convention, every other arm does it), then the envelope knobs, which are leaves and
            // draw nothing, then the humanization's four draws, then freq / q / analog exactly
            // where they were. A CASCADE draws ONCE: every stage shares the one tolerance and the
            // one drift lane, the way the retired strip's single `AudioFilter` with N stages did.
            // `q.noMod()` deliberately stays INSIDE the loop: the build cache counts consumers,
            // and hoisting it would change the memo's shape for the whole voice.
            val built = inner.withMod()
            val envDef = filterEnvDef(
                env = env, attack = attack, decay = decay, sustain = sustain, release = release, attackCurve = attackCurve, decayCurve = decayCurve, releaseCurve = releaseCurve, ignitorParams = ignitorParams,
            )
            val hum = analog.filterHumanization(humanize, ignitorParams, cache)
            val n = passes.passesKnob(ignitorParams)

            if (n == 1) {
                built.lowpass(cutoffHz = freq.noMod(), q = q.noMod(), env = envDef, analog = analog.noMod(), humanize = hum)
            } else {
                val rel = butterworthQLadder(n, 1.0)
                var chain = built
                for (k in 0 until n) {
                    chain = chain.lowpass(cutoffHz = freq.noMod(), q = q.noMod().scaledBy(rel[k]), env = envDef, analog = analog.noMod(), humanize = hum)
                }
                chain
            }
        }

        is IgnitorDsl.Highpass -> {
            // See Lowpass above: same ladder, same analog-compounding note, same build/draw
            // order and the same one shared lane for the whole cascade.
            val built = inner.withMod()
            val envDef = filterEnvDef(
                env = env, attack = attack, decay = decay, sustain = sustain, release = release, attackCurve = attackCurve, decayCurve = decayCurve, releaseCurve = releaseCurve, ignitorParams = ignitorParams,
            )
            val hum = analog.filterHumanization(humanize, ignitorParams, cache)
            val n = passes.passesKnob(ignitorParams)

            if (n == 1) {
                built.highpass(cutoffHz = freq.noMod(), q = q.noMod(), env = envDef, analog = analog.noMod(), humanize = hum)
            } else {
                val rel = butterworthQLadder(n, 1.0)
                var chain = built
                for (k in 0 until n) {
                    chain = chain.highpass(cutoffHz = freq.noMod(), q = q.noMod().scaledBy(rel[k]), env = envDef, analog = analog.noMod(), humanize = hum)
                }
                chain
            }
        }
        // GATE ROW `onepole`: at or below 0.0, or unset. Unlike the four SVF filters this one HAS
        // a numeric off state and always had: until 2026-09-20 the test lived in
        // `IgnitorRegistry.createExciter`, OUTSIDE the tree, as the only gate in the engine that
        // was not a door's own. It is here now so the rule has one home, and the `onepole` slot sits
        // in the tree instead of the registry reading the bag itself: `classic()`'s first stage since
        // phase 3 step 10 (every built-in, and an authored instrument that ends in `classic()`), and the
        // registry's note-on wrap around an instrument that does not end in it.
        is IgnitorDsl.OnePoleLowpass -> {
            inner.withMod().onePoleLowpass(freq.noMod())
        }

        // GATE ROW `a filter`: unset cutoff only (see `gatedOffWhenUnset`).
        is IgnitorDsl.Bandpass -> {
            // Same build/draw order as Lowpass above.
            val built = inner.withMod()
            val envDef = filterEnvDef(
                env = env, attack = attack, decay = decay, sustain = sustain, release = release, attackCurve = attackCurve, decayCurve = decayCurve, releaseCurve = releaseCurve, ignitorParams = ignitorParams,
            )
            val hum = analog.filterHumanization(humanize, ignitorParams, cache)
            built.bandpass(cutoffHz = freq.noMod(), q = q.noMod(), env = envDef, analog = analog.noMod(), humanize = hum)
        }

        is IgnitorDsl.Notch -> {
            // Same build/draw order as Lowpass above.
            val built = inner.withMod()
            val envDef = filterEnvDef(
                env = env, attack = attack, decay = decay, sustain = sustain, release = release, attackCurve = attackCurve, decayCurve = decayCurve, releaseCurve = releaseCurve, ignitorParams = ignitorParams,
            )
            val hum = analog.filterHumanization(humanize, ignitorParams, cache)
            built.notch(cutoffHz = freq.noMod(), q = q.noMod(), env = envDef, analog = analog.noMod(), humanize = hum)
        }

        // Eq: withMod ONLY on inner; noMod on all section params — mirrors the filter arms
        // above (a withMod param subtree would change the freqHz the params see and break
        // tracking-HP parity). The wire-to-EqCore type mapping is `eqSectionSpec`, shared with
        // the cylinder stage since Katalyst step 4; the build order per section stays freq, q, then
        // the type's own param, because build order is rng draw order.
        is IgnitorDsl.Eq -> EqIgnitor(
            upstream = inner.withMod(),
            sections = sections.map { s ->
                val spec = eqSectionSpec(s)

                EqIgnitor.Section(
                    type = spec.type,
                    freq = spec.freq.noMod(),
                    q = spec.q.noMod(),
                    db = spec.db?.noMod(),
                    gain = spec.gain?.noMod(),
                )
            },
        )

        // ── Envelope: pass mod through ──

        // GATE ROW `the envelope`: OFF only at an explicit `on` of exactly 0.0; UNSET IS ON. Inverted
        // from the plan's sketch on purpose (the spike corrected it, KLANG-00237 (builtin instruments)
        // section 5): the voice strip's VCA ran on EVERY voice with the voice envelope (`VOICE_ADSR_*`) when the
        // pattern set nothing, and since step 6 a built-in's classic ADSR is that VCA, so it has to be
        // built BY DEFAULT, and only an explicit `adsrOff` (filled into `on` by `classic()`) switches it
        // off. See `switchedOff`.
        //
        // OFF keeps the voice's LIFETIME: the envelope would have released over `release`, the
        // strip's `adsrOff` kept that lifetime (fading over the last frames of it, the teardown fade the
        // voice now appends), and step 6's identity depended on the node doing the same. So the signal skips the stage
        // but the tail is still reported, read the build-time way (see `offEnvelopeTail`). The
        // teardown fade is the VOICE's: it reads `BuiltIgnitor.endsInEnvelope`, which this switched-off
        // node hands on from its inner: false over a bare source or a built stage, true over an
        // authored static-release envelope with nothing built over it. The switch is asked in `buildIgnitor`, in front
        // of the cache (audit L5-04); this arm builds the envelope ON.
        is IgnitorDsl.Adsr -> {
            // Order matters and is unchanged: build order IS rng draw order (IgniteContext.random),
            // so inner / attack / decay / sustain / release / declick stay in sequence. The switch
            // and the three curves are read leaf-only and build nothing, so they draw nothing.
            val innerIgnitor = inner.withMod()
            val attackIgn = attack.noMod()
            val decayIgn = decay.noMod()
            val sustainIgn = sustain.noMod()
            val releaseIgn = release.noMod()
            val declickIgn = declick.noMod()

            // This node's own tail. controlRateValueOrNull folds Constant/Param leaves AND pointwise
            // expressions over them, so `pRel.mul(2)` and `Ignitor.freq().recip().mul(200)` resolve
            // exactly, and an `.ignp("release", ...)` override is already baked into the ParamIgnitor
            // (see the Param leaf in buildIgnitor). null = the release time is itself modulated, so
            // no static answer exists: contribute nothing rather than guess.
            //
            // A NON-FINITE release is the same "no static answer", and it has to say so HERE.
            // `maxTail` is `if (a >= b) a else b`, and a NaN loses every comparison, so it wins
            // only as the SECOND argument: `maxTail(NaN, 2.0)` discards the NaN and returns 2.0,
            // while `maxTail(2.0, NaN)` returns the NaN, and `VoiceFactory`'s lifetime (`treeLifetime`,
            // a `maxOf`) would carry the NaN into the voice's end frame. The two shapes that reach it, both with the non-finite
            // release on the RIGHT of the accumulation:
            //   `s.adsr(release = 2.0) + s.adsr(release = NaN)`, because `buildRaw` accumulates
            //   the left operand first; and the commoner one, a CHAIN such as
            //   `s.adsr(release = 2.0).lowpass(...).adsr(release = NaN)`, because this arm builds
            //   its inner before it reaches the line below.
            // The samples of a NaN-released envelope are fine (`Double.toInt()` of a NaN is 0
            // frames); its TAIL is not.
            //
            // Under a detune whose ratio has no build-time value the pitch is unknown (`cache.freqHz` NaN, the Detune
            // arm): a release that reads `Freq` has no static answer then. Asked, it would not say so: the safe
            // arithmetic turns `1 / NaN` into a huge finite number (audit L5-06).
            val pitchUnknown = cache.freqHz != cache.freqHz // NaN-guard: x != x only for a NaN
            val releaseTail = if (pitchUnknown && cache.usesMusicalFreq(release)) {
                null
            } else {
                releaseIgn.controlRateValueOrNull(cache.freqHz)?.takeIf { it.isFinite() }
            }

            // The de-click's settle (audit L2-01): the release lands its raw level on 0 on its last frame, and the
            // de-click one-pole lags it, so the tail runs on until the smoothed gain has been flushed to exact 0
            // (`ENV_DECLICK_SETTLE_TIME_CONSTANTS`), from the gate where the release is zero-length or negative.
            // 0.0 for a de-click that is off (at or below 0, or NaN: the envelope reads `> 0.0`, which a NaN fails;
            // NaN-guard); null where it cannot settle by a static time: a modulated one, or an infinite one, whose
            // coefficient is 0 and whose gain never moves.
            val declickSec = if (pitchUnknown && cache.usesMusicalFreq(declick)) null else declickIgn.controlRateValueOrNull(cache.freqHz)
            val declickSettle = when {
                declickSec == null -> null
                !(declickSec > 0.0) -> 0.0
                declickSec.isFinite() -> declickSettleSeconds(declickSeconds = declickSec, sampleRate = cache.baseSampleRate)
                else -> null
            }
            val ownTail = if (releaseTail != null && declickSettle != null && declickSettle > 0.0) {
                maxOf(releaseTail, 0.0) + declickSettle
            } else {
                releaseTail
            }

            spineTail = maxTail(a = spineTail, b = ownTail)
            // It ENDS the voice only with a release of static length and a de-click that settles in a static time: a
            // modulated or non-finite release, or such a de-click, cannot promise to reach zero by the voice's end,
            // which is set from static tails, so such an envelope leaves the voice its teardown fade
            // (`BuiltIgnitor.endsInEnvelope`, step 10's review). No built-in and no sample is affected: `classic()`'s
            // envelope reads a slot, a leaf, always static, and its de-click is the constant `ENV_DECLICK_SECONDS`.
            builtEnvelope = releaseTail != null && declickSettle != null

            innerIgnitor.adsr(
                attack = attackIgn, decay = decayIgn, sustain = sustainIgn, release = releaseIgn,
                // Unset curve = "exp" on every stage of every AMPLITUDE envelope, on every door
                // (maintainer decision, 2026-08-24), as the strip's VCA did. The modulation envelopes (filter cutoff, pitch) fall back to
                // `MOD_ENV_CURVE` instead, which decision D3 sets.
                attackCurve = attackCurve.adsrCurveKnob(ignitorParams, AdsrCurve.Default),
                decayCurve = decayCurve.adsrCurveKnob(ignitorParams, AdsrCurve.Default),
                releaseCurve = releaseCurve.adsrCurveKnob(ignitorParams, AdsrCurve.Default),
                declick = declickIgn,
            )
        }

        // ── Effects: pass mod through to inner ──

        // GATE ROW `distort`: at or below 0.0, or unset. Both authoring doors build this node since
        // KLANG-00432, L4-05 (the Kotlin one at `IgnitorDsl.kt` and the script one at
        // `KlangScriptIgnitorExtensions`; they spelled `distort` as `Shape(Drive(...))` before), and so do
        // `classic()` (its distort stage, phase 3 step 5, the one node that switches drive AND shape off as a
        // unit) and `WarmupVocabulary` at 0.3. A door's leaf amount at or below 0 is now a true bypass too. Gating it aligns that node with the `Drive` row below and with the strip, which
        // added no distort stage for an amount at or below 0.
        //
        // Since phase 3 step 4 (decision D2, option A) the node renders the VOICE STRIP's law through
        // `DistortionCore` (`fusedDistort`): the drive in the shaper, the DC blocker, no soft
        // cap; it was proven bit-identical to the strip before the strip retired (phase 3 step 9). The gate is its ONLY
        // bypass: a modulated amount at or below 0 is not a leaf, is never gated, and runs at unity
        // drive with its state contiguous (ledger W5's hazard, see `fusedDistort`).
        //
        // Gating was a BEHAVIOUR CHANGE on that node when it landed (step 2), and the magnitude was
        // shape-dependent: the node was then `drive(amount).shape(shape)` and only the DRIVE half
        // bypassed at 0, so the tree's chosen shaper stayed on the signal at unity gain (modelled on a
        // 220 Hz sine: "soft" -1.77 dB, "tube" -6.24 dB, "zerosquare" up to +16.83 dB, "rectify" an
        // octave up). Now it does nothing, as it did on the strip.
        //
        // The shape is a knob read once, here (see `distortionShapeKnob`). The node runs at the rate it is in.
        is IgnitorDsl.Distort -> {
            // In the order these were always built (inner, amount, shape): build order is draw order.
            val signal = inner.withMod()
            val drive = amount.noMod()
            val shaper = shape.distortionShapeKnob(ignitorParams)

            signal.fusedDistort(
                amount = drive,
                shape = shaper,
                dcBlockCoefficient = DistortionCore.dcBlockCoefficientAt(coefficient = DEFAULT_DC_BLOCK_COEFF, stages = cache.regionStages),
            )
        }

        // GATE ROW `drive`: at or below 0.0, or unset. The `drive` door's row (the `distort` doors built
        // `Shape(Drive(...))` until KLANG-00432, L4-05, and build the fused `Distort` above now). Two different
        // things at once:
        //
        //  - at or below 0 it is a true FOLD: `DriveIgnitor` already copies its input through
        //    unchanged there, bit for bit, so the only thing removed is a buffer pass;
        //  - at a NON-FINITE amount it CLOSES A HOLE. `amt <= 0.0` is false for a NaN, so the gain
        //    became `10^(NaN * 1.2)` and every sample of the voice came out NaN, with nothing
        //    between it and the cylinder mix. That is the defect class of step 1, and step 3 would
        //    have walked straight into it: a `classic()` distort slot defaulting to `SLOT_UNSET`,
        //    wired to this node, would have made every voice of that instrument all-NaN.
        //
        // `Shape` is NOT gated and cannot be: it has no amount knob, only a transfer function, so
        // there is nothing to read an off value from. That is why `classic()`'s distort stage and the
        // `distort` doors are the fused `Distort` node above, not this pair; D2 gave that node the strip's law.
        is IgnitorDsl.Drive -> {
            inner.withMod().drive(amount.noMod())
        }

        // NOT gated (no amount knob, see the `drive` row). Its shape is a knob read once, here, at voice build
        // (phase 3 step 3b). The node runs at the rate it is in.
        is IgnitorDsl.Shape -> {
            // In the order these were always built (inner, shape): build order is draw order.
            val signal = inner.withMod()
            val shaper = shape.distortionShapeKnob(ignitorParams)

            signal.shape(
                shape = shaper,
                dcBlockCoefficient = DistortionCore.dcBlockCoefficientAt(coefficient = DEFAULT_DC_BLOCK_COEFF, stages = cache.regionStages),
            )
        }

        // GATE ROW `crush`: BELOW 1.0, or unset, and NOT 0. `CrushIgnitor` itself bypasses below two
        // levels (`CrushCore.halfLevels`, bits below 1), and `Ignitor.crush(Double)` returns the
        // inner below 1.0, so the whole range (0, 1) is already an exact bypass at render time
        // and gating it is the fold of a bypass, not a change.
        is IgnitorDsl.Crush -> {
            inner.withMod().crush(bits.noMod())
        }

        // GATE ROW `coarse`: at or below 1.0, or unset. Both paths already agree on that value
        // (`Ignitor.coarse(Double)` returns the inner, and the strip added no stage).
        // At or below 0 and at a non-finite factor the render already takes a bit-exact bypass, so
        // there the gate folds a bypass. In (0, 1] the engaged loop takes every sample (ledger W3)
        // but latches it through `nanGuard()`, so a NON-FINITE UPSTREAM SAMPLE used to come out as
        // 0.0 and now passes through: a change, on a sample a gated-off stage's upstream has no
        // business producing, and one every later clamping stage still guards.
        is IgnitorDsl.Coarse -> {
            // The hold is counted in samples: inside a region, in the region's, so the law takes the factor times the
            // region's rate ratio and it holds the same time (`CoarseCore.holdFactor`, one home with the chain's stage,
            // KLANG-00503). Inner first, then the knob: build order is draw order.
            val signal = inner.withMod()
            val hold = factor.noMod()

            signal.coarse(factor = hold, regionStages = cache.regionStages)
        }

        // NOT gated: no per-voice phaser is reachable from a built-in tail (the strip's per-voice
        // phaser retired with the Pipeline DSL, phase 3 step 9), and the wet/dry law makes its off value a second question
        // (`floor`) that no caller needs answered yet.
        // Named, in the historical order: each `noMod()` BUILDS, and build order is rng draw order.
        is IgnitorDsl.Phaser -> inner.withMod().phaser(
            rate = rate.noMod(), wet = wet.noMod(), center = center.noMod(), sweep = sweep.noMod(), floor = floor.noMod(),
        )

        // GATE ROW `tremolo`: DEPTH at or below 0.0, or unset. The rate is not a gating knob: a
        // tremolo at rate 0 is a static gain, not an absence. Nor is the shape.
        //
        // A composition, not a primitive: the oscillator of the shape at the rate, mapped to a gain from
        // `1 - depth` to 1 and multiplied into the inner signal. Build order is rng draw order: inner,
        // rate, depth; the shape is read once, leaf-only, and builds nothing. At render, the SINE LFO takes
        // three draws off the voice's stream at its first block (its drift lane is constructed even at
        // analog 0), after the inner signal's, as a hand-built `Ignitor.sine` does; so a noise under a sine
        // tremolo draws different dice than it would without one. A BUILT tremolo reports that it gates its
        // own output (see `BuiltIgnitor`).
        is IgnitorDsl.Tremolo -> {
            spineGatesOutput = true

            val signal = inner.withMod()
            val lfoShapeIndex = shape.lfoShapeIndexKnob(ignitorParams)

            // The default swing (-1, 0) is the classic dip and builds exactly the classic gain; any other range,
            // a slot or a signal included, lays the LFO onto `1 + depth * (from..to)`.
            if (hasClassicRange()) {
                signal * tremoloGain(
                    rate = rate.noMod(),
                    depth = depth.noMod(),
                    lfoShapeIndex = lfoShapeIndex,
                    sampleRate = cache.sampleRate,
                )
            } else {
                signal * tremoloGainInRange(
                    rate = rate.noMod(),
                    depth = depth.noMod(),
                    from = rangeFrom.noMod(),
                    to = rangeTo.noMod(),
                    lfoShapeIndex = lfoShapeIndex,
                    sampleRate = cache.sampleRate,
                    blockFrames = cache.blockFrames,
                )
            }
        }

        // GATE ROW `shimmer`: wet at or below 0.0, or unset (audit L4-09, `gatedOffInner`). Built ON, it rents its grain
        // ring at every note, a modulated wet included, sized to what its grains read (`shimmerRingFrames`, KLANG-00429,
        // L5-03 option (b)), from the warehouse's note-ring shelf through the voice's lease (L5-03 option (a)).
        is IgnitorDsl.Shimmer -> inner.withMod().shimmer(
            wet = wet.noMod(), feedback = feedback.noMod(), tone = tone.noMod(), pitches = pitches, floor = floor.noMod(),
            ringFrames = shimmerRingFrames(pitches = pitches, sampleRate = cache.sampleRate, maxFrames = SHIMMER_RING_FRAMES shl cache.regionStages),
            noteRings = cache.noteRingLease(),
        )
    }

    return BuiltIgnitor(
        ignitor = ignitor,
        releaseTailSec = spineTail,
        gatesOutput = spineGatesOutput,
        endsInEnvelope = builtEnvelope,
        latencySamples = timedOrZero(spineLatency) + ownLatency,
        oversamplers = if (ownOversampler > 0) spineOversamplers?.plus(ownOversampler)?.sorted() else spineOversamplers,
    )
}
