# KLANG-00508: Decide isOnset where a part is cut and carry it through time maps

> **Status (2026-12-10): NOT SCHEDULED.** Written on the maintainer's word; the experiment starts on their go, in its
> own worktree, and is dropped if it hits a complication we cannot overcome.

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
- Cost flat against main on the composition sweep.
- Less machinery than KLANG-00507's change (the stone rule "complexity is the enemy").
- If not reached: the worktree and branch are dropped, the findings go into this ticket, and KLANG-00507's known
  regressions are fixed on their own (its reviewer's sketch: look ahead only, one keep test).

## History

- 2026-12-10: created on the maintainer's word, after KLANG-00507 review round 2 came back NOT CLEAN (5 MAJOR, all
  in the widened query, clip and collapse rule). Go pending.
- 2026-12-10: KLANG-00507 kept on main (the maintainer's word); its round 2 regressions are this ticket's cases.
