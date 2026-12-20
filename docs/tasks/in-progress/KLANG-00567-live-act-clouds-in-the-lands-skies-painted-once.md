# KLANG-00567: Live act: clouds in the lands' skies, painted once

> **Status (2026-12-20): IN PROGRESS.** The maintainer, 2026-12-20: none of the nature scenes has a real sky; cheap to show, nothing worked out per frame.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-20: "none of the nature scenes has a real 'sky', like clouds or similar ... it needs to be
cheap to display while having the best optical effect", then: "No per frame operations if possible. If we use noise
per frame it has to be precomputed", and of the first stills of the sea: "Clouds are fine like this".

## Decide before implementing

## The work

- One picture of clouds, painted once as the stage is built (`SkyClouds`, `paintClouds`): how thick the billows
  are, how thick the wisps, and how much of the sun's light the billows catch (the sun always stands behind the
  drummer, so that is known before the show). It goes on where it began, to every side.
- `vSkyClouds` (`_sky_clouds.kt`): the clouds on a flat ceiling over the land, so they crowd toward the horizon;
  two reads of the picture for a pixel of open sky, drifting by the show's time. Read by the wall and by the band
  round the eye; the water mirrors the sky without them.
- The sea, the peaks, the forest and the abbey have the same clouds, the desert fewer and thinner; space and the
  shadow theatre none.

## Acceptance

The maintainer judges it in the show (the drift, the other lands). Not measured yet: the frame rate.

## History

- 2026-12-20: created.
- 2026-12-20: built for the sea, the peaks, the forest, the abbey and (fewer) the desert. Review: round 1 (opus high)
  found two MAJORs (the lit side of the clouds faced away from the sun, the picture being turned over on its way to
  the card; the forest's far conifers faded into a sky without clouds), both fixed; round 2 (opus xhigh) clean, its
  smaller points taken (no smaller copies of the picture, the test pins the step toward the sun). Open: whether a
  cloud should hide the night's moon (it is drawn over them), and whether the lattice hash wants a credit (its two
  multipliers are xxHash's primes; the lands' other hashes have none).
