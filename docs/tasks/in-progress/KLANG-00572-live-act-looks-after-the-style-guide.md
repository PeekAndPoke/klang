# KLANG-00572: Live act: looks after the style guide

> **Status (2026-12-29): IN PROGRESS.** peaks, sea, stage light and theatre built, to be judged in the show
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-29, after a round of concept art: the closer to the stage something is, the more detail it gets;
the further out, the more it is a sketch. That became the style guide (`klangviz/ref/style.md`). "There is also no need
to preserve anything of the current looks. These were all prototypes. Now we have our first 'design system'."

## The work

- [x] A palette for each land: a cool side and the light along the horizon (`LandGrade`, `uLandGlow`, `vHaze`).
- [x] The peaks: flat hewn planes, one snow giant, light from behind the stage, a rim of broken stone for the nearest hills.
- [x] The sea: one crag with the lighthouse, an arch and a headland far out, breakers, the beach closer to the fence.
- [x] The stage's light: six moods in pigments, one lamp leading (`LightPlan.MOODS`).
- [x] The theatre: torch pools, golden tier edges that fade outward, the crowd's lights in bunches.
- [x] A trial: pairs of eyes in the nearest rows (`?crowd=eyes`, off without it).
- [ ] The maintainer's word on all of it, in the show, and the frame rate on the Mac mini.
- [ ] The forest, the ruins and the desert have their colours only; their shapes still wait for the guide's levels.
- [ ] The stage up close (rim, scratches, contact shadows), the black gap behind the fence.
- [ ] The relations "against" and "broken" between the stage's light and the land.

## Acceptance

- The maintainer has judged the peaks, the sea, the stage's light and the theatre in the running show.
- The Mac mini keeps the frame rate it had before.

## History

- 2026-12-29: created; the first five points built in one night. One review round, clean (8 minors fixed; its reviewer
  read the code, the fixes after it were checked by the tests and stills). Cost on the development machine, 1600 by 900,
  front view, by day: peaks and sea within 0.4 ms a frame of before; the stadium view is not measured.
