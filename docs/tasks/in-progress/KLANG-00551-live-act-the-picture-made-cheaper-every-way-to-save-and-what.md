# KLANG-00551: live act the picture made cheaper: every way to save, and what is done

> **Status (2026-12-17): IN PROGRESS.** 
>
> **Part of:** KLANG-00493 (notstrom performance: the costs of a frame, ranked, and how to measure them)

## Why this exists

The maintainer (2026-12-17), after a MacBook Pro M5 fell from 120 to about 60 fps in the peaks and the forest:
"Wherever we can save on performance". And on which ways to take: "We should precalculate whatever can be
precalculated. In the mirror (which anyway has a 'bumpy' surface) the cheaper version is fully enough. Maybe for
the mirror your idea 2. draw as panorama would also be a fit. And then the obvious ones... avoid overdraw if
possible".

KLANG-00493 holds the frame's costs as they were ranked in November and the measuring run (`?bench`). This ticket
holds every way to save that we see, which of them the maintainer chose, and what is done. Each land has a ticket
of its own: KLANG-00552 (the desert), KLANG-00553 (the sea), KLANG-00554 (the peaks), KLANG-00555 (the forest),
KLANG-00556 (the abbey), KLANG-00557 (the spaceship); the theatre itself is KLANG-00558.

## Decide before implementing

- **The order** (agreed 2026-12-17): what needs no restructuring now; what changes how the frame is put together
  after the architecture round (KLANG-00534, the frame's order is KLANG-00543). The list below says which is which.
- **Every saving is written where the thing is drawn** (the maintainer, 2026-12-17: "it is also important to
  mention the optimizations in the code as comments, so that a later session sees what is already tried /
  implemented. In the code of each land i mean... or any other 'thing' that is rendered"): the class of a land, or
  of anything else that is drawn, carries a paragraph "Cost" in its KDoc: which of the ways below are in, which
  were tried and dropped and why, each with its date and this ticket's number for the way.
- **The Macs' tables** (`?bench` on the MacBook Pro M5 and the Mac mini) decide the order within "now". Until they
  are here, the first table (this Linux machine, KLANG-00493) is all there is, and it is a trial of the tool.

## The work

The ways to save, written for a land's ground (the desert's sand was the example) but each holds for any land.
"Now": needs no restructuring. "After": changes how the frame is put together.

**Work it out once, not every frame** (the maintainer: "precalculate whatever can be precalculated")

1. **Bake what never moves into a texture** (a ground's height and slope, a rock face's relief): one read a pixel
   in place of dozens of noise lookups. Two or three nested textures where the land reaches far (fine near the
   stage, coarse far out). Now.
2. **The whole land drawn into a panorama and used again**: a land is more than 100 m away, so it hardly shifts
   when the camera moves a few metres; redrawn when the camera has moved far enough, or a few times a second for
   what moves (water, the cape, sand in the air). After. The maintainer: maybe a fit for the mirror first.

**Less work a pixel**

3. **The slope from one evaluation**: in closed form with the height, or one exact height and the card's own
   differences across neighbouring pixels. Now.
4. **Cheaper noise**: a read from a small noise texture in place of the computed noise; every land uses the same
   noise. Now.
5. **Layers left out by distance**: far pixels need no small detail, near pixels no skyline. Now.
6. **The slowly changing parts shared** between the evaluations of one pixel. Now; loses a little accuracy.
7. **A simpler shape** (fewer layers of noise). Now; seen.

**Fewer pixels shaded**

8. **The land at half resolution**, scaled up: a land is hazy and far. After.
9. **No overdraw** (the maintainer: "avoid overdraw if possible"): the land is shaded and then covered by the
   band, the fence's posts and the floor. Draw it after the stage, with the depth test. After, unless a land's
   own things overdraw each other (the forest's cards, the peaks' rings), which is now.
10. **A cheaper version in the mirror** (the maintainer: "the cheaper version is fully enough"): the mirror draws
    the land a second time, on a bumpy surface. Now where a land's program can be told it is drawn for the mirror.

**The work moved elsewhere**

11. **A finer mesh where it is needed**, and the slope by the mesh's corners. Now.
12. **By the picture's quality**: the costly path only at High. Now.

Done so far: the measuring run; the desert's sand (KLANG-00552: ways 3, 5 and 10, its own cost from about 6.7 to
about 2.9 ms on the Linux machine). Each land's ticket says which of these fit it.

## Acceptance

- Every land runs at the screen's rate on the MacBook Pro M5 (120) and on the Mac mini (60, the baseline), by the
  measuring run's table before and after.
- No land looks worse for it at the total and the stadium view, by stills before and after, the maintainer's word.

## History

- 2026-12-17: created.
- 2026-12-17: the maintainer's figures from the Mac mini (quality high, 1x): forest 60 fps behind the theatre, 55
  behind the band; desert 60; space 60; peaks 60 behind the theatre, 55 behind the band. "So almost there": the
  forest and the peaks behind the band are what is left under the 60 fps baseline.
