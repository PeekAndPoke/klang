# KLANG-00550: Live act cleanup: the vista shader split into one piece per land

> **Status (2026-12-16): DONE.** one piece per land, the source byte-identical; blind review clean
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## How to read this ticket

One of the five cleanups that come before the live act's architecture round (KLANG-00534). They need no architecture
decision and decide none: each only puts what is there in order, so the big changes touch less.

**The proposals below are proposals.** They come from a first look at the code (2026-12-16), not from doing the work.
The agent who does it is free to overrule any of them where the code says otherwise, with a line in this ticket's
History saying what was done instead and why. What is not open: the aim, what is out of scope, and the acceptance.

The rules all five share:

- **Nothing seen on stage changes.** No value, no timing, no look. A change that would alter the show is a find for
  the maintainer, not part of the cleanup.
- Proof: the specs stay green with their expectations unchanged, and stills of the show frozen (`?t=`, a fixed
  `?seed=`) before and after are the same to the eye, two per land (front and stadium; `klangviz/ref/shots.md`),
  under the GPU lock.
- One reviewed commit per step (`/review-loop`); the checkout is shared, so commit by paths and leave alone any file
  that holds someone else's uncommitted change.
- Order: KLANG-00548 (the test rig), KLANG-00544 (traits and arrangement), KLANG-00549 (moves and cycles),
  KLANG-00547 (switches), KLANG-00550 (the vista shader). Each stands alone; the rig first, as the net under the rest.

## Why this exists

All lands share one piece of shader source, `VISTA_GLSL`: some 500 lines of GLSL in a Kotlin string, with every
land's code in it, included whole into about sixteen shaders. Each new land makes it longer, a slip in one land's
part can break the compile of every land, and a land's code is spread over its own file and this one.

The easy half of topic 13 (KLANG-00546, the shaders): putting each land's piece with its land, with the assembled
source unchanged. Whether each land gets a program of its own is decided there and with the vista framework
(KLANG-00537), not here.

## What is there today

`stage/_vista_painting.kt` (741 lines):

- Measures of the lands as Kotlin constants: the plateau and the cliffs (`PLATEAU`, `CLIFF_BEHIND`, `CLIFF_R`,
  `BACK_R`), the sea's shore (`SHORE_*`), space (`DOME`, `RIBS`, `RIB`, `CROWN`, `SPACE_DECK`, `DOME_HIGH`,
  `SUN_RAY`, `SUN_LIGHT`, `PLANET`, `METEOR`), `floorEdge(look)`.
- Small shared chunks: `FLOOR_EDGE_GLSL`, `SHORE_GLSL`, `NOISE_GLSL`, `SURF_GLSL`.
- `VISTA_GLSL` (from line 225 to the end), 35 functions:
  - shared: `vHash`, `vNoise`, `vFbm`, `vistaOpen`, `vCover`, `vMisty`, `vTheatreFloor`, `vFloorBeyond`, `vSky`,
    `vShape`, `vSun`, `vRound`, `vFog`, `vWater`;
  - the peaks: `vPeaksLand`; the sea: `vSeaLand` (with `vSeaSurf` and the shore's); the forest: `vWoodFar`,
    `vWoodGround`, `vStem`, `vFir`, `vFirCard`, `vForestLand`; space: `vStarLayer`, `vPlanet`, `vMeteor`,
    `vSpaceLand`; the abbey: `vAbbeyMist`, `vAbbeyLand`; the desert: `vDesertLand`;
  - the switch between them: `vLand`.
- Who includes `VISTA_GLSL` whole: `FarScene.kt`, `PlaceBand.kt`, `Peaks.kt` (2), `Sea.kt` (4), `Desert.kt` (3),
  `Wood.kt` (2), `Abbey.kt` (2). Space has no file of its own: its pass draws it whole.

(`stage/_around_painting.kt`, 1095 lines, is not a shader: it paints the surroundings on a canvas. Not part of this
ticket.)

## The aim

Each land's GLSL and its measures sit with the land; the shared part is small and named; `VISTA_GLSL` is put
together from the pieces and is, character for character, what it was.

## Proposal (free to overrule)

1. **Pin the source first** (scaffolding, goes when the split is done): before touching anything, keep the
   assembled `VISTA_GLSL` (after Kotlin's interpolation) as a string or a hash; after each step the assembled source
   must equal it exactly. That proves "no change" without a render.
2. **Cut along the lands.** A piece per land (`SEA_GLSL`, `PEAKS_GLSL`, `WOOD_GLSL`, `SPACE_GLSL`, `ABBEY_GLSL`,
   `DESERT_GLSL`) next to its land: in the land's file, or in a helper file beside it (`_sea_painting.kt`, the
   underscore names the directory already uses) where the land's file is long enough. A file for space
   (`Space.kt` or `_space_painting.kt`), which has none.
3. **The shared part** (noise, sky, sun, fog, cover, water, the theatre's floor) stays in `_vista_painting.kt` as
   one named piece, and `VISTA_GLSL` becomes that piece, the lands' pieces in today's order, and `vLand`. GLSL wants
   a function before its use: keep the order, and if a land's function is used by another land's (check `vWater`,
   `vFog`), it is shared and stays shared.
4. **The measures move with their land**: the shore's with the sea, the dome's with space; the plateau and the
   cliffs stay shared.
5. **Stills last**, two per land (front and stadium), to see that the lands compile and look as before.

## Not in scope

- A program per land, compiling a land when it first shows, including less in each shader (all KLANG-00546).
- Any change of a formula, a constant or a look.
- The other shaders (`GroundFog`, `StoneTheatre`, `Fence`, `MirrorFloor`).

## Acceptance

- The assembled `VISTA_GLSL` is identical to the pinned one at the end (the pin is then removed, and the History
  says it held).
- Each land's GLSL and measures are in or beside the land's file; `_vista_painting.kt` holds only what is shared
  and the assembly.
- `klangviz/ref/scenery.md` ("How it is drawn", "A new land: ...") names where a land's piece lives.
- Stills of every land, front and stadium, look as before.

## History

- 2026-12-16: created.
- 2026-12-16: IN PROGRESS.
- 2026-12-16: split. `VISTA_GLSL` is put together in `stage/_vista_painting.kt` from `VISTA_COMMON_GLSL` (the head:
  uniforms, toolbox, noise, `vistaOpen`, `vCover`, `vMisty`, the floor's edge, the shore, the theatre's floor, `vSky`,
  `vShape`, `vSun`, `vRound`), one piece per land in today's order (`VISTA_PEAKS_GLSL`, `VISTA_SEA_GLSL`,
  `VISTA_FOREST_GLSL`, `VISTA_SPACE_GLSL`, `VISTA_ABBEY_GLSL`, `VISTA_DESERT_GLSL`, each in `_vista_<land>.kt`) and
  `VISTA_SWITCH_GLSL` (`vLand`), one raw string template. The sea's measures (the waves, the surf, the shore with
  `SHORE_GLSL`) moved to `_vista_sea.kt`, space's (the dome, the rays, the planet, the meteor) to `_vista_space.kt`;
  the plateau and the cliffs, `FLOOR_EDGE_GLSL`, `floorEdge` and `NOISE_GLSL` stayed shared.
