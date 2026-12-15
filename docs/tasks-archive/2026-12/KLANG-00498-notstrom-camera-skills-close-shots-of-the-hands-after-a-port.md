# KLANG-00498: notstrom camera skills: close shots of the hands after a portrait, and a cue film per song

> **Status (2026-12-15): DONE.** The maintainer looked live (2026-12-15): fine. The hand close-up seen from behind in stills stays an open observation for the camera work.
>
> **Part of:** KLANG-00479 (Live act: small building blocks to orchestrate a show per song)

## Why this exists

The maintainer (2026-11-28), once every figure had jointed hands (KLANG-00495): "What we need now is more close
shots at the characters, so we can see their hands in action. We can use the existing camera angels or maybe invent
new ones. These must work as 'camera skills' again, configurable with how often / probability they should occur.
Some songs might need a full camera choreography, like Kokon, while other like Schmetterling will need more of a
free-style camera cuts."

This is the camera operator of KLANG-00479 (step 7), begun from what the maintainer needs now.

## Decided (the maintainer, 2026-11-28)

1. **Hand close-ups only after a portrait:** "I would not do hand closeups or maybe as a followup to a person
   portrait shot. You know what I mean. First establish the person filmed and then maybe the hand or hands, but not
   out of the blue shot on the hands."
2. **Kokon's film:** a fixed skeleton, one cue per section of the song, the seed varying only the details inside a
   cue (which of a player's looks, which hand shot, which way an arc goes).
3. **The camera on the hands:** it stands steady (with the looks' slow push), its aim follows the hands softly.

## The shape

- **The camera sheet** (`CameraSheet`, on the score as `Score.camera`): how often each kind of round is drawn (the
  weights `kindWeight` held; 0 leaves a kind out), how often a portrait is followed by a close shot of the same
  player's hands, and, for a song that has one, its film (`CameraFilm`: cues by bar). Der Schmetterling's sheet is
  free-style: today's rounds, with the hands after a portrait. Kokon's has a film.
- **The hand close-ups** (`Subject.OnHands`): looks at a player's hands, by the instrument they play (the strings'
  fretting hand, the picking hand, both; the drummer's sticks; the marimba's mallets; the trumpet's valves), as
  plain data (`HandLook`: which hand the aim goes by, from where the camera looks at it, the lens). The camera stands
  where the look puts it against where the hands are as the look begins, and its aim follows the hands softly
  (`SoftAim`).
- **In the rounds:** a look that is not the first of its row may become the hands of the player the look before
  showed, by the sheet's chance, where that player still plays. Never the first of a row.
- **A film:** a list of cues, each from a bar of the song to the next cue: the total, a stage angle, a portrait, a
  player's hands, an arc round a player, the circle round the band, the reverse total, along the crowd, or the dolly
  back to the total. Cut from cue to cue, but for the dolly. The seed picks inside a cue. The film repeats where the
  song does.

- **Moving and cutting:** a close shot of the hands only pushes in, slowly (no slide, no float), in the rounds and in
  a film alike. The way back from it to the total is a cut, never the dolly: the dolly keeps the subject's size, so
  from a shot at 0.8 m its lens would close to a narrow zoom. So also by hand (the key d) and at a change of song.
- **A left-handed player** (the sheet's `Member.hand`: Klaue) has the strings' close shots mirrored: the other hand,
  from the other side.
- **By hand:** the key 7 shows the hands of the last player chosen with 1 to 6 (again: the next close shot; h is the
  haze's). For stills: `?view=hands-<player>-<n>`.

## What is checked how

- Specs: the choice of the hands in the rounds (only after a portrait, never first in a row, only where the player
  plays three notes or more in the look's time, by the sheet's chance, the seed picking the shot), the kinds' weights,
  the soft aim, the film's cues and its rules (`CameraSheetSpec`, `SoftAimSpec`, `CameraFilmSpec`); 26 mutants, all
  killed.
- By eye only (three.js, no spec): where each close shot puts the camera, and how `Choreography` plays a film (the
  cuts, the dolly back, an arc without room as a portrait). Stills of every close shot and of Kokon's film cue by cue
  (over Der Schmetterling's recording, as the demo has no Kokon recording) were sent to the maintainer on 2026-11-28
  (kept locally, not in the repo).

## Acceptance

- Der Schmetterling keeps its rounds; hand close-ups come only right after a portrait of the same player.
- Kokon plays its film, section by section.
- The weights and the chance live on the score's camera sheet, nowhere else.
- Specs for the choice of the hand look, the soft aim and the film's cues; mutation-checked.

## History

- 2026-11-28: built: the camera sheet on the score, the close shots of the hands (Der Schmetterling: after a portrait
  two times in five), Kokon's film. Review round 1: the key h was the haze's (now 7), Klaue is left-handed (mirrored),
  one way of moving a close shot, a cut back from it; specs strengthened. Round 2 clean; its one minor point (the key d
  and a change of song still dollied back from the hands) fixed.
- 2026-11-28: created, with the maintainer's three decisions.
- 2026-12-15: DONE. The maintainer looked live (2026-12-15): fine. The hand close-up seen from behind in stills stays an open observation for the camera work.
