# KLANG-00546: Live act: the shaders, one program for all lands as Kotlin strings

> **Status (2026-12-16): IDEA.** Topic 13 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- The painting shaders are Kotlin strings: `_around_painting.kt` (about 1100 lines), `_vista_painting.kt` (about 750).
  All lands share one program (`vLand`, one branch per land); `Fence.kt` patches three's material in `onBeforeCompile`.
- A new land makes the shared program bigger, and a mistake in one land's part can break every land.

## Questions for the round

- One program per land (compiled when the land first shows), shared pieces as small included chunks.
- How a shader is checked without a browser (it compiles only on the GPU today; the stills are the test).
- Goes with topic 4 (KLANG-00537, the vista framework).

## History

- 2026-12-16: created.
