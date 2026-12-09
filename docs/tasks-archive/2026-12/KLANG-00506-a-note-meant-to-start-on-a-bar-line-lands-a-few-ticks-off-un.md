# KLANG-00506: a note meant to start on a bar line lands a few ticks off under slow(N) and moves a slot in bar by bar structures

> **Status (2026-12-09): DONE.** shipped after round 2, KLANG-00507 follow-up

## The build (2026-12-09)

The maintainer's answers to "Decide before implementing": T = 691891200; grid 6720 lines; slack f + 1; HEAD's query
edges (the engine asks whole cycles and filters after, KLANG-00450); the snap at every stretching site; the ledger
line updated with the date.

What changed:
- `CycleTime` (`common`): the new T, its exactness envelope, `GRID_LINES`, `GRID`, `stretchSlack(factor)`,
  `snapToGrid(slack)`; `CycleTimeSpan.snapToGrid` with the non-empty span guard. `CycleTimeSpec`: the literal rows
  for the new T, the envelope, and rows for `snapToGrid` (on a line, within the slack before and after, just
  outside, a true 1/17 place left alone, negative times without -0.0, slack 0, the span guard).
- The sprudel files are HEAD's code (the KLANG-00505 diff is gone: `innerQueryEdge`, `_withScaledTime`, the
  straddling tick, the begin clip, the point-sample flag, the cuts in inner time, zoom's edge) plus the snap at each
  site of the table below, on part and whole, both ends, with a one-line comment. Zoom's lower clamp and the drop of
  a part that ends at the window start were not needed: with HEAD's edges and whole-cycle queries the battery passes
  without them.
- `fastGap` under 1 stretches too (`mapEventTimeBySpan`), so it got the snap.
- `stretchBy` stretches the end only, so it snaps the end only; the begin stays where it is (snapping it moved a begin
  a few ticks before a bar line onto the line, and the step became an onset in two whole-cycle queries). An end that
  would snap to or before the begin stays unsnapped.
- `_bindSqueeze` and `PickSqueezePattern` squeeze into the outer event's part. A whole-cycle query keeps that part
  within one cycle, except after `stretchBy`, which lengthens it: `seq("0").stretchBy(17).ply(17).zoom(0, 17)` gives
  72 notes where 36 are due without their snap. Round 1 removed these snaps as dead code; round 2 put them back.
- Random operations (`degradeBy`, `sometimes`, `shuffle`, `scramble`) over places the old T rounded (1/9, 1/11, 1/13
  ...) now roll other dice than HEAD; the new T agrees with the exact reference, and no built-in song is affected.
- The whole-cycle rule as KDoc on `KlangPattern.queryEvents` and on `PatternCycles`; no run-time check.
- `TickRoundingOnsetSpec` grown into the battery (20 rows, about 1.5 s on the JVM), all whole-cycle queries,
  unfiltered, the law as oracle, exact (tolerance 0) wherever the place is a grid line, for the begin and, at the
  stretching sites and the cuts, for the end of whole and part too.

| Battery (whole-cycle queries) | HEAD | now |
|---|---|---|
| `slow(N)` of N, found / exact of 8256 | 5060 / 1398 | 8256 / 8256 |
| `slow(N)` of 6N, found / exact of 49536 | 46340 / 5724 | 49536 / 49536 |
| `slow(N).rev(N)`, right / exact of 819 | 819 / 383 | 819 / 819 |
| `slow(N).rev()`, right of 819 | 624 | 819 |
| `slow(N).ply(2)` strays | 112 | 0 |
| `slow(N).euclid(3, 8)` wrong of 2457 | 56 | 0 |
| `slow(N).struct("1 1")`, `segment(2)` silent / wrong of 1638 | 218 / 56 | 0 / 0 |
| `seq(x.slow(9), "99")`, `<[...]/9 99>` exactly right of 18 | 12, 12 | 18, 18 |
| `slow(2).ply(2).late(0.25)` onsets of 8 | 8 | 8 |
| cuts, right / exact of 159900 | 159900 / 118215 | 159900 / 150882 |
| `rev(9)`, `rev(11)`, `rev(13)`, `rev(3)` gains missing | 7, 10, 10, 3 | 0 |
| 9 steps `slow(9)`: `struct` x13 / `euclid(5, 13)` wrong values | 12 / 6 | 0 / 0 |
| 17 steps `slow(9)`: `euclid(17, 17)` / `struct` x17 / `segment(17)` wrong values | 6 / 12 / 12 | 0 / 0 / 0 |

