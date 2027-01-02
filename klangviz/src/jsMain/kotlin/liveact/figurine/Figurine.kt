/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.figurine

import io.peekandpoke.klang.viz.liveact.Score
import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.BandTrials
import io.peekandpoke.klang.viz.liveact.band.Player
import io.peekandpoke.klang.viz.liveact.band.dress.EyeLook
import io.peekandpoke.klang.viz.liveact.band.dress.Lacquer
import io.peekandpoke.klang.viz.liveact.band.figure.breathing
import io.peekandpoke.klang.viz.liveact.band.notstrom.Notstrom
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.ShadowMapType
import io.peekandpoke.klang.workshop.threejs.ToneMapping
import io.peekandpoke.klang.workshop.threejs.asSkinnedMesh
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.isMesh
import io.peekandpoke.klang.workshop.threejs.toneMapping
import io.peekandpoke.klang.workshop.threejs.transformDirection
import io.peekandpoke.klang.workshop.threejs.tuneShadow
import io.peekandpoke.kraft.addons.threejs.js.Camera
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.addons.threejs.js.SpotLight
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.addons.threejs.js.WebGLRenderer
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max

/**
 * The band as action figures ([ActionFigure]): the six figures and their instruments as the show makes them ([Notstrom],
 * in the lacquer), one of them at a time on a round base on a turntable ([present]), held still in the middle of playing as a toy is.
 *
 * The band is posed once for each figure shown, with the turntable at rest: the players put their instruments and hands
 * in the world's measure. What turns after that is the table with everything on it ([turn]); no player is asked again.
 *
 * Cost: no pose, no light and no land is worked out per frame; a draw is one figure, its instrument, the base and
 * one shadow map. Making it takes what the show's band takes (about half a second, more on a slow machine).
 */
