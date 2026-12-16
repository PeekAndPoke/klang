# KLANG-00534: Live act: architecture round, the agenda

> **Status (2026-12-16): NOT SCHEDULED.** Collecting topics; the round is held with the maintainer, one topic at a
> time.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "I would like to do an architecture round", and then: "I will just drop of list of
topics we need architecture for here. Please note them down, so we can discuss each point later". Each topic has a
ticket of its own; this one keeps the list.

## Topics

1. Body motion by structure, no tick: KLANG-00533 (one head driver, or a shared contract every movement keeps).
2. A whole concert in one DSL, the timeline as a reusable framework: KLANG-00535 (the maintainer's sketch,
   `scenery<MortstonScenery> { ... }`).
3. Orchestrating one character's body, a model of what it does and did that can be asked quickly: KLANG-00536.
4. The vista framework: what every land implements, may do, cannot do yet, and how it touches the theatre:
   KLANG-00537.
5. Customization of the theatre, how a swap like torches to crystals is said: KLANG-00538.
6. How vistas talk to the theatre: references, or a message bus: KLANG-00539.
7. A music event analyzer (heavy bass drum runs and more) that the lights read: KLANG-00540.

Topics 4 to 7 hang together (a land's contract, what it may change, how it says so, the music as a source), and so do
1, 2 and 3 (the body, the concert's timeline, the model of what a body does).

## History

- 2026-12-16: created with the first two topics; topics 3 to 7 the same day.