Mutation (mandatory tier, campaigns of `console/tools/mutate`): every mutant KILLED for the expected reason.
- The snap removed at slow, fast, `rev(n)`, take, drop, drop(-k), zoom, bite, focus, `_focusSpan`, `_bindPoly`,
  tweaks, `stretchBy`, `fastGap`.
- Only the end left unsnapped at fast, `rev(n)`, take, drop, drop(-k), zoom, `stretchBy`; only the part or only the
  whole at `rev(n)`, focus, bite, tweaks, `_bindPoly`, `_focusSpan`, `stretchBy`.
- `stretchBy` snapping its begin again; its end guard off; fast snapping when it compresses.
- Slack f and slack f / 2; the span guard off and its `end > begin` clause off; the grid 3360 (the battery) and
  13440 (`CycleTimeSpec`'s grid row); T back to 110100480.

Runs (after review round 1): `:common:jvmTest` 167, `:sprudel:jvmTest` 3569, `:sprudel:jsBrowserTest` 3033 tests,
0 failed (`:klang:jvmTest` 116, 0 failed, before the round). Songs: all 18, 64 cycles each, with a fixed Kronos in the
QueryContext (Der Schmetterling and synth-of-the-sea read the clock and are deterministic so), against HEAD: 0 lost,
13 gained (the morse dits of a-synth-worth-lying-for), 25 moved by at most 2 HEAD ticks. The CLI render of
KLANG-00505's reproduction (N = 52,
312 steps): 0 lost. Battery timing, 15 runs in one JVM, median of runs 2 to 13: HEAD 339 ms, now 286 ms (noisy;
HEAD's fastest run 238 ms, now's 266 ms).

### Known limit

`struct` and `segment` ask their source for a window that starts at the slot. Where a stretched step starts at a
slot that is not a grid line (17 steps over `slow(9)` against 17 slots: 9j / 17), the window's start maps into the
source and back through two roundings, the part begins a few ticks after the slot, and the hit is no onset: 16 of
306 hits are silent, at HEAD and now (23 steps over `slow(13)` against 23 slots: 22 of 598). No hit carries a wrong
value. The battery row guards the values, not the count. A fix would touch the query edges (the part pinned to the
window it was asked for); not part of this ticket.

