/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact

import io.peekandpoke.klang.viz.liveact.band.BandTrials
import io.peekandpoke.klang.viz.liveact.camera.CameraTrials
import io.peekandpoke.klang.viz.liveact.lights.LightTrials
import io.peekandpoke.klang.viz.liveact.lights.WorldLight
import io.peekandpoke.klang.viz.liveact.lights.WorldLook
import io.peekandpoke.klang.viz.liveact.stage.LookFlip
import io.peekandpoke.klang.viz.liveact.stage.VistaLook

/**
 * The tools for trials an address asks for (KLANG-00547): what is left out or held to look at something, for stills
 * and for trying things out. A show without them is the show as it is meant. Read once from the address, where the
 * live act is given it ([of]); each part is handed what it needs: the camera's to the view ([camera]), the lamps'
 * to the light plan ([lights]), the band's to the band and the eyes ([band]), the rest to the live act and the
 * stage.
 *
 * What a concert would choose is not here: the look ([LookFlip]), the opening ([WorldLook.opening]), the seed
 * ([Show.seed]); nor the picture's qualities, which an app chooses by its machine test. The frozen time is a tool
 * for trials too, but the show holds it ([Show.frozen]): the page reads it.
 *
 * [noHud]: no line at the top (`?nohud`). [noSky]: no night sky (`?nosky`). [sharp]: the screen's own pixels
 * whatever the frames do (`?sharp`). [soft]: the fewest pixels from the start (`?soft`; [sharp] wins in the live
 * act). [drift]: the drift's round in seconds (`?drift=30`, [WorldLook.period]). [bench]: the lands the measuring run
 * goes through (`?bench`, [Bench]); null: no run.
 */
data class Trials(
    val camera: CameraTrials = CameraTrials(),
    val lights: LightTrials = LightTrials(),
    val band: BandTrials = BandTrials(),
    val noHud: Boolean = false,
    val noSky: Boolean = false,

    /** `?crowd=eyes`: pairs of eyes among the nearest rows' lights (`Crowd`). */
    val crowdEyes: Boolean = false,
    val sharp: Boolean = false,
    val soft: Boolean = false,
    val drift: Double = WorldLight.DRIFT_PERIOD,
    val bench: List<VistaLook>? = null,
) {
    companion object {
        /** The tools for trials the address's [switches] ask for; each as its entry in [Switch] says. */
        fun of(switches: Switches): Trials = Trials(
            camera = CameraTrials.of(switches),
            lights = LightTrials.of(switches),
            band = BandTrials.of(switches),
            noHud = switches.has(Switch.NoHud),
            noSky = switches.has(Switch.NoSky),
            crowdEyes = switches[Switch.Crowd] == "eyes",
            sharp = switches.has(Switch.Sharp),
            soft = switches.has(Switch.Soft),
            drift = WorldLook.period(switches),
            bench = if (switches.has(Switch.Bench)) Bench.lands(switches[Switch.Bench]) else null,
        )
    }
}
