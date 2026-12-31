# KLANG-00537: Live act: the vista framework, what every land implements and may change

> **Status (2026-12-31): IN PROGRESS.** way A chosen by the maintainer (2026-12-31), steps 1 to 4 built (the sheet, the drawing, the shaders, what Desert and Garden share); next step 5, measured first
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "What is the 'framework' in which every 'vista' lives. So what does every vista need to
implement / is able to implement, and what will they not be able to do for now. How can a vista influence the theater
(f.e. torches vs. crystals)".

## What is there today

- `VistaLook` (`stage/VistaLook.kt`), an enum: per land its word in the address, its number in the shader, the
  surrounding round the audience (`Surrounding`: stones, forest, ruins, none) and what burns in the aisles
  (`lights`: fire, or blue crystals for space). A `when` over the enum, not a member of the land.
- Every land in one shape (`stage/FarLand.kt`, KLANG-00516; `klangviz/ref/scenery.md`, "How it is drawn"): the far
  scene's pass draws what has no outline (`vLand`, one program per land, in the shared painting shader), and each
  land's `FarLand` (`Sea.kt`, `Peaks.kt`, `Wood.kt`, `Abbey.kt`, `Desert.kt`) adds cards and solid meshes, listed in
  `FarScene`. Space has no things; its pass draws it whole. A new land touches four places: the enum, the shader, its
  file, the list.
- `SceneryManager` (`stage/Scenery.kt`) is the one authority frame by frame: which land shows, the fog, the wall's
  opening, and what the scenery offers (`SceneryOffers`: `screen`, `fence`, `surroundings`), which the lamps, the
  ghosts and the tour ask.
- A land's things are lit live by the show's light (the sun, the moon, the lamps) but cannot light the theatre or
  the band; they cannot move into the theatre; their sky is the show's.

## Fact sheet for the round (2026-12-19): a land as the code has it today

Read from the code on 2026-12-19 (commit `9c1cc8ff7`). Paths are below `klangviz/src/`: `cm` is
`commonMain/kotlin/liveact`, `js` is `jsMain/kotlin/liveact`. No design here, and no recommendation.

How the lists were made, so they can be checked for completeness:

- every use of `VistaLook` outside `cm/stage/VistaLook.kt`, imports and tests left out:
  `grep -rn "VistaLook\.\|VistaLook\b" --include=*.kt klangviz/src apps`;
- every read of a sheet member: `grep -rn "\.offers\b\|\.lights\b\|\.floorEdge\|goneInThickFog\|\.around\b\|\.kind\b"`
  and `SceneryOffers`, `.screen`, `.surroundings` over `jsMain` and `commonMain`;
- every use of a land's class or its helpers outside its own file:
  `grep -rnE "\b(Sea|Peaks|Wood|Abbey|Desert|SeaRocks|WoodEyes|VistaNoise)\.[A-Za-z]"`;
- every shader branch on a land: `grep -rn "VISTA ==\|uVista"` and every call of `vFloorBeyond(` and `vPastFloor(`;
- the land's words (`space`, `desert`, `abbey`, `peaks`, `forest`, `sea`, `wood`) in `lights/`, `theatre/`,
  `camera/`, `LiveAct.kt` and `Picture.kt`: no code hit but `Desert.STATUE_FILE` in `LiveAct.kt`;
- tests that name a land (`StageSpec`, `BenchSpec`, `LookGroupSpec`, `SceneryManagerSpec`, `LookVariantsSpec`,
  `VistaSpec`, `VistaSourceSpec`, `WoodSpec`) are not listed below.

### 1. Where a land is written

The sheet: `VistaLook` (`cm/stage/VistaLook.kt`), its constructor (`word`, `kind`, `around`) and four `when` getters.

| Entry    | `word`, `kind` | `around`  | `offers`         | `lights`       | `floorEdge` | `goneInThickFog` | `LANDS` |
|----------|----------------|-----------|------------------|----------------|-------------|------------------|---------|
| `Wall`   | wall, 0        | none      | `ALL`            | `Fire`         | 0           | false            | no      |
| `Sea`    | sea, 1         | `Stones`  | `ALL`            | `Fire`         | 1           | false            | 1st     |
| `Peaks`  | peaks, 2       | `Stones`  | `ALL`            | `Fire`         | 2           | false            | 2nd     |
| `Forest` | forest, 3      | `Forest`  | `ALL`            | `Fire`         | 2           | true             | 3rd     |
| `Abbey`  | abbey, 4       | `Ruins`   | `ALL`            | `Fire`         | 2           | false            | 4th     |
| `Space`  | space, 5       | none      | all three false  | `BlueCrystals` | 2           | false            | 6th     |
| `Desert` | desert, 6      | `Stones`  | `ALL`            | `Fire`         | 2           | false            | 5th     |
| `Tour`   | tour, -1       | none      | `ALL`            | `Fire`         | 0           | false            | no      |

