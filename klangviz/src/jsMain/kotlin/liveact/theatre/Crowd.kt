/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.theatre

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.lights.SkyColors
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.workshop.threejs.Blending
import io.peekandpoke.klang.workshop.threejs.Points
import io.peekandpoke.klang.workshop.threejs.ShaderMaterialParameters
import io.peekandpoke.klang.workshop.threejs.createBufferGeometry
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createFloat32Attribute
import io.peekandpoke.klang.workshop.threejs.createPoints
import io.peekandpoke.klang.workshop.threejs.createShaderMaterial
import io.peekandpoke.klang.workshop.threejs.fog
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.setAttribute
import io.peekandpoke.klang.workshop.threejs.toneMapped
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.klang.workshop.threejs.uniformsOf
import io.peekandpoke.kraft.addons.threejs.js.BufferGeometry
import io.peekandpoke.kraft.addons.threejs.js.MaterialParameters
import io.peekandpoke.kraft.addons.threejs.js.MaterialSide
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import io.peekandpoke.kraft.addons.threejs.js.Scene
import io.peekandpoke.kraft.utils.jsObject
import kotlin.math.PI

// The audience, as far as it is seen: the small lights people hold up, nothing more. They stand in half a circle
// around the stage, as in a giant open-air theatre, in loose rows below the stage's edge and a few metres off it,
// the ground rising toward the back. The lights differ: each has its own colour (amber to warm white, a few of
// them a cool white), its own size and brightness, and flickers on its own, unevenly, as a small flame or a tired
// lamp does. All of that is worked out on the graphics card from the light's own number, so it costs the page
// nothing. Each light moves as its arm does: a slow sway when the music is quiet, wider and with a soft rise on
// the beat the louder it gets. They light nothing. The show's camera stands before the first row, so those
// straight ahead of the stage are seen only when it looks back from behind the band, or from far away (the
// stadium shot); those at the stage's sides also stand behind the band when it is seen from the other side.

/**
 * Adds the audience's lights to [scene] (where they stand: [CrowdPlaces]), on the ground [look] asks for
 * ([TheatreLook]: the open ground, or a theatre of stone, [StoneTheatre]; [theatre] turns it over); with [eyes],
 * now and then a pair of eyes among them in the nearest rows (a trial, `?crowd=eyes`). Each frame:
 * [update].
 */
class Crowd(private val scene: Scene, look: TheatreLook = TheatreLook.Open, private val eyes: Boolean = false) {

    private val time = uniform(0.0)
    private val size = uniform(60.0)
    private val energy = uniform(0.0)
    private val low = uniform(0.0)
    private val beat = uniform(0.0)
    private val level = uniform(1.0)

    /** The lights all over the open ground, and those of the theatre of stone once it was asked for. */
    private val open: Points
    private var seated: Points? = null

    /** The open ground's dark terraces, and the theatre of stone once it was asked for. */
    private val terraces: Mesh
    private var stone: StoneTheatre? = null

    /** What burns at the stone theatre's aisles, eased from frame to frame, and whether a frame has eased it yet. */
    private val burnt = TheatreLightsFade()
    private var followed = false

    init {
        open = lights(CrowdPlaces.all)
        terraces = terraces()
        theatre(look)
    }

    /**
     * The ground turned to [to], at once: the theatre of stone and its lights are made the first time it is asked
     * for, and kept.
     */
    fun theatre(to: TheatreLook) {
        val tiers = to == TheatreLook.Tiers

        if (tiers && stone == null) {
            seated = lights(CrowdPlaces.seated)
            stone = StoneTheatre(scene = scene, time = time, level = level, size = size)
        }

        open.visible = !tiers
        terraces.visible = !tiers
        seated?.visible = tiers
        stone?.show(tiers)
    }

    /** The held-up [lights] as points in the scene. */
    private fun lights(lights: List<CrowdLight>): Points {
        val geometry = lightPoints(lights)
        val uniforms = uniformsOf("uTime" to time, "uSize" to size, "uEnergy" to energy, "uLow" to low, "uBeat" to beat, "uLevel" to level)

        val material = Three.addon.createShaderMaterial(jsObject<ShaderMaterialParameters> {
            this.uniforms = uniforms

            if (eyes) {
                this.asDynamic()["defines"] = jsObject<dynamic> { this["EYES"] = 1 }
            }

            vertexShader = VERTEX
            fragmentShader = FRAGMENT
            transparent = true
            depthWrite = false
            blending = Blending.AdditiveBlending
        })
        val points = Three.addon.createPoints(geometry, material)
        points.frustumCulled = false
        scene.add(points)

        return points
    }

