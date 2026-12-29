/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.instruments.drums

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.band.figure.Rig
import io.peekandpoke.klang.viz.liveact.band.figure.Side
import io.peekandpoke.klang.viz.liveact.band.instruments.GlowFlash
import io.peekandpoke.klang.viz.liveact.band.instruments.mergedByLook
import io.peekandpoke.klang.viz.liveact.band.instruments.worked
import io.peekandpoke.klang.viz.liveact.lastIndexAt
import io.peekandpoke.klang.viz.liveact.song.Drum
import io.peekandpoke.klang.viz.liveact.song.DrumHit
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.addScaledVector
import io.peekandpoke.klang.workshop.threejs.clone
import io.peekandpoke.klang.workshop.threejs.colorSpace
import io.peekandpoke.klang.workshop.threejs.createCircleGeometry
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createLatheGeometry
import io.peekandpoke.klang.workshop.threejs.emissive
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.isMesh
import io.peekandpoke.klang.workshop.threejs.map
import io.peekandpoke.klang.workshop.threejs.quaternion
import io.peekandpoke.klang.workshop.threejs.setTo
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Color
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.MaterialParameters
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Object3D
import io.peekandpoke.kraft.addons.threejs.js.Texture
import io.peekandpoke.kraft.addons.threejs.js.Vector3
import io.peekandpoke.kraft.utils.jsObject
import kotlinx.browser.document
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.CanvasTextAlign
import org.w3c.dom.CanvasTextBaseline
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.LEFT
import org.w3c.dom.MIDDLE
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

// The drum kit itself: the stool, the drums, the cymbals, the kick with the band's name on it, and the sticks.
// Every place is in the figure's own measures (its leg's length), so the kit fits whoever sits there.

/**
 * The kit's materials, made together and in this order the first time a kit is built (three.js numbers its
 * materials as they are made, and draws in that order where nothing else decides).
 */
internal object KitMaterials {
    val shell: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject<MaterialParameters> {
        color = 0x08080b
        roughness = 0.3
        metalness = 0.4
    }).also {
        // the lacquer, dulled in patches and here and there worn through to the wood
        it.worked(
            key = "kit-shell",
            work = """
  float worn = klWear(p, 0.10) * 0.6 + klWear(p + 2.3, 0.035) * 0.4;
  klRough += 0.10 + 0.10 * smoothstep(0.25, 0.75, worn);
  float bare = smoothstep(0.72, 0.78, worn);
  klColor = mix(klColor, vec3(0.045, 0.024, 0.012), bare);
  klMetal *= 1.0 - bare;
""",
        )
    }

    val skin: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject<MaterialParameters> {
        color = 0x1a1a20
        roughness = 0.6
    }).also {
        // the heads: greyed by the sticks, unevenly
        it.worked(key = "kit-skin", work = "klColor *= 0.55 + 1.3 * smoothstep(0.3, 0.75, klWear(p, 0.075));")
    }

    val brass: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject<MaterialParameters> {
        color = 0x4a3a18
        roughness = 0.25
        metalness = 0.95
        side = MaterialSide.DoubleSide
    }).also {
        // the cymbals: the lathe's rings, and the bronze gone dark in patches (`p`: from the cymbal's middle)
        it.worked(
            key = "kit-brass",
            work = """
  float r = length(p.xz);
  float ring = r / 0.021;
  float fine = clamp(1.5 - 3.0 * fwidth(ring), 0.0, 1.0);
  // (toward their mean where they get too fine to draw)
  float groove = 0.5 + 0.5 * fine * cos(6.2831853 * ring + 1.7 * sin(ring * 1.9));
  float dark = smoothstep(0.40, 0.75, klWear(p, 0.07) * 0.7 + klWear(p + 1.7, 0.025) * 0.3);
  klColor *= vec3(0.62, 0.52, 0.42) * (1.0 - 0.40 * groove) * (1.0 - 0.55 * dark);
  klRough += 0.10 + 0.14 * groove + 0.22 * dark;
""",
        )
    }

    val wood: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject<MaterialParameters> {
        color = 0x2a2018
        roughness = 0.6
    })

    val steel: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject<MaterialParameters> {
        color = 0x15151a
        roughness = 0.3
        metalness = 0.9
    })

    /**
     * The hoops and the lugs that hold the heads: old bronze, so that a black drum shows how it is made. Cost: two draws
     * more, one on the kit and one on the kick; they throw no shadow of their own.
     */
    val fitting: MeshStandardMaterial = Three.addon.createMeshStandardMaterial(jsObject<MaterialParameters> {
        color = 0x54432a
        roughness = 0.45
        metalness = 0.8
    })
}

