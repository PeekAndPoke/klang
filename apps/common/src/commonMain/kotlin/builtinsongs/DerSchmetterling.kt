/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

@file:Suppress("unused")

package io.peekandpoke.klang.apps.common.builtinsongs

import io.peekandpoke.klang.apps.common.BuiltInSongs
import io.peekandpoke.klang.apps.common.Song

internal val derSchmetterlingSong = Song(
    id = "${BuiltInSongs.PREFIX}-der-schmetterling",
    title = "Der Schmetterling",
    rpm = 35.5,
    icon = "bug",
    code = """import * from "stdlib"
import * from "sprudel"

// Song Status: Upcoming Garage Band ...

let feel          =   10    // 0.0 .. guitar | 100.0 .. rave | 200.0 .. hyper
let transposition =   -2    // -1 .. D# | 0 .. E | 1 .. F
let drunk         =  0.8    // How many liters of beers did each band member have?
let snareHz       =  265    // Where does the snare cut through?
let kickLevel     = 1.05    // How loud is the kick?
let snareMetal    = 0.95    // How much "peng" does the snare have? 0 is none, 1.3 stuck out far too much
let hatsLevel     = 0.25    // How loud are the hats?

// INSTRUMENTS: the guitar rig, the guitars, the bass, the marimba, the trumpet, the drums  -------------------------------------------------------------------

// Guitar rig - Pickups  --------------------------------------------------------------------------------------------------------------------------------------

// Simplest pickup ... direct passthrough
let pickupStock = Ign.fn(x => x)

// Single coil at the bridge: a high, sharp resonance, thin and bright, low output.
let pickupSingle = Ign.fn(x => x
  .lowpass(4700, 1.70)                              // the peak, up high and narrow
  .mul(1.0))                                       // low output, the amp stays cleaner

// Humbucker at the bridge: a lower, broader resonance, fat and dark, hot output that pushes the amp harder.
let pickupHumbucker = Ign.fn(x => x
  .lowpass(3000, 1.40)                              // the peak, low and wide
  .mul(1.0))                                       // hot output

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
      .highpass(200)
      .distort(0.15, "hard")
      // .lowpass(4000, 1.0) // the tone knob, half way
      .mul(0.65)  // the clipper only ever sees the mids, the clean bass carries, both aligned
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
  dirt => dirt.highpass(720).mul(1.75)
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
  .highpass(100)
  .distort(0.25, "tube").highpass(80)
  .distort(0.22, "asym").highpass(80)
  .mul(0.62))                                       // volume

// High gain: tighten the bass BEFORE it clips, three cascaded stages, the last one hard, then tame the fizz.
let preampHighGain = Kat.fn(x => x
  .mul(0.9)
  .highpass(80)                                    // tight: no bass into the gain stages
  .distort(0.30, "tube").highpass(80)
  .distort(0.10, "soft").highpass(80)
  .distort(0.45, "hard")
  .mul(0.80))                                      // volume

// Guitar rig - Power Amps  -----------------------------------------------------------------------------------------------------------------------------------

// Power amps: the last saturating stage. Tells: symmetric or not, and the presence bump. The last mul is the master.
let powerStock = Kat.fn(x => x.drive(0.3))

// Push-pull (class AB): symmetric clip, odd harmonics, and presence: the top opens up as it works.
let powerPushPull = Kat.fn(x => x
  .distort(0.25, "soft")
  // .eq(e => e.tap(freq = 3200, q = 1.0, gain = 0.1)) // presence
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
    .band(freq =  120, q = 0.7, db =   2.80)        // thump: closed-back box resonance
    .band(freq =  320, q = 0.7, db =   2.50)        // roar:  low mids
    .band(freq =  800, q = 0.7, db =   2.20)        // roar:  low mids
    .band(freq = 1000, q = 0.7, db =  -1.20)        // roar:  low mids
    .band(freq = 2700, q = 1.0, db =   3.10)        // bark:  the upper-mid speaker peak
  )
  .lowpass(5000, 0.707, x => x.passes(2))          // the wall: 36 dB/oct, the fizz is gone
  .highpass(100, 0.707, x => x.passes(1))
)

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

// Guitar  ----------------------------------------------------------------------------------------------------------------------------------------------------

// The string, the pregain and the envelope, then the pickup: the voice ends there, the amp is the guitarist's cylinder.
let makeGuitar = (pickup) => {

  // --- Overridable params ---------------------------------------------------------------------------------------
  let pVoices     = Ign.slot.voices
  let pSpread     = Ign.slot.spread
  let pAnalog     = Ign.slot.analog

  // Sound knobs
  let pBrightness = Ign.param("brightness", 3800.000, "Pre-distortion lowpass cutoff in Hz")
 
  // ADSR
  let pAttack     = Ign.param("attack",       0.005, "Attack")
  let pDecay      = Ign.param("decay",        1.000, "Decay")
  let pSustain    = Ign.param("sustain",      0.000, "sustain")
  let pRelease    = Ign.param("release",      0.012, "Release")
  // --------------------------------------------------------------------------------------------------------------

  let saw = Ign.supersaw(x => x.voices(pVoices).spread(pSpread)
    // enable the phase-pool for consistent onsets and fundamentals
    .phasePool(on = 1, kMin = 0.65, kMax = 0.85, warmup = 0, selection = "normal")
    // character knobs, plain scalars on the supersaw builder
    .spreadPower(1.5).sideAtten(0.2).gainJitter(0.2).centerJitter(0.50)
    // analog settings
    .analog(pAnalog).analogSpread(0.01)
  )
 
  let signal = saw
    // Simulate plucked string
    .pitchEnvelope(0.25, x => x.adsr(0.001, 0.100, 0, 0))
    // noise burst
    .plus(Ign.crackle(1.3).highpass(3500).adsr(pAttack, 0.015, 0.0, 0.05).mul(1.15))
    // the string - lowpass adsr for the string sound and adsr for the string
    .adsr(pAttack, pDecay, pSustain, pRelease, e => e.curves("exp", "exp", "exp"))
    // Pre-distortion: sweeping lowpass adds dynamic character
    .lowpass(Ign.freq().mul(2.pow(10)).adsr(0.0, pDecay, 0.5, pRelease), 0.7)
           
  // the string through the pickup. No note-following highpass after the cab: the preamp tightens the bass at a fixed
  // frequency, and a filter that moves with every note gave every note the same shape, which the ear reads as
  // synthetic (2026-09-14)
  return pickup(signal.mul(Ign.slot.pregain))
    // sprudel classic
    .classic()
}

let guitar       = makeGuitar(pickupHumbucker)
let guitarMelody = makeGuitar(pickupSingle)

// Bass — sub sine + parallel saturated grind, mud band filtered out between them  ----------------------------------------------------------------------------

// The bass: a sub sine for the weight, sine harmonics for small speakers, and a crack on every hit (2026-11-27; the
// maintainer: "the bass-guitar could use a e-bass crack on every hit"). A plucked string's high partials die long
// before its fundamental, and the string slaps the frets at the hit. `ignp("sub", ...)`, `ignp("harmonics", ...)` and
// `ignp("crack", ...)` set how much of each, 1 by default. Measured against the bass before it (the same, without the
// crack): as loud, the same below 500 Hz, 1.5 to 4 kHz from -76 to -38 dB.
let bassCrack = (() => {

  // --- Overridable params ----------------------------------------------------------------------
  let pAnalog  = Ign.slot.analog
  let pSub     = Ign.param("sub",         1.00, "Sub Volume")
  let pHarm    = Ign.param("harmonics",   1.00, "Harmonics Volume")
  let pCrack   = Ign.param("crack",       0.20, "Crack Volume")
  // ----------------------------------------------------------------------------------------------

  // Sub: a bare sine. No filter: a sine has no harmonics to remove. This is the weight,
  // and it lives at 36 to 70 Hz where nothing else in the mix is.
  let sub = Ign.sine(x => x.analog(pAnalog)).mul(pSub)

  // Harmonics: sine partials at 2f .. 6f, gain 1/n, the fundamental left to the sub above. On the
  // low E that is 82 to 328 Hz, the band a small speaker can play and the ear folds back into 41 Hz.
  let harmonics = Ign.sine(x => x.harmonics(7, 0.85).fundamental(0).analog(pAnalog).analogSpread(0.05)).mul(pHarm)

  // the pluck: the string's upper partials, bright at the hit and gone in 60 ms (a saw, its low end left to the above)
  let pluck = Ign.saw(x => x.analog(pAnalog)).highpass(400).lowpass(5000, 0.7).adsr(0.001, 0.150, 0.0, 0.02).mul(0.5)

  // the clank: the string slapping the frets, a 10 ms click around 2.4 kHz
  let clank = Ign.pinknoise()
    // .bandpass(Ign.freq(), 0.7)
    .adsr(0.0005, 0.500, 0.0, 0.005).mul(Ign.tri(Ign.freq())).mul(pCrack)

  return sub.plus(harmonics).plus(pluck).plus(clank)
    .mul(0.35)
    .classic()
})()

// Marimba  ---------------------------------------------------------------------------------------------------------------------------------------------------

// Marimba: a wooden bar with three tuned modes (1 : 4 : 10). The upper two are gone within 100 ms, so the pitch is
// stated at the hit and only the fundamental rings on, longer on low bars. A mallet thump, and the resonator tube
// under the bar in which the thump rings at the fundamental. Its energy sits at 250 to 650 Hz, under the guitar wall.
let marimba = (() => {
  let pAnalog = Ign.slot.analog
  let ring = Ign.constant(300).div(Ign.freq())                                                            // seconds: 1.2 s on e4, 0.6 s on e5
  let f1  = Ign.sine(x => x.analog(pAnalog)).adsr(0.001, ring, 0.0, 0.40)
  let f4  = Ign.sine(Ign.freq().mul(4.05), x => x.analog(pAnalog)).adsr(0.001, 0.12, 0.0, 0.10).mul(0.35)
  let f10 = Ign.sine(Ign.freq().mul(10.075), x => x.analog(pAnalog)).adsr(0.001, 0.08, 0.0, 0.05).mul(0.25)
  let f12 = Ign.sine(Ign.freq().mul(12.025), x => x.analog(pAnalog)).adsr(0.001, 0.05, 0.0, 0.05).mul(0.15)
  let mallet = Ign.pinknoise().adsr(0.0005, 0.010, 0.0, 0.010).lowpass(2500).mul(9.0)                     // yarn head: a thump, not a click                    
 
  return f1.plus(f4).plus(f10).plus(f12).plus(mallet)
    .adsr(0.010, 1.0, 0.0, 0.5).mul(0.1)
    .distort(0.40, "softsat")
    .eq(e => e
      .band(freq = Ign.freq(), q = 30.0, db = 9) // the resonator tube
    )
    .mul(0.70)
    .classic()
})()

// Trumpet  ---------------------------------------------------------------------------------------------------------------------------------------------------

// Trumpet 2: a blown trumpet (chest, late blare, breath, growl), next to the first one for comparing by ear
let trumpet2 = (() => {
  let pAnalog = Ign.slot.analog.add(60)

  // the chest: the note itself and its first harmonics, there from the start
  let low = Ign.sine(x => x.harmonics(3, 0.9).analog(pAnalog).analogSpread(0.2))
    .adsr(0.030, 0.30, 0.80, 0.12)

  // the blare: harmonics 5f .. 12f, arriving later than the chest
  let high = Ign.sine(x => x.fundamental(0)
      .partial(5, 0.28).partial(6, 0.24).partial(7, 0.21).partial(8, 0.19)
      .partial(9, 0.17).partial(10, 0.16).partial(11, 0.15).partial(12, 0.14)
      .analog(pAnalog).analogSpread(0.2))
    .adsr(0.070, 0.40, 0.65, 0.08).mul(1.4)

  // the breath: a burst of air at the onset, then quiet under the note
  let breath = Ign.whitenoise().bandpass(1800, 0.8).adsr(0.005, 0.060, 0.12, 0.05).mul(0.5)

  return low.plus(high)
    .pitchEnvelope(-0.5, x => x.adsr(0.005, 0.040, 0, 0))              // the scoop into the note
    .tremolo(30, 0.40)                                                 // the growl from the throat
    .oversampleAtLeast(4, y => y
      .distort(0.30, "asym")                                           // the lips: one-sided, before the bell
      .distort(0.30, "soft")                                           // the lips: one-sided, before the bell
      .coarse(3)
      .plus(breath)
    )
    .eq(e => e.band(1200, 1.2, 4.0).band(2800, 1.5, 3.0))            // the bell's two peaks
    .mul(0.32)
    .classic()
})()

// Metal kick  ------------------------------------------------------------------------------------------------------------------------------------------------

// The deep kick (2026-11-27; the maintainer: "less mud than in Schmetterling but an audible 'whoom'
// deep kick"). Four tells:
//   - the whoom: the body glides down a fourth over a third of a second, and rings half a second (the kick before it: 0.35 s)
//   - its octave, quieter and shorter, so small speakers hear the pitch, still under the mud band
//   - the punch: an octave drop in 15 ms from under the mud band, clean (the kick before it drove its body hard: overtones
//     in the mud)
//   - the crack: the beater on the batter head, a short noise tick around 2.6 kHz
// Measured against the kick before it at the same gain: as loud, 2 dB less from 150 Hz up, 0.4 dB more below.
let metalKickDeep = (() => {
  // the whoom: the body glides down a fourth over a third of a second; a slow drop is what the ear hears as the boom
  let glide = x => x.adsr(0.0001, 0.10, 0, 0)
  let whoom = Ign.sine().pitchEnvelope(5, glide).adsr(0.001, 0.20, 0.0, 0.05)
  // its octave, quieter and shorter: the pitch on small speakers, still under the mud band (74 to 100 Hz on d1)
  let octave = Ign.sine(Ign.freq().mul(2)).pitchEnvelope(5, glide).adsr(0.001, 0.20, 0.0, 0.05).mul(0.5)
  // the punch: a short, fast drop of an octave, from under the mud band (74 Hz on d1); clean, a drive here is mud
  let punch = Ign.sine().pitchEnvelope(12, x => x.adsr(0.0001, 0.040, 0, 0)).adsr(0.0005, 0.03, 0.0, 0.01).mul(1.0)
  let crack = Ign.whitenoise().bandpass(2600, 0.8).adsr(0.0003, 0.045, 0.0, 0.02).mul(1.5)
  
  return whoom.plus(octave).plus(punch)
    .distort(0.1, "soft")
    .plus(crack)
    .mul(0.14)                                     // level: as loud as the kick before it at the same gain
    .classic()
})()

// The kick that is heard (2026-12-29, KLANG-00571, picked by ear against others at the same loudness). The one above played the
// bass's lowest note, 13 dB of peak under the snare, and was close to absent from the mix. This one leaves 35 Hz to the
// bass, plays the fifth above it (52 Hz) and ducks the bass for a moment (bass_arrange):
//   - the body: a drop of an octave and a fifth in 50 ms, then a round ring of a third of a second
//   - the knock: its octave, short, so small speakers hear the hit
//   - the beater: a tick of noise around 3.6 kHz and a falling chirp
let metalKickPunch = (() => {
  let body  = Ign.sine().pitchEnvelope(19, x => x.adsr(0.0001, 0.05, 0, 0)).adsr(0.0005, 0.30, 0.0, 0.03).mul(0.80)
  let knock = Ign.sine(Ign.freq().mul(2)).pitchEnvelope(12, x => x.adsr(0.0001, 0.020, 0, 0)).adsr(0.0005, 0.07, 0.0, 0.02).mul(0.40)
  let click = Ign.whitenoise().bandpass(3600, 0.9).adsr(0.0002, 0.012, 0.0, 0.004).mul(1.6)
  let tick  = Ign.sine(3200).pitchEnvelope(-12, x => x.adsr(0.0001, 0.006, 0, 0)).adsr(0.0002, 0.010, 0.0, 0.003).mul(0.4)

  return body.plus(knock)
    .distort(0.10, "soft")
    .plus(click).plus(tick)
    .mul(0.14)
    .classic()
})()

// Metal snare  -----------------------------------------------------------------------------------------------------------------------------------------------

// Force first, then the crack. The mix is flat from 125 Hz to 4 kHz and 10 to 20 dB quieter above 5 kHz, where the guitar
// cab's wall holds. The "sd" sample had no crack (its wires came in after 15 ms) and its body sat at 159 Hz, on the
// guitars' thump. Four tells:
//   - the crack: the stick on the batter head, broadband noise above 1.5 kHz
//   - the body: the head at snareHz (played with .freq), two octaves up at the hit and down in 12 ms, a deeper sine at 0.75 times
//     it, the thud (a cluster of sines from 175 to 900 Hz) and the shell (noise around 800 Hz), and the two membrane modes at 1.59 and
//     2.14 times the head. A lone sine sat in one third-octave band and sounded thin, a "pick" (2026-09-28); the "sd"
//     sample spread its body over 160 to 250 Hz and had 5 to 10 dB more between 400 Hz and 1 kHz
//   - the wires: noise that buzzes at the head's frequency, because the wires slap the bottom head on every cycle; they
//     swell in over 4 ms, once the head moves
//   - the metal: eight inharmonic tones from 1.4 to 5.5 kHz, short, their pitch still. The "peng" (2026-12-29, KLANG-00571):
//     a drop of 45 ms was a "boing", five tones from 0.9 to 3 kHz a cowbell, longer wires an 80s pop snare
// A sine and clean noise alone is the 80s drum machine snare (too clean, 2026-09-28). No ring after 150 ms: the sample's
// tail was under the mix in every band, level that nobody heard as snare.
let metalSnare = (() => {
  let crack = Ign.whitenoise().highpass(1500).adsr(0.0002, 0.040, 0.0, 0.003).mul(3.0)
  // the body: the head, thrown two octaves up by the hit, a deeper sine under it, the thud of the stick driving the whole drum
  // (a dense cluster, not a tone, kept above 170 Hz and out of the mud band), and the shell around 800 Hz
  let snap  = x => x.adsr(0.0003, 0.012, 0, 0)   // too fast to follow: slower, the ear hears it glide
  let head  = Ign.sine().pitchEnvelope(24, snap).adsr(0.0005, 0.15, 0.0, 0.03).mul(3.0)
  let deep  = Ign.sine(Ign.freq().mul(0.75)).pitchEnvelope(24, snap).adsr(0.0005, 0.080, 0.0, 0.02).mul(2.5)
  // The thud: 13 inharmonic partials from 0.66 to 3.4 times the head, a little over two semitones apart, weighted to the spectrum of
  // the pink noise band it replaces (2026-09-30). The noise band was about 230 Hz wide and 50 ms long, so every hit rolled
  // new dice: 6 dB of hit-to-hit loudness, 7.5 dB of peak. The cluster is the same on every hit. The phases of 0.5 are the
  // flipped start phases: all at 0, the partials rise together and the hit spikes 20 dB over its level; this pattern, the
  // calmest of all 8192, leaves 12 dB, less than the noise had. One sine with 13 partials since 2026-10-10: the same
  // sound as 13 sines, about a quarter of the memory per hit.
  let thud  = Ign.sine(x => x.fundamental(0)
      .partial(0.6571, 0.520)
      .partial(0.7571, 0.676)
      .partial(0.8714, 0.652, 0.5)
      .partial(0.9476, 0.826)
      .partial(1.0857, 0.938)
      .partial(1.2524, 1.000, 0.5)
      .partial(1.4333, 0.839)
      .partial(1.6524, 0.746)
      .partial(1.8952, 0.692, 0.5)
      .partial(2.1952, 0.591, 0.5)
      .partial(2.5333, 0.494)
      .partial(2.9381, 0.474)
      .partial(3.3905, 0.358, 0.5)
    ).adsr(0.0005, 0.050, 0.0, 0.02).mul(1.245)
  let shell = Ign.whitenoise().bandpass(800, 0.7).adsr(0.0005, 0.050, 0.0, 0.02).mul(2.0)
  let m2    = Ign.sine(Ign.freq().mul(1.59)).adsr(0.0005, 0.035, 0.0, 0.02).mul(0.8)
  let m3    = Ign.sine(Ign.freq().mul(2.14)).adsr(0.0005, 0.020, 0.0, 0.02).mul(0.8)
  let wires = Ign.whitenoise().times(Ign.sine().mul(0.8).plus(1.0))   // the buzz: noise that rises and falls with the head
    .bandpass(6000, 0.6).adsr(0.004, 0.11, 0.0, 0.03).mul(1.9)

  let metal = Ign.sine(x => x.fundamental(0)
      .partial(5.33, 0.8)
      .partial(6.43, 1.0, 0.5)
      .partial(7.9, 1.0)
      .partial(9.69, 0.9, 0.5)
      .partial(11.58, 0.8)
      .partial(14.21, 0.7, 0.5)
      .partial(17.2, 0.55)
      .partial(20.87, 0.4, 0.5)
    ).adsr(0.0003, 0.06, 0.0, 0.03).mul(snareMetal)

  let drum = head.plus(deep).plus(thud).plus(shell).plus(m2).plus(m3).plus(wires).plus(metal)

  // The preamp: every part peaks in the same millisecond, so the hit stood 25 dB over the snare's loudness and every
  // master limiter worked on the snare alone. A soft clip rounds that first peak and leaves the body as it was: 6 dB less
  // peak at the same loudness (2026-09-30).
  return drum.plus(crack)
    .mul(0.3)
    .shape("soft")
    .mul(2.0578)         // level: by ear against the kick and the band (2026-12-29)
    .classic()
})()

// KATALYSTS: the amps and the desks, and the cylinders they sit on  ------------------------------------------------------------------------------------------

// Amps  ------------------------------------------------------------------------------------------------------------------------------------------------------

// The amps: the stages after the pickup, in signal order. A/B one stage at a time:
//   pickup: pickupStock | pickupSingle  | pickupHumbucker | pickupNeck      (in the voice: makeGuitar)
//   pedal:  pedalStock  | pedalScreamer | pedalFuzz       | pedalBoost
//   preamp: preampStock | preampClean   | preampCrunch    | preampHighGain
//   power:  powerStock  | powerPushPull | powerClassA
//   cab:    cabStock    | cab4x12       | cab1x12         | cabCombo
// Two guitarists, two amps: the rhythm amp for guitars 2 and 3 (hard left and right), the melody amp for guitar 1 in the
// centre. On one rig the humbucker, the screamer and the cab all peak near 2.6 kHz; three guitars on it pile up there.
let rhythmStages = Kat.fn(x => x.serial(pedalScreamer, preampHighGain, powerStock, cab4x12))
let melodyStages = Kat.fn(x => x.serial(pedalBoost, preampCrunch, powerPushPull, cab4x12))

// One amp: the stages in one 4x region, the voice gain of the rig per note as its level, then the cylinder's usual
// strip (body, reverb, compressor, fader), so the patterns' body, reverb, compressor and katp("gain.gain") still land.
let makeAmp = (stages, level) => Katalyst(k => k
  .oversampleAtLeast(8, r => r
    .plus(Kat.whitenoise().mul(0.002).mul(Kat.level()))   // the first tube's hiss: the gain stages make it loud
    .serial(stages)
  )
  .mul(level)
  .classic())

let rhythmAmp = makeAmp(rhythmStages, 0.180)     
let melodyAmp = makeAmp(melodyStages, 0.180)     

// Desks  -----------------------------------------------------------------------------------------------------------------------------------------------------

// The hats' own desk on their cylinder, as a rock mixer treats hats and cymbals (2026-11-27): their brightness lies at
// 2 to 8 kHz (two thirds of the samples' energy), not above 15 kHz, so a lowpass up there (lpf 15000, as before) took
// the air and left the harshness. Dips take the harshness, a shelf brings the air: the clank and the hash a little
// down, everything above 11 kHz up (a shelf made by the crossover: the high band alone raised).
let hatsDesk = Katalyst(k => k
  .eq(e => e
    .band(freq = 3500, q = 1.2, db = -3.0)   // the clank
    .band(freq = 7500, q = 1.6, db = -2.0))  // the hash
  .bands(b => b
    .band(body => body.mul(1.00)).cut(9000)
    .band(air => air.mul(1.50))           
  )
)

// Cylinders  -------------------------------------------------------------------------------------------------------------------------------------------------

// The melody guitarist's cylinder: everything it does, written once.
let melodyBus = x => x.cylinder(1).katalyst(melodyAmp)
  .gain(0.95)
  // How hard the amp is hit: the maintainer's by ear. Centred, the guitar reaches each side's amp 3 dB lower than
  // the rig per note heard it (constant-power pan); 1.4 would make that up, 1.0 is the start value.
  .body(material = "rosewood", wet = 0.15, floor = 0.5)
  .compressor(threshold = -14.9, ratio = 4, knee = 6, attack = 0.001, release = beats(0.1))
  .katp("gain.gain", 0.37)

// The rhythm guitarists' cylinder: guitars 2 and 3 play through ONE amp. Everything the cylinder does is written here
// once, so the two never write different bus settings (only the newest voice's would be heard).
let rhythmBus = x => x.cylinder(2)
  .gain(0.70)
  .katalyst(rhythmAmp)
  // How hard the amp is hit: the maintainer's by ear. Two guitars feed one amp now, and one compressor.
  // One amp, one wood: the maintainer's by ear. Maple was guitar 2's, mahogany guitar 3's.
  .body(material = "maple", wet = 0.15, floor = 0.5)
  .compressor(threshold = -14.9, ratio = 4, knee = 6, attack = 0.001, release = beats(0.1))
  .katp("gain.gain", 0.45)

// THE SONG: the parts, then the arrangement  -----------------------------------------------------------------------------------------------------------------

// Guitar feel  -----------------------------------------------------------------------------------------------------------------------------------------------

export guitarDyna = (s) => "0.98!2 0.75!2 0.82!2 0.75!2  0.85!2 0.75!2 0.87!2 0.75!2"
  .sub(perlin(0.00, 0.05).seed(s)).mul("[1.00 0.90 0.95 0.90  1.00 0.90 0.95 0.90]")
export guitarClip = (s) => "<0.97!30 0.87 0.84 0.97!30 0.85 0.82 0.97!30 0.84 0.81>"
  .sub("<[0.0!7 0.05] [0.0!7 0.06] [0.0!7 0.05] [0.0!7 0.07]>").add(perlin(0.02, 0.04).slow(8).seed(s))
export guitarDecay = (s) => "7.0".mul(perlin(0.975, 1.025).slow(4).seed(s))

// Lead - Inspired by: Editors - Papillon  --------------------------------------------------------------------------------------------------------------------

export lead_pat =
  `<[-7 0 2 4] [-7 0 4 [2 -1]|[4 2]|[4 6]|2|2|2|2] [-5 -1 2 4] [-6 -1 [4 3]|[5 3]|3|3|3|3 [1 -1]|1|1|1|1]>*2`

export lead_shape = x => x.sound(marimba).ply("1|1|1|1|1|1|2".fast(5.sqrt())).adsrOff()
  .velocity(guitarDyna(0)).body(material = "steel", wet = 0.2)
  .hpf(240, 0.7)
  .pan(0.25).superimpose(pan(0.75)) // . solo()
  .clip(0.80)

export lead_arrange = x => x.cylinder(0) //  .mute()
  .scale("<e5:minor!140 e6:minor!32>").gain("<0.50!140 0.25!32>").gain(mul(0.24))
  .velocity("<1.1 0.95 1.00 0.95>*4")
  .shuffle("<1!64  1!17 4!14 1!1 1!64  1!7 4!8 1!1  1!64>")
  .mute(   "<1!64  0!32          1!64  0!32         1!64>")
  .late(berlin(0.0015, 0.0035).mul(drunk).fast(8))

export lead = n(lead_pat).apply(lead_shape).tag("lead")

// Guitar 1  --------------------------------------------------------------------------------------------------------------------------------------------------

export guitar1_pat =
  `<[[-7 -7] [[2 3] [4 2] 0] 2 [<1 -1 3>!3 -1] [-7 -7 4 3] 0 2 <[-1 1 3@2] [[3 4] 6@2 7] [[1 3] 4 3 2] [[6 10 7 5]]>]!4
    [[4 [4 4 2 0] [4 3 2 0] 0] [-1 [1 [<3 2> 1] -1 -4]] [-3!4 -3!8 4 2 4 0] [2 [2 [7 6] 4@2]]]!2
    [[-3,-7] [[-4,-8] [-1,-4]] [0,-3] <[[4 6],[-2 3]] [0,-1]>]
    [<[7,4] [[7 4 6 0  7 4 2 0]!2]> [2 0 -1 0] 0 [[3 2] 1]]>/4`

export guitar1_shape = x => x.pregain(guitarDyna(1).fast(2).mul(0.8))
  .sound(guitarMelody).adsrOff().unison(voices = 23, spread = 0.07) // . solo()
  .accelerate(rand(0.00, 0.01).seed(s))
  .ignp("attack", perlin(0.003, 0.004).seed(1))
  .ignp("decay", guitarDecay(1)) //. mute()
  .clip(guitarClip(1).fast(2)).pan(0.5)

export guitar1_arrange = x => x.apply(melodyBus)  // . solo()
  .scale("<e3:minor!48 e4:minor!16 e3:minor!48 e4:minor!16>")  // .mute()
  .mute("<0!160 1!32 0!64>")
  .late(berlin(0.0009, 0.0012).mul(drunk).seed(1))

export guitar1 = n(guitar1_pat).struct("<[x!16]!7 [x!24]!1 [x!16]!16>").apply(guitar1_shape).tag("guitar1")

// Guitar 2  --------------------------------------------------------------------------------------------------------------------------------------------------

export guitar2_pat =
  `<[4 4 6 8   4 4 2 3]    [7     7         [5 4] 6        7 4 5 6]
    [4 4 6 8   4 4 7 6]    [[4 3] 4         [2 2] [4 4]    4 4 2 3]
    [4 4 6 8   4 4 5 6]    [4     4         6     8        [7 7 7 6] [7 7 7 6] [0 2] 3]
    [4 4 3 6   4 4 2 3]    [7     4         [2 7] [6 7]    [4 4 6 4] [4 4 6 4] [3 2] 1]>/4`

// Guitar 3  --------------------------------------------------------------------------------------------------------------------------------------------------

export guitar3_pat =
  `<[0 0  2 4  0 0 -2 -1]  [4     4         2     [-1  3]  4     0      -2 -1]
    [0 0  2 4  0 0 -2 -1]  [[2 1] 0         2     [ 2  1]  0     0      -2 -1]
    [0 0  2 4  0 0 -2 -1]  [0     [[0 4] 7] 2     [ 4  2]  [0 4] [0 -1] -2 -1]
    [0 0 -1 3  0 0 -2 -1]  [4     0         2     [ 4  2]  0     0       0 -1]>/4`

// Rhythm guitar  ---------------------------------------------------------------------------------------------------------------------------------------------
// Guitar 2 and guitar 3 are ONE guitar (2026-11-29, KLANG-00499): their two lines played together, both in guitar 2's
// rhythm, and the whole played twice, once far left and once far right. Each side of the amp hears one take. Before,
// each line was on both sides, in a rhythm of its own. Each line keeps its tag: the live act reads them.
let rhythm_struct = "<[[x!2] x!7]!3 [x!16]!4 [x!24]!1 [[x!2]!2 x!6]!15 [x!16]>"

export guitar23 = stack(
  n(guitar2_pat).struct(rhythm_struct).tag("guitar2"),
  n(guitar3_pat).struct(rhythm_struct).tag("guitar3"))

// One take of the rhythm guitar: `s` gives the take its own feel (2 and 3, the two guitars' before), `side` its place
export guitar23_take = (s, side) => guitar23.pregain(guitarDyna(s).fast(2))
  .sound(guitar).adsrOff().unison(voices = 21, spread = 0.09)
  .accelerate(rand(0.00, 0.02).seed(s))
  .ignp("attack", perlin(0.004, 0.005).seed(s))
  .ignp("decay", guitarDecay(s))
  .clip(guitarClip(s).sub(0.015).fast(2)).pan(side)
  .apply(rhythmBus)  // . solo()
  .scale("<e2:minor>").mute("<0!160 1!16 0!16>") // .mute()
  .late(berlin(0.0005, 0.0009).mul(drunk).seed(s))  // . solo()

// Bass  ------------------------------------------------------------------------------------------------------------------------------------------------------

export bass_pat =
  `<[0 0  2 4  0 0 -2 -1] [0     0 2 4       0 0 -2 -1]
    [0 0  2 4  0 0 -2 -1] [[0 1] 0 2 4       0 0  5  6]
    [0 0  2 4  0 0 -2 -1] [0     0 2 4       0 0 -2 -1]
    [0 0 -1 3  7 0 -2 -1] [0     0 3 [0 -2]  0 0  0 -1]>/8`

export bass_shape = x => x.velocity("0.98 0.96 0.97 0.96".fast(2)).sound(bassCrack).gain(0.21) // . mute()
    .ignp("sub", 0.80).ignp("harmonics", 1.00).clip("0.90".sub(perlin(0.0, 0.05).slow(8)))  //  . solo()
    .adsr(0.003, 7.00, 0.00, 0.015).hpf(35)

export bass_arrange = x => x.cylinder(4).duck(6, 0.2, 0.05) // . mute()   // makes way for the kick (cylinder 6)
  .scale("e1:minor").mute("<0!160 1!32>")
  .pan(0.5).clip("<[0.80 0.70 0.65 0.70]>*4".sub(perlin(0.0, 0.1).slow(8)))
  .late(berlin(0.0005, 0.0010).mul(drunk).seg(4))

export bass = n(bass_pat).struct(
  `< x x x [x x]  x x [x x] [x!4]                                              x x [x x] x  [x x] x x [x!4]
    [x x@2 x]!6 [x x]!2                                                        [x x@2 [x!2]]!4 [x x] [x x] [x [x x]] x
    [x x] [x [x x]] [x x] [x [x x]]  [[x x] [~ x]] [x x] [[x x] x] [[x x] x]   [x x] [x [x x]] [x x] [x [x x]]  [[x x] [~ x]] [x x] [[x x] x]!2
    [x!4]!4 [[x x] x] [[x x] x] [[x x] x] [x!4]                                [x!2 x@2] [x!2] [x!2 x@2] x [x x] [x [x x]] [x [x x]] [x@3 x]>`
).fast(2).apply(bass_shape).tag("bass")

// Trumpet line  ----------------------------------------------------------------------------------------------------------------------------------------------

export trumpet_pat = `
   <[~ 0 1 ~  0 ~ 2 ~] [0 ~ 0 -4  -3@2 -1 0] [~ 0 -1 0  ~ 2 ~ 0] [~ -2 0 ~  2@2 1 0]
    [~ 0 1 ~  0 ~ 2 ~] [3 ~ 0 -4  -3@2 -1 0] [0 2 -1 0  ~ 4 ~ 3] [~  0 2 ~  3@2 2 0]
    [~ 0 1 ~  0 ~ 2 ~] [0 ~ 0 -4  -3@2 -1 0] [~ 0 -1 0  ~ 2 ~ 0] [~ -2 0 ~  2@2 1 0]
    [~ 0 1 ~  0 ~ 2 ~] [4 ~ 0 -4  -3@2  1 2] [6 4 -1 0  ~ 4 ~ 3] [~  0 2 ~  3@2 2 0]
  >`

export trumpet2_shape = x => x.sound(trumpet2).adsrOff()  // .solo()
  .velocity("1.0 0.8 0.9 0.8".fast(2).sub(perlin(0.0, 0.02))).body(material = "brass", wet = 0.10)
  .vibrato(rate = 5.5, semitones = 0.135)
  .hpf(240).lpf("5400".add(perlin(-300, 300).fast(4))).clip(0.85)
  .apply(
    x => x.pan(0.38).late(berlin(0.0015, 0.0020).seed(100).mul(drunk).slow(4)),
    x => x.pan(0.62).late(berlin(0.0015, 0.0020).seed(101).mul(drunk).slow(4)),
  )

export trumpet_arrange = x => x.cylinder(5) // .solo(0.99)
  .scale("e5:minor").gain(0.075)
  .mute("<1!96 0!32  1!96 0!32  1!96 0!32  1!64>")                          

export trumpet = n(trumpet_pat).apply(trumpet2_shape).tag("trommel") // trumpet_shape is the first trumpet

// Drums  -----------------------------------------------------------------------------------------------------------------------------------------------------

export kick_pat = `<[bd!2]!2 [bd!4]!2 [bd!8]!2 [bd!16] [bd!24] [bd  ~ bd  ~]!32 [bd!4]!16 [bd ~ bd [~ bd]]!15 [bd!16]!1>`
export kick_shape = x => x.sound(metalKickPunch).adsrOff().note("b1").transpose(transposition).gain(kickLevel).velocity("0.98 0.94 0.96 0.94").pan(0.5)
// The kick before it: export kick_shape = x => x.sound(metalKickDeep).adsrOff().note("e1").transpose(transposition).gain(0.42).velocity("0.98 0.94 0.96 0.94").pan(0.5)
export kick_arrange = x => x.cylinder(6).mute("<0!160 1!32>").late(berlin(0.0000, 0.0005).mul(drunk).seg(4)) // .mute()
export kick = sound(kick_pat).apply(kick_shape).tag("kick") //  . solo()

export snare_pat =
  `<[~!2]!2  [~!4]!2  [~!8]!2  [~!16]  [~!24]  [~  sd  ~ sd]!15 [[~ sd] sd  [[sd? sd?] sd] [sd!4]] [~  sd  ~ sd]!16 [~ sd ~ sd]!32>`
export snare_shape = x => x.sound(metalSnare).adsrOff().freq(pure(snareHz).add(perlin(-3, 3)))
  .gain(perlin(0.1850, 0.1875)).pan(0.55).hpf(115).lpf(13500)
export snare_arrange = x => x.cylinder(7).mute("<0!160 1!32>").late(berlin(0.005, 0.0015).mul(drunk).seg(4))
export snare = sound(snare_pat).apply(snare_shape).tag("snare") // .solo()

export hats_pat =
  `<[cr hh!3] [hh!4]!7 [cr hh!3] [hh!4]!5 [hh!4 ~!2 hh!4 ~!2]!2  
    [cr hh oh hh] [hh hh oh hh]!7 [cr hh oh hh] [hh hh oh hh]!7 [cr hh oh hh] [hh hh oh hh]!7
    [cr hh cr hh]!24 
    [cr rd ~ rd] [~ rd ~ rd]!15 [cr rd ~ rd] [~ rd ~ rd]!15>`
export hats_shape = x => x.gain(hatsLevel).pan(0.425)
  .hpf(300).adsr(perlin(0.001, 0.003), 0.1, 0.95, 5.0)

export hats_arrange = x => x.cylinder(8).katalyst(hatsDesk)    
  .mute("<0!160 1!32>").late(berlin(0.0015, 0.0030).mul(drunk).seg(4))
export hats = sound(hats_pat).fast(2).apply(hats_shape).velocity("<1.0 0.90 0.95 0.88>*8".sub(berlin(0.0, 0.05).slow(4))).tag("hats")

export shaker_pat = `<pink ~ pink ~ pink ~ pink ~ pink ~ pink>*8`
export shaker_shape = x => x.gain(0.07).velocity("<1.0 0.80 0.90 0.80>*8") //  . mute()
  .hpf(freq = 8000, q = 0.7).lpf(15000, 0.5).clip("<1.0 1.0 1.5>*8") //  . solo()
  .pan(0.35).adsr(0.015, 0.10, 0.0, 0.01)
export shaker_arrange = x => x.cylinder(10).late(berlin(0.0010, 0.0020).mul(drunk))
export shaker = sound(shaker_pat).apply(shaker_shape).tag("shaker")

// Count-in  --------------------------------------------------------------------------------------------------------------------------------------------------

export countin = sound("oh!2").apply(hats_shape).velocity(0.26).tag("countin").reverb(wet = "0.1", size = 0)
export countin_arrange = x => x.cylinder(0).filterWhen(t => t < 2)

// Song  ------------------------------------------------------------------------------------------------------------------------------------------------------

export song_arrange = x => x.late(2).filterWhen(t => t >= 2) // shift the song one cycle to make room for the count-in

export song_body = stack(
  stack(
    // Lead - Inspired by: Editors - Papillon    
    lead.apply(lead_arrange).reverb(wet = 0.20, size = 7.0) // . mute() // .solo()
    // Guitars    
    , stack(
      // Guitar 1
      guitar1.apply(guitar1_arrange) // .solo() .mute()
      , // Rhythm guitar (guitar 2 + 3), far left
      guitar23_take(2, 0.02) // .solo() .mute()
      , // ... and once more, far right
      guitar23_take(3, 0.98) // .solo() .mute()
    ).reverb(wet = 0.20, size = 3.0, lowpass = 5000) // . solo()
    , // Bass
    bass.apply(bass_arrange) // .solo() // .mute()
    , // Orchestertrommel
    trumpet.apply(trumpet_arrange).reverb(wet = 0.20, size = 7.0) // .solo() .mute()
  ).analog(feel).transpose(transposition)
  , // Drums
  stack(
    kick.apply(kick_arrange),     // .solo() .mute()
    snare.apply(snare_arrange),   // .solo() .mute()
    hats.apply(hats_arrange),     // .solo() .mute()
    shaker.apply(shaker_arrange)  // .solo() .mute()
  ).analog(feel).reverb(wet = 0.20, size = 3.0, lowpass = 5000) //. solo() //  .mute()
).seed(sineOfDay.mul(60 * 24 * 15).round()).shuffle("<1!80 2!80 1!112 2!32>")

export song = stack(
  // Count-in: four open hats at half the song's hat speed
  countin.apply(countin_arrange)
  , // Song body
  song_body.apply(song_arrange)
  , // Master
  master(Katalyst(k => k
    .mul(0.85) // the "saturation" knob
    .oversampleAtLeast(8, r => r
      .bands(b => b
        .band(low => low.mul(1.00).shape("soft")).cut(600)
        .band(mid => mid.distort(0.08, "hard").mul(0.90)).cut(5000)
        .band(hi => hi.mul(1.00).shape("soft"))
      ) // the glue on the mids only: the kick and the hats stay clean
    )    
    .reverb(wet = 0.20, size = 7, lowpass = 10000)      
    .mul(4.50)
    .limiter(threshold = -3.0, ratio = 20.0, knee = 2.0, attack = 0.005 , release = 0.10, lookahead = 0.005)
  ))
)



    """,
)
