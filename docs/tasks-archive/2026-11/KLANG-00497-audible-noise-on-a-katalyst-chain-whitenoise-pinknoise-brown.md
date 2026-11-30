# KLANG-00497: Audible noise on a Katalyst chain: whitenoise, pinknoise, brownnoise, dust, crackle

> **Status (2026-11-30): DONE.** Klang-Main-Dev: built, final round clean, committed

## Why this exists

The maintainer (2026-11-28): "we need all the noises on the Kat ... we only [have] berlin and perlin." Asked what
for, the maintainer chose **to hear them**: noise as sound on a cylinder (an amp's hiss, hum, crackle, dust), at
audio rate. The Ignitor has `whitenoise`, `pinknoise`, `brownnoise`, `dust` and `crackle`; a chain has none.
`Kat.perlin` and `Kat.berlin` are knob movers read once per block; white, pink and brown were left off the knob
movers on purpose (`KatalystKnobDsl`: "read once per block they are a random step, not a modulator"). That
stays: this ticket adds SOUND sources, not knob movers.

Part of KLANG-00459 (metal band instruments); it follows KLANG-00466 (the amp on the cylinder).

## Decided by the maintainer (2026-11-28)

1. **The Ignitor's words with the same arguments**: `Kat.whitenoise(color)`, `Kat.pinknoise()`,
   `Kat.brownnoise(leak)`, `Kat.dust(density, tail, bipolar)`, `Kat.crackle(chaos)`.
2. **As on a voice**: each is a signal of its own, shaped with the chain's own doors and then added to the bus.
   Where it is added decides what it is: before the amp it goes through the distortion, after it it is clean.

   ```
   let rhythmAmp = Katalyst(k => k
     .plus(Kat.brownnoise().mul(0.0005))                  // hum into the amp
     .oversampleAtLeast(4, r => r.serial(rhythmStages))
     .plus(Kat.pinknoise().highpass(2000).mul(0.002))     // hiss after the amp
     .classic())
   ```
3. **The noise goes with the notes.** A noise does not keep a cylinder alive: once notes and tails are gone the
   cylinder shuts down as today and the noise stops with it, like a noise gate behind the amp. No cost while nobody
   plays.
4. **Different left and right**: each side has its own random stream.

## The shape proposed (to be checked against the code before building; stop and report if it does not hold)

- **A noise is a source stage.** Five new `KatalystStageDsl` kinds (wire names of their own), each of which
  REPLACES the signal on its bus with its noise. A source stage only ever stands at the head of a chain.
- **`Kat.whitenoise(...)` and its siblings return a chain builder** whose first stage is that source, so the
  chain's doors (`highpass`, `mul`, `distort`, ...) shape it.
- **`plus` takes a signal too.** `k.plus(signal)` is `parallel(identity, signal)`: the bus as it is, plus the
  shaped noise. KlangScript has no overloads, so the script door `plus` accepts a knob (as today) or a signal.
  `minus`, `mul` and the others stay knob-only unless the code shows they come for free.
- **The parameters are chain knobs** (a number or a `Kat.param`), with the Ignitor's default values (the
  Ignitor's defaults are voice slots, which a cylinder does not have: read what value each stands for).
- **The DSP is the Ignitor's**, the same laws (`audio_be/.../ignitor/_noise_laws.kt` and the noise ignitors),
  one home, not written a second time. Left and right each draw from a stream of their own, seeded from the
  chain's rng as the chain's knob movers are, so a render is repeatable.
- **Inside an oversampling region** a noise keeps its sound in seconds and Hz, as every stage does: `dust`'s
  density per second, `brownnoise`'s leak, the pink filter and `whitenoise`'s colour do not move with the rate,
  and the level heard after the region is the level outside it. If one of the laws cannot hold that, stop and say
  which.
- **The gate** (decision 3). A source sounds only while its cylinder is driven: while a voice checks in on the
  cylinder. When the last voice is gone the source fades to silence over the knob glide (50 ms), no hard cut, and
  from then on the cylinder's silence check and tail scan run as today, so reverb and delay tails ring out without
  new noise and the cylinder deactivates. When a voice comes back the source fades in the same way. The cylinder
  tells the chain whether it is driven (one flag in the chain's context per block, read by the source stages,
  nested chains included). At the output (`master`) there are no voices: a source there sounds while the playback
  runs. Read the cylinder's activity states first and place the flag where they already know it; if the gate needs
  more than a flag and a fade in the source stage, stop and report.
  (2026-11-28, review round 1, the maintainer's two decisions: the gate became a LEVEL and open, hold, close. The drive
  is the largest solo/mute multiplier of the cylinder's voices, 0 to 1, and the gate opens over 5 ms, holds 250 ms after
  the drive falls, then closes over 50 ms; a swap's arriving chain starts at the drive, its leaving one closes without
  the hold.)
  (2026-11-29: this gate bullet is REPLACED by the maintainer's redesign (History): no built-in gate; a source is
  steady, kept alive and released as an authored offset is; the author writes a noise that goes with the notes with
  `Kat.level(attack, release)`, the loudness of what enters the path, and `superimpose(...)` (first proposed as `layer`), `parallel(dry => dry, ...)`.)
- **A chain's stages are in place before its first block** (KLANG-00468): a source stage needs no voice to be
  configured, so a late first note already has its noise.

## The work

(2026-11-29: brought to the design in force, the maintainer's redesign and four decisions in the History.)
(2026-11-30: the stop rule and the grace's stamp changed, round 5: at a stop every source fades out over 50 ms and
stays silent, signalled through `KatalystContext.stopped`; the source grace is stamped from every processed block.)
Engine and both doors, strict code (`audio_be`, `audio_bridge`): typed doors on `Kat`, script doors on
`Katalyst`, the source stages and their wire names, the steady source effect, `Kat.level(attack, release)` (a knob
node, the path meter, its follower) and `superimpose(...)` on both hosts, a source's cylinder kept 5 s of silence and
faded out over 50 ms at a stop and silent after it, the specs with oracles written in the tests (the law per noise against the
Ignitor's for the same seed where that is possible, left and right different, the follower against its formula, the
read point of each path, a real engine under a solo, the cylinder's deactivation and the stop with a source on its
chain, a source inside a region, no allocation and no exception in `process`), a mutation campaign, the DSP probes
that apply (stage, click for a noise times `level` and on a chain swap, cost, the JS allocation probe), and the docs
(`audio/ref/katalyst.md`, `audio/ref/off-values.md`, `audio/ref/performance.md`, `audio/MEMORY.md`,
`klangscript-libs/CLAUDE.md`, the KDoc of the knob movers that says the noises are "not here"). Skill files
(`.claude/skills/dsl-design/*`) are proposed in the report, not edited.

## Out of this ticket

The five noises as knob movers. `perlin` and `berlin` as sound sources (say in the report whether they would
come nearly for free). Any song.

## Acceptance

(2026-11-29: brought to the design in force.) The five words, `Kat.level` and `superimpose` work from KlangScript
and Kotlin with equal results; a steady noise keeps its cylinder and fades out at a stop; a noise times
`Kat.level()` follows its notes and lets its cylinder go after them; the listed test tasks are green and read with
test-digest; the mutation table; a review loop with a clean round, code and audio; the maintainer has heard a hiss on
an amp.

## History

- 2026-11-28: created from the maintainer's request and three decisions (to hear them; as on a voice; the noise
  goes with the notes; different left and right).
- 2026-11-28: review round 1 (`reviewer-fable-medium`): code CLEAN (8 MINOR), audio NOT CLEAN (2 MAJOR: a solo does
  not reach a cylinder's noise; a modulated source knob is bound by no spec). The maintainer decided the two
  behaviour questions it raised:
  - **The noise follows the solo.** Its level follows the loudest note on the cylinder after solo and mute; a line
    soloed elsewhere silences this cylinder's noise with its notes.
  - **The gate holds through short gaps**, like a guitarist's noise gate: it opens fast (about 5 ms), stays open a
    quarter of a second after the last note ends, then fades out over 50 ms. Fixed values for now. (Measured as
    first built, 50 ms close and 50 ms open with no hold: after any pause of 50 ms each note began without noise,
    and a line of 8 notes a second swung the noise from silence to full on every note.)
- 2026-11-28: review round 2 (`reviewer-fable-high`): code NOT CLEAN (1 MAJOR), audio NOT CLEAN (2 MAJOR); the
  safety valve fired after two rounds without a clean one. Found by both: under a solo's 1.5 s ramp the gate fell
  in stairs, because a close that landed on a still falling level re-armed the 250 ms hold each time (measured: the
  noise up to 9.5 dB over its notes in a one-second solo, 17.7 dB in a longer one). The maintainer chose
  **B: one hold, then follow**: the noise stays for the first 250 ms, then follows the falling level block by
  block; a steady level still re-arms the hold. And "go" for a third round.
- 2026-11-28: review round 3 (`reviewer-fable-high`): code and audio both NOT CLEAN, the same MAJOR from each: a line
  with pauses under a solo's fall got the stairs back (up to 12.5 dB, 25.6 dB with longer notes) and lost its hold
  in the gaps. Cause: the gate got one number, so a pause and a solo looked alike. Third round without a clean one.
- 2026-11-29: **the maintainer redesigns it**: "what we would need to give this into the hands of the user is
  something like Kat.level() which exposes the current loudness of what passes through. Then the user could write
  `.parallel(clear => clear, x => Kat.white().mul(x.level()))`. Would also be good if we would have a sibling to
  parallel() that always uses the clean signal plus the additional paths ... `.layer(x => x..., y => y...)`."
  Decided:
  - **`Kat.level()` replaces the built-in gate.** The gate, its open/hold/close, the level it followed and the
    "a voice is playing" plumbing go. Decision 3 above ("the noise goes with the notes") is now the author's to
    write, with `level`.
  - **A noise written without `level` is steady**: it sounds for as long as its cylinder is alive and keeps it
    alive; at the output while the playback runs.
  - **`layer(a, b)`** is a shortcut for `parallel(dry => dry, a, b)`: no new node, nothing on the wire. A plain
    sum; dry/wet stays `blend`'s. `plus` / `add` taking a signal stay.
  - Proposed, to be checked against the code before building: `Kat.level(attack, release)` is the loudness of what
    enters the path it is written in, smoothed, with defaults of 5 ms and 250 ms, read once per block like every
    chain knob.
- 2026-11-29: review of the redesign (`reviewer-fable-high`, code and audio): both NOT CLEAN. What holds, measured
  on a real engine: the follower is its formula to 1.7e-14 in the three solo scenarios that failed before (a held
  note, 8 notes a second, notes of 300 ms every 400 ms), no stairs, no loss in gaps beyond the release's fall; no
  block delay in any path. Found: decided behaviours of `level` and of the source seeds bound by no row (eight
  surviving mutants between the two reviewers); in `bands` a single processor's `level` heard the unsplit bus;
  dust is not steady on a cylinder (0.2 s after the last voice at the default density, changing with the number of
  cylinders rented). The maintainer decided:
  - **Dust is steady too**: a cylinder whose chain holds a source waits about 5 s of full silence before it goes.
  - **The shortcut is called `superimpose`**, sprudel's word for the original plus the copies; sprudel's `layer`
    gives the copies without the original, the opposite. Not `layer`.
  - **The shortcut stays on both hosts**, Katalyst and Ignitor, under that one name.
  - **A steady noise ends with the song**: at stop it does not hold the engine for the 20 s an endless offset gets;
    it goes with the normal release.
- 2026-11-29: the maintainer on `level` in `bands`: the wrap fix is undone (it cost 8 percent of every `bands`
  chain in the browser); the rule is documented and pinned. Accepted: a chain with `noise * level` deactivates about
  5 s later than before the source grace. OK for the skill files' wording.
- 2026-11-29: review round 5 (`reviewer-fable-high`): code NOT CLEAN (2 MAJOR), audio NOT CLEAN (3 MAJOR), all in
  the two rules added the round before. Measured: a steady noise on a cylinder under a master chain without a
  source never ended at a stop (still at full level after 300 s; 14 of the 19 built-in songs have a master chain);
  `dust(0.02)` with 8 cylinders rented went off after 14 to 293 s with impulses still on its bus (the silence scan
  visits one cylinder per block, so the last sound was stamped from one block in N); at a stop a source's own
  cylinder had its room released (a reverb tail -79 dBFS at 2 s against -59), and beside another cylinder's delay
  the noise held full level for up to 27 s before its release. The maintainer decided:
  - **At a stop every noise fades out** (about 50 ms) and stays silent; everything else then ends by the rules the
    engine always had. This replaces the stop rule of the round before (`endsWithItsSources` and its helpers go).
  - **Dust: the small fix**: a cylinder whose chain holds a source stamps its last sound from every block it
    processes while silent, so the 5 s hold is true for any number of cylinders.


## Done (2026-11-30)

Built by an Opus worker, coordinated and checked by Klang-Main-Dev; redesigned twice by the maintainer on the way.

- **The noises:** `Kat.whitenoise(color)`, `pinknoise()`, `brownnoise(leak)`, `dust(density, tail, bipolar)`,
  `crackle(chaos)` on both doors, the Ignitor's laws in one home (`NoiseCore`; the voice renders the same bits), left
  and right streams of their own, seeded per cylinder. Each is a chain of one source stage; `k.plus(signal)` or
  `k.superimpose(x => signal)` adds it. Steady as written: it keeps its cylinder alive (a cylinder holding a source
  waits 5 s of silence, stamped from every block), and at a stop it fades out over 50 ms and stays silent.
- **`Kat.level(attack, release)`:** the loudness of what enters the path it is written in, the engine's one
  smoother per block, no delay; the author writes the gating (`...mul(Kat.level())`, or gate-like
  `Kat.level().mul(50).max(1)`).
- **`superimpose(a, b)`** on Katalyst and Ignitor: `parallel(dry => dry, a, b)`, no node.
- **Decided limits, documented in `audio/ref/katalyst.md`:** a `level` directly on a `bands` band's single processor
  hears the signal before the split; a stepless region; the head-region limit; no playback term in the seeds; the
  brown leak overflow; the follower's raw edges; a noise under the silence floor does not hold its cylinder; a chain
  with `noise * level` deactivates about 5 s later than without the source grace.
- **Reviews:** seven rounds (`reviewer-fable-medium`, then `reviewer-fable-high`), code and audio each. Rounds 1 to
  3 failed on a built-in gate; rounds 4 to 6 on the redesign's two newest rules (dust's grace, the stop); round 7,
  narrowed by the maintainer to the last fixes, CLEAN on both sides, its one MINOR applied and mutation-checked.
- **Checks on the final tree:** `:audio_be:jvmTest` 3304 (run again by the coordinator), `:audio_be:jsBrowserTest`
  3126, `:klangscript-libs:jvmTest` 1159, `:audio_bridge:jsBrowserTest` 338, `:apps:studio:jvmTest` 172, sprudel's
  `DoorOrderParitySpec`, 0 failed; the apps compile for the browser. Every decided behaviour has a mutant that turns
  its row red (16 campaigns). Measured by the audio reviewer on a real engine: the follower is its formula to 1e-14
  under a solo (a held note, 8 notes a second, notes of 300 ms every 400 ms); the stop table exact 0 at 50.00 ms in
  every case with the other tails equal to their twins to the bit; dust alive and bit-equal with 8, 16 and 64
  cylinders rented for 600 to 1200 s.
- **Not done:** no one has listened; no song uses a noise yet. The allocation check of `full-check` was not run (it
  writes into `docs/benchmarks/`); the JS allocation probe reads 0 B per block on the source and `level` rows, dust
  3 to 17 B by its density. Found on the way, older, recorded as a lead in `audio/ref/performance.md`: 16 B per voice
  per block in the browser while a partial solo is held.
- 2026-11-30: DONE. Klang-Main-Dev: built, final round clean, committed
