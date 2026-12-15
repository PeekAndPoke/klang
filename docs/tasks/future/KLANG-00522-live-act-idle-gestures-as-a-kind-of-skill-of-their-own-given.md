# KLANG-00522: Live act: idle gestures as a kind of skill of their own, given to a member with how often each is used

> **Status (2026-12-15): IDEA.** Follow-up of KLANG-00458 asked for by the maintainer, 2026-12-15
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The idle gestures of KLANG-00458 look fine (the maintainer, 2026-12-15: "all fine for now"), but how they are given
to the musicians is to be reworked: "They should be a special kind of skills that can be assigned with probabilities
on how often they are used."

What is there today, and how far it is from that:

- They are a kind of their own already: `IdleSkill` (`band/skills/IdleSkill.kt`), a sealed interface, each gesture a
  data class (`HeadScratch`, `Slouch`, `NeckStretch`, `ShakeOut`, `TuneUp`, `CapTug`, `BrowWipe`, `StickTwirl`,
  `NeckScratch`) with a wildness (0 elegant to 10 animal) that fits a member at most 3 apart.
- But each gesture on a member's sheet runs its own clock: a `ChanceInSlots` with nine numbers (a slot every so many
  seconds, the chance in it, a cool-down, the hold, the rise and fall, where in the slot a use may start). So "how
  often" is not one number but the result of a slot length, a chance and the length of the part's pauses, and
  two gestures of one member roll on their own and overlap, the sheet's order deciding which shows.
- What belongs to the gesture (how long a scratch lasts, how fast the hand goes up and comes down) is written on the
  member's sheet, again for every member that has it (Beben's sheet: 2 gestures, 18 numbers).
- Which member has which gesture is chosen by hand on the sheets; the wildness only checks it (`fits`). A song can
  thin them out as a whole (`Score.idles`).
- Whether a gesture shows at all depends on the instrument player's pose code (a slouch only for a string player).

## Decide before implementing

- **The model:** a gesture owns its motion and its length (hold, rise, fall); a member owns a pool of gestures,
  each with a weight ("how often": a share of the idle moments, or a rate a minute), and how idle the member is
  at all. When a pause of the part has room, one gesture is drawn from the pool by weight, so two never compete.
- **The numbers on the sheet:** weights only (`HeadScratch to 0.4, Slouch to 0.6`), or a rate per gesture.
- **The wildness:** whether it keeps only checking a hand-written pool, or proposes the pool and its weights (the
  closer the wildness, the higher the weight), the sheet overriding.
- **Which instruments a gesture can be done on:** said by the gesture (it needs a free strumming hand, sticks, a
  head), so a pool is checked against the member's instrument and not only by the pose code.
- **CountIn and CrossedMallets:** tied to the part (before a phrase), not to chance; they stay outside the pool.

## The work

1. The model above in `band/skills/`, pure and in commonMain, with specs (the draw by weight, the same answer for the
   same time and seed, no two gestures at once, never into a note).
2. The sheets moved onto it, each member's gestures and how often as today, so the picture stays close (stills
   compared; the exact moments change, since one draw replaces several clocks).
3. The old per-gesture `ChanceInSlots` on the sheets removed.

## Acceptance

A member's sheet names their idle gestures and how often each is used, in one short list; a gesture's motion and
length are written once, with the gesture; no two idle gestures of one member show at once; the specs say so.

## History

- 2026-12-15: created.
- 2026-12-15: builds on KLANG-00479's step 3 (one contract for a member's pose).
