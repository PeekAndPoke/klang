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
| `rig` | 0: screamer, high gain, push-pull, snare cut, 4x12 | 1: plain, two gain stages and two lowpasses; 2: the HM-2 into a clean amp |
| `takes` | 1: each guitar played once | 2: each played twice, the second take through an amp of its own (four takes) |
| `second`, `under` | 0, 0.70 | the rig of the second take (0, 1 or 2), and how loud it is against the first |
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

## What the web gave (2026-11-28, a research agent through webq; graded by source)

The sessions of the 1990s are thinly documented: no primary source names the amp, the pedal, the cabinet, the
microphones, the number of tracks or the EQ of Whoracle, The Jester Race, Colony, Heartwork or Swansong.

- **Tuning:** The Jester Race and Whoracle in C standard, Drop A# on some of Colony (Wikipedia). Heartwork in B
  standard (a tab site, weak).
- **Heartwork:** a Peavey 5150 (Mixdown; Wikipedia on Amott), its crunch channel "boosted by a stomp box, albeit not
  a Tubescreamer" (Mixdown). A retailer's blog says JCM 800s and an HM-2 instead, unsourced. Two or three days went
  into finding the guitar sound; it came in a small room (Jeff Walker, Metal Hammer).
- **Studio Fredman, the nearest sourced case** (At The Gates, 1995, Nordstrom in an interview): a distortion pedal
  into a Peavey amp, two SM57s on small cabinets. His two microphones: one on the cone's centre almost touching the
  grille, one beside it at 55 degrees, equal faders, the first for the attack, the second for the body.