Every `when` names every entry. `Space` is the only entry with an arm of its own in `offers` and `lights`; `Sea` in
`floorEdge`; `Forest` in `goneInThickFog`.

The pass and the things:

| Land   | Shader piece (`js/stage/`) | Pass function   | Class, file    | Things (meshes)                  | Programs |
|--------|----------------------------|-----------------|----------------|----------------------------------|----------|
| Sea    | `_vista_sea.kt`            | `vSeaLand`      | `Sea`, `Sea.kt`     | shore, rocks, tower, beam   | 4        |
| Peaks  | `_vista_peaks.kt`          | `vPeaksLand`    | `Peaks`, `Peaks.kt` | ground, ridges              | 2 (+1)   |
| Forest | `_vista_forest.kt`         | `vForestLand`   | `Wood`, `Wood.kt`   | cards, shafts               | 2        |
| Abbey  | `_vista_abbey.kt`          | `vAbbeyLand`    | `Abbey`, `Abbey.kt` | hills, ruin                 | 2        |
| Desert | `_vista_desert.kt`         | `vDesertLand`   | `Desert`, `Desert.kt` | sand, stone (2), figure, cape | 4 |
| Space  | `_vista_space.kt`          | `vSpaceLand`    | none           | none                             | 0        |

Notes to the table:

1. The shader pieces. `_vista_sea.kt`: `VISTA_SEA_GLSL` (`vWater`, `vSeaLand`) and `SHORE_GLSL` (`vShoreOut`,
   `vShore`), with `SURF_GLSL` (`vEllipseOut`, `vSeaSurf`) built from `SeaRocks.ALL`. `_vista_forest.kt`:
   `vFog`, `vWoodFar`, `vWoodGround`, `vBough`, `vStem`, `vFir`, `vFirCard`, `vForestLand`. `_vista_space.kt`:
   `vStarLayer`, `vPlanet`, `vMeteor`, `vSpaceLand`. `_vista_abbey.kt`: `vAbbeyMist`, `vAbbeyLand`.
   `_vista_peaks.kt` and `_vista_desert.kt` hold one function each that sets `cover = 0.0` and returns black: their
   land is all things.
2. All pieces go into one string, `VISTA_GLSL` (`_vista_painting.kt`): the head `VISTA_COMMON_GLSL`, then peaks, sea,
   forest, space, abbey, desert, then the switch `VISTA_SWITCH_GLSL` (`vLand`, one `#if VISTA == n` per land).
   Every program holds every land's source; the `VISTA` define picks the one called.
3. Programs: one `farMaterial` per material. Sea: shore, rocks, tower (`SOLID`), beam (`ADD`). Peaks: ground
   (`SOLID`), ridges (`OVER`), plus the bake material of its `Outlines`, made and freed in `prepare`. Wood: cards
   (`OVER`), shafts (`ADD`). Abbey: hills, ruin (both `OVER`). Desert: sand, stone (one material for the ruins and the
   pyramids), figure, cloth (all `SOLID`). Besides these, each land kind has three programs of the shared pass: the
   wall's surface (`Fence.backMaterial`), the band round the eye (`PlaceBand`) and the far quad (`FarScene`), each
   with `VISTA` set to the kind.
4. Where it is listed: `FarScene.lands` (`js/stage/FarScene.kt`), a `when` over `VistaLook.entries` that makes
   `Sea`, `Peaks`, `Wood`, `Abbey`, `Desert` and gives null for `Space`, `Wall`, `Tour`. `VistaLook.LANDS` lists the
   tour's order. `Fence.PROGRAMS` is every `kind >= 0`, sorted.

Every other place that names a land, by entry or by its word (the special cases):

- `Wall`
  1. `Stage.light` (`js/stage/Stage.kt`): passes `VistaLook.Wall` to `Fence.vista` while `behind.open` is 0.
  2. `SceneryManager.step` (`cm/stage/Scenery.kt`): `VistaLook.Wall.offers` while the wall is closed.
  3. `VistaOpening.follow`: `chosen != VistaLook.Wall` is "a land wanted"; `shown` starts as `Wall`.
  4. `SceneryFrame.CLOSED`: `shown = VistaLook.Wall`.
  5. `Fence.vista`: `shapes.show(VistaLook.Wall)` stands for "no shapes".
  6. `LookVariants.hazeHeld` and `vistaLine` (`cm/stage/LookVariants.kt`): `vista != VistaLook.Wall`.
  7. `VistaLook.of`: `Wall` for an unknown word. `_vista_painting.kt`: `vistaOpen` gives 0 where `uVista < 0.5`, and
     `vLand`'s `#else` draws nothing for kind 0.
