# The scenery: the back wall, the lands, the fog

How what stands behind the band is decided and drawn. Code in `klangviz/src`; the rules are the maintainer's
(2026-12-11 to 2026-12-13, KLANG-00509). If code and this page disagree, the code is right: fix the page.

## The eight lands and their names

One name each, used everywhere: when talking, in the docs, in the code, in the address (the maintainer, 2026-12-29: "we
need a common naming of the vistas, i always forget what we already have"). In the order the tour shows them:

| # | Name | `?vista=` | In the code (`VistaLook`) | What moves |
|---|---|---|---|---|
| 1 | **the Ocean** | `ocean` | `Ocean` | gulls wheeling and diving for fish, waves, surf, the lighthouse's beam, clouds |
| 2 | **the Peaks** | `peaks` | `Peaks` | snow blown off the summits, a small fire far down the valley with its smoke, glints on the river, clouds |
| 3 | **the Dead Woods** | `woods` | `Woods` | the trees in the wind, eyes that blink and change place, light and shadow in the drifting mist |
| 4 | **the Ruins** | `ruins` | `Ruins` | fireflies, the great tree in the wind, the grass, clouds |
| 5 | **the Desert** | `desert` | `Desert` | the statue's cloth in the wind, faint streaks of sand, clouds |
| 6 | **the Garden** | `garden` | `Garden` | her dress and hair in the wind, petals dancing in small whirls, grass and blossoms, the trees, the brook, clouds |
| 7 | **the Shadow Theatre** | `shadow` | `ShadowTheatre` | cold flames, the crowd's lights, the firs |
| 8 | **the Spaceship** | `ship` | `Spaceship` | a few vessels far off, very slow, now and then one leaves in a jump (`vJump`), shooting stars, drifting gas, the running lights, the other ship |

`?vista=wall` is the closed wall, `?vista=tour` shows each in turn. The old words (`sea`, `forest`, `abbey`, `twin`,
`space`) still open their land, and older notes and comments use them. The horizon round the audience has names of its
own (`Surrounding`: forest, ruins, stones), since two lands share one.

**Every land moves** (the maintainer, 2026-12-29: "every land behind the fence should have a few elements that
'move'"): one slow gesture that is seen at once, and one small thing found on a second look; no more, so the stage
stays the centre. All of it goes by the show's time.

## Who decides

`SceneryManager` (`commonMain/.../stage/Scenery.kt`) is the one authority, frame by frame (`follow(chosen, shadows,
dt)`). Whatever wants a look that needs the scenery (the front lamp, the time of day and its
ghosts, the tour, a key) asks it and gets only what the scenery standing offers (`SceneryOffers`: `screen`, `fence`,
`surroundings`). Its answer is a `SceneryFrame`: the land shown, the next one, how far the wall is open, the fog
(`veil`), `screen`, `fence`, `surroundings`.

Its rules (from its KDoc, which is the master copy):
- The band's shadows and the ghosts never show while a land is still seen. The fog comes in first; they show only
  as it hides the land (`HIDDEN_FROM` = 0.9 of the veil). Where a scenery offers no screen (space) they show only as
  the wall closes. They go at once, and take `SCREEN_RISE` (0.3 s) at the least to come in.
- A land changes only while the wall is closed (the maintainer, 2026-12-19, KLANG-00537: a change passes through
  the default world): asked for while another is open, it waits (`SceneryFrame.next`), the wall closes over the land
  shown (`Vista.OPENING`, 6 s), the land changes once it is shut, and the wall opens onto it (6 s more). The fog does
  not come in for a change; the tour asks for its next land once the fog stood thick (`Vista.SWAP_AT`) before a land
  that was seen. Two lands never stand at once: what is on is what the land shown offers, till the wall has shut.
- The fence and the surroundings go as the wall opens onto a scenery without them and come back as it closes,
  never in one frame (`Vista.VEIL_IN`, 2 s; the fog thins in `VEIL_OUT`, 8 s).

## What `screen` gates

Everything the band casts on the back: the ghosts, the band's shade, Sirene's eyes
(`band/dress/EyesInShadow.kt`, `ShadowEyes.kt`), and the lamps' real shadow maps on the opened wall (`Fence.kt`,
`uScreen`). A new look that falls on the back must ask `screen` too.

## How it is drawn

- `stage/Fence.kt`: the wire mesh, the posts and the back surface. Its material is patched in `onBeforeCompile`
  (cache key `fence-back-stains-sun-ghosts`): the closed wall, and where it is open (`opened`) the land from
  `VISTA_GLSL` behind the fog. The lamps' shadows there are faded by wrapping three's `getShadow` in a macro (r186's
  six arguments; pinned by `jsTest/.../StageSpec.kt`).
- `stage/FarScene.kt` (KLANG-00516): the land, drawn once for each picture the stage is drawn into (the screen's, the
  mirror's), from the stage scene's `onBeforeRender`, into a half-float picture as large as that picture (light times
  cover, and the cover), with a depth of its own (its camera the stage's lens, its depth 2 m to 50 km). The wall
  (`vistaSeen`) and the band round the eye read it at their pixel. Not drawn where no land shows (the wall closed).
- **Every land in one shape** (`stage/FarLand.kt`, KLANG-00516 step 4): the far scene's pass draws what has no
  outline of its own (`FarLand.pass`, which defines `vLand`: the ground, the water, the deck; one program per land), and each land's
  `FarLand` (one file each: `Ocean.kt`, `Peaks.kt`, `Woods.kt`, `Ruins.kt`, `Desert.kt`, `Garden.kt`, `ShadowTheatre.kt`, `Spaceship.kt`) adds its things, drawn after the
  pass: cards whose shader draws one outline, laid over each other far to near (`FarDraw.OVER`; most on rings round
  the stage, `FarRing`: the peaks' ridges and hills, the ruins' hills; the wood's trees and the ruins' great tree on cards
  of their own), and solid meshes with depth and live light (`FarDraw.SOLID`: the peaks' ground, the desert's sand and
  the sea's shore, all `farGround`, a `farDisc` lifted in their vertex shader; the sea's rocks, built as crags in
  `SeaRocks` (KLANG-00528), and its lighthouse, whose beam is light in the air (`FarDraw.ADD`); the desert's stone,
  two meshes by `farMerged` (the statue's ruins, the pyramids), and the statue's figure, a paper
  cut in two flat tones (`StatueCut`, traced by `tools/cut/trace.py`)). Space has no things: its pass
  draws it whole; the peaks, the desert and the garden are all things, their pass draws nothing (`SKY_ONLY_GLSL`).
  A new land: its sheet (`stage/LandSheet.kt`: everything others read about it), its line in `VistaLook`, and its file with its
  `FarLand` (its things, their shader code, its pass where it has one), a line in `FarScene.landOf`.
  `jsTest/.../VistaSourceSpec.kt` reads every program of every land as text: every function and constant used stands before its use, no function twice.
- The peaks (`stage/Peaks.kt`): rows of single triangular peaks (`vRidge`, one in each of `RIDGE_CELLS` cells round a
  ring), each lit as a body (`vPeakFace`): a pyramid with its summit, its foot's corners on the ring and a front corner
  set to one side, so the arete leans; the point's face gives the normal, tilted by flat planes in three sizes that fan
  out from the summit (`vHewn`, since 2026-12-29; soft noises before it looked like dripping wax). The light
  (`vPeakSun`) stands over the horizon toward the land's sun, nearer than the peaks, so each is lit on its side toward
  it. One motif: the giant on the left, clearer than its distance (`GIANT_CLEAR`), the ridges before it low
  (`GIANT_FREE`). The nearest hills are broken stone with a lit crest (`vRimFace`). The valley's sides reach in from
  either side ring by ring (`vValleyBend`, `vValley`); the river lies on a flat floor in `vPeaksGround`, falling
  `RIVER_FALL` m a kilometre, and carries the horizon's light toward the stage.
- The sea (`stage/Ocean.kt`, `_vista_ocean.kt`, `SeaRocks`): one motif, the crag with the lighthouse on the left; far right
  an arch before a long headland in the haze; boulders near the beach. The rocks are crags of a few great beds with flat
  faces (thin worn layers till 2026-12-29), lit as the peaks are (`vSeaLit`). Breakers run up to the beach in white
  lines (`BREAKERS`), far enough out that the stadium sees them over the beach.
- The ruins (`stage/Ruins.kt`, `_vista_ruins.kt`): what is left of a very old
  Roman theatre in a meadow, solid stone lit by the land (`vLandLit`): the columns of the old stage front with a beam
  on three of them (the motif), an aqueduct far off, fallen carved blocks near the fence, pines and one great tree on cards, the hills. The pointed window of the abbey
  that stood here before is gone (2026-12-29; it lives in git, KLANG-00529).
- The forest (`stage/Woods.kt`): before the ranks of cards three old dead trees and a fallen trunk, solid meshes grown by
  `DeadTree` (commonMain, its spec beside it); the great one stands in a clearing no stem of the ranks enters.
  A tree is a list of branches, each one skin, that begin inside their bearer and join it in a hollow (KLANG-00577).
  The light behind the stage stands in the air in beams, and the trees throw their shadows through it (`stage/LandAir.kt`,
  KLANG-00575).
- The spaceship (`_vista_spaceship.kt`): the frames are worn metal and belong to the stage; outside a planet of pale gold
  cloud with an indigo night side, lit by the white dwarf, another ship cut in a few dark planes, a small moon.
- The desert (`stage/Desert.kt`, KLANG-00519): the sand a `farGround` lifted by `vDune`: great dunes (`DUNE_GREAT`,
  low along the stage's line to the statue), dunes of a fixed size (`DUNE_SPACING`) from two winds, fading far off,
  level near the fence and round the ruins; coloured in sediment bands by height; one great dune near by with a long
  curved crest (`vNearDune`), and carved blocks half sunk right outside the fence (`carved`). The statue, its ruins and the
  pyramids are two `farMerged` meshes; the statue is flat, its cloth blows in a wind of its own (till 2026-12-29 a
  carved figure from a file; its files went on 2026-12-30).
- The garden (`stage/Garden.kt`, KLANG-00576), the desert's counterpart, built on the same places (`stage/TwinPlace.kt`: what
  the two lands share) so the two are known as a pair: a woman where the warrior stands, as tall; his broken temple whole; his sunk blocks level, with
  blossoms carved; blossoming trees where the pyramids are; a meadow for the dunes, petals for the sand. A mother with her child
  or a young woman, by the show's seed (`Garden.isMother`; `&seed=3` the mother, `&seed=1` the young woman). The figure
  (`GardenCut`, made in gfx-playground, GFX-00065) is a flat cut in two tones; the land round it has form, made as the
  Ruins' is: the trees cards with ragged crowns lit from one side (`TREE_FRAGMENT`), near by strips of grass with small
  blossoms (`GRASS_FRAGMENT`, how many: `FLOWERS`), farther off tufts and flecks in the ground, laid out by angle and the
  logarithm of the distance so that they stand up instead of lying in stripes. The petals dance (`DANCE_GLSL`): a few whirls
  at a time that rise, wander and die down, all from the show's time. `BROOK` turns the brook off.
- A land's sun (`LandSheet.sun`, 2027-01-02, KLANG-00582): where it stands, how far round and how high, at every hour; never in
  the middle. `Fence.vista` hands the way there to the shaders (`uLandSun`): `vSun()` for the sky, the haze, the clouds and the
  sea's path, `vSunPlace` for the lit sides (`vLandLit`, `vPeakSun`), `AirPlace.round` for the beams. The closed wall's glow
  behind the drummer (`uSunAt`) is another light and stays in the middle.
- A land's palette (`LandSheet.grade`, a `stage/LandGrade.kt`, 2026-12-29; the rules in `ref/style.md`): the hour's sky is one warm grey for
  all lands. `look.sheet.grade.of(sky)` makes the land's own of it (`LandSky`): the mist, the low and the high sky on
  the cool side, and the light along the horizon on the warm side (`uLandGlow`), as warm as the hour lets it be; a
  bright hour is held back (`calm`), and where the stage as made has no sky, the land has a dusk of its own (`dusk`).
  `Fence.vista` hands them to the shared uniforms. In the shaders `LAND_GLOW` is defined for the lands with a glow:
  `vSky` lays it low over the horizon (`vGlowAt`: all of it toward the sun, a fifth behind the audience), and `vHaze`
  gives far things its colour. The sea, the peaks, the forest, the ruins, the desert and the garden have one; the shadow theatre's
  is cold, a moon's (`vSky`); space and the closed wall take the hour as it is.
- The shadow theatre (`stage/ShadowTheatre.kt`, KLANG-00565): the theatre's other half behind the fence, the same half ring
  mirrored along the line through the stage's middle (`scale.z = -1`), so the two close the circle. It is the
  theatre's own stone (`StoneTheatre.stones`, `flamePoints`), its shaders made with the define `SHADOW_THEATRE`: no crowd, the
  colour graded cold (`drawn`), directions and the fires' places mirrored (`own`), cold flames whose size comes from
  the far picture's height. Its pass (`_vista_shadow_theatre.kt`) draws the theatre's dark floor and the two far hills. The theatre's shader
  uniforms are the land's, under the theatre's names (set in `ShadowTheatre`). Left out so far: the stumps on the rim, the
  baskets. Its crowd is the theatre's own in mirrored places (`Crowd.lightPoints`, `Crowd`'s shaders with `SHADOW_THEATRE`):
  cold lights that move slightly, less than the theatre's own: a slow sway and a small rise, whatever the music does
  (`Crowd.SHADOW_THEATRE_SWAY`, `SHADOW_THEATRE_RISE`, `SHADOW_THEATRE_PACE`). The crowd as an oscilloscope was tried twice and taken out
  (2026-12-20).
  Before its first row stands a low wall of old blocks with two bowls of cold fire (`Balustrade`), behind its rim two
  hills (`vShadowTheatreHill`).
  Round it: the horizon that
  stands round the audience once more, as dark flat shapes behind the rim (a card over the part of the circle
  `Around`'s horizon leaves open, reading `Around`'s pictures, handed over by `Around.shadow`), and a cold mist that
  thickens with the distance from the stage (`SHADOW_THEATRE_MIST_GLSL`: stone, flames, lights, shapes, the ground and the low
  air go into it). Its see-through things have an order: the shapes, then the lights (`renderOrder`).
- The lands' skies have clouds (KLANG-00567, `_sky_clouds.kt`): one picture painted once (`SkyClouds`: billows, wisps,
  the sun's light on them), laid on a flat ceiling over the land and drifting by the show's time (`vSkyClouds`, two
  reads a pixel above the horizon, the forest's far conifers too; `LandSheet.clouds` says how many each land has;
  space and the shadow theatre none; the
  water mirrors the sky without them).
- The forest's trees round the audience wave slightly in the wind (`Around.WIND_GLSL`: a lean that grows with the
  height, by the show's time; the ruins and the stones stand still); the shadow theatre's shapes wave by the same. The
  forest's trees beside the stage wave too, by less (`SIDE_WIND`): they stand nearer.
- The far pass's quad is drawn first (`renderOrder` -1000): three.js sorts solid things before it by distance
  otherwise, and the quad, which covers every pixel without depth, would wipe them.
- The light on the ground at the fence (`GroundLight`, `vGroundLit`, 2026-12-29): the one exception to the next point. A
  little of the land's light lies on the ground just before and behind the fence, so there is no black gap; it comes
  with the wall's opening and goes as the wall or the fog closes. The sea reaches farther in; space has none.
- The fence's wires are thinner before the land's bright middle (`Fence.THIN`, a trial of 2026-12-29; 0.0 turns it off).
- The floor (KLANG-00517): a land never lights the theatre, but for that. The scene's distance fog stays the theatre's dark
  whatever land is open, and the painted floor beyond the fence is the theatre's own (`vTheatreFloor`) as far as the
  theatre's floor reaches; only past that edge does it fade into the land's ground
  (`vFloorBeyond`). Where that floor ends goes with the land (`FLOOR_EDGE_GLSL`, the same law for the floor disc
  and the painting): the plateau's edge (the wall), the cliff 8 m behind the fence (the sea), the dark surface
  behind the fence (the forest, the peaks falling into valleys, the ruins' meadow, the desert's sand, space with the
  sun's rays, whose floor fades in from there). The pond (`theatre/Water.kt`) is a circle
  round the stage, the stage's circle inside it, the two all but touching behind the drummer; it reaches the first
  row before the band, and beside the stage the first row bounds it.
- `stage/Woods.kt` (KLANG-00516, step 2, the first `FarLand`): the forest's trees, one card for each stem and conifer
  where the painting's rings stood them (`Woods.plan`), facing the stage's middle, its shader drawing that one tree
  (`vStem`, `vFirCard` in the forest's piece, `_vista_woods.kt`); the eyes as cards among them at their own
  distance, placed from `uWoodEyes`. All in one draw, far to near, laid over each other in the picture (they write no
  depth, and are tested against what is solid). Pinned by `jsTest/.../WoodsSpec.kt`.
- `stage/LandAir.kt` (KLANG-00575): the light in the air, of the Dead Woods, the Desert, the Ruins and the Garden, each with its numbers and its
  pieces of code in its own file (`AIR`, an `AirPlace`; a new land: its own `AIR`, a `LandAir` with it as its `FarLand.air`, and its things read `airOver` from `LandAir.glsl(AIR)`;
  the Desert's and the Garden's box, light's way and shadow are one, in `TwinPlace.air`). Before each far picture (`FarLand.ahead`) the air behind
  the fence is worked out coarsely in 32 slices along the eye's rays, tiles of one picture; every tree and the ground read
  there the air before themselves (`airOver`, `airTo`), so see-through cards need no depth. The shadow is one picture of the
  wood from the light, drawn once; the light has a fixed height (`AirPlace.slope`), low, so the beams spread from a
  place in the picture. Its warmth comes from `uLandGlow`, a quarter of it in the mist's own colour, so the beams lie in the
  wood and not on it; the haze's own glow is down to a third in the wood (`vGlowAt`), or the middle turns one brown. The
  stems fade by a thinner mist of their own (`STEM_MIST`), since the air lies over them too: beams need dark trunks behind.
  The same in the Desert: a thin, wide dust, the statue's and the stones' own haze thinner; its shadows come from the
  statue and the stones, not from the sand. In the Ruins the mist lies low (some 3 m) and little stands above it, so the
  evening's sky and the aqueduct keep their colour; the columns, the seats and the tree throw shadows over the grass.
  The Garden has the Desert's light and box, with a thin mist in the hollows.
- `stage/PlaceBand.kt`: the band of land round the audience, read from the far scene's picture so the two meet; every
  land is drawn all round (`VistaLook.LANDS`, the ruins too since step 4). It holds the land's own sky (`vSkyClouds`) all
  round, over the night's, with the night's moon in it, pale: one sky behind the fence and round the stadium, so the
  surface behind the fence ends in no edge (KLANG-00562). It comes and goes with the wall's opening.
- **The fog stands behind the fence only**, never on the band: on the surface it thins out over the last 12 m to
  either end and from 24 m up to the top (`Fence.FOG_EDGE`), so it meets the land all round softly. The land is
  therefore worked out in thick fog too (the wood as well: its cost while the shadows show is the wood's own).
- `stage/_vista_painting.kt`: `VISTA_GLSL`, what every program that shows a land shares, the wall's and the band's too: the uniforms,
  the toolbox, the noise, `vistaOpen`, the floor's edge, the theatre's floor, the haze, `vSky`, the clouds, `vSun`. It names no land
  (KLANG-00546): what differs comes from the land's sheet as defines (`landDefines`, set by `Material.holdLand`: `LAND_GLOW`,
  `GLOW_HELD`, `SKY_DISC`, `SKY_COLD_MOON`, `CLOUD_FROM`, `CLOUD_COVER`). A land's own code (`_vista_<land>.kt` or its file) begins with
  the head and stands in its own programs only, so a mistake there breaks no other land. A function two lands use goes into the
  head; GLSL wants it before its use. `stage/_around_painting.kt`
  paints the shapes round the audience; `stage/_around_carvings.kt` cuts the standing stones' carvings (KLANG-00563:
  26 patterns, each stone its own draw; a picture of their own, gold in the grooves).
- One program per land for the far scene's pass, each a material of its own (`FarScene.passFragment`); a land's things are made with
  `farMaterial`. `Fence.programFor` tells the wall's and the band's material the sky of the land shown (lands alike in it share a
  program); `Fence.warm` makes the lands and compiles all of it ahead, one land a frame,
  from `Stage.prepare`, in the scene's lamps and fog and, with a mirror, into a picture as the mirror draws.
- `stage/ShadowSilhouette.kt`: the band's shadow by the front lamp on the surface, made once a frame in the lamp's
  view before the surface draws (`Fence`'s `onBeforeRender`): crisp for the land's shade, softened
  (edge and aura) only while the ghosts show. The surface reads it with one look each.
- `stage/LandSheet.kt`: a land's sheet, every fact about it that others read (what it offers, its surroundings, the aisles'
  lights, the floor's edge, palette, clouds, light on the ground, whether it is on the tour); shared code asks
  `VistaLook.sheet` and names no land for them.
- `stage/VistaLook.kt`: the lands (`VistaLook`), the fog (`VistaVeil`), the timings (`Vista`).

## What it costs

The lands are worked out per pixel, every frame; that is what makes a Mac mini slow (KLANG-00515). Behind fog thick
enough to hide them (`uVeil >= HIDDEN_FROM`) both shaders skip the land altogether: a branch on uniforms, so the GPU
really skips it. Where the land shows, the plan is a material panorama baked once and lit live, plus geometry for
what moves or needs light or parallax (KLANG-00515's work list).
