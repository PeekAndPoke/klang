/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.klang.viz.liveact.Three
import io.peekandpoke.klang.viz.liveact.theatre.Crowd
import io.peekandpoke.klang.viz.liveact.theatre.CrowdPlaces
import io.peekandpoke.klang.viz.liveact.theatre.StoneTheatre
import io.peekandpoke.klang.viz.liveact.vec
import io.peekandpoke.klang.workshop.threejs.ShaderMaterial
import io.peekandpoke.klang.workshop.threejs.Uniforms
import io.peekandpoke.klang.workshop.threejs.createPoints
import io.peekandpoke.klang.workshop.threejs.frustumCulled
import io.peekandpoke.klang.workshop.threejs.uniform
import io.peekandpoke.kraft.addons.threejs.js.Mesh

/**
 * The shadow theatre ([VistaLook.Twin], KLANG-00565; the maintainer, 2026-12-19: "a mirror of the theater behind the
 * fence, but with cold colors", then: "only the theater to complete the circle"): the theatre's other half. The
 * theatre is half a ring round the stage's middle, on the side the band looks to; this is the same half ring mirrored
 * along the line through the stage's middle, so it stands behind the fence and the two close the circle. Its stone
 * is bare and paved, the ways, the walls with their doorways and tunnels, all in cold colours, a cold flame where each
 * of the theatre's fires has its mirror place; and a crowd of cold lights stands in it, all but still (the maintainer,
 * 2026-12-19: "Crowds of cold light, but they barely move"), the theatre's own crowd in its mirrored places
 * ([Crowd.lightPoints], its shaders with `TWIN`).
 *
 * It is the theatre's own stone ([StoneTheatre.stones], its shaders made with `TWIN`), so a change to the theatre is
 * a change to both halves. Its lowest rows beside the stage lie before the fence's line; seen through the fence's
 * back surface they stand behind it as the rest does (cut off there, the stands were a hollow shell).
 *
 * Cost: five draws of the theatre's stone shaders on the pixels of the far picture the stands cover, one of a few
 * points (the flames) and one of the crowd's points (as many as the theatre's own); no picture, no light. Left out
 * for now: the column stumps on the rim, the baskets' iron.
 */
internal class Twin(uniforms: Uniforms) : FarLand {

    override val look = VistaLook.Twin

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

        // its crowd: the theatre's people in their mirrored places, their lights cold and all but still
        val crowd = Three.addon.createPoints(
            Crowd.lightPoints(CrowdPlaces.seated),
            twin(farMaterial(uniforms = uniforms, look = look, vertex = Crowd.VERTEX, fragment = Crowd.FRAGMENT, draw = FarDraw.ADD)),
        )

        crowd.frustumCulled = false
        things = stones + flames.unsafeCast<Mesh>() + crowd.unsafeCast<Mesh>()
        // mirrored along the line through the stage's middle, across the band's view
        things.forEach { it.scale.z = -1.0 }
    }

    /** [material] with the theatre's shaders in their shadow theatre's form (`TWIN`). */
    private fun twin(material: ShaderMaterial): ShaderMaterial = material.also { it.asDynamic().defines.TWIN = 1 }

    private companion object {
        /** The colour of the shadow theatre's light on its stone: a cold blue. */
        val COLD_LIGHT = Triple(0.25, 0.55, 1.0)
    }
}
