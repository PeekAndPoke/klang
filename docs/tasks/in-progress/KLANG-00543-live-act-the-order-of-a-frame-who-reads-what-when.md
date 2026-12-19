# KLANG-00543: Live act: the order of a frame, who reads what when

> **Status (2026-12-18): IN PROGRESS.** Topic 10 of the architecture round (KLANG-00534). Decided below ("The decision"); step 1 is built, and L5 is fixed (2026-12-19).
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- `LiveAct.frame()` and `Stage` call every part in turn; the order is in the code, not written down. Who reads a value
  another part has already changed this frame, and who reads last frame's, is implicit.

## Questions for the round

- The phases of a frame, named (for example: the time, the song's events, the decisions, the bodies, the world, the
  lights, the camera, the drawing), and what each may read and write.
- How it meets topic 6 (KLANG-00539) and the layers (topic 8, KLANG-00541).

## The decision (2026-12-18)

The maintainer, 2026-12-18, on the open questions of bucket A: "ok please go ahead then in the proposed order.
Should you encounter anything 'unforeseen' please let me know"; and earlier in the round: "Do not make it too
complicated please". So the coordinator decides within the plan.

**A frame has five phases, in today's order, each a named function of `LiveAct`:**

1. **time**: the show's time, the energy.
2. **band**: what the camera and the lights asked for a frame ago, the poses, the heads and eyes, what hangs on
   the pose, breath, hands.
3. **world**: the house, the stage's lights and lands, the band's glow, the shadows' eyes, the lacquer's room.
4. **camera**: the look, what follows the camera (sky, fence), the cut.
5. **housekeeping**: bench, pause, counting, the HUD. No change to the scene.

Then the drawing, which Kraft does.

**No machinery:** no phase objects, no registry of steps, no frame context handed round. The order is the order of
five calls, and the KDoc of `frame()` is the one place that says what each phase reads and writes and which values
it reads a frame late.

