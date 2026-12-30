# KLANG-00574: Live act: muscle fibres on the suits, by the surface's normals

> **Status (2026-12-30): IN PROGRESS.** A trial, on at 0.5 by default (`?fibres=0` to 2); the maintainer to judge.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-30: "Would it be possible to use the normals on the suites to "draw" muscle fibers, like in these
anatomy exhibitions? Configurable by strength".

## The work

- [x] A map of 45 muscles a side (`band/dress/Muscles.kt`), put on each body by its joints, the ends on its skin; the
  shader bends the lacquer's normals into fibres along them and grooves between them.
- [ ] The maintainer's word: yes or no, how strong, for everybody or each player their own.
- [ ] If yes: cheaper. It costs some 2 ms a frame on the development machine; which muscle is nearest does not change
  and can be made once. Then the Mac mini.

## Acceptance

- The Mac mini keeps 60 fps with the strength the maintainer chose.

## History

- 2026-12-30: created; the trial built; on by default for the maintainer's next deploy, at their
  word. Three review rounds (the last clean); the kept machine tests are taken anew (`StoredTest` 10).
