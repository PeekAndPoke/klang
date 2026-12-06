# The door shapes, function by function

> The living home of the per-function door-shape table (decision D6, maintainer, 2026-09-23). Moved here on
> 2026-09-28 from section 3b of the archived phase 3 record
> (KLANG-00237 (builtin instruments)). The rule itself is `SKILL.md` section 2.

Walked one function at a time. The rule applied: the stage's own musical inputs stay on the door (the
phaser precedent), secondary knobs move to a builder behind `configure`, and a door with one defaulted
knob stays flat (`shape`, `distort`, whose temporary `oversample` left with KLANG-00214 step 4). A knob that nothing reads is removed, not moved.

| Door | Door parameters | Builder knobs | Notes |
|---|---|---|---|
| `lowpass`, `highpass` | `freq, q = 0.707, configure` | `passes`, `analog`, `humanize`, `env(semitones)`, `adsr(attack, decay, sustain, release, e => e.curves(attack, decay, release))` (nested since 3c) | the envelope is ONE `adsr` call, the pattern of the chain's own `adsr`; `env` and `adsr` each switch the cutoff envelope on and the other fills from the constants (the compound fill, now at the end of the lambda). The third positional argument becomes the lambda, which ends the `lowpass`/`lpf` positional trap |
| `bandpass`, `notch` | `freq, q = 0.707, configure` | as above without `passes` | |
| `drive` | `amount` | none | `driveType` is REMOVED everywhere (door, `IgnitorDsl.Drive`, the wire, `DriveIgnitor`): it had one value and nothing read it. `drive` is boost without shaping; every colour belongs to `shape` |
| `shape` | `shape = "soft"` | none | flat: one knob (its `oversample`, the D7 stopgap, left with KLANG-00214 (oversampling regions) step 4; a region is the way up). A slot knob, typed on the Kotlin door since typed doors S3c, with a `String` name form |
| `distort` | `amount, shape = "soft"` | none | flat for the same reason; matches sprudel's `distort` position for position |
| `oversampleBy`, `oversampleAtLeast` (Ignitor, 2026-10-31) | `factor, body` | none | KLANG-00214 (oversampling regions) step 1: an oversampling REGION, the body a required function from the signal to a signal (the `blend` branch's shape, checked as a branch is), not a `configure`. `factor` is a slot knob read once per note, a power of two, at most 16x; `oversampleBy` multiplies the incoming rate, `oversampleAtLeast` is a floor. No sprudel twin; the Katalyst twin since step 3a (its row below) |
| `pitchEnvelope` | `semitones, configure` | `adsr(attack, decay, sustain, release, e => e.curves(attack, decay, release))` (nested since 3c) | `releaseSec`, `curve` and `anchor` leave: release and curve were read and DISCARDED on both surfaces (the Ignitor runtime and the strip's `PitchEnvelopeRenderer`); the sustain replaces `anchor` and the release becomes real. An ADSR attacks from 0 where the old envelope attacked from the anchor; no song sets `anchor` or calls `penv`. The 12 call sites become `pitchEnvelope(24, x => x.adsr(0.001, 0.04, 0, 0))` |
| `tremolo` | `rate, depth, configure` | `shape(name)`, `range(from, to)` | `range` (2026-10-06, KLANG-00272 (oscillator phase knob)): where the LFO swing sits, in the -1..1 language of `range`, gain `1 + depth * that`, default `(-1, 0)` the classic dip; the Kotlin door has the same builder and shape since typed doors S3c (2026-10-16): `tremolo(rate, depth) { it.shape("square").range(0.ign, 1.ign) }`, `shape` with a typed `String` form beside the index form; sprudel has none by decision (see the asymmetries below). 3b added `shape`, `skew` and `phase`; `skew` and `phase` were dropped on 2026-09-29 when the tremolo became a composition of the oscillators (KLANG-00265 (tremolo as composition)). Rate first, like every Ignitor LFO door (`phaser`, `vibrato`); sprudel's `tremolo(depth, rate, shape)` says `rate` too (renamed from `sync` 2026-10-03, KLANG-00268 (tremolo rate naming parity)); its order differs on purpose: depth first is sprudel's bare-call rule, a bare call reads the pattern's values as the first parameter |
| `shimmer` | `wet, feedback = 0.5, tone = 4000, pitches, configure` | `floor` | the wet rule below; `dryFloor` becomes `floor` |
| `fm` | `modulator, ratio, depth, configure` | `adsr(attack, decay, sustain, release)` | `freq` stays HIDDEN: the walk first put `freq(hz)` on the builder, then the maintainer, shown the recorded decision of 2026-08-30 ("a hidden internal of the pitch machinery; the default IS the semantics"), kept it hidden (2026-09-24). The node always had the index envelope; the Kotlin door exposed it (the built-in `sgbell` uses it) and the script door did not, a two-doors gap this closes. No `adsrCurves` yet: the FM envelope has no curve support, and a knob that does nothing is not offered. The maintainer wants it LATER; follow-up in KLANG-00165 (envelope shape followups) §4 |
| `phaser` (Ignitor AND Katalyst) | `wet, rate, center, sweep, configure` | `floor` | ONE shape on both hosts. On the Katalyst the door parameters are OPTIONAL, and an omitted one means exactly what an omitted builder knob meant before: the bare stage's fixed default, never the owner voice. Only a `Param` slot reads the cylinder's `katp` state, whether `classic()` places it or an author writes it with `Katalyst.param`. The one home of what each bare stage carries is `KatalystStageDsl`'s KDoc in `KatalystDsl.kt`, with the data classes' constructor defaults. (Corrected 2026-09-24 by the 3d(ii) implementer and the round 1 reviewers, who read the code; the first wording was the coordinator's, written without it.) On the Ignitor `rate` stays required, so writing it means writing `wet` too. The PRINCIPLE, decided here for every bus effect: the effect's musical inputs on the door; secondary knobs on the builder |
| `vibrato` | `rate, semitones, configure` | `range(from, to)`, `phase(x)` | pitch pipeline 7c (2026-10-10; the range asked for 2026-10-06, the phase and the sprudel twins decision D9): where the LFO swing sits, the tremolo's `range` in the same -1..1 language, scaled by the depth, default `(-1, 1)` both ways (`(0, 1)` only upward, the guitar's vibrato); `phase` is the oscillators' knob (cycles, wrapped, default 0, the middle of the swing, so an upward-only vibrato starts on the note at 0.75). The Kotlin door has the same builder and shape since typed doors S1 (2026-10-16): `vibrato(rate, semitones) { it.range(0.ign, 1.ign).phase(0.75.ign) }`, every knob an `IgnitorDsl`, so a number, a slot or a signal fits each (7b review, A8). Sprudel's `vib(rate, semitones, rangeFrom, rangeTo, phase)` fills the slots `vibrato.rangeFrom`, `vibrato.rangeTo`, `vibrato.phase`: a flat door's two-value knob is two parameters named as the node's fields (`IgnitorDsl.Vibrato.rangeFrom`, `rangeTo`). Unlike the tremolo, so the vibrato's range IS on sprudel (D9) |
| `eq` (Ignitor AND Katalyst) | `configure` | `band(freq, q = 0.707, db = 0)`, `tap(freq, q = 0.707, gain = 1)` | already one shape; the lambda stays optional like every `configure` (maintainer: all configure callbacks are optional), and an `eq()` with no bands is a transparent stage |
| `reverb` (Katalyst AND Master) | `wet, size, lowpass` | none | all optional (an omitted one is the bare stage's fixed default on both hosts, see the phaser row; never the voice's slot). Flat because nothing is left for a builder. The songs' `m.reverb(r => r.wet(0.05).size(7))` becomes `m.reverb(0.05, 7)` (five songs and the frozen pieces) |
| `delay` (Katalyst AND Master) | `wet, time, feedback, configure` | `cap(level)` | all door parameters optional; `cap` is secondary, like `floor`, so it sits on a builder even as its only knob. The prefix matches sprudel's `delay(wet, time, feedback, cap)`, which stays flat (sprudel has no builder layer) |
| `gain` (Katalyst AND Master) | `gain = 1.0` | none | a single construction input, nothing to decide |
| arithmetic (Ignitor AND Katalyst): `plus`/`add`, `minus`/`sub`, `times`/`mul`, `div`, `min`, `max`; `pow`/`power`; `neg`/`negate`, `abs` | `other`; `exp`; none | none | ONE shape on both hosts (2026-10-11, KLANG-00300 (katalyst arithmetic)): the Ignitor's method words, aliases and parameter names. On the Katalyst each call appends a stage whose operand is a number, a `Kat.param` or a Kat expression (the next row), required; on the Ignitor the operand may be any signal. `min`/`max` are clamps on both, so `max` builds the `Min` stage or node. `times` is not `gain`: the arithmetic clamps like the Ignitor's, the fader does not. Recorded asymmetry (typed-doors S4, 2026-10-16): the Kotlin Ignitor door has the operators `+` / `*` on signals (`saw * 0.5.ign`), the script is method-only (`saw.mul(0.5)`; `saw * 0.5` is a type error) until KLANG-00056 (klangscript native object operators) lands (decided 2026-10-07, `__times__` / `__rtimes__`, the goal `saw * 4`) |
| knob expressions (on a Katalyst knob, 2026-10-12): `plus`/`add`, `minus`/`sub`, `times`/`mul`, `div`, `min`, `max`; `pow`/`power`; `neg`/`negate`, `abs`; `range` | `other`; `exp`; none; `from, to` | none | the same words, parameter names, laws and clamps as the Ignitor's arithmetic and `range` (decision D4 of KLANG-00302 (katalyst knob expressions), step 4), called ON a knob: `Kat.param("fader", 1).times(0.5)` is a `KatalystKnobDsl.Times`, not a stage. An operand is a number, a `Kat.param` or another expression, never an Ignitor node (the knob's type error). `min`/`max` are clamps, so `max` builds `Min`. A stage knob takes one wherever it takes a `Kat.param`; the knobs fixed with the chain take plain values only: `lookahead` a number, `distort`'s and `shape`'s `shape` a name, a chain filter's `passes` a number (their rows below). Recorded asymmetries: an `eq` section knob refuses an expression (Q2, E2: the sections stay the Ignitor's; the chain's `lowpass`, `highpass`, `bandpass` and `notch` write sections, so they refuse one too, 2026-11-18), `blend(wet)` takes a plain number (Q14), and `katp` refuses one (an expression is not a slot). A slot leaf that reads a non-finite value unsets the whole knob (Q5) |
| knob modulators (on the Katalyst object, 2026-10-12): `Kat.sine`, `Kat.saw`, `Kat.ramp`, `Kat.tri`, `Kat.square`; `Kat.perlin`, `Kat.berlin` | `freq, configure`; `rate, octaves = 1, persistence = 0.5` | `phase` (all five periodic), `duty` (`square`); none | the Ignitor's oscillator doors' SHAPE and words (decision D3 of KLANG-00302 (katalyst knob expressions), step 5b): `freq` on the door, `phase` and `duty` on a builder behind `configure`, the noises flat. Each returns a Katalyst knob (a `KatalystKnobDsl` modulator node), so it takes the knob arithmetic and goes wherever a `Kat.param` goes. Recorded asymmetries with the Ignitor: `freq` is REQUIRED (Q10, a bus has no note to default to) and so is the noises' `rate` (the Ignitor's default of 1 walks 0.384 cells per block, a noise AM rather than an LFO); no `analog`, no flank, reset or shape knobs (Q11: their effect lives at sample level, and the chain reads a modulator once per block). Refused on an `eq` section (Q2). On a `body`'s or `vowel`'s `wet` and `floor` they glide the blend in place (step 5c); on the index knobs they step through the bank swap. Script-door defaults are literals |
| `compressor` (Katalyst) | `threshold, ratio, knee, attack, release, lookahead` | none | FLAT, all optional, identical to sprudel's in its first five: every knob of a dynamics stage is a musical input. `lookahead` is last, a plain number fixed with the chain (it sizes a delay ring), default 0 |
| `limiter` (Katalyst) | `threshold, ratio, knee, attack, release, lookahead` | none | a preset over the compressor stage, in the compressor's parameter order; its defaults are the limiter numbers (`constants/MasterLimiterDefaults.kt`), held once in the typed door since S5, and the stage it appends IS a compressor |
| `limiter` (Master), retired | was `threshold, ratio, knee, attack, lookahead, release` | none | the Master DSL retired on 2026-09-28 (`docs/retired-names.md`): the output runs the Katalyst (`master(Katalyst(k => ...))`), so the Katalyst row above is the limiter there too, `lookahead` last. Its rename of `thresholdDb` / `kneeDb` to `threshold` / `knee` holds on the Katalyst |
| `body` (Katalyst) | `wet, material, configure` | `floor` | the wet rule; `material` moves from the builder to the door, and the door parameter takes a name OR a number/`Katalyst.param` slot, because the builder knob was the only way to write a slot there and step 5a-2 decided the names are index slots (maintainer, 2026-09-18) |
| `vowel` (Katalyst) | `wet, vowel, configure` | `floor` | as `body` |
| `duck` (Katalyst) | `cylinder, depth, release` | none | flat and all optional, like the compressor (a dynamics stage); identical to sprudel's |
| `distort` (Katalyst, 2026-10-09) | `amount, shape = "soft"` | none | the voice's flat door position for position (one shape per concept); every parameter optional, an omitted `amount` is the bare stage's `DISTORT_AMOUNT`, the voice nodes' 0.5. Its `oversample` (2x by default since 2026-10-10) left with KLANG-00214 (oversampling regions) step 4: a region is the way up. No `wet` in version 1, so the wet-first rule has nothing to place. Recorded asymmetry: `shape` takes a NAME on BOTH doors here, never a number or a slot, because it is a plain field of the stage, fixed when the chain is built, as the compressor's `lookahead` is (Q51); the typed Kotlin door takes the same name form only, `distort(shape = "tube")` (typed-doors S5, point 7: the Kotlin door offers the forms the script offers). No sprudel twin: sprudel's `distort(...)` is the voice's door, and a bus door on a note is the open Motor question (KLANG-00216 (signal graph engine) §6) |
| `lowpass`, `highpass` (Katalyst, 2026-11-18) | `freq, q = 0.707, configure` | `passes` | KLANG-00467 (cylinder amp step 1): the Ignitor's words and order on a chain, so a voice filter ports word for word. Each call appends ONE `eq` stage holding the voice's sections (decision D1 of KLANG-00466: no filter stage of its own), and the backend merges adjacent `eq` stages of numbers into one at registration (KLANG-00468, the same samples bit for bit), a `passes` cascade on the Butterworth q ladder exactly as the voice's optimizer expands one (`passesLadderRel`, one function). `freq` and `q` take a number or a `Kat.param`; a Kat expression is refused (Q49), and so is a slot `q` with more than one pass (D3). `passes` is a plain number fixed with the chain (D2), on `KatalystFilterBuilder`. No `analog`, `humanize`, `env`, `adsr` (D4). No sprudel twin |
| `bandpass`, `notch` (Katalyst, 2026-11-18) | `freq, q = 0.707` | none | as `lowpass`, one section each; no knob is left for a builder, so no `configure` (§9). Sprudel's `notch` is the voice's door, the same word |
| `shape` (Katalyst, 2026-11-18) | `shape = "soft"` | none | the voice's `shape` at the bus position, a stage of its own (`KatalystStageDsl.Shape`, D5): the curve at unity drive, then the DC blocker, never off. `shape` is a NAME fixed with the chain on both doors, as the Katalyst `distort`'s |
| `drive` (Katalyst, 2026-11-18) | `amount` | none | the voice's word (D6 reversed by the maintainer, 2026-11-18): gain without a curve by the voice's drive law, `10^(amount * 1.2)` (`driveGain`, one home), stored as a `times` stage. A number folds at the door (at or below 0, or not finite, unity, as the voice passes its input through); any other knob multiplies by the law as a knob (`driveGainKnob`). Required, as on the voice |
| `crush` (Katalyst, 2026-11-30) | `bits` | none | KLANG-00503: the Ignitor's word and parameter, required as on the voice; a stage of its own (`KatalystStageDsl.Crush`, wire `crush`), the voice's law (`CrushCore`). The knob is a number, a `Kat.param` or a Kat expression, read once per block with no glide, as on a voice. Below 1 bit and unset (non-finite) it is the identity, a value of the knob and not an off state: nothing fades, and a move across it is a step of the grid with its DC, at once (crush stays raw, the maintainer's decision of 2026-11-30). From a finite 1024 bits on it writes silence. Inside a region it quantizes at the region's rate (decision 2: `crush(4)` is still 4 bits, what it makes above the base Nyquist is filtered by the down converter). No sprudel twin: sprudel's `crush` is the voice's |
| `coarse` (Katalyst, 2026-11-30) | `factor` | none | KLANG-00503: as `crush` (`KatalystStageDsl.Coarse`, wire `coarse`, the voice's law `CoarseCore`, one clock for both sides). Outside a region at 1 or less nothing is held; at or below 0 and unset it is the identity, and the chain STARTS FRESH there (a bypass block resets the hold, the maintainer 2026-11-30; a voice carries its clock through the pause). Inside a region the factor counts BASE-rate periods (`coarse(4)` holds four, its edges at the region's rate), at any depth, so there `coarse(1)` holds one base period and `coarse(0.5)` half of one (a voice's leaf factor at or below 1 builds no stage there). No upper bound on the hold. No sprudel twin: sprudel's `coarse` is the voice's |
| `Kat.fn` (2026-11-18) | `f` | none | the twin of `Ign.fn` (D7): returns `f` as it is, typed, so the editor knows the argument is a chain builder; a rig part runs through `serial` |
| `Kat.whitenoise`, `Kat.pinknoise`, `Kat.brownnoise`, `Kat.dust`, `Kat.crackle` (Katalyst, 2026-11-28) | `color`; none; `leak`; `density, tail, bipolar`; `chaos` | none | KLANG-00497: the Ignitor's noise doors word for word (words, parameters, order), flat as there; each default is the value the Ignitor's slot stands for (0, 0.02, 0.2, 1, 0, 1.5), a constant here since a bus has no voice slot. Each returns a chain BUILDER whose one stage is a SOURCE, so the chain's doors shape it, and `k.superimpose(x => signal)` or `k.plus(signal)` adds it to a bus; returned alone from a chain it REPLACES that bus. STEADY as written (maintainer, 2026-11-29): it sounds for as long as its cylinder is alive, a cylinder holding one waits 5 s of silence before it goes, and at a stop it fades out over 50 ms and stays silent. A noise that goes with the notes is multiplied by `Kat.level()`. Left and right are streams of their own. No sprudel twin. |
| `Kat.level` (Katalyst, 2026-11-29) | `attack = 0.005, release = 0.25` | none | KLANG-00497, the maintainer's redesign (a built-in gate failed three review rounds): the LOUDNESS of what enters the path the knob is written in (the chain's input, a `parallel` / `superimpose` / `plus` branch's input, a region body's input), the block peak of the larger side through the engine's one smoother, read before the path's stages, no delay. A knob node like the modulators (`KatalystKnobDsl.Level`, wire `level`): both times are knobs, it counts as modulated (one-block glide), usable in any knob expression (`Kat.level().mul(50).max(1)` is gate-like: on a chain knob `max(1)` is the cap). Recorded limits: directly on a `bands` band's single processor it hears the signal BEFORE the split (inside a `superimpose` in the band it hears the band); a stepless region reads its outer path; the top path of a chain headed by a region hears only the base-rate mix. No Ignitor or sprudel twin yet. |
| `superimpose` (Katalyst AND Ignitor, 2026-11-29) | `transforms` (vararg) | none | KLANG-00497: `superimpose(a, b)` is `parallel(dry => dry, a, b)` written for you: no node, nothing on the wire, a plain sum with the signal as it is at full level; with no transform the chain (the signal) as it is. Sprudel's word for the original plus the copies (the maintainer chose it over `layer`, which in sprudel gives the copies WITHOUT the original). The dry/wet mix stays `blend`'s. On a chain `plus` and `add` also take a signal (`k.plus(Kat.pinknoise().mul(0.1))`) and are then `superimpose` with that one path; `minus`, `times` and the rest take knobs only. |
| `oversampleBy`, `oversampleAtLeast` (Katalyst, 2026-11-03) | `factor, body` | none | KLANG-00214 (oversampling regions) step 3a: the Ignitor's region words on the bus, the body a required function from a builder to a builder given an EMPTY builder (a `parallel` branch's shape, checked as `blend`'s branch is), not a `configure`. Recorded asymmetry with the Ignitor's: `factor` is a plain Int on both doors, fixed with the chain like the Katalyst `distort`'s `shape` (Q51), where the voice's is a slot knob read per note. Rounded down to a power of two, at most 16x; at a chain's head it sets the cylinder's rate. No sprudel twin |

Not walked, nothing to decide: `onepole`, `crush`, `coarse`, `detune`, `accelerate`, `pitchMod`, `pitchModSemitones` (no defaults), the
oscillators (already `(freq, configure)`).

**The envelopes, walked 2026-09-25 for step 3c (maintainer):**

| Door | Door parameters | Builder knobs | Notes |
|---|---|---|---|
| chain `adsr` | `attack, decay, sustain, release, configure` | `curves(attack, decay, release)`, `declick(seconds)` | the reach-back chain methods `adsrCurves`, `declickSeconds` and `expK` RETIRE (they modified the preceding `adsr`, or wrapped a fresh default one). Inside a builder the prefix goes: `curves`, `declick` |
| `adsr` inside the filter and pitch builders | the same | `curves(attack, decay, release)` | NESTED, one shape everywhere: `.lowpass(800, 1.2, x => x.env(24).adsr(0.01, 0.3, 0.2, 0.5, e => e.curves(...)))`. The 3d(i) builder knob `adsrCurves` on the filter and pitch builders moves into the envelope's builder as `curves`. No `declick`: those envelopes have no de-click stage, and a knob that does nothing is not offered |
| `adsr` inside the fm builder | the same, without `configure` | none yet | FM's index envelope has no curve support (the filed follow-up); it gains `configure` with `curves` when that lands |
| `expK` | REMOVED | | "maybe the user wants to set different k for each individual curve": a per-curve bend is its own later design. Until then every exp stage bends at `ADSR_EXP_K` = 3 |
| the ADSR on/off switch | node field only, no Ignitor door | | `classic()` fills it from sprudel's `adsrOn`/`adsrOff` (a built-in's envelope is ON by default and only the slot turns it off); on the Ignitor door, not writing `adsr()` already means no envelope. A deliberate two-door asymmetry |


