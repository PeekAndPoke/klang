# KLANG-00511: swing and stretchBy map each piece through its note's map

> **Status (2026-12-11): IDEA.** Follow-up of KLANG-00508 review round 5

## Why this exists

`swingBy` (SwingPattern, both branches) and `stretchBy` (lang_tempo_speed, applyStretchBy) scale each piece's
part around the piece's own begin, not through the map of its whole. So the pieces of one note stop tiling their
whole: a note cut at a cycle line comes back as two pieces with a gap between them. Main has this too.

Under KLANG-00508 the onset flag is stored, and `press` puts its strike at a point that can fall into the gap. The
piece that holds the point is a cut (not an onset), so nothing strikes. Measured in KLANG-00508 review round 5
(strikes, law = one per note):

- `seq("0 1 2 3 4 5 6 7").late(1/16).swing(4).press()`, cycles 1 to 6: 42 (main, 54f4e7d90 and the law 48).
- `seq("0 .. 6").late(1/17).swingBy(1/3, 4).press()`, 8 cycles: 48 (main, base, ref 56).
- `seq("<0 1> [2 3] 4").late(1/17).late("0 0 0 0 0").stretchBy(0.5).press()`, 8 cycles: 24 (main, base, ref 32).
- In the reviewer's sweep 20 of 7488 press rows are hit (swing 13, stretchBy 4, mask 1, focus 2).

The maintainer accepted it as a known limit of KLANG-00508 (2026-12-11).

## Decide before implementing

- A partial fix was tried: map the part through the whole's map in both swing branches. It fixed the late(1/16)
  row and 21 press rows, but 6 press rows newly lost notes, and the 1/17 row stayed at 36 of 42. The full fix needs
  swing and stretchBy to ask their source far enough outward so each note's pieces tile its mapped whole across
  queries.

## The work

## Acceptance

- The rows above give the law's counts; nothing right at main or after KLANG-00508 gets wrong.

## History

- 2026-12-11: created.
