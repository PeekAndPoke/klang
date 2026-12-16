# KLANG-00534: Live act: architecture round, the agenda

> **Status (2026-12-16): NOT SCHEDULED.** Collecting topics; the round is held with the maintainer, one topic at a
> time.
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
- A test the north star lacks (KLANG-00542): the app takes no frozen time from the address, so two stills of one
  seed cannot be compared pixel by pixel.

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
