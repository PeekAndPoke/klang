# KLANG-00541: Live act: which way dependencies point, layers instead of cycles

> **Status (2026-12-16): IDEA.** Topic 8 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today (counted 2026-12-16, imports between the live act's packages)

- `stage` imports `lights` 30 times, `lights` imports `stage` 11 times.
- `stage` and `theatre` import each other (12 and 6).
- `band` and `camera` import each other (6 and 19).
- Two hubs know nearly everything: `band/notstrom/Notstrom.kt` (74 imports from the live act) and `LiveAct.kt` (44).

## Before the round

The misplaced types are moved and `Notstrom.kt` is split in KLANG-00549 (a cleanup, no decision). It leaves here
the count after the moves and the list of the knots that are real.

## Questions for the round

- Layers that only depend downward, for example: time and the song, the analysis, the band, the stage and the lands,
  the lights, the camera, the frame. Which layer each package is in.
- How the upward talk goes once the cycles are cut (topic 6, KLANG-00539).
- A check that keeps the layers (a spec reading the imports, or a module boundary), kept plain ("complexity is the
  enemy", CLAUDE.md).

## History

- 2026-12-16: created.
