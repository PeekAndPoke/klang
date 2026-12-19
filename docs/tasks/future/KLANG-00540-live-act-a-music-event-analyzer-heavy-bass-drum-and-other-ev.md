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

## Fact sheet for the round (2026-12-19): who reads the music today

Read from the code on 2026-12-19 (`main` at `f2792eecb` with the working tree of that day), not from memory. Paths
are relative to `klangviz/src`: `c/` is `commonMain/kotlin/liveact/`, `j/` is `jsMain/kotlin/liveact/`.

### What everyone reads from

- The song's events, through `c/song/Song.kt`: `Song.times(tags)` (when the events of the tags start, show clock),
  `Song.drumHits(kit)` (the drummer's hits, by `DrumTags`), `Song.notesOf(tag)`, `Song.strumsOf(tags)`, each wrapped
  in a `Part` (`Song.part`) that a player asks with `Part.refresh()`. `Show.times(vararg tags)` is `Song.times`.
- An event's strength `v` is its gain against the loudest of its tag known when it was added, never under 0.25
  (`Song.add`). A recording is measured against its whole; a growing song against what was known so far.
- A growing song is read ahead by `apps/common/src/jsMain/kotlin/liveact/SongReading.kt`: `AHEAD` 8 cycles, at
  least `AHEAD_SEC` 14 s, at most `MOST_AHEAD` 32 cycles; it forgets what lies `KEEP_SEC` 16 s behind what is heard.
- The tempo, through `c/Show.kt`: `Show.bpm` (the song's, 120 without one), `Show.bar` (240 / bpm),
  `Show.beatAt(t)` (beats since `songStart`).
- The loudness, through `Show.energyAt(t)` and `Show.energy` (set once a frame in `LiveAct.keepTime`): `Energy`
  (`c/sound/Energy.kt`) with `slow`, `burst`, `level`, `low`, `mid`, `high`. A recording reads `Loudness.at(t)`, a
  table measured once from its audio. Live music (`PlayingMusic.energyAt` in `apps/common`) ignores `t`: it feeds
  `LiveLoudness` (`c/sound/LiveLoudness.kt`) with what the analyser hears now (`FALL` 0.25, `SLOW` 0.75, `BURST`
  0.06, `FORGET` 30, `HEADROOM` 0.85).

### The table

"Grows": whether it works for a song that grows while it plays (`Part.grows`, `Part.refresh`). "Time": "t" means a
pure function of the show's time (with the seed and the song as known), so any second can be asked; "state" means it
carries something from frame to frame or from one plan to the next. The rules are in the numbered list below it.

| # | Who reads (main function) | What it reads | Grows | Time |
|---|---|---|---|---|
| 1 | `LightPlan.runs`, `bassDrumRuns` | the kick tag's times | yes, 2 s ahead | t (a cache only) |
| 2 | `LightPlan.frontAt` (the strobe's flashes) | `show.beatAt` | yes | t |
| 3 | `LightPlan.moodAt`, `rigAt`, `frontColor`, `frontAt` | `show.bar` once (`bar0`) | yes | t |
| 4 | `Stage.sinceKick`, `Riser.light` | the kick tag's times | yes | t |
| 5 | `Crowd.update` and its shader | `energyAt(t).slow`, `.low`, the beat | yes | t recorded, state live |
| 6 | `Mover.strength`, `burst`, `apply`, `nod` | `energy.slow`, `.burst`, the beat | yes | t recorded, state live |
| 7 | `breathing` | `show.energy.slow` | yes | t recorded, state live |
| 8 | `EyeWarmth.at` | each player's note starts | yes | t |
| 9 | the eyes' glow in each player's `update` | the player's own notes | yes | t |
| 10 | `NoteLight.level`, `Kit.answer`, `Marimba.answer`, the bell | own notes | yes | t |
| 11 | `Song.drumHits`, `planDrums`, `Drummer.update` | drum hits by tag, the beat | yes | state |
| 12 | `planStrings`, `StringPlayer.update`, `busyAt` | strums, the bar, the beat | yes | state |
| 13 | `planStringStrolls`, `StringStroller` | strums, the bar | yes, 14 s ahead | state |
| 14 | `planTrumpet`, `trumpetUp`, `freeToLook` | notes, the bpm | yes, 13 s ahead | state |
| 15 | `MarimbaPlayer.update`, `CrossedMallets.at`, `CountIn.at` | notes, the bpm | yes, with a limit | t |
| 16 | `Notstrom.idlesOf`, `idlesAt` | the player's part, read again | yes | t |
| 17 | eye contact (`_eye_contact.kt`, `herNotes`) | the trumpet player's note starts | yes | t |
| 18 | `chooseLook`, `chooseKind` via `Choreography` | `Notstrom.seenAt`, the bar | yes | state |
| 19 | `CameraFilm`, `Rounds.begins`, `View`, `Falcon.arm` | `show.bar`, `songStart` | yes | t |
| 20 | `Score`, `Cast`, `DrumTags`, `scores/*` | nothing: says what the parts are | n/a | n/a |

### The rules, row by row

1. `c/lights/LightPlan.kt`. `LightPlan.runs` reads `show.times(kick)`; the tag is the score's `DrumTags.kick`, handed
   `LiveAct` to `Stage` to `Lights` to `LightPlan`. `bassDrumRuns`: a hit within 0.03 s of the one before counts
   once; a run is 8 hits or more, each less than 0.25 s after the one before. `LightPlan.strobes`: on from
   `from - 0.02` to `to + 0.08`, only for a run whose `from` is at or after `FIRST_SHADOWS` (45.0 s on the show's
   clock, not the song's). `?nostrobe` switches it off. Grows: the runs are found again whenever the kick list is a
   new list (`Song` clears its cache on each `version`); a run shows once its 8th hit is read, about 2 s after its
   first, well inside the 14 s read ahead. Time: a function of the kicks known; the cache holds no decision.
2. `LightPlan.frontAt`, while `strobes` says yes: the sixteenth `(show.beatAt(t) * 4).mod(1.0)`; below 0.28 the
   front lamp is full (1.0), else `Strobe.LOW` (0.22); the other lamps give `Strobe.REST` (0.35) of their light
   (`LampGroup.share`); `Lights.light` makes the colour `FrontColors.BLUE` while it strobes.
3. Same file, no events: the moods (`ROUND` 28 bars, `TURNS` 4, 8 or 16 bars), the rigs (`RIG_HOLD` 14 + `RIG_TURN`
   2 bars), the front colour (a new one every 40 bars), the front lamp's shadow stretch (bars 26 to 34 of every 40,
   placed by the seed, `SHADOW_FADE` 8.0 s, not before `FIRST_SHADOWS` 45.0 s, `OPENING_FADE` 20.0 s). Bars are
   `bar0`, the first song's bar, kept for the whole show and counted from 0 on the show's clock. What follows from
   the front lamp (`FrontFade.level`, the haze, the wall, `Stage.shadowReach`, `ShadowEyes`) reads the lamp, not the
   music.
4. `j/stage/Stage.kt` `Stage.sinceKick`: the last `show.times(kick)` at or before `t` (binary search, raw tag times,
   no merging of doubles). `j/stage/Riser.kt` `Riser.light`: `exp(-sinceKick / BEAT_FADE)` with `BEAT_FADE` 0.14 s;
   the gap's glow from `GAP_REST` 0.07 to `GAP_BEAT` 0.30, the floor's pool from `POOL_REST` 0.0 to `POOL_BEAT`
   0.05; times the stage's own light, less in the ghosts (`1 - 0.85 * ghostShare`). Needs only the past.
5. `Stage.skyAndCrowd` asks `show.energyAt(t)` (a second time in the frame) and hands `min(1, slow)`,
   `min(1, low)` and `show.beatAt(t)` to `j/theatre/Crowd.kt` `Crowd.update`; all 0 before the click and before the
   song. The shader: the sway is `lively * (0.03 + 0.11 * uEnergy)`, the rise on the beat
   `lively * uEnergy * (0.025 + 0.03 * uLow) * (0.5 - 0.5 * cos(2 pi beat))`; some groups go on every second beat
   (`fract(g * 7.0) > 0.7`). Time: a recording's `Loudness.at(t)` can be asked for any second; live loudness is
   now only and has meter state.
6. `j/band/figure/Mover.kt`, used by every player: `strength()` is `clamp((show.energy.slow - 0.12) / 0.5, 0, 1.25)`,
   pulled toward 0.85 by the member's `steady`; `burst()` is `depth * 0.25 * show.energy.burst * strength() *
   (1 - steady)`; `apply` makes the head and trunk wander by `0.5 + 0.5 * min(1, slow / 0.6)`; `nod(beat)` nods on
   the beat index with the seed's chances and the member's fits. Same time kind as row 5.
7. `breathing`: depth `0.045 * (0.7 + 0.6 * slow)`, pace by the seed (14 to 19 breaths a minute).
8. `LiveAct.poseBand` gives `Notstrom.playsAt(player)` (`show.times(cast.tagsOf(player))`; for the drummer
   `DrumTags.beat`: kick, snare, toms, raw) to `c/band/dress/Eyes.kt` `EyeWarmth.at`: each note start warms for
   `hold` 2.0 s, the warmth cools with `cools` 7.0 s, nothing older than `LONG` 6 cooling times counts;
   `EyeLook.FULL` 0.9 is as white as they get. `?warm=` holds it.
9. Each player sums its own recent notes for the eyes' glow: `Drummer.update` `v * exp(-age / 0.35)` over 1.5 s (a
   hat counts 0.25), emissive `2 + 14 * min(1.6, e)`; `MarimbaPlayer.update` `exp(-age / 0.3)` over 1.2 s,
   `2 + 12 * ...`; `StringPlayer.update` `exp(-age / 0.25)` within `NoteLight.WINDOW` 4.0 s, `2 + 13 * ...`;
   `TrumpetPlayer.update` `2 + 14 * blow` (`soundAt`: `v` while the note sounds, falling with 0.08 s after it).
10. The instruments light at their hits, each by its own decay: strings `c/band/instruments/strings/NoteLight.kt`
    `NoteLight.level` (`FLOOR` 0.35, `STAGE` 1/3 of the held time, `QUICKEST` 0.02, `SLOWEST` 1.5, `DAMP` 0.06;
    held until the gate or the next pluck), handed as `lit`, `ringing`, `stops` to the instrument, which swings the
    string along its sounding part (`StringSwing`); `Kit.answer` over 1.5 s (drum glow `max(0.6, v) * exp(-age /
    fade)`, cymbal swing `v * 0.22 * exp(-age / 0.5)`, kick push `v * 0.012 * exp(-age / 0.06)`); `Marimba.answer`
    over 1.2 s (light `max(0.6, v) * exp(-age / 0.22)`, dip `exp(-age / 0.05)`); the trumpet's bell `max(0.6, v) *
    exp(-age / 0.25 - max(0, age - held) / 0.06)`. All times `GlowFlash.boost` (`PEAK` 5.0, `FALL` 0.07) in the glow.
11. `Song.drumHits(kit)`: kick events within 0.03 s merged (`Song.merged`), the feet take turns where kicks are less
    than 0.45 s apart; snare hands take turns under 0.22 s; toms and cymbals by free hands (`BUSY` 0.19 s).
    `c/band/instruments/drums/DrumPlan.kt` `planDrums` gives each limb its hits. `Drummer.update`: a bob from the
    last snare or kick `v * exp(-age / 0.12)`, the foot rises 0.16 s before its kick, the nod and sway by
    `show.beatAt`, the rest pose by `restShare` (`REST_AFTER` 3.0, `REST_SINK` 2.5, `REST_READY` 1.2, `REST_RISE`
    2.2 s). State: `Song` keeps `ForgottenHits` and the drummer `DrumPlan.carryOn` across `Song.forget`; a recording
    gives the same as a function of time.
12. `Song.strumsOf(tags)`: notes within 0.03 s make one strum. `c/band/instruments/strings/StringPlan.kt`
    `planStrings`: a down-stroke after more than `PAUSE` 0.28 s or on a bar's start (within `ON_BAR` 0.02 s of
    `round(t / bar) * bar`, bars counted from 0 on the show's clock), else down and up in turn; the past up to `now`
    is kept from the plan before. `StringPlayer.update`: `busyAt` (`c/band/instruments/strings/Busy.kt`:
    `BUSY_REACH` 1.8 s before and after, `BUSY_EACH` 0.6) drives the body (`0.35 + 0.65 * playing`); the member
    wanders only while `playing > WANDER_BUSY` (0.05), by a `WanderClock` that keeps state from frame to frame.
13. `c/band/instruments/strings/StringStrolls.kt` `planStringStrolls`, from `j/.../strings/StringStroller.kt`: a
    phrase ends at a silence over `SILENCE` 6.0 s from a strum's end (`max(d, g)`); a stroll runs from `INTO` 12 s
    into a phrase longer than `LONG` 30 s to 6 s after it; an end not known yet runs `HOUR` (3600 s); a begun stroll
    stays and ends no sooner than `RETURN` 6 s. Known ahead: `STROLL_AHEAD` 14 s live, infinity for a recording.
    `Notstrom.seenAt` hides the stroller's notes from the camera (`outsideStrolls`, margin `LOOK_BARS * show.bar`).
14. `c/band/instruments/trumpet/TrumpetPlan.kt`: `planTrumpet` (a phrase starts at a note after more than 6 s of
    silence from the last note's end; a stroll where she is free more than 30 s, from 12 s in, back 4 s before the
    next note; `lowest` and `highest` note so far), `trumpetUp` (up from 0.85 s to 0.15 s before a note, down from
    0.9 s to 1.7 s after), `freeToLook` (none inside a phrase). `TrumpetPlayer.soundAt` averages pitch and blow over
    13 samples 0.06 s apart. Her beat is her own: `t * bpm / 60 - beatsBefore`, both fixed when she is made. Her
    KDoc: a jump-free way back needs the song known 13 s ahead.
15. `MarimbaPlayer.update`: the arms rise from `READY` 1.2 + `RISE` 1.8 cycles before a note (cycle `240 / bpm`)
    and are down `DONE` 1.4 + `FALL` 1.2 s after; `c/band/skills/CrossedMallets.kt` `CrossedMallets.at` at every
    pause long enough (Rune: hold 1.5, move 1.2, lower 2.4 s); `c/band/skills/CountIn.kt` `CountIn.at` nods on the
    four beats of the bar before a phrase (`BeforePhrase` pause 2.0 bars, `LEAST_PAUSE` 1.125). The KDoc of
    `CrossedMallets.at` names the live limit: until the next note is known a pause counts as long enough.
16. `j/band/notstrom/Notstrom.kt` `idlesOf` gives a member's part, read a second time as its own `Part`, to
    `c/band/skills/IdleSkill.kt` `idlesAt`: a use timed by `ChanceInSlots` (seed) is kept only where the part's pause
    (`PartPause.at`) covers it and `IDLE_MARGIN` 1.0 s either side (the marimba: `MarimbaPlayer.idleMargin(bpm)`),
    and `keepsIdle` keeps the score's share (`Score.idles`).
17. `c/band/skills/_eye_contact.kt`: the trumpet player takes no eye contact where one of her notes begins within
    `CONTACT_CLEAR` 3.0 s of the use. The timing is the score's `eyeContact` (`ChanceInSlots`).
18. `c/camera/LookPlan.kt` `choose`, `chooseLook`, `chooseKind`, asked by `j/camera/Choreography.kt` with
    `activity` = `Notstrom.seenAt`. Rounds of `ROUND` 48 bars from a start 2 to 14 bars into the song (seed); a look
    spans `LOOK_BARS` 3 bars. A seldom player (`Cast.seldom`) with more than 2 note starts in the look's window takes
    the round's first look; else the first player in `ORDER` (seeded start) with more than 3, not the one shown just
    before; a portrait may be followed by the same player's hands where they have more than 2 (`handsAfter`); none
    playing gives an angle. Grows: a look not begun is chosen anew from what is known, a begun one is kept
    (`LookPlan.begun`). State: `plan`, `heard`, and the take-offs before the one who strolls (`retreats`, from her
    walk), which change the rounds' kinds (`flownBefore`).
19. The camera by bar without events: `CameraFilm` cues (`c/camera/CameraSheet.kt`, e.g. `KOKON_FILM`, 23 cues over
    66 bars, written by hand per turn of the song) counted from `songStart`; `Rounds.begins`, `Rounds.leaves`;
    `View` hand moves (`HAND_CIRCLE` 22 bars, 9 and 5 bars); `Falcon.arm` by bars.
20. `j/Score.kt`, `j/band/Cast.kt`, `c/song/DrumTags.kt`, `j/scores/*`: written by hand per song: which tags each
    player plays (`Cast.tagsOf`), which tag is the kick, the snare, the cymbals, the toms, who plays seldom (Der
    Schmetterling: Rune, Sirene; Kokon: Wucht, Beben; Noch seltsamere Dinge: Rune), the film, `idles`. No code finds
    a song's sections, fills, drops or breaks; the only place that knows a song's turns is a hand-written film.

### The same thing worked out in more than one place

- The kick's hits, three readings: `LightPlan.runs` and `bassDrumRuns` (raw tag times, doubles dropped within
  0.03 s), `Stage.sinceKick` (raw tag times, doubles kept), `Song.drumHits` via `Song.merged` (doubles merged within
  0.03 s; feeds `Drummer` and `Kit`). `Notstrom.playsAt` for the drummer reads the kick raw again (`DrumTags.beat`).
- How busy a player is, measured six ways: `Drummer.update`, `MarimbaPlayer.update`, `StringPlayer.update` (each a
  decayed sum with its own time, 0.35, 0.3, 0.25 s), `busyAt` in `StringPlayer.update` (1.8 s either way),
  `EyeWarmth.at` (2 s hold, 7 s cooling), and the note count in a 3-bar window in `LookPlan.choose`.
- How loud the music is: `Mover.strength` and `breathing` (`show.energy.slow`) and the crowd (`energyAt(t).slow`),
  asked twice a frame (`LiveAct.keepTime`, `Stage.skyAndCrowd`; `PlayingMusic.energyAt` hears once within 4 ms).
- A pause or a phrase in a part, each with its own rule: `planTrumpet` and `freeToLook` (over 6 s from a note's
  end), `planStringStrolls` (over 6 s from a strum's end, incl. its gate), `BeforePhrase.phraseAfter` (2 bars from a
  note's start), `CrossedMallets.at` (long enough for hold and move), `idleAt` (`PartPause` with a margin),
  `restShare` (3 s after, 1.2 s before), `MarimbaPlayer.update` (cycles before, seconds after), `trumpetUp`.
- The strolls: `planTrumpet` and `planStringStrolls` share the numbers (12 s in, 30 s, an end not known yet) and
  each works them out itself.
- The beat and the bar, counted from different zeros: `Show.beatAt` (from `songStart`), `TrumpetPlayer` (its own
  `beatsBefore`, fixed when she is made), `planStrings` (bars from 0 on the show's clock), `LightPlan` (`bar0`, the
  first song's, from 0), `Choreography.cycle` and `View.bar` (taken anew at a song change), `MarimbaPlayer`
  (`240 / show.bpm` each frame).
- The light of a hit falling off, four decays: `NoteLight.level`, the trumpet's bell, `Marimba.answer`,
  `Kit.answer` (`GlowFlash` alone is shared).
- One part read twice: each member's player `Part` and the second `Part` in `Notstrom.idlesOf`.

### What an analyzer would have to give

Derived only from the rows above.

- The kick's hits as times, with doubles merged, and runs of fast kicks (each under 0.25 s, 8 or more) as stretches.
- The last kick before a moment.
- Every drum hit with its drum and strength, the limbs left to the drummer.
- Each part's notes or strums: start, length, gate, pitch, strength, the notes sounding together.
- When each player begins a note (the union of their tags), with strolls taken out for the camera.
- The pause a moment lies in, for any part: the note before and the note after, start and end.
- The phrases of a part at a given silence (6 s from note ends; 2 bars from note starts).
- How many notes a player begins in a stretch (3 bars).
- The tempo: bpm, the bar in seconds, the beat at a moment, where the song began on the show's clock.
- The loudness at a moment: `slow`, `burst`, `low` (`level`, `mid`, `high` have no reader today).
- How far ahead the song is known (14 s live, all of it recorded), and that it changed (`Song.version`).
- Strength relative to the loudest of a tag, and whether that loudest is the whole song's or only so far.
- What the score says by hand: which tag is which part, who plays seldom, a film's cues by bar.

### What I could not read (UNVERIFIED)

- UNVERIFIED: which kit pieces glow in `Kit.answer` (`lights.glow`); the `GlowFlash` KDoc says the kick and the
  snare. The function was read only in part.
- UNVERIFIED: the inside of `StringSwing` and `StrungInstrument.play`; read only what `StringPlayer.update` hands
  them (`lit`, `ringing`, `stops`).
- UNVERIFIED: `Marimba.hoverAt` and the trumpet's `Stroller` and `StrollRoute` timing (by her strolls and her own
  beat); not read.
- UNVERIFIED: how `Choreography` decides a take-off before the one who strolls (`retreat`, `Approach`): it reads her
  figure's place, not the music, as far as was read.
- UNVERIFIED: how a recording's `Loudness` table is measured (outside the live act; its KDoc says once, from its
  audio, levels against its 98th percentile).

Searches run (in `klangviz/src/commonMain/kotlin/liveact` and `klangviz/src/jsMain/kotlin/liveact`, comment lines
left out): `\.(times|drumHits|notesOf|strumsOf|byTag|part)\(`, `beatAt\(`, `\.bpm`, `\.bar`, `energyAt`,
`\.energy`, `\.(slow|low|burst|level|mid|high)`, `\.song`, `refresh\(\)`, `\.grows`;
`busyAt|NoteLight|GlowFlash|eyesWarm|eyesWaver|warmth|energy`;
`phraseAfter|PartPause\.at|idleAt\(|CrossedMallets|lastsUntil|\.around\(|seldom|restShare|BeforePhrase\(`;
`playsAt|seenAt|activity`; `\bkick\b|Drum\.Kick`; files naming `\bbeat\b|bpm|Energy\b`;
`section|chorus|verse|drop|fill` (no reader of a song's sections). The same readers searched in `apps/notstrom`,
`apps/common/src/jsMain/kotlin/liveact`, `meet` and `hands`: only `PlayingMusic`, `SongReading` (the live song and
its loudness) and `_part_reading.kt` (a dev page that reads a part without sound) turned up. Left out as not part of
the picture: the beat on the line at the top (`LiveAct.housekeeping`) and the dev pages.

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
- 2026-12-19: fact sheet written.
