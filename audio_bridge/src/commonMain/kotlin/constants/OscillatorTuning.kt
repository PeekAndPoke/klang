/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.audio_bridge.constants

/**
 * Fine-tuning constants for oscillator character — the engine's "voice", collected in one place so
 * the sound can be dialed in by ear without hunting through the oscillator code.
 *
 * `SAW_*` apply to **every** saw (the single `Ignitors.saw` and the `Ignitors.superSaw` voices:
 * there is only one saw shape). `SUPERSAW_*` are unison-specific (they only matter when stacking
 * detuned voices). More oscillator families (ramp, …) will add their groups here over time.
 *
 * ## Why this lives in `audio_bridge` (moved 2026-08-29)
 *
 * Nearly every constant here is a **wire default**: it is the default of a field on an `IgnitorDsl`
 * node, which crosses the wire. While these were `internal` in `audio_be`, the DSL could not see
 * them, so the same numbers were hand-copied into `IgnitorDsl` and guarded by sync specs. That
 * duplication drifted the moment someone retuned by ear: the saw flyback went 2 → 1 sample here,
 * the hand-copy did not, and `supersaw` got brighter while a plain `saw` stayed dull. Same failure
 * the filter constants had (see `FilterHumanizationDefaults`). Now the DSL references these
 * directly and there is nothing left to drift.
 *
 * **Deliberate exceptions.** Four constants here are engine-internal DSP coefficients with no DSL
 * field, so by the strict rule ("a constant belongs in `audio_bridge` iff it is a wire default")
 * they would stay in `audio_be`: [CRACKLE_CHAOS_MAX], [CRACKLE_C], [CRACKLE_DC_POLE] and
 * [NOISE_TILT_LP_COEF]. They are kept here anyway because this file's whole purpose is to be the
 * ONE place the voice is dialed in by ear — splitting four numbers out would cost more than the
 * layering purity is worth. Do not read them as a licence to add unrelated engine internals here.
 */

// ── Saw shape (single saw + super-saw share one shape) ───────────────────────────────────────────

/** Analog flyback time in samples (constant → a larger fraction of the cycle at higher pitch, so
 *  high notes soften toward a triangle). Lower = brighter / sharper reset. The saw reads its shape through a
 *  one-sample box, so 1 sample here is the two-point PolyBLEP's kernel (KLANG-00430). Tune by ear. */
const val SAW_RESET_SAMPLES: Double = 1.0

/** Max flyback fraction of a cycle (`rf = 0.5` → symmetric triangle; keeps very high notes sane). */
const val SAW_SHAPE_MAX: Double = 0.5

// ── Ramp (mirrored saw) ──────────────────────────────────────────────────────────────────────────
// The ramp shares the saw shape (negated) but has its OWN knobs so it can be made distinct later.
// Seeded to the saw values for now — change these literals to diverge.

/** Ramp flyback time in samples. Starts equal to the saw; give it its own feel later. */
const val RAMP_RESET_SAMPLES: Double = SAW_RESET_SAMPLES

/** Ramp max flyback fraction of a cycle. Starts equal to the saw. */
const val RAMP_SHAPE_MAX: Double = SAW_SHAPE_MAX

// ── Super-saw (unison) ───────────────────────────────────────────────────────────────────────────

/** Center-weighted gain falloff: 0 = all voices equal (flat), 1 = falling linearly from the center to 0 at the
 *  outermost voices; at 0.1 (here) the outermost voices are 0.9 of the middle's, nearly flat. */
const val SUPERSAW_SIDE_ATTEN: Double = 0.1

/**
 * Per-voice random *amplitude* offset (±fraction): analog non-uniformity with zero pitch effect.
 * `0.0` = off; `0.1` was the original. The on-pitch CENTER voice gets a scaled-down share (see
 * [SUPERSAW_CENTER_JITTER_SCALE]) so a high value here adds side-voice grit without "won't ring".
 * Inherited by the super-ramp/square/tri/sine unison families below.
 */
