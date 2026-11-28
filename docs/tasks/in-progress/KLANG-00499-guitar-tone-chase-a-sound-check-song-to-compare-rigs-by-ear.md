# KLANG-00499: Guitar tone chase: a sound check song to compare rigs by ear

> **Status (2026-11-28): IN PROGRESS.** The sound check song is built and measured; the maintainer listens next.
>
> **Part of:** KLANG-00459 (Metal band instruments: one band, the same instruments in every metal song)

## Why this exists

The maintainer (2026-11-28), about Der Schmetterling and Kokon: "we have to chase the guitar sound or we are not
getting anywhere ... guitars do not really 'sound'. They bite in the speakers of my car. They do not really 'carry'
... something is off, and I think one part might be all the filters add comb everywhere, which gives some
cacophonic mishmash." The targets named: the guitars of Carcass and In Flames in the late 1990s. And: "I also think
that we are overdoing things with the whole guitar rig pipeline."

The maintainer's plan: a demo song with a guitar riff where several sounds can be tried: an E power chord held, the
same in halftones (In Flames tuned down to C), rhythm melodies, and palm mutes, which the band does not have yet.

Later the same day, thinking aloud (no instruction): the rig assumes a real string as its input, but the input is a
supersaw "which has all the brightness in the world", so the brightness would have to be cut at the right places.

## What is built

The built-in song "Soundcheck: Gitarren" (`builtinsongs/Soundcheck.kt`): the rhythm rig of Der Schmetterling as it
was on 2026-11-28, copied, playing six parts: the held E power chord, the chord in halftones down to C, palm-muted
chugs, a gallop, a twin lead in thirds, and a lead over chugs. Its switches, one thing each:

| Switch | The band today | The other |
|---|---|---|
| `part` | 0: all parts in a row | 1 to 6: one part, looping |
| `tuning` | 0: E | down to -4: C |
| `strings` | 13: every note a chorus of 13 detuned saws | 1: one string |
| `amps` | 1: both guitars through one amp | 2: an amp for each |
| `rig` | 0: screamer, high gain, push-pull, snare cut, 4x12 | 1: plain, two gain stages and two lowpasses |
| `hit`, `room`, `drums` | 0.75, 0.25, 1 | how hard the amp is hit, the room, the beat |

The palm mute is a first sketch from the two knobs the string has (its brightness down to 400 Hz, its decay to
0.15 s), by a pattern of 1 and 0. The master is plain: the level and the limiter of Der Schmetterling's, without its
reverb and its glue on the mids. The plain rig's level is matched to the band's by measurement (2.8).

## Measured (2026-11-28, renders of the song, dry, no drums; no agent can listen)

The energy per octave band of the held E power chord, in dB against the whole, mono sum:

| Variant | 90 | 180 | 355 | 710 | 1.4k | 2.8k to 5.6k | above |
|---|---|---|---|---|---|---|---|
| the band (13 strings, one amp) | -5.6 | -11.0 | -7.9 | -7.7 | -7.5 | -8.7 | -38 |
| one string | -6.5 | -6.6 | -5.9 | -7.9 | -11.4 | -12.2 | -37 |
| the plain rig, 13 strings | -1.6 | -10.3 | -11.3 | -13.0 | -13.3 | -15.7 | -42 |
| the voice alone, 13 strings (no amp) | -1.5 | -12.8 | -13.6 | -14.6 | -14.9 | -15.9 | -34 |

How much of the held chord lies between its harmonics (more than 6 Hz from a multiple of 41.2 Hz), against what
lies on them, in dB:

| Variant | 180 to 710 Hz | 710 to 1.4k | 1.4k to 2.8k | 2.8k to 5.6k |
|---|---|---|---|---|
| the voice alone, one string | -43.7 | -40.2 | -32.3 | -25.5 |
| the voice alone, 13 strings | -42.4 | -35.8 | -11.3 | -4.2 |
| the band's rig, one string | -43.5 | -38.7 | -28.8 | -22.6 |
| the band's rig, 13 strings | -28.2 | -23.1 | -10.7 | -4.0 |

What the numbers say, and what they do not:

- **The band's rig is level from 355 Hz to 5.6 kHz**, the band from 2.8 to 5.6 kHz as strong as the mids, and the
  band from 180 to 355 Hz 3 dB under its neighbours (the screamer's highpass at 220 Hz and the snare cut at 220 Hz
  both sit there).
- **The chorus of 13 saws is what fills the top**: with one string the bands above 1.4 kHz fall by about 4 dB and
  the band from 180 to 355 Hz rises by 4 dB.
- **The chorus through the amp makes hash between the harmonics**: 15 dB more of it from 180 Hz to 1.4 kHz than
  with one string, where the detune alone (the voice without the amp) makes none. Above 2.8 kHz as much lies
  between the lines as on them; there the detune itself is wider than the 6 Hz the measure allows, so that part of
  the number is the chorus, not the amp.
- **One amp or two measures the same** in these numbers; they do not look at the notes of two guitars meeting in a
  clipper (the twin lead), so this says little.
- **Left and right do not cancel** in the mono sum (1 to 2 dB under the two sides, where unrelated sides give 3).
- **Before the amp the voice is not bright**: above 5.6 kHz it lies 34 dB down. The amp's clipping lifts 1.4 to
  5.6 kHz by 7 dB. What a string does and the saw does not: a string's high partials die within the note, the saw
  is as bright at the end of a held chord as at its hit.
- Whether any of this is what the maintainer hears is theirs to say.

## The maintainer's hint (2026-11-28): how the early In Flames sound is built

A video by a guitarist who plays with In Flames' Jesper Stromblad in another band, retelling what Stromblad
remembers (second hand, and "memory is what memory is"; automatic captions, names garbled):

- **Two sounds blended into one.** The main one: a Les Paul with an EMG 81 into a Peavey 5150 (a Marshall
  Valvestate on the earliest albums), boosted by an overdrive (a Boss SD-1 in the video). The second: a Boss HM-2
  with everything on full into the CLEAN channel. Alone the HM-2 "sounds quite horrible"; blended under the main
  sound it gives the aggression. More of it on some songs, less on others, none on leads and melodies.
- **Four takes.** Left and right each have a take of the main sound and a take of the HM-2 sound.
- **Tuning:** C standard (every string two whole steps down), and a drop tuning of that.
- **The harmonies are split between the guitars.** A riff in natural minor, the second guitar a third above, "like
  you would play dyad chords but they're divided with two guitars and panned hard left and right". Sometimes the two
  swap root and third on the second round.
- **The bass** plays the roots, clanky, with some gain, and carries much of the whole.

What it means for the band's rig, to be tried in the sound check: every take is ONE guitar through an amp of its
own (no chorus inside a note, no two parts in one clipper; the width comes from separate takes), and the second,
HM-2 kind of sound is a rig of its own, mixed under the first.

## Decide before implementing

- Which switch, by ear, moves the sound toward what the maintainer is after: `strings`, `amps`, `rig`.
- Whether the string should darken while it rings (a lowpass that closes over the note), which the rig does not do.
- What a palm mute is in the band: the sketch here, or a knob of its own on the string.
- Whether the sound check stays in the list of built-in songs (it is in the player's playlist with them).

## Acceptance

The maintainer has listened to the switches and said which way the rig goes; what follows from it is a ticket of
its own.

## History

- 2026-11-28: the maintainer's hint on the early In Flames sound (two sounds blended, four takes) noted.
- 2026-11-28: the sound check song built, rendered in seven variants and measured.
- 2026-11-28: created, on the maintainer's word.
