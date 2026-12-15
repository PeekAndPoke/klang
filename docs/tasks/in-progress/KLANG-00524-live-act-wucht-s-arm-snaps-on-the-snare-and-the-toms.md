# KLANG-00524: Live act: Wucht's arm snaps on the snare and the toms

> **Status (2026-12-15): IN PROGRESS.** A stick flipped round in the wind-up; fixed (the stick turns about the
> elbow). The maintainer to look live.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-12-13): "There is a very strange snapping in his whole arm going on... Which makes it look
pretty 'broken' and ragdoll-like. So something in the way the arm with the stick hits down and comes back is off.
Maybe the movement of the elbow, not sure." Queued in KLANG-00446 behind the scenery work; taken up on its own on
2026-12-15.

## Decide before implementing

Nothing yet: first find it. To look at: how the arm reaches the target and comes back from it (the elbow's bend and
swing between two strokes, whether the arm jumps where one target hands over to the next), in slow frames of the
drummer in a close shot.

## What was found (2026-12-15)

Seen in a burst of frames from his right side (`klangviz/tools/shots/burst.py`, 60 a second; stills cannot show it,
the notstrom app does not freeze at `t=`): in the wind-up a stick flipped round toward his body for about 100 ms
(frames at 467 to 583 ms after the burst began), then snapped forward again for the hit.

Why: since 2026-12-14 the elbow stays almost still in a stroke (`ELBOW_GOES` 0.1: "move the elbow forward and it looks
like stabbing"), but the tip was still lifted by `strokeAt` as a mallet's is, straight up and pulled back toward the
shoulder. So it came nearer the elbow than the forearm and the stick reach; `holdStick` put the hand at the forearm's
length from the elbow, past the tip, and the stick drawn from the hand to the tip pointed back.

## The work

- The drummer's wind-up turns the stick up about the elbow where it strikes (`Drummer.swungUp`, `LIFT_TURN` 1 radian
  at a full stroke's lift): the tip keeps its distance from the elbow, so the hand can never land past it. `strokeAt`
  stays as the marimba uses it; the drummer takes its aim and its lift only.
- A burst after the change shows the sticks swing up about the elbow, no flip. Open: the maintainer's look live
  (whether the snapping seen on 2026-12-13 is gone, and whether a full stroke's wind-up, now steep, is too high).

## Acceptance

In slow frames of Wucht on the snare and the toms, the arm, the elbow and the stick move without a jump from frame
to frame; the maintainer sees no snapping live.

## History

- 2026-12-15: created.