/**
 * How a drum lights up when hit and fades as the sound does, exponentially: the [color], how bright at the hit
 * ([peak]), and the seconds to 1/e ([fade]).
 */
private class DrumGlow(val color: Int, val peak: Double, val fade: Double)

// The kick and the snare light up when hit and fade as the sound does; the eye reads light steeply, so the falls are
// short. Not the whole drum (the maintainer, 2026-11-20: "It looks 'cheap' when the whole thing lights up"): on the
// kick's front head only the ring and the band's name (the head's glow is read through a picture of just those), on
// the snare only its two hoops, the head and the shell stay dark. Thin lines carry little light, so the peak is high
// where the whole face's was 0.03. One colour and one brightness for both, and not so bright that the kick outshines
// the other instruments (the maintainer, 2026-11-20, at 1.2: "it outshines all the other instruments. And the snare
// should have the same highlight color and brightness as the kick"). The riser's glow under the kit has it too
// (`Riser.GLOW_COLOR`).
internal const val DRUM_GLOW_COLOR = 0xffa050
private const val DRUM_GLOW_PEAK = 0.8
private val KICK_GLOW = DrumGlow(color = DRUM_GLOW_COLOR, peak = DRUM_GLOW_PEAK, fade = 0.09)
private val SNARE_GLOW = DrumGlow(color = DRUM_GLOW_COLOR, peak = DRUM_GLOW_PEAK, fade = 0.07)

// The toms light up as the snare does, by their two hoops (the maintainer, 2026-12-17: "the drum toms do not yet draw
// highlights, but they should as the snare does"); they ring longer, the floor tom longest.
private val TOM_GLOW = DrumGlow(color = DRUM_GLOW_COLOR, peak = DRUM_GLOW_PEAK, fade = 0.10)
private val FLOOR_GLOW = DrumGlow(color = DRUM_GLOW_COLOR, peak = DRUM_GLOW_PEAK, fade = 0.13)

/** A snare hoop's height, as a share of the figure's scale; and how far it stands out from the shell. */
private const val HOOP_HEIGHT = 0.014
private const val HOOP_OUT = 1.035

/** How many lugs hold a drum's heads; the kick's. */
private const val LUGS = 6
private const val KICK_LUGS = 8

/** A copy of [material] that can glow as [glow] says, dark for now. */
private fun lit(material: MeshStandardMaterial, glow: DrumGlow): MeshStandardMaterial {
    val m = material.clone()

    m.emissive.setHex(glow.color)
    m.emissiveIntensity = 0.0

    return m
}

/** How much of the picture's width the name on the bass drum takes: the ring round it is 0.86 of it. */
private const val NAME_ROOM = 0.72

/** How large its letters are at most, as a share of the picture's height: a short name does not fill the head. */
private const val NAME_MOST = 0.2

/**
 * A drum head with [name] written across it: the head's own dark grey, a thin ring near its rim, the name in
 * pale capitals. A picture for the head's material. [glowing]: the picture of what lights up when the drum is hit:
 * the ring and the name alone, white on black.
 */
