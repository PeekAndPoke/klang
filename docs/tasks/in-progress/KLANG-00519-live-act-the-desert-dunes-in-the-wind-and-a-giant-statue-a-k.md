# KLANG-00519: Live act: the desert, dunes in the wind and a giant statue a kilometre away

> **Status (2026-12-15): IN PROGRESS.** Step 1 built (the rough land: dunes, the statue a kilometre off, its banner in the wind); the maintainer to look live. The wind and the sand veils after that.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-12-13, KLANG-00509): a land for later, the desert: wind from one side, dunes, far away a giant
statue with a cloth round its shoulders that waves in the wind, and something that shows the wind blowing sand about.
It is why the lands cannot be a panorama alone (KLANG-00515): "the desert and giant statue vista would need a statue
1km far away or so which should also be lit". The maintainer, 2026-12-15: bring all lands into one shape first, "then
we could f.e. see if we can really have the peaks and dessert with giant statue, where some things are really far
away behind the fence". Concept art: `klang-ai/notstrom/concept-art/_vistas-2026-12-13/desert.jpg`.

## Decide before implementing

- The statue is our own figure, not one from a film, a game or a real monument.
- How it reads at a kilometre is the question this ticket answers first: a rough land, stills from the cameras that
  move most (the crane, the stadium), then the maintainer decides what it becomes.

## The work

1. **A rough land** on KLANG-00516's shape (`VistaLook.Desert`, kind 6, on the tour): the sky and the sand in the pass;
   the dunes as ridges behind each other, paler the farther (cards, as the peaks'); the statue a solid mesh some
   1,000 m off behind the stage, lit by the sun live (the four light colours), in the haze; its cloth a strip moving
   in the wind. Stills.
2. **The wind** (asked again by the maintainer, 2026-12-16: "we still need to sand blowing in the wind"): one direction for all of it; sand blowing off the crests in thin veils, streaks racing low over the
   ground (thicker near, thinning with distance), now and then a gust lifting a brighter veil across the view.
3. Later, if the maintainer wants it: a few grains drifting through the theatre itself.
4. **The statue with a body** (the maintainer, 2026-12-16: "can we give the status a real "body" with legs and arms...
   one arm broken off?"): legs under the robe's hem, arms from the shoulders (one holding the staff), the other arm
   broken off at the elbow or the shoulder, its stump weathered; still an original figure, the cape kept.

## Acceptance

- The statue reads as huge and far: parallax right from the crane and the stadium, lit by the land's sun, its cloth
  the one slow movement at that distance.
- Its cost measured against the other lands (the Mac mini's 60 fps the bar).

## History

- 2026-12-17: step 4, the statue with a body: a figure of its own, made in Blender (`klangviz/figures/statue.py`,
  `statue.glb`), heavy, a plain head, a kilt, its right arm bent with the staff, an open ring on the staff's tip, the
  cape kept; the plinth at half its height. Not broken-armed: the maintainer asked for arms and legs. The sand
  blowing off the crests (step 2) is still open.
- 2026-12-15: created, from KLANG-00509's notes on the desert and the maintainer's go for the lands' shared shape.
- 2026-12-15: step 1 built on KLANG-00516's shape (`stage/Desert.kt`, kind 6, on the tour before space): six rings of
  dunes, an original robed figure with a staff on a plinth 1 km out, lit live with flat faces, a forked banner waving.
  In the stills it reads far and huge in the haze; a first cloth read as a blade, so it became a broad banner.
- 2026-12-15: IN PROGRESS.
- 2026-12-15: the maintainer on the stills: a cape (Umhang) instead of a flag; parts of temples and pyramids round
  it, at most a third to half its height; the dunes with the shapes sand forms. Built: the sand a mesh lifted into
  dunes on the card (crests across the wind, gentle windward slopes in the sun, steep slip faces in shade, level round
  the ruins), an avenue of obelisks, a broken colonnade, two pyramids farther off (all one mesh with the statue).
- 2026-12-15: the maintainer's pictures of a great dune field: the dunes rebuilt (great dunes some 1.4 km across,
  dunes of a fixed 220 m from two winds with sharp crests and slip faces in shade, fading far off), coloured in
  sediment bands; a stronger low sun on the sand. Review rounds 5 to 7: the sand drawn from above only (`farGround`),
  the dune phase and scale. Still pale from the stage in the haze.
