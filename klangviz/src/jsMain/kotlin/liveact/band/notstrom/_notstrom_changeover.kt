/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.band.notstrom

import io.peekandpoke.klang.viz.liveact.band.instruments.drums.KitMaterials
import io.peekandpoke.klang.viz.liveact.band.instruments.marimba.MarimbaMaterials
import io.peekandpoke.klang.viz.liveact.band.instruments.strings.StringMaterials
import io.peekandpoke.kraft.addons.threejs.js.Object3D

/**
 * Frees what an instrument that left the scene holds of its own: its shapes, and its materials but the ones every
 * instrument of its kind shares (`KitMaterials`, `StringMaterials`, `MarimbaMaterials`: those live as long as the
 * page). A material's pictures are not freed here: the instruments' own materials have none of their own.
 */
internal fun Object3D.disposeOwn() {
    val shared: Set<Any> = setOf(
        StringMaterials.lacquer, StringMaterials.metal, StringMaterials.gold,
        MarimbaMaterials.wood, MarimbaMaterials.brass, MarimbaMaterials.felt,
        KitMaterials.shell, KitMaterials.brass, KitMaterials.steel, KitMaterials.fitting,
    )

    traverse { node ->
        val o: dynamic = node

        o.geometry?.dispose()

        val materials: Array<dynamic> = when {
            o.material == null -> emptyArray()
            js("Array.isArray")(o.material).unsafeCast<Boolean>() -> o.material.unsafeCast<Array<dynamic>>()
            else -> arrayOf(o.material)
        }

        for (material in materials) {
            if (shared.none { it === material }) {
                material.dispose()
            }
        }

        // a mesh drawn many times over holds each one's place on the card (the marimba's bars and tubes)
        if (o.isInstancedMesh == true) {
            o.dispose()
        }
    }
}