- **Tracks:** Nordstrom and Richardson both quad-track the rhythm guitars (interviews; Richardson's from 2011).
- **EQ:** Richardson records with no EQ, the tone from the amp and the guitar. Common practice, not these records:
  a highpass at 80 to 120 Hz, a lowpass at 8 to 12 kHz.
- **The speaker:** a Celestion Vintage 30 covers 70 Hz to 5 kHz, a G12T-75 80 Hz to 5 kHz (the maker).
- **The Tube Screamer** in front of a high-gain amp: a mid boost and a bass cut, to tighten the low end (Wikipedia;
  Richardson: "just to tie in the bottom-end").
- **Not found:** the HM-2's tone curve (the page was blocked), a measured cabinet response, anything with numbers on
  palm muting, whether these records are scooped or mid-forward.

## The second round of the sound check (2026-11-28)

Built from the hint and the research: `takes` (each guitar played twice, the second take never quite in time, on an
amp of its own) and the HM-2 rig (a hard clipper, a hump at 90 Hz and a double hump at 960 Hz and 1.3 kHz, into
the clean preamp, the push-pull power amp and the 4x12). **The humps of the HM-2 are from memory of the pedal, not
from a source, and not tuned by ear.** The early In Flames recipe on the switches: `strings = 1`, `amps = 2`,
`takes = 2`, `second = 2`.

Measured on the held chord, as above (one string everywhere):

| Variant | level | 180 | 355 | 710 | 1.4k | 2.8k to 5.6k | hash, 180 to 710 Hz |
|---|---|---|---|---|---|---|---|
| two takes, an amp each | -20.7 | -6.7 | -5.9 | -7.9 | -11.1 | -12.0 | -44.3 |
| four takes, the band's rig | -18.8 | -5.8 | -4.8 | -7.7 | -11.2 | -11.9 | -44.9 |
| four takes, the second the HM-2 | -18.6 | -7.8 | -5.9 | -6.1 | -12.4 | -13.7 | -44.2 |
| the HM-2 rig alone | -22.3 | -9.0 | -9.1 | -4.3 | -13.2 | -18.3 | -44.2 |

Four takes stay as clean between the harmonics as one (the hash does not come back), and are 2 dB louder than two.
The HM-2 rig puts its weight at 710 Hz to 1.4 kHz and takes it from the top.

## The maintainer listened (2026-11-28): one string rips

"With strings = 1 or a low value the issue is that on low notes the saw is clearly audible as a saw. Which sounds
very synthetic, which is why I probably chose a higher unison value to mask that 'ripping' sound."

Why a low note rips, read from the rig: the cutoffs before the amp are fixed in Hz (the string's lowpass at 5.5 to
7.5 kHz, the humbucker's at 3.3 kHz). The low E at 82 Hz gets about 40 harmonics through, all in step, so the wave
is one sharp edge 82 times a second. A note two octaves up gets 10 through. The chorus hides the edge by smearing
it, and pays with the hash.

Three switches against it, built into the sound check:

| Switch | The band today | The other |
|---|---|---|
| `spread` | 0.10 | how far the strings of one note are detuned, for example 0.02 |
| `dark` | 0: the same cutoff in Hz for every note | for example 6: a ringing note keeps 6 harmonics, 4 kHz more at the pick, closing in 0.25 s |
| `source` | 0: a saw | 1: the engine's plucked string (Karplus-Strong). A sketch only, see below |

Measured on the held chord, an amp each, the hash between the harmonics against what lies on them (dB):

| Variant | 180 to 710 Hz | 710 to 1.4k | 1.4k to 2.8k | 2.8k to 5.6k |
|---|---|---|---|---|
| 13 strings, spread 0.10 (the band) | -28.7 | -23.1 | -10.7 | -3.9 |
| 13 strings, spread 0.02 | -35.7 | -31.5 | -26.1 | -15.3 |
| 3 strings, spread 0.02 | -38.0 | -32.9 | -28.8 | -20.9 |
| 2 strings, spread 0.02 | -42.0 | -35.6 | -29.0 | -21.0 |
| 1 string | -44.3 | -39.8 | -29.3 | -23.4 |

- **The spread, not the number of strings, makes most of the hash**: 13 strings at a fifth of the spread have 7 dB
  less of it in the body and over 10 dB less in the top.
- **`dark = 6` reaches through the amp**: the held chord loses 6 dB at 1.4 to 2.8 kHz and 13 dB above; the chugs
  hardly change, as the pick stays open. Whether that takes the rip or only the life is for the ear.
- **The plucked string did not work out blind.** Its pluck is noise, as strong in every partial, so it comes out
  thin (the fundamental of the low E 20 dB and more under the bands above) and 16 dB quieter than the saw, whatever
  of its knobs was turned. It would need a shaped pluck, which is engine work.

## The maintainer listened again (2026-11-28): start from scratch

- "The dark param definitely does something to make it sound more like a string."
- "I have to hit the amp with at least 10.0 or more to get a distorted sound. Before everything sounds very smooth
  ... not the coarse sound I would expect from a distorted guitar. Especially the parallel thirds sound very soft,
  there is no harshness at all."
- "The makeGuitar function is doing a lot of stuff ... so many params chosen over time and I do not really remember
  why I did this. I think we have to fully start from scratch."
- A setting of the first sound check that "also sounds distorted guitar-like": `tuning = -2`, `strings = 16`,
  `spread = 0.03`, `dark = 12`, `amps = 2`, `rig = 0`, `takes = 2`, `second = 2`, `under = 0.70`, `hit = 2.50`.
  "But when the sound rings out it gets dull and loses the distortion."
- "But in any case, let us start from scratch."

Why the band's rig is smooth and loses its distortion as a note rings, read from the rig: its three gain stages
together amplify about 16 times (24 dB), into soft curves. A note is clipped only while it is loud; as the string
falls, it drops under the curve's bend and comes out clean, and with `dark` also dull. A high-gain amp has far more
gain than the string has level, so a note stays clipped for seconds.

### The second song: "Soundcheck: Gitarre von vorn" (`builtinsongs/SoundcheckFromScratch.kt`)

One guitar built anew, playing the same six parts. The first sound check stays as it is, to compare.

- **The string, three things:** a saw; a lowpass that follows the note (`dark` harmonics while it rings, `pick` Hz
  more at the hit, gone in 0.25 s); the note dying away. `dark`, `pick` and `decay` are the string's knobs from
  the pattern; a palm mute turns all three down.
- **The amp, four things:** a highpass before the gain (`tight`); the gain in dB (`gain`), half of it into each of
  two clipping stages with a highpass between them; the speaker (no bottom, a peak at 2.7 kHz `bark`, an end at
  `wall`); the level. No pedal, no power amp, no snare cut, no compressor, no body.
- **The knobs:** `strings`, `spread`, `dark`, `pick`, `gain`, `tight`, `wall`, `bark`, `amps`, and `part`,
  `tuning`, `room`, `drums`.

Measured (dry, no drums): how loud the held chord still is 2 s after its start.

| Variant | after 2 s |
|---|---|
| the band's rig, one string | -1.7 dB |
| from scratch, `gain = 20` | -4.9 dB |
| from scratch, `gain = 46` (the default) | +0.7 dB |
| from scratch, `gain = 60` | +0.7 dB |

At 46 dB the chord does not fall while it rings: the amp stays in its clipping. The level is matched to the band's
rig (-20.4 dB against -20.7). Its top is lower than the band's rig's (the band from 2.8 to 5.6 kHz at -20 dB
against -12 with one string): `bark`, `dark` and `wall` are the knobs for it, by ear.

## The string and the pickup first (the maintainer, 2026-11-28)

"So let us maybe think about starting really from the guitar and the pickup ... a Les Paul and an EMG 81 pickup. I
think this is the crucial part ... If we are not able to model this we do not even need to go further. I think the
pedal and amps should be the easier part." (A different, creative way, as the crush on the supersaw of Noch
seltsamere Dinge, is saved for later.)

The EMG 81, from the shop's page and Wikipedia (through webq): an active humbucker for the bridge, a ceramic
magnet, high output (3.0 V RMS), 10 kOhm; resonant frequency 1630 Hz by Wikipedia (the coordinator remembers
2.25 kHz from the maker; unconfirmed).

Built into the second song as `source = 1`, from the physics of an ideal string, no filters but the coil's:

- A pickup hears the string's speed, and a string picked at one point moves as a pulse wave whose width is the
  pick's place (`pickAt`). A pulse, not a saw.
- The pickup sits at one place and cannot hear the waves whose still point lies there: holes fixed in Hz
  (`pickup`, 1290 Hz and its multiples for 4 cm from the bridge on the low E string). The same pulse again, late by
  a fixed time, taken away.
- The coil's resonance (`coil`) as a lowpass.

Measured, the harmonics of e3 against its fundamental: the holes are where the physics puts them (-38 dB at
1318 Hz, -42 dB at 2636 Hz, -47 dB at 3955 Hz), the harmonics 2 to 4 are 5 dB over the fundamental (a bridge pickup
hears little of it), the coil's peak sits at 1.6 to 1.8 kHz.

Not in it yet: the holes belong to a string, and the model takes every note as played on one (the low E's
1290 Hz); the humbucker's two coils (a wider window, a hole near 2.9 kHz on the low E); the stiffness that lets a
real string's partials drift apart, so its wave never stands still.

## The chain to model, and the pulse is too finished (the maintainer, 2026-11-28)

To keep track, the chain of the video: **Les Paul -> EMG 81 -> Boss SD-1 -> Peavey 5150.**

"The pulze source is not too bad. The issue is that it sounds too synthetic as it already reaches the clipper as a
square wave, so there is nothing it can add. We would maybe need something like a triangle wave cut at the top and
the bottom ... trapezoid wave."

The trapezoid is what the string's PLACE at a point does where the pulse is its SPEED: the same wave with every
harmonic falling off twice as fast. Built as `edge`: a one-pole lowpass at `edge` times the note, after the two
pulses. `edge = 1` is the trapezoid (the default now), 100 the pulse. Measured on e3 before the amp: the harmonics
2 to 5 at -1, -3, -6 and -10 dB (they were at +5, +6, +5 and +3), the pickup's holes unchanged. Through the amp at
its 46 dB the trapezoid comes out darker than the pulse (2.8 to 5.6 kHz: -25.6 dB against -18.9) and holds a
ringing chord a little less (-2.6 dB after 2 s against -1.8): it hits the amp less hard, so `gain` wants to go up
with it.

Of the chain, in the second song: the string and the pickup (`source`, `pickAt`, `pickup`, `edge`, `coil`), and a
stand-in for the amp. The SD-1 is only its bass cut (`tight`); its mid hump and its own soft clipping are not built.

The maintainer's own form of it, "something like tri.mul(10).clamp(-1, 1)", is `source = 2` with `slope` (1 a
triangle, 3 two thirds flat, 10 nearly a square). Measured on e3 before the amp at `slope = 3`: odd harmonics only
(the third at -13 dB, the fifth at -27, the seventh at -30; the even ones 45 dB down and more), no holes of a pick
or a pickup. Through the amp it holds a ringing chord (-0.5 dB after 2 s) and is the darkest of the three sources
(2.8 to 5.6 kHz: -30 dB).

