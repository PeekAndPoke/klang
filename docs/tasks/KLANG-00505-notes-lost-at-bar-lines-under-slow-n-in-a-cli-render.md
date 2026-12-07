# KLANG-00505: Notes lost at bar lines under slow(N) in a CLI render

> **Status (2026-12-07): DESIGNED.** A bug report with a reproduction; the cause is not found yet.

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
