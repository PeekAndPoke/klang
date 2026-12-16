# KLANG-00544: Live act: character traits on the sheet, no member named in shared code

> **Status (2026-12-16): IDEA.** Topic 11 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "For the last session we have added and added features and they mostly worked out very
well. But i have the feeling that the components are getting tangled up with each other." Raised by the coordinator
when asked what else needs an architecture round; the maintainer put it on the agenda.

## What is there today

- Members have sheets (`band/members/`): skills, gait (`Gait`, with `hollow` since 2026-12-16), dress. The hollow back
  went the right way: a trait on the sheet, read by the shared walk.
- Shared code still names members (counted 2026-12-16): `band/figure/Life.kt` 10 times, `StrollRoute.kt` 8, the
  camera's `Subject.kt` and `Arcs.kt` 3 each.

## Questions for the round

- Which of those are traits (to move onto the sheet) and which are the band's arrangement (the stage plot, who
  stands where), and where the arrangement lives.
- A rule for new code: shared code reads traits, never names a member.

## History

- 2026-12-16: created.
