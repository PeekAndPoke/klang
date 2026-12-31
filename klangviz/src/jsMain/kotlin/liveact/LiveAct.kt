/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.peekandpoke.klang.viz.liveact.band.BandGlow
import io.peekandpoke.klang.viz.liveact.band.dress.EyeWarmth
import io.peekandpoke.klang.viz.liveact.band.dress.Lacquer
import io.peekandpoke.klang.viz.liveact.band.dress.ShadowEyes
import io.peekandpoke.klang.viz.liveact.band.figure.breathing
import io.peekandpoke.klang.viz.liveact.band.figure.eyeContact
import io.peekandpoke.klang.viz.liveact.band.figure.eyesWarm
import io.peekandpoke.klang.viz.liveact.band.figure.eyesWaver
import io.peekandpoke.klang.viz.liveact.band.members.Members
import io.peekandpoke.klang.viz.liveact.band.notstrom.Notstrom
import io.peekandpoke.klang.viz.liveact.band.skills.GhostEyes
import io.peekandpoke.klang.viz.liveact.camera.View
import io.peekandpoke.klang.viz.liveact.lights.ShadowQuality
import io.peekandpoke.klang.viz.liveact.lights.WorldLight
import io.peekandpoke.klang.viz.liveact.lights.WorldLook
import io.peekandpoke.klang.viz.liveact.measures.HOME
import io.peekandpoke.klang.viz.liveact.measures.STAGE_FAR
import io.peekandpoke.klang.viz.liveact.sound.CameraCut
import io.peekandpoke.klang.viz.liveact.sound.Downshift
import io.peekandpoke.klang.viz.liveact.sound.Music
import io.peekandpoke.klang.viz.liveact.sound.Sharpness
import io.peekandpoke.klang.viz.liveact.stage.EyesLook
import io.peekandpoke.klang.viz.liveact.stage.FogQuality
import io.peekandpoke.klang.viz.liveact.stage.LookFlip
import io.peekandpoke.klang.viz.liveact.stage.LookVariants
import io.peekandpoke.klang.viz.liveact.stage.ReflectionQuality
import io.peekandpoke.klang.viz.liveact.stage.SkinLook
import io.peekandpoke.klang.viz.liveact.stage.Stage
import io.peekandpoke.klang.workshop.threejs.asPerspectiveCamera
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.info
import io.peekandpoke.kraft.addons.registry.AddonRegistry.Companion.addons
import io.peekandpoke.kraft.addons.threejs.ThreeJs
import io.peekandpoke.kraft.addons.threejs.ThreeJsAddon
import io.peekandpoke.kraft.addons.threejs.ThreeJsContext
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.addons.threejs.threeJs
import io.peekandpoke.kraft.components.Component
import io.peekandpoke.kraft.components.Ctx
import io.peekandpoke.kraft.components.comp
import io.peekandpoke.kraft.vdom.VDom
import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.awaitAnimationFrame
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.html.Tag
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.style
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * The live act: the band Notstrom on its stage, playing [show]'s song by its [score] (who plays what, and where each
 * one stands), as the page's [switches] ask (`?vista=ocean&still`, [Switch]: read once, here, into plain values).
 *
 * [models] is the address of the folder that holds the figures (ending in a slash); [version] the figures' release,
 * asked for with each file (a release's figures may be cached for long, and a new release asks anew). The music is
 * the show's ([Show.music]). [walkInAtOnce]: the walk-in begins as soon as the band stands, without a click; [frameTimes]: told
 * the time of every frame drawn; [stepsDown]: the oversampling steps down where the frames stay slow; [picture]: the
 * oversampling, the fog, the shadows and the reflections seen and set, and the frame rate seen, from outside (all
 * four: see [LiveAct.Props]).
 */
@Suppress("FunctionName")
fun Tag.LiveAct(
    show: Show,
    score: Score,
    switches: Switches,
    models: String,
    version: String,
    walkInAtOnce: Boolean = false,
    frameTimes: ((Double) -> Unit)? = null,
    stepsDown: Boolean = false,
    picture: Picture? = null,
    changes: SongChanges? = null,
    cardClock: Boolean = false,
) = comp(
    LiveAct.Props(
        show = show,
        score = score,
        switches = switches,
        models = models,
        version = version,
        walkInAtOnce = walkInAtOnce,
        frameTimes = frameTimes,
        stepsDown = stepsDown,
        picture = picture,
        changes = changes,
        cardClock = cardClock,
    )
) {
    LiveAct(it)
}

/**
 * The live act as a component: it fills its box with the stage, and above it a notice to start and a line that
 * says what the camera does (`?nohud`: none).
 *
 * It puts the pieces together and runs the frames. Set up, in this order (what is made first is drawn first, and
 * the players take their figures' places as home): the stage, the band, the clock, the view. The order of a frame,
 * its five phases and what each reads a frame late: [frame].
 *
 * The keys: space plays and pauses, the arrows skip ([ShowClock]); q, 0 (or escape), 1 to 6, 7 (the hands), 9, a, s,
 * d, e, r, t, y (or z), w and u move the camera by hand ([View]); f tries the front lamp's colours ([Lights]); o steps through the
 * oversampling, g through the fog; m turns over what stands behind the band (wall or fence), p the floor (plain or
 * mirror), h the haze behind the fence (whole, or giving way to the band's shadows), i Sirene's eyes under the
 * front lamp (in her face, or in her shadow), l the band's skin (the suit, or black lacquer with gold), n the two
 * worlds' time of day (off, day, twilight, night, ember, or a drift from day to night and back), and v the underworld in
 * the mirror floor (off, or on: the other world, cold, for a moment of a show), and b what lies behind the fence (the
 * wall, a land, or the tour of them; with the fence only) ([LookVariants]); x flips the whole
 * look between today and the new look, each side as it was last tuned by the keys before ([LookFlip]). The shadows
 * and the mirror floor's reflections have no key: `?shadows=low`, `?reflections=off`, or an app's controls
 * ([Props.picture]). A key that turns a variant over
 * says the new one for two seconds below the line at the top. The first turn of x to the new look builds what it
 * needs (a hitch of the frames while the materials compile); from then on it flips at once both ways.
 *
 * Two limits, as the prototype it was ported from has them. It takes the page for its own: its keys (space, the
 * arrows, single letters and digits) and a click anywhere are the show's, except while the user types in a field;
 * its notice and its line sit at the window's edges; and there is one of it on a page. And it shows the [Props] it
 * was mounted with: a new show needs a new component (give it a key of the show).
 */
class LiveAct(ctx: Ctx<Props>) : Component<LiveAct.Props>(ctx) {

    data class Props(
        val show: Show,
        /** The song's score: the band is cast and placed by it, and the camera, the lights and the eye contact go by it. */
        val score: Score,
        /**
         * The page's switches ([Switch]): read once, as the live act is made, into the look, the picture's qualities,
         * the opening and the tools for trials ([Trials]); no part of the show is handed them (KLANG-00547).
         */
        val switches: Switches,
        val models: String,
        /** The figures' release (see [LiveAct]): every page that shows the live act names its own. */
        val version: String,
        /**
         * The walk-in begins as soon as the band stands, without waiting for a click, and no notice asks for one
         * ([ShowClock]'s `begun`). For an app whose own start screen took the click already (notstrom's, KLANG-00465).
         */
        val walkInAtOnce: Boolean = false,
        /**
         * Told the time of every frame drawn, in milliseconds since the one before, once the band stands and while the
         * page is seen (the frames the line at the top counts), but for a single frame of more than a second between
         * shorter ones (a pause the browser made). For an app that measures how fast this machine draws
         * the stage (notstrom's picture test, KLANG-00465). A display caps the frames at its refresh rate: above the
         * cap nothing is told apart. Null: nobody is told.
         */
        val frameTimes: ((Double) -> Unit)? = null,
        /**
         * Whether the card's own clock times each frame too ([FrameCost]'s gpu), beside the processor's. Off unless an
         * app asks (notstrom with `?dev`): on Apple's cards, through Chrome's ANGLE, the clock was suspected of slowing
         * the frames (the forest from 9 to 4 fps) and told a frame of a second (the maintainer, 2026-12-13).
         */
        val cardClock: Boolean = false,
        /**
         * Where the picture starts with oversampling (`?oversample=2`), it takes a step down to fewer samples when
         * the frames stay slow for a while ([Downshift]), never below 1x, and never steps up again by itself. For an app that chose
         * the oversampling by a test of this machine (notstrom's, KLANG-00465). False: the oversampling stays where
         * it is set, as before.
         */
        val stepsDown: Boolean = false,
        /**
         * The picture seen and set from outside the live act ([Picture]): it is told every change of the oversampling,
         * the fog, the shadows and the reflections, and the frame rate counted for the line at the top. An
         * oversampling chosen through it is taken as the key o's is (by hand: no step down by itself after it), a fog
         * as the key g's, the shadows and the reflections at once. Null: none.
         */
        val picture: Picture? = null,
        /** The change of song, asked for from outside ([SongChanges]): the show goes on with another one. Null: none. */
        val changes: SongChanges? = null,
    )

    /** The tools for trials the page's switches ask for ([Trials]): read once, here; each part is handed its own. */
    private val trials: Trials = Trials.of(props.switches)

    /** The world the show opens in (`?opening=ember`, [WorldLook.opening]): read once, here; [WorldLook.Off]: none. */
    private val opening: WorldLook = WorldLook.opening(props.switches)

    /** The score of the song that plays now: the props' until the show goes on with another ([change]). */
    private var taken: Score? = null
    private val score: Score get() = taken ?: props.score

    /** The show's time at the last frame. */
    private var lastT: Double = 0.0

    /**
     * Each frame's step on the show's clock (KLANG-00542): what follows at a pace of its own steps by the show's time,
     * so a pause stops it, and a jump in time (and the first frame) settles it; so does a change by hand while the
     * show stands ([ShowSteps.changedByHand]: every path that changes a look by hand tells it).
     */
    private val steps = ShowSteps()

    /**
     * The show goes on with [next] and its [music], whose song begins [at] that moment on the show's clock
     * ([SongChanges.change]): the show and its clock take the music, the band its new seats and places, the camera
     * its new rounds; the stage and its light stay as they are.
     */
    private fun change(next: Score, music: Music, at: Double): Boolean {
        val now = running ?: return false
        val show = props.show
        val t = lastT

        // not while the change before is under way (the song it leads to has not begun, or the band is not settled
        // in it), not to a moment that is past, and not in a frozen show.
        // NaN-guard: a moment of no number is refused (the comparison with it is false)
        if (show.frozen != null || t < show.songStart || !now.band.settled || !(at > t)) {
            return false
        }

        now.clock.changeTo(music = music, at = at)
        show.take(next = music, at = at)
        now.band.reseat(cast = next.cast, plot = next.plot, strolls = next.strolls, idles = next.idles, startsAt = at, t = t)
        now.view.retake(
            plot = next.plot,
            activity = now.band::seenAt,
            cast = next.cast,
            strolls = next.strolls,
            sheet = next.camera,
            after = at,
            t = t,
        )
        taken = next
        // the worlds that visit are the song's: the new song's from when it begins, once no visit is seen
        now.stage.handScenery(next = next.scenery, from = at)

        // the eyes in the shadows are the song's to rest
        if (GhostEyes in next.resting) {
            shadowEyes.forEach { it.dispose() }
            shadowEyes = emptyList()
        }

        eyesAsChosen()

        // the lacquer knows the brass it polishes: with another trumpet (or none) it is made anew
        lacquer?.let {
            it.dispose()
            lacquer = null
            skinAsChosen()
        }

        return true
    }

    /** Everything a running show holds, once its figures are loaded. */
    private class Running(
        val stage: Stage,
        val band: Notstrom,
        val clock: ShowClock,
        val view: View,
        /** The band's own light, dimmed with the stage's as it comes up ([BandGlow]). */
        val glow: BandGlow,
    )

    @Suppress("unused")
    private val threeAddon: ThreeJsAddon? by subscribingTo(addons.threeJs)

    private val scope = MainScope()
    private var running: Running? = null

    /** The band, from the moment it stands on the stage: before the show is [running]. */
    private var band: Notstrom? = null

    /** How the players' eyes take colour as they play. */
    private val eyeWarmth = EyeWarmth()

    /**
     * The stage, from the moment it is built: it holds the fog's, the mirror's and the surroundings' pictures, so it is
     * given up also where the band never came.
     */
    private var stage: Stage? = null
    private var scene: Scene? = null
    private var renderer: WebGLRenderer? = null
    private var camera: PerspectiveCamera? = null

    /** Where the camera is: who looks at the viewer looks there. */
    private val viewer by lazy { HOME.pos.clone() }

    /** The camera's lens at the last frame, in degrees: with [viewer], how a cut is seen ([CameraCut]). */
    private var lastFov = Double.NaN

    /** When the last frame placed the camera, in milliseconds of the page's clock: how long a frame was ([CameraCut]). */
    private var cameraAt = Double.NaN

    /** How fast the camera went, in metres a second, and its lens, in degrees a second, in the last frame that was no cut. */
    private var cameraSpeed = 0.0
    private var lensSpeed = 0.0

    // frames a second, counted over each half second, and the longest single frame in it (a stutter shows there)
    private var fps = 0.0
    private var worst = 0.0
    private var worstShown = "-"
    // what a frame costs on the processor and the card, the means of the same half second ([FrameCost])
    private var cost: FrameCost? = null
    private var costShown = "-"
    private var counted = 0
    private var since = window.performance.now()
    private var before = window.performance.now()

    /** Whether the last frame was longer than [PAUSE_MS]: a long frame after it is the machine's pace, no pause. */
    private var lastLong = false
    private var frames = 0

    /** The page is seen again, or no more: the frames are counted anew, so the time it was away is not a slow frame. */
    private val onVisibility: (Event) -> Unit = { recount(window.performance.now()) }

    private val onResize: (Event) -> Unit = {
        // another size is another number of pixels: the picture starts fine again and is judged anew
        if (sharpness.reset(full = screenRatio())) {
            sample()
        } else {
            resize()
        }
    }

    /**
     * Oversampling, the samples drawn for each pixel ([Oversampling]): at 2x and 4x the picture is drawn with more
     * pixels than the screen shows and scaled down, which smooths edges and the glitter; at 0.5x with fewer, softer
     * and faster. The cost in frames goes about with the samples. The key o steps through them; `?oversample=2`
     * starts with one.
     */
    private var samples: Double = Oversampling.parse(props.switches[Switch.Oversample])

    /** The oversampling was chosen by hand (the key o, or [Props.picture]): it holds, no step down by itself. */
    private var byHand = false

    /**
     * How the fog on the floor is drawn ([FogQuality]): `?fog=low` starts with another than high; the
     * key g steps through them. It does not step down by itself: where the frames are slow, [sharpness] and the
     * oversampling's step down are the safety net.
     */
    private var fog: FogQuality = FogQuality.of(props.switches)

    /**
     * How finely the lamps' shadows are drawn ([ShadowQuality]): `?shadows=low` starts with low. Changed only by hand
     * ([Props.picture]), no key.
     */
    private var shadows: ShadowQuality = ShadowQuality.of(props.switches)

    /**
     * Whether and how finely the mirror floor's reflections are drawn ([ReflectionQuality]), where the look has the
     * mirror floor: mid, or as `?reflections=off` (low, high) says. Changed only by hand ([Props.picture]), no key;
     * the fog has no say in it.
     */
    private var reflections: ReflectionQuality = ReflectionQuality.of(props.switches)

    /**
     * How finely the picture is drawn: it follows the frame rate (see [Sharpness]; a step up waits for a camera cut,
     * [CameraCut]), at 1x and at 0.5x (half the pixels of what 1x draws then). Not where the picture is frozen (a
     * still is the same on every machine), not with oversampling above 1x (that asks for more pixels), not with
     * `?sharp`, which keeps the screen's own pixels whatever the frames do, and not with `?soft` ([soft]).
     */
    private val sharpness = Sharpness(full = screenRatio())

    /**
     * The picture is drawn at [Sharpness.least], the fewest pixels it goes down to, from the start (`?soft`,
     * [Switch.Soft]; notstrom's picture test): at 1x and 0.5x, and not where `?sharp` keeps the screen's own.
     */
    private val soft: Boolean
        get() = Oversampling.follows(samples) && trials.soft && !trials.sharp

    /** The pixels drawn for each of the page's, each way, before the oversampling: [sharpness]'s, or its floor where [soft]. */
    private val pixels: Double
        get() = if (soft) sharpness.least else sharpness.ratio

    /** When the oversampling takes a step down, where [Props.stepsDown] asks for it. */
    private val downshift = Downshift()

    private val adapts: Boolean
        get() = Oversampling.follows(samples) && props.show.frozen == null && !trials.sharp && !trials.soft && bench == null

    /** The measuring run, where asked for (`?bench`, [Bench]), and the picture as it was chosen before its first step. */
    private val bench: Bench? = trials.bench?.let { Bench(lands = it) }
    private var benchFrom: BenchFrom? = null

    private class BenchFrom(
        val look: LookVariants,
        val fog: FogQuality,
        val shadows: ShadowQuality,
        val reflections: ReflectionQuality,
        val samples: Double,
    )

    /**
     * The whole look, today's and the new one ([LookFlip], `?look=new`, the key x), the one shown and the one kept for
     * the next x.
     */
    private var look: LookFlip = LookFlip.of(props.switches)

    /**
     * The look's variants shown now ([LookVariants]): what stands behind the band (`?stage=mesh`, the key m), the floor
     * (`?floor=mirror`, the key p), the haze (`?haze=parts`, the key h), Sirene's eyes (`?eyes=shadow`, the key
     * i), the band's skin (`?skin=lacquer`, the key l), the time of day (`?world=night`, the key n) and the
     * underworld in the mirror (`?underworld=on`, the key v).
     */
    private val variants: LookVariants
        get() = look.shown

    /**
     * The eyes in the shadows of those who have them there (the skill `GhostEyes` on their sheet: [Members.ghostEyed];
     * none in a song whose score leaves the skill out), made the first time they are chosen (`?eyes=shadow`, the key
     * i) once the band stands, and kept resting while they are not.
     */
    private var shadowEyes: List<ShadowEyes> = emptyList()

    /**
     * The band in black lacquer and gold, made the first time it is chosen (`?skin=lacquer`, the key l) once the band
     * stands, and kept off while it is not ([Lacquer.wear]).
     */
    private var lacquer: Lacquer? = null

    /** The timer that clears the line a variant's key wrote ([flash]), while it runs. */
    private var flashTimer: Int? = null

    /** The line that says what the camera does, once it was looked up, and when it was last written. */
    private var hud: HTMLElement? = null
    private var hudAt = 0.0

    private val onKey: (Event) -> Unit = { event ->
        val e = event as? KeyboardEvent
        val plain = e != null && !event.fromTyping() && !e.ctrlKey && !e.metaKey && !e.altKey
        val key = e?.key?.lowercase()

        if (plain && key == "o") {
            oversample(to = Oversampling.next(samples), byHand = true)
        }

        if (plain && key == "g") {
            chooseFog(FogQuality.entries[(fog.ordinal + 1) % FogQuality.entries.size])
        }

        if (plain && key == "m") {
            chooseLook(variants.nextStage())
        }

        if (plain && key == "p") {
            chooseLook(variants.nextFloor())
        }

        if (plain && key == "h") {
            chooseLook(variants.nextHaze())
        }

        if (plain && key == "i") {
            chooseLook(variants.nextEyes())
        }

        if (plain && key == "l") {
            chooseLook(variants.nextSkin())
        }

        if (plain && key == "n") {
            chooseLook(variants.nextWorld())
        }

        if (plain && key == "v") {
            chooseLook(variants.nextUnderworld())
        }

        if (plain && key == "b") {
            chooseLook(variants.nextVista())
        }

        if (plain && key == "x") {
            flipLook()
        }

        if (plain && key == "f") {
            tryFront()
        }
    }

    init {
        lifecycle {
            onMount {
                props.picture?.let {
                    it.attach(
                        take = { samples -> oversample(to = samples, byHand = true) },
                        takeFog = { quality -> chooseFog(quality) },
                        takeShadows = { quality -> chooseShadows(quality) },
                        takeReflections = { quality -> chooseReflections(quality) },
                        takeLook = { to -> chooseLook(to) },
                        flipLook = { flipLook() },
                        tryFront = { tryFront() },
                    )
                    it.tellSamples(samples)
                    it.tellFog(fog)
                    it.tellShadows(shadows)
                    it.tellReflections(reflections)
                    it.tellLook(look)
                }
                window.addEventListener("resize", onResize)
                window.document.addEventListener("visibilitychange", onVisibility)
                window.addEventListener("keydown", onKey)
            }

            onUnmount {
                props.picture?.detach()
                props.changes?.let {
                    it.clock = null
                    it.take = null
                }
                window.removeEventListener("resize", onResize)
                window.document.removeEventListener("visibilitychange", onVisibility)
                window.removeEventListener("keydown", onKey)
                flashTimer?.let { window.clearTimeout(it) }
                flashTimer = null
                // the loading too, where it still runs: nothing is built after this
                scope.cancel()
                running?.let {
                    it.view.dispose()
                    it.clock.dispose()
                }
                running = null
                band?.dispose()
                band = null
                shadowEyes.forEach { it.dispose() }
                shadowEyes = emptyList()
                // the bodies get their suits back first: the scene frees what they wear
                lacquer?.dispose()
                lacquer = null
                stage?.dispose()
                stage = null
                // what the scene holds on the graphics card
                scene?.disposeTree()
                scene = null
                cost?.dispose()
                cost = null
                // (the context itself Kraft gives up when its component stops, since Ultra 0.119.0, ULTRA-00348)
                renderer = null
            }
        }
    }

    override fun VDom.render() {
        div {
            style = "position: relative; width: 100%; height: 100%; overflow: hidden; background: #020308;"

            ThreeJs(
                onReady = { ctx -> build(ctx) },
                onFrame = { frame() },
                createCamera = { aspect ->
                    Three.addon = threeAddon ?: error("three.js is not loaded")

                    Three.addon.createPerspectiveCamera(fov = 35.0, aspect = aspect, near = 0.1, far = STAGE_FAR)
                },
            )

            div {
                id = NOTICE_ID
            }

            div {
                id = HUD_ID
                style = "position: fixed; left: 12px; top: 8px; font: 12px monospace; color: #8a93a8; " +
                    "pointer-events: none; white-space: pre;" + (if (trials.noHud) " display: none;" else "")
            }

            div {
                id = FLASH_ID
                // below the top line's six lines
                style = "position: fixed; left: 12px; top: 112px; font: 15px monospace; color: #d4dbea; " +
                    "pointer-events: none; white-space: pre;" + (if (trials.noHud) " display: none;" else "")
            }
        }
    }

    private fun element(id: String): HTMLElement? = window.document.getElementById(id) as? HTMLElement

    /** Builds the stage at once, and the rest once the figures are there. */
    private fun build(ctx: ThreeJsContext) {
        val show = props.show
        val score = props.score
        val lens = ctx.camera.asPerspectiveCamera ?: error("The live act's camera is not a perspective camera")

        renderer = ctx.renderer
        cost = FrameCost(
            gl = ctx.renderer.asDynamic().getContext(),
            cardClock = props.cardClock,
            whole = bench?.let { run -> { whole, cpu -> run.took(ms = whole, cpu = cpu) } },
        )
        camera = lens
        // a frame is drawn in several goes (the fog's maps have their own): what was drawn is counted over all of them, and
        // set back to nothing in frame(), with every frame that is counted (after loading, a hidden page or a pause the
        // line's first number is too high, for a tenth of a second; which frames the count mixes: L8 at frame())
        ctx.renderer.info.autoReset = false

        val stage = Stage(
            show = show,
            scene = ctx.scene,
            camera = lens,
            renderer = ctx.renderer,
            kick = score.cast.drums.kit.kick,
            fog = fog,
            shadows = shadows,
            reflections = reflections,
            variants = variants,
            opensIn = opening,
            noSky = trials.noSky,
            crowdEyes = trials.crowdEyes,
            drift = trials.drift,
            lightTrials = trials.lights,
        )

        stage.handScenery(next = score.scenery, from = Double.NEGATIVE_INFINITY)
        this.stage = stage
        scene = ctx.scene
        // Nothing is shown until the band stands: Kraft draws every frame from now on, and the stage alone, fully
        // lit, seen from where the camera happens to be, is no picture of the show
        ctx.scene.visible = false

        // the pixels as the oversampling and `?soft` ask for them (the stage starts with the screen's own), and the size
        sample()

        // how far everything before the show is, for an app's progress bar
        val ready = GettingReady { props.picture?.tellReadiness(it) }

        // what the stage makes before the show, a piece a frame while the figures load: in one go it held up the page
        val preparing = scope.launch {
            // (first a frame, so the page shows that it is on its way)
            window.awaitAnimationFrame()

            orWithout("prepared") {
                while (!stage.prepare()) {
                    ready.done(part = Readiness.Part.Stage, share = 0.99 * stage.prepared)
                    window.awaitAnimationFrame()
                }
            }

            ready.done(Readiness.Part.Stage)
        }

        scope.launch {
            // what the scene holds before the band comes: what the band adds is the band's ([BandGlow])
            val stageOnly = ctx.scene.children.toSet()
            val breath = Breath()
            val band = try {
                Notstrom.load(
                    show = show,
                    cast = score.cast,
                    plot = score.plot,
                    strolls = score.strolls,
                    scene = ctx.scene,
                    models = props.models,
                    version = props.version,
                    viewer = viewer,
                    idles = score.idles,
                    trials = trials.band,
                    arrived = { count, of -> ready.done(part = Readiness.Part.Figures, share = count.toDouble() / of) },
                    piece = { breath.piece() },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // without its figures there is no show: the stage stays dark, and the reason is said where a
                // developer looks
                console.error("The live act's band could not be made (its figures are looked for in '${props.models}')", e)
                ready.failed()

                return@launch
            }

            stage.shade(band.drummer.kit.group)

            // the band's own light comes up with the stage's, but the eyes of those whose sheet has them lit from the
            // first moment
            val glow = BandGlow(
                objects = ctx.scene.children.filter { it !in stageOnly && it !== stage.surroundings },
                kept = band.rigs.filterKeys { Members.of(it).dress.litEyes }.values.mapNotNull { it.eyes }.toSet(),
            )

            ready.done(Readiness.Part.Band)
            // the show starts only once the stage has made all it makes before it (with a fast load, the figures can
            // stand before)
            preparing.join()
            // what they wear, then all of it rehearsed unseen, so the show's first picture waits for little: what is made only
            // with the first pose or the first light (the hands' bodies, the fog's maps, the lacquer's room)
            this@LiveAct.band = band
            breath.frame()
            eyesAsChosen()
            skinAsChosen()
            orWithout("rehearsed") {
                stage.rehearse(
                    breath = breath,
                    programs = { ready.done(part = Readiness.Part.Shaders, share = it) },
                    pictures = { ready.done(part = Readiness.Part.Pictures, share = it) },
                )
            }
            ready.done(Readiness.Part.Shaders)
            ready.done(Readiness.Part.Pictures)
            breath.frame()
            val view = View(
                show = show,
                scene = ctx.scene,
                camera = lens,
                rigs = band.rigs,
                plot = score.plot,
                activity = band::seenAt,
                cast = score.cast,
                strolls = score.strolls,
                sheet = score.camera,
                trials = trials.camera,
            )
            // the clock last: it starts to listen to the music and to the page's keys, and from here on nothing can
            // fail before it is kept (and with it given up on unmount)
            val clock = ShowClock(
                show = show,
                notice = element(NOTICE_ID),
                intro = score.plot.intro,
                begun = props.walkInAtOnce,
                opens = opening != WorldLook.Off,
                smooth = props.switches[Switch.Clock] == "smooth",
            )

            clock.start()

            // the frames are counted from here, not from the loading
            since = window.performance.now()
            before = since
            running = Running(stage = stage, band = band, clock = clock, view = view, glow = glow)
            props.changes?.let {
                it.clock = { lastT }
                it.take = ::change
            }
            ctx.scene.visible = true
        }
    }

    /** Runs [work], which only saves the show from waiting: where it fails, the reason is said, and the show goes on without it. */
    private suspend fun orWithout(what: String, work: suspend () -> Unit) {
        try {
            work()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            console.error("The live act could not be $what before the show", e)
        }
    }

    /**
     * One frame, in five phases, in this order; then Kraft draws the scene, also after an early return of the last
     * phase. The order is the order of these five calls (KLANG-00543).
     *
     * 1. [keepTime]: starts the frame's cost clock (read in [housekeeping]) and reads the show's clock; writes the
     *    frame's [ShowStep] (returned, and kept in the steps' memory), [lastT] and the show's energy.
     * 2. [poseBand]: reads the step, the energy, and what the camera and the stage left a frame ago (L1 to L4 below);
     *    writes the band: the falcon's call, the glow, the reach, every place and pose, then what is laid over the
     *    poses (eye contact, the eyes' glow and waver, what goes with a head, breath, the hands), in that order.
     * 3. [lightWorld]: reads the step, the house light and the band as posed; writes the stage ([Stage.light]: the
     *    lamps, the time of day, the lands, the fog and its maps, the mirror, the sky, the crowd), the band's own light
     *    at the stage's level, Sirene's eyes in her shadow (`?eyes=shadow`) and the lacquer's room (`?skin=lacquer`).
     * 4. [placeCamera]: reads the band as posed and [Stage.ghostPull]; writes the camera and the scene's fog
     *    ([View.look]), what goes with the camera ([Stage.follow]: the sky, the fence, the fog's sheets), then the cut: [viewer], the
     *    lens and the camera's speed, and at a cut maybe the pixels.
     * 5. [housekeeping]: the measuring run's step (which may change the picture's qualities and the look), the
     *    counting and judging of the frames (which may change the pixels or the oversampling), the line at the top.
     *    It returns early on a hidden page, on a pause, and in a measuring run once the line is written.
     *
     * Read a frame late, and kept so, since a frame's delay in a look, a glow or a fade is not seen:
     * - L1: the falcon's call ([View.calls]) reads the camera's rounds as the last [View.look] left them: the camera
     *   comes after every body.
     * - L2: the band's glow reads [Stage.world] as the last [Stage.light] left it: the bodies are posed before the
     *   lights.
     * - L3: the frontwoman's reach reads [Stage.shadowReach] of the last frame: the same.
     * - L4: the looks at the camera aim at [viewer], copied after the last frame's look: the camera comes after the
     *   bodies that look at it.
     * - L5: none any more (2026-12-19): the ground fog's sheets fade and are sorted in [Stage.follow], once the
     *   camera stands (till then by where it stood in the last frame).
     * - L6: the sky and the crowd read the pixels' size before this frame's cut or judging may change it: they are
     *   lit with the stage, and one frame at the old size is not seen.
     * - L7: the ground fog's maps read the front lamp's shadow map as the last drawing made it (three.js draws the
     *   shadow maps only while it draws the scene), beside this frame's place of the lamp: the maps are made before
     *   the drawing.
     * - L8: the line at the top counts the last frame's drawing together with this frame's own passes (the fog's
     *   maps, the lacquer's room), since the counts are set back after the line and before Kraft draws (see build()).
     */
    private fun frame() {
        val now = running ?: return

        val step = keepTime(now)

        poseBand(now = now, step = step)
        lightWorld(now = now, step = step)
        placeCamera(now = now, t = step.t)
        housekeeping(now = now, t = step.t)
    }

    /** The first phase of a [frame]: the show's time, the frame's step on it, the sound's energy. */
    private fun keepTime(now: Running): ShowStep {
        cost?.begin()
        val show = props.show
        val t = now.clock.showTime()
        val step = steps.next(t = t, stands = now.clock.stands())
        val energy = show.energyAt(t)

        lastT = t

        show.energy = energy

        return step
    }

    /** The second phase of a [frame]: every place and pose of the band, and what is laid over the poses. */
    private fun poseBand(now: Running, step: ShowStep) {
        val show = props.show
        val t = step.t

        // (the frontwoman holds her arm out for the camera where it comes back to her hand: see `Falcon`; L1)
        now.band.falcon = now.view.calls(t)
        // (the hands and the strings glow where the stage has gone dark for it; L2)
        now.band.glow(WorldLight.glowShare(now.stage.world))
        // (how near the audience the frontwoman may walk; L3)
        now.band.frontwoman?.reach = now.stage.shadowReach
        now.band.play(t)

        // she who plays the trumpet looks at nobody while she plays
        val her = score.cast.trumpet?.player

        eyeContact(
            show = show,
            timing = score.eyeContact,
            pairs = score.plot.arrangement.contacts,
            rigs = now.band.rigs,
            her = her,
            herNotes = her?.let { now.band.playsAt(it) }.orEmpty(),
            t = t,
            skills = { player -> Members.of(player).skills },
        )
        // (`?warm=1` holds everyone's eyes at their full colour, `?warm=0` at rest: to look at them)
        val held = trials.band.warm

        eyesWarm(rigs = now.band.rigs) { player -> held ?: eyeWarmth.at(notes = now.band.playsAt(player), t = t) }
        eyesWaver(show = show, rigs = now.band.rigs, t = t)
        // what goes with a head as it is held at last: after every turn of it above, and before the breath, which
        // widens bones and would blur how the head is read
        now.band.afterPose(t)
        breathing(show = show, rigs = now.band.rigs, t = t, slow = show.energy.slow)
        // every figure's hands with fingers, on the figures as they are held at last (after the breath)
        now.band.placeHands(t)
    }

    /** The third phase of a [frame]: the stage's light and its world, the band's own light, the eyes and the skin. */
    private fun lightWorld(now: Running, step: ShowStep) {
        val house = now.clock.houseAt(step.t)

        now.stage.light(step = step, house = house, waiting = now.clock.waiting())
        // the band's own light at the stage's own level, once every glow of the band is set for this frame (the
        // players, the eyes' warmth above) and before the eyes in the shadows read it
        now.glow.dim(now.stage.glow)

        if (variants.eyes == EyesLook.Shadow) {
            for (eyes in shadowEyes) {
                eyes.update(
                    front = now.stage.front,
                    lamp = now.stage.frontLamp,
                    planeZ = now.stage.shadowsAt,
                    bend = now.stage::shadowsBend,
                    ghosts = now.stage.ghosts,
                    dark = WorldLight.glowShare(now.stage.world),
                    screen = now.stage.screen,
                    step = step,
                )
            }
        }

        lacquer?.takeIf { it.worn }?.light(house = house, world = now.stage.world)
    }

    /** The fourth phase of a [frame]: the camera, what goes with it, and whether it cut. */
    private fun placeCamera(now: Running, t: Double) {
        now.view.look(t = t, back = now.stage.ghostPull, falconer = now.band.frontwoman != null)
        now.stage.follow()
        camera?.let { lens ->
            val placedAt = window.performance.now()
            val dt = (placedAt - cameraAt) / 1000.0
            val moved = lens.position.distanceTo(viewer)
            val zoomed = abs(lens.fov - lastFov)
            val cut = CameraCut.cuts(moved = moved, zoomed = zoomed, dt = dt, speed = cameraSpeed, zooming = lensSpeed)

            // the camera cut since the last frame: where the show has had room, the picture takes a step up in
            // sharpness now, where the change is not seen (KLANG-00494)
            if (adapts && cut && sharpness.cut()) {
                sample()
            }

            // how fast the camera goes, from the frames that are no cut (NaN-guard: the first frame has no time or
            // lens before it, and keeps the speeds as they were)
            if (!cut && dt > 0.0 && !zoomed.isNaN()) {
                cameraSpeed = moved / dt
                lensSpeed = zoomed / dt
            }

            viewer.copy(lens.position)
            lastFov = lens.fov
            cameraAt = placedAt
        }
    }

    /**
     * The last phase of a [frame]: the measuring run's step, the counting and judging of the frames, the line at the
     * top. Its early returns end the frame; Kraft draws it all the same.
     */
    private fun housekeeping(now: Running, t: Double) {
        val show = props.show
        val nowMs = window.performance.now()

        bench?.let { run ->
            if (run.frame(nowMs)) {
                benchStep(run)
            }
        }

        if (window.document.asDynamic().hidden == true) {
            // nobody sees the page: some browsers go on with a frame a second, which says nothing about the
            // machine. The counting starts anew with each of them, so none is counted or judged
            recount(nowMs)

            return
        }

        val long = nowMs - before > PAUSE_MS

        if (long && !lastLong) {
            // a long frame between frames of the usual length is a pause, not the picture's cost: the browser stopped
            // drawing for a while without saying so (a window covered, a machine asleep). Neither counted nor judged,
            // nor told to the picture test: the counting starts anew (the maintainer, 2026-11-27: "when i leave the
            // window i get 'slowest frame of seconds'"). A long frame after a long one is this machine's pace: it is
            // counted and judged like any other, so a machine that draws slower than a frame a second is still
            // measured, and steps down by itself
            lastLong = true
            recount(nowMs)

            return
        }

        lastLong = long

        props.frameTimes?.invoke(nowMs - before)
        worst = maxOf(worst, nowMs - before)
        before = nowMs
        counted++

        if (nowMs - since >= 500) {
            fps = counted * 1000 / (nowMs - since)
            props.picture?.tellFps(fps)
            cost?.read()?.let { (cpu, gpu) ->
                props.picture?.tellCost(cpuMs = cpu, gpuMs = gpu)
                costShown = frameCostWords(cpuMs = cpu, gpuMs = gpu)
            }
            worstShown = worst.toFixed(0)
            counted = 0
            worst = 0.0
            since = nowMs

            if (adapts && sharpness.judge(fps)) {
                sample()
            }

            // one step fewer samples where the frames stay slow, as the key o changes them (`stepsDown`); never
            // below 1x: 0.5x is a choice by hand only
            val below = Oversampling.below(samples)

            if (props.stepsDown && below != null && downshift.judge(fps = fps, byHand = byHand)) {
                oversample(to = below, byHand = false)
            }
        }

        // the line is written ten times a second, not with every frame: writing it makes the page lay itself out
        if (nowMs - hudAt >= HUD_MS && !trials.noHud) {
            hudAt = nowMs

            val line = hud ?: element(HUD_ID).also { hud = it }
            val drawn = renderer?.info?.render

            val run = bench

            if (run != null) {
                // the measuring run: its table so far in place of the line, in a type with letters of one width
                line?.style?.fontFamily = "monospace"
                line?.style?.background = "rgba(0, 0, 0, 0.85)"
                line?.style?.color = "#fff"
                line?.style?.opacity = "1"
                line?.style?.padding = "8px"
                line?.textContent = run.line() + "\n\n" + benchTable(run)

                return
            }

            // in lines of a few items each, so it stays within a window's width (the `white-space: pre` keeps the breaks)
            line?.textContent = listOf(
                listOf(
                    "music: ${show.music.source}",
                    "camera: ${now.view.what()}",
                    "seed ${show.seed}",
                    "t ${t.toFixed(2)} s",
                    "beat ${show.beatAt(t).toFixed(2)}",
                ),
                listOf(
                    "${fps.toFixed(0)} fps",
                    "slowest frame $worstShown ms",
                    costShown,
                    "pixels ${pixels.toFixed(2)}x",
                    "${drawn?.calls ?: "-"} draws, ${drawn?.triangles ?: "-"} triangles",
                ),
                listOf(
                    "oversampling ${Oversampling.label(samples)} (key o)",
                    "fog ${fog.word} (key g)",
                    "shadows ${shadows.word}",
                    "reflections ${reflections.word}",
                ),
                listOf(
                    "${look.line()} (key x)",
                    "${variants.stageLine()} (key m)",
                    "${variants.floorLine(reflections)} (key p)",
                    "${variants.hazeLine(fog)} (key h)",
                    "${variants.vistaLine()} (key b)",
                ),
                listOf(
                    "${variants.eyesLine()} (key i)",
                    "${variants.skinLine()} (key l)",
                    "${variants.worldLine()}${if (now.stage.worldOpens) " (opening)" else ""}${now.stage.visiting?.let { " (${it.word} visits)" } ?: ""} (key n)",
                    variants.ghostsLine(),
                    "${variants.underworldLine(reflections)} (key v)",
                ),
            ).joinToString("\n") { items -> items.joinToString("  |  ") }
        }

        // what the next drawing counts is this frame's alone (see build())
        renderer?.info?.reset()

        frames++

        if (frames > 2) {
            // for whoever takes a picture of the page: the show has drawn
            window.asDynamic().__ready = true
        }
    }

    /**
     * Says [line] for two seconds below the line at the top (`stage: fence`): what a variant's key just chose. A key
     * pressed again before that writes its own line, for two seconds from then. Not with `?nohud`.
     */
    /**
     * The picture turned to the measuring run's step ([Bench.current]): its land, and its cut left out of the picture
     * as it was chosen before the first step; after the last step, that picture again.
     */
    private fun benchStep(run: Bench) {
        val from = benchFrom ?: BenchFrom(look = variants, fog = fog, shadows = shadows, reflections = reflections, samples = samples)
            .also { benchFrom = it }
        val step = run.current
        val cut = step?.cut ?: BenchCut.None
        val least = cut == BenchCut.Least

        chooseLook(from.look.copy(vista = step?.vista ?: from.look.vista))
        chooseFog(if (cut == BenchCut.NoFog || least) FogQuality.Off else from.fog)
        chooseShadows(if (cut == BenchCut.LowShadows || least) ShadowQuality.Low else from.shadows)
        chooseReflections(if (cut == BenchCut.NoMirror || least) ReflectionQuality.Off else from.reflections)
        oversample(to = if (cut == BenchCut.HalfPixels || least) from.samples / 2 else from.samples, byHand = true)

        console.log(benchTable(run))
    }

    /** The measuring run's table with the machine's pixels and the picture's qualities above it. */
    private fun benchTable(run: Bench): String {
        val from = benchFrom
        val size = renderer?.domElement?.let { "${it.width} x ${it.height}" } ?: "-"

        return run.table(
            head = "bench: canvas $size at the first step, fog ${from?.fog?.word}, shadows ${from?.shadows?.word}, " +
                "reflections ${from?.reflections?.word}, oversampling ${from?.samples}",
        )
    }

    private fun flash(line: String) {
        val shown = element(FLASH_ID) ?: return

        shown.textContent = line
        flashTimer?.let { window.clearTimeout(it) }
        flashTimer = window.setTimeout({
            shown.textContent = ""
            flashTimer = null
        }, FLASH_MS)
    }

    /**
     * The variants shown turned to [to] (a variant's own key, or a choice through [Props.picture]): each one that
     * differs is turned as it is (the stage builds what it needs, Sirene's eyes and the band's skin are put on or
     * off), and the line at the top says it for two seconds (each changed variant's line, where several changed).
     * The other side of the key x stays as it was ([LookFlip.tune]). Tells [Props.picture].
     */
    private fun chooseLook(to: LookVariants) {
        val was = variants

        if (to == was) {
            return
        }

        look = look.tune(to)

        val lines = listOfNotNull(
            to.stageLine().takeIf { to.stage != was.stage },
            to.floorLine(reflections).takeIf { to.floor != was.floor },
            to.hazeLine(fog).takeIf { to.haze != was.haze },
            to.eyesLine().takeIf { to.eyes != was.eyes },
            to.skinLine().takeIf { to.skin != was.skin },
            to.worldLine().takeIf { to.world != was.world },
            to.ghostsLine().takeIf { to.ghosts != was.ghosts },
            to.underworldLine(reflections).takeIf { to.underworld != was.underworld },
            to.vistaLine().takeIf { to.vista != was.vista },
        )

        // the stage turns to all of them at once, as for the key x: a variant that stays the same stays as it is
        steps.changedByHand()
        stage?.turn(to)
        eyesAsChosen()
        skinAsChosen()
        flash(lines.joinToString("  |  "))
        props.picture?.tellLook(look)
    }

    /**
     * The front lamp by hand (the key f, or [Props.picture]): full on in the next colour to try ([Stage.tryFront]), a
     * change by hand like a look's.
     */
    private fun tryFront() {
        steps.changedByHand()
        stage?.tryFront()
    }

    /**
     * The whole look flipped (the key x, or [Props.picture]): the other side shown as it was last tuned
     * ([LookFlip.flip]), and the line at the top says which for two seconds. Tells [Props.picture].
     */
    private fun flipLook() {
        look = look.flip()
        steps.changedByHand()
        stage?.turn(variants)
        eyesAsChosen()
        skinAsChosen()
        flash(look.line())
        props.picture?.tellLook(look)
    }

    /**
     * The eyes of those who have them in their shadow ([Members.ghostEyed]: the skill `GhostEyes`, where the song's
     * score does not leave it out) as [variants] say: in their shadows ([ShadowEyes]) where it is chosen and the band
     * stands, made where there are none; resting where they are not chosen (their faces' eyes are theirs again from
     * the next frame on), kept for the next time.
     */
    private fun eyesAsChosen() {
        val wanted = variants.eyes == EyesLook.Shadow
        val rigs = band?.rigs
        val into = scene

        if (wanted && shadowEyes.isEmpty() && rigs != null && into != null && GhostEyes !in score.resting) {
            shadowEyes = Members.ghostEyed.mapNotNull { player -> rigs[player]?.let { ShadowEyes.of(scene = into, rig = it) } }
        }

        if (!wanted) {
            shadowEyes.forEach { it.rest() }
        }
    }

    /**
     * The band's skin as [variants] say: lacquer ([Lacquer]) where it is chosen and the band stands, made where there
     * is none; taken off where it is not chosen (the bodies wear their suits again from the next frame on), kept for
     * the next time ([Lacquer.wear]).
     */
    private fun skinAsChosen() {
        val wanted = variants.skin == SkinLook.Lacquer
        val band = band
        val drawer = renderer

        if (wanted && lacquer == null && band != null && drawer != null) {
            lacquer = Lacquer.of(
                renderer = drawer,
                bodies = band.bodies,
                brass = listOfNotNull(band.frontwoman?.trumpet?.brass),
                fibres = trials.band.fibres,
            )
        }

        lacquer?.wear(wanted)
    }

    /** Starts the counting of frames anew at [nowMs]: what was counted so far is not judged. */
    private fun recount(nowMs: Double) {
        cost?.forget()
        since = nowMs
        before = nowMs
        counted = 0
        worst = 0.0
    }

    /**
     * The oversampling at [to] samples (one of [Oversampling.STEPS]; another is not taken): the pixels judged anew
     * from full, and drawn so. [byHand]: the key o or a choice from outside, which holds (no step down by itself
     * after it). Tells [Props.picture].
     */
    private fun oversample(to: Double, byHand: Boolean) {
        if (to !in Oversampling.STEPS) {
            return
        }

        samples = to
        this.byHand = this.byHand || byHand
        sharpness.reset(full = screenRatio())
        sample()
        props.picture?.tellSamples(samples)
    }

    /**
     * The fog on the floor at [quality], at once: the stage makes it anew where it is another (before the stage is
     * built, it is built so). The mirror in the floor stays as it is: the reflections decide it ([chooseReflections]).
     * Tells [Props.picture].
     */
    private fun chooseFog(quality: FogQuality) {
        fog = quality
        stage?.fog(quality)
        props.picture?.tellFog(quality)
    }

    /** The lamps' shadows at [quality], at once ([Stage.shadows]). Tells [Props.picture]. */
    private fun chooseShadows(quality: ShadowQuality) {
        shadows = quality
        stage?.shadows(quality)
        props.picture?.tellShadows(quality)
    }

    /**
     * The mirror floor's reflections at [quality], at once ([Stage.reflections]): off, the mirror floor is drawn plain
     * and its pictures are freed; on, it mirrors again where the look has it. Tells [Props.picture].
     */
    private fun chooseReflections(quality: ReflectionQuality) {
        reflections = quality
        steps.changedByHand()
        stage?.reflections(quality)
        props.picture?.tellReflections(quality)
    }

    /**
     * Sets the renderer's pixels: the screen's (at most 2) or fewer where the frames come too slowly ([sharpness]),
     * or the fewest from the start ([soft]), times the oversampling chosen, each way.
     */
    private fun sample() {
        renderer?.setPixelRatio(pixels * sqrt(samples))
        resize()
    }

    /** The picture follows the box's size. */
    private fun resize() {
        val box = dom?.unsafeCast<HTMLElement>() ?: return
        val width = box.clientWidth
        val height = box.clientHeight

        if (width <= 0 || height <= 0) {
            return
        }

        renderer?.setSize(width, height)
        camera?.let {
            it.aspect = width.toDouble() / height.toDouble()
            it.updateProjectionMatrix()
        }
    }

    private companion object {
        /**
         * A frame longer than this, in milliseconds, between shorter ones is a pause the browser made, not the
         * picture's cost: neither counted nor judged. The machine test's clock leaves out the same (apps/common's
         * `FrameClock.GAP_MS`).
         */
        const val PAUSE_MS = 1000.0

        const val NOTICE_ID = "liveact-notice"
        const val HUD_ID = "liveact-hud"
        const val FLASH_ID = "liveact-flash"

        /** How long a variant's key's line stays, in milliseconds. */
        const val FLASH_MS = 2000

        /** The line is written this often, in milliseconds. */
        const val HUD_MS = 100.0

        /** The screen's pixels for each of the page's, each way, as it is now; at most 2. */
        fun screenRatio(): Double = minOf(window.devicePixelRatio, 2.0)
    }
}
