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
  show: `Garden.FLOWERS`, `Garden.PETALS` and `Garden.BROOK` are one constant each.
- The maintainer on step 1 (2026-12-31, to Trees-Main-Dev, passed on by it): "The flower petals should "dance" in the wind in
  turbolences and little "tornados"", and "We have to also make the garden match the realism levels of the other scenes...
  now it sticks out as unfinished."

## The work

1. **The Garden** (`?vista=garden`, on the tour after the Desert): done, see `klangviz/ref/scenery.md`. It answers the Desert
   place by place: statue, temple, carved blocks, trees for pyramids, meadow for dunes, petals for sand.
2. **Real as the other lands, and the dance:** done. Trees, grass and meadow made by the Ruins' method instead of flat cuts and
   open flower faces; two tones and one accent; whirls after gfx-playground's `DANCE`. The statue and the temple stay flat.
3. **The land of both**, desert and garden in one, the sand turning into petals and the border moving with the music: later,
   not started.

What came over from gfx-playground: the two figures' outlines (`GardenCut`) and the dance of the petals. The rest is written
anew.

Lessons: with all of the land's blue green in the light, pinks turn grey and stones teal; the garden's things take that
light with half its colour (`gCool`). A flat motif works only where the land round it has form: flat trees and flowers round a
flat statue read as unfinished. Flecks laid out in metres lie in stripes when seen flat; by angle and the logarithm of the
distance they stand up.

## Acceptance

- The maintainer has seen it in the show and judged the meadow, the brook and the two figures.
- The frame rate on the Mac mini. On the development machine (`?bench`, 1600 x 900, 2026-12-31) it draws in 15.1 ms
  (median), the Desert in 15.4 in the same build.

## History

- 2026-12-31: created; step 1 built.
- 2026-12-31: step 2 built. Review round 1 and 2 each found one MAJOR in the grass (hashes of unrounded varyings; hairs from
  `fwidth` across the blades' places), both fixed. `Ruins.GRASS_FRAGMENT` has the second fault too, much fainter: open (fixed later that day).
- 2026-12-31: the maintainer: "Finish the garden reviews. It is a good visual start". Review round 3 clean; fixed with it: petals
  that shot across the picture where two whirls met (their turns are added now, not chained), blossoms smeared or cut at the
  brook. Left: a few heads (some 4 px wide) sliced at the water's edge, the strip wanders and the bank is asked without it.
- 2026-12-31: the maintainer: "The waving of the cloth in the wind of the big statues could be a bit stronger": her dress swings
  8 m (it was 5), the warrior's cape 9 (it was 5.5; at 11 it kinked). 15.7 ms a frame (median), 15.4 before, within the noise.
- 2026-12-31: the maintainer: "Ok please fix what needs to be fixed about the garden": the two faults left are fixed. The bank is asked
  where the wandering strip really runs, and a blossom may lean out over the water; the Ruins' grass covers its pixels as the
  Garden's does, no hairs. With it, eight powers of numbers that rounding could push below 0 are guarded (undefined in GLSL; found by
  Trees-Main-Dev; never seen here).
- 2026-12-31: the maintainer: the cape "is now fine", but "The hair and the dress of the woman is still too static." Only the drawing's
  few corners moved, in a wave longer than the dress is wide, so all of it rose and sank as a board. Her cut is made finer (`finer`, edges
  of 5 m at most) and shorter waves run outward along dress, hair and shawl, 12, 10 and 4 m at the ends (the last the mother's hair knot),
  about twice as fast as the cape's. Arms, feet, step and child stand still.
- 2026-12-31: the maintainer: "The hair is somehow too horizontal", then: "the wind blows the hair fully horizontally all the time... It
  never falls". The wind comes and goes now, some 13 s from gust to gust: at a lull her hair, the shawl and the hair knot sink in a bow
  from where they are held and hang, a gust lifts them; the dress slackens with it (`Garden.Streams`, `BENT_*`, `HANGS`).
- 2027-01-01: the maintainer: "the hair of the woman works the other way around. The hair should hang on top first and be waved at the
  ends first", and of the old cut bent down: "the hair still does not hang from the head". In the cut it streamed level. Now what hangs
  (her hair, the mother's shawl and the tail of her hair) is drawn in cuts of its own as it hangs in still air (`GardenCut`), and the
  wind turns it out of the upright, the more the lower (`Garden.Hangs`).
- 2027-01-02: the maintainer: "the trees need to swing in the wind for sure". They leaned by 2 in 100 of their height; now a gust bends
  them by up to some 15 and the boughs rock in it. The light comes from the right, outside the picture (KLANG-00582).
