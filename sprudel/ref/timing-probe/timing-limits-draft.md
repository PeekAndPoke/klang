# Sprudel timing: known limits

What main's timing code gets wrong today, with a repro for each case. Measured on main's timing code as of
2026-12-13 (no timing change since commit 1d64f719d).

## In short

- Main decides whether a piece of a note is the note's start by comparing two numbers:
  `isOnset = whole.isValid && whole.begin.ticks == part.begin.ticks` (`SprudelPatternEvent.kt`). Playback keeps
  only those pieces (`SprudelPattern.queryEvents`).
- Time is counted in integer ticks, `T = 691891200` a cycle. Every map (`fast`, `slow`, a `seq` step, a squeeze,
  `rev`, a shift) rounds the whole and the part on their own. Two numbers that were equal can end a tick apart, or
  two that were apart can meet. A chain of maps can then lose a strike, strike a note twice, or strike a sliver.
- No current song hits any of these. Every built-in song gave the same onsets (beyond sub-tick rounding) on main,
  on KLANG-00508's branch and on the two experiments below. Most cases need a shift of a tick or so, which a song
  gets only from rounding: a value that is not a whole number of ticks (1/17, 1/19, 1/23 of a cycle), stretched or
  reflected.
- Some entries are not about rounding at all (they fail with exact time too). They are marked "structural".
- To check a new case: write it as a behaviour test next to the 20 below, and run the probe (see "How to measure").

**Notation.** One tick is `1.0 / 691891200` of a cycle. `x4 = seq("0 1 2 3")`, `x17` and `x19` are
`seq("0 1 ... 16")` and `seq("0 1 ... 18")`. `p = seq(x4.early(tick), x4)`. `one = seq("9").compress(0.0, tick)`
(a note one tick long). `tw(f, inner) = seq("0").tweak("x").slow(f).tweaks(mapOf("x" to { _ -> inner }))`.
Counts are onsets over the cycles named, asked one whole cycle at a time unless the entry says halves or thirds.

**References.** "Right" is one of:

- the exact reference: the timing code of 54f4e7d90 run with `T = 670442572800` (T times 969, so 1/17 and 1/19
  are whole ticks and rounding is almost nil);
- the law a behaviour test states (each note once, in its slot; a slot plays the note at its start);
- for steps of 23 and 29: main's own code with T times 667.

**Fix pieces.** Where an entry names a fix on branch `exp/onset-flag` (commit 0a27f078a, KLANG-00508, parked),
the function sits in `sprudel/src/commonMain/kotlin/timing/` on that branch unless a file is named. Almost all of
them rely on the branch's stored onset flag (decided where a piece is cut, carried by every time map). None of them
ports to main alone.

## The 20 behaviour tests

KLANG-00508's `TickRoundingOnsetSpec` tests, ported to main's API. On main 13 of 20 fail, with 62 failing
assertions. KLANG-00508's branch passes all 20. The entries below cite them by their title. The 7 that pass on
main: rev and revv onset pieces, the nudge under `slow(3)`, the 8000-note slot, a cut never makes a start, `rev`
over a late stretch, the fine 4480 slot, and "every place cuts" (tweaks, voicing, degrade, picks).

## Lost strike

### L1. A one-tick note under a compression rounds away

- Repro: `one.fast(3.0)`, 8 cycles, in 1, 2 and 3 queries a cycle.
- Main 0, right 24 (the law). More of the same, main against right: `seq(one, x4, x4)` 64 / 72;
  `seq("0 0 0").tweak("x").tweaks(mapOf("x" to { _ -> one }))` 0 / 24; `one.rev(3)` over 9 cycles 0 / 9;
  `seq(one, one).swingBy(0.75, 1)` 8 / 16; `seq(one, one).fastGap(3.0)` in sixth-cycle queries 0 / 16.
- Why: the compression maps both ends of a one-tick span into less than a tick. They round to the same tick, the
  piece has zero length, and nothing plays it.
- Musical relevance: low. No musical note is a few ticks long. Such pieces come from rounding dust (a head a tick
  before a line), so this limit mostly shows up inside other entries.
- Fix: `withOnsetTickKept` and `withTickKeptIfCompressed` (`query_edges.kt`): a compression keeps one tick of a
  start it would round empty. Called from `SequencePattern`, `PickSqueezePattern`, `TweaksPattern` and the snap.
