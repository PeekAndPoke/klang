# KLANG-00565: Live act: the shadow theatre, the theatre mirrored behind the fence in cold colours

> **Status (2026-12-19): IN PROGRESS.** The maintainer, 2026-12-19: 'we need a "shadow theater" vista. Basically a mirror of the theater behind the fence, but with cold colors', then: 'On the mirror world only the theater to complete the circle. If the place where the band would be feels to empty we need to think further.'
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer wants a land that is the theatre itself, once more, behind the fence: a shadow of the place the
audience stands in, in cold colours. Asked whether the band should be mirrored too, they said: only the theatre, to
complete the circle; if the middle feels too empty, think further.

## Decide before implementing

- Built twin, not a live mirror (the maintainer's choice, 2026-12-19): no second drawing of the band.
- Where the mirror stands: the theatre is half a ring round the stage's middle, so its mirror along the line through
  the stage's middle is the other half ring, and the two close the circle round the one stage.

## The work

- `VistaLook.Twin` (`?vista=twin`, kind 7), on the tour after the desert; no surrounding of its own, fire in the
  theatre, the plateau's floor.
- `stage/Twin.kt`, a `FarLand`: the theatre's stone (`StoneTheatre.stones`, without the stands' ends) and its flames
  (`flamePoints`), mirrored by `scale.z = -1`, drawn into the far picture.
- `StoneTheatre`'s shaders with the define `TWIN`: no crowd, directions mirrored (`own`), the colour graded cold
  (`drawn`, `TWIN_COLOUR`, `TWIN_COLD`, `TWIN_DEEP`), cold flames.
- `_vista_twin.kt`: the pass draws the theatre's dark floor.

## Acceptance

- The stands behind the fence continue the theatre's in one ring, from the band's camera and from the stadium's.
- Cold beside the warm theatre; the maintainer's word on the look.
- All tests green; frame rate on the Mac mini still at the baseline (the maintainer measures).

## Open

- The middle: nothing stands where the land's own subject would be. Wait for the maintainer's look.
- Left out: the column stumps on the rim, the baskets' iron.
- The lowest rows beside the stage lie before the fence's line and are seen through it as if behind.
- Frame rate not measured here.

## History

- 2026-12-19: created.
- 2026-12-19: a first version built; stills from the band, the stadium, the side, the drummer and in the glow world.
- 2026-12-19: reviewed, one round (opus high): clean, no critical or major finding. Taken from it: the twin no
  longer takes the land's level twice while a show's lights come up; a wiring spec (`TwinSpec`, mutation-checked: a
  wrong uniform name and a missing mirror both go red). Left: the flames' size reads the far picture's height one
  frame late (2 px on the very first frame); `things` holds the flames' points as a mesh.
- 2026-12-19: the real theatre compared before and after at two cameras, pixel for pixel: identical.
- 2026-12-20: a crowd of cold lights that barely move (the maintainer's word; the empty theatre "also looks
  interesting"). Reviewed in one round (opus high): clean; its points taken (the comments that still said empty, one
  constant for a light's size). Open for the maintainer: the cold lights stand over bare stone, with no dark mass of
  people under them.
- 2026-12-20: surroundings and mist (the maintainer chose the surroundings as dark shapes together with a mist that
  swallows the rim), and the crowd as an oscilloscope (the idea of 2026-12-13 in KLANG-00509: a ring from each bass
  drum hit runs outward through the lights, at a third of the speed of sound so the eye can follow). Review: round 1
  (opus high) found two MAJORs (the shapes' card could be drawn over the lights; it overlapped the real horizon at
  the sides), both fixed with the smaller points; round 2 (opus xhigh): see the commit.
- 2026-12-20: a dark mass of people under the cold lights (the maintainer chose it from the offered extras): where
  the crowd stands the stone's paving, shine and most of the cold flames' light are hidden, a faint cold grain head
  by head instead. Light lane (look tuning at the maintainer's word; stills at 1x and 2x).
- 2026-12-20: the oscilloscope anew (the maintainer: "displace the individual audience member by the value according
  to their position in the audience. Not only on bass drum kick, but really on the osc data the music-player
  produces, similar to how it is done in the studio ui. And this wave moves backwards through the crowd, getting
  weaker the further back", and: "they should probably not become brighter ... just motion"). Each light stands
  higher or lower by the low end of the player's scope wave as it was when it left the stage (`WaveTrail`); the
  brightness ring is gone. To tune in the running show, which stills cannot tell: how fast the wave runs
  (`Crowd.TWIN_WAVE_SPEED`), how far a light goes (`TWIN_WAVE`, `TWIN_WAVE_BACK`), up to what pitch the wave is kept
  (`WaveTrail.CUTOFF`).

- 2026-12-20: the oscilloscope taken out (the maintainer, after seeing it in the show: "it is not good. just make the
  audience move slightly, less than on the 'real' side"): the wave's trail and its way from the player are removed;
  the lights sway slowly and rise a little (`Crowd.TWIN_SWAY` 4.5 cm, `TWIN_RISE` 1.5 cm, `TWIN_PACE` 0.6 of the
  theatre's pace), whatever the music does.