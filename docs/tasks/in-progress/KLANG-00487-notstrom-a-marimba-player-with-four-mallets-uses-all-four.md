# KLANG-00487: notstrom a marimba player with four mallets uses all four

> **Status (2026-12-15): IN PROGRESS.** Built; the maintainer to look live. Reviewed in four rounds, the last clean; the specs mutation-checked. Whether the motion looks right is for the eye.

## Why this exists

The maintainer (2026-11-26): "Rune (or any Marimba player) when equipped with four mallets actually needs to use all
four. Currently it looks as if only one on each hand is used."

## What is there today

A marimba player holds two mallets in each hand (`Mallets.kt`, `MarimbaPlan.kt`). A hand that plays two notes at
once lands both of its mallets; a hand that plays one note lands its inner mallet on the bar, and the outer one
rides beside it. Most of the marimba's part is single notes, so nearly every blow is an inner mallet's: that is
what the maintainer sees.

## Decide before implementing

Nothing is designed yet. First thoughts, for the maintainer:

- A single note could be given to either mallet of the hand, by where the bar lies: the outer one for a note
  further out, the inner one for a note nearer the middle, so that the hand turns less.
- Runs could go across all four mallets in turn, as players do.
- The plan is told from the notes alone (nothing precomputed), so the choice has to be a rule of the plan.
- Any player with four mallets: the rule belongs to the marimba's plan, not to Rune's sheet.

## The work

The first thoughts above are the design (the maintainer: go, 2026-12-15). The rule is the marimba's plan
(`planMarimba` in `MarimbaPlan.kt`), so it holds for any player with four mallets. Each blow now says which mallets
land (`Landing`: inner, outer, both). A hand plays a single note:

- in a run (its last blow was one note, less than 0.6 s ago) with the mallet on the side the step goes to: from the inner mallet the outer one only for a step outward, from
  the outer one the inner one only for a step inward, else the same one again; on the same bar with the same one
  again (the coordinator's decision at review round 1, the maintainer may revise: taking the other mallet whatever
  the step's way threw the hand a mallet's width past the note, 0.21 every other note);
- else by where the bar lies: the outer mallet for a bar further out than the hand is, the inner one for a bar
  nearer her middle (the plan counts the hand where its last blow left it for 1.5 s, then back at her middle);
- not with the outer mallet where the inner one would then ride beyond the other hand's inner mallet or within half
  a bar of it (a whole bar where that one rides too, review round 3), while that hand is in the way (0.6 s after its
  blow). So two riding inner mallets are never closer than a bar.

A leap needs no rule of its own: for a step beyond half the mallets' distance the run's mallet and the bar's place
agree (review round 3 dropped the run's step bound, which changed no blow).

Which hand plays a single note: the hands in turn, but a note on the other hand's side of its inner mallet, while
that hand is in the way, is the other hand's. Where that inner mallet played, a note up to half a bar beyond it is
still this hand's; where it rides above the bars (its hand played with the outer mallet), a note is this hand's only
at least half a bar on this hand's side of it (review round 2), so no hand strikes under the other's riding mallet;
a note so handed to the hand that played last never lands under the riding mallet of the hand whose turn it was
either, as the two ride a bar apart (review round 3).

Where the outer mallet plays, the inner one rides beside it, further in and above the bars, as the outer one did
before. The player needs nothing new: it already holds the heads at the blow's middle and half. In a line of single
notes that turns at each note, with the hands in turn, the four mallets go 1, 3, 2, 4 and on, as one of the Stevens
permutations does; a scale in one hand stays on one mallet of it. In a run the hand never moves past its note, and
moves back against the melody by at most its mallets' distance less the step. The choice reads only the two hands' last
blows (each blow carries the struck bar's place, `MalletBlow.barX`), so a plan from what the one before carries on
gives the same mallets.

## Acceptance

`MarimbaPlanSpec`: in a two-handed line of single notes that turns, each hand plays both of its mallets, in turn;
in a run a step outward goes to the outer mallet, a step inward to the inner one, and one bar keeps the same one; a
run never moves the hand past its note; a run lasts less than 0.6 s, and out of it the hand is at its middle; out of a run the bar's place decides (from the hand's place,
or her middle after a pause; a leap gives the same mallet); the outer mallet never rides into the other hand; the same notes
give the same mallets however the plan is asked; a note under the other hand's riding mallet is that hand's, and in a
dense line with the hands close together no hand strikes within half a bar of the other's riding mallet, two riding
mallets keep a bar apart and no run moves the hand past its note, on the show's marimbas of several ranges (a
recording's and a live song's); a note handed to the hand that played last does not land under the other's riding
mallet (the reviewer's case on a live song's marimba, 57 to 96). In a still, Rune's hands rock between the two mallets of a line.

## History

- 2026-11-26: created from the maintainer's words.
- 2026-12-15: IN PROGRESS. the maintainer: go (2026-12-15)
- 2026-12-15: BUILT, to be built and tested by the coordinator: a single note goes to either mallet of the hand,
  in turn in a run and by the bar's place out of one (`Landing`, `MarimbaPlan.kt`); five new specs.
- 2026-12-15: review round 1 (reviewer-opus-high): 2 MAJOR, 5 MINOR, 3 NIT; applied. The run rule is
  direction-aware (the coordinator's decision): the mallet on the side the step goes to, so the hand no longer
  jumps a mallet's width past the note; a spec bounds the hand's move in a run. Also: the struck bar's place is
  carried in `MalletBlow.barX` (one bar is a step under a quarter bar), the clash guard keeps half a bar, and
  pins for the run's 0.6 s, the hand's middle, a chord with one note a hand. The run's step bound (the mallets'
  distance) can no longer be told apart by any line: above half that distance the run's mallet and the bar's
  place agree, so no spec pins it.
- 2026-12-15: review round 2 (reviewer-opus-high): 1 MAJOR (the other hand could strike under a riding mallet; fixed
  by the mirrored margin), 2 MINOR, 2 NIT; applied. Marimba side: the hand choice keeps half a bar short of the other
  hand's inner mallet where it rides; the guard spec moved off d (now the left hand's), two new specs (the reviewer's
  case, a dense line on the show's layout); "back at her middle" is the plan's assumption, not the player's motion.
- 2026-12-15: review round 3 (reviewer-opus-xhigh): 1 MAJOR (a note switched to the other hand could still land under
  a riding mallet; the margin by a riding mallet is a full bar now), 1 NIT; applied. The guard spec's 0.05 case is
  the inner mallet now, a new pin keeps half a bar where the other's inner mallet played, the reviewer's case is a
  regression spec on a live song's marimba (57 to 96), and the dense line runs on six of the show's layouts with a
  check that riding mallets keep a bar apart. NIT: the run's step bound is gone (no blow changes).
- 2026-12-15: review round 4 (reviewer-opus-xhigh): CLEAN; a port searched some two million note sequences on 13
  layouts without a break. Applied: the KDoc's purity sentence (both hands' last blows), the spec's assertions name
  their values, a comment. Left open: the spec's `ShowMarimba` copies the show's bar layout from `Marimba.kt`; moving
  that arithmetic to commonMain for both is a follow-up. For the maintainer's eye: a hand now plays more notes in a
  row than before (up to 12 on a dense line), as single alternating strokes do.
- 2026-12-15: the follow-up done: the bars' layout is `MarimbaLayout` (commonMain), used by the three.js marimba and
  the plan's specs alike; one `isNatural` for all (the marimba's own, which knew no naturals below midi 0, is gone).
  MarimbaLayoutSpec; 3 mutants killed; review CLEAN (reviewer-opus-high), its MINOR and NIT applied.