- `Tour`
  1. `VistaOpening.follow`: `chosen == VistaLook.Tour` runs `tour()`.
  2. `SceneryManager.follow`: a settle that is not fresh keeps the tour's land (`chosen == VistaLook.Tour && kept in
     VistaLook.LANDS`).
  3. `LookVariants.NEW`: `vista = VistaLook.Tour`. `Bench.lands` (`cm/Bench.kt`) leaves `Tour` out.
  4. `Fence.vista`: `look.kind.coerceAtLeast(0)`; `Fence.PROGRAMS` drops kind -1.
- `Sea`
  1. `vSky` in the shared head (`_vista_painting.kt`): `#if VISTA == 1` adds the sun's disc and halo over the sea only.
  2. `SHORE_GLSL` (the sea's) is put into the shared head; `FLOOR_EDGE_GLSL` holds the sea's cliff law (`CLIFF_R`).
  3. `PlaceShapes.byLand` (`js/stage/PlaceShapes.kt`): a pair of basalt stacks at the fence's ends.
  4. `SeaRocks` (`cm/stage/SeaRocks.kt`) is read by `_vista_sea.kt` and `Sea.kt`; `Sea.LEVEL` by `_vista_sea.kt`.
- `Peaks`
  1. `PlaceShapes.byLand`: a pair of crags.
  2. `Peaks` puts `uOutline` and `uOutlineBaked` into the uniforms all lands share (`Peaks.kt`, `init`).
- `Forest`
  1. `Fence.vista`: `far.need(...)` reads `goneInThickFog`; only the forest is not drawn behind thick fog.
  2. `PlaceBand.FRAGMENT` (`js/stage/PlaceBand.kt`): `#if VISTA == 3` and `uVista > 2.5 && uVista < 3.5`. Behind
     thick fog the band draws mist without reading the far picture; otherwise it adds the wood's sky and the
     night's moon all round, `cover = 1.0`.
  3. `uWoodEyes` is declared in the shared head; `Fence.vista` works out `WoodEyes.at` for every pair every frame,
     whatever land is shown; the wall's material gets it too (`Fence.kt`, the back's `onBeforeCompile`).
  4. `vRound` in the shared head has one caller, `Wood.kt` (the shafts).
  5. The class is `Wood`, the entry `Forest`; `Surrounding.Forest` and `AroundLook.Forest` are other things.
- `Abbey`: no place outside its own files and the lists.
- `Desert`
  1. `LiveAct` (`js/LiveAct.kt`) fetches `Desert.STATUE_FILE` (`statue.glb`) and hands it to `Stage.standStatue`,
     which keeps it for a fence made later, then `Fence.standStatue`, then `FarScene.standStatue`
     (`lands.filterIsInstance<Desert>()`), then `Desert.stand`.
- `Space`
  1. `VistaLook.offers` and `VistaLook.lights`: its own arms.
  2. `FarScene.lands`: null; the pass draws it whole.
  3. Its nebula is baked by `Toolbox` (`js/stage/Toolbox.kt`, `uNebula`, `uNebulaShare`), a band a frame in
     `Stage.prepare` for every show, whatever land is chosen; `TOOLBOX_GLSL` is in the shared head.
  4. `VistaOpening.tour`: `calm && wished && !shown.offers.screen` asks for the next land; space is the land with no
     screen.

The edge of the floor is written twice. `VistaLook.floorEdge` drives the floor's discard (`Stage`, `MirrorFloor`).
Each land's shader passes its own literal to `vFloorBeyond` or `vPastFloor`: 1.0 in `Sea.kt` and `_vista_sea.kt`;
2.0 in `Peaks.kt`, `Desert.kt`, `_vista_abbey.kt`, `_vista_forest.kt`, `_vista_space.kt`.

### 2. What a land's class gives today

`FarLand` (`js/stage/FarLand.kt`, `internal interface`):

- `look: VistaLook`: the land it is.
- `things: List<Mesh>`: added to the far scene once (`FarScene` `init`).
- `show(shown: Boolean)`: default sets `visible` on every thing.
- `prepare(renderer: WebGLRenderer)`: default does nothing; "must do its work once only".
- `dispose()`: default does nothing; the things are freed with the far scene (`scene.disposeTree()`).

Helpers a land uses: `farMaterial(uniforms, look, vertex, fragment, draw)` (sets `VISTA` to `look.kind`),
`FarDraw` (`SOLID`, `OVER`, `ADD`), `farGround`, `farDisc`, `farRings`, `FAR_VERTEX`, `FAR_RING_VERTEX`, `farMerged`.

| Land   | `show`                          | `prepare`                                   | `dispose`              |
|--------|---------------------------------|---------------------------------------------|------------------------|
| Sea    | default                         | none                                        | none                   |
| Peaks  | default                         | bakes `Outlines` once, if half floats draw  | frees `Outlines`       |
| Wood   | default                         | none                                        | none                   |
| Abbey  | default                         | none                                        | none                   |
| Desert | own: figure, cloth after `stand`| none                                        | none                   |

What each needs handed in:

1. Every land: the one `Uniforms` object, made by `Fence` (`landUniforms`: `uSunGlow`, `uSunAt`, `uSunSize`,
   `uVista`, `uOpen`, `uVistaTime`, `uWoodEyes`, `uVistaMist`, `uSkyLow`, `uSkyHigh`, `uVistaLevel`, `uVeil`,
   `uNebula`, `uNebulaShare`), with `uBandShow` added by `PlaceBand` and `uLandPicture`, `uLandSize`, `uFromClip` by
   `FarScene`. A land writes into the same object (Peaks: `uOutline`, `uOutlineBaked`).
2. Peaks: the renderer, in `prepare`.
3. Desert: the statue's shape (`stand(shape: BufferGeometry)`), a member outside `FarLand`.
4. Wood: the eyes' places, written each frame by `Fence.vista` into `uWoodEyes`.
5. Space: nothing of its own; its nebula picture comes from `Toolbox`.

### 3. A land's life in a show

The steps, and who triggers each:

1. Made: at the stage's start. `Stage` `init` calls `buildBack`, which makes `Fence` where the stage look is `Mesh`
   (else at the first `Stage.look(Mesh)`). `Fence` makes `FarScene`, whose `init` makes all five classes, adds
   their things to its scene and calls `show(false)` on each. Not at first showing.
2. Desert's statue: when the fetch of `statue.glb` in `LiveAct` finishes, at any time; until then figure and cloth
   stay hidden.
3. Programs compiled: `Stage.prepare` (once a frame before the show, from `LiveAct`, until it gives true) runs
   `Toolbox.step`, then `Fence.warm`. `warm` takes one kind of `Fence.PROGRAMS` (0 to 6) a frame: `programFor(kind)`,
   then `compileAhead` compiles the wall's surface, the band and the far scene (`FarScene.compileAsync`), and with
   the first kind the `PlaceShapes` and the `ShadowSilhouette`; with a mirror, again into a picture. Then it sets the
   program back. `FarScene.compileAsync` calls `prepare` on every land each time.
4. Prepared: `FarLand.prepare` is called from `FarScene.compileAsync` (each warm step) and from `FarScene.before` each
   render for a land whose things are visible. Only Peaks does work, once.
5. Shown and hidden: each frame `Stage.light` calls `Fence.vista(look = behind.shown, ...)` while `behind.open > 0`,
   else `Fence.vista(look = VistaLook.Wall, open = 0.0, ...)`. `Fence.vista` calls `programFor(look.kind)`, which
   acts only when the kind changed: it sets `VISTA` on the wall's material and the band's, and calls
   `FarScene.program(kind)`, which shows the things of that land and hides all others.
6. Freed: `Stage.dispose` (from `LiveAct` when the stage goes) calls `Fence.dispose`, then `FarScene.dispose`:
   `scene.disposeTree()`, every land's `dispose`, the quad's material, the pictures. A far picture not drawn for
   `KEPT_FRAMES` (120) is let go by `FarScene.letGo`.

A change, as `SceneryManager.step` and `VistaOpening` decide it (`cm/stage/Scenery.kt`, `cm/stage/VistaLook.kt`):

1. The fog the wall goes by is last frame's: `before = if (fresh) 0.0 else maxOf(0.0, fog.thick)`.
2. A land chosen by hand while one is seen: `toward` swaps at once where `first || open <= 0.0 || veil >=
   Vista.SWAP_AT`, else sets `waiting`. While `next != null`, `wanted = 1.0` and the fog comes in (`Vista.VEIL_IN`,
   2 s, at the least).
3. The tour: a land counts as seen once `veil < Vista.SEEN_BELOW` (0.2); it moves on where `seen && veil >=
   Vista.SWAP_AT` (1.0). The fog comes for the light plan's shadows (`wanted = asked` where `offers.screen`). On a land
   with no screen (space), `calm && wished && !shown.offers.screen` sets `waiting = next`.
4. During a change `own = opening.shown.offers and next.offers`. The swap happens in the frame after the fog stands
   at 1.0, and `Fence.programFor` switches the programs in that frame.
5. `screen` rises toward `smooth(from = HIDDEN_FROM, to = 1.0, x = hidden)` with `hidden = 1.0 - open * (1.0 - if
   (own.screen) veil else 0.0)`, at most `dt / SCREEN_RISE` (0.3 s) a frame up, at once down.
6. The wall opens or closes in `Vista.OPENING` (6 s). The fog thins in `Vista.VEIL_OUT` (8 s).

What is drawn, by state of the wall (the stage look `Mesh`):

- Closed (`open` 0): `Fence.vista` gets `Wall`; kind 0; `far.need(false)`; the band hidden; no things. The
  ground fog's maps are drawn (`present` 1).
- Opening or closing (`0 < open < 1`): the land's kind; the far scene drawn (but the forest behind fog at 0.9 or
  more); the band at `open`; the shapes from `open > 0.5`; the ground fog's maps drawn (`present = 1 - open`).