**Consequences recorded with the decisions:**
- **The default curve of a modulation envelope (filter and pitch) is ONE decision, and it is D3's.** Every
  pitch sweep today is linear on both surfaces and the chain's `adsr` defaults to exp; the filter
  envelope is linear on the node and exp on the strip. With `curves` on every envelope (nested inside `adsr` since 3c), D3 becomes
  "which default", not "which law".
  (Settled 2026-09-25, phase 3 step 5b (b): `MOD_ENV_CURVE = Exponential`, so every modulation envelope defaults to the house exponential on both hosts; the strip pitch envelope joins in (c).)
- **The wet rule (maintainer, 2026-09-23): `wet` is the VERY FIRST parameter of every door that has
  one, in all four DSLs, and `floor` lives on the builder.** Consistency over each door's local
  logic. It applies to phaser, shimmer, reverb, delay, body and vowel. SPRUDEL MOVES TOO: its
  `phaser(rate, wet, ...)`, `body(material, wet, floor)` and `vowel(vowel, wet, floor)` become
  wet-first. Measured cost: 7 positional `body("...")` calls in built-in songs (StrangerThings, Sakura,
  IrishLamentTechno, SoundOfTheSea) and 4 in the frozen songs, which become `body(material = "...")`,
  bit-identical; no song calls `vowel` or `phaser` positionally. One semantic knock-on: sprudel's
  "no argument reinterprets the pattern's values as the first parameter" now reinterprets them as
  `wet`, so `seq("<0.2 0.5>").body()` patterns the wet (the first wording here said `n(...)`, which carries
  no value to reinterpret; corrected by the 3d(iii) implementer). What it cost, mapped in 3d(iii)'s plan:
  the bare `"<wood glass>".body()` / `"<a e>".vowel()` shortcut no longer names the stage (write
  `body(material = "<wood glass>")`), and the bare call's CLEAR path for material and vowel is gone (the
  off switch is `material = "none"` / `vowel = "none"`). No song, frozen piece or doc used either. The
  Lexikon, the sprudel reference and the KDoc examples moved with it (`body(0.7, "wood")`, `body(material = "wood")`).
  AND a positional `body("wood")` / `vowel("a")` in a user script outside the repo now SILENTLY does
  nothing: `"wood"` is a valid mini-notation pattern, so it lands in `wet` as a non-number, and the wet head
  writes nothing (the house raw rule forbids a `require`). `phaser(0.3)` becomes wet 0.3 at the default
  rate. Release-note item; whether the editor should WARN on a string literal in a wet slot is open for
  the maintainer.
