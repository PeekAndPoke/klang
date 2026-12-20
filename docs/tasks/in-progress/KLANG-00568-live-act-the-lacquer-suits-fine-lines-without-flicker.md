# KLANG-00568: Live act: the lacquer suits' fine lines without flicker

> **Status (2026-12-20): IN PROGRESS.** The maintainer, 2026-12-20: the fine gold lines of the lacquer suits alias when the camera or the figure moves, most of all where they glow; keep them fine.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-20: "on Beben the fine lines alias quite a bit when the camera is moving or he is rocking left
and right", then: "try 1 and 2 and more samples per pixel. These are the main characters here, so they need to be as
good as possible. Cost is very well invested here, we would need to save elsewhere", and: "the aliassing is most
prominent when the lines glow in the glow-world". The lines stay as fine as they are.

## Decide before implementing

Nothing open: the maintainer chose the three measures.

## The work

- `klStripes` (`band/dress/Pattern.kt`, `INLAY_GLSL`): the lines' cover worked out exactly as the mean over the pixel's
  width, so a line thinner than a pixel is fainter by as much and crowded lines melt into their mean. The pixel's
  width is read from the angle round the body taken both ways (`stripes`), since each jumps on its own side.
- `klInlay` (`band/dress/Lacquer.kt`): the pattern at four places in each pixel, averaged.
- The gold is duller where its lines are fine on the screen (`GOLD_ROUGH_FINE`, `GOLD_FINE`), so a thin line's
  highlight does not sparkle.
- The instruments' ornaments (`klLine`) are as they were.

## Acceptance

The maintainer's look at the band in motion, in the glow world above all. Open for their eye: far away, where lines are
thinner than a pixel, the gold now carries its true mean and is some two to three times brighter than before (it
flickered between dark and bright there); a wide shot of the glow world glows more. Not measured: the frame rate.

## History

- 2026-12-20: created.
- 2026-12-20: built. Review: round 1 (opus high) one MAJOR (the pixel's width was misread where about a whole number
  of lines fall into a pixel, so the lines would still have sparkled there), fixed by the two angles; round 2 (opus
  xhigh) clean, its smaller points taken (the spec pins what `stripes` writes and the `klStripes` line; the unused
  `klNear` is gone). Mutation: no second angle, the larger width, one place instead of four, other edges of the dull
  gold, each killed by `LacquerSpec`.
