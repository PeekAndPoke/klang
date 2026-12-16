# KLANG-00540: Live act: a music event analyzer, heavy bass drum and other events for the lights

> **Status (2026-12-16): IDEA.** Topic 7 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "How do we currently detect 'heavy bassdrum' parts that trigger the stroboscope? Should we
decouple this into a 'music event analyzer', that would find 'heavy bassdrums' and would send an event to the bus,
along the lines of 'HeavyBassdrum(at = [4, 4.5, 5, 5.5])' and the lighting would pick this up and can then also
decide if it want to activate the strobo or if something is prohibiting it right now."

## What is there today

- `bassDrumRuns(kicks)` (`lights/LightPlan.kt`): eight bass drum hits or more in a row, each under a quarter of a
  second after the one before (a double counts once), make a `Run(from, to)`; the stroboscope is on for just these
  stretches.
- The kicks come from the song by the score's tag for the kick (`DrumTags`), read in `LightPlan(show, kick)`. So the
  analysis lives inside the lights, and asks the song itself.
- Whether the stroboscope may run is decided elsewhere: the `SceneryManager` offers `screen` (no strobe-lit
  shadows where a land is seen), and `LightPlan`/`Strobe` set the lamps' levels while it runs.
- Other music readings live with their users: the crowd's energy and low end (`sound.slow`, `sound.low`), the beat
  (`show.beatAt`), the camera's rounds by the song's parts, the band's parts per instrument.

## Questions for the round

- One analyzer per song that finds the events once (heavy bass drum runs, fills, drops, breaks, the loud and the
  quiet parts, the song's sections), as a timeline of events with times, asked by any part. The lights decide what
  to do with them, and whether anything forbids it right now.
- What an event says: when (the hits, or the stretch), how strong, from which part of the song. In seconds, the
  only time that crosses the wire (CLAUDE.md, stone).
- Recorded and live: songs that are recorded can be analysed ahead; a song that grows while it plays
  (`Part.grows`) needs events found as they come. Both should look the same to the lights.
- How it travels: a timeline asked by time (keeps seeking, the stills) or a bus (KLANG-00539).

## History

- 2026-12-16: created from the maintainer's question.
