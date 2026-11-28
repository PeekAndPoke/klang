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
//
// Der Schmetterling plays this guitar: it imports `string`, `stringLead` and `amp` from here. What is turned here
// is turned there.

let part    =    0    // 0 .. all parts in a row | 1 .. held chord | 2 .. halftones down | 3 .. chugs | 4 .. gallop | 5 .. twin lead | 6 .. lead over chugs
let tuning  =    0    // 0 .. E | -1 .. D# | -2 .. D | -3 .. C# | -4 .. C

// The string
let harmonics     = 32   // How many harmonics the string of a LOW guitar is made of (the rhythm guitar). Each one costs
let harmonicsLead = 16   // ... and of a HIGH one (the lead, from e3 up): its harmonics lie twice and four times as far apart
let stiff   = 0.00005  // How stiff the string is: its harmonics lie a little too high, the higher the more, so the wave never stands still | 0 .. the frozen pulse
let pickAt  = 0.12    // Where the pick hits, as a share of the string from the bridge: its harmonics 1 / pickAt, 2 / pickAt ... are missing
let pickup  = 1290    // Hz: the first hole the pickup's place makes ON THE LOW E STRING (4 cm from the bridge: 1290). Every higher string has its holes a fourth higher
let edge    =   12    // How sharp the string's wave is: 1 .. a trapezoid, soft | 12 .. the maintainer's by ear | 100 .. the pulse itself
let coil    = 1630    // Hz: the pickup's own resonance (the EMG 81: 1630 by Wikipedia; unconfirmed)
let dark    =   16    // How many harmonics a ringing note keeps. The amp makes the top, not the string
let pick    = 4000    // How much brighter the pick is, in Hz; it is gone after 0.25 s

// The amp
let gain    =   55    // dB of gain in front of the clipping. 20 .. crunch | 55 .. the maintainer's by ear | 70 .. everything flat
let boost   =   10    // dB: the SD-1 in front of the amp, drive at 0 and level on full: a broad hump at 750 Hz | 0 .. no pedal | 10 .. the maintainer's by ear | 15 .. what the circuit gives
let tight   =  120    // Hz: no bass below this goes into the gain (what the boost pedal is for)
let wall    = 5000    // Hz: where the speaker ends
let bark    =  3.0    // dB: the speaker's peak at 2.7 kHz
let over    =    8    // How many times finer the amp reckons than the song, so its clipping stays clean: 8 | 4 .. cheaper (a sixth of the song's cost), a little rougher
let amps    =    2    // 2 .. an amp for each guitar | 1 .. both guitars through ONE amp (thirds grind against each other)

// The second sound, under the first: the same guitar also through an HM-2 kind of pedal, inside the same amp
let hm2     = 0.10    // How loud it is against the first: 0 .. none | 0.5 .. under it | 1 .. as loud
let chain   =   20    // dB of gain in the pedal before its clipping | 20 .. the maintainer's by ear | 53 to 60 .. what the circuit has
let color   =   15    // dB: the pedal's two tone knobs on full. Their places are known, their height is not: by ear, 15 to 20

// The bass guitar: the roots under the guitars
let bass    = 0.23    // How loud | 0 .. none

let room    = 0.25    // The room around the guitars | 0 .. dry
let drums   =    1    // 1 .. a plain beat under the riffs | 0 .. the guitars alone