private fun named(name: String, glowing: Boolean = false): Texture {
    val size = 512
    val canvas = document.createElement("canvas") as HTMLCanvasElement

    canvas.width = size
    canvas.height = size

    val g = canvas.getContext("2d") as CanvasRenderingContext2D

    g.fillStyle = if (glowing) "#000000" else "#1a1a20"
    g.fillRect(0.0, 0.0, size.toDouble(), size.toDouble())
    g.strokeStyle = if (glowing) "#ffffff" else "#8f93a3"
    g.lineWidth = 5.0
    g.beginPath()
    g.arc(size / 2.0, size / 2.0, size * 0.43, 0.0, 2 * PI)
    g.stroke()
    g.fillStyle = if (glowing) "#ffffff" else "#c9ccd8"
    g.textAlign = CanvasTextAlign.LEFT
    g.textBaseline = CanvasTextBaseline.MIDDLE

    // The name in the band's font (New Rocker, the maintainer, 2026-12-11), where the page has loaded it (notstrom
    // does, before the band is drawn); elsewhere the machine's sans-serif.
    // The name takes a fixed share of the ring's width whatever font the machine has: the letters
    // are measured and set one by one, a hair of space between them. (A hair space character between them was as
    // wide as a word space where the font has none, and the name went over the ring: the maintainer's MacBook,
    // 2026-11-17.)
    val letters = name.map { it.toString() }
    val trial = 100.0

    g.font = "${trial}px $NAME_FONTS"

    val widths = letters.map { g.measureText(it).width / trial }
    val px = nameSize(widths = widths, room = size * NAME_ROOM, most = size * NAME_MOST)
    var x = (size - px * (widths.sum() + NAME_GAP * (letters.size - 1))) / 2

    g.font = "${px}px $NAME_FONTS"

    for ((letter, width) in letters.zip(widths)) {
        g.fillText(letter, x, size / 2.0 + size * 0.01)
        x += px * (width + NAME_GAP)
    }

    val texture = Three.addon.createCanvasTexture(canvas)

    texture.colorSpace = "srgb"
    texture.anisotropy = 8

    return texture
}

/**
 * The fonts of the name on the kick: the band's, then the machine's sans where it is not there. No bold: the band's
 * font has one weight, and asked for bold the browser would fake a bolder one of it.
 */
private const val NAME_FONTS = "\"New Rocker\", sans-serif"

/** A place of the kit in the figure's own measures (times its scale gives the place on the stage). */
private class KitSpot(val x: Double, val y: Double, val z: Double)

/**
 * How a piece of the kit answers a hit, besides its glow. What moves ([Swing], [Push]) is a mesh of its own; what
 * stands still is merged with the rest of the kit that does not move (see [Kit]).
 */
private sealed interface KitAnswer {
    /** A cymbal ([mesh]) swings about its [tilt]. */
    class Swing(val mesh: Object3D, val tilt: Double) : KitAnswer

    /** The kick ([mesh]) is pushed toward the audience from [base], its [front] head (resting at [frontZ]) with it. */
    class Push(val mesh: Object3D, val base: Vector3, val front: Object3D, val frontZ: Double) : KitAnswer

    /** A drum stands still. */
    data object Still : KitAnswer
}

/** The [materials] of a piece that light up by [glow] when it is hit. */
private class DrumLights(val materials: List<MeshStandardMaterial>, val glow: DrumGlow)

/**
 * A piece of the kit: where a stick lands on it ([at], the figure's space), how it answers a hit (and what of it
 * moves), and what of it lights up when hit ([lights], nothing for most).
 */
private class KitPiece(
    val at: Vector3,
    val answer: KitAnswer,
    val lights: DrumLights? = null,
) {
    /** When it was last hit, within the last moments; -9 where it was not. */
    var hitT: Double = -9.0

    /** How hard it was last hit. It is kept from frame to frame, as the prototype keeps it. */
    var v: Double = 0.0
}

/**
 * The drum kit, built where the figure [rig] sits to play it: the stool, the drums and the cymbals, the kick with
 * [name] (the band's) on its front head, and the two sticks. A drum lights up when it is hit, a cymbal swings, the
 * kick is pushed (see [answer]).
 *
 * What does not move during the show (the stool, the drums, the stands with their feet, rods, clutches and nuts) is
 * drawn as one mesh for each look ([mergedByLook]): where each part stands is set here part by part, as it always
 * was, and merged when the kit is built, so a part put elsewhere (the crash's stand, say) is merged where it now
 * stands. What moves (the cymbals, the kick and its front head, the sticks) keeps meshes of its own. Some ten meshes
 * where there were some forty, each drawn again for every lamp's shadow (the maintainer, 2026-11-27: "On the drum
 * kit we need to keep the individual parts moveable, like putting the crash stand to a different position. But
 * during a concert it is probably static.").
 */
class Kit(rig: Rig, name: String) {
    private val s: Double = rig.s

