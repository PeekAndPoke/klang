# KLANG-00547: Live act: the trial switches, gathered in one place

> **Status (2026-12-16): DONE.** switches read at the edge into Trials values; blind review clean by table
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

## The reads, mapped (2026-12-16)

Every read of a switch outside `Switch.kt` and the `of(switches)` parsers, as found before the change (line numbers
of that day). "Per frame" reads read a bag that never changes (`Switches` is a data class over a private map, and
`Show.switches` a `val`), so reading it once gives the same value at every frame; nothing read once becomes live.
The last column says where each read went (filled in as the work went).

| File (line) | Switch | How | Default, odd value | When | Now |
|---|---|---|---|---|---|
| `Show.kt` (`frozen`) | `t` | double | null: runs; no number runs | construction | the page: `Show(frozen = ...)` |
| `LiveAct.kt` 313 | `oversample` | get, `Oversampling.parse` | 1; another value 1 | construction | `LiveAct`'s reading (`props.switches`) |
| `LiveAct.kt` 323, 329, 336 | `fog`, `shadows`, `reflections` (with `quality`) | `of(switches)` | high, high, mid | construction | `LiveAct`'s reading |
| `LiveAct.kt` 351, 352 (`soft`) | `soft`, `sharp` | has | off | each `sample()` | `Trials.soft`, `Trials.sharp` |
| `LiveAct.kt` 362, 363 (`adapts`) | `sharp`, `soft` | has | off | per frame | `Trials.sharp`, `Trials.soft` |
| `LiveAct.kt` 369 | `look` and the eleven variants | `LookFlip.of` | the look as made | construction | `LiveAct`'s reading |
| `LiveAct.kt` 532, 539 | `nohud` | has | the line shown | each render | `Trials.noHud` |
| `LiveAct.kt` 648 (`ShowClock`) | `opening` | `WorldLook.opens` | off | when the band stands | `LiveAct`'s reading (`opening`) |
| `LiveAct.kt` 699 | `warm` | double, finite, 0 to 1 | null: by the playing | per frame | `BandTrials.warm` |
| `LiveAct.kt` 816 | `nohud` | has | the line written | per frame | `Trials.noHud` |
| `Stage.kt` 102 to 105 | `fog`, `shadows`, `reflections`, the look | `of(show.switches)` as defaults | as above | construction (only where the caller gives none: specs) | plain defaults (`High`, `High`, `Mid`, `LookVariants()`) |
| `Stage.kt` 124 | `opening` | `WorldLook.opens` | off | construction | `opensIn` parameter |
| `Stage.kt` 204 | `opening`, `drift` | `WorldLook.opening`, `WorldLook.period` | off; 240 s, no number above 1 s is 240 | construction | `opensIn` parameter, `Trials.drift` |
| `Stage.kt` 362 | `nosky` | has | the sky | construction | `Trials.noSky` |
| `LightPlan.kt` 195 | `opening` | `WorldLook.opens` | off | construction | `opens` parameter (from `Stage` through `Lights`) |
| `LightPlan.kt` 281 | `rig` | get, a rig's name | null: the show's; another name the show's | construction | `LightTrials.rig` |
| `LightPlan.kt` 308 | `fcolor` | get, hexadecimal | null: the show's; no number black (0) | per frame | `LightTrials.frontColor` |
| `LightPlan.kt` 352, 354 | `front` | has, double | absent: the show's; no number NaN | per frame | `LightTrials.front` |
| `LightPlan.kt` 372 | `nostrobe` | has | strobes | per frame | `LightTrials.noStrobe` |
| `View.kt` 79 | (the bag kept) | | | construction | gone: `CameraTrials` |
| `View.kt` 105 | `still` | has | choreography | construction and each change of song | `CameraTrials.still` |
| `View.kt` 114 | `move` | get, `forcedKind` | null or empty: the show's; another name looks | construction and each change of song | `CameraTrials.move` (`forcedKind` stays in `View`) |
| `View.kt` 173 | `view` | get | null or empty: "front" | construction | `CameraTrials.view` |
| `View.kt` 179, 188 | `head`, `outline` | has | off | construction | `CameraTrials.head`, `.outline` |
| `View.kt` 415 | `shadowsonly` | has | off | per frame | `CameraTrials.shadowsOnly` |
| `View.kt` 419 | `head` | has, get, `Player.of` | null; another name no look | per frame | `CameraTrials.head` |
| `View.kt` 427 to 429 | `cam`, `at` | has, get, `numbers` | absent: no held camera; `at` null or empty "0,1,0" | per frame | `CameraTrials.cam`, `.at` (`numbers` stays in `View`) |
| `View.kt` 558, 567 | `down`, `far` | double | 0, 1.2 | per frame | `CameraTrials.down`, `.far` |
| `View.kt` 560 | `from` | get | null or empty "side"; another name an error, at the frame | per frame | `CameraTrials.from` (the error stays in `View`, at the frame) |
| `View.kt` 575 | `outline` | has | off | per frame | `CameraTrials.outline` |
| `Notstrom.kt` 330, 333 | `nosnakes`, `snakes` | has | snakes in the shadow only | construction | `BandTrials.noSnakes`, `.snakes` |
| `StringPlayer.kt` 487 | `straight` | double, coerced 0 to 1 | null: now and then | per frame | `BandTrials.straight`, handed by `Notstrom` |
| `Picture.kt` 39 | (an empty bag) | `LookFlip.of(Switches())` | the look as made | construction | a plain `LookFlip` (the look as made shown, the new kept) |
| pages: `klangviz-demo` `main.kt` | `meet`, `seed`, `t`, `test` | has, get | as their KDoc | page load | unchanged (the edge) |
| pages: `apps/notstrom` (`NotstromApp`, `_show_helpers.kt`) | `nostrobe`, `seed`, the app's own | has, get | as their KDoc | page load | unchanged (the edge) |

