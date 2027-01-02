# Code map of the live act

For an agent arriving cold. Paths in backticks are relative to `klangviz/src` unless they start with `apps/` or `klangviz/`.
Package root: `io.peekandpoke.klang.viz.liveact`, folder `<sourceSet>/kotlin/liveact/`. Epics: KLANG-00447 (the live act),
KLANG-00456 (its structure). Written 2026-12-13 from the code; if code and map disagree, the code is right.

## 1. What it is and where it runs

The live act is a 3D concert: a band of six figures (the band is called Notstrom) stands on a stage and plays a song live. The
song's events drive the figures, the lamps and the camera. It draws with three.js r186 from Kotlin/JS, through Kraft's three.js
addon and the `workshop` module's three.js types (`klangviz/build.gradle.kts`: `jsMain` depends on `:workshop`, Kraft core and
`addons_threejs`). The component is `LiveAct` in `jsMain/.../LiveAct.kt` (`Tag.LiveAct(...)`, props in `LiveAct.Props`). It fills its
box and takes the page for its own: keys, a click anywhere, one per page.

It is hosted by `apps/notstrom` (module `:apps:notstrom`, depends on `:klangviz`). A small second host is `klangviz-demo`.
Pages of `apps/notstrom` (`apps/notstrom/src/jsMain/kotlin/nav.kt`, object `Nav`):
- `/` start screen with the machine test (`NotstromApp`); `/show` the show itself (start screen first, since sound needs a click).
- `/band` "Meet the Band" (`MeetTheBandPage`, wraps `meet/MeetTheBand`); `/merch` pretend shop (`MerchPage`, its action figures wrap `figurine/ActionFigure`); `/meet-the-team` the team and its open
  positions (`TeamPage`).
- `/dev` index of dev pages and switches (`DevIndexPage`); `/dev/hands` and `/dev/hands/{preset}` (`HandsPage`, wraps `hands/HandsBench`);
  `/dev/guitar-hand` (`GuitarHandPage`, wraps `hands/FrettingBench`); `/dev/walk` (`WalkPage`, wraps `walk/WalkBench`).
- Other files there: `ShowDrawer.kt` (drawer while the show plays), `DrawerShowing.kt` (when it shows), `OpeningFade.kt` (black to
  stage fade), `StoredTest.kt` (machine test kept in the browser), `_show_helpers.kt` (`PROGRAMME`, `SHOW_SCORE`, `showSwitches`).
- `PROGRAMME` lists three songs, each a `Programmed(song, score)`: Der Schmetterling, Kokon, Noch seltsamere Dinge. The songs
  come from `BuiltInSongs` (`apps/common`). The live engine music is `apps/common/src/jsMain/kotlin/liveact/PlayingMusic.kt`.

Switches are read from the page's query string. `commonMain/.../Switch.kt` is the one list: enum `Switch(key)`, each entry has a KDoc.
`Switches.parse(query)` gives a `Switches` (`has`, `get`, `double`, `triple`, same file); a switch can only be read through its enum entry.
Where they are read (KLANG-00547): once, at the edge, into plain values; no part of the show sees the bag.
- The page (`klangviz-demo`'s `main.kt`, `apps/notstrom`'s `NotstromApp` with `_show_helpers.kt`): the seed, `meet`, `test`, and the
  frozen time into `Show(frozen = ...)`; it hands the bag to the live act (`LiveAct(switches = ...)`, `Props.switches`).
- `LiveAct`, as it is made: the look (`LookFlip.of`: `LookVariants` and its eleven looks), the picture's qualities (`FogQuality`,
  `ShadowQuality`, `ReflectionQuality`, `Oversampling.parse`), the opening (`WorldLook.opening`), and the tools for trials,
  `Trials.of` (`commonMain/.../Trials.kt`: `nohud`, `nosky`, `sharp`, `soft`, `drift`, and per part `CameraTrials` (`camera/`),
  `LightTrials` (`lights/`), `BandTrials` (`band/`)).