internal class Figurine private constructor(
    private val show: Show,
    private val score: Score,
    private val band: Notstrom,
    private val lacquer: Lacquer,
    /** The turntable, and on it what the band stands in. */
    private val table: Group,
    private val shelf: Scene,
    private val lamps: ShopLamps,
) {
    /** The base: a disc and its gold rim, made one wide each way and grown to the figure. */
    private val base: Group = Three.addon.createGroup()

    private val switch: EyeSwitch = EyeSwitch(shelf)

    /** Whose eyes are switched off. */
    private val dark = mutableSetOf<Player>()

    /** Which way the one on the table looks while it is at rest, in radians. */
    private var facing = 0.0

    /** Who stands on the table. */
    private var shown: Player? = null

    /** The skin of the one shown, for the pointer. */
    private var skin: Array<Object3D> = emptyArray()

    /** How wide to each side the base on the table is, and how high the figure on it reaches, in metres. */
    var radius: Double = 1.0
        private set
    var height: Double = 1.0
        private set

    init {
        val disc = Three.addon.createMesh(
            Three.addon.createCylinderGeometry(radiusTop = 1.0, radiusBottom = 1.0, height = BASE, radialSegments = 96),
            Three.addon.createMeshStandardMaterial(jsObject {
                color = 0x0c0c0f
                roughness = 1.0
                metalness = 0.0
            }),
        )
        val rim = Three.addon.createMesh(
            Three.addon.createTorusGeometry(1.0, 0.008, 10, 128),
            Three.addon.createMeshStandardMaterial(jsObject {
                color = 0xc8924a
                roughness = 0.3
                metalness = 0.9
            }),
        )

        disc.position.y = -BASE / 2
        disc.receiveShadow = true
        rim.rotation.x = PI / 2
        base.add(disc)
        base.add(rim)
        table.add(base)
    }

    /** Puts [player] on the table: posed, with their instrument, everyone else out of sight, the table made to fit. */
    fun present(player: Player) {
        // the players reckon in the world's measure: the table at rest while they are posed
        table.rotation.y = 0.0
        shelf.position.set(0.0, 0.0, 0.0)
        table.updateWorldMatrix(updateParents = true, updateChildren = true)
        pose()

        val own = band.belongingsOf(player)
        val rig = band.rigs.getValue(player)

        for (child in shelf.children) {
            child.visible = child in own
        }

        skin = skinOf(player)
        switch.sitOn(rig = rig, skin = skin).also { sits ->
            check(sits) { "${player.key} has no back for the switch" }
        }

        val box: dynamic = measured(own - listOfNotNull(band.handsOf(player)).toSet())

        val size = box.getSize(vec()).unsafeCast<Vector3>()
        val middle = box.getCenter(vec()).unsafeCast<Vector3>()
        val floor = score.plot.places.getValue(player).y

        radius = maxOf(SMALLEST, turningRadius(width = size.x, depth = size.z) * FIT)
        height = (box.max.y as Double) - floor
        base.scale.set(radius, 1.0, radius)
        shelf.position.set(-middle.x, -floor, -middle.z)
        // (as they stand on the stage each looks another way)
        val ahead = vec(0.0, 0.0, 1.0).transformDirection(rig.root.asDynamic().matrixWorld)
        facing = atan2(ahead.x, ahead.z)
        lamps.fit(reach = max(radius, height))
        shown = player
        light()
    }

    /** The table turned to [angle] (radians); at 0 the one on it looks at the camera. */
    fun turn(angle: Double) {
        table.rotation.y = angle - facing
    }

    /** Whether a pointer at [x], [y] (see [EyeSwitch.hitBy]) is on the switch where the table stands at [angle]. */
    fun onSwitch(x: Double, y: Double, camera: Camera, angle: Double): Boolean {
        turn(angle)
        table.asDynamic().updateMatrixWorld(true)

        return switch.hitBy(x = x, y = y, camera = camera, before = skin)
    }

    /** Flips the switch of the one shown: their eyes go out, or on again. Each figure keeps its own. */
    fun flip() {
        val player = shown ?: return

        if (!dark.remove(player)) {
            dark.add(player)
        }

        light()
    }

    /** Gives the bodies their suits back and frees the lacquer; the rest is in the scene and is freed with it. Call it once. */
    fun dispose() {
        band.dispose()
        lacquer.dispose()
    }

    /** The eyes and the knob of the one shown, as their switch stands. */
    private fun light() {
        val player = shown ?: return
        val rig = band.rigs.getValue(player)
        val on = player !in dark

        rig.eyes?.emissiveIntensity = EyeLook.LEAST
        rig.warmEyes(0.0)

        if (!on) {
            rig.eyes?.emissiveIntensity = 0.0
        }

        switch.show(on)
    }

    /** The whole band at [MOMENT], in the show's own order (`LiveAct.poseBand`). */
    private fun pose() {
        show.energy = show.energyAt(MOMENT)
        band.play(MOMENT)
        band.afterPose(MOMENT)
        breathing(show = show, rigs = band.rigs, t = MOMENT, slow = show.energy.slow)
        band.placeHands(MOMENT)
        // (not updateWorldMatrix: only this one also brings a skin's own way back up to date, which the rays go by)
        shelf.asDynamic().updateMatrixWorld(true)
    }

    /**
     * The box round what is seen of [things] as they are posed: a [Box3][measured], dynamic. Without the hands: they are at
     * the wrists, and their meshes, moved by bones of their own, measure as if they lay in the stage's middle.
     */
    private fun measured(things: List<Object3D>): dynamic {
        val box: dynamic = Three.addon.create<Any>("Box3")

        for (thing in things) {
            thing.asDynamic().traverseVisible { o: Object3D ->
                if (o.isMesh) {
                    o.asSkinnedMesh?.asDynamic()?.computeBoundingBox()
                    box.expandByObject(o)
                }
            }
        }

        return box
    }

    private fun skinOf(player: Player): Array<Object3D> {
        val found = mutableListOf<Object3D>()

        band.rigs.getValue(player).root.traverse { o ->
            if (o.asSkinnedMesh != null) {
                found.add(o)
            }
        }

        return found.toTypedArray()
    }

    companion object {
        /** The base's height, and the least it is wide to each side, in metres; and its edge beyond what stands on it, as a share. */
        private const val BASE = 0.07
        private const val SMALLEST = 0.42
        private const val FIT = 0.95

        /**
         * The moment of the test notes the figures are held at, in seconds: everyone has long arrived and plays. Chosen by
         * eye.
         */
        private const val MOMENT = 8.3

        /** The chance the figures' small differences are drawn by. */
        private const val SEED = 7

        /**
         * Makes the figures in [scene], drawn with [renderer]: the band of [score] with its instruments, from [models] and
         * [version] as the show loads it; the lamps and the table. [arrived] is told how many of how many files have
         * arrived. Nobody is on the table yet ([present]).
         */
        suspend fun load(
            scene: Scene,
            renderer: WebGLRenderer,
            score: Score,
            models: String,
            version: String,
            arrived: (count: Int, of: Int) -> Unit,
        ): Figurine {
            renderer.shadowMap.enabled = true
            renderer.shadowMap.type = ShadowMapType.PCFShadowMap
            renderer.toneMapping = ToneMapping.ACESFilmicToneMapping
            scene.background = Three.addon.createColor(DARK)

            // (without a song: each plays the test notes)
            val show = Show(seed = SEED, frozen = MOMENT)
            val table = Three.addon.createGroup()
            val shelf = Three.addon.createScene()
            val trials = BandTrials()

            table.add(shelf)
            scene.add(table)
            // (a room's light on the sides no lamp reaches)
            scene.add(Three.addon.createAmbientLight(color = 0xa8b0d0, intensity = 1.6))

            val band = Notstrom.load(
                show = show,
                cast = score.cast,
                plot = score.plot,
                strolls = null,
                scene = shelf,
                models = models,
                version = version,
                viewer = vec(0.0, 1.5, 12.0),
                idles = 0.0,
                trials = trials,
                arrived = arrived,
            )
            val lacquer = Lacquer.of(
                renderer = renderer,
                bodies = band.bodies,
                brass = listOfNotNull(band.frontwoman?.trumpet?.brass),
                fibres = trials.fibres,
            )

            lacquer.light(house = 1.0)

            return Figurine(
                show = show,
                score = score,
                band = band,
                lacquer = lacquer,
                table = table,
                shelf = shelf,
                lamps = ShopLamps(scene),
            )
        }

        /** The dark behind the figure: a little lighter than the page, so the outline of a dark suit shows. */
        private const val DARK = 0x0a0d15
    }
}