- Open (`open` 1): the far scene drawn (same exception); the band; the ground fog's maps not drawn.

The gates, each pass on its own (all in `js/stage/` but `Lights.kt`):

| Pass                    | Where the gate is                      | Gate  |
|-------------------------|----------------------------------------|-------|
| Far scene (the land)    | `Fence.vista`, `FarScene.before`       | see 1 |
| Land on the wall        | `Fence` back `onBeforeCompile`         | see 2 |
| Band round the eye      | `Fence.vista`, `PlaceBand.show`        | see 3 |
| Shadows' silhouette     | `Fence.makeSilhouette`, `Fence.beyond` | see 4 |
| Ghosts' blur            | `ShadowSilhouette.draw`                | see 5 |
| Front lamp's map        | `Lights.shine`, `Stage.light`          | see 6 |
| Ground fog's maps       | `GroundFog.update`, `Stage.light`      | see 7 |
| Mirror floor            | `MirrorFloor.use`, `MirrorFloor.draw`  | see 8 |

1. `far.need(shown && open > 0.0 && look in VistaLook.LANDS && !(look.goneInThickFog && veil >=
   SceneryManager.HIDDEN_FROM))`; `FarScene.before` draws only `if (needed)`. It runs for every render of the stage
   scene (`scene.onBeforeRender`), the mirror's nested render too, so with the mirror on the land is drawn twice a
   frame.
2. GLSL: `if (uOpen > 0.0 && uVista > 0.5 && uVeil < 0.90)`. Not drawn behind fog at 0.9 or more, for every land.
3. `band.show(show = if (shown) open else 0.0, drawn = look in VistaLook.LANDS)`; `mesh.visible = share > 0.0`. The
   band reads the far picture at every veil but the forest's (see section 1, Forest, 2).
