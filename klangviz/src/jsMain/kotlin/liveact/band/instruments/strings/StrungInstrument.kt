/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.strings

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.instruments.PartGlow
import io.peekandpoke.klang.viz.liveact.band.instruments.glowsByPart
import io.peekandpoke.klang.viz.liveact.band.instruments.merged
import io.peekandpoke.klang.workshop.threejs.BufferAttribute
import io.peekandpoke.klang.workshop.threejs.clone
import io.peekandpoke.klang.workshop.threejs.copied
import io.peekandpoke.klang.workshop.threejs.createColor
import io.peekandpoke.klang.workshop.threejs.emissive
import io.peekandpoke.klang.workshop.threejs.setTo
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Color
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.MaterialParameters
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.utils.jsObject
import org.khronos.webgl.Float32Array
import org.khronos.webgl.get
import org.khronos.webgl.set
import kotlin.math.PI
import kotlin.math.max

// A strung instrument, built from what it says of itself (see StringDesign): its body, neck and head, the fretboard
// on the neck (see Fretboard), the pickups, the bridge, the knobs, the tuners, the nut, its gold (see Ornaments), and
// the strings, which light up when played. All places are in the figure's own measures.

/**
 * The instruments' surfaces, shared by every string player: made together when the first instrument is built
 * (three.js must be loaded by then). The lacquer polishes [lacquer], [metal] and [gold] while it is worn (see
 * `Lacquer`); a body with gold of its own follows [lacquer] (see [StrungInstrument]). The neck is each instrument's
 * own, its fretboard drawn on it (see [neck]).
 */
internal object StringMaterials {
    val lacquer: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(
        jsObject<MaterialParameters> {
            color = 0x0a0a0d
            roughness = 0.25
            metalness = 0.3
        },
    )

    /**
     * A neck of the [design]: its back and sides of the neck's wood ([BoardWood.NECK]), lighter than any fretboard,
     * and the design's fretboard on its face (see `markNeck`). The instrument's own: it is freed with it.
     */
    fun neck(design: StringDesign): MeshStandardMaterial = Three.addon.createMeshStandardMaterial(
        jsObject<MaterialParameters> {
            color = BoardWood.NECK
            roughness = 0.5
        },
    ).also { markNeck(material = it, design = design) }

    val metal: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(
        jsObject<MaterialParameters> {
            color = 0x1a1a20
            roughness = 0.25
            metalness = 0.95
        },
    )

    /** The gold hardware: the same old, dull gold as the lines (see [ORNAMENT_GOLD_RGB]). */
    val gold: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(
        jsObject<MaterialParameters> {
            roughness = ORNAMENT_GOLD_ROUGH
            metalness = ORNAMENT_GOLD_METAL
        },
    ).also { it.color.setRGB(ORNAMENT_GOLD_RGB.first, ORNAMENT_GOLD_RGB.second, ORNAMENT_GOLD_RGB.third) }
}

/**
 * A strung instrument of the [design], built for the figure [rig] and standing in its scene, with the body [outline]
 * (the design's own unless the player has another; the design's gold lies where its own outline is). Its strings
 * light up as they are played ([play]).
 *
 * [hand]: the hand that strums it. For a right-handed player ([Side.R]) it is as the design draws it; for a
 * left-handed one it is its mirror across the neck, as a left-handed instrument is built: the body's outline, the head,
 * the hardware and the gold the other way round, and the strings in the other order, so that the lowest is still the
 * upper one as it is played. The [group] is mirrored for it (three.js draws a mirrored mesh's faces the right way
 * round).
 *
 * Its meshes: the body, the neck with its fretboard drawn on it, and the head (only these three throw a shadow), the
 * hardware (the pickups, the bridge, the knobs, the tuners and the nut, one mesh of each metal), and the strings, one
 * mesh for all of them (each lights up on its own, see [glowsByPart]).
 */
class StrungInstrument(rig: Rig, design: StringDesign, outline: BodyOutline, hand: Side = Side.R) {
    private val s = rig.s

    /** Where the strings end at the bridge, along the neck from the instrument's middle, and where at the nut. */
    val bridge = StringDesign.BRIDGE * s
    val nut = design.nut * s

    /** The fretboard's face, out from the instrument's middle (its z), and the strings over it. */
    val board = (NECK_AT + NECK_DEEP / 2) * s
    val stringsAt = STRINGS_AT * s

    /** The outer strings' distance apart (they lie parallel, the lowest the upper one); the neck's width is the design's. */
    val spread = design.neck * SPREAD * s

    /** The neck's thickness, from the fretboard's face to its back. */
    val neckDeep = NECK_DEEP * s

    /** How many strings it has. */
    private val count: Int = design.strings

    /**
     * The instrument, in its own space: x along the neck toward the head, y across the strings (up), z out of its
     * face. A left-handed player's is mirrored in y (see [StrungInstrument]).
     */
    val group: Group = Three.addon.createGroup()

    /** The colour the strings light up in: the player's eyes'. */
    private val glow: Color

