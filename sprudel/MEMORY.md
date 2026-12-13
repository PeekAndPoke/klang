# Sprudel: Memory

What is true in the sprudel module now: the state, the decisions and rules in force, the traps and the
open threads, each said once with a pointer to its home. Short by design. To keep it that way: when a
change moves something here, update the section it touched in place, add ONE line to History (date, a
few words, the link to the task record), and put the narrative in the task record, which gets archived.
The full dated record up to 2026-09-29 is `ref/memory-history.md`; read it only when you need the
history of a decision. Which functions exist is answered by the `lang/` files and the generated docs
(`generatedSprudelDocs`), not by a list here.

## Voice data and the wire

- `SprudelVoiceData` is mutable and single-owner (see Lessons); its fields are grouped into the `Svd*`
  classes of `SvdGroups.kt`, and `ignitorParams` / `katalystParams` are `ParamBag`s (`ParamBag.kt`): a door
  writes one name in place, the bag is allocated on the first write (`ignitorParamsOrNew()` /
  `katalystParamsOrNew()`), copied once per event by `clone()`, `merge` builds a fresh one, `mergeFrom`
  folds into the receiver's own. The class KDoc of `ParamBag` has the contract. Its storage is a `KlangMap`
  (`common/infra`): on Kotlin/JS a `HashMap` write or lookup allocates 40 bytes inside the stdlib's hashing, and a
  walk through a map's entries about 110 per entry, so the bag copies and merges through `KlangMap`'s own walk
  (`copy`, `setAll`, `forEachEntry`; engine follow-up 2, step 2). A `KlangMap` is not a Kotlin `Map` (step 5):
  `toVoiceData` hands `KlangMap`s to the wire, and `ParamBag.toMap()` is a plain copy for tests and tools.
- `toVoiceData()` is the one boundary. The voice doors stay TYPED on this side (the query hot loop keeps its
  one allocation, KLANG-00210 (signal flow redesign) §4) and are written there as `classic()` slot keys
  into `ignitorParams` by `_classic_slot_params.kt`: the pitch envelope (`penv.*`, `penvCurves.*`), the vibrato
  (`vibrato.rate`, `vibrato.semitones`, `vibrato.rangeFrom`, `vibrato.rangeTo`, `vibrato.phase`), the flat `accelerate`, the fm (`fm.depth`, `fm.ratio`, `fm.attack` ...
  `fm.release`; `SvdFm` keeps its typed fields `fmEnv`, `fmh`, ..., `fmRelease`), the filters,
  `adsr`, distort / crush / coarse, tremolo and the sample's flat `begin` / `end` / `speed` / `loop`. The rules are in that file's KDoc; the key names are
  read from `IgnitorDsl.Slots`, never retyped. Guard: `ClassicSlotParamsSpec`.
- Still typed wire fields beside the two bags: `note`, `freqHz`, `sourceId`, `gain`, `pan`, `bank`, `sound`, `soundIndex` (from `n`), `cut`, `cylinder`, `solo`,
  the `master` and `katalyst` names, `control`, `tags`, `cull`. The cylinder stages travel only as
  `katalystParams` slots.
- An authored instrument that does not end in `classic()` plays as its bare tree: a voice door reaches it
  only when its tree reads that slot (the editor hint waits in
  KLANG-00244 (editor voice door diagnostics)).
- `crush`, `coarse` and `distort` have no `oversample` slot (retired 2026-11-03, KLANG-00214 (oversampling regions)
  step 4): the voice's strip runs at the base rate; sprudel has no region door.
- `velocity` stops at the wire: `foldedGain()` multiplies it into `gain`, `VoiceData` has no `velocity`.
  Both unset gives `null`; a non-finite operand reads as unset before the product. Guard: `WireGainFoldSpec`.
- `tag(name)` tags cross the wire as `VoiceData.tags`, an unordered set. The argument is a literal
  (`reinterpretVoice`), never lifted as mini-notation.