`stretchBy` then `ply`: `X17.stretchBy(8).ply(2)` (17 steps) gives 186 notes where 180 are due. The new T causes it
(other places round), not a snap; HEAD has mirror cases (over the reviewer's search 8 got worse, 5 got better).
Fixing it is outside this design.

The sliver class (review round 2, M1): a snap moves a note's whole onto a grid line, but a sliver at a query edge
keeps its part `[L - x, L)` (the non-empty guard keeps it unsnapped), so the part lies outside its whole, and
`press`, `pressBy`, `ply` or `euclid` over `rev(17)` on top turn it into an extra note or a wrong value (182
combinations right at HEAD and wrong now). The maintainer shipped this ticket with the class open: KLANG-00507.

## Why this exists

Time in sprudel is fixed-point: `CycleTime.T = 110100480 = 2^20 * 3 * 5 * 7` ticks per cycle. A step whose place
has a denominator that does not divide T (1/9, 1/11, 1/13, 1/17 ...) is rounded to the nearest tick, half a tick
at most. Every stretch (`slow`, `rev(n)`, `take`, `drop`, `zoom`, a squeeze into a long event) multiplies that
error by its factor, so under `slow(N)` a note meant to start on a bar line lands up to N / 2 ticks before or after
it (a few ticks at most of nested rounding on top). Alone that plays in time (well under a microsecond). But every
structure that works per cycle or per slot (`seq`, `<...>`, `ply`, `struct`, `segment`, `euclid`, a bind) then
sees the note in the wrong cycle, cuts it, or takes the previous note's few-tick tail for it.

KLANG-00505 (notes LOST at bar lines) treated a symptom of the same root, the query edges. Review round 3 there
showed that patching the edges trades one fault for another (below), so the maintainer decided on 2026-12-09 to
cure the root first: a note lands at its exact place.

### What was measured

`x = seq("0 1 2 3 4 5 6 7 8")`. "HEAD" is the code before KLANG-00505 (`ff5f064b6`); "00505" is its uncommitted
diff as it stands after review round 2 (with the straddling tick and the begin clip). Every query is one whole cycle
at a time, as the scheduler asks, unfiltered.

- `seq(x.slow(9), "99")`: steps 2, 5, 8 are lost at HEAD (15 of 18 onsets); with 00505 they sound, but one slot
  early, at 1.5 (4.5, 7.5) cycles over the "99".
- `seq("<[0 1 2 3 4 5 6 7 8]/9 99>")`: steps 2, 5, 8 are lost at HEAD; with 00505 step 2 plays at 3T - 3, a whole
  cycle early, over the "99" cycle.
- `x.slow(9).struct("1 1")`: step 1 lands at T + 3, so the hit at T finds nothing at HEAD and step 0's three-tick
  tail with 00505.
- `x.slow(9).rev(9)`: the time order is right (8 7 6 ... 0) at HEAD and with 00505, but 7, 4, 1 start 6 ticks and
  6, 3, 0 start 3 ticks before their bar lines, so a whole-cycle query returns them in the cycle before.
- `x.slow(9).rev()`: 18 of 27 onsets at HEAD; 27 with 00505, but steps 0, 3, 6 play at 2T - 3 (5T - 3, 8T - 3)
  and 1, 4, 7 at 3T - 6, the reversed tail of their own step.
- `seq("0 .. 18").slow(19).euclid(3, 8)`: the bar-line hits of cycles 6 to 9 and 16 to 18 carry the previous
  value with 00505 (euclid takes the first part, the straddling tick's tail); right at HEAD.
- `seq("0 1").slow(2).ply(2).late(0.25)`: no rounding at all, yet 00505 adds 8 onsets of 0.125 cycles at 0.0,
  0.125, 1.0, 1.125 ... (the begin clip makes a part start at the query, `ply` squeezes it); HEAD is exact.
- `rev(n)` (`TempoModifierPattern`) at HEAD and with 00505: point sampling misses: `seq("0 1").gain(seq("1 2 3 4 5
  6 7 8 9").rev(9))` over 22 cycles leaves 7 of 44 onsets without a gain, `rev(11)` and `rev(13)` 10 of 44;
  `seq("0 1 2").gain(seq("1 2 3 4 5 6 7 8 9").rev(3))` 3 of 9 over 3 cycles. A `rev(n)` query of a sub-window
  doubles an onset when its answer is not filtered.

The battery over many N (scratch probe `tmp/k506/BatteryProbeSpec.kt`, numbers in the table under "The designs"):

| Case (whole-cycle queries, unfiltered) | HEAD | 00505 |
|---|---|---|
| `slow(N)` of N steps, N 1..128: onsets found of 8256 | 5060 | 8256 |
| the same, on the exact tick | 1398 | 1864 |
| `slow(N)` of 6N steps, N 1..128: found of 49536 | 46340 | 49536 |
| the same, on the exact tick | 5724 | 7524 |
| `slow(N).rev(N)`, N 2..40: right of 819 / on the exact tick | 819 / 383 | 819 / 383 |
| `slow(N).rev()`, N 2..40: found / right of 819 | 680 / 624 | 819 / 624 |
| `slow(N).ply(2)`, N 2..40: strays (onsets under 100 ticks) | 112 (N = 9, 11, 13, 17, 26, 27, 36, 37) | 810 (19 values of N) |
| `slow(N).euclid(3, 8)`, N 2..40: wrong hits of 2457 | 56 | 195 |
| `slow(N).struct("1 1")`, N 2..40: silent / wrong hits of 1638 | 218 / 56 | 79 / 195 |
| `slow(N).segment(2)`, N 2..40: silent / wrong of 1638 | 218 / 56 | 79 / 195 |
| `seq(x.slow(9), "99")`: found / exactly right of 18 | 15 / 12 | 18 / 12 |
| `<[...]/9 99>`: found / exactly right of 18 | 15 / 12 | 18 / 12 |
| `slow(2).ply(2).late(0.25)`: onsets of 8 | 8 | 16 |
| take, drop, drop(-k), zoom(0, k/n), zoom(k/n, 1), n 2..40: right of 159900 | 159900 | 159900 |
| `rev(9)`, `rev(11)`, `rev(13)` gains: onsets without a gain of 44 each | 7, 10, 10 | 7, 10, 10 |

The built-in songs, 64 cycles each: with 00505 nothing is lost, and a-synth-worth-lying-for gains 13 morse dits
that HEAD loses. Der Schmetterling is left out of every song comparison: two runs of HEAD differ in about 1350 of
its 6159 onsets, so it is not deterministic between runs (a separate matter).

## The plan: a richer T and an explicit snap (the maintainer, 2026-12-09)

Two pieces in `CycleTime`:

1. **A richer T**: `T = 2^10 * 3^3 * 5^2 * 7 * 11 * 13 = 691891200` ticks per cycle. Exact for 1/2 down to 1/1024,
   and for 3, 9, 27, 5, 25, 7, 11, 13 and their products. 2^53 is reached after 13.0 million cycles (75 days at 2
   cycles per second).
2. **`snapToGrid(slack)`** on `CycleTime`, and on `CycleTimeSpan` for both ends. It is not called from `scaleBy` or
   `divBy`. Within `slack` ticks of a grid line it returns the grid line, else the value unchanged. A span that was
   not empty never becomes empty: then it is kept as it was. The prototype found that guard necessary: a point
   sample through `sine.slow(8)` is an event 8 ticks long, which both ends snapped onto 0, so `sampleAt` found
   nothing. A stretch by `f` calls it on the event it maps back (part and whole, both ends), with
   `slack = f + 1`.

**The grid.** 6720 lines per cycle (1/64 with 3, 5, 7 tuplets), `T / 6720 = 102960` ticks apart.
- False-snap margin: a true place `k / n` with `n` not dividing 6720 lies at least `102960 / n` ticks from a line.
  It is snapped by mistake only if `n >= 102960 / (f + 1)`: `n >= 10296` under `slow(9)`, `n >= 799` under
  `slow(128)`. Even then it moves by at most `f + 1` ticks.
- Places with 9, 11 or 13 need no line: the richer T makes them exact, so they are not rounded in the first place.
- Option: 20160 lines (adds the 1/9 lines; 34320 ticks apart, margin `n >= 34320 / (f + 1)`).
- Not advised: lines for 9, 11 and 13 together (2882880 lines, 240 ticks apart). The margin `n >= 240 / (f + 1)`
  would snap every place of denominator 24 or more under `slow(9)`.

### Prototype results

Scratch, on HEAD's sprudel code with the KLANG-00505 files swapped back in, tree restored and checked by `cmp`
in each lock call (`tmp/k506/`).
- (A) the new T alone.
- (B) `snapToGrid` in `slow` alone, on today's T.
- (C) both.
- C-all: (C) plus `snapToGrid` at every stretching site of the list below.
- (D): (C)'s pieces on the KLANG-00505 base, with its edge rule applied to the snapped map (below).

| Case | HEAD | (A) | (B) | (C) | C-all | (D) |
|---|---|---|---|---|---|---|
| `slow(N)` of N, found / exact of 8256 | 5060 / 1398 | 5975 / 3486 | 8256 / 8256 | 8256 / 8256 | 8256 / 8256 | 8256 / 8256 |
| `slow(N)` of 6N, found / exact of 49536 | 46340 / 5724 | 47255 / 20160 | 49536 / 49536 | 49536 / 49536 | 49536 / 49536 | 49536 / 49536 |
| `slow(N).rev(N)`, right / exact of 819 | 819 / 383 | 819 / 601 | 819 / 383 | 819 / 601 | 819 / 819 | 819 / 819 |
| `slow(N).rev()`, right of 819 | 624 | 748 | 819 | 819 | 819 | 819 |
| `slow(N).ply(2)` strays | 112 | 2 (N = 31) | 0 | 0 | 0 | 0 |
| `slow(N).euclid(3, 8)` wrong of 2457 | 56 | 1 | 0 | 0 | 0 | 0 |
| `slow(N).struct("1 1")` silent / wrong of 1638 | 218 / 56 | 109 / 1 | 0 / 0 | 0 / 0 | 0 / 0 | 0 / 0 |
| `seq(x.slow(9), "99")`, `<[...]/9 99>` exactly right of 18 | 12, 12 | 18, 18 | 18, 18 | 18, 18 | 18, 18 | 18, 18 |
| `slow(2).ply(2).late(0.25)` onsets of 8 | 8 | 8 | 8 | 8 | 8 | 8 |
| cuts exact of 159900 (all right) | 118215 | 140109 | 118215 | 140109 | 150882 | 150897 |
| `rev(9)`, `rev(11)`, `rev(13)`, `rev(3)` gains missing | 7, 10, 10, 3 | 0 | 7, 10, 10, 3 | 0 | 0 | 0 |
| songs (16): lost / gained / moved over 1 HEAD tick | | 15 / 13 / 157 | 0 / 13 / 25 | 0 / 13 / 25 | 0 / 13 / 25 | 0 / 13 / 25 |
| `TickRoundingOnsetSpec`, window row (edges a tick around each onset) | | | | fails (slow(9) of 13: 1 of 13) | fails | passes |
| sprudel jvm suite (3550 tests, HEAD's) | | green | | green | green | 1 red (below) |

Songs:
- Every change is in a-synth-worth-lying-for: it gains the 13 morse dits HEAD loses, and moves by at most 2 HEAD
  ticks.
- (A) alone loses 15 G3 onsets there that HEAD plays. So the new T must never ship alone.
- Der Schmetterling and synth-of-the-sea are left out: two runs of HEAD already differ (they draw random values
  that are not seeded the same way from run to run).

What the variants teach:
- The snap in `slow` is the cure for every bar-line case.
- The new T alone halves most faults but loses notes elsewhere.
- C-all adds exact places for `rev(n)` (`TempoModifierPattern`) and for the cuts (`take`, `drop`, `zoom`), and
  makes nothing worse: battery, songs and the full suite are the same as (C).
- Query edges. HEAD's way is enough for whole-cycle queries, so the scheduler and every case above pass. It is not
  enough for a window that starts elsewhere. In `TickRoundingOnsetSpec`'s window row (edges one tick around each
  onset), `slow(9)` of 13 steps finds 1 onset of 13 with (C) and with C-all.
- (D) passes that row: each edge is the smallest inner tick whose snapped image lies at or after it, the KLANG-00505
  rule applied to the snapped map. It also needs two small pieces, both measured: drop a part that ends exactly at
  the window start, and keep zoom's lower clamp.
- (D)'s price: the inner query of a window on a grid line can start up to `(f + 1) / f` inner ticks early, so a
  continuous signal is sampled there. `LangNoteSpec`'s "continuous values combined with sequence over multiple
  cycles" compares exactly and sees 50.0 become 49.9999999986: about 1.4e-9 cycles, one tick of the new T.

Speed: the battery's queries, 15 runs in one JVM each.

| Variant | median of runs 2 to 13 | fastest run |
|---|---|---|
| HEAD | 232 ms | 139 ms |
| (C) | 259 ms | 159 ms |
| C-all | 267 ms | 165 ms |
| (D) | 263 ms | 214 ms |

The JIT still drops the last runs, so the noise is about as large as the differences. HEAD also does less work
here: it returns fewer events, because it loses notes. At most about 10 to 15 percent on this battery, probably
less. Per mapped time the snap is one `floor`, one `abs` and one compare.

### What depends on T's value

- `common/.../math/CycleTime.kt`: the constant, its KDoc (the exactness envelope says 2^20 and 1/1048576), the
  `ofSubdivision` KDoc.
- `common/.../math/CycleTimeSpec.kt`: three rows with literal ticks ("T is 2^20 * 3 * 5 * 7", `T / 3 = 36700160`
  twice). These are the only tests that fail under the new T: 3 of 153 in `common`, none of 3550 in `sprudel` at
  HEAD's code.
- Dyadic places finer than 1/1024 now round (`fast(2048)`, a `ply` that deep, a nudge of 2^-11 cycle); nothing in
  the code or tests assumes 1/1048576.
- `QUERY_EPSILON` is one tick, so it becomes 6.3 times shorter in time; its meaning (a non-empty point window)
  stays.
- Nothing crosses the wire or is stored in ticks: `CycleTime` is used only in `common` and `sprudel`. The engine
  gets cycles as Doubles (`toCycles`).
- Docs that state the value: the blog post of 2026-05-29 and KLANG-00206 (history; they keep their words),
  `docs/funding/contributions-ledger.md` line 192 (current claim: update or date it), this ticket.

### Every place that scales time

"Stretch" means the map multiplies an earlier rounding by more than 1, so it needs the snap on the event it maps
back, with slack `factor + 1`. "Compress" means the error stays under a tick, so no snap is needed. Measured means
it was in C-all and checked by the battery, the songs and the full suite; reasoned means it was not covered.

| Site | Stretches when | Snap | Evidence |
|---|---|---|---|
| `slow` (`lang_tempo_speed.kt`) | factor > 1 | yes, `f + 1` | measured, the cure |
| `fast` (same file) | factor < 1 | yes, `1 / f + 1` | C-all, no harm; reasoned |
| `rev(n)` (`TempoModifierPattern`, `mapEventTimeByScale`) | always (slow half, by n) | yes, `n + 1` | measured: exact 601 to 819 of 819 |
| `take`, `drop`, `drop(-k)` (`lang_structural_steps.kt`) | always (n / kept) | yes | measured: cuts exact 140109 to 150882 |
| `zoom` (`lang_structural_window.kt`) | window under a cycle | yes, `1 / d + 1` | measured within the cuts |
| `_focusKeepingCycle` (`bite`, same file) | slice longer than a cycle | yes | C-all, no harm; reasoned |
| `focus` (`lang_tempo_shift.kt`) | span longer than a cycle | yes | C-all, no harm; reasoned |
| `_focusSpan` (`SprudelPattern.kt`) | span longer than a cycle | yes | C-all, no harm; reasoned |
| `_bindSqueeze` (`ply` and the squeeze joins) | outer part longer than a cycle (after `stretchBy`) | yes | measured, round 2 |
| `_bindPoly` (`SprudelPattern.kt`) | inner steps over outer steps | yes | C-all, no harm; reasoned |
| `PickSqueezePattern` | selector part longer than a cycle (after `stretchBy`) | yes | measured, round 2 |
| `TweaksPattern` | event longer than a cycle | yes | C-all, no harm; reasoned |
| `stretchBy` (`lang_tempo_speed.kt`) | factor > 1 (the end only) | yes | C-all, no harm; reasoned |
| `SequencePattern` step mapping | never (a step is at most a cycle) | no | reasoned |
| `FastGapPattern` | factor < 1 (unusual) | maybe | reasoned; to check |
| `SegmentPattern`, `RandrunPattern` | never (one fresh rounding of a slice) | no | reasoned |
| `SwingPattern` | durations by a factor near 1 | no | reasoned |
| `StructurePattern` | never (a midpoint) | no | reasoned |
| `EuclideanPattern`, `ShufflePattern` (`ofSubdivision`) | never (one rounding) | no | reasoned |
| loop starts in `lang_structural_cat.kt`, `lang_structural_repeat.kt` | never (one rounding of k * d) | no | reasoned |

### What survives of the KLANG-00505 diff

- Survives:
  - `innerQueryEdge`, applied to the snapped map, for windows that do not start on a bar line. Measured: without
    it the window row fails, with it the row passes.
  - `_withScaledTime` as the one map behind `slow`, `take`, `drop` and `_bindPoly`.
  - The cuts in inner time.
  - zoom's edge.
- Goes: the straddling tick, the begin clip and the point-sample flag. Round 3's faults came from them, and the snap
  makes them unnecessary.
- Comes back: zoom's lower clamp, plus the drop of a part that ends at the window start (both measured as needed
  with snapped edges).
- If the maintainer prefers HEAD's edges (no continuous-sampling offset), the whole edge part of KLANG-00505 goes;
  windows that start off a bar line then keep HEAD's fault (the window row).

## The first plan (2026-12-09, superseded)

Kept as history. The maintainer reshaped the cure the same day (next section); design (a) here, a snap hidden
inside the stretch helpers, became an explicit `snapToGrid` on `CycleTime`, together with design (c), a richer T.

Prototyped as scratch on 2026-12-09 (`tmp/k506/setup_a.py`, `setup_c.sh`; the tree restored and checked by `cmp`
in the same lock call). Battery numbers (found or right / exact, as in the table above):

| Case | HEAD | 00505 | (a) snap | (c) T x 429 | (a) + (c) |
|---|---|---|---|---|---|
| `slow(N)` of N, found / exact of 8256 | 5060 / 1398 | 8256 / 1864 | 8256 / 8256 | 5793 / 3047 | 8256 / 8256 |
| `slow(N)` of 6N, found / exact of 49536 | 46340 / 5724 | 49536 / 7524 | 49536 / 49536 | 47073 / 15582 | 49536 / 49536 |
| `slow(N).rev(N)`, right / exact of 819 | 819 / 383 | 819 / 383 | 819 / 819 | 819 / 563 | 819 / 819 |
| `slow(N).rev()`, right of 819 | 624 | 624 | 819 | 694 | 819 |
| `slow(N).ply(2)` strays | 112 | 810 | 0 | 72 | 0 |
| `slow(N).euclid(3, 8)` wrong | 56 | 195 | 0 | 36 | 0 |
| `slow(N).struct("1 1")` silent / wrong | 218 / 56 | 79 / 195 | 0 / 0 | 128 / 36 | 0 / 0 |
| `seq(x.slow(9), "99")` exactly right of 18 | 12 | 12 | 18 | 18 | 18 |
| `<[...]/9 99>` exactly right of 18 | 12 | 12 | 18 | 18 | 18 |
| `slow(2).ply(2).late(0.25)` onsets of 8 | 8 | 16 | 8 | 8 | 8 |
| cuts, right / exact of 159900 | 159900 / 118215 | 159900 / 118212 | 159900 / 140073 | 159900 / 136041 | 159900 / 154032 |
| `rev(9)`, `rev(11)`, `rev(13)`, `rev(3)` gains missing | 7, 10, 10, 3 | 7, 10, 10, 3 | 0, 0, 0, 0 | 0, 0, 0, 0 | 0, 0, 0, 0 |
| songs (17): lost / gained / moved | | 0 / 13 / 0 | 0 / 13 / 287 (2 ticks at most, onto the grid) | 9 / 7 / sub-tick | 0 / 13 / sub-tick |

**(a) Land at the exact place: snap a stretched time onto a coarse exact grid.** A stretch by `f > 1` maps an inner
time `x` to `round(x * f)` and then, if that lies within `f + 1` ticks of a multiple of `S = 16384` ticks
(`T / 6720`: every place down to 1/64 cycle, with triplets, quintuplets and septuplets), puts it exactly there. The
query edges come from that same map (the smallest inner tick whose snapped image is at or after the edge, the
KLANG-00505 principle), so the edges and the events still agree.
- Fixes: everything in the battery, and the songs lose nothing. Notes meant for a bar line, a half or a third of a
  bar land exactly on it under any stretch, any N.
- Why it cannot snap a note that is meant elsewhere by mistake: a true place `k / n` with `n` not dividing 6720
  lies at least `16384 / n` ticks from every grid line, so it is snapped only when `16384 / n <= f + 1`, that is
  `n >= 1639` for `slow(9)` and `n >= 127` for `slow(128)`. Even then it moves by at most `f + 1` ticks
  (about a microsecond at one cycle per second).
- Risks: a note placed on purpose within `f + 1` ticks of a grid line before a stretch moves onto it (only offsets of
  a few millionths of a cycle). A compressing map (`fast`, sequences) is unchanged, since its error stays under a
  tick. The window start of a snapped map lies a few inner ticks below the window, so a part that ends exactly at
  the window start comes back and must be dropped, and zoom keeps its lower clamp (both measured: without them
  the cuts gain 1200 onsets).
- Cost: per mapped time one `floor`, one `abs`, one compare; per query edge about three more forward maps. No
  allocation, no boxed type.
- Size: small. `_pattern_query_helpers.kt` (the snap and the snapped edge), `SprudelPattern.kt` (`_withScaledTime`),
  `TempoModifierPattern` through `scaleTimeRange` and `mapEventTimeByScale` (`rev(n)`), `lang_structural_window.kt`
  (`zoom`); then an audit of the other stretches: `_focusSpan` and `_bindSqueeze` (`SprudelPattern.kt`),
  `PickSqueezePattern`, `TweaksPattern`, `_focusKeepingCycle` (`lang_structural_window.kt`), `lang_tempo_shift.kt`,
  `lang_tempo_speed.kt`, each a stretch only when its factor is over 1.

**(b) Carry the exact nominal time beside the ticks** (a numerator and denominator pair for every step bound, rounded
to ticks only at the scheduler).
- Fixes: everything, for every denominator, with no tolerance argument.
- Risks and cost: this is the `Rational` that the tick grid replaced because its gcd and division were the hot path
  on Kotlin/JS; without `Long` the pair has to live in Doubles, and products of denominators leave 2^53 quickly
  under nesting. Every one of the 56 `queryArcContextual` implementations and every time map would change.
- Size: a rewrite of the time core. Not prototyped (not cheap).

**(c) A tick grid that divides by more numbers.** `T = 2^20 * 3^2 * 5 * 7 * 11 * 13 = 47233105920` makes 1/9,
1/11, 1/13 and their products exact.
- Fixes: N = 9, 11, 13, 18, 22, 26, 33, 36, 39 ... exactly; not 17, 19, 23, 29, 31, 37, nor 25 or 27 (a square
  of 5, a cube of 3): ply strays remain for N = 23, 25, 34, 38, and struct still loses 128 hits.
- Risks: every tick value in the system changes (common module, all users); 2^53 is reached after 190697 cycles
  instead of 81.8 million (26 hours at 2 cycles per second, 106 hours at 0.5); adding 17 and 19 would leave about
  590 cycles, so the primes cannot all be covered.
- Size: one constant, but a change everywhere a tick value is pinned.

**(d) Other routes looked at.**
- Asking a stretch's inner pattern in whole inner cycles and mapping back exactly: the inner positions are already
  rounded when they come back, so the multiplication magnifies the same error; it does not help.
- Sequences that make their step bounds from the next step's start (a step's whole ending exactly where the next
  one begins, instead of `begin + round(size)`): removes the one-tick tails inside a cycle and is cheap, but leaves
  the landing error; a possible small companion of (a), not a cure.
