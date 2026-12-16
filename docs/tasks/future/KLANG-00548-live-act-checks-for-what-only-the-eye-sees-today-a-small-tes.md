# KLANG-00548: Live act: checks for what only the eye sees today, a small test rig

> **Status (2026-12-16): IDEA.** Topic 15 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- Many poses and looks depend on sign conventions and rig details no spec can see: the hollow back's bend went the
  wrong way on 2026-12-16 and only a burst showed it (KLANG-00533 names it). There is no small rig to test against;
  the members' bodies need their glb loaded.
- jsTests that touch three.js need the `withThree` TestBed pattern.

## Questions for the round

- A small rig built in a test from a hand-made bone chain (hips, belly, chest, neck, head, arms, legs), with the same
  axes as the members' rigs, and a few checks on it: which way a turn bends, where a hand ends up, that a head stays
  over the feet.
- Which mistakes it should catch first (the signs, the reach, the head's speed back from a look).

## History

- 2026-12-16: created.