- `control = true` marks an event that carries engine state and is never a voice: `master(...)`, `katalyst(...)`
  and the events `solo(...)` puts over its whole query window (amount and solo id only, cut on a 1/8-cycle grid so
  a live edit of the solo takes effect within 1/8 cycle). `merge` never takes
  `control` from the other side, so no later op can make such an event sound. The solo id is the `solo` call's
  full source location (`soloIdOf` in `lang_structural_mute.kt`). Guards: `SoloPatternSpec`, `SoloRenderSpec`.
- Both bags reach the wire as `toMap()` copies: the backend holds `katalystParams` for the voice's life and
  gates its re-resolve on the map's identity.

## Door shapes in force

The rules for writing a door live in `ref/dsl-conventions.md` (the recipe, field accessors, compound doors,
setter semantics) and `/dsl-design`. What they produce today:

- Every numeric single-field setter is an accessor object named like its script name (`object gain`) on
  the `FieldAccessor` base; its `@KlangScript.Invoke` member is the Kotlin door. Aliases are constants
  (`val vel: velocity = velocity`); `comp`, `uni`, `vib` stay (`pamt` retired 2026-10-09).
- The compound doors are objects with one reader child per numeric slot: `adsr`, `lpf` / `hpf`
  `(freq, q, passes, env, attack, decay, sustain, release)`, `bpf` / `notch` (the same without `passes`),
  `reverb(wet, size, lowpass)`, `delay(wet, time, feedback, cap)`, `phaser(wet, rate, center, sweep, floor)`,
  `body(wet, material, floor)`, `vowel(wet, vowel, floor)`, `tremolo`, `distort`, `crush`, `coarse`,
  `compressor`, `unison`, `duck`, `vibrato(rate, semitones, rangeFrom, rangeTo, phase)`, `penv`, `fm`. No bare read (`pan(reverb)` is nothing), no single
  doors per slot. The curve objects (`adsrCurves`, `lpfCurves`, `hpfCurves`, `bpfCurves`, `notchCurves`,
  `penvCurves`) are setters only. The long names `lowpass` / `highpass` / `bandpass` are constants.
- The name slots `body.material` and `vowel.vowel` carry the INDEX of the name (`BodyMaterials.indexOf`,
  `VowelBands.indexOf`, 0 is `none`); they have no readers (KLANG-00188 (string slot readers)).
- The five wet doors take `wet` first; a bare call reinterprets the pattern's values as the wet.
- `.katalyst(dsl)`, `.master(dsl)` and `sound()` REPLACE; each stamps one value onto every event.
- The eight signals (`sine`, `cosine`, `saw`, `tri`, `square`, `perlin`, `berlin`, `rand`) are objects on
  `SprudelSignal` that ARE patterns (delegation); their `invoke` is the range shorthand, `perlin(200, 400)` is exactly
  `perlin.range(200, 400)`, both values required, fewer is a `KlangScriptArgumentError` naming the fix. `range` is the
  one word for a signal's swing, its two values are `from` and `to` on every surface (`range`, `rangex`, the
  shorthand, the Ignitor `range`). `range` and `rangex` shape continuous signals only and have no string receiver;
  discrete values scale with `.mul(k).add(c)`. `cosine` is built as `sine.early(0.25)`. A falling saw is `saw.range(1, 0)`, an
  inverted triangle `tri.range(1, 0)`; `isaw.range(a, b)` was `saw.range(b, a)` (the same for `itri` / `tri`), because
  the innermost range wins. The wall-clock signals are `timeOfDay`, `sineOfDay`, `timeOfNight`,
  `sineOfNight`. Guards: `LangSignalShorthandSpec`, `SignalShorthandIntelSpec`, the cosine row of
  `LangContinuousPatternsSpec`.
- **Arithmetic touches only `value`** (maintainer, 2026-10-14): every arithmetic function (`add`, `mul`, ...) changes the
  event's `value` and nothing else (`note`, `n`, `soundIndex` stay). One principle, easy to learn.

## Levels: `gain`, `velocity`, `pregain`

- `gain` is the one level word (the channel fader, applied once with pan). `velocity` / `vel` is a sprudel
  word that folds into it at the wire (above).