const val SUPERSAW_GAIN_JITTER: Double = 0.15

/**
 * How much of [SUPERSAW_GAIN_JITTER] the on-pitch CENTER voice receives (`0.0`..`1.0`); at an even count, where no
 * voice sits at the centre, both middle voices receive it (KLANG-00430, audit finding L3-12).
 * `0.0` = center perfectly stable → always rings, but flatter/"boring"; `1.0` = center jittered like the
 * sides → max liveliness but the "won't ring" lottery returns. Dial by ear (the loud center voice carries
 * the perceived pitch, so a little goes a long way). Applies to all super-* unison families.
 */
const val SUPERSAW_CENTER_JITTER_SCALE: Double = 0.4

/** Detune spacing shape: 1.0 = even; >1 concentrates voices toward center; <1 spreads outward. */
const val SUPERSAW_SPREAD_POWER: Double = 1.2

// Phase pool (KLANG-00144 (unison phase pool)): banded best-of-M start-phase selection that kills
// the "fundamental lottery" (random-phase draws leaving 11–21 % of low notes with a cancelled
// fundamental for their whole duration). OFF by default — off is bit-identical to the legacy
// random draw. K = |Σ gₙ·e^{i2πφₙ}| / Σ gₙ ∈ [0,1]: 0 = fundamental cancelled, 1 = phase-aligned
// (thin/buzzy — the lushness IS the incoherence, so selection targets a band, never the maximum).
// ⚠️ The bands + tries below are calibrated for unison ≈ 7–11: in-band probability falls with
// voice count (K's median scales ~1/√v), so at v ≥ ~16 the higher bands are rarely reachable and
// selection drifts toward closest-candidate (= max-K). Voices-aware bands are a P2 question.

/** Banded start-phase selection: 0 = OFF (bit-identical legacy random), 1 = on. */
const val SUPERSAW_PHASE_POOL: Double = 0.0

/** Candidate phase sets drawn per note-on when the phase pool is on (best-of-M). */
const val SUPERSAW_DRAW_TRIES: Double = 5.0

/** Accepted fundamental-coherence band, lower edge. Also a timbre control — lower = hollower. */
const val SUPERSAW_K_MIN: Double = 0.30

/** Accepted fundamental-coherence band, upper edge. */
const val SUPERSAW_K_MAX: Double = 0.55

/** Pool vocabulary size per (cylinder, unison, profile, band) key (engine caps at 1024). */
const val SUPERSAW_POOL_SIZE: Double = 256.0

/** Notes between fresh pool draws (random eviction); 0 = frozen pool (reproducible vocabulary). */
const val SUPERSAW_REFRESH_EVERY: Double = 10.0

/** Pool entry selection (string, `"name[:width[:blend]]"`): `"normal"` default; see `parsePhasePoolSelection`. */
const val SUPERSAW_SELECTION: String = "normal"

/** Entries seeded eagerly at pool creation (work-capped; 0 = fully lazy). */
const val SUPERSAW_WARMUP: Double = 16.0

// ── Super-ramp (unison) ──────────────────────────────────────────────────────────────────────────
// The super-ramp is a negated super-saw; these are its OWN unison knobs, seeded to the super-saw
// values for now. Change these literals to give the unison ramp its own character.

/** Super-ramp center-weighted gain falloff. Starts equal to the super-saw. */
const val SUPERRAMP_SIDE_ATTEN: Double = SUPERSAW_SIDE_ATTEN

/** Super-ramp per-voice amplitude jitter. Starts equal to the super-saw. */
const val SUPERRAMP_GAIN_JITTER: Double = SUPERSAW_GAIN_JITTER

/** Super-ramp detune spacing shape. Starts equal to the super-saw. */
const val SUPERRAMP_SPREAD_POWER: Double = SUPERSAW_SPREAD_POWER

/** Super-ramp center-voice jitter scale. Starts equal to the super-saw. */
const val SUPERRAMP_CENTER_JITTER_SCALE: Double = SUPERSAW_CENTER_JITTER_SCALE

