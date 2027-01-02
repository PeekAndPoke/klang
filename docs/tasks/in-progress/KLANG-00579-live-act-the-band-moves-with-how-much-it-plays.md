# KLANG-00579: Live act: the band moves with how much it plays

> **Status (2026-12-31): IN PROGRESS.** Built; waits for the maintainer's look in the show.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-12-31): "to make the movements of the band more "vivid" and closer to the music... I would like the players
to nod more when they play more, and when they start a passage with more notes, there should be more emphasis on the starting that
part. And maybe the guitar player should hunch over the guitar a little when playing a lot and looking a the fretting hand
sometimes."

## Decided

- "More" is measured in the player's own part (`Playing`): notes a second over 2.4 s either side, by doublings. The sound's energy
  still scales the nod as before.
- A passage begins at a note with clearly more notes in the bar after it than in the bar before (0.45 doublings), the clearest within a
  bar; of equals the first, one on the beat before one off it. Counted in the recording of Der Schmetterling: drums 9, marimba 10,
  trumpet 2, bass 36, lead guitar 14, rhythm guitar 41 starts in nine minutes; the drums' and the lead guitar's all on a bar line.
- The accent goes into trunk, knees and head: up over the beat before, down on the first note, out of it over three beats. One
  who stays upright over the instrument bows less into it.
- The hunch is part of a member's bearing (`Bearing.hunch`): the three men fully, Rune 0.6, Sirene 0.3, since she is to stay upright.
  It wanes and waxes, and gives way where a member straightens up.
- The look at the hand is a skill (`FretGlance`) on the five sheets of those who can play a strung instrument; every other look goes
  first.

## The work

One step: `Playing`, `Mover.nod`, the four players, `FretGlance`, `Bearing.hunch`, the sheets. Done.

To tune: `Mover.NOD_*` and `EVERY_BEAT` (the nods), `ACCENT*` in each player, `HUNCH_*` and `GLANCE*` in `StringPlayer`.

Known limits at a change of song, all rare or old: a look at the hand under way turns the head at once to where the new part begins on the
neck; Wucht's bow at rest comes in at once; the heads' slow wander may halve at once.

## Acceptance

- The maintainer has seen it in the show and finds the nods, the accents, the hunch and the looks right.

## History

- 2026-12-31: created.
- 2026-12-31: built. Review round 1: two MAJOR (the hunch gone in one frame at a change of song: `PlayingNow` eases over 1.6 s;
  accents a beat late where a recording's notes lie a hair off the grid: a dead zone), the MINORs fixed with them.
- 2026-12-31: review round 2 clean; its MINORs applied as one batch: the nod and the sway of who keeps the instrument go over at a
  change of song too (`PlayingNow.Carried`; an older snap the deeper nods made larger), a spec that truly has equals in it, the look
  at the hand asks for the wrist only.
- 2026-12-31: the maintainer: "the nods sometimes set in and the almost stop. There should be more continuity. The hunch over and look
  at the fretting hand is a little too much." Every nod of Der Schmetterling worked out from its recording: in 23 (Skalpell) and 35
  (Klaue) of some 280 bars each the nod fell to under half of a bar just before, though both played on. Causes: Skalpell's nods left
  out (18 in a hundred, often two in a row) and Klaue's fits (0.3 between them). Now none is left out, a faint one is 0.6
  (`Traits.faint`), Klaue's calm is 0.7, a passage's deeper nods wear off over three bars: no such bar left. The hunch is 0.6 of
  what it was, the look at the hand goes 0.65 of the way (it was 0.9) and comes about a third less often.
- 2027-01-01: the maintainer: "The nods of the guitar players are too strong... not in frequency but amplitude". Worked out from the
  recording, the head's own turn at a typical nod had gone from about 5 to 15 degrees (Klaue, up to 33) and from 5 to 9 (Skalpell) since
  this ticket began. `Bearing.bang` down: Klaue 0.24 to 0.12, Skalpell 0.14 to 0.09; typical nods now 8 and 6 degrees, the deepest 16 and
  10. When and how evenly they nod is untouched. Beben (about 2 degrees) stays.
- 2027-01-01: the maintainer: "the nods are a bit too fast, which makes the figures look small." First one nod to two beats, each twice
  as long: "the half tempo nods do not work. Is it possible to have half intensity nods inbetween?" Now above 100 beats a minute (Der
  Schmetterling 142, Noch seltsamere Dinge 124) the bar's second and fourth have half the nod of the beat before, in a fast run
  too; Kokon (76) as it was (`Mover.QUICK`, `IN_BETWEEN`).
