# KLANG-00507: a snapped note leaves a sliver outside it that press and ply turn into an extra note

> **Status (2026-12-09): NOT SCHEDULED.** Follow-up of KLANG-00506 review round 2: the maintainer shipped KLANG-00506
> with this class open.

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

## Acceptance

- Every case of the table meets the law.
- The invariant "every part lies inside its whole" holds over the battery.
- KLANG-00506's battery, songs and render stay as they are.

## History

- 2026-12-09: created from KLANG-00506 review round 2 (the maintainer: ship KLANG-00506, this class as a follow-up).