    /** The open ground's terraces. */
    private fun terraces(): Mesh {
        // The terraces they stand on, where the ground climbs, and they themselves: nothing is seen of them in the
        // dark, but they are there, and what lies behind them is hidden: the sky shows above the last row only, between the lights of
        // those who stand on the theatre's rim, and not down among the audience (the moon's glow did: the
        // maintainer, 2026-11-17).
        val top = TheatreTiers.TOP
        val climbs = CrowdPlaces.SLOPE * (top - CrowdPlaces.RISE)
        val terraces = Three.addon.createMesh(
            // half a ring, open at both ends, on the side the band looks to
            Three.addon.createCylinderGeometry(
                radiusTop = top,
                radiusBottom = CrowdPlaces.RISE,
                height = climbs,
                radialSegments = 96,
                heightSegments = 1,
                openEnded = true,
                thetaStart = -PI / 2,
                thetaLength = PI,
            ),
            Three.addon.createMeshBasicMaterial(jsObject<MaterialParameters> { color = 0x020308 }).also {
                it.fog = false
                it.side = MaterialSide.DoubleSide          // seen from within: both of its faces
                // exactly the dark's colour, as the dark itself is drawn: not through the film's curve, which
                // would leave it a shade blacker, and its edge would show
                it.toneMapped = false
            },
        )

        // up to the people's shoulders: they stand there, dark, and only their held-up lights are above them. (At
        // the ground's own height the sky showed through the last rows, between the ground and the lights two
        // metres above it: the maintainer, 2026-11-17, "the moon glow reaching too deep into the audience".)
        terraces.position.y = -CrowdPlaces.PIT + climbs / 2 + TheatreTiers.SHOULDERS
        scene.add(terraces)

        return terraces
    }

    /**
     * Sets the lights for [t]: [height] is the picture's, in pixels; [energy] how loud the music is (0 to 1) and
     * [low] its low end; [beat] the time in beats; [level] how bright they are (0 to 1: the stage's light coming up
     * in a show that opens, from pitch black; 1 otherwise); [sky] the sky's own light at this time of day, which the
     * theatre of stone's water mirrors (none: the night sky as made); [burning] what burns at its aisles, as the land
     * behind the fence has it (KLANG-00526), the change toward it eased by [dt], the show's time since the last frame,
     * and where it [settle]s (a jump in time; the first frame too) where it is asked to be at once.
     */
    fun update(
        t: Double,
        height: Double,
        energy: Double,
        low: Double,
        beat: Double,
        level: Double = 1.0,
        sky: SkyColors? = null,
        burning: TheatreLights = TheatreLights.Fire,
        dt: Double = 0.0,
        settle: Boolean = false,
    ) {
        stone?.sky(sky)
        // the change between fire and crystals eased over the frames; on the first, and on a settling one, where it is
        // asked to be
        burnt.follow(to = burning, dt = dt, settle = settle || !followed)
        followed = true
        stone?.lights(burnt)
        time.value = t
        this.level.value = level
        this.energy.value = energy
        this.low.value = low
        this.beat.value = beat
        size.value = HAND * height          // a light about a hand wide, whatever the picture's size
    }

