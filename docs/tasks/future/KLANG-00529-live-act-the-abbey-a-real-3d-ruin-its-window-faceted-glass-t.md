# KLANG-00529: Live act: the abbey a real 3D ruin, its window faceted glass the sun casts rays through

> **Status (2026-12-16): IDEA.** Next after the maintainer's deploy of KLANG-00528.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16, with two photos of church windows (a tall pointed window of four lancets under round
tracery, its panes cut in triangles of pale blue, lilac and white; a row of round arched windows in red, yellow and blue
lozenge work): "Please work on the abbey vista. Create a real 3D ruin of it. The window is nice and should be one of
the facetted windows (see attached image). The "sun" shines through and the facettes "cast rays"".

Today the abbey's ruin is a card (`stage/Abbey.kt`, `FarDraw.OVER`) on its hills.

## Decide before implementing

- The window: pointed, lancets under round tracery, panes cut in triangles in pale tints, as in the first photo; our
  own tracery, no copy of a known church.

## The work

1. The ruin as solid stone (`FarDraw.SOLID`, built of blocks as the sea's rocks are): the nave's walls broken off at
   different heights, piers and the start of the vaults, fallen blocks, grass on the tops; lit by the land's light.
2. The great window in the standing west front: the tracery as stone, the glass as faceted panes, each its own tint,
   glowing with the sun behind it.
3. The rays: light through each facet into the haze, a shaft per pane group (`FarDraw.ADD`, as the lighthouse's beam),
   coloured by its glass, moving a little as the haze drifts.
4. Stills, front and stadium, day and night; 60 fps on the Mac mini.

## Acceptance

- A ruin with depth from every camera, the window glowing and casting coloured rays; the maintainer's live look.

## History

- 2026-12-16: created from the maintainer's wish and photos.
- 2026-12-29: overtaken in part by KLANG-00572: the land is now a solid Roman theatre ruin, and the pointed window with its
  card is gone (it lives in git). Whether the faceted window comes back somewhere waits for the maintainer's word.
