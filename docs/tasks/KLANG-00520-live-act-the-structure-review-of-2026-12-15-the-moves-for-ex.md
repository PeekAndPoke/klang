# KLANG-00520: Live act: the structure review of 2026-12-15, the moves for extension and order

> **Status (2026-12-15): DESIGNED.** Two read-only structure reviews (reviewer-opus-xhigh), the band, and the camera,
> lights and wiring; the stage and the lands are left out (KLANG-00516 step 4 reshapes them). The maintainer picks
> what goes first.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-15: "I am more interested in the structure than in single line code-reviews. My goal is to
keep the codebase open for further extension but also organized well." Each finding below is a move (files, a data
class, a `when`), no new machinery. Sizes are the reviewers' estimates.

## What an addition costs today

- A new instrument (say a bowed cello): some 5 new files and some 15 edits in 6 files (`Cast`'s slots, `Notstrom`'s
  seven places, `HandShots`, `LiveAct`), three of them silent if forgotten (`disposeOwn`, the hand shots, lacquer).
- A 7th member: some 12 files; `Life.PAIRS`, the stroll's visit tables, the camera's `LOOKS`/`ORDER`/arcs and the
  meet hexagon assume six.
- A new idle skill: 3 to 4 files; the compiler points to 2 of the 4 players, the marimba and the trumpet drop it
  silently.
- A new camera move: 4 files edited and 1 added; a forgotten branch in `Choreography.planned()` plays as three
  looks without a compile error.