## Cleared out (the maintainer, 2026-11-28)

"Ok my triangle approach does not seem to work well. Let us continue from these settings and throw everything out
that we do not need for the pulze trapezoid": `pickAt = 0.12`, `pickup = 1290`, `edge = 12`, `coil = 1630`,
`dark = 12`, `pick = 4000`, `gain = 50`, `tight = 120`, `wall = 5000`, `bark = 3.0`, `amps = 2`.

Out of the second song: the saw and its unison (`strings`, `spread`), the cut triangle (`source`, `slope`). The
string is four lines now: the pulse, the pulse again at the pickup's place taken away, the one-pole toward the
trapezoid, the coil; then the lowpass that follows the note and the decay. With these settings (dry, no drums):
the held chord at -17.7 dB, 3 dB over the band's rig, and -1.7 dB after 2 s.

## The pulse's edges scratch (the maintainer, 2026-11-28)

"I can really hear the edges of the pulze. I have no word for this, but it is this constant almost 'scratching'
sound ... in general the sound is really getting closer to the In Flames sound I have in my inner ear ... So the
source signal is an issue now ... the pulze."

Why, from the model: a pulse wave is frozen. Its harmonics are exact multiples of the note and keep their places
against each other for ever, so the same edges come round at the same places in every period, and the amp clips
them into the same shape every time. A real string is stiff: its harmonic number n lies at n * sqrt(1 + B * n * n),
a little too high, the higher the more, so the harmonics run apart from the first moment and the wave never has
the same form twice.

