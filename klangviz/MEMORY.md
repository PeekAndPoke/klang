# The live act: Memory

What is true in the live act (the 3D concert in `klangviz/src/*/kotlin/liveact/`, hosted by `apps/notstrom`) now: the
state, the decisions and rules in force, the traps and the open threads, each said once with a pointer to its home.
Short by design. When a change moves something here, update its section in place, add ONE line to History (date, a few
words, the ticket), and keep the narrative in the ticket. The dated record is `ref/memory-history.md`.

The live act is to move to a repository of its own (the maintainer, 2026-12-13). Everything it needs to know lives
here, in `klangviz/ref/` and in `klangviz/tools/`, so it can move in one piece. The rest of `klangviz` (the older
visualisers) is not covered here.

**Read next:** `ref/code-map.md` (where everything is, how a frame flows, the switches), `ref/shots.md` (how to look at
a change: stills, cameras, the render rules), `ref/scenery.md` (the stage's back wall, the lands, the fog and what
gates the band's shadows), `ref/style.md` (how it is meant to look: the rings, the levels, colour and light; a draft).

## Current state

- **The show**: the band Notstrom (Sirene, Rune, Skalpell, Klaue, Beben, Wucht) plays the programme of
  `apps/notstrom/.../_show_helpers.kt`: Der Schmetterling, Kokon, Noch seltsamere Dinge. Each song has a `Score`
  (band, places, camera). Epic KLANG-00447; structure KLANG-00456.
- **The camera** (KLANG-00489): rounds of 48 bars, five looks each; the kind of round is drawn from the four that
  waited longest, the angles from the five that waited longest. The memory (`CameraMemory`: kinds as rounds ago,
  angles as draws ago) carries over from song to song (`View.retake`). A crafted song (Kokon's `CameraFilm`) shows
  what it asks for, and its shots count into the memory like any other's. The last take-off for the mixing desk
  carries over too (`CameraMemory.flew`): no flight within a round after it. Code: `camera/LookPlan.kt`.
- **The band's hands** (KLANG-00485, 00487, 00518): the fretting hand rocks on a held note with vibrato or tremolo
  (`FretWiggle`; the band reads the voice's slots into `Wobble`, read only); a marimba player with four mallets uses
  all four (`MarimbaPlan`, the bars laid out by `MarimbaLayout`, shared with the three.js marimba). Every strung
  instrument has a fretboard (frets by `Neck.fretAt`, the board's wood and inlays per design, `Fretboard`); Sirene
  plays E-Guitar B, Rune E-Guitar D (the same body, other details).
- **The body follows the part** (KLANG-00579): `Playing` (`band/figure`) reads from a part's notes how busily a player plays
  (`lively`, notes a second) and where a denser passage begins (`starts`; `accent` up before it and down on its first
  note, `fresh` for the nods after). `Mover.nod` takes both; each player adds the accent to trunk, head and knees. With a lot
  to play the string players hunch (`Bearing.hunch`, Sirene's 0.3) and look at the fretting hand (`FretGlance`).
  Nods are continuous: none is left out, and between a headbanger's fits he nods on (`MoverSpec`). Above 100 beats a minute
  the nods on the bar's second and fourth are half as deep: quick full nods make the figures look small (`Mover.QUICK`).
- **The packages and which way they point** (KLANG-00549): the world (`WorldLook`, `GhostLight`, its time, course
  and visits) lives in `lights`; `SceneryQueue` beside `SceneryManager` in `stage`; `TheatreLights` in `theatre`.
  The parts stand in layers, each reading only what stands before it (KLANG-00541; `LayersSpec` holds the list): the
  root's helpers (`Three.kt`, `LiveActMath.kt`, `Follower.kt`, `Lead.kt`, `Oversampling.kt`, `ShowStep.kt`,
  `FrameCost.kt`, `Switch.kt`); `song`, `sound`, `triggers`, `files`; `Show.kt`; `measures` (what several must agree
  on: `StageEdge`, where the camera stands, how long a look lasts, how far it sees, the fence's draw order);
  `lights`; `theatre`; `band` with `hands`, `walk`; `stage`; `camera`; `Score.kt`; `meet`, `scores`; the hub
  (`LiveAct.kt`, `Picture.kt`, `ShowClock.kt`, `AudioFileTransport.kt`, `SongChanges.kt`, `Bench.kt`, `Trials.kt`,
  `PicturePreset.kt`). The root's files stay in the root and are placed by name; a new one must be placed. The
  qualities' readers from the address (`FogQuality.of` and its two kin) stand in `PicturePreset.kt`, since they
  fall back to the preset; the stage is handed `noSky`, `drift` and `lightTrials`, not all of `Trials`.
  `Notstrom.kt` stays one class (every concern reads its private state); its free helpers sit in
  `_notstrom_poses.kt` and `_notstrom_changeover.kt`.
- **The address's switches** (KLANG-00547): read once, at the edge, into plain values; no part of the show is
  handed `Switches`. The page reads the seed and the frozen time (`Show(frozen = ...)`) and hands the bag to
  `LiveAct(switches = ...)`, which reads the look, the qualities, the opening and the tools for trials (`Trials`, with
  `CameraTrials`, `LightTrials`, `BandTrials`) and hands each part its own. A new switch: its entry in `Switch`, its
  field in a value, its read in `LiveAct` (`ref/code-map.md`, section 1).
- **The scenery** (KLANG-00509): `SceneryManager` (`stage/Scenery.kt`) owns one `screen` value that gates everything
  the band casts on the back wall (the ghosts, the band's shade, Sirene's eyes, the lamps' real shadows):
  they show only where the fog or the closing wall hides the land. The fog is `VistaVeil` (`stage/VistaLook.kt`). A
  land changes only while the wall is closed (KLANG-00537). `ref/scenery.md`.
- **The lands** (the vistas: the Ocean, the Peaks, the Dead Woods, the Ruins, the Desert, the Garden, the Shadow Theatre, the
  Spaceship; names in `ref/scenery.md`) are drawn once for each picture the stage is drawn into, by the far scene (`stage/FarScene.kt`, KLANG-00516), with a depth of its own (2 m to 50 km); the opened
  back wall (`stage/Fence.kt`) and the band round the audience (`stage/PlaceBand.kt`) read it. Every land in one shape
  (step 4, `stage/FarLand.kt`): the pass draws what has no outline (ground, water, deck: `FarLand.pass`; the shared head
  `VISTA_GLSL` in `stage/_vista_painting.kt` names no land, a land's own code stands in its own programs only, KLANG-00546), each land's
  `FarLand` (one file each: `Ocean`, `Peaks`, `Woods`, `Ruins`, `Desert`, `Garden`, `ShadowTheatre`, `Spaceship`) adds its things: outline cards laid far to near (`FarDraw.OVER`, mostly on `FarRing`s round the stage) and
  solid meshes with depth and live light (`FarDraw.SOLID`: the peaks' ground, the desert's sand and statue, the sea's
  shore and its crags, `SeaRocks`, KLANG-00528). The peaks
  are triangles lit as bodies by the light over the horizon, in flat planes (`vPeakFace`, `vHewn`), the river on a flat valley floor; the
  desert's dunes a lifted mesh in sediment bands (`ref/scenery.md`). One program per land, what differs in the sky as
  defines from its sheet (`holdLand`), all compiled ahead (`Fence.warm`, KLANG-00515). They are the dearest thing on the screen. A new
  land: its sheet (`LandSheet`), its line in `VistaLook`, its file with its `FarLand`, `FarScene`'s list.
- **What burns at the aisles** (KLANG-00526): the land says it (`LandSheet.lights`, `TheatreLights`): fire, or on the
  space ship blue crystals, whose light the stone, the walls and the water take on (`LIGHTS_GLSL`); the pond there is
  black glass over the ship's depth. The fires stand before the fence, where no fog hides a change, so it is eased
  over 2 s of the show's time (`TheatreLightsFade`); the wall closed has fire.
- **The floor and the fog** (KLANG-00517): a land never lights the theatre. The fog stays the theatre's dark; the floor
  (plain and mirror) ends where the land has its edge (`FLOOR_EDGE_GLSL`, `floorEdge`) and the painting fades from
  the theatre's dark into the land's ground from there (`vFloorBeyond`).
- **Speed**: on the Mac mini every land runs 60 fps since the per-land programs; the forest ran 9 fps with its 22
  painted rings (some 1,900 sin hashes in one program) and is not measured yet as cards. The pixel ratio steps down
  when frames are slow and back up after 20 s of room, at a camera cut, with a back-off (`Sharpness`, `CameraCut`;
  KLANG-00494). The band's shade and ghosts read a silhouette
  made once a frame (`stage/ShadowSilhouette.kt`). The show's drawer shows "fps, cpu"; the card's own clock only
  with `?dev`, and on the Mac it tells nonsense (275 ms for a frame of 110).

## Decisions in force

- **The north star: the same code and the same seed give everyone the same show** (the maintainer, 2026-12-16: "Image
  we were to broadcast a 'tv-show'. Then each user would download the code into their browser and we would send the
  seed. Then everyone should see the same show. Except for the little things that might differ, due to the different
  frame rates, resolution etc. But this needs to be the northstar!"). What happens depends on the seed, the song and
  the show's time alone; only the picture (resolution, quality, smoothness) may differ. State is allowed where it is
  deterministic in those and can settle at a time (a late viewer sees the same); nothing that happens may depend on
  the frame count, the wall clock or unseeded chance (KLANG-00542).
- **One clock, the show's** (the maintainer, 2026-12-17: "I would not make the show depend on song/music time, rather
  on the shows time. Then a pause makes sense to stop transitions, like a real pause on a video tape."). Every part
  that keeps state and eases (a `Follower`) steps by the show's time (`ShowSteps` makes each frame's `ShowStep` in
  `LiveAct.frame`), so a pause stops it; the first frame and a jump in time settle it where that moment's targets put
  it to rest, as a page opened then shows it. Only the picture's own matters (frame cost, fps, sharpness, the camera
  cut's speed, the lacquer room's rate) keep the page's clock (KLANG-00542).
- **Shared code reads traits, never names a member** (a review rule, KLANG-00544): what is a member's own is on their
  sheet (`band/members/`), what follows an instrument is chosen by the cast's seat (`looksOf(player, kit, marimba)`),
  what follows where they stand is the plot's arrangement (`band/Arrangement.kt`, `StagePlot.arrangement`: the eye
  contact's pairs, the visits, the camera's arcs), handed in as parameters. Named on purpose, each with its reason:
  the camera's `ORDER`, Meet the Band's `ORDER`, the keys' first player in `View`. An order that feeds a seed stays.
- **The Mac mini is the baseline: everything runs at 60 fps there** (the maintainer, 2026-12-13).
- Every land is drawn first by a camera of its own that reaches beyond a kilometre; the forest's trees become
  geometry, the far ones fading into the mist (2026-12-13, KLANG-00516).
- The camera's memory carries over between songs; crafted choreographies still win (the maintainer, 2026-12-13: "I
  think it should carry over. But 'crafted' choreographies like in Kokon need to win still."). Their shots count too:
  "same rule everywhere".
- Fog thick while the band's shadows or the ghosts show, thin otherwise so the land shows (2026-12-11).
- Lands: the agreed way is a material panorama (colour, normal, distance, cover) baked and lit live, plus real
  geometry where something moves, must be lit or needs parallax, even far away: a pure split by distance was rejected
  ("the desert and giant statue vista would need a statue 1km far away or so which should also be lit").
- The crowd and the theatre's interior stay as they are unless the maintainer asks.
- A head goes back from a look more slowly than it turned toward it, always (the maintainer, 2026-12-16: "The
  backward movement has to always be slower than the movement turning to"); a new look or turn keeps to it.
- The vistas so far read sinister; new ones should also be triumphant, "yes to life" (2026-12-13). Concept art in
  `klang-ai/notstrom/concept-art/` (`_vistas-2026-12-13/`: the desert with the statue, the palace, four bright lands).
- Songs are scores the live act reads; it never edits a song's code ("Please do nothing to the code of Schmetterling").

## Lessons and traps

- **three.js shadows**: a shadow is drawn whole or not at all per light; there is no per-pixel shadow strength in
  three. To fade the lamps' shadows on the wall, `Fence.kt` wraps three's own lookup with a macro around
  `#include <lights_fragment_begin>` (`#define getShadow(m, s, i, b, r, c) mix(1.0, getShadow(...), shadowKeep)`, then
  `#undef`). It relies on r186's six-argument call; `StageSpec` pins it. A new three.js must recheck it.
- **Shader constants from Kotlin**: thresholds shared by Kotlin and GLSL are spliced in with `toFixed(n)` from one
  Kotlin constant (`SceneryManager.HIDDEN_FROM`), never typed twice.
- **A dynamic `.invoke()`** in Kotlin/JS calls a method named `invoke`, not the function: call the dynamic directly.
- **Branches on uniforms** are skipped by the GPU (dynamically uniform); a branch on a per-pixel value is not. But
  a skipped branch may still size the program: that a large program is slow everywhere it runs on Apple's cards is
  the working reading of the Mac mini's 10 fps, until it measures the programs per land (KLANG-00515).
- **Compiling ahead** (`Fence.warm`) only helps while its programs are keyed as three.js keys them when it draws:
  the scene must be visible (or no lamps are gathered), the band compiled in the scene (its fog), the shadow map's
  type the one three draws with (r186 swaps the soft map for PCF on the first casting frame, so the Stage asks for
  PCF). A new three.js must recheck it; `renderer.info.programs.length` should not grow when a land first opens (the
  wall's, the band's and the lands' shapes' programs are compiled ahead; on Apple, Metal may still build its pipeline
  on the first draw, which that count cannot see).
- **Stills**: never build while shots run; one GPU render at a time across the machine, and nobody using the
  browser on it meanwhile (the machine crashed when both ran, 2026-12-15; `ref/shots.md`).
- **No spec compiles a shader**: the specs stub `compileAsync`, and a broken land's program draws nothing but the
  sky. `shots.py` keeps the browser's console (`<out>/console.log`) and names every shader error: read that line
  after every round of stills.
- **The fog hides only the land behind the fence**: anything in the theatre (its lights, the pond, the band) is in
  plain view while a land changes; a change there is eased, never cut (KLANG-00526's first try cut in one frame).
- **A spec loop that waits for the scenery** is bounded (`rounds < 20`) and asserts after: an unbounded one hung the
  JVM tests for an hour on 2026-12-15 when its timing was wrong (the fog thins over `Vista.VEIL_OUT`).
- **Motion lives in a burst, not a still**: `tools/shots/burst.py` keeps every frame of a running show for some
  seconds (notstrom takes no `t=`); a snap or a jolt shows only there (`ref/shots.md`).
- **The rig's conventions are checked** in `RigConventionsSpec` (KLANG-00548), on a rig built in code (`testRig()`,
  jsTest `band/figure/_test_rig.kt`: figure.py's base figure, no file): a positive turn round the figure's x bends a
  bone forward, round y turns it to its left, round z lifts its left side; `walkHips`' hollow back; `faceTo`'s limit;
  the arm's reach. Its parity with the members' `.glb` was compared by hand: again when figure.py's skeleton changes.
  A spec that needs three.js uses the one `withThree` (jsTest `_three_test_helpers.kt`).
- **Plain data in jsMain**: `Score.kt`, `band/Cast.kt`, `band/StagePlot.kt`, `band/members/` hold no three.js but
  sit in `jsMain`, so their specs run only in the browser.
- **A head is judged turned, not at rest**: what the bones do to the skin shows only then (`figures.py close=<name>`
  makes a turned picture). The torn faces of 2026-12-18 to 12-21 were looked for in the mesh, and it was whole.
- A figure is looked at in the show before it is called done: Blender shows it standing still. A boolean union brings no bones for the second shape's points (the skulls stood still while the heads moved, KLANG-00514).

## Open threads

- **The architecture round** (KLANG-00534, the agenda and where it stands): the foundation is built (but for the smooth
  clock, KLANG-00542). The world is next, the lands' framework first (KLANG-00537): each land in two halves, its sheet
  and its drawing (both built); each land's shaders in its own programs next (step 3).
- KLANG-00516: the far scene, the wood's cards and every land in one shape (steps 1, 2, 4) are built; the Mac mini's
  numbers next. Step 3 (the farthest trees in a skybox) waits for them. KLANG-00515's steps 2 and 3 are taken over by
  it. KLANG-00519, the desert: its dunes still read pale from the stage in the haze.
- KLANG-00572: the looks after the style guide are built for the peaks, the sea, the stage's light and the theatre; the
  maintainer's word and the Mac mini's frame rate are open.
- KLANG-00479 is the plan (a score per song, skills, the board); KLANG-00520's findings are its worklist, filed by step.
  Next: step 3 (one pose contract). Waiting on it: KLANG-00522 (idle gestures drawn from a weighted pool), KLANG-00521
  (a song's parts and cues from KlangScript).
- KLANG-00483: the falcon lands on Sirene's hand while she plays the trumpet; planned (the camera borrows her hand while
  her part pauses), not built.
- Built, for the maintainer to look at live: KLANG-00524 (Wucht's stick no longer flips in the wind-up), KLANG-00526
  (space's crystals, its glass pond), KLANG-00485 (the vibrato halved); KLANG-00494 and the Mac mini's numbers for
  00516 not seen yet. KLANG-00500 (the walk) waits for an in-depth session with the maintainer.
- Space, KLANG-00525 (idea): structure on its deck and rays, quiet details inside the ship; KLANG-00527 (idea): a dark
  cube far off, seen only in a turn (a wink, not a copy of anyone's design).
- The hands close-up (`?view=hands-<player>-<n>`) showed the player from behind in stills of 2026-12-15 (the band
  turned at that moment?); not looked into.
- New lands from the concept art (the palace looks the strongest), built the KLANG-00516 way.
- Moving the live act to its own repo: it depends on `apps/common` (`BuiltInSongs`, `PlayingMusic.kt`), Kraft's
  three.js addon and `workshop`; the new repo has to supply or replace them.

## History

- 2027-01-02: each land's sun has its own place, never the middle (KLANG-00582, `LandSheet.sun`); the garden's trees swing in gusts
  (KLANG-00576); an action figure is seen from the front and the back at once, turning in opposite directions (KLANG-00581).
- 2027-01-01: action figures in the shop, turning in a popup, a switch on the back for the eyes (KLANG-00581, `figurine/`).
- 2027-01-01: her hair hangs from the head and the wind takes its ends first (KLANG-00576); hands and single players shown more often,
  in every free-camera song (`CameraSheet.HANDS_AFTER`, `ANGLE_SHARE`); half nods on the beats between in quick songs (KLANG-00579).
- 2027-01-01: the two guitar players nod less deep, not less often (`Bearing.bang`, KLANG-00579).
- 2026-12-31: her dress and hair blow as cloth and sink when the wind drops (KLANG-00576); the nods no longer break off, the hunch and the
  look at the hand milder (KLANG-00579); no caravan for now.
- 2026-12-31: everything before the show in small pieces with one progress bar (KLANG-00580): `GettingReady`, `Breath`, `Rehearsal`;
  the lands are made one a frame. The longest freeze of the page, the processor slowed six times: 4.5 s before, 1.0 s now.
- 2026-12-31: a land's sheet (`LandSheet`, step 1 of the lands' framework, KLANG-00537): every fact about a land that others read
  in one place; the `when`s and the clouds' map are gone. Step 2: a land gives its own air (`FarLand.air`), its crags (on the
  sheet), the wood its eyes. Step 3: a land's shader code in its own programs only, no land numbers, space a `FarLand` (KLANG-00546).
  Step 4: what the Desert and the Garden share in `stage/TwinPlace.kt`.
- 2026-12-31: the band moves with how much it plays: deeper nods, an accent where a passage begins, the guitarists hunch over and
  look at their hand (KLANG-00579); blossoms no longer cut at the brook (KLANG-00576).
- 2026-12-31: the Dead Woods' old trees grown as one piece: boughs out of the trunk, roots out of the foot (KLANG-00577).
- 2026-12-31: the Garden made as real as the Ruins (trees, grass, meadow), its petals dance in whirls (KLANG-00576).
- 2026-12-31: the Garden, the eighth land, the Desert's counterpart (`stage/Garden.kt`, KLANG-00576).
- 2026-12-31: the Ruins have light in their mist too, with long shadows on the meadow (`AirPlace.RUINS`, KLANG-00575).
- 2026-12-30: the Desert has light in its dust too; the wood's air is now any land's (`LandAir`, `AirPlace`, KLANG-00575).
- 2026-12-30: the Spaceship's far vessels jump now and then, a streak and a flash (`vJump`, `JUMP_*`).
- 2026-12-30: the Dead Woods' light tuned by the maintainer: a lower light, thinner and paler beams, darker far stems
  (`STEM_MIST`). Wucht leans a little back from the drums (`Drummer.LEAN`), every hit still in reach.
- 2026-12-30: light in the air of the Dead Woods, beams and the trees' shadows in drifting mist (now `LandAir`, KLANG-00575);
  the painted shafts are gone.
- 2026-12-30: an instrument in the lap of one who sits follows the trunk's sway and bend (`SIT_FOLLOWS`, `StringPlayer`).
- 2026-12-30: the desert's blocks are solid broken stone (`HewnBlock`); the ruins' fireflies fewer, only in the dark.
- 2026-12-30: a trial, on at 0.5 by default: muscle fibres in the lacquer (`?fibres=0` to 2, `Muscles`, KLANG-00574).
- 2026-12-29: motion in the Ocean (gulls that dive, `SeaGulls`), the Dead Woods (every tree in the wind) and the
  Spaceship (`vVessels`); the Desert's giant is a paper cut on the horizon (`StatueCut`), no file fetched for it any more
  (KLANG-00572).
- 2026-12-29: engravings and signs of use on the instruments and the riser (KLANG-00572; the maintainer: "I think we do
  not need much"; pictures by Gemini as the guide, `tmp/style-2026-12-29/instruments/`): all drawn by the shader
  (`band/instruments/_signs_of_use.kt`), but for the drums' lugs and hoops, the stands' joints and the trumpet's rings.
- 2026-12-29: the seven lands have one name each (table in `ref/scenery.md`); older notes say `Sea`, `Forest`/`Wood`,
  `Abbey`, `Twin`, `Space`. "Every land behind the fence should have a few elements that 'move'" (the maintainer): the
  Ruins got fireflies and wind in the great tree, the Peaks blown snow and a far fire with smoke. The lighthouse's beam takes
  the sky's hue. No eyes in Sirene's ghost while her body's back is to the audience (`EyesInShadow.turnedAway`). The
  shadow is tested a level way before the surface (`ShadowSilhouette`): the posts' tops had shown as pale slivers.
- 2026-12-29: a stroboscope calls up no shadows, fog or ghosts any more, and leaves a stretch of shadows that is on
  (`FrontLight.shadows`; on a closed wall its flashes still throw them; the maintainer: "Only the strobo, but not the opaque background and shadows / ghosts"). The
  moonlit land seen through the band's shadows by night and at ember is gone: they are dark shadows. Rune sways with the
  rest behind her marimba (`MarimbaPlayer.SWAY`).
- 2026-12-29: the first looks built after the style guide (`ref/style.md`, KLANG-00572): each land a palette of a cool
  and a warm side with the light along the horizon (`LandGrade`, `uLandGlow`); the peaks and the sea reshaped round one
  motif each, in flat planes (`vHewn`); the lamps' moods are pigments, not neon (`LightPlan.MOODS`); the theatre dark
  with torch pools, golden tier edges and the crowd's lights in bunches; `?crowd=eyes` a trial. The same day the other
  lands got their shapes (the ruins a Roman stage front, old dead trees, a great dune, a gold planet, cold fires), and the
  land's light lies on the ground at the fence (`GroundLight`). To be judged in the show.
- 2026-12-22: the heads turn as one piece (`sockets.hold_head`): up to half of a cheek belonged to the neck's bone and
  the eyes' sockets wholly to the head's, so every turned head sheared round the eyes (folds, sparks, suit lines that
  jump); the shares now change evenly down the throat and the collar. Beben's, Wucht's and Klaue's heads are cut once
  finer (`figure.fine_head`: round outlines, the same shape but
  for up to 7 mm between Wucht's eyes), Skalpell's mane falls in locks and lies on his back, the
  feet are dark as shoes (`Lacquer.SHOE`), the fence's mesh thins out toward its top (`Fence.WIRE_SOFT_FROM`: no line
  across the sky from the stadium), the shadow theatre has a cold sky at every hour (`LandGrade.twin`).
- 2026-12-21: Rune's head follows Sirene's (the maintainer: "The shape of the face should be more like the one Sirene
  has", "take the 'egg' as the starting point"): the whole skull is Sirene's egg, no nose, no mouth, the chin forward,
  the neck upright behind the jaw, the head slimmer from the cheekbones up, the plait leaner and growing out of the
  egg's back; her shoulders slope less, her hips are narrower and her thighs stronger (`figures/rune.py`).
- 2026-12-21: the eye sockets' join cannot fold any more (`sockets._fill`, a flat constrained Delaunay filling; the
  dark tears behind the eyes from close are gone), all five sockets heads exported anew. Open: Beben's lines step at
  his sockets' walls (his head is coarse). The suits: bronze darker (`LACQUER`), the lines keep most of the gold as
  made whatever the hour (`LINES_GOLD`; they read grey by night), Sirene's braid fades out on the inside of the legs
  (`BRAID_OUTSIDE`). Behind the ruins: ridges with an outline, cypresses and pines on the nearer crest and a broken
  aqueduct on the hills' ring (`Abbey.HILLS_FRAGMENT`), none of it before the moon.
- 2026-12-21: the sea, the peaks and the desert have a sky of their own (the maintainer: "the landscapes need to step
  up a bit in color. At least the ones that now appear 'black and white'"): `LandGrade` turns the hour's mist and sky
  toward a land's colour at the same brightness (`Fence.vista`); the sea's water has a blue green body (`SEA_BODY`).
- 2026-12-21: the suits are a dark bronze metal, not black, their lines brighter than the suit (the maintainer: "the
  band is hard to see under many lighting conditions", of four colours tried: "let us try bronze"; `Lacquer.LACQUER`,
  `UNDER`, `LINES`, `LINES_LIGHT`). A trial, to be judged in the show.
- 2026-12-21: Sirene keeps her real eyes always (the maintainer: "Even when the shadows / ghosts show 'additional'
  eyes"): the eyes in her shadow or ghost are added, her face's no longer go out (`EyesInShadow.face`,
  `ShadowEyes.inMirror` and `Stage.mirrorDrawing` are gone).
- 2026-12-20: the shadow theatre's crowd is no oscilloscope any more (the maintainer: "it is not good. just make the
  audience move slightly, less than on the 'real' side"): `WaveTrail`, `Music.wave`, `Stage.hearWave` and the wave's
  uniforms are gone; the lights sway slowly and rise a little of their own (`Crowd.TWIN_SWAY`, `TWIN_RISE`, `TWIN_PACE`).
- 2026-12-20: the shadow theatre's crowd is an oscilloscope of the sound itself (the maintainer: by "the osc data the
  music-player produces", "just motion"): each light stands higher or lower by the wave as it left the stage
  (`WaveTrail`, `Music.wave`, `Stage.hearWave`, `Crowd.WAVE`); the brightness ring by the bass drum's hits is gone.
- 2026-12-20: the lacquer suits' fine lines without flicker (KLANG-00568): `klStripes` works the lines' cover out as
  the mean over the pixel (the angle round the body read both ways, `stripes`), the pattern is read at four places a
  pixel (`klInlay`), and the gold is duller where its lines are fine (`GOLD_FINE`). The ornaments' `klLine` is as it was.
- 2026-12-20: clouds in the lands' skies (KLANG-00567): one picture painted once (`SkyClouds`, `cloudsTexture`), read twice a pixel above the horizon by `vSkyClouds` (`_sky_clouds.kt`); the sea, the peaks, the forest, the abbey, fewer in the desert; nothing worked out per frame.
- 2026-12-20: the shadow theatre's crowd is a dark mass under its cold lights (`StoneTheatre` with `TWIN`: `TWIN_HEADS`, `TWIN_MASS`; no paving or shine where they stand), and the forest's trees beside the stage wave too (`Around`'s `SIDE_WIND`); the maintainer chose both.
- 2026-12-20: Sirene scans the audience (KLANG-00566): the timed skill `CrowdScan`, one slow even pass from one side of the crowd to the other, the way by the roll; on her sheet above the wandering gaze.
- 2026-12-20: the shadow theatre has surroundings and a mist (the maintainer: "Can we combine 1. and 3."): the horizon round the audience once more behind its rim as dark shapes (`Twin`'s card, `Around.shadow`), a cold mist (`TWIN_MIST_GLSL`); its crowd is an oscilloscope: a ring of brightness from each bass drum hit (`Crowd.KICK_AGES`).
- 2026-12-20: the forest's trees round the audience wave in the wind (`Around.WIND_GLSL`, `Around.light(t)`); the spaceship windows' running light is dimmer and thinner (`PANE_LIGHT`, `PANE_LIGHT_WIDE`); the strumming hand goes less far on the guitars (swing 0.080) and further on the bass (0.050).
- 2026-12-20: the shadow theatre has a crowd (the maintainer: "Crowds of cold light, but they barely move"): the theatre's own crowd in its mirrored places (`Crowd.lightPoints`, the crowd's shaders with `TWIN`: cold, a centimetre of slow sway, no beat), drawn into the far picture by `Twin`.
- 2026-12-19: the shadow theatre, a new land (`?vista=twin`, `VistaLook.Twin`, KLANG-00565; the maintainer: "a mirror of the theater behind the fence, but with cold colors", "only the theater to complete the circle"): the theatre's other half mirrored behind the fence (`stage/Twin.kt`), built of the theatre's own stone (`StoneTheatre.stones`, its shaders with `TWIN`: graded cold, cold flames); on the tour after the desert.
- 2026-12-19: the forest's trees round the audience are flat shapes (the maintainer: "they have this pseudo 3d-shape with the edges and this does not fit the trees behind them"): `FOREST_FLAT` (0.9) takes their relief's lean and their lit edges, on the horizon and beside the stage (`Around.kt`); the stones and the ruins keep theirs. Light lane.
- 2026-12-19: the forest has a little colour (the maintainer: "just a little to get of that monochrome"): tints on what the wood keeps of its light, `WOOD_BARK` (warm), `WOOD_MOSS` (a stem's lowest metres and the near ground) and `WOOD_NEEDLES` in `_vista_forest.kt`, fading with the mist, and `FOREST_TINT` on the trees round the audience (`Around.kt`). Light lane.
- 2026-12-19: more contrast within a peak (the maintainer: "more contrast in the mountains too, within the individual peaks"): the peaks' sun stands at the side (`PEAK_SUN_TURN` 1.65, was 1.15 behind them), so a peak's left face is lit and its right in shade; less sky light in the shade, more sun, deeper relief, and a gully's floor darker than its spur (`hollow` in `vPeakFace`). Light lane.
- 2026-12-19: the desert has a grade (`Desert.GRADE_GLSL`, `vDesertGrade`): its sand, stones, statue and cloth lose two fifths of their colour, gain contrast (1.3) round the haze's brightness and are a little darker (the maintainer: "too bright ... less saturation without losing the contrast"). The sky is as it was.
- 2026-12-19: the ruined theatre round the audience is old and overgrown (the maintainer: "not much left of it and nature has claimed it back"): less of the wall stands (`ruinTop`), cypresses and umbrella pines stand behind it and before it (`cypress`, `stonePine`), bushes on its top, creepers in its arches, bare trees where it fell. The abbey land's hills have two paler ridges behind them on the same ring (`Abbey.HILLS_FRAGMENT`), with a valley where the moon stands; they show behind the stage too.
- 2026-12-19: the ruins round the audience are one wall (`ruinsFar`, `ruinTop`): bays counted from the gate round the moon, three tiers with cornices and half columns, crumbled course by course, pieces of the far side dim behind the low middle. Before, a row of separate pieces, which the moon's move had left pressed against each other. A first version for the maintainer's eye; the ruins beside the stage are as they were.
- 2026-12-19: in the glow world the drummer's sticks and the marimba's mallets glow with the hands, in the eyes' colour and fainter (`Kit.glowSticks` 0.4, `Marimba.glowMallets` shafts 0.25, heads 0.6, the hands 1.6): each instrument owns copies of the shared wood and felt for it. First guesses for the maintainer's eye.
- 2026-12-19: a plucked string rings on after its note's end (`StringSwing.RINGS_ON`, 0.35 s; the light still goes out at once, `NoteLight.DAMP`): in a quick arpeggio each string had swung two or three times and stood still, which read as no swing on Sirene's and Rune's guitars. The swing's width is as it was. The string player's look back reaches as far as the ring.
- 2026-12-19: Sirene carries herself upright over a guitar and wears it closer (`Bearing.ahead`, her own `Bearing`; it rules her seated lean in Kokon too). In space the white dwarf has its own heading, the middle of the moon's window (`DWARF`, `SpaceSpec`): the dome has a rib at the stair the moon stands over. The demo host shows the standing band with `?score=dinge`.
- 2026-12-19: the moon stands over the stair that runs all the way down beside the middle one, as the reverse total sees it, so in the wood it stands on the path between the trees (`Sky.MOON`, round -0.385; `SkySpec`). The horizon's doors (arch, lintel, stumps' gap) follow `Sky.MOON` by themselves.
- 2026-12-19: a land's sky stands all round, over the night's, with the night's moon (`PlaceBand`, KLANG-00562: no edge at the fence's ends); the fog stands behind the fence only and thins out to its ends and top (`Fence.FOG_EDGE`), so the land is worked out in thick fog too (`VistaLook.goneInThickFog` gone).
- 2026-12-19: a change of land passes through the default world: the wall closes over the land shown, the land changes once it is shut, the wall opens onto it; the fog no longer comes in for a change (`VistaOpening`, `SceneryManager`, KLANG-00537).
- 2026-12-19: `?clock=smooth`: the show's time runs on between two reports of the music's time (`SmoothTime`), off by default, to compare (KLANG-00542).
- 2026-12-19: the ground fog's sheets follow this frame's camera (`GroundFog.follow`, lag L5 gone, KLANG-00543); Rune's elbows stay still in a stroke, as the drummer's; a doorway's tunnel is vaulted as its arch.
- 2026-12-18: the flight to the mixing desk picks one of three places by the seed, 4 m left of the middle stair, on it, or 4 m right as before (`Flight.desk`).
- 2026-12-18: a played string swings and is lit only along its sounding part, bridge to fret (`StringSwing`, `StrungInstrument.play`; KLANG-00532, point 4).
- 2026-12-18: a frame in five named phases, its KDoc the one place for the order and the lags L1 to L8; `Stage.light` in named parts (KLANG-00543, step 1).
- 2026-12-18: the root's files placed in the layers by name, `files` placed, the preset's cycle cut (KLANG-00541, step 2).
- 2026-12-18: the packages in layers, the shared measures moved down into `measures`, the check `LayersSpec` (KLANG-00541, step 1).
- 2026-12-18: the five members whose head `figure.py` makes have eyes in sockets of the head, each pair its own (KLANG-00514; `figures/sockets.py`, a character's `EYES`); Beben's head a tenth bigger (`head_size`).
- 2026-12-17: one clock, the show's: the followers step by the show's time and settle on the first frame and after a
  jump (`ShowStep`, `Follower`); the walk-in's house lights a function of the show's time (KLANG-00542).
- 2026-12-17: the theatre's doorways open into tunnels with a small light deep inside (KLANG-00564; `tunnel` in `StoneTheatre.wall`, worked out from the look, no shape).
- 2026-12-17: the standing stones round the audience are carved, gold in the grooves (KLANG-00563; `stage/_around_carvings.kt`, `Around.CARVINGS_*`).
- 2026-12-17: the figures' files and the statue's are fetched once a page and kept in memory (`files/FetchedFiles`); every use reads its own shapes from them.
- 2026-12-17: the sea's waves run in toward +z (behind the band); the peaks' ridge cards reach under the valley's floor at the ground's rim, and the river fades into the haze from 4 to 12 km.
- 2026-12-17: Rune's mallets give way to each other (KLANG-00560, open points there), the open hi-hat stands before Wucht (KLANG-00561), the toms light up.
- 2026-12-17: the fence ends at the theatre's rim (`Fence.END_X`, `END_Z`), its curve flatter for it (`CURVE` about 250 m, was 60); the sky's hard edge beside it is KLANG-00562.
- 2026-12-17: the desert's statue is a figure of its own from a file (`statue.glb`, made by `figures/statue.py` in Blender; `Desert.stand`).
- 2026-12-17: the picture made cheaper (KLANG-00551): the desert's sand, the peaks' outlines from a picture made once (`FarLand.prepare`), the forest's stems. Every drawn thing's class KDoc has a "Cost" paragraph: read it before trying a saving.
- 2026-12-17: the measuring run (`?bench`, `Bench`, `FrameCost`'s whole frame): every land as it is and with one
  part of the picture left out at a time, a table of ms a frame on the page; the first table is in KLANG-00493.
- 2026-12-17: the desert has real dunes, after the concept art: three sizes on each other, sharp crests running
  in arcs, a lit and a shaded side by a light of the sand's own (`SAND_LIGHT`), ranges at the skyline; the sand's
  slope is worked out per pixel out to `SAND_EXACT` (its cost on the Mac mini is not measured yet); the pyramids
  stand nearer, each in a gap between the dunes (`vSight`). Blowing sand off the crests is still open.
- 2026-12-17: the frontwoman does not step over the front lamp while the dark shadows show
  (`WorldLight.shadowReach`, `LAMP_ROOM`; the lamp's creep is as it was, and in the ghosts she may pass it); the
  spaceship's windows have rounded corners (`WINDOW_ROUND`), one running light round each, the sill lower (`SILL`).
- 2026-12-17: the peaks: crags on every outline and each peak's flanks bent its own way; three far ranges to 27 km,
  lower to the eye than the ridges before them, so they rise into view with the eye; the haze thinner higher up
  (`HAZE_LIFT`); a giant with a cap of snow to the left (`GIANT`); the valley a little wider and the river
  meandering more far out. The marimba: two hands on one bar land in lanes of their own (`SIDE_BY_SIDE`).
- 2026-12-17: the sea: its level 11 m lower (`Sea.LEVEL` -20) with a long beach of sand down to it, every part of the
  shore falling steeper than the total looks down, so it never stands before the water (the berm did); big waves far
  apart over the others; a sun's disc in the sky and its glittering path on the water (`_vista_sea.kt`).
- 2026-12-17: the hollow back bends below the ribs only (`hollowBack` in `figure/Entrance.kt`): the pelvis tips, the
  small of the back half as far, the foot of the chest is held, so nothing from the ribs up moves. Before, the chest
  leaned forward to make up for hips moved back (the maintainer: "looks like an old lady walking").
- 2026-12-17: the north star's first test: one seed and second drawn three times and compared
  (`klangviz/tools/shots/same.py`, `ref/shots.md`); a frozen show is the same picture on six lands (KLANG-00542).
- 2026-12-16: the vista's shader cut into one piece per land (`_vista_<land>.kt`), the source unchanged to the byte
  (KLANG-00550).
- 2026-12-16: the switches read once, at the edge, into plain values handed to each part (`Trials`; KLANG-00547).
- 2026-12-16: the world's types in `lights`, `SceneryQueue` in `stage`, `TheatreLights` in `theatre`; the knots
  left listed in KLANG-00541 (KLANG-00549).
- 2026-12-16: no member named in shared code: the arrangement on the stage plot, the looks by the cast's seat, Wucht's
  lit eyes on his sheet (KLANG-00544).
- 2026-12-16: the rig's conventions checked on a rig built in code, one `withThree` for the specs (KLANG-00548).
- 2026-12-16: every look goes back more slowly than it came (the maintainer's rule): a look that wanders (`Look.atWhen`,
  Sirene's crowd gaze) is let go over 1.6 s by where it lay then, a look at the crowd or the camera over a wide edge
  (`TURNED_AWAY_EDGE`) as the figure turns its back to it, the eye contact back over 1.4 s; a hollow back as a trait of
  each member (`Gait.hollow`, Sirene's 1.0: the pelvis tipped, the hips back, the upper body upright over the feet; reworked 2026-12-17);
  Rune's crossed mallets down over 2.4 s; the lighthouse at two thirds, turning in 14 s; space's foot bars from rib to
  rib (KLANG-00533 for the looks' rule, KLANG-00528 for the sea).
- 2026-12-16: the sea's rocks as bodies of worn layers, a lighthouse turning its beam, the sea open behind the stage,
  bigger waves with surf, a shore behind the fence (KLANG-00528); Wucht upright, a third less wind-up.
- 2026-12-16: the riser's glow in the drums' highlight colour (`DRUM_GLOW_COLOR`), reaching 0.35 m with a crisp edge;
  space's ribs closed by lit bars at their feet; the ghosts' camera goes back half the way, so they grow.
- 2026-12-15: the maintainer's live review: 00487, 00489, 00498, 00517, 00518 closed; Wucht's stick turns about the
  elbow (KLANG-00524); space leaves the tour at a new wish, its roof at half, Mars lit by the dwarf, its ring of
  lights now lit bars across the ribs' feet, blue crystals and a glass pond (KLANG-00526); the riser's glow six-sided.
- 2026-12-15: the tickets gone through with the maintainer: 00446, 00449, 00450, 00456, 00458, 00465, 00509, 00515
  closed; 00521 to 00524 filed; 00479 the plan with 00520 as its worklist.
- 2026-12-15: the peaks as triangles lit by their geometry, the river on a flat floor; the desert's dunes rebuilt
  with sediment bands (KLANG-00516, KLANG-00519); the stills keep the console.
- 2026-12-15: LacquerSpec green again (its case predated the glow world's gold glow, 8efca4b91).
- 2026-12-15: every land in one shape (`FarLand`, KLANG-00516 step 4), the far scene with a depth; the desert
  (KLANG-00519); the structure review filed (KLANG-00520).
- 2026-12-15: the camera's last flight carries over; the hand's vibrato; four mallets (`MarimbaLayout` shared); the
  sharpness steps back up (`CameraCut`); fretboards on every strung instrument, Rune's own guitar.
- 2026-12-15: the floor ends with the land and fades into it, the fog the theatre's own (KLANG-00517); the sea's
  cliff nearer, bigger waves; the peaks' valleys; space on the tour, its roof lower, the sun's rays on its deck; the
  pond a circle; the stone metallic; the forest's trunks gone; Wucht's elbow still while he hits.
- 2026-12-14: the forest's trees as cards in the far scene (`stage/Wood.kt`), the painted rings gone.
- 2026-12-13: the far scene (`stage/FarScene.kt`): the land worked out once a picture, read by the wall and the band.
- 2026-12-13: the Mac mini set as the baseline; the far scene planned (KLANG-00516); the silhouette.
- 2026-12-13: one program per land, compiled ahead (KLANG-00515).
- 2026-12-13: memory set up (the maintainer: keep the live act's knowledge where it can move to its own repo).
