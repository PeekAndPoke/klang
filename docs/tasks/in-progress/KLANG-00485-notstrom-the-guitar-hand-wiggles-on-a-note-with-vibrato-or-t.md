# KLANG-00485: notstrom the guitar hand wiggles on a note with vibrato or tremolo

> **Status (2026-12-15): IN PROGRESS.** The maintainer looked live: "It works fine, but let us half the intensity";
> the rocking halved (`FretWiggle.MOST` 4 mm to 2 mm), to be seen once more.

## Why this exists

The maintainer (2026-11-24): "when a note has a vibrato or tremolo or both the guitar hand must do slight wiggling
movement while holding the note. The amount of wiggling has to match the amount of tremolo / vibrato".

## What is there today

The band reads a song's events with their time, length, tags, note, gain, sound and pan (`RecordedEvent`, read by
`SongReading` from the playback's cycles); a string player gets them as `Strum`s. Neither carries a vibrato or a
tremolo, so the band does not know which notes have one, nor how much.

## Decide before implementing

- Which hand: the fretting hand on the neck is where a player makes a vibrato; "the guitar hand" may mean that one,
  or the strumming one for a tremolo. The maintainer's to say.
- What "the amount" reads from: the vibrato's depth (semitones) and rate, the tremolo's depth and rate, as the
  voice carries them. They have to reach the band first: two or four more fields on the events it reads.
- Whether the wiggle keeps the vibrato's own rate, or only its depth at a rate that looks right.
- By the direction of KLANG-00480 a move like this is a skill on a member's sheet.

## Decided (2026-12-15)

Taken by the coordinator; confirmed by the maintainer (2026-12-15): the fretting hand, everyone by default for now,
"It must be subtle but visible".

- **The fretting hand** (on the neck) does the wiggle, as a real player's vibrato: a small rocking along the string at
  the fret.
- **Its size** follows the note's vibrato depth plus a smaller share of its tremolo depth; **its rate** follows the
  vibrato's rate where there is one, held to a range that reads well on screen (a real hand rocks at about 4 to 7 Hz).
  A note with neither does not wiggle.
- **Every string player** (the guitars and the bass) has it, by the shared string player code, not as a skill on a
  member's sheet (the direction of KLANG-00480 left for later). A left-handed player (Klaue) is mirrored by the
  existing code: the rocking runs along the neck, and the mirror is across it.

## The work

- **The reading.** `RecordedEvent` has four more fields (Double, 0.0 is none): `vibrato` (semitones), `vibratoRate`
  (Hz), `tremolo` (the gain's dip, 0 to 1), `tremoloRate` (Hz). Both readers fill them from the voice's slots
  `vibrato.semitones`, `vibrato.rate`, `tremolo.depth`, `tremolo.rate` (names and defaults read from
  `IgnitorDsl.Slots`, never retyped), by one helper, `RecordedEvent.withWobbleOf(data)` in `SongReading.kt`: the live
  reading (`SongReading`) and the work page's (`_part_reading.kt` in apps/notstrom). A depth written without its rate
  takes the slot's default rate, the one the engine plays. Nothing is sent or changed on the wire: the band only reads.
- **The song.** `Wobble` (in `Song.kt`) holds the four for a note; `SongEvent` and `Strum` carry one (`wobble`, none
  by default). A depth or a rate of no number, or under 0, is none. A strum keeps the deepest vibrato and the deepest
  tremolo of its notes, each with its own rate.
- **The rule.** `FretWiggle` (strings, commonMain): the size is `MOST * sqrt(min(1, (vibrato + TREMOLO_SHARE *
  tremolo) / FULL))`, with `MOST` 4 mm each way, `FULL` half a semitone, `TREMOLO_SHARE` a half. The square root:
  the songs' vibratos are small (Kokon's sing 0.025 to 0.04 semitones), so a small one is still seen and a large one
  is not wild. The rate: the vibrato's, else the tremolo's, else 5.5 Hz, held to 4 to 7 Hz. It swells in over 0.15 s
  from the note's start and out over 0.08 s before its end, so the hand never jumps.
- **The hand.** `FrettingHand.at` rocks the wrist along the string (the neck's x) while the pluck's note is held (its
  gate, up to the next pluck, until the hand moves away); the fingertips go a share of the way with it (`ROLL`, 0.3:
  a fingertip rolls on its string), so the fingers flex a little as they do in a real vibrato. A note on an open
  string does not rock the hand (no finger stops it). `StringPlayer` needs no change: it places the arm by the
  fretting hand's wrist, so the arm follows.

Specs (checks for the future): `SongSpec` (the recording's four fields reach the event and the strum; a strum keeps
the most of its notes; numbers of no number, or under 0, are none), `FretWiggleSpec` (no wiggle without a vibrato or
a tremolo; grows with depth, the tremolo counting less, up to its most; the rate's choice and its range; the swell in
and out, never beyond its size; NaN guarded) and `FrettingHandSpec` (the wrist rocks by the rule's size while the
note is held, the fingertip by its share, and stands still without a vibrato, before and after the note, and on an
open string).

Where to see it: Kokon, Sirene's melody (tags `sing`, `soar`, `chime`): the lift and the landing (`soar`, vibrato up
to 0.35 semitones with a tremolo, the landing's held A at 0.30) rock the most; `sing` and `chime` slightly. Rune's
`spin` has a small vibrato (0.05 to 0.07 semitones).

## Acceptance

- A held note with a vibrato or a tremolo rocks the fretting hand a little along the string, more for a deeper one;
  a note with neither stands still.
- No jump at the note's start or end; a left-handed player rocks the same way.

## History

- 2026-11-24: created from the maintainer's words.
- 2026-12-15: IN PROGRESS. the maintainer: go (2026-12-15)
- 2026-12-15: BUILT: the events carry the vibrato and the tremolo, and the fretting hand rocks with them
  (`FretWiggle`); the coordinator's decisions recorded. To be built and tested by the coordinator.
- 2026-12-15: review round 1 CLEAN (reviewer-opus-high), its MINORs and NITs applied: "stands still after the note"
  checked at crests of the rock (and once where the gate ends before the next pluck); `withWobbleOf` has a spec; the
  square-root law pinned; the vibrato's size given a lower bound. None skipped.
- 2026-12-15: the maintainer confirmed the decisions (the fretting hand, every string player by default; subtle but
  visible); not seen live yet.
- 2026-12-15: the maintainer looked live: "It works fine, but let us half the intensity". `MOST` 4 mm to 2 mm.
