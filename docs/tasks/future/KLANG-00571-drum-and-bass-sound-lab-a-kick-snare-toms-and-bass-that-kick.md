# KLANG-00571: Drum and bass sound lab: a kick, snare, toms and bass that kick, and a fast loop to find them

> **Status (2026-12-29): IDEA.** The plan, for the maintainer's word; measured and a first rough kick tried 2026-12-29
>
> **Part of:** KLANG-00459 (Metal band instruments: one band, the same instruments in every metal song)

## Why this exists

The maintainer (2026-12-29), about Der Schmetterling: "The metal kick drum we have in Schmetterling still does not
'kick' at all. It is just no present." The music is accepted as it is; "the sounds, especially the drums (kick,
snare, toms) and the bass guitar are not yet there where they need to be". And the way of working is too slow: "We
need a way for you, claude, to iterate on it quickly." The task: imagine the ideal setup, then work backwards.

## Measured (2026-12-29)

Six cycles of the dense part (from body cycle 16), 12 kicks, the maintainer's working copy of that night, the song's
wall-clock seed pinned. No agent can listen: these are measurements, not a verdict on the sound.

**The kick is close to absent from the mix.** Before the master its peak is -22.8 dB; the snare's is -9.7 dB. "Change"
below is the finished mix with the kick against the same mix without it, in the first 50 ms of a hit, in dB:

| Band (Hz) | 25-45 | 45-65 | 65-100 | 100-160 | 160-1500 | 1500-3000 | 3000-5000 | 5000-9000 |
|---|---|---|---|---|---|---|---|---|
| Today | 4.2 | 1.3 | 0.2 | -0.1 | -0.2 to 0.1 | 0.0 | 0.2 | 1.2 |
| Today's kick, 12 dB louder | 10.3 | 6.1 | 4.1 | -0.6 | -1.1 to -1.0 | 0.7 | 2.0 | 6.4 |
| A rough new kick | 1.4 | 10.0 | 9.0 | 5.5 | -1.9 to 0.6 | -1.5 | 1.9 | 5.9 |

Two causes, level and design:

- **Level.** It sits 13 dB of peak under the snare. Its level was matched to the kick before it, not to the band.
- **Tuning.** It plays `e1` transposed by -3: 34.6 Hz. Two thirds of its energy lies under 45 Hz, where small
  speakers give almost nothing and where the bass plays the same note at about the same level.
- **The beater.** The crack is noise around 2.6 kHz, under the guitars, 8 dB below the rest of the band there. The
  guitar cab leaves room above 5 kHz.

