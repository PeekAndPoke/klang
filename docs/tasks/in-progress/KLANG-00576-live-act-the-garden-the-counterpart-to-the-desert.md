# KLANG-00576: Live act: the Garden, the counterpart to the Desert

> **Status (2026-12-31): IN PROGRESS.** Built from gfx-playground's garden (GFX-00065), the counterpart to the Desert.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-12-30, with gfx-playground, GFX-00065): "In the desert the warrior destroys everything and leaves a
desert behind. The opposite is a blossoming garden where the heroine is a kind woman / mother statue." And on 2026-12-31:
"Could we build the garden scene, the opposite of the desert and warrior scene?"

## Decided

- The statue wears a long dress that blows in the wind, in the style of the desert's (the maintainer, GFX-00065).
- A mother with her child or a young woman: "Both at random choice". One of them all through a show, by its seed.
- The reduced style of the concepts is liked. Whether the meadow is too busy and whether the brook stays is judged in the
  show: `Garden.PLANTS`, `Garden.PETALS` and `Garden.BROOK` are one constant each.

## The work

1. **The Garden** (`?vista=garden`, on the tour after the Desert): done, see `klangviz/ref/scenery.md`. It answers the Desert
   place by place: statue, temple, carved blocks, trees for pyramids, meadow for dunes, petals for sand.
2. **The land of both**, desert and garden in one, the sand turning into petals and the border moving with the music: later,
   not started.

What came over from gfx-playground: the two figures' outlines (`GardenCut`) and the tree's numbers (`BlossomTree`); the
ground, the flowers and the petals are written anew after its ideas (drifts of blossom in the ground far off, single
flowers only near by).

Lessons: with all of the land's blue green in the light, pinks turn grey and stones teal; the garden's things take that
light with half its colour (`gCool`).

## Acceptance

- The maintainer has seen it in the show and judged the meadow, the brook and the two figures.
- The frame rate on the Mac mini. On the development machine (`?bench`, 1600 x 900, 2026-12-31) it draws in 15.1 ms
  (median), the Desert in 15.4 in the same build.

## History

- 2026-12-31: created; step 1 built.
