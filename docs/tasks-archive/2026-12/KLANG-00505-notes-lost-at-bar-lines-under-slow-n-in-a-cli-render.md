# KLANG-00505: Notes lost at bar lines under slow(N) in a CLI render

> **Status (2026-12-09): DONE.** closed by KLANG-00506

## Why this exists

A sequence of many steps stretched with `.slow(N)` loses the notes that begin on certain bar lines when it is
rendered with `klang:record:wav`. Found on 2026-12-06 by Klang-Research while writing the world sim's soundtrack:
an outside listener (Gemini) said three times that a pad "vanishes" between sections; rendered alone, the pad was
digitally silent for 5 bars of every 13.

What was measured (each run renders N cycles and looks at the level inside every step):

- 6 steps per bar, `note("e4 c4 ...")` of 6 x N steps under `.slow(N)`, sound `sine`: nothing is lost with
  N = 40, 42, 48, 56; about one step in twelve is lost with N = 44, 46, 50, 52, 54, always a step at the start of a
  bar.
- 1 step per bar, N steps under `.slow(N)`: notes are lost with N = 13, 33, 39, 44, 46, 51, 53; all sound with
  N = 40, 42, 49, 50, 64. With N = 52 the plain `note("c3 d3 ...").slow(52).sound("sine")` sounds for 8 cycles and
  is silent for 5, again and again.
- The instrument does not matter (a plain sine shows it), so the fault sits in the pattern side or in the CLI
  renderer's querying, not in a voice.

Not known: whether the live player in the app shows it too, whether `.fast` or other time operations do, and where
the notes go. A guess, not checked: the stretched step boundary `k * N / steps` and the cycle boundary `k` are
computed in floating point by different routes, and for some N a step that starts exactly on a bar line falls just
outside the cycle window that should hold it.

Reproduction (the probe itself lives outside the repo, in the git-ignored `tmp/world-sim-music/shore/probe/steps.sh`;
this is all it does):

```
import * from "stdlib"
import * from "sprudel"

stack(
  note("e4 c4 e4 c4 ... (6 x 52 steps)").slow(52).sound("sine").gain(0.2).cylinder(1)
)
```

```
console/with-build-lock.sh ./gradlew -q :apps:studio:runCli \
    --args="klang:record:wav --file st-52.klang --cycles 52 --rpm 20 -o st-52.wav"
```

Then the RMS of the middle of every step (step length = 60 / rpm / 6 seconds): a lost step is below 1e-3.

What it has touched: the soundtrack pieces now avoid it by their bar counts (40, 42, 48, 56). Earlier renders of
that work (the motif reel, 335 cycles; the song reel, 1022 cycles) may have single notes missing; not checked. Any
song that uses a long `.slow(N)` sequence may be affected.

## Decide before implementing

- Nothing yet: first find the cause.

## The work

1. Turn the reproduction into a failing spec at the lowest level that shows it: query the pattern cycle by cycle
   and count the events (if the events are all there, the loss is in the renderer or the scheduler, not in sprudel).
2. Check the live player with the same pattern.
3. Fix the cause; check `.fast` and the other time operations for the same boundary.

## Acceptance

- For every N from 1 to 128, a sequence of N steps and one of 6 x N steps under `.slow(N)` yields every step, in a
  spec that stays (a check for the future).
- A CLI render of the reproduction with N = 52 loses no step.

## History

