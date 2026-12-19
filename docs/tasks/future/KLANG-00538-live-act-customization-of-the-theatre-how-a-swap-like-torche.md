# KLANG-00538: Live act: customization of the theatre, how a swap like torches to crystals is said

> **Status (2026-12-16): IDEA.** Topic 5 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "How do we represent 'customization'-triggers for the theater, f.e. swapping torches with
crystals."

## What is there today

- `TheatreLights` (`theatre/TheatreLights.kt`, KLANG-00526): plain data, the crystals' colour or none (fire);
  `TheatreLights.Fire` and `TheatreLights.BlueCrystals`. Its follower turns the fires into crystals over `TURN` (2 s),
  the flames dying down while the crystals grow, because the fires stand in plain view with no fog to hide a change.
- The land decides it: `VistaLook.lights` (space has crystals, every other land fire). `Stage` reads it from the
  scenery's frame each frame and hands it to `Crowd.update(burning = ...)`; fire wherever no land is open.
- The surroundings round the audience swap the same way, by the land (`VistaLook.around`), while the wall is
  closed for the change (since 2026-12-19, KLANG-00537; behind the fog until then).

## Questions for the round

- What can be customised in the theatre (the aisle lights, the surroundings, the floor, the crowd's look, the lamps'
  colours), and is each one a value with a follower that changes it softly, as the crystals do?
- Who may ask for a change: the land (as now), the song (a score's wish), the concert's timeline (KLANG-00535), a
  switch in the address for trying things out. And who wins when two ask (rank, as the skills have, or the latest).
- How a change happens: at once behind the fog, or in plain view with its own transition (the fires dying down),
  and who says which.
- Whether it is said as data on the land (as now) or as an event (topic 6, KLANG-00539).

## History

- 2026-12-16: created from the maintainer's question.
