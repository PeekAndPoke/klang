/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.camera

import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.Cast
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.band.StagePlot
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.fromTyping
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.smoother
import io.peekandpoke.klang.viz.liveact.stage.Fence
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.applyQuaternion
import io.peekandpoke.klang.workshop.threejs.asLight
import io.peekandpoke.klang.workshop.threejs.asSkinnedMesh
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.cross
import io.peekandpoke.klang.workshop.threejs.distanceTo
import io.peekandpoke.klang.workshop.threejs.fog
import io.peekandpoke.klang.workshop.threejs.getWorldPosition
import io.peekandpoke.klang.workshop.threejs.getWorldQuaternion
import io.peekandpoke.klang.workshop.threejs.isMesh
import io.peekandpoke.klang.workshop.threejs.setY
import io.peekandpoke.kraft.addons.threejs.js.DirectionalLight
import io.peekandpoke.kraft.addons.threejs.js.PerspectiveCamera
import io.peekandpoke.kraft.addons.threejs.js.Scene
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.browser.window
import org.w3c.dom.events.Event
import org.w3c.dom.events.KeyboardEvent

// Where the camera is: a fixed look where the page asks for one, else the choreography, else the total.

/**
 * Places [camera] for each frame ([look]): a fixed look where the camera's tools for trials ask for one ([trials],
 * the address's, read by the live act), else the choreography (when the song is there; `?still`: the wide view
 * only), else the total. The choreography goes by
 * where each player stands and the arcs round them ([plot], the song's stage plot and its arrangement), when they
 * play ([activity]; none while they stroll, see `Notstrom.seenAt`), who plays what and who plays seldom ([cast]: the
 * looks at the drummer and the marimba's player, the close shots of each player's hands) and who strolls
 * ([strolls], the score's: see `Score.strolls`), and what the song's camera sheet says ([sheet]): see
 * [Choreography].
 *
 * The camera by hand: a key takes it over from the choreography, until 0 or Escape gives it back (where Esc
 * also closes what the live act is shown in, as in the app, only 0 is of use).
 * ```
 *   q the total    w the stadium shot    e from the left    r from above    t from the right    y (or z) from the floor
 *   u the reverse total, from behind the drummer (hovering)
 *   9 the next of all the stage's angles, one after the other (the keys above have only some of them)
 *   1 to 6 a player (drums, lead guitar, frontwoman, bass, rhythm guitar, marimba); the same key again: their next look
 *   7 the hands of the last player chosen, up close; again: the next close shot of them (h is the haze's, in LiveAct)
 *   a a flight round the whole band (again: the other way round)    s a slow way round the last player chosen
 *   d a dolly zoom back to the total from wherever the camera is; a plain cut where the camera looks away from the
 *     total (the reverse total, the drummer over his shoulder, behind the band): the dolly would swing it right round;
 *     and from a close shot of the hands
 * ```
 * The keys are heard from the window until [dispose].
 */