/** Super-ramp phase pool knobs. Start equal to the super-saw (same harmonic statistics). */
const val SUPERRAMP_PHASE_POOL: Double = SUPERSAW_PHASE_POOL
const val SUPERRAMP_DRAW_TRIES: Double = SUPERSAW_DRAW_TRIES
const val SUPERRAMP_K_MIN: Double = SUPERSAW_K_MIN
const val SUPERRAMP_K_MAX: Double = SUPERSAW_K_MAX
const val SUPERRAMP_POOL_SIZE: Double = SUPERSAW_POOL_SIZE
const val SUPERRAMP_REFRESH_EVERY: Double = SUPERSAW_REFRESH_EVERY
const val SUPERRAMP_SELECTION: String = SUPERSAW_SELECTION
const val SUPERRAMP_WARMUP: Double = SUPERSAW_WARMUP

// ── Super-square (unison) ────────────────────────────────────────────────────────────────────────
// The super-square stacks the pulse shape (duty 0.5) on the shared super-saw unison engine; these are
// its OWN knobs, seeded to the super-saw values. Change these literals to give it its own character.

/** Super-square center-weighted gain falloff. Starts equal to the super-saw. */
const val SUPERSQUARE_SIDE_ATTEN: Double = SUPERSAW_SIDE_ATTEN

/** Super-square per-voice amplitude jitter. Starts equal to the super-saw. */
const val SUPERSQUARE_GAIN_JITTER: Double = SUPERSAW_GAIN_JITTER

/** Super-square detune spacing shape. Starts equal to the super-saw. */
const val SUPERSQUARE_SPREAD_POWER: Double = SUPERSAW_SPREAD_POWER

/** Super-square center-voice jitter scale. Starts equal to the super-saw. */
const val SUPERSQUARE_CENTER_JITTER_SCALE: Double = SUPERSAW_CENTER_JITTER_SCALE

/** Super-square phase pool knobs. Start equal to the super-saw (same odd-harmonic statistics). */
const val SUPERSQUARE_PHASE_POOL: Double = SUPERSAW_PHASE_POOL
const val SUPERSQUARE_DRAW_TRIES: Double = SUPERSAW_DRAW_TRIES
const val SUPERSQUARE_K_MIN: Double = SUPERSAW_K_MIN
const val SUPERSQUARE_K_MAX: Double = SUPERSAW_K_MAX
const val SUPERSQUARE_POOL_SIZE: Double = SUPERSAW_POOL_SIZE
const val SUPERSQUARE_REFRESH_EVERY: Double = SUPERSAW_REFRESH_EVERY
const val SUPERSQUARE_SELECTION: String = SUPERSAW_SELECTION
const val SUPERSQUARE_WARMUP: Double = SUPERSAW_WARMUP

// ── Super-triangle (unison) ──────────────────────────────────────────────────────────────────────
// The super-triangle stacks the pulse shape with fully-open flanks (1.0/1.0); its own unison knobs,
// seeded to the super-saw values.

/** Super-triangle center-weighted gain falloff. Starts equal to the super-saw. */
const val SUPERTRI_SIDE_ATTEN: Double = SUPERSAW_SIDE_ATTEN

/** Super-triangle per-voice amplitude jitter. Starts equal to the super-saw. */
const val SUPERTRI_GAIN_JITTER: Double = SUPERSAW_GAIN_JITTER

/** Super-triangle detune spacing shape. Starts equal to the super-saw. */
const val SUPERTRI_SPREAD_POWER: Double = SUPERSAW_SPREAD_POWER

/** Super-triangle center-voice jitter scale. Starts equal to the super-saw. */
const val SUPERTRI_CENTER_JITTER_SCALE: Double = SUPERSAW_CENTER_JITTER_SCALE

/** Super-triangle phase pool knobs. 1/k² harmonics → the fundamental nearly IS the note, so the
 *  accepted band sits higher than the saw's (provisional — by-ear pass pending, doc §4/§9.1).
 *  A higher band is rarer per draw (P ≈ 0.17 at unison 11), so the search is deeper: 16 tries
 *  → ~95 % of notes land in-band instead of falling back to closest-candidate. */
