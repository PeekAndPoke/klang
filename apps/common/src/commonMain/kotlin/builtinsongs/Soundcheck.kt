/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

@file:Suppress("unused")

package io.peekandpoke.klang.apps.common.builtinsongs

import io.peekandpoke.klang.apps.common.BuiltInSongs
import io.peekandpoke.klang.apps.common.Song

/**
 * The guitars' sound check (KLANG-00499): no song, a bench. The rhythm rig of Der Schmetterling plays a held power
 * chord, the same in halftones down to C, palm-muted riffs and a twin lead, with one switch per thing to compare.
 */
internal val soundcheckSong = Song(
    id = "${BuiltInSongs.PREFIX}-soundcheck",
    title = "Soundcheck: Gitarren",
    rpm = 40.0,
    icon = "guitar",
    code = """import * from "stdlib"
import * from "sprudel"

// Sound check for the guitars (KLANG-00499): the rhythm rig of Der Schmetterling, played alone, to find out what in it
// works and what does not. Turn ONE switch, listen again.

let part    =    0    // 0 .. all parts in a row | 1 .. held chord | 2 .. halftones down | 3 .. chugs | 4 .. gallop | 5 .. twin lead | 6 .. lead over chugs
let tuning  =    0    // 0 .. E | -1 .. D# | -2 .. D | -3 .. C# | -4 .. C
let strings =   13    // 13 .. the band today: every note a chorus of 13 detuned saws | 1 .. one string
let spread  = 0.10    // How far the strings of one note are detuned: 0.10 the band today | 0.02 .. a string's own two ways of swinging
let dark    =    0    // 0 .. the band today: the same cutoff in Hz for every note | 6 .. a ringing note keeps 6 harmonics (more at the pick), the amp makes the top
let source  =    0    // 0 .. the band today: a saw | 1 .. a plucked string (Karplus-Strong). A SKETCH: thin and quiet, not tuned
let amps    =    1    // 1 .. the band today: both guitars through ONE amp | 2 .. an amp for each guitar
let rig     =    0    // 0 .. the band's rig: screamer, high gain, push-pull, 4x12 | 1 .. plain: two gain stages, two lowpasses | 2 .. the HM-2 into a clean amp
let takes   =    1    // 1 .. the band today: each guitar played once | 2 .. each played twice, the second take through an amp of its own (four takes)
let second  =    0    // The rig of the second take: 0, 1 or 2 as above (the early In Flames recipe: rig = 0, takes = 2, second = 2)
let under   = 0.70    // How loud the second take is against the first
let hit     = 0.75    // How hard the amp is hit
let room    = 0.25    // The room around the guitars: 0.25 as in Der Schmetterling | 0 .. dry
let drums   =    1    // 1 .. a plain beat under the riffs | 0 .. the guitars alone
let snareHz =  220    // Where the rig makes room for the snare (the band's snareCut)

// THE RIG: copied from Der Schmetterling as it was on 2026-11-28  -------------------------------------------------------------------------------------------

// Guitar rig - Pickups  --------------------------------------------------------------------------------------------------------------------------------------

// Simplest pickup ... direct passthrough
let pickupStock = Ign.fn(x => x)

// Single coil at the bridge: a high, sharp resonance, thin and bright, low output.
let pickupSingle = Ign.fn(x => x
  .lowpass(4750, 3.1)                              // the peak, up high and narrow
  .mul(1.0))                                       // low output, the amp stays cleaner

// Humbucker at the bridge: a lower, broader resonance, fat and dark, hot output that pushes the amp harder.
let pickupHumbucker = Ign.fn(x => x
  .lowpass(3300, 2.1)                              // the peak, low and wide
  .mul(1.2))                                       // hot output

// Humbucker at the neck: darker still, and the neck position cancels the 4th harmonic (the hollow, woody tell).
let pickupNeck = Ign.fn(x => x
  .lowpass(3500, 1.4)
  .notch(freq = Ign.freq().mul(4), q = 2.0)        // the neck sits a quarter along the string
  .mul(1.2))

// Guitar rig - Pedals  ---------------------------------------------------------------------------------------------------------------------------------------

// Simplest pedal ... direct passthrough
let pedalStock = Kat.fn(x => x)

// Screamer: only the mids go through the clipper, the clean signal goes around it: the mid hump over a clean bass.
let pedalScreamer = Kat.fn(x => x.parallel(
    clean => clean,
    dirt => dirt
      .highpass(220)
      .distort(0.15, "soft")
      .lowpass(6500, 1.8) // the tone knob, half way
      .mul(0.55)  // the clipper only ever sees the mids, the clean bass carries, both aligned
  )
  .mul(0.55))                                       // level

// Fuzz: everything clips, hard and lopsided, splatty.
let pedalFuzz = Kat.fn(x => x
  .distort(0.70, "asym")
  .lowpass(4500)
  .mul(0.28))                                      // level

// Treble booster: cuts the bass and pushes the rest into the preamp. The classic bright crunch.
let pedalBoost = Kat.fn(x => x.parallel(
  clean => clean,
  dirt => dirt.highpass(600).mul(1.2)
).mul(0.65))

// Guitar rig - Pre-Amps  -------------------------------------------------------------------------------------------------------------------------------------

let preampStock = Kat.fn(x => x
  .distort(0.20, "tube").highpass(100)
  .distort(0.50, "soft").highpass(100))

// Clean: one lightly driven tube stage and a bright cap that lets the top through.
let preampClean = Kat.fn(x => x
  .distort(0.12, "tube")
  .highpass(80)
  .eq(e => e.band(freq = 3500, q = 0.7, db = 2.0)) // the bright cap
  .mul(3.5))                                       // volume

// Crunch: two tube stages, coupled loosely so the bass goes along and the clipping stays round.
let preampCrunch = Kat.fn(x => x
  .highpass(80)
  .distort(0.35, "tube").highpass(80)
  .distort(0.18, "asym").highpass(100)
  .lowpass(5200)
  .mul(0.62))                                       // volume

// High gain: tighten the bass BEFORE it clips, three cascaded stages, the last one hard, then tame the fizz.
let preampHighGain = Kat.fn(x => x
  .highpass(80)                                    // tight: no bass into the gain stages
  .distort(0.10, "tube").highpass(80)
  .distort(0.15, "softsat").highpass(100)
  .distort(0.75, "soft")
  .lowpass(5200)                                   // the fizz
  .mul(0.75))                                      // volume

// Guitar rig - Power Amps  -----------------------------------------------------------------------------------------------------------------------------------

// Power amps: the last saturating stage. Tells: symmetric or not, and the presence bump. The last mul is the master.
let powerStock = Kat.fn(x => x.drive(0.3))

// Push-pull (class AB): symmetric clip, odd harmonics, and presence: the top opens up as it works.
let powerPushPull = Kat.fn(x => x
  .distort(0.25, "soft")
  .eq(e => e.band(freq = 4000, q = 0.7, db = 2.0)) // presence
  .mul(1.6))                                       // master

// Class A: a lopsided clip, even harmonics, the chime.
let powerClassA = Kat.fn(x => x
  .distort(0.25, "asym")
  .mul(1.3))                                       // master

// Guitar rig - Cabinets  -------------------------------------------------------------------------------------------------------------------------------------
// the linear half of the amp. All of these are static and linear.

// Two plain lowpasses at 5 kHz, the cab the guitar had before the cabs existed.
let cabStock = Kat.fn(x => x.lowpass(5000).lowpass(5000))

// 4x12 closed back: the air in the sealed box thumps, the speaker barks in the upper mids, and above 5 kHz there is a wall.
let cab4x12 = Kat.fn(x => x
  .eq(e => e
    .band(freq =  120, q = 0.7, db =  2.80)        // thump: closed-back box resonance
    .band(freq =  900, q = 0.7, db =  3.40)        // roar:  low mids
    .band(freq = 2700, q = 1.2, db =  1.60)        // bark:  the upper-mid speaker peak
  )
  .lowpass(5000, 0.707, x => x.passes(3))          // the wall: 36 dB/oct, the fizz is gone
  .highpass(100, 0.707, x => x.passes(2)))

// 1x12 open back: the open back cancels the bass, the top chimes and rolls off late and soft.
let cab1x12 = Kat.fn(x => x
  .highpass(120, 0.707, x => x.passes(2))          // open back: no low end below the box
  .eq(e => e
    .band(freq = 3200, q = 1.0, db = 3.0)          // chime: broad upper presence
  )
  .lowpass(6500, 0.707, x => x.passes(2)))         // soft, late roll-off, some air stays

// Small combo: a tiny speaker in a tiny box. No bass, a boxy honk, and the highs die early.
let cabCombo = Kat.fn(x => x
  .highpass(160, 0.707, x => x.passes(2))          // small speaker: nothing down low
  .eq(e => e
    .band(freq = 750, q = 1.4, db = 4.0)           // honk: the boxy midrange
  )
  .lowpass(3800, 0.707, x => x.passes(2)))         // early roll-off

// Let the snare cut through: a stage of its own, between the power amp and the cab.
let snareCut = Kat.fn(x => x
  .eq(e => e
    .band(freq = snareHz, q = 3.0, db = -4)        // notch the snare
  ))

// The Mircophone for the guitar: from rig level to mix level, the last stage of the amp. Was guitarShape.
let ampLevel = Kat.fn(x => x.mul(0.18).parallel(c => c, c => c.shape("soft")))

// Guitar  ----------------------------------------------------------------------------------------------------------------------------------------------------

// The string, the pregain and the envelope, then the pickup: the voice ends there, the amp is the guitarist's cylinder.
let makeGuitar = (pickup) => {

  // --- Overridable params ---------------------------------------------------------------------------------------
  let pVoices     = Ign.slot.voices
  let pSpread     = Ign.slot.spread
  let pAnalog     = Ign.slot.analog

  // Sound knobs
  let pBrightness = Ign.param("brightness", 5500.000, "Pre-distortion lowpass cutoff in Hz")
 
  // ADSR
  let pAttack     = Ign.param("attack",       0.005, "Attack")
  let pDecay      = Ign.param("decay",        1.000, "Decay")
  let pSustain    = Ign.param("sustain",      0.000, "sustain")
  let pRelease    = Ign.param("release",      0.012, "Release")
  // --------------------------------------------------------------------------------------------------------------

  let saw = Ign.supersaw(x => x.voices(pVoices).spread(pSpread)
    // enable the phase-pool for consistent onsets and fundamentals
    .phasePool(on = 1, kMin = 0.65, kMax = 0.95, warmup = 0, selection = "normal")
    // character knobs, plain scalars on the supersaw builder
    .spreadPower(1.0).sideAtten(0.5).gainJitter(0.25).centerJitter(0.15)
    // analog settings
    .analog(pAnalog).analogSpread(1.0)
  )
 
  // The other source: a string model, picked near the bridge. Its noise pluck is as strong in every partial, so it
  // comes out thin, with little fundamental, and it is quieter than the saw: a sketch, not a match.
  let pluck = Ign.superpluck(x => x.voices(pVoices).spread(pSpread)
    .feedback(0.999).brightness(0.50).pickPosition(0.13)
    .analog(pAnalog).analogSpread(1.0)
  ).mul(2.50)

  let raw = (source == 0 ? saw : pluck).mul(Ign.slot.pregain)
    // Pre-distortion: sweeping lowpass adds dynamic character
    .lowpass(Ign.sine(0.50).plus(1).times(1000).plus(pBrightness), 1.50)            

  // The sound check's own: the cutoff follows the note. Open by 4 kHz at the pick, closed to `dark` harmonics in 0.25 s
  let toned = dark > 0
    ? raw.lowpass(freq = Ign.freq().times(dark).add(Ign.constant(4000).adsr(0.001, 0.25, 0.0, 0.05)), q = 0.7)
    : raw

  let signal = toned
    // Simulate plucked string
    .pitchEnvelope(0.2, x => x.adsr(pAttack.div(5), 0.100, 0, 0))
    //.lowpass(freq = Ign.freq().times(4).add(Ign.constant(5000).adsr(pAttack, 1.0, 0.0, 0.050)), q = 0.7)
    // noise burst
    .plus(Ign.pinknoise().adsr(pAttack.mul(5), pDecay, pSustain, pRelease).highpass(2000).mul(0.05))
    //.plus(Ign.crackle(1.3).highpass(1200).adsr(0.003, 0.001, 0.0, 0.05).mul(1.5))
    // the string - lowpass adsr for the string sound and adsr for the string
    .adsr(pAttack, pDecay, pSustain, pRelease, e => e.curves("exp", "exp", "exp"))
           
  // the string through the pickup. No note-following highpass after the cab: the preamp tightens the bass at a fixed
  // frequency, and a filter that moves with every note gave every note the same shape, which the ear reads as
  // synthetic (2026-09-14)
  return pickup(signal)
    // sprudel classic
    .classic()
}

let guitar       = makeGuitar(pickupHumbucker)
let guitarMelody = makeGuitar(pickupSingle)

// THE SOUND CHECK  -------------------------------------------------------------------------------------------------------------------------------------------

// The amp: the band's stages, or the plain ones (the level of the plain rig matched to the band's by measurement).
let bandStages  = Kat.fn(x => x.serial(pedalScreamer, preampHighGain, powerPushPull, snareCut, cab4x12, ampLevel))
let plainStages = Kat.fn(x => x.serial(preampStock, cabStock, ampLevel).mul(2.80))


// The HM-2 kind of pedal, everything on full, into the clean channel: a hard clipper, then its two tone knobs, a hump
// down low and a double hump in the upper mids. The humps' places and heights are from memory of the pedal's
// circuit, NOT from a source, and not tuned by ear: a start to turn.
let pedalHM2 = Kat.fn(x => x
  .highpass(120)
  .distort(0.85, "hard")
  .eq(e => e
    .band(freq =   90, q = 1.0, db =  9.0)         // "color mix L" on full
    .band(freq =  960, q = 1.6, db = 10.0)         // "color mix H" on full: the chainsaw
    .band(freq = 1300, q = 2.0, db =  8.0)
  )
  .mul(0.10))                                      // level

let hm2Stages = Kat.fn(x => x.serial(pedalHM2, preampClean, powerPushPull, cab4x12, ampLevel).mul(1.00))

let stagesOf = r => r == 0 ? bandStages : (r == 1 ? plainStages : hm2Stages)

let makeAmp = r => Katalyst(k => k
  .oversampleAtLeast(8, x => x.serial(stagesOf(r)))
  .mul(0.220)
  .classic())

// A guitarist's cylinder, as the rhythm bus of Der Schmetterling. With one amp both guitars share cylinder 2.
let makeBus = (cyl, r, level) => (x => x.cylinder(cyl).katalyst(makeAmp(r))
  .gain(hit)
  .body(material = "maple", wet = 0.15)
  .compressor(threshold = -14.9, ratio = 4, knee = 6, attack = 0.001, release = beats(0.1))
  .katp("gain.gain", 0.32 * level))

let leftBus   = makeBus(2, rig, 1.0)
let rightBus  = makeBus(amps == 1 ? 2 : 3, rig, 1.0)
// The second takes: always an amp each, a little further in
let leftBus2  = makeBus(4, second, under)
let rightBus2 = makeBus(5, second, under)

// One guitar: the string as the band plays it, ringing.
let string = (notes, seed) => notes
  .sound(guitar).adsrOff().unison(voices = strings, spread = spread)
  .pregain(0.8)
  .ignp("attack", perlin(0.005, 0.006).seed(seed))
  .ignp("decay", 5.0)
  .clip(0.97)

// Palm mute, by a pattern of 1 (the hand lies on the bridge) and 0 (open): muted, the string loses its top and dies
// in 0.15 s. A first sketch from the two knobs the string has; a real palm mute is its own task.
let palm = (x, pm) => x
  .ignp("brightness", pm.mul(-5100).add(5500))
  .ignp("decay", pm.mul(-4.85).add(5.0))

// A second take is the same notes played again: its own attack, and never quite in time with the first
let again = (notes, seed) => string(notes, seed).late(perlin(0.002, 0.012).seed(seed))

let left  = (notes) => takes == 1
  ? string(notes, 2).pan(0.10).apply(leftBus)
  : stack(string(notes, 2).pan(0.10).apply(leftBus), again(notes, 12).pan(0.25).apply(leftBus2))
let right = (notes) => takes == 1
  ? string(notes, 3).pan(0.90).apply(rightBus)
  : stack(string(notes, 3).pan(0.90).apply(rightBus), again(notes, 13).pan(0.75).apply(rightBus2))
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
  , // Master: a plain one. Level and limiter as Der Schmetterling's, without its reverb and its glue on the mids.
  master(Katalyst(k => k
    .mul(3.76)
    .limiter(threshold = -3.0, ratio = 20.0, knee = 2.0, attack = 0.005 , release = 0.10, lookahead = 0.005)
  ))
)

    """,
)
