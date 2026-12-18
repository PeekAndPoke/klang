# KLANG-00539: Live act: how vistas talk to the theatre, references or a message bus

> **Status (2026-12-18): DONE.** Topic 6 of the architecture round (KLANG-00534). Decided and built below ("The decision").
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "How do vistas communicate with the theater. Do they hold a reference to the theater or
should we go more decoupled and implement something like a message-bus for the communication between different
parts."

## What is there today

- Nothing holds a reference to its neighbour. Everything is pulled once a frame as a function of time: `Stage` asks
  the `SceneryManager` for its frame and hands the values on as parameters (the crowd's `burning`, the lamps'
  `screen`), the lights' plan is asked by time, the band reads the song.
- `SceneryManager` is the one authority for the scenery (`klangviz/ref/scenery.md`, "Who decides"): whatever wants a
  look that needs the scenery asks it and gets only what the scenery offers.
- That keeps any moment drawable without playing up to it (the stills, `?t=`).

## Questions for the round

- References, a bus, or the pull as now made explicit: each part publishes what it offers this frame, each part
  reads what it needs; or events (`CrystalsOn(at)`) on a bus that parts subscribe to.
- A bus and time: events are things that happen at a moment; a part that joins later, or a jump in time, must still
  know the state. Events with times on them, kept in a timeline that can be asked for any moment, keep seeking; a
  bus of fire-and-forget messages loses it.
- Order and loops within a frame: who reads what another wrote this frame, and how a cycle (the lights wait for the
  scenery, which waits for the lights) is ruled out.
- Debugging: a bus is hard to follow; a list of what each part read and wrote per frame could make it visible.
- Shared with topic 7 (KLANG-00540): the music analyzer as the first publisher.

## The decision (2026-12-18)

The maintainer, 2026-12-18, on the open questions of bucket A: "ok please go ahead then in the proposed order.
Should you encounter anything 'unforeseen' please let me know". The coordinator's proposal had been: no message bus,
one data sheet per land.

**No bus, and no references between a land and the theatre.** The pull stays as the fact sheet found it: once a
frame the stage asks the `SceneryManager` for its `SceneryFrame` and hands the values on as arguments. A bus would
lose what the pull gives for nothing: any moment can be drawn without playing up to it, the order within a frame is
the order of the calls (KLANG-00543), and what a part was told is read in one function, `Stage.light()`.

**What a land is, is said in one place: its line of `VistaLook`.** The sheet had nearly everything already (its
word, its program's kind, what stands round the audience, what it offers, what burns in the theatre). The two
questions about one particular land that were still asked elsewhere moved onto it: `floorEdge` (which edge the
theatre's floor has, until now a `when` beside the shaders) and `goneInThickFog` (whether thick fog hides the land
whole so it need not be worked out, until now `look == VistaLook.Forest` in the fence). What stays outside the sheet
is what cannot be data in common code: which class draws the land (`FarScene`), and the shapes beside the stage
(`PlaceShapes`).

**What the theatre's constants are to a land** (the moon's place, the tiers, the stairs: rows 22 and 27) stays an
import of a constant; the layers allow it (`stage` reads `theatre`, KLANG-00541).

**Left to bucket C** (the vista framework, KLANG-00537): what every land's class implements and may do. And one
thing seen here for the performance work (KLANG-00551): only the wood is not worked out behind thick fog; the
maintainer's note from the Mac mini (a land still drawn while the shadows and ghosts are worked out) is the same
question for the other lands, whose band round the eye keeps its shape in the fog today.

**Built, 2026-12-18:** the two properties on `VistaLook`, their two readers changed; nothing seen changes (the same
values at the same places).

## Fact sheet for the round (2026-12-17): how the lands and the theatre talk today

Read from the code by an Opus worker for the round; a line marked UNVERIFIED was not read. Lines are as of
commit d800eb67c.

Paths are relative to `klangviz/src/`. `S` = `jsMain/kotlin/liveact/stage/Stage.kt`, `F` = `.../stage/Fence.kt`, `SM` = `commonMain/.../stage/Scenery.kt`, `VL` = `commonMain/.../stage/VistaLook.kt`.

