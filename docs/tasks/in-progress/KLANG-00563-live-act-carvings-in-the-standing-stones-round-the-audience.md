# KLANG-00563: Live act: carvings in the standing stones round the audience, gold in their grooves

> **Status (2026-12-17): IN PROGRESS.** 

## Why this exists

## Decide before implementing

## The work

## Acceptance

## History

- 2026-12-17: created.

Part of the live act (KLANG-00447).

## What it is

The standing stones round the audience (`around=stones`, `Surrounding.Stones`) carry fine carvings, every stone a
draw of its own from one set of 26 patterns: megalith art, three scripts nobody reads, plain lines, and sound as the
makers may have seen it (rings on water, a string's harmonics, sand on a sounding plate). Gold lies in the grooves.

## The maintainer's words (2026-12-17)

- "For the 'stone henge' surroundings we need more deliberate and finer carvings in the stones."
- Of the layouts shown: "They are all good, except for the one with the band... i think this should be an old place,
  and it's makers have no idea of the band." So: no band signs, no modern notation.
- "Can you identify individual patterns, which we could re-combine on different pillars?", then "Very nice! We keep
  all of the pattern" and "I have no rules for combinations... Let us just try ...", then "seems to work well".
- Gold in the grooves or a plain relief: "Gold".
- Of the first gold stills: "The single carvings are about clumped together I think... Little bit of space between
  them and a little finer lines", and "Also bit more space to the edges of the stones, except for the vertical ones
  that are meant to be at the edges". So: `Carver.GAP`, `Carver.INSIDE`, a finer line, and gold only in the deep of
  a cut.

## How it is built

- `stage/_around_carvings.kt`: `Carver` cuts the patterns into a stone's face (`stone(...)`), by the stone's own dice.
- `stage/_around_painting.kt`: `paintStoneCarvings` paints them as a relief into a picture of their own, 8192 x 1024,
  one number a pixel (twice as fine each way as the horizon's picture; a cut line of some 6 cm is a pixel and a
  third wide).
- `stage/Around.kt`: the near row leans its surface by that relief (`uCut`), and a groove gives back the light on its
  stone in gold's colour, far stronger than the stone (`CARVINGS_GOLD`); it goes dark with the stones in the ghosts
  and the glow.

## Open

- Whether the stones keep their hewn facets under the carvings: asked, not answered; they stay.
- A lore for the place (the maintainer: "in general we would need a real lore for this"): not started.

## History

- 2026-12-17: built, gold added at the maintainer's word; stills close, middle, from behind the band, front, stadium.
- 2026-12-17: review round 3 (opus max) clean. Its two small points taken: the gold's gate starts at
  `AroundLight.TRACE`, the bound `AroundCourseSpec` holds a visit's surroundings under (mutation-checked both ways);
  the runes' staves and Mesoamerica's bar and dot numerals credited too. Open: the hewn facets, the place's lore.