    /** The kit: the stage shades it. */
    val group: Group = Three.addon.createGroup()

    private val pieces = mutableMapOf<Drum, KitPiece>()

    /** What does not move during the show, gathered while the kit is built and then merged into [group]. */
    private val still: Group = Three.addon.createGroup()

    /** The stool's height. */
    val seat: Double = 0.50 * s

    /**
     * How far before the figure's middle the stool stands, toward the drums: near enough that he reaches the hi-hat
     * and the toms sitting upright (-0.02 until the maintainer, 2026-12-16: "Wucht needs to sit more upright. He is
     * leaning forward too much. Maybe the stool should be closer the the drum set a bit").
     */
    val seatFore: Double = 0.05 * s

    /**
     * The feet's places, the ankles: both on the kick's double pedal, the right one at the drum, the left one beside
     * it.
     */
    val feet: Map<Side, Vector3> = mapOf(
        Side.R to vec(-0.13 * s, 0.10 * s, 0.58 * s),
        Side.L to vec(0.20 * s, 0.10 * s, 0.56 * s),
    )

    /** The sticks' length, as the drummer's equipment says ([DRUMS_EQUIPMENT]). */
    val stickLength: Double = DRUMS_EQUIPMENT.length * s

    /** The sticks' wood: the kit's ([KitMaterials.wood]), their own so that they alone glow ([glowSticks]). */
    private val stickLook: MeshStandardMaterial = KitMaterials.wood.asDynamic().clone().unsafeCast<MeshStandardMaterial>()

    /** The sticks, one in each hand: they stand on the stage beside the figure, not in its skeleton. */
    val sticks: Map<Side, Mesh>