- `pregain(pregain)` is exactly `ignp("pregain", pregain)` (`lang_dynamics_level.kt`): it writes a slot, and
  the slot does what the instrument's tree wires it to. Every built-in synth and sample places it at the
  source, in front of `classic()`. What it does to each distortion shape is in the door's KDoc; the render
  guards are audio_be's (`PregainSlotRenderSpec`, `VoicePregainWireSpec`).

## The bus doors and the cylinder's Katalyst

- The bus doors (`reverb`, `delay`, `compressor`, `duck`, `phaser`, `body`, `vowel`) write the cylinder's
  `<stage>.<knob>` slots in `katalystParams`; `.katalystParam(slot, value)` (alias `katp`) writes one directly,
  by name or by a Katalyst param object (`Kat.slot.*`, `Kat.param(...)`); `ignitorParam` / `ignp` are the voice's
  twin. The slot argument is resolved at the call by `katalystSlotName` / `ignitorSlotName` (`klangscript-libs`), the
  wrong param kind, a number or a sound is a script error naming the door and the fix. A bus door and its slot are
  the same knob; the rule's home is the `katalystParam` door's KDoc.
- A door fills its stage's companions per param with `ParamBag.setOrDefault(name, null, CONST)`, constants
  from `audio_bridge/constants/`. The rule itself has one home, `/dsl-design` §4; do not restate it here.
- `delay`, `reverb`, `compressor` and `duck` write the slots only, and their accessors read the slots
  (`reverb.wet` is `katalystParams["reverb.wet"]`). `phaser`, `body` and `vowel` also still write their
  `Svd*` fields, which no longer cross the wire, and their accessors read those fields.
- Guards: `LangKatalystParamSpec`, `ParamBagSpec`, `KatalystDoorFillRenderSpec`, the per-door lang specs.
  The door-forms matrix is `LangDoorFormsSpec` (`ref/testing.md`).

## Lessons

- **Immutable at construction, mutable at runtime, both deliberate.** Every combinator returns a new pattern
  (`/dsl-design` §1); the query and render path uses mutable single-owner `SprudelVoiceData` on purpose (leaf
  clone about 17x faster, KLANG-00102 (mutable voicedata optimization)). Do not
  "fix" either side toward the other. Guards: `VoiceDataAliasingSpec` (no two events of a query share their
  data, an `Svd*` group or a `ParamBag`; a new group joins its `mutableParts()` and `writeEveryPart()`),
  `SprudelVoiceDataSpec`, `ParamBagSpec`.
- **`.scale()` applies exactly once per chain.** `resolveNote()` (`lang_tonal_note.kt`) consumes the note
  index on first resolution, so a later `.scale()` is inert for pitch. Hence exported Klangbuch parts carry
  NO scale, not even a default; an importer's own `.scale()` works because it is first.
- **Klangbuch parts are arrangement-free.** Exported patterns, shapes and parts carry no arrangement timing
  (`filterWhen`, `early`, `late`, anything time-gating); that lives only at the song's `stack(...)`. An
  importer can add gating but cannot remove it. `slow` / `fast` are intrinsic to the voice and stay.
