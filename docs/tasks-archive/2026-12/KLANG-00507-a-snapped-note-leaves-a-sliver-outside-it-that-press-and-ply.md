# KLANG-00507: a snapped note leaves a sliver outside it that press and ply turn into an extra note

> **Status (2026-12-10): DONE.** kept on main after an unclean round 2 (the maintainer's word); regressions handed to KLANG-00508

## Why this exists

KLANG-00506 snaps every event a stretch maps back onto the musical grid (`CycleTime.snapToGrid`, slack f + 1). The
snap works on the whole and on the part separately. At a query edge that leaves a sliver:

- A step meant to start on a grid line L is mapped back to `L - x` (x a few ticks). Its whole snaps to `[L, ...)`.
- A whole-cycle query that ends at L cuts the part to `[L - x, L)`. Snapping that part would make it empty, so the
  non-empty span guard keeps it as it is.
- The part now lies outside its whole. A consumer on top that builds new events from parts (`press`, `pressBy`,
  `ply`, `euclid` over `rev(17)`, `linger`, `zoom`, `struct`) turns the sliver into an extra note, or loses the note.

Cases found in review round 2 (`X17` is a sequence of 17 steps; "due" is what the law says):

| Case | Found | Due |
|---|---|---|
| `X17.late(1/17).slow(17).pressBy(0.5)`, 36 cycles | 49 notes | 36 |
| the same with `.press()`, with `fast(1/17)`, `focus(0, 17)` or `bite(...)` in place of `slow(17)` | the same | |
| `X17.late(1/17).take(2).ply(2)` | 24 | 16 |
| `X17.late(1/17).take(2).pressBy(0)` | 12 | 8 |
| `X17.late(1/17).slow(17).rev(17).euclid(3, 8)` | wrong values | |
| `seq("0 1 2 3").early(1/T).zoom(0, 0.25)` | silent | |
| `seq("0 1 2 3").early(1/T).linger(0.25)` | silent | |
| `seq("0 1 2 3").early(1/T).slow(4).pressBy(0)` | 16 | 8 |
| `seq("0 1 2 3").late(1/T).slow(4).struct("1 1 1 1")` | 40 | 32 |
| `seq("0").tweak("x").slow(17).tweaks("x" to { it.ply(17).late(1/T) })`, 17 cycles | 10 parts outside their whole | 0 |

Over the reviewer's search, 182 combinations are right at HEAD and wrong after KLANG-00506. All of them use `press`,
`pressBy`, `ply`, or `euclid` over `rev(17)`. The reviewer's categories where this class shows (compositions right
against an exact reference with T = 2^10 * 3^4 * 5^2 * 7 * 11 * 13 * 17 * 19, whole-cycle queries):

| Category | All | HEAD right | Now right | Right at HEAD, wrong now |
|---|---|---|---|---|
| 5: 17, 19 or 34 steps shifted and stretched, a consumer on top | 1599 | 562 | 1366 | 70 |
| 6: cuts (`take`, `drop`, `zoom`, `linger`), a consumer on top | 2340 | 1828 | 2220 | 112 |
| 8: each tree at its own one-tick nudge | 60 | 49 | 47 | 4 |

A second limit from KLANG-00506 belongs here too: `struct` or `segment` over a stretched source can leave a hit
silent when its slot lies off the grid (16 of 306 hits for 17 steps under `slow(9)` with 17 slots, 22 of 598 for
23 steps under `slow(13)`); the same at HEAD, never a wrong value. Its cause is the same family: a part begins a
few ticks after the slot it was asked at.

The whole-cycle queries of the engine (KLANG-00450) hit this, so a song can play an extra note or lose one.

## The fix the reviewer suggested

- Snap an event as a unit, not part and whole each on their own.
- At a stretch site, drop a part that no longer lies inside its snapped whole.
- At a cut (`take`, `drop`, `zoom`, `linger`), never snap a whole across the cut's end.
- Keep the non-empty span guard only for a tiny whole (a point sample).
- In `TickRoundingOnsetSpec`: an invariant that every part lies inside its whole, over the whole battery, and rows
  with `press`, `pressBy` and `ply` on top of each stretching site.

## Design (2026-12-10)

One helper, one rule, the same at every snap site.

- **The helper.** `SprudelPatternEvent.withSpansOnGrid(part, whole, slack, query)` takes the event's spans as the site mapped
  them and returns the event on the grid, or null. Sites that map with `_withHapSpan` (`slow`, `fast`, `take`, `drop`,
  `zoom`) use `_withHapSpanOnGrid(slack) { ... }`, the same with the helper; the others call the helper where they
  built the copy. Each site stays one line.
