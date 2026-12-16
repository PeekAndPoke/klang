# KLANG-00531: Live act: the audience in front dances less far from its place

> **Status (2026-12-16): IDEA.** 
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "the audience in front is "dancing" a little too much... they move too far of their
"position"". The crowd otherwise stays as it is (`klangviz/MEMORY.md`, decisions in force).

## Decide before implementing

## The work

1. Find how far the front rows' dancers move from their place (`theatre/Crowd.kt` and its dance) and bring it in, so
   they dance on the spot; the rest of the crowd unchanged.
2. A burst of frames before and after; the maintainer's live look.

## Acceptance

- The front rows dance about their places, no longer drifting off them.

## History

- 2026-12-16: created.