Built as `stiff` (the B above; 0.0001 is about a wound low E string): the pulse is no longer one wave but its 64
harmonics, each a sine of its own in the sine's partial bank, at the stretched places, with the pulse's levels; the
pickup's place is the same bank again with every sine late by the same time. `stiff = 0` is the frozen pulse
again: it measures as the pulse wave did (the harmonics of e3 before the amp within 1 dB up to 2 kHz, the holes
at 1318, 2636 and 3955 Hz; the same levels through the amp). The render takes about twice as long as with the
pulse wave (5.4 against about 10 times real time for the whole song).

## The second amp in the second song (the maintainer, 2026-11-28)

The maintainer turned the second song by ear (`stiff = 0.00005`, `dark = 16`, 32 harmonics instead of 64, the
level 0.031): "We might be getting somewhere. Do we have the second amp with the Boss HM-2 pedal?" It was only in
the first sound check. Now in the second, in its style:

- `hm2` (0 none, 0.5 under the first sound, 1 as loud): each guitar is played again, never quite in time, a little
  further in (pan 0.25 and 0.75), through an amp of its own.
- That amp, three things: the pedal's hard clipping after `chain` dB of gain (40), its tone knobs on full (a hump
  at 90 Hz, a double hump at 960 Hz and 1.3 kHz; **from memory of the pedal, not from a source**), and the first
  amp's speaker. No gain stage after the pedal: the clean channel.
- Its level is matched to the first amp's by measurement (0.75), so `hm2 = 1` is as loud as the first sound.

Measured (dry, no drums, the held chord): the HM-2 sound alone has its weight at 710 Hz to 1.4 kHz (-3.3 dB of the
whole, the first sound -9.6 there) and less above 2.8 kHz (-19.8 against -16.7).

## A bass guitar under the guitars (the maintainer, 2026-11-28)

"Please also add a bass guitar to 'complete' the guitars." In the second song as `bass` (its level, 0 for none): the
band's bass of Der Schmetterling as it was that day, copied without its dip for the snare; NOT from scratch. It plays
the roots an octave under the guitars: held under the chords, eighths under the chugs going along with their
accents, the gallop's own rhythm, the harmony's roots under the twin lead. Measured (dry, no drums): with it the
band from 40 to 90 Hz stands at -9 to -14 dB of the whole in every part, where the guitars alone leave -14 to
-37 dB.

## Der Schmetterling on the new guitar (the maintainer, 2026-11-28)