    init {
        val stage = rig.root.parent ?: error("The drummer's figure stands on no stage")

        // the kit stands where he plays, whether he sits there yet or not
        stage.add(group)
        group.position.copy(rig.root.position)
        group.rotation.y = rig.root.rotation.y

        // the stool
        val stool = Three.addon.createMesh(
            cylinder(radiusTop = 0.17 * s, radiusBottom = 0.17 * s, height = 0.07 * s, segments = 24),
            KitMaterials.shell,
        )
        stool.position.set(0.0, seat - 0.035 * s, seatFore)

        val leg = Three.addon.createMesh(
            cylinder(radiusTop = 0.03 * s, radiusBottom = 0.03 * s, height = seat, segments = 8),
            KitMaterials.steel,
        )
        leg.position.set(0.0, seat / 2, seatFore)
        still.add(stool)
        still.add(leg)

        // the drums: where the stick lands (the head's middle), the radius, the height of the shell, the tilt toward
        // the player
        drum(Drum.Snare, at = KitSpot(0.14, 0.66, 0.58), radius = 0.17, height = 0.14, tilt = 0.10)
        drum(Drum.Tom, at = KitSpot(-0.04, 0.84, 0.80), radius = 0.14, height = 0.16, tilt = 0.45)
        drum(Drum.Floor, at = KitSpot(-0.50, 0.60, 0.42), radius = 0.20, height = 0.40, tilt = 0.05)
        cymbal(Drum.Hat, at = KitSpot(0.52, 0.88, 0.56), radius = 0.17, tilt = 0.05)
        // a second hat, standing open, for the open hat's sound: before him, between the snare and the rack tom, under
        // the crash, so both arms reach forward to it. Where it stood before, and why not:
        // - beside the first, straight out from it (0.84, 0.98, 0.62): a stick reaching it lay through the first hat's
        //   rod and cymbals (the maintainer, 2026-12-17);
        // - behind the first and nearer to him (0.76, 1.00, 0.30; 0.40 forward on 2026-12-11): the right arm crossing
        //   over to it went into his body (the maintainer, 2026-12-11: "the arm 'disappears' within his upper body",
        //   and 2026-12-17: "Wuchts right arm disappearing in his upper body again ... we need a better position").
        // Look at both, the first hat's rod and his chest, when it moves again
        cymbal(Drum.Hat2, at = KitSpot(0.30, 0.97, 0.92), radius = 0.16, tilt = 0.20)
        cymbal(Drum.Crash, at = KitSpot(0.55, 1.26, 0.90), radius = 0.22, tilt = 0.25)
        cymbal(Drum.Ride, at = KitSpot(-0.80, 0.86, 0.82), radius = 0.25, tilt = 0.30)

        // the kick: lying, its head toward the audience
        val kick = Three.addon.createGroup()
        val kickParts = Three.addon.createGroup()

        kickParts.add(
            Three.addon.createMesh(
                cylinder(radiusTop = 0.29 * s, radiusBottom = 0.29 * s, height = 0.40 * s, segments = 32),
                KitMaterials.shell,
            )
        )

        // its two hoops, rings about the heads, and its lugs
        for (y in listOf(-0.19 * s, 0.19 * s)) {
            val hoop = Three.addon.createMesh(Three.addon.createTorusGeometry(0.291 * s, 0.011 * s, 6, 40), KitMaterials.fitting)

            hoop.rotation.x = PI / 2
            hoop.position.y = y
            kickParts.add(hoop)
        }

        lugs(count = KICK_LUGS, radius = 0.29 * s, height = 0.36 * s).forEach { kickParts.add(it) }

        for (mesh in mergedByLook(kickParts)) {
            kick.add(mesh)
        }

        kick.rotation.x = PI / 2
        kick.position.set(-0.06 * s, 0.29 * s, 1.00 * s)

        val frontMaterial = lit(KitMaterials.skin, KICK_GLOW)
        val front = Three.addon.createMesh(Three.addon.createCircleGeometry(radius = 0.27 * s, segments = 32), frontMaterial)
        front.position.set(-0.06 * s, 0.29 * s, 1.201 * s)
        // the band's name on it; the head's own colour is in the picture, so the material's is white
        frontMaterial.color.setHex(0xffffff)
        frontMaterial.map = named(name)
        // only the ring and the name light up when it is hit
        frontMaterial.asDynamic().emissiveMap = named(name = name, glowing = true)
        group.add(kick)
        group.add(front)

        pieces[Drum.Kick] = KitPiece(
            at = vec(),
            answer = KitAnswer.Push(mesh = kick, base = kick.position.clone(), front = front, frontZ = front.position.z),
            lights = DrumLights(materials = listOf(frontMaterial), glow = KICK_GLOW),
        )

        // the sticks, of a wood of their own, as the kit's but able to glow ([glowSticks])
        sticks = listOf(Side.L, Side.R).associateWith {
            val stick = Three.addon.createMesh(
                cylinder(
                    radiusTop = 0.008 * s, radiusBottom = 0.011 * s, height = stickLength, segments = 8,
                ),
                stickLook,
            )

            // a stick stands on the stage, not in the kit's group: it casts its shadow by its own flag
            stick.castShadow = true
            stage.add(stick)

            stick
        }

        // what does not move, merged: every part throws its shadow, as every part of the kit does
        still.traverse { o ->
            if (o.isMesh) {
                o.castShadow = true
            }
        }

        for (mesh in mergedByLook(still)) {
            group.add(mesh)
        }

        // (the parts themselves are not kept)
        still.clear()

        group.traverse { o ->
            if (o.isMesh) {
                // (not the hoops, the lugs and the joints: their shadows fall inside the shells' and the stands')
                o.castShadow = o.unsafeCast<Mesh>().material !== KitMaterials.fitting
            }
        }
    }

    /** Where a stick lands on [drum], in the figure's space. */
    fun at(drum: Drum): Vector3 = pieces.getValue(drum).at