- Tests: "a head never rounds to nothing", "no event has a zero-length part".

### L2. pickReset and pickRestart under a 17-cycle selector lose a head a tick before the line

- Repro: `seq("0").slow(17.0).pickReset(listOf(x4.early(tick))).late(tick)`, 34 cycles.
- Main 104, right 138 (the exact reference: each quarter once, plus two strikes where the selector restarts).
  The first quarter of every cycle after cycle 0 is missing. The same with `pickRestart`, and with the selector
  spelled `fast(1.0 / 17)`, `focus(0.0, 17.0)` or `bite(1, seq("0").slow(17.0))`. `pick` is right on main.
- Why (not traced line by line): the head of note 0 lies one tick before each cycle line. The reset maps the query
  through the 1/17 stretch and rounds, the head drops out of the cycle before, and the cycle after holds only the
  cut rest of the note.
- Musical relevance: low. It needs a selector stretched by a factor that does not divide T, plus a shift of a tick.
- Fix: `keptByQuery` (`query_edges.kt`) and `withSpansDecided` (`onset_decision.kt`, used in `PickResetPattern` and
  `PickRestartPattern`).
- Test: "a stretched selector keeps the piece just before its boundary, and a slot reads the note at its start".

### L3. struct and pressBy after swing lose notes inside a swung note (structural)

- Repro: `s("hh*8").swing(4).struct("1(3,8)")`, 16 cycles.
- Main 32, right 48 (the law; the exact reference gives 32 too). `x4.early(1.0 / 16).swing(4).struct("1(3,8)")`:
  0 / 48. With a nudge, 34 cycles, main against the exact reference:
  `seq("0 1 2 3 4 5 6").late(tick).swing(4).pressBy(0.75)` 204 / 238;
  `seq("[0,8] 1 2 3").late(tick).swing(4).pressBy(0.75)` 136 / 170.
- Why: `swingBy` scales each piece around its own begin, not through its note's map. The pieces of a note cut at a
  line stop tiling the note, and a slot's start or a pressed start falls into the gap between them.
- Musical relevance: medium. Swing followed by a euclid `struct` is a plausible line in a song.
- Fix: KLANG-00511 (open). A "swing reach" on the KLANG-00508 branch fixed the nudged rows and was reverted.

## Double strike

### D1. A note a tick early inside a seq step, a fastGap or a squeeze is struck twice

- Repro: `seq(x4.early(tick), x4)`, 8 cycles.
- Main 72, right 64 (exact reference and law: once per note, in its slot). Main against right:
  `seq(x4, x4.early(tick))` 72 / 64; `x17.early(tick).fastGap(2.0)` 144 / 136; both again under `stretchBy(2.0)`;
  `seq("0 0 0").squeeze(listOf(x4.early(tick)))` 120 / 96. Over 34 cycles `p` gives 306 against 272.
- What follows changes it, though it should change nothing: `p.add(1)` gives 272 and other places than `p`;
  `p.ply(2)` 544 against 612; `p.off(0.25, { it })` 578 against 544.
- Why: the step halves the time. Note 0's whole begins half a tick before the step and rounds onto the step's start,
  where its cut piece begins too, so the cut passes as a start. The head of the next note at the step's end is struck
  as well.
- Musical relevance: low. It needs a source shifted by about a tick before it is compressed.
- Fix: the stored flag with `withPartCut` (`onset_decision.kt`) at every cutting site; `withOnsetTickKept` in
  `SequencePattern`; `keptByQuery` in `FastGapPattern`.
- Tests: "a note a tick early inside a seq or a fastGap is struck once, in its slot", "a carried onset survives every
  later bind and control", "no event has a zero-length part".

### D2. fastGap then fast after a tick shift

- Repro: `x17.late(tick).fastGap(1.0 / 17).fast(2.0)`, 4 cycles.
- Main 16, right 12 (54f4e7d90 and the exact reference). Main strikes value 16 at every cycle start besides value 0.
- Why: the last note's head, shifted a tick over the cycle line, comes back as a piece whose whole and part begin
  round to the same tick, so it passes as a start next to the real one.
