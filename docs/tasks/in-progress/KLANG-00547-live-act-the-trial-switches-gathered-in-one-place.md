# KLANG-00547: Live act: the trial switches, gathered in one place

> **Status (2026-12-16): IN PROGRESS.** A cleanup before the architecture round (KLANG-00534), fourth of five.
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

The switches a page's address gives the live act (`?seed=7&t=62.1&vista=sea`) are for stills and for trying things
out. They are well kept in one respect and loose in another: the bag of them travels with the show and is opened
deep inside it.

Also topic 14 of the architecture round (bucket E). A first look (2026-12-16) found this smaller than it was first
put to the maintainer: the switches are not scattered, only read late.

## What is there today

Well kept:

- `Switch` (`liveact/Switch.kt`): all 46 switches in one list, each with its key and what it does. A switch is read
  only through its entry.
- Every look has its own `of(switches)` (`StageLook`, `FloorLook`, `HazeLook`, `EyesLook`, `SkinLook`, `WorldLook`,
  `GhostLight`, `UnderworldLook`, `AroundLook`, `TheatreLook`, `VistaLook`), and `LookVariants.of(switches)` gathers
  the eleven of them into one value. The qualities likewise (`PicturePreset`, `FogQuality`, `ShadowQuality`,
  `ReflectionQuality`).

Loose:

- The bag itself (`Switches`) rides in `Show` (`show.switches`) and is read where a part needs it, long after the
  page was read: `LiveAct.kt` (14 places), `Stage.kt` (7), `lights/LightPlan.kt` (6), `lights/WorldLook.kt` (4),
  `camera/View.kt` (14 reads of single switches), `band/notstrom/Notstrom.kt` (2), `strings/StringPlayer.kt` (1),
  `theatre/TheatreTiers.kt` (1).
- So a part's behaviour depends on the address in ways its constructor does not show, and a concert that is not
  started from an address (the DSL of KLANG-00535) would have to make up a bag.

## The aim

The address is read once, at the edge, into plain values. Every part is handed the values it needs and never sees
the bag. The keys and what they do stay exactly as they are: the maintainer and the test plans use them.

## Proposal (free to overrule)

1. **Read at the edge.** Where the page hands the show its switches (the demo page, `LiveAct`), turn them into plain
   settings values in one place: `LookVariants` (there already), the picture's qualities (there already), and one
   or two more for what is still read late, for example the trial settings (the camera's view and place, the frozen
   time, the hud, what is left out) and the show's own (the seed, the opening).
2. **Hand values down.** `Stage`, `LightPlan`, `View`, `Notstrom`, `StringPlayer`, `TheatreTiers` take the values
   they need as named constructor parameters. `Show` stops carrying the bag, or keeps it only for the page.
3. **The parsing stays where it is**: each look's `of(switches)` and the `Switch` list are right as they are.
4. **Mark the two kinds** in the settings, by which value they sit in: what a concert would choose (the land, the
   look, the time of day) and what is a tool for trials (the frozen time, a camera by hand, `?nohud`). Which of
   them the concert's DSL takes over is KLANG-00535's question, not this ticket's.
5. **A light guard** (a check for the future, optional): only the edge names `Switches`.

## Not in scope

- New switches, changed keys, removed switches.
- The concert's settings and the DSL (KLANG-00535).

## Acceptance

- `Switches` is named only at the edge (the page, `LiveAct`'s reading, the `of(switches)` functions and their specs).
- `SwitchSpec` and the looks' specs are green unchanged; every key in `Switch` still does what its KDoc says: a
  spot check by stills of five switches of different kinds (`?t=`, `?vista=`, `?view=`, `?quality=`, `?nohud`).
- `klangviz/ref/code-map.md` ("the URL switches") says where they are read.

## History

- 2026-12-16: created as a topic of the architecture round; the same day written out as a cleanup to do before it.
- 2026-12-16: IN PROGRESS.
