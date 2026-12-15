# KLANG-00517: Live act: a bright strip at horizon height behind the fence when the stage goes fully dark

> **Status (2026-12-15): IN PROGRESS.** Fixed; the maintainer to look live. The fog keeps the theatre's dark in every land; the floor ends where the land has its edge and fades into the land from there.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-12-14), with a screenshot of the glow world: when the stage is fully dark, a thin bright bluish
band runs across the picture at horizon height, from the far edge of the stage floor up to about eye height; the
fence's lower mesh shows dark against it. Which land, song and moment it was is not known.

Two glow-world stills (front camera, the wall closed and the sea open) did not show it.

## Decide before implementing

The general rule behind it (the maintainer, 2026-12-14): "The vista should probably not 'override' any looks within
the theater itself." The land lies behind the theatre: it may show through the open wall and round the eye, but its
light never changes how the theatre's own parts look (the floor, the fence, the fog over the plateau, the stage), and
when the theatre goes dark, its darkness wins. Check every place the land's colours reach into the theatre (the
distance fog's `Fence.ground`, the plateau's mist, the wall's low mist) against this rule, not only the forest.


Find the cause first. Candidates, none confirmed:

- **A land shining through** (the maintainer's guess, and the best fit): the open land's sky is brightest at its
  horizon, and the land behind the fence may not be dimmed with the house light. Since KLANG-00516 step 1 the wall
  reads the land from the far scene (`FarScene`, `vistaSeen`); check whether the darkness reaches it there.
- The scene's distance fog (Stage.kt, near 9, far 22): its colour leans to `Fence.ground` while a land is open, scaled
  only by `glow`; `ground` comes from the mist and is not zero at night (MOONLIT).
- The haze along the floor (`GroundFog`), or the opened wall's low mist (lit by the lamps up to about 2 m).

## The work

1. Reproduce: ask the maintainer for the address with its switches, or the song and moment.
2. Name the element (switch each candidate off in turn) and dim it with the world's darkness.

## Acceptance

At the same moment the strip is gone, and the lands still look as they do now while the stage is lit.

## History

- 2026-12-14: created.
- 2026-12-14: the maintainer: it shows all round the stage, from other angles too, while the forest is open; likely the
  forest's painting, expected to go with KLANG-00516 step 2 (the trees as cards). Check the dark stills after it: the
  cards keep the painted colours (the far trees fade into the sky's horizon colour and the mist), so if those stay
  bright at night the strip stays too.
- 2026-12-14: still there with the forest's trees as cards (KLANG-00516 step 2): in the glow world's reverse shot
  (`?vista=forest&world=glow&cam=0,3,-6&at=0,8,85`) a bluish band lies on the floor between the stage's edge and
  the audience, all round. So not the trees: the floor round the stage, most likely the scene's distance fog taking
  the open land's ground colour (`Fence.ground`), scaled only by the house light.
- 2026-12-14: the maintainer: the strip shows only with the forest; with every other land it is there but darker. That
  points at the forest's branch in `Fence.vista`: the forest sets `ground` to the low sky plus the mist at full
  strength, the other lands to the mist times `GROUND` (0.22), so the forest's ground is some five times brighter.
  `Stage` fades the scene's distance fog (near 9 m, far 22 m) toward that ground while a land drawn all round is open
  (`rimmed`), and the fog lies on everything 9 to 22 m from the eye: the floor round the stage. Not yet tested with a
  still.
- 2026-12-14: confirmed with stills (the glow world's reverse, the forest's band gone with the fix). The maintainer
  chose: the fog keeps the theatre's dark in every land ("a land never overrides the theatre's looks"), and the floor
  needs "some kind of gradient for the floor into the woods then to not get a sharp edge". Done: `Stage` no longer
  fades the fog toward the land's ground (`Fence.ground` gone); the floor disc and the painting end at the same edge
  (`FLOOR_EDGE_GLSL`, `floorEdge`: the plateau for the wall and the abbey, the sea's cliff 20 m behind the fence, the
  surface behind the fence for the forest, the peaks and space), and the painted floor fades from the theatre's dark
  into the land's ground from there (`vFloorBeyond`). The mirror floor ends at the same edge. Reviewed in four rounds
  (the last clean).
- 2026-12-15: IN PROGRESS.
