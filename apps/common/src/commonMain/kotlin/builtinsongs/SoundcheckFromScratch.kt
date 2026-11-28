/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

@file:Suppress("unused")

package io.peekandpoke.klang.apps.common.builtinsongs

import io.peekandpoke.klang.apps.common.BuiltInSongs
import io.peekandpoke.klang.apps.common.Song

/**
 * The guitars' sound check, from scratch (KLANG-00499): one guitar built anew, a string of three things and an amp of
 * four, playing the riffs of [soundcheckSong]. A bench, not a song.
 */
internal val soundcheckFromScratchSong = Song(
    id = "${BuiltInSongs.PREFIX}-soundcheck-from-scratch",
    title = "Soundcheck: Gitarre von vorn",
    rpm = 40.0,
    icon = "guitar",
    code = """import * from "stdlib"
import * from "sprudel"

// Sound check, from scratch (KLANG-00499): one guitar built anew, as little as it can be. Nothing in it is there
// because it was there before; every line says why it is there. Turn ONE knob, listen again.

let part    =    0    // 0 .. all parts in a row | 1 .. held chord | 2 .. halftones down | 3 .. chugs | 4 .. gallop | 5 .. twin lead | 6 .. lead over chugs
let tuning  =    0    // 0 .. E | -1 .. D# | -2 .. D | -3 .. C# | -4 .. C

// The string
let stiff   = 0.0001  // How stiff the string is: its harmonics lie a little too high, the higher the more, so the wave never stands still | 0 .. the frozen pulse
let pickAt  = 0.12    // Where the pick hits, as a share of the string from the bridge: its harmonics 1 / pickAt, 2 / pickAt ... are missing
let pickup  = 1290    // Hz: the first hole the pickup's place makes. 4 cm from the bridge on the low E string: 1290
let edge    =   12    // How sharp the string's wave is: 1 .. a trapezoid, soft | 12 .. the maintainer's by ear | 100 .. the pulse itself
let coil    = 1630    // Hz: the pickup's own resonance (the EMG 81: 1630 by Wikipedia; unconfirmed)
let dark    =   12    // How many harmonics a ringing note keeps. The amp makes the top, not the string
let pick    = 4000    // How much brighter the pick is, in Hz; it is gone after 0.25 s

// The amp
let gain    =   50    // dB of gain in front of the clipping. 20 .. crunch | 46 .. high gain | 60 .. more than any amp
let tight   =  120    // Hz: no bass below this goes into the gain (what the boost pedal is for)
let wall    = 5000    // Hz: where the speaker ends
let bark    =  3.0    // dB: the speaker's peak at 2.7 kHz
let amps    =    2    // 2 .. an amp for each guitar | 1 .. both guitars through ONE amp (thirds grind against each other)

let room    = 0.25    // The room around the guitars | 0 .. dry
let drums   =    1    // 1 .. a plain beat under the riffs | 0 .. the guitars alone

// THE STRING  ------------------------------------------------------------------------------------------------------------------------------------------------
// Three things. The raw wave of a picked string under a pickup. A lowpass that follows the note, open at the pick and closing as the note
// rings: a low note and a high note get the same share of their harmonics, and the wave loses its edge. And the note
// dying away. "dark", "pick" and "decay" can be set from the pattern (a palm mute is all three turned down).
//
// The raw wave of a picked string under a pickup, from the physics of an ideal string:
// - A pickup hears how fast the string moves. A string picked at one point moves as a pulse wave, its width the
//   pick's place along the string. So: a pulse.
// - The pickup sits at ONE place. Every wave whose still point lies there, it cannot hear: holes at a fixed place in
//   Hz, whatever note is played (on one string). That is the same pulse again, late by a fixed time, taken away.
// - The pickup's coil rings at its own frequency and lets little through above it.
// - A pulse is what the IDEAL string gives, and it leaves the amp nothing to add (the maintainer, by ear). Where the
//   string IS, not how fast it moves, is a trapezoid: the same wave with every harmonic falling off twice as fast.
//   `edge` goes from the one to the other: the harmonics above `edge` fall off as the trapezoid's.
let string = (() => {
  let pDark  = Ign.param("dark",  dark,  "Harmonics a ringing note keeps")
  let pPick  = Ign.param("pick",  pick,  "Hz the pick adds, gone after 0.25 s")
  let pDecay = Ign.param("decay", 5.0,   "Seconds the string rings")

  // The pulse, not as one wave but as its 64 harmonics, each a sine of its own: only so can each lie a little too
  // high, as on a stiff string (number n at n * sqrt(1 + stiff * n * n)). They run apart from the first moment, the
  // wave changes its form all the time, and no edge comes round again at the same place (the maintainer, by ear: the
  // frozen pulse's edges scratch). `late` is the same string heard a moment later, by 1 / pickup seconds.
  let pulse = late => Ign.sine(x => {
    let bank = x.fundamental(0).analog(Ign.slot.analog)

    for (let n = 1; n <= 64; n++) {
      let ratio = n * Math.sqrt(1 + stiff * n * n)
      let gain  = Math.sin(n * 3.14159265 * pickAt) / n
      let phase = late ? Ign.freq().mul(n / pickup).add(0.25) : 0.25

      bank = bank.partial(ratio, gain, phase)
    }

    return bank
  })

  return pulse(false)                                                                                // the picked string,
    .minus(pulse(true))                                                                              // heard at the pickup's place,
    .onepole(Ign.freq().mul(edge))                                                                   // from the pulse toward the trapezoid,
    .lowpass(coil, 1.5)                                                                              // through the coil
    .lowpass(freq = Ign.freq().times(pDark).add(pPick.adsr(0.001, 0.25, 0.0, 0.05)), q = 0.7)
    .adsr(0.003, pDecay, 0.0, 0.012, e => e.curves("exp", "exp", "exp"))
    .classic()
})()

// THE AMP  ---------------------------------------------------------------------------------------------------------------------------------------------------
// Four things, in the order of a real one. Tighten the bass before the gain. The gain, in two stages that clip (half of
// it each, a highpass between them so the first stage's bass does not choke the second). The speaker: a wall at the
// top, nothing at the very bottom, its bark. The level.
let stage = Math.pow(10, gain / 40)                // half of the gain, as a factor

let amp = Katalyst(k => k
  .oversampleAtLeast(8, r => r
    .highpass(tight)
    .mul(stage).shape("tube").highpass(80)         // lopsided, as a tube stage is
    .mul(stage).shape("soft")                      // and into the next, symmetric
    .highpass(90, 0.707, x => x.passes(2))         // the speaker: no bottom,
    .eq(e => e.band(freq = 2700, q = 1.2, db = bark)) // its bark,
    .lowpass(wall, 0.707, x => x.passes(3)))       // and its end
  .mul(0.021)                                      // the level
  .classic())

let makeBus = cyl => (x => x.cylinder(cyl).katalyst(amp))

let leftBus  = makeBus(2)
let rightBus = makeBus(amps == 1 ? 2 : 3)

// THE PLAYING  -----------------------------------------------------------------------------------------------------------------------------------------------

let play = (notes) => notes.sound(string).adsrOff().clip(0.97)

// Palm mute, by a pattern of 1 (the hand lies on the bridge) and 0 (open): muted, the string is darker, the pick
// duller, and it dies in 0.15 s
let palm = (x, pm) => x
  .ignp("dark",  pm.mul(2 - dark).add(dark))
  .ignp("pick",  pm.mul(1200 - pick).add(pick))
  .ignp("decay", pm.mul(-4.85).add(5.0))

let left  = (notes) => play(notes).pan(0.10).apply(leftBus)
let right = (notes) => play(notes).pan(0.90).apply(rightBus)
let both  = (notes) => stack(left(notes), right(notes))

let low  = x => x.scale("e2:minor")
let high = x => x.scale("e3:minor")

// Notes  -----------------------------------------------------------------------------------------------------------------------------------------------------

// The power chord on E, and the same going down in halftones to C (two bars each)
let chordE     = "[e2,b2,e3]"
let chordsDown = "<[e2,b2,e3] [eb2,bb2,eb3] [d2,a2,d3] [db2,ab2,db3] [c2,g2,c3]>"

// Chugs: the low string muted in sixteenths, open power chords as accents
let chugNotes = "<[0 0 0 [0,4,7]  0 0 0 [0,4,7]  0 0 [0,4,7] 0  0 [0,4,7] [2,6,9]@2] [0 0 0 [0,4,7]  0 0 0 [0,4,7]  0 0 [3,7,10] 0  0 [3,7,10] [5,9,12]@2]>"
let chugPalm  = "1 1 1 0  1 1 1 0  1 1 0 1  1 0 0@2"

// Gallop: three beats muted on E, the fourth an open chord
let gallopNotes = "[[0,4] ~ [0,4] [0,4]]!3 <[2,6,9] [3,7,10] [5,9,12] [6,10,13]>"
let gallopPalm  = "1!3 0"

// Twin lead: one melody, the second guitar a third above
let melody = "<[0 2 4 2 3 2 0 -1] [0 2 4 5 4 2 3 1] [2 4 6 4 5 4 2 1] [0 -1 0 2 1@2 0@2]>"

// Parts  -----------------------------------------------------------------------------------------------------------------------------------------------------

let kit = stack(
  sound("bd*4").gain(0.55),
  sound("~ sd ~ sd").gain(0.45),
  sound("hh*8").gain(0.25)
).cylinder(11)

let beat = drums == 1 ? kit : silence

let held      = both(note(chordE).slow(2))
let halftones = both(note(chordsDown).slow(2))
let chugs     = stack(both(palm(n(chugNotes).apply(low), chugPalm)), beat)
let gallop    = stack(both(palm(n(gallopNotes).apply(low), gallopPalm)), beat)
let twin      = stack(left(n(melody).apply(high)), right(n(melody.add(2)).apply(high)), beat)
let leadOver  = stack(left(palm(n(chugNotes).apply(low), chugPalm)), right(n(melody).apply(high)), beat)

let all = arrange([4, held], [10, halftones], [4, chugs], [4, gallop], [8, twin], [8, leadOver])

let parts = [all, held, halftones, chugs, gallop, twin, leadOver]

export song = stack(
  parts[part].transpose(tuning).analog(3).reverb(wet = room, size = 3.0)
  , // Master: level and limiter as Der Schmetterling's, nothing else
  master(Katalyst(k => k
    .mul(3.76)
    .limiter(threshold = -3.0, ratio = 20.0, knee = 2.0, attack = 0.005 , release = 0.10, lookahead = 0.005)
  ))
)

    """,
)