- Composing the time maps and rounding once at the leaf (each stretch hands an affine map down, the atom rounds
  once): exact to half a tick for any nesting, but every pattern between a stretch and its leaves would have to
  pass the map on; it is (b)'s size without its exactness.

## Decide before implementing

1. The richer T: `691891200` as proposed (13.0 million cycles of headroom)?
2. The grid: 6720 lines (1/64 with 3, 5, 7 tuplets, 102960 ticks apart), or 20160 (adds 1/9)?
3. The slack `f + 1` ticks at a stretch by `f`?
4. Query edges: the KLANG-00505 rule on the snapped map (every window exact; a continuous signal is sampled up to
   about one new tick early, and `LangNoteSpec`'s exact row needs a tolerance), or HEAD's edges (whole-cycle queries
   exact, a window that starts off a bar line can lose onsets)? Recommended: the rule.
5. The snap at every stretching site of the table (C-all: no harm measured, and exact places for `rev(n)` and the
   cuts), or only where the battery fails (`slow`)? Recommended: every site, each with a row in the spec.
6. `docs/funding/contributions-ledger.md` states the old T: update it, or date it?

## The work

1. A spec that stays (a check for the future): the whole battery against the law, the window row, each stretch site
   of the table with a case that needs its snap, `snapToGrid` itself (the grid, the slack, a span that must not
   become empty), and the false-snap margin. It is red at HEAD.
2. `CycleTime`: the new T, `snapToGrid` with its KDoc (why, the grid, the margin), the span variant, and
   `CycleTimeSpec` rewritten for the new T.
3. Turn the KLANG-00505 diff into the base: remove the straddling tick, the begin clip and the point-sample flag;
   build `innerQueryEdge`'s snapped form; add the window-start drop; restore zoom's lower clamp.
4. The snap at each stretching site of the table (decision 5), each with its spec case.
5. Mutation check (mandatory tier: timing core), both test suites, the songs against HEAD (lost, gained, moved),
   the CLI render of KLANG-00505's reproduction with N = 52, the battery timing.
6. Close KLANG-00505 with this change; MEMORY.md's lesson rewritten (the richer T and the snap); CREDITS if an
   outside idea came in (none so far).

## Acceptance

- Every case of the battery and the window row meets the law: each step once, in its cycle, in its slot, on the
  exact tick where its place is on the grid or exact in T; no onset without its control value; no stray onset.
- Every case that HEAD gets exactly right stays exactly right (`slow(2).ply(2).late(0.25)`; the full suite).
- The deterministic songs lose no onset against HEAD; any moved onset moves by at most `f + 1` new ticks.
- KLANG-00505's acceptance holds: `slow(N)` of N and 6N steps for N 1..128, and the CLI render with N = 52 loses
  no step.

## History

- 2026-12-08: created.
- 2026-12-09: the plan: the root and four designs measured on the round-3 battery of KLANG-00505 (prototypes
  as scratch); recommended (a), the grid snap. The slot-order claim corrected (the time order is right), the
  ply line corrected, the euclid case added. Waits for the maintainer's review.
- 2026-12-09: the maintainer's design (a richer T and an explicit `snapToGrid`) prototyped in six variants;
  the plan rewritten around it; the first plan kept as history.
- 2026-12-09: IN PROGRESS. building the maintainer's design
- 2026-12-09: built: the new T, the snap at every stretching site, HEAD's edges, the KLANG-00505 diff replaced, the
  battery spec, mutation clean, suites green, songs and render checked (see "The build"). Waits for review.
- 2026-12-09: review round 1 not clean (2 MAJOR, 4 minor, 4 NIT), all fixed: `stretchBy` snaps its end only (it
  doubled onsets a few ticks before a bar line); the ends of whole and part bound at every site, and a compressing
  map that must not snap; the dead snaps in `_bindSqueeze` and `PickSqueezePattern` removed; the note on random
  operations; all 18 songs compared with a fixed Kronos; zoom's slack hoisted; long lines, KDoc and a span guard row.
- 2026-12-09: review round 2 not clean (3 MAJOR). The maintainer decided to ship after the round 2 fixes without a
  further round, the sliver class (M1) as the follow-up KLANG-00507; this departs from the rule of a clean round.
  Fixed: the snaps in `_bindSqueeze` and `PickSqueezePattern` are back (a `stretchBy` source makes them stretch),
  `stretchBy`'s end guard is pinned on the bar line, every compressing site has a row that it snaps nothing,
  `_focusSpan`'s slack hoisted, the spec's unused query-end arm removed; the `stretchBy` then `ply` rounding and the
  sliver class noted as known limits. `TweaksPattern`'s order (snap, then clip) cannot be pinned: clipped first, it
  gives the same events, in the plain row and under a one-tick nudge (where both leave the KLANG-00507 slivers).
- 2026-12-09: DONE (coordinator): committed with KLANG-00505 after round 2, on the maintainer's word; KLANG-00507 holds
  the sliver class and the off-grid struct/segment limit.
- 2026-12-09: DONE. shipped after round 2, KLANG-00507 follow-up