## History

- 2026-12-16: created as a topic of the architecture round; the same day written out as a cleanup to do before it.
- 2026-12-16: IN PROGRESS.
- 2026-12-16: done, as a cleanup with nothing seen changed. The page reads the seed and the frozen time
  (`Show(frozen = ...)`) and hands the bag to `LiveAct(switches = ...)` (a new prop); `LiveAct` reads, as it is made,
  the look (`LookFlip.of`), the qualities, the opening (`WorldLook.opening`) and the tools for trials (`Trials.of`, new:
  `noHud`, `noSky`, `sharp`, `soft`, `drift`, and per part `CameraTrials`, `LightTrials`, `BandTrials`, each with a
  spec of its parsing), and hands each part its own as named parameters (`Stage(opensIn, trials)`, `Lights` and
  `LightPlan(opens, trials)`, `View(trials)`, `Notstrom.load(trials)`, `StringPlayer(heldStraight)`). Where it went
  instead of the proposal: `Show` no longer carries the bag at all (it takes the frozen time), and `Switches` moved
  beside `Switch` in `Switch.kt`; no new value for the show's own, since what a concert would choose is already in
  plain values (`LookVariants`, the opening, the seed), so the split is `Trials` against the rest; the camera's words
  (`view`, `cam`, `at`, `from`, `move`, `head`) stay words in `CameraTrials` and `View` reads them as before, so an
  unknown `from` still stops the show at the frame and not at the start; `Stage`'s new parameter is `opensIn`, as it
  holds a fade named `opening`. Reads that ran each frame read a bag that never changes, so reading them once changes
  nothing. Not done: the optional guard (proposal 5); `grep` shows `Switches` named only by the pages, `LiveAct`,
  `Switch.kt`, the `of(switches)` parsers and specs (`StageSpec` and `LightPlanSpec` build their subjects from a query,
  through a helper that reads it as `LiveAct` does). The stills of the five switches are for the coordinator.
- 2026-12-16: blind review clean, by table: each of the 35 reads the same for an absent, bare, empty, good and
  malformed value. Applied after it: the defaults no caller used are gone (`LiveAct`'s switches, `View`, `Lights`,
  `Notstrom.load`, `StringPlayer`), so a hand-over forgotten is a compile error; two `StageSpec` cases for the
  hand-overs the reviewer's mutants showed untested (`?nosky`, the opening's front lamp), both mutants killed now.
  `Stage` is still handed the whole `Trials` (it uses three of its values): left, it never sees the bag.
- 2026-12-16: DONE. switches read at the edge into Trials values; blind review clean by table
