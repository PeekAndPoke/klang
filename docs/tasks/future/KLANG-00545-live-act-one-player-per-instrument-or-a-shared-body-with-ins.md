# KLANG-00545: Live act: one player per instrument, or a shared body with instrument hands

> **Status (2026-12-16): IDEA.** Topic 12 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- One player class per instrument: `StringPlayer.kt` (1137 lines), the trumpet, the marimba, the drums. Each turns the
  head, the looks, the hips and the walk its own way, next to what its hands do on the instrument.

## Questions for the round

- Is an instrument a set of hand (and arm) movements on a shared body, or a player of its own?
- What the shared body owns (head, looks, breath, weight, walk), what the instrument owns (hands, arms, sometimes the
  trunk), and how they hand over. Goes with topic 3 (KLANG-00536).

## History

- 2026-12-16: created.
