/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.theatre.Crowd
import io.peekandpoke.klang.viz.liveact.theatre.CrowdPlaces
import io.peekandpoke.klang.viz.liveact.theatre.StoneTheatre
import io.peekandpoke.klang.viz.liveact.toFixed
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.ShaderMaterial
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createCylinderGeometry
import io.peekandpoke.klang.workshop.threejs.createPoints
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.kraft.addons.threejs.js.Mesh
import kotlin.math.PI

/**
 * The shadow theatre ([VistaLook.ShadowTheatre], KLANG-00565; the maintainer, 2026-12-19: "a mirror of the theater behind the
 * fence, but with cold colors", then: "only the theater to complete the circle"): the theatre's other half. The
 * theatre is half a ring round the stage's middle, on the side the band looks to; this is the same half ring mirrored
 * along the line through the stage's middle, so it stands behind the fence and the two close the circle. Its stone
 * is bare and paved, the ways, the walls with their doorways and tunnels, all in cold colours, a cold flame where each
 * of the theatre's fires has its mirror place; and a crowd of cold lights stands in it, moving slightly, less
 * than the theatre's own (below), the theatre's own crowd in its mirrored places
 * ([Crowd.lightPoints], its shaders with `SHADOW_THEATRE`).
 *
 * It is the theatre's own stone ([StoneTheatre.stones], its shaders made with `SHADOW_THEATRE`), so a change to the theatre is
 * a change to both halves. Its lowest rows beside the stage lie before the fence's line; seen through the fence's
 * back surface they stand behind it as the rest does (cut off there, the stands were a hollow shell).
 *
 * Cost: five draws of the theatre's stone shaders on the pixels of the far picture the stands cover, one of a few
 * points (the flames) and one of the crowd's points (about as many as the theatre's own); no picture, no light. Left out
 * for now: the column stumps on the rim, the baskets' iron.
 *
 * Round it (the maintainer, 2026-12-20, of dark shapes round it and a mist that swallows the rim: "Can we combine 1.
 * and 3."): the horizon that stands round the audience, once more behind the twin's rim, dark and flat
 * ([Around.shadow] hands its pictures over; nothing is painted twice), and a cold mist that thickens with the distance
 * from the stage (`SHADOW_THEATRE_MIST_GLSL`): the upper rows, the rim, the lights and those shapes go into it, the ground and
 * the low air too (`vShadowTheatreLand`). Cost: one more card, two picture reads a pixel.
 *
 * Near by, between the fence and its first row, a low wall of old blocks with two bowls of cold fire ([Balustrade]), and
 * behind the horizon's shapes two hills and a cold moon (`vShadowTheatreHill` and `vSky`; 2026-12-29, `ref/style.md`).
 *
 * Tried and taken out again (2026-12-20): the crowd as an oscilloscope, first a ring of brightness with each hit of
 * the bass drum, then each light moved by the sound's own wave; the maintainer: "it is not good. just make the
 * audience move slightly, less than on the 'real' side" ([Crowd.SHADOW_THEATRE_SWAY]).
 */
