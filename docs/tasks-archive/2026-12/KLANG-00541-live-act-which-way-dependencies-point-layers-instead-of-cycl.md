# KLANG-00541: Live act: which way dependencies point, layers instead of cycles

> **Status (2026-12-18): DONE.** Topic 8 of the architecture round (KLANG-00534). The layers are decided (below, "The decision"); steps 1 and 2 are built. The two hubs stay one class each until KLANG-00543 and KLANG-00539 are built.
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

## The decision (2026-12-18)

The maintainer, 2026-12-18, on the open questions of bucket A: "ok please go ahead then in the proposed order.
Should you encounter anything 'unforeseen' please let me know". So the coordinator decides within the plan and
reports what was not foreseen.

**Layers, each reading only what stands before it in this list:**

1. the helpers (today's root files that are no hub: `Three`, `LiveActMath`, `Switch`, `Show`, `Follower`, ...)
2. `song`, `sound`, `triggers`
3. the shared measures: what several packages must agree on and none of them owns (how far the sky stands, the
   stage's round edge, the order things are drawn in, where the camera stands and how long a look is)
4. `lights`
5. `theatre`
6. `band` (with `hands`, `walk`)
7. `stage`
8. `camera`
9. `meet`, `scores`
10. the hub (`LiveAct.kt` and what it alone needs: `Score`, `Trials`, `PicturePreset`, `Bench`, ...)

**How the cycles are cut:** by moving a shared measure down to layer 3, never by a new indirection (no interface,
no bus, no callback added for a cycle's sake). `stage` stands above `band`, since the wall wears the band's cloth
and the riser glows in the drums' colour; `camera` stands above both, since it looks at them.

**The check:** one spec that reads the imports of the live act's main sources and fails on an import that points
upward. A check for the future.

**Steps:** (1) the measures move and cycles 1 to 5 of the fact sheet are cut, with the check, the root still
counted as it is; (2) the root's helpers and the hub are told apart (cycle 6), by a move or by the check's own list,
whichever is plainer once step 1 is in. The two hubs stay one class each until the frame's order (KLANG-00543) and
the lands' sheet (KLANG-00539) are built.

### Step 1, built (2026-12-18)

Cycles 1 to 4 are cut; cycle 5 (band and hands) stays inside the band's layer. The new package `measures` holds
`StageEdge` with its GLSL twin, the camera's places (`Placement`, `REVERSE`, `Ground`, `TOTAL_FROM`, `Orbit`,
`LOOK_BARS`, `Shot`, `HOME`, the total's drifts) and three measures that left their owners: `Stage.FAR` is now
`STAGE_FAR`, `Fence.ORDER` is `FENCE_ORDER`, `Fence.HAZE_BEFORE` is `FENCE_HAZE_BEFORE`. The check is `LayersSpec`
(`jvmTest`), shown red by an added upward import and by a swapped layer. One blind review round, clean. Stills
before and after differ only within the noise between two runs of one build.

Left for step 2: `files` has no layer yet (the band reads it once); `glsl()`, a number formatter for shader text,
came along into `measures` with the stage edge's file and belongs with the root's helpers.

### Step 2, built (2026-12-18)

The check judges the root package too, and no file left it: each root file has a layer by its name, in the same
list in `LayersSpec`, and an import of a root name counts as reading the file that declares it. The list as built,
bottom first (it departs from the decision's list in two places, by what the code reads: `Show.kt` is no helper,
since it reads `song` and `sound`; `Score.kt` stands below the scores, which read it):

1. `Three.kt`, `LiveActMath.kt`, `Follower.kt`, `Lead.kt`, `Oversampling.kt`, `ShowStep.kt`, `FrameCost.kt`,
   `Switch.kt`
2. `song`, `sound`, `triggers`, `files`
3. `Show.kt`
4. `measures`
5. `lights`
6. `theatre`
7. `band`, `hands`, `walk`
8. `stage`
9. `camera`
10. `Score.kt`
11. `meet`, `scores`
12. `LiveAct.kt`, `Picture.kt`, `ShowClock.kt`, `AudioFileTransport.kt`, `SongChanges.kt`, `Bench.kt`, `Trials.kt`,
    `PicturePreset.kt`

Two imports pointed up and were cut: the three picture qualities' `of(switches)` moved beside `PicturePreset`, which
they fall back to (as extensions on each companion, so a call reads as before), and `Stage` is handed the three
values it reads instead of all of `Trials`. `Switch.kt` lost sixteen imports it used only in KDoc; `glsl()` went to
the root's helpers. What the check cannot see: one root file using another, since they share a package. The first
review round found that a wildcard import passed unseen; an import the check cannot read now fails it.

## Fact sheet for the round (2026-12-17): the import matrix, the cycles, the hubs' state

Read from the code by an Opus worker for the round; a line marked UNVERIFIED was not read. Lines are as of
commit d800eb67c.

**How counted.** Lines matching `^import io.peekandpoke.klang.viz.liveact.<pkg>.` in main sources, as **files / lines**. "ROOT" is the package root (`LiveAct.kt`, `Three.kt`, `LiveActMath.kt`, `Switch.kt`, `Show.kt`, ...). No wildcard imports exist. A reference inside the same package needs no import, so it is not counted. There is no `scenery` package; scenery lives in `stage`.

**commonMain**
| From \ To | band | camera | lights | stage | theatre | song | sound | triggers | ROOT |
|---|---|---|---|---|---|---|---|---|---|
| band | . | 1/1 | | | 1/1 | 6/7 | | 7/8 | 17/30 |
| camera | 5/5 | . | | | | | | | 6/8 |
| lights | | | . | | | | | | 8/15 |
| stage | | | 5/8 | . | 2/2 | | | | 15/30 |
| theatre | | | | | . | | | | 3/4 |
| song | | | | | | . | | | 1/1 |
| sound | | | | | | 1/1 | . | | |
| triggers | | | | | | | | . | 3/4 |
| hands, walk, meet | hands 1/1, walk 1/2, meet 1/1 | | | | | | | | meet 1/1 |
| ROOT | 1/1 | 1/1 | 3/8 | 4/17 | | 1/1 | 1/2 | | . |

**jsMain**
| From \ To | band | camera | lights | stage | theatre | song | sound | triggers | hands | files | ROOT |
|---|---|---|---|---|---|---|---|---|---|---|---|
| band | . | 3/6 | 2/4 | 1/1 | 2/2 | 10/25 | | 7/8 | 1/2 | 1/1 | 29/122 |
| camera | 3/16 | . | | 1/1 | 1/1 | | | | | | 3/12 |
| lights | | | . | | | | | | | | 1/4 |
| stage | 3/4 | 2/2 | 6/27 | . | 6/13 | | | | | | 22/54 |
| theatre | | | 4/4 | 2/3 | . | | | | | | 4/14 |
| scores | 3/29 | 2/7 | 3/3 | 2/2 | | 3/4 | | 1/1 | | | 3/3 |
| hands | 3/16 | | | | | | | | . | | 3/9 |
| walk | 1/14 | | | | | | | | 1/2 | | 1/3 |
| meet | 3/15 | | 1/1 | 2/3 | | | | | | | 4/9 |
| ROOT | 2/17 | 2/3 | 4/7 | 2/12 | | | 4/10 | 1/1 | | 1/1 | . |

**Line totals against the ticket.** These match the ticket except:
- stage -> theatre is now **15** lines (2 common + 13 js); the ticket says 14.
- The hubs: `LiveAct.kt` has 29 liveact imports (ticket: 44) and is 1183 lines. `Notstrom.kt` has 60 (ticket: 74) and is 966 lines (ticket: 957). The ticket's counting method is UNVERIFIED; it may have counted differently.

`lights` imports no other package except ROOT, so the ticket's claim holds. `song`, `sound` and `triggers` are leaves apart from ROOT. `scores` is imported by no other package.

### Cycles, and the symbols that cause each direction

1. **theatre <-> stage.** stage -> theatre: 8 files / 15 lines. theatre -> stage: 2 / 3. **The lighter side is theatre -> stage.**
   - theatre -> stage: `theatre/NightSky.kt:11` `Stage` (for `Stage.FAR`); `theatre/Water.kt:10-11` `STAGE_EDGE_GLSL`, `StageEdge`.
   - stage -> theatre: `LookVariants.kt:12` TheatreLook; `VistaLook.kt:11` TheatreLights; `PlaceBand.kt:9-10` NightSky, Sky; `Stage.kt:26-30` Crowd, CrowdPlaces, NightSky, TheatreLights, TheatreLook; `_around_painting.kt:10-11` Sky, TheatreTiers; `_vista_space.kt:8-9` Sky, TheatreTiers; `Fence.kt:18` TheatreTiers; `Wood.kt:9` TheatreTiers.
2. **band <-> camera.** camera -> band: 8 files / 21 lines. band -> camera: 4 / 7. **The lighter side is band -> camera.**
   - band -> camera: `band/Arrangement.kt:10` Orbit; `trumpet/Stroller.kt:12-14` HOME, TOTAL_DRIFT_Y, TOTAL_DRIFT_Z; `trumpet/TrumpetPlayer.kt:57` HOME; `strings/StringStroller.kt:22-23` HOME, LOOK_BARS.
3. **stage <-> band.** stage -> band: 3 / 4. band -> stage: 1 / 1. **The lighter side is band -> stage.**
   - stage -> band: `Wall.kt:8-9` ClothPattern, jsText; `Stage.kt:11` dressLevel (a global `var`, `band/dress/Pattern.kt:29`, written at S:725); `Riser.kt:9` DRUM_GLOW_COLOR.
   - band -> stage: `band/dress/ShadowEyes.kt:13` Fence (`Fence.ORDER`, `Fence.HAZE_BEFORE` at :440).
4. **stage <-> camera.** stage -> camera: 2 / 2. camera -> stage: 1 / 1. **The lighter side is camera -> stage.**
   - stage -> camera: `Stage.kt:12` TOTAL_FROM; `_around_painting.kt:8` REVERSE.
   - camera -> stage: `camera/View.kt:17` Fence (`Fence.ORDER` at View.kt:538, `?shadowsonly`).
5. **band <-> hands. This one is not in the ticket.** hands -> band: 4 files / 17 lines. band -> hands: 1 / 2. **The lighter side is band -> hands.**
   - band -> hands: `band/figure/FigureHands.kt:19-20` HandBodies, PlacedHand.
   - hands -> band: `hands/HandBodies.kt:9-17`, `HandsBench.kt:9-10`, `FrettingBench.kt:9-13`, `commonMain/hands/Orbit.kt:8` (band.hand.*, band.figure.Side, strings.FrettingHand, Neck).
6. **ROOT <-> nearly every package. Also not in the ticket.** The root holds both the hub (`LiveAct.kt`) and the shared helpers, so every package that reads a helper closes a cycle with the hub.
   - Downward, from root files into packages: `LiveAct.kt` (band 11, stage 8, sound 4, lights 3, camera 2, files 1); `Score.kt` (band 6, camera, lights, triggers); `Show.kt:8-10` (song.Song, sound.Energy, sound.Music); `Trials.kt:8-14` (BandTrials, CameraTrials, LightTrials, WorldLight, WorldLook, LookFlip, VistaLook); `PicturePreset.kt:8-10` (ShadowQuality, FogQuality, ReflectionQuality); `Bench.kt:8` (VistaLook); `ShowClock.kt`, `Picture.kt`, `AudioFileTransport.kt`, `SongChanges.kt`.
   - `Switch.kt:8-23` imports 16 lights and stage types, but **all of them only in KDoc** (no use in code). They make cycles with no code dependency.
   - Upward, from packages into the root, by symbol (import lines): Three 44, vec 39, smooth 25, toFixed 22, Switch 21, Switches 19, quat 17, Timed 13, Show 13, disposeTree 12, then the axes, smoother, lastIndexAt, around, headReach, ...
   - Code cycles that do not pass through LiveAct.kt:
     - Switch / Switches are imported by 21 look and trial files in stage, lights, theatre, band and camera, while `Trials.kt` and `PicturePreset.kt` import those packages.
     - `Show` is imported by 13 files in band, camera, lights and stage, while `Show.kt` imports song and sound. song -> ROOT is `Timed` (LiveActMath).
     - `Score` is imported by the 3 `scores/*`, while `Score.kt` imports band.

### Private mutable state in the two hubs

**`jsMain/.../LiveAct.kt` (1183 lines)**
- Song and score: `taken` 203, `lastT` 207.
- The parts made in `build`: `running` (Stage, Notstrom, ShowClock, View, BandGlow; class at 261-267) 274; `stage` / `scene` / `renderer` / `camera` 280-283; `shadowEyes` 413; `lacquer` 419; `scope` 273.
- The band's eye warmth: `eyeWarmth` (a stateful `EyeWarmth`) 277.
- Camera motion, for cut detection: `viewer` (a mutable Vector3, lazy) 286; `lastFov` 289; `cameraAt` 292; `cameraSpeed`, `lensSpeed` 295-296.
- Frame counting, cost and HUD: `fps`, `worst`, `worstShown`, `cost`, `costShown`, `counted`, `since`, `before`, `lastLong`, `frames` 299-311; `flashTimer` 422; `hud`, `hudAt` 425-426.
- Picture quality: `samples` 331, `byHand` 334, `fog` 341, `shadows` 347, `reflections` 354, `sharpness` (stateful) 362, `downshift` (stateful) 376.
- Measuring run: `bench` 382, `benchFrom` 383.
- Look: `look` (LookFlip) 397; `variants` is derived from it.

**`jsMain/.../band/notstrom/Notstrom.kt` (966 lines)**
- The score's data, swapped by `reseat` (523): `cast`, `plot`, `strolls`, `idles` 113-116; `startsAt` 119.
- Players per seat, replaced on a reseat: `marimba` 351, `frontwoman` 384, `strings` 413 (public `var` with private set); `strolling` 439.
- The camera falcon: `falcon` (public var, set by LiveAct) 388; `falconHeld`, `falconAt` 395-396.
- Changeover: `leaving`, `arriving` (mutable lists) 475-476; `eased`, `easedAt` 501-502; `turned` 505; `rising` 508. `settled` (483) is derived from these.
- Per-figure parts that live for the band's life (vals holding mutable three.js objects): `hands` 304, `drummer` 316, `snakes` 337, `tails` 348, `places` (LookPlaces) 376.

## History

- 2026-12-16: created.
- 2026-12-16: the count after the moves and the knots left, from KLANG-00549.
- 2026-12-17: the fact sheet for the round: the import matrix, six cycles (two not listed before), the two hubs' state.
- 2026-12-18: the layers decided; the build begun.
- 2026-12-18: IN PROGRESS.
- 2026-12-18: step 1 built: cycles 1 to 4 cut by the package `measures`, the check `LayersSpec`.
- 2026-12-18: step 2 built: the root's files in layers by name, two upward imports cut.
- 2026-12-18: DONE.
