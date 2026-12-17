# KLANG-00555: live act cheaper: the forest

> **Status (2026-12-17): IN PROGRESS.**
>
> **Part of:** KLANG-00551 (live act the picture made cheaper: every way to save, and what is done)

## Why this exists

The maintainer's MacBook Pro M5 falls from 120 to about 60 fps here; KLANG-00516 holds its history (9 fps as painted rings on the Mac mini, cards since). 10.7 ms with everything else left out on the first table.

The ways to save are numbered in KLANG-00551.

## Decide before implementing

- Which of the ways below, by the Macs' tables (`?bench`, KLANG-00493).

## The work

- 9 first: the trees' cards are see-through layers behind each other, each shaded in full (UNVERIFIED: read how
  the cards are drawn first).
- 1: a tree's picture baked once and drawn as a texture, if it is still worked out a pixel.
- 10: fewer cards in the mirror.

## Acceptance

- The forest at the screen's rate on both Macs by the measuring run, and no worse to look at by stills, the maintainer's word.

## Measured

2026-12-17, `?bench=forest` on the Linux machine (1600 x 900), the column "all four": 10.7 ms.

- Way 4 (in, 2026-12-17): a stem's own numbers worked out at its card's corners, not at every pixel (20 random
  numbers a pixel a card less): 10.0 ms, the picture the same to the pixel (six stills).
- Read from the code: 8 ranks of stems and 14 of conifers, one draw far to near, see-through, no depth written; a
  stem's card is three times as wide as its cell, so some 20 cards lie on a pixel behind the stage.
- Open: the same for a conifer's own numbers; way 9 (narrower cards, the far ranks as one band).

## History

- 2026-12-17: created.
- 2026-12-17: IN PROGRESS.