    /** The light of each string, the lowest first, lit on its own when it is the one played. */
    private val strings: PartGlow

    /** The strings' points: how many each string has, where they are (written anew in [play]), and for each point its
     * cross-section along the string ([StringSwing.ringAt]) and where it lies across from its string's middle. */
    private val wirePoints: Int
    private val wirePlaces: BufferAttribute
    private val wireRings: IntArray
    private val wireRest: DoubleArray

    /**
     * The body's own material where it wears gold (the gold differs from instrument to instrument): it takes the
     * shared lacquer's finish each frame ([follow]), so it is polished with the others while the lacquer is worn.
     */
    private val ownBody: MeshStandardMaterial?

    init {
        val addon = Three.addon
        val k = design
        val g = group
        val gold = k.ornaments

        // the body: its outline cut from a slab, the edges rounded, in the design's own measure (its gold is drawn
        // in that measure); pickups, a bridge and its knobs on its face
        ownBody = if (gold.onBody) {
            StringMaterials.lacquer.clone().also {
                ornamentBody(material = it, ornaments = gold, top = BODY_DEPTH + BODY_ROUND, key = k.name)
            }
        } else {
            null
        }

        val body = addon.createMesh(
            roundedSlab(outline = outline, steps = BODY_STEPS, depth = BODY_DEPTH, round = BODY_ROUND, roundSteps = 2),
            ownBody ?: StringMaterials.lacquer,
        )

        body.scale.set(s, s, s)
        body.position.z = -0.040 * s

        // the neck runs from inside the body's pocket to the nut, or on over the body as far as its fretboard does
        val neckFrom = k.neckFrom * s
        val neckGeometry = addon.createBoxGeometry(nut - neckFrom, k.neck * s, neckDeep)

        fretboardUv(geometry = neckGeometry, centre = (nut + neckFrom) / 2, nut = nut, scale = k.scale * s)

        val neck = addon.createMesh(neckGeometry, StringMaterials.neck(k))

        neck.position.set((nut + neckFrom) / 2, 0.0, NECK_AT * s)

        val head = addon.createMesh(
            roundedSlab(outline = k.head, steps = HEAD_STEPS, depth = 0.014, round = 0.003, roundSteps = 1),
            StringMaterials.lacquer,
        )

        head.scale.set(s, s, s)
        head.position.set(nut, 0.0, -0.012 * s)
        head.rotation.y = 0.10
        g.add(body)
        g.add(neck)
        g.add(head)

        // the hardware, placed in the instrument's space: the pickups are steel, the rest gold where the design says;
        // the nut between the board and the head, as high as the strings that lie in its slots
        val pickups = k.pickups.map { x ->
            addon.createBoxGeometry(2 * StringDesign.PICKUP_HALF * s, k.neck * 1.25 * s, 0.008 * s).translate(x * s, 0.0, 0.012 * s)
        }
        val saddle = addon.createBoxGeometry(0.018 * s, k.neck * 1.3 * s, 0.014 * s).translate(bridge, 0.0, 0.014 * s)
        val knobs = k.knobs.map { (x, y) ->
            val knob: BufferGeometry = addon.createCylinderGeometry(0.011 * s, 0.013 * s, 0.014 * s, 12)

            knob.asDynamic().rotateX(PI / 2)
            knob.translate(x * s, y * s, 0.014 * s)
        }
        val tuners = (0 until k.strings).map { i ->
            val along = (i + 0.7) / (k.strings + 0.6)

            addon.createCylinderGeometry(0.006 * s, 0.006 * s, 0.03 * s, 8)
                .translate(nut + (0.03 + 0.14 * along) * s, -0.036 * s, -0.004 * s)
        }
        val nutBlock = addon.createBoxGeometry(NUT_LONG * s, k.neck * s, (NUT_TOP - NUT_BOTTOM) * s)
            .translate(nut + NUT_LONG / 2 * s, 0.0, (NUT_TOP + NUT_BOTTOM) / 2 * s)
        val fittings = listOf(saddle, nutBlock) + knobs + tuners

        if (gold.goldHardware) {
            g.add(addon.createMesh(merged(pickups), StringMaterials.metal))
            g.add(addon.createMesh(merged(fittings), StringMaterials.gold))
        } else {
            g.add(addon.createMesh(merged(pickups + fittings), StringMaterials.metal))
        }

        glow = rig.eyes?.emissive?.copied() ?: addon.createColor(0xffffff)

        // the strings: one mesh, one material, each string's light its own (where a mesh and a material for each
        // string was a draw for each)
        val wire = addon.createMeshStandardMaterial(
            jsObject<MaterialParameters> {
                color = 0x303038
                roughness = 0.3
                metalness = 0.9
            },
        )
        // each string in stretches along its length, so that the part that sounds can swing and be lit alone (see
        // StringSwing): its cross-sections are placed anew in every frame ([play])
        val wires = merged(
            (0 until k.strings).map { i ->
                addon.create<BufferGeometry>("BoxGeometry", nut - bridge, 0.0025 * s, 0.0025 * s, StringSwing.RINGS - 1)
                    .translate((nut + bridge) / 2, acrossOf(i), stringsAt)
            },
        )

        wirePoints = wires.asDynamic().attributes.position.count.unsafeCast<Int>() / k.strings
        wirePlaces = wires.asDynamic().attributes.position.unsafeCast<BufferAttribute>()

        val places = wirePlaces.asDynamic().array.unsafeCast<Float32Array>()

        wireRings = IntArray(k.strings * wirePoints) { point ->
            StringSwing.ringOf(at = places[3 * point].toDouble(), bridge = bridge, nut = nut)
        }
        wireRest = DoubleArray(k.strings * wirePoints) { point -> places[3 * point + 1] - acrossOf(point / wirePoints) }

        glowsByPart(wire)
        strings = PartGlow.perPoint(geometry = wires, points = wirePoints)
        g.add(addon.createMesh(wires, wire))

        // only the body, the neck and the head throw a shadow: the hardware's shadow falls inside theirs, a tuner's
        // all but a centimetre of it, and a string's is thinner than a point of the shadow's map
        for (part in listOf(body, neck, head)) {
            part.castShadow = true
        }

        if (hand == Side.L) {
            // a left-handed instrument: the right-handed one's mirror across its neck
            g.scale.y = -1.0
        }

        (rig.root.parent ?: error("The figure stands in no scene")).add(g)
    }

