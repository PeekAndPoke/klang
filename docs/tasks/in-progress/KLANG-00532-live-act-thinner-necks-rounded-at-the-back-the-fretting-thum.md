# KLANG-00532: Live act: thinner necks rounded at the back, the fretting thumb behind the neck

> **Status (2026-12-18): IN PROGRESS.**
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "the fretboards are too thick, or at least they should be a little rounded on the back. And
the thumbs of the fretting hand are sticking through the fretboard, we need to fix this."

## Decide before implementing

## The work

1. The necks of the guitars and the bass (and Sirene's and Rune's strung instruments where they share the build):
   thinner, the back rounded (a C or D profile) instead of a flat slab.
2. The fretting hand's thumb: it rests on the back of the neck, never through it; find where the grip places it
   (`FigureHands.kt`, `StringPlayer.kt`, the fret wiggle) and keep it a skin's width behind the neck's back, also
   while the hand slides and wiggles.
3. The strings pressed (the maintainer, 2026-12-16: "can we make the string appear pressed down a bit where they are
   really pressed. This should be max 2mm or so"): where a finger stops a string, the string bends down toward the
   fretboard under the fingertip, at most 2 mm, straight from there to the nut and to the bridge; only the strings
   really pressed, eased in and out with the finger.
4. The strings wobble (the maintainer, 2026-12-16: "can the strings wobble slightly like real strings?"): a string
   struck swings sideways only along the part that sounds, from the stopping finger (or the nut, open) to the bridge,
   most in its middle and none at either end; the part between the finger and the nut stays still (the maintainer, the
   same day: "only the part that sounds. not the other half of the string"); a millimetre or so, fast enough to read as a blur, fading as its note fades; each string only while its
   own note sounds (the score says which string plays when).
5. A spec on the thumb's clearance from the neck along the neck's length; close stills of each player's fretting hand.

## Point 4, built (2026-12-18)

The maintainer, 2026-12-18: "Can we work on the swing strings on the guitars", and "let us try the following: only
highlight the part of the strings that is sounding, not the part between finger and head of the guitar."

- Each string is drawn in stretches: ten over the part that sounds (the bridge to the fret that stops it, the nut for
  an open string), then the fret once more and the nut (`StringSwing.ringAt`). The points are placed anew in every
  frame (`StrungInstrument.play`), so the lit part ends sharply at the fret, whichever it is.
- The swing (`StringSwing.swing`): to the side, a bow over the sounding part, 1.6 mm on the lowest string down to 55 %
  of that on the highest, 19 times a second and 9 % quicker with each string, as strong as the note's light
  (`NoteLight.level`), so it fades with the note and is damped at its end. A function of the show's time alone.
- The light: the sounding part as before, the rest of the string only the stage's base glow.
- Still one draw for the strings. Spec: `StringSwingSpec`, five mutants killed. One blind review round, clean.
- Open: the maintainer's look in motion (how far, how fast); points 1, 2, 3 and 5 are not begun.

## Acceptance

- A pressed string dips under its finger, at most 2 mm; a struck string wobbles and settles as its note fades.
- No thumb shows through a neck in any close shot; the necks look slimmer and rounded; the maintainer's look.

## History

- 2026-12-16: created.
- 2026-12-18: point 4 built, and the light only on the sounding part.
- 2026-12-18: IN PROGRESS.