class View(
    private val show: Show,
    private val scene: Scene,
    private val camera: PerspectiveCamera,
    private val rigs: Map<Player, Rig>,
    plot: StagePlot,
    activity: (Player) -> List<Double>,
    cast: Cast,
    strolls: Player?,
    sheet: CameraSheet,
    private val trials: CameraTrials,
) {
    /** The camera on the players' hands, for the choreography and by hand alike. */
    private val handShots = HandShots(rigs)

    /** The close shots of each player's hands, by what they play in this song. */
    private var hands: Map<Player, List<HandLook>> = handLooksOf(cast)

    /** A bar, in seconds. */
    private var bar: Double = show.bar

    /** The looks at each player, clear of the others where they stand. */
    private var looks: Map<Player, List<Placement>> = looksOn(homes = plot.places, cast = cast)

    /** The camera's choreography, when the song is there (`?still`: the wide view only). */
    private var choreography: Choreography? =
        choreographyOf(plot = plot, activity = activity, seldom = cast.seldom, strolls = strolls, after = 0.0, sheet = sheet)

    private fun choreographyOf(
        plot: StagePlot,
        activity: (Player) -> List<Double>,
        seldom: List<Player>,
        strolls: Player?,
        after: Double,
        sheet: CameraSheet,
        memory: CameraMemory = CameraMemory.NONE,
    ): Choreography? = if (show.song != null && !trials.still) {
        Choreography(
            show = show,
            rigs = rigs,
            looks = looks,
            arcs = plot.arrangement.arcs,
            activity = activity,
            seldom = seldom,
            strolls = strolls,
            force = forcedKind(trials.move),
            sitting = plot.places.filterValues { it.sits }.keys,
            after = after,
            arcless = plot.places.keys.filterNot { arcHasRoom(player = it, homes = plot.places, arcs = plot.arrangement.arcs) }.toSet(),
            sheet = sheet,
            hands = hands,
            handShots = handShots,
            memory = memory,
        )
    } else {
        null
    }

    /**
     * The show goes on with another song (KLANG-00481), whose band has the stage plot [plot] and the [cast] and begins
     * [after] that moment on the show's clock, with its camera sheet [sheet]; [t]: now. The camera's rounds are
     * counted anew from the song's start, by the show's bar as it is now (call it once the show has taken the song),
     * and go on from what the camera showed in the song before (KLANG-00489: the memory carries over, so no song
     * begins with the order the last one did). Where the camera is on a look, it comes back to the total by the dolly
     * zoom it has by hand ([Hand.Back]), and the rounds have it from there.
     */
    fun retake(
        plot: StagePlot,
        activity: (Player) -> List<Double>,
        cast: Cast,
        strolls: Player?,
        sheet: CameraSheet,
        after: Double,
        t: Double,
    ) {
        if (choreography == null) {
            return
        }

        // what the song before showed, up to now
        val memory = choreography?.memoryAt(t) ?: CameraMemory.NONE

        bar = show.bar
        looks = looksOn(homes = plot.places, cast = cast)
        this.hands = handLooksOf(cast)
        val made = choreographyOf(
            plot = plot,
            activity = activity,
            seldom = cast.seldom,
            strolls = strolls,
            after = after,
            sheet = sheet,
            memory = memory,
        )

        choreography = made
        lookOf.clear()
        handsOf.clear()
        hand = null
        // (a camera that looks away from the total would be swung right round on the way: it cuts, as by hand)
        returning = shown?.takeIf { made != null && !made.away(it) && !shownClose }?.let { Hand.Back(shot = it, from = t) }
    }

    /** `?view=side`, or stadium, or a player's name, or `hands-<player>-<n>` (a close shot of their hands): a fixed camera. */
    private val view: String = trials.view

    /**
     * `?head=<player>[&from=side|front|back|threequarter]`: a close look at one head, with a plain inspection light,
     * to judge a head's shape (a still for the maintainer; no part of the show).
     */
    private val inspect: DirectionalLight? = if (trials.head != null) {
        scene.add(Three.addon.createAmbientLight(0xffffff, 0.9))

        val light = Three.addon.createDirectionalLight(0xffffff, 2.2)

        scene.add(light)
        scene.add(light.target)

        // &outline: the bare shape, black on white (pattern and glitter hide a profile)
        if (trials.outline) {
            scene.background = Three.addon.createColor(0xffffff)
            scene.fog = null
        }

        light
    } else {
        null
    }

    private var label: String = "fixed"
    private var hand: Hand? = null

    /** After a change of song ([retake]): the way back to the total from where the camera was; null once it is there. */
    private var returning: Hand.Back? = null
    private var shown: Shot? = null

    /** Whether [shown] is a close shot of the hands: the way back from it is a cut (see [Choreography.close]). */
    private var shownClose: Boolean = false
    private var clock: Double = 0.0
    // (the one the keys 7 and s act on before any key 1 to 6 chose one: a choice of the keys, KLANG-00544)
    private var player: Player = Player.Skalpell
    private val lookOf: MutableMap<Player, Int> = mutableMapOf()

    /** Which close shot of each player's hands the key h showed last. */
    private val handsOf: MutableMap<Player, Int> = mutableMapOf()
    private var way: Int = 1

    /** Which of the stage's angles the key 9 showed last; none yet. */
    private var angleAt: Int = -1

    private val keyListener: ((Event) -> Unit)? = if (choreography != null) ({ event: Event -> onKey(event) }) else null

    init {
        keyListener?.let { window.addEventListener("keydown", it) }
    }

    // The haze that darkens what is far begins at the stage as seen from the start position. From further away it
    // begins that much later, so the stage is as clear from the back of the audience as from its front.
    private val fogNear: Double = scene.fog?.near ?: 0.0
    private val fogDeep: Double = scene.fog?.let { it.far - it.near } ?: 0.0
    private val usual: Double = HOME.pos.distanceTo(HOME.at)

    /**
     * How far the one who strolls holds her left arm out for the camera at [t], 0 to 1 (see [Choreography.calls]):
     * ask before her figure is posed in the frame.
     */
    fun calls(t: Double): Double = choreography?.calls(t) ?: 0.0

    /**
     * Places the camera for the frame at [t]. Call it after everything that moves a figure. [back]: how far the
     * total stands further back than usual, in metres (for the ghosts, `Stage.ghostPull`). [falconer]: whether the
     * one who strolls has her left hand free for the camera to land on (see [Choreography.falconer]).
     */
    fun look(t: Double, back: Double = 0.0, falconer: Boolean = false) {
        choreography?.back = back
        choreography?.falconer = falconer
        place(t)

        scene.fog?.let { fog ->
            fog.near = fogNear + max(0.0, camera.position.distanceTo(HOME.at) - usual)
            fog.far = fog.near + fogDeep
        }
    }

    /** What the camera is doing just now, in words (for the line at the top). */
    fun what(): String = label

    /** Stops listening to the keys. */
    fun dispose() {
        keyListener?.let { window.removeEventListener("keydown", it) }
    }

    /** The camera by hand: what a key asked for. */
    private sealed class Hand {
        /** When the move began, by the show's clock; null for what stands still. */
        open val from: Double? get() = null

        /** What it shows, in words. */
        abstract val words: String

        data object Home : Hand() {
            override val words: String get() = "total"
        }

        class Fixed(val subject: Subject) : Hand() {
            override val words: String get() = subject.words
        }

        class Circle(override val from: Double, val way: Int) : Hand() {
            override val words: String get() = "circle round the band"
        }

        class Arc(override val from: Double, val way: Int, val player: Player) : Hand() {
            override val words: String get() = "arc round ${player.key}"
        }

        class Back(override val from: Double, val shot: Shot) : Hand() {
            override val words: String get() = "dolly back"
        }
    }

    private fun onKey(event: Event) {
        val e = event as? KeyboardEvent ?: return

        if (e.ctrlKey || e.metaKey || e.altKey || event.fromTyping()) {
            return
        }

        val k = e.key.lowercase()
        val angle = ANGLE_KEYS[k]
        val last = shown

        when {
            k == "0" || k == "escape" -> hand = null

            k == "q" -> hand = Hand.Home

            angle != null -> hand = Hand.Fixed(Subject.Angle(angle))

            k == "9" -> {
                angleAt = (angleAt + 1) % ANGLES.size
                hand = Hand.Fixed(Subject.Angle(ANGLES[angleAt]))
            }

            k >= "1" && k <= "6" -> {
                val chosen = ORDER[k.first().digitToInt() - 1]
                val theirs = looks.getValue(chosen)
                val before = lookOf[chosen] ?: 0

                lookOf[chosen] = if (chosen == player && hand is Hand.Fixed) (before + 1) % theirs.size else before
                player = chosen
                hand = Hand.Fixed(Subject.OnPlayer(player = chosen, look = theirs[lookOf.getValue(chosen)]))
            }

            k == "7" -> {
                val theirs = hands[player].orEmpty()

                if (theirs.isNotEmpty()) {
                    val shownNow = (hand as? Hand.Fixed)?.subject

                    handsOf[player] = if (shownNow is Subject.OnHands && shownNow.player == player) {
                        ((handsOf[player] ?: 0) + 1) % theirs.size
                    } else {
                        handsOf[player] ?: 0
                    }
                    hand = Hand.Fixed(Subject.OnHands(player = player, look = theirs[handsOf.getValue(player)]))
                }
            }

            k == "a" -> {
                way = -way
                hand = Hand.Circle(from = clock, way = way)
            }

            k == "s" -> {
                way = -way
                hand = Hand.Arc(from = clock, way = way, player = player)
            }

            k == "d" && last != null -> {
                // a camera that looks away from the total would be swung right round on the way, and one on the hands
                // would close its lens to a narrow zoom: it cuts
                hand = if (choreography?.away(last) == false && !shownClose) {
                    Hand.Back(from = clock, shot = Shot(pos = last.pos.clone(), at = last.at.clone(), fov = last.fov))
                } else {
                    Hand.Home
                }
            }

            else -> Unit
        }
    }

    /** The camera by hand at [t], or null when the choreography has it. A flight that is over leaves the total. */
    private fun byHand(t: Double, choreography: Choreography): Shot? {
        val now = hand ?: return null
        val home = choreography.home(t)
        val u = now.from?.let { max(0.0, t - it) } ?: 0.0

        label = "by hand: " + now.words

        when (now) {
            is Hand.Fixed -> {
                val subject = now.subject

                // the reverse total hovers here too
                return if (subject is Subject.Angle && subject.angle === REVERSE) choreography.reverse(t) else choreography.shot(subject, t)
            }

            is Hand.Circle -> if (u < HAND_CIRCLE * bar) {
                return choreography.circleBy(way = now.way, u = u / (HAND_CIRCLE * bar), home = home)
            }

            is Hand.Arc -> return choreography.arcBy(player = now.player, way = now.way, u = min(1.0, u / (9 * bar)))

            is Hand.Back -> if (u < 5 * bar) {
                return choreography.back(shot = now.shot, home = home, u = smoother(u / (5 * bar)))
            }

            Hand.Home -> Unit
        }

        hand = Hand.Home

        return home
    }

    /** The camera on its way back to the total after a change of song ([returning]) at [t]; null once it is there. */
    private fun comingBack(t: Double, choreography: Choreography): Shot? {
        val now = returning ?: return null
        val u = max(0.0, t - now.from)

        if (u >= RETURN) {
            returning = null

            return null
        }

        label = "back to the total for the next song"

        return choreography.back(shot = now.shot, home = choreography.home(t), u = smoother(u / RETURN))
    }

    private fun place(t: Double) {
        clock = t

        if (trials.shadowsOnly) {
            shadowsOnly()
        }

        val headRig = trials.head?.let { head -> Player.of(head)?.let { rigs[it] } }
        val viewRig = Player.of(view)?.let { rigs[it] }
        val viewHands = handsView()
        val choreography = choreography

        when {
            headRig != null -> inspectHead(headRig)

            trials.cam != null -> {
                val c = numbers(trials.cam)
                val a = numbers(trials.at)

                camera.position.set(c(0), c(1), c(2))
                camera.lookAt(a(0), a(1), a(2))
            }

            view == "stadium" -> {
                camera.position.set(STADIUM.pos.first, STADIUM.pos.second, STADIUM.pos.third)
                camera.lookAt(STADIUM.at.first, STADIUM.at.second, STADIUM.at.third)

                if (camera.fov != STADIUM.fov) {
                    camera.fov = STADIUM.fov
                    camera.updateProjectionMatrix()
                }
            }

            view == "reverse" -> {
                camera.position.set(REVERSE.pos.first, REVERSE.pos.second, REVERSE.pos.third)
                camera.lookAt(REVERSE.at.first, REVERSE.at.second, REVERSE.at.third)

                if (camera.fov != REVERSE.fov) {
                    camera.fov = REVERSE.fov
                    camera.updateProjectionMatrix()
                }
            }

            view == "side" -> {
                camera.position.set(8.5, 2.2, 5.5)
                camera.lookAt(0.0, 1.0, -0.4)
            }

            viewHands != null -> {
                val shot = handShots.shot(subject = viewHands, t = t)

                camera.position.copy(shot.pos)
                camera.lookAt(shot.at)

                if (abs(camera.fov - shot.fov) > 1e-3) {
                    camera.fov = shot.fov
                    camera.updateProjectionMatrix()
                }
            }

            viewRig != null -> {
                val p = viewRig.root.position

                camera.position.set(p.x + 1.6, 1.5, p.z + 4.2)
                camera.lookAt(p.x, 1.0, p.z)
            }

            choreography != null -> {
                val held = byHand(t, choreography)
                val mine = held ?: comingBack(t, choreography)
                val shot = mine ?: choreography.at(t)

                if (mine == null) {
                    label = choreography.label
                }

                shown = shot
                shownClose = when {
                    held != null -> (hand as? Hand.Fixed)?.subject is Subject.OnHands
                    mine != null -> false
                    else -> choreography.close
                }
                camera.position.copy(shot.pos)
                camera.lookAt(shot.at)

                if (abs(camera.fov - shot.fov) > 1e-3) {
                    camera.fov = shot.fov
                    camera.updateProjectionMatrix()
                }
            }

            else -> {
                camera.position.set(0.0, 1.85, 9.4)
                camera.lookAt(0.0, 1.0, 0.0)
            }
        }
    }

    /**
     * The close shot of the hands the page asks for (`?view=hands-skalpell-1`: the second of the lead guitarist's),
     * kept; null where it asks for none.
     */
    private var viewedHands: Subject.OnHands? = null

    private fun handsView(): Subject.OnHands? {
        val words = view.split("-")

        if (words.firstOrNull() != "hands") {
            return null
        }

        val player = Player.of(words.getOrNull(1)) ?: return null
        val theirs = hands[player].orEmpty()
        val look = theirs.getOrNull(words.getOrNull(2)?.toIntOrNull() ?: 0) ?: return null

        return viewedHands?.takeIf { it.player == player && it.look === look }
            ?: Subject.OnHands(player = player, look = look).also { viewedHands = it }
    }

    /**
     * `?shadowsonly`: whatever throws a shadow (the band, its instruments, the snakes, the kit) is not drawn, and
     * still throws it, as Rune's snakes are made (ShadowHair); the fence's wires are hidden. Each frame, so what is
     * made later is caught too.
     */
    private fun shadowsOnly() {
        scene.traverse { o ->
            // the fence's wires too, which stand before the shadows
            if (o.isMesh && o.renderOrder == Fence.ORDER) {
                o.visible = false
            }

            if (o.isMesh && o.asDynamic().castShadow == true) {
                val material: dynamic = o.asDynamic().material
                val all: Array<dynamic> = if (js("Array").isArray(material) as Boolean) material.unsafeCast<Array<dynamic>>() else arrayOf(material)

                for (m in all) {
                    m.colorWrite = false
                    m.depthWrite = false
                }
            }
        }
    }

    /** The close look at [rig]'s head (`?head=`). */
    private fun inspectHead(rig: Rig) {
        // &down=0.3: look that far below the head (the chest); &far=1.8: from that far off
        val down = trials.down
        val at = rig.bone("head").getWorldPosition(vec()).add(vec(0.0, 0.07 * rig.height / 1.6 - down, 0.0))
        val fromKey = trials.from
        val from = InspectFrom.of(fromKey) ?: error("No such side to look at a head from: '$fromKey'")
        // by where the face looks just now, not the body: a profile stays a profile when the head is turned
        val ahead = rig.faceAhead.clone().applyQuaternion(rig.bone("head").getWorldQuaternion(quat())).setY(0.0).normalize()
        val side = vec(0.0, 1.0, 0.0).cross(ahead)
        val toward = side.multiplyScalar(from.x).addScaledVector(ahead, from.z).add(vec(0.0, from.y, 0.0))

        camera.position.copy(at).addScaledVector(toward.normalize(), trials.far)
        camera.lookAt(at)

        if (camera.fov != 24.0) {
            camera.fov = 24.0
            camera.updateProjectionMatrix()
        }

        if (trials.outline) {
            // nothing but this figure: no light, no stage, no instrument, nobody else
            scene.traverse { o ->
                val light = o.asLight

                if (light != null) {
                    light.intensity = 0.0
                } else if (o.isMesh && o.asSkinnedMesh == null) {
                    // TMP-SHIRT: with &withprop, what the figure holds stays (whatever lies within reach of its chest)
                    val near = js("window.location.search").unsafeCast<String>().contains("withprop") &&
                        o.asDynamic().castShadow == true &&
                        o.getWorldPosition(vec()).distanceTo(rig.bone("chest").getWorldPosition(vec())) < 1.2

                    o.visible = near
                }
            }

            for (other in rigs.values) {
                other.root.visible = other === rig
            }
        }

        inspect?.let { light ->
            light.position.copy(camera.position).add(vec(0.4, 0.8, 0.0))
            light.target.position.copy(at)
        }
    }

    /** Where `&from=` puts the camera, against the face: to its side, ahead, up. */
    private enum class InspectFrom(val key: String, val x: Double, val y: Double, val z: Double) {
        Side("side", x = 1.0, y = 0.05, z = 0.0),
        Front("front", x = 0.0, y = 0.05, z = 1.0),
        Back("back", x = 0.0, y = 0.1, z = -1.0),
        ThreeQuarter("threequarter", x = 0.7, y = 0.1, z = 0.7);

        companion object {
            fun of(key: String): InspectFrom? = entries.firstOrNull { it.key == key }
        }
    }

    private companion object {
        /** After a change of song: how long the camera takes back to the total, in seconds. */
        const val RETURN = 6.0

        /** How long the circle round the band takes by hand (the key a), in bars: slower than it was (16). */
        const val HAND_CIRCLE = 22

        /** The keys for a fixed angle on the stage. */
        val ANGLE_KEYS: Map<String, Placement> =
            mapOf(
                "e" to ANGLES[0], "r" to ANGLES[1], "t" to ANGLES[2], "y" to ANGLES[3], "z" to ANGLES[3], "w" to STADIUM,
                "u" to REVERSE,
            )

        /**
         * `?move=`: the kind every round is made. The prototype takes any word here: an empty one leaves it to the
         * seed, and one that names no kind gives rounds that run as looks.
         */
        fun forcedKind(move: String?): RoundKind? {
            if (move.isNullOrEmpty()) {
                return null
            }

            return RoundKind.of(move) ?: RoundKind.Looks
        }

        /**
         * Numbers with commas between them (`cam=1,2,3`), read as JavaScript's `Number` reads them in the plain
         * cases (an empty one is 0, one that is no number NaN); one that is missing is NaN too.
         */
        fun numbers(text: String): (Int) -> Double {
            val list = text.split(",").map { part ->
                val trimmed = part.trim()

                if (trimmed.isEmpty()) 0.0 else trimmed.toDoubleOrNull() ?: Double.NaN
            }

            return { index -> list.getOrElse(index) { Double.NaN } }
        }
    }
}