    internal companion object {
        /** A light's size: a hand's width at a metre, as a share of the picture's height (the shadow theatre's too). */
        const val HAND = 0.18

        /** Out to here from the stage's middle, in metres, a light may be a pair of eyes (`?crowd=eyes`). */
        const val EYES_TO = 24.0

        /**
         * How far the shadow theatre's crowd sways along its row and rises, in metres, and at how much of the
         * theatre's pace (the maintainer, 2026-12-20: "just make the audience move slightly, less than on the 'real'
         * side"): about half of what the theatre's own crowd does in middling music, slower, whatever the music does.
         */
        const val SHADOW_THEATRE_SWAY = 0.045
        const val SHADOW_THEATRE_RISE = 0.015
        const val SHADOW_THEATRE_PACE = 0.6

        /** The held-up [lights] as points: each one's place, its own number (`seed`) and its group's (`group`). */
        internal fun lightPoints(lights: List<CrowdLight>): BufferGeometry {
            val geometry = Three.addon.createBufferGeometry()

            geometry.setAttribute(
                "position",
                Three.addon.createFloat32Attribute(lights.flatMap { listOf(it.x, it.y, it.z) }.toTypedArray(), 3),
            )
            geometry.setAttribute("seed", Three.addon.createFloat32Attribute(lights.map { it.seed }.toTypedArray(), 1))
            geometry.setAttribute("group", Three.addon.createFloat32Attribute(lights.map { it.group }.toTypedArray(), 1))

            return geometry
        }

        // With SHADOW_THEATRE: the shadow theatre's crowd (`stage/ShadowTheatre.kt`, KLANG-00565; the maintainer, 2026-12-19: "Crowds
        // of cold light"): the same people in the same places, mirrored, their lights cold and moving slightly, less
        // than the theatre's own: a slow sway and a small rise, no beat, a steadier glow; drawn into the far picture
        val VERTEX = """
  attribute float seed, group;
  uniform float uTime, uSize, uEnergy, uLow, uBeat;
#ifdef SHADOW_THEATRE
  uniform vec2 uLandSize;
  uniform vec3 uVistaMist, uSkyLow;
  ${StoneTheatre.SHADOW_THEATRE_MIST_GLSL}
#endif
  varying float vGlow;
  varying vec3 vTint;
#ifdef EYES
  // how much this light is a pair of eyes (1 or 0), and how far open they are
  varying vec2 vEyes;
#endif
  void main() {
    vec3 p = position;
    // the arm. People stand in groups, and a group moves as one: the same sway, the same beat, the same
    // liveliness; each of them only a little off the others. It sways slowly when the music is quiet, wider the
    // louder it is; with the music it goes up on the beat (some groups on every second beat), and the low end's
    // level pushes it further
    // (not as one man, though: each has their own reach and pace, comes in a little early or late, and about
    // one in six goes their own way altogether)
    float g = fract(seed * 31.0) > 0.84 ? seed : group;
    float own = fract(seed * 17.0);
    // the further back, the less they dance: by the last rows most only sway a little, but not all alike, a group
    // here and there is as lively as the front (the maintainer, 2026-12-10: "the further to crowd is to the back the
    // less it should 'dance' ... but randomized so that it does not look too uniform")
    float back = smoothstep(${CrowdPlaces.FIRST.toFixed(1)}, ${CrowdPlaces.LAST.toFixed(1)}, length(position.xz));
    float calm = 1.0 - back * (0.45 + 0.5 * fract(g * 5.3 + own * 0.4)) * step(0.12, fract(g * 9.7));
    float lively = (0.5 + g) * (0.6 + 0.8 * own) * calm;
    float off = 1.5 * (seed - 0.5);
    // (the sway goes along the row, which is a circle round the stage: sideways for whoever looks at the stage)
    vec2 along = normalize(vec2(position.z, -position.x));
#ifdef SHADOW_THEATRE
    // (moving slightly, less than the theatre's own: a slow sway and a small rise, whatever the music does)
    p.xz += along * lively * ${SHADOW_THEATRE_SWAY.toFixed(3)}
      * sin(uTime * ${SHADOW_THEATRE_PACE.toFixed(2)} * (0.7 + 0.5 * g) * (0.94 + 0.12 * own) + g * 40.0 + off);
    p.y += ${SHADOW_THEATRE_RISE.toFixed(3)} * sin(uTime * ${SHADOW_THEATRE_PACE.toFixed(2)} * (0.9 + 0.4 * g) + g * 71.0 + off);
#else
    p.xz += along * lively * (0.03 + 0.11 * uEnergy) * sin(uTime * (0.7 + 0.5 * g) * (0.94 + 0.12 * own) + g * 40.0 + off);
    p.y += 0.03 * sin(uTime * (0.9 + 0.4 * g) + g * 71.0 + off);
    float beat = uBeat * (fract(g * 7.0) > 0.7 ? 0.5 : 1.0) + fract(g * 13.0) + 0.20 * (seed - 0.5);
    // (a hand that rises and sinks softly with the beat, by a hand's width, 12 cm at the very most: they hold a
    // light up, they do not jump; the maintainer, 2026-11-17: "too jumpy... as if they would jump 2m high")
    p.y += lively * uEnergy * (0.025 + 0.03 * uLow) * (0.5 - 0.5 * cos(6.28318 * beat));
#endif
    // a small flame, analog: its brightness wanders slowly on its own, shivers faintly on top of that, and now and
    // then it nearly goes out; some are brighter than others to begin with
    float wander = 0.5 + 0.5 * sin(uTime * (0.31 + 0.4 * fract(seed * 43.0)) + seed * 37.0)
      * sin(uTime * (0.17 + 0.2 * seed) + seed * 11.0);
    float shiver = 0.10 * sin(uTime * (7.0 + 5.0 * seed) + seed * 90.0) + 0.05 * sin(uTime * 23.0 + seed * 13.0);
    float flicker = 0.62 + 0.30 * wander + shiver;
    float gust = smoothstep(0.92, 1.0, sin(uTime * (0.13 + 0.1 * seed) + seed * 55.0));
    vGlow = (0.75 + 0.5 * fract(seed * 29.0)) * flicker * (1.0 - 0.8 * gust);
    // the lights stand in loose bunches with darker ground between, not evenly spread like a starry sky: whole
    // patches of the crowd some metres wide hold theirs up, or let them sink. Cost: a few sines for a light
    vec2 patch_ = vec2(length(position.xz) * 0.22, atan(position.x, position.z) * length(position.xz) * 0.13);
    float bunch = sin(patch_.x * 1.3 + 2.0 * sin(patch_.y * 0.7)) * sin(patch_.y + 1.7 * sin(patch_.x * 0.6)) + 0.5 * sin(group * 40.0);
    vGlow *= mix(0.16, 1.25, smoothstep(-0.55, 0.65, bunch));
    // its colour: from amber to a warm white, and a few a cool white
    vTint = fract(seed * 97.0) > 0.97
      ? vec3(0.86, 0.92, 1.0)
      : mix(vec3(1.0, 0.58, 0.22), vec3(1.0, 0.84, 0.58), fract(seed * 71.0));
    vec4 mv = modelViewMatrix * vec4(p, 1.0);
    gl_Position = projectionMatrix * mv;
#ifdef SHADOW_THEATRE
    // (cold: from a deep blue to a pale one, about one in twelve nearly white; steadier, the slow wander only, and
    // dimmer than the theatre's; as large in the far picture as a light is on the screen)
    // (and fainter the deeper they stand in the shadow theatre's mist)
    vGlow = (0.75 + 0.5 * fract(seed * 29.0)) * (0.62 + 0.30 * wander) * 0.7 * (1.0 - coldMisty(length(position.xz)));
    vTint = fract(seed * 97.0) > 0.92
      ? vec3(0.85, 0.93, 1.0)
      : mix(vec3(0.16, 0.38, 1.0), vec3(0.50, 0.78, 1.0), fract(seed * 71.0));
    gl_PointSize = max(1.5, ${HAND.toFixed(2)} * uLandSize.y * (0.7 + 0.6 * fract(seed * 53.0)) / -mv.z);
#else
    // its size: from seven tenths to thirteen tenths of a hand's width
    gl_PointSize = max(1.5, uSize * (0.7 + 0.6 * fract(seed * 53.0)) / -mv.z);
#endif
#ifdef EYES
    // about one in five of the nearest rows' lights is no light but a pair of eyes: a little lower, where a head is,
    // steady as no flame is, duller than the band's, larger than life or nobody sees them; each blinks in its own time
    float row = length(position.xz);
    vEyes = vec2(step(fract(seed * 61.0), 0.20) * (1.0 - step(${EYES_TO.toFixed(1)}, row)), 1.0);
    if (vEyes.x > 0.5) {
      p = position;
      p.y -= 0.35;
      mv = modelViewMatrix * vec4(p, 1.0);
      gl_Position = projectionMatrix * mv;
      gl_PointSize = uSize * 2.4 / -mv.z;
      // (the lids close and open again within a third of a second, every five to nine seconds)
      float blink = fract(uTime / (5.0 + 4.0 * fract(seed * 23.0)) + seed * 7.0) * (5.0 + 4.0 * fract(seed * 23.0));
      vEyes.y = smoothstep(0.05, 0.17, abs(blink - 0.17));
      vGlow = 0.55 + 0.25 * fract(seed * 29.0);
      vTint = mix(vec3(1.0, 0.62, 0.26), vec3(1.0, 0.80, 0.52), fract(seed * 71.0));
    }
#endif
  }"""

        val FRAGMENT = """
  uniform float uLevel;
  varying float vGlow;
  varying vec3 vTint;
#ifdef EYES
  varying vec2 vEyes;
#endif
  void main() {
    float d = length(gl_PointCoord - 0.5) * 2.0;
    float a = (1.0 - smoothstep(0.0, 1.0, d)) * vGlow;
#ifdef EYES
    if (vEyes.x > 0.5) {
      // two narrow almonds, their outer corners a little higher
      vec2 q = (gl_PointCoord - 0.5) * 2.0;
      vec2 e = vec2(abs(q.x) - 0.46, q.y + 0.18 * (abs(q.x) - 0.46));
      float almond = length(vec2(e.x / 0.30, e.y / max(0.15 * vEyes.y, 0.02)));
      a = (1.0 - smoothstep(0.55, 1.0, almond)) * vGlow * vEyes.y;
    }
#endif
#ifdef SHADOW_THEATRE
    // (in the far picture a light's cover is its light)
    gl_FragColor = vec4(vTint * a * 1.6 * uLevel, min(a * 1.6 * uLevel, 1.0));
#else
    gl_FragColor = vec4(vTint * a * 1.6 * uLevel, 1.0);
#endif
    #include <tonemapping_fragment>
    #include <colorspace_fragment>
  }"""
    }
}
