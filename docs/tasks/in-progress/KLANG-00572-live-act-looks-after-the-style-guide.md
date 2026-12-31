# KLANG-00572: Live act: looks after the style guide

> **Status (2026-12-29): IN PROGRESS.** every land, the stage light and the theatre built, to be judged in the show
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
- [ ] The maintainer's word on all of it, in the show, and the frame rate on the Mac mini. (2026-12-30: could not look yet,
  asked to be reminded.)
- [x] The ruins: the columns of an old Roman stage front, seats, an aqueduct, pines, fallen carved blocks near the fence.
- [x] The forest: three old dead trees and a fallen trunk before the ranks, the great one in a clearing.
- [x] The desert: one great dune near by, carved blocks half sunk outside the fence, the sand less bright.
- [x] The spaceship: frames of worn metal, a planet of pale gold cloud, another ship, a small moon, indigo and gold gas.
- [x] The shadow theatre: a low wall with two bowls of cold fire, hills in the mist, a cold moon.
- [x] The black gap behind the fence: the land's light on the ground (`GroundLight`), gone as the wall or the fog closes.
- [x] A trial: the fence thinner before the land's bright middle (`Fence.THIN`; 0.0 turns it off).
- [x] Engravings and signs of use on the instruments and the riser (the maintainer: "I think we do not need much").
- [x] Every land has a few elements that move: the Peaks (snow off the summits, a far fire with smoke), the Ruins
  (fireflies, the great tree, grass), the Ocean (gulls circling and diving for fish), the Dead Woods (the trees in the
  wind), the Spaceship (four vessels, very slow: "slow in the world = big world"). For later, perhaps: a wolf sneaking
  through the Dead Woods; no will-o'-the-wisps.
- [x] The Desert's statue as a flat silhouette far on the horizon, as in the concept picture, in place of the model.
- [x] The maintainer's word on that silhouette (2026-12-30: "the old statue can go"); the old statue's files are gone. A
  caravan: not for now (the maintainer, 2026-12-31).
- [ ] The stage up close (rim, scratches, contact shadows).
- [ ] The relations "against" and "broken" between the stage's light and the land.

## Acceptance

- The maintainer has judged the peaks, the sea, the stage's light and the theatre in the running show.
- The Mac mini keeps the frame rate it had before.

## History

- 2026-12-30: the old carved statue's files (`figures/statue.py`, `statue.glb`) deleted at the maintainer's word.
- 2026-12-30: the Dead Woods by day, an even brown in the middle: nothing changed here, the maintainer waits for the
  volumetric light being built in gfx-playground (its ticket GFX-00064: warm beams through real shade, cool air between).
- 2026-12-30: the desert's statue without its plinth, its feet in the sand (the maintainer: "or make it less bulky").
- 2026-12-30: the desert's blocks "look like damaged parcels" (the maintainer): solid broken stone now (`HewnBlock`),
  greyer, the sand drifted up their feet.
- 2026-12-30: the ruins' fireflies "too close and too many" (the maintainer): 24 for 72, from 40 m back, smaller. And "only be lit up when it is dark":
  by night and in the ember, not by day or at twilight.
- 2026-12-29: created; the first five points built in one night. One review round, clean (8 minors fixed; its reviewer
  read the code, the fixes after it were checked by the tests and stills). Cost on the development machine, 1600 by 900,
  front view, by day: peaks and sea within 0.4 ms a frame of before; the stadium view is not measured.
- 2026-12-29: the ruins, the forest, the desert, the spaceship and the shadow theatre, the ground's light and the fence
  trial. Two review rounds, the first with three majors (fixed), the second clean; its five minors fixed. Cost, measured
  the same way with the quality steps of the bench: at most 0.8 ms a frame more, the spaceship 1.3 ms, before its planet
  was kept to its disc.
- 2026-12-29: one name for each land everywhere (`ref/scenery.md`), motion in the Peaks and the Ruins, the lighthouse's
  beam in the sky's hue, no slivers in the ghosts, no eyes in Sirene's ghost from behind, engravings and signs of use.
  Reviews: two rounds for the lands (one major, the far smoke shining through the near hills, fixed), one for the
  instruments, clean. Cost, the peaks with the instruments: some 0.5 ms a frame more on the development machine. To
  watch on the Mac mini: whether a change of song stutters, as each instrument now has a shader program of its own.
- 2026-12-29: motion in the Ocean, the Dead Woods and the Spaceship, the Desert's giant as a paper cut. The figure was
  drawn by Gemini after the concept picture and traced to straight cuts (`klangviz/tools/cut/`). Cost on the development
  machine, 1600 by 900, half pixels: ocean 15.4, woods 15.8, desert 16.8, ship 15.1 ms a frame; not compared with a
  build from just before.