4. `Fence.beyond` sets `silhouetteFrom = front` where the front lamp has a depth map. `makeSilhouette` returns where
   `beyondShare.value <= 0.0 && !shades`, with `shades = vistaOpen.value > 0.0 && vistaKind.value > 0.5 &&
   vistaShade.value > 0.0`. In `Stage.light`: `vistaShade` is `FrontFade.level(front) * behind.screen`; `beyondShare`
   is `opening.follow(target = held, ...) * WorldLight.beyond(world) * glow * behind.screen`. Once a frame (the
   back's `onBeforeRender`, `silhouetteFrom` cleared after).
5. `ghosts = beyondShare.value > 0.0 && ghostShare.value > 0.0`; without it only the held picture is drawn.
6. `shadow.autoUpdate = shadowDrawn(intensity = light.intensity, made = shadow.map != null)`, and
   `keepFrontShadow(read = fence != null && ((parting > 0.0 && landOpen < 1.0) || beyond > 0.0 || shading))` with
   `shading = behind.open > 0.0 && behind.screen > 0.0 && FrontFade.level(front) > 0.0`.
7. `if (present > 0.0) maps?.draw(camera)`; `present = 1.0 - land.coerceIn(0.0, 1.0)` from `yieldTo(landOpen)`,
   `landOpen = if (fence != null) behind.open else 0.0`. None where the card cannot hold the maps or the fog is off.
8. `use(on)` with `on = variants.mirrors(reflectionQuality)`; `draw` returns where `eye[13] <= 0.01` or
   `!areaBox(camera)`. It renders the whole scene again, which runs gate 1 again.

Which passes are drawn in the same frames:

- The shadows' silhouette needs `behind.screen > 0`, so `hidden > 0.9`. With the wall open that is `veil > 0.9`.
  The far scene is drawn there for every land in `LANDS` but the forest (`goneInThickFog`). So on the sea, the
  peaks, the abbey and the desert, the far scene and the silhouette (and with the ghosts, their blur) are drawn in
  the same frames: at the end of a change's fog, through the swap, and for as long as the shadows or the ghosts
  stay on a land's fog. The wall's own land branch is off in those frames (gate 2); the far picture is still read by
  the band.
- From space on the tour: `screen` is 0 while the change waits (`own.screen` false). In the frame after the swap
  the new land's `screen` begins to rise behind the thick fog, and its far scene is drawn at once.
- While the wall opens or closes, the far scene and the ground fog's maps are both drawn. Near the closed end,
  where `hidden > 0.9`, the silhouette is drawn too: three passes in the same frames.
- With the forest shown, no frame draws both the far scene and the silhouette.
- No code owns the sum: each gate reads its own inputs.

### 4. What reads a land from outside

- `SceneryOffers` (`VistaLook.offers`):
  1. `SceneryManager.step`: `own` (shown, or shown `and` next), and `offers` for the frame (`Wall.offers` while
     closed); `own.screen` gates the fog for the shadows and `hidden`; `own.fence` and `own.surroundings` set where
     the fence and the surroundings fade to.
  2. `VistaOpening.tour`: `!shown.offers.screen` moves the tour on from space.
  3. `Stage.light`: `behind.offers.screen` gates the ghosts' creep (`coming`).
- `SceneryFrame` values, read by `Stage`: `screen` (into `Fence.world`, the shade, the cold world's share, the
  front lamp's map, `Stage.screen` and `Stage.ghosts`, which `LiveAct` hands to Sirene's eyes); `fence` (into
  `Fence.presence`); `surroundings` (into `Stage.surround`); `open` (`Fence.vista`, the floor's edge, the ground
  fog, the surroundings' yield); `veil` (`Fence.vista`).
- `VistaLook.lights`: `Stage.skyAndCrowd`, as `burning` for `Crowd.update`, only `if (variants.stage ==
  StageLook.Mesh && backdrop.frame.open > 0.0)`, else `TheatreLights.Fire`. `Crowd` eases it (`TheatreLightsFade`)
  and hands it to `StoneTheatre.lights`.
- `VistaLook.floorEdge`: `Stage.light` sets the `edge` uniform (`if (fence != null && behind.open > 0.0)`, else 0);
  the floor's `onBeforeCompile` and `MirrorFloor` discard past `vPastFloor(..., uFloorEdge)`.
- `VistaLook.goneInThickFog`: only `Fence.vista`, for `far.need`.
- `VistaLook.around`: `Stage.surround`: `behind.shown.around` while a land is open, and `(behind.next ?:
  behind.shown).around` where nothing round the audience is seen yet; fed to `AroundSwap`.
- `VistaLook.LANDS`: `VistaOpening.tour`, `SceneryManager.follow`, `Fence.vista` (band, `far.need`).
- `VistaLook.kind`: `farMaterial`, `FarScene.program`, `Fence.vista` (`uVista`, `programFor`), `Fence.PROGRAMS`.
- `VistaLook.word`: `VistaLook.of`, `Bench.lands`, `LookGroup` (the key b), `LookVariants.vistaLine`.

### 5. What differs from land to land that is not on the sheet

1. In the shared head: the sea's sun disc (`#if VISTA == 1` in `vSky`), the sea's `SHORE_GLSL`, the forest's
   `uWoodEyes` and `vRound`, space's `TOOLBOX_GLSL` (nebula).
2. In other passes' shaders: the band round the eye's forest branch (`PlaceBand`, kind 3 by number).
3. The floor's edge: on the sheet (`floorEdge`) and again as a literal in each land's shader.
4. Near shapes: `PlaceShapes.byLand` for the sea and the peaks only.
5. Work done for one land, for every land: the wood's eyes each frame (`Fence.vista`); space's nebula in
   `Stage.prepare` (`Toolbox`).
6. A member outside `FarLand`: `Desert.stand`, reached through `Stage`, `Fence`, `FarScene` by name.
7. A land that writes shared uniforms: Peaks (`uOutline`, `uOutlineBaked`).
8. A land with no class: space; the tour and the wall are entries with no land.
9. Name mismatch: the entry `Forest`, the class `Wood`.

### 6. UNVERIFIED

- What any pass costs, and so what the overlaps in section 3 cost: nothing was measured here (the `?bench` run
  exists, `cm/Bench.kt`; its results were not read).
- Whether three.js compiles hidden things in `compileAsync`. The land being warmed has its things shown, so they are
  in reach either way; the band and the wall are compiled by mesh.
- Whether three.js calls `scene.onBeforeRender` while `scene.visible` is false (before the band stands), so whether
  the far scene is drawn in those frames.
- When the things' geometry goes to the card (three.js does it at a mesh's first drawing, as usual; not read here).
- Whether three.js shares one program between materials of the same source and defines (the counts in section 1
  are materials).
- The shader bodies of the land files were read for their declarations, uniforms and calls, not line by line.

## Decided (the maintainer, 2026-12-19): the default world, and a land's presence

The maintainer: "For step 1 we need some general rule what happens between transition. Today the moon behind the
stadium is sometimes overdrawn by a fully opaque background during transition. I think we need a 'default' background
and sky box that is shown when everything else is faded out." And on the three questions put to them: "Yes move
through the default world. Keep the default ground behind fence for now. Overlay the skies color to avoid the edge at
the end of the fence".

1. A default world is always there: the stadium's night sky with its stars and moon, and the dark ground behind the
   fence as the closed wall shows it today. Nothing covers it but a land that is fully present.
2. Every land has one number, its presence, 0 to 1. All of the land follows it: its sky, its far things, its fog,
   the band round the eye, what burns at the aisles. At 0 nothing of it is drawn or paid for.
3. A change of land passes through the default world: the old land goes to 0, then the new one comes from 0. No pass
   is opaque on its own during a change. (Until now thick fog on the surface behind the fence hid the change.)
4. A land's sky colours are laid over the whole night sky while it is present, so the edge at the fence's end goes
   (KLANG-00562). A land that replaces the sky (the wood, space) fades with its presence too.

Proposed order, not yet confirmed: who owns a frame's passes first (the Mac mini's overlap), then one file per land,
then a land built when first needed.