const val SUPERTRI_PHASE_POOL: Double = SUPERSAW_PHASE_POOL
const val SUPERTRI_DRAW_TRIES: Double = 16.0
const val SUPERTRI_K_MIN: Double = 0.40
const val SUPERTRI_K_MAX: Double = 0.65
const val SUPERTRI_POOL_SIZE: Double = SUPERSAW_POOL_SIZE
const val SUPERTRI_REFRESH_EVERY: Double = SUPERSAW_REFRESH_EVERY
const val SUPERTRI_SELECTION: String = SUPERSAW_SELECTION
const val SUPERTRI_WARMUP: Double = SUPERSAW_WARMUP

// ── Super-sine (unison) ──────────────────────────────────────────────────────────────────────────
// The super-sine stacks pure sines on the shared super-saw unison engine; its own knobs, seeded to
// the super-saw values.

/** Super-sine center-weighted gain falloff. Starts equal to the super-saw. */
const val SUPERSINE_SIDE_ATTEN: Double = SUPERSAW_SIDE_ATTEN

/** Super-sine per-voice amplitude jitter. Starts equal to the super-saw. */
const val SUPERSINE_GAIN_JITTER: Double = SUPERSAW_GAIN_JITTER

/** Super-sine detune spacing shape. Starts equal to the super-saw. */
const val SUPERSINE_SPREAD_POWER: Double = SUPERSAW_SPREAD_POWER

/** Super-sine center-voice jitter scale. Starts equal to the super-saw. */
const val SUPERSINE_CENTER_JITTER_SCALE: Double = SUPERSAW_CENTER_JITTER_SCALE

/** Super-sine phase pool knobs. K is the ENTIRE note (no other harmonics), so the band sits
 *  highest of the family (provisional — by-ear pass pending, doc §4/§9.1).
 *  The high band is RARE per random draw (P ≈ 0.07 at unison 11) — at 5 tries 70 % of notes
 *  would miss it and the closest-candidate fallback would quietly become K-maximization (the
 *  thin/buzzy failure banding exists to avoid). 40 tries → ~94 % in-band; still ≤ 1 ms of
 *  note-on math. Guarded by the reachability cases in PhasePoolSpec. */
const val SUPERSINE_PHASE_POOL: Double = SUPERSAW_PHASE_POOL
const val SUPERSINE_DRAW_TRIES: Double = 40.0
const val SUPERSINE_K_MIN: Double = 0.50
const val SUPERSINE_K_MAX: Double = 0.80
const val SUPERSINE_POOL_SIZE: Double = SUPERSAW_POOL_SIZE
const val SUPERSINE_REFRESH_EVERY: Double = SUPERSAW_REFRESH_EVERY
const val SUPERSINE_SELECTION: String = SUPERSAW_SELECTION
const val SUPERSINE_WARMUP: Double = SUPERSAW_WARMUP

// ── Pulse family (square / pulse / pulze / triangle share one shape) ──────────────────────────────
// square / pulse / pulze are one pulse oscillator (duty Ignitor slot; 0.5 = square). Each edge is a
// finite-slope flank, as a fraction of its plateau: 0 = sharpest (just the minimum floor below), 1 = full
// ramp; the rounded square and pulse read the shape through a one-sample box like the saw (KLANG-00430). Both flanks = 1 (at duty 0.5) → a triangle (the `tri`
// factory hardcodes 1.0/1.0).

/** Minimum flank length in **samples** (a floor on every edge, like the saw: edges are never truly
 *  instant and high notes soften with pitch). The rounded pulse reads it through a one-sample box, so the
 *  edge's kernel is this flank times one sample: at 1 sample it is the saw's, the two-point PolyBLEP's (the
 *  maintainer, 2026-11-11: "let the square have the same edge width as the saw"; it was 2 samples, a trapezoid
 *  kernel 3 samples wide and duller at the top, KLANG-00430). The Katalyst's square knob LFO reads it too. */