// THE STRING  ------------------------------------------------------------------------------------------------------------------------------------------------
// Three things. The raw wave of a picked string under a pickup. A lowpass that follows the note, open at the pick and closing as the note
// rings: a low note and a high note get the same share of their harmonics, and the wave loses its edge. And the note
// dying away. "dark", "pick", "decay", "attack" and "turn" can be set from the pattern (a palm mute is all three turned down).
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
let makeString = (count) => {
  let pDark  = Ign.param("dark",  dark,  "Harmonics a ringing note keeps")
  let pPick  = Ign.param("pick",  pick,  "Hz the pick adds, gone after 0.25 s")
  let pDecay = Ign.param("decay", 5.0,   "Seconds the string rings")
  // What makes one picked note differ from the next, for the pattern to set: with this much gain the amp flattens
  // every difference in loudness, so the same note again and again is a machine gun (the maintainer, 2026-11-29).
  let pAttack = Ign.param("attack", 0.003, "Seconds the pick takes")
  let pTurn   = Ign.param("turn",   0.0,   "Where in its swing the string is caught, 0 to 1: every note another form")

  // The pulse, not as one wave but as its harmonics, each a sine of its own: only so can each lie a little too
  // high, as on a stiff string (number n at n * sqrt(1 + stiff * n * n)). They run apart from the first moment, the
  // wave changes its form all the time, and no edge comes round again at the same place (the maintainer, by ear: the
  // frozen pulse's edges scratch). `late` is the same string heard a moment later: at the pickup's place.
  // Which string a note is played on, and where on it: the strings lie a fourth apart from the low E, and a note is
  // taken on the highest string that reaches it. `place` is the note against its open string, from 1 to 4/3. The
  // pickup's holes belong to the STRING: with one place for all notes, every guitar had the same hole at 1290 Hz and
  // the whole band a gap there (the maintainer saw it in Der Schmetterling's spectrum, 2026-11-29).
  let lowE  = 82.41 * Math.pow(2, tuning / 12)
  let place = Ign.freq().div(lowE).log().div(0.28768).frac().mul(0.28768).exp()

  let pulse = late => Ign.sine(x => {
    let bank = x.fundamental(0).analog(Ign.slot.analog)

    for (let n = 1; n <= count; n++) {
      let ratio = n * Math.sqrt(1 + stiff * n * n)
      let gain  = Math.sin(n * 3.14159265 * pickAt) / n
      let phase = late ? place.mul(n * 82.41 / pickup).add(pTurn.mul(n)).add(0.25) : pTurn.mul(n).add(0.25)

      bank = bank.partial(ratio, gain, phase)
    }

    return bank
  })

  return pulse(false)                                                                                // the picked string,
    .minus(pulse(true))                                                                              // heard at the pickup's place,
    .onepole(Ign.freq().mul(edge))                                                                   // from the pulse toward the trapezoid,
    .lowpass(coil, 1.5)                                                                              // through the coil
    .lowpass(freq = Ign.freq().times(pDark).add(pPick.adsr(0.001, 0.25, 0.0, 0.05)), q = 0.7)
    .adsr(pAttack, pDecay, 0.0, 0.012, e => e.curves("exp", "exp", "exp"))
    .classic()
}

export string     = makeString(harmonics)
export stringLead = makeString(harmonicsLead)

// THE AMP  ---------------------------------------------------------------------------------------------------------------------------------------------------
// Four things, in the order of a real one. Tighten the bass before the gain. The gain, in two stages that clip (half of
// it each, a highpass between them so the first stage's bass does not choke the second). The speaker: a wall at the
// top, nothing at the very bottom, its bark. The level.
let stage = Math.pow(10, gain / 40)                // half of the gain, as a factor

let speaker = Kat.fn(x => x
  .highpass(90, 0.707, x => x.passes(2))           // the speaker: no bottom,
  .eq(e => e.band(freq = 2700, q = 1.2, db = bark)) // its bark,
  .lowpass(wall, 0.707, x => x.passes(3)))         // and its end

// The second sound, the early In Flames recipe as the maintainer's video tells it: the same guitar also through an HM-2
// with everything on full, into the CLEAN channel. Alone it is ugly; under the first sound it is the aggression.
// It was a second take through an amp of its own at first; that doubled what the song costs, and a laptop could not
// play Der Schmetterling (the maintainer, 2026-11-29). Now it is a second way through the same amp, beside the first.

// The SD-1 as a boost (drive at 0, tone at noon, level on full): its gain stage lifts everything above 720 Hz by up to
// 18 dB and leaves the deep bass alone, its tone stage takes the top down again from about 720 Hz: together a broad
// hump around 750 Hz. Its own clipping (three diodes, two one way and one the other) is NOT built: where it sets in
// hangs on the pickup's volts, which this model does not have. From the pedal's circuit as analysis sites give it
// (KLANG-00499 has the sources); the tone stage's corner is the Tube Screamer's, the SD-1's own was not found.
let pedal = Kat.fn(x => x.eq(e => e.band(freq = 750, q = 0.4, db = boost)))

let first = Kat.fn(x => x
  .serial(pedal)
  .mul(stage).shape("tube").highpass(80)           // lopsided, as a tube stage is
  .mul(stage).shape("soft"))                       // and into the next, symmetric

// The HM-2's circuit, as analysis sites give it: two fixed gain stages (45 dB), a soft, lopsided clipper with 8 to
// 15 dB more, then silicon diodes to ground (a hard clip), the top gone above 6 to 7 kHz; AFTER the clipping its tone
// knobs, three narrow resonances at 87 Hz, 958 Hz and 1278 Hz (the two upper ones side by side make one wide peak).
// How many dB the knobs give on full was not found (`color`). Not built: the germanium pair between the clippers that
// gates the quietest part of the signal.
let second = Kat.fn(x => x
  .mul(Math.pow(10, chain / 20)).shape("asym")
  .lowpass(6000)
  .shape("hard")
  .lowpass(7200)
  .eq(e => e
    .band(freq =   87, q = 3.7, db = color)        // "color mix L" on full
    .band(freq =  958, q = 3.4, db = color)        // "color mix H" on full: the chainsaw,
    .band(freq = 1278, q = 3.7, db = color))       // its two peaks side by side
  .mul(0.70 * hm2))                                // as loud as the first (matched by measurement), times `hm2`