- **`isOnset` is stored, and no event has a zero-length part** (KLANG-00508). A map that moves part and whole
  together carries the flag; a cut keeps it only when it keeps the part's begin (`withPartCut`); the spans decide it
  only for a new whole, a reflection, or a snap that moves a note's begin. A compression keeps one tick of a start
  it would round empty and drops any other empty piece (`withOnsetTickKept`); every scaling map asks outward (except
  `zoom`, `linger` and a sequence's step), `keptByQuery` keeps what its query owns, a squeeze decides a pressed note
  within its query (keyed by whole, voice data and the first outer piece that hands it back), and a snap never makes
  an inner cut a start. A slot (`struct`, `segment`, `euclid`: `slotPieces`) sweeps sub-grid dust at its edges, and
  each voice reaches its edge on its own; a `euclid` hit's whole is its whole step. The helpers live in `timing/`
  (`io.peekandpoke.klang.sprudel.timing`; the table in `ref/event-model.md`, "Where it lives"). Details:
  `ref/event-model.md`; known limits and `ply`'s meaning: the KLANG-00508 ticket, KLANG-00510.
- **Structural cycle selection is exact.** `<...>` (`AlternationPattern`) and `arrange` pick the active item
  by integer cycle index and place it with integer-tick shifts, never by `slow(N)` scaling, which rounds
  whenever N does not divide `CycleTime.T`. Guards: `StructuralCycleSelectionSpec`, `LangLateAlternationSpec`.
- **A stretch snaps the event it maps back onto the grid.** Time is fixed-point (`CycleTime.T` = 691891200 = 2^10 *
  3^3 * 5^2 * 7 * 11 * 13 ticks), so a place whose denominator does not divide T is rounded by half a tick, and a
  stretch by f multiplies that by f: a note meant for a bar line landed ticks off it, and `seq`, `<...>`, `ply`,
  `struct`, `euclid`, `segment` and the binds put it in the wrong cycle or slot. Every stretching map (`slow`,
  `fast` under 1, `rev(n)`, `take`, `drop`, `zoom` under a cycle, `bite`, `focus`, `_squeezeJoin`'s focus,
  `_bindPoly`, `_bindSqueeze`, `PickSqueezePattern`, `TweaksPattern`, `fastGap` under 1) puts the event it maps back
  onto the grid with `withSpansOnGrid(part, whole, stretchSlack(f), queryFrom)`: the whole snaps, a part edge on a whole edge
  moves with it, a query cut stays and is clamped into the snapped whole; a piece left empty keeps one tick if it
  holds a start inside its query, else it goes (`keptByQuery`). `stretchBy` snaps the stretched end only, never the
  begin. Within f + 1 ticks of one of 6720 lines per cycle the value is that line. `_bindSqueeze` and
  `PickSqueezePattern` stretch only after `stretchBy` (a part longer than a cycle). Places are exact for whole-cycle
  queries, which is how the engine asks (KLANG-00450). Every part lies inside its whole after a snap site;
  `stretchBy` itself still breaks that (`seq("0 1 2 3").slow(9).stretchBy(1.0 / 9)`: 35 of 53 parts, the same before
  KLANG-00507). A struct or segment slot off the grid that meets a stretched step's start can still go silent
  (KLANG-00506, known limit). Guard: `TickRoundingOnsetSpec` (KLANG-00505, KLANG-00506, KLANG-00507).
- **`zoom` strikes a note when its start lies in the window** (KLANG-00507, the maintainer's decision of
  2026-12-10): the whole is mapped from the cycle its part lies in, so a long note that began before the window
  sounds on into it without a new onset. A deliberate departure from the `withCycle` mapping taken over from Strudel
  (each span from its own cycle), which struck such tails as new notes and struck some notes twice. One source note
  now has one whole per cycle it reaches into (`seq("0 1").slow(4).zoom(0, 0.25)`: `[0, 8)` and `[-3, 5)`).
  `linger` goes through `zoom` and follows it.
- **Control patterns need a join**, or they silently break while static values work: `ref/control-patterns.md`.
- **Step-based, not cycle-based**: `take(2)` takes two steps. `repeatCycles(n)` repeats each cycle n times
  (source cycle `floor(c / n)`). `extend(n)` is `fast(n)`. `iter(n)` is a slowcat of `early(i / n)` copies,
  not a pattern class of its own. `whole` is never null (`ref/event-model.md`).
- **Test across 12 cycles and filter by `isOnset`**: `ref/testing.md`.
- **The mini-notation's `?`**: the number after it is the probability of being PLAYED (a bare `?` is 0.5; it
  must touch the mark), unlike `degradeBy(x)`, which drops the share x. Every mark of one notation string has
  its own dice, told by the seed, the time and the mark's place in the string (`QuestionMarks` in
  `MnPatternToSprudelPattern.kt`); marks of two strings count anew and can go together (the maintainer,
  2026-11-24: "keep it as is for now"). Guard: `MiniNotationQuestionMarkSpec`.
- **A stdlib string method must not share a name with a sprudel function**: sprudel registers every pattern
  function on strings too, and the later import wins. Guard: `LangStdlibStringMethodCollisionSpec`.

## Open threads

- A typed Kotlin door for sprudel (its doors take `PatternLike = Any`), not designed, the maintainer's call:
  KLANG-00314 (kotlin typed doors), "Left after the rollout".
