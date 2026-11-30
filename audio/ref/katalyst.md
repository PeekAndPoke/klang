# Audio: the Katalyst chain and its two hosts

The laws in force for the cylinder bus and the output, as of 2026-09-29. One home per rule; where a class KDoc
holds the full text, this file names it and gives the short form. How each law was found and measured is in
`audio/ref/memory-history.md` (the Katalyst 5b and 5c entries of 2026-09-19 and 2026-09-20, phase 3 step 12 of
2026-09-28) and in the archived records KLANG-00236 (katalyst dsl) and
KLANG-00238 (phase3 step12 master as katalyst).

## One chain type, two positions

- **The chain** is a `KatalystChain` built by `KatalystChainBuilder` from a wire `KatalystDsl`
  (`audio_be/.../katalyst/`). `KatalystDsl.classic` is `body, vowel, delay, reverb, phaser, compressor,
  gain`, with `duck` declared last and run OUTSIDE the list in the cross-cylinder pass (so a ducked cylinder is ducked
  after its own fader; every duck reads its source's mix as the source's chain left it, before any duck writes, so
  rent order does not matter, KLANG-00428). `Eq` is a stage type that the classic chain does not carry; besides
  `k.eq(...)` the chain's filter doors write it (`lowpass`, `highpass`, `bandpass`, `notch`, KLANG-00467): one `eq`
  stage per call holding the voice's sections, a `passes` cascade on the voice's Butterworth q ladder, so a chain filter
  is the voice's fused filter section for section. The chain's `shape` is a stage of its own (`Shape`), its `drive` a
  `times` stage by the voice's drive law (`driveGain` in `audio_bridge`, the law's one home). Its `crush` and `coarse`
  are stages of their own (`Crush`, `Coarse`, KLANG-00503) on the voice's laws (`CrushCore`, `CoarseCore`).
- **The cylinder host** is `Cylinder`: every cylinder is born with the classic chain, a pattern declares another with
  `katalyst(...)`. `Katalyst(k => k.classic())` is a bit-exact no-op (`ChainHost.chainFor` hands back the born-with
  classic chain).
- **The output host** is `MasterBus` (`audio_be/.../master/`): `master(Katalyst(k => ...))`, off with
  `master(Katalyst())`. It keeps three rules of its own (its class KDoc): a chain that arrives before the engine's
  first block is adopted at full weight; it never deactivates or resets on silence; its tail keeps the engine alive
  (`isRinging`: an audible output, or a declared tail that still holds energy). Nothing fills its slots (`applyParams(null)`), and a duck stage is built there but inert.
- **One registry fork per playback** (`KatalystRegistry`) serves both positions.
- **The registry stores the optimized chain** (`KatalystDsl.optimize`, `audio_bridge/.../KatalystDslOptimizer.kt`,
  KLANG-00468): `register` runs the chain's one rewrite, R1, once per registration, so both positions build the
  merged form. R1: an `eq` stage is merged into the `eq` stage directly before it (a merged one included), its sections
  appended in written order, when it holds no `tap` and every section knob of both is a number, so a run of any length
  ends as one stage. Two refusals: a `tap` in the later stage (a tap reads its own stage's input, so a merge would move
  what it hears) and a `Kat.param` in either (a moved section knob crossfades its whole stage to a fresh bank, so a
  merge would restart every section). Any other stage is a wall; the pass walks into `parallel` branches and region
  bodies, never moves or drops a stage, and returns a chain it changes nothing in as the same instance. With both
  refusals the merged chain renders the SAME BITS as the written one (`KatalystDslOptimizerRenderSpec`,
  `KatalystOptimizerSongParitySpec`), so there is no kill switch; that holds because a chain's stages are in place
  before its first processed block (see "How a stage switches" below), which keeps a merged run from fading in
  differently than the stages it replaces. A failure of the pass stores the chain as written and
  is counted (`KatalystRegistry.optimizerFailures`), never rethrown. The wire and the chain's name stay the written
  chain's (`KatalystDsl.uniqueId`, taken in the frontend before the pass); the classic chain holds no `eq` and comes
  back as itself, so `ChainHost.chainFor`'s content compare still finds it. Left on purpose: gains and other stages as
  walls, slot-carrying stages, empty stages, merges across a duck or a stepless region (KLANG-00204 (ignitor optimizer
  open items), section 9). A chain built directly with `KatalystChainBuilder` (specs, the effect benchmark) stays as
  written; the engine allocation cases (`AllocationCases`) register through the registry, so they run the optimized
  form. What merging saves: per stage merged away one effect object, one writer and its compare pass per block, two
  banks and the swap's scratch buffers, and fewer per-stage calls per block; the per-sample work is the same (the per-block
  time of a cabinet and of a 21-stage run, written and merged, lay inside the JVM's run-to-run noise in review round 1).
- **One chain host** (`ChainHost`, `audio_be/.../ChainHost.kt`, KLANG-00243 (one chain host), 2026-11-04): both
  positions own one for the plumbing they share: the chain in service and its name, the bounded cache
  (`ChainHost.MAX_CACHED_CHAINS`, 8), the parked request, the lookup and the `ChainSwap`. What a position does when a
  chain lands stays the position's (`ChainHost.Position.land`): the cylinder installs at once while idle and fades with
  the duck handover while sounding; the output adopts at once before its first block and fades after it. The output
  builds its chains AHEAD (`ChainHost.prepare`, KLANG-00137 (master dsl followups) §3): a schedule carrying a
  `master(…)` event puts the chain's shells in the cache on the command path, so the landing in the render block is a
  cache hit. A build is the shells only at both positions; the units rent at the chain's first configure. A cylinder
  builds on landing.

## Where a knob comes from

- **The cylinder's param state is the `katalystParams` map of the voice that owns the cylinder**: the cylinder's bus settings are owned by the newest `Sounding` voice; a voice gives the cylinder up when its gate closes or it is cut
  (lifecycle step 5, maintainer 2026-10-07; newest = the latest onset, on a tie the voice created later). The
  block's offers are committed once, after the voices rendered (`Cylinder.offer`, `Cylinder.commitOwner` from
  `Cylinders.processAndMix`), so render order decides nothing. A cylinder without a `Sounding` voice keeps the
  settings it last applied. Every chain, the born-with one included, reads
  its knobs from there; the voice has no bus fields any more. Voices that need independent bus effects go on
  different cylinders. The chain re-resolves only when the owner's map instance changes (`KatalystChain.resolvedFrom`).
- **A knob is a `KatalystKnobDsl`** (`audio_bridge/.../KatalystKnobDsl.kt`, the knob expressions task, 2026-10-12): a
  `Constant`, a `Param` (`Kat.param`, `Kat.slot.*`), a modulator (`Kat.sine`, `saw`, `ramp`, `tri`, `square`,
  `perlin`, `berlin`), or the Ignitor's arithmetic and `range` over any of these; never an Ignitor node. `KatalystKnob` compiles each
  knob once at chain build (`KatalystKnobProgram`: the Ignitor's laws on a scalar, constant subtrees folded). A knob
  over slots only is evaluated when the owner's map changes, never per block. A knob that holds a modulator is ticked
  once per processed block at the top of `KatalystChain.process`, so an ownerless cylinder, the master, a leaving chain
  and every `parallel` branch modulate; its clocks run over the blocks the chain processes (paused while the cylinder
  sleeps, not reset), and the n-th noise of a chain is seeded by its position. A slot leaf that reads a non-finite
  value unsets the whole knob, and an unset knob's clocks pause. The build-time knobs (`lookahead`, `distort`'s
  and `shape`'s `shape`, a region's factor, a chain filter's `passes`) are numbers, and an `eq` section takes a number or
  a `Kat.param` only (decision Q2, E2), the filter doors' sections too; a slot `q` in a cascade of more than one pass is
  refused at the door (D3 of KLANG-00466).
- **A non-finite slot value is never a write** (`KatalystKnob.written` is false for it). A stage gated on its `wet`
  being written is off for any non-finite `wet`, for the whole cylinder: not a pure improvement over the old field
  path, accepted so that "non-finite is unset" holds on every wet. A knob a stage reads by its value follows that
  stage's own rule, and +Infinity is not always off: `reverb.size` +Infinity is the largest room
  (`Reverb.normalizeSize`, NaN is off), `delay.time` +Infinity is off, and `duck.depth` +Infinity declares the duck,
  at depth 1 on a new one, while a reused one keeps the depth it had (`Ducking.applyKnobArgs` drops a non-finite
  depth). Guard: `KatalystSlotResolverSpec`.
- **Delay and reverb are insert-style**: the feed is the cylinder mix at the stage's position times the owner's one
  `wet`, the return is added to the mix, the dry stays. A stage runs when its wet is WRITTEN (a written 0 included)
  or authored above 0 (`stageAskedFor` in `KatalystChainBuilder.kt`); an authored 0 nobody writes rents nothing.
- **The cylinder's group fader** is the `gain` stage (`gain.gain`, unity on the classic chain and bit-transparent
  there). It scales dry and returns alike.

