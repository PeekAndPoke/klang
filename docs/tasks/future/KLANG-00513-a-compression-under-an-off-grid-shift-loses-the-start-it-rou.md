# KLANG-00513: a compression under an off-grid shift loses the start it rounds onto its query's begin

> **Status (2026-12-11): IDEA.** Known limit of KLANG-00508 (review round 9)

**Note (2026-12-13):** KLANG-00508 was parked, not merged (branch `exp/onset-flag`). Where this ticket speaks of
KLANG-00508's code, it means that branch; main still decides isOnset by comparing the whole and the part.

## Why this exists

After KLANG-00508, two frames disagree on who owns a start. A compression (`fast(n)`, `linger`, `hurry`) asks its
source from a rounded position; the source's `keptByQuery` clears the onset of a note a few ticks before that ask;
the map back (`divBy`, nearest tick) rounds the note exactly onto the outer query's begin, so that query keeps it
with its onset cleared, and the query before drops it because it begins on that query's end. No query strikes it.

It needs a step that does not divide T (17, 19, 23, 49, ...); musical subdivisions are safe and no built-in song
hits it. Measured in KLANG-00508 review round 9, 17 cycles, now / main (main = 54f4e7d90 = the exact reference =
the law):

- `s("hh*8").fast(17).late(1/17)`: 2295 / 2312.
- `s("bd*2, hh*3, ~ sd").fast(17).late(1/17)`: 1700 / 1734 (halves 1683).
- `note("[c,e]*2 g").fast(17).late(1/17)`: 1411 / 1445.
- `seq("0 1 2 3").linger(1/17).late(1/17)`: 272 / 289.
- `note("[c,e,g] [d,f] a").linger(1/17).late(1/17)`: 816 / 867 (the downbeat chord).
- `s("hh*8").fast(17).off(1/17, x => x.add(0))`: 4607 / 4624.
- 51 of 288 nested rows; also with `fast(19).late(1/19)`, `fast(23).late(1/23)`, `late(3/17)`, `hurry(17)`.
- It can also strike twice: `sine.range(0, 8).struct("1 1 1").fast(17).late(1/17)`: 884 / 867.

## Decide before implementing

Three candidates were measured in round 9, none ready:

1. Floor the begin in the compression's map back: counts right, but each start moves a tick early into the query
   before; the downbeat where playback starts is still lost; 30 rows go wrong by position.
2. In `_mapEventsOnGrid`, strike a compressed piece the source cut only at its edge when it lands on the query's
   begin: fixes 52 rows, but 4 spec tests strike extra (`p.slow("1 1")` 306 against 272).
3. Ownership by the rounded position: the compression asks the preimage of its rounding (begin =
   ceil((from - 0.5) * k)). Fixes all 51 nested rows, but `x17.late(tick).fastGap(1/17).fast(2)` gives 20 against
   12, and `sine.range(0, 8).mask("1 0 1 1").fast(17).late(1/17)` in halves drops to 170 / 289.

The reviewer recommends working out candidate 3 for fastGap and continuous signals.

## The work

## Acceptance

- The rows above give main's counts; nothing right after KLANG-00508 gets wrong.

## History

- 2026-12-11: created.
