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

## History

- 2026-12-17: created.