## How a stage switches and how a knob changes

Every stage switches without a click (one exception by the maintainer's decision: the chain `crush`'s crossing of its
identity, below 1 bit or unset, is a step of its own grid with its DC, applied at once, as on a voice; the crush row
below), and the first switch after construction or `reset` acts at once until one
block has run (the `KnobGlide` snap), so a stage set on a cylinder's first block renders as it always did. A chain a
swap brings in over sound has had no block yet and must not snap: the host calls `KatalystChain.joinSoundingBus()`
after its reset, and its delay and reverb fade their feed in like any later switch-on (KLANG-00428, L7a-02). `reset`
and `retire` stay a synchronous hard cut, and `Cylinder` calls them only on a silent cylinder or at the shelf.

**A chain's stages are in place before its first processed block** (KLANG-00468, review round 1, the maintainer
2026-11-19). A stage is switched on only by its writer, so a chain must be configured before it processes. The hosts
do it when they have something to configure from: a cylinder on its owner's commit, the output before every block
(`MasterBus.process`), a swap's arriving chain at once (`Cylinder.beginFade`), a draining chain never again (it rings
out on the settings it left with). A chain that nothing configured since it was built or reset configures itself
from no state, its authored defaults, at the top of its first `process` (`KatalystChain.process`): the chain a cylinder
runs under a first voice that does not claim it (past its gate when it arrives, or fading), after an idle install
(which resets the incoming chain, a cached one comes back retired), a deactivation's reset or on a cylinder built
directly. A retired chain is out of service and does not configure itself on a stray block (it would rent again). One
path serves a retired chain without a reset: a cylinder rented from the shelf (`CylinderUnits.rent`, `Cylinder.adopt`,
`ChainHost.retireAll`) runs its retired born-with chain, which then does not configure itself on its first block.
Harmless today, the born-with chain is classic and at its defaults switches nothing on (the classic row of
`CylinderChainFirstBlockSpec` renders a built and an adopted cylinder alike); it becomes a real difference the day a
born-with chain holds a default that is not off. Before, such a chain ran with every stage off and the stages' fresh
window was used up by that block, so the owner's configure a block later faded each stage in from dry (and a declared
`eq` of numbers did not run at all for that first voice). A host that configures first never reaches this, so a
claiming first voice renders as it always did; the classic chain at its defaults has every stage off and its fader at
unity, so a cylinder that declares nothing renders as before in either case. Guards: `CylinderChainFirstBlockSpec`,
`KatalystDslOptimizerRenderSpec` (the late-apply rows).

Two consequences, measured by the audio review of round 2 (KLANG-00468):

- **A declared constant reverb or delay is rented and ringing from the first block**, under a non-claiming first voice
  too, so the cylinder stays active for its tail: 2.23 s for `reverb(wet 0.5)`, 4.0 s for `delay(wet 0.5, time 0.25,
  feedback 0.5)`, where before the cylinder went after its 10 clean-up visits.
- **On a declared chain with a slot, a late first voice runs the slot's default**, and a claiming voice that writes
  another value is an ordinary knob move (the EQ crossfades its bank over 50 ms; a gain and a distort amount glide over
  50 ms), where before the value arrived on a chain fading in from dry. On the classic chain nothing changes (measured
  identical in four cases).

