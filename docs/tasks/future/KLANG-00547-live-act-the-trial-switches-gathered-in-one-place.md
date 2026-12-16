# KLANG-00547: Live act: the trial switches, gathered in one place

> **Status (2026-12-16): IDEA.** Topic 14 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- The address switches (`Switch`, `Switches`: `?seed=`, `?t=`, `?vista=`, `?view=` and many more) are read in 22
  files, 15 times in `Stage.kt` alone. Very useful for stills and trials; they run through the show itself.

## Questions for the round

- One place that reads the switches and hands each part its settings as plain values; the parts never see the
  address.
- Which switches are the show's own settings (a concert's choices, KLANG-00535) and which are trial tools.

## History

- 2026-12-16: created.
