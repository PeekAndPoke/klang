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

## Questions for the round

- Which parts may keep state, and how each comes back after a jump (replay a short stretch, reset to a rest state,
  or derive from time after all).
- A word for each kind in the code, so a reader and a review can tell them apart.
- Underlies topics 1, 2, 3, 6 and 7 (KLANG-00533, 00535, 00536, 00539, 00540): to be decided first.

## History

- 2026-12-16: created.