- `scale()` KDoc should say that later `.scale()` calls do not re-pitch (not written yet).
- KLANG-00189 (sprudel sound doors compound) and KLANG-00101 (sprudel sound function surface): the
  `snd*` family, the last doors that are not compound objects.
- KLANG-00307 (sprudel function testing), KLANG-00127 (sprudel test coverage and review),
  KLANG-00090 (sprudel ui tools).
- KLANG-00188 (string slot readers), KLANG-00244 (editor voice door diagnostics),
  KLANG-00104 (optimize constant control fast path), KLANG-00214 (oversampling regions).

## History

One line per step; the narrative is in the linked record or in `ref/memory-history.md`.

- 2026-02: full KDoc pass, fenced KlangScript examples, `press` / `pressBy`, docs page search
  (`ref/memory-history.md#recent-work-2026-02`).
- 2026-08-20: `tag(name)`, `Set<T>` in the wire codec, `ref/dsl-conventions.md` rewritten
  (`ref/memory-history.md#recent-work-2026-08-20`).
- 2026-09-06: field accessor pilot on `freq`, mapper arguments apply to their own field
  (KLANG-00184 (sprudel field accessors)).
- 2026-09-07: field accessor batches one to four, accessor objects carry the script name, one Kotlin door
  per accessor, the `adsr` compound pilot (KLANG-00184 (sprudel field accessors)).
- 2026-09-07: compound effects (batch E), filters (batch F) and the last compounds (batch G) become objects
  with named slots; per-knob doors retired (`ref/memory-history.md#recent-work-2026-09-07`).
- 2026-09-07: the addons split retired, every DSL file is `lang/lang_<group>_<subgroup>.kt`
  (KLANG-00187 (sprudel lang file reorganisation)).
- 2026-09-08: arithmetic reads a continuous control per onset (`_appLeft`), `segment` fixed
  (KLANG-00195 (sprudel arithmetic continuous controls)).
- 2026-09-16: the reverb is `reverb`, not `room` (KLANG-00208 (reverb naming unification)).
- 2026-09-16: a rest in a setter's control pattern leaves the field untouched (`ref/memory-history.md#recent-work-2026-09-07`).
- 2026-09-18: Katalyst step 5a: bus doors write the orbit's slots, material and vowel as indices,
  `.katalyst()` replaces, `ParamBag`, the per-param fill (KLANG-00236 (katalyst dsl) §9).
- 2026-09-19: Katalyst step 5b: the slot is what reaches the orbit; delay, reverb, compressor and duck
  write slots only (KLANG-00236 (katalyst dsl) §9).
- 2026-09-19: `postgain` retired, `velocity` folds at the wire
  (`ref/memory-history.md#gain-is-the-one-level-word-velocity-folds-at-the-wire-2026-09-19`).
- 2026-09-19: the `pregain` door (`ref/memory-history.md#the-pregain-door-the-other-level-word-2026-09-19`).
- 2026-09-24: `phaser`, `body`, `vowel` wet-first, phase 3 step 3d(iii)
  (`ref/memory-history.md#phaser-body-and-vowel-are-wet-first-2026-09-24-phase-3-step-3diii`).
- 2026-09-27: phase 3 step 8, the `classic()` slot keys are written in `toVoiceData`
  (`ref/memory-history.md#the-classic-slot-keys-are-written-in-tovoicedata-phase-3-step-8-2026-09-27`).
- 2026-09-27: phase 3 step 9, the typed voice fields left the wire, `loopBegin` / `loopEnd` removed
  (`ref/memory-history.md#the-typed-voice-fields-left-the-wire-phase-3-step-9-2026-09-27`).
- 2026-09-28: `VoiceDataAliasingSpec` replaces the wire golden `MutableVoiceDataGoldenSpec`
  (`ref/memory-history.md#lessons-learned`).
- 2026-09-29: this file restructured; the old status line, feature list and dated entries are in
  `ref/memory-history.md` (`#current-status`, `#completed-features`).
- 2026-10-01: `beats(n, base = 4)`, a tempo-following duration in seconds
  (KLANG-00261 (sprudel beats helper)).
