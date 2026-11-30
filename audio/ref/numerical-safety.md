# Numerical Safety in Audio DSP

Reference for choosing safety bounds in real-time audio arithmetic — what to do
about NaN, Inf, subnormals, and runaway feedback. Grounded in conventions from
SuperCollider, JUCE, Faust, ChucK/STK, Pure Data, and CSound, not invented.

## The three failure modes

1. **NaN poisoning** — `0/0`, `log(-x)`, `sqrt(-x)`, `0^negative`, `Inf - Inf`. One NaN
   sample, one filter cycle later, the entire voice is silent (NaN propagates
   through filter state forever).
2. **Inf overflow** — `1/0`, `pow(big, big)`, `exp(huge)`. Same as NaN once it
   feeds into a multiplication.
3. **Subnormal stalls** — Float values below `~1.18e-38` (or Double below `~2.23e-308`)
   are computed in microcode on x86 and can be 10–100× slower than normal arithmetic.
   Audible as CPU spikes when a filter's tail decays through the subnormal range.

## Three industry strategies

| Strategy                               | Used by                               | Mechanism                                                                                                                               |
|----------------------------------------|---------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|
| Hardware FTZ + per-filter snap-to-zero | JUCE, modern plugins                  | Set MXCSR FTZ/DAZ flag once; snap tiny residuals (`< 1e-8`) inside IIR state. **No upper bound** — overflow is the algorithm's problem. |
| Per-UGen `zap-to-zero` bounds          | SuperCollider, ChucK/STK, Pure Data   | Apply explicit `[lo, hi]` clamp at both ends; values outside the range → `0`. Opt-in per algorithm.                                     |
| DC-offset noise injection              | CSound, Pirkle textbook, KVR practice | Add a tiny constant (`~1e-25`) to keep state out of the subnormal zone; rely on algorithm dynamics for upper bound.                     |

There is **no AES standard** for "internal arithmetic safety bounds." Each
framework picks its own point on the curve.

## The de facto numerical convention

When a framework picks an explicit zap-to-zero range, it almost always lands at
**`1e-15` (lower) / `1e15` (upper)** for single precision — and Klang follows
this convention.

| Framework                     | Lower              | Upper     | Source                                                             |
|-------------------------------|--------------------|-----------|--------------------------------------------------------------------|
| SuperCollider `zapgremlins`   | `1e-15f`           | `1e15f`   | `include/plugin_interface/SC_InlineUnaryOp.h:58-70`                |
| ChucK / STK `CK_DDN_*`        | `1e-15`            | `1e15`    | `chuck/src/core/chuck_def.h:201-206` (identical to SC)             |
| Pure Data `PD_BIGORSMALL`     | `~5.4e-20`         | `~1.8e19` | `pd/src/m_pd.h:940-945` (exponent-range test, slightly looser)     |
| JUCE filter design floor      | `1e-15`            | —         | `juce_dsp/filter_design/juce_FilterDesign.cpp:411-412` (`-300 dB`) |
| JUCE IIR snap-to-zero         | `1e-8f`            | —         | `juce_FloatVectorOperations.h:38-44` (lower only, no upper)        |
| Faust `EPSILON` (single)      | `1.19e-7f`         | —         | `maths.lib` (machine epsilon, used for "is-zero" guards)           |
| Faust `MIN` (FTZ)             | `1.175e-38f`       | —         | `maths.lib` (subnormal threshold)                                  |
| CSound denormal flush         | `1e-30f`           | —         | `csound/include/sysdep.h:432-449` (DC-offset trick)                |
| KVR community noise injection | `1e-15` to `1e-25` | —         | square-wave or DC-offset, not a clamp                              |

**`1e-15 / 1e15` corresponds to ±300 dBFS** — well below any audible signal (24-bit
audio dynamic range is ~144 dB; 32-bit float audio ~192 dB), well above the
subnormal cliff (`1.18e-38`).

**Tiers without precedent for arithmetic safety:**

- `1e-5 / 1e5` (±100 dB) — JUCE uses `-100 dB` only as a *display* floor (`Decibels::defaultMinusInfinitydB`), never
  internal arithmetic.