- **The dry floor is `floor` everywhere** (maintainer, 2026-09-23): the Ignitor's `dryFloor` on the phaser
  and shimmer builders, their nodes and the wire is renamed; the Katalyst and sprudel already say `floor`.
  Re-asked 2026-09-24 with the reason the Ignitor KDoc gave for `dryFloor` (`floor()` is the arithmetic
  round-down, one word must not mean two things); the maintainer kept `floor` ON A CONDITION: "as long as
  floor() is only on effect builders we can live with the duplication in naming". So `floor` is a knob on
  effect builders (and a named parameter of sprudel's effect doors, which have no builder layer), never a
  door parameter of an Ignitor effect and never a method on `IgnitorDsl`.
- **Identity while D3 is open.** The curve knobs on the filter and pitch envelopes (`adsr(..., e => e.curves(...))` since 3c) must DEFAULT to
  the law each envelope has today (linear on both nodes), or every filter sweep and every kick in the songs
  changes in a door-shape step. D3 then decides the default for both at once, at its own ear checkpoint.
  (Done: D3 decided exponential, landed in step 5b (b), 2026-09-25.)
- **Wire changes** (the wire golden is regenerated, never hand-edited): `driveType` removed; `dryFloor`
  becomes `floor`; the limiter's `thresholdDb`/`kneeDb` become `threshold`/`knee`; the pitch envelope loses
  `releaseSec`, `curve` and `anchor` and gains the ADSR fields.
- **Positional reinterpretation (step 3d(i), 2026-09-24).** Wet-first moves a positional meaning: `phaser(0.3,
  800)` was rate 0.3 Hz and center 800, and is now wet 0.3 with an 800 Hz LFO; `shimmer(0.4)` was feedback 0.4
  and is now wet 0.4, on both doors. No in-tree caller was affected (grepped), but a user script outside the
  repo changes SILENTLY. The old positional filter and `pitchEnvelope` forms fail loudly instead. A release
  note must say it.
- **The limiter's positional order (step 3d(ii)), retired with the Master DSL.** The Master's
  `limiter(threshold, ratio, knee, attack, lookahead, release)` put `lookahead` FIFTH, where the compressor and
  sprudel put `release`. The Katalyst's `limiter(threshold, ratio, knee, attack, release, lookahead)`, which runs at
  the output since phase 3 step 12, keeps the compressor's order: `k.limiter(-3, 4, 2, 0.01, 0.2)` is a 200 ms
  release.
- **The typed Kotlin door (maintainer, 2026-10-16, KLANG-00314 (kotlin typed doors); in force since the rollout
  S1 to S7 of 2026-10-16).** The Kotlin door has the SAME builders and shapes as the script door; only the
  accepted types differ (the recipe: `/dsl-design` §3, the typed-door pattern). A flat Kotlin door where the script
  takes a configure lambda is a review finding. The script doors are `internal` to `klangscript-libs` (S7), so a
  Kotlin caller outside it reaches only the typed door. Every value parameter is typed
  (`IgnitorDsl` / `KatalystKnobDsl`, numbers through `.ign` / `.kat`), so a slot or a signal goes straight into the
  argument and the old "write it through the node constructor" workaround is retired. Build-time knobs stay plain
  values, the one recorded exception, by the criterion in `/dsl-design` §3 (a knob the script takes as a plain
  number or string). Where each family landed: `vibrato` and `Ign.saw` (S1), every
  other oscillator door with its builder (S2: `Ign.sine` with its partial banks and chained `partial`, the super
  oscillators with chained `phasePool`, the plucks), and the four filters, `onepole` and the voice `eq` (S3a:
  `lowpass(freq, q = FILTER_Q.ign, configure)`, the flat `Double` twins and the flat `IgnitorDsl.Eq.band`/`tap` gone),
  the envelopes (S3b: `adsr(attack, decay, sustain, release, configure)` on `AdsrBuilder`, `fm(modulator, ratio,
  depth, configure)` on `FmBuilder`, a new Kotlin `pitchEnvelope(semitones, configure)` on `PitchEnvelopeBuilder`,
  whose `adsr` holds the default fill once) and the effects (S3c: `phaser`, `shimmer` with `floor` on their
  builders, `tremolo` with `shape` and `range`; the one-value doors `detune`, `drive`, `distort`'s amount, `crush`,
  `coarse`, `accelerate`, `pitchMod`, `pitchModSemitones` typed, their `Double` twins gone, and `octaveUp`,
  `octaveDown` new on Kotlin) and the arithmetic (S4: one typed function per word, `saw * 0.5.ign`,
  `x.clamp(lo = -0.5.ign, hi = 0.5.ign)`, the `Double` twins and their operators gone; the script keeps `x.mul(0.5)`)
  and the Katalyst (S5: `Kat.build(configure)` and `Kat { ... }` on `KatalystBuilder`, every stage a typed member
  whose omitted parameter is the bare stage's constant, `k.reverb(wet = 0.2.kat, size = 4.kat)`; the name forms
  `body(material = "wood")`, `vowel(vowel = "a")` beside the index forms, `distort(shape = "tube")` by name only; the stage
  builders' `floor` and `cap`; the modulators on their builders, `Kat.sine(0.7.kat) { it.phase(0.25.kat) }`; the
  knob arithmetic one typed function per word, `Kat.param("fader", 1.0).times(0.5.kat)`) and the composition doors
  (S6: `serial`, `parallel`, `blend` and `bands` typed on both DSLs, the Katalyst four members of `KatalystBuilder`;
  `bands` on `IgnitorBandsBuilder` / `KatalystBandsBuilder` with `band(processor)` and `cut(freq: Double)`, a plain
  number on both doors since the split writes it as a constant; the Ignitor `blend(wet: IgnitorDsl, branch)`, its
  `Double` twin gone, the Katalyst `blend(wet: Double, branch)`, plain as the script takes it, the recorded Q14
  asymmetry).
  The eq is ONE concept with two value domains, so it has two typed builders of the same words: `EqBuilder` on a
  voice (`IgnitorDsl` knobs) and `KatalystEqBuilder` on a chain (`KatalystKnobDsl` knobs), one helper
  (`eqSectionKnobOrNull`) for the chain's section conversion and its refusal of an expression (Q49: an
  `IllegalArgumentException` at build time on the Kotlin door, a script error pre-checked on the script door).
