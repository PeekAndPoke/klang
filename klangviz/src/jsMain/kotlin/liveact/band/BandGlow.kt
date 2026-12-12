/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band

import io.peekandpoke.klang.viz.liveact.band.instruments.partGlowLevel
import io.peekandpoke.klang.workshop.threejs.SkinnedMesh
import io.peekandpoke.klang.workshop.threejs.Uniform
import io.peekandpoke.klang.workshop.threejs.asMeshStandardMaterial
import io.peekandpoke.klang.workshop.threejs.emissiveIntensity
import io.peekandpoke.klang.workshop.threejs.isMesh
import io.peekandpoke.klang.workshop.threejs.materials
import io.peekandpoke.kraft.addons.threejs.js.MeshStandardMaterial
import io.peekandpoke.kraft.addons.threejs.js.Object3D

/**
 * The band's own light (the eyes, the lines on the figures, the kit's flashes, the trumpet's bell: every glowing
 * material of [objects], the band's things in the scene) dimmed with the stage's light as it comes up, so the band
 * rises out of the dark with the rest (the maintainer, 2026-12-11: "Only the eyes of Wucht must be full color all the
 * time and the rest needs to slowly fade in"). The materials in [kept] keep their own light whatever the level.
 *
 * The band sets its glows in many places, some every frame, some once; this pass comes after them ([dim], once a
 * frame) and scales what each material holds, by [GlowDim]'s rule, so a glow set once is never dimmed twice.
 *
 * The light the strings and the marimba's bars carry part by part takes the level too ([partGlowLevel]).
 *
 * What it does not reach: the hands' bodies, made at the first frame, after it is built; the lacquer's gold, which
 * has a level of its own; and an instrument that comes with a later song (by then the level is 1).
 */
class BandGlow(objects: List<Object3D>, kept: Set<MeshStandardMaterial>) {

    /** A glowing material, and its glow as this pass keeps it. */
    private class Glowing(val material: MeshStandardMaterial, val dim: GlowDim)

    private val glowing: List<Glowing>

    /** How bright the parts glow, of every material of the band that glows part by part. */
    private val partLevels: List<Uniform<Double>>

    init {
        val found = LinkedHashSet<MeshStandardMaterial>()
        val levels = LinkedHashSet<Uniform<Double>>()

        for (o in objects) {
            o.traverse { node ->
                if (node.isMesh) {
                    // every mesh's material, one or many (the list is read the same way for a plain mesh)
                    for (m in node.unsafeCast<SkinnedMesh>().materials) {
                        partGlowLevel(m)?.let { levels.add(it) }
                        m.asMeshStandardMaterial?.takeIf { it !in kept }?.let { found.add(it) }
                    }
                }
            }
        }

        partLevels = levels.toList()
        glowing = found.map { Glowing(material = it, dim = GlowDim(own = it.emissiveIntensity)) }
    }

    /** Gives every glowing material its own glow times [level] (0 dark to 1, the stage's light: the house). */
    fun dim(level: Double) {
        for (g in glowing) {
            g.material.emissiveIntensity = g.dim.pass(now = g.material.emissiveIntensity, level = level)
        }

        for (part in partLevels) {
            part.value = level
        }
    }
}