- `1e-9 / 1e9` (±180 dB) — **no framework uses this**. Closest is JUCE's `1e-8f` snap-to-zero, but JUCE only applies it
  in IIR state and has no upper bound at all. Tighter than needed for denormal protection (real subnormals start at ~
  1e-38) and risks clipping legitimate ultra-quiet tails (long-time-constant compressor sidechains, reverb decays).

## Klang's choice

Klang uses **`SAFE_MIN = 1e-15f` / `SAFE_MAX = 1e15f`** for arithmetic safety,
matching SuperCollider/ChucK convention exactly.

The constants live in `audio_be/src/commonMain/kotlin/utils/numerical_safety.kt`.

### Where guards apply

- **Divisor-class ops** (`Div`, `Mod`, `Recip`) — divisor magnitude is clamped
  to `≥ SAFE_MIN`, sign preserved. Prevents `1/0` or `1/subnormal` overflow.
  `Div` alone treats a divisor of EXACTLY zero as zero (maintainer, 2026-09-15): a
  block-constant zero is a dead branch that renders nothing upstream (a block-constant
  infinity too, its quotient is a zero and the optimizer's reciprocal of it is a zero
  multiplier), a zero sample in a divisor signal zeroes that sample. Tiny non-zero divisors
  keep the clamp. The optimizer folds a literal zero divisor to a zero multiplier on the same
  rule, the subtree still built so build-time draws stay in step. `Recip` is the deliberate
  exception: `x.recip()` at zero still takes the `SAFE_MIN` substitution (about `SAFE_MAX`),
  so `1 / x` written two ways gives two answers at exactly zero; do not "fix" it.
- **A zero multiplier is a dead branch** (same date): `Times`, the scalar `mul(0.0)` door and
  an `Affine` with a block-constant multiplier of exactly zero render nothing upstream and
  fill zero (the add alone for the Affine); an `EqCore` parallel tap at gain zero does not run
  its band and adds a bare `+ 0.0`, bit for bit what the chain does. The sign of those zeros
  and the upstream's state (a noise node's draws from the voice's stream) are what that costs.
  The one op that can tell `-0.0` from `+0.0` is `Pow` with a negative odd exponent
  (`±SAFE_MAX`); everything else (`Div`, `Recip`, `Mod`, `Log`, `Sqrt`, `Sign`) treats them alike.
- **Output-clamp ops** (`Times`, `Pow`, `Exp`, `Sq`) — output magnitude is
  clamped to `≤ SAFE_MAX`, sign preserved. Prevents runaway products from
  overflowing Float.
- **Naturally bounded ops** — `Plus`, `Minus`, `Lerp`, `Range`, `Min`, `Max`,
  `Clamp`, `Tanh`, `Abs`, `Sign`, `Floor`,
  `Ceil`, `Round`, `Frac`, `Sqrt`, `Log` — output bounded by their inputs
  or by their algebraic properties; no extra guard needed. `Neg` is a multiply by
  `-1` since 2026-09-15 (no dedicated ignitor), so it clamps like `Times`.

### Round-trip guarantees

- `1 / SAFE_MIN = SAFE_MAX` ✓ as design intent — NOT an FP bit-fact: `1.0 / 1e-15`
  evaluates to `9.999999999999999e14`, strictly BELOW `SAFE_MAX`. Consequence: a
  reciprocal of a safeDiv'd value can never engage `safeOut` (no further clamp
  needed, for the stronger reason that the clamp is unreachable there).
- `SAFE_MAX² = 1e30` is still finite Float (`Float.MAX_VALUE ≈ 3.4e38`), so
  even an unclamped square between two max-safe values doesn't overflow.

## Non-finite inputs: where a pattern's NaN is stopped

The rule on every surface is the wire's NaN rule (`/dsl-design` section 4): a non-finite value a pattern writes
reads as UNSET. It is not a clamp: every finite value passes raw (the Motor stays raw). A NaN that gets into a
voice multiplies through the tree for as long as the voice lives and reaches the cylinder mix. The cylinder's stages
do not latch on it (each reads a bad sample as 0 or flushes its state; the duck since KLANG-00425, below), but the mix
itself carries it on, and through the shared mix it silences every playback while it lasts. So each reader
substitutes at its own read, once:

- **The `IgnitorDsl.Param` leaf** (`IgnitorDslRuntime`, where a slot resolves against `ignitorParams`): a non-finite
  OVERRIDE takes the slot's authored default. It does not touch the authored default itself: an instrument that
  declares an infinite release asks for a drone. Guard: `VoicePregainWireSpec`.
- **The raw bag read** left in `VoiceFactory` (`analog`, read once per voice). Guard: `VoiceBagGuardSpec`.
  (An `+Infinity` `analog` once made every sample of the voice NaN through the saturating SVF branch.)
- **`gain`**: a non-finite wire gain reads 1.0 in `VoiceFactory`, the only production path that builds a voice;
  `Voice` stores what it is given. Guard: `VoiceGainWireSpec`.
- **`pan`**: a non-finite wire pan reads 0.5 (the centre) in `VoiceFactory`, its one reader; sprudel's `toVoiceData`
  sends a non-finite pan as unset too. Raw, `coerceIn` kept a NaN and the voice wrote NaN into its cylinder for its
  whole life (audit L1-01). Guards: `VoicePanPitchWireSpec`, sprudel's `WirePanSpec`.
- **`freqHz`**: read once at the top of `VoiceFactory.makeVoice` for both branches; non-finite reads as unset (an
  instrument gets 0.0, a sample its own pitch). The sample's pitch RATIO is guarded too: one with no number in it
  (0/0 from a sample whose own pitch is 0, a NaN pitch) reads 1.0. Raw, a NaN made a sample's playhead NaN and the
  Karplus family (`pluck`, `string`, `superpluck`, `ks`) NaN from the first sample (audit L1-02). Guard:
  `VoicePanPitchWireSpec`.
- **The times of a scheduled voice** (`VoiceScheduler`): a non-finite `startTime` is refused before the heap and
  counted as dropped (a NaN broke the heap's order and hid the voices after it, audit L1-04); a non-finite
  `playbackStartTime` on a playback's first voice reads as "now" (it made the epoch non-finite, audit L1-05). A
  non-finite `gateEndTime` becomes a gate of 0 frames in the factory (`toInt` of a NaN is 0). Guard:
  `VoiceSchedulerNonFiniteTimesSpec`.
- **The duck's side chain** (`Ducking.stepGain`): a NaN level reads as a full duck for that sample, as an infinity
  does, and never enters the envelope's state (it latched the duck for its whole life and silenced every playback
  through the shared mix, audit L7b-01). Guard: `DuckingSpec`.
- **The gate**: a stage whose gating knob resolves non-finite is not built, which is what keeps `SLOT_UNSET`
  (NaN) out of the DSP (`audio/ref/off-values.md`). An UNGATED knob needs its own substitution: the envelope's
  sustain (`AdsrIgnitor`, `finiteOr`), and the pitch modulators' amounts (`PitchModFactories`: accelerate's and the
  pitch envelope's `semitones`, FM `ratio` and `depth`, each with its node's default; the two pitch sustains already
  had it; the vibrato `rate` and `semitones` too until pitch pipeline 7b composed the vibrato, whose non-finite reads
  live in its row of `audio/ref/off-values.md`). Raw, a NaN amount froze the oscillator into a DC hold. Guard: the NaN
  rows of `PitchModSafetyTest` (2026-10-07). The `drive` node's amount since KLANG-00429 (audit L5-11): an amount
  that is a signal (not a leaf, so not gated) and reads non-finite in a block is unset there, and unset is off, so
  `DriveIgnitor` copies its input through for that block (`x.drive(Ignitor.param("d", NaN).add(0))` rendered all NaN).
  Guard: `DriveAmountNonFiniteSpec`.
- **Katalyst slots**: a non-finite knob is the stage's declared OFF state (`audio/ref/katalyst.md`).
- **A stage that caches its config never rebuilds on a NaN** (NaN != NaN): it compares the substituted value, or
  compares the arriving value with `sameKnob`, which takes two NaN as equal (`audio/ref/katalyst.md`).
- **Not a render path**: `GraphCensus` (a benchmark diagnostic) reads the bag as the build does: a non-finite slot
  takes the slot's default.