    /** A drum [name], its head's middle [at], its [radius], the [height] of its shell and its [tilt] toward the player. */
    private fun drum(name: Drum, at: KitSpot, radius: Double, height: Double, tilt: Double) {
        val piece = Three.addon.createGroup()

        piece.position.set(at.x * s, at.y * s, at.z * s)
        piece.rotation.x = -tilt

        val glow = when (name) {
            Drum.Snare -> SNARE_GLOW
            Drum.Tom -> TOM_GLOW
            Drum.Floor -> FLOOR_GLOW
            Drum.Kick, Drum.Hat, Drum.Hat2, Drum.Crash, Drum.Ride -> null
        }
        val bodyMaterial = KitMaterials.shell
        val body = Three.addon.createMesh(
            cylinder(
                radiusTop = radius * s, radiusBottom = radius * s, height = height * s, segments = 28,
            ),
            bodyMaterial,
        )
        body.position.y = -height * s / 2

        val headMaterial = KitMaterials.skin
        val head = Three.addon.createMesh(
            Three.addon.createCircleGeometry(radius = radius * s * 0.94, segments = 28),
            headMaterial,
        )
        head.rotation.x = -PI / 2
        head.position.y = 0.002
        piece.add(body)
        piece.add(head)

        // a drum's two hoops, at the head's rim and at the shell's foot: they are what lights up when it is hit
        val hoopMaterial = glow?.let { lit(KitMaterials.fitting, it).also { made -> made.side = MaterialSide.DoubleSide } }

        if (hoopMaterial != null) {
            for (y in listOf(-HOOP_HEIGHT * s / 2, -height * s + HOOP_HEIGHT * s / 2)) {
                val hoop = Three.addon.createMesh(
                    Three.addon.createCylinderGeometry(
                        radiusTop = radius * s * HOOP_OUT, radiusBottom = radius * s * HOOP_OUT, height = HOOP_HEIGHT * s,
                        radialSegments = 28, heightSegments = 1, openEnded = true, thetaStart = 0.0, thetaLength = 2 * PI,
                    ),
                    hoopMaterial,
                )

                hoop.position.y = y
                piece.add(hoop)
            }
        }

        lugs(count = LUGS, radius = radius * s, height = height * s).forEach { lug ->
            lug.position.y -= height * s / 2
            piece.add(lug)
        }

        if (name != Drum.Floor) {
            val stand = Three.addon.createMesh(
                cylinder(radiusTop = 0.012 * s, radiusBottom = 0.012 * s, height = at.y * s, segments = 6),
                KitMaterials.steel,
            )
            stand.position.set(at.x * s, at.y * s / 2 - height * s * 0.5, at.z * s + 0.02)
            still.add(stand)
        }

        // a drum stands still: merged with the rest that does not move
        still.add(piece)

        pieces[name] = KitPiece(
            at = vec(at.x * s, at.y * s, at.z * s),
            answer = KitAnswer.Still,
            lights = if (hoopMaterial != null && glow != null) DrumLights(materials = listOf(hoopMaterial), glow = glow) else null,
        )
    }

    /**
     * What holds a drum's heads, round its upright shell of [radius] and [height] about its middle: [count] lugs, each a
     * rod from hoop to hoop with a thicker piece on the shell.
     */
    private fun lugs(count: Int, radius: Double, height: Double): List<Mesh> = (0 until count).flatMap { i ->
        val turn = 2 * PI * (i + 0.5) / count

        listOf(
            cylinder(radiusTop = 0.0035 * s, radiusBottom = 0.0035 * s, height = height, segments = 5),
            Three.addon.createBoxGeometry(width = 0.020 * s, height = min(0.05 * s, height * 0.36), depth = 0.016 * s),
        ).map { shape ->
            Three.addon.createMesh(shape, KitMaterials.fitting).also { lug ->
                lug.position.set(radius * 1.025 * sin(turn), 0.0, radius * 1.025 * cos(turn))
                lug.rotation.y = turn
            }
        }
    }