**The one-frame lags are kept and written down,** not removed: the band reads the camera's place, the falcon's call,
the glow's share and the shadow's reach a frame late (L1 to L4), since the camera must come after every body and
the bodies are posed before the lights. A frame's delay in a look or a glow is not seen. L6 (pixel size on the
frame it changes), L7 (the fog maps use the last shadow map) and L8 (the HUD's counts) are kept the same way.

**One lag is looked at on its own (step 2):** L5, the ground fog's sheets fade and sort by the camera's place of
the frame before. On a cut the camera jumps, so for one frame the sheets may stand as for the old place. If that is
so, the fog's camera part moves behind the camera's look (into what `Stage.follow()` does), which changes one frame
at a cut and nothing else.

**`Stage.light()` gets the same treatment where it is plain:** its parts in named functions in today's order; where
a part shares too many values with its neighbours to be cut out plainly, it stays and gets its phase's name as a
comment.

**No check is added:** the order is five calls in one function; the tests of a running show
(KLANG-00542) hold what it draws.

### Step 1, built (2026-12-18)

`LiveAct.frame()` is five calls: `keepTime`, `poseBand`, `lightWorld`, `placeCamera`, `housekeeping`; its KDoc lists
what each reads and writes and the lags L1 to L8, all of which hold today. In `Stage.light()` five parts are
functions of their own (`comeUpWithHouse`, `creep`, `fadeUnderworld`, `surround`, `skyAndCrowd`); the others share
too many values with their neighbours and carry their part's name as a comment. Every statement runs in the old
order (compared statement by statement by the worker and again by the reviewer). One blind review round, clean.

The fact sheet's section 5 is out of date in one line: `Stage.light`'s `dt` comes from the show's step since
KLANG-00542, not from the page's clock.

### L5, the facts (2026-12-18)

What the fog is at a place does not depend on the camera; only each sheet's fade (within 0.25 m of edge-on) and its
draw order do (`GroundFog.update`, the loop over the sheets). So a cut shows it wrong for one frame only when it
crosses a sheet's plane or lands close to one: to or from a very low camera (the floor fog's sheets, y 0.03 to
0.50), or to or from behind the mesh (the haze's sheets, z -6 to -10.2). The loop can move behind the camera's look
(called from `Stage.follow()`), about twenty lines; `ghostPull`, which the look reads, is not touched by it. Asked
of the maintainer, 2026-12-18: fix or keep.

Fixed, 2026-12-19 (the maintainer: "if we can fix it easily do it, otherwise not that important"): the loop is
`GroundFog.follow(camera)`, called from `Stage.follow()`; `GroundFog.update` keeps the lamps and the maps.

## Fact sheet for the round (2026-12-17): one frame as the code runs it today

Read from the code by an Opus worker for the round; a line marked UNVERIFIED was not read. Lines are as of
commit d800eb67c.

Paths are relative to `klangviz/src/jsMain/kotlin/liveact/` unless marked. Kraft is read from `/opt/dev/peekandpoke/ultra` (0.120); Klang pins 0.119, so whether 0.119 behaves the same is UNVERIFIED. three.js is r186, read in `.build-claude/_root/js/node_modules/three/build/three.module.js`.

### 0. Who drives a frame
- Kraft's `RenderLoop.frame` calls `onFrame`, then `r.render(scene, camera)` unconditionally (ultra `kraft/addons/threejs/src/jsMain/kotlin/ThreeJsComponent.kt:192-193`). So the main render runs after `LiveAct.frame()`, even when `frame()` returns early.
- `onFrame = { frame() }` is at LiveAct.kt:545. Kraft's `deltaMs`/`elapsedMs` are ignored by the live act.
- Before the show, `Stage.prepare()` runs on its own `awaitAnimationFrame` coroutine, not the Kraft loop (LiveAct.kt:619-622; Stage.kt:949). There, Toolbox bands are rendered (Toolbox.kt:140) and `Fence.warm` compiles shaders.

### 1. The steps of a frame (`LiveAct.frame()`, LiveAct.kt:725)

**A. Time**
- :728 `cost.begin()`: wall clock, GPU timer query (FrameCost.kt:47).
- :730 `t = clock.showTime()`: reads the transport time, or the page clock during walk-in or between songs (ShowClock.kt:169-218).
- :731, :735 `show.energy = show.energyAt(t)`. :733 writes `lastT`, which the host's `SongChanges` reads (:715).

**B. Band decisions and pose**
- :737 `band.falcon = view.calls(t)`. Reads Choreography `falconry`/`retreated` (Choreography.kt:308), which are written inside `View.look` (Choreography.kt:554-559): last frame's (lag L1).
- :739 `band.glow(WorldLight.glowShare(stage.world))`. Reads `stage.world`, written at Stage.kt:704 (lag L2). Writes `glow` on hands, strings, marimba, trumpet, drums (Notstrom.kt:814-827).
- :741 `band.frontwoman.reach = stage.shadowReach`. Written at Stage.kt:701 (lag L3).
- :742 `band.play(t)` (Notstrom.kt:829). Writes every rig's root and bones: walk-ins, strings, marimba, drummer, then the frontwoman last, then swap and ease.
  - Looks aim at `viewer` via `LookPlaces(camera = viewer)` (Notstrom.kt:377). `viewer` is written at LiveAct.kt:812 (lag L4).
  - Looks at the other members' eyes read rigs posed earlier in this call.
- :747 `eyeContact(...)`: calls `rig.update()`, reads `eyesAt`, turns heads (band/figure/Life.kt:39-92).
- :760 `eyesWarm` (writes eye colour); :761 `eyesWaver`.
- :764 `band.afterPose(t)`: string players, drummer, snakes (ShadowHair), hair tails (Notstrom.kt:783-799).
- :765 `breathing(...)`: widens bones.
- :767 `band.placeHands(t)`: finger meshes on the final pose.

**C. Lights and world (`stage.light`)**
- :768 `house = clock.houseAt()`: page clock; in a show that opens it advances state each call (ShowClock.kt:230-266).
- :770 `stage.light(t, house, waiting)` (Stage.kt:650-866), in order:
  - :651-656 own `dt`.
  - :658 `lights.frontAt`.
  - :661 writes `glow`.
  - :673-686 scenery queue, `WorldVisits`, `worldCourse.follow`.
  - :689 ambient.
  - :694-701 `ghostCreep`/`ghostNear`, `lights.approach` (moves the front lamp's z and angle), `shadowReach`.
  - :703-704 write `front`, `world`.
  - :706 riser.
  - :717 `backdrop.follow` (SceneryManager).
  - :720 floor `edge`.
  - :722-724 wall/fence world.
  - :727 `lights.mood`; :728 `lights.shine`, which sets each lamp's `shadow.autoUpdate` (Lights.kt:314).
  - :735-771 with the fence: sun; `fence.beyond`, which sets `silhouetteFrom` and `frontShadowMatrix` (Fence.kt:568-585); `fence.vista`, which calls `far.need(...)` (Fence.kt:654).
  - :784 `groundFog.clearings`: front shadow depth texture and matrix; lamp position copied (GroundFog.kt:265-287).
  - :796 `lights.keepFrontShadow`.
  - :799-800 `groundFog.yieldTo`; `groundFog.update(t, lamps, camera)`. This reads `camera.position` for sheet alpha and draw order (GroundFog.kt:332-346; lag L5) and renders the fog maps (pass P1).
  - :803-805 underworld fade, then `mirror.underworld`.
  - :811-843 `AroundCourse`, `aroundSwap`, `around.light`.
  - :845 `sky.update(ratio = renderer.getPixelRatio())` (lag L6).
  - :849 `crowd.update(height = renderer.domElement.height, ...)` (lag L6).
- :773 `glow.dim(stage.glow)`: band emissive levels (BandGlow.kt:63).
- :775-787 `?eyes=shadow`: `ShadowEyes.update` reads `stage.front`, `frontLamp`, `shadowsAt`, `ghosts`, `world`, `screen` (all this frame) and Sirene's head `matrixWorld` (forced update, ShadowEyes.kt:245). It has its own `dt` (ShadowEyes.kt:238-240).
- :789 `lacquer.light(house, world)`: may re-render its room (pass P2).

**D. Camera**
- :790 `view.look(t, back = stage.ghostPull, falconer = frontwoman != null)`.
  - `ghostPull` reads `ghostNear` from this frame (Stage.kt:286).
  - `place(t)` reads rigs posed this frame (View.kt:411ff); Choreography reads her root position (Choreography.kt:534).
  - Writes camera position and fov, Choreography state, and `scene.fog.near/far` (View.kt:246-249).
- :791 `stage.follow()`: sky and fence `PlaceBand` move to the camera position (Stage.kt:869-872).
- :792-815 cut detection. Reads `viewer`, `lastFov`, `cameraAt`. Sharpness may call `sample()`, i.e. `setPixelRatio` and `setSize` (:1140-1155). Writes `viewer`, `lastFov`, `cameraAt`.

**E. Bookkeeping, no scene changes**
- :817-823 bench step: can change fog, shadows, reflections, look and pixels mid-frame (:959-973).
- :825-831 hidden page: return.
- :833-846 pause: return.
- :855-878 every 500 ms: fps, `cost.read`, `sharpness.judge` (then `sample()`), downshift (then `oversample`).
- :881-938 HUD every 100 ms. In a bench run it returns at :898.
- :941 `renderer.info.reset()`; :943-948 `frames++`, `__ready`.

**F. Render**: Kraft `r.render(scene, camera)`. Section 4 lists what runs inside it.

### 2. One-frame lags (both sides read)
- **L1. Falcon arm.** Read: LiveAct.kt:737, via Choreography.kt:308. Written: Choreography.kt:554-559, inside `View.look` at LiveAct.kt:790.
- **L2. Glow share from `stage.world`.** Read: LiveAct.kt:739. Written: Stage.kt:704. The comment at :738 states the lag.
- **L3. Frontwoman reach.** Read: LiveAct.kt:741. Written: Stage.kt:701. The comment at :740 states the lag.
- **L4. Where band looks aim at the camera.** Read: Notstrom.kt:377 (inside `play` at LiveAct.kt:742). Written: LiveAct.kt:812, after `look`. The class KDoc (LiveAct.kt:124) states it.
- **L5. Ground fog sheets fade and order from the camera position.** Read: GroundFog.kt:332-346, called at Stage.kt:800 (LiveAct.kt:770). The camera moves later, at LiveAct.kt:790. Not commented.
- **L6. Pixel size.**
  - Read: `crowd.update` (`domElement.height`, Stage.kt:851) and `sky.update` (`getPixelRatio`, Stage.kt:845).
  - Written: `sample()` at LiveAct.kt:802, :868 and via `oversample`/bench, which run later in the frame.
  - So on a frame where the pixels change, the crowd and sky use the old size. Not commented.
- **L7. Ground fog maps use last frame's front shadow map.**
  - The fog maps are rendered at Stage.kt:800 from `uFrontShadow`/`frontShadowMatrix` (GroundFog.kt:279-283).
  - three.js redraws shadow maps only in the main render (three.module.js `render`, `shadowMap.render` after `scene.onBeforeRender`).
  - The lamp position is this frame's (`approach` at Stage.kt:700), so map and position are mixed. KDoc GroundFog.kt:261 states "as the frame before drew it".
- **L8. HUD draw counts mix two frames.** The HUD at LiveAct.kt:885 reads `info.render` after this frame's fog and lacquer passes but before this frame's main render, so it shows last frame's main render plus this frame's in-frame passes (comment :587-590).

### 3. Order held only by line position
- **LiveAct.kt:736-741**: falcon and glow "before [play]" (Notstrom.kt:387, :812).
- **LiveAct.kt:762-764**: `afterPose` after every head turn, before breath.
- **:765**: breath last (class KDoc :119-121).
- **:766-767**: hands after breath.
- **:771-773**: `glow.dim` after every band glow is set and before ShadowEyes.
- **:774-787**: ShadowEyes after the eye glow (ShadowEyes.kt:226).
- **:790**: `look` "after everything that moves a figure" (View.kt:239).
- **:791**: `follow` once the camera stands (Stage.kt:868; NightSky.kt:126-127).
- **:812**: `viewer` copied after `look` (feeds L4).
- **Notstrom.kt:930-931**: frontwoman posed last; her looks read the others' eyes as posed this frame.
- **Stage.kt:726-728**: `mood` before `shine` ("the mood first").
- **Stage.kt:796, Lights.kt:242**: `keepFrontShadow` after `shine`.
- **Stage.kt:92**: `front`, `frontLamp`, `shadowsAt` only valid "after [light]".
- **Stage.kt:735-740 to Fence.kt:584**: `fence.beyond` arms `silhouetteFrom` before the render consumes it (Fence.kt:591-596).
- **Stage.kt:741-760 to Fence.kt:654**: `far.need` set before the render.
- **eyeContact** calls `rig.update()` before `eyesAt` (Life.kt:67-71).
- **Life.kt:26-28**: eye contact, waver and breath "in this order".

### 4. Render passes in a frame, in order
In `frame()`:
- **P1. Ground fog maps.** Target: `Maps.picture`, half float. Scene: `filler`. Camera: the stage camera, irrelevant. GroundFog.kt:441-450, called from Stage.kt:800. Skipped when `present <= 0` (a land fully open; GroundFog.kt:350) or `maps == null` (no half floats or that quality). Once per frame per fog in use.
- **P2. Lacquer room.** CubeCamera `eye.update` plus PMREM `fromCubemap` (Lacquer.kt:267-270). Only with `?skin=lacquer`, and only when the sun colour changed by at least `ROOM_STEP` and at least 120 ms (wall clock) have passed since the last redraw, or it has differed for at least 500 ms (Lacquer.kt:236-252, :346-349). Spread over time.

In Kraft's `r.render(scene, camera)` (three r186 order):
- **P3. `scene.onBeforeRender` to `FarScene.before`.** Target: a land picture sized like the current target. Scene and camera: the far scene, with the matrices copied from the eye. Fence.kt:395-398, FarScene.kt:149-194. Skipped when `!needed` (Fence.kt:654). Only with the fence; `onAfterRender` to `far.after`.
- **P4. Shadow maps.** `shadowMap.render`, after `scene.onBeforeRender` (three.module.js render +101). Per lamp, by `light.shadow.autoUpdate`: Lights.kt:314 skips a lamp that is dark or has no map; Lights.kt:247 forces the front lamp's.
- **P5. Mirror floor** (floor `onBeforeRender`, MirrorFloor.kt:262, :292-357):
  - Skipped when the camera is below y 0.01 (:297), when the mirroring area is not in view (:302), or when the mirror is not worn.
  - Before drawing it hides the sky, around-far, (wall only) the ground fog, and calls `mirrorDrawing(true)` for ShadowEyes (Stage.kt:575-585). It sets `renderer.shadowMap.autoUpdate = false`.
  - Renders `scene` with the `mirrored` camera into `target`, then `widthsScene` into the blur target.
  - The nested scene render fires P3 again for the mirror's own land picture (FarScene.kt:40-42, its `drawing` stack).
- **P6. Fence silhouette** (back mesh `onBeforeRender` to `makeSilhouette`, Fence.kt:367, :591-612; ShadowSilhouette.kt:149-195). One pass into `heldPicture`; with ghosts, five more (body and aura blurs).
  - At most once a frame: `silhouetteFrom` is cleared on first use. It fires in whichever render draws the back mesh first, the mirror's or the screen's (which is first is UNVERIFIED; it depends on three's opaque sort).
  - Skipped when the beyond share is 0 and no land is shaded.
- **P7. Main scene to the screen.** No post-processing: no EffectComposer or Pass anywhere in liveact. Tone mapping is on the renderer.

Pre-show only: Toolbox nebula bands (Toolbox.kt:126-190), Peaks outline bake, once (Peaks.kt:93-106, triggered via `FarScene.before` to `land.prepare`, so it can also land in the first frame a land is needed), `Fence.warm`.

### 5. Which time each step uses
- **Show time `t`**: `energyAt`, `view.calls`, `band.play` and every pose layer, `afterPose`, `placeHands`, `lights.frontAt`/`mood`/`shine`/`sun`, the scenery queue and `WorldVisits`, `sinceKick`, `fence.vista`, `groundFog.update`, `AroundCourse`, `sky.update`, `crowd.update(t, beat)`, `view.look`.
- **Deltas from `t` differences**: hair tails (HangingTail.kt:280-305), ShadowHair (ShadowHair.kt:136), Approach (camera/Approach.kt:50), the falcon hold (Notstrom.kt:830-836).
- **Page clock `dt` from `performance.now`**:
  - `Stage.light`'s `dt`, clamped to 0..0.25 s (Stage.kt:651-656). It drives `worldCourse.follow`, `ghostCreep`/`ghostEase`, `backdrop.follow`, `opening`, `clearing`, `underworldFade`, `aroundSwap`, `crowd.update(dt)`.
  - `ShadowEyes.update`'s own `dt` (ShadowEyes.kt:238-240).
  - Camera speed for cut detection (LiveAct.kt:793-794).
- **Page clock, directly**:
  - `ShowClock.houseAt` and `risingHouse` (ShowClock.kt:240, :259-262).
  - `showTime` during walk-in or between songs, and without a transport (ShowClock.kt:176, :199, :210).
  - Lacquer room rate limit (Lacquer.kt:239).
  - FrameCost, fps, HUD, pause and hidden-page checks (LiveAct.kt:817-881).
- **Transport time**: `songAt + transport.time` (ShowClock.kt:204; AudioFileTransport.kt:27 is `audio.currentTime`).

### 6. Open questions (UNVERIFIED)
- Whether Kraft 0.119 (the version pinned) has the same `onFrame`-then-`render` order as ultra 0.120's `ThreeJsComponent.kt:192-193`.
- Whether P6 runs in the mirror's render or the screen's in a given frame (depends on three's opaque sort of floor vs back mesh).
- `frontShadowMatrix.value = shadow.matrix` (Fence.kt:582, GroundFog.kt:281) holds three's own Matrix4 by reference. I infer, but did not read in three, that `LightShadow.updateMatrices` updates it in place during P4. If so, the fence reads this frame's matrix while the fog maps (P1) read last frame's.
- Whether any material in the scene is transmissive (which would add three's transmission pass); not searched.
- Whether `scene.fog`, which `View.look` sets, is the `distance` fog `Stage.light` colours (Stage.kt:130-131); not traced.
- The timing of host-driven `LiveAct.change` (song change via `SongChanges.take`) relative to a frame. It runs outside `frame()` and reads `lastT`.

## History

- 2026-12-16: created.
- 2026-12-17: the fact sheet for the round: the steps of a frame, eight one-frame lags, the order held by line position, the render passes.
- 2026-12-18: decided: five named phases in today's order, the lags written down, L5 looked at on its own.
- 2026-12-18: IN PROGRESS.
- 2026-12-18: step 1 built: five phases as functions, the lags in one KDoc; the facts on L5.