"Can we try to export this guitar sound and import it in Schmetterling ... I do not care about how Schmetterling
sounds, it can fully change. Please also combine guitar 2 and 3 into one. You could stack() the lines. Then try to
apply the 'theory' from the video. Meaning: currently the rhythm guitar (2+3) play thirds and other harmonics. We
should probably try to avoid this and move the third into the lead guitar (guitar 1) to get the rubbing 3rds."

Built (Der Schmetterling's file is changed in the working tree, on top of the maintainer's own uncommitted edit,
and NOT committed; a copy of the file before the change lies in the coordinator's scratch folder):

- **Export and import.** The second sound check exports `string`, `amp`, `hm2Amp` and `hm2`, and is published as
  the module `peekandpoke/soundcheck-gitarre` (a module's name is meant to be permanent: to settle before this
  leaves the workbench). Der Schmetterling imports them. What is turned in the sound check's file is turned in the
  song.
- **The old rig is out of Der Schmetterling**: pickups, pedals, preamps, power amps, cabs, `makeGuitar`, the two
  amps and the two buses. Kokon keeps its own copy.
- **Guitar 2 and guitar 3 are one guitar** (`guitar23`, their lines stacked, each keeping its tag for the live
  act), played twice: far left and far right, each take through an amp of its own.
- **The twin lead:** guitar 1 on the left, the same a third above on the right (`guitar1Third`), each through an
  amp of its own.
- The guitars' dynamics (`guitarDyna`) are the notes' velocity now (the old rig's `pregain` is gone); their fader
  is `guitarLevel` (0.45).
- With the sound check's `hm2` above 0 every take is played once more through the HM-2 amp.

Where the two lines of the rhythm guitar are NOT a fifth, a fourth or an octave apart (read from the notes; left
as written, for the maintainer to decide): row 1, second half: a third on steps 3 and 4; row 2, second half: a
sixth on step 1 and a third on step 4; row 3, second half: thirds on steps 4 and 7, a sixth on step 5; row 4,
second half: a sixth on step 3, a third on steps 4 and 7, a second on the last. Everything else is a power chord
split over the two lines.

Measured, the first 40 bars rendered (the whole song, with drums): as loud as before (-16.1 dB against -16.0),
the band from 180 to 710 Hz 2 dB stronger, 710 Hz to 2.8 kHz 1 to 2 dB weaker, 2.8 to 5.6 kHz 6 dB weaker. The
render takes longer: 2.4 times real time against 3.8 before (on the JVM; the browser has not been tried).

## A hole in the guitars of Der Schmetterling (the maintainer, 2026-11-29)

The maintainer set `hm2 = 0.20` and `gain = 70` as the defaults, then showed the song's spectrum: "There somehow
is a big hole in the guitars in Schmetterling with this guitar" (their guess: the snare cut; that left with the old
rig, the guitars have none now).

Found by measuring the rendered song in third-octave bands: 3 dB missing at 1.0 to 1.27 kHz against the bands
beside it, and again from 2.5 kHz. That is the pickup's hole: the model took EVERY note as played on the low E
string, so every guitar had the same hole at 1290 Hz and its multiples. On a real guitar the holes belong to the
string, a fourth higher on each.

Fixed in the string: a note is taken on the highest string that reaches it (the strings a fourth apart from the low
E, which follows `tuning`), and `pickup` is the hole on the low E string. Measured on e3 before the amp: the
harmonic at 1318 Hz from -44 to -10 dB, the hole now near 2.3 kHz, where the D string has it. The song again
(with the new defaults, so two things changed): 1.0 and 1.27 kHz from -17.7 and -17.5 to -13.6 and -12.2 dB, level
with the bands beside them.

**The cost, to settle before this plays live:** with `hm2` above 0 every take in Der Schmetterling is played
twice, eight guitar takes in all, and the first 40 bars render at 1.2 times real time on the JVM (2.4 with `hm2`
at 0, 3.8 with the old rig). The browser has not been tried and is likely too slow for it.

## Too heavy for a laptop (the maintainer, 2026-11-29)

"Schmetterling is currently overwhelming my laptop ... cannot do it."

Where the cost sits, timed on the second sound check (dry, no drums, no bass; seconds to render its 59 s):

| Variant | seconds | against the base |
|---|---|---|
| base: 64 harmonics, the amp 8 times oversampled, no HM-2 | 10.4 | |
| 32 harmonics | 7.6 | -27 % |
| 16 harmonics | 6.3 | -40 % |
| the phase signals of the pickup's place left out | 10.1 | nothing |
| the amp 4 times oversampled | 8.8 | -16 % |
| the amp not oversampled | 7.5 | -28 % |
| the HM-2 as second takes with amps of their own | 21.8 | +109 % |

Done about it:

- **The HM-2 sound is a second way through the same amp** (`parallel`, beside the first, before the shared
  speaker), no longer a second take with an amp of its own. `hm2Amp` and the export of `hm2` are gone; a song gets
  the HM-2 sound with `amp`. What is lost: the second sound being a take of its own, never quite in time.
- **The number of harmonics is a knob per register:** `harmonics = 32` for a low guitar, `harmonicsLead = 16`
  for a high one (exported as `stringLead`; Der Schmetterling's lead guitars play it). The maintainer had gone from
  32 back to 64 by ear; 64 is one number away.
- **`over`** (8): how often the amp is oversampled; 4 is cheaper and a little rougher. Left at 8.

Der Schmetterling's first 40 bars now render in 26 s (2.8 times real time), with the HM-2 sound in it; they took
59 s with the second takes, 30 s without any HM-2, and 18.7 s with the old rig. Still a third heavier than the old
rig. The sound moved with it: 800 Hz to 1.27 kHz 2 dB stronger than with the second takes (the HM-2's humps now
come from the same take, in step with the first sound).

## The machine gun is back (the maintainer, 2026-11-29)

"Now we have the 'machine gun' back in Schmetterling ... I have no idea what I did in the old sound, to have it
sound more 'continuous' ... maybe the adsr on the guitar?"

What the old sound had that the new one lost, read from the two versions: the old amp had about 24 dB of gain, so
what the pattern did to each note came through as loudness: the accents of `guitarDyna` (0.98 against 0.65, on the
`pregain`), and an attack of 4 to 6 ms that was never the same twice. The new amp has 70 dB. It flattens every
difference in loudness, the accents were on the notes' velocity and are gone after it, and every note began the
same way: the same 3 ms, the string caught at the same point of its swing. The same note sixteen times a bar.

Done (the string's side committed, Der Schmetterling's in the working tree):

- The string takes `attack` and `turn` from the pattern (`turn`: where in its swing the string is caught, 0 to 1,
  so every note has another form).
- Der Schmetterling's `guitarTouch`: the accents go into the TONE, as on a real guitar under high gain. A soft note
  is picked duller and darker (`pick` 1000 Hz, `dark` 8, half way to a palm mute), an accent bright and open
  (4300 Hz, 16); the attack is 4 to 6 ms again; `turn` differs from note to note.

Not measured: whether it is a machine gun is for the ear. The song is as loud as before and renders in 28.7 s for
its first 40 bars (26 before).

## The two pedals, from their circuits (research of 2026-11-29, through webq)

The maintainer asked how the pedals are modelled and from what knowledge, then for research in depth. What came
back (no schematic or service note was reached; the numbers are from analysis sites, S, forum quotes, H, and sums
over part values the researcher remembered, marked so):

**Boss SD-1**
- A gain stage with three silicon diodes in the op-amp's feedback, two one way and one the other (H; Guitar World
  agrees on the asymmetry): the clean signal passes and the clipped part is added.
- That stage works only above 720 Hz (S, Electric Druid: the same in the OD-1, the TS-808 and the SD-1). Its gain
  at minimum drive is about 8 times, 18 dB (computed from remembered values; Electric Druid's "7.8 is more like the
  SD-1" supports it), up to about 221 times; below about 90 Hz it is 1.
- Inside the loop a lowpass at 1.56 kHz at full drive, against 5.6 kHz in the Tube Screamer (S).
- The tone stage: a lowpass near 720 Hz is sourced for the Tube Screamer only; the SD-1's own values were not
  found. Wikipedia: "midrange-focused (centered around 800 Hz)".
- As a boost (drive 0, tone noon, level full), computed: flat under 90 Hz, rising 6 dB an octave to 720 Hz, falling
  again above: a broad hump of about 15 dB near 700 to 800 Hz.
- Not found: a schematic, the level's gain, the diodes' voltages, any measured curve, a metal producer's settings.

**Boss HM-2** (S: Electric Druid's analysis of a pedal whose one channel is "practically identical" to the HM-2,
and a second site)
- Two fixed transistor stages, 24 and 21 dB; an op-amp clipper "not hugely different from the Tube Screamer" with
  8 to 15 dB more (the Dist knob), asymmetric; a germanium pair in series that gates the quietest part; silicon
  diodes to ground, a hard clip. So 53 to 60 dB before the diodes. The top ends at 6 to 7 kHz.
- The tone knobs come AFTER the clipping, as three resonances: 87 Hz (Q 3.7), and 958 Hz (Q 3.4) with 1278 Hz
  (Q 3.7) side by side as one wide peak. (The coordinator's guess had the places right, 90, 960 and 1300 Hz, and the
  peaks two to three times too wide.)
- Not found: how many dB the knobs give, a curve with everything on full, the output level.
- Use: "dimed" (Wikipedia); Entombed at Sunlight through a small Peavey combo, tuned to B (Guitar World).

Built into the second sound check's amp:

- `boost` (15 dB): the SD-1 as a boost, a broad peak at 750 Hz (Q 0.4) in front of the gain. Its own clipping is
  not built: where it sets in hangs on the pickup's volts, which the model does not have.
- The HM-2 way: `chain` 60 dB into a lopsided soft clip, a lowpass at 6 kHz, a hard clip, a lowpass at 7.2 kHz,
  then the three resonances at their sourced places and widths, each `color` dB high (15, by ear). The germanium
  gate is not built. Its level is matched again (0.70).

Measured (dry, no drums, no bass): the boost takes 3 to 4 dB from the bands under 300 Hz and gives 2 to 3 dB at
500 to 800 Hz; the HM-2 way alone has its weight in two third-octave bands, 1.0 and 1.27 kHz, 12 dB over the
bands beside them.

## Back to the old rig, with cherries picked (the maintainer, 2026-11-29)

The maintainer reverted Der Schmetterling to its old rig: "not everything is bad about this old version. The
guitars here appear something like guitars ... that is the strength ... and sadly I am not even sure where it comes
from. The weakness is the frequencies, pickups and the pedals ... The In Flames sound does not fit Schmetterling as
a song fully. But the direction is worth going into." Asked what to change, the coordinator named seven things;
the maintainer had all of them applied, and the single coil ("the thing that scratches in the ears massively").
In the working tree of Der Schmetterling, NOT committed (it holds the maintainer's own pending edits):

1. The string's lowpass follows the note: `dark` 14 harmonics, `pick` 4000 Hz gone after 0.25 s (was 5.5 to
   7.5 kHz for every note, swept at 0.5 Hz; `brightness` is gone).
2. The unison's spread 0.03 on all three guitars (was 0.07 and 0.10).
3. The humbucker's peak at 2000 Hz, q 1.5 (was 3300, 2.1).
4. The screamer's clipper from 720 Hz (was 220), its tone without the peak (q 0.7, was 1.8 at 6.5 kHz).
5. The snare cut on the guitars halved, -2 dB (was -4).
6. The power amp's presence (2 dB at 4 kHz) out; the cab's bark is the one lift that stays.
7. 12 dB more gain over the high-gain preamp's three stages (0.30, 0.35, 0.85; were 0.10, 0.15, 0.75).
8. The single coil's peak at 3800 Hz, q 1.6 (was 4750, 3.1: 10 dB at 4.75 kHz).

Measured, the song's first 40 bars in third-octave bands, against the reverted version: 2.5 kHz -3 dB, 3.2 kHz
-6, 4 kHz -8, 5 kHz -8; 800 Hz to 1.6 kHz 1 dB up; **317 to 500 Hz 0.5 to 1 dB DOWN** (after changes 1 to 3
alone it was 0.5 to 1 dB up: changes 4 to 7 together took it back, so the body did not come up as hoped); as loud
and as costly as before. A caution from the song's own notes: a filter that moved with every note was taken out on
2026-09-14 because it "gave every note the same shape, which the ear reads as synthetic"; change 1 is one.

## The cherries rolled back; the rhythm guitar as one, on two sides (the maintainer, 2026-11-29)

The maintainer by ear on the eight changes: the note-following lowpass makes the song "plastic" again (removed first),
then the whole "muffig", no high end left on the guitars. Der Schmetterling rolled back to the old rig by the maintainer.

On that old rig one experiment, at the maintainer's word: guitar 2 and guitar 3 are one guitar (`guitar23`, their two
lines stacked, each keeping its tag for the live act), both in guitar 2's rhythm, and that guitar is played twice,
once far left and once far right (`guitar23_take(2, 0.0)`, `guitar23_take(3, 1.0)`). Measured with guitar 3's rhythm,
before the maintainer chose guitar 2's: spectrum and loudness practically unchanged, the two sides less alike (L-R
correlation 0.59 from 0.71, side against mid -5.8 dB from -7.6), the same render cost. Not measured again with guitar
2's rhythm. The maintainer: "we keep the current state of Schmetterling, we learned some things, they need to settle".
The song is in the working tree, with the maintainer's own edits, not committed by this session.