Two things the guards do NOT cover: a q or cutoff EXPRESSION can still overflow (`Plus` and `Minus` are clamp-free
by contract, so two 1e308 params sum to an infinity), and the Karplus family writes `filtered * decay` into its
delay line with `decay` read raw, so an authored `decay > 1` diverges. The second is authored character. The rule
for new code: a NEW node on the audio spine that can emit a non-finite sample from finite input owes a
substitution at its own read.

### Four extreme raw values that end in NaN: documented, not clamped

Decided (maintainer, 2026-11-11, KLANG-00425 N2): "We make the failures visible but keep the motor raw." Four finite
knob values, all far outside any musical range and all reachable only as raw values (`ignp`, `katp`, an authored
instrument or chain), turn into a NaN in the voice or the cylinder, and through the shared mix a NaN silences every
playback until it ends. They are NOT clamped and get no per-sample guard:

- the Karplus family's `feedback` (`ks`, `pluck`, `string`, `superpluck`) at plus or minus 1e308: NaN in the mix
  within the first 6 blocks;
- the perlin sources' `rate` (`perlin`, `perlinnoise`) at plus or minus 1e308: NaN within 2 blocks;
- the reverb's `wet` (the `reverb.wet` slot and an authored `reverb(wet = ...)`) at plus or minus 1e308: a
  non-finite cylinder in most blocks (110 of 131 in the audit's run), an authored one silenced 13,307 frames;
- the bare `drive` node (an authored `drive` without a shaper behind it) from amount 257 on: its gain
  `10^(1.2 * amount)` is infinite, so a nonzero sample leaves as an infinity and an exact zero (silence) as a NaN;
  256 is finite. Behind a `shape` the core's guard catches both, as the fused `distort` does (audit L4-11).

Recorded with KLANG-00497 (2026-11-28, audio review round 1, MINOR 3), not yet a decision of the maintainer and so not
counted in the four: **brown noise's `leak`** at a sample rate under 48 kHz from about 1e284 on. The law scales the
leak to the rate, `(1 + leak)^(48000 / fs)`, and that power is infinite there, so the walk reads infinity over infinity
and latches NaN: on a voice for the note's life, and since the law is shared (`NoiseCore.Brown`) on a chain's
`Kat.brownnoise(leak)` too, there on the cylinder's shared bus for as long as the cylinder runs. At 48 kHz the power is
the leak itself and finite. Not clamped: a change of the law is the maintainer's to decide.

What makes them visible: the house stage counts the non-finite samples its limiter stores as 0 ("poison seen",
`HouseStage.nonFiniteSamples`), and every diagnostics report carries the count (`Diagnostics.nonFiniteSamples`). The
count costs nothing on a finite block: it is taken on the branch the limiter's ring write already takes for a
non-finite sample. Measured in `AuditSafetyRepro` (the "NaN source" and "non-finite" rows, and L4-11's).

### A non-finite sample: the rule

Decided (maintainer, 2026-11-11, KLANG-00432, audit L4-08): **a stage that STORES a sample to play it later stores a
non-finite one as 0, everything else stays raw, and the house stage counts what reaches it.** So one bad sample is
never played again by a store, a stage that does not store answers it with its own arithmetic (the table below says
what that is, stage by stage), and nothing adds a per-sample finite guard to the inner math for it. What reaches the
output is visible: the house limiter's ring stores it as 0 and counts it ("poison seen", above).

The stores: the `coarse` hold (`finiteOrZero` on each take: an infinity was held for `factor` frames, audit L4-07),
the shimmer's grain ring (a NaN was stored and replayed by a later grain, audit L4-06; an infinity is clamped to the
ring's rail of 2 as before) and the house limiter's lookahead ring. Guards: `CoarseLawSpec`, `ShimmerSchedulerSpec`,
`HouseStageSpec`.

What one NaN and one +Infinity SAMPLE become at each stage (read from the code; the stage probe's `nan` and `+inf`
rows measure most of them, `AuditSafetyRepro` the rest):

| Stage | A NaN sample | A +Infinity sample | Kind |
|---|---|---|---|
| `Times` (the tremolo), `Affine` (`safeOut`) | 0 | 1e15 (`SAFE_MAX`) | arithmetic: the output-clamp contract above |
| `DriveIgnitor` (the bare `drive`) | raw | raw | raw |
| `AdsrIgnitor` | raw; at a gain of exactly 0 a NaN | raw; at a gain of exactly 0 a NaN (`0 * Inf`) | raw |
| The SVF (lowpass, highpass, bandpass, notch) | one non-finite output sample, then clean (the output is written before the state's flush) | the same | raw |
| `OnePoleLowpassIgnitor` | 0 (the output is the flushed state) | 0 | raw |
| `DcBlocker` (a distort core, the voice's, the house stage's) | two non-finite output samples, then clean | the same | raw |
| `CrushCore` | 0 | 1.0 (its clamp) | raw |
| `coarse` | 0, held | 0, held | STORES: 0 |
| `DistortionCore` | 0 | 1 for the clipping shapes; 0 for `gentle`, `softsat`, `fold`, `linearfold`, `sineshaper` (their `Inf / Inf` or `sin(Inf)` is a NaN, then guarded) | raw |
| The shimmer's grain ring | stored as 0 | stored as the ring's rail, 2 | STORES: 0 (an infinity the rail) |
| The phaser | wet path `finiteOrZero`, dry path raw | the same | raw |
| `Oversampler` | 0 at the input of every stage | 0 | raw (its stages' own guard) |
| `SemitonesToRatioIgnitor` | ratio 0 | ratio 1e15 (-Infinity: 0) | arithmetic |
| `DeviationToRatioIgnitor` | raw | raw | raw |
| The house limiter's lookahead ring | stored as 0, counted | stored as 0, counted | STORES: 0, counts (`HouseStage.nonFiniteSamples`) |

The house DC blockers in front of that limiter pass a bad sample out twice (so one bad sample on the mix counts as 2
per channel), and since KLANG-00432 (audit L8-01) they drop their feedback state above 1e3 as well
(`HouseStage.HOUSE_DC_STATE_BOUND`), so a huge FINITE block does not linger as seconds of DC either.

## Closed gaps

All known gaps as of 2026-04-27 have been addressed. Kept here for
historical reference and to make the regression-test surface obvious.

| File:fn                                         | Issue                                                                                                                                                                | Closed by (date / fix)                                                                                              |
|-------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------|
| `PitchModFactories.kt::vibratoModIgnitor`       | `2.0.pow(...)` overflowed Float for large `depthSemitones`, poisoning phase accumulators.                                                                            | 2026-04-27 — wrapped in `safeOut(...)`.                                                                             |
| `PitchModFactories.kt::accelerateModIgnitor`    | `2.0.pow(amountVal * progress)` accumulated multiplicatively past `Float.MAX_VALUE`.                                                                                 | 2026-04-27 — `safeOut(ratio.toFloat())` per sample.                                                                 |
| `PitchModFactories.kt::pitchEnvelopeModIgnitor` | `2.0.pow(amountVal * envLevel / 12.0)` overflowed for `                                                                                                              | amount                                                                                                              | > ~440`.                                               | 2026-04-27 — wrapped in `safeOut(...)`.                             |
| `PitchModFactories.kt::fmModIgnitor`            | `effectiveDepth / freqHz` only guarded `freqHz <= 0`, not sub-Hz pitches from heavy detune.                                                                          | 2026-04-27 — `safeDiv(freqHz.toFloat())` + `safeOut` on output.                                                     |
| `utils/phase_wrap.kt::wrapPhase`                | O(N) `while (p >= period) p -= period` loop hung the audio thread when given any extreme phase (Inf/NaN, or huge phase increments from upstream pitch-mod overflow). | 2026-04-27 — O(1) modulo fallback for out-of-range; recover `0.0` for `Inf`/`NaN`. Common-case fast path preserved. |

The filter, envelope, and effect runtimes were all verified correctly guarded
in the same review (cutoffs clamped before `tan()`, IIR state flushed, today by
`flushState`, feedback paths bounded by explicit clamps). No gap in the
audio-rate path was known at that review; the ones found since are in the
sections above.

## Why this matters — the lesson

The arithmetic safety contract sets a per-op invariant: "your output magnitude
is in `±SAFE_MAX`, never `NaN`/`Inf`." That's necessary but not sufficient.
**Downstream consumers also have to handle the bounded-but-huge case in O(1)
time.** This is the trap we walked into:

1. The arithmetic batch added `safeOut`/`safeDiv` to the new ops.
2. A code review found four pitch-mod factories (`vibrato`, `accelerate`,
   `pitchEnvelope`, FM) doing unguarded `2.0.pow(...)` and `/ freqHz`. We
   patched those — applying the same `safeOut`/`safeDiv` discipline.
3. We added a stress test: extreme `depth=10000` vibrato feeding into a sine
   oscillator — to verify the safety clamp prevents voice silencing.
4. The test **hung the build**. Cause: the per-op contract correctly clamped
   the pitch ratio at `SAFE_MAX = 1e15`. But that "safe" ratio fed into
   `wrapPhase`, which used `while (p >= period) p -= period` — O(N) where N
   is the overshoot count. With a phase increment of `~6e13`, the loop
   iterated `~10¹³` times **per sample**.
5. Fix: make `wrapPhase` O(1) for any input via a modulo fallback when the
   phase is way out of range, plus an `Inf`/`NaN` recovery path. Common case
   (overshoot by ≤1 period) keeps the fast subtraction path.

**Generalised principle for any new audio-rate code:**

> "Safe" means **finite** and within `±SAFE_MAX` — it does NOT mean **small**.
> Any code that consumes a value bounded by the safety contract must run in
> O(1) regardless of the value's magnitude. Subtraction loops, retry loops,
> fixed-point Newton iterations, and any state mutation that scales with
> input magnitude are landmines. Use modulo, branchless arithmetic, or
> single-step bounded iteration.

When adding a new oscillator, filter, or modulator: ask **"what does my
algorithm do if the upstream signal is `+SAFE_MAX`?"** If the answer is
"loops a billion times" or "overflows my own state", add a guard. The
`wrapPhase` fix is the canonical pattern.

## Why not also do hardware FTZ?

We could (and probably should, eventually) also enable FTZ/DAZ on JVM/JS where
available. But it's a *complement* to the explicit bounds, not a replacement —
hardware FTZ catches subnormals only, not Inf/NaN. The explicit bound is the
contract; FTZ would just remove the per-sample branch on the lower side.

JS Web Audio worklets don't expose MXCSR; we have to use explicit bounds.
JVM has `-XX:UseFTZForFloats` but it's not portable across vendors.

## Reading list

- **Julius O. Smith**, *Spectral Audio Signal Processing* and *Filters* — `ccrma.stanford.edu/~jos/`. Stability via
  coefficient choice; no specific epsilon thresholds prescribed.
- **JUCE source** — `JUCE_SNAP_TO_ZERO` macro, `juce_Decibels.h`, `juce_FilterDesign.cpp`.
- **SuperCollider source** — `SC_InlineUnaryOp.h::zapgremlins`.
- **Faust libraries** — `maths.lib` for epsilon constants and `FTZ()` helper.
- **Will Pirkle**, *Designing Audio Effect Plugins in C++* — recommends DC-offset noise injection (the KVR-canonical
  approach).
- **Intel Optimization Reference Manual** — FTZ/DAZ section on subnormal handling.
- **AES17** — measurement standard for digital audio (defines dB references but not safety bounds).

## History

- 2026-04-27 (initial): research surveyed across JUCE, SuperCollider, Faust,
  ChucK/STK, Pure Data, CSound, Web Audio. `SAFE_MIN = 1e-15f` /
  `SAFE_MAX = 1e15f` adopted (matching `zapgremlins`). Contract applied to the
  new arithmetic ops shipped in the IgnitorDsl arithmetic batch. Distort path
  switched to unconditional DC-block.
- 2026-04-27 (follow-up): code review identified four pre-existing pitch-mod
  factories with the same hazard class. Closed all four with
  `safeOut`/`safeDiv`. Stress test exposed `wrapPhase` as a downstream O(N)
  consumer of bounded-but-huge inputs; rewritten as O(1) modulo with
  `Inf`/`NaN` recovery. New runtime tests for arithmetic ops + pitch-mod
  factories landed (60 + 12 tests).

See KLANG-00092 (ignitor dsl arithmetic batch)
and the original research scratch file at `tmp/audio-safety-bounds-research.md`.