- A third song with its own cast: good (one score file, `PROGRAMME`, the scores' spec), except what follows the player
  or the first song (camera H2, the kick tag and drummer W3, the lights' sheet W7).
- A new switch: one entry in `Switch` (keep); a look-variant switch also needs three lists kept by hand in `LiveAct`.

## The band (B)

- **B1 (high) The stroll is filed under the trumpet**: `StrollRoute` (875 lines), `StrollHome`, `StrollLeg`,
  `StrollTurn`, `Stroller`, their specs; the guitar's `StringStroller` reaches into `trumpet`; the visit spots name
  five members on one stage plot. Move: `band/stroll/` in both source sets, `TrumpetPlayer.Walk` as `StrollWalk`, the
  visits an optional field of `StagePlot`. Some 2,000 lines change package, 40 lines of data move.
- **B2 (high) Skills that do not depend on the instrument live in players**: head looks (written twice, string and
  trumpet), `NeckStretch` only in the marimba player, `Straighten` only in the string player, the count-in nod; in
  Kokon Rune's neck stretch shows nothing. Move: one head layer the band applies after each pose (as eye contact and
  breathing are), players say only how free the head is; a table spec of which skill each instrument shows. ~200 lines.
- **B3 (high) `Score.resting` honours two skills by hand** (`GhostEyes`, `GuitarStroll`). Move: one
  `skillsIn(score, player)`, given to `Notstrom.load`/`reseat` and the eye contact. ~30 lines.
- **B4 (high) Plain data and pure curves in jsMain**: `Cast`, `StagePlot`, the member sheets, `StringDesign` and the
  guitar/bass catalogues (none import three.js), held there only by `Traits` (in `Mover.kt`), `ClothPattern` (in
  `Pattern.kt`), `Ornaments` and its marks (in the shader file); and with no spec: the marimba's arms-up curve,
  `strokeAt`, `strumAt`/`pickAt`, the walk-in curve. Move the three blockers, then the data and specs to common, the
  curves into the plans with specs. Medium, mostly mechanical.
- **B5 (medium) `Notstrom.kt` (978 lines) holds four concerns**: loading and dressing the figures, building the
  players, the instrument swap at a change of song (~280 lines), four hand-written walk blocks in `play()`; `Cast` has
  fixed slots. Move: `Figures.kt`, `InstrumentSwap.kt`, one player interface (glow, props, afterPose) looped over, a
  sealed `Seat`. A new instrument drops to ~5 edits, each found by the compiler.
- **B6 (medium) Dependencies the wrong way**: band to camera (`HOME`, `TOTAL_DRIFT_*`, `LOOK_BARS`), band to the
  hands bench (`HandBodies`), band and stage both ways (`Fence.ORDER`, `dressLevel`, `jsText`). Small moves each.
- **B7 (medium) Four plain 3D point types** (`Vec3`, `Point3`, `HairPoint`, `MarimbaPoint`, a private `KitSpot`):
  promote `Vec3` to `liveact`.
- **B8 (medium) Shared materials listed in the band** (`disposeOwn` misses the kit's `skin` and `wood`): each
  `*Materials` exposes `all`, or each instrument disposes its own.
- **B9 (medium) `StringPlayer.kt` (1,133 lines, `update` 448)**: the lap geometry to a common function with a spec,
  the idle hands to a helper file, the head looks to B2, the strumming hand its own piece (a bow beside it later).
- **B10 (medium) Member data spread** (`Life.PAIRS`, the visit table, Wucht's eyes in `LiveAct`): beside the eye
  contact or in the score; a flag on Wucht's sheet.
- Low: `Equipment` half used (`perHand` never read); the head sphere written twice; misleading names (`Notstrom` is
  the generic band, `Cast.strolls` and `Score.strolls`, `Entrance.kt` holds no `Entrance`, `ShadowEyes` under dress,
  `Member`'s KDoc on nothing); the skills' `rolls` offsets in three files; the eyes' glow per player; stroll spec
  fixtures repeated.
- Keep: plan plus player per instrument; the member sheets; skills as sealed data with exhaustive dispatch and common
  selection; `Strike.kt`; `band/hand` and `band/figure` in common; a new strummed guitar is one `StringDesign` value;
  the helpers convention.

## The camera, the lights and the wiring (W)

- **W1 (high) The camera's decisions in an 870-line jsMain class with no spec**, and three move vocabularies
  (`RoundKind`, `CueShot`, View's `Hand`) that have drifted (a film cannot ask for a circle or a flight). Move: a common
  sealed `CameraMoment` and pure functions giving the moment for a round and bar and for a film cue, with specs; a
  jsMain `Shots` turning a moment into a shot with one exhaustive `when`. Large, in two steps (rounds, then films and
  by hand).
- **W2 (high) Portraits and arcs follow the player, hand shots the instrument**: Rune on a guitar would get marimba
  portraits. Move: `portraitsOf(cast, plot)`, `arcsOf(cast, plot)` beside `handLooksOf`. ~150 lines.
- **W3 (high) The score is unpacked by hand twice** (`build()`, `change()`), and slips: Stage and Lights keep the first
  song's kick tag; `Notstrom.reseat` throws for another drummer, unchecked. Move: each part takes the `Score` at both
  moments; a scores spec that every score casts the same drummer until reseat can change it. Small.
- **W4 (high) `LiveAct.kt` (1,075 lines) is wiring plus five parts**: picture control (~250), frame pacing (~80,
  repeating apps/common's `FrameClock`), camera speed, the HUD (~80), look control (~155), the band's pose layers.
  Move: a common `FramePace` shared with apps/common, a `PictureControl` with a pure policy and a spec, the look keys
  from `LookGroup` (W6), ShadowEyes and Lacquer into the band, the pose layers into `Notstrom.pose`, a pure `hudText`.
  Target ~400 lines. Medium, mechanical.
- **W5 (medium) The plain model in jsMain pulls pure camera logic with it** (`looksOn`, `arcHasRoom`, `handLooksOf`,
  `Score.strolls`); step 1 free (`StagePlot` imports only kotlin.math), step 2 with B4.
- **W6 (medium) `LiveAct` keeps three lists `LookGroup` holds** (keys, flash and HUD lines; `around` has none). Loop
  over `LookGroup.all`. ~60 lines out.
- **W7 (medium) The lights have no sheet on the score**: one `LightPlan` for every song. A `LightSheet` data class on
  `Score`, its default today's behaviour.
- **W8 (medium) A new world is a new column across ~30 functions** (`WorldLight.blend`). One `WorldPalette` row per
  world, `WorldTime` as weights.
- **W9 (medium) Cycles**: lights and stage (a `world/` package, with the stage's reshaping), band and camera (a common
  `Venue.kt` for the total's place, `REVERSE`, `STADIUM`), band and hands (B6), camera and stage (`?shadowsonly`).
- **W10 (medium) Picture logic in a package called `sound`** (`Sharpness`, `CameraCut`, `Downshift`, plus top-level
  `Oversampling`, `PicturePreset`, `Picture`, `FrameCost`): a `picture/` package.
- **W11 (medium) `View.kt` (648 lines) holds five concerns**: the fog rule to `Stage.follow`, the stills tools to
  `camera/Stills.kt`, one `aim(shot)`.
- **W12 (medium) `NotstromApp.kt` (1,415 lines)**: the machine test to `MachineTest.kt`; the music start written twice
  to one `songMusic(...)`.
- Low: `LookPlan.kt` mostly `Rounds` (split), `Subject.kt` to `Placements.kt`, two `Orbit` classes; angles by index
  (an enum); four key listeners and no key list (a `ShowKey` enum with a spec); the scores listed three times; "scenery"
  meaning two things; renderer sizing written five times; `show.energy` as per-frame state; three wrong KDocs
  (`LiveAct`'s set-up order, `SongReading`, `View`'s keys); Wucht's eyes; `ShowClock` could be common; small homes.
- Keep: `Score` as data, one file per song; `Switch` as the one list; `CameraSheet`/`CameraFilm`; the small common
  camera helpers with specs; `LookPlan`'s `Chosen` and `CameraMemory`; `LightPlan` and `MOODS`; `LookGroup`;
  `SongChanges` and `Picture`; `frame()`'s spelled-out order; `showSwitches`; `meet/`'s pure layout.

## Where the moves belong

The plan these moves serve is KLANG-00479 (small building blocks to orchestrate a show per song): its section "The
worklist" files each finding under one of its steps (the maintainer, 2026-12-15). Step 3 there (one contract for a
member's pose: B2, B3, B5, B9) comes next.

## Suggested order (the reviewers')

1. The small ones that cut most at once: W3, W6, B3.
2. Where the band and the camera meet: B2 and W2 (one head layer, portraits by seat), B6, W9's `Venue.kt`.
3. The model to common: W5 step 1, B4, B7.
4. The hubs: W4 (`LiveAct`), B5 (`Notstrom`), B1 (the stroll's package).
5. The camera's moments, W1, in two steps.
6. W9's `world/` package and W10's `picture/` with the stage's reshaping (KLANG-00516).

## Acceptance

- Each move goes in as its own change, behaviour unchanged (stills the same, specs green), reviewed.
- The costs above shrink: a new instrument and a new camera move found by the compiler, not by memory.

## History

- 2026-12-15: created from the two structure reviews.
- 2026-12-15: each finding filed under a step of KLANG-00479, whose worklist this is (the maintainer).
