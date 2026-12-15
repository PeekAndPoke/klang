/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package io.peekandpoke.klang.viz.liveact.song

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.peekandpoke.klang.viz.liveact.Show
import io.peekandpoke.klang.viz.liveact.sound.RecordedMusic

private fun event(t: Double, tag: String, sound: String? = null, note: String? = null, freq: Double? = null, gain: Double? = null, d: Double = 0.1) =
    RecordedEvent(t = t, d = d, tags = listOf(tag), note = note, freq = freq, gain = gain, sound = sound)

private fun song(vararg events: RecordedEvent) = Song(Recording(rpm = 30.0, events = events.toList()))

/** Which tags the drummer plays, as the songs here name them. */
private val KIT = DrumTags(
    kick = "kick",
    snare = "snare",
    cymbals = listOf("hats", "countin"),
    toms = mapOf("tom1" to Drum.Tom, "tom2" to Drum.Floor),
)

class SongSpec : StringSpec({

    "a recording is read from its JSON, fields it does not know left aside" {
        // (an "env", as the recordings of 2026-11-27 may carry it, is one of them: the band reads no envelope)
        val recording = Recording.parse(
            """{"rpm": 36.5, "more": 1, "events": [{"t": 1.5, "d": 0.25, "tags": ["kick"], "new": true, "g": 0.2,""" +
                """ "env": {"attack": 0.01, "decay": 1.0, "sustain": 0.66, "release": 2.75}}]}""",
        )

        recording.rpm shouldBe 36.5
        recording.events.single().tags shouldBe listOf("kick")
        recording.events.single().g shouldBe 0.2
        Song(recording).bpm shouldBe 146.0
    }

    "an event's midi number comes from its frequency, else from its note's name" {
        Song.midiOf(event(t = 0.0, tag = "x", freq = 440.0)) shouldBe 69
        Song.midiOf(event(t = 0.0, tag = "x", freq = 146.83, note = "C1")) shouldBe 50
        Song.midiOf(event(t = 0.0, tag = "x", note = "c4")) shouldBe 60
        Song.midiOf(event(t = 0.0, tag = "x", note = "F#5")) shouldBe 78
        Song.midiOf(event(t = 0.0, tag = "x", note = "eb4")) shouldBe 63
        Song.midiOf(event(t = 0.0, tag = "x", note = "c-1")) shouldBe 0
        Song.midiOf(event(t = 0.0, tag = "x", note = "h4")) shouldBe null
        Song.midiOf(event(t = 0.0, tag = "x")) shouldBe null
    }

    "how hard an event is played is its gain against the loudest of its tag, never under a quarter" {
        val s = song(event(0.0, "bass", gain = 0.2, note = "e1"), event(1.0, "bass", gain = 0.1, note = "e1"), event(2.0, "bass", gain = 0.01, note = "e1"))

        s.byTag.getValue("bass").map { it.v } shouldBe listOf(1.0, 0.5, 0.25)
    }

    "a part doubled left and right is one hit: a kick 30 ms or less after another is left out" {
        val s = song(event(1.0, "kick"), event(1.004, "kick"), event(1.031, "kick"), event(2.0, "kick"))

        // 1.031 follows 1.004 by 27 ms and is left out too: each is measured against the one before it
        s.drumHits(KIT).map { it.t } shouldBe listOf(1.0, 2.0)
    }

    "the kick is played with both feet: the right one leads, and in a run the two take turns" {
        val s = song(event(1.0, "kick"), event(1.2, "kick"), event(1.4, "kick"), event(2.0, "kick"), event(2.44, "kick"))

        s.drumHits(KIT).map { it.limb } shouldBe listOf(Limb.KickR, Limb.KickL, Limb.KickR, Limb.KickR, Limb.KickL)
    }

    "a fast run on the snare is played by both hands in turn, a slow one by the left" {
        val s = song(event(1.0, "snare"), event(1.1, "snare"), event(1.2, "snare"), event(2.0, "snare"), event(2.3, "snare"))

        s.drumHits(KIT).map { it.limb } shouldBe listOf(Limb.L, Limb.R, Limb.L, Limb.L, Limb.L)
    }

    "the toms: which tom by the score's tags, the right hand's, a fast run on them by both hands in turn" {
        // 1.0 and 2.0 alone, then a run down from the rack tom to the floor tom, 0.12 s apart
        val s = song(
            event(1.0, "tom1"), event(2.0, "tom2"),
            event(3.0, "tom1"), event(3.12, "tom1"), event(3.24, "tom2"), event(3.36, "tom2"),
        )
        val hits = s.drumHits(KIT)

        hits.map { it.drum } shouldBe listOf(Drum.Tom, Drum.Floor, Drum.Tom, Drum.Tom, Drum.Floor, Drum.Floor)
        hits.map { it.limb } shouldBe listOf(Limb.R, Limb.R, Limb.R, Limb.L, Limb.R, Limb.L)
    }

    "a tom finds a hand on the snare and is the other's; where both hands are busy it is left out" {
        // the snare's fast run takes both hands at 2.0 and 2.1: the tom at 2.05 has none. At 3.1 the left hand is on
        // the snare and the right one hit the tom at 3.0, a tenth of a second before: the tom at 3.1 has none either
        val s = song(
            event(1.0, "snare"), event(1.05, "tom1"),
            event(2.0, "snare"), event(2.1, "snare"), event(2.05, "tom2"),
            event(3.0, "tom1"), event(3.1, "snare"), event(3.1, "tom2"),
        )
        val toms = s.drumHits(KIT).filter { it.drum == Drum.Tom || it.drum == Drum.Floor }

        toms.map { it.t to it.limb } shouldBe listOf(1.05 to Limb.R, 3.0 to Limb.R)
    }

    "a cymbal finds a hand busy with a tom: the crash is the other hand's, a hat on it is left out" {
        val s = song(
            event(1.0, "tom1"), event(1.05, "hats", sound = "hh"),
            event(2.0, "tom1"), event(2.12, "tom2"), event(2.06, "hats", sound = "cr"),
        )
        val cymbals = s.drumHits(KIT).filter { it.drum == Drum.Hat || it.drum == Drum.Crash }

        // the hat at 1.05 is the right hand's, which hit the tom at 1.0; the crash at 2.06 finds both hands on the run
        cymbals shouldBe emptyList()
        s.drumHits(KIT).filter { it.drum == Drum.Floor }.map { it.limb } shouldBe listOf(Limb.L)
    }

    "the toms are part of the beat: the drummer is seen to play by them" {
        KIT.beat shouldBe listOf("kick", "snare", "tom1", "tom2")
    }

    "the hats: which cymbal by the sound's name, the right hand's, a crash the left hand's when it is free" {
        val s = song(
            event(1.0, "hats", sound = "hh"), event(2.0, "hats", sound = "oh"), event(3.0, "hats", sound = "cr"),
            event(4.0, "hats", sound = "rd"), event(5.0, "countin", sound = "oh"),
            // a snare just then: the left hand is not free, the crash is the right hand's
            event(6.0, "snare"), event(6.1, "hats", sound = "cr"),
        )
        val hits = s.drumHits(KIT).filter { it.drum != Drum.Snare }

        hits.map { it.drum } shouldBe listOf(Drum.Hat, Drum.Hat2, Drum.Crash, Drum.Ride, Drum.Hat2, Drum.Crash)
        hits.map { it.limb } shouldBe listOf(Limb.R, Limb.L, Limb.L, Limb.R, Limb.L, Limb.R)
    }

    "a cymbal a hand cannot reach in time is left out" {
        val s = song(event(1.0, "hats", sound = "hh"), event(1.1, "hats", sound = "rd"), event(1.2, "hats", sound = "rd"))

        // the ride at 1.1 comes 100 ms after the hat, on the same hand: left out; the one at 1.2 is played
        s.drumHits(KIT).map { it.t } shouldBe listOf(1.0, 1.2)
    }

    "a player's notes: those of its tag with a pitch, doubles of the same pitch merged" {
        val s = song(
            event(1.0, "lead", note = "c4", d = 0.5), event(1.01, "lead", note = "c4"), event(1.02, "lead", note = "e4"),
            event(2.0, "lead"), event(3.0, "other", note = "g4"),
        )

        s.notesOf("lead") shouldBe listOf(Note(t = 1.0, midi = 60, v = 1.0, d = 0.5), Note(t = 1.02, midi = 64, v = 1.0, d = 0.1))
        s.notesOf("none") shouldBe emptyList()
    }

    "a string player's strums: what sounds together is one, its lowest note leading, across its tags" {
        val s = song(
            event(1.0, "guitar2", note = "e3", gain = 0.5, d = 0.2), event(1.01, "guitar3", note = "c3", gain = 1.0, d = 0.4),
            event(1.02, "guitar2", note = "e3"), event(2.0, "guitar2", note = "g3", gain = 0.5),
        )
        val strums = s.strumsOf(listOf("guitar2", "guitar3"))

        strums.size shouldBe 2
        strums[0] shouldBe Strum(t = 1.0, d = 0.4, midi = 48, v = 1.0, all = listOf(52, 48))
        strums[1].all shouldBe listOf(55)
    }

    "a strum is held as long as the longest of its notes (2026-11-27)" {
        val s = song(
            event(1.0, "roots", note = "a2", d = 7.7).copy(g = 5.4),
            event(1.01, "roots", note = "a3", d = 7.7).copy(g = 6.0),
            event(9.0, "roots", note = "e3", d = 7.7),
            event(12.0, "roots", note = "c3", d = 7.7).copy(g = Double.NaN),
        )
        val strums = s.strumsOf(listOf("roots"))

        strums[0].g shouldBe 6.0
        // without a gate, the slot; a gate of no number is not taken
        strums[1].g shouldBe 7.7
        strums[2].g shouldBe 7.7
    }

    "a note's vibrato and tremolo are read from the recording and kept by its event and its strum (KLANG-00485)" {
        val recording = Recording.parse(
            """{"rpm": 30, "events": [{"t": 1.0, "d": 0.5, "tags": ["sing"], "note": "e3",""" +
                """ "vibrato": 0.04, "vibratoRate": 5.5, "tremolo": 0.2, "tremoloRate": 4.0}]}""",
        )
        val read = Song(recording).byTag.getValue("sing").single()

        read.wobble shouldBe Wobble(vibrato = 0.04, vibratoRate = 5.5, tremolo = 0.2, tremoloRate = 4.0)
        Song(recording).strumsOf(listOf("sing")).single().wobble shouldBe read.wobble
        // a note without either has none
        song(event(1.0, "sing", note = "e3")).strumsOf(listOf("sing")).single().wobble shouldBe Wobble.NONE
    }

    "a strum is held with the most vibrato and the most tremolo of its notes, each with its own rate" {
        val s = song(
            event(1.0, "roots", note = "a2").copy(vibrato = 0.1, vibratoRate = 5.0, tremolo = 0.3, tremoloRate = 4.0),
            event(1.01, "roots", note = "e3").copy(vibrato = 0.2, vibratoRate = 6.0, tremolo = 0.1, tremoloRate = 7.0),
            event(1.02, "roots", note = "a3"),
        )

        s.strumsOf(listOf("roots")).single().wobble shouldBe Wobble(vibrato = 0.2, vibratoRate = 6.0, tremolo = 0.3, tremoloRate = 4.0)
    }

    "a vibrato or a tremolo of no number, or under 0, is none" {
        val s = song(
            event(1.0, "a", note = "a2").copy(vibrato = Double.NaN, vibratoRate = 5.0),
            event(1.0, "b", note = "a2").copy(vibrato = -0.5, tremolo = Double.POSITIVE_INFINITY),
            event(1.0, "c", note = "a2").copy(vibrato = 0.1, vibratoRate = Double.NaN, tremolo = Double.NaN),
        )

        s.byTag.getValue("a").single().wobble shouldBe Wobble.NONE
        s.byTag.getValue("b").single().wobble shouldBe Wobble.NONE
        s.byTag.getValue("c").single().wobble shouldBe Wobble(vibrato = 0.1)
    }

    "when the events with some tags start, sorted across the tags" {
        val s = song(event(3.0, "a"), event(1.0, "b"), event(2.0, "a"), event(9.0, "c"))

        s.times(listOf("a", "b")) shouldBe listOf(1.0, 2.0, 3.0)
    }

    "a song that grows reads as the same song given whole, once all of it is added" {
        val events = listOf(
            event(0.0, "kick"), event(0.2, "kick"), event(0.5, "snare"), event(0.55, "hats", sound = "cr"),
            event(1.0, "kick"), event(1.1, "snare"), event(1.15, "hats", sound = "oh"), event(1.2, "hats", sound = "hh"),
            // (the loudest of a part comes first here: a strength is measured against the loudest known when it is added)
            event(1.5, "lead", note = "c4", gain = 1.0), event(2.5, "lead", note = "e4", gain = 0.5),
            event(1.5, "bass", note = "e1"), event(2.5, "bass", note = "g1"),
        )
        val whole = Song(Recording(rpm = 30.0, events = events))
        val grown = Song(rpm = 30.0)

        grown.add(events.filter { it.t < 1.0 })
        grown.add(events.filter { it.t >= 1.0 && it.t < 2.0 })
        grown.add(events.filter { it.t >= 2.0 })

        grown.drumHits(KIT) shouldBe whole.drumHits(KIT)
        grown.notesOf("lead") shouldBe whole.notesOf("lead")
        grown.strumsOf(listOf("bass")) shouldBe whole.strumsOf(listOf("bass"))
        grown.times(listOf("kick", "snare")) shouldBe whole.times(listOf("kick", "snare"))
        grown.bpm shouldBe whole.bpm
    }

    "a song that grows is read anew after each addition, and not when nothing was added" {
        val s = Song(rpm = 30.0)

        s.version shouldBe 0
        s.notesOf("lead") shouldBe emptyList()
        s.drumHits(KIT) shouldBe emptyList()
        s.strumsOf(listOf("lead")) shouldBe emptyList()

        s.add(listOf(event(1.0, "lead", note = "c4")))
        s.version shouldBe 1
        s.notesOf("lead").map { it.midi } shouldBe listOf(60)
        s.times(listOf("lead")) shouldBe listOf(1.0)

        s.add(emptyList())
        s.version shouldBe 1

        s.add(listOf(event(2.0, "lead", note = "e4"), event(2.0, "kick")))
        s.version shouldBe 2
        s.notesOf("lead").map { it.midi } shouldBe listOf(60, 64)
        s.times(listOf("lead")) shouldBe listOf(1.0, 2.0)
        s.drumHits(KIT).map { it.t } shouldBe listOf(2.0)
        s.strumsOf(listOf("lead")).map { it.midi } shouldBe listOf(60, 64)
    }

    "a part is read again only where its song has grown" {
        val s = Song(rpm = 30.0)
        val part = s.part { notesOf("lead") }

        part.grows shouldBe true
        part.refresh() shouldBe true
        part.events shouldBe emptyList()
        part.refresh() shouldBe false

        s.add(listOf(event(1.0, "lead", note = "c4")))
        part.events shouldBe emptyList()
        part.refresh() shouldBe true
        part.events.map { it.midi } shouldBe listOf(60)
        part.refresh() shouldBe false

        val fixed = Part.fixed(listOf(1, 2))

        fixed.grows shouldBe false
        fixed.refresh() shouldBe true
        fixed.events shouldBe listOf(1, 2)
        fixed.refresh() shouldBe false
        Song(Recording(rpm = 30.0, events = emptyList())).part { drumHits(KIT) }.grows shouldBe false
    }

    "a hand is busy with what it plays within the given time, whatever it plays before and after" {
        // the crash at 25.1 finds the left hand busy with the snare at 25.0, among the many before and after it
        val snares = (0 until 50).map { event(it * 1.0, "snare") }
        val crashes = listOf(event(25.1, "hats", sound = "cr"), event(60.0, "hats", sound = "cr"))
        val s = song(*(snares + crashes).toTypedArray())

        s.drumHits(KIT).filter { it.drum == Drum.Crash }.map { it.limb } shouldBe listOf(Limb.R, Limb.L)
    }

    "a hand is busy up to the given time and not at it, measured as the difference of the two moments" {
        // 1.5599999999999998 - 1.44 is a little under 0.12 as a floating number: the hand is still busy
        val s = song(event(1.44, "hats", sound = "hh"), event(1.5599999999999998, "hats", sound = "hh"))

        s.drumHits(KIT).map { it.t } shouldBe listOf(1.44)
    }

    "how hard an event is played stays as it was when a louder one is added later" {
        val s = Song(rpm = 30.0)

        s.add(listOf(event(0.0, "bass", gain = 0.2, note = "e1"), event(1.0, "bass", gain = 0.1, note = "e1")))
        s.add(listOf(event(2.0, "bass", gain = 0.4, note = "e1"), event(3.0, "bass", gain = 0.2, note = "e1")))

        s.byTag.getValue("bass").map { it.v } shouldBe listOf(1.0, 0.5, 1.0, 0.5)
    }

    "a song drops what starts at a moment or later, and is read anew only where something went" {
        val s = Song(rpm = 30.0)

        s.add(listOf(event(1.0, "lead", note = "c4"), event(2.0, "lead", note = "e4"), event(3.0, "kick")))
        s.drop(from = 3.5)
        s.version shouldBe 1

        s.drop(from = 2.0)
        s.version shouldBe 2
        s.notesOf("lead").map { it.midi } shouldBe listOf(60)
        s.times(listOf("lead", "kick")) shouldBe listOf(1.0)
        s.drumHits(KIT) shouldBe emptyList()
    }

    "a song forgets what starts before a moment, and is read anew only where something went" {
        val s = Song(rpm = 30.0)

        s.add(listOf(event(1.0, "lead", note = "c4"), event(2.0, "lead", note = "e4"), event(3.0, "kick")))
        s.forget(before = 0.5)
        s.version shouldBe 1

        s.forget(before = 2.0)
        s.version shouldBe 2
        s.notesOf("lead").map { it.midi } shouldBe listOf(64)
        s.times(listOf("lead", "kick")) shouldBe listOf(2.0, 3.0)

        s.forget(before = 9.0)
        s.version shouldBe 3
        s.times(listOf("lead", "kick")) shouldBe emptyList()
        s.drumHits(KIT) shouldBe emptyList()
    }

    "what a song still knows reads as before when it forgets: the feet and the hands go on from the last hit forgotten" {
        // a run on the kick, a fast run on the snare, and one on the toms, all across the moment forgotten
        val events = (0 until 9).map { event(1.0 + it * 0.2, "kick") } + (0 until 9).map { event(1.05 + it * 0.1, "snare") } +
            (0 until 9).map { event(3.0 + it * 0.15, if (it % 2 == 0) "tom1" else "tom2") }
        val whole = Song(Recording(rpm = 30.0, events = events)).drumHits(KIT)
        val s = Song(rpm = 30.0)

        s.add(events)
        // read as the drummer reads it, before it forgets: a kit is remembered from its first reading on
        s.drumHits(KIT)
        s.forget(before = 1.5)
        s.drumHits(KIT) shouldBe whole.filter { it.t >= 1.5 }

        // and again, where nothing of the drums goes in between: the last hit forgotten is still the one before
        s.add(listOf(event(0.2, "lead", note = "c4")))
        s.forget(before = 1.52)
        s.drumHits(KIT) shouldBe whole.filter { it.t >= 1.5 }

        s.forget(before = 2.0)
        s.drumHits(KIT) shouldBe whole.filter { it.t >= 2.0 }

        // the toms' run: cut in its middle, the hands still take turns from the last tom forgotten (begun anew at
        // 3.45, the tom there would be the right hand's)
        s.forget(before = 3.4)
        s.drumHits(KIT) shouldBe whole.filter { it.t >= 3.4 }
        whole.first { it.t >= 3.4 }.limb shouldBe Limb.L
        // (both in the middle of their run: begun anew there, the snare would be the left hand's and the kick the right foot's)
        whole.filter { it.t >= 1.5 }.take(2).map { it.limb } shouldBe listOf(Limb.R, Limb.KickL)
    }

    "the toms read as before when the song forgets: a tom left out stays out, and a run goes on across two forgets" {
        // the tom at 3.04 finds the left hand on the snare and the right one on the tom at 2.95, which is forgotten
        val left = listOf(event(2.95, "tom1"), event(3.05, "snare"), event(3.04, "tom2"))
        val leftWhole = Song(Recording(rpm = 30.0, events = left)).drumHits(KIT)
        val s1 = Song(rpm = 30.0)

        s1.add(left)
        s1.drumHits(KIT)
        s1.forget(before = 3.0)
        s1.drumHits(KIT) shouldBe leftWhole.filter { it.t >= 3.0 }
        leftWhole.map { it.drum } shouldBe listOf(Drum.Tom, Drum.Snare)

        // a run cut after its first tom, then cut again where nothing of the drums goes: the last tom forgotten is
        // still the one before, so the tom at 5.15 is the left hand's (begun anew, it would be the right one's)
        val run = (0 until 4).map { event(5.0 + it * 0.15, "tom1") }
        val runWhole = Song(Recording(rpm = 30.0, events = run)).drumHits(KIT)
        val s2 = Song(rpm = 30.0)

        s2.add(run)
        s2.drumHits(KIT)
        s2.forget(before = 5.1)
        s2.add(listOf(event(4.0, "lead", note = "c4")))
        s2.forget(before = 5.12)
        s2.drumHits(KIT) shouldBe runWhole.filter { it.t >= 5.1 }
        runWhole.first { it.t >= 5.1 }.limb shouldBe Limb.L
    }

    "how hard an event is played is still measured against the loudest of its tag, though that one was forgotten" {
        val s = Song(rpm = 30.0)

        s.add(listOf(event(0.0, "bass", gain = 0.4, note = "e1")))
        s.forget(before = 1.0)
        s.add(listOf(event(2.0, "bass", gain = 0.2, note = "e1")))

        s.byTag.getValue("bass").map { it.v } shouldBe listOf(0.5)
    }

    "a song is cut at a quiet moment: what sounds together within 30 ms is never cut in two" {
        // a kick doubled across the moment asked for (1.499 and 1.501), then a run: cut between the two, the second
        // would be a hit of its own and every foot after it the other one
        val events = listOf(event(1.0, "kick"), event(1.499, "kick"), event(1.501, "kick")) + (1..6).map { event(1.5 + it * 0.2, "kick") }
        val whole = Song(Recording(rpm = 30.0, events = events)).drumHits(KIT)
        val s = Song(rpm = 30.0)

        s.add(events)
        s.forget(before = 1.5)

        // the double stays whole, and goes whole: 1.0 is forgotten, 1.499 is not
        s.drumHits(KIT) shouldBe whole.filter { it.t >= 1.499 }
        s.times(listOf("kick")).first() shouldBe 1.499

        // a chain of events each within 30 ms of the next goes back as far as it reaches, and no further
        val chain = Song(rpm = 30.0)

        chain.add(listOf(event(1.0, "a"), event(1.44, "a"), event(1.46, "b"), event(1.48, "a"), event(1.6, "a")))
        chain.forget(before = 1.5)
        chain.times(listOf("a", "b")) shouldBe listOf(1.44, 1.46, 1.48, 1.6)

        // and where nothing lies within 30 ms before the moment, the cut is the moment itself
        chain.forget(before = 1.55)
        chain.times(listOf("a", "b")) shouldBe listOf(1.6)
    }

    "cymbals closer than a hand can play read as before when the song forgets" {
        // every second hat is left out; begun anew after the cut, it would be the other ones
        val hats = (0 until 12).map { event(1.0 + it * 0.1, "hats", sound = "hh") }
        val whole = Song(Recording(rpm = 30.0, events = hats)).drumHits(KIT)
        val s = Song(rpm = 30.0)

        s.add(hats)
        // (read before it forgets, as the drummer reads it)
        s.drumHits(KIT)
        s.forget(before = 1.05)
        s.drumHits(KIT) shouldBe whole.filter { it.t >= 1.05 }
        s.drumHits(KIT).first().t shouldBe 1.2

        // and again, where only a hat that was left out goes: nothing changes
        s.forget(before = 1.15)
        s.drumHits(KIT) shouldBe whole.filter { it.t >= 1.15 }

        // open hats 0.15 s apart go from hand to hand; and a crash right after a snare forgotten is the right hand's
        val open = (0 until 8).map { event(1.0 + it * 0.15, "hats", sound = "oh") } +
            listOf(event(3.0, "snare"), event(3.1, "hats", sound = "cr"))
        val wholeOpen = Song(Recording(rpm = 30.0, events = open)).drumHits(KIT)
        val o = Song(rpm = 30.0)

        o.add(open)
        o.drumHits(KIT)
        // the hat at 1.15 is the right hand's only because the left is still busy with the one forgotten at 1.0
        o.forget(before = 1.14)
        o.drumHits(KIT) shouldBe wholeOpen.filter { it.t >= 1.14 }
        o.drumHits(KIT).first().limb shouldBe Limb.R
        o.forget(before = 3.05)
        o.drumHits(KIT) shouldBe wholeOpen.filter { it.t >= 3.05 }
        o.drumHits(KIT).single().limb shouldBe Limb.R
        wholeOpen.take(4).map { it.limb } shouldBe listOf(Limb.L, Limb.R, Limb.L, Limb.R)
    }

    "a hand stays busy with a hit forgotten for as long as it was, through later forgets that take no drum hit" {
        // the snare at 1.0 keeps the left hand from the crash at 1.15, also once it is forgotten, and once more is
        val s = Song(rpm = 30.0)

        s.add(
            listOf(
                event(1.0, "snare"), event(1.05, "lead", note = "c4"),
                event(1.15, "hats", sound = "cr"), event(2.0, "hats", sound = "cr"),
            )
        )
        // (read before it forgets, as the drummer reads it)
        s.drumHits(KIT)
        s.forget(before = 1.04)
        s.drumHits(KIT).map { it.limb } shouldBe listOf(Limb.R, Limb.L)

        s.forget(before = 1.1)
        s.notesOf("lead") shouldBe emptyList()
        s.drumHits(KIT).map { it.limb } shouldBe listOf(Limb.R, Limb.L)
    }

    "the cut goes back over an event exactly 30 ms before it, as such two are one hit" {
        val s = Song(rpm = 30.0)

        s.add(listOf(event(0.0, "kick"), event(0.03, "kick"), event(0.4, "kick")))
        s.forget(before = 0.03)

        s.version shouldBe 1
        s.times(listOf("kick")) shouldBe listOf(0.0, 0.03, 0.4)
    }

    "the drummer's hits are read by the tags the kit names: a song that names its parts otherwise reads alike" {
        val named = song(
            event(1.0, "bd"), event(1.2, "bd"), event(2.0, "sd"), event(3.0, "cy", sound = "cr"), event(3.5, "cy", sound = "hh"),
        )
        val usual = song(
            event(1.0, "kick"), event(1.2, "kick"), event(2.0, "snare"), event(3.0, "hats", sound = "cr"), event(3.5, "hats", sound = "hh"),
        )

        named.drumHits(DrumTags(kick = "bd", snare = "sd", cymbals = listOf("cy"))) shouldBe usual.drumHits(KIT)
        named.drumHits(KIT) shouldBe emptyList()
    }

    "a kit first read after the song forgot begins anew: what was forgotten before is not known to it" {
        val s = Song(rpm = 30.0)

        s.add((0 until 4).map { event(1.0 + it * 0.2, "kick") })
        s.forget(before = 1.5)

        // read before the forget, the kick at 1.6 would be the left foot's, the run's fourth
        s.drumHits(KIT).map { it.limb } shouldBe listOf(Limb.KickR)
    }

    "after a forget, each kit read before goes on from its own last hits" {
        val s = Song(rpm = 30.0)
        val other = DrumTags(kick = "bd", snare = "sd", cymbals = emptyList())

        // the kick in a run, right, left, right, left; the other kit's two kicks far apart, each the right foot's
        s.add((0 until 4).map { event(1.0 + it * 0.2, "kick") } + listOf(event(1.0, "bd"), event(1.6, "bd")))
        s.drumHits(KIT).map { it.limb } shouldBe listOf(Limb.KickR, Limb.KickL, Limb.KickR, Limb.KickL)
        s.drumHits(other).map { it.limb } shouldBe listOf(Limb.KickR, Limb.KickR)

        s.forget(before = 1.5)

        s.drumHits(KIT).map { it.limb } shouldBe listOf(Limb.KickL)
        s.drumHits(other).map { it.limb } shouldBe listOf(Limb.KickR)
    }

    "a song that begins later on the show's clock tells every reading in the clock's time" {
        val events = listOf(
            RecordedEvent(t = 1.0, d = 0.5, tags = listOf("kick")),
            RecordedEvent(t = 3.0, d = 0.5, tags = listOf("kick")),
            RecordedEvent(t = 20.0, d = 0.5, tags = listOf("kick")),
        )
        val later = Song(rpm = 30.0, startsAt = 100.0)

        later.add(events)
        later.times(listOf("kick")) shouldBe listOf(101.0, 103.0, 120.0)

        // forgetting and dropping are told in the song's own seconds, as adding is
        later.forget(before = 2.0)
        later.times(listOf("kick")) shouldBe listOf(103.0, 120.0)
        later.drop(from = 10.0)
        later.times(listOf("kick")) shouldBe listOf(103.0)
    }

    "a show that goes on with another song counts its beats from where that song began" {
        val first = RecordedMusic(song = Song(Recording(rpm = 30.0, events = emptyList())), loudness = null)
        val next = RecordedMusic(song = Song(rpm = 15.0, startsAt = 200.0), loudness = null)
        val show = Show(seed = 1, music = first)

        show.bpm shouldBe 120.0
        show.beatAt(2.0) shouldBe 4.0

        show.take(next = next, at = 200.0)
        show.bpm shouldBe 60.0
        show.bar shouldBe 4.0
        show.songStart shouldBe 200.0
        show.beatAt(201.0) shouldBe 1.0
        show.song shouldBe next.song
    }
})