- 2026-12-07: created.
- 2026-12-08: cause found and fixed (worker; review rounds 1 and 2 applied). The cause is in sprudel itself: a
  stretched pattern asked its inner pattern from a query edge rounded to the nearest inner tick and mapped the
  events back by an exact multiply, and the two are not inverse. Under `slow(9)` the step at inner tick
  `round(2T / 9)` maps to `2T - 3`, so the query for cycle 1 did not hold it and the query for cycle 2 cut it at
  `2T`: no longer an onset, the note was lost. `slow(N)` of N steps lost a third of its steps at N = 9, half at
  N = 13, none for an N that divides T.
  The fix: one helper, `innerQueryEdge` (`_pattern_query_helpers.kt`), maps an outer edge to the smallest inner
  tick that the event map takes at or after it. `_withScaledTime` (`SprudelPattern.kt`) uses it for `slow`,
  `take`, `drop` and `_bindPoly` (no DSL function calls it), and `zoom` at its cycle-local edge. A step's whole can
  end a tick past the next step's start, and under `rev(n)` that tail is the note's onset, so `_withScaledTime`
  also asks the straddling inner tick before the edge and cuts a part that begins before the query to a fragment
  (review round 2: without it `seq("0 1 2 3 4 5 6 7 8").slow(9).rev(9)` gave 18 of 27 onsets, values 7, 4 and 1
  never sounded); a window collapsed to one tick samples a point and asks no straddling tick. A stretch magnifies a
  step's half-tick rounding, so `take`, `drop` and `zoom` cut in inner time; otherwise the step that begins
  exactly at the cut came in as an extra note. `TempoModifierPattern` (behind `rev(n)`) keeps its old pair: a
  change there in round 1 broke `rev(n)` under `struct`, `rev`, `ply`, `take` and `<...>` (review round 2), so it
  is back as it was. Audited and left as they were, because no onset was lost: `fast`, `SequencePattern`, the
  squeeze joins, `focus`, `bite`, `PickSqueezePattern`, `TweaksPattern`. Guard: `TickRoundingOnsetSpec`. The CLI
  render of the reproduction with N = 52: 24 of 312 steps silent before, none after.
  Open, split off to KLANG-00506 (the maintainer, 2026-12-08): under `slow(N)` a step meant for a bar line can land
  a few ticks off it, and a per-cycle structure around it moves it a slot or loses it; and `rev(n)` has
  point-sampling holes and doubles onsets in sub-windows, as it did before this ticket.
- 2026-12-08: IN PROGRESS. cause found; fix in review
- 2026-12-09: review round 3 (rung 3) not clean, 4 MAJOR. The begin clip in `_withScaledTime` breaks `ply` after
  `slow`, `take` or `drop` even with no rounding (`seq("0 1").slow(2).ply(2).late(0.25)`: 16 onsets, HEAD 8, all
  right). The straddling tick's tail hides the step from `euclid` (wrong hits over N 2..40: 56 at HEAD, 195 now)
  and gives `ply` short strays (112 at HEAD, 810 now); without the straddling tick `slow(N).rev(N)` and
  `slow(N).rev()` lose onsets again. Zoom's inner edge was unpinned by a test. Measured also: after `slow`,
  `struct` and `segment` turn HEAD's 218 silent hits into 79 silent and 195 wrong (a wrong value or an extra
  onset); the songs keep
  every onset, and a-synth-worth-lying-for gains its 13 morse dits. The maintainer decided: stop patching, cure
  the root first in KLANG-00506 (a note lands at its exact place, so no stretch pushes one across a bar line), plan
  it, review the plan, then build; that change closes this ticket too. The uncommitted diff of this ticket stays
  in the tree as it is until then.
- 2026-12-09: closed by KLANG-00506 (the maintainer's design: a richer T and a snap after every stretch, HEAD's
  query edges). This ticket's uncommitted diff is replaced there: `innerQueryEdge`, `_withScaledTime`, the
  straddling tick, the begin clip, the point-sample flag, the cuts in inner time and zoom's edge are gone; the
  sprudel files are HEAD's code plus the snap. Its reproduction holds: `slow(N)` of N and 6N steps, N 1..128, finds
  every step on its place, and the CLI render with N = 52 loses no step. `TickRoundingOnsetSpec` stays, grown into
  the KLANG-00506 battery.
- 2026-12-09: DONE with KLANG-00506 (coordinator).
- 2026-12-09: DONE. closed by KLANG-00506