- Handed down as named parameters: `Stage(fog, shadows, reflections, variants, opensIn, trials)`, which gives `Lights` and
  `LightPlan` `opens` and `trials.lights`; `View(trials = trials.camera)`; `Notstrom.load(trials = trials.band)`, which gives
  `StringPlayer` `heldStraight`; `ShowClock(opens)`. A part made without them has the show as it is meant.
- Two kinds: what a concert would choose (the look, the opening, the seed) and the tools for trials (`Trials`, the frozen time).
  Which of them a concert's DSL takes over is KLANG-00535's question.
The main ones:
- Show: `seed=` (the performance's seed), `t=` (freeze the show at that second, for stills), `lead=6,30` (with `t=`: play the last 6 s before it in frames of a fixed length, for the test of a running show), `test` (test notes, no song), `clock=smooth` (the show's time runs on between the music's reports, to compare),
  `meet=` (the Meet the Band view in the demo page).
- Picture: `quality=low|medium|high|max` (sets fog, shadows, reflections), `fog=`, `shadows=`, `reflections=`, `oversample=0.5|1|2|4`,
  `sharp`, `soft`, `nohud`.
- Camera: `still` (wide view only), `move=` (force one kind of round), `view=side|stadium|reverse|<player>` (fixed camera),
  `cam=x,y,z` with `at=x,y,z` (camera held at a place), `head=<player>` with `from=`, `down=`, `far=`, `outline` (head inspection),
  `shadowsonly`.
- Band: `warm=`, `snakes`, `nosnakes`, `straight=`, `eyes=shadow`, `skin=lacquer`, `fibres=0` (the muscle fibres in the lacquer: 0 none, 0.5 without it, up to 2).
- Lights: `rig=all|outer|inner`, `front=`, `fcolor=`, `nostrobe`.
- Stage and theatre: `nosky`, `stage=mesh` (fence instead of wall), `floor=mirror`, `haze=parts`,
  `world=day|twilight|night|ember|ghosts|drift`,
  `ghosts=`, `drift=`, `opening=`, `underworld=on`, `around=forest|ruins|stones|turns|off`, `theatre=tiers`,
  `crowd=eyes` (a trial), `vista=ocean|peaks|woods|ruins|desert|garden|shadow|ship|tour`.
- `look=new`: all the new variants at once (`LookVariants.NEW`). Single switches beside it win. The app adds `dev`, `notest`.
- Keys while the show plays: space and arrows (`ShowClock`); camera by hand q w e r t y u 1 to 7 9 a s d, 0 or Escape gives it back
  (`View`); f front lamp colours (`Lights`); o oversampling; g fog; m p h i l n v b turn a look variant; x flips old and new look
  (`LookFlip`).

## 2. How a frame flows

Setup (`LiveAct.build`, `jsMain/.../LiveAct.kt`), in this order: `Stage` (made at once, `prepare()` a piece per frame while the
figures load), `Notstrom.load` (band, loads the six `.glb` figures), `BandGlow`, then the rehearsal (`Stage.rehearse`,
`stage/Rehearsal.kt`: every program made and each land drawn once, unseen; how far all of it is: `GettingReady`, told through
`Picture.readiness`, KLANG-00580), then `View` (camera), `ShowClock` last, then
`clock.start()`. The scene stays invisible until the band stands.

Inputs: `Show` (`commonMain/.../Show.kt`) holds seed, the frozen time (`?t=`, or null), the current `Music`, and
`own(index, salt)` (a hash of the seed, so each seed is another performance and the same seed the same one). `Music` (`commonMain/.../sound/Music.kt`) is the interface to
whoever plays: `song: Song?`, `energyAt(t)`, `listen(): Transport?`. `Song` (`commonMain/.../song/Song.kt`) holds events by tag, read ahead
of the sound (a recording knows all; live it grows with `add` and forgets with `forget`). `Score` (see section 4) binds a song to the show.

`LiveAct.frame()` runs once per animation frame: five calls to private functions, one per phase, in this order. Its
KDoc is the one place that says what each phase reads and writes and which values it reads a frame late (the lags L1
to L8, KLANG-00543); Kraft draws the scene after it, also after an early return.
1. `keepTime`: `ShowClock.showTime()` gives `t`. With a song and no `?t=` the music's `Transport.time` is the stage's time. Before the song a
   walk-in runs (`intro` seconds, counted up to 0 at a click). `ShowSteps.next(t, stands = clock.stands())` makes the frame's `ShowStep` (the
   show's time since the last frame, or a settle on the first frame and after a jump): every `Follower` steps by it, so a
   pause stops them (KLANG-00542). `show.energyAt(t)` gives `Energy`, stored in `show.energy`.
2. `poseBand`: `View.calls(t)` tells the band if the frontwoman's arm is out for the camera (`band.falcon`). Then `Notstrom.glow(...)` and
   `Notstrom.play(t)`: places and poses of every player, from the song's events through each instrument's plan.
   Then the layers over the poses: `eyeContact(...)`, `eyesWarm`, `eyesWaver`, `band.afterPose(t)`, `breathing(...)` (last, it widens
   bones), `band.placeHands(t)`.
3. `lightWorld`: `Stage.light(step, house, waiting)` (`house` from `ShowClock.houseAt(t)`): lamps (`Lights`, plan in `commonMain/.../lights/LightPlan.kt`), time of day (`WorldLight`),
   sun, fog, mirror floor, surroundings, sky, crowd (its parts listed in its KDoc). Then `BandGlow.dim`. Then `ShadowEyes.update` (Sirene's eyes in her shadow) and `Lacquer.light`.
4. `placeCamera`: `View.look(t, ...)`: the camera, from `Choreography` (free rounds) or the score's film. Then `Stage.follow()`.
   Then the cut (`CameraCut`): `Sharpness.cut` steps the pixels back up, and `viewer` is kept for the next frame's looks.
5. `housekeeping`: the measuring run's step, frame counting, `Sharpness.judge` (steps the pixel ratio down),
   `Downshift.judge` (steps oversampling down), the line at the top;
   `Picture` handle (`jsMain/.../Picture.kt`) tells fps, fog, shadows, reflections, look and figure loading to the host app.

Change of song without ending: host calls `SongChanges.change(score, music, at)` (`jsMain/.../SongChanges.kt`, handed in as
`Props.changes`). `LiveAct.change` then calls `clock.changeTo`, `show.take`, `band.reseat`, `view.retake`, `stage.handScenery`.
The stage and the lights stay, the band walks to its new places (`Changeover.INTRO`).

## 3. Packages

Rule of thumb: `commonMain` is pure logic with specs and runs on the JVM; `jsMain` is three.js drawing, tested in a browser.
Exceptions to watch: `Score.kt`, `band/Cast.kt`, `band/StagePlot.kt`, `band/members/*` are plain data but live in `jsMain`.

Which way they point (KLANG-00541): in layers, each reading only what stands before it: the root's helpers
(`Three.kt`, `LiveActMath.kt`, `Follower.kt`, `Lead.kt`, `Oversampling.kt`, `ShowStep.kt`, `FrameCost.kt`, `Switch.kt`);
`song`, `sound`, `triggers`, `files`; `Show.kt`; `measures`; `lights`; `theatre`; `band` (with `hands`, `walk`);
`stage`; `camera`; `Score.kt`; `meet`, `scores`; the hub (`LiveAct.kt`, `Picture.kt`, `ShowClock.kt`,
`AudioFileTransport.kt`, `SongChanges.kt`, `Bench.kt`, `Trials.kt`, `PicturePreset.kt`). The root's files stay in the
root and are placed by name. `LayersSpec` (`jvmTest`) holds the list and fails on an import that points up; an import
of a root name counts as reading the root file that declares it.
**measures** holds what several packages must agree on and none of them owns: `StageEdge` (and its shader twin
`STAGE_EDGE_GLSL`), where the camera stands and how long a look lasts (`Placement`, `REVERSE`, `Ground`,
`TOTAL_FROM`, `Orbit`, `LOOK_BARS` in `CameraPlaces.kt`; `Shot`, `HOME`, `TOTAL_DRIFT_*`, `STAGE_FAR`, how far the
camera sees, in `CameraHome.kt`), and the order things are drawn in about the fence (`FENCE_ORDER`,
`FENCE_HAZE_BEFORE`, `DrawOrder.kt`). A cycle is cut by moving such a measure down, never by an indirection.

Top level (`commonMain/.../`): `Show.kt` (Show), `Switch.kt` (Switch, Switches), `Trials.kt`, `LiveActMath.kt` (smooth,
`hash01`, `valueNoise`, `Timed`, head reach helpers), `Oversampling.kt`, `PicturePreset.kt` (quality levels, and the qualities' readers from the address, `FogQuality.of` and its kin). Top level (`jsMain/.../`): `LiveAct.kt`, `ShowClock.kt`,
`Picture.kt`, `SongChanges.kt`, `Score.kt`, `Three.kt` (vec/quat helpers, `disposeTree`, axes, `toFixed`, `glsl` for shader numbers), `AudioFileTransport.kt` (a recording's
audio as a Transport).

**band** (the six figures and what they play). `commonMain/.../band/`:
- `Player.kt` enum `Player` (Wucht drums, Beben, Skalpell, Sirene frontwoman, Rune, Klaue); `GlowDim.kt`;
  `Arrangement.kt` (what follows from a stage plot: the eye contact's pairs, the visits of the one who strolls, the
  camera's arcs; `SCHMETTERLING_ARRANGEMENT`, carried by `StagePlot.arrangement`). Shared code names no member: it is
  handed these.
- `figure/`: skeleton motion as pure math: `Walker.kt`, `Wander.kt`, `HipMotion.kt`, `WalkArms.kt`, `Gait.kt`, `HangingTail.kt`;
  `Playing.kt`: how much a player plays and where a passage begins, for the body.
- `hand/`: hand skeleton, poses, grips, finger reach, presets (`HandSkeleton.kt`, `HandPose.kt`, `HandShape.kt`, `HandPreset.kt`, ...).
- `dress/`: `Eyes.kt`, `EyesInShadow.kt`, `Medusa.kt` (snake logic).
- `instruments/<name>/`: one folder each for `drums`, `marimba`, `guitar`, `bass`, `trumpet`, plus `strings/` shared by guitar and bass.
  The `*Plan.kt` files say how the part is played (`DrumPlan`, `MarimbaPlan`, `StringPlan`, `TrumpetPlan`, `Fingering`, `StrollRoute`);
  `MarimbaLayout` where a marimba's bars lie, `FretWiggle` the fretting hand's vibrato, `StringSwing` how a played string swings and is lit along its sounding part.
  `Equipment.kt` says what a player holds.
- `skills/`: `Skill.kt` (sealed: `ChanceSkill`, `TimedSkill`, `CameraGlance`, `CameraStare`, `BandGlance`, `usesAt`), `IdleSkill.kt`,
  `CrowdGaze.kt`, `CrowdScan.kt` (one slow pass over the audience),
  `CountIn.kt`, `FretGlance.kt`, `GuitarStroll.kt`, `_eye_contact.kt`.

`jsMain/.../band/`:
- `Cast.kt` (`Cast`, `DrumSeat`, `NoteSeat`, `StringSeat`), `StagePlot.kt` (`StagePlot` with its `arrangement`, `Place`,
  `Entrance`, `Changeover`), `BandGlow.kt`.
- `members/`: one sheet per member (`Wucht.kt` ... `Klaue.kt`, `Member.kt`, `Members.kt`). A sheet is plain data: dress, character,
  bearing, skills.
- `notstrom/Notstrom.kt`: the band put together (`Notstrom.load`, `play`, `reseat`, `seenAt`, `placeHands`); `Veil.kt`;
  `_notstrom_poses.kt` (`blendApart`: the arms apart from the body), `_notstrom_changeover.kt` (`disposeOwn`: what a
  leaving instrument frees). The class itself stays one: every concern in it reads its private state (KLANG-00549).
- `figure/`: the loaded rig and its movement (`Rig.kt`, `Walking.kt`, `Entrance.kt`, `Mover.kt`, `Life.kt`, `FigureHands.kt`,
  `HairTail.kt`).
- `dress/`: `Lacquer.kt` (lacquer skin), `Pattern.kt`, `ShadowEyes.kt`, `ShadowHair.kt`.
- `instruments/<name>/`: the three.js instrument and its player (`Drummer.kt`, `Kit.kt`, `Marimba.kt`, `MarimbaPlayer.kt`, `Guitar.kt`,
  `Bass.kt`,
  `StringPlayer.kt`, `StrungInstrument.kt`, `Trumpet.kt`, `TrumpetPlayer.kt`, `Stroller.kt`).
- `skills/`: `HandGoal.kt`, `Look.kt`.

**camera**. Pure (`commonMain`): `CameraSheet.kt` (`CameraSheet`, `CueShot`, `Cue`, `CameraFilm`), `LookPlan.kt` (the looks of a round,
the biggest file), `Subject.kt` (`looksOf` by the cast's kit and marimba), `Arcs.kt` (`arcOf`, the plot's arcs),
`CrowdArc.kt`, `Flight.kt`, `Falcon.kt`, `Approach.kt`, `Clear.kt`,
`HandLook.kt`, `Hover.kt`, `LooksAway.kt`, `MoonStop.kt`. Drawing (`jsMain`): `Choreography.kt` (`Choreography`, `looksOn`: picks
rounds by seed or plays a film), `View.kt` (`View`: places the real camera, keys by hand, fixed looks from switches), `HandShots.kt`.

**lights** (the lamps and the world: the time of day, its course, the visits; read by the stage, reads none of it).
Pure: `LightPlan.kt` (back rigs, `Strobe`), `WorldLook.kt` (the worlds, `?world=`), `GhostLight.kt` (the ghosts' colours),
`WorldLight.kt`, `WorldTime.kt`, `WorldCourse.kt`, `WorldVisits.kt`, `SceneSkill.kt`
(`WorldVisit.GHOSTS`, `WorldVisit.GLOW`), `Sun.kt`, `SkyLight.kt`, `AroundLight.kt`, `LightsUp.kt` (the opening's rise from black),
`FrontFade.kt`, `ShadowQuality.kt`. Drawing: `Lights.kt` (`Lights`, `Lamp`: spot lamps with analog flicker, strobe on the kick tag).

**stage** (floor, back wall or fence, haze, mirror floor, scenery). Pure: look enums and choices (`StageLook`, `FloorLook`, `HazeLook`,
`EyesLook`,
`SkinLook`, `AroundLook`, `UnderworldLook`, `LookVariants.kt` incl. `NEW`, `LookFlip.kt`, `FogQuality`, `ReflectionQuality`),
`AroundCourse.kt`, `Scenery.kt` (`SceneryManager`), `SceneryQueue.kt` (a song's scenery taken once no visit is seen),
`VistaLook.kt`, `LandSheet.kt` (every fact about a land that others read), `LandGrade.kt` (a land's palette), `GroundLight.kt`, `DeadTree.kt` (grows the wood's old trees), `WoodEyes.kt`,
`VistaNoise.kt`.
Drawing: `Stage.kt` (`Stage`: builds and runs it all), `Wall.kt`, `Fence.kt`, `Riser.kt`, `GroundFog.kt`,
`MirrorFloor.kt`, `Around.kt`, `PlaceBand.kt`, `PlaceShapes.kt`, `Toolbox.kt`, `Rehearsal.kt` (before the show), `FarScene.kt` (the land drawn once a
picture), `FarLand.kt` (the lands' shared shape: `FarLand`, `farMaterial`, `FarRing`), one file per land (`Ocean.kt`,
`Peaks.kt`, `Woods.kt`, `Ruins.kt`, `Desert.kt`, `Garden.kt` (with `GardenCut.kt`; what it shares with the Desert in `TwinPlace.kt`), `ShadowTheatre.kt` with its wall and fires in `Balustrade.kt`, `Spaceship.kt`), `ShadowSilhouette.kt`, `_around_painting.kt`, `_vista_painting.kt` (the
vista's shared shader head `VISTA_GLSL`), and the own code of the lands whose pass draws something beside
(`_vista_ocean.kt`, `_vista_woods.kt`, `_vista_spaceship.kt` with space's measures, `_vista_ruins.kt`,
`_vista_shadow_theatre.kt`; the sea's with its water's, its surf's and its shore's measures).

**theatre** (audience and sky). Pure: `CrowdPlaces.kt` (where the audience stands), `Sky.kt`, `TheatreTiers.kt` (`TheatreLook`),
`TheatreLights.kt` (fire or crystals at the aisles, `TheatreLightsFade`). Drawing:
`Crowd.kt`,
`NightSky.kt`, `StoneTheatre.kt`, `Water.kt`.

**sound**. Pure only: `Music.kt` (`Music`, `Transport`, `RecordedMusic`), `Energy.kt`, `LiveLoudness.kt`, `Sharpness.kt` (picture
sharpness follows
frame rate), `CameraCut.kt` (whether the camera cut, from its jump), `Downshift.kt`.

**song**. Pure only: `Song.kt` (`Song`, `Recording`, `DrumHit`, `Note`, `Strum`), `DrumTags.kt`, `_test_notes.kt` (notes for `?test`).

**triggers**. Pure only: `Trigger.kt` (sealed), `ChanceInSlots.kt` (timed chance, one function of time and seed), `BeforePhrase.kt`,
`PartPause.kt`.

**hands**. Pure: `Orbit.kt`. Drawing: `HandBodies.kt`, `HandsBench.kt` (page component), `FrettingBench.kt`, `OrbitPointer.kt`.
Used by `/dev/hands` and `/dev/guitar-hand`.

**walk**. Pure: `WalkTrack.kt` (`TrackShape`, `WalkTrack`). Drawing: `WalkBench.kt` (page component for `/dev/walk`).

**meet** ("Meet the Band", hexagon of fence panels). Pure: `Carousel.kt`, `MeetLayout.kt`. Drawing: `MeetTheBand.kt` (component),
`MeetBand.kt`,
`MeetStage.kt`, `HexFence.kt`.

**scores** (`jsMain` only): `DerSchmetterling.kt`, `Kokon.kt`, `NochSeltsamereDinge.kt`. See section 4.

## 4. Scores

A `Score` (`jsMain/.../Score.kt`) is the plain data that binds one song to the show. Nothing else in the live act knows a song.
Fields:
- `cast: Cast`: who plays which instrument and which of the song's parts (tags). `drums` (`DrumSeat` with `DrumTags`), `marimba` and
  `trumpet`
  (nullable), `strings` (list of `StringSeat`, guitars and bass), `seldom` (players whose part rests a lot).
- `plot: StagePlot`: a `Place` for each player, an `Entrance` (walk-in) for each, and `intro` seconds of walk-in before the song;
  its `arrangement` (`band/Arrangement.kt`): the eye contact's pairs, the visits, the camera's arcs, set for these places.
- `eyeContact: ChanceInSlots`: when two band members look at each other.
- `idles` (0 to 1): how many idle moves happen. `resting: Set<Skill>`: skills on sheets that nobody uses in this song.
- `camera: CameraSheet`: free rounds (kind weights, `handsAfter`) or the song's own `film` (a `CameraFilm` of `Cue(bar, CueShot)`).
- `scenery: List<SceneSkill>`: the worlds that visit the stage (`WorldVisit.GHOSTS`, `WorldVisit.GLOW`); none means a stage that only
  drifts.
- `strolls` (computed): the one who walks about the stage (trumpet player, else a string player with `GuitarStroll`).

Scores present, in `jsMain/.../scores/`:
- `DER_SCHMETTERLING`: the full band with marimba and trumpet; free camera; ghosts and glow visits. Its plot and eye
  contact are reused by the other two. The app's studio plays every other song with it too.
- `KOKON` (with `KOKON_FILM`): guitars, bass and drums, no marimba, no trumpet, nobody strolls. Camera is a film of 23 cues over 66 bars,
  one cue per turn of the song. `idles = 0.08`, rests `GhostEyes` and `GuitarStroll`, ghosts only. Own plot (half circle, most sit on the
  floor).
- `NOCH_SELTSAMERE_DINGE`: Rune plays the morse on the marimba, two guitars, bass; plot and eye contact from Der Schmetterling; free camera;
  ghosts and glow.

How a song gets its band, places and camera: the score's `Cast` names the song's tags, and `Notstrom.load` equips each player with the
matching instrument and reads that part from `Song` (a tag with no player is not played). The `StagePlot` places them and times their
walk-in.
The camera reads `score.plot` (places and arcs), `score.cast` (seldom, the looks at the kit and the marimba, the hands),
`score.strolls` and `score.camera` through `View`. A film is by bar (the song's
cycle, 3 s in Kokon) and plays in place of the rounds. `?still` or a fixed-look switch beats both.

## 5. Tests

Test files sit beside the code's source sets in `klangviz/src`:
- `commonTest/kotlin/liveact/` (about 100 specs, kotest): all the pure logic above, one `*Spec.kt` per class or topic, in the same package
  folders
  (for example `camera/LookPlanSpec.kt`, `band/instruments/trumpet/StrollRouteSpec.kt`, `song/SongSpec.kt`, `SwitchSpec.kt`). Run on the
  JVM.
- `jsTest/kotlin/liveact/` (12 specs): code that needs three.js and a browser: `StageSpec.kt` (largest), `ShowClockSpec.kt`,
  `PictureSpec.kt`,
  `LacquerSpec.kt`, `LooksSpec.kt`, `ThreeHelpersSpec.kt`, `band/CastSpec.kt`, `band/members/MembersSpec.kt`,
  `band/instruments/InstrumentDrawsSpec.kt`, `band/instruments/strings/StringDesignSpec.kt`, `band/instruments/trumpet/StrollerSpec.kt`,
  `scores/ScoresSpec.kt` (each score has all six players with a place and a walk-in inside the intro, and song changes keep the band in
  time).
- Host app: `apps/notstrom/src/jsTest/kotlin/` (drawer, fade, stored test, helpers, merch).

Run (from the repository root; a build file in `klangviz/` uses kotest plus KSP for JS spec discovery):
- `console/with-build-lock.sh ./gradlew :klangviz:jvmTest` for `commonTest`.
- `console/with-build-lock.sh ./gradlew :klangviz:jsBrowserTest` (or the aggregate `:klangviz:jsTest`) for `jsTest`, in ChromeHeadless
  through Karma.
  `klangviz/karma.config.d/` sets longer timeouts and a fixed port for this module.
- Gradle runs only through `console/with-build-lock.sh`: one build at a time, never two Gradle runs at once.
- `--rerun` goes on the test task itself. Check that specs really ran with `console/tools/test-digest`.

## 6. Figures (`klangviz/figures/`)

Python for Blender (run headless as `blender -b --factory-startup -P klangviz/figures/figures.py -- <pictures dir> [export[=<models dir>]]
[preview] [close=<name>]`). It builds the six figures and exports `<name>.glb` files, which the live act loads at startup (`Member.figure`).
- `figures.py`: entry point, builds all six and exports or previews them.
- `figure.py`: the shared skeleton and body shaping steps (one skeleton for all, so every motion fits everyone).
- `head.py`, `foot.py`: shared builders for a head with face, eyes and hair tail, and for a flat shoe that grows out of the leg.
- `sockets.py`: eyes in sockets for the heads `figure.py` makes (all but Rune's): a character's `EYES`, a skull made one skin with the head, the skin made fine round the eyes.
- `beben.py`, `klaue.py`, `rune.py`, `sirene.py`, `skalpell.py`, `wucht.py`: one character each, with its measures and shaping.

## 7. Things worth knowing

- Specs and code were written around Der Schmetterling first. Bar numbers in `LookPlan.kt`, `LightPlan.kt` and the trumpet's timings are
  tuned on it
  (KLANG-00456 lists what still knows the song). Kokon's film was the first per-song camera.
- Only seconds cross from the engine to the show: the band never learns about cycles (project rule).
- The live act expects its host to provide: figures at `Props.models` (a folder URL ending in a slash) with `Props.version`, a `Music`,
  and a
  `Score`. Everything that is not three.js or Kraft is in this module, except `BuiltInSongs` and `PlayingMusic` (in `apps/common`).
- Files named `_x_helpers.kt` hold top level helper functions for the class file beside them.
