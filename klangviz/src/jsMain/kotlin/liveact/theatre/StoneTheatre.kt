/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.theatre

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.hash01
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
import io.peekandpoke.klang.viz.liveact.mat4
import io.peekandpoke.klang.viz.liveact.quat
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.Blending
import io.peekandpoke.klang.workshop.threejs.InstancedMesh
import io.peekandpoke.klang.workshop.threejs.Points
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.createInstancedMesh
import io.peekandpoke.klang.workshop.threejs.createPoints
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.fog
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.translate
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.Group
import io.peekandpoke.kraft.addons.threejs.js.Material
import io.peekandpoke.kraft.addons.threejs.js.MaterialParameters
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

// The audience's ground as a theatre of stone (KLANG-00509, `?theatre=tiers`; the maintainer, 2026-12-10: "The
// theater becoming a real theater with stairs and different sections"; the concept art of 2026-12-11 for the rest).
// What is seen of it at night, from the stage:
//
// - The stone where the crowd stands, at the height of their shoulders (the people themselves are dark): a faint warm
//   grain from the lights they hold, the steps' edges showing through.
// - The ways where nobody stands, pale in the moon: aisles over the flat ground, stairs up the slope, the walkway.
// - The wall behind the walkway on which the upper tier begins, with dark arched doorways and the upper stairs cut
//   into it; the rim wall behind the last row, broken along its top, with column stumps on it against the sky.
// - Fires in iron baskets where each lower stair meets the first row, the walkway and the rim, each throwing a warm,
//   restless pool of light on the stone round it; on the space ship glowing crystals in the baskets instead, their
//   light steady and in their colour (StoneTheatre.lights, KLANG-00526).
// - Before the first row, round the stage: a low stone rim along its edge and a ring of still black water ([Water]).
//
// All of it is drawn by its own shaders from where a point lies (no textures, no lights: the fires' pools are worked
// out from the fires' places, which follow from [TheatreTiers]), so it costs little; the fires are a few points.

/**
 * What burns at the aisles, for every shader that is lit by it ([StoneTheatre.lights]): `lightsTint(warm)` turns a colour
 * made for the fire's light into the lights' own (for fire as it was; for crystals as bright, in their hue),
 * `lightsAlive(flicker, seed)` keeps fire's flicker or gives a crystal's slow breath instead.
 */
internal val LIGHTS_GLSL = """
  uniform vec3 uFireHue;
  uniform float uCrystal;
  vec3 lightsTint(vec3 warm) {
    const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
    vec3 hue = uFireHue / max(dot(uFireHue, LUMA), 1e-4);
    return mix(warm, hue * dot(warm, LUMA), uCrystal);
  }
  float lightsAlive(float flicker, float seed) {
    return mix(flicker, 0.92 + 0.08 * sin(uTime * 0.9 + seed), uCrystal);
  }"""

/** A fire basket's leg, in metres. */
internal const val LEG = 1.0

/** How tall a flame's picture is, in metres; its middle stands 0.2 m above the basket's rim, over the leg. */
internal const val FLAME = 0.9

/**
 * Where a fire burns brightest above the stone it stands on, in metres: low in its flame's picture, where the core is
 * (what the water mirrors).
 */
internal const val FIRE_HEART = LEG + 0.45

/**
 * The theatre of stone, built into [scene]; [time], [level] and [size] are the crowd's own (the time, how bright the
 * stage's light is, a hand's width in pixels at a metre). [show] hides or shows it.
 */
class StoneTheatre(scene: Scene, time: Uniform<Double>, level: Uniform<Double>, size: Uniform<Double>) {

    private val group: Group = Three.addon.createGroup()

    /** The stage's stone rim and the water round it. */
    private val water: Water

    /** The sky's colours low and high, which the polished stone mirrors ([sky]). */
    private val horizon = uniform(vec(0.0, 0.0, 0.0))
    private val zenith = uniform(vec(0.0, 0.0, 0.0))

    /**
     * What burns at the aisles ([lights]): the crystals' colour, and how far the lights have turned to them (0 fire, 1
     * crystals); how bright the flames burn and how far the crystals have grown, as they change places.
     */
    private val hue = uniform(vec(1.0, 1.0, 1.0))
    private val crystal = uniform(0.0)
    private val flame = uniform(1.0)
    private val grown = uniform(0.0)

    /** The flames, and the crystals that stand in their baskets instead where the land asks for them. */
    private lateinit var flames: Points
    private lateinit var crystals: InstancedMesh

    init {
        scene.add(group)

        val uniforms = uniformsOf(
            "uTime" to time,
            "uLevel" to level,
            "uHorizon" to horizon,
            "uZenith" to zenith,
            "uFireHue" to hue,
            "uCrystal" to crystal,
        )
        // the stone: the ground, the tiers, the walls, the stands' ends
        stones(ends = true) { fragment -> shader(vertex = AT_VERTEX, fragment = fragment, uniforms = uniforms) }.forEach { group.add(it) }

        stumps(top = TheatreTiers.surface(TheatreTiers.TOP))
        fires(size = size, time = time, level = level)
        crystals = crystals(time = time, level = level)
        water = Water(group = group, time = time, level = level, hue = hue, crystal = crystal)
    }

    /**
     * What burns at the aisles this frame ([TheatreLightsFade], as the land behind the fence has it): the flames dying
     * down while the crystals grow in the baskets, or back, and the light on the stone, the walls and the water
     * turning with them. The fires stand before the fence, in plain view, so the change is eased, never cut.
     */
    fun lights(fade: TheatreLightsFade) {
        val share = fade.share

        fade.hue?.let { hue.value.set(it.first, it.second, it.third) }
        crystal.value = share
        flame.value = 1.0 - share
        grown.value = share
        flames.visible = share < 1.0
        crystals.visible = share > 0.0
    }

    /** The sky at this time of day ([SkyColors]), for what mirrors it; none: the night sky as made. */
    fun sky(light: SkyColors?) {
        water.sky(light)
        horizon.value.set(light?.horizon?.first ?: 0.0, light?.horizon?.second ?: 0.0, light?.horizon?.third ?: 0.0)
        zenith.value.set(light?.zenith?.first ?: 0.0, light?.zenith?.second ?: 0.0, light?.zenith?.third ?: 0.0)
    }

    /** Shows the theatre of stone ([visible]) or hides it. */
    fun show(visible: Boolean) {
        group.visible = visible
    }

