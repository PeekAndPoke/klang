# KLANG-00554: live act cheaper: the peaks

> **Status (2026-12-17): IN PROGRESS.**
>
> **Part of:** KLANG-00551 (live act the picture made cheaper: every way to save, and what is done)

## Why this exists

The maintainer's MacBook Pro M5 falls from 120 to about 60 fps here. 11.5 ms with everything else left out on the first table. Thirteen rings of ridges and a ground, each ridge's outline and face from noise (the crags, the gullies), the far ones behind the near ones.

The ways to save are numbered in KLANG-00551.

## Decide before implementing

- Which of the ways below, by the Macs' tables (`?bench`, KLANG-00493).

## The work

- 9 first: the rings overdraw each other from back to front; drawn front to back with the depth test a far ring's face is not shaded where a near one covers it.
- 1: the gullies and the crags never move: a ring's relief baked.
- 5: the far ranges need no fine gullies.
- 10: in the mirror the faces without gullies.

## Acceptance

- The peaks at the screen's rate on both Macs by the measuring run, and no worse to look at by stills, the maintainer's word.

## Measured

2026-12-17, `?bench=peaks` on the Linux machine (1600 x 900), the column "all four": 12.0 ms. With the ridges left
out 8.6 (what the closed wall costs: the ground is as good as free); with the ground left out 14.4 (the ground's
depth hides ridges). So the land's whole cost is the ridges' twelve rings lying over each other: a pixel pays for
the outline of every ring that stands on it, the hidden ones and the sky above each outline too. The draw order is
read from the code now: one draw, far to near, see-through, no depth written (`FarDraw.OVER`).

- Ways 3 and 5 on the faces' relief (in, 2026-12-17): no gain measured (12.0 before and after); the gullies a
  little crisper. The relief is not where the time goes.
- Measured with flat faces (11.0) and with a trivial outline (9.7): of the ridges' 3.4 ms the outline was 2.3, the
  faces 1.0.
- Way 1 on the outlines (in, 2026-12-17): every ring's outline in a picture made once (`Peaks.Outlines`), a pixel
  looks it up: 12.0 to 10.2 ms, the picture the same (under 0.04% of the pixels differ). Reviewed, one clean round.
- Way 9 in part (in, 2026-12-17): a card's top edge lies just over its outline: 10.2 to 9.4 ms, the picture the same.
  On the MacBook Pro M5 the maintainer saw 100 to 120 fps before this step (60 before the day's work).
- Still open, way 9, the rest (a ring hidden behind a nearer one): each ring's card fitted to its outline (no sky above it), and its inside drawn solid, near to far,
  writing depth, so a hidden ring is not worked out.

## History

- 2026-12-17: created.
- 2026-12-17: IN PROGRESS.
