/*
 * Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

@file:Suppress("unused")

package io.peekandpoke.klang.apps.common.builtinsongs

import io.peekandpoke.klang.apps.common.BuiltInSongs
import io.peekandpoke.klang.apps.common.Song

internal val nochSeltsamereDingeSong = Song(
    id = "${BuiltInSongs.PREFIX}-noch-seltsamere-dinge",
    title = "Noch seltsamere Dinge",
    rpm = 31.0,
    icon = "film",
    code = """import * from "stdlib"
import * from "sprudel"

// Song status: WIP
//
// Seltsamere Dinge, for the band. The same song, every part now one player's: the glass guitar split in two halves on
// one amp (the roots and the leaps), the arpeggio, the morse, a bass guitar under it all, and the kick and the snare of
// Der Schmetterling in place of the samples. The original stays as it was, as "Seltsamere Dinge".
//
// The song grows (2026-12-11; the maintainer: "a constantly growing thing"): the drums speed up in the last four
// cycles of every sixteen, the rush. Round by round the bass and the glass guitars join the drums there, with more notes
// each time, until the drums get out.

let wait = 16
let keep = 32 * 6
let notchFreq = sine.range(320, 520).slow(20)
let snareHz   = 220                                // a3: the snare sits on the key
let kickLevel = 1.7                                // how loud is the kick?
let snareMetal = 0.95                             // how much "peng" does the snare have? 0 is none

// INSTRUMENTS: the glass guitar, the morse key, the bass, the drums  -----------------------------------------------------

// Glass guitar rig  ------------------------------------------------------------------------------------------------------
// The guitar of Seltsamere Dinge as a rig, in the parts the guitars of Der Schmetterling have: the string and the pickup
// in the voice, the pedals and the room on the guitarists' cylinder. Its tells:
//   - the string: a supersaw that swells and holds, no pick, at half the sample rate: the grain of an old sampler
//   - the pickup: a low, resonant lowpass, darker than the neck humbucker's
//   - the grit: a twin of the string through a 2 bit crusher, before the envelope, so its tail fades crushed and never
//     gates; it comes in over the song and stands wide on either side of the clean one
//   - the notch: a wide notch that steps between 320 and 520 Hz with every chord, a slow, stepped phaser
//   - the glass: a glass body, and a vowel filter talking "e o e i a u" through the song

// The string, then the pickup, then the envelope: the order the voice strip had, so the crusher sees the string at its
// full level and the release of every note stays smooth.
let makeGlass = (pickup) => {

  // --- Overridable params ---------------------------------------------------------------------------------------
  // The supersaw's voices, spread and analog are its slots: the pattern's unison(...) and analog(...) set them.
  let pAttack  = Ign.param("attack",  0.01, "Attack")
  let pDecay   = Ign.param("decay",   1.00, "Decay")
  let pSustain = Ign.param("sustain", 0.66, "Sustain")
  let pRelease = Ign.param("release", 2.75, "Release")
  // --------------------------------------------------------------------------------------------------------------

  // The old line's onepole(23846) is left out: at 48 kHz it took next to nothing off the top.
  let string = Ign.supersaw()
    .coarse(2)                                     // half the sample rate: the grain

  return pickup(string)
    .adsr(pAttack, pDecay, pSustain, pRelease)
    .classic()
}

// The glass pickup: a low resonant peak, and the rumble below 60 Hz cut.
let pickupGlass = Ign.fn(x => x
  .highpass(60)
  .lowpass(1980, 2.5))

// The grit: a 2 bit crusher where the pickup would be, brighter and thinner than the clean string. Its bits are a param:
// the line moves them a little.
let pickupGrit = Ign.fn(x => x
  .crush(Ign.param("bits", 2.0, "Crusher bits"))
  .highpass(120)
  .lowpass(3410, 2.5))

let glassClean = makeGlass(pickupGlass)
let glassGrit  = makeGlass(pickupGrit)

// Morse key  -------------------------------------------------------------------------------------------------------------

// The morse key: a buzzer behind a narrow band, crushed to 5 bits, the sound of a radio far away. The same chain the
// pulse had, now an instrument of its own.
let morseKey = (() => {
  return Ign.square()
    .crush(5)
    .highpass(300)
    .bandpass(2000, 7.0)
    .lowpass(3500)
    .adsr(0.03, 0.09, 0.2, 0.25)
    .classic()
})()

// Bass  ------------------------------------------------------------------------------------------------------------------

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
  let pCrack   = Ign.param("crack",       1.00, "Crack Volume")
  // ----------------------------------------------------------------------------------------------

  // Sub: a bare sine. No filter: a sine has no harmonics to remove. This is the weight,
  // and it lives at 36 to 70 Hz where nothing else in the mix is.
  let sub = Ign.sine(x => x.analog(pAnalog)).mul(pSub)

  // Harmonics: sine partials at 2f .. 6f, gain 1/n, the fundamental left to the sub above. On the
  // low E that is 82 to 328 Hz, the band a small speaker can play and the ear folds back into 41 Hz.
  let harmonics = Ign.sine(x => x.harmonics(10, 0.90).fundamental(0).analog(pAnalog).analogSpread(0.05)).mul(pHarm)

  // the pluck: the string's upper partials, bright at the hit and gone in 60 ms (a saw, its low end left to the above)
  let pluck = Ign.saw(x => x.analog(pAnalog)).highpass(400).lowpass(3000, 0.8).adsr(0.001, 0.06, 0.0, 0.02).mul(0.6)

  // the clank: the string slapping the frets, a 10 ms click around 2.4 kHz
  let clank = Ign.whitenoise().bandpass(2400, 1.2).adsr(0.0005, 0.010, 0.0, 0.005).mul(1.0)

  return sub.plus(harmonics).plus(pluck.plus(clank).mul(pCrack))
    .eq(e => e.band(freq = snareHz, q = 3.0, db = -3)) // let the snare cut through
    .mul(0.2)
    .distort(0.1, "soft")
    .classic()
})()

// Metal kick  ------------------------------------------------------------------------------------------------------------

// The kick of Der Schmetterling since 2026-12-29 (KLANG-00571), picked by ear against others at the same loudness. It
// plays a1, 55 Hz, and ducks the bass for a moment:
//   - the body: a drop of an octave and a fifth in 50 ms, then a round ring of a third of a second
//   - the knock: its octave, short, so small speakers hear the hit
//   - the beater: a tick of noise around 3.6 kHz and a falling chirp
let metalKickPunch = (() => {
  let body  = Ign.sine().pitchEnvelope(19, x => x.adsr(0.0001, 0.05, 0, 0)).adsr(0.0005, 0.30, 0.0, 0.03)
  let knock = Ign.sine(Ign.freq().mul(2)).pitchEnvelope(12, x => x.adsr(0.0001, 0.020, 0, 0)).adsr(0.0005, 0.07, 0.0, 0.02).mul(0.4)
  let click = Ign.whitenoise().bandpass(3600, 0.9).adsr(0.0002, 0.012, 0.0, 0.004).mul(1.6)
  let tick  = Ign.sine(3200).pitchEnvelope(-12, x => x.adsr(0.0001, 0.006, 0, 0)).adsr(0.0002, 0.010, 0.0, 0.003).mul(0.4)

  return body.plus(knock)
    .distort(0.15, "soft")
    .plus(click).plus(tick)
    .mul(0.14)
    .classic()
})()

// Metal snare  -----------------------------------------------------------------------------------------------------------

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

// Metal toms  -----------------------------------------------------------------------------------------------------------

// Wucht's toms (2026-12-12; the maintainer: "The more the song progresses Wucht has to play the low tom as well. Maybe
// even the mid tom."). One drum for both, tuned by the note it plays, in the key: the low tom on a2, the mid tom on
// e3, a fifth apart like the guitars. At gain 0.7 a hit is 6 dB under the snare's (250 ms, above 100 Hz; the
// maintainer, 2026-12-12: 1.1, 2 dB under, was too loud). Three tells:
//   - the head: a sine at the note, struck a fourth sharp and settling in 80 ms, the tom's "doom"; `ignp("ring", ...)`
//     sets how long it rings
//   - the head's second mode at 1.59 times it, short and quieter: a drum, not a sine
//   - the stick on the batter head, a short tick around 2.5 kHz
let metalTom = (() => {
  let pRing = Ign.param("ring", 0.45, "Ring")
  let head  = Ign.sine().pitchEnvelope(5, x => x.adsr(0.0003, 0.08, 0, 0)).adsr(0.001, pRing, 0.0, 0.08)
  let mode2 = Ign.sine(Ign.freq().mul(1.59)).adsr(0.001, 0.12, 0.0, 0.03).mul(0.4)
  let stick = Ign.whitenoise().bandpass(2500, 0.9).adsr(0.0003, 0.025, 0.0, 0.01).mul(1.2)
  return head.plus(mode2).plus(stick)
    .mul(0.3)
    .shape("soft")                                 // the first peak rounded, as the snare's
    .classic()
})()

// KATALYSTS: the glass amp, and the cylinder it sits on  -----------------------------------------------------------------

// Amps  ------------------------------------------------------------------------------------------------------------------

// The notch pedal: a wide notch on the amp. The line sets it with every note (katp "notch.freq"), so it steps with the
// chords, as it did when it was each note's own.
let pedalNotch = Kat.fn(x => x.notch(Kat.param("notch.freq", 420), 0.5))

// One amp for both halves: the pedal, then the cylinder's strip, so the body and the vowel land.
let glassAmp = Katalyst(k => k.serial(pedalNotch).classic())

// Desks  -----------------------------------------------------------------------------------------------------------------

// The hats' own desk on their cylinder, as a rock mixer treats hats and cymbals (2026-11-27): their brightness lies at
// 2 to 8 kHz (two thirds of the samples' energy), not above 15 kHz, so a lowpass up there (lpf 15000, as before) took
// the air and left the harshness. Dips take the harshness, a shelf brings the air: the clank and the hash a little
// down, everything above 11 kHz up (a shelf made by the crossover: the high band alone raised).
let hatsDesk = Katalyst(k => k
  .eq(e => e
    .band(freq = 3500, q = 1.2, db = -3.0)   // the clank
    .band(freq = 7500, q = 1.6, db = -2.0))  // the hash
  .bands(b => b
    .band(body => body.mul(1.00)).cut(11000)
    .band(air => air.mul(1.20))             // the air: +1.6 dB
  )
)

// Cylinders  -------------------------------------------------------------------------------------------------------------

// The glass guitarists' cylinder: everything it does, written once.
let glassBus = x => x.cylinder(3).katalyst(glassAmp)
  .body(material = "glass")
  .vowel(vowel = "e o e i a u".slow(24), wet = 0.40)

// THE SONG: the parts, then the arrangement  -----------------------------------------------------------------------------

// The rush  --------------------------------------------------------------------------------------------------------------

// The drums keep one bar of sixteen steps and play it slower and faster through every 16 cycles: four times slower for
// twelve cycles, then the rush: twice as slow, as written, twice as slow again.
let drumTime = x => x.slow("[8 8 8 8 8 8 4 [2 4]]/32").fast(2)

// The drums' clock: k even steps a bar, on the drums' time. drumClock(16) plays with the drums' steps: 4 a cycle
// before the rush, 8, 16, 8 in it.
let drumClock = k => pure(1).segment(k).apply(drumTime)

let phrase   = 16
let drumsIn  = wait * 1.75                         // cycle 28: the drums come in on a rush
let drumsOut = wait * 1 + keep                     // cycle 208: the drums get out

// The rounds count the rushes the drums play: 0 is the first (cycles 28 to 32), 11 the last (204 to 208).
let rushRound = x => Math.floor((x - drumsIn) / phrase)

// Whether cycle x is in a rush of the rounds first to last, with the drums playing.
let inRush = (x, first, last) => x >= drumsIn && x < drumsOut && x % phrase >= 12
  && rushRound(x) >= first && rushRound(x) <= last

// Glass guitar, the playing  ---------------------------------------------------------------------------------------------

// How the glass guitar is played: the clean string in the middle, its crushed twin coming in over 64 cycles and
// spreading out to both sides, a slow wobble on it. The swell over the first 32 cycles is the guitar's own.
let glassSwell = cat(saw.range(0.25, 1.0).pow(1.5).slow(32), pure(1).slow(256)).mul("1 0.95 0.975 0.95".fast(2))

let glass = x => x
  .unison(voices = 9, spread = saw.range(0.05, 0.45).slow(64)).analog(10)
  .gain(0.50).katp("notch.freq", notchFreq)
  .apply(
    clean => clean.sound(glassClean).adsrOff(),
    grit => grit.sound(glassGrit).adsrOff()
      .ignp("bits", "1.8".add(berlin.range(-1, 1).mul(0.75).slow(4)))
      .gain(saw.range(0.2, 1.0).slow(64).pow(1.1).mul(1.2))
      .vibrato(rate = "0.51".add(perlin.div(20)), semitones = 0.06)
      .pan(saw.range(0.5, 0.1).slow(64)).superimpose(pan(saw.range(0.5, 0.9).slow(64)))
  )
  .velocity(glassSwell)
  .apply(glassBus)

// Glass guitar, the roots  -----------------------------------------------------------------------------------------------

// One chord every four cycles, mostly the root alone.
export roots_pat =
  `<a1 [f1 c2 e1 [f1 c2]] [a1 [c2 f1] a1 [f1@3 e1]] [a1@2 [c2@3] [d1,d2] [c1,c2,c3] [d1,d1,d2,a1,a2]]>/4`

let rootsTime = note(roots_pat).struct("x!4").slow(16)

// In the rush the glass guitar strikes its note again on the drums' clock: on the beat from round 3, twice as many from
// round 6, with the drums' steps from round 9. Each strike rings until the next (clip 1, sustain high), so the guitar
// never stops sounding (the maintainer, 2026-12-11: staccato took the power out); the short release keeps the strikes
// from piling up. Five voices of unison, not nine: lighter on the engine at sixteen strikes a cycle.
let glassStrum = x => x.clip(1.0).ignp("decay", 0.30).ignp("sustain", 0.85).ignp("release", 0.25)
  .apply(glass).unison(voices = 5, spread = 0.3).gain(mul(0.7))

let rootsRush = stack(
  rootsTime.struct(drumClock(4)).filterWhen(x => inRush(x, 3, 5)),
  rootsTime.struct(drumClock(8)).filterWhen(x => inRush(x, 6, 8)),
  rootsTime.struct(drumClock(16)).filterWhen(x => inRush(x, 9, 11))
).apply(glassStrum)

export roots = stack(rootsTime.clip(0.7).apply(glass), rootsRush).tag("roots")

// Glass guitar, the leaps  -----------------------------------------------------------------------------------------------

// The same chords, leaping an octave up and down from them, and a fifth.
export leaps_pat = `<[12 12 7 12 12 [12 12] 0 -12] [12 12 0 12 12 [0 12] 0 -12]>/32`

// In the rush the leaps run up and down the chord on the drums' clock: an octave and a fifth from round 4, and from
// round 8 with the drums' steps, down to the root.
let leapsRush = stack(
  rootsTime.struct(drumClock(8)).transpose("[12 12 7 12]*2").filterWhen(x => inRush(x, 4, 7)),
  rootsTime.struct(drumClock(16)).transpose("[12 7 12 0]*4").filterWhen(x => inRush(x, 8, 11))
).apply(glassStrum)

export leaps = stack(rootsTime.clip(0.825).scaleTranspose(leaps_pat).apply(glass), leapsRush)
  .pan(sine.range(0.3, 0.7).slow(20)).tag("leaps")

// Arpeggio  --------------------------------------------------------------------------------------------------------------

export arp_pat = `<[0 2 4 6 7 6 4 2]!14 [2 0 2 4 6 7 4 1] [-2 -1 0 2 7 4 -1 -3]>`

// The line, and its two quiet copies an octave and two octaves up beside it; only the line itself carries the tag, so
// the band sees the notes Sirene plays, not the copies (the maintainer, 2026-11-27: they lit strings of their own and
// kept her guitar busy for longer than the line sounds)
export arp = n(arp_pat)
  .scale("[c3:major c3:pentatonic c3:major c3:major]/16")
  .cylinder(2).s("supersaw").unison(voices = 11, spread = saw.range(0.05, 0.35).slow(16))
  .gain(0.6 * 0.11).distort(0.7).adsr(0.008, 3.0, 0.5, 0.2).lpf(attack = 0.008, decay = 5.0, sustain = 0.2, release = 0.1).clip(1.05)
  .hpf(800).lpf(freq = 1400, env = perlin.range(21.7, 27.9).slow(8), q = 1.5).analog(15).body(material = "violin", wet = 0.5)
  .pan(0.5).apply(
    x => x.tag("arp"),
    x => x.hpf(800).lpf(freq = 1500, q = 5).bpf(freq = notchFreq, q = 1.0).transpose(12).gain(0.6 * 0.08).pan(0.3).superimpose(pan(0.7)),
    x => x.hpf(800).lpf(freq = 1500, q = 5).bpf(freq = notchFreq, q = 1.0).transpose(24).gain(0.6 * 0.04).pan(0.1).superimpose(pan(0.9))
  )

// Morse  -----------------------------------------------------------------------------------------------------------------

export morse = n("0").morse("Schön ist es auf der Welt zu sein!")
  .scale("C5:major").scaleTranspose("0 -2 2 2".slow(32))
  .sound(morseKey).adsrOff().analog(2)
  .gain(0.47).clip(0.50).pan(berlin.slow(2))
  .cylinder(1).body(material = "membrane").tag("morse")

// Bass line  -------------------------------------------------------------------------------------------------------------

// The guitar's roots without their chords, on the same four cycle grid: the rush bass plays them. The grid comes from
// struct("x!4"), as the roots have it. The last part is
// c2@3, as the roots' [c2@3] plays (2026-12-11): with a plain c2 the bass ran ahead of the guitars from cycle 208.
export bass_pat = `<a1 [f1 c2 e1 [f1 c2]] [a1 [c2 f1] a1 [f1@3 e1]] [a1@2 c2@3 d1 c1 d1]>/4`

let bassNotes = note(bass_pat).struct("x!4").slow(16)

// The story (2026-12-11; the maintainer: the bass "is the only instrument that can tell a story here", "like a
// Wechselbass ... and licks or melody fragments in between. The inbetween parts should form a long arc across the
// entire song"). The others keep what they do.
//
// One bar is four cycles, sixteen steps: the drums' bar. Every bar is a Wechselbass on the guitars' chord: the root on
// steps 0 and 8, the fourth below on steps 4 and 12. Only the fourth below stays above the hpf(35), so each chord has
// its own octave: A a1/e1, C c2/g1, F f2/c2, E e2/b1, D d2/a1. The fills sit between those four, and their last note
// leads into the next bar's root by a step, a third or a fifth. The bars marked ~ after the third of each chord's
// bars belong to the rush bass below (rounds 2 to 11).
//
// The arc of the fills, their highest note bar by bar: from g1 when the drums come in, through c2 (the heartbeat) and
// d2 to e2 (the walk), climbing to a2 (the chase) and c3 (the gallop), then down step by step to the last low D.
//
//   1. the heartbeat (cycles 28 to 64, on A): a pickup as the drums come in, then the plain Wechselbass, the first fills
//   2. the walk (64 to 128, F C E F C): a fill at the end of every bar, now and then one in the middle
//   3. the chase (128 to 192, the claps): the root struck twice, a fill in every half bar
//   4. the gallop (192 to 208, the last bars with the drums): every note twice, the fills at the top of the arc
//   5. alone (208 to 256, the drums are gone): the fills fall, a step a bar, down to the held d1
let bassLines = `<
  // heartbeat
  ~ ~ ~ ~
  ~ ~ ~ [~@8 e1@4 g1@4] 
  [a1@4 e1@4 a1@4 e1@4] [a1@4 e1@4 a1@4 e1@4] [a1@4 e1@4 a1@4 e1@2 g1@2] [a1@4 e1@4 a1@4 e1@2 g1 b1]
  [a1@4 e1@4 a1@4 e1@2 b1 c2] [a1@4 e1@4 a1@4 e1@2 c2 b1] [a1@4 e1@4 a1@2 c2@2 e1@2 g1@2] ~

  // walk
  [f2@4 c2@4 f2@4 c2@2 d2@2] [f2@4 c2@4 f2@4 c2@2 d2 e2] [f2@4 c2@2 d2@2 f2@4 c2@2 a1@2] ~
  [c2@4 g1@4 c2@4 g1@2 d2@2] [c2@4 g1@4 c2@4 g1@2 d2 e2] [c2@4 g1@2 a1@2 c2@4 g1@2 b1@2] ~
  [e2@4 b1@4 e2@4 b1@2 d2@2] [e2@4 b1@4 e2@4 b1@2 e2 d2] [e2@4 b1@2 d2@2 e2@4 b1@2 g1 f1] ~
  [f2@4 c2@4 f2@4 c2@2 e2@2] [f2@4 c2@4 f2@4 c2@2 d2@2] [c2@4 g1@4 c2@4 g1@2 a1 b1] ~

  // chase
  [a1@2 a1@2 e1@2 g1@2 a1@2 a1@2 e1@2 c2@2] [a1@2 a1@2 e1@2 g1@2 a1@2 a1@2 e1@2 d2 c2] [a1@2 a1@2 e1@2 a1@2 a1@2 a1@2 e1@2 e2 d2] ~
  [c2@2 c2@2 g1@2 c2@2 c2@2 c2@2 g1@2 e2@2] [c2@2 c2@2 g1@2 c2@2 c2@2 c2@2 g1@2 f2 e2] [f2@2 f2@2 c2@2 e2@2 f2@2 f2@2 c2@2 g2 f2] ~
  [a1@2 a1@2 e1@2 a1@2 a1@2 a1@2 e1@2 e2@2] [a1@2 a1@2 e1@2 c2@2 a1@2 a1@2 e1@2 g2 e2] [a1@2 a1@2 e1@2 e2@2 a1@2 a1@2 e1@2 a2 g2] ~
  [f2@2 f2@2 c2@2 e2@2 f2@2 f2@2 c2@2 g2@2] [f2@2 f2@2 c2@2 g2@2 f2@2 f2@2 c2@2 a2 g2] [f2@2 f2@2 c2@2 a2@2 f2@2 f2@2 c2@2 f2 d2] ~

  // gallop
  [a1@2 a1@2 e1@2 e1@2 a1@2 a1@2 e1@2 a2 g2] [a1@2 a1@2 e1@2 e1@2 a1@2 a1@2 e1@2 c3 a2] [a1@2 a1@2 e1@2 e1@2 a1@2 a1@2 e1@2 c3 b2] ~

  // alone
  [c2@4 g1@4 c2@4 g1@2 a2 g2] [c2@4 g1@4 c2@4 g1@2 f2 e2] [c2@4 g1@4 c2@4 g1@2 e2 d2] [c2@4 g1@4 c2@4 g1@2 d2 b1]
  [c2@4 g1@4 c2@4 g1@2 b1 a1] [c2@4 g1@4 c2@4 g1@2 b1 c2] [d2@4 a1@4 d2@4 a1@2 c2@2] [d2@4 a1@4 d2@4 a1@2 b1@2]
  [c2@4 g1@4 c2@4 g1@2 a1@2] [c2@4 g1@4 c2@4 g1@2 e1@2] [d2@4 a1@4 d2@4 a1@2 e1@2] [d1@16]
>`

export bass_story = bassLines

let bassStory = note(bass_story).velocity("[1.0 0.75 0.85 0.75]*4").slow(4)

// In the rush the bass joins the drums: on every other step from round 2 (4, 8, 4 a cycle), on every step from round 5,
// and from round 8 with octave and fifth leaps.
let bassRush = stack(
  bassNotes.struct(drumClock(8)).velocity("[1.0 0.80 0.90 0.80]*2").filterWhen(x => inRush(x, 2, 4)),
  bassNotes.struct(drumClock(16)).velocity("[1.0 0.75 0.85 0.75]*4").filterWhen(x => inRush(x, 5, 7)),
  bassNotes.struct(drumClock(16)).transpose("[0 0 12 0 0 7 12 0]*2").velocity("[1.0 0.80 0.90 0.80]*4")
    .filterWhen(x => inRush(x, 8, 11))
)

export bass = stack(bassStory, bassRush)
  .sound(bassCrack).ignp("sub", 0.9)
  .adsr(0.003, 5.00, 0.00, 0.015).clip(0.80).hpf(35)
  .gain(0.20).pan(0.5)
  .cylinder(4).duck(8, 0.3, 0.06).tag("bass")        // makes way for the kick (cylinder 8)

// Drums  -----------------------------------------------------------------------------------------------------------------

// The kick and the snare keep the old drum line: one bar of sixteen steps, played slower and faster through every 32
// cycles. One line, split in two: where the old one chose "bd|sd:5", the kick's "bd|~" and the snare's "~|sd" roll the
// same dice, so one of them plays. drumTime is in "The rush" above.

export kick_pat  = `[bd bd bd ~  bd ~ bd ~] [bd bd ~  ~  bd ~ bd|~  ~]`
export snare_pat = `[~  ~  ~  ~  ~  ~ ~  ~] [~  ~  sd ~  ~  ~ ~|sd ~]`

export kick = sound(kick_pat).apply(drumTime)
  .sound(metalKickPunch).adsrOff().note("a1").gain(kickLevel).velocity("0.98 0.94 0.96 0.94").pan(0.5)
  .degrade(0.01).hpf(35)
  .cylinder(8).tag("kick")                           // its own: the bass ducks under the kick alone

export snare = sound(snare_pat).apply(drumTime)
  .sound(metalSnare).adsrOff().freq(snareHz).gain(0.45).pan(0.55)
  .degrade(0.01).hpf(135).lpf(13500)
  .cylinder(6).tag("snare")

export hats = sound("<[hh hh oh hh] [hh hh ~ hh] [hh hh oh hh] [hh hh ~ <cr!7 rd>]>")
  .cylinder(5).katalyst(hatsDesk).gain(0.5).pan(0.40).adsr(0.01, 0.15, 0.8, 2.0).fast(2).degrade(0.1).late(0.001)
  .tag("hats")

// Toms: the same bar of sixteen steps on the drums' time, growing through the song, one stroke at a time (the
// maintainer, 2026-12-12: doubles and triples were too much) and off the beat: on the steps where the kick and the
// snare rest (3, 5, 7, 11, 13, 15), so the toms answer the beat instead of doubling it. In the rush the low tom comes
// in at round 4 with one hit a bar; from round 6 it answers every beat; the mid tom joins at round 8, and from round 9
// the two roll down, mid mid low low. Between the rushes the low tom answers the snare and closes the bar from the
// claps on (cycle 128), and from cycle 160 the mid tom answers the other beats.
let onDrums = (pat, plays) => sound(pat).apply(drumTime).filterWhen(plays)
let calmBars = (x, first, last) => x >= first && x < last && !inRush(x, 0, 11)

export lowtom = stack(
  onDrums("~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ lt ~ ~", x => inRush(x, 4, 5)),
  onDrums("~ ~ ~ lt ~ ~ ~ lt ~ ~ ~ lt ~ lt ~ ~", x => inRush(x, 6, 8)),
  onDrums("[~ ~ lt lt]*4", x => inRush(x, 9, 11)),
  onDrums("~ ~ ~ ~ ~ ~ ~ ~ ~ ~ ~ lt ~ ~ ~ lt", x => calmBars(x, wait * 8, drumsOut))
)
  .sound(metalTom).adsrOff().note("a2").ignp("ring", 0.55).gain(0.65).pan(0.62)
  .hpf(50)
  .cylinder(6).tag("lowtom")

export midtom = stack(
  onDrums("~ ~ ~ ~ ~ mt ~ ~ ~ ~ ~ ~ ~ ~ ~ mt", x => inRush(x, 8, 8)),
  onDrums("[mt mt ~ ~]*4", x => inRush(x, 9, 11)),
  onDrums("~ ~ ~ ~ ~ mt ~ ~ ~ ~ ~ ~ ~ mt ~ ~", x => calmBars(x, wait * 10, drumsOut))
)
  .sound(metalTom).adsrOff().note("e3").ignp("ring", 0.35).gain(0.65).pan(0.45)
  .hpf(70)
  .cylinder(6).tag("midtom")

// Claps  -----------------------------------------------------------------------------------------------------------------

export claps = sound("cp ~ cp ~ ~ cp cp ~  cp ~ ~ ~ cp cp ~ ~").slow(4).cylinder(0).gain(0.17).legato(2.0)
  .hpf(600)
  .apply(
    pan(0.0).bpf(sine.range(2000, 2200).fast(2.71)),
    pan(1.0).bpf(sine.range(2000, 2200).fast(3.14)),
  )
  .tag("claps")

// Shore  -----------------------------------------------------------------------------------------------------------------

export shore = note("c").fast(4).sound("brown").legato(2)
  .cylinder(7).gain(0.10).pan(perlin.early(1.7).range(0.3, 0.7).slow(7)).adsr(0.5, 1.0, 1.0, 2.5)
  .bpf(freq = perlin.range(440, 440 * 4).segment(16).slow(6), q = sine.range(0.25, 5.0).slow(48).early(12))
  .tag("shore")

// Every line carries a tag with its own name (roots, leaps, arp, morse, bass, kick, snare, lowtom, midtom, hats, claps,
// shore): the band of the live act reads the song by them. A tag changes nothing of the sound.

// Song  ------------------------------------------------------------------------------------------------------------------
// When each line plays, in cycles, as in Seltsamere Dinge: the claps go on after the morse, the shore never stops.

export song = stack(
  // Glass guitar: Skalpell the roots, Klaue the leaps, one amp
  roots.filterWhen(x => x < (wait * 4 + keep))                         // . solo() . mute()
  , leaps.filterWhen(x => x < (wait * 4 + keep))                       // . solo() . mute()
  , // Arpeggio
  arp.filterWhen(x => x >= wait * 4 && x < (wait * 4 + keep))          // . solo() . mute()
  , // Morse
  morse.filterWhen(x => x >= wait * 12 && x < (wait * 6 + keep))   // . solo() . mute()
  , // Bass
  bass.filterWhen(x => x >= wait * 1.75 && x < (wait * 4 + keep))      // . solo() . mute()
  , // Drums
  stack(
    kick.filterWhen(x => x >= drumsIn && x < drumsOut),               // . solo() . mute()
    snare.filterWhen(x => x >= drumsIn && x < drumsOut),              // . solo() . mute()
    lowtom,                                                            // . solo() . mute()
    midtom,                                                            // . solo() . mute()
    hats.filterWhen(x => x >= wait * 1 && x < (wait * 2 + keep))       // . solo() . mute()
  ).reverb(wet = 0.30, size = 4.0, lowpass = 10000)
  , // Claps
  claps.filterWhen(x => x >= wait * 8 && x < (wait * 12 + keep))  // . solo() . mute()
  , // Shore
  shore
  , // Master
  master(Katalyst(k => k
    .mul(0.80)
    .oversampleAtLeast(8, r => r
      .bands(b => b
        .band(low => low.mul(1.00).shape("soft")).cut(600)
        .band(mid => mid.distort(0.08, "hard").mul(0.90)).cut(5000)
        .band(hi => hi.mul(1.00).shape("soft"))
      ) // the glue on the mids only: the kick and the hats stay clean
    )
    .reverb(wet = 0.20, size = 9.5, lowpass = 10000)
    .mul(3.8)
    .limiter(threshold = -3.0, ratio = 20.0, knee = 2.0, attack = 0.005, release = 0.10, lookahead = 0.005)
  ))
)

// Rewritten for the band by Claude (Opus 5.5) from peekandpoke's Seltsamere Dinge: its guitar taken apart into a rig, its
// parts given to the players, the bass line and the drums of Der Schmetterling added.
//
// Inspired by: Kyle Dixon and Michael Stein's title music for Stranger Things, through Seltsamere Dinge.


    """,
)
