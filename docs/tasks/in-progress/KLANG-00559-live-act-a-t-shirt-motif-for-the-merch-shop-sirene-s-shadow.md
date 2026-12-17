# KLANG-00559: Live act a t-shirt motif for the merch shop Sirene's shadow tall over the band

> **Status (2026-12-17): IN PROGRESS.** Six shirts are in the shop; the maintainer's word on them is out.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-17: "for the 'fake merch shop' would be nice to have a t-shirt motif of the shadow behind
the band, when Sirene has moved very much forward and therefore stands tall above the rest of the band."

The picture meant: the band's dark shadows on the back wall, cast by the front lamp, at the moment Sirene has walked
as far forward as she may (`WorldLight.shadowReach` holds her just behind the lamp, so she is as tall on the wall as
she can be without vanishing). Her shadow stands over the others'.

The maintainer, 2026-12-17, on the motif: "let us make two variants: Sirene without instrument at all; Sirene with
guitar ... looking straight at the camera in both cases .. with her red eyes (in the shadow)."

So: two motifs, both of giant Sirene's shadow over the band's, facing the viewer, her eyes red inside the dark shape.
One with empty hands, one with a guitar. (In the show she plays the trumpet and a shadow has no eyes: the motif is
drawn for the shirt, not taken as it falls on the wall.)

## Decide before implementing

- Where the merch shop lives and what else it shows: no ticket for it exists yet.
- The motif as a still taken from the show (a seed, a time, a camera at the back wall) or drawn again from the
  shadows' outlines as a flat print in one or two colours.

## The work

- Find the seed and the second where she stands foremost while the shadows are dark, and take the wall alone
  (the shots tool, a camera facing the back wall).
- Turn it into a motif for a shirt: outlines only, the band's name under it.

## Acceptance

- The maintainer has a motif to put on a shirt in the shop.

## History

- 2026-12-17: created.
- 2026-12-17: six shirts in the shop. The maintainer: "what is really projected onto the wall when Sirene moves
  forward on the stage... Not a composed image", then of the three dark stills "good", "The same in the ghost world
  would be nice for non-white shirts" and "The shirt colors could be the back wall colors". So: stills of the wall
  itself (`shadowsonly`, the front lamp on, her eyes in her shadow at a warmth of 0.2 so they stay red), Sirene some
  2.5 m before the lamp (z 7.9 to 8.1; in the ghosts, where the lamp creeps in, z 7.2 to 7.4), at the drummer's x so
  he stands between her lower legs: with empty hands (t 22), with a guitar (t 150), with her trumpet turned 1.2 rad
  away (t 200); each under the dark shadows and in the red ghosts. `klangviz/tools/shirts/wall_shirts.py` prints a
  still on a shirt of the wall's own colour (slate, red). What the show cannot do by itself and was done for the
  stills with switches that are NOT in the code: standing her at a place and a turn (her trumpet and guitar moved
  with her), taking her trumpet away, and giving her Skalpell's guitar standing (in Kokon she sits). If more such
  stills are wanted, these become real switches (`Switch.kt`), a ticket of their own.
- 2026-12-17: IN PROGRESS.