internal class ShadowTheatre(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.ShadowTheatre

    override val things: List<Mesh>

    init {
        // what the theatre's shaders read, under their own names: the land's time and sky, a cold light that breathes
        // instead of flickering (as the crystals' does); as bright as made, since whoever reads the far picture lays
        // the land's level on it (the wall, the band round the eye), and here it would count twice
        val shared = uniforms.asDynamic()

        shared["uTime"] = shared["uVistaTime"]
        shared["uLevel"] = uniform(1.0)
        shared["uHorizon"] = shared["uSkyLow"]
        shared["uZenith"] = shared["uSkyHigh"]
        shared["uFireHue"] = uniform(vec(COLD_LIGHT.first, COLD_LIGHT.second, COLD_LIGHT.third))
        shared["uCrystal"] = uniform(1.0)

        val stones = StoneTheatre.stones(ends = false) { fragment ->
            twin(farMaterial(uniforms = uniforms, look = look, vertex = StoneTheatre.AT_VERTEX, fragment = fragment, draw = FarDraw.SOLID))
        }
        val flames = Three.addon.createPoints(
            StoneTheatre.flamePoints(),
            twin(
                farMaterial(
                    uniforms = uniforms,
                    look = look,
                    vertex = StoneTheatre.FLAME_VERTEX,
                    fragment = StoneTheatre.FLAME_FRAGMENT,
                    draw = FarDraw.ADD,
                ),
            ),
        )

        flames.frustumCulled = false

        // the low wall right behind the fence, its two bowls and their fires
        val wall = Three.addon.createMesh(
            Balustrade.stones(),
            twin(
                farMaterial(
                    uniforms = uniforms,
                    look = look,
                    vertex = Balustrade.VERTEX,
                    fragment = Balustrade.FRAGMENT,
                    draw = FarDraw.SOLID,
                ),
            ),
        )
        val bowls = Three.addon.createPoints(
            Balustrade.fires(),
            twin(
                farMaterial(
                    uniforms = uniforms,
                    look = look,
                    vertex = StoneTheatre.FLAME_VERTEX,
                    fragment = StoneTheatre.FLAME_FRAGMENT,
                    draw = FarDraw.ADD,
                ),
            ).also { it.asDynamic().defines.TALL = Balustrade.FIRE_HIGH.toFixed(2) },
        )

        wall.frustumCulled = false
        bowls.frustumCulled = false

        // its crowd: the theatre's people in their mirrored places, their lights cold and moving slightly
        val crowd = Three.addon.createPoints(
            Crowd.lightPoints(CrowdPlaces.seated.filter { Balustrade.free(x = it.x, z = it.z) }),
            twin(farMaterial(uniforms = uniforms, look = look, vertex = Crowd.VERTEX, fragment = Crowd.FRAGMENT, draw = FarDraw.ADD)),
        )

        crowd.frustumCulled = false

        // the horizon round the audience once more, behind the twin's rim: nothing until [Around] hands it over
        shared[AROUND_NEAR] = uniform<Any?>(null)
        shared[AROUND_DEEP] = uniform<Any?>(null)
        shared[AROUND_PICK] = uniform(vec(0.0, 0.0, 0.0))
        shared[AROUND_SHOWN] = uniform(0.0)

        val horizon = Three.addon.createMesh(
            Three.addon.createCylinderGeometry(
                radiusTop = Around.FAR_RADIUS,
                radiusBottom = Around.FAR_RADIUS,
                height = Around.FAR_SPAN,
                radialSegments = 160,
                heightSegments = 1,
                openEnded = true,
                // only the part of the circle the horizon round the audience leaves open, so the two never overlap
                thetaStart = -HORIZON_HALF,
                thetaLength = 2 * HORIZON_HALF,
            ),
            twin(farMaterial(uniforms = uniforms, look = look, vertex = HORIZON_VERTEX, fragment = HORIZON_FRAGMENT, draw = FarDraw.OVER)),
        )

        horizon.position.y = Around.FAR_FLOOR + Around.FAR_SPAN / 2
        horizon.frustumCulled = false
        // the lights are laid over the shapes behind them, never the shapes over the lights (things of one order are
        // sorted by their middles, which says nothing here)
        horizon.renderOrder = HORIZON_ORDER
        flames.renderOrder = LIGHTS_ORDER
        crowd.renderOrder = LIGHTS_ORDER
        bowls.renderOrder = LIGHTS_ORDER
        things = stones + wall + horizon + flames.unsafeCast<Mesh>() + bowls.unsafeCast<Mesh>() + crowd.unsafeCast<Mesh>()
        // mirrored along the line through the stage's middle, across the band's view
        things.forEach { it.scale.z = -1.0 }
    }

    /** [material] with the theatre's shaders in their shadow theatre's form (`SHADOW_THEATRE`). */
    private fun twin(material: ShaderMaterial): ShaderMaterial = material.also { it.asDynamic().defines.SHADOW_THEATRE = 1 }

    companion object {
        /** The colour of the shadow theatre's light on its stone: a cold blue. */
        private val COLD_LIGHT = Triple(0.25, 0.55, 1.0)

        /**
         * The names under which [Around] hands its horizon over ([Around.shadow]): its near and its deep picture,
         * which surrounding is shown (a channel of the pictures) and how far.
         */
        const val AROUND_NEAR = "uAroundNear"
        const val AROUND_DEEP = "uAroundDeep"
        const val AROUND_PICK = "uAroundPick"
        const val AROUND_SHOWN = "uAroundShown"

        /** The order of the far scene's see-through things here: the horizon's shapes, then the lights over them. */
        const val HORIZON_ORDER = 1
        const val LIGHTS_ORDER = 2

        /**
         * Half the angle the horizon's shadow spans, round the line behind the stage: what [Around]'s own horizon
         * (to [Around.FAR_WRAP] either side of the audience's middle) leaves open of the circle.
         */
        const val HORIZON_HALF = PI - Around.FAR_WRAP

        private val HORIZON_VERTEX = """
varying vec2 vUv;
varying vec3 vWorld;
void main() {
  vUv = uv;
  vWorld = (modelMatrix * vec4(position, 1.0)).xyz;
  gl_Position = projectionMatrix * viewMatrix * vec4(vWorld, 1.0);
}"""

        /**
         * The horizon's shadow: the shapes that stand round the audience (the trees, the ruins or the stones, as
         * [Around] has them painted), mirrored behind the twin's rim, with no light on them: dark, flat, deep in the
         * mist, the row behind paler still; what is not there is not drawn.
         */
        private val HORIZON_FRAGMENT = """
${Fence.SUN_GLOW}
$VISTA_GLSL
uniform sampler2D $AROUND_NEAR, $AROUND_DEEP;
uniform vec3 $AROUND_PICK;
uniform float $AROUND_SHOWN;
varying vec2 vUv;
varying vec3 vWorld;
${Around.WIND_GLSL}
void main() {
  if ($AROUND_SHOWN <= 0.0) {
    discard;
  }
  // the card is a shorter stretch of the ring than the pictures are painted for: the middle of them, at their own
  // scale, so a shape is as wide here as round the audience
  vec2 uv = vec2(0.5 + (vUv.x - 0.5) * ${(HORIZON_HALF / Around.FAR_WRAP).toFixed(5)}, vUv.y);
  // (the trees wave as the forest's own do, [Around.WIND_GLSL])
  float along = uv.x * ${(2 * Around.FAR_WRAP * Around.FAR_RADIUS).toFixed(1)};
  float wide = $AROUND_PICK.r / ${(2 * Around.FAR_WRAP * Around.FAR_RADIUS).toFixed(1)};
  float near_ = dot(texture2D($AROUND_NEAR, uv + vec2(wide * windSway(along, uv.y, uVistaTime, 0.0), 0.0)).rgb, $AROUND_PICK);
  float deep = dot(texture2D($AROUND_DEEP, uv + vec2(wide * windSway(along, uv.y, uVistaTime, 31.7), 0.0)).rgb, $AROUND_PICK)
    * (1.0 - near_);
  float k = clamp((near_ + deep) * $AROUND_SHOWN, 0.0, 1.0);
  if (k < 0.003) {
    discard;
  }
  float misty = coldMisty(length(vWorld.xz));
  // (its foot in the mist, its top dark before the sky: the nearest of what stands out there is the darkest)
  float up = smoothstep(${Around.FAR_BASE.toFixed(1)}, ${(Around.FAR_BASE + Around.FAR_HIGH).toFixed(1)}, vWorld.y);
  float pale = mix(0.26, 0.55, deep / max(near_ + deep, 1e-4)) + 0.45 * (1.0 - up) * (1.0 - up);
  vec3 c = mix(coldMist() * 0.06, coldMist(), min(pale * misty / ${StoneTheatre.SHADOW_THEATRE_MISTY.toFixed(2)}, 1.0));
  gl_FragColor = vec4(c * k, k);
}"""
    }
}
