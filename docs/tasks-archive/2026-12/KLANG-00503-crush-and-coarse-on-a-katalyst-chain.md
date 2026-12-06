# KLANG-00503: crush and coarse on a Katalyst chain

> **Status (2026-12-06): DONE.** crush and coarse on a chain, e88a4bae1; two review rounds, the second clean; follow-up KLANG-00504

## Why this exists

The maintainer (2026-11-29): "just realized that we do not have .coarse() and .crush() on the Kat yet. Can we build
them?" The voice has `crush(bits)` and `coarse(factor)`; a cylinder's chain has neither. Part of KLANG-00459 (metal
band instruments); it follows KLANG-00467 (the filter words, `shape`, `drive` on a chain) and KLANG-00497 (noise
sources, `Kat.level`, `superimpose`).

## Decided by the maintainer (2026-11-30)

1. **The Ignitor's words and arguments**: `crush(bits)`, `coarse(factor)`, on both doors.
2. **They take part in an oversampled region** ("crush and coarse once had an oversampling knob. We took it out in
   anticipation of the oversampling regions. I think they should both oversample"; asked which reading: "option A is
   what I mean"). Written inside `oversampleBy` / `oversampleAtLeast` they run at the region's rate and keep their
   meaning: `crush(4)` is 4 bits, and what it creates above the base Nyquist is filtered by the region's down
   converter instead of folding; `coarse(4)` holds four BASE-rate sample periods, its edges made at the region's rate.
   Outside a region they run plain. No built-in oversampling of their own, no knob for it.

## What the voice does today (read 2026-11-30)

- `crush`: `CrushCore` (shared since phase 3 step 4), the bit depth read once per block; below 1 bit and at a NaN
  depth a bypass. Inside a voice's region it quantizes each sample at the region's rate.
- `coarse`: the hold is counted in samples in `CoarseIgnitor` (the law is not in a shared core yet); the voice's
  build multiplies the factor by the region's rate ratio (`IgnitorDslRuntime`, the `Coarse` arm:
  `hold * (1 shl cache.regionStages)`), "so it holds the same time". Factors in (0, 1] take every sample; at or below
  0 and non-finite a bypass that heals.

So the voice already behaves as decision 2 says. The chain does the same: one law, two hosts.

## The shape proposed (check it against the code before building; stop and report if it does not hold)

- Two new `KatalystStageDsl` stages with wire names of their own, `Crush(bits)` and `Coarse(factor)`; typed doors
  on `KatalystBuilder`, script doors, the Ignitor's parameter names and (if any) defaults.
- The knobs are chain knobs (a number, a `Kat.param`, a Kat expression), read as the voice reads them (once per
  block). Say what a moving knob does at a block edge and whether the chain's knob laws (`audio/ref/katalyst.md`)
  ask for more than the voice does; follow the laws.
- **One law, one home.** `crush` uses `CrushCore`. `coarse`'s law moves out of `CoarseIgnitor` into a core both
  hosts use, as `NoiseCore` was made in KLANG-00497; the voice must render the same bits as before (prove it with an
  oracle written in the test, green on the old code first, as `NoiseLawSpec` did).
- **Left and right**: each side through its own core; `coarse` takes its samples on ONE clock for both sides, so
  left and right are held at the same instants.
- **Inside a region**: the stage is built at the region's rate; `coarse`'s hold is the factor times the region's
  rate ratio, the voice's rule, from the same place if it can be shared. A chain inside a chain (a region in a
  `parallel` branch, a branch in a region) gets it right at any depth.
- **Off values and switching** follow the chain's own conventions (`audio/ref/off-values.md`, `katalyst.md` "How a
  stage switches"): what the stage does at the voice's bypass values (`bits` below 1, `factor` at or below 1), and
  whether it needs the switch state machine a `distort` has or is a plain always-on stage like `shape`. Decide by
  the laws and say why.
- No tail (`hasTail` false unless the law holds energy), no latency, no allocation and no exception in `process`.

## The work

Engine and both doors, strict code: the stages, the wire and its round trip, every exhaustive `when`, the backend
effects, the shared `coarse` core, specs with oracles written in the tests (each law against the voice's for the
same input, left and right, inside `oversampleBy(4)` against the meaning stated above with numbers, the knob paths,
the bypass values, reset), a mutation campaign, the DSP probes for a new stage (stage, click on a chain swap, the
aliasing meter with and without a region: the point of decision 2, cost, the JS allocation probe), the docs
(`audio/ref/katalyst.md`, `off-values.md`, `audio/MEMORY.md`, `klangscript-libs/CLAUDE.md`). Skill files are
proposed in the report, not edited.

## Acceptance

`crush` and `coarse` work on a chain from KlangScript and Kotlin with equal results; the voice's two render the
same bits as before; inside a region both keep their meaning and the aliasing meter shows what the region buys; the
listed test tasks are green and read with test-digest; the mutation table; a review loop with a clean round, code and
audio.

## History

- 2026-11-30: created; the maintainer's two decisions.
- 2026-11-30: review round 1 (`reviewer-fable-medium`): code CLEAN (3 MINOR), audio NOT CLEAN (2 MAJOR). Measured:
  the voice is unchanged (852 hashes of 213 cases against HEAD), the chain equals the voice per side, the region
  table and the aliasing numbers reproduce. Found: `coarse` returning from its bypass value replayed the sample it
  held before the pause (a step 10 to 40 times its steady step at factors that do not divide the block: 3, 5, 6, 7.3,
  12); the voice's bits inside a region were bound by no row for a factor in (0, 1]. The maintainer decided:
  - **`coarse` starts fresh on a chain**: a bypass block resets the chain stage's hold clock, so its return takes
    the live signal at once. The voice is not touched; the chain departs from the voice only there.
  - **`crush` stays raw at its identity crossing**: the setting takes effect at once, as on the voice; the numbers
    go into the docs (on a bus at -40 dBFS the level jumps +22, +34, +40 dB into 4, 2, 1 bits).
- 2026-12-06: DONE. crush and coarse on a chain, e88a4bae1; two review rounds, the second clean; follow-up KLANG-00504
