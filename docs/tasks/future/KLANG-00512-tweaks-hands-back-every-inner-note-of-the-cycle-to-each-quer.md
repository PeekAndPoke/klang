# KLANG-00512: tweaks hands back every inner note of the cycle to each query piece

> **Status (2026-12-11): IDEA.** Found in KLANG-00508 review round 6; older than KLANG-00508

## Why this exists

`tweaks` (TweaksPattern) ignores its query within the cycle: each query piece gets every inner note of the outer
part's cycle, with parts outside the query. Query [0, 0.5) returns v0 at [0, 0.5) and also v1 at [0.5, 1.0). So
each inner note is struck once per query piece. Whole-cycle queries are right, which is why songs do not show it.

Measured in KLANG-00508 review round 6, the same on main 8442c9d1f, 54f4e7d90 and the exact reference, with
tw(f, inner) = `seq("0").tweak("x").slow(f).tweaks(mapOf("x" to { _ -> inner }))`, 16 cycles:

| Query split    | tw(2, seq("0 1 2 3")) strikes |
|----------------|-------------------------------|
| whole cycles   | 32                            |
| halves         | 64                            |
| thirds         | 96                            |
| quarters       | 128                           |

Without a stretch, `tw(1, seq("0 1 2 3"))` gives 64 in whole cycles and 128 in halves, in every variant.

## Decide before implementing

## The work

- Query the inner pattern only within the query (or cut what it returns to the query).

## Acceptance

- Each inner note is struck once whatever the query split; whole-cycle results unchanged.

## History

- 2026-12-11: created.
