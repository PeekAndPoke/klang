# KLANG-00539: Live act: how vistas talk to the theatre, references or a message bus

> **Status (2026-12-16): IDEA.** Topic 6 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "How do vistas communicate with the theater. Do they hold a reference to the theater or
should we go more decoupled and implement something like a message-bus for the communication between different
parts."

## What is there today

- Nothing holds a reference to its neighbour. Everything is pulled once a frame as a function of time: `Stage` asks
  the `SceneryManager` for its frame and hands the values on as parameters (the crowd's `burning`, the lamps'
  `screen`), the lights' plan is asked by time, the band reads the song.
- `SceneryManager` is the one authority for the scenery (`klangviz/ref/scenery.md`, "Who decides"): whatever wants a
  look that needs the scenery asks it and gets only what the scenery offers.
- That keeps any moment drawable without playing up to it (the stills, `?t=`).

## Questions for the round

- References, a bus, or the pull as now made explicit: each part publishes what it offers this frame, each part
  reads what it needs; or events (`CrystalsOn(at)`) on a bus that parts subscribe to.
- A bus and time: events are things that happen at a moment; a part that joins later, or a jump in time, must still
  know the state. Events with times on them, kept in a timeline that can be asked for any moment, keep seeking; a
  bus of fire-and-forget messages loses it.
- Order and loops within a frame: who reads what another wrote this frame, and how a cycle (the lights wait for the
  scenery, which waits for the lights) is ruled out.
- Debugging: a bus is hard to follow; a list of what each part read and wrote per frame could make it visible.
- Shared with topic 7 (KLANG-00540): the music analyzer as the first publisher.

## History

- 2026-12-16: created from the maintainer's question.