    /** Where the [string] (0 the lowest) lies across the instrument: the lowest is the upper one. */
    private fun acrossOf(string: Int): Double = if (count > 1) (0.5 - string.toDouble() / (count - 1)) * spread else 0.0

    /**
     * The strings at the show's time [t], the lowest first. Each is lit as [lit] says (0 dark to 1) and swings as far
     * as [ringing] says (0 still to 1), both only along the part that sounds: from the bridge to where it is stopped,
     * [stops] from the nut in the figure's measure (0: open). No string is darker than [least] anywhere (the stage
     * gone dark for the glow: every string is seen, whole). A body with gold of its own takes the lacquer's finish
     * ([follow]).
     *
     * Cost: every point of the strings is placed and lit anew in each frame, some 300 points a string; one draw as
     * before.
     */
    fun play(t: Double, lit: DoubleArray, ringing: DoubleArray, stops: DoubleArray, least: Double = 0.0) {
        val places = wirePlaces.asDynamic().array.unsafeCast<Float32Array>()
        for (string in 0 until count) {
            val stop = nut - stops[string] * s
            val swing = StringSwing.swing(t = t, string = string, strings = count, level = ringing[string]) * s
            val across = acrossOf(string)
            val bright = 3.4 * max(lit[string], least)
            val dim = 3.4 * least

            for (point in 0 until wirePoints) {
                val index = string * wirePoints + point
                val ring = wireRings[index]

                places[3 * index] = StringSwing.ringAt(ring = ring, bridge = bridge, stop = stop, nut = nut).toFloat()
                places[3 * index + 1] = (across + wireRest[index] + swing * StringSwing.bow(ring)).toFloat()
                strings.set(part = string, point = point, color = glow, intensity = if (StringSwing.sounds(ring)) bright else dim)
            }
        }

        wirePlaces.needsUpdate = true
        strings.changed()
        ownBody?.let { follow(it) }
    }

    /**
     * The body's own material [own] takes the shared lacquer's finish: its colour, roughness and metalness, and the
     * room it mirrors while the lacquer is worn (see `Lacquer`, which polishes the shared one). Its program is built
     * anew only where a room comes or goes.
     */
    private fun follow(own: MeshStandardMaterial) {
        val from = StringMaterials.lacquer
        val room = from.asDynamic().envMap
        val had = own.asDynamic().envMap

        own.color.setTo(from.color)
        own.roughness = from.roughness
        own.metalness = from.metalness
        own.asDynamic().envMapIntensity = from.asDynamic().envMapIntensity

        if (had !== room) {
            own.asDynamic().envMap = room

            if ((had == null) != (room == null)) {
                own.needsUpdate = true
            }
        }
    }

    private companion object {
        /** The body's slab: how deep, how far its edge is rounded (out and in depth), in the design's measure. */
        const val BODY_DEPTH = 0.036
        const val BODY_ROUND = 0.010

        /** How many points the edge has on each stretch between two of the outline's points: the body's and the head's. */
        const val BODY_STEPS = 3
        const val HEAD_STEPS = 3

        /**
         * The neck: its middle out from the instrument's middle, and its thickness; the strings' height over the
         * instrument's middle, and the share of the neck's width between the outer strings (figure's measure).
         */
        const val NECK_AT = 0.006
        const val NECK_DEEP = 0.022
        const val STRINGS_AT = 0.02
        const val SPREAD = 0.8

        /**
         * The nut: how long along the neck (past the board's end, over the head), and its bottom and top out from the
         * instrument's middle: from the head's face to just under the strings' middle (figure's measure).
         */
        const val NUT_LONG = 0.005
        const val NUT_BOTTOM = 0.003
        const val NUT_TOP = 0.019
    }
}