- 2026-10-01: `beatRate(n, base = 4)`, the rate twin of `beats`, one cycle every n beats in Hz
  (KLANG-00262 (sprudel beat rate helper)).
- 2026-10-03: the tremolo's `sync` is `rate` on every surface, the slot key `tremolo.rate`
  (KLANG-00268 (tremolo rate naming parity)).
- 2026-10-03: the slot setters take a name or the param object, `katalystParam` is `katp`'s full name, wrong kinds are
  script errors (KLANG-00269 (ignitor katalyst naming) section 4, step C4).
- 2026-10-04: the Ignitor/Katalyst naming is complete: `ignitorParam` / `ignp` and `katalystParam` / `katp`, the
  bag `ignitorParams`, the songs spell `Ign.` and `ignp` (one `ignitorParam`), the old names guarded by `RetiredIgnitorNamesSpec`
  (KLANG-00269 (ignitor katalyst naming)).
- 2026-10-05: one `range`: the bipolar twins and `toBipolar` / `fromBipolar` / `range2` removed, every signal callable as
  its range shorthand (KLANG-00271 (sprudel signals range cleanup)).
- 2026-10-05: `isaw`, `itri`, `choose2`, `sinOfDay2`, `sinOfNight2` removed, `sinOfDay` / `sinOfNight` renamed to
  `sineOfDay` / `sineOfNight`, `cosine` is `sine.early(0.25)`, the range values are `from` / `to`
  (KLANG-00271 (sprudel signals range cleanup), maintainer decisions).
- 2026-10-05: `String.range` / `String.rangex` removed (a silent no-op or a wrong `exp` on discrete values); a
  mini-notation string scales with `.mul(k).add(c)` (KLANG-00271 (sprudel signals range cleanup)).
- 2026-10-07: the sound door `sndTriangle()` is `sndTri()`, like `sndSaw()`; it still sets the sound `triangle`
  (KLANG-00273 (oscillator names across dsls), decision 4).
- 2026-10-07: `solo(...)` covers its rests with control events instead of a sounding sine, one id per `solo` call,
  `solo()` means 0.95 (KLANG-00287 (bugfix solo rests and amount)).
- 2026-10-09: `penv(semitones, attack, decay, sustain, release)` (was `amount`, also the reader `penv.semitones`) writes
  `classic()`'s `penv.*` / `penvCurves.*` slots; its eight typed wire fields are gone
  (KLANG-00245 (pitch pipeline into the tree) step 1).
- 2026-10-09: `vibrato(rate, semitones)` / `vib` (was `depth`, also the reader `vibrato.semitones`) writes `classic()`'s
  `vibrato.*` slots, its two typed wire fields are gone; `pamt` retired (KLANG-00245 (pitch pipeline into the tree)
  step 2).
- 2026-10-09: `accelerate(semitones)` writes `classic()`'s flat `accelerate` slot, its typed wire field is gone; the glide
  ends at the gate close and holds through the release (decision D2), a sound change for an `accelerate` under a
  release tail and for `legato(0)` (the target from the first frame); the other shapes are named in the step record
  (D6: lost without `classic()`; D1: an `fm` instrument's modulator; a non-finite amount is now dropped, the bare
  voice) (KLANG-00245 (pitch pipeline into the tree) step 3).
- 2026-10-09: `vib`, `penv` and `accelerate` over an fm instrument that ends in `classic()` (`sgbell`, an authored bell)
  move the whole operator again, modulator with carrier, as on the strip (pitch pipeline step 3b, decision D1). Sprudel's
  own `fm` door still runs on the strip until step 4, where no tree pitch stage reaches its modulator
  (KLANG-00245 (pitch pipeline into the tree) step 3b).
- 2026-10-10: v0.6.1: `analog(character)` (was `amount`) on every analog door, sprudel's three forms and the mapper
  included (Q25); with the four pitch entries above. The old names are in `docs/retired-names.md`.
