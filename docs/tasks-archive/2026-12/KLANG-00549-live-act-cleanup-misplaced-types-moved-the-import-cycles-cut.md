# KLANG-00549: Live act cleanup: misplaced types moved, the import cycles cut, the band's hub file split

> **Status (2026-12-16): DONE.** world types to lights, SceneryQueue to stage, TheatreLights to theatre; knots listed in KLANG-00541; blind review clean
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

The live act's packages import each other in both directions (the maintainer, 2026-12-16: "i have the feeling that
the components are getting tangled up with each other"). A count of the imports shows that most of the cycles come
from a few types that sit in the wrong package, not from real entanglement. Moving them is mechanical, and after it
the knots that are real stand out for the architecture round.

The easy half of topic 8 (KLANG-00541, layers). The layers themselves, and a check that keeps them, are decided
there, not here.

## What is there today (counted 2026-12-16)

Imports between the packages of `klangviz/src/*/kotlin/liveact/`:

| From | To | What is imported |
|------|----|------------------|
| `lights` | `stage` (11) | `WorldLook`, `GhostLight`, `AroundCourse`, `Surrounding` |
| `stage` | `lights` (30) | `WorldTime` (7), `WorldLight` (5), `WorldVisits`, `WorldCourse`, `SkyColors`, `Lamp` (2 each), `WorldFade`, `SkyLight`, `ShadowQuality`, `SceneSkill`, `SceneryQueue`, `Lights`, `LampGroup`, `FrontLight`, `FrontFade`, `AroundLight` |
| `theatre` | `stage` (6) | `TheatreLights`, `TheatreLightsFade`, `StageEdge`, `STAGE_EDGE_GLSL`, and `Stage` itself (`NightSky.kt`) |
| `stage` | `theatre` (12) | `TheatreTiers`, `Sky`, `TheatreLook`, `NightSky`, `CrowdPlaces`, `Crowd` |
| `band` | `camera` (6) | `HOME` (the total's shot, in `Stroller`, `TrumpetPlayer`, `StringStroller`), `TOTAL_DRIFT_Y`, `TOTAL_DRIFT_Z`, `LOOK_BARS` |
| `camera` | `band` (19) | `Player` and the band's places: the natural direction |
| `stage` | `band` (4), `camera` (2) | `ClothPattern`, `dressLevel`, `jsText`, `DRUM_GLOW_COLOR`; `REVERSE`, `TOTAL_FROM` |

What the table says:

- "The world" (the time of day, the sky's colours, its course, its visits, the look of the world and its ghosts) is
  split: half in `lights`, half in `stage`. That alone makes the `lights` and `stage` cycle.
- The theatre's lights (`TheatreLights`, fire or crystals) sit in `stage`, and belong to the theatre.
- The band reads a few of the camera's measures (where the total stands) to look at it and to stay out of its way.
- `apps/notstrom` imports from these packages too (`DevIndexPage.kt`, `OpeningFade.kt`, `ShowDrawer.kt`).

Two hubs: `band/notstrom/Notstrom.kt` (1014 lines, 74 imports from the live act) and `LiveAct.kt` (1075 lines, 44).
`Notstrom.kt` holds, in one class: building a player per seat (`marimbaPlayerOf`, `trumpetPlayerOf`,
`stringPlayerOf`, `strollingOf`), the changeover between songs (`reseat`, `swap`, `goes`, `comes`), the wiring of
the looks (`headLooksOf`, `stringLooksOf`, `stringReachOf`, `wanderingReach`, `idlesOf`), the frame (`play`,
`afterPose`, `placeHands`, `glow`) and helpers for blending poses (`blendApart`, `ARM_BONES`).

The one-liner that made the count, to run again afterwards (from `klangviz/src`):

```
for p in band camera lights stage theatre; do echo "$p -> $(grep -rh '^import io.peekandpoke.klang.viz.liveact\.' \
  --include=*.kt jsMain/kotlin/liveact/$p commonMain/kotlin/liveact/$p | sed 's/.*liveact\.\([a-zA-Z]*\).*/\1/' \
  | grep -v "^$p$" | sort | uniq -c | sort -rn | tr '\n' ' ')"; done
```

## The aim

Types live in the package they belong to, so that the cycles that come only from misplacement are gone and the
remaining ones are listed. The band's hub file is split by concern. No behaviour changes: moves and renames of
packages only.

## Proposal (free to overrule)

1. **A home for the world.** A package of its own (for example `world`) for what describes the day, the night and
   the sky and is read by both the lights and the stage: `WorldTime`, `WorldLight`, `WorldCourse`, `WorldVisits`,
   `WorldFade`, `SkyColors`, `SkyLight`, `WorldLook`, perhaps `GhostLight`. `lights` and `stage` then both read it
   and it reads neither. Check `/code-style` on directories before adding a package.
2. **The scenery together.** `SceneryQueue` (`lights`) next to `SceneryManager` (`stage/Scenery.kt`), wherever the
   two fit; `AroundCourse` and `Surrounding` with whatever decides the surroundings.
3. **The theatre's own.** `TheatreLights` and `TheatreLightsFade` into `theatre`. `StageEdge` and `STAGE_EDGE_GLSL`
   are the stage's shape, read by the theatre: fine as they are if `theatre` then only reads shapes from `stage`,
   or into a small shared place if that cuts the cycle.
4. **The camera's measures the band reads.** `HOME`, `TOTAL_DRIFT_Y`, `TOTAL_DRIFT_Z`, `LOOK_BARS`: hand them to
   the band as parameters, or put the few shared measures of the room (where the total stands) in a place both
   read.
5. **What stays, written down.** `theatre/NightSky.kt` reading `Stage` itself, and whatever else is left after the
   moves, is a real knot: list it in KLANG-00541 with the import count after the moves. Do not cut it here.
6. **Split `Notstrom.kt` by concern**, in the same package, as pure moves: the players per seat, the changeover, the
   looks' wiring, the frame, the pose helpers. If a split forces much of the class's private state to be opened up,
   leave that part and say so in the History: that is a find for the round, not a reason to widen everything.
   `LiveAct.kt` the same way, after a look at what it holds.
7. **Imports elsewhere**: `apps/notstrom` and the specs follow the moves; history and KDoc links are kept working
   (`docs-lint`).

## Not in scope

- Deciding the layers, cutting a real knot, a spec or module boundary that enforces directions (all KLANG-00541).
- How parts talk (KLANG-00539), the order of a frame (KLANG-00543).
- Any change inside a moved type beyond its package line and imports.

## Acceptance

- The count shows no import from `lights` to `stage`, none from `theatre` to `stage` beyond what step 3 and 5 name,
  and none from `band` to `camera`; or, where one stays, KLANG-00541 names it and why.
- `Notstrom.kt` is split into files by concern, or the History says which part stayed and why.
- KLANG-00541 holds the count after the moves and the list of the knots that are left.
- All of klangviz's specs and the app's build are green; `klangviz/ref/code-map.md` and `klangviz/MEMORY.md` name
  the new homes.

## History

- 2026-12-16: created.
- 2026-12-16: IN PROGRESS.
- 2026-12-16: done (pure moves, no value or behaviour changed). Counted again first: `band -> camera` was 7 by then
  (KLANG-00544 added `Orbit` in `band/Arrangement.kt`). What was done, and what was done in place of the proposal:
  - **No `world` package** (proposal 1 overruled): `WorldLight` mixes its colours with `Sun.mix` and reads
    `MoodLamp` (`LightPlan.kt`), and `Lights` and `AroundLight` read `WorldLight`, so a package of its own would only
    have made a new cycle with `lights`. The world is the lights' layer: `WorldLook` and `GhostLight` moved from
    `stage` to `lights`, where its time, course, visits and sky colours already were. `lights` now reads nothing of
    `stage` (11 before). Five KDoc links that alone made imports from `lights` to `stage` (`[AroundCourse]` three times,
    `[Surrounding]`, `[HazeLook.Parts]`) are code spans now, as the live act writes other names across packages;
    `WorldTime`'s link to `WorldLook` is a plain `[WorldLook]` now that it is the same package.
  - `SceneryQueue` (and its spec) moved to `stage`, beside `SceneryManager`. `AroundCourse` and `Surrounding` stay
    in `stage` with `AroundLook`: they are what decides the surroundings.
  - `TheatreLights.kt` (`TheatreLights`, `TheatreLightsFade`) moved to `theatre`. `StageEdge` and `STAGE_EDGE_GLSL`
    stay in `stage` (the stage's own shape, read by `MirrorFloor`); the theatre reading them is listed in KLANG-00541.
  - **The camera's measures the band reads stay** (proposal 4 left): handing them in as parameters changes
    signatures, and a shared place would have to take `Shot` (`HOME` is one) and `Ground` along, the camera's own
    types. `HOME`, `TOTAL_DRIFT_Y`, `TOTAL_DRIFT_Z`, `LOOK_BARS` and `Orbit` are a real knot (the band looks at the
    camera and keeps out of its way), listed in KLANG-00541.
  - **`Notstrom.kt` stays one class** (proposal 6, mostly left): the players per seat, the changeover, the looks'
    wiring and the frame all read the class's private state (`show`, `cast`, `plot`, `startsAt`, `hands`,
    `strolling`, `leaving`, `arriving`, `eased`), so splitting them would open most of it. Moved out: the free
    helpers, `blendApart` with `isArm` and `ARM_BONES` (`_notstrom_poses.kt`) and `disposeOwn`
    (`_notstrom_changeover.kt`), from file-private to `internal` (`blendApart`, `disposeOwn` only). The companion's
    `fetch` and `dress` stay too: as extensions of the companion they would change their declarations and every
    caller's imports. A class that every concern reaches into is a find for the round (KLANG-00541, KLANG-00543).
  - `LiveAct.kt` not split: a Kraft component whose methods all read its private `Running` state, and its one
    top-level function (`Tag.LiveAct`) belongs beside it.
  - Counts after the moves, and the knots left, in KLANG-00541. Not done here: the stills before and after (the
    coordinator takes them).
- 2026-12-16: blind review clean: every move a move (package line and imports), the counts and the knots recounted
  and confirmed. The recount also has `camera` reading `band` 21 times (19 in the table above, before KLANG-00544).
- 2026-12-16: DONE. world types to lights, SceneryQueue to stage, TheatreLights to theatre; knots listed in KLANG-00541; blind review clean
