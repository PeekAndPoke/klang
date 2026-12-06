# Audio backend constraints: paste into every audio review prompt

The engine carries a large body of **deliberate** decisions. A reviewer who "fixes" one of these makes
things worse. Paste this list into every audio-engineer reviewer prompt (template in `SKILL.md`) and
into any brief that touches `audio_be`, `audio_bridge`, `audio_fe` or `audio_jsworklet`. Background:
`audio/MEMORY.md` and `docs/tasks-archive/`.

Moved here 2026-09-27 from the audio backend audit brief (§7), which closed that day
(KLANG-00224 (audio backend audit)). An entry naming code that has since
gone is removed when someone notices, not kept for history.

- **Raw Motor**: no defensive checks in the inner math, no safety clamps on user-facing params;
  defend at integration points (`ShapingFuncs.kt`, the KDoc at the top).
- **Reverb's `+ ANTI_DENORMAL` is a deliberate exception** to the engine-wide `flushState()`
  convention; the consistent version cost about +11 % per sample and was reverted 2026-05-19.
- **The SVF's feedback is never capped with a tanh.** Two saturation attempts that did that failed and were
  reverted. What exists instead: lowpass and highpass at `analog > 0` take the diode-pair damping path in
  `Ignitor.svf` (state-dependent, `audio_be/.../ignitor/IgnitorFilters.kt`); bandpass, notch and the resonators are
  linear. Further warmth comes from upstream.
- **The OnePole HPF cutoff bias is documented, not corrected.**
- **The house limiter's lookahead is the only one that is always on** (5 ms, `HouseStage`, not authorable). An
  authored lookahead (the Katalyst `compressor(..., lookahead)` and `limiter(..., lookahead)`, phase 3 step 12 C2,
  maintainer 2026-09-27) is the author's choice and runs anywhere: the cylinder or playback it sits on runs late by it,
  and nothing compensates. Do not add compensation, and do not forbid it on a cylinder. It is fixed per chain (it
  sizes a ring), bounded by `Compressor.MAX_LOOKAHEAD_SECONDS`, and it is never a sprudel slot.
  The UI's clock reports an authored lookahead: every diagnostics report's output latency carries the engine's own
  (`PlaybackEngineDispatcher.latencyFrames`: the house lookahead plus the longest master chain's, an authored lookahead
  or a region's delay; KLANG-00431 D3). That is reporting, not compensation: the audio stays uncompensated.
- **The reverb `size` bounded to normalized 0..1 (authored 0..10) is deliberate** (maintainer,
  2026-09-16). Normalized 1.0 is comb feedback 0.98; unity sits at about 1.071, and past it the comb
  network has no steady state. The soft-cap alternative was measured (DC rail, AC-RMS 0.0) and
  reverted 2026-08-03. See `Reverb.normalizeSize`.
- **Accepted and intentional, each documented:** triangle aliasing (no PolyBLEP), no clip at `Voice.ignite`
  (no stage bounds its output: the `distort` doors build `classic()`'s fused distort and `shape()` is its law at unity
  drive, no soft cap since KLANG-00432 L4-05), the unconditional DC-block on distort, cylinder last-writer-wins,
  `rectify()`'s hard clip, the body filter's fixed (non-note-tracking) resonances, `crackle`'s sound
  change, body and vowel at cylinder level.
- **`Ignitor` is deliberately NOT a `fun interface`**: SAM turns captured `var`s into JS `ObjectRef`.
- **`PhaserCore.step` must stay `inline`**, its state `internal` (about 25 % JVM / 60 % JS otherwise).
- **`DelayLine`: no per-sample `isFinite`**: it cost about +33 % JVM / +30 % JS, removed 2026-05-22.
- **`Reverb.combPeakAbs()` and `DelayLine.tapWindowPeakAbs()` are scans, not for per-block use** (the reverb's
  is about 28k samples): they run once per switch-off of their stage and in a chain swap's one-off drain measurement, never
  per block. The delay's is skipped above a 1 s tap window (`KatalystDelayEffect.MAX_SCANNED_TAP_SECONDS`), where the countdown
  starts from the tail ceiling instead (KLANG-00428, 2026-11-10). The engine's tail questions are `TailCeiling` compares (`KatalystChain.hasTail()`, on a cylinder and at the output
  since phase 3 step 12 C3); `MasterBus` still asks only after `TAIL_CHECK_INTERVAL_BLOCKS` silent blocks, because a
  delay is silent between echoes and an output-only test would cut them.
- **A sounding resonator bank never retunes** (body and vowel, one class with two kinds, `KatalystResonatorEffect`,
  tidy-up step 12 (a)): a TABLE change (material, vowel, on) installs only into the pooled pair the swap does not
  hold, from zero state; off fades the pair in service to dry. Do not morph or retune the bands of the bank in service; the 5c-10 morph was rejected by ear
  (`ResonatorBank`'s KDoc). The blend is not the table: a `wet` or `floor` change glides the dry and wet coefficients
  of the sounding banks in place and leaves the bands alone, except that a mix landing at 0 zeroes their state, so a
  return starts them from rest (knob expressions step 5c, Q8 (a), maintainer 2026-10-11).
- **A chain's noise source is steady, on purpose, and `Kat.level()` reads its path's entrance** (KLANG-00497, maintainer
  2026-11-29, after a built-in gate failed three review rounds): a source has no gate, `hasTail` false,
  `soundsOnSilence` true, never `sustainsItself`; a cylinder holding one waits `SOURCE_SILENCE_GRACE_SECONDS` of
  silence; at a stop it fades out over 50 ms and stays silent (also when its chain lands after the stop); inside a
  region it renders at the base rate and is lifted. `Kat.level()` hears the path's INPUT, never its output, and in
  `bands` a single processor's `level` hears the signal before the split (the fix cost 8 percent of every `bands`
  chain in the browser and was undone). Do not add a gate back, make a source ring, move the read point, or wrap the
  band's processor.
- **The Katalyst chain's pass (`KatalystDsl.optimize`, KLANG-00468) has no kill switch and refuses on purpose.** It
  merges adjacent `eq` stages of numbers only; a `tap` in the later stage and any `Kat.param` section knob refuse a
  merge, and every other stage is a wall. Its promise is bit identity, not the voice optimizer's margin, so there is
  nothing to settle by ear: do not ask for a switch, for merging slot stages, or for folding gains. The promise rests
  on a chain's stages being in place before its first processed block (`KatalystChain.configureOnFirstBlock`): do not
  remove that as dead code.
- The chain's `crush` and `coarse` read their knob once per block with no glide, as a voice does and as the chain's
  sources do; a slot that moves steps at the block's edge, and a crush that crosses its identity (below 1 bit) steps
  from the identity to the grid with its DC: left raw by the maintainer (2026-11-30, KLANG-00503), the one exception
  to "every stage switches without a click". Not a finding to "fix" with a glide or a fade without asking. A chain
  `coarse` returning from its bypass starts fresh (decided the same day); a voice's does not.
- **Numerical contract**: `SAFE_MIN 1e-15` / `SAFE_MAX 1e15` (matches SuperCollider `zapgremlins`);
  "safe" means finite, **not** small: consumers must be O(1) regardless of magnitude.
- **Rejected optimisations, do not retry:** `fastCopy` (about 22x slower on JS), ProtoBuf for the
  wire format, snapshot-into-locals as a perf rule, the two SuperSaw *phase* fixes (dead ends,
  reverted by ear; the shipped fix is on the gain axis).
