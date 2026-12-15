# KLANG-00521: Live act: a song says what parts it has, who plays them, and its cues

> **Status (2026-12-15): IDEA.** Split from KLANG-00449 (points 4 and 7) with the maintainer, 2026-12-15: a data model built from simple KlangScript objects
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The band Notstrom is wired to Der Schmetterling's tags by hand, in its score
(`klangviz/.../liveact/scores/DerSchmetterling.kt`: `kick`, `snare`, `hats`, `bass`, `guitar1` to `guitar3`, `lead`,
`trommel`). Another song needs another score in Kotlin. The maintainer (2026-11-16): "we also need to figure out how a
song can announce which instruments it has and which musician should play it". And an idea of theirs from the same
day: the song sends choreography signals to the band, "f.e. in the form of 'empty voices' with special tags or
similar... this can than also use the sprudel patterns", so a move, a light or a camera is cued by the song, in time,
by a voice that makes no sound.

The maintainer (2026-12-15): "here we need a data model that can express this and which we can build from
Klangscript... maybe just simple objects in Klangscript which are then mapped onto this domain".

## Decide before implementing

- The domain model: a song's parts (a tag, the instrument it wants), the band's members and what each can play, who
  plays what, and what happens to a part nobody plays and a player with no part.
- The KlangScript side: plain objects in the song's code, mapped onto that model. Which names, and where the mapping
  lives (the engine stays the horse: nothing of this goes into the backend).
- The cues: silent voices with special tags, read by the live act; today the reader drops events without tags and
  control events. Which cues (a move, a light, a camera), and whether they share the model above or come later. The
  maintainer is not sure of their structure yet.
- How it meets what is there: KLANG-00479 (small building blocks to orchestrate a show per song: the song and the
  cast leave the code), KLANG-00490 (the cast says in one place who is on stage), KLANG-00456 (the live act's
  structure: members, instruments, the stage plot).

## The work

Not planned yet.

## Acceptance

A song written in KlangScript says which parts it has and who plays them, and the live act plays it with no Kotlin
score of its own.

## History

- 2026-12-15: created.
- 2026-12-15: KLANG-00479's step 9 (the score) is where it lands.