| stage | switch on / off | knob changes |
|---|---|---|
| body, vowel, cylinder EQ | `KatalystFilterSwap`: TWO banks, a linear crossfade over `BANK_CROSSFADE_SECONDS` (0.05 since 2026-10-17, by ear; 0.02 before), counted in samples. A change during a fade is refused by the swap and PARKED by the host as a config, latest wins, installed on the landing block | a changed material or vowel is a new bank (the bank in service is never retuned; the morph was rejected by ear, 2026-09-20). Body and vowel `wet` and `floor` move the blend IN PLACE (knob expressions step 5c): the dry and wet coefficients glide per sample on every bank the swap holds, over 50 ms, one block when modulated, no install; a mix at 0 bypasses once the blend has landed there, the landing zeroes the bands |
| delay | Off, Active, Draining state machine (`KatalystDelayEffect`). EVERY off (an owner change, a `katp` time below the gate, an unset or non-finite time) stays Active while the wet glide takes the feed to 0, and the block the glide lands in drains on its own, no further off-config needed (engine follow-up 42, maintainer Q39, 2026-10-13: "fade, do not cut"; knob expressions step 5b built it for a modulated time). On an owner change the new owner's first 50 ms reach the old ring at a falling level, accepted. A return from Draining glides the wet up from 0, and so does a switch-on out of Off once a block has run since the stage's build or reset (its `fresh`; KLANG-00428, L7a-01: the snap fed the ring a step of the live mix, a click one delay time later) while the bus SOUNDS: over a bus its host judges silent (`KatalystEffect.busSilent`: its cylinder's last silence visit found nothing and no voice rendered on it the block before, `Cylinder.judgeBus`; the output keeps the old rule, its stages switch on only at their first block or under a modulated knob; KLANG-00428, maintainer 2026-11-11: "fade in only when already sounding") it snaps, so the note that switches it on keeps its echo's attack; the first switch-on of a fresh stage snaps, except on a modulated time, whose every return, the first activation included, glides up from 0. The reset that ends a life is O(1) (`DelayLine.validFrames`: an old cell reads as zero), and a switch-off of a delay over `MAX_SCANNED_TAP_SECONDS` (1 s) starts its drain from the tail ceiling instead of a scan | `time`: `DelayLine` crossfades the old tap to the new over 50 ms, a change mid-crossfade is parked; `feedback`: glides per block and ramps per sample; `cap`: at once; `wet`: per-sample level glide |
| reverb | the same state machine, the delay's feed fade on every off and its glide from 0 out of Off once the bus has run and while it sounds (or always, for a modulated size) (`KatalystReverbEffect`) | `size` glides on the normalized 0..1 axis; `lowpass` (the damping cutoff, a real cutoff since KLANG-00428) glides on the comb damping's POLE, per block, over the glide time, one block when modulated (KLANG-00420, 2026-11-11: under the real cutoff a jump from 1000 Hz to unset moved the pole from 0.88 to 0.2 at once and clicked, kink 6.84; it had not glided because under the old law, poles 0 to 0.4, the jump was inaudible); `wet` as the delay's |
| compressor | a linear blend with dry over `KNOB_GLIDE_SECONDS`; ON fades a reset instance in; the instance is built with the effect, never on the audio thread | `threshold`, `ratio` (as its inverse), `knee` glide per sample (`Compressor.processGliding`) as one move when it only adds reduction (NOT with a `lookahead`: there the three apply at once and only the detector's hold, release and boxes shape the step, `Compressor.processGliding`'s KDoc; audit finding L7a-04); a move whose NET effect at 0 dBFS (a fixed loud reference, never the signal) is less reduction (threshold up, ratio down, knee narrower, or a mix that relaxes on balance) SNAPS its knobs and the follower releases the reduction at the release time constant, so the release is paid once (`CompressorKnobMove`; KLANG-00428, maintainer 2026-11-11; it released the knobs at the release time from 2026-10-17); under a release shorter than the 50 ms glide it glides; a modulated knob stays outside the move; `attack`, `release` apply at once |
| phaser | the wet and floor coefficients glide to identity; the cascade is dropped only on the landing | `wet`, `floor` per sample; `center`, `sweep` per block with alpha continuous across the seam (`PhaserCore.prepareBlock`); `rate` at once |
| duck | a weight rides the reduction to 0 dB (`gain = 1 + w * (g - 1)`), then lets go of the source cylinder | `depth` per sample; `release` at once; a `duck.cylinder` switch has no mechanism (open: KLANG-00247 (duck orbit switch click)) |
| distort | the compressor's law: a linear blend with the dry mix over `KNOB_GLIDE_SECONDS`; ON fades reset cores in; it runs at the rate it is in (its own oversampling factor, 2x by default, retired 2026-11-03 with KLANG-00214 step 4: a region is the way up) | `amount` glides linear in the amount over `KNOB_GLIDE_SECONDS`, the drive ramped per sample within a block; `shape` is fixed with the chain |
| shape (KLANG-00467) | never off: no knob and no switch; the chain swap's fade is its only edge, and its DC blocker's decay is a declared tail (`KatalystShapeEffect.hasTail`) | none: the shape is fixed with the chain |
| crush, coarse (KLANG-00503) | never off: no switch state; below 1 bit, a factor at or below 0, and an unset (non-finite) knob are the law's IDENTITY, the bus passes bit for bit; a chain swap's fade is its only edge (a swap out of a crush keeps its grid and cuts at the fade's end). The one exception to "without a click": crush's identity crossing is a step of its own grid with its DC, applied at once (the maintainer, 2026-11-30: "Leave it raw") | the knob is read once per block, as on a voice and as a source's, no glide ("Crush and coarse on a chain"): a moved `bits` steps the grid and its DC offset at the block's edge, a moved `factor` the hold clock's step, the clock and the held samples carrying on; a coarse bypass block RESETS them (the chain starts fresh, the maintainer 2026-11-30; a voice carries them through). Outside a region a factor in (0, 1] takes every sample; inside one it holds `factor * ratio` region samples |
| gain | never off | per-sample glide over `KNOB_GLIDE_SECONDS` |
| arithmetic (`plus`, `minus`, `times`, `div`, `pow`, `min`, `max`, `abs`; 2026-10-11; `drive` is a `times`, 2026-11-18, whose slot amount glides linearly in the GAIN over the knob glide, where the bus `distort` glides linearly in the amount and a voice reads its amount once per block: halfway through a move from 0 to 1 the chain's drive stands at a gain of 8.4, the distort's at 3.98) | never off, memoryless: the Ignitor's per-sample law (`_arithmetic_laws.kt`) on every sample; an unset operand is the operator's identity, an unset cap or floor passes the bus | the operand glides per sample over `KNOB_GLIDE_SECONDS`, the law taken with the operand at each sample; a divisor glides as its reciprocal (a level) and divides again once settled; a cap's or a floor's first operand after unset arrives at once, and a cleared one lets go at the next block (`KatalystArithmeticEffect`) |
| parallel | none of its own: each branch is a chain whose stages switch as above | none of its own: the cylinder's param state reaches every branch's stages (`KatalystNestedChainsWriter`) |
| sources (`Kat.whitenoise`, `pinknoise`, `brownnoise`, `dust`, `crackle`; KLANG-00497) | none: steady, the noise every block its chain runs; a chain with one keeps its cylinder 5 s of silence (`SOURCE_SILENCE_GRACE_SECONDS`) while the playback runs; at a stop every source fades out over 50 ms and stays silent (`KatalystContext.stopped`); one that should follow the notes multiplies by `Kat.level()` (section "Sources on a chain") | every knob read once per block, as on a voice, no glide; a non-finite value is the Ignitor slot's default |
| region (`oversampleBy`, `oversampleAtLeast`; KLANG-00214 step 3a) | none of its own: the body is a chain at the region's rate whose stages switch as above; the converters run while the cylinder does. At a chain's head it takes the cylinder's rate buses in (step 3b) | none of its own: the param state reaches the body's stages (`KatalystNestedChainsWriter`); the knobs keep the cylinder's clock |

`KnobGlide` (`audio_be/.../KnobGlide.kt`, its KDoc is the contract) moves one knob linearly over
`KNOB_GLIDE_SECONDS` (0.05) in whole 128-frame blocks, lands bit-exactly, restarts from where the knob stands on a
new target, and ignores a non-finite target. A knob whose expression holds a modulator (`Kat.sine` and the rest) glides
over ONE block instead, chosen per knob when the chain is built (knob expressions step 5b, D2; the per-stage rules are
in KLANG-00302 (katalyst knob expressions), "5b built"). Two traps for the next knob:

- The owner re-applies its settings EVERY block, so a retarget to the same value must be free; a helper that
  restarts on every call never lands.
- A knob retargeted every block converges like a one-pole with tau about 49 ms: a low-pass on the knob (-3 dB at
  3.2 Hz). A glided knob patterned faster than a few Hz loses depth.

The glide time itself is an open question for the maintainer's ear: KLANG-00213 (transition times).

## An amp on a chain (KLANG-00467)

A guitar amp on a cylinder is the voice's rig words on a chain: `highpass`, `drive`, `shape`, `lowpass` (and `distort`,
`eq`). Facts for writing one, measured where a source is named:

- **Aliasing at high drive, and what a region buys.** The aliasing meter's bus `distort` rows at 1244.5 Hz and amount
  2.0, the non-harmonic energy below 5 kHz re the fundamental (`nonh<5k`), at 1x, then inside `oversampleBy` 2x, 4x,
  8x, 16x: `soft` -24.7, -32.4, -42.0, -60.5, -97.0 dB; `hard` -24.3, -31.5, -39.9, -54.8, -63.7 dB (probe run of
  2026-11-18). A chain `drive(a).shape(s)` renders the same samples as `distort(a, s)` (`KatalystDriveSpec`), and its
  1x rows in that run equal the `distort` rows. An amp that should alias less goes inside `oversampleAtLeast(...)`.
- **Filters inside a region run at the region's rate** and keep their cutoff in Hz (`KatalystStageDsl.OversampleBy`).
- **`tube` at unity drive is quiet**: the stage probe reads an impulse peak of 0.316 and a full-scale sweep peak of 0.578
  for `shape("tube")` (2026-11-18), so a `tube` shape without a `drive` before it takes the level down.
- **A drive raises the voices' cull floor with them** (computed, not measured): a note ends when its own output stays
  under 1e-5 (`SILENCE_FLOOR`), so behind a chain `drive` the last thing heard of a note is that floor times the gain,
  about 2.3e-5 at `drive(0.3)` and 2.5e-3 (-52 dBFS) at `drive(2)`.

## Crush and coarse on a chain (KLANG-00503)

The voice's lo-fi pair at the bus position, the Ignitor's words and parameters, required as on the voice:
`k.crush(bits)` (`KatalystStageDsl.Crush`, `KatalystCrushEffect`) and `k.coarse(factor)` (`KatalystStageDsl.Coarse`,
`KatalystCoarseEffect`). The maintainer's decisions of 2026-11-30: the Ignitor's words on both doors, and both take part
in an oversampling region and keep their meaning there (no oversampling knob of their own).

- **One law, two hosts.** crush is `CrushCore` (the floor quantizer), coarse `CoarseCore` (the sample-and-hold, moved
  out of the voice's `CoarseIgnitor`); the voice renders the bits it rendered before (`CoarseLawSpec`, oracles written
  in the test, green on the old code first; 74 voice cases hashed before and after the move, identical). The chain and
  the voice render the same samples for the same input (`KatalystCrushCoarseSpec`).
- **Left and right**: crush quantizes each side on its own; coarse holds both sides on ONE clock (left and right are
  taken at the same instants), each side with its own held sample.
- **The knob** is a number, a `Kat.param` or a Kat expression, read once per block with NO glide, as on a voice and as a
  source's knob: a moved `bits` steps the grid (and its DC offset, `-0.5 / (2^bits / 2)`) at the block's edge, a moved
  `factor` the clock's step, the clock and the held samples carrying on. Why no glide: the output is a staircase whose
  own steps are as large as the step a moved grid makes, so a glided grid would still be a staircase. The click
  detector cannot tell either way on these rows (`sens` 0.1 to 1.3: the stage's own edges hide a 10 percent step).
- **crush stays raw at its identity crossing** (the maintainer, 2026-11-30: "Leave it raw"): a slot that moves across
  1 bit (or from unset) is a step of the coarser grid with its DC, at once, the one exception to "every stage switches
  without a click" ("How a stage switches"), and the same move a voice makes. Every move stays within the
  grid's step plus the signal's own step between two samples (at 110 Hz and 0.5 that adds at most 0.0072). Measured by
  the review of round 1:

  | bus | into | edge step | DC | level |
  |---|---|---|---|---|
  | peak 0.5 | 4 bits | 0.122 | to -0.0625 | |
  | peak 0.5 | 1 bit | 0.944 | to -0.5 | RMS 0.3536 to 0.7071 |
  | peak 0.01 (-40 dBFS) | 4 bits | | | RMS +21.9 dB |
  | peak 0.01 | 2 bits | | | RMS +34 dB |
  | peak 0.01 | 1 bit | | | RMS +40 dB |

- **coarse starts fresh on a chain** (the maintainer, 2026-11-30): a factor at or below 0, or unset, passes the bus and
  RESETS the stage's hold clock and held samples, so the block the factor returns in takes its own first input sample
  at once. The voice carries its clock and its held sample through such a pause (`CoarseCore`'s law, unchanged: a
  recorded asymmetry). Before the change a return replayed the sample held before the pause: up to 2 stale samples at
  factor 3 (a step up to 44.5 times the steady one), up to 92 at factor 100; none where the pause starts on a take.
  After it, the largest step of the return block lies under the steady hold's bound `2 a sin(pi f (ceil(factor) + 1) /
  fs)`, one sample more than `ceil(factor)` because the clock sums `1 / factor` in floats and at 6, 7, 10, 13 ... falls
  one ulp short of 1, so the first hold after a fresh start is one sample longer (the law's "give or take one"). A
  110 Hz sine at 0.5, 31 blocks engaged before the pause (`KatalystCrushCoarseSpec`), the return block's largest step
  after a pause of 1 and of 37 blocks, the steady window's largest step, the bound:

  | factor | after 1 block | after 37 blocks | steady | bound |
  |---|---|---|---|---|
  | 3 | 0.0216 | 0.0216 | 0.0216 | 0.0288 |
  | 5 | 0.0360 | 0.0360 | 0.0360 | 0.0432 |
  | 6 | 0.0432 | 0.0483 | 0.0432 | 0.0504 |
  | 7.3 | 0.0576 | 0.0575 | 0.0576 | 0.0648 |
  | 12 | 0.0861 | 0.0860 | 0.0863 | 0.0935 |
  | 100 | 0.6593 | 0.6111 | 0.6579 | 0.6647 |

- **Never off**: below 1 bit, a factor at or below 0 and an unset (non-finite) knob are the law's identity; outside a
  region a factor in (0, 1] takes every sample with the clock running (`audio/ref/off-values.md`, the bus row). A
  non-finite knob is unset on a chain, so `+Infinity` passes the bus where an authored voice `Constant(+Inf)` crush
  writes silence. A finite depth from 1024 bits on writes silence (`2^bits` is infinite; measured at 1024, 1025, 1e6),
  1023 passes in effect. A chain swap's fade is the stage's only edge of its own, and a swap OUT of a crush is no fade:
  the swap ramps the leaving chain's input and a crushed ramp keeps its grid (`crush 1`: the RMS per 110 Hz period
  rises from 0.7071 to 0.810, then a step of 1.0035 near the fade's end; `crush 4`: it falls from 0.345 to 0.21, then a
  step of 0.1285).
- **Inside a region** both run at the region's rate; coarse is built with the chain's region steps (`stages`, any depth:
  a region in a region, a branch in a region, a region in a branch) and holds `factor * 2^stages` region samples
  (`CoarseCore.holdFactor`, the voice's rule from the same place): `coarse(4)` holds four BASE-rate periods, its edges
  made at the region's rate. So inside a region "at 1 or less nothing is held" does not hold: `coarse(1)` holds one base
  period (4 samples at 4x; against the plain round trip -0.1, -0.6, -1.4, -2.5 dB at 5, 10, 15, 20 kHz) and
  `coarse(0.5)` half of one; only a hold under one region sample takes every sample (`coarse(0.25)` at 4x). A voice's
  LEAF factor at or below 1 builds no stage there; a moving one holds as the chain does.
- **What a region buys**, in words: for an INTEGER factor almost nothing below the base Nyquist, because the hold's
  images at `k * fs / factor +- f0` fold onto themselves (the strongest line stays within 1.3 dB: -39.8 dB at 1x, -40.7
  dB at 8x); what changes is the waveform, its edges band-limited by the converter (sample values move by up to 0.62 at
  a peak of 0.85). For a NON-integer factor the jitter of the uneven hold shrinks (`coarse(2.7)`: 12 to 20 dB less
  below 5 kHz at 8x). `coarse(1.5)` in any region is close to no effect (an even 3-sample hold whose images lie above
  the base Nyquist and are filtered). For crush the region takes off what the staircase folds, little at high pitches
  (`crush(4)` at 4186 Hz gains 0.7 dB at 2x). The aliasing meter (2026-11-30, a sine at 0.5, `nonh<5k` re the
  fundamental at 110, 1244.5, 2637, 4186 and 7044.4 Hz; the voice's rows read the same numbers):
  - `crush(4)`: 1x -40.8, -30.7, -28.3, -25.5, -27.3 dB; in `oversampleBy(2)` -47.2, -36.3, -33.6, -26.2, -32.1; 4x
    -52.2, -42.2, -35.9, -34.1, -38.0; 8x -58.2, -48.1, -44.9, -43.5, -41.4. `crush(8)`: 1x -52.1 to -50.1, 4x -66.0
    to -56.4, 8x -71.2 to -58.6.
  - `coarse(4)`: below 5 kHz at the floor (-162 to -168) at every rate up to 4186 Hz and +3.0 dB at 7044.4 Hz at every
    rate: that row is the hold's own image at `12000 - 7044 = 4956 Hz`, the law, which no region removes; the total
    non-harmonic power moves by 1 dB or less (1x -35.9 to +3.8, 8x -36.9 to +3.7). `coarse(1.5)`: the total falls from
    -43.4, -22.3, -15.7, -11.6, -6.7 dB at 1x to -125.6, -104.5, -98.8, -101.1, -45.0 at 2x.
- **No tail**, as the scans see it: the held sample is the output, and a crush's output is its input's grid. Two
  consequences, the law's and kept (the Motor stays raw):
  - a crush behind a decaying stage holds that tail at one grid step (1.0 at 1 bit, 0.125 at 4, 0.0078 at 8) about 4
    times longer than the tail alone and then stops in one sample, because the floor maps any small negative sample a
    whole step down. The last frame over 1e-5 after the input, plain and with `crush(4)`, for 110 Hz and 220 Hz sines
    at 0.5 for 0.5 s (the review of round 2): `reverb(0.5, 0.5)` 0.95 to
    0.99 / 4.29 to 4.33 s, `reverb(0.5, 2)` 1.17 to 1.21 / 5.16 to 5.21 s, `reverb(0.5, 8)` 4.11 to 4.44 / 17.40 to
    18.02 s, `reverb(0.5, 10)` 15.5 to 18.0 s / over the floor at 61.5 s, `delay(0.5, 0.25, 0.5)` 3.50 to 4.00 / 11.75
    to 12.25 s. The cylinder stays for that time;
  - a hold has no bound: `coarse(1e9)` and larger hold the first sample for good, `coarse(480000)` keeps 0.42 on the bus
    for 8.0 s after the input ends, and a held value over the floor keeps its cylinder, and a stopped engine, for the
    hold's length. Not clamped and not an endless tail (`sustainsItself`).
- No latency, no allocation on the JVM (`KatalystCrushCoarseAllocationSpec`). On V8 (the JS cost probe's allocation
  mode) the chain rows read 0.0 to 0.1 B per block and the voice's 0.0, `crush(3.5)` included, with one reading measured
  and not explained: the chain crush with a modulated depth read 16 B per block (one heap number) in the two processes
  of one bundle, and 0.0 to 0.1 in the two of the next bundle and in four more by the reviewer (node 22.12, pinned and
  unpinned). The candidate site is the non-integral double handed across `CrushCore.halfLevels` and `quantize`
  (`KatalystCrushEffect.process`; the voice's `CrushIgnitor` has the same shape), boxed whenever V8 leaves a callee out
  of `process` (`audio/ref/performance.md`); an integral depth cannot box. The remedy touches the voice's hot path and
  is KLANG-00504 (crush heap number per block).

## Sources on a chain (KLANG-00497)

The voice's audio noises on a bus: `Kat.whitenoise(color)`, `pinknoise()`, `brownnoise(leak)`, `dust(density, tail,
bipolar)`, `crackle(chaos)`, the Ignitor's words and parameters, each default the value the Ignitor's slot stands for
(0, 0.02, 0.2, 1, 0, 1.5; `DUST_DENSITY_DEFAULT` is the one home of dust's). Each returns a chain BUILDER whose one stage
is a source (`KatalystStageDsl.WhiteNoise` and its siblings), so the chain's doors shape it. `k.superimpose(b =>
signal)` (a function per path) or `k.plus(signal)` (alias `add`, the builder itself) adds it to the bus. Where it is
added decides what it is: before an amp it goes through the distortion, after it it is clean. The design is the
maintainer's of 2026-11-29 (the ticket's History): the built-in gate of review rounds 1 to 3 is gone; the author writes
how a noise follows the notes, with `Kat.level()`.

```KlangScript
// the maintainer's example: the clean bus, plus a noise in proportion to its loudness
Katalyst(k => k.parallel(clear => clear, x => Kat.whitenoise().mul(Kat.level())))
// the same, shorter: `superimpose` is that parallel with the clean branch written for you
Katalyst(k => k.superimpose(x => Kat.whitenoise().mul(Kat.level())))
```

- **A source REPLACES its bus** (`KatalystNoiseEffect`): what reaches it is dropped. The doors only write one at the
  head of a fresh chain; a chain built by hand may hold one anywhere and it then replaces what came before it. Returned
  alone from a chain (`Katalyst(k => Kat.pinknoise())`), a region's body, a `bands` processor or a `parallel` branch it
  replaces that bus, and `serial(b => Kat.pinknoise())` drops what came before. Not refused (the maintainer was told,
  2026-11-28).
- **A source is STEADY** as written: it renders its noise every block its chain processes (`CylinderLevelSpec`: the
  stream to the bit from the first block of a late first note).
  - **It keeps its cylinder alive** while the playback runs: through the cylinder's silence scan while its noise is
    over `SILENCE_FLOOR`, and, for a sparse one, through a grace in SECONDS: a cylinder whose chain holds a source
    (`KatalystChain.holdsSource`, structural, whatever multiplies the noise, fixed when the chain is built) waits
    `Cylinder.SOURCE_SILENCE_GRACE_SECONDS` (5 s, the maintainer, 2026-11-29) after its last sound before it
    deactivates. The last sound is stamped from EVERY block the cylinder processes (`Cylinder.stampSound`: a voice's
    check-in counts without a look, otherwise an early-exit scan of the mix), not from the silence visits, which look at
    one rented cylinder per block: so 5 s of full silence is what it waits, for any number of cylinders rented (round 5:
    the visit's stamp let `dust(0.02)` go after 14 to 293 s at 8 rented). Measured (`CylinderLevelSpec`): `dust(0.02)`
    and `dust(0.005)` at 8 rented for 300 s and at 16 for 120 s keep their cylinder, the impulses the stream to the bit;
    `dust(0.0001)` (one impulse in about 50 s) lets it go 5 s after its last sound (here its voice, block 1904), and
    the dust then waits for the next note; a source inside `oversampleBy(4)` keeps it too. A chain without a source
    pays a field read and deactivates as before, to the block. A noise under the silence floor after its chain
    sounds nothing to the scan and does not hold its cylinder (the review measured `whitenoise().mul(0.00001)` off
    after 4.97 s, `mul(0.0000101)` alive). `hasTail` stays false for a source.
  - **A noise times `level` runs that grace longer**: once the notes are gone the level falls with its release, the
    noise under the floor about 2.6 s after a sine at gain 0.5 (release 250 ms), and the cylinder goes 5 s after its
    last sound: measured 7.54 s after the last voice (2.57 s before the grace). Accepted by the maintainer
    (2026-11-29): a cylinder whose chain gates its source with `level` deactivates about 5 s later than it would
    without the grace.
  - **A swap** cuts a leaving chain that holds one at the fade's end (it answers `soundsOnSilence`, as an offset does):
    the fade ramps a chain's INPUT, which a source ignores, so the leaving noise sounds at full level through the 60 ms
    and then goes under the cut's raised cosine (`ChainSwap.CUT_SECONDS`, 0.15 s), over the arriving one. Two steady
    noises overlap: the loudest 10 ms read +2.96 dB over the steady noise, over +1 dB for 113 ms (`CylinderLevelSpec`,
    8 streams). The answer is static: a chain with `noise * level` answers it too, so a leaving chain that also holds a
    reverb or a delay has its tail cut at the fade's end.
  - **At a stop it fades out** (the maintainer, 2026-11-29: "noise fades out at stop"; it replaced the stop rule of
    the round before, which kept a noise under a master chain without a source for ever). The engine tells its chains
    (`KatalystContext.stopped`, set each block from its phase, on the cylinders' and the output's contexts, copied into
    a `parallel` branch, a region's body and a swap's leaving run); the source fades its output linearly to an exact 0
    over `SOURCE_STOP_FADE_SECONDS` (50 ms, at its own rate) and then writes exact zeros and draws nothing. Everything
    else ends by the rules it always had: a source is no endless tail (`sustainsItself` leaves it out), and a stopped
    cylinder waits no source grace. A resume (a stopped playback scheduled again) fades it in the same way. Measured
    through the dispatcher (`SourceStopSpec`, a note from 0 to 0.5 s, the stop at 1.0 s, each case against its twin
    without the noise): on a cylinder, at the output, and under `master(limiter())` the noise is exact 0 50 ms after
    the stop, the engine gone 28, 19 and 28 blocks after its twin's (the fade and the cylinder's visits); beside a
    reverb or a delay cylinder the other tail is its twin's to the bit and the engine goes with it; a note held at the
    stop keeps its own release, to the bit; under `master(reverb(0.5, 0.9))` the master rings the noise's own tail
    out (about 140 blocks more); `plus(white * 0.1).reverb(0.5, 8)` rings out from its input's end (-58 dB 1 s after
    the stop, gone after 5.8 s, no release), as does a level-gated noise into a reverb; a stop 21 s after the last note
    releases nothing. The fade is on the source: a noise loud enough to saturate a stage behind it holds its level
    until the last milliseconds and leaves that stage's DC pulse (the review measured through `drive(2).shape("tube")`:
    at a source level whose output stays under about -16 dBFS the fade follows its law within 1.5 points and the pulse
    is under -47 dBFS; at `white * 0.1` the output holds 0.93 of its level 37.5 ms into the fade and the pulse is
    -12.7 dBFS). A chain with a source that lands in a stopped engine (a swap parked behind a running one) starts
    silent: a source whose first block after its build or reset is a stopped one starts its fade at 0.
  - At the output a steady source sounds while the playback runs, notes or none.
- **`Kat.level(attack, release)` is the loudness of what ENTERS the path it is written in** (`KatalystKnobDsl.Level`,
  wire name `level`, `KatalystPathMeter`): the top chain's input, a `parallel` / `superimpose` / `plus` branch's input (the
  bus as it reaches the split, the stages before the split included), a region body's input (the converted bus). It is a knob
  like the modulators: read once per block, usable in any knob expression (`Kat.level().mul(50).max(1)`: note `max`
  caps, a knob's `min` is a floor), counted as modulated, so a stage glides it over one block. Every path build makes a
  meter; a path without a `level` is handed none and scans nothing.
  - **In `bands`** (the maintainer's rule, 2026-11-29): a band's SINGLE processor sits in the band's chain behind the
    split EQ, so a `level` written directly on it hears the UNSPLIT bus; a band with two processors makes each a path
    of its own, which hears the band; and a `level` inside a `superimpose` or `parallel` within the band hears the band
    (that path's entrance is the band). To hear the band with one processor, write it as
    `b.band(m => m.superimpose(x => Kat.whitenoise().mul(Kat.level())))` (`KatalystLevelSpec`: a 5 kHz sine at 0.8
    split at 1000 Hz, the low band's level reads 0.8 on its one processor, under 0.01 with two or inside the
    superimpose). A wrap that made every single processor a path of its own was measured and undone: it cost 8 percent
    of a `bands` chain in the browser (1 percent on the JVM), in eleven songs, for a case no song uses.
  - **What it does not hear, by the build**: a STEPLESS region (`oversampleBy(1, ...)`, or `oversampleAtLeast(4, ...)`
    inside an outer 4x region) is inlined into its outer path, so a `level` in it reads the OUTER path's input
    (`KatalystLevelSpec`: 0 with a silent input under an offset of 0.5 before it, where a 2x body reads the 0.5). A
    `duck` written in a branch is built by the outermost chain, so a `level` in its knobs is a follower of the
    outermost path. A chain HEADED by a region measures its base-rate mix alone in its top path: a voice handed over
    at 2x reads 0.000000 there, where a reader after the head region reads 0.417, as the same voice converting itself
    (`LevelHandOverSpec`).
  - **The detector** is the block peak of the path's input, both sides, the larger; a full-scale sine reads 1.
  - **The law** is the engine's one smoother, `timeConstantCoeff` (`utils/time_constant.kt`, the compressor's, the
    ducker's, the envelope de-click's): once per block `y += c * (peak - y)`, `c = 1 - exp(-blockFrames / (t * fs))`,
    `t` the attack (default 0.005 s, `LEVEL_ATTACK_SECONDS_DEFAULT`) while the peak is above `y`, else the release
    (0.25 s, `LEVEL_RELEASE_SECONDS_DEFAULT`). `t` is the time to cover 63 percent of a step; per block it is the
    value a per-sample one-pole reaches at the block's end for a block held at that peak, so it holds at any rate:
    measured 63 percent of a rise in 5.33 ms (48 kHz) and 5.80 ms (44.1 kHz), of a fall in 250.7 and 252.5 ms, one
    block's resolution. The block rate is fixed with the chain. The follower steps once per block, whatever resolves
    run, and each `level` has a follower of its own.
  - **The times are knobs.** A CONSTANT time not above 0 (0, -1, NaN) follows at once; `+Inf` never moves. A time
    written through a `Kat.param` follows the knob law: a non-finite value in that slot unsets the whole knob, so the
    stage takes its identity and the noise stands at FULL level (the review of the redesign measured the multiplier 1.0 from
    the first block with `rel = NaN` or `+Infinity` through `katp`, +9 dB over the level form) until a finite value is written; a finite
    one moved while playing is the formula from that block on.
  - **When it is read**: the chain measures its input at the top of `KatalystChain.process`, after the cylinder's rate
    buses are summed in (a voice handed over at 2x is heard as its converting twin, 0.417418 at block 100) and before
    its knobs tick and its stages run; a branch's or a body's input exists before that path runs, so there is NO block
    delay: block k's knob reads block k's input, and the stage reaches that value at the block's last frame (a
    one-block linear glide from the last value). The FIRST block of a chain's life snaps (the knob glide's first-value
    law): a note that wakes its cylinder gives the noise that block's factor from the block's first frame, up to 127
    frames (2.65 ms) before a mid-block onset; on a running cylinder the glide starts at the block's start.
  - **Inside a region** the follower steps at the cylinder's block rate and the meter reads the converted bus: the same
    loudness and times as outside, within 1 percent, for a steady tone (`KatalystLevelSpec`). A step or an impulse
    reads differently through the converter: a DC step at frame 77 reads (the review) 0.3593 at its block's end in a 2x body against
    0.2923 outside.
  - **NaN-guards, and what latches**: a NaN sample is passed over by the peak scan; a step that is not finite (an
    infinite bus) keeps the value it had; a finite step is flushed (`flushState`), so a long silence ends on an exact 0,
    not a subnormal. Neither NaN nor infinity latches. A huge FINITE sample is the Motor raw: it lifts the follower,
    which then falls with its release for `release * ln(sample)` before it is under 1 (the review measured one sample of
    100: the noise over 1.0 for 0.93 s; 1e30: 17 s); no clamp. The gate-like form is capped by its `max(1)`. Reset, retire, a cylinder's next
    life and a swap's arriving chain start the follower at 0, rising with its attack. Allocation-free
    (`KatalystNoiseAllocationSpec`).
  - **No feedback through it**: the level hears what ENTERS its path, so a noise added in that same path
    (`k.plus(white).mul(Kat.level())`) never reaches its own meter, at any gain (measured at noise gains 0.01 to 10: a
    second after the notes it reads 0.009, the notes' own release). A level in a BRANCH AFTER a steady noise hears that
    noise in the bus at the split and holds itself up at about the noise's peak (0.019, 0.109, 1.006 and 9.995 at gains
    0.01, 0.1, 1 and 10): write the level where it hears only what it should follow.
  - **Through a real engine** (`CylinderLevelSpec`, the reviewers' failing scenarios of round 3): under a solo
    elsewhere a noise times `Kat.level()` follows its notes' level, the follower over their peaks to 1e-9, with no
    stairs: a held note's level falls from 0.354 at 0.5 s to 0.161 at 1.5 s with the solo's ramp; a line of 8 notes a
    second dips by the release's own fall in each 62.5 ms gap (to about 0.8 of the level before it), nothing more. The
    gate-like form is `min(1, 50 y)` of the same follower, and a `level` on the output's chain follows the whole
    playback's bus.
- **Writing a noise that goes with the notes**: proportional, `k.superimpose(b => Kat.whitenoise().mul(Kat.level().mul(0.2)))`
  (about 17 dB under a held supersaw note); gate-like, full as soon as a note sounds and gone a while after the last,
  `Kat.level().mul(50).max(1)` as the factor; a shorter or longer tail, the release: `Kat.level(release = 0.5)`.
- **`superimpose(a, b)` is a shortcut, no node**: exactly `parallel(dry => dry, a, b)`, a `Parallel` stage whose first
  branch is empty, nothing on the wire; a plain sum with the dry at full level (a dry/wet mix is `blend`'s). It is
  sprudel's `superimpose` (the original plus what each transform makes of it), not sprudel's `layer` (the copies
  without the original): the maintainer's word, 2026-11-29. `plus` / `add` with a signal is `superimpose` with one
  path. The voice has the same `x.superimpose(...)` (its `parallel` with the signal first), on both doors; the three
  doors take their `transforms` at the same position (`DoorOrderParitySpec`).
- **One law, two hosts**: `NoiseCore` (`audio_be/.../ignitor/NoiseCore.kt`) holds the five laws, the voice's ignitors
  and the stage each hand it a block and a knob holder (no double crosses the call). The voice renders the bits it
  rendered before (`NoiseLawSpec`, oracles written in the test, green before and after the move).
- **Two streams**: left and right each a `Random` of their own, seeded `katalystSourceSeed(host, ordinal, side)`: the
  host is the cylinder's id (the output's is `KATALYST_MASTER_NOISE_HOST`, outside the ids), the ordinal the source's
  position in the chain (its own count, `KatalystNoiseOrdinals.takeSource`, apart from the knob noises'). Every build of
  a chain on one host plays the same noise; two cylinders never play the same hiss (the knob noises are seeded per
  position only; `CylinderLevelSpec` holds the production builders to it). That holds within one playback. Two playbacks
  with a source at the same cylinder id and position draw the same stream, and so do two playbacks' outputs (the
  playback's identity is not at hand where a chain is built without new plumbing through the cylinder shelf and the
  master; recorded, not built). A reset clears a core's state and does not reseed its stream (crackle reseeds its map
  from it).
- **Behind a saturating stage**: a curve holds its output near its knee while its input is above it, so a noise times a
  falling level through `drive(2).shape("tube")` keeps more of its loudness through the release than the level says,
  and then falls. The click rows of a noise times `level` at a note's onset and end, as written, gate-like and through
  `drive(2).shape("tube")` read `jump_x` 0.96 to 1.01; like every noise row they are no evidence for a step under the
  noise (`sens` under 3, and the hard-cut control reads under 1 too): what backs "no step" is the law, a factor that
  moves once per block and glides over it.
- **A colour moved between blocks steps** white's level in one sample (from 0 to -1, about -11 dB): the knobs of a source
  are read once per block with no glide, as on a voice.
- **Inside a region a source renders at the BASE rate** and is lifted by an `Oversampler` of its own over all the
  region's steps from the base rate, as a voice's source is (`LiftedSourceIgnitor`): its sound in seconds and Hz and its
  level after the region are those outside it (white, pink and dust within 0.1 dB at 4x, measured in
  `KatalystNoiseEffectSpec`; rendered at the region's rate white would lose 6 dB at 4x, dust more).
- **Knobs**: a number, a `Kat.param` or a Kat expression, read once per block, no glide (as on a voice); a non-finite
  value is the Ignitor slot's default (`KatalystNoiseWriter`). Beyond that only the law's own coercions bound them (the
  Motor stays raw): `color` to -1..1, `leak` and `tail` at least 0, `density` to 0..1, `chaos` to 0..2.

## When a cylinder may stop, and when a chain leaves

- **A cylinder deactivates only when** its silence grace has run (`silentBlocksBeforeTailCheck`, 10 visits; `Cylinders`
  visits one rented cylinder per block, so with N rented that is about 10 x N blocks), its
  chain reports no tail, AND no voice has checked in on it (`Cylinder.checkIn`, owner or not, tails included; one
  block of grace). A muted voice keeps its cylinder while it plays, so the fader glides and a phaser sweep continues;
  a culled voice has ended and keeps nothing.
  `tryDeactivate` clears the cylinder's mix buffer (a stale buffer once leaked into a room).
- **The tail question** is `KatalystChain.hasTail()`, answered by `TailCeiling` compares (`effects/TailCeiling.kt`),
  never by a scan (the effects have no scan left, KLANG-00290 item 20). The ceiling may only err towards holding longer.
  Every ceiling is held to `SILENCE_FLOOR`, except a reverb whose chain drains after a swap: that one answers against
  `Reverb.TAIL_FLOOR`, its comb level whose output is about -90 dBFS (two floors on purpose, maintainer 2026-10-17:
  the cell floor held a draining room about 20 dB past inaudible, and ordinary playback stays as it was).
  Its open edges (a lengthened tap, a feedback cut on a changing owner): KLANG-00246 (delay ceiling edges).
- **A chain swap is `ChainSwap`** (`audio_be/.../ChainSwap.kt`), at both positions: the leaving chain's INPUT
  ramps down over `Crossfade.XFADE_SECONDS` (0.06) while the arriving chain ramps up, then the leaving chain drains
  at full weight until it has no tail, capped at `ChainSwap.MAX_DRAIN_SECONDS` (20 s), after which `TailRelease`
  releases it; while it drains it measures its tails every `TAIL_MEASURE_SECONDS` (0.5 s), so a room's ceiling
  follows what the room holds. A request during a fade, drain or release is parked by the host, latest wins, and
  tells the swap (`requestWaiting`): a drain or a release is then CUT, the leaving output faded by a raised cosine
  over `ChainSwap.CUT_SECONDS` (0.15 s), and a request during the fade cuts where the fade ends; the request lands
  about 0.2 s after it was made (maintainer, 2026-10-17: KLANG-00318 (chain swap request during drain)). A leaving
  chain that sounds on silence (an offset, `pow` at 0 or below: `KatalystChain.soundsOnSilence`) is cut where the
  fade ends as if a request waited, since it has no ring-out to wait for (KLANG-00428, L7a-03; it held its constant
  for 20 s); a delay at feedback 1 or above still drains to the cap (decision (i)).
  Chains of different latency are placed so their weights meet at the output (`KatalystChain.latencyFrames`).
  Chains of different rates (KLANG-00214 step 3b) each bring the cylinder's rate buses to their own rate: the leaving
  chain gets a copy of every bus ramped by the same line, read between the frames (`Crossfade.rampDown(steps)`), and
  its buses are zeroed after each run (`ChainSwap.processLeaving`); the blend and the duck stay at 1x.
- **`TailRelease` is the one release law** (`audio_be/.../TailRelease.kt`): exponential from exactly 1, 60 dB per
  `RT60_SECONDS` (3 s), retired under `FLOOR_DB` (-90 dB), 4.5 s in all.
- **A stopped playback is never hard-cut** (`PlaybackEngine.isIdle` KDoc is the home): the stop gives every open
  timeline gate its note-off, so a held note goes into its own release, and drops the voices not yet started
  (`VoiceScheduler.cleanup`; KLANG-00427, maintainer 2026-11-11, which changed decision (j)); finite tails ring out in
  full; only when an endless tail is present (`KatalystChain.sustainsItself`: a delay at `|feedback| >= 1`, or an
  arithmetic stage that sounds on silence, an offset, since 2026-11-05) is the engine's whole output released, `MAX_TAIL_HOLD_SECONDS` (20 s) after the last note. A voice that at the stop still has more than the hold to live (a fixed realtime gate of minutes, a `release(1e6)`) counts as an endless tail: released 20 s after the stop if it still plays. A source on a chain (a noise,
  KLANG-00497) is none of these: it fades out over 50 ms at the stop and stays silent ("Sources on a chain").
- **Lookahead**: the Katalyst `compressor` and `limiter` take a build-time `lookahead`, at most
  `Compressor.MAX_LOOKAHEAD_SECONDS` (0.05), fixed per chain; the cylinder or playback runs late by it and nothing
  compensates, by the author's choice. The house limiter is not a Katalyst stage (`HouseStage`; `audio/MEMORY.md`, "House stage").
  An oversampling region delays the same way, by its round trip's group delay (3.07, 4.40, 5.06 frames at 2x, 4x, 8x;
  `Oversampler.groupDelaySamples`, the IIR half-band's low-frequency delay) plus its body's latency divided down, rounded
  once. Both are `KatalystLatentEffect`s, and the chain sums them
  (`KatalystChain.latencyFrames`). A `parallel` stage (2026-10-10, `KatalystParallelEffect`) matches its branches in phase, so the sum does not comb:
  each branch gets an unshaped round trip of every oversampler it lacks (a phase twin) and a ring for the lookahead it
  lacks; the stage reports the union of the oversamplers plus the longest lookahead as its latency.

## Writing a stage lifecycle: the state-machine template

The plan is `audio/ref/effect-state-machines.md`; the delay (`KatalystDelayEffect`) is the template, and the
reverb, the filter swap and the compressor copy it. What every copy must keep:

- **The tail question has THREE askers, and a new stage answers all three** (2026-10-09, the `distort` stage's review,
  two escapes): the cylinder's deactivation (it scans the mix AFTER the chain, so an insert's residue is seen without
  asking), the chain swap (`ChainSwap` drains the leaving chain at the end of its input ramp when `hasTail()` OR its
  last block reached `SILENCE_FLOOR`, a scan since KLANG-00293 (chain swap cuts ringing inserts); before, a ringing
  body, vowel, phaser or eq bell was retired in one sample), and the master (`MasterBus.isRinging`: an audible output
  holds the engine whatever the chain, a scan at `SILENCE_FLOOR` since KLANG-00415 (master stop click on insert-only
  chains) and KLANG-00290 (engine follow-ups) item 25; a SILENT
  output asks `hasTail()`, at once for a chain whose `declaresTail` is false, after 10 quiet blocks for one whose
  `declaresTail` is true). A compressor's lookahead ring answers `hasTail()` without joining `declaresTail`: it
  holds at most 50 ms, asked at once. A stage whose state can put audio into a
  silent input while its own output is silent (a delay line between echoes, a DC blocker's decay under the floor)
  answers `hasTail()` from that state in O(1) AND joins `KatalystChain.declaresTail`. An insert that only rings while
  audible (a body, an eq bell) is seen by all three scans.
- **A build-time option multiplies the behaviour rows** (the same review): a stage with a structural choice (the
  oversampling factor, a lookahead) runs every switching and gliding row at each value of it, not only at the default;
  the `distort` stage's amount glide clicked only with oversampling on, where no row ran.
- **A glide is linear in what it holds, so the output must lie between its endpoints' outputs** (2026-10-11, the
  arithmetic stages' review, a CRITICAL): a knob whose law has a pole or a jump (a divisor: `x / v` near `v = 0`, and
  the house's `div(0)` is silence) invents values the author never wrote when it glides linearly, up to a gain of
  about +300 dB on a flip from -1 to 1 at 48 kHz (a sample on the `safeDiv` floor). Glide the quantity the output IS
  linear or monotonic in (for a divisor its reciprocal, the level), and give each such knob a row that glides through
  and into the pole, bounds the output AND proves the move is a glide (a neighbour-step bound, a hand-computed ramp
  value): a bound alone is passed by a one-block step (round 2).
- **A config cache over several knobs gets a row per knob, one knob changed at a time** (2026-10-11, knob
  expressions step 2, a MAJOR): a stage that skips `configure` when its knobs equal the last applied ones must show
  that each knob alone reaches the instance; rows that move one knob or all of them together leave the other compares
  unbound (`KatalystCompressorEffectSpec`, "each of the five knobs alone"). A compare against another knob's stored
  slot fails safe (writes every block) and is caught by an "unchanged config writes nothing" row instead.
- **A knob made per-block reaches every setter behind it, so read each one for a "settings change only" contract**
  (2026-10-12, knob expressions step 5b, a MAJOR): the lookahead compressor's `attackSeconds` re-primed its box
  smoother on a length change, documented "not something to call per block"; a modulated attack then stepped the gain
  by up to 0.69 in one sample. Before a knob moves every block, list the setters it reaches and what each does on a
  change (a reprime, a reset, a rent, a coefficient rebuild); a side effect that was fine at a `katp` event is a click
  or a cost every block.
- **A gate that asks "is the stage wanted" answers a non-finite value too** (the same step, a MAJOR): a predicate that
  keeps a stage on for a moving knob (`KatalystKnob.isModulating`) must also require a finite value, or a NaN reaches
  a stage that its unmodulated twin keeps off (the duck's depth, the sends' wet).
- **A fix's rows go through the production builder and cover every entry state** (the same step, round 2, two
  MAJORs): rows that build the effect by hand with the fix's flag set leave the builder's wiring of that flag unbound
  (a mutant setting it `false` stayed green); and a fix for an edge "in both directions" gets a row per state the
  stage can return FROM (Off and Draining), not only the one the first row happened to reach. A stage with a swap
  counts the swap's states as entry states too: settled, fading to a pair, fading to DRY, a word parked, off (step 5c,
  a recurrence: a word arriving inside a fade to dry had no row).

- A private sealed `State` with one preallocated instance per state; `enter` is the only way in and the only place
  a state's own data is initialised. A datum belongs to a state only if it dies with that state (the tail ceiling
  survives Active to Draining to Active, so it lives on the effect).
- Every door into a terminal state establishes the SAME precondition (the duck's `endLife` settles its weight at
  0 through `KnobGlide.settleAt`, whatever the door). A handover carries glide state across (`KnobGlide.carryOver`).
- A stage that caches its config must not rebuild on a NaN (a NaN is never equal to itself, and a cache keyed on it
  rebuilds every block): it either compares and stores the SUBSTITUTED values, or stores the arriving values and
  compares them with `sameKnob`, which takes two NaN as equal (the delay, the reverb, the phaser and the compressor).
- The permanent guards per conversion: an identity spec that counts state objects by identity (not `equals`), and
  one behaviour row per non-obvious decision (e.g. "a delay that returns mid-drain keeps the ring AND the tail
  ceiling"). Stages with no state of their own (gain, phaser, duck) use `KnobGlide` alone; do not add state classes
  that copy it.

- **The phaser's breakpoint axis is settled** (Katalyst 5c-9): no axis dominates, so linear Hz with a continuous
  alpha stands; the next frequency knob need not re-open it (residue numbers in the `KatalystPhaserEffect` KDoc).

## Body and vowel

One class, two kinds since engine tidy-up step 12 (a): `KatalystResonatorEffect` with `ResonatorKind.BODY` or
`.VOWEL` (the kind supplies the unset wet and floor), one writer (`KatalystResonatorWriter`). A chain declares a body
stage and a vowel stage, two instances with their own slots and banks, so a vowel sung through a body runs both. The
DSP is `filters/ResonatorBank.kt` (the bands and the dry/wet blend in one mono bank); the gain rules live in
`LowPassHighPassFilters.bodyGain` / `vowelGain` (the vowel's operand order is load-bearing). `body.material` and
`vowel.vowel` carry an INDEX into `BodyMaterials.names` / `VowelBands.names` (audio_bridge): append only, never
reorder, the index is the wire encoding. `ResonatorTables` builds one table per index once and SHARES one instance
between indices whose rows are equal (`bass:a`, `bass:ei`, `bass:au`), so the stage's compare by reference keeps a
switch among aliases free. A change installs into the pooled pair the swap does not hold (two pairs, built at the
stage's first install), from zero state: no allocation per change, and a sounding bank never retunes. Only the table
is a bank's identity (knob expressions step 5c, Q8 (a)): a `wet` or `floor` change with the same table glides the
blend of the banks that sound in place (`ResonatorBank.glideBlend`: the pair `dryGain`, `wetGain`, linear in the
output, per sample over 50 ms, or one block when either knob holds a modulator), on the pair fading out too, so a
moving wet does not restart the resonance unless the mix lands at 0 (below); a call with another table carries its mix
through the swap as one word. A mix at or below 0 bypasses once the blend has landed there, and the landing block
zeroes the band state, so a return starts the bands from rest under a wet coefficient from 0. The stage is offered a `ResonatorConfig` by reference (a
double crossing a call boxes on V8). Guards: `CatalogueIndexSpec`,
`ResonatorTablesSpec`, `ResonatorBankSpec`, `KatalystResonatorEffectSpec`, `KatalystResonatorAllocationSpec`,
`KatalystModulatedStagesSpec` (the in-place blend, step 5c).
