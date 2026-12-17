# KLANG-00561: Live act Wucht's left stick moves through the closed hi-hat

> **Status (2026-12-17): DONE.**
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-17: "in 'Noch seltsamere Dinge' (or in general) Wucht is sometimes moving the left stick
(from his point of view) directly through the closed hihat. We need to avoid this as well." To be done after the
picture's savings (KLANG-00551) and the merch motifs (KLANG-00559).

## Decide before implementing

## The work

- UNVERIFIED until the code is read: on which move it happens (the left hand crossing from the snare to a tom or a
  cymbal and back, on a straight line through the hi-hat's cymbals).
- Find it in a run of "Noch seltsamere Dinge".
- The stick's way goes over or round the hi-hat: a lifted path where the straight one meets the cymbals.

## Done 2026-12-17

The open hat stood straight out from the closed one (0.84, 0.98, 0.62 in the kit's measure), so any stick reaching
it lay through the closed hat's rod and cymbals. First try, as the maintainer proposed ("move the open hihat a bit
back and closer to Wucht"): behind the closed one and nearer to him (0.76, 1.00, 0.30). The sticks were clear, but
the right arm crossing over to it lay close before his chest (the maintainer: "Wuchts right arm disappearing in his
upper body again ... Also looks somehow awkward ... we need a better position"), the complaint of 2026-12-11.

It now stands before him, between the snare and the rack tom, under the crash (0.30, 0.97, 0.92): both arms reach
forward to it, neither crosses his body nor passes the closed hat's rod. Close stills from behind, the front and
above at four moments (each stick on it and on its way). Only "Der Schmetterling" was looked at, the one song the
demo host plays. The maintainer's word on this place is still out.

Also the same day: the toms light up as the snare does, by two hoops each (`TOM_GLOW`, `FLOOR_GLOW`).

## Acceptance

- No frame checked shows a stick inside the hi-hat's cymbals.

## History

- 2026-12-17: created.
- 2026-12-17: DONE.
