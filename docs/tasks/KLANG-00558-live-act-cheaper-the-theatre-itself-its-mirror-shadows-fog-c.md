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

## Measured 2026-12-17: where the frame's time goes

On the Linux machine, 1600 by 900, `?bench`, after the lands' savings and the wider fence. Ms a frame to the end
("as it is", "no mirror", "all four"): desert 18.0, 14.5, 10.9; peaks 19.3, 13.3, 9.6; forest 17.4, 12.5, 9.1;
sea 17.7, 12.6, 9.4; abbey 18.5, 11.5, 8.7; spaceship 16.5, 11.5, 8.4. The first step of a page's run reads some
3 ms too high (the browser still warming up).

- **The lands are no longer the cost.** Every land is within 3 ms of the spaceship, which draws no far land.
- **About half of the frame is the processor's, not the card's.** The bench now says it (the `cpu` line below each
  land): forest 8 to 10 ms of 17, with no mirror 5, with all four cuts 4.7.
- **The processor's time is draw calls**: about 780 a frame for some 110 things, because each is drawn up to six
  times: the picture, the four lamps that cast shadows (64 casters each), the mirror. 147 programs. The band's six
  figures are 130,000 triangles, drawn in every one of those passes.
- **The mirror**: 5 ms of the frame in every land, 3 of them the processor's (the scene handed over a second time).
  In it the crowd costs nothing to speak of, the fence with the land and the haze behind it 2 to 3 ms.
- **No single part dominates**: the frame without the band, the crowd, the theatre, the fence or the instruments is
  at most 1 ms cheaper each.

Tried and taken back: the land in the mirror at half its size each way. No gain that could be measured, since the
land in the mirror was not the cost.

Ways from here, none started (each needs the maintainer's word where it touches the look):

1. Fewer things to hand over: the instruments, their stands and the drum kit are some 60 small meshes, most of them
   still; one mesh for each group that shares a material and does not move saves a call in all six passes.
2. Fewer shadow passes: which of the four casting lamps' shadows are seen at all, and whether small things (stands,
   posts) need to cast in every one.
3. The mirror draws less: only what stands on the stage near the floor is seen sharp in it.
4. The frame's order (KLANG-00543), in the architecture round.

## Acceptance

- The theatre itself at the screen's rate on both Macs by the measuring run, and no worse to look at by stills, the maintainer's word.

## History

- 2026-12-17: created.
