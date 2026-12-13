# KLANG-00511: swing and stretchBy map each piece through its note's map

> **Status (2026-12-11): IDEA.** Follow-up of KLANG-00508 review round 5

**Note (2026-12-13):** KLANG-00508 was parked, not merged (branch `exp/onset-flag`). Where this ticket speaks of
KLANG-00508's code, it means that branch; main still decides isOnset by comparing the whole and the part.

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

Update after KLANG-00508 round 6: the squeeze's per-note onset decision closes the four rows above in whole
cycles (48, 56, 32; the focus row 272). Note that the main and base numbers above were first recorded wrong; main
and base give 48, 56 and 32. The class is not closed. Rows still wrong after round 7 (34 whole cycles, now / main /
54f4e7d90 / ref):

- `seq("0 1").slow(3.0).late(1 tick).swing(4).pressBy(0.75)`: 11 / 23 / 11 / 23. A note's last piece is a
  one-tick tail and the pressed start lies past it.
- `seq("0 1 2 3 4 5 6").late(1 tick).swing(4).pressBy(0.75)`: 204 / 204 / 204 / 238.
- `seq("[0,8] 1 2 3").late(1 tick).swing(4).pressBy(0.75)`: 136 / 136 / 136 / 170.

Update after KLANG-00508 round 8: euclid now asks its source per hit, as struct does, so it meets the same gap. A
hit inside a swung note gets no piece from its begin (now / main / 54f4e7d90 / ref, law = main):

- `s("hh*8").swing(4).euclid(3, 8)`, 16 cycles: 32 / 48 / 48 / 48. `euclid(5, 8)`: 48 / 80 / 80 / 80.
- `seq("0 1 2 3").early(1/16).swing(4).euclid(3, 8)`: 0 / 48 / 48 / 48; with `early(1/17)`, 17 cycles: 0 / 51.
- `struct("1(3,8)")` over the same sources gives 32 and 0 in all four variants (older than KLANG-00508).

The fix belongs in swing: ask the source over the query's preimage, map each piece by its note's map, and cut to
the query.

Update after KLANG-00508 round 9: a reach was tried (positive swing asks its source from `from - reach`, half a
subdivision times swing plus a tick). It closed the press rows above (23, 238, 170) and the nudged euclid rows,
and fixed swing under `late`, `off` and `slow`. It was reverted on the maintainer's word (2026-12-12) because the
confirmation review found two new faults: a patterned amount strikes notes twice
(`seq("<[0 .. 15] [16 .. 31]>").swingBy("<0.1 0.5>", 2)`: 272 with 16 doubles, main 256 and none; also
`swing("<4 2>")`, `firstOf(2, x => x.swing(2))`), and the early ask hands a slot a piece of a note that has ended
(`note("c d e").late(0.2).swing(4).segment(4)` strikes c again at 0.5; `s("hh*8").late(1 tick).swing(4)
.euclid(3, 8)` 85 against 51). So a reach alone is not the cure; mapping each piece through its note's map is.

Also lost today, and part of this ticket (17 cycles, now / main = law):

- `s("hh*8").swing(2).late(1/16)`: 119 / 136 (halves 102); `.off(1/16, x => x.gain(0.5))`: 255 / 272.
- `s("hh*8").swing(4).slow(1.5)` and `.fast(2/3)`: 85 / 91; `.slow(3)` and `.focus(0, 3)`: 40 / 45;
  `.slow(17)`: 5 / 8; `s("bd*2, hh*3, ~ sd").swing(4).slow(17)`: 5 / 6.

## Decide before implementing

- A partial fix was tried: map the part through the whole's map in both swing branches. It fixed the late(1/16)
  row and 21 press rows, but 6 press rows newly lost notes, and the 1/17 row stayed at 36 of 42. The full fix needs
  swing and stretchBy to ask their source far enough outward so each note's pieces tile its mapped whole across
  queries.

## The work

## Acceptance

- The rows above, including the rows added after rounds 7 to 9, give the law's counts; nothing right at main or after KLANG-00508 gets wrong.

## History

- 2026-12-11: created.
