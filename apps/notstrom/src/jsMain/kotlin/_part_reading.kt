/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.notstrom

import io.peekandpoke.klang.apps.common.Song
import io.peekandpoke.klang.apps.common.createScriptEngine
import io.peekandpoke.klang.apps.common.liveact.withWobbleOf
import io.peekandpoke.klang.audio_bridge.KlangPatternEvent
import io.peekandpoke.klang.sprudel.SprudelPattern
import io.peekandpoke.klang.viz.liveact.song.RecordedEvent
import io.peekandpoke.klang.viz.liveact.song.Strum
import kotlinx.coroutines.delay
import io.peekandpoke.klang.viz.liveact.song.Song as PartSong

/**
 * The plucks and strums of the part of [song] tagged with one of [tags], over its first [cycles] cycles, read without
 * sound (a page for working on the band): the song compiled, and asked one whole cycle at a time, as the playing app
 * asks it (`KlangPattern.queryEvents`: asked so, a cycle gives the events that sound), each event at its start in
 * that cycle. The tempo is the song's own ([Song.rpm]), held all through. [onCycle] hears how many cycles are read,
 * after each; the page breathes between two. It throws where the song does not compile.
 */
suspend fun readPart(song: Song, tags: List<String>, cycles: Int, onCycle: (Int) -> Unit): List<Strum> {
    val pattern = SprudelPattern.compile(createScriptEngine(), song.code) ?: error("${song.title} gives no pattern")
    val cps = song.rpm / 60.0
    val part = PartSong(rpm = song.rpm, grows = false)

    for (cycle in 0 until cycles) {
        val events = pattern.queryEvents(fromCycles = cycle.toDouble(), toCycles = cycle + 1.0, cps = cps)
            .filter { it.startCycles >= cycle && it.startCycles < cycle + 1.0 }
            .mapNotNull { it.recorded(cps = cps, tags = tags) }

        part.add(events)
        onCycle(cycle + 1)
        delay(1)
    }

    return part.strumsOf(tags)
}

/** The event as the band reads it ([RecordedEvent], as the playing app's reading has it), where it is of [tags]. */
private fun KlangPatternEvent.recorded(cps: Double, tags: List<String>): RecordedEvent? {
    val data = toVoiceData()
    val own = data.tags?.sorted().orEmpty()

    if (data.control == true || own.none { it in tags }) {
        return null
    }

    val seconds = durationCycles / cps

    return RecordedEvent(
        t = startCycles / cps,
        d = seconds,
        c = startCycles,
        tags = own,
        note = data.note,
        freq = data.freqHz?.takeIf { it.isFinite() },
        gain = data.gain?.takeIf { it.isFinite() },
        sound = data.sound,
        index = data.soundIndex,
        pan = data.pan?.takeIf { it.isFinite() },
        // NaN-guard: a gate of no number is none (the band takes the slot)
        g = gateSeconds(seconds).takeIf { it.isFinite() },
    ).withWobbleOf(data)
}
