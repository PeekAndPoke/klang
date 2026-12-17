# KLANG-00558: live act cheaper: the theatre itself, its mirror, shadows, fog, crowd and band

> **Status (2026-12-17): NOT STARTED.** 
>
> **Part of:** KLANG-00551 (live act the picture made cheaper: every way to save, and what is done)

## Why this exists

On the first table the closed wall alone costs 17.5 ms as it is and 8.6 with half the pixels, no mirror, low shadows and no fog: the theatre's own parts are more than any land. The mirror is the largest (about 6 ms). KLANG-00493 has the list from November (the figures in the shadow passes, the shadow-casting lamps, the transparent layers).

The ways to save are numbered in KLANG-00551.

## Decide before implementing

- Which of the ways below, by the Macs' tables (`?bench`, KLANG-00493).

## The work

- The measuring run cannot leave out the crowd, the band or the theatre one by one yet: add those cuts first.
- 10 and 2: the mirror with cheaper programs and the land in it as a panorama (the maintainer, 2026-12-17). The panorama waits for the architecture round.
- KLANG-00493's items 4 and 5 (a coarse stand-in of the figures for the shadows, fewer or smaller shadow maps) need their measurements first.

## Acceptance

- The theatre itself at the screen's rate on both Macs by the measuring run, and no worse to look at by stills, the maintainer's word.

## History

- 2026-12-17: created.