- Musical relevance: low (a tick shift into a fastGap with a step that does not divide T).
- Fix: `keptByQuery` in `FastGapPattern` on the branch. A KLANG-00513 candidate breaks this row again (20 against
  12): the two pull in opposite directions.
- Test: "the cases of KLANG-00508: each note once, in its slot".

### D3. A stretch's snap makes a cut inside its query a second start

- Repro: `x4.early(tick).late("0 0 0 0").slow(2.0)`, 16 cycles.
- Main 48, right 32 (the law). Main against right: `x4.late(tick).late("0 0 0 0").rev(2)` 112 / 64;
  `seq(p.stretchBy(0.25), x4)` 208 / 192; `tw(2.0, x4.early(tick).late("0 0 0 0"))` 48 / 32;
  `tw(3.0, x4.early(tick).late("0 0 0 0"))` 38 / 22; `x4.early(tick).late("0 0 0 0").fastGap(0.5)` in halves
  48 / 32.
- Why: a patterned shift splits the query at each step, so it cuts notes there. The stretch's snap (KLANG-00506)
  moves the note's whole onto a grid line. Where the cut piece begins on that line too, the comparison calls the cut
  a start.
- Musical relevance: low to medium. A patterned shift (`late("0 0.01")`, `nudge` per step) cuts notes in every
  song that uses one; the double strike needs a tick of dust on top.
- Fix: `withSpansOnGrid` (`grid_snap.kt`): the snap strikes a moved start only if it was a start already or begins
  at its query's begin.
- Tests: "a snap never strikes a cut inside its query", "tweaks keeps a snapped head, shuffle keeps a cut no start".

### D4. press strikes a note once for each piece a patterned shift cuts it into (structural)

- Repro: `note("c").late("0 0 0 0").press()`, 8 cycles.
- Main 16, right 8 (the law). `n("0 1").late("0 0 0 0 0 0 0 0").press()` 32 / 16;
  `s("bd").late("0 0").pressBy(0.25)` 16 / 8. No tick shift is involved.
- Why: `press` and every squeeze bind squeeze into the piece (the part), not the note. Each cut piece makes its own
  pressed note, and more than one of them passes as a start.
- Musical relevance: medium. `press` after a per-step shift is plausible in a song.
- Fix: `withSqueezedStartsStruck` (`onset_decision.kt`): only the first outer piece that holds a pressed note's
  begin strikes it. What a squeeze should squeeze into is KLANG-00510.
- Test: "a squeeze strikes each pressed note once in its query".

## Sliver struck

### S1. zoom, fast(0.5) and a 7-tick shift strike notes that should not sound

