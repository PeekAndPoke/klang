# KLANG-00534: Live act: architecture round, the agenda

> **Status (2026-12-17): IN PROGRESS.** The round has begun (the maintainer, 2026-12-17: "let us continue with
> restructure"); it is held with the maintainer, one topic at a time. The first topic is time (KLANG-00542).
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "I would like to do an architecture round", and then: "I will just drop of list of
topics we need architecture for here. Please note them down, so we can discuss each point later". Each topic has a
ticket of its own; this one keeps the list.

## Before the round: five cleanups

Asked for by the maintainer, 2026-12-16 ("I think we should clean those up first"): what is untidy today and needs
no architecture decision. Each ticket holds what is there, a proposal the implementing agent may overrule, what is
out of scope and the acceptance. Nothing seen on stage changes. In this order:

1. KLANG-00548: a small test rig and the first checks of the rig's conventions (the whole of topic 15).
2. KLANG-00544: traits onto the sheets, the band's arrangement into one home (the whole of topic 11).
3. KLANG-00549: the misplaced types moved, the import cycles cut, the band's hub file split (the easy half of
   topic 8).
4. KLANG-00547: the switches read once at the edge (the whole of topic 14; smaller than first thought).
5. KLANG-00550: the vista shader split into one piece per land (the easy half of topic 13).

All five are done (2026-12-16), each by an Opus worker, reviewed blind, clean. What they found for the round:

- KLANG-00549 cut one cycle of three (lights and stage). The others are real knots, listed in KLANG-00541 with what
  imports what: the band reads the camera's measures, the theatre reads the stage's edge, and `Fence.ORDER` (the draw
  order) sits behind two of them. `Notstrom.kt` and `LiveAct.kt` could not be split by moves: every concern in them
  reads the class's private state (topics 6 and 10).
- KLANG-00544: of what looked like traits, most was the band's arrangement (who looks at whom, where the frontwoman
  visits, the camera's arcs); it is one value on the stage plot now. The plain data still lives in the browser half.
- KLANG-00547: the trial tools are one value (`Trials`); the stage is still handed all of it.
- KLANG-00550: every vista program's source still holds every land's functions, only the call is chosen (topic 13).
- A test the north star lacked (KLANG-00542): the app takes no frozen time from the address, so two stills of one
  seed could not be compared pixel by pixel. The test exists since 2026-12-17 (below).

## How the round runs (2026-12-17)

Proposed by the coordinator; the maintainer's go on 2026-12-17 was for the restructure as a whole, so a step of this
plan can still be changed at their word.

- Bucket by bucket, in the order A (foundation), C (the world), B (the band), D (direction). C before B, since the
  maintainer's observations of late are about the lands and the theatre (a land's change and the shadows' pass
  overlapping, the sky's edge), and the frame-level savings wait on it.
- Each topic takes four steps: its fact sheet (what the code does today, read from it), two or three options with a
  recommendation, the maintainer's decision recorded in the topic's ticket with the date, then the build in small
  steps, each reviewed and committed.
- Nothing seen on stage changes in a build step. The check is `klangviz/tools/shots/same.py` and the stills of each
  land from the front and from the stadium, before against after.
- A build step that would change a figure the maintainer has approved (a frame rate, a look) stops and goes back to
  them.
- After bucket A: the draw calls and the frame-level savings (KLANG-00551 and its lands), which the maintainer put
  after the restructure, and then the queued scenery work.

## Where we stand (2026-12-17)

Ready for the round:

- **The north star's first test** (`klangviz/tools/shots/same.py`, through the demo host, which takes a frozen
  second): one seed at one second, drawn three times from freshly opened pages, is the same picture on six lands. The
  one difference is on the closed wall: the eyes on the band's shadows come in by the page's clock (`ShadowEyes`).
  It tests a frozen show only. Two running shows at different frame rates need a way to play to a second and hold
  there: a question for the round.
- **The fact sheet for time** (in KLANG-00542): who steps by the show's time, who by the page's clock, what is
  memory, what is picture only. Its finding: most followers on the page's clock chase a target that is already a
  function of the show's time; only a few depend on the path taken (the tour's swap of lands, the ghosts after a
  change of look, the planned strolls, the changeover between songs).
- **The architecture document** (an artifact, "Live act architecture today"): the parts, how they interact, what
  holds up, where it rubs. Up to date with the five cleanups and the north star's test.

The fact sheets for the rest of bucket A are written (2026-12-17): the frame's order with its eight one-frame lags
(KLANG-00543), the import matrix with six cycles and the two hubs' state (KLANG-00541), and every crossing between a
land and the theatre (KLANG-00539). Still offered: the music's (KLANG-00540). Two small leftovers: an unnecessary
`lateinit` the compiler warns about (`theatre/StoneTheatre.kt`), and the stage being handed all of `Trials` though it
reads three values.

