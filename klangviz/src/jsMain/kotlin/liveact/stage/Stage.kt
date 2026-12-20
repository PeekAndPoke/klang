/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Follower
import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.ShowStep
import io.peekandpoke.klang.viz.liveact.sound.WaveTrail
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.dress.dressLevel
import io.peekandpoke.klang.viz.liveact.lights.FrontFade
import io.peekandpoke.klang.viz.liveact.lights.FrontLight
import io.peekandpoke.klang.viz.liveact.lights.GhostLight
import io.peekandpoke.klang.viz.liveact.lights.LightTrials
import io.peekandpoke.klang.viz.liveact.lights.Lights
import io.peekandpoke.klang.viz.liveact.lights.SceneSkill
import io.peekandpoke.klang.viz.liveact.lights.ShadowQuality
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
import io.peekandpoke.klang.viz.liveact.lights.SkyLight
import io.peekandpoke.klang.viz.liveact.lights.WorldCourse
import io.peekandpoke.klang.viz.liveact.lights.WorldFade
import io.peekandpoke.klang.viz.liveact.lights.WorldLight
import io.peekandpoke.klang.viz.liveact.lights.WorldLook
import io.peekandpoke.klang.viz.liveact.lights.WorldTime
import io.peekandpoke.klang.viz.liveact.lights.WorldVisits
import io.peekandpoke.klang.viz.liveact.measures.STAGE_FAR
import io.peekandpoke.klang.viz.liveact.measures.TOTAL_FROM
import io.peekandpoke.klang.viz.liveact.theatre.Crowd
import io.peekandpoke.klang.viz.liveact.theatre.NightSky
import io.peekandpoke.klang.viz.liveact.theatre.TheatreLights
import io.peekandpoke.klang.viz.liveact.theatre.TheatreLook
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.CompiledShader
import io.peekandpoke.klang.workshop.threejs.ShadowMapType
import io.peekandpoke.klang.workshop.threejs.ToneMapping
import io.peekandpoke.klang.workshop.threejs.createCircleGeometry
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.createFog
import io.peekandpoke.klang.workshop.threejs.depthWrite
import io.peekandpoke.klang.workshop.threejs.fog
import io.peekandpoke.klang.workshop.threejs.getPixelRatio
import io.peekandpoke.klang.workshop.threejs.getWorldPosition
import io.peekandpoke.klang.workshop.threejs.map
import io.peekandpoke.klang.workshop.threejs.onBeforeCompile
import io.peekandpoke.klang.workshop.threejs.scale
import io.peekandpoke.klang.workshop.threejs.set
import io.peekandpoke.klang.workshop.threejs.toneMapping
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.CanvasTexture
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// The stage: floor, the wall behind it, the lamps, the drummer's riser. Nothing here knows the band.

/**
 * The stage, built into [scene]: floor, the wall behind, the lamps ([Lights]), the drummer's [riser], the crowd's
 * lights, the night sky and the fog on the floor; with `?stage=mesh` ([StageLook.Mesh]) a wire-mesh [Fence] in place
 * of the wall, with the sun behind the drummer, and the fog as a haze behind the mesh; with `?floor=mirror`
 * ([FloorLook.Mirror]) the floor as polished stone that mirrors the stage ([MirrorFloor]); with `?haze=parts`
 * ([HazeLook.Parts]) the haze behind the fence gives way to the band's shadows; with `?world=night` ([WorldLook]) the
 * time of day of the two worlds drives the lamps, the sun, the haze and, behind the fence, the cold world seen through
 * the band's shadows ([WorldLight]), and by night the lamps' light on the wall and the fence leans cold ([WallLean]);
 * with `?opening=ember` the show opens in that world before its song, and turns slowly to its own when the song begins
 * ([WorldCourse]); with `?underworld=on` ([UnderworldLook]) the mirror floor shows the other world; with `?around=forest`
 * ([AroundLook], and by turns in the new look) the surroundings frame the stage and the audience ([Around]). The look as [variants] says
 * (the address's, without them), the fog at [fog]'s quality, the lamps' shadows at [shadows]', the mirror floor's
 * reflections as [reflections] say (`?reflections=off`: the mirror floor drawn plain); the stroboscope on the song's
 * tag [kick] (see [Lights]). The world the show opens in, [opensIn] ([WorldLook.Off]: none), and the stage's three
 * tools for trials (the live act's `Trials`: the sky left out, [noSky]; the drift's round, [drift]; the lamps' own,
 * [lightTrials]) are read from the address by the live act, as the look and the qualities are; a stage given none has
 * the show as it is meant. Sets on [renderer],
 * [scene] and [camera] what the show needs of them: the shadows, the tone mapping, the dark and the distance fog, the
 * camera's lens.
 *
 * Each frame: [light], and [follow] once the camera is placed. Once the band stands: [shade]. The fog at another
 * quality, while the show plays: [fog]; the shadows: [shadows]; the reflections: [reflections]; the look behind the
 * band: [look]; the floor: [floor];
 * the haze: [haze]; the time of day: [world]; the underworld: [underworld]; the surroundings: [around]; all of them at
 * once: [turn]. What
 * the band needs of the front lamp's shadows ([front], [frontLamp], [shadowsAt]): after [light]. Who has to know when
 * the mirror draws ([mirrorDrawing]). When the stage goes: [dispose].
 *
 * What a turn of the look makes is kept while the stage stands, hidden where it is not chosen (the wall and the fence,
 * the fog on the floor and the haze behind the fence, the mirror's material), so turning back costs nothing new: the
 * key x flips the whole look, and only its first turn to each side builds and compiles what that side needs.
 */