const val PULSE_MIN_FLANK_SAMPLES: Double = 1.0

/** Pulse rising-edge flank fraction of its plateau (0 = sharpest / min floor, 1 = full ramp). */
const val PULSE_RISE_FLANK: Double = 0.0

/** Pulse falling-edge flank fraction (0 = sharpest / min floor, 1 = full ramp). */
const val PULSE_FALL_FLANK: Double = 0.0

// ── Crackle (chaotic recurrence) ───────────────────────────────────────────────────────────────────
// SuperCollider's Crackle map: y[n] = |chaos·y[n-1] − y[n-2] − CRACKLE_C|, then DC-blocked to bipolar
// pops. No PRNG — typically cheaper than the dust it used to alias. Tune by ear.

/** Default chaos parameter (SC's classic 1.5 → clear crackle; ~1.0 sparse, ~2.0 dense/noisy). */
const val CRACKLE_CHAOS_DEFAULT: Double = 1.5

/** Upper bound on chaos — the map diverges for chaos ≳ 2, so coerce there (numerical stability). */
const val CRACKLE_CHAOS_MAX: Double = 2.0

/** Small constant offset in the chaotic map (SC uses 0.05). */
const val CRACKLE_C: Double = 0.05

/** DC-blocker pole (≈35 Hz high-pass @ 44.1k) that recenters the unipolar map to bipolar pops. */
const val CRACKLE_DC_POLE: Double = 0.995

// ── White-noise spectral tilt ("color") ────────────────────────────────────────────────────────────
// One-pole tilt after the white source: color 0 = flat white (filter bypassed → perf-neutral default);
// <0 crossfades toward the one-pole LP (darken, −6 dB/oct above the pivot); >0 toward the complementary
// HP (brighten). Range −1..1.

/** Default tilt (0 = flat white, filter bypassed). */
const val NOISE_TILT_DEFAULT: Double = 0.0

/**
 * One-pole LP coefficient for the tilt pivot (`g` in `lp += g·(x−lp)`) at [NOISE_COEFF_REFERENCE_RATE]: a corner near
 * 1.24 kHz. The engine scales it to the device's rate, `1 - (1 - g)^(48000 / fs)`, so the corner is the same at every
 * rate (KLANG-00430, audit finding L3-10). Tune by ear.
 */
const val NOISE_TILT_LP_COEF: Double = 0.15

/**
 * The rate at which the white tilt's [NOISE_TILT_LP_COEF] and brown noise's `leak` are given: their per-sample values
 * hold at 48 kHz, and the engine scales each to the device's rate so its corner stays where it is at 48 kHz.
 */
const val NOISE_COEFF_REFERENCE_RATE: Double = 48000.0

// ── Brown noise ──────────────────────────────────────────────────────────────────────────────────
/**
 * The white leak `k` in `out = (out + k·white)/(1+k)` per sample at [NOISE_COEFF_REFERENCE_RATE]. Lower = deeper/slower
 * brown. The engine scales it to the device's rate (the pole `1/(1+k)` to the power `48000 / fs`), so the corner stays.
 */
const val BROWN_LEAK_DEFAULT: Double = 0.02

// ── Dust ─────────────────────────────────────────────────────────────────────────────────────────
/**
 * Impulse density, 0..1 of dust's 200 impulses per second (so 40 a second): the voice's `density` slot default and the
 * chain's `Kat.dust` default (KLANG-00497 gave the literal its one home).
 */
const val DUST_DENSITY_DEFAULT: Double = 0.2

/** Heavy-tailed amplitude exponent: 1 = uniform (default, behavior-preserving); >1 = rare-loud pops. */
const val DUST_TAIL_DEFAULT: Double = 1.0

/** Bipolar flag (>0.5 = on); 0 = unipolar (today's behavior). */
const val DUST_BIPOLAR_DEFAULT: Double = 0.0
