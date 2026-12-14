# The scenery: the back wall, the lands, the fog

How what stands behind the band is decided and drawn. Code in `klangviz/src`; the rules are the maintainer's
(2026-12-11 to 2026-12-13, KLANG-00509). If code and this page disagree, the code is right: fix the page.

## Who decides

`SceneryManager` (`commonMain/.../stage/Scenery.kt`) is the one authority, frame by frame (`follow(chosen, shadows,
dt)`). Whatever wants a look that needs the scenery (the front lamp and the stroboscope, the time of day and its
ghosts, the tour, a key) asks it and gets only what the scenery standing offers (`SceneryOffers`: `screen`, `fence`,
`surroundings`). Its answer is a `SceneryFrame`: the land shown, the next one, how far the wall is open, the fog
(`veil`), `screen`, `fence`, `surroundings`.

Its rules (from its KDoc, which is the master copy):
- The band's shadows and the ghosts never show while a land is still seen. The fog comes in first; they show only
  as it hides the land (`HIDDEN_FROM` = 0.9 of the veil). Where a scenery offers no screen (space) they show only as
  the wall closes. They go at once, and take `SCREEN_RISE` (0.3 s) at the least to come in.
- A land changes only behind thick fog (`Vista.SWAP_AT`); during a change only what both lands offer is on.
- The fence and the surroundings go as the wall opens onto a scenery without them and come back as it closes,
  never in one frame (`Vista.VEIL_IN`, 2 s; the fog thins in `VEIL_OUT`, 8 s).

## What `screen` gates

Everything the band casts on the back: the lit windows, the ghosts, the band's shade, Sirene's eyes
(`band/dress/EyesInShadow.kt`, `ShadowEyes.kt`), and the lamps' real shadow maps on the opened wall (`Fence.kt`,
`uScreen`). A new look that falls on the back must ask `screen` too.

## How it is drawn

- `stage/Fence.kt`: the wire mesh, the posts and the back surface. Its material is patched in `onBeforeCompile`
  (cache key `fence-back-stains-sun-beyond`): the closed wall, and where it is open (`opened`) the land from
  `VISTA_GLSL` behind the fog. The lamps' shadows there are faded by wrapping three's `getShadow` in a macro (r186's
  six arguments; pinned by `jsTest/.../StageSpec.kt`).
- `stage/FarScene.kt` (KLANG-00516): the land itself, drawn once for each picture the stage is drawn into (the
  screen's, the mirror's), from the stage scene's `onBeforeRender`: a full-screen pass running `vLand` along the eye's
  ray into a half-float picture as large as that picture (light times cover, and the cover). The wall (`vistaSeen`)
  and the band read it at their pixel; only the abbey is still worked out on the wall. Not drawn where no land shows
  (the wall closed, the abbey, the wood hidden whole by fog). In the forest the pass draws only the ground.
- The floor (KLANG-00517): a land never lights the theatre. The scene's distance fog stays the theatre's dark
  whatever land is open, and the painted floor beyond the fence is the theatre's own (`vTheatreFloor`) as far as the
  theatre's floor reaches; only past that edge does it fade into the land's ground
  (`vFloorBeyond`). Where that floor ends goes with the land (`FLOOR_EDGE_GLSL`, the same law for the floor disc
  and the painting): the plateau's edge (wall, abbey), the cliff 20 m behind the fence (the sea), the dark
  surface behind the fence (the forest, the peaks falling into valleys, space with the sun's rays, whose floor fades
  in from there). The pond (`theatre/Water.kt`) is a circle
  round the stage, the stage's circle inside it, the two all but touching behind the drummer; it reaches the first
  row before the band, and beside the stage the first row bounds it.
- `stage/Wood.kt` (KLANG-00516, step 2): the forest's trees in the far scene, one card for each stem and conifer
  where the painting's rings stood them (`Wood.plan`), facing the stage's middle, its shader drawing that one tree
  (`vStem`, `vFirCard` in `VISTA_GLSL`); the eyes as cards among them at their own distance, placed from `uWoodEyes`.
  All in one draw, far to near, laid over each other in the picture (no depth; their clip depth cuts only what lies
  behind the eye); the shafts of light a ring segment drawn last. Pinned by `jsTest/.../WoodSpec.kt`.
- `stage/PlaceBand.kt`: the band of land round the audience, read from the far scene's picture so the two meet.
- `stage/_vista_painting.kt`: `VISTA_GLSL`, the lands as functions (`vista`, `vLand`, `vSky`), pure: no globals
  written. `stage/_around_painting.kt` paints the shapes round the audience.
- One program per land: `vLand()` and `vista()` pick the land by the `VISTA` define (its `VistaLook.kind`; 0 the
  closed wall, no land code at all), so each program holds only its land's code. `Fence.programFor` switches the
  wall's and the band's material when the land shown changes; `Fence.warm` compiles all of them ahead, one a frame,
  from `Stage.prepare`, in the scene's lamps and fog and, with a mirror, into a picture as the mirror draws.
- `stage/ShadowSilhouette.kt`: the band's shadow by the front lamp on the surface, made once a frame in the lamp's
  view before the surface draws (`Fence`'s `onBeforeRender`): crisp for the windows and the land's shade, softened
  (edge and aura) only while the ghosts show. The surface reads it with one look each.
- `stage/VistaLook.kt`: the lands (`VistaLook`), what each offers, the fog (`VistaVeil`), the timings (`Vista`).

## What it costs

The lands are worked out per pixel, every frame; that is what makes a Mac mini slow (KLANG-00515). Behind fog thick
enough to hide them (`uVeil >= HIDDEN_FROM`) both shaders skip the land altogether: a branch on uniforms, so the GPU
really skips it. Where the land shows, the plan is a material panorama baked once and lit live, plus geometry for
what moves or needs light or parallax (KLANG-00515's work list).
