# KLANG-00543: Live act: the order of a frame, who reads what when

> **Status (2026-12-16): IDEA.** Topic 10 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- `LiveAct.frame()` and `Stage` call every part in turn; the order is in the code, not written down. Who reads a value
  another part has already changed this frame, and who reads last frame's, is implicit.

## Questions for the round

- The phases of a frame, named (for example: the time, the song's events, the decisions, the bodies, the world, the
  lights, the camera, the drawing), and what each may read and write.
- How it meets topic 6 (KLANG-00539) and the layers (topic 8, KLANG-00541).

## History

- 2026-12-16: created.