- 2026-10-10: `fm(depth, ratio, attack, decay, sustain, release)` (was `env`, `h`, also the readers `fm.depth`,
  `fm.ratio`; `release` is new, D3) writes `classic()`'s innermost FM stage through the `fm.*` slots, its five typed wire
  fields are gone; a sound change, the node's law (every envelope stage at its default: the depth holds through the release tail;
  the depth envelope per sample; the modulator follows `vib`, `penv`, `accelerate`); a non-finite knob is dropped
  (KLANG-00245 (pitch pipeline into the tree) step 4).
- 2026-10-10: `vibrato` / `vib` gain `rangeFrom`, `rangeTo` and `phase` (the Ignitor vibrato's `range(from, to)` and
  `phase`, decision D9), written as the `vibrato.rangeFrom|rangeTo|phase` slots and read back by the readers of the same
  names; not companions, nothing filled (KLANG-00245 (pitch pipeline into the tree) section 7c).
- 2026-10-11: `ParamBag`'s storage and `classicSlotParams`' copy are a `KlangMap`, public API unchanged; on V8 an event
  with three bus doors went from about 17.1 to 12.4 KB and 7.8 to 4.3 us, with many doors 45 to 32 KB and 24.5 to
  12.5 us (the wire encode included); the JVM +0 to +168 B per event (up to about 2.4 percent on small events), its
  time within HEAD's spread
  (KLANG-00290 (engine follow ups) item 2, step 2).
- 2026-10-11: a `KlangMap` is not a Kotlin `Map` (maintainer); `VoiceData`'s two slot maps are `KlangMap`s, built
  by `toVoiceData` from the bags, and `ParamBag.toMap()` returns a plain copy; events identical on V8 and the JVM
  (KLANG-00290 (engine follow ups) item 2, step 5).
- 2026-10-16: `duty(width)` (was `amount`) on the duty door, its three forms and the mapper (Q29); positional calls
  and the slot `duty` unchanged, `sndPulze(duty)` keeps the slot's word (KLANG-00290 (engine follow ups)
  item 44, `docs/retired-names.md`).
- 2026-11-03: the `oversample` slots of `crush`, `coarse` and `distort` retired, with `SprudelVoiceData`'s three fields
  and the distort editor's factor buttons (KLANG-00214 (oversampling regions) step 4, `docs/retired-names.md`).
- 2026-11-06: `legato` is no longer a wire field: the event folds it into the gate (`SprudelPatternEvent.gateSeconds`),
  the frontend sends seconds (KLANG-00290 (engine follow ups) item 24, D6).
- 2026-11-06: `cylinder()` is the canonical door, `orbit()` and `o()` its aliases; the duck's knob is `cylinder`; the
  scope badge is `@scope cylinder` (KLANG-00418 (cylinder as the one word the sprudel door the katalyst vocab)).
- 2026-11-06: `tremolo(rate, depth, shape)`, rate first as on the Ignitor door; an unset tremolo rate is 5 Hz
  (`TREMOLO_RATE_HZ`); the duck's knob is `release` (KLANG-00417 (parameter parity audit across every dsl surface)).
- 2026-11-06: a one-knob door's parameter takes the knob's word (`gain(gain)`, `pan(pan)`, `legato(legato)`, ...;
  `transpose(interval)`), KLANG-00417 B5.
- 2026-11-06: the parameter parity audit done (KLANG-00417); `DoorOrderParitySpec` pins sprudel against the Ignitor and Katalyst twins.
- 2026-11-24: every `?` of the mini-notation has its own random value, and its number is the probability of being
  played (KLANG-00482).
- 2026-12-09: a richer T and a snap after every stretch; a note meant for a bar line lands on it, and `slow(N)` no
  longer loses notes at bar lines (KLANG-00506, closing KLANG-00505).
- 2026-12-10: a stretch snaps an event as a unit and drops the sliver a query edge cuts, so press, ply and struct no
  longer make an extra note of it; a point sample at a note's begin finds it; `zoom` strikes a note when its start
  lies in the window, a departure from Strudel the maintainer decided (KLANG-00507).
- 2026-12-11: `isOnset` is a stored flag and no event has a zero-length part; every scaling map asks outward, slots
  sweep rounding dust (KLANG-00508; the rounds are in `ref/memory-history.md`).
