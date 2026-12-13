# KLANG-00508: Decide isOnset where a part is cut and carry it through time maps

> **Status (2026-12-13): NOT SCHEDULED.** parked, not merged; kept on branch exp/onset-flag for future reference

## Why this exists

An event has a whole (the note) and a part (the piece of it a query sees). Sprudel decides whether a piece is the
note's start by comparing the two: `isOnset = whole.begin.ticks == part.begin.ticks` (`SprudelPatternEvent.kt`, a
computed property; one reader, the playback filter in `SprudelPattern.kt`).

Tidal and Strudel compute time with exact fractions, so that equality survives any chain of maps. Sprudel uses
integer ticks (no boxed types in the timing core, a stone rule), and every map rounds the whole and the part on
their own. Two numbers that were equal end a tick apart, and a note doubles, vanishes, or a sliver turns into a note.
KLANG-00505, KLANG-00506 and KLANG-00507 each patched that one fact: the grid snap, then the widened query, the clip
and the collapse rule of KLANG-00507. Review round 2 of KLANG-00507 found five MAJOR regressions, all at the seams of
those three mechanisms (below).

The idea (maintainer and coordinator, 2026-12-10): make the onset a fact, not a comparison.

- `isOnset` becomes a constructor field, set where a piece is created: at a leaf, or at the operation that cuts or
  clips a part. That operation decides in its own time frame, before any rounding.
- A time map (`slow`, `fast`, `late`, `rev`, `zoom` and the rest) carries the flag unchanged; a data class `copy`
  does that for free. Its spans may still round by a tick; a start can no longer become a non-start or back.
- An operation that cuts a piece sets the flag to false when the cut removes the start.

Hoped for: the snap shrinks to a matter of where a note lands, not whether it plays, and the widened query and
collapse rule go away. Not measured yet.

## Parked (2026-12-13)

Not merged, on the maintainer's word: "The change set is massive and we do not know which new problems it
produces", it is not the full solution either, and it would be hard to get rid of later. Kept for future reference
on the branch `exp/onset-flag` (commit 0a27f078a, the state after review round 9 and the swing reach revert: tests
green on jvm and js, songs identical to main). Main changes nothing in any song by leaving it out: every case it
fixes was found by the probe, none by a song.

Two cheaper ideas were measured against it, each with the same onset probe, the 20 behaviour tests of
TickRoundingOnsetSpec ported to main's API, the songs and the test suites:

| | main | doubles inside CycleTime | T times 17 | KLANG-00508 |
|---|---|---|---|---|
| Behaviour tests failing (of 20) | 13 | 13 | 13 | 0 |
| Old main tests broken | 0 | 4 (real) | 5 (pin the old T only) | 0 |
| Probe composition (of 4284) | 3381 | 3389 | 3218 | 3788 |
| Probe rows without nudges matching the exact ref (of 2856) | 2437 | 2515 | 2579 | 2562 |
| Split queries off (halves / thirds / shift) | 1434 / 2481 / 1941 | 1551 / 2496 / 1943 | 1346 / 2311 / 1886 | 792 / 1308 / 2062 |
| Slot law rows wrong (of 1836) | 926 | 658 | 910 | 396 |

- **Doubles inside CycleTime** (branch `exp/tick-doubles`): the stored value a raw double, `ticks` read rounded,
  `isSameTick` for the 18 comparisons (a value class cannot override equals without an experimental compiler flag).
  It brings back three classes main had fixed (a squeezed note doubled, slivers, wrong point samples). Dropped. A
  trap found on the way: after a field rename, Kotlin/JS incremental compilation kept stale output that read the old
  field (NaN, browser tests hung); a full rebuild fixes it.
- **A finer T alone** (branch `exp/finer-t`): T times 17 is a clean refinement (1/17 exact, nudges as the exact ref,
  no song change, 106 hours of headroom at 2 cycles per second); T times 323 adds nothing and makes shift splits
  worse. Neither touches what the behaviour tests check.

What most review findings were is structural, not rounding: where a piece is cut, a piece shrinking to nothing, swing
or stretchBy mapping a piece and its note differently. A full solution probably means exact time again (as Tidal and
Strudel do with fractions), its own ticket, and only worth it if real music starts to suffer. Until then a case a
song runs into is fixed on its own, small and measured with the probe and the behaviour tests.

## Decide before implementing

- **The trap.** `copy(part = clipped)` keeps `isOnset = true`. Every place that cuts a part must set the flag
  itself. A miss is silent, so the shadow step below is required, not optional.
- **Places with unclear meaning.** If the survey finds an operation where "is this piece the note's start" has no
  clear answer (joins that build new wholes, `stretchBy`, `struct` taking structure from one side), stop and bring
  it to the maintainer before code changes.
- **What stays of KLANG-00506's snap** is decided by measurement in step 4, not up front.
- **`_bindSqueeze` squeezes into the part**, while `_squeezeJoin` and Strudel squeeze into the whole. KLANG-00507
  round 2 showed this is where clipped parts turn into extra `ply` notes. Whether to change it is a question for
  this ticket, with a song check.

## The work

0. **Setup.** A git worktree on branch `exp/onset-flag` from main, in a sibling folder
   (`/opt/dev/peekandpoke/klang-exp-onset/`). The main checkout is untouched. Builds through the build lock as
   always. Dropping the experiment is removing the worktree and the branch. One worker, no commits by the worker.
1. **Survey, read only.** List every place in sprudel that builds or copies an event (about 58 places in 34 files at
   2026-12-10) and sort each into: creates a note (leaf), only moves time (flag passes through), or cuts a part
   (must decide the flag). **Stop point:** the list goes to the maintainer before step 2.
2. **Shadow step.** Add the field; set it at the leaves and at every cutting place; keep the old comparison beside
   it. Run the whole sprudel suite with the reference T = 670442572800 (rounding almost nil) and assert flag and
   comparison agree on every event. Each disagreement is a missed cutting place.
3. **Switch.** Playback reads the flag at the normal T. Remove KLANG-00507's widened query, clip and collapse rule
   (kept on main after its unclean round 2, the maintainer's word of 2026-12-10).
4. **Shrink the snap.** Measure how much of KLANG-00506's grid snap is still needed, and keep only that.
5. **Judge.** Against the laws below. Then the review loop at the strict level (rungs 2, 3, 3): this is sprudel's
   timing core.

## Test coverage to start from

- `TickRoundingOnsetSpec` (29 rows with KLANG-00507) and `CycleTimeSpec`.
- The 18 built-in songs over 64 cycles with a fixed tempo: onsets identical to main.
- The composition sweep of KLANG-00507 round 2: 17 sites times 252 combinations, whole-cycle queries, against
  54f4e7d90's code with T = 670442572800: 2902 of 4284 right at 54f4e7d90; 3379 on main since KLANG-00507, 16 newly wrong.
- The control sweep: 44 control sources under 23 stretches and cuts (gain on four steps a cycle), judged by the law.
- KLANG-00507 round 2's MAJOR cases, each right at 54f4e7d90 and wrong on main since KLANG-00507 (`x17` is `seq("0 1 ... 16")`, one tick is
  `late(1.0 / 691891200)`):
  - `seq("0 1 2 3").slow(4.0).zoom(0.25, 0.75).fast(0.5).late(7 ticks)` over cycles 0 to 33: 0 onsets due.
  - `x17.late(1 tick).fastGap(1.0 / 17).fast(2.0)` over cycles 0 to 3: 12 onsets due.
  - `x17.slow(17.0).ply(2).late(1 tick)` over cycles 0 to 33: 68 onsets due.
  - `x17.late(1.0 / 17).slow(17.0).rev(17).gain(saw.slow(11.0))`: gain 0.0 at cycle 11.
  - `x17.slow(17.0).rev(17).struct("1 1 1 1 1 1 1 1 1 1 1 1 1")` over cycles 0 to 33: 442 hits due.
  - `seq("0 1 2 3").late(3 ticks).slow(4)`: each of the 8 onsets point-sampled at its own begin finds its note
    (value c % 4 at cycle c).
  - `seq("0 1 2 3").gain(seq("1 2 3 4").late(0.25).slow(4.0))` over 16 cycles: no note without gain (KLANG-00507
    round 1).