The rough new kick is a sketch made in minutes: tuned to 51.9 Hz (the fifth of the song's root, so in key), a fast
drop of two octaves, a click at 3 to 4 kHz, 12 dB more gain. It also costs: the limiter pushes the guitars down by up
to 2 dB on each hit.

**Where the time goes.** A trivial render through Gradle took 7 s (27 s with a compile), of which 0.14 s was audio.
Run straight on the JVM, 8 renders of 10 s of the song took 6 s in parallel. The kick alone renders at 23 times real
time, the whole band at 2 to 3 times.

## The room: a techno DJ and a rock producer

**Round 1, the dream.** The DJ wants a groovebox: the loop never stops, a knob turns, the sound changes in the next
bar, and the kick is judged on the big system with the bass running. The producer wants the band in the room, three
kicks set up side by side, a record they love on the other fader, and somebody playing them blind. Both want the
same thing underneath: hear a change at once, in the mix, against a reference.

**Round 2, the fight.** The producer: a kick alone tells nothing, solo is where kicks go to lie. The DJ: without the
kick alone you cannot see its shape. Settled: every sound is shown twice, alone and in the band, and the band
decides. The DJ wants the sub at 35 Hz. The producer: that is the bass's room, and nobody hears it in a car. Settled:
one owner per band. The bass keeps 30 to 45 Hz, the kick takes 50 to 90 Hz and the click.

**Round 3, the cut.** The DJ starts to design the lab: a server, an app, twelve pages. The producer: "You are building
a studio, I want to record a kick tonight." The rough scripts of 2026-12-29 already give four variants in four
seconds. So the sound comes first, with those scripts, and a tool is built only where a round showed it hurts.

## The ideal, and the way back from it

| The ideal | What it needs | Today | The step |
|---|---|---|---|
| Claude tries 20 kicks in the time of one | a render without Gradle, many at once | works as scratch scripts | 1 |
| Each try comes with a verdict in numbers | a scorecard, the same for every try | a rough one | 1 |
| The maintainer hears three, not twenty, at once | a listening page: one loop, keys 1 to 9 switch the sound without a gap | WAV files by hand | 2 |
| The ear is not fooled by louder or by names | the mixes matched in loudness, the names hidden until the vote | no | 2 |
| "Like that record" is a number | the same scorecard over a reference | no reference | 2, needs the maintainer |
| A knob turns and the next bar has it | the good knobs as `let` lines in the song, live in the studio | the studio plays edits already | 3 |
| Under a second per try | the band's stems kept, only the drum rendered new; a JVM that stays warm | no | 5, only if it hurts |

## The work

1. **The lab, small** (`console/tools/drumlab`). From the scratch scripts: give it a song, a section, a part and a
   list of variants (an instrument, a gain, a note); it renders each alone and in the band, in parallel, with pinned
   seeds, and prints the scorecard. Per variant: the change in the finished mix per band (the table above), the same
   behind a 150 Hz highpass (a phone or a small speaker), how fast the hit rises, how long it rings, what it costs the
   guitars, the peak and the loudness.
2. **The listening page.** One local HTML file from the lab: the loop, a key per variant, the mix without the drum as
   a control, loudness matched, names hidden, a vote and a note per variant, saved as a file Claude reads.
3. **The sounds, one at a time.** A round is: Claude makes many, the scorecard drops the weak, the maintainer hears at
   most four, the winner is the next round's start. In this order:
   1. **Kick and bass together**, since they share the low end: the kick's note and click, its level, the bass's low
      end, and a short `duck` of the bass under the kick.
   2. **The snare** against the new kick. Its hits are the loudest thing in the song today, so it is a question of
      balance before it is one of design.
   3. **The bass guitar** above 100 Hz: grind and pick, so it is heard as an instrument (KLANG-00471 has a rig design).
   4. **The toms.** Der Schmetterling has none; Noch seltsamere Dinge has some. They are made from the kick and the
      snare that won, so they sound like one drum kit.
   5. **The whole kit through one bus**: a little shared drive and compression, a short room. Then the master again,
      since louder drums hit its limiter harder.
4. **Share what won** with the other metal songs (KLANG-00464), and write down what worked as a recipe in
   `/klang-music-writing`.
5. **Faster, only if a round showed the wait hurts**: a JVM that stays warm, and the band's stems rendered once so
   only the drum is new. The master needs a way to run over a ready stem; nobody has looked at that yet.

## Decide before implementing

- **The direction of the kick**: a tight, clicky modern metal kick, or a deeper, rounder one. The rough one leans to
  the first; "an audible whoom" was the wish of 2026-11-27.
- **References**: one to three records whose drums kick the right way. The files stay on this machine and out of the
  repo; only numbers are written down.
- **Songs are edited only on the maintainer's word.** The lab works on copies; a winner goes into the song when the
  maintainer says so.

## Acceptance

- The maintainer picks the new sound over today's in a blind, loudness-matched comparison, and says it kicks.
- The kick is heard on a phone and in the car, as well as on headphones.
- The numbers, as a guide and not a gate (first values from the rough kick, to be set again from a reference): each
  hit lifts the finished mix by 6 dB or more between 50 and 100 Hz and by 4 dB or more somewhere above 3 kHz, and
  costs the guitars less than 1 dB.
- A round with ten variants takes Claude under a minute from idea to scorecard.

## What the rounds showed

By the maintainer's ear, on copies of the song; the numbers explain, they do not decide. Scripts, variants and WAV
files are in the git-ignored `tmp/drumlab/round1` and up.

- **Kick:** the rough new kick "registers as a kick-drum for sure". In round 1 the tight one was preferred, perhaps
  only because it left the snare room; the deep one stays open. Kick and snare are worked on together since then.
- **Today's snare** adds nothing to the finished mix between 700 Hz and 5 kHz, and only its head layer drops in pitch
  (7 semitones in 15 ms).
- **A drop of 45 ms is a "boing"**: the ear follows the glide. The drop that worked takes 12 ms, over two octaves.
- **Five ringing tones between 0.9 and 3 kHz are a cowbell.** Eight inharmonic tones from 1.4 to 5.5 kHz, still in pitch and
  decaying in 60 ms, on a drum tuned to 265 Hz (210 before), are "near what I imagine" (round 3, D).
- **In the song since 2026-12-29** (Der Schmetterling): the deep kick, the "peng" snare, a short duck of the bass, louder
  hats. Knobs at the top of the song: `kickLevel`, `snareMetal`, `hatsLevel`. The maintainer lives with it for a while and
  adjusts the rest; "good progress".
- **A loop of the dense part is not enough.** The buried hats and the too loud metal showed only in the song. Listening
  files start at the beginning of the song: the build-up shows kick against hats, the snare comes in at 0:17.
- **The mix swings about 0.8 dB more** in loudness than with the old drums. A shorter kick ring, a compressor on the
  master's low band and no bass duck change it little; less drive into the limiter lowers the guitars' dips and raises
  the swing.
- **Step 1 is built (2026-12-29): `soundlab`**, `console/tools/soundlab/soundlab.py`, for any built-in song or `.klang`
  file; its docstring holds the plan's fields. Nine renders of 30 s take about half a minute. It has a blind mode, so of
  step 2 only the page with keys is open. It does not measure the guitars' dip or a highpassed phone version.

## History

- 2026-12-30: ported to Kokon and Noch seltsamere Dinge at the maintainer's word (the kick, the snare, the bass's duck), Kokon
  also with Der Schmetterling's newer guitar rig. Levels set by the numbers, in dB a kick hit adds to the mix at 45 to 100 Hz:
  Der Schmetterling 8.4; Kokon -1.1 before, 7.5 after; Noch seltsamere Dinge 8.0 before, 8.4 after. The ear is still to judge.
- 2026-12-29: created, with the first measurement and a rough new kick. The scripts and four WAV files are in the
  git-ignored `tmp/drumlab/`.
