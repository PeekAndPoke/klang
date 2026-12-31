/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.stage

import io.peekandpoke.kraft.addons.threejs.js.Mesh

/**
 * Space round the theatre, under the dome ([VistaLook.Spaceship]): nothing stands there, all of it lies at the sky's
 * distance or is the dome's simple shape, so its pass draws it whole ([VISTA_SPACESHIP_GLSL], its cost there).
 */
internal class Spaceship : FarLand {

    override val look = VistaLook.Spaceship

    override val pass = VISTA_SPACESHIP_GLSL

    override val things = emptyList<Mesh>()
}
