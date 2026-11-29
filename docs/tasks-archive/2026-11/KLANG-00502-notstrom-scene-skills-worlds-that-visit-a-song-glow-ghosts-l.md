# KLANG-00502: notstrom scene skills: worlds that visit a song (glow, ghosts), listed per song

> **Status (2026-11-29): DONE.** Built, reviewed in three rounds and mutation-checked (f19852a78), skeleton hands in the glow (19dbf135e); the maintainer's OK (2026-11-29: "Ok it works now", then of the hands "we take it like this").

## Why this exists

The maintainer watched Der Schmetterling for ten minutes (2026-11-29) and the glow world never came: it was a world
of its own (`?world=glow`, the key n), and nothing in the show's course turned to it. The show drifts from day to
night, and only the ghosts visited, wired into the stage for every song (`GhostVisits`).

The maintainer: "make it a scene lighting skill that for now is available on Schmetterling and 'noch seltsamere
Dinge' please"; "So basically the 'worlds' should be somehow scenery skills". Asked whether Kokon's camera and light
choreography would be one too, we agreed: a scene skill says what the stage can do; when it acts is its timing's, by
chance (the visits' rounds) or, later, by a cue at a bar as Kokon's camera film has. Kokon has no light choreography
yet.

## The work

- `SceneSkill` (klangviz `liveact/lights`): what the stage can do in a song, listed on the score (`Score.scenery`),
  as a member's skills are on their sheet. The first: `WorldVisit(world, weight)`, with `WorldVisit.GHOSTS` and
  `WorldVisit.GLOW`.
- `GhostVisits` became `WorldVisits`: the same rounds (110 s, a chance of 0.65, 26 s a visit, none in the first
  minute), so the surroundings still turn in every visit (`AroundCourse`); which of the song's worlds comes in a
  round goes by the seed and the weights. The ghosts take their next colour with each of their own visits only.
- The songs: Der Schmetterling and Noch seltsamere Dinge list the ghosts and the glow, Kokon the ghosts (as before).
  A song with none only drifts.
- The stage asks the song's scenery (`SceneryQueue`, handed by the live act; a new song's from when it begins, taken once no visit
  runs nor turns back, so a visit seen keeps its world and the ghosts their colour); a world chosen by hand still has
  no visits.
- The surroundings go all but dark in the glow as in the ghosts (`AroundLight.shown`), so their turn in the middle of
  a glow visit is unseen too. The line at the top says which world visits ("drift (glow visits)").
- Specs: `WorldVisitsSpec` (only the song's worlds, each comes, none without scenery, the same times whatever the
  song lists, the weights, the ghosts' colours across a glow, no visit of off or drift), `AroundCourseSpec` (a turn in
  any visit, the surroundings gone in either visit), `SceneryQueueSpec` (a song's scenery taken when due and no
  visit is seen). Ten mutants, all killed.
- A look change beside it: the glow chosen by hand (`?world=glow`) now also hides the surroundings, in every song.
- Skeleton hands (the maintainer, 2026-11-29: "only make the 'bones' of the hands glow but not the joints"): in the
  glow only the hands' links glow, the joints stay dark (`HandBodies.glow`).

## Later

- A cue at a bar as a scene skill's timing (Kokon's light, the moments the maintainer names).
- Whether the drift itself (the song's base world) becomes the song's to choose.

## History

- 2026-11-29: created.
- 2026-11-29: IN PROGRESS.
- 2026-11-29: built: scene skills, world visits per song, the glow on Der Schmetterling and Noch seltsamere Dinge.
- 2026-11-29: skeleton hands: in the glow only the bones of the hands glow, not the joints.
- 2026-11-29: DONE, the maintainer's OK.
- 2026-11-29: DONE.
