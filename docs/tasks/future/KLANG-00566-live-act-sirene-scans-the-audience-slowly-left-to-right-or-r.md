# KLANG-00566: Live act: Sirene scans the audience slowly, left to right or right to left

> **Status (2026-12-20): IDEA.** Recorded from the maintainer's requests of 2026-12-20; build after the shadow theatre batch.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-20: "Sirene needs a new skill: where she slowly scans through the audience, left to right or
right to left".

## Decide before implementing

These are proposals; whoever builds it may overrule them.

- A new timed skill beside `CrowdGaze` (`band/skills`), on Sirene's sheet: at its moments the head goes in one slow,
  even pass over the crowd, from the far left to the far right or back, the roll deciding which way (the show's seed,
  so every screen shows the same).
- Its rank: below the eye contact, the camera stare and the band glance, so those still take the head from it.
- The way back is slow, as her other looks' (never faster than it came).
- How long a pass takes (seven to nine seconds proposed) and how often it comes are the maintainer's to tune.

## The work

- The skill and where the look lies at a moment, a function of the time and the roll alone (as `CrowdGaze.spotAt`).
- `lookAt` (`band/skills/Look.kt`) answers it; the skill needs to know how far through its use it is, which
  `ChanceInSlots` does not say yet.
- A spec for the pass (even, one way, the same answer for the same moment) and for its rank.

## Acceptance

- In the show Sirene now and then scans the audience once, slowly, in one direction; nothing ticks at its start or end.

## History

- 2026-12-20: created.
