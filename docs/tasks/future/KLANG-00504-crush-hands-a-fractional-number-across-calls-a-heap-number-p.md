# KLANG-00504: crush hands a fractional number across calls a heap number per block on V8

> **Status (2026-11-30): NOT SCHEDULED.** found in KLANG-00503 review round 2

## Why this exists

`CrushCore.halfLevels(bits)` returns a double and `CrushCore.quantize(..., halfLevels)` takes it, once per side per
block. With a depth that is not a whole number (3.5, or any modulated depth) that is a non-integral double across a
call, which V8 stores as a heap number (16 B) whenever it leaves the callee out of the caller
(`audio/ref/performance.md`). Both hosts have this shape: `KatalystCrushEffect.process` (KLANG-00503) and the voice's
`CrushIgnitor` (older).

Measured (KLANG-00503, JS cost probe in allocation mode, node 22.12): the chain crush with a modulated depth read
16 B per block in two processes of one bundle, and 0.0 to 0.1 in six processes of the next bundle (pinned and
unpinned). `crush(3.5)` and every voice row read 0.0 throughout. So the cost comes and goes with V8's inlining; it is
measured once and not explained. One heap number per block lies inside the engine's accepted band.

## The work

- Find out whether the hand-off is the site: `--trace-turbo-inlining` on `KatalystCrushEffect.process`, or the
  sampling heap profiler, in a bundle that shows the 16 B.
- The remedy, the shape `CoarseCore` has: `halfLevels` as Kotlin `inline`, and `quantize` reading the half levels
  from a holder the host owns (seeded `* 1.0` inside the loop function).
- It touches the voice's hot path: the voice's bits must stay equal, and both JS rows (chain and voice, a modulated
  depth) are read pinned and unpinned against a placebo. The fix counts only where it reads 0 and the placebo 16.

## Acceptance

- The site is named by a measurement, or the ticket is closed as not reproducible.
- With a fix: the voice renders the same bits; the probe rows read 0.0 in a bundle where the placebo reads 16 B.

## History

- 2026-11-30: created.
