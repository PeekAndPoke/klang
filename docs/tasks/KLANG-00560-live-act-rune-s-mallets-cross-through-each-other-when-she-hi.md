# KLANG-00560: Live act Rune's mallets cross through each other when she hits

> **Status (2026-12-17): NOT STARTED.** 
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-17: "New issue with Rune... her mallets cross through each other (left and right hand)
when she hits. We need to try to avoid this." To be done after the picture's savings (KLANG-00551) and the merch
motifs (KLANG-00559).

Earlier the same day the mallets got lanes of their own, so two hands on the same bar do not land on one spot
(commit b90a6c4d8). This is the next case: the shafts or heads of the two hands pass through each other on the way
to their bars or on the strike.

## Decide before implementing

## The work

- UNVERIFIED until the code is read: where it happens (hands crossing over to reach bars on the other hand's side, or
  the shafts meeting above neighbouring bars while both strike).
- Find it in a still or a short run of "Noch seltsamere Dinge" (the morse, both hands) and of another song.
- A hand keeps to its side of the other (the planner gives the lower bar to the left hand), or the shafts are held
  apart by a least distance at the strike.

## Acceptance

- No frame of the two songs checked shows the mallets of the two hands passing through each other.

## History

- 2026-12-17: created.