    /**
     * The column stumps on the rim behind the last row, between the upper stairs: of uneven height, some fallen, dark
     * against the sky's band, none before the moon; their foot at [top].
     */
    private fun stumps(top: Double) {
        val places = (0 until 2 * TheatreTiers.LOWER).map { -PI / 2 + (it + 0.5) * PI / (2 * TheatreTiers.LOWER) }
            .filter { hash01(it * 31.7 + 2.0) > 0.25 }
            // none before the moon, which stands low over the back rows: a stump across it read as a mistake
            .filter { abs(it - atan2(Sky.MOON.x, Sky.MOON.z)) > 0.12 }
        val column = Three.addon.createCylinderGeometry(
            radiusTop = 0.36,
            radiusBottom = 0.42,
            height = 1.0,
            radialSegments = 10,
            heightSegments = 1,
            openEnded = false,
            thetaStart = 0.0,
            thetaLength = 2 * PI,
        )
        val dark = Three.addon.createMeshBasicMaterial(jsObject<MaterialParameters> { color = 0x07080c }).also { it.fog = false }
        val stumps = Three.addon.createInstancedMesh(geometry = column, material = dark, count = places.size)
        val upright = quat()
        val off = TheatreTiers.TOP + 0.5

        places.forEachIndexed { i, angle ->
            val high = RIM + 0.6 + 3.6 * hash01(angle * 17.3 + 5.0)

            stumps.setMatrixAt(
                i,
                mat4().compose(position = vec(off * sin(angle), top + high / 2, off * cos(angle)), quaternion = upright, scale = vec(1.0, high, 1.0)),
            )
        }

        stumps.frustumCulled = false
        group.add(stumps)
    }

