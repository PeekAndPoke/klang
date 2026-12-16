# KLANG-00542: Live act: the two kinds of time, pure functions of time and followers

> **Status (2026-12-16): IDEA.** Topic 9 of the architecture round (KLANG-00534); nothing is decided.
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

## Questions for the round

- Which parts may keep state, and how each comes back after a jump (replay a short stretch, reset to a rest state,
  or derive from time after all).
- A word for each kind in the code, so a reader and a review can tell them apart.
- Underlies topics 1, 2, 3, 6 and 7 (KLANG-00533, 00535, 00536, 00539, 00540): to be decided first.

## History

- 2026-12-16: created; the maintainer's first take and a three-way split added the same day.
