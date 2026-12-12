/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

/**
 * Where the fog's sheets ([GroundFog]) stand, and how large they and their maps are: [wide] by [tall] metres (for
 * level sheets, [tall] is their depth), worked out at [mapWide] by [mapTall] points each.
 */
enum class FogBed(val wide: Double, val tall: Double, val mapWide: Int, val mapTall: Int) {
    /** Level sheets on the floor, from ankle to knee height: the fog of the machines. A point every 7 cm. */
    Floor(wide = 26.0, tall = 22.0, mapWide = 384, mapTall = 324),

    /**
     * Upright sheets, bent along the curved fence, from a little behind the band to the dark surface behind the mesh
     * ([Fence], `?stage=mesh`): a haze from the floor to twice the band's height, wide across the opening onto the land
     * (24 by 7.5 m until 2026-12-12, when it read as a smudge before the large land: the maintainer, "too small ... wider
     * and higher", "the layer further apart"). Soft, so a point every 12.5 cm will do.
     */
    BehindMesh(wide = 40.0, tall = 14.0, mapWide = 320, mapTall = 112),
}
