# KLANG-00554: live act cheaper: the peaks

> **Status (2026-12-17): NOT STARTED.** 
>
> **Part of:** KLANG-00551 (live act the picture made cheaper: every way to save, and what is done)

## Why this exists

The maintainer's MacBook Pro M5 falls from 120 to about 60 fps here. 11.5 ms with everything else left out on the first table. Thirteen rings of ridges and a ground, each ridge's outline and face from noise (the crags, the gullies), the far ones behind the near ones.

The ways to save are numbered in KLANG-00551.

## Decide before implementing

- Which of the ways below, by the Macs' tables (`?bench`, KLANG-00493).

## The work

- 9 first: the rings overdraw each other from back to front (UNVERIFIED: read the draw order first); drawn front to back with the depth test a far ring's face is not shaded where a near one covers it.
- 1: the gullies and the crags never move: a ring's relief baked.
- 5: the far ranges need no fine gullies.
- 10: in the mirror the faces without gullies.

## Acceptance

- The peaks at the screen's rate on both Macs by the measuring run, and no worse to look at by stills, the maintainer's word.

## History

- 2026-12-17: created.