/**
 * The lamps of a shop window in [scene]: a warm one from the front that casts the shadow, a softer one from the other side, a
 * cool one from behind that draws the edge. They stand as far off as what is shown is large ([fit]) and do not fade with the
 * way, so a small figure and a whole drum kit are lit alike.
 */
private class ShopLamps(scene: Scene) {
    private val key = lamp(scene, color = 0xffdcb4, bright = 5.0)
    private val fill = lamp(scene, color = 0xffe8d8, bright = 1.8)
    private val rim = lamp(scene, color = 0x9db4ff, bright = 3.0)

    init {
        key.castShadow = true
    }

    /** To what is shown, [reach] metres wide to each side or high, whichever is more. */
    fun fit(reach: Double) {
        key.position.set(-1.6 * reach, 2.6 * reach, 2.4 * reach)
        fill.position.set(2.6 * reach, 1.2 * reach, 2.2 * reach)
        rim.position.set(1.4 * reach, 3.4 * reach, -2.2 * reach)
        key.tuneShadow(mapSize = 2048, bias = -0.0006, near = 0.5 * reach, far = 8.0 * reach)
        key.asDynamic().shadow.camera.updateProjectionMatrix()
    }

    private fun lamp(scene: Scene, color: Int, bright: Double): SpotLight {
        val lamp = Three.addon.createSpotLight(
            color = color, intensity = bright, distance = 0.0, angle = 0.5, penumbra = 0.6, decay = 0.0,
        )

        lamp.target.position.set(0.0, 0.5, 0.0)
        scene.add(lamp)
        scene.add(lamp.target)

        return lamp
    }
}