## The plan checked against the code (2026-12-31)

Asked for by the maintainer: "revisit the plan and check it against the current impl. I threw a lot of ideas at you that might
change the plan". Read from the code at `2323d4eb8`. **Decided (the maintainer, 2026-12-31): "Yes please go with A"**, in the
steps below.

### What is settled since the fact sheet

- Who owns a change of land: two lands never stand at once, the change passes through the closed wall. So the question of one
  owner for a frame's passes is mostly gone. What can still be paid in one frame: a land behind thick fog together with the
  band's shadows or ghosts. Never measured on the Mac mini; until it is, nothing is built for it.
- How a land says something to the theatre: as values on its line of `VistaLook`, read by the stage (KLANG-00539).
- Every land lies all round, the edge of its sky is gone (KLANG-00562), the statue's file and `goneInThickFog` are gone.

### What the new lands and wishes showed

The Garden (`63efd25da`) is the test of today's shape. Beside its own files it touched nine shared ones in the main code
for facts of its own: `Switch`, `VistaLook`, `LandGrade`, `AirPlace`, `FarScene`, `_sky_clouds`, `_vista_painting`, and `Fence`
with `Stage` only to hand the seed down; and five specs. In December it was four places.

| What came | Where it lives now | What it asks of the framework |
|---|---|---|
| A palette for each land | `LandGrade`, a `when` of its own | on the land's sheet |
| Clouds | a map in `_sky_clouds.kt`, by kind | on the land's sheet |
| Light on the ground, none in space | `look != Spaceship` in `Fence.vista` | on the land's sheet |
| Light in the air, four lands | a list in `AirPlace`, each land makes its own `LandAir` | a part a land may have, given by the land |
| Every land moves | each in its own way; the wood's eyes are worked out by `Fence`, every frame, for every land | one call a frame for the land shown |
| Chance (mother or young woman) | the seed handed to the Garden alone | the seed for every land |
| The Shadow Theatre borrows the horizon round the audience | `Around.shadow`, through `Stage` and `Fence` | handed to the land when it is made |
| Shapes at the fence's ends | `PlaceShapes`, by land | given by the land |
| Special light of one land | `#if VISTA == 1, 3, 7` in the shared head | values of the land, or its own code |
| Counterparts (Garden and Desert), later the land of both | the Garden reads the Desert's places | what two lands share stands beside them; a land may be put together from parts |
| Prototypes (palace, abbey) | none possible: every land is on the tour | a land says whether it is on the tour |
| More lands to come | all eight made at the start | see step 5 |

Shaders (KLANG-00546): `vLand` is called by one program only, the far scene's pass; the wall and the band round the eye read the
picture and need the sky alone. Still every program carries every land's source. So a land's pass can go into its own programs
only, and a mistake in one land cannot break another.

### Three ways

- **A. Two halves for each land (recommended).** Its sheet, plain values in `commonMain` (name, tour, what it offers, the
  surroundings, the aisles' lights, the floor's edge, palette, clouds, light on the ground), and its drawing in `jsMain`, the
  `FarLand` grown a little: its pass, its things, and what it may have (air, shapes at the fence, work for each frame). The
  enum stays the list of lands, so the compiler still finds a forgotten one. Shared code names no land. A new land: its sheet,
  its line in the enum, its drawing, its line in `FarScene`.
- **B. No enum, lands registered.** Lands could come from anywhere, as a concert of its own might want (KLANG-00535). More moves,
  and the compiler no longer finds what is missing. Nothing needs it today; A does not stand in its way.
- **C. Only the stragglers moved.** Palette, clouds and ground light onto the sheet, the rest as it is. A day's cleaning, and
  the next kind of thing scatters again.

### Steps for A, nothing seen on stage changing

1. The sheet: palette, clouds, ground light and "on the tour" join what is there; the `when`s and maps go. **Built 2026-12-31**: `LandSheet` (`commonMain`), read as
   `VistaLook.sheet`; `VistaLook.TOUR` beside `LANDS`; `LandGrade.of(look)`, the clouds' map and the ground light's exception
   for space are gone. The lands' shader source is the same text as before.
2. The drawing: seed, uniforms and what is borrowed handed to every land alike; the air, the shapes at the fence, the wood's
   eyes given by the lands themselves. **Built 2026-12-31**, smaller than planned: the crags at the fence are four plain
   numbers, so they stand on the sheet; the seed reaches the one place where lands are made, any land can take it; the
   horizon round the audience goes to all lands' uniforms (it may be made after the fence, so it cannot be handed over
   when a land is made), under names that stand with `Around`; the wood fills its eyes before its picture (`ahead`), so no
   new call was needed. The air's places (`AirPlace.ALL`) go with the shaders, step 3.