- 2026-12-16: the pin held. Captured without a GPU: a scaffolding jsTest printed each source as it is built (Kotlin's
  interpolation done) and the bytes were compared outside. Variants: `VISTA_GLSL` is one string (the land is chosen
  by three.js's `VISTA` define, which is not part of it), so one capture of it, plus `NOISE_GLSL`, `FLOOR_EDGE_GLSL`,
  `SHORE_GLSL` and every shader string reachable from a test that includes them (`Peaks.GROUND_VERTEX`,
  `GROUND_FRAGMENT`, `RIDGE_FRAGMENT`, `Desert.SAND_VERTEX`, `SAND_FRAGMENT`, `STONE_FRAGMENT`, `CLOTH_FRAGMENT`,
  `Wood.CARD_FRAGMENT`, `SHAFT_FRAGMENT`, `Abbey.HILLS_FRAGMENT`, `RUIN_FRAGMENT`, `FarScene.FRAGMENT`): 16, all
  byte-identical before and after. SHA-256 of `VISTA_GLSL` (34648 bytes) before and after
  `6770368c485cddf53b103ea27ef5d7f8c6bf9a9d3684d66ce3cf335129a22f47`; `NOISE_GLSL` `fc89a594...`, `FLOOR_EDGE_GLSL`
  `4143c7dc...`, `SHORE_GLSL` `7830af07...`, the others likewise unchanged. Not captured: the private strings of
  `Sea`, `PlaceBand` and `Fence`, which only interpolate the pieces above and were not edited. The capture spec
  (scaffolding) went in this change.
- 2026-12-16: kept, a check for the future: `jsTest/.../VistaSourceSpec.kt` (every land of `VistaLook.LANDS` has one
  branch in the switch; the function each branch calls is defined once, before the switch; no function is defined
  twice in the assembled source). It reads no formula, so it stays green through any edit of a land's GLSL.
  Mutation-checked (four mutants, all killed for the reason named).
- 2026-12-16: overruled from the proposal: the pieces are named `VISTA_<LAND>_GLSL`, not `SEA_GLSL` and the like
  (`Peaks` already has a `PEAKS_GLSL` of its own in its companion: two declarations of one name would mislead),
  and each sits in a helper file beside its land (`_vista_<land>.kt`), not in the land's file: the same shape for
  every land, space included, and the land's files untouched. `SHORE_GLSL`, `vRound` and the `uWoodEyes` uniform stay
  where they stood in the head (the sea's and the forest's, but moving them would change the order and the source).
  The unused `kotlin.math.floor` import went. Stills (step 5) are the coordinator's.
- 2026-12-16: blind review clean; the reviewer proved the byte identity on its own (the Kotlin strings evaluated as
  text, HEAD against the tree, and the compiled JS read for the order the files' constants are set in). Applied
  after it: `VistaSourceSpec` now also holds that the switch closes the source and that a kind calls its own land's
  function (the two mutants the reviewer had surviving). `ref/scenery.md` no longer says a program holds only its
  land's code: its source holds every land's functions, only the call is chosen.
- 2026-12-16: DONE. one piece per land, the source byte-identical; blind review clean