    /**
     * A cymbal [name] at [at], its [radius] and its [tilt]: turned from its profile, a bell in its middle and a bow
     * falling to its edge (the maintainer, 2026-11-22: "the drums need some love too ... especially the hats need
     * more shape"; they were flat cones). The hats are two cymbals, the lower one turned over under the upper, on
     * the rod that lifts the upper one, with its clutch over the bell; the others sit on their stand under a felt and
     * a wing nut. Every stand has its three feet.
     */
    private fun cymbal(name: Drum, at: KitSpot, radius: Double, tilt: Double) {
        val piece = Three.addon.createGroup()
        val hat = name == Drum.Hat || name == Drum.Hat2
        val r = radius * s
        // a hat's cymbals are flatter, with a wider bell
        val bow = (if (hat) 0.085 else 0.12) * r
        val bell = (if (hat) 0.26 else 0.2) * r
        val bellHigh = (if (hat) 0.10 else 0.085) * r

        piece.position.set(at.x * s, at.y * s, at.z * s)

        // what swings: the cymbal, and a hat's lower one with it, one mesh (see mergedByLook)
        val swings = Three.addon.createGroup()
        val disc = Three.addon.createMesh(turned(radius = r, bow = bow, bell = bell, bellHigh = bellHigh), KitMaterials.brass)

        swings.add(disc)

        // what holds it, over the bell: it does not swing with the cymbal
        val over = bow + bellHigh

        if (hat) {
            val lower = Three.addon.createMesh(turned(radius = r, bow = bow, bell = bell, bellHigh = bellHigh), KitMaterials.brass)
            // the open one: a gap between its two cymbals; the closed one's edges all but meet
            val gap = (if (name == Drum.Hat) 0.008 else 0.055) * s

            lower.rotation.x = PI
            lower.position.y = -gap
            swings.add(lower)

            // the rod through both, and the clutch that holds the upper one
            val rod = Three.addon.createMesh(
                cylinder(radiusTop = 0.004 * s, radiusBottom = 0.004 * s, height = 0.16 * s, segments = 6),
                KitMaterials.steel,
            )
            rod.position.set(at.x * s, at.y * s + over + 0.05 * s, at.z * s)

            val clutch = Three.addon.createMesh(
                cylinder(radiusTop = 0.014 * s, radiusBottom = 0.018 * s, height = 0.03 * s, segments = 10),
                KitMaterials.steel,
            )
            clutch.position.set(at.x * s, at.y * s + over + 0.018 * s, at.z * s)
            still.add(rod)
            still.add(clutch)
        } else {
            val nut = Three.addon.createMesh(
                cylinder(radiusTop = 0.008 * s, radiusBottom = 0.02 * s, height = 0.028 * s, segments = 10),
                KitMaterials.steel,
            )
            nut.position.set(at.x * s, at.y * s + over + 0.012 * s, at.z * s)
            still.add(nut)
        }

        val stand = Three.addon.createMesh(
            cylinder(radiusTop = 0.01 * s, radiusBottom = 0.013 * s, height = at.y * s, segments = 8),
            KitMaterials.steel,
        )
        stand.position.set(at.x * s, at.y * s / 2, at.z * s)

        for (mesh in mergedByLook(swings)) {
            piece.add(mesh)
        }

        group.add(piece)
        still.add(stand)

        // the joints it is set by: at the feet's hub, and where its upper rod slides in the lower
        for (y in listOf(STAND_HUB, at.y * 0.62)) {
            val joint = Three.addon.createMesh(
                cylinder(radiusTop = 0.018 * s, radiusBottom = 0.018 * s, height = 0.04 * s, segments = 8),
                KitMaterials.fitting,
            )

            joint.position.set(at.x * s, y * s, at.z * s)
            still.add(joint)
        }

        // its three feet, from a hub some way up the stand out to the floor
        val hub = vec(at.x * s, STAND_HUB * s, at.z * s)

        for (i in 0 until 3) {
            val turn = 2 * PI * i / 3 + at.x * 7
            val foot = vec(at.x * s + STAND_REACH * s * sin(turn), 0.0, at.z * s + STAND_REACH * s * cos(turn))
            val along = foot.clone().sub(hub)
            val leg = Three.addon.createMesh(
                cylinder(radiusTop = 0.007 * s, radiusBottom = 0.007 * s, height = along.length(), segments = 6),
                KitMaterials.steel,
            )

            val rubber = Three.addon.createMesh(
                cylinder(radiusTop = 0.010 * s, radiusBottom = 0.013 * s, height = 0.022 * s, segments = 8),
                KitMaterials.steel,
            )

            rubber.position.set(foot.x, 0.011 * s, foot.z)
            still.add(rubber)
            leg.position.copy(hub).addScaledVector(along, 0.5)
            leg.quaternion.setFromUnitVectors(vec(0.0, 1.0, 0.0), along.normalize())
            still.add(leg)
        }

        // a cymbal is hit near its edge, the side toward the player
        val edge = vec(at.x * s, at.y * s, at.z * s)
        val toward = vec(sign(at.x) * 0.25 - at.x, 0.0, 0.1 - at.z).normalize()
        edge.addScaledVector(toward, radius * s * 0.75)

        pieces[name] = KitPiece(at = edge, answer = KitAnswer.Swing(mesh = piece, tilt = tilt))
    }