3. The shaders: each land's source in its own programs only, the special light of sea, wood and shadow theatre with it; space gets
   a drawing of its own. This takes KLANG-00546 along. **Built 2026-12-31**: the shared head names no land; what differs in the
   sky (the sun's disc, the cold moon, how much glow the haze holds, the clouds) stands on the sheet and reaches the programs as
   defines; the lands' numbers for the shader (`VistaLook.kind`) are gone; each land's air stands in its own file.
4. What Desert and Garden share in a file of their own. **Built 2026-12-31**: `TwinPlace`: where the statue stands and how tall,
   the temple's measures, the two spots farther off, the blocks at the fence, the box and the way of the light in the air. What
   is broken, sunk, blown or in blossom stays with its land; neither land reads the other.
5. Measured first, built only if it pays: one set of air pictures for the four lands instead of four (some 34 MB of the card's
   memory, reckoned, not measured). A land made when it is next is off: the maintainer wants the lands prepared before the show
   (2026-12-31, KLANG-00580).

The check of each step: `klangviz/tools/shots/same.py`, and each land from the front and from the stadium, before against after.

### Said out loud: not for now

A land does not reach into the band, own the camera, play sound or change the song. It does not hear the music either: the land of
both will need that (its border moves with the music) and gets it when it is built, as one more value for each frame. The theatre's
customization (KLANG-00538) has its answer for lands already, the sheet; who else may ask waits for the concert's DSL.

## Questions for the round

- The contract: what a land must give (its pass, its things, its offers, its surrounding, its look in the theatre),
  and what it may give (its own sky colours, its sound, its weather, its light on the band, its own camera shots).
- One file per land with everything it is (a class or an object implementing the contract) instead of a land spread
  over an enum, a shader and a list.
- What a land cannot do for now (said out loud, so nobody tries): reach into the band, change the song, own the
  camera, cost more than its share of the frame on the Mac mini.
- Who decides what is drawn in a frame while one thing goes and another comes (the maintainer, 2026-12-17, from the
  Mac mini: "we need a better mechanism for switching vista and enabling the shadow wall... there seems to be
  overlapping work happening, when the shadows / ghosts are calculated while the vista is also still rendering... one
  thing the "SceneManager" or how ever we will call it needs to take care of"). Today each pass has a gate of its own:
  the land's pass draws while the wall is open onto it, the shadows' pass (`Fence.makeSilhouette`) draws while the
  cold world or the ghosts show or a land is shaded by the band's shadows; nothing owns the sum, so in a change both
  are paid in the same frames. UNVERIFIED: which frames overlap and what they cost; measure before deciding. The
  round decides one owner of a frame's budget: it knows every pass, what each costs, and staggers or thins a change
  (the outgoing one at half size, the incoming one compiled and warmed before it shows) so a switch never costs more
  than the dearest steady state.
- How it influences the theatre: topic 5 (KLANG-00538) and topic 6 (KLANG-00539).

## History

- 2026-12-16: created from the maintainer's question.
- 2026-12-17: the question of one owner for a frame's passes during a change (vista and shadow wall overlapping).
- 2026-12-19: fact sheet written.
- 2026-12-19: the default world and a land's presence decided by the maintainer.
- 2026-12-19: first step built: a change of land passes through the closed wall (`VistaOpening`,
  `SceneryManager`); behind the shut wall the fog stands at once where the land it opens onto has it. Open: the
  wood's whole sky in thick fog while the shadows show; the land's sky over the night sky (KLANG-00562).
- 2026-12-19: both built. Every land's sky stands all round over the night's, as the wood's did (`PlaceBand`), and
  the fog stands behind the fence only, thinning out to the surface's ends and top (the maintainer: "in the wood
  keep the fog only behind the fence, but need a way for a soft transition at the edges of the fence"). The fact
  sheet above is as of its date: `goneInThickFog` is gone since, the land is worked out in thick fog too.
- 2026-12-31: the plan checked against the code and the ideas since; three ways and the steps proposed, waiting for the maintainer.
- 2026-12-31: IN PROGRESS. way A chosen by the maintainer (2026-12-31), step 1 (the sheet) being built
- 2026-12-31: step 1 built and reviewed (one round, clean; its small findings taken in: what differs from land to land has no
  default, so a new land does not compile before it is decided; a land not on the tour that waits gives way to the tour's first).
  Eight lands from the front and the stadium, before against after: 14 of 16 pictures the same to the pixel, two differ in the
  audience's lights alone, less than two pictures of one build do.
- 2026-12-31: step 2 built and reviewed (one round, clean; its small findings taken in, a test that the wood's eyes reach its
  shader among them). 20 pictures before against after, the wood's open eyes among them: 19 the same to the pixel, one differs by
  three pixels at its edge, as two pictures of one build do there.
- 2026-12-31: step 3 built and reviewed (one round, clean; its small findings taken in: the source spec also finds a missing
  constant, a spec that the far scene takes each land's own pass, the lands with air found by themselves). KLANG-00546 went with it.