    /** The fires: an iron basket on a leg at each of [TheatreTiers.fires], and a flame in it. */
    private fun fires(size: Uniform<Double>, time: Uniform<Double>, level: Uniform<Double>) {
        val fires = TheatreTiers.fires
        val iron = Three.addon.createMeshBasicMaterial(jsObject<MaterialParameters> { color = 0x1a120c }).also { it.fog = false }
        val leg = Three.addon.createInstancedMesh(
            geometry = Three.addon.createCylinderGeometry(
                radiusTop = 0.035,
                radiusBottom = 0.05,
                height = LEG,
                radialSegments = 6,
                heightSegments = 1,
                openEnded = false,
                thetaStart = 0.0,
                thetaLength = 2 * PI,
            ),
            material = iron,
            count = fires.size,
        )
        val basket = Three.addon.createInstancedMesh(
            geometry = Three.addon.createCylinderGeometry(
                radiusTop = 0.30,
                radiusBottom = 0.12,
                height = 0.22,
                radialSegments = 12,
                heightSegments = 1,
                openEnded = false,
                thetaStart = 0.0,
                thetaLength = 2 * PI,
            ),
            material = iron,
            count = fires.size,
        )
        val upright = quat()
        val asBuilt = vec(1.0, 1.0, 1.0)

        fires.forEachIndexed { i, fire ->
            leg.setMatrixAt(i, mat4().compose(position = vec(fire.x, fire.y + LEG / 2, fire.z), quaternion = upright, scale = asBuilt))
            basket.setMatrixAt(i, mat4().compose(position = vec(fire.x, fire.y + LEG + 0.11, fire.z), quaternion = upright, scale = asBuilt))
        }

        leg.frustumCulled = false
        basket.frustumCulled = false
        group.add(leg)
        group.add(basket)

        flames = Three.addon.createPoints(
            flamePoints(),
            Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
                this.uniforms = uniformsOf("uTime" to time, "uLevel" to level, "uSize" to size, "uFlame" to flame)
                vertexShader = FLAME_VERTEX
                fragmentShader = FLAME_FRAGMENT
                transparent = true
                depthWrite = false
                blending = Blending.AdditiveBlending
            }),
        )

        flames.frustumCulled = false
        group.add(flames)
    }

    /**
     * The crystals: in each basket a cluster of [SHARDS] long six-sided shards leaning out from its middle, glowing
     * from within in the lights' colour, brightest through their core and at their foot, faceted (KLANG-00526: "some
     * blue or orange glowing crystals"). Grown as far as the lights have turned ([lights]), hidden until a land asks
     * for them. Real geometry, so the mirror floor and every camera see them as they stand.
     */
    private fun crystals(time: Uniform<Double>, level: Uniform<Double>): InstancedMesh {
        val fires = TheatreTiers.fires
        // a shard from its foot (at 0) up to a blunt point (at 1); scaled to its length for each
        val shard = Three.addon.createCylinderGeometry(
            radiusTop = 0.012,
            radiusBottom = 0.06,
            height = 1.0,
            radialSegments = 6,
            heightSegments = 1,
            openEnded = false,
            thetaStart = 0.0,
            thetaLength = 2 * PI,
        ).translate(0.0, 0.5, 0.0)
        val mesh = Three.addon.createInstancedMesh(
            geometry = shard,
            material = Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
                this.uniforms = uniformsOf("uTime" to time, "uLevel" to level, "uFireHue" to hue, "uGrown" to grown)
                vertexShader = CRYSTAL_VERTEX
                fragmentShader = CRYSTAL_FRAGMENT
            }),
            count = fires.size * SHARDS,
        )

        fires.forEachIndexed { i, fire ->
            for (k in 0 until SHARDS) {
                val seed = hash01(i * 13.7 + k * 3.1 + 0.5)
                // the first stands nearly upright in the middle, the others lean out round it
                val lean = if (k == 0) 0.08 else 0.30 + 0.25 * seed
                val round = 2 * PI * k / (SHARDS - 1) + 1.3 * hash01(i * 5.3 + k)
                val long = if (k == 0) 0.75 else 0.38 + 0.30 * hash01(i * 2.9 + k * 7.7)
                val tilt = quat().setFromAxisAngle(vec(cos(round), 0.0, -sin(round)), lean)

                mesh.setMatrixAt(
                    i * SHARDS + k,
                    mat4().compose(
                        position = vec(fire.x, fire.y + LEG + 0.12, fire.z),
                        quaternion = tilt,
                        scale = vec(0.8 + 0.4 * seed, long, 0.8 + 0.4 * seed),
                    ),
                )
            }
        }

        mesh.frustumCulled = false
        mesh.visible = false
        group.add(mesh)

        return mesh
    }

    private fun shader(vertex: String, fragment: String, uniforms: Uniforms): Material =
        Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
            this.uniforms = uniforms
            vertexShader = vertex
            fragmentShader = fragment
            side = MaterialSide.DoubleSide          // seen from within, and from below by the mirror
        })

    internal companion object {
        /** The flames: a point over each of [TheatreTiers.fires], its middle above the basket's rim, and its seed. */
        internal fun flamePoints(): BufferGeometry {
            val fires = TheatreTiers.fires
            val geometry = Three.addon.createBufferGeometry()

            geometry.setAttribute(
                "position",
                Three.addon.createFloat32Attribute(fires.flatMap { listOf(it.x, it.y + LEG + 0.2 + FLAME / 2, it.z) }.toTypedArray(), 3),
            )
            geometry.setAttribute(
                "seed",
                Three.addon.createFloat32Attribute(fires.indices.map { hash01(it * 7.1 + 0.3) }.toTypedArray(), 1),
            )

            return geometry
        }

        /**
         * The theatre's stone, each piece where it stands: the flat ground before the slope, the lower and the upper
         * tier, the wall behind the walkway, the rim wall behind the last row and, with [ends], the stands' two ends
         * stepping down toward the fence; each drawn with what [shader] makes of its fragment code. The theatre builds
         * itself of these, and the shadow theatre behind the fence its mirrored half (`stage/ShadowTheatre.kt`, KLANG-00565),
         * which needs no ends: the two halves close the circle.
         */
        internal fun stones(ends: Boolean, shader: (fragment: String) -> Material): List<Mesh> {
            val stone = shader(TERRACE_FRAGMENT)
            val lowFrom = TheatreTiers.surface(CrowdPlaces.RISE)
            val lowTo = TheatreTiers.surface(TheatreTiers.WALK_END - 1e-6)
            val upFrom = TheatreTiers.surface(TheatreTiers.WALK_END)
            val upTo = TheatreTiers.surface(TheatreTiers.TOP)

            fun piece(geometry: BufferGeometry, material: Material, y: Double): Mesh = Three.addon.createMesh(geometry, material).also {
                it.position.y = y
                it.frustumCulled = false
            }

            return listOfNotNull(
                // the flat ground before the slope, from the first row on (the maintainer, 2026-12-10: "the area of the
                // crowd close to the circle needs 'some floor' instead of full black"); the open ground before it the
                // shader leaves
                piece(
                    geometry = ring(inner = CrowdPlaces.FIRST - 1.0, outer = CrowdPlaces.RISE, high = 0.0),
                    material = stone,
                    y = TheatreTiers.surface(0.0),
                ),
                // the lower tier, up the slope to the walkway's end, and the upper one, lifted onto the wall
                piece(
                    geometry = ring(inner = CrowdPlaces.RISE, outer = TheatreTiers.WALK_END, high = lowTo - lowFrom),
                    material = stone,
                    y = (lowFrom + lowTo) / 2,
                ),
                piece(
                    geometry = ring(inner = TheatreTiers.WALK_END, outer = TheatreTiers.TOP, high = upTo - upFrom),
                    material = stone,
                    y = (upFrom + upTo) / 2,
                ),
                // the wall behind the walkway: its face from the walkway up to the upper tier
                piece(
                    geometry = ring(inner = TheatreTiers.WALK_END, outer = TheatreTiers.WALK_END, high = TheatreTiers.LIFT),
                    material = shader(wall(doors = true, high = TheatreTiers.LIFT)),
                    y = lowTo + TheatreTiers.LIFT / 2,
                ),
                // the rim wall behind the last row
                piece(
                    geometry = ring(inner = TheatreTiers.TOP, outer = TheatreTiers.TOP, high = RIM),
                    material = shader(wall(doors = false, high = RIM)),
                    y = upTo + RIM / 2,
                ),
                // the two ends of the stands step down to the floor toward the fence instead of breaking off
                if (ends) piece(geometry = flanks(), material = stone, y = 0.0) else null,
            )
        }

        /**
         * The stands' two ends, where the half ring stops (straight out to either side of the stage): each steps down in
         * terraces [FLANK_RISE] m high and [FLANK_TREAD] m deep from the stands' surface toward the fence until it reaches
         * the floor, with a face where the stands end outside, so the stands settle into the ground as an ancient
         * theatre's do instead of breaking off (the maintainer, 2026-12-12: "the audience still need to end with probably
         * stairs ... i do not like that it falls off at once").
         */
        private fun flanks(): BufferGeometry {
            val xyz = mutableListOf<Double>()

            fun quad(a: List<Double>, b: List<Double>, c: List<Double>, d: List<Double>) {
                xyz += a + b + c + a + c + d
            }

            // the slope sampled, and both sides of the walkway's lift, so a terrace steps up there as the stands do
            val samples = ((TheatreTiers.TOP - CrowdPlaces.RISE) / FLANK_SAMPLE).toInt()
            val lift = listOf(TheatreTiers.WALK_END - 1e-6, TheatreTiers.WALK_END, TheatreTiers.TOP)
            val offs = ((0..samples).map { CrowdPlaces.RISE + it * FLANK_SAMPLE } + lift)
                .filter { it <= TheatreTiers.TOP }
                .distinct()
                .sorted()
            val terraces = (TheatreTiers.surface(TheatreTiers.TOP) / FLANK_RISE).toInt() + 1

            for (side in listOf(-1.0, 1.0)) {
                for (k in 1..terraces) {
                    val near = -(k - 1) * FLANK_TREAD
                    val far = -k * FLANK_TREAD

                    for (i in 0 until offs.size - 1) {
                        val (o0, o1) = offs[i] to offs[i + 1]
                        val top0 = max(TheatreTiers.surface(o0) - k * FLANK_RISE, 0.0)
                        val top1 = max(TheatreTiers.surface(o1) - k * FLANK_RISE, 0.0)
                        val up0 = max(TheatreTiers.surface(o0) - (k - 1) * FLANK_RISE, 0.0)
                        val up1 = max(TheatreTiers.surface(o1) - (k - 1) * FLANK_RISE, 0.0)

                        if (up0 <= 0.0 && up1 <= 0.0) {
                            continue
                        }

                        // its riser, then its tread
                        quad(
                            a = listOf(side * o0, top0, near),
                            b = listOf(side * o1, top1, near),
                            c = listOf(side * o1, up1, near),
                            d = listOf(side * o0, up0, near),
                        )

                        if (top0 > 0.0 || top1 > 0.0) {
                            quad(
                                a = listOf(side * o0, top0, near),
                                b = listOf(side * o0, top0, far),
                                c = listOf(side * o1, top1, far),
                                d = listOf(side * o1, top1, near),
                            )
                        }
                    }

                    // its face where the stands end outside
                    val edge = max(TheatreTiers.surface(TheatreTiers.TOP) - k * FLANK_RISE, 0.0)

                    if (edge > 0.0) {
                        val out = side * TheatreTiers.TOP

                        quad(a = listOf(out, 0.0, near), b = listOf(out, 0.0, far), c = listOf(out, edge, far), d = listOf(out, edge, near))
                    }
                }
            }

            val geometry = Three.addon.createBufferGeometry()

            geometry.setAttribute("position", Three.addon.createFloat32Attribute(xyz.toTypedArray(), 3))

            return geometry
        }

        /**
         * Half a ring round the stage's middle, on the side the band looks to: from [inner] m to [outer] m off the middle,
         * climbing [high] m (both the same: an upright wall [high] m tall; no height: flat), its middle at 0.
         */
        private fun ring(inner: Double, outer: Double, high: Double): BufferGeometry = Three.addon.createCylinderGeometry(
            radiusTop = outer,
            radiusBottom = inner,
            height = high,
            radialSegments = 128,
            heightSegments = 1,
            openEnded = true,
            thetaStart = -PI / 2,
            thetaLength = PI,
        )

        /** The stands' ends' terraces ([flanks]): how high and how deep each is, and how finely they follow the slope, in metres. */
        const val FLANK_RISE = 0.9
        const val FLANK_TREAD = 1.3
        const val FLANK_SAMPLE = 0.5

        /** The rim wall's height above the last row's stone, in metres. */
        const val RIM = 1.4

        /**
         * The shadow theatre's mist: its colour as shares of the land's mist's brightness, how thick it gets, and from
         * where to where it thickens, in metres from the stage's middle ([SHADOW_THEATRE_MIST_GLSL]).
         */
        val SHADOW_THEATRE_MIST = listOf(0.30, 0.42, 0.62)
        const val SHADOW_THEATRE_MIST_SKY = 0.5
        const val SHADOW_THEATRE_MISTY = 0.92
        const val SHADOW_THEATRE_MIST_FROM = 26.0
        const val SHADOW_THEATRE_MIST_TO = 82.0

        /**
         * The shadow theatre's mist (the maintainer, 2026-12-19, of what could surround it: the surroundings as dark
         * shapes together with a mist that swallows the rim): its cold colour, from the land's mist's brightness
         * and half the low sky's colour, so what stands deep in it goes into the sky (`uVistaMist` and `uSkyLow`,
         * declared by whoever takes this), and how deep in it a place [off] m from the stage's middle
         * lies: none over the lower rows, most of all behind the rim, where the horizon's shapes stand.
         */
        internal val SHADOW_THEATRE_MIST_GLSL = """
  vec3 coldMist() {
    vec3 cold = dot(uVistaMist, vec3(0.3333)) * vec3(${SHADOW_THEATRE_MIST.joinToString { it.toFixed(2) }});
    return mix(cold, uSkyLow, ${SHADOW_THEATRE_MIST_SKY.toFixed(2)});
  }
  float coldMisty(float off) {
    float thick = smoothstep(${SHADOW_THEATRE_MIST_FROM.toFixed(1)}, ${SHADOW_THEATRE_MIST_TO.toFixed(1)}, off);
    return ${SHADOW_THEATRE_MISTY.toFixed(2)} * thick;
  }"""

        /**
         * The shadow theatre's colours (`drawn` in [NUMBERS]): how much of the stone's own colour it keeps, and what
         * it keeps of red, green and blue, so it stands cold beside the theatre; and how much deeper its darks lie
         * (a power on its colour: 1 as the theatre's, which reads milky in the far picture).
         */
        const val SHADOW_THEATRE_DEEP = 1.3
        const val SHADOW_THEATRE_COLOUR = 0.6
        val SHADOW_THEATRE_COLD = listOf(0.75, 0.95, 1.3)

        /** How much of what is round it the stone mirrors, at most (looking along it). */
        const val SHINE = 0.45

        /** How much of the stone's shine shows below the crowd, between their feet: darker than on the ways. */
        const val UNDER_CROWD = 0.35

        /** The cold lights' light on the heads of the shadow theatre's crowd, before the theatre's cold grade. */
        private val SHADOW_THEATRE_HEADS = listOf(0.020, 0.034, 0.060)

        /** How much of the cold flames' light shows where the shadow theatre's crowd stands (the theatre's own: 0.5). */
        private const val SHADOW_THEATRE_MASS = 0.2

        /** How much it mirrors seen straight on, as a share of that: between polished stone (0.04) and the stage's mirror. */
        const val METAL = 0.35

        /** How far askew each block lies, so its glint is its own: very little, so they shine alike. */
        const val ASKEW = 0.025

        /** How much less polished a block may be than the most polished: each its own, all alike. */
        const val POLISH_SPREAD = 0.35

        /** How tight a fire's glint on the stone is (the power of its lobe), and how bright: small and sharp. */
        const val GLINT = 900.0
        const val GLINT_LIGHT = 0.35



        // The numbers of the theatre, for its shaders
        val NUMBERS = """
  const float PI = 3.14159265;
  const float WALK = ${TheatreTiers.WALK.toFixed(3)};
  const float WALK_END = ${TheatreTiers.WALK_END.toFixed(3)};
  const float WALK_WIDE = ${TheatreTiers.WALK_WIDE.toFixed(3)};
  const float TOP = ${TheatreTiers.TOP.toFixed(3)};
  const float HALF_STAIR = ${(TheatreTiers.STAIR / 2).toFixed(3)};
  const float STAIR_STEP = ${TheatreTiers.STAIR_STEP.toFixed(3)};
  const float LOWER = ${TheatreTiers.LOWER.toDouble().toFixed(1)};
  const float STEP = ${TheatreTiers.STEP.toFixed(3)};
  const float RISE = ${CrowdPlaces.RISE.toFixed(3)};
  const float FRONT = ${CrowdPlaces.FRONT.toFixed(3)};
  const float OPEN_SIDE = ${CrowdPlaces.OPEN_SIDE.toFixed(3)};
  const float ROWS = ${CrowdPlaces.ROWS.toFixed(3)};
  const float APART = ${CrowdPlaces.APART.toFixed(3)};
  const float FIRE_LOW = ${(TheatreTiers.surface(0.0) + FIRE_HEART).toFixed(3)};
  const float FIRE_HIGH = ${(TheatreTiers.surface(TheatreTiers.WALK_END - 0.5) + FIRE_HEART).toFixed(3)};
  const float SHINE = ${SHINE.toFixed(2)};
  const float METAL = ${METAL.toFixed(2)};
  const float ASKEW = ${ASKEW.toFixed(3)};
  const float POLISH_SPREAD = ${POLISH_SPREAD.toFixed(2)};
  const float GLINT = ${GLINT.toFixed(1)};
  const float GLINT_LIGHT = ${GLINT_LIGHT.toFixed(2)};
  const float TUNNEL_DEEP = ${TUNNEL_DEEP.toFixed(2)};
  const float TUNNEL_LIGHT_AT = ${TUNNEL_LIGHT_AT.toFixed(2)};
  const float TUNNEL_LIGHT_UP = ${TUNNEL_LIGHT_UP.toFixed(2)};
  const float TUNNEL_LIGHT = ${TUNNEL_LIGHT.toFixed(2)};
  const float TUNNEL_GLOW = ${TUNNEL_GLOW.toFixed(3)};
  uniform float uTime, uLevel;
  uniform vec3 uHorizon, uZenith;
  $LIGHTS_GLSL
  varying vec3 vAt;
  varying vec3 vWorld;
  // exactly the dark's colour, as the dark itself is drawn, so the edges do not show
  const vec3 DARK = vec3(2.0, 3.0, 8.0) / 255.0;
  float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
  // The shadow theatre (SHADOW_THEATRE, `stage/ShadowTheatre.kt`, KLANG-00565): this theatre's other half, mirrored along z behind the
  // fence to close the circle, in cold colours, its crowd only their cold lights. Its stone is this code, so the
  // two halves match: [own] turns a direction or a place of the world into the theatre's own (mirrored for the twin),
  // [drawn] grades its colour cold
  // for the far picture (the theatre's own colours go to the screen as they are)
#ifdef SHADOW_THEATRE
  uniform vec3 uVistaMist, uSkyLow;
  $SHADOW_THEATRE_MIST_GLSL
#endif
  vec3 own(vec3 world) {
#ifdef SHADOW_THEATRE
    world.z = -world.z;
#endif
    return world;
  }
  vec3 drawn(vec3 c) {
#ifdef SHADOW_THEATRE
    float grey = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(grey), c, ${SHADOW_THEATRE_COLOUR.toFixed(2)}) * vec3(${SHADOW_THEATRE_COLD.joinToString { it.toFixed(2) }});
    c = pow(max(c, 0.0), vec3(${SHADOW_THEATRE_DEEP.toFixed(2)}));
    // (and into the mist, the further from the stage)
    return mix(c, coldMist(), coldMisty(length(vAt.xz)));
#else
    return c;
#endif
  }
  // the lower stairs' axis nearest to [angle] (their fires stand on it), at most three to either side of the middle
  float lowerAxis(float angle) {
    float turn = PI / LOWER;
    return clamp(floor(angle / turn + 0.5), -(LOWER / 2.0 - 1.0), LOWER / 2.0 - 1.0) * turn;
  }
  // the first row's distance from the stage's middle at [angle]: the open ground's oval
  float firstRow(float angle) {
    vec2 o = vec2(sin(angle) / OPEN_SIDE, cos(angle) / FRONT);
    return 1.0 / length(o);
  }
  // a fire's restless light, 0.7 to 1.1, each its own; a crystal's slow breath instead (lightsAlive)
  float flicker(float axis, float which) {
    float s = axis * 7.0 + which * 3.3;
    float fire = 0.9 + 0.12 * sin(uTime * 11.0 + s) * sin(uTime * 7.3 + s * 2.1) + 0.08 * sin(uTime * 23.0 + s * 5.0);
    return lightsAlive(fire, s);
  }
  // a fire's light on the stone [square] m (squared) from its foot: a bright pool, and a wide faint one round it, in
  // which the worn stone comes out of the dark (`ref/style.md`: the theatre is dark, and real where it is lit); [aside]
  // how far toward the middle between two aisles the place lies (0 to 1): a place takes its nearest aisle's fire only, so
  // the wide pool is gone before the next aisle's begins
  float pool(float square, float aside) {
    return exp(-square / 4.0) + 0.42 * exp(-square / 26.0) * (1.0 - smoothstep(0.55, 0.97, aside));
  }
  // the band's golden line, gone out into the theatre: inlaid in the paving round the stage and along each terrace's
  // edge where the ground climbs, the same step apart, worn away in places, and fainter from
  // one to the next, until it is lost in the dark toward the rim. Cost: a hash and a few sums for a pixel of the terraces
  vec3 goldEdge(float off, float along, float ring) {
    float wide = fwidth(off) / STEP;
    float line = 1.0 - smoothstep(0.012, 0.012 + 1.5 * wide + 0.008, abs(ring - 0.5));
    // (thinner than a dot far off: as much light as it covers)
    line *= min(1.0, 0.024 / max(wide, 1e-4));
    float worn = smoothstep(0.18, 0.4, hash(vec2(floor(off / STEP), floor(along / 2.3))));
    return vec3(0.85, 0.50, 0.17) * line * worn * exp(-max(off - FRONT, 0.0) / 17.0);
  }
  // the fires' warm light on the stone at a place [off] m out, [angle] round
  vec3 firelight(float off, float angle, float wall) {
    float axis = lowerAxis(angle);
    float across = off * (angle - axis);
    float a = off - (firstRow(axis) + 0.9);
    float b = off - (WALK_END - 0.5);
    // (no fire at the first row on the middle aisle, on the walkway only every other aisle's, none on the rim: see
    // TheatreTiers.fires and onWalk)
    float walk = 1.0 - mod(abs(floor(axis / (PI / LOWER) + 0.5)), 2.0);
    float aside = abs(angle - axis) / (PI / LOWER * 0.5);
    float light = pool(a * a + across * across, aside) * flicker(axis, 0.0) * step(0.01, abs(axis))
      + pool(b * b + across * across, aside) * flicker(axis, 1.0) * (1.0 - step(WALK_END, off) * (1.0 - wall)) * walk;
    return lightsTint(vec3(0.26, 0.105, 0.028)) * light;
  }
  // the stone's metallic shine where it faces [n], on the block or slab [cell] (the maintainer, 2026-12-14: the stones
  // "a bit more shiny / reflective", then "more 'metallic'"): like metal it mirrors much of what is round it even
  // seen straight on, tinted in its own cool colour: the sky above the horizon, the theatre's warm dusk below it; and
  // the two fires nearest round [angle] (at the first row and on the walkway) in small sharp glints. Each block lies a
  // little askew and is a little more or less polished, so the blocks shine alike yet each its own (the maintainer:
  // "much more similar, yet still different in reflectiveness and less bright")
  vec3 sheen(vec3 n, float angle, vec2 cell) {
    vec2 askew = vec2(hash(cell + 3.1), hash(cell + 7.7)) - 0.5;
    vec3 m = normalize(n + vec3(askew.x, askew.y, askew.x - askew.y) * ASKEW);
    vec3 eye = normalize(vWorld - cameraPosition);
    vec3 r = reflect(eye, m);
    float fresnel = METAL + (1.0 - METAL) * pow(1.0 - clamp(dot(-eye, m), 0.0, 1.0), 5.0);
    vec3 sky = mix(uZenith, uHorizon, exp(-max(r.y, 0.0) * 3.0));
    vec3 dusk = mix(uHorizon * 0.3, vec3(0.05, 0.03, 0.015), clamp(-r.y * 4.0, 0.0, 1.0));
    vec3 around = mix(dusk, sky, step(0.0, r.y));
    float axis = lowerAxis(angle);
    vec2 round_ = vec2(sin(axis), cos(axis));
    vec3 low = own(vec3(round_ * (firstRow(axis) + 0.9), FIRE_LOW).xzy);
    vec3 high = own(vec3(round_ * (WALK_END - 0.5), FIRE_HIGH).xzy);
    float walk = 1.0 - mod(abs(floor(axis / (PI / LOWER) + 0.5)), 2.0);
    float glint = pow(max(dot(r, normalize(low - vWorld)), 0.0), GLINT) * step(0.01, abs(axis)) * flicker(axis, 0.0)
      + pow(max(dot(r, normalize(high - vWorld)), 0.0), GLINT) * walk * flicker(axis, 1.0);
    // each block a little more or less polished than the next
    float polish = 1.0 - POLISH_SPREAD * hash(cell + 11.3);
    return polish * (vec3(0.80, 0.88, 1.0) * SHINE * fresnel * around + lightsTint(vec3(1.0, 0.55, 0.2)) * GLINT_LIGHT * glint);
  }
"""

        val AT_VERTEX = """
  varying vec3 vAt;
  varying vec3 vWorld;
  void main() {
    vAt = position;
    vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
    gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
  }"""

        // The stone where the crowd stands and the ways where nobody does. A way is pale stone in the moon: on the
        // slope its steps a fine pattern of lit treads and dark risers (the moon stands behind the last rows, so a
        // riser, which faces the stage, lies in shadow), before it level paving; far off, where the steps are finer
        // than the picture's dots, they melt into their mean. Between the ways the crowd: the lights they hold up fall
        // on their heads and shoulders and on the stone between them, a faint warm grain, head by head and row by row.
        val TERRACE_FRAGMENT = """
$NUMBERS
  void main() {
    // nothing on the open ground before the stage
    vec2 oval = vAt.xz / vec2(OPEN_SIDE, FRONT);
    if (dot(oval, oval) < 1.0) {
      discard;
    }
    float off = length(vAt.xz);
    float angle = atan(vAt.x, vAt.z);
    float slope = step(RISE, off);
    float turn = PI / (off < WALK ? LOWER : LOWER * 2.0);
    float nearest = floor(angle / turn + 0.5) * turn;
    float across = off * abs(angle - nearest);
    float soft = fwidth(off) + 0.02;
    float stair = (1.0 - smoothstep(HALF_STAIR - soft, HALF_STAIR + soft, across)) * step(abs(nearest), PI / 2.0 - turn / 2.0);
    float walk = smoothstep(WALK - soft, WALK + soft, off) * (1.0 - smoothstep(WALK_END - soft, WALK_END + soft, off));
    float way = max(stair, walk);
    // the steps: a dark riser, then the tread, brightest at its edge; the walkway one wide tread; level paving before
    // the slope
    float deep = walk > stair ? WALK_WIDE : STAIR_STEP;
    float s = fract((off - WALK) / deep);
    float tread = smoothstep(0.0, 0.25, s) * (0.55 + 0.45 * s);
    float fine = clamp(fwidth(off) / deep * 2.5, 0.0, 1.0);
    float lit = mix(mix(0.62, tread, slope), 0.62, fine);
    // worn stone: uneven from slab to slab, and darker down the middle of a stair, where the feet went
    float slab = hash(vec2(floor(off / deep), floor(across * 3.0 + nearest * 40.0)));
    float worn = 1.0 - 0.35 * stair * (1.0 - smoothstep(0.0, HALF_STAIR * 0.6, across)) * slope;
    vec3 stone = vec3(0.068, 0.070, 0.082) * lit * (0.8 + 0.4 * slab) * worn;
    // the crowd between the ways
    float along = off * angle;
    float grain = mix(hash(vec2(floor(off / ROWS), floor(along / APART))), 0.5, clamp(fwidth(off) / ROWS * 1.5, 0.0, 1.0));
    float ring = fract((off - WALK) / STEP);
    float edge = mix(smoothstep(0.78, 0.98, ring), 0.2, clamp(fwidth(off) / STEP * 2.5, 0.0, 1.0)) * slope;
    float clump = 0.6 + 0.4 * sin(along * 0.21 + off * 0.13) * sin(off * 0.17 - along * 0.09);
    vec3 crowd = vec3(0.050, 0.030, 0.014) * (0.35 + 0.65 * grain) * clump + vec3(0.022, 0.026, 0.036) * edge;
    // the candle light reaches a little way onto the stairs from either side
    float spill = stair * (1.0 - smoothstep(0.0, 0.7, HALF_STAIR - across));
#ifdef SHADOW_THEATRE
    // (the shadow theatre's crowd: a dark mass under its cold lights (Crowd's SHADOW_THEATRE), their light faint and cold on
    // heads and shoulders, head by head; no warm candle light on the stone. The maintainer, 2026-12-20)
    crowd = vec3(${SHADOW_THEATRE_HEADS.joinToString { it.toFixed(3) }}) * (0.35 + 0.65 * grain) * clump + vec3(0.022, 0.026, 0.036) * edge;
#else
    stone += vec3(0.040, 0.022, 0.008) * max(spill, walk * 0.5);
#endif
#ifdef SHADOW_THEATRE
    // (a dark mass: they hide the lit stone they stand on, more than the theatre's own crowd does)
    vec3 fire = firelight(off, angle, 0.0) * mix(${SHADOW_THEATRE_MASS.toFixed(2)}, 1.0, way);
#else
    vec3 fire = firelight(off, angle, 0.0) * mix(0.5, 1.0, way);
#endif
    // the stone of the ways shines like metal, worn smooth (its own colour darker, as metal's is); where the crowd
    // stands, they hide it
    vec3 shine = sheen(vec3(0.0, 1.0, 0.0), angle, vec2(floor(off / deep), floor(across * 3.0 + nearest * 40.0))) * worn;
    stone = stone * 0.6 + shine;
    // below the crowd the same stone shines too, darker, between their feet (the maintainer, 2026-12-14: "paint
    // something similar but darker below the crowds")
#ifndef SHADOW_THEATRE
    crowd += shine * ${UNDER_CROWD.toFixed(2)};
#endif
    // and the stone they stand on is paved: slabs a row deep and three places wide, each a little lighter or darker
    // than the next, dark joints between them, every second row set off by half a slab; barely seen (the maintainer,
    // 2026-12-18: "Barely perceptible but something that gives the floor under the viewers a hint of some
    // structure"). Far off, where a slab is smaller than the picture's dots, it melts into its mean. Cost: a few
    // sums for a pixel of the audience's ground, no shape and no picture
    vec2 slabAt = vec2(off / ROWS, along / (APART * 3.0));
    slabAt.y += 0.5 * mod(floor(slabAt.x), 2.0);
    vec2 inSlab = fract(slabAt);
    float joint = smoothstep(0.0, 0.07, inSlab.x) * smoothstep(0.0, 0.04, inSlab.y);
    float paved = mix((0.6 + 0.8 * hash(floor(slabAt) + 31.0)) * joint, 0.9, clamp(fwidth(off) / ROWS * 1.5, 0.0, 1.0));
#ifndef SHADOW_THEATRE
    crowd += vec3(0.016, 0.018, 0.025) * paved;
    fire += goldEdge(off, along, fract((off - WALK) / STEP + 0.5)) * 0.5 * (1.0 - walk);
#endif
    gl_FragColor = vec4(drawn(DARK + (mix(crowd, stone, way) + fire) * uLevel), 1.0);
  }"""

        /**
         * An upright wall's face, [high] m tall: courses of worn blocks, a lighter coping along the top, the fires'
         * light from below. With [doors] (the wall behind the walkway): a dark arched doorway in every second section
         * of the upper tier, and the upper stairs cut into it. Without (the rim): its top broken, blocks missing.
         *
         * Behind a doorway lies a tunnel (KLANG-00564; the maintainer, 2026-12-17: "how about a 'small torch' ...
         * meaning the tunnel is 'deep' ... or a crystal on the spaceship. And slight glow on the tunnel walls"): a
         * small light far inside, a fire's or a crystal's as the theatre's lights are ([LIGHTS_GLSL]), and its glow
         * on the walls. Cost: no shape and no picture; a few sums for a pixel in a doorway, nothing for any other.
         */
        fun wall(doors: Boolean, high: Double): String = """
$NUMBERS
  const float HIGH = ${high.toFixed(3)};
  const bool DOORS = $doors;
  // a doorway: half its width, and how high its sides stand before the arch springs, in metres
  const float DOOR_HALF = 0.62;
  const float DOOR_SPRING = 1.0;
  // What is seen through a doorway at [u] (across it and up, in metres) looking along [d] (across, up, in) from [off]
  // m away: a tunnel as wide and as high as the doorway, vaulted as its arch, with a small light of the theatre's kind far inside it and
  // its glow on the walls. Not built: worked out from the look alone, so it has depth as the camera moves and costs no shape.
  vec3 tunnel(vec2 u, vec3 d, float seed, float off) {
    const vec3 BLACK = vec3(0.003, 0.003, 0.005);
    if (d.z < 0.02) {
      return BLACK;
    }
    // where the look meets a side or the floor, or the vault above them (a half barrel on the sides, as the
    // doorway's arch: the glow on it follows the arch; a flat roof showed as a rectangle of light in a round
    // doorway, the maintainer, 2026-12-19), or the tunnel's end
    float sx = d.x >= 0.0 ? 1.0 : -1.0;
    float roof = DOOR_SPRING + DOOR_HALF;
    float tx = (sx * DOOR_HALF - u.x) / (sx * max(abs(d.x), 1e-4));
    float ty = d.y < 0.0 ? u.y / max(-d.y, 1e-4) : 1e9;
    float t = min(tx, ty);
    if (u.y + d.y * t > DOOR_SPRING) {
      vec2 o = u - vec2(0.0, DOOR_SPRING);
      float a = max(dot(d.xy, d.xy), 1e-8);
      float b = dot(o, d.xy);
      t = (-b + sqrt(max(b * b - a * (dot(o, o) - DOOR_HALF * DOOR_HALF), 0.0))) / a;
    }
    t = min(t, TUNNEL_DEEP / d.z);
    vec3 from = vec3(u, 0.0);
    // (held on the tunnel's faces: a sum's last digit would put the floor now over, now under a course's joint)
    vec3 hit = clamp(from + d * t, vec3(-DOOR_HALF, 0.0, 0.0), vec3(DOOR_HALF, roof, TUNNEL_DEEP));
    vec3 lamp = vec3(0.0, TUNNEL_LIGHT_UP, TUNNEL_LIGHT_AT);
    float alive = flicker(seed, 5.0);
    vec3 hue = lightsTint(vec3(1.0, 0.5, 0.16));
    // its glow on the walls, falling off with the distance from it; the courses of the blocks show in it
    vec3 away = hit - lamp;
    float course = 0.72 + 0.28 * smoothstep(0.0, 0.08, fract(hit.z / 0.95 + 0.25)) * smoothstep(0.0, 0.1, fract(hit.y / 0.42 + 0.5));
    // (from afar the joints are finer than the picture's dots and would glitter: they melt into their mean)
    course = mix(course, 0.86, smoothstep(14.0, 40.0, off + t));
    vec3 seen = BLACK + hue * TUNNEL_GLOW * alive * course / (0.5 + dot(away, away));
    // the light itself, small for being far, where the look passes it before it meets a wall
    float along = dot(lamp - from, d);
    if (along > 0.0 && along < t) {
      float miss = length(from + d * along - lamp);
      seen += hue * alive * (TUNNEL_LIGHT * exp(-miss * miss / 0.004) + TUNNEL_GLOW * 1.5 * exp(-miss * miss / 0.05));
    }
    return seen;
  }
  void main() {
    float off = length(vAt.xz);
    float angle = atan(vAt.x, vAt.z);
    float along = off * angle;
    float h = vAt.y + HIGH / 2.0;
    // a broken top: a block missing here and there, deeper in places
    float gap = hash(vec2(floor(along / 1.9), 7.0));
    if (!DOORS && h > HIGH - gap * gap * 0.9) {
      discard;
    }
    // the courses and the blocks, every other course shifted by half a block
    float row = floor(h / 0.42);
    float bx = along / 0.95 + mod(row, 2.0) * 0.5;
    float fx = fract(bx);
    float fy = fract(h / 0.42);
    float w = clamp(fwidth(bx) * 2.0, 0.0, 1.0);
    float mortar = mix(smoothstep(0.0, 0.05, fx) * smoothstep(1.0, 0.95, fx) * smoothstep(0.0, 0.07, fy) * smoothstep(1.0, 0.93, fy), 0.8, w);
    float tone = 0.7 + 0.6 * hash(vec2(floor(bx), row));
    vec3 stone = vec3(0.046, 0.054, 0.072) * tone * (0.5 + 0.5 * mortar);
    stone *= 1.0 + 0.7 * smoothstep(HIGH - 0.16, HIGH - 0.12, h) * (DOORS ? 1.0 : 0.0);
    // 0 in a doorway's dark, where nothing shines
    float door = 1.0;
    if (DOORS) {
      // the upper stairs cut into the wall: steps up to the upper tier
      float turn = PI / (LOWER * 2.0);
      float axis = floor(angle / turn + 0.5) * turn;
      float across = off * abs(angle - axis);
      if (across < HALF_STAIR && abs(axis) <= PI / 2.0 - turn / 2.0) {
        float t = fract(h / 0.3);
        stone = vec3(0.060, 0.072, 0.098) * mix(smoothstep(0.0, 0.3, t) * (0.5 + 0.5 * t), 0.6, clamp(fwidth(h) / 0.3 * 2.5, 0.0, 1.0));
      }
      // a doorway in the middle of every second upper section: dark within, its frame catching a little light
      float m = floor(angle / turn);
      float mid = (m + 0.5) * turn;
      vec2 u = vec2(off * (angle - mid), h);
      float arch = u.y < DOOR_SPRING ? abs(u.x) : length(u - vec2(0.0, DOOR_SPRING));
      if (mod(m, 2.0) < 0.5 && abs(mid) < PI / 2.0 - turn) {
        if (arch < DOOR_HALF) {
          // the look into the tunnel, in its own directions: across the doorway, up, and in (away from the stage)
          // (one tunnel a doorway, straight out from its middle; the theatre stands round the world's middle)
          vec3 eye = own(normalize(vWorld - cameraPosition));
          vec3 into = vec3(dot(eye, vec3(cos(mid), 0.0, -sin(mid))), eye.y, dot(eye, vec3(sin(mid), 0.0, cos(mid))));
          stone = tunnel(u, into, mid, length(vWorld - cameraPosition));
          door = 0.0;
        } else if (arch < DOOR_HALF + 0.12) {
          stone *= 1.7;
        }
      }
    }
    vec3 fire = firelight(off, angle, 1.0) * exp(-max(h - 0.6, 0.0) * 0.9) * 1.6;
    // the face shines like metal toward the stage, which it faces; not in a doorway's dark, nor in the mortar
    stone = stone * 0.6 + sheen(vec3(-normalize(vWorld.xz), 0.0).xzy, angle, vec2(floor(bx), row)) * mortar * door;
    gl_FragColor = vec4(drawn(DARK + (stone + fire) * uLevel), 1.0);
  }"""

        /**
         * A doorway's tunnel: how deep it is, how far in and how high its light stands, in metres; how bright the
         * light is and how bright its glow on the walls.
         */
        const val TUNNEL_DEEP = 13.0
        const val TUNNEL_LIGHT_AT = 9.5
        const val TUNNEL_LIGHT_UP = 0.65
        const val TUNNEL_LIGHT = 1.4
        const val TUNNEL_GLOW = 0.3

        /** How many shards a basket's crystals have. */
        const val SHARDS = 5

        val CRYSTAL_VERTEX = """
  uniform float uGrown;
  varying vec3 vWorld;
  varying float vUp;
  void main() {
    // grown from their foot as far as the lights have turned to them
    vec4 w = modelMatrix * instanceMatrix * vec4(position * uGrown, 1.0);
    vWorld = w.xyz;
    vUp = position.y;
    gl_Position = projectionMatrix * viewMatrix * w;
  }"""

        // A crystal glowing from within: each facet flat (its normal from the screen's derivatives), bright where it
        // is seen straight through and toward its foot, a pale rim where it turns away, breathing slowly, each a
        // little out of step with the next.
        val CRYSTAL_FRAGMENT = """
  uniform float uTime, uLevel, uGrown;
  uniform vec3 uFireHue;
  varying vec3 vWorld;
  varying float vUp;
  void main() {
    // a facet seen edge on has no area on the screen: its cross product is 0, kept from becoming NaN
    vec3 c = cross(dFdx(vWorld), dFdy(vWorld));
    vec3 n = c * inversesqrt(max(dot(c, c), 1e-20));
    vec3 eye = normalize(cameraPosition - vWorld);
    float facing = abs(dot(n, eye));
    float breath = 0.85 + 0.15 * sin(uTime * 0.9 + vWorld.x * 0.7 + vWorld.z * 0.3);
    vec3 colour = uFireHue * (0.5 + 1.3 * facing * facing) * mix(1.3, 0.55, vUp) * breath;
    colour += mix(uFireHue, vec3(1.0), 0.6) * pow(max(1.0 - facing, 0.0), 3.0) * 0.6;
    gl_FragColor = vec4(colour * uLevel * uGrown, 1.0);
    #include <tonemapping_fragment>
    #include <colorspace_fragment>
  }"""

        val FLAME_VERTEX = """
  attribute float seed;
  uniform float uSize;
#ifdef SHADOW_THEATRE
  uniform vec2 uLandSize;
  uniform vec3 uVistaMist, uSkyLow;
  $SHADOW_THEATRE_MIST_GLSL
  varying float vClear;
  // (how tall a flame is, in metres: the fires in the bowls name their own)
  #ifndef TALL
  #define TALL ${(FLAME * 0.7).toFixed(2)}
  #endif
#endif
  varying float vSeed;
  varying float vUpsideDown;
  void main() {
    vSeed = seed;
    // a point's picture always stands upright on the screen, so the mirror floor's camera (upside down: up is down
    // in the world) would mirror the flame upright; where the world's up points down on the screen, it is turned
    vUpsideDown = step(viewMatrix[1][1], 0.0);
    vec4 mv = modelViewMatrix * vec4(position, 1.0);
    gl_Position = projectionMatrix * mv;
#ifdef SHADOW_THEATRE
    // (the shadow theatre's cold flames, in the far picture: as tall there, from the picture's own height; fainter
    // the deeper in the mist)
    vClear = 1.0 - coldMisty(length(position.xz));
    gl_PointSize = max(2.0, projectionMatrix[1][1] * uLandSize.y * 0.5 * TALL / -mv.z);
#else
    // the crowd's hand is about a tenth of a metre at uSize: a flame ${FLAME.toFixed(1)} m tall
    gl_PointSize = max(2.0, uSize * ${(FLAME * 9.0).toFixed(2)} / -mv.z);
#endif
  }"""

        // A small fire: a body that narrows to a tip and sways, licks taller and lower on its own, yellow at its heart
        // and orange to red at its edges, in a faint warm halo.
        val FLAME_FRAGMENT = """
  uniform float uTime, uLevel, uFlame;
  varying float vSeed;
  varying float vUpsideDown;
#ifdef SHADOW_THEATRE
  varying float vClear;
#endif
  void main() {
    vec2 q = vec2(gl_PointCoord.x - 0.5, mix(1.0 - gl_PointCoord.y, gl_PointCoord.y, vUpsideDown));
    float t = uTime + vSeed * 50.0;
    float tall = 0.62 + 0.12 * sin(t * 6.1) + 0.07 * sin(t * 13.7 + 1.3);
    float y = q.y / tall;
    float sway = 0.05 * sin(t * 4.3 + y * 5.0) * y;
    float hw = 0.17 * pow(max(1.0 - y, 0.0), 0.7) * smoothstep(-0.05, 0.2, y);
    float d = abs(q.x - sway) / max(hw, 0.001);
    float body = (1.0 - smoothstep(0.55, 1.0, d)) * step(0.0, y) * (1.0 - smoothstep(0.8, 1.0, y));
    float core = (1.0 - smoothstep(0.0, 0.6, d)) * (1.0 - smoothstep(0.15, 0.55, y));
    vec3 colour = mix(vec3(1.0, 0.30, 0.05), vec3(1.0, 0.75, 0.32), core) * body * 1.7;
    colour += vec3(1.0, 0.40, 0.10) * exp(-length(q - vec2(0.0, 0.18)) * 7.0) * 0.30;
#ifdef SHADOW_THEATRE
    // (the shadow theatre's flame burns cold: the same fire, blue to pale; its cover in the far picture is its light)
    colour = mix(vec3(0.10, 0.32, 1.0), vec3(0.55, 0.85, 1.0), core) * body * 1.7;
    colour += vec3(0.12, 0.38, 1.0) * exp(-length(q - vec2(0.0, 0.18)) * 7.0) * 0.30;
#ifdef TALL
    // (a fire in a bowl, near enough to be seen as one: tongues from one bed, each with its own time, deep blue at
    // their edges and tips, pale only low at the heart)
    float lit = 0.0;
    float heart = 0.0;
    for (int i = 0; i < 5; i++) {
      float k = float(i) - 2.0;
      float reach_ = (0.80 - 0.15 * abs(k) + 0.05 * sin(k * 4.0)) * (0.82 + 0.18 * sin(t * (3.1 + 0.7 * k) + k * 2.4));
      float h = clamp(q.y / reach_, 0.0, 1.0);
      float bend = k * 0.085 * (1.0 - 0.45 * h) + 0.045 * h * sin(t * 2.7 + k * 1.7 - h * 4.5);
      float wide_ = 0.085 * pow(1.0 - h, 0.8) * (0.7 + 0.9 * smoothstep(0.0, 0.22, h));
      float in_ = 1.0 - smoothstep(0.35, 1.0, abs(q.x - bend) / max(wide_, 0.001));
      lit = max(lit, in_ * step(q.y, reach_));
      heart = max(heart, (1.0 - smoothstep(0.0, 0.75, abs(q.x - bend) / max(wide_, 0.001))) * (1.0 - smoothstep(0.05, 0.6, h)));
    }
    colour = mix(vec3(0.03, 0.17, 0.85), vec3(0.42, 0.78, 1.0), heart) * lit * (1.25 - 0.55 * q.y);
    colour += vec3(0.06, 0.24, 0.80) * max(exp(-length(q - vec2(0.0, 0.24)) * 6.5) - 0.06, 0.0) * 0.42;
#endif
    colour *= vClear;
    gl_FragColor = vec4(colour * uLevel, min(max(colour.r, max(colour.g, colour.b)) * uLevel, 1.0));
#else
    // dying down while crystals take its place (StoneTheatre.lights)
    gl_FragColor = vec4(colour * uLevel * uFlame, 1.0);
#endif
    #include <tonemapping_fragment>
    #include <colorspace_fragment>
  }"""
    }
}
