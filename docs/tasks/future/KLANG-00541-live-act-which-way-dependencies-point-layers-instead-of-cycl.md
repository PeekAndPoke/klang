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

The misplaced types are moved in KLANG-00549 (a cleanup, no decision); `Notstrom.kt` stayed one class (below).
It leaves here the count after the moves and the list of the knots that are real.

### After the moves (counted 2026-12-16, KLANG-00549)

Imports between the five packages, by the one-liner in KLANG-00549 (before the moves in brackets):

| From | To |
|------|----|
| `band` | `camera` 7 (7), `lights` 4 (4), `theatre` 3 (3), `stage` 1 (1) |
| `camera` | `band` 21 (21), `theatre` 1 (1), `stage` 1 (1) |
| `lights` | none of them (`stage` 11) |
| `stage` | `lights` 35 (30), `theatre` 14 (12), `band` 4 (4), `camera` 2 (2) |
| `theatre` | `lights` 4 (4), `stage` 3 (6) |

The cycles left, each a real knot (what imports what):

1. **`theatre` and `stage`** (14 one way, 3 back): `theatre/NightSky.kt` reads `Stage.FAR` (how far the sky stands);
   `theatre/Water.kt` reads `StageEdge` and `STAGE_EDGE_GLSL` (the pond lies round the stage's round edge). The
   stage builds the theatre (`Stage.kt`: `Crowd`, `NightSky`, `CrowdPlaces`, `TheatreLook`), and the lands' paintings
   read `Sky` and `TheatreTiers`.
2. **`band` and `camera`** (21 one way, 7 back): the band looks at the camera and keeps in its frame:
   `band/instruments/trumpet/Stroller.kt` (`HOME`, `TOTAL_DRIFT_Y`, `TOTAL_DRIFT_Z`: the stroll stays in the
   total), `TrumpetPlayer.kt` and `band/instruments/strings/StringStroller.kt` (`HOME`: where the camera is, and
   `LOOK_BARS`: a look's length, to keep a stroll out of it), and `band/Arrangement.kt` (`Orbit`: the camera's arcs
   on the stage plot, KLANG-00544).
3. **`stage` and `band`** (4 one way, 1 back): the wall wears the band's cloth patterns (`stage/Wall.kt`:
   `ClothPattern`, `jsText`), `Stage.kt` reads `dressLevel`, the riser glows in the drums' colour
   (`stage/Riser.kt`: `DRUM_GLOW_COLOR`); back, `band/dress/ShadowEyes.kt` reads `Fence.ORDER` and
   `Fence.HAZE_BEFORE` (the order things are drawn in).
4. **`stage` and `camera`** (2 one way, 1 back): `Stage.kt` reads `TOTAL_FROM` and `stage/_around_painting.kt`
   `REVERSE` (where the camera stands); back, `camera/View.kt` reads `Fence.ORDER`.

No cycle, one way only: `band` reads `theatre` (`CrowdLight`, `CrowdPlaces`) and `lights`; `camera` reads `theatre`
(`Sky`); `theatre` reads `lights` (`SkyColors`). The draw order (`Fence.ORDER`) behind two of the knots is one
shared measure, perhaps a place of its own.

The hub `band/notstrom/Notstrom.kt` stays one class (957 lines): each of its concerns (the players per seat, the
changeover, the looks' wiring, the frame) reads its private state, so it splits only with a decision on how they
talk (KLANG-00539) and the order of a frame (KLANG-00543). `LiveAct.kt` the same.

## Questions for the round

- Layers that only depend downward, for example: time and the song, the analysis, the band, the stage and the lands,
  the lights, the camera, the frame. Which layer each package is in.
- How the upward talk goes once the cycles are cut (topic 6, KLANG-00539).
- A check that keeps the layers (a spec reading the imports, or a module boundary), kept plain ("complexity is the
  enemy", CLAUDE.md).

## History

- 2026-12-16: created.
- 2026-12-16: the count after the moves and the knots left, from KLANG-00549.
