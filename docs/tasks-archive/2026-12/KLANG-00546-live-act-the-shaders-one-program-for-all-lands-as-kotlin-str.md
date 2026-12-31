# KLANG-00546: Live act: the shaders, one program for all lands as Kotlin strings

> **Status (2026-12-31): DONE.** built as step 3 of KLANG-00537 (2026-12-31)
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- The lands' shader source is a Kotlin string: `VISTA_GLSL` in `_vista_painting.kt` (some 500 lines, 35 functions),
  with every land's code in it (`vLand`, one branch per land), included whole into about sixteen shaders; `Fence.kt`
  patches three's material in `onBeforeCompile`. (`_around_painting.kt` is no shader: it paints on a canvas. Named
  wrongly here at first; corrected 2026-12-16.)
- A new land makes the shared source bigger, and a mistake in one land's part can break every land.

## Before the round

The source is split into one piece per land, unchanged when assembled, in KLANG-00550 (a cleanup, no decision).

## Questions for the round

- One program per land (compiled when the land first shows), shared pieces as small included chunks.
- How a shader is checked without a browser (it compiles only on the GPU today; the stills are the test).
- Goes with topic 4 (KLANG-00537, the vista framework).

## History

- 2026-12-16: created.

Noted by KLANG-00550 (2026-12-16): the GLSL comment in `vLand` (`stage/_vista_painting.kt`) still says each program
holds only its land's code. Every program's source holds all the lands' functions, only the call is behind the
`VISTA` define. The comment is part of the pinned source, so it was left; correct it with the first real edit there.

## What became of it (2026-12-31)

Built as step 3 of KLANG-00537: a land's code stands in its own programs only, after a shared head that names no land
(`VISTA_GLSL`); what differs in the sky comes from the land's sheet as defines. A program for each land, compiled ahead as before.
Without a browser `VistaSourceSpec` reads every program as text (all it uses stands before its use); a compile still needs the stills.
The wrong comment went with the switch.
- 2026-12-31: DONE. built as step 3 of KLANG-00537 (2026-12-31)
