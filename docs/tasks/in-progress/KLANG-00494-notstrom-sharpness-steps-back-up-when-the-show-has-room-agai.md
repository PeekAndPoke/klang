# KLANG-00494: notstrom sharpness steps back up when the show has room again

> **Status (2026-12-15): IN PROGRESS.** Built; the maintainer to look live. Steps back up after a calm stretch, at a camera cut, with a back-off; reviewed in two rounds, mutation-checked.

## Why this exists

The maintainer (2026-11-27), after the MacBook Air (retina, 60 Hz) ran the show on High: "please write a ticket where we
think about how we can step back up methodically."

On the Air the `?dev` line showed `pixels 1.41x` at t 35 s and 1.19x at t 182 s, after the ghosts world (the front
lamp casting too, 869k triangles, 49 fps). From then on the show stays at 1.19x for the rest of the song, also in the
lighter shots that held 57 to 58 fps at 1.41x.

## What is there today

`Sharpness` (klangviz, `liveact/sound/Sharpness.kt`), judged by `LiveAct` every half second:

- starts at the screen's ratio (at most 2), steps down by `STEP` 0.84 after `PATIENCE` 4 half seconds in a row below
  `ENOUGH` 47 fps, never below `least` (1.0, or the screen's own if lower);
- after `TRIED` 2 steps that did not raise the rate by `HELPED` 12 %, it goes back to full and stops ("fewer pixels did
  not help": the machine is held up by something else);
- it never steps up, except by `reset` (a resize, another screen);
- it does not adapt at 2x or 4x oversampling, with `?sharp`, in a frozen show, or with `?soft` (the machine test).

The oversampling has its own step down (`Downshift`), likewise one way.

## The difficulty

At 60 Hz the frame rate is capped at 60: a frame that costs 8 ms and one that costs 16 ms both show 60 fps. So the rate
cannot say how much room there is, only that there is some. Two ways around it: try a step and watch (the rate says
whether it still holds), or measure the frame's cost directly (the GPU's time per frame, where the browser offers it).

## Approaches to weigh

1. **Try a step up after a calm stretch, and step back if it does not hold.** After a stretch at the screen's full rate
   (say 20 s at 58 fps or more), go up one step; if the rate falls below `ENOUGH` in the next few checks, go back down at
   once and wait twice as long before the next try (backing off: 20 s, 40 s, 80 s, ...). Plain and works everywhere.
   Risk: the sharpness pumps where a machine sits right at the edge; each failed try costs a second or two of slower
   frames.
2. **Change the sharpness only at a camera cut.** A cut hides a change of sharpness; within a shot it is seen as a
   blur or a sharpening. Steps down stay immediate (a slow frame rate is worse than a visible step); steps up wait for
   the next cut. Combines with 1.
3. **Measure the GPU's time per frame** (WebGL's timer queries, `EXT_disjoint_timer_query_webgl2`, as `stats-gl` uses
   them). With the cost per frame known, the cost of the next step is about `cost x (next / now)²`, and the show steps up
   only where that fits the frame's budget with a margin. Precise, no pumping; but the extension is not offered
   everywhere (browsers limit it as a timing side channel; whether Safari and Chrome on a Mac have it is to be checked),
   so 1 stays the fallback.
4. **Know the heavy moments.** The show knows when a world, the ghosts or the front lamp's shadow come and go. It could
   step back up when such a moment ends (or try to, by 1). Ties the sharpness to the show's plan; to weigh against
   "complexity is the enemy".
5. **Hysteresis and dwell times** in any of these: step down below 47, step up only after the full rate for long, and
   never two changes within a few seconds.

The oversampling's `Downshift` could follow the same rule later; not part of this ticket unless it falls out for free.

## How to find out what is worth building

- **Measure the pumping risk first.** A `?dev` log of the sharpness's changes (time, from, to, the fps before and
  after) and a run of a whole song on the Air with approach 1 behind a switch: how often does it try, how often does a
  try fail, is a step visible.
- **Check the timer queries on the Air** (Chrome and Safari): one line in the `?dev` page that says whether
  `EXT_disjoint_timer_query_webgl2` is there. If it is in both, approach 3 is worth a prototype.
- **Watch a step at a cut against one within a shot** (approach 2) on the Air at 1.19x to 1.41x: is the step within a
  shot seen at all?

## Decide before implementing

- Which approach, or which combination (my guess: 1 with 2 and 5, and 3 where the browser offers it).
- The numbers: the calm stretch, the back-off, the margin.
- Whether the machine test's kept result should start the show at a lower sharpness on a machine it knows is slow at
  full (the first seconds of a heavy opening; see KLANG-00493).

## History

- 2026-12-15: IN PROGRESS. the maintainer: go (2026-12-15)
- 2026-12-15: BUILT, to be built and tested by the coordinator. Approaches 1 and 2 combined: after `CALM` 40 stretches
  (20 s) in a row at `ROOM` 58 fps or more, `Sharpness` takes one step up (back up the ladder of `STEP`, never above
  the start) at the camera's next cut (`Sharpness.cut`; `LiveAct.cuts` sees a cut as a jump of the camera above
  0.75 m or of its lens above 4 degrees in one frame); steps down stay immediate. A step up is watched for `WATCH` 6
  stretches: one below `ENOUGH` takes it back down at once and doubles the wait (40, 80, 160, 320 stretches, at most
  `CALM_MOST` 320); a step up that held makes the wait the first again (changed at review round 1, see below). Steps up and the way back are not counted
  toward `TRIED`/`HELPED`. A rate that is no number now says nothing (as in `Downshift`). `Downshift` left alone.
  Not built: the `?dev` log of changes, the timer-query check, starting lower from the machine test.
- 2026-12-15: review round 1 (reviewer-opus-high): 2 MAJOR, 5 MINOR, 3 NIT; applied. A step up that held the
  watch no longer makes the wait the first again at once (the coordinator's decision): a step down after `PATIENCE`
  within as many stretches of a step up as the wait was counts as a try that did not hold (the wait doubles, at
  most `CALM_MOST`), and only a step up that held that long makes the wait the first again; so the Air in the ghosts
  no longer pumps every 20 s. The cut is now told by `CameraCut.cuts` (commonMain, specced): a jump above
  `METRES` 0.75 or a lens change above `DEGREES` 4, but on a hitch (a frame longer than `HITCH`, 2.5 frames at
  60 Hz) only beyond what the camera's speed in the frames before explains; `LiveAct` keeps those speeds. The
  waits and the watch are specced with literal numbers.
- 2026-12-15: review round 2 (reviewer-opus-high): for the sharpness only a MINOR (the lens half of the hitch test unproven), applied: two checks in CameraCutSpec, both mutants killed.
