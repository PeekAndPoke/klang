/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.sprudel

import io.peekandpoke.klang.audio_bridge.KatalystValue
import io.peekandpoke.klang.audio_bridge.KlangPatternEvent
import io.peekandpoke.klang.audio_bridge.SoundValue
import io.peekandpoke.klang.audio_bridge.VoiceData
import io.peekandpoke.klang.common.SourceLocation
import io.peekandpoke.klang.common.SourceLocationChain
import io.peekandpoke.klang.common.math.CycleTimeSpan
import io.peekandpoke.klang.sprudel.timing.withPartCut
import io.peekandpoke.klang.sprudel.timing.withSpansDecided
import io.peekandpoke.klang.sprudel.timing.withSpansOnGrid

/**
 * Voice Data used to create a Voice.
 */
data class SprudelPatternEvent(
    /** Visible portion after clipping */
    val part: CycleTimeSpan,
    /** Original complete even */
    val whole: CycleTimeSpan,
    /** The voice data */
    val data: SprudelVoiceData,
    /**
     * Source location chain for live code highlighting
     *
     * Tracks the transformation path from call site -> string literal -> atom.
     * Not included in serialization as it's only used for live-coding features.
     */
    override val sourceLocations: SourceLocationChain? = null,
    /**
     * Whether this piece holds the note's start: playback strikes it (KLANG-00508). It is stored, not recomputed:
     * - decided from the piece's own part and whole where a piece is made (this default: atoms, sequences, signals),
     *   where a new whole is made (struct, segment, a euclid hit, pickRestart, pickReset, pickOut) and at a reflection
     *   (rev, revv) ([withSpansDecided]);
     * - at the snap of a stretch that moves a note's begin, given to the piece that holds the new begin if it was a start
     *   or begins at or before its query's begin ([withSpansOnGrid]);
     * - kept by a cut only if the cut keeps the part's begin ([withPartCut]: a bind, a shift's clip, a control,
     *   degrade, shuffle, tweaks, voicing). A cut never makes a start;
     * - carried by `copy` where a map moves part and whole together and cuts nothing (stretchBy, a compression without
     *   snap, a data copy in a join);
     * - cleared where a scaling map hands back a piece that begins before its query (`keptByQuery`), and decided within
     *   its query by a squeeze (`_squeezeJoin`: press, pressBy), keyed by whole and voice data and the first outer
     *   piece that hands the note back.
     * So a rounding that moves part and whole apart by a tick never decides it again further up.
     */
    val isOnset: Boolean = whole.isValid && whole.begin.ticks == part.begin.ticks,
) : KlangPatternEvent {

    override val startCycles: Double get() = whole.begin.toCycles()
    override val durationCycles: Double get() = whole.duration.toCycles()
    override val sound: SoundValue? get() = data.sound
    override val master: KatalystValue? get() = data.master
    override val katalyst: KatalystValue? get() = data.katalyst
    override fun toVoiceData(): VoiceData = data.toVoiceData()

    /**
     * The gate is the event's duration times its `legato` (`clip`), folded in here on the frontend: `legato` does not
     * travel on the wire (KLANG-00290 (engine follow ups) item 24, D6). Unset, the gate is the whole duration; a
     * non-finite `legato` reads as unset (the NaN-guard rule of every slot, `/dsl-design` section 4). Raw-Motor: a
     * negative `legato` gives a gate before the onset, which the envelope law releases from level 0.
     */
    override fun gateSeconds(durationSec: Double): Double {
        val legato = data.legato?.takeIf { it.isFinite() } ?: return durationSec // NaN-guard: non-finite reads as unset

        return durationSec * legato
    }

    fun prependLocation(location: SourceLocation?) = when (location) {
        null -> this
        else -> copy(sourceLocations = sourceLocations?.prepend(location) ?: location.asChain())
    }

    fun prependLocations(locations: SourceLocationChain?) = when (locations) {
        null -> this
        else -> copy(sourceLocations = sourceLocations?.prepend(locations.locations) ?: locations)
    }

    fun appendLocation(location: SourceLocation?) = when (location) {
        null -> this
        else -> copy(sourceLocations = sourceLocations?.append(location) ?: location.asChain())
    }

    fun appendLocations(locations: SourceLocationChain?) = when (locations) {
        null -> this
        else -> copy(sourceLocations = sourceLocations?.append(locations.locations) ?: locations)
    }
}