**The one route.** A land has no reference to the theatre, and the theatre has none to a land. `Stage` owns everything: `backdrop = SceneryManager()` (S:195), `aroundSwap` (S:196), `sceneryQueue` (S:219), `fence`, `around`, `mirror`, `crowd`, `sky`. Every frame, `Stage.light()` (S:650-866) pulls the `SceneryFrame` and pushes its values as call arguments to each part. Underneath, the values travel through **shared three.js uniform objects**: one `landUniforms` map (F:376-389) is handed to `PlaceBand` and `FarScene` and every `FarLand`, and theatre uniforms are shared by constructor.

**Not a pure function of t.** `SceneryManager.follow(chosen, shadows, dt)` (SM:104), `VistaOpening` (VL:110), `VistaVeil` (VL:246), `AroundSwap` (VL:360) and `TheatreLightsFade` (`Crowd.kt:65`) all step state by `dt`. That `dt` comes from the page clock, `performance.now()` (S:651-656), not from show time. A first frame snaps straight to its target (the `first` / `started` flags).

### a/b. The crossing points

| # | Site (file:line) | What crosses | Direction | How | When |
|---|---|---|---|---|---|
| 1 | S:717 `backdrop.follow(chosen = variants.vista, shadows = held, dt)` | the chosen land, and the shadows' wish `held = max(front lamp level, ghostShare(world))` (S:714) | lights/world -> scenery | direct call, argument | per frame, only while the fence stands |
| 2 | SM:120-129 -> `SceneryFrame` (SM:46) | `shown`, `next`, `open`, `veil`, `screen`, `fence`, `surroundings`, `offers` | scenery -> Stage | return value, also kept in `backdrop.frame` | per frame |
| 3 | S:859-863 -> `crowd.update(burning = backdrop.frame.shown.lights)` | `TheatreLights` (Fire or BlueCrystals), from `VL:85-89` | land -> theatre (torches to crystals) | argument; Crowd fades it (`burnt.follow`, Crowd.kt:178) and passes it to `StoneTheatre.lights(fade)` (Crowd.kt:180, StoneTheatre.kt:179-188) | per frame |
| 4 | StoneTheatre.kt:113, 130 `uCrystal`; `uFireHue` | crystal share and hue, read in GLSL `lightsTint` / `lightsAlive` (StoneTheatre.kt:70-79) | theatre-internal | shared uniform; `Water` gets the same uniform objects by constructor (StoneTheatre.kt:171, Water.kt:49, 74) | per frame |
| 5 | `lightsTint` users: StoneTheatre.kt:566, 592, 697; Water.kt:317 (also `uCrystal` at Water.kt:292, 323) | the fire/crystal tint on stone, polish, tunnels and pond | theatre-internal | GLSL | per pixel |
| 6 | S:720 `edge.value = floorEdge(behind.shown)` (`_vista_painting.kt:61`) | where the theatre floor ends, per land | land -> floor and mirror | one shared uniform object `edge` (S:119), given to the floor's patch (S:351) and to `MirrorFloor(floorEdge = edge)` (S:572, MirrorFloor.kt:210, 223) | per frame |
| 7 | S:724 `fence.world(screen = behind.screen)` -> `uScreen` (F:537), deep ghost glow `* screen` (F:545) | `screen` | scenery -> wall shader, ghosts | argument, then uniform | per frame |
| 8 | S:741 `fence.presence(behind.fence)` | how far the fence and posts stand | scenery -> fence | argument | per frame |
| 9 | S:749-762 `fence.vista(look, open, shade = FrontFade.level(front) * behind.screen, t, sky = skyLight, veil, level = glow)` | land kind, opening, the band's shade, time, theatre sky colours, fog (veil), house level | Stage -> land | argument; F:643-673 writes `uVista`, `uOpen`, `uVeil`, `uVistaLevel`, `uVistaTime`, `uVistaMist`, `uSkyLow`/`uSkyHigh`, `uWoodEyes` into `landUniforms`; `programFor(kind)` (F:657) | per frame |
| 10 | F:645 `Vista.mist(made)` (VL:288) | the land's mist taken from the theatre sky's horizon (`SkyLight.at(world)`, S:731, only with `TheatreLook.Tiers`; otherwise `AS_MADE`, F:681) | theatre sky / time of day -> land | function plus uniform | per frame |
| 11 | S:735-739 `fence.light(sun = sunColor, level, size, height)` -> `uSunGlow`, `uSunAt`, `uSunSize` | sun colour and height for the time of day | lights/world -> land | argument, then the shared `landUniforms` | per frame |
| 12 | `landUniforms` (F:376-389) | no lamp uniform is in the list; `FarScene` draws its own `Scene` with no lights (FarScene.kt:69). So "lit by the lamps" (scenery.md) is UNVERIFIED and looks false for FarLand things | n/a | n/a | n/a |
| 13 | S:740 `fence.beyond(front = lights.front, share = beyond)`, where `beyond = ... * behind.screen` (S:732) | the front lamp's shadow map and how far the cold world shows | lights -> wall; scenery gates it | argument; F:568-585 reads `lamp.shadow.map.depthTexture` | per frame |
| 14 | S:796 `lights.keepFrontShadow(read = ...)` built from `behind.open`, `behind.screen` and `landOpen` | whether the front lamp's shadow map keeps updating | scenery -> lights | direct call | per frame |
| 15 | S:696 `ghostCreep(coming = ... && backdrop.frame.offers.screen)` | whether the ghosts may creep (it moves the front lamp, S:700) | scenery -> world/lights | reads last frame's `backdrop.frame` | per frame |
| 16 | S:272-273 `ghosts` getter (uses `landShown >= 1.0` and `screen`); S:279-280 `screen` getter (`backdrop.frame.screen`) | ghost share and the screen | scenery -> band | public getters, read by `LiveAct.kt:782, 784` into `ShadowEyes.update(ghosts, screen)` (ShadowEyes.kt:255, 259) | per frame |
| 17 | S:788-790 `landShown = landOpen` | how far the land is open | scenery -> Stage state | private var | per frame |
| 18 | S:799 `groundFog?.yieldTo(landOpen)` (GroundFog.kt:378) | the haze behind the fence gives way to the land | scenery -> fog | direct call | per frame |
| 19 | S:811-833 `AroundCourse` against `behind.shown.around` / `behind.next.around` (VL:23 `around`), `behind.surroundings` | which surrounding stands round the audience, and its fade | land -> Around | `aroundSwap.hold` / `follow`, then `around.light(moment...)` (S:837) | per frame |
| 20 | S:842 `around.yieldTo(landOpen)` (Around.kt:156) | the shapes beside the stage give way to the land | scenery -> Around | direct call | per frame |
| 21 | F:650 `band.show(...)` (PlaceBand, the land round the audience); F:654 `far.need(...)`; F:655 `shapes.show(look)` | whether the far pass and the ring of land round the audience draw | land -> sky edge | direct calls | per frame |
| 22 | PlaceBand.kt:60 `renderOrder = NightSky.ORDER + 1`; PlaceBand.kt:113-160 (the forest paints its sky all round, with the moon at `Sky.MOON` and `NightSky.PATCH`, PlaceBand:136-149) | the sky's edge: the land is drawn over the night sky, mixed by cover and `uVeil` | the land reads theatre constants | compile-time constants into GLSL | once (shader) / per pixel |
| 23 | Fence.kt:394-398 `scene.onBeforeRender` / `onAfterRender` -> `FarScene.before(eye = camera, target)` (FarScene.kt:149-195, copies the eye's matrices, FarScene:167-178) | the camera of each render: the screen's and the mirror's | camera -> land; the mirror floor gets the land reflected this way | three.js hook on the shared stage `Scene` | per render (twice a frame with a mirror) |
| 24 | S:575-584 MirrorFloor `hide` lambda: `sky.hide`, `around.hideFar`, `groundFog.hide`, `mirrorDrawing` (set in LiveAct.kt:609 to `ShadowEyes.inMirror`) | what the mirror leaves out | mirror -> sky, around, fog, band | callback | per mirror render |
| 25 | S:871 `fence.follow(camera)` -> `PlaceBand.follow` (PlaceBand.kt:88) | camera position | camera -> land | direct call | per frame |
| 26 | `_around_painting.kt:8, 260` `camera.REVERSE`; S:288 `TOTAL_FROM.z` (inside `ghostPull`, which `View.look(back = ...)` reads, LiveAct.kt:790) | camera constants | stage reads camera | import of a constant | once (constant) |
| 27 | Land shaders reading the theatre: `_vista_space.kt:92, 138` `Sky.MOON`; `_vista_space.kt:204` `TheatreTiers.LOWER`; `Wood.kt:267`, `_around_painting.kt:999` `TheatreTiers.lowerStairs`; `_around_painting.kt:263` `Sky.MOON`; F:694 `END_X = TheatreTiers.TOP` | moon direction, tiers and stairs geometry | land reads theatre | constants, either in GLSL or in Kotlin | once |
| 28 | LiveAct.kt:240, 606 `stage.handScenery(score.scenery, from)` -> `SceneryQueue.hand` (S:230); `sceneryQueue.at(t, seed)` (S:673) gates on `WorldVisits.clear` | the song's world visits (ghosts, glow) | score -> stage/world | direct call | once per song; read per frame |
| 29 | S:673-686 `WorldVisits.visitAt` / `light` -> `worldCourse.follow` | time of day (`world = day / ghosts / glow`). It reads nothing of the land; the land reads it through rows 9-11 | world -> stage | function of t and seed, then `dt` easing | per frame |
| 30 | LiveAct.kt:1025, 1038 `stage.turn(variants)` -> `Stage.vista(to)` (S:468) | the chosen land (key `b`, bench, look flip) | LiveAct -> Stage | direct call | on a key press or a bench step |
| 31 | LiveAct.kt:638 -> S:890 -> F:615 -> FarScene `standStatue` | the desert statue's geometry | LiveAct -> land | call chain | once |
| 32 | S:949-952 `prepare()` -> `fence.warm(...)` | compiles every land program ahead (F:678 `PROGRAMS`) | Stage -> land | direct call | during load, a piece per frame |
| 33 | Camera package -> land | nothing: no read of vista or scenery in `camera/`. The camera's only theatre read is `Sky.MOON` (Choreography.kt:361) | none | none | none |
| 34 | A land asking the camera for anything | none found | none | none | none |
| 35 | The band asking the land | only through `stage.screen` and `stage.ghosts` (row 16). `band.falcon` and `reach` read `stage.shadowReach` and `stage.world` (LiveAct.kt:739-741); those are world values, not land values | none | none | none |
| 36 | Global mutable state | `band/dress/Pattern.kt:29` `var dressLevel` (a shared uniform behind a top-level var), written by S:725 from the front lamp's level. Not land-related | stage -> band | global | per frame |

### c. The kinds of messages that exist today

| Kind | Sender | Listeners | Sites |
|---|---|---|---|
| The choice of land (`VistaLook`) | LiveAct (`turn` / `vista`), switches, bench | Stage -> SceneryManager | 3 (S:468, S:717, LiveAct.kt:1025/1038) |
| SceneryFrame values: open, veil, screen, fence, surroundings, shown/next | SceneryManager | Fence, Crowd, Around, AroundSwap, GroundFog, Lights, floor and mirror edge, ShadowEyes (via LiveAct) | about 14 (S:696, 717, 720, 724, 732, 741, 746-762, 788, 794-799, 812-842, 859; LiveAct.kt:782, 784) |
| What the land is, as data (`VistaLook.lights`, `.around`, `.offers`, `.kind`, `floorEdge`) | VistaLook enum `when`s (VL:75-89, `_vista_painting.kt:61`) | Crowd (torches), Around, SceneryManager, Fence programs, floor | 5 |
| The shadows' wish (lamp and world -> scenery) | Stage from lights/world | SceneryManager | 1 (S:717) |
| Time of day, sun and sky colours -> land | Lights / WorldLight / SkyLight via Stage | Fence `landUniforms` (mist, sky, sun) | 3 (S:735-739, S:750-760, F:645) |
| Camera -> land | three.js render hook; `Stage.follow` | FarScene, PlaceBand | 2 (F:395, S:871) |
| Fixed geometry and constants (moon, tiers, stairs, REVERSE, TOTAL_FROM, NightSky.ORDER) | theatre / camera packages | land shaders, Stage | 9 (row 27 list, PlaceBand:60/142, _around:260, S:288) |
| Scenery offered per song (`SceneSkill`) | Score via LiveAct | SceneryQueue -> WorldVisits | 2 calls, read per frame |
| Mirror-render hide callback | MirrorFloor | NightSky, Around, GroundFog, ShadowEyes | 1 lambda (S:575), 4 targets |
| Fire to crystal fade (inside the theatre) | Crowd | StoneTheatre, Water (shared uniforms) | 1 call (Crowd.kt:180), 4 GLSL users |

## History

- 2026-12-16: created from the maintainer's question.
- 2026-12-17: the fact sheet for the round: every crossing between a land and the theatre, and the kinds of messages there are.
- 2026-12-18: decided (no bus; the pull stays; the land's sheet is `VistaLook`) and built.
- 2026-12-18: DONE.
