# KLANG-00542: Live act: the two kinds of time, pure functions of time and followers

> **Status (2026-12-17): IN PROGRESS.** Topic 9 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- Most of the show is a pure function of the show's time and the seed: any moment can be drawn without playing up to
  it (the stills, `?t=`).
- A growing number of parts follow frame by frame with `dt` and keep state: the theatre's crystals
  (`TheatreLights` follower), the fog and the scenery (`SceneryManager.follow`), the camera's memory across songs.
- A jump in time treats the two kinds differently, and nothing says which kind a part is.

## The maintainer's first take (2026-12-16)

"It is a nice goal to have, that the entire show is a function of time, meaning everything is stateless. I am not so
sure if this wil work everywhere." Their example: the theatre's turn from torches to crystals as a pure function of
time would have to look back for what burned before and when it changed. "Probably possible, but maybe a bit over
the top."

The coordinator's answer, a proposal for the round: statelessness is not the goal. The goal is that any moment can
be drawn without playing up to it, and that no part holds state that surprises another. Three kinds:

1. Driven by the song, the score and the seed (poses, strolls, the light plan, the camera's rounds): functions of
   time, as now.
2. A decision and a transition after it (torches to crystals, a land's change): the decision is a fact with a time;
   the transition is arithmetic on the time since. Looking back is cheap where decisions are kept as a list of time
   and value (the concert's timeline, KLANG-00535, would give that list); without such a list, a follower is the
   simpler model.
3. What truly follows (hair and tails, the crowd, smoothed loudness, the picture's quality by frame rate, a camera
   by hand): state is the honest model.

For every part that keeps state, one small contract instead of statelessness: it can say its settled value at a
time and jump there, so a jump in time, a still or a song change never shows a half-done transition.

## The north star (the maintainer, 2026-12-16)

"Still the reproducibility must stay in the center of things. Image we were to broadcast a 'tv-show'. Then each user
would download the code into their browser and we would send the seed. Then everyone should see the same show.
Except for the little things that might differ, due to the different frame rates, resolution etc. But this needs to
be the northstar!" Recorded in `klangviz/MEMORY.md`, "Decisions in force".

What follows from it:

- State is allowed, but what it shows at a time depends only on the seed, the song and the show's time: never on
  how many frames were drawn, the wall clock or unseeded chance. The contract "settle at a time" is then required,
  not a courtesy: a viewer who joins late sees the same show.
- Only the picture may differ per viewer: resolution, sharpness, the fog's and shadows' quality, smoothness.
- Outside the rule by design: a camera moved by hand, the trial switches.

A first check of the code (2026-12-16, to be verified one by one in the round): no unseeded randomness in the live
act (`GroundFog` uses a fixed seed); the wall clock is read in `LiveAct.kt`, `ShowClock.kt`, `FrameCost.kt`,
`Stage.kt`, `Lacquer.kt` and `ShadowEyes.kt`, which look like picture matters (frame cost, how often a costly
effect is redrawn). The gap is the followers that step by the frame's `dt` (the scenery and its fog, the wall's
opening, the theatre's crystals, the time of day's course, the front lamp's fade, the crowd): at 30 and at 120
frames a second they can end a little apart, and after a jump they start from where they were.

The check for the north star (2026-12-16): `klangviz/tools/shots/same.py`, in the fact sheet below. It draws through
the demo host, since the app does not take `?t=` from the address (`showSwitches`: "a frozen show would never start").

Open: a show on live music that grows as it plays is the same for everyone only if the music is broadcast with it
(KLANG-00535, KLANG-00540).

## Fact sheet for the round (2026-12-16, read from the code and measured)

### The test: the same seed and second, drawn again

`klangviz/tools/shots/same.py` (see `klangviz/ref/shots.md`) draws one seed at one frozen second three times through
the demo host, each from a page opened anew, and compares pixel by pixel: a and b after the same wait, c after a
longer one. Measured on this machine, 1600 by 900, GPU, seed 7:

| Run | Lands | a against b | a against c |
|-----|-------|-------------|-------------|
| t 62.1, wait 12 s and 36 s | sea, forest | identical (0.000) | identical (0.000) |
| t 120, wait 2 s and 14 s | sea, peaks, forest, abbey, space, desert | 0.000 to 0.001 | 0.000 to 0.002 |
| t 120, wait 2 s and 14 s | the closed wall | 0.000 to 0.009 | 0.12 to 0.16 |

(Mean difference per pixel on a scale of 0 to 255; no pixel far off anywhere.) So a frozen show is the same picture
every time, down to the last bit on most lands. The one difference found is on the closed wall: the eyes on the
band's shadows come in over a second or so of the page's clock (`ShadowEyes`, below), so a still taken early lacks
them.

What this test cannot show: a running show. A frozen show lets every follower run until it rests; two machines that
play up to the same second at different frame rates are not compared by it. That needs a way to play to a second
and hold there, which is a question for the round (below).

### Who steps by what

Chance: none outside the seed (no `Random` without one, no `Math.random` in the live act).

The clock itself (`ShowClock.showTime`): with a song, the music's transport; between two songs and in a show
without music, the page's clock from where it was. So the show's time is the music's time while a song plays.

Followers that step by the page's clock. One step is made in `Stage.light`: the milliseconds since the last frame,
at most 0.25 s, 0 on the first frame. It drives:

| Follower | What it remembers | Could it say where it rests at a time t? |
|----------|-------------------|------------------------------------------|
| The time of day (`WorldCourse`, `WorldTime.follow`) | the world's light as shown | yes: its target is a function of t and the seed (`WorldVisits`) |
| The scenery (`SceneryManager`: the land shown, the fog, the veil, the wall's opening) | how far each has come, which land is behind the fog | its targets yes; the tour's swap depends on when the fog stood thick, so on the path |
| The ghosts' creep and ease (`WorldLight.ghostCreep`, `ghostEase`) | how near they have come | yes while the look holds; after a change, on when it changed |
| The haze's parting, the underworld's fade, what stands round the audience (`aroundSwap`) | a share each | yes: each follows a target that is a function of t |
| The theatre's lights, fire or crystals (`TheatreLights.follow`, in the crowd) | how far each has turned | yes for the target; the turn itself is the maintainer's example of state that is fine |
| The front lamp's fade (`FrontFade`) | its level | yes: the plan (`LightPlan.frontAt`) is a function of t |

With a step of its own from the page's clock: the eyes on the shadows (`ShadowEyes`, its `crossing`), the one
follower the test caught. The walk-in's house lights count frames of at most 0.25 s (`LightsUp.advance`).

What follows from the 0.25 s cap and the page's clock, read from the code, not measured: a page that was hidden, or
a machine below four frames a second, has its followers fall behind the music, since the music's time runs on and
their steps are capped. They catch up afterwards, at their own pace.

Followers that step by the show's time (the same on every machine, apart from where the frames fall):

| Follower | After a jump in time |
|----------|----------------------|
| Tails that hang (`HangingTail.follow`), hair (`Medusa`, `ShadowHair`, `sinceLast`) | put at rest |
| The camera's approach to someone walking at it (`Approach.next`) | begins anew |
| The way a string player has walked (`WayWalked`) | measured anew from the stroll's start in steps of 0.1 s: this one already settles at a time |
| The string players' strolls planned ahead (`planStringStrolls`) | a stroll that has begun stays; the plan grows with the time it is asked at |
| The loudness heard on live music (`LiveLoudness`) | none: it has only what it heard |

Memory that is a decision, not a motion: the changeover between songs (`Notstrom`: who leaves, who arrives, the
poses eased from) and the camera's memory across songs (`CameraMemory`, a function of the songs played before).

The picture only, by the page's clock, as the north star allows: the frame rate's judge and the sharpness steps
(`LiveAct`, `CameraCut`, `FrameCost`), and how often the lacquer's room is drawn anew (`Lacquer`).

### What this adds to the questions

- Most followers on the page's clock follow a target that is already a function of the show's time. Stepping them by
  the show's time instead (the difference of t between two frames) would take the wall clock out with no new model.
  Unverified: whether any of them must go on while the show's time stands (a pause, the wait before the click).
- The ones that depend on the path are few: the tour's swap of lands behind the fog, the ghosts after a change of
  look, the planned strolls, the changeover. These are where "settle at a time" needs an answer each.
- A test of a running show needs a switch that plays to a second and holds (or draws a fixed list of frame times).
  The demo host is the place: it already takes the frozen time.

## The round: options and the first decision (2026-12-17)

Put to the maintainer:

- A: followers stay, under one small contract: `settle(t)` (go to the rest value at a time) and `step(t, dt)`, the
  `dt` taken from the show's time; one owner per frame decides which (the first frame, a jump and a frozen show
  settle). The coordinator's recommendation.
- B: fixed ticks of the show's time, replayed from a checkpoint after a jump.
- C: no followers, every transition a formula on the time since its decision; needs the list of decisions the
  concert's timeline (KLANG-00535) would give.

**Decided by the maintainer (2026-12-17): the clock is the show's, not the music's.** "I would not make the show
depend on song/music time, rather on the shows time. Then a pause makes sense to stop transitions, like a real pause
on a video tape. But a pause in the music should not stop the world. Also there might be passages where not music
plays at all..."

What follows:

- There is one clock, the show's. Everything steps by it: the pure functions of time and the followers alike.
- A pause is the show's pause: it stops the world, transitions and music with it, as a tape does.
- The music is something the show plays at a moment of its clock. Where no music plays (before a song, between two,
  a silent passage), the show's time runs on and the world with it.
- Today's `ShowClock.showTime` is close to this already: between two songs it runs by the page's clock, and while a
  song plays it is the moment the song began plus the music's time. Open, for the build: while a song sounds, the
  show's clock has to stay on the audio's clock, or the band drifts off the beat over minutes. The coordinator's
  proposal: the show's clock is the master in what it means (pause, jumps, where a song begins), and while a song
  sounds it takes its pace from the audio.
- Decided the same day: A, on the show's time ("yes A) on the shows time"), and the names: `Follower` for state under
  the contract ("ok").

## Built: the followers step by the show's time (2026-12-17)

What stands in the code now (see `ShowStep.kt`, `Follower.kt`, `klangviz/MEMORY.md`):

- `ShowSteps.next(t, stands)` makes one `ShowStep(t, dt, settle, first)` a frame in `LiveAct.frame()`. The first frame,
  a jump ahead by more than `JUMP` (3 s) and a step back by more than `SLIP` (0.5 s) settle; a slower frame steps by at
  most `LONGEST` (0.25 s); a time that stands steps by nothing.
- Every follower driven from `Stage.light`, the crowd's fire and crystals and Sirene's eyes in the shadow take that
  step: at rest on a settle, stepping by `dt` otherwise. The walk-in's house lights are a function of the show's time.
- A frozen show stands at rest from its first frame: 20 stills taken 4 s after the page opened, 18 of them the same
  to the pixel as the old ones after 16 s; the two of the ghosts differ, since the old ones caught the lamp's 26 s
  creep on its way.
- A pause freezes what is in motion, as a tape does. A jump settles; so does skipping the walk-in (the maintainer,
  2026-12-17, asked whether a skipped walk-in should still fade in: "Do not make it too complicated please").
- Outside the rule, as trial tools are: a look changed by hand while the clock stands (frozen, paused, waiting for
  the click) settles on the next frame, so the change shows; while the time runs it eases as before.
- A known gap against the north star: on a jump the tour keeps the land it shows, since which land a tour shows
  cannot be told from the time until the concert's timeline exists (KLANG-00535).

Found on the way, open: in the app the show's time is the audio's last report and moves in steps of about 21 ms, so
at 120 frames a second most frames draw the same moment as the one before. Put to the maintainer: the show's clock
runs on between two reports and is steered by them.

Built behind a switch, 2026-12-19 (the maintainer: "continue with everything that is straight forward"):
`?clock=smooth` makes the show's time `SmoothTime` (`sound/SmoothTime.kt`): on by the page's clock between two
reports, steered by a twentieth of its distance to the report with each picture, never backward; a report more than
a quarter of a second off (a skip, a jump) is taken at once; music that stands gives its report. Without the switch
nothing changes. Open: the maintainer's comparison on a 120 Hz screen, then on by default or not.

The test of a running show (2026-12-18): `?t=120&lead=6,30` on the demo host plays the last 6 seconds before the
frozen time in frames of a fixed length and stands then (`Lead.kt`); `same.py` with `LEAD=6` compares two frame
rates. First measured, seed 7, 1600 by 900, mean difference of 255:

| Scene | 30 against 120 frames | 30 against 10 frames |
|-------|-----------------------|----------------------|
| the closed wall, the drift, t 120 | 0.000 | 0.000 |
| the tour, t 150 | 0.000 | 0.001 |
| the walk-in with the opening, t -6 | 0.006 | 0.018 |
| the sea, t 120 | 0.000 | 0.473 |

The sea's 0.47 is the fog's veil a frame's worth further at 10 frames (0.150 against 0.117): the strobe begins 0.225 s
before t 120, and a slow frame meets it later and steps further. That is the bound of option A: a target is met where
the frames fall. Unexplained, seen once and not again in four repeats: the first still of the sea at 10 frames was
the picture of the frozen show at rest (the wall closed, to the pixel), as if that page had settled at t 120. A worker
stepped the real followers over the real course in a unit test and found the wall open at every rate. Watch for it
when the test is run again.

Still to do for this topic: the followers that step by the show's time already and what each does on a jump (hair, tails,
the camera's approach), and the path-dependent ones (the ghosts after a change of look, the planned strolls, the
changeover).

## Questions for the round

- Which parts may keep state, and how each comes back after a jump (replay a short stretch, reset to a rest state,
  or derive from time after all).
- A word for each kind in the code, so a reader and a review can tell them apart.
- Underlies topics 1, 2, 3, 6 and 7 (KLANG-00533, 00535, 00536, 00539, 00540): to be decided first.

## History

- 2026-12-16: created; the maintainer's first take, a three-way split and the north star added the same day.
- 2026-12-16: the fact sheet for the round and the first test of the north star (`same.py`): a frozen show is the
  same picture every time; the followers listed by what they step by.
- 2026-12-17: the round's options; the maintainer's decision that the one clock is the show's, and that only the show's pause
  stops the world.
- 2026-12-17: IN PROGRESS.
- 2026-12-17: option A decided and built: the followers step by the show's time, three review rounds (the third clean).
- 2026-12-18: the test of a running show (`?lead=`, `same.py` with `LEAD`), first measured.
- 2026-12-18: seen while checking KLANG-00541: two runs of one build at one frozen second (`t=40`, seed 7, the demo
  host) differ in a few dozen pixels among the crowd's lights, by up to 6 of 255. Cause not looked for yet.