- **The whole** snaps as before. A whole that would snap empty (a point sample of a continuous signal, a tiny event)
  stays as it is, with its part: the non-empty guard, now only for the whole.
- **The part** snaps its ends. The snap never moves one time past another, so a part inside its whole stays inside
  its snapped whole. If it is not empty, that is the part.
- **A part that collapses** (both ends snap onto one line L) is a piece of the event only a few ticks long: a
  sliver a query edge cut, or a point sample (`sampleAt` asks one tick, which a stretch by f makes f ticks long). It
  becomes what the query holds of the snapped whole, at most as long as it was. When the query holds none of it, it
  is a sliver and is dropped:
  - the start of a step that begins a few ticks before L, cut at the end of a query that ends on L: the next query
    brings it, with its onset;
  - the end of a step that ends a few ticks after L, cut at the start of a query that starts on L: the query before
    brought it.

  Why nothing is lost: the engine asks whole cycles (KLANG-00450), and their edges are grid lines. Snapped, the
  parts of consecutive queries tile the snapped whole exactly. A point sample at a note's own begin is kept (round 1
  found the first rule, "drop a collapsed part that touches its whole's begin", dropping it: `sampleAt` at an onset
  under a stretch came back empty).
- **The widened query** (review round 1). A query edge a few ticks from a line (not on it) can be crossed by the
  snap: a note the snapped grid puts just inside the query comes from source time just outside it. The site then asks
  its source for the query widened by `2 * ceil(slack) + 2` ticks at that edge (`widenedForSnap`) and clips what comes
  back to the query (`clippedTo`), in `_snapEventsInQuery` and in `PickSqueezePattern` and `TweaksPattern`. Edges on a
  line, or far from every line, stay as they are, so the engine's whole-cycle queries ask what they asked before,
  except below `rev(n)`, whose inner queries can be widened (review round 2). `zoom`
  keeps the widened query in its cycle: the window of the next cycle is not this one's.