export amp = Katalyst(k => k
  .oversampleAtLeast(over, r => r
    .highpass(tight)
    .serial(hm2 > 0 ? Kat.fn(x => x.parallel(first, second)) : first)
    .serial(speaker))
  .mul(0.031)                                      // the level
  .classic())

let leftBus   = x => x.cylinder(2).katalyst(amp)
let rightBus  = x => x.cylinder(amps == 1 ? 2 : 3).katalyst(amp)

// THE BASS GUITAR  -------------------------------------------------------------------------------------------------------------------------------------------
// NOT from scratch: the band's bass of Der Schmetterling as it was on 2026-11-28, copied (without its dip for the
// snare). A sub sine for the weight, sine harmonics for small speakers, and a crack on every hit.
let bassGuitar = (() => {
  let pAnalog = Ign.slot.analog

  // the weight: a bare sine
  let sub = Ign.sine(x => x.analog(pAnalog))

  // sine partials at 2f .. 6f, the band a small speaker can play
  let harmonics = Ign.sine(x => x.harmonics(6, 1.05).fundamental(0).analog(pAnalog).analogSpread(0.05))

  // the pluck: the string's upper partials, bright at the hit and gone in 60 ms
  let pluck = Ign.saw(x => x.analog(pAnalog)).highpass(400).lowpass(3000, 0.8).adsr(0.001, 0.06, 0.0, 0.02).mul(0.6)

  // the clank: the string slapping the frets, a 10 ms click around 2.4 kHz
  let clank = Ign.whitenoise().bandpass(2400, 1.2).adsr(0.0005, 0.010, 0.0, 0.005).mul(1.0)

  return sub.plus(harmonics).plus(pluck.plus(clank))
    .mul(0.2)
    .distort(0.1, "soft")
    .classic()
})()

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

// The bass plays one note at a time, an octave under the guitars, in the middle
let under = (notes) => bass > 0
  ? notes.sound(bassGuitar).adsr(0.003, 5.00, 0.00, 0.015).hpf(35).clip(0.85).gain(bass).pan(0.5).cylinder(6)
  : silence

let deep = x => x.scale("e1:minor")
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

// The bass: the roots. Eighths under the chugs (going along with their accents), the gallop's own rhythm, and the
// harmony's roots under the twin lead
let bassChugs  = "<[0!7 2] [0!5 3 3 5]>"
let bassGallop = "[0 ~ 0 0]!3 <2 3 5 6>"
let bassTwin   = "<0 0 2 0>"

// Twin lead: one melody, the second guitar a third above
let melody = "<[0 2 4 2 3 2 0 -1] [0 2 4 5 4 2 3 1] [2 4 6 4 5 4 2 1] [0 -1 0 2 1@2 0@2]>"

// Parts  -----------------------------------------------------------------------------------------------------------------------------------------------------

let kit = stack(
  sound("bd*4").gain(0.55),
  sound("~ sd ~ sd").gain(0.45),
  sound("hh*8").gain(0.25)
).cylinder(11)

let beat = drums == 1 ? kit : silence

let held      = stack(both(note(chordE).slow(2)), under(note("e1").slow(2)))
let halftones = stack(both(note(chordsDown).slow(2)), under(note("<e1 eb1 d1 db1 c1>").slow(2)))
let chugs     = stack(both(palm(n(chugNotes).apply(low), chugPalm)), under(n(bassChugs).apply(deep)), beat)
let gallop    = stack(both(palm(n(gallopNotes).apply(low), gallopPalm)), under(n(bassGallop).apply(deep)), beat)
let twin      = stack(left(n(melody).apply(high)).sound(stringLead), right(n(melody.add(2)).apply(high)).sound(stringLead), under(n(bassTwin).struct("x*8").apply(deep)), beat)
let leadOver  = stack(left(palm(n(chugNotes).apply(low), chugPalm)), right(n(melody).apply(high)).sound(stringLead), under(n(bassChugs).apply(deep)), beat)

let all = arrange([4, held], [10, halftones], [4, chugs], [4, gallop], [8, twin], [8, leadOver])

let parts = [all, held, halftones, chugs, gallop, twin, leadOver]

export song = stack(
  parts[part].transpose(tuning).analog(3).reverb(wet = room, size = 3.0)
  , // Master: level and limiter as Der Schmetterling's, nothing else
  master(Katalyst(k => k
    .mul(3.0)
    .limiter(threshold = -3.0, ratio = 20.0, knee = 2.0, attack = 0.005 , release = 0.10, lookahead = 0.005)
  ))
)

    
    """,
)