In the live act the strumming hand looked choppy and moved a little too much (the maintainer). `StringPlayer.strumAt`
snapped through the strings in the design's fixed stroke time and waited at the side until the next note; now a
stroke's time follows the gap between its two notes (0.3 of it, never quicker than the design's stroke, never slower
than 3.5 of them), so the hand swings through the whole gap and slows toward each side. Over several strings it goes
0.8 of the swing (was 1), on one 0.36 (was 0.4). Both hold for the bass too. Compiled, not looked at.

## Decide before implementing

- Which switch, by ear, moves the sound toward what the maintainer is after: `strings`, `amps`, `rig`.
- Whether the string should darken while it rings (a lowpass that closes over the note), which the rig does not do.
- What a palm mute is in the band: the sketch here, or a knob of its own on the string.
- Whether the sound check stays in the list of built-in songs (it is in the player's playlist with them).

## Acceptance

The maintainer has listened to the switches and said which way the rig goes; what follows from it is a ticket of
its own.

## History

- 2026-11-29: the cherries rolled back by the maintainer; guitar 2 and 3 as one, far left and far right; the strumming hand eased.
- 2026-11-29: Der Schmetterling back on its old rig; eight changes from what the sound checks taught, in its working tree.
- 2026-11-29: the maintainer's settings by ear: `gain = 55`, `boost = 10`, `hm2 = 0.10`, `chain = 20`, the master at 3.0 (after `boost` 15 took the low end, and 5 and 3 on the way).
- 2026-11-29: the pedal research in; the SD-1 as a boost and the HM-2 from its circuit built into the amp.
- 2026-11-29: the machine gun: the accents into the tone, `attack` and `turn` per note.
- 2026-11-29: too heavy for a laptop: the HM-2 sound into the same amp, harmonics per register, `over`.
- 2026-11-29: the maintainer's defaults (`hm2 = 0.20`, `gain = 70`); a hole at 1.29 kHz found and fixed: the pickup's holes per string.
- 2026-11-28: the guitar exported from the second sound check; Der Schmetterling's guitars rewritten on it (uncommitted, for the maintainer's ears).
- 2026-11-28: a bass guitar under the guitars in the second song (the band's, copied).
- 2026-11-28: the second, HM-2 amp in the second song (`hm2`, `chain`), on the maintainer's settings.
- 2026-11-28: the maintainer: the pulse's edges scratch. The pulse as 64 sines on a stiff string (`stiff`).
- 2026-11-28: the second song cleared down to the pulse trapezoid, at the maintainer's settings.
- 2026-11-28: the maintainer: the pulse leaves the amp nothing to add; a trapezoid. `edge` built.
- 2026-11-28: the maintainer: the string and the pickup first. A picked string under a bridge pickup from two pulse waves.
- 2026-11-28: the maintainer: start from scratch. The second song, one guitar of a string of three things and an amp of four.
- 2026-11-28: the maintainer: one string rips on low notes. `spread`, `dark` and `source` added and measured.
- 2026-11-28: the web research in; the sound check's second round: `takes`, and the HM-2 rig.
- 2026-11-28: the maintainer's hint on the early In Flames sound (two sounds blended, four takes) noted.
- 2026-11-28: the sound check song built, rendered in seven variants and measured.
- 2026-11-28: created, on the maintainer's word.
