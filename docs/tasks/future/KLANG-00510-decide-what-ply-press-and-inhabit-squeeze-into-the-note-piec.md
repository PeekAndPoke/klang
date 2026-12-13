# KLANG-00510: Decide what ply, press and inhabit squeeze into: the note piece or the whole note

> **Status (2026-12-11): IDEA.** From KLANG-00508; a decision about meaning for the maintainer.

**Note (2026-12-13):** KLANG-00508 was parked, not merged (branch `exp/onset-flag`). Where this ticket speaks of
KLANG-00508's code, it means that branch; main still decides isOnset by comparing the whole and the part.

## Why this exists

Klang's `_bindSqueeze` (so `ply`, `press`, `pressBy` and every squeeze bind), `PickSqueeze` (`pickSqueeze`,
`inhabit`) and `pickRestart` squeeze into, or restart at, the outer event's PART: the piece of the note the query
sees. Strudel's `squeezeJoin` and `restartJoin` use the WHOLE note. On a note longer than a cycle the two differ:
Klang plies each cycle's piece, Strudel plies the note once over its whole length.

KLANG-00508 measured the difference (its worktree patch `tmp/k508/wholesqueeze-w1.patch`, git-ignored):

- With the whole-squeeze, `ply`, `press` and `pickRestart` follow Strudel's law everywhere, split queries agree far
  better (halves 501 inconsistent rows against 1434 on main), and the clip of each stretch site's result to its query
  becomes safe.
- But songs rely on the part-squeeze. Noch seltsamere Dinge's bass, `note(bass_pat).slow(16).ply("<2 4 8 16>")`
  with each note 64 cycles long, is "played in eighths" only because `ply` squeezes into each cycle's piece. With the
  whole-squeeze, `ply(2)` gives two notes 32 cycles long and the bass line nearly vanishes from cycle 28 on.
- KLANG-00508 shipped with the part-squeeze kept (the maintainer, 2026-12-11). Its known limits under one-tick
  shifts (ply and squeeze over a stretched sliver) come from this choice.

## Decide before implementing

- Which meaning Klang wants: Strudel's (a note is plied once over its whole length) or Klang's (each cycle's piece is
  plied). Or both, as two words.
- If the whole-squeeze: how songs that ply long notes are rewritten (for example a ply on a per-cycle segment), on
  the maintainer's word only.

## The work

To be written after the decision.

## Acceptance

To be written after the decision.

## History

- 2026-12-11: created from KLANG-00508 (whole-squeeze tried, not landed because it changes a song).