- **Cuts** (`take`, `drop`, `zoom`, `linger` through `zoom`): a cut asks the source only for its window, so the cut's
  end is the inner query's end. A whole snapped across the cut's end has its part outside it, and the rule above
  drops that part; the note it would have been belongs to the step after the cut. One rule of their own, found by
  measuring: `zoom` maps each span from its own cycle (Strudel's `withCycle`), so a whole that begins a tick before
  the bar line was mapped from the cycle before, a whole cycle away from its part, and the note went silent
  (`seq("0 1 2 3").early(1/T).zoom(0, 0.25)`). `zoom` now maps the whole from the cycle its part lies in.
- **`zoom` strikes a note when its start lies in the window** (the maintainer, 2026-12-10: "zoom is buggy, let us fix
  it right away"). Mapping the whole from its part's cycle is a deliberate departure from the `withCycle` mapping
  Klang took over from Strudel, not only for the tick case: a long note that began before the window sounds on into
  it but is not struck again. The old mapping struck the tails of long notes as new notes and struck some notes
  twice. Under the new law one source note can have several wholes, one per cycle it reaches into
  (`seq("0 1").slow(4).zoom(0, 0.25)`: `[0, 8)` and `[-3, 5)`; the old mapping gave `[0, 8)` twice). The
  reviewer's counts (12 cycles, -4 to 8, whole-cycle queries), old and new: `seq("0 1 2 3").slow(3).zoom(0.25, 0.75)`
  12 and 8; `.zoom(0, 0.5)` 12 and 8, with `.press()` 4 and 8; `seq("0 1").slow(4).zoom(0, 0.25).press()` 0 and 6;
  `.zoom(0.25, 0.75).press()` 6 and 0. `linger` goes through `zoom` and follows it. No other sprudel spec pinned the
  old mapping.
- **`stretchBy`** keeps its own rule (it snaps only the stretched end) and is not part of this change.
- **The `struct`/`segment` silent hit** comes from a slot off the grid, where nothing snaps; this fix is not expected
  to touch it. Measured below, not promised.

## The build (2026-12-10)

- `SprudelPatternEvent.withSpansOnGrid` and `SprudelPattern._withHapSpanOnGrid` in `SprudelPattern.kt`, used at
  every snap site of KLANG-00506: `slow`, `fast`, `take`, `drop` (both ways), `zoom`, `bite`, `focus`, `_focusSpan`,
  `_bindSqueeze`, `_bindPoly`, `PickSqueezePattern`, `TweaksPattern` (snap, then clip to the outer part), `rev(n)`
  (`mapEventTimeByScale`) and `fastGap` (`mapEventTimeBySpan`); the two helpers now return the event or null.
  `stretchBy` is unchanged.
- `zoom` maps the whole from the cycle its part lies in.
- `TickRoundingOnsetSpec`, new:
  - the invariant "every part lies inside its whole", checked on every query of the battery's helpers;
  - `withSpansOnGrid` as a unit: snapped as a unit, both slivers dropped, a point sample kept or dropped on the
    whole's end line, a tiny whole kept, slack 0;
  - every stretching site and cut with nothing, `press()`, `pressBy(0.5)`, `pressBy(0)`, `ply(2)`, `euclid(3, 8)`
    and `struct("1 1 1 1")` on top, the law as the oracle;
  - the sites that need a nudge to make a sliver (`_squeezeJoin`, `_bindPoly`, tweaks, `rev(17)`, `fastGap`,
    `_bindSqueeze`, `PickSqueezePattern`), with a one-tick nudge;
  - every case of the table above as a row.
- Round 1: `_snapEventsInQuery`, `widenedForSnap` and `clippedTo` (the widened query); `TickRoundingOnsetSpec` adds a
  point sample at every onset's begin under every stretching site and cut, `gain` with a late, early and iter control
  under each snap site, the two x17 sampling cases, and the window law of `zoom` and `linger` (slow(3) and slow(4)
  sources, plain, `press()` and `ply(2)`, cycles -4 to 8); the part-inside-whole invariant also runs on the spec's
  direct queries.

### Measured (whole-cycle queries, unfiltered)

"Right" means the onsets (place to a millionth of a cycle, value) equal the oracle's. The oracle is the reference
tree: 54f4e7d90's code with T = 670442572800 = 2^10 * 3^4 * 5^2 * 7 * 11 * 13 * 17 * 19, swapped in within one lock
call. For a one-tick nudge it is the same tree without the nudge, because the snap should take a one-tick nudge away
and the reference has slivers of its own there. The categories are rebuilt from the descriptions above, so their
sizes differ from the reviewer's. The probe is in `tmp/k507/` (not committed).

| Category | All | Right at 54f4e7d90 | Right now | Right at 54f4e7d90, wrong now | Part outside its whole (54f4e7d90 / now) |
|---|---|---|---|---|---|
| T: the ticket's table (law as oracle) | 8 | 0 | 8 | 0 | 0 / 0 |
| 5: 17, 19, 34 steps shifted (4 ways) and stretched (8 ways), 9 consumers | 864 | 552 | 796 | 0 | 49 / 0 |
| 6: 8 sources, 12 cuts, 9 consumers | 864 | 705 | 862 | 0 | 28 / 0 |
| 8: 12 trees at a one-tick nudge, early, late or none | 36 | 22 | 36 | 0 | 4 / 0 |

- The ticket's cases: 49 notes become 36 (`pressBy(0.5)`, `press()`, through `slow`, `fast(1/17)`, `focus`, `bite`);
  `take(2).ply(2)` 16, `take(2).pressBy(0)` 8, `euclid` over `rev(17)` right; `zoom(0, 0.25)` and `linger(0.25)` of
  a step one tick early play again; `slow(4).pressBy(0)` 8, `struct` 32; the tweaks case has no part outside its
  whole.
- Still wrong now, and wrong at 54f4e7d90 too:
  - 66 in category 5. They are `ply(n).slow(n)` (n x n steps, where nested rounding goes past the snap's slack) and
    `struct` or `segment` over `slow(n).rev(n)` or `rev()` of a source one step off. There `rev` puts a step up to
    20 ticks off its bar line, past the slack.
  - 2 in category 6 (`zoom(0.25, 0.5)` of 17 steps one step late, under `euclid` and `struct`).
- `struct`/`segment` with slots off the grid: unchanged by the build of round 1, as expected (review round 2 found
  12 hits lost over `slow(17).rev(17)`, see Known regressions). 16 of 306 hits silent (17 steps, `slow(9)`),
  22 of 598 (23 steps, `slow(13)`), the same at 54f4e7d90.
- The 18 songs with a fixed Kronos: every onset identical to 54f4e7d90. KLANG-00506's battery and its edge rows:
  identical.
- The N = 52 CLI render (KLANG-00505's reproduction): 312 steps, 0 lost.
- Battery timing, 15 runs in one JVM, median of runs 2 to 13: 54f4e7d90 425 ms, now 342 ms. The two runs were
  separate, so the numbers are noisy; there is no sign of a cost.
- Mutation (one campaign, 17 mutants): each site kind put back to the separate snap of KLANG-00506 (the hap-span
  sites `slow`, `fast`, `take` and `drop` as one; then `zoom`, `bite`, `focus`, `_focusSpan`, `_bindSqueeze`,
  `_bindPoly`, `PickSqueezePattern`, tweaks, `rev(n)`, `fastGap`), `zoom`'s whole from its own cycle, the drop
  turned into a keep, the guard widened back, a point sample on the whole's end line kept, a point sample dropped,
  the tiny-whole guard off: all 17 killed (the two point-sample mutants by the `withSpansOnGrid` row's own check).
  An earlier campaign found that the sliver rows with 17 plain steps leave the nudge-only sites untouched, and that
  a clip to the snapped whole was dead code (the snap is monotone). That gave the nudge row, the unit row, and a
  simpler helper.

## Known regressions (shipped on the maintainer's word)

Review round 2 (reviewer-opus-max) was NOT CLEAN: 5 MAJOR, each right at 54f4e7d90 and wrong now, all at the seams
of the widened query, the clip and the collapse rule. The maintainer kept the change on main (2026-12-10); the cases
are handed to KLANG-00508, which tries to replace the three rules with an onset decided where a part is cut.
(`x17` is `seq("0 1 ... 16")`, one tick is `late(1.0 / 691891200)`.)

- **Collapse moves a piece to its whole's begin:** `seq("0 1 2 3").slow(4.0).zoom(0.25, 0.75).fast(0.5).late(7
  ticks)` strikes 17 notes over 34 cycles where 0 are due; `x17.late(1 tick).fastGap(1.0 / 17).fast(2.0)` 16 where 12.
- **The clip feeds `ply` a fragment:** `x17.slow(17.0).ply(2).late(1 tick)` 102 where 68 (every nudge from 1 to 38
  ticks; `_bindSqueeze` squeezes into the part, not the whole).
- **Reading early:** the widened begin moves a continuous control's read before a reset:
  `x17.late(1.0 / 17).slow(17.0).rev(17).gain(saw.slow(11.0))` reads 1.0 at cycle 11 where 0.0 is due. Natural, no
  nudge; 8 onsets in the reviewer's sweep.
- **struct over `slow(17).rev(17)`:** 13 slots give 430 hits where 442 (natural, no nudge); 17 slots 574 where 578.
- **A point-sample hole at exactly M ticks after a line:** `seq("0 1 2 3").late(3 ticks).slow(4)` cannot be sampled at
  any of its onsets (M = 2 * ceil(slack) + 2; under `slow(4)` 12 ticks).

Over the reviewer's sweep of 4284 compositions: 2902 right at 54f4e7d90, 3379 now, 16 newly wrong (6 of them follow
the decided zoom law). The songs are identical. Minor leftovers: zoom windows outside 0 to 1 are undefined (the same
at 54f4e7d90), `bite` and patterned `ply` follow zoom's law without saying so, five survived mutants.

## Acceptance

- Every case of the table meets the law.
- The invariant "every part lies inside its whole" holds over the battery.
- KLANG-00506's battery, songs and render stay as they are.

## History

- 2026-12-09: created from KLANG-00506 review round 2 (the maintainer: ship KLANG-00506, this class as a follow-up).
- 2026-12-10: IN PROGRESS. worker builds the fix (the maintainer's go)
- 2026-12-10: built: one helper snaps an event as a unit and drops a sliver at every snap site; `zoom` maps the
  whole from its part's cycle. Nothing right at 54f4e7d90 is wrong now; songs and battery identical.
- 2026-12-10: review round 1 (not clean) fixed. A collapsed part becomes what the query holds of the snapped whole
  (a point sample at a note's begin is kept), and a query edge a few ticks from a line is widened for the source and
  clipped back, so `sampleAt` finds every onset of a stretch or cut. The maintainer decided "zoom is buggy, let us fix
  it right away": `zoom` strikes a note when its start lies in the window, a deliberate departure from Strudel.
- 2026-12-10: review round 2 (reviewer-opus-max) NOT CLEAN, 5 MAJOR (Known regressions). The claim above "nothing
  right at 54f4e7d90 is wrong now" does not hold. The maintainer kept the change on main; the regressions go to
  KLANG-00508.
- 2026-12-10: DONE. kept on main after an unclean round 2 (the maintainer's word); regressions handed to KLANG-00508
