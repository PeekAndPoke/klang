# KLANG-00528: Live act: the sea's rocks worn by the water, a lighthouse, the ocean open, bigger waves

> **Status (2026-12-16): IN PROGRESS.** Planned; building step 1.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16, with three photos (a lone red sandstone stack beside a cliff, a white chalk arch with a
needle beside it, dark layered cliffs falling sheer into a misty sea): "In the ocean scene we really need to work on the
rocks in the water. They need to look like washed away over thousands of years. Maybe a lighthouse with a rotating
light? The third image is just for illustration of the kind of stone. The ocean should be mostly openly visible. And
the waves can still be bigger i think."

Today the sea's stacks, skerries and two giant rocks are outline cards on rings (`stage/Sea.kt`, `FarDraw.OVER`): one
flat tone each, darker with distance, no light, no layers. The near ring of stacks (160 m, up to 34 m tall) stands
across most of the view. The lighthouse is a blinking point on the horizon.

## Decide before implementing

- The stone: dark, thin-layered rock as in the third photo (flagstone and shale, ledges, moss and grass on the tops),
  not red sandstone or white chalk; the first two photos give the shapes (a lone stack, an arch with a needle).
- The shapes are our own arrangement, built from layers: no copy of a known place.

## The work

1. **Rock as bodies.** The stacks, the arch and the headlands become solid meshes lit by the land's light
   (`FarDraw.SOLID`, as the desert's stone and the peaks): each built from horizontal layers, every layer its own
   ragged outline, some jutting out, some cut back (the softer ones), a notch the waves cut at the waterline, the top
   slanted and broken. Their shader adds the thin strata, the wet dark band at the foot, grass where a face looks up.
2. **Fewer, placed rocks; the ocean open.** Straight behind the stage open water to the horizon; a few stacks and an
   arch to the sides and far out, low skerries far off. The two smooth humps become headlands of sheer layered cliff
   with grassy tops, one behind another into the mist (the third photo).
3. **The lighthouse.** A white tower on the left headland's point, its lantern turning: a beam sweeping through the
   haze and a flash when it faces the stage.
4. **Bigger waves.** A larger swell, broader foam on the crests, surf breaking white round the rocks' feet.
5. **A shore behind the fence** (the maintainer, 2026-12-16: "the ocean scene needs a little shore behind the
   fence... now the water is a little too close to the stage"): from the plateau's edge grass running down, a bank of
   rock, a pebble beach going under, the waterline wandering, surf on it; the theatre's floor fades into it. It
   replaces the cliff edge (the rim card).
6. **Birds** (the maintainer, 2026-12-16: "We need a few birds flying over the ocean... or goose in a v-shape flying
   in one direction, or seagulls diving into the water"): now and then a V of geese crossing the sky, gulls wheeling
   over the rocks and now and then one diving into the sea with a splash.
   Built 2026-12-29 (`SeaGulls`, `Ocean.gulls`): gulls round the crag, four that fish, with a splash. No geese.
7. Stills of each step (front and stadium, day and night); the Mac mini stays at 60 fps (a few thousand triangles).

## Acceptance

- The rocks read as stone worn by the sea for ages: layers, overhangs, notches, lit faces.
- Most of the ocean is open to the eye from the total and from the stadium.
- A lighthouse turns its light; the waves are bigger, with surf on the rocks.
- A shore lies between the fence and the water; birds fly over the sea.
- The maintainer's live look.

## History

- 2026-12-16: created from the maintainer's wish and photos; the plan.
