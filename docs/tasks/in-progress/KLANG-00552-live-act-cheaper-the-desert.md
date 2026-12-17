# KLANG-00552: live act cheaper: the desert

> **Status (2026-12-17): IN PROGRESS.** 
>
> **Part of:** KLANG-00551 (live act the picture made cheaper: every way to save, and what is done)

## Why this exists

The sand works out the dunes' height three times for every pixel since 2026-12-17 (about 55 noise lookups), which took the steps off the crests. On the first table it is the most costly land: 15.3 ms with everything else left out, where the spaceship has 8.5.

The ways to save are numbered in KLANG-00551.

## Decide before implementing

- Which of the ways below, by the Macs' tables (`?bench`, KLANG-00493).

## The work

- 3 and 5 first (the slope from one evaluation, layers left out by distance): small, and about a quarter of the cost should be left.
- 1 (the dunes baked into nested textures) if that is not enough: the dunes never move.
- 10: in the mirror the slope by the mesh's corners, as before 2026-12-17.
- The statue, the temple and the pyramids are few triangles; the cape moves and stays live.

## Acceptance

- The desert at the screen's rate on both Macs by the measuring run, and no worse to look at by stills, the maintainer's word.

## Done

2026-12-17, measured with `?bench=desert` on the Linux machine (1600 x 900), the column "all four" (half the
pixels, no mirror, low shadows, no fog), where the land's own cost shows best: 15.2 ms before, 11.4 ms after; the
spaceship, the cheapest land, has 8.5 there. So the sand's own cost fell from about 6.7 to about 2.9 ms.

- Way 3, in: the slope in closed form with the height (`vDuneSlope`), about 15 noise lookups a pixel for 55.
- Way 5, in: each size of dune only where it has any height.
- Way 10, in: in the mirror the slope by the mesh's corners.
- Way 3's other form (one height and the card's differences), tried and dropped: teeth along the crests.

Open: the Macs' numbers; way 1 (the dunes baked) only if they ask for it.

## History

- 2026-12-17: created.