- **Recorded two-door asymmetries (step 3b, 2026-09-25; the tremolo half superseded by the typed Kotlin door
  above, S3c).** The Kotlin `tremolo` door was FLAT (`tremolo(rate, depth, shape = "sine", rangeFrom, rangeTo)`);
  since S3c it is on the script's builder. The Kotlin `shape` and `distort` doors kept a `String` shape and an `Int`
  factor; since S3c they are typed too (`shape` is a slot knob read per event, maintainer 2026-10-16; the factor
  left with KLANG-00214 step 4), with a `String` name form, so the asymmetry is gone.
- **Recorded asymmetries (oscillator phase task, 2026-10-06).** (1) The tremolo's `range` is on the Ignitor doors
  only; sprudel's `tremolo(rate, depth, shape)` gets none (maintainer, 2026-10-06, "not in sprudel yet"): it is a
  flat door with no builder layer for a two-value knob, and `classic()` places no range slots. The engine is ready
  (two slots at -1 and 0 render the classic bits), so a song that wants a swell reopens it. (The vibrato's range and
  phase ARE on sprudel since pitch pipeline 7c, decision D9: see its row.) (2) Sprudel cannot reach
  an oscillator's `phase`: the field defaults to the literal 0, not a slot (as `analog` and `duty` do), so the
  built-in sounds read no `phase` slot and the default costs nothing; an instrument author opens it per note with
  `x.phase(Ignitor.param("phase", 0))` and the pattern's `ignp("phase", ...)`. Sprudel sounds get no `phase` slot
  (maintainer, 2026-10-06).
- **Recorded two-door asymmetries (step 3d(i); superseded by the typed Kotlin door above).** The Kotlin filter
  doors were flat and named the four envelope stages (and a curve) separately, a superset of the builder; since
  the rollout S3a they are on the builder, and that superset is the recorded loss: a Kotlin caller names the stages
  in ONE `adsr(attack, decay, sustain, release)` call (the left-out ones as their `FILTER_ENV_*` constants), and a
  curve only inside it. The Kotlin `phaser`/`shimmer` set `floor` only by
  `.copy(floor = ...)` until S3c; since then `floor` is a builder knob on the Kotlin door, as on the script (the
  revision of 2026-10-16 supersedes Q48's named `floor =`). The node
  extensions `.wet()`/`.dryFloor()` stay removed. There was no Kotlin `pitchEnvelope` door until S3b (Kotlin built
  the node); it is the script's shape now.
- **Sprudel's `penv` carries two dead slots**, `release` and `curve`, and an `anchor` whose meaning moves
  to a sustain. Raised for the sprudel side, not decided here. (Decided in D3 (4), landed in step 5b c1,
  2026-09-25: `penv(amount, attack, decay, sustain, release)`, a real release, `curve` and `anchor` removed.)
