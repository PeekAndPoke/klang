# KLANG-00536: Live act: orchestrating one character's body, a queryable model of what it does

> **Status (2026-12-16): IDEA.** Topic 3 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "How to orchestrate the body movements of one character. How could an architecture look
like, that keeps track of what a players body is currently doing (or did previously) to be able to decide which
movements are possible. How can we make this model queryable efficiently."

## What is there today

- A member's pose is drawn afresh every frame from the show's time and the seed, with no memory of the frame
  before: any moment can be drawn without playing up to it (the stills, `?t=`).
- What a member does is equipped on their sheet as skills (`band/skills/Skill.kt`): plain data, acted on by ordinary
  functions. The sheet's order is the rank: where two timed skills want the head at once, the first has it, and the
  later ones ease over it. The eye contact acts after the poses and over them.
- When a skill happens is said in one vocabulary (`Trigger`, `ChanceInSlots`): by the part (crossed mallets, the
  count in), by chance in the pauses (idle skills), by chance in slots (looks).
- Each skill finds out for itself what the body is busy with, by asking the part or its neighbours again: the
  trumpet's freedom to look before a phrase, `MarimbaPlayer.idleMargin` (so crossed mallets do not run into a
  phrase), the stroll's own route and its let-go of looks over past moments (`Stroller.reach`, sampled back in time
  because there is no history to read).
- The hands, the head, the hips and the feet are driven by separate code per instrument (the trumpet, the strings,
  the marimba, the drums, the walk), which often asks the same questions twice.

## Questions for the round

- What the model holds: which parts of the body are taken (hands on the instrument, the head in a look, the feet
  walking), by what, since when and until when; what was done before (so a movement can follow on, or avoid
  repeating itself).
- Deciding what is possible: a movement asks for the parts it needs, and the model says yes, no, or "from then on";
  rank and handing over (easing one into the next) instead of each skill blending over the others.
- History and seeking: kept as state (a ring of the last seconds), or derived from time (a timeline of claims per
  member, planned ahead, so any moment can still be asked without playing up to it). Ties to KLANG-00533 (one head
  driver with state) and to KLANG-00535 (the concert's timeline).
- Queryable efficiently: six members at 60 fps on the Mac mini. Claims as sorted intervals per body part, asked by
  time with a binary search or a cursor that moves with the clock; nothing that allocates per frame; Kotlin/JS
  numbers (`Double`, `Int`).
- How it meets the rules in force: the head goes back more slowly than it came (`klangviz/MEMORY.md`), a member
  without a skill simply does not do it, the song is a score the live act reads and never edits.

## History

- 2026-12-16: created from the maintainer's question.