The order of the round: time first (KLANG-00542), then the rest of bucket A.

Waiting until after the round, by the maintainer's word ("stop before going into the details of the sceneries"):
the birds over the sea (KLANG-00528, step 6), the abbey as a ruin (KLANG-00529), the palace (KLANG-00530), the
forest's frame rate (KLANG-00516), the desert statue's body and the blowing sand (KLANG-00519), the crowd's dancing
(KLANG-00531), necks, thumbs and strings (KLANG-00532), and the older KLANG-00483 and KLANG-00520.

## Where we stand (2026-12-18, evening)

Bucket A, by the maintainer's word of 2026-12-18 ("ok please go ahead then in the proposed order. Should you
encounter anything 'unforeseen' please let me know"):

- **Layers (KLANG-00541): done.** Every file of the live act stands in a layer, the root's files by name; the
  shared measures have a package of their own; `LayersSpec` fails on an import that points up.
- **The frame's order (KLANG-00543): step 1 done.** Five named phases in the old order, the eight one-frame lags
  written in `frame()`'s KDoc. Open, asked of the maintainer: whether the ground fog's lag at a cut (L5) is fixed.
- **Lands and theatre (KLANG-00539): done.** No bus, no references; the pull stays; what a land is stands on its
  line of `VistaLook`.
- **Time (KLANG-00542): open.** The smooth clock (the show's time running on between two reports of the audio) is
  a change that is seen, so it waits for the maintainer's word. Also open there: two runs of one build at one frozen
  second differ in a few of the crowd's lights; the tour's land on a jump (waits for KLANG-00535).

The two hubs (`LiveAct.kt`, `Notstrom.kt`) are still one class each; `LiveAct`'s frame is cut into phases now.
Next after bucket A: bucket C (the world), then B (the band), then D (direction).

## Topics

Numbered as they were raised; grouped into buckets, the foundation first, since the other buckets build on it.

### A. Foundation: time, layers, the frame

- 9. The two kinds of time, pure functions of time and followers: KLANG-00542. To be decided first.
- 8. Which way dependencies point, layers instead of cycles: KLANG-00541 (its easy half before the round:
  KLANG-00549).
- 10. The order of a frame, who reads what when: KLANG-00543.
- 6. How vistas talk to the theatre: references, or a message bus: KLANG-00539.

### B. The band: bodies and characters

- 3. Orchestrating one character's body, a model of what it does and did that can be asked quickly: KLANG-00536.
- 1. Body motion by structure, no tick: KLANG-00533 (one head driver, or a shared contract every movement keeps).
- 12. One player per instrument, or a shared body with instrument hands: KLANG-00545.
- 11. Character traits on the sheet, no member named in shared code: KLANG-00544 (a cleanup before the round).

### C. The world: lands and theatre

- 4. The vista framework: what every land implements, may do, cannot do yet, and how it touches the theatre:
  KLANG-00537.
- 5. Customization of the theatre, how a swap like torches to crystals is said: KLANG-00538.
- 13. The shaders, one program for all lands as Kotlin strings: KLANG-00546 (its easy half before the round:
  KLANG-00550).

### D. Direction: what drives the show

- 2. A whole concert in one DSL, the timeline as a reusable framework: KLANG-00535 (the maintainer's sketch,
  `scenery<MortstonScenery> { ... }`).
- 7. A music event analyzer (heavy bass drum runs and more) that the lights read: KLANG-00540.

### E. Tools and checks

- 14. The trial switches, gathered in one place: KLANG-00547 (a cleanup before the round).
- 15. Checks for what only the eye sees today, a small test rig: KLANG-00548 (a cleanup before the round).

## History

- 2026-12-16: created with the first two topics; topics 3 to 7 the same day, and 8 to 15 (raised by the coordinator), grouped into buckets; the five cleanups before the round written out.
- 2026-12-17: where we stand written down: the five cleanups done, the north star's test and the fact sheet for time ready, the round not started.
- 2026-12-17: the maintainer's observation that a vista's change and the shadows' pass overlap went into KLANG-00537
  (one owner for a frame's passes during a change).
- 2026-12-17: IN PROGRESS.
- 2026-12-17: the round begun at the maintainer's word; how it runs written down; time (KLANG-00542) first.
- 2026-12-17: the fact sheets for KLANG-00543, KLANG-00541 and KLANG-00539 written; time's options put to the maintainer.
- 2026-12-18: bucket A built but for the smooth clock and the fog's lag at a cut, which wait for the maintainer.
