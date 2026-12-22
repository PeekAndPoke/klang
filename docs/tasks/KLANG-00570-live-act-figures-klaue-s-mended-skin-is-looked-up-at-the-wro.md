# KLANG-00570: Live act figures: Klaue's mended skin is looked up at the wrong points

> **Status (2026-12-22): NOT STARTED.** Found by a review; the show looks right as it is.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

`figure.mend_weights()` keeps the numbers of the points it took a limb's share from (`body["mended"]`), and
`figure.fit_limbs()` reads them later to even those points out again. Its comment says the numbers hold because new
points come last. They do not: `sockets.set_eyes()` deletes the head's faces round the eyes in between, and the numbers
after them shift.

A review measured it on 2026-12-22: 232 of Klaue's 236 kept points mean another place by the time they are read, up
to 1.3 m away. The evening meant for the foot of the neck lands on arms and legs. It was the same before that day's
change. No fault in the show is known to come from it.

## The work (a proposal)

Keep the mark on the points themselves (a mesh attribute, or a vertex group taken off at the end), not their numbers.
Then compare Klaue before and after with the arms forward and the head turned (`figures.py close=klaue`).

## Acceptance

- The points read are the points marked.
- Klaue looks the same or better in the show.

## History

- 2026-12-22: created, from the review of the heads' repair.
