# KLANG-00560: Live act Rune's mallets cross through each other when she hits

> **Status (2026-12-17): IN PROGRESS.**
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

## Done 2026-12-17, and what is left for after the restructure

Found by a sweep of "Der Schmetterling" in the demo host (throwaway code in `MarimbaPlayer`, not kept): every
thirtieth of a second, the least distance between the centre lines of the two hands' shafts; under 12 mm counts
(a shaft is 10 to 12 mm thick). 14 moments before, the nearest 2 mm.

Done:

- An inner mallet that does not play closes up toward its hand's outer one where the two hands' inner heads come
  nearer than 3.5 cm across the instrument or pass each other (`malletsYield`, `innerFree`, `MarimbaPlayer.keepApart`).
- For what closing cannot give, a hand between its blows waits on its own side of the other hand. A hand sets out
  for its next bar as soon as it has struck, and on the way it went through a hand still playing there.
- Two hands on one bar: the farther lane is for the hand that reaches further across (the left hand's on her right,
  the right hand's on her left). From the nearer lane the other hand's steeper shaft lay through its head.

7 moments are left, all grazing (6 to 11 mm): at 144.0, 158.1, 222.9, 234.4, 239.4, 253.9 and 255.9 s.

Open, for the band's restructure (KLANG-00536, the body's model):

1. **Both inner mallets play interleaved bars at almost the same time.** Neither may give way, and the shafts cross
   in plan. The plan lets a hand strike up to half a bar beyond the other hand's inner mallet (`slack`), and bars on
   the two rows lie nearer than that across the instrument. Tried: a quarter of a bar. It changed nothing in this
   song, so the cause is elsewhere and UNVERIFIED: probably that the plan compares a note only with the other hand's
   LAST blow, while that hand is already on its way to its next.
2. **The plan's picture of where a hand is does not match the player's.** The plan holds a hand "in the way" for
   0.6 s after its blow (`IN_THE_WAY`) and counts it back at her middle after 1.5 s (`STAYS`); the player moves it
   from its last blow to its next over 80% of the time between. Tried: 2.5 s in the way. No moment fewer.
   A plan that knows where both hands are at every moment (the body's model) would settle both points.
3. **Height is not used.** Two shafts may cross in plan when one is well above the other; the player strikes with
   both low. A stroke that lifts over the other hand's mallet is a movement of its own.
4. **No check for the future.** The sweep was scaffolding. A check that runs a song through the player and counts
   such moments needs the test rig to hold a figure (KLANG-00548's rig holds none yet).
6. **Two hands in their lanes on one bar wobble a little.** Giving way measures only across the instrument, so the
   two inner heads on one bar count as too near though their lanes keep them apart: a hand between its blows moves
   1.5 to 2.5 cm aside and back (review of 2026-12-17). Separation along the bars is no proof of clearance (a shaft
   runs along the bars); telling the two apart needs the shafts' real distance.
5. "Noch seltsamere Dinge" (the morse, both hands on one bar) was not swept: the demo host plays only the recorded
   "Der Schmetterling".

## Acceptance

- No frame of the two songs checked shows the mallets of the two hands passing through each other.

## History

- 2026-12-17: created.
- 2026-12-17: IN PROGRESS.