class Stage(
    private val show: Show,
    private val scene: Scene,
    private val camera: PerspectiveCamera,
    private val renderer: WebGLRenderer,
    private val kick: String,
    fog: FogQuality = FogQuality.High,
    shadows: ShadowQuality = ShadowQuality.High,
    reflections: ReflectionQuality = ReflectionQuality.Mid,
    variants: LookVariants = LookVariants(),
    opensIn: WorldLook = WorldLook.Off,
    noSky: Boolean = false,
    drift: Double = WorldLight.DRIFT_PERIOD,
    lightTrials: LightTrials = LightTrials(),
) {
    /** What stands behind the band and the floor, as chosen now. */
    private var variants: LookVariants = variants

    /** The floor, plain or (with [mirror]) polished. */
    private val floor: Mesh

    /** Where the floor ends: the open land's edge ([VistaLook.floorEdge]), the plateau's (0) while none is open. */
    private val edge = uniform(0.0)

    /**
     * Whether the show opens (`?opening=ember`, [WorldLook.opens]): its light comes up from pitch black, and what gives
     * light of its own here (the background, the distance's dark, the fog's own light, the faint light everywhere, the
     * wall's glow, the cold world and the ghosts behind the fence, the crowd's lights, the sky) comes up
     * with the house level ([light]), and so does the land behind the fence. The band's own light takes the same level
     * ([glow], the live act's BandGlow), but for Wucht's eyes: they stay lit, the first thing seen as the band walks in
     * out of the dark (the maintainer, 2026-12-11).
     */
    private val opens: Boolean = opensIn != WorldLook.Off

    /** The dark behind everything, and the distance's dark: in a show that opens they come up with the house ([light]). */
    private val dark = Three.addon.createColor(DARK)
    private val distance = Three.addon.createFog(color = DARK, near = 9.0, far = 22.0)

    /** The wall behind the band, once the look was the wall; hidden while the [fence] stands. */
    private var wall: BackWall? = null

    /**
     * What the shaders read instead of working it out each frame ([Toolbox]): made a piece a frame before the show
     * starts ([prepare]), so no frame of the show stutters for it.
     */
    private val toolbox = Toolbox(renderer)

    /** The wire-mesh fence in place of the wall, once the look was the fence; hidden while the wall stands. */
    private var fence: Fence? = null

    /** The surroundings, once the look had them; hidden while it has none. */
    private var around: Around? = null

    /**
     * The mirror in the floor, once it was chosen and the reflections were on ([LookVariants.mirrors]); on the floor
     * only while both are ([MirrorFloor.use]).
     */
    private var mirror: MirrorFloor? = null

    /**
     * Told when the mirror starts drawing the stage (true) and when it is done (false), each frame it draws: for what
     * looks other in the mirror than on the stage (Sirene's eyes in her reflection, in the underworld). None: nobody.
     */
    var mirrorDrawing: ((Boolean) -> Unit)? = null

    /** How far the mirror shows the underworld: it comes in over 2 s, goes over 3 s ([UnderworldLook]). */
    private val underworldFade = FrontFade(rise = UnderworldLook.FADE_IN, fall = UnderworldLook.FADE_OUT)

    /** How far the mirror showed the underworld at the last [light], 0 to 1 (0 where no mirror is drawn). */
    val underworld: Double
        get() = underworldFade.share

    /** The sun's colour behind the fence, set each frame. */
    private val sunColor = Three.addon.createColor(0xffffff)

    private val lights: Lights

    /** The front lamp as the last [light] set it: how much it is on, and whether it strobes. */
    var front: FrontLight = FrontLight.off
        private set

    /**
     * How far the haze has drawn back from the band's shadows (`?haze=parts`): it opens with the front lamp, in a
     * second, and closes again over 1.6 s after the lamp went off (the key f turns the lamp off in one frame).
     */
    private val clearing = FrontFade(rise = 1.0, fall = 1.6)

    /**
     * How far the cold world shows through the band's shadows, by the front lamp (with [WorldLight.beyond] of the time
     * of day): it opens with the lamp, in a second, and closes over 1.6 s after it went off, as the haze's clearings.
     */
    private val opening = FrontFade(rise = 1.0, fall = 1.6)

    /**
     * What the scenery behind the fence shows, and what it lets show ([SceneryManager]): which land, how far the wall
     * is open onto it, the fog before it, and how far the band's shadows and the ghosts, the fence and the
     * surroundings may show.
     */
    private val backdrop = SceneryManager()
    private val aroundSwap = AroundSwap()

    /** Whether the surrounding standing is one a land brought ([aroundSwap]): only that one fades back when it goes. */
    private var landsAround = false

    /** How far a land shows behind the fence, as the last frame found it: 0 (none, or the fence hidden) to 1. */
    private var landShown = 0.0

    /**
     * The time of day as the stage shows it: it follows the one chosen at its own pace, and where the address asks
     * for an opening (`?opening=ember`) the show opens in that world ([WorldCourse]); the drift's round as the address
     * asks (`?drift=30`).
     */
    private val worldCourse = WorldCourse(opening = opensIn, period = drift)

    /** The time of day of the two worlds as the last [light] set it ([WorldTime.OFF]: the stage as made). */
    var world: WorldTime = WorldTime.OFF
        private set

    /**
     * What the stage can do in the song that plays now, its scene skills (`Score.scenery`, KLANG-00502): the worlds
     * that visit it where the world drifts ([WorldVisits]), handed over by [handScenery].
     */
    private val sceneryQueue = SceneryQueue()

    /** The world that visits as the last [light] had it ([WorldVisits]); none: no visit. For the line at the top. */
    var visiting: WorldLook? = null
        private set

    /**
     * The song's scenery is [next] from the show's time [from] (seconds) on, once no visit is seen ([SceneryQueue]).
     * The live act hands it the first song's at once, and the next song's when the show goes on with one (from when
     * that song begins).
     */
    fun handScenery(next: List<SceneSkill>, from: Double) {
        sceneryQueue.hand(scenery = next, from = from)
    }

    /** Whether the show is still in its opening ([WorldCourse.opens]): for the line at the top. */
    val worldOpens: Boolean
        get() = worldCourse.opens

    /**
     * How bright what gives light of its own is this frame, 0 to 1: the house level in a show that opens, else 1
     * ([opens], [light]).
     */
    var glow = 1.0
        private set

    /** The drummer's riser. */
    private val riser: Riser

    /** How far the front lamp has crept toward the band for the ghosts, in metres ([WorldLight.ghostCreep]). */
    private var ghostCreep = 0.0

    /** The lamp's way as it is shown: the creep, followed softly ([WorldLight.ghostEase]). */
    private var ghostNear = 0.0

    /**
     * How near the audience one of the band may walk this frame, along z in metres, so nobody steps over the front
     * lamp while the dark shadows show ([WorldLight.shadowReach]): after [light]; no limit before the first.
     */
    var shadowReach: Double = Double.POSITIVE_INFINITY
        private set

    /**
     * How far the band's shadows show the ghosts now, 0 to 1 ([WorldLight.ghostShare]), for what belongs to them (the
     * eyes in a shadow); none before the wall, which shows no ghosts, and none where the haze stays whole
     * ([LookVariants.partsHaze], which holds only with the fence): it hides the figures, and the eyes drawn after it
     * would show over nothing (the maintainer, 2026-11-23); with a land open behind the fence the haze has given way
     * to it, the figures show whichever haze is chosen, and so do their eyes, as far as the wall is open (a change of
     * land closes and opens it: they fade with it, never in one frame). Only as far as the scenery lets the
     * ghosts show ([SceneryFrame.screen]). The lamp's creep and the camera do not go by it.
     */
    val ghosts: Double
        get() = WorldLight.ghostShare(world) * screen * if (variants.partsHaze) 1.0 else landShown.coerceIn(0.0, 1.0)

    /**
     * How far the scenery behind lets the band's shadows and the ghosts show now, 0 to 1 ([SceneryFrame.screen]): for
     * what shows in them besides the fence's own (Sirene's eyes in her shadow); before the wall all the way.
     */
    val screen: Double
        get() = if (variants.stage == StageLook.Mesh) backdrop.frame.screen else 1.0

    /**
     * How far the total's camera goes back for the ghosts now, in metres: [WorldLight.GHOST_PULL_SHARE] of the way that
     * would keep their size ([WorldLight.ghostPull]), so they grow on the wall as it goes.
     */
    val ghostPull: Double
        get() = WorldLight.GHOST_PULL_SHARE *
            WorldLight.ghostPull(creep = ghostNear, lamp = lights.frontStands, wall = shadowsAt, band = 0.0, camera = TOTAL_FROM.z)

    private val crowd: Crowd

    /** The night sky over the theatre; none with ?nosky. */
    private val sky: NightSky?

    /** The quality the fog on the floor is drawn at. */
    private var fogQuality: FogQuality = fog

    /** Whether and how finely the mirror floor's reflections are drawn ([ReflectionQuality]); the fog has no say in it. */
    private var reflectionQuality: ReflectionQuality = reflections

    /**
     * The fog made so far for each bed: on the floor before the wall, behind the fence; none at [FogQuality.Off]
     * (`?fog=off`). The one of the bed not chosen now is hidden and not worked out.
     */
    private val fogs = mutableMapOf<FogBed, GroundFog>()

    /** The fog of the look chosen now, where there is one. */
    private val groundFog: GroundFog?
        get() = fogs[bed]

    /** Where the fog lies with the look chosen now. */
    private val bed: FogBed
        get() = when (variants.stage) {
            StageLook.Wall -> FogBed.Floor
            StageLook.Mesh -> FogBed.BehindMesh
        }

    init {
        renderer.setPixelRatio(min(window.devicePixelRatio, 2.0))
        renderer.shadowMap.enabled = true
        // three.js's plain PCF map. The prototype asked for PCFSoftShadowMap, which r186 removed: it swapped it for this
        // one on the first frame that cast, so the picture is the same; but the programs compiled ahead before that
        // frame were keyed for the old type and never drawn with ([Fence.warm], KLANG-00515)
        renderer.shadowMap.type = ShadowMapType.PCFShadowMap
        renderer.toneMapping = ToneMapping.ACESFilmicToneMapping

        scene.background = dark
        scene.fog = distance
        // The lens and its limits; the aspect is the picture's, as the component that makes the camera sets it
        camera.fov = 35.0
        camera.near = 0.1
        camera.far = STAGE_FAR
        camera.updateProjectionMatrix()

        // the plateau the theatre stands on: a disc to its edge, beyond which the land falls away (PLATEAU; a plane
        // 240 m wide until 2026-12-12, whose far edge hid the land beside the fence)
        floor = Three.addon.createMesh(
            Three.addon.createCircleGeometry(radius = PLATEAU, segments = 192),
            Three.addon.createMeshStandardMaterial(jsObject {
                color = 0x0b0c10
                roughness = 0.35
                metalness = 0.2
            }),
        )
        floor.rotation.x = -PI / 2
        floor.receiveShadow = true
        // the floor ends where the open land's edge has it (FLOOR_EDGE_GLSL): at the sea's plateau edge behind the fence,
        // where its shore begins; at the surface behind the fence in the forest and the peaks, whose floor runs on
        // from there
        floor.material.onBeforeCompile("floor-edge") { shader: CompiledShader ->
            shader.uniforms["uFloorEdge"] = edge
            shader.vertexShader = shader.vertexShader
                .replaceFirst("#include <common>", "#include <common>\nvarying vec2 vFloorAt;")
                .replaceFirst(
                    "#include <project_vertex>",
                    "#include <project_vertex>\nvFloorAt = (modelMatrix * vec4(transformed, 1.0)).xz;",
                )
            shader.fragmentShader = shader.fragmentShader
                .replaceFirst("#include <common>", "#include <common>\nvarying vec2 vFloorAt;\nuniform float uFloorEdge;\n$FLOOR_EDGE_GLSL")
                .replaceFirst(
                    "#include <clipping_planes_fragment>",
                    "#include <clipping_planes_fragment>\nif (vPastFloor(vFloorAt, uFloorEdge) > 0.0) discard;",
                )
        }
        scene.add(floor)

        buildBack()

        lights = Lights(show = show, scene = scene, kick = kick, shadows = shadows, opens = opens, trials = lightTrials)

        riser = Riser(scene)

        crowd = Crowd(scene = scene, look = variants.theatre)
        sky = if (noSky) null else NightSky(scene)
        fogAsChosen()
        mirrorAsChosen()
        aroundAsChosen()
    }

    /**
     * The surroundings as [variants] says: made where they are wanted and there are none yet (their two pictures are
     * drawn then), shown; hidden where they are not wanted.
     */
    private fun aroundAsChosen() {
        val wanted = variants.around != AroundLook.Off

        if (wanted && around == null) {
            around = Around(scene)
        }

        around?.show(wanted)
    }

    /**
     * What stands behind the band as [variants] says: the wall ([BackWall]) or the fence ([Fence]), built where it was
     * not yet, shown; the other hidden.
     */
    private fun buildBack() {
        when (variants.stage) {
            StageLook.Wall -> if (wall == null) {
                wall = BackWall(scene)
            }

            StageLook.Mesh -> if (fence == null) {
                fence = Fence(scene = scene, toolbox = toolbox).also { made -> statue?.let { made.standStatue(it) } }
            }
        }

        wall?.show(variants.stage == StageLook.Wall)
        fence?.show(variants.stage == StageLook.Mesh)
    }

    /**
     * The fog as [variants] and its quality say: the one of the chosen bed made where there is none yet, and shown;
     * the other hidden.
     */
    private fun fogAsChosen() {
        val chosen = bed

        if (fogs[chosen] == null) {
            makeFog(quality = fogQuality, bed = chosen)?.let { fogs[chosen] = it }
        }

        for ((at, fog) in fogs) {
            fog.hide(at != chosen)
        }
    }

    /**
     * What stands behind the band turned to [to], at once, where it is another than now: the old wall or fence is
     * hidden, the new one shown, and the fog of where it lies there (on the floor before the wall, behind the fence).
     * What was not made before is made now, and the first frame that draws it builds its materials (a short hitch);
     * turning back later costs nothing new.
     */
    fun look(to: StageLook) {
        if (to == variants.stage) {
            return
        }

        variants = variants.copy(stage = to)
        buildBack()
        fogAsChosen()
    }

    /** The front lamp by hand, as the key f ([Lights.tryFront]). */
    fun tryFront() {
        lights.tryFront()
    }

    /**
     * The whole look turned to [to] at once (the key x): what stands behind the band, the floor, the haze, the time of
     * day, the ghosts' colour, the underworld, the surroundings, the theatre and what lies behind the fence. Sirene's
     * eyes and the band's skin are the band's: the live act sets them.
     */
    fun turn(to: LookVariants) {
        look(to.stage)
        floor(to.floor)
        haze(to.haze)
        world(to.world)
        ghosts(to.ghosts)
        underworld(to.underworld)
        around(to.around)
        theatre(to.theatre)
        vista(to.vista)
    }

    /** What lies behind the fence turned to [to] ([VistaLook]): the wall opens onto it, or closes, over some seconds. */
    fun vista(to: VistaLook) {
        variants = variants.copy(vista = to)
    }

    /** The audience's theatre turned to [to] ([TheatreLook]), at once. */
    fun theatre(to: TheatreLook) {
        variants = variants.copy(theatre = to)
        crowd.theatre(to)
    }

    /**
     * The surroundings turned to [to] ([AroundLook]), at once: made the first time they are wanted, hidden where they
     * are off, and kept.
     */
    fun around(to: AroundLook) {
        variants = variants.copy(around = to)
        aroundAsChosen()
    }

    /**
     * The floor turned to [to], at once: the mirror is made (or put back) where it is chosen and the reflections are
     * on, and taken off the floor where not ([mirrorAsChosen]).
     */
    fun floor(to: FloorLook) {
        variants = variants.copy(floor = to)
        mirrorAsChosen()
    }

    /**
     * The haze behind the fence turned to [to]: it gives way to the band's shadows ([HazeLook.Parts]) or stays whole.
     * Nothing to make or free: the haze reads the front lamp's shadows only while it parts, and closes again over a
     * second or two when it is turned back.
     */
    fun haze(to: HazeLook) {
        variants = variants.copy(haze = to)
    }

    /**
     * The time of day of the two worlds turned to [to] ([WorldLook]): the stage goes there at its own pace, in a second
     * or three ([WorldFade]). Another world than the one shown ends the show's opening at once ([WorldCourse.chosen]).
     * Nothing to make or free.
     */
    fun world(to: WorldLook) {
        if (to != variants.world) {
            worldCourse.chosen()
        }

        variants = variants.copy(world = to)
    }

    /**
     * The ghosts' colour turned to [to] ([GhostLight]): it shows at once where the world is the ghosts. Nothing to make
     * or free, and the show's opening goes on.
     */
    fun ghosts(to: GhostLight) {
        variants = variants.copy(ghosts = to)
    }

    /**
     * The underworld in the mirror turned to [to] ([UnderworldLook]): it comes over 2 s, or goes over 3 s, where the
     * mirror is drawn. Nothing to make or free.
     */
    fun underworld(to: UnderworldLook) {
        variants = variants.copy(underworld = to)
    }

    /** Where the front lamp stands, in the world. */
    val frontLamp: Vector3
        get() = lights.front.light.position

    /**
     * Where the front lamp's shadows of the band land, in metres along z: on the wall ([BackWall.Z]), or, behind the
     * fence, on the dark surface behind it ([Fence.BACK_Z]), in its middle (it curves forward: [shadowsBend]).
     */
    val shadowsAt: Double
        get() = when (variants.stage) {
            StageLook.Wall -> BackWall.Z
            StageLook.Mesh -> Fence.BACK_Z
        }

    /**
     * How far forward of [shadowsAt] the surface the shadows land on comes, [x] metres out from the middle: behind the
     * fence, which curves ([Fence.CURVE]), more the farther out; the wall is flat.
     */
    fun shadowsBend(x: Double): Double = when (variants.stage) {
        StageLook.Wall -> 0.0
        StageLook.Mesh -> Fence.backZ(x) - Fence.BACK_Z
    }

    /**
     * The mirror in the floor as [variants] and the reflections say ([LookVariants.mirrors]): made where it is wanted
     * and there is none, put on the floor where it is wanted, taken off where not (its picture is freed then, its
     * material kept). At every fog: with none (off) there is nothing to hide from it, and the haze behind the fence,
     * at any number of sheets, is mirrored as it stands.
     */
    private fun mirrorAsChosen() {
        val wanted = variants.mirrors(reflectionQuality)
        val now = mirror

        if (wanted && now == null) {
            // the fog on the floor lies on the mirror: it is not mirrored as well; nor is the sky, whose stars would
            // glitter in it like noise
            mirror = MirrorFloor(
                floor = floor,
                floorEdge = edge,
                scene = scene,
                renderer = renderer,
                hide = { hidden ->
                    sky?.hide(hidden)
                    // nor is the horizon round the audience, which it never sees
                    around?.hideFar(hidden)

                    if (variants.stage == StageLook.Wall) {
                        groundFog?.hide(hidden)
                    }

                    mirrorDrawing?.invoke(hidden)
                },
                quality = reflectionQuality,
            )
        }

        now?.use(wanted)
    }

    /**
     * The fog on the floor at [quality], where it is another than now: the old fog leaves the scene, with all it
     * holds on the graphics card ([GroundFog.dispose]), and the new one is made (none at [FogQuality.Off]). The mirror
     * floor stays as it is ([reflections] decide it): while it draws it hides whichever fog lies on the floor then.
     */
    fun fog(quality: FogQuality) {
        if (quality == fogQuality) {
            return
        }

        fogQuality = quality

        // every fog made so far is of the old quality: freed, and the chosen one made anew
        val old = fogs.values.toList()

        // where the new one cannot be made, no freed fog is left to draw
        fogs.clear()
        old.forEach { it.dispose() }
        fogAsChosen()
    }

    /**
     * The mirror floor's reflections at [quality], at once: off, the mirror is taken off the floor and its pictures are
     * freed (its material kept for the next time); low, mid or high, it is put back, or made where the floor is the
     * mirror and none was made yet ([mirrorAsChosen]), and draws its picture as finely as the step says (made anew at
     * its size at the next frame).
     */
    fun reflections(quality: ReflectionQuality) {
        reflectionQuality = quality
        mirror?.quality(quality)
        mirrorAsChosen()
    }

    /**
     * The lamps' shadows at [quality] ([Lights.shadows]): a choice by hand, with a short hitch where lamps stop or
     * start casting.
     */
    fun shadows(quality: ShadowQuality) {
        lights.shadows(quality)
    }

    /** A fog at [quality], on the floor or behind the mesh as [bed] says: none at [FogQuality.Off]. */
    private fun makeFog(quality: FogQuality, bed: FogBed): GroundFog? = when (quality) {
        FogQuality.Off -> null

        FogQuality.Low, FogQuality.High -> GroundFog(
            scene = scene,
            renderer = renderer,
            quality = quality,
            bed = bed,
        )
    }

    /**
     * Sets every lamp for this frame at the show's time of [step]: [house] 0 dark to 1; [waiting]: before the click;
     * all at the time of day ([world]). Then the fence and its sun, where it stands, the fog, which the lamps (and the
     * sun) light, and the crowd. What follows at a pace of its own (the time of day, the scenery, the fades) steps by
     * the show's time since the frame before ([ShowStep.dt]: it stands while the show stands), and on a settling frame
     * (the first, a jump in time) stands where this moment's targets put it to rest ([Follower]).
     *
     * Its parts, in this order (a part with a function of its own is named by it; the others share too many values
     * with their neighbours and are marked by a comment): the front lamp's moment; [comeUpWithHouse]; the time of day;
     * what stands behind the band; [creep]; the riser; the theatre at the time of day, and the lamps; the fence and
     * its sun; the haze and its maps; [fadeUnderworld]; [surround]; [skyAndCrowd]. Where it stands in a frame:
     * `LiveAct.frame`.
     */
    fun light(step: ShowStep, house: Double, waiting: Boolean) {
        val t = step.t
        val dt = step.dt
        val settle = step.settle
        // the front lamp's moment
        val front = lights.frontAt(t, waiting)

        comeUpWithHouse(house)

        // the time of day: where the world drifts, the song's worlds visit now and then (its scenery: the ghosts in
        // their three colours in turn, the glow; WorldVisits); the stage turns to them and back slowly, and a world
        // chosen by hand has none
        val drifts = variants.world == WorldLook.Drift

        val scenery = sceneryQueue.at(t = t, seed = show.seed)
        val visit = if (drifts) WorldVisits.visitAt(t = t, seed = show.seed, scenery = scenery) else null

        val look = visit ?: variants.world

        visiting = visit

        val world = worldCourse.follow(
            t = t,
            look = look,
            dt = dt,
            ghost = if (drifts) WorldVisits.light(t = t, seed = show.seed, scenery = scenery) else variants.ghosts,
            turnSeconds = if (drifts) WorldVisits.TURN_SECONDS else WorldFade.TURN_SECONDS,
            settle = settle,
        )

        // (the faint light everywhere comes up with the house, and goes down where the stage goes dark for the glow)
        lights.ambient(glow * WorldLight.ambientScale(world))

        // what stands behind the band: the one that stands, the other hidden and kept as it was
        val wall = if (variants.stage == StageLook.Wall) wall else null
        val fence = if (variants.stage == StageLook.Mesh) fence else null

        // the cold world through the shadows opens with the front lamp, as far as the time of day lets it; in the ghosts
        // the shadows stay open whatever the lamp does (its shadow is drawn while they are read, its light gives nothing)
        val held = max(FrontFade.level(front), WorldLight.ghostShare(world))
        // the scenery behind the fence: the shadows and the ghosts ask for its screen, and show only as far as it is
        // there and hides the land ([SceneryManager]); where the fence is hidden it stands as it was
        val behind = if (fence != null) {
            backdrop.follow(chosen = variants.vista, shadows = held, dt = dt, settle = settle, fresh = step.first)
        } else {
            backdrop.frame
        }

        // while the ghosts come and stay the front lamp creeps toward the band, so they grow for as long as they are
        // seen; as they fade it goes back, and they shrink again
        // (only where the fence stands: the wall shows no ghosts, so nothing grows there and no camera goes back; and
        // only where the scenery standing this frame offers them a screen)
        val coming = look == WorldLook.Ghosts && variants.stage == StageLook.Mesh && behind.offers.screen

        creep(coming = coming, step = step, world = world)

        this.front = front
        this.world = world
        // the riser's glow beats with the bass drum; in the ghosts, where the stage is all but dark, it nearly goes
        riser.light(level = glow * (1.0 - 0.85 * WorldLight.ghostShare(world)), sinceKick = sinceKick(t))

        // the theatre at the time of day, and the lamps: the theatre's floor ends where the open land has its edge
        // (floorEdge); with the wall, or none open, the plateau's
        edge.value = if (fence != null && behind.open > 0.0) behind.shown.floorEdge else 0.0

        wall?.light(front = front.level, level = glow)
        wall?.world(world)
        fence?.world(world = world, level = glow, screen = behind.screen)
        dressLevel = min(1.0, front.level)
        // the mood first: the two main lamps behind take its colour for this time of day, and shine leans them on
        lights.mood(t = t, world = world)
        lights.shine(t = t, house = house, front = front, world = world)

        // the fence and its sun: the sky has a light of its own over the theatre of stone; over the open ground it is
        // the night sky as made
        val skyLight = if (variants.theatre == TheatreLook.Tiers) SkyLight.at(world) else null
        val beyond = opening.follow(target = held, dt = dt, settle = settle) * WorldLight.beyond(world) * glow * behind.screen

        if (fence != null) {
            val sun = lights.sun(t = t, house = house, front = front, into = sunColor, world = world)
            val size = WorldLight.sunSize(world)
            val height = WorldLight.sunHeight(world)

            fence.light(front = front.level, sun = sunColor, level = sun, size = size, height = height)
            fence.beyond(front = lights.front, share = beyond)
            fence.presence(behind.fence)
            hearWave(step = step, waiting = waiting, fence = fence)
            // the wall opens onto the land behind where one is chosen, and closes again where none is; the band's
            // shadows fall into it as far as the front lamp is on; its sky is the sky's own (none: as made)
            // the fog thick while the shadows or the ghosts are shown, thinning to show the land when they go; the tour
            // asks for the next land where it stands thick, and a change of land passes through the closed wall
            val veil = behind.veil
            val open = behind.open

            if (open > 0.0) {
                fence.vista(
                    look = behind.shown,
                    open = open,
                    // the band's shadows darken the land's mist only as far as the scenery lets them show: never on a
                    // land still seen, never in space
                    shade = FrontFade.level(front) * behind.screen,
                    t = t,
                    sky = skyLight,
                    veil = veil,
                    level = glow,
                )
            } else {
                fence.vista(look = VistaLook.Wall, open = 0.0, shade = 0.0, t = t, sky = null, veil = 0.0)
            }

            // the distance's fog keeps the theatre's own dark whatever land is open: a land never overrides the theatre's
            // looks (the maintainer, KLANG-00517); the land's floor beyond the fence starts from this dark itself
            // (`vFloorBeyond`). Until 2026-12-14 the fog took the land's ground here, and the forest's, bright as its
            // horizon, lay as a pale band on the floor round the stage
            distance.color.setHex(DARK).scale(glow)
            groundFog?.sun(color = sunColor, level = sun, size = size, height = height)
            groundFog?.world(world)
        }

        // the haze and its maps
        groundFog?.house(glow)

        // the haze draws back from the band's shadows as much as the lamp is on, where it parts and the fence stands; in
        // the ghosts part of the way all the time, a veil of the glow before the figures
        val parting = clearing.follow(
            target = if (variants.partsHaze) max(FrontFade.level(front), WorldLight.ghostClearing(world)) else 0.0,
            dt = dt,
            settle = settle,
        )

        if (fence != null) {
            groundFog?.clearings(front = lights.front, share = parting)
        }

        // how far a land shows behind the fence; where the fence is hidden none does
        val landOpen = if (fence != null) behind.open else 0.0

        landShown = landOpen

        // the clearings and the windows read the front lamp's shadow until they have closed, also after it went dark;
        // the opened wall reads it while the lamp is on
        val shading = behind.open > 0.0 && behind.screen > 0.0 && FrontFade.level(front) > 0.0
        // a parting of the haze only while the haze is there: a land takes its place as far as it opens
        lights.keepFrontShadow(read = fence != null && ((parting > 0.0 && landOpen < 1.0) || beyond > 0.0 || shading))

        // the haze behind the fence gives way to a land as far as it opens: a land's mist is its own
        groundFog?.yieldTo(landOpen)
        groundFog?.update(t, lights.lamps, camera)

        fadeUnderworld(step)
        surround(step = step, behind = behind, fenceStands = fence != null, landOpen = landOpen, world = world)
        skyAndCrowd(step = step, waiting = waiting, skyLight = skyLight)
    }

    /**
     * In a show that opens, what gives light of its own comes up with the [house], from pitch black (see opens): the
     * stage's [glow], its dark and the distance's fog.
     */
    private fun comeUpWithHouse(house: Double) {
        glow = if (opens) house.coerceIn(0.0, 1.0) else 1.0

        if (opens) {
            dark.setHex(DARK).scale(glow)
            distance.color.setHex(DARK).scale(glow)
        }
    }

    /**
     * The ghosts' creep at [step] (see [light]): the front lamp toward the band while they are [coming], back as they
     * fade; then the lamp moved by it, and how near the audience the frontwoman may walk ([shadowReach]) at [world].
     */
    private fun creep(coming: Boolean, step: ShowStep, world: WorldTime) {
        val dt = step.dt

        if (step.settle) {
            ghostCreep = WorldLight.ghostRest(coming)
            ghostNear = ghostCreep
        } else {
            ghostCreep = WorldLight.ghostCreep(from = ghostCreep, coming = coming, dt = dt)
            ghostNear = WorldLight.ghostEase(from = ghostNear, to = ghostCreep, dt = dt)
        }

        lights.approach(by = ghostNear, surface = shadowsAt, wider = Fence.GHOST_WIDER)
        shadowReach = WorldLight.shadowReach(lamp = lights.frontStands - ghostNear, ghosts = WorldLight.ghostShare(world))
    }

    /** The underworld comes and goes in the mirror where it is chosen and the mirror is drawn, at [step]. */
    private fun fadeUnderworld(step: ShowStep) {
        val under = underworldFade.follow(
            target = if (variants.underworlds(reflectionQuality)) 1.0 else 0.0,
            dt = step.dt,
            settle = step.settle,
        )

        mirror?.underworld(under)
    }

    /**
     * The surroundings at [step], by turns: the next one at each ghosts' visit, also where the world is held and none
     * comes. Where a land shows behind the fence ([landOpen], by the scenery [behind] it), the surrounding is the land's
     * own, changing only by fading out and in ([AroundSwap]; elsewhere as the course or the key says, at once), and the
     * shapes beside the stage give way to the land; where the fence is hidden ([fenceStands] false) no land shows.
     */
    private fun surround(step: ShowStep, behind: SceneryFrame, fenceStands: Boolean, landOpen: Double, world: WorldTime) {
        val t = step.t
        val dt = step.dt
        val settle = step.settle
        val course = AroundCourse.at(t = t, seed = show.seed, look = variants.around)
        val land = behind.shown.around
        // where the scenery has nothing round the audience (space) the surrounding goes as the wall opens onto it
        val standing = if (fenceStands) behind.surroundings else 1.0

        if (standing <= 0.0 && course.surrounding != null) {
            // nothing round the audience is seen (space, which has none of its own): the course's stands there at once,
            // to come in as the wall closes
            aroundSwap.hold(course.surrounding)
            landsAround = false
        } else if (landOpen > 0.0 && land != null && course.surrounding != null) {
            aroundSwap.follow(wanted = land, dt = dt, settle = settle)
            landsAround = true
        } else if (landsAround && course.surrounding != null && (aroundSwap.shown != course.surrounding || aroundSwap.share < 1.0)) {
            // the land has gone: back to the course's own by fading out and in too
            aroundSwap.follow(wanted = course.surrounding, dt = dt, settle = settle)
        } else {
            aroundSwap.hold(course.surrounding)
            landsAround = false
        }

        around?.let {
            it.sides(variants.stage == StageLook.Mesh)
            it.light(
                moment = course.copy(surrounding = aroundSwap.shown, presence = course.presence * aroundSwap.share * standing),
                world = world,
                level = glow,
                t = t,
            )
            it.yieldTo(landOpen)
            // (the shadow theatre draws the horizon's shadow behind its own rim)
            fence?.surround(it)
        }
    }

    /**
     * The sky at [step], in its own light ([skyLight], none: as made), and the crowd, which moves with the music: still
     * before the click ([waiting]), and by how loud it is once it plays.
     */
    private fun skyAndCrowd(step: ShowStep, waiting: Boolean, skyLight: SkyColors?) {
        val t = step.t
        val dt = step.dt
        val settle = step.settle

        sky?.update(t = t, ratio = renderer.getPixelRatio(), level = glow, light = skyLight)

        val sound = if (waiting || t < 0) null else show.energyAt(t)
        crowd.update(
            t = t,
            height = renderer.domElement.height.toDouble(),
            energy = if (sound != null) min(1.0, sound.slow) else 0.0,
            low = if (sound != null) min(1.0, sound.low) else 0.0,
            beat = show.beatAt(t),
            level = glow,
            sky = skyLight,
            // what burns at the theatre's aisles: as the land behind the fence has it, fire where none is open (the
            // wall closed keeps the land it closed over as shown)
            burning = if (variants.stage == StageLook.Mesh && backdrop.frame.open > 0.0) {
                backdrop.frame.shown.lights
            } else {
                TheatreLights.Fire
            },
            dt = dt,
            settle = settle,
        )
    }

    /** What goes with the camera (the sky, the fence, the fog's sheets): call it once the camera stands where this frame is seen from. */
    fun follow() {
        sky?.follow(camera)
        fence?.follow(camera)
        groundFog?.follow(camera)
    }

    /** How long ago the bass drum was last hit at [t], in seconds; null before its first hit and without a song. */
    private fun sinceKick(t: Double): Double? {
        val kicks = show.times(kick)
        // the last hit at or before t: the first one after it, less one
        val after = kicks.binarySearch { if (it <= t) -1 else 1 }.let { -(it + 1) }

        return kicks.getOrNull(after - 1)?.let { t - it }
    }

    /** The sound's wave of the last moments, and the player's newest samples it is fed from ([hearWave]). */
    private val waveTrail = WaveTrail()
    private val waveSamples = FloatArray(WAVE_SAMPLES)

    /**
     * Hears the sound's wave at [step] for what behind the [fence] moves by it (the shadow theatre's crowd), and hands
     * it over; none before the click ([waiting]). Not heard where nothing moves by it. Cost: [WaveTrail]'s, and the
     * player's samples copied once, on the frames the shadow theatre is the land.
     */
    private fun hearWave(step: ShowStep, waiting: Boolean, fence: Fence) {
        if (!fence.movesByWave || step.settle) {
            waveTrail.clear()
        }

        if (!fence.movesByWave) {
            return
        }

        val rate = if (waiting || step.t < 0) 0.0 else show.wave(t = step.t, into = waveSamples)

        if (rate > 0.0) {
            waveTrail.feed(samples = waveSamples, sampleRate = rate, dt = step.dt)
        } else {
            waveTrail.rest(dt = step.dt)
        }

        fence.wave(waveTrail)
    }

    /** The desert's statue's shape, kept for a fence made later. */
    private var statue: BufferGeometry? = null

    /**
     * Stands the desert's statue on its plinth: its [shape] from the file beside the band's figures
     * ([Desert.STATUE_FILE]), which the live act fetches; till then the plinth stands empty.
     */
    fun standStatue(shape: BufferGeometry) {
        statue = shape
        fence?.standStatue(shape)
    }

    /**
     * What stands on the floor darkens it right below itself, whatever the lamps do: the kit and the riser. None
     * under the players' feet (the maintainer, 2026-11-15): the lamps' own shadows hold them on the floor.
     */
    fun shade(kit: Object3D) {
        // a canvas of its own, never put into the page: the texture is drawn from it
        val canvas = document.createElement("canvas") as HTMLCanvasElement
        canvas.width = 128
        canvas.height = 128
        val g = canvas.getContext("2d") as CanvasRenderingContext2D
        val fill = g.createRadialGradient(64.0, 64.0, 4.0, 64.0, 64.0, 64.0)
        fill.addColorStop(0.0, "rgba(0,0,0,0.85)")
        fill.addColorStop(0.5, "rgba(0,0,0,0.5)")
        fill.addColorStop(1.0, "rgba(0,0,0,0)")
        g.fillStyle = fill
        g.fillRect(0.0, 0.0, 128.0, 128.0)
        val texture = Three.addon.createCanvasTexture(canvas)

        shadeUnder(over = kit, width = 2.2, depth = 1.9, forward = 0.5, floorY = RISER, index = 0, texture = texture)
        shadeUnder(over = riser.body, width = 3.9, depth = 3.0, forward = 0.0, floorY = 0.0, index = 1, texture = texture)
    }

    /**
     * The dark under [over]: [width] by [depth] metres, [forward] of its middle, on the floor at [floorY]; the
     * [index]th lies a hair above the ones before.
     */
    private fun shadeUnder(
        over: Object3D,
        width: Double,
        depth: Double,
        forward: Double,
        floorY: Double,
        index: Int,
        texture: CanvasTexture,
    ) {
        val material = Three.addon.createMeshBasicMaterial(jsObject {
            map = texture
            transparent = true
            opacity = 0.38
        })
        material.depthWrite = false
        val mesh = Three.addon.createMesh(Three.addon.createPlaneGeometry(1.0, 1.0), material)
        mesh.rotation.x = -PI / 2
        mesh.scale.set(width, depth, 1.0)
        val at = over.getWorldPosition(vec())
        mesh.position.set(at.x, floorY + 0.004 + index * 0.0004, at.z + forward)
        scene.add(mesh)
    }

    /**
     * Makes the next piece of what the stage makes before the show ([Toolbox.step], then the lands' programs,
     * [Fence.warm]): call it once a frame until it gives true, before the show starts (while the figures load), so no
     * frame waits for all of it at once.
     */
    fun prepare(): Boolean {
        val fence = fence ?: return toolbox.step()

        return toolbox.step() && fence.warm(renderer = renderer, camera = camera, scene = scene, mirrored = mirror != null)
    }

    /**
     * Frees what the fog, the mirror, the surroundings and the [toolbox] hold (the floor has its own material again).
     * The rest is in the scene and is freed with it.
     */
    fun dispose() {
        fogs.values.forEach { it.dispose() }
        fogs.clear()
        mirror?.dispose()
        mirror = null
        around?.dispose()
        around = null
        toolbox.dispose()
        fence?.dispose()
        // the wall and the fence are in the scene, freed with it; the one hidden as well (the fence's silhouette's
        // pictures above)
    }

    companion object {
        /** The dark behind everything and in the distance, as made: a breath of blue in the black. */
        private const val DARK = 0x020308

        /** How many of the player's newest samples the stage asks for each frame: as many as its scope holds. */
        private const val WAVE_SAMPLES = 2048

        /**
         * [DARK] in linear light, red, green and blue, as three.js turns a colour given in sRGB: for a shader that has
         * to meet what the scene's fog lays dark (the far scene's floor, `vTheatreFloor`).
         */
        internal fun darkLinear(): List<Double> = listOf(DARK shr 16, DARK shr 8, DARK).map { byte ->
            val c = (byte and 0xff) / 255.0

            if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }

        /** The drummer sits on a riser at the back, so the front of the stage is free and he is seen over the others. */
        const val RISER = 0.40
    }
}