- Repro: `seq("0 1 2 3").slow(4.0).zoom(0.25, 0.75).fast(0.5).late(7 * tick)`, 34 cycles.
- Main 17, right 0 (54f4e7d90 and the exact reference: no note starts inside zoom's window).
- Why (not traced line by line): a piece cut at the window's edge, mapped through `fast(0.5)` and the shift, gets
  whole and part begins that round to the same tick, so the cut passes as a start.
- Musical relevance: low.
- Fix: the window law in `zoom` on the branch (`lang/lang_structural_window.kt`, through `_mapEventsOnGrid` and
  `keptByQuery`).
- Test: "the cases of KLANG-00508".

### S2. zoom over a nudged off-grid source strikes three notes where two are due

- Repro: `x17.late(1.0 / 17).early(tick).zoom(0.0, 2.0 / 17)`, 34 cycles.
- Main 102, right 68 (54f4e7d90, both references and zoom's window law). The three: step 16 (its start a tick
  before the window, snapped onto the window's line), step 0, and a 14-tick sliver of step 1 at the window's end.
- Why: the snap pulls a start from just outside the window onto its line, and the window's end leaves a sliver whose
  begins round together.
- Musical relevance: low.
- Fix: none found. The KLANG-00508 branch gives 102 too (an accepted limit there).

### S3. ply after a 17-cycle stretch plies the tick a shift leaves behind

- Repro: `x17.slow(17.0).ply(2).late(tick)`, 34 cycles.
- Main 102, right 68 (the exact reference: two per cycle).
- Why: `ply` squeezes into each cycle's piece of a note. After the shift each cycle begins with a one-tick piece of
  the previous note, and `ply` turns that sliver into a struck note too.
- Musical relevance: low (needs a tick shift). `ply` over notes longer than a cycle is common in songs; that alone is
  right.
- Fix: `withSqueezedStartsStruck` (`onset_decision.kt`); the squeeze's meaning is KLANG-00510.
- Test: "the cases of KLANG-00508".

### S4. rev of a step a tick late strikes the leftover tick

- Repro: `seq(x4, x4.late(tick), x4).rev()`, 34 cycles.
- Main 442, right 408 (the law).
- Why: the late step leaves a one-tick piece of its last note in the next step. `rev` reflects part and whole on
  their own, and after the reflection the cut piece begins where its whole begins.
- Musical relevance: low.
- Fix: `withSpansDecided` in `ReversePattern` and `keptByQuery` (a cut piece rounded empty is dropped).
- Test: "no event has a zero-length part".

## Split-query inconsistency

Playback asks whole cycles (`KlangPatternScheduler`, `fetchChunk = 1.0`, from cycle 0), so these do not reach a song
directly. They matter to any reader that asks other windows, and inside a pattern: a patterned shift or a slot
splits the query its source sees (D3 is one result).

### Q1. Halves, thirds and shifted windows strike other notes than whole cycles

- Probe: the composition sweep (4284 rows), each row asked in whole cycles, halves, thirds and whole cycles shifted
  by one tick, onsets in cycles 1 to 33 compared.
- Rows inconsistent, halves / thirds / shifted: main 1434 / 2481 / 1941; exact reference 1350 / 2498 / 2280;
  KLANG-00508's branch 792 / 1308 / 2062. On main the sites with most inconsistent rows: for halves the squeeze and
  `tweaks` (191 each) and `fastGap` (149); for shifted windows `fastGap` (238), `slow(17).rev(17)` (208) and `rev(17)`
  (189).
- Repro from the tests: `p` asked in windows that begin an eighth into each cycle strikes one note more near the
  first window edge than whole cycles do, and the lists are one off from there.
- Why: the same rounding as in D1 and D3, plus structural causes. The exact reference is inconsistent in about as
  many rows as main, so most of it is not rounding.
- Musical relevance: low today (see above).
- Fix: on the branch, `keptByQuery` and `withSpansOnGrid(queryFrom)` (each piece belongs to the query that holds its
  begin). Halves and thirds improve there; shifted windows get worse.
- Test: "what a stretch asks outward strikes in one query only, and a slot plays no empty piece".

### Q2. tweaks hands every inner note of the cycle to each query piece (structural)

- Repro: `tw(2.0, x4)`, 16 cycles.
- Main: 32 whole, 64 halves, 96 thirds, 128 quarters. Right: 32 in each. `tw(1.0, x4)`: 64 whole, 128 halves.
- Why: `TweaksPattern` ignores its query within the cycle and returns parts outside it.
- Musical relevance: none in playback today (whole cycles are right).
- Fix: KLANG-00512.

### Q3. press in split queries strikes a pressed note in two queries (structural)

- Repro: `seq("[0,1]").press()`, 8 cycles, in halves.
- Main 32, right 16 (the law). `seq("0 1 2").bite(4, "0 2 1 3").press()` in thirds, 34 cycles: 170 / 136;
  `seq("0 1").slow(3.0).linger(0.25).press()` in thirds: 68 / 34. Whole cycles are right.
- Why: the pressed note begins on one query's end and the next query's begin, or the outer pieces reach past the
  query; each query decides on its own.
- Musical relevance: none in playback today.
- Fix: `withSqueezedStartsStruck` (`onset_decision.kt`). On the branch halves can then lose a note instead (an
  accepted limit there).
- Test: "a squeeze strikes each pressed note once in its query".

## Slots (struct, segment, euclid)

The law: a slot plays the note that sounds at the slot's start, every voice of it, once. In the probe's slot rows
(`struct` with 4, 13 and 17 steps, `segment(4)`, `segment(17)`, `euclid(3, 8)`, 1836 rows) main breaks the law in
926 rows (890 outside `fastGap`), the exact reference in 910, KLANG-00508's branch in 396. Most of it is structural.

### T1. A slot over a stretched source shifted off the grid loses hits

- Repro: `x17.late(1.0 / 17).slow(17.0).struct("1 1 1 1 1 1 1 1 1 1 1 1 1")`, 34 cycles.
- Main 250, right 442 (the exact reference and the law: 13 a cycle). The same with `fast(1.0 / 17)`,
  `focus(0.0, 17.0)`, `bite`, a squeeze, `take(2)` (238) or `drop(15)` (272) in place of `slow(17.0)`. Without the
  shift, under a reflection: `x17.slow(17.0).rev(17).struct(13 ones)` 430 / 442.
- In the probe, 13-, 17-step `struct` and `segment(17)` make 364 of the 419 rows without nudges where main differs
  from the exact reference. 54f4e7d90 at main's T gives 250 too, so it is rounding, not main's newer code.
- Why (not traced line by line): 1/17 of a cycle is not a whole number of ticks. The slot's query goes through the
  shift and the stretch and back, each step rounds, and the piece a slot gets does not begin where the comparison
  wants it.
- Musical relevance: low to medium. It needs a shift that does not divide T (1/17, 1/19, 1/23); sixteenths and
  triplets are safe.
- Fix: `slotPieces` and `piecesInSlot` (`slots_and_sampling.kt`, used by `StructurePattern`, `SegmentPattern`,
  `EuclideanPattern`): the slot decides the onset from its own whole.
- Test: "the cases of KLANG-00508".

### T2. A slot plays the tick of dust at its edge instead of its note

- Repro: `seq("0 1").late(tick).struct("1 1")`, 4 cycles.
- Main strikes values 1, 0 in each cycle; right 0, 1. The same with `euclid(2, 2)` and `segment(2)`.
  `seq("0 1").early(tick).struct("1 1")`: each slot comes back as a cut piece plus a tick of the next note (no piece
  fills its slot). `seq("0 1").slow(17.0).late(tick).struct("1 1 1 1")`, 34 cycles: the first slot of each new note
  plays the old note (4 wrong values of 136). 19 notes squeezed into 17 cycles under `euclid(3, 8)`: 21 of 51 hits
  play the wrong note.
- Why: the slot takes the first piece in it. A tick late, that piece is the one-tick tail of the note before.
- Musical relevance: medium when it happens: the wrong pitch is audible. It needs a tick of offset in the source.
- Fix: `piecesInSlot` (`slots_and_sampling.kt`) sweeps pieces narrower than a grid line from a slot's edges.
- Test: "a slot starts with the note meant to be at its start".

### T3. euclid strikes a note that begins after its step's start (structural)

- Repro: `seq("0 ~ 1 ~").euclid(3, 5)`, 2 cycles.
- Main strikes value 0 at 0, value 1 at 0.4, value 0 at 1, value 1 at 1.4. Right: 0 at 0 and 0 at 1, as
  `struct("1(3,5)")` gives. `seq("~ 0").fast(3.0).euclid(3, 8)`: main 2 strikes, right none.
- Why: main's `euclid` takes any note that begins inside a hit's step. `struct` reads the step's start, where a rest
  gives no hit.
- Musical relevance: medium. `euclid` over a pattern with rests shows it with no tick involved; no current song does
  that.
- Fix: `EuclideanPattern` through `slotPieces` on the branch.
- Test: "euclid on a pattern is struct with the same rhythm, a rest at a step's start included".

### T4. euclid plays one voice of a chord or a stack (structural)

- Repro: `note("[c,e,g] [d,f] a").euclid(3, 8)`, 17 cycles.
- Main 51, right 102 (the law, as `struct("1(3,8)")` strikes). `s("bd, hh hh hh, ~ sd").euclid(3, 8)`: 51 / 119.
  `note("[c,e,g] [d,f] a").euclid(5, 8).slow(3.0)`, 24 cycles: 56 / 88.
- Why: main's `euclid` keeps one piece a hit; `struct` keeps every voice.
- Musical relevance: medium to high: `euclid` over a chord loses notes audibly. No current song uses it that way.
- Fix: `EuclideanPattern` through `slotPieces` on the branch.
- Test: "every voice of a stack reaches a slot's edge".

### T5. A slot slowed over a cycle line is struck again after the line

- Repro: `seq("0 1").euclid(2, 2).slow(3.0)`, 24 cycles.
- Main 32, right 16. `note("[c,e,g] [d,f] a").struct("1(5,8)").slow(3.0)`: 112 / 88 (for `euclid` on the same, see
  T4).
- Why: each hit lasts 1.5 cycles and the cycle query cuts it. The piece after the line passes as a start again.
- Musical relevance: medium. A slowed euclid rhythm is plausible in a song.
- Fix: `slotPieces`: a hit's whole is its whole step.
- Test: "every voice of a stack reaches a slot's edge, and a split query strikes a euclid hit once".

## Nudges

A nudge is a shift of 1, 3 or 18 ticks, early or late, before or after a stretch site. The probe's nudge rows
(5 sources, 7 sites, 420 rows over 13 cycles) compare each against the un-nudged exact reference shifted by the
nudge. Totals, rows losing notes / notes lost / rows with an extra strike / extra strikes:

| | rows lost | notes lost | rows extra | extra |
|---|---|---|---|---|
| main | 34 | 262 | 67 | 67 |
| exact reference | 30 | 222 | 42 | 42 |
| KLANG-00508 branch | 38 | 291 | 63 | 63 |

The behaviour test "a nudge moves notes, it does not remove them" (`seq("0 1").slow(3.0).early(tick)` and
`early(3 * tick)`) passes on main.

### N1. A squeeze nudged a tick early after the site loses notes

- Repro (the probe's site, an internal join behind the squeeze): `seq("0").slow(3.0)._fmap { x4 }._squeezeJoin()`
  then `.late(-tick)` (that is, one tick early), 13 cycles.
- Main loses 8 notes, the exact reference none. With `seq("0 1")`: 7 against 3; with `x17`: 8 against 0. The same
  with 3 ticks. These six rows are the 40 notes main loses beyond the reference.
- Why: not traced.
- Musical relevance: low (a squeeze over 3 cycles, nudged by ticks).
- Fix: none known. The KLANG-00508 branch loses as many here.

### N2. A note nudged a tick early before a stretch is struck once more than the probe expects

- Repro: `x4.late(-tick).slow(3.0)`, 13 cycles (and `slow(1.5)`, `fast(1.0 / 3)`, `focus(0.0, 3.0)`, `slow(9.0)`,
  `slow(17.0)` and the squeeze, over the probe's five sources).
- Main strikes one note more than the shifted reference, in 25 rows. That is the difference between main's 67 and
  the reference's 42.
- Why: probably the note at cycle 0, nudged before cycle 0, pulled back onto 0 by the stretch's snap. The probe
  expects it before cycle 0 and outside its window. If so, it is the snap at work, not a double strike.
- Musical relevance: none if the reading above holds.
- Fix: none needed if so.

## Controls read at the wrong time

### C1. A control under a stretch, read at a nudged note's start, reads nothing

- Repro: `seq("0 1 2 3").late(12 * tick).gain(seq("1 2 3 4").late(0.25).slow(4.0))`, cycles 0 and 1.
- Main gives no gain to any of the 8 notes; right 4, 4, 4, 4, 1, 1, 1, 1 (54f4e7d90, the exact reference).
  Without the 12-tick shift every note gets its gain. Also: `seq("0 1 2 3").late(3 * tick).slow(4.0)` sampled with
  `sampleAt` at each onset's own begin returns nothing at all 34 onsets; right c % 4.
- Why: `sampleAt` asks a window one tick wide. A stretch maps it to less than a tick, which rounds onto the step
  before or to nothing, and the snap moves a start by a few ticks.
- Musical relevance: medium when it happens: a note without its gain, pan or cutoff falls back to the default. It
  needs a note a few ticks off the control's grid.
- Fix: `sampleAt` on the branch asks a window one grid line wide (`slots_and_sampling.kt`). Its price there: in a
  rest it can read the next event up to a grid line early.

### C2. A ramp read at a cycle line reads the end of its previous cycle

- Repro: `x17.late(1.0 / 17).slow(17.0).rev(17).gain(saw.slow(11.0))`, the note at cycle 11.
- Main 0.9999999986, right 0.0. `seq("0 1 2 3").late(tick).gain(saw.slow(4.0))`, the first note of cycle 4:
  main 0.99999999566, right about 0 (exact reference 3.6e-10).
- Why: the note's start, mapped back through the stretch or the reflection, rounds to a tick before the line, so the
  sample lands at the top of the previous ramp.
- Musical relevance: medium: a sweep or fade that restarts on a bar line jumps to its top for one note.
- Fix: the KLANG-00508 branch gives 1.4e-9 and 0.0 (which of its pieces does it was not traced).

### C3. The snap can move a stretched note's end up to f + 1 ticks

- The stretch's snap (KLANG-00506, on main) moves a whole's ends onto the grid with a slack of f + 1 ticks for a
  stretch by f. A control sampled in those ticks reads the stretched note, not the next one. Not measured on main;
  it follows from the snap. Recorded as decision 3 of KLANG-00508.
- Musical relevance: very low (a few ticks at a note's end).

## Steps that do not divide T

### P1. Steps of 23 and 29 behave like steps of 17

- Probe: the composition sweep with steps 23, 29 and 46, shifts of 1/23 and 2/23, sites stretched by 23. Reference:
  main's own code at T times 667, where 1/23 and 1/29 are whole ticks.
- Main matches it in 2416 of 2856 rows without nudges (with 17: 2437 of 2856 against the exact reference), and in
  3243 of all 4284 rows (with 17: 3381). As with 17, `struct` with 13 and 17 steps and `segment(17)` make most of
  the difference (364 of 440 rows), then `jux` (42). Some rows differ only in the sixth decimal of a printed start
  (under a tick), so these counts are an upper bound.
- Musical relevance: low; 23 or 29 steps, or shifts by 1/23, are rare.
- Fix: as T1. A finer T does not help in general (below).

## What was tried and not taken

The KLANG-00508 ticket's section "Parked (2026-12-13)" has the table and the reasons; in short:

- **Doubles inside CycleTime** (branch `exp/tick-doubles`): brought back three classes main had fixed. Dropped.
- **A finer T alone** (branch `exp/finer-t`, T times 17 and T times 323): no song change, nudges as the exact
  reference, but the same 13 behaviour tests fail, and T times 323 makes shifted windows worse. If ever one factor,
  17.
- **KLANG-00508 itself** (branch `exp/onset-flag`, commit 0a27f078a): passes all 20 behaviour tests and fixes most
  entries above, but it is a large change with its own known limits. Parked on the maintainer's word.

A case a song runs into is fixed on its own, small, and measured with the probe and the behaviour tests.

## How to measure

Neither tool is on main.

- **The behaviour tests.** `sprudel/src/commonTest/kotlin/pattern/TickRoundingOnsetSpec.kt` on branch
  `exp/finer-t`, commit 993ff30dd: the 20 tests under `assertSoftly`, so every failing assertion is listed. Commit
  5190136a3 has them without `assertSoftly`. Both sit on main's timing code (no timing change on main since
  1d64f719d). To run them against a newer main, take that file from 993ff30dd into a worktree of main and run
  `:sprudel:jvmTest --tests io.peekandpoke.klang.sprudel.pattern.TickRoundingOnsetSpec` through
  `console/with-build-lock.sh`. Expect 13 failing tests, 62 failing assertions.
- **The probe.** `ProbeSpec.kt`, a scratch JVM spec, is committed nowhere: it lives in the git-ignored `tmp/`
  folders of the experiment worktrees (`klang-exp-finer-t/tmp/ft/probe/`, `klang-exp-ticks/tmp/td/probe/`; the
  23/29 variant in `probe23/`). To run it, copy it to `sprudel/src/jvmTest/kotlin/ProbeSpec.kt`, set its output
  path (an absolute path near its end), and run `:sprudel:jvmTest --tests io.peekandpoke.klang.sprudel.ProbeSpec`
  under the lock, without incremental Kotlin compilation. Then compare against the reference outputs with the
  scripts next to it (`table.py`, `comp.py`, `analyse2.py`). The exact reference is 54f4e7d90 with
  `T = 670442572800`; the 23/29 reference is main with T times 667 (`setT.py` shows how T was swapped).
- **Songs.** `SongOnsetProbeSpec.kt` (same folders, also scratch) dumps every onset of every built-in song over 64
  cycles; `songs.py` compares two dumps as multisets.