- The window law for `zoom` and `linger` decided in KLANG-00507 (a note is struck when its start lies in the window).

## Acceptance

- Every row and sweep above is at least as right as main, with nothing right at main or at 54f4e7d90 wrong now.
- The 18 songs give identical onsets.
- Cost flat against main on the composition sweep. Not met: the maintainer accepted the cost after review round 7
  (decision 12; the reviewer's sweep +8%, 465 ms against 429 warm; the 18 songs +6%, 376 against 356).
- Less machinery than KLANG-00507's change (the stone rule "complexity is the enemy").
- If not reached: the worktree and branch are dropped, the findings go into this ticket, and KLANG-00507's known
  regressions are fixed on their own (its reviewer's sketch: look ahead only, one keep test).

## Decisions (the maintainer, in order)

1. 2026-12-10: MAJOR 1 of review round 1 fixed with the floor in `slow` and the slot sweep (below).
2. 2026-12-11: review round 2 fixed with the reviewer's sketch S1 to S4, including the change to KLANG-00506's snap
   (S4: only the whole's edges snap, a query cut is clamped, nothing is dropped).
   - S1: a cut keeps the onset only when it keeps the part's begin (`withPartCut`).
   - S2: a zero-length piece belongs to the window that holds its begin.
   - S3: a stretch asks outward (floor the begin, ceil the end).
   - S4: the snap as above.
   - Beside them: `euclid` shares struct's slot code (MAJOR 3); a slot drops only the sliver of a note crossing its
     edge (MINOR 1); `keptByQuery` after a stretch; the sequence rule for a strike rounded onto a query's begin.
3. 2026-12-11: a control sampled in the last f + 1 ticks of a snapped note reads the next note: a known limit, no
   backward look in `sampleAt` and no widened query.
4. 2026-12-11: try the safe clip (cut what a stretch returns to its own query, with `withPartCut`). Tried, not
   landed: it moved the failures to `ply`, the squeeze joins, `pickRestart` (back to main's 104 where ref gives 138)
   and `inhabit` (204, main 170, ref 136), and failed four spec rows.
5. 2026-12-11: squeeze into the whole, as Strudel does (`_bindSqueeze`, `PickSqueezePattern`, `pickRestart`). Tried,
   not landed: with the clip it fixed `pickRestart`, but it changes Noch seltsamere Dinge's bass line
   (`note(bass_pat).slow(16).ply("<2 4 8 16>")` over 64-cycle notes: 36 onsets lost). What `ply`, `press` and
   `inhabit` squeeze into is KLANG-00510.
6. 2026-12-11: ship the round 3 state: per-cycle `ply` kept, no clip, no whole-squeeze.
7. 2026-12-11, after review round 3 (3 MAJOR, 4 MINOR, 3 NIT): first the single rule, tried as v1: a compression never
   rounds a non-empty piece that holds its note's begin to nothing, it keeps one tick inside the query that asked
   (replacing the sequence's head rule), plus a `rev` and `revv` fix for an empty tail. Then, on the maintainer's
   question "would it make sense to fully exclude zero-length events?", v2: the same rule, and every other empty
   piece is dropped, so `clipTo`, `hasOverlap` and `cycleRegionIntersects` go back to main and the `rev` fix, the
   empty branches of `_appLeft` and the slots are not needed. Both strike the same notes in every probe row; v2 has
   fewer rules (commonMain net +44 against main, v1 +64, round 3 +30). The maintainer chose v2.
8. 2026-12-11: the two tick-exact spec rows (`p.early(1/8)` and a window starting 1/8 into the cycle) now check the
   law: the same notes in the same order, each start within one tick. Where a query splits exactly at a head, its
   start may land one tick earlier than a whole-cycle query puts it. `ply` counts move to the exact reference's:
   `ply` squeezes two strikes into the kept tick, as the reference does, though by the law a one-tick head is one
   note: `p.ply(2)` 612 (main 544), `q` 612 (578), `z5` 408 (374), `z6` 1836 (1632), `p3` 884 (816). The extra
   strikes are a known limit (below, and KLANG-00510), not a fix.
9. 2026-12-11, after review round 4 (6 MAJOR, 4 MINOR, 2 NIT), the maintainer's fix set:
   - a snap that moves a note's begin makes the piece holding it a start only if it was one or begins at or before
     its query's begin (`withSpansOnGrid` takes the query's begin again): an inner cut is never a second strike;
   - `fastGap` keeps what its query owns through `keptByQuery` (no empty piece gets through);
   - a swing of 1 or more drops the half it compresses to nothing; `stretchBy` under 1 keeps one tick of a piece
     that was not empty;
   - every scaling map asks outward, compressions too (ten forks between the stretch and the compression query
     removed); `zoom` and `linger` are the exceptions, they map their query per cycle (asking outward there breaks
     62 law cases);
   - the dead `CycleTimeSpan.snapToGrid` (and its 4 tests) and TempoModifier's epsilon guard are deleted.
10. 2026-12-11, after review round 5 (2 MAJOR, 7 MINOR, 3 NIT), the maintainer's fix set: tweaks keeps what the
    outer part owns through `keptByQuery`; `press` over `swing` or `stretchBy` (KLANG-00511), `focus` under `press`
    and `ply` over a kept head tick (KLANG-00510) are known limits, no code change; `_withQueryTime` lost its
    unreachable one-tick clause; the two equivalent clauses are marked defensive.
11. 2026-12-11, after review round 6 (3 MAJOR, 5 MINOR, 2 NIT, and phase 2's items): fix `press` and `zoom`, list
    `rev` over `rev(17)` as a known limit. `_squeezeJoin` decides a squeezed note's onset within its own query,
    keyed then by whole and value (the first piece that holds its begin strikes it, if the begin lies in the query;
    decision 12 changed the key); `zoom` (and `linger`
    through it) keeps a window that is not empty at least one tick wide.
12. 2026-12-11, after review round 7 (1 MAJOR, 4 MINOR, 7 NIT): fix B, and accept the cost. The squeeze keys a
    note by its whole and its whole voice data (not its value, which is null for `note`, `n` and `s`), and strikes
    every note the first outer piece that holds the note's begin hands back; the same note handed back by another
    outer piece does not strike. The cost against main (the reviewer's sweep +8%, the 18 songs +6%) is accepted.
13. 2026-12-11, after review round 8 (2 MAJOR, 4 MINOR, 2 NIT): fix the slot reach and `euclid`'s whole, list
    `euclid` over `swing` (KLANG-00511). A slot lets every piece within a grid line of its edge reach onto it, unless
    a kept piece ends where it begins (or begins where it ends); a `euclid` hit's whole is its whole step, a fix
    against main too.
14. 2026-12-11, after review round 9 (2 MAJOR, 1 MINOR, 4 NIT): fix `swing` (the reviewer's pw4), list the
    compression under an off-grid shift (KLANG-00513) and the slot's reach across its query's begin, then a short
    confirmation review; the maintainer inspects before anything goes to main. The swing reach was tried: a positive
    swing asked its source half a subdivision times the swing (and a tick) before its query. It closed the swing
    losses and the KLANG-00511 press and nudged `euclid` rows (Resolved after review round 9), and was reverted on
    the maintainer's word on 2026-12-12, after the confirmation review found 2 MAJORs it caused: a patterned swing
    amount struck notes swung across the cycle line twice (`u16 = seq("<[0 .. 15] [16 .. 31]>")`,
    `u16.swingBy("<0.1 0.5>", 2)` 272 with 16 doubles, main 256 with none; the same with `swing("<4 2>")` and
    `firstOf(2, x => x.swing(2))`), and the early ask handed a slot or a press a piece of a note already ended
    (`note("c d e").late(0.2).swing(4).segment(4)` struck c again at 0.5; `s("hh*8").late(1 tick).swing(4).euclid(3,
    8)` 85, main, base and ref 51). `swing` asks exactly its query again; everything else of round 9 stays.

## Known limits (2026-12-11)

Measured against main (8442c9d1f) and the exact reference (54f4e7d90 with T = 670442572800); "1 tick" is
`1.0 / 691891200` of a cycle, `x4` is `seq("0 1 2 3")`, `x19` is `seq("0 1 ... 18")`,
`p = seq(x4.early(1 tick), x4)`, `p3 = seq(x4.early(1 tick), x4, x4)`,
`z6 = seq(seq("0 1 2 3").early(3 ticks), seq("4 5 6 7")).fast(3)`, cycles 0 to 33 with whole-cycle queries unless
said.

- **Composition rows newly wrong against main and ref** (main and ref agree, this change differs), in full:
  - `ply(2)` over a squeeze (`sqz`) or `rev(17)` of x19 after `late(1/17)`, `late(2/17)` or `early(1/17)`: 6 rows.
    Squeeze: 110 strikes, main and ref 140. `rev(17)`: 1328, main and ref 1360. The strikes at the cycle starts are
    lost: the outward query hands back a piece a few ticks before the query, and `keptByQuery` takes its onset.
    The real scope is the compression limit below (KLANG-00513).
  - A compression under an off-grid shift (review round 9, MAJOR 1; below): `s("hh*8").fast(17).late(1/17)`,
    `s("bd*2, hh*3, ~ sd")` and `note("[c,e]*2 g")` the same, `seq("0 1 2 3").linger(1/17).late(1/17)`,
    `note("[c,e,g] [d,f] a").linger(1/17).late(1/17)`, `s("hh*8").fast(17).off(1/17, x => x.add(0))`,
    `sine.range(0, 8).struct("1 1 1").fast(17).late(1/17)`, and 51 of the reviewer's 288 nested rows.
  - A slot's reach across its query's begin (review round 9, MINOR 1; below): 3 rows.
  - `x19.slow(17).rev(17).jux(rev)`: 92, main and ref 76 (the `rev(n)` path).
  - `seq("0 .. 33").late(1.0 / 17).zoom(0.0, 2.0 / 17).off(0.25, id)`: 238, main and ref 272 (step 1 at every cycle
    start lost).
  - `seq("0 .. 18").slow(17).late(1.0 / 17).rev(17).ply(2)`: 176, main, base and ref 208 (the same after
    `late(2/17)` and `early(1/17)`); `x19.early(1.0 / 17).rev(17).ply(3)`, 17 cycles: 1004, main 1020;
    `.ply("<2 3>")`: 750, main 782 (review round 6, MINOR 1).
  - The slot reach (review round 8) leaves one: `note("[c,e,g] [d,f] a").late(1 tick)` under
    `seq("0").slow(17).pickRestart` (or `pickReset`), then `struct("1 1 1")`, 17 cycles: 100, main and ref 102 (main
    and ref are not right there either).
  - `euclid` over `swing` (review round 8, MAJOR 2; numbers below): `s("hh*8").swing(4).euclid(3, 8)` and
    `euclid(5, 8)`, `x4.early(1/16).swing(4).euclid(3, 8)` and the same after `early(1/17)`.
  - `swing` across a query edge (KLANG-00511; numbers below): 10 rows.
  - Against base and ref only (main agrees with this change): `x19.late(1/17)` and `late(2/17)` under
    `linger(2/17)`, then `press` or `pressBy(0.5)`: 850, base and ref 578 (`late(1/17)`; `late(2/17)`: base 850). The
    squeeze strikes a pressed note of a tail piece whose start lies in the window's previous round (review round 6).
  - Changed on purpose, not counted above: `euclid` under the squeezes reads the note at its step's start (22 rows,
    the slot law); the squeeze rows where main and ref strike a note twice (5 rows); and
    `seq("0 ~ 1 ~").euclid(3, 5)` gives 2 hits over cycles 0 and 1, as `struct("1(3,5)")` does, where main and ref
    give 4. The slots `struct` and `segment` read their step's start the same way:
    `seq("0 ~ 2 3 ~ 5 6 7 8 ~ 10 11 12 13 14 15 16").early(1 tick).inside(17, rev).struct("1 1 1")`, 17 cycles: 51
    (main, base and ref 34). `euclid` now strikes every voice at a hit, as `struct` does (right by the law, audible
    against main; no song moves): `note("[c,e,g] [d,f] a").euclid(3, 8)` 102 over 17 cycles (main, base and ref
    51); `s("bd, hh hh hh, ~ sd").euclid(3, 8)` 119 over 17 cycles (51).
- **A note whose start a stretch's snap puts on a cycle line can be lost** (S4 keeps a piece empty on the line out of
  its query; the query after the line strikes the note only if it holds a piece of it). As now / main and ref:
  `p.slow(2)` 119 / 136, `p.linger(0.5)` 204 / 272, `p.zoom(0, 0.5)` 102 / 136, `z6.slow(2)` 391 / 408,
  `z6.linger(0.5)` 748 / 816, `z6.zoom(0, 0.5)` 374 / 408 (linger and zoom by the window law), and
  `x4.early(1 tick).fastGap(2).slow(2)` 51 / 68 (the next note's head keeps the tick before fastGap's half, the rest
  of that note lies in the gap). Half-cycle queries lose more: `p.zoom(0, 0.5)` 68 / 136, `p.slow(2)` 102 / 136,
  `z6.slow(2)` 374 / 408, `p3.zoom(0, 0.5)` 170 / 204, `p3.slow(2)` 187 / 204, and
  `seq("0 .. 33").late(1 tick).zoom(0, 2.0 / 17).jux(rev)` 204 / 238; `z6.zoom(0, 0.5)` loses as much in halves as
  in whole cycles (374 / 408). Third-cycle queries: `z6.slow(2)` 357 / 408, `z6.linger(0.5)` 714 / 816,
  `z6.zoom(0, 0.5)` 340 / 408, `p3.slow(2)` 170 / 204, `p3.linger(0.5)` 340 / 408, `p3.zoom(0, 0.5)` 136 / 204.
  The `zoom` and `linger` rows have another mechanism (review round 8, MINOR 2): the whole-cycle query after the
  line holds all of the note (part = whole) and hands it back with `isOnset` false, the carried rest of a cut whose
  head, the tick before the line, no window of `zoom`'s per-cycle map asks; `zoom` has no snap-like rule that
  strikes it at its query's begin. More rows, as now / main / ref: `p.zoom(0, 0.5).slow(4)`, 34 cycles: 0 / 34 / 34;
  `.slow(2)` 34 / 68 / 68; `p.zoom(0, 0.5)` in quarter queries 0 / 136 / 136 (base 136);
  `seq("0 1").slow(3).late(1 tick).swing(4).pressBy(0.75).slow(2)` 0 / 12 / 12;
  `seq("[0,8] 1 2 3").late(1 tick).swing(4).pressBy(0.75)` in quarters 0 / 136 / 306. Tried and not kept: `zoom`
  strikes a whole piece that begins at its query's begin. It gives main's numbers in all the `zoom` rows above
  (the composition, the split sweep and the 18 songs unchanged against the round 8 fixes), but the spec's
  `p3.linger(0.5)` row (34 cycles, the law 408) goes red. Limited to queries that begin on a cycle line, `linger`
  strikes twice there: 476; and it finds fewer of the zoom rows (`p.zoom(0, 0.5)` 136 and `p.linger(0.5)` 272 as
  main, but halves 102, `.slow(4)` 9, `.slow(2)` 51, quarters 34).
- **A start may land one tick earlier where a query splits exactly at a head** (decision 8); no note is lost or added.
- **A stretch's snap can reach farther than its outward ask** (review round 6, MAJOR 2).
  `seq("0 .. 16").slow(17).early(1 tick)`: 18 strikes over 34 cycles, main, base and ref 34 (16 lost; `early(3
  ticks)` 22); `fast(1/17)` the same. The source's note begins at the nearest tick, the query asks to the ceiling of
  the mapped end, which can stop just at it; the snap then puts the note onto the line, which the next query asks a
  tick after. Asking a tick wider on both sides finds them, but moves 139 lines of the 18 songs and fails 6 spec
  tests: not landed.
- **Nudge sweep** (5 sources, 7 stretch sites, 1, 3 and 18 ticks early and late, before and after the site, 420
  rows): 291 notes lost in 38 rows, main 262 in 34, ref 222 in 30. By notes lost, worse than main in 5 rows and
  better in none: `x17.slow(17)` nudged 1 and 3 ticks early after the site (5 and 4 lost over the sweep's cycles,
  main 0; 16 and 12 over 34 cycles, see above), and the squeeze
  over 3 cycles nudged 18 ticks early after the site (x17 8 lost, main 0; `seq("0 1")` 7, main 3; `seq("0 1 2 3")`
  8, main 0). In 4 of these 5 main strikes one extra note that this change does not. 63 rows have an extra strike
  (main 67, ref 42).
- **Split queries** (onsets of whole-cycle queries against halves, thirds, and windows shifted one tick, 4284 rows):
  inconsistent rows 792, 1308, 2062 (round 8); main 1434, 2481, 1941; ref 1350, 2498, 2280. Halves and thirds are
  better; windows shifted one tick are worse.
- **The snapped-end sampling limit** (decision 3): the snap can move a note's end up to f + 1 ticks later; a control
  sampled in those ticks reads the next note.
- **`ply` over a kept head tick strikes twice** (review round 5, MINOR 2; `_bindSqueeze` squeezes into the part,
  KLANG-00510). `seq("0 1 2").early(1 tick).fast(3).ply(2)`, 8 cycles: 160 (main and base 144, ref 160, the law
  144); with `fast(7)` 352 (main and base 336). 80 `ply(2)` rows of the reviewer's sweep, all with 1 or 2 tick
  nudges. The kept tick strikes under `pickRestart` and `pickReset` too (review round 6, MINOR 3):
  `seq("0 0").pickRestart(listOf(seq(x4.early(1 tick), x4).mask("1 0 1 1")))`, 34 cycles: 204 (main and base 136);
  `pickReset`, 17 cycles: 102 (main and base 68). Not only 1 or 2 tick nudges (review round 9, NIT 2), 17 cycles:
  `seq("0 1 2 3").early(3 ticks).ply("<2 3>")` 238 (main 221); `seq("0 1").late(1/17).ply(2).slow(17)` 38 (main 36).
- **`rev` over `rev(17)` strikes extra notes** (review round 6, MAJOR 3; the maintainer: a known limit).
  `seq("0 1").slow(3).rev(17).rev()`: 36 over 34 cycles (main, base and ref 23); 20 over 17 cycles (12), 8 of them
  outside their query; `.jux(rev)` over 17 cycles 31 (23). `rev(17)`'s outward ask returns a piece with part
  [1 - 6 ticks, 2) and whole [0.5, 2), kept on a 6-tick overlap and never cut, and the outer `rev` decides it again.
  A cut in `rev` broke 26 rows. 2 of the reviewer's 20160 rows. It can lose strikes too (review round 7, MINOR 1):
  `seq("0@2 1 2@3 3 4 5 6 7 8 9 10 11 12 13").slow(17).rev(17).mask("1 0 1 1")`, 17 cycles: 13 (main, base and ref
  14); the same with `late(1/17)` or `early(2/17)` before `slow`.
- **A squeeze over cut pieces in split queries** (review round 6): `_squeezeJoin` decides each pressed note within
  its own query, so a note that begins in one query but is handed back only by a piece in another query is lost:
  `seq("0 1 2").bite(4, "0 2 1 3").press()` in halves 102 (main 136), `seq("0 1 2").late("0 0.25").press()` 68 (main
  102). Where the outer pieces reach past the query it strikes once where main strikes twice: the `bite` row in
  thirds 136 (main 170), `seq("0 1").slow(3).linger(0.25).press()` in thirds 34 (main 68). It fails the other way
  too: `seq("<0 1> [2 3] 4").swing(4).pressBy(0.75)` in halves over 17 cycles 51 (main, base and ref 68, 17 of
  those outside their query; the law 68). Whole-cycle queries are right in all of them.
- **Two identical notes from differently cut outer pieces strike once** (review round 7, fix B): the squeeze keys a
  note by its whole and its voice data, and only the first outer piece that hands it back strikes it. Identical
  notes of one outer piece (`s("bd, bd")`) strike each.
- **`euclid` over `swing` loses hits inside a swung note** (review round 8, MAJOR 2; KLANG-00511). `euclid` asks
  per hit like `struct`, and `swing` moves a piece's begin. As now / main / base / ref (the law in brackets):
  `s("hh*8").swing(4).euclid(3, 8)`, 16 cycles: 32 / 48 / 48 / 48 (48); `euclid(5, 8)` 48 / 80 / 80 / 80 (80);
  `struct("1(3,8)")` over the same source 32 on all four (older than this change); `x4.early(1/16).swing(4)
  .euclid(3, 8)` 0 / 48 / 48 / 48 (48); with `early(1/17)` over 17 cycles 0 / 51 / 51 / 51 (51);
  `x4.early(1/16).swing(4).struct("1(3,8)")` 0 on all four. Round 9's swing reach closed the nudged rows (48, 51 and
  48) and was reverted (decision 14).
- **`swing` loses a note it moves across a query edge that cut it** (review round 9, MAJOR 2; KLANG-00511). `swing`
  asks its source over exactly its query. 17 cycles, now / main (main = base = ref = the law):
  `s("hh*8").swing(2).late(1/16)` 119 / 136 (the same with `late(1/17)`; halves 102 / 136);
  `.off(1/16, x => x.gain(0.5))` 255 / 272; `s("hh*8").swing(4).slow(1.5)` and `.fast(2/3)` 85 / 91; `.slow(3)` and
  `.focus(0, 3)` 40 / 45; `.slow(17)` 5 / 8; `s("bd*2, hh*3, ~ sd").swing(4).slow(17)` 5 / 6; `swingBy(1/3, 4)` as
  `swing(4)`. The swing reach (decision 14) fixed them all and was reverted.
- **`press` and `pressBy` over `swing` with a nudge** (KLANG-00511, open), 34 cycles: `seq("0 1").slow(3.0).late(1
  tick).swing(4).pressBy(0.75)` 11 (main 23, base 11, ref 23); `seq("0 1 2 3 4 5 6").late(1 tick).swing(4)
  .pressBy(0.75)` 204 (main and base 204, ref 238); `seq("[0,8] 1 2 3").late(1 tick).swing(4).pressBy(0.75)` 136
  (ref 170). The swing reach gave 23, 238 and 170 and was reverted.
- **A compression under an off-grid shift loses the start it rounds onto its query's begin** (review round 9, MAJOR
  1; KLANG-00513; the real scope of the "outward query hands back a piece a few ticks before" row above). The
  source's `keptByQuery` clears the onset of a note a few ticks before the inner ask; the nearest map-back (`divBy`
  in `fast` and `linger`) rounds it exactly onto the outer query's begin; the query before drops it. Only steps
  that do not divide T (17, 19, 23, ...). 17 cycles, now / main (main = the law): `s("hh*8").fast(17).late(1/17)`
  2295 / 2312; `s("bd*2, hh*3, ~ sd").fast(17).late(1/17)` 1700 / 1734; `note("[c,e]*2 g").fast(17).late(1/17)`
  1411 / 1445; `seq("0 1 2 3").linger(1/17).late(1/17)` 272 / 289; `note("[c,e,g] [d,f] a").linger(1/17)
  .late(1/17)` 816 / 867; `s("hh*8").fast(17).off(1/17, x => x.add(0))` 4607 / 4624; 51 of the reviewer's 288
  nested rows. It also strikes twice: `sine.range(0, 8).struct("1 1 1").fast(17).late(1/17)` 884 / 867. Three fixes
  were tried (the reviewer's). The most promising direction: the compression asks the preimage of its rounding. It
  fixes all 51 rows but breaks the spec row `x17.late(1 tick).fastGap(1/17).fast(2)` (20 against 12) and the sine
  mask in halves (170 against 289).
- **A slot judges the pieces its query cut, and its reach-back crosses the query's begin** (review round 9, MINOR
  1). 17 cycles, now / main, base and ref: `seq("0 1").late(1/17).struct("1 1 1").early(1 tick)` 34 / 51;
  `struct("1 1 1 1 1")` 68 / 85; `struct("x ~ x x")` 34 / 51. The fix direction: decide on the whole slot, then cut
  (a narrow version tried by the reviewer moved downbeats).
- **Tweaks hands back every inner note of the cycle to each query piece** (older than this change; KLANG-00512).
  Plain `tw(2, x4)` over 16 cycles: 32 whole, 64 halves, 96 thirds, 128 quarters on now, main, base and ref alike;
  `tw(1, x4)` 64 whole and 128 halves. Whole-cycle queries are right.
- **`sampleAt` in a rest**: it asks a window one grid line wide (1/6720 cycle), so in a rest a sample up to one grid
  line before the next event returns that event, where a one-tick window returned null.
- **Continuous values read at other times** (review round 3, MINOR 1): the outward query asks a source a tick wider,
  so seeded random values under `slow(17)` move against main, and in the 18 songs (64 cycles) two continuous values
  move by under 1e-9 relative: Kokon's bpf freq (`perlin(1400, 1800).slow(17.sqrt())`, 126 onsets, up to 4.4e-10)
  and Sound of the Sea's pan (`berlin.range(0.2, 0.8).slow(34)`, 241 onsets, up to 7.6e-10), as the reviewer
  measured. Onsets, durations, sounds and notes are identical in every song.
- **`zoom` over a nudged off-grid source strikes three notes where the law gives two** (review round 1, MINOR 7,
  since KLANG-00507, the same on main). `seq("0 .. 16").late(1.0 / 17).early(1 tick).zoom(0.0, 2.0 / 17)`: 102
  onsets, where 54f4e7d90, both references and the window law give 68. Step 16 (its start a tick before the window,
  snapped onto the window's line), step 0, and a 14-tick sliver of step 1 at the window's end. No small change found.

## Resolved after review round 9 (2026-12-11)

- MAJOR 2 (`swing` lost a note it moves across a query edge that cut it), the reviewer's pw4 (decision 14).
  REVERTED on 2026-12-12 after the confirmation review (decision 14): the rows below are what the reach gave; they
  are known limits again (KLANG-00511), and the spec test that pinned them is removed. 17
  cycles, now (was) / main: `s("hh*8").swing(2).late(1/16)` 136 (119) / 136, with `late(1/17)` 136, in halves 136
  (102); `.off(1/16, x => x.gain(0.5))` 272 (255) / 272; `s("hh*8").swing(4)` under `slow(1.5)` and `fast(2/3)` 91
  (85), `slow(3)` and `focus(0, 3)` 45 (40), `slow(17)` 8 (5); `s("bd*2, hh*3, ~ sd").swing(4).slow(17)` 6 (5);
  `swingBy(1/3, 4).slow(3)` 45. A negative swing is unchanged (`swing(-0.5).late(1/16)` 136 as main). The
  KLANG-00511 rows, 34 cycles: `seq("0 1").slow(3.0).late(1 tick).swing(4).pressBy(0.75)` 23 (main and ref 23);
  `seq("0 1 2 3 4 5 6").late(1 tick).swing(4).pressBy(0.75)` 238 (main and base 204, ref 238);
  `seq("[0,8] 1 2 3").late(1 tick).swing(4).pressBy(0.75)` 170 (ref 170); round 5's `swing` and `swingBy` press
  rows stay 48 and 56. Still open there: `euclid(3, 8)` and `euclid(5, 8)` over `s("hh*8").swing(4)` (32 and 48,
  main 48 and 80) and the squeeze split row `seq("<0 1> [2 3] 4").swing(4).pressBy(0.75)` in halves (51, main 68).
  In the spec: `late(1/16)` 136, `off` 272, `slow(3)` 45, and two direct rows in third-cycle queries
  (`s("hh*8").swing(2)` 136, `seq("0 1 2 3 4 5 6").swingBy(0.75, 3)` 119).
- MAJOR 1 and MINOR 1: Known limits above (KLANG-00513 for MAJOR 1); `event-model.md` names the compression as a
  third place where no query strikes.
- NIT 1: `MEMORY.md` names `queryFrom`. NIT 2: the `ply` limit's rows. NIT 3: `piecesInSlot` cuts with
  `copy(part = ...)`; its KDoc says `slotPieces` decides the flag again. NIT 4: `scaleTimeRange` with named
  arguments.
- Measures: jvm sprudel 3599 and common 163 tests, js sprudel 3063 and common 166, 0 failed
  (`TickRoundingOnsetSpec` 50 tests). The probe identical to round 8 (composition 3788 of 4284, splits 792, 1308,
  2062); the 18 songs (48400 lines) identical to main; probe 12.4 s. Mutation: 3 of 4 killed (no reach; a piece
  wholly before the query kept; no `keptByQuery`, the last two once the third-cycle rows came in). The tick in the
  reach survives in the spec and in 23 more rows: the shift and the reach are the same `CycleTime`, so a second-half
  note the reach just finds lands exactly on the query's begin either way; the tick is the reviewer's margin.
- After the revert (2026-12-12): jvm sprudel 3598 and common 163 tests, js sprudel 3062 and common 166, 0 failed
  (`TickRoundingOnsetSpec` 49 tests, round 8's counts). The probe byte-identical to round 8's; the 18 songs (48400
  lines) identical to main. The swing, KLANG-00511 press and nudged `euclid` rows back at their round 8 numbers
  (Known limits).

## Resolved after review round 8 (2026-12-11)

- MAJOR 1 (a stacked voice a few ticks into a slot was not struck when another voice began on the slot's edge):
  `piecesInSlot` lets each piece within a grid line of an edge reach onto it, unless a kept piece ends where it
  begins (or begins where it ends). Over whole cycles, as now / main / ref: `stack(seq("0 1"), seq("2 3").late(1
  tick)).struct("1 1")`, 8 cycles: 32 (was 16) / 32 / 32, `.segment(2)` the same;
  `n("0 2 4 7").off(1/8, add(12)).zoom(0, 2/17).struct("1 1 1 1")`, 17 cycles: 136 (was 119) / 136 / 136;
  `stack(x4, x4.add(7)).off(1/8, add(12)).zoom(0, 2/17).segment(4)` 272 (was 238) / 272;
  `stack(x17, seq("20 21")).slow(17).rev(17).struct("1 1 1")` 102 (was 94) / 102, `.segment(4)` 136 (was 128) /
  136; `stack(x17.early(1/17), seq("20 21")).struct(` 17 ones `)` 578, main 476, ref 578. The row it leaves is in
  the "in full" list. The spec pins the first two rows and a note shorter than a grid line at a slot's end.
- The `euclid` whole (reviewer's MINOR 4, older than this change, a fix against main too): a hit's whole is its
  whole step, its part the step within the query. Over 24 cycles, as now / main / ref (the law): `seq("0 1")
  .euclid(2, 2).slow(3)` 16 / 32 / 32 (16); `note("[c,e,g] [d,f] a").euclid(5, 8).slow(3)` 88 / 56 / 56 (88);
  `.struct("1(5,8)").slow(3)` on that source 88 / 112 / 112 (88); `stack(seq("0 1"), seq("2 3")).euclid(2, 2)
  .slow(3)` 32 / 32 / 32 (32). All four in the spec. The split sweep's shifted windows: 2062 inconsistent (round 7
  2223; main 1941).
- MAJOR 2, MINOR 1: Known limits above (`euclid` over `swing`; the "in full" list; "Changed on purpose").
  MINOR 2: the lost-note limit's `zoom` and `linger` mechanism corrected, its rows added, the `zoom` try recorded
  there. MINOR 3: `note("c").late("0 0 0 0").press()` 8, `n("0 1").late("0 0 0 0 0 0 0 0").press()` 16,
  `s("bd").late("0 0").pressBy(0.25)` 8 over 8 cycles (main 16, 32, 16) in the spec. NIT 1: the `withSpansDecided`
  KDoc and `event-model.md` no longer list the snap. NIT 2: the spec now pins `s("[bd,hh]").press()` 16 and
  `stack(note("c e"), note("g a")).press()` 32.
- Measures: jvm sprudel 3598 and common 163 tests, js sprudel 3062 and common 166, 0 failed
  (`TickRoundingOnsetSpec` 49 tests; after the last row `TickRoundingOnsetSpec` on jvm and `:sprudel:jsBrowserTest`
  again, 0 failed). Composition 3788 of 4284 and every probe table as round 7 but the shifted split; the 18 songs
  (48400 lines) identical to main; probe 12.0 s. Mutation: 6 of 6 killed (only the first and last piece reach; no
  own-voice guard back; no own-voice guard on, killed once the short-note row came in; the hit's whole the hit; the
  first-outer-piece rule always true).

## Resolved after review round 7 (2026-12-11)

- MAJOR 1 (`press` and `pressBy` played one note of every chord, stack or layer), fix B (decision 12): the squeeze
  keys a note by its whole and its voice data, and strikes every note the first outer piece holding the note's
  begin hands back. 8 whole cycles: `note("[c,e,g]").press()` 24 (was 8); `s("bd, bd").press()` 16 (halves and
  thirds not measured). The rows `s("[bd,hh]").press()`, `stack(note("c e"), note("g a")).press()`,
  `s("bd hh").jux(rev).press()`, `seq("[0,0]").press()` and `n("[0,2] 1 2").bite(4, "0 2 1 3").press()` (34 cycles,
  204) are main's again by construction; the spec pins all but the `jux` and `[0,0]` rows (the first two since
  round 8). A new row,
  `stack(note("c"), note("e").late("0 0 0 0.25")).press()`, 8 cycles: 24, pins the voice data in the key. Residual:
  Known limits above.
- MINOR 1, MINOR 4, NIT 7: Known limits above. MINOR 2: Acceptance and decision 12. MINOR 3:
  `strikes(seq("[0,1]").press(), 8, k = 2) shouldBe 16` guards the query's end.
- NIT 1: `withTickKeptIfCompressed` replaces the five written-out `if (slack <= 0.0)` sites. NIT 2: the cycles of the
  `euclid(3, 5)` row named. NIT 3: "no piece of it keeps a tick". NIT 4: `struct` and `segment` under "Changed on
  purpose", with the row. NIT 5: the split numbers. NIT 6: imports in order. The "per note" wording now names the key
  (`SprudelPatternEvent`, `_squeezeJoin`'s KDoc, `event-model.md`, `MEMORY.md`, decision 11).
- Measures: jvm sprudel 3597 and common 163 tests, js sprudel 3061 and common 166, 0 failed (before the key row;
  after it `TickRoundingOnsetSpec` on jvm, 48 tests, 0 failed). The probe identical to round 6 (composition 3788 of
  4284, splits 792, 1308, 2223); the 18 songs (48400 lines) identical to main; probe 12.4 s. Mutation: 4 of 4
  killed (the key on the value alone, one strike per key, no upper bound; the first try of the value-only key did not
  compile and its retry survived until the key row came in).

## Resolved after review round 6 (2026-12-11)

- MAJOR 1 (`press` lost the only strike of a note pressed out of a cut piece): `_squeezeJoin` decides each squeezed
  note's onset within its own query. Over 34 cycles: `seq("0 1").slow(3).linger(0.25).press()` 34 (was 0),
  `seq("0 1 2").bite(4, "0 2 1 3").press()` 136 (was 102), `seq("0 1 2").late("0 0.25").press()` 102 (was 68), as
  main, base and ref. It also fixes the `press` rows round 5 listed (KLANG-00511 stays open, see the known limits):
  the `swing` row, cycles 1 to
  6, 48 (was 42; main, base and ref 48, halves 48); the `swingBy` row 56 (was 48); the `stretchBy` row 32 (was 24);
  and `focus` under `press` 272 (was 264). Round 5's ticket gave main and base 42, 48 and 24 there: wrong, they give
  48, 56 and 32. Split queries: see the squeeze limit above.
- MAJOR 2 (`zoom` lost a one-tick head before a cycle line): `zoom`'s per-cycle query map keeps a window that is
  not empty at least one tick wide. `seq("0 1 2 3").zoom(0, 2.0 / 17).early(1 tick)`, 34 cycles: 34 (was 0; main and
  ref 34, base 0); `seq("<0 1> [2 3] 4")` and the others 17 over 17 cycles. The `slow(17)` case has another cause
  and stays a known limit, with corrected numbers (above).
- MAJOR 3, MINOR 1, MINOR 3: Known limits above. MINOR 2: `seq("0").slow(17).late(1 tick).ply(2)` gives 136, as ref;
  the limit is removed. MINOR 4: `event-model.md` says "mostly" and names both places where no query strikes.
  MINOR 5: the euclid row's slots pinned to 0, 3 and 6 of each cycle's eighths. NIT 1 to NIT 4: imports in
  IntelliJ's order, `piecesInSlot` cuts with `withPartCut`, the `isOnset` KDoc names the clearing and the squeeze,
  `mapEventTimeBySpan` with named arguments. MINOR 6: "stretched" dropped below.
- `take` in halves (85, round 5): equals main and base; ref gives 68, because it never strikes a note whose start lies
  4.25 ticks before the take window. 85 is right by the law; the row is not a check against ref. `tw(3)`: 22, main
  38, base 22, ref 21, one off ref at the window edge, where the snap moves a head from 3 ticks before cycle 0 onto
  the line.
- Measures: jvm 3597 sprudel and 163 common tests, 0 failed; js 3061 and 166, 0 failed; TickRoundingOnsetSpec 48
  tests. The 18 songs (48400 lines) identical to main. Composition 3788 of 4284 right (round 5 3792: the 4
  `linger` `press` rows above); split queries 792, 1308, 2223 inconsistent (round 5 1182, 1645, 2576); nudge and slot
  law unchanged. commonMain against main +458 -409, net +49 (round 5 net +9).
- Mutation (5 mutants): the squeeze without the decision, without the query bound, without the once-per-note rule,
  keeping the inner flag; `zoom` without the one-tick window. All killed for the expected reason.

## Resolved after review round 5 (2026-12-11)

- MAJOR 1 (a stretched tweak lost a head its snap clamped empty): `TweaksPattern` passes what it maps through
  `keptByQuery` for the outer part. `tw(f, inner) = seq("0").tweak("x").slow(f).tweaks(mapOf("x" to { _ -> inner }))`
  with `inner = x4.early(1 tick).late("0 0 0 0")`, 16 cycles: `tw(2)` 32 (was 16), `tw(3)` 22 (was 6). In half-cycle
  queries 64 and 44: tweaks strikes its inner notes once per query piece (KLANG-00512); plain `tw(2, x4)`
  gives 32 and 64 too, unchanged by this fix.
- MAJOR 2, MINOR 1, MINOR 2, MINOR B: Known limits above; decision 8 no longer calls `ply`'s extra strikes right.
- MINOR 3: rows for `seq("0 1 2").shuffle(4)` (24 over 8 cycles), `keptByQuery`'s empty start on a query's begin
  (`x4.early(1 tick).late("0 0 0 0").fastGap(0.5)` in halves, 32), `take` (`x17.early(1 tick).take(4)` in halves, 85
  over 17 cycles) and `drop` from the front (`x19.early(1 tick).drop(3)` in halves, 272). `take` and `drop` keep the
  outward ask: rounding to the nearest tick there fails both rows (the mutants below).
- MINOR 4: `_withQueryTime` lost its unreachable clause; only pure shifts use it. MINOR 5: `plain` pinned (32
  strikes, 1 2 3 0 0 1 2 3 a cycle at its eighths 1 2 3 4 4 5 6 7, within a tick). MINOR A: the KDocs of
  `withSpansOnGrid` and `isOnset` state the query-begin rule. NIT 1, NIT 2: imports and named arguments. NIT A: a
  sequence's step is the third exception to the outward ask (nearest tick, exact for whole cycles). The two
  equivalent clauses carry a "defensive: dead while the invariant holds" note.
- Measures: jvm 3596 sprudel and 163 common tests, 0 failed; js 3060 and 166, 0 failed; TickRoundingOnsetSpec 47
  tests. The probe and the composition, slot, nudge and split sweeps identical to round 4; the 18 songs (48400
  lines) identical to main. commonMain against main +415 -406 (round 4 +405 -396).
- Mutation (6 mutants for the new rows): tweaks without `keptByQuery`, shuffle's cut as `copy`, `keptByQuery`'s
  `>=` as `>`, `take` and `drop` front asking to the nearest tick, all killed for the expected reason (`drop`'s after
  its row moved to `x19.drop(3)`: `x17.drop(10)` in halves did not tell the two apart).

## Resolved after review round 4 (2026-12-11)

- MAJOR 1 (the snap struck an inner cut): `x4.early(1 tick).late("0 0 0 0").slow(2)` 32 (was 48),
  `x4.late(1 tick).late("0 0 0 0").rev(2)` 64 (was 112), over 16 cycles.
- MAJOR 2 (`fastGap` let empty pieces through): `x4.late(1 tick).late("0 0 0 0").fastGap(0.5).rev()` 32; split
  queries 1182, 1645, 2576 (were 1204, 1679, 2601); `fastGap(2)` in third queries strikes each note once (`x4` 136,
  `p` and `q` 272, `z5` 170; main and ref strike one note twice: 170, 340 or 306).
- MAJOR 3: `seq("0 1 2 3 4 5 6 7").swingBy(1.0, 4)` and `swingBy(-1.0, 4)` 64 over 16 cycles.
- MAJOR 4: with `p` as above, `p.stretchBy(0.25).fast(2)` 256 and `seq(p.stretchBy(0.25), x4)` 192 over 16 cycles.
- MAJOR 5: the ten forks gone; every composition, slot, control, nudge and song number the same as before.
- MAJOR 6: `CycleTimeSpan.snapToGrid`, its 4 tests and the epsilon guard deleted.
- MINOR 1 to 4, NIT 1 and 2: `zoom` and `linger` named as the exceptions (KDoc, `event-model.md`, MEMORY.md); a row
  for `x4.earlyInCycle(0.125)` (48 over 16 cycles); the ticket numbers above; `shouldBe emptyList()` for the euclid
  row; the KDoc moved to `Onset`; MEMORY.md reflowed.
- Measures: jvm 3595 tests, 0 failed; js 3059, 0 failed; TickRoundingOnsetSpec 46 tests. Composition 3792 of 4284
  right (main 3381); slot law 396 wrong, none newly; nudge as above; the 18 songs (48400 lines) identical to main;
  the probe 11.4 s. commonMain against main +405 -396 (round 3's state +407 -362).
- NIT 3 (phase 2): the rev test is renamed for what it guards ("a stretched note a tick late strikes once under rev
  and revv, ..."), and it has a row on a path without a bind, the MAJOR 2 `fastGap` row (32).
- Mutation campaign (13 mutants, verdicts checked against the failing test's name): the snap's start rule (3
  mutants), `fastGap`'s `keptByQuery` and its region's begin, swing's guard (2), `stretchBy`'s tick, the
  `earlyInCycle` cut, `keptByQuery` keeping an empty piece that is no start: 11 killed for the expected reason. Two
  equivalent: the tick for a piece whose source part was already empty, in `withOnsetTickKept` and in `stretchBy`.
  With `stretchBy` keeping a tick, no producer hands on an empty part again: queried directly over 4 cycles,
  `seq("0@0 1")`, `seq("0").compress(0.5, 0.5)`, `sine.segment(4)` and `steady(1)` give 4, 0, 16 and 4 events and
  no empty part; the rows `seq("0@0 1")` 8 and `compress(0.5, 0.5)` 0 pin the silence.

## Resolved after review round 3 (2026-12-11)

- MAJOR 1 (a sequence head rounded empty and lost under an op that splits the query): `p.late("0 0")`,
  `p.slow("1 1")`, `p.fast("1 1")` and `p.iter(2, 4, 8)` strike 272 (main and ref 272), `p.fast("1 2")` 408,
  `p.off(0.5, id)` 544 (ref 544), `p3.slow("1 1 1")` and `p3.late("0 0.25")` 408.
- MAJOR 2 (fast's rounding empties a head at a query's edge): every `z6` shift row strikes 816 (main and ref 816),
  `z6.fast("1 2")` 1224, `z6.off` 1632.
- MAJOR 3 (`rev` made an empty tail a strike): no empty piece reaches `rev` any more. `x4.late(1 tick).slow(2).rev()`
  68, `.slow(3).rev()` 45, `.slow(17).rev()` 8, `q.inside(2, rev)` 272, the `revv` rows 68 and 136, all as main; the
  three `jux(rev)` rows of round 2's list are gone (170, 1462, 238, as main).
- A one-tick note under a compression (`seq("9").compress(0, 1 tick).fast(3)`) strikes once a cycle in whole, half
  and third queries (main 0); `seq(one, x4, x4)` strikes 72 over 8 cycles, as the exact reference (main 64).
- MINOR 2: a row for the fine-slot branch (4480 slots, 4480 strikes). MINOR 3: one History line in MEMORY.md, the
  rounds in `sprudel/ref/memory-history.md`. NIT 1: the 0.001-tick tolerance in `stretchedQuery` is dropped (asking a
  tick more is harmless after `keptByQuery`). NIT 2 and NIT 3 fixed.
- Composition sweep: 3792 of 4284 right by the law (round 3 3761, main 3381); slot law 396 wrong (main 926, ref 910),
  none newly; control sweep 993 of 1012 (main 992), none newly wrong; M cases all right.
- Mutation campaign (mandatory tier, 34 mutants, verdicts checked against the failing test's name): the onset-tick
  helper at each site (sequence, compressing grid map, PickSqueeze, Tweaks, TempoModifier, FastGap with the region's
  begin, Swing), its direction and the whole's begin, the empty-piece drop, `keptByQuery`'s tick for an empty start,
  the outward stretched query, S1, S4, the slots, `pickRestart` and `pickOut`. 33 killed for the expected reason,
  after rows for one-tick notes under each compression, an empty tail under `rev`, deliberately empty notes and the
  snap's empty start. One equivalent: the tick for a piece whose source part was already empty. Under the invariant
  no piece that reaches a compression is empty (every producer drops or keeps a tick), and a note of zero length on
  purpose (`seq("0@0 1")`, `compress(0.5, 0.5)`) never reaches one as a piece: the rows pin both silent.

## Resolved after review round 2 (2026-12-11)

- Every spelling of a 17-cycle selector (`slow(17)`, `fast(1/17)`, `focus(0, 17)`, `bite`) plays like the exact
  reference under `pick` (136), `pickReset` (138) and `pickRestart` (138; main 104). `slow(17).rev(17)` gives 136,
  138 and 116 (main 104/106/104, ref 138).
- `p = seq(seq("0 1 2 3").early(1 tick), seq("0 1 2 3"))`: `p`, `p.add(1)`, `p.late(0.25)`, `p.early(1/8)` and
  `p.fast(2)` strike the same notes, moved only by the op (MAJOR 4).
- `seq("0 1").slow(3).early(1 and 3 ticks)` and `seq("0 1").late(0.5).slow(3).early(3 ticks)`: 8 onsets each, none
  lost (MAJOR 2).
- `euclid(k, n)` on a pattern equals `struct("1(k,n)")` (MAJOR 3); a slot never drops a whole note (MINOR 1).
- Composition sweep: 3761 of 4284 right by the law (main 3381); slot law 396 wrong (main 926, ref 910), none newly;
  control sweep 993 of 1012 (main 992), none newly wrong; the 18 songs: onsets identical to main (see MINOR 1 of
  round 3 for two continuous values).
- Mutation campaign (mandatory tier, 34 mutants, verdicts checked against the failing test's name): 33 killed for the
  expected reason, after two rows were added for the squeeze sites, the onset rule after a stretch, the empty head of a
  step, the empty piece in a slot and the cut of an arithmetic control. One equivalent: `BindPattern` carrying the flag
  through its clip instead of `withPartCut`. The inner query lies inside the outer part, so the clip moves a part's
  begin only for a piece that begins before the query, and that piece holds no onset already (`keptByQuery`).

## Resolved after review round 1 (2026-12-10)

- **A query edge a tick before a stretched selector's boundary** (MAJOR 1), on the maintainer's choice. `slow` asks
  its source from the floor of the mapped query begin, so the piece of the selector before the line is found; that
  alone made struct and euclid over `slow(9)` read the step before at 12 slots. One rule in the slots answers that:
  `struct`, `segment` and `euclid` on an inner pattern put a piece's edge on the slot's edge when it lies less than
  one grid line away and drop a piece that collapses (`sweptOfDust`, since round 2 `piecesInSlot`). The pick,
  pickReset and pickRestart rows (x4, x17, x17.late(1/17), x19) and `seq("0 1").slow(17).late(1 tick).struct("1 1 1
  1")` now match the exact reference; pickRestart was 32 to 34 short on main. `euclid` now reads only pieces that
  overlap its step: on main it took the earliest piece a squeezed inner pattern handed in, which can lie before the
  step (19 notes squeezed into 17 cycles under `euclid(3, 8)`: 60 of 102 hits played the note the law gives, now 102).

## History

- 2026-12-10: created on the maintainer's word, after KLANG-00507 review round 2 came back NOT CLEAN (5 MAJOR, all
  in the widened query, clip and collapse rule).
- 2026-12-10: KLANG-00507 kept on main (the maintainer's word); its round 2 regressions are this ticket's cases.
- 2026-12-10: IN PROGRESS. the maintainer's go; step 1, the survey
- 2026-12-10: steps 2 and 3 done (the stored flag; KLANG-00507's three rules removed); review round 1 NOT CLEAN, fixes
  in progress; two known limits recorded above.
- 2026-12-10: MAJOR 1 fixed on the maintainer's choice: the floor in `slow` and the slot sweep (`sweptOfDust`).
- 2026-12-11: review round 2 NOT CLEAN (5 MAJOR, 2 MINOR, 3 NIT); fixed with S1 to S4. The safe clip and the squeeze
  into the whole tried and not landed; the maintainer chose to ship this state. Follow-up: KLANG-00510.
- 2026-12-11: review round 3 NOT CLEAN (3 MAJOR, 4 MINOR, 3 NIT); fixed with "no event has a zero-length part" (v2,
  the maintainer's choice over the single rule with a `rev` fix).
- 2026-12-11: review round 4 NOT CLEAN (6 MAJOR, 4 MINOR, 2 NIT); fixed with the maintainer's fix set (decision 9).
- 2026-12-11: review round 5 NOT CLEAN (2 MAJOR, 7 MINOR, 3 NIT); fixed with the maintainer's fix set (decision 10).
- 2026-12-11: review round 6 NOT CLEAN (3 MAJOR, 5 MINOR, 2 NIT); `press` and `zoom` fixed, `rev` over `rev(17)` a
  known limit (decision 11).
- 2026-12-11: review round 7 NOT CLEAN (1 MAJOR, 4 MINOR, 7 NIT); fix B for `press` over chords and stacks, the
  cost accepted (decision 12).
- 2026-12-11: review round 8 NOT CLEAN (2 MAJOR, 4 MINOR, 2 NIT); the slot reach and the `euclid` whole fixed,
  `euclid` over `swing` a known limit (decision 13).
- 2026-12-11: review round 9 NOT CLEAN (2 MAJOR, 1 MINOR, 4 NIT); `swing` fixed (pw4), the compression under an
  off-grid shift (KLANG-00513) and the slot's reach across its query's begin known limits (decision 14).
- 2026-12-11: the timing helpers moved into one package, `sprudel/src/commonMain/kotlin/timing/` (the maintainer's
  request; no behaviour change). The inline rules of `stretchBy`, `swing` and `zoom` became named helpers there;
  `withSqueezedStartsStruck` is internal (was private), since `_squeezeJoin` calls it from another file. The table is
  in `sprudel/ref/event-model.md`, "Where it lives".
- 2026-12-12: the confirmation review NOT CLEAN (2 MAJOR, both from the swing reach); the reach reverted on the
  maintainer's word, the rest of round 9 and the move kept (decision 14).
- 2026-12-13: NOT SCHEDULED. parked, not merged; kept on branch exp/onset-flag for future reference