    /**
     * The sticks glow in [color] as far as [share] says, 0 (not at all) to 1: for the stage gone dark for the glow
     * (`WorldLook.Glow`), with the hands that hold them and fainter than they (the maintainer, 2026-12-19: "Should
     * the drum-sticks and the marimaba mallets also glow in the glow-world, like the hands maybe a bit fainter?").
     */
    fun glowSticks(color: Color, share: Double) {
        // NaN-guard: a share of no number is no glow
        val by = if (share != share) 0.0 else share.coerceIn(0.0, 1.0)

        stickLook.emissive.setTo(color)
        stickLook.emissiveIntensity = GLOW_STICKS * by
    }

    /**
     * The kit at [t] (seconds), answering [hits] (sorted by time): what was hit lately lights up, a cymbal swings,
     * the kick is pushed.
     */
    fun answer(t: Double, hits: List<DrumHit>, glow: Double = 0.0) {
        for (piece in pieces.values) {
            piece.hitT = -9.0
        }

        var i = hits.lastIndexAt(t)

        while (i >= 0 && hits[i].t > t - 1.5) {
            val h = hits[i]
            val d = pieces.getValue(h.drum)

            if (d.hitT < 0) {
                d.hitT = h.t
                d.v = h.v
            }

            i--
        }

        for (d in pieces.values) {
            val age = t - d.hitT

            d.lights?.let { lights ->
                for (m in lights.materials) {
                    m.emissiveIntensity = if (d.hitT < 0) {
                        0.0
                    } else {
                        val flash = GlowFlash.boost(age = age, share = glow)

                        lights.glow.peak * max(0.6, d.v) * exp(-age / lights.glow.fade) * flash
                    }
                }
            }

            when (val answer = d.answer) {
                is KitAnswer.Swing -> {
                    val swing = d.v * 0.22 * exp(-age / 0.5) * sin(age * 22)
                    answer.mesh.rotation.set(answer.tilt * 0.5 + swing, 0.0, swing * 0.6)
                }

                is KitAnswer.Push -> {
                    val push = d.v * 0.012 * exp(-age / 0.06)
                    answer.mesh.position.z = answer.base.z + push
                    // the head goes with its drum (else the shell hides it, and its light)
                    answer.front.position.z = answer.frontZ + push
                }

                KitAnswer.Still -> {}
            }
        }
    }

    companion object {
        /** How brightly the sticks glow at the most ([glowSticks]): fainter than the hands (`HandBodies.GLOW_LINKS`, 1.6). */
        const val GLOW_STICKS = 0.4

        private fun cylinder(radiusTop: Double, radiusBottom: Double, height: Double, segments: Int): BufferGeometry =
            Three.addon.createCylinderGeometry(
                radiusTop = radiusTop, radiusBottom = radiusBottom, height = height, radialSegments = segments,
            )

        /** How high up a stand its three feet begin, and how far out they reach on the floor, as shares of the figure's scale. */
        private const val STAND_HUB = 0.30
        private const val STAND_REACH = 0.20

        /**
         * A cymbal turned from its profile, a thin shell of brass with its edge at 0 and its middle up: [radius] to its
         * edge, the [bow] it rises from the edge to the bell's foot, the [bell]'s radius and how high it stands over
         * the bow ([bellHigh]), with the hole in its middle.
         */
        private fun turned(radius: Double, bow: Double, bell: Double, bellHigh: Double): BufferGeometry {
            val profile = mutableListOf<Pair<Double, Double>>()

            // the bell: a dome from its hole down to its foot
            for (i in 0..5) {
                val u = i / 5.0
                val out = 0.12 * bell + (bell - 0.12 * bell) * u

                profile.add(out to bow + bellHigh * cos(u * PI / 2).pow(0.7))
            }

            // the bow: from the bell's foot falling to the edge, steeper toward it
            for (i in 1..6) {
                val u = i / 6.0

                profile.add(bell + (radius - bell) * u to bow * (1 - u.pow(1.5)))
            }

            return Three.addon.createLatheGeometry(
                points = profile.map { (x, y) -> Three.addon.createVector2(x = x, y = y) }.toTypedArray(),
                segments = 32,
            )
        }
    }
}
