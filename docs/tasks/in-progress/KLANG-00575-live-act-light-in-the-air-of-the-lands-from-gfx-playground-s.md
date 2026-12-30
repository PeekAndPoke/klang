# KLANG-00575: Live act: light in the air of the lands, from gfx-playground's GFX-00064

> **Status (2026-12-30): IN PROGRESS.** Built for the Dead Woods, the Desert and the Ruins, always on; waits for the maintainer's eye and the Mac mini.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-30: "Let us wait for the volumetric light from Trees-Main-Dev here" (the Dead Woods by day), then, on who
builds it: "maybe you implement it guided by Trees". The brick is `AirLight` and `AirShadow` in gfx-playground
(`src/jsMain/kotlin/scenes/airlight/`, its ticket GFX-00064): beams and shadow in mist, one texture read a step.

## The work

1. A depth texture on the far scene's target (`FarScene.made`; `MirrorFloor` has one), a debug view of metres.
2. The march through the air after the far scene, without shadow: constant density. Laid over where the land is read
   (`FarScene.READ_GLSL`): light * a + rgb, cover 1 - (1 - cover) * a, so the sky is dimmed too.
3. The shadow from a baked height field (1024 x 1024, 2 to 3 km a side for the Desert), all passes at once, the sun fixed.
4. Drifting density by `uVistaTime`, then the low resolution with its upsampling. 48 steps look right without averaged frames;
   16 steps need the mean of 14 frames.
5. The averaged frames, a switch (`?air=0`), the quality steps; the floor's mirror goes without air at first.

## Decided

- **The Dead Woods first**, always on ("Please build it, no switch", the maintainer, 2026-12-30).
- **Slices instead of one march for each pixel.** The steps above need the distance of what a pixel shows, and the wood's
  cards are see-through and have none. So the air is worked out in 32 slices along the eye's rays (200 x 112 each), and each
  tree reads the air before itself. No depth texture, no upsampling, no averaged frames; the mirror has the air too. The
  scattering, the mist's banks and the shadow looked up are the brick's. `klangviz/ref/scenery.md` has how it works.
- The shadow is one picture of the wood from the light (the brick's `DepthShadow`), drawn once: crowns keep the air under them.

- 2026-12-30, tuned after the maintainer's first look ("the light rays do not mix well with the rest of the forrest"): the
  light lower (`SLOPE` 0.20 to 0.08), the air about half as thick, the beams paler and partly in the mist's colour, the far
  stems darker (`STEM_MIST`).
- 2026-12-30, the Desert, with what the wood taught: the same slices over 1.4 km (`LandAir`, its numbers in `AirPlace`). The
  statue, the temple, the obelisks and the pyramids throw the shadows; the sand throws none. The first try washed the statue
  out as the wood's had its trees: less dust, and the statue's own haze thinner. Gaps in the light finer than a slice is deep
  (some 50 m out there) come out as even stripes.

- 2026-12-31, the Ruins ("continue with the sceneries where it is clear what the light would do"): low ground mist in
  banks, little haze over it. The first try had the haze as high as the columns: it washed out the evening's orange and the
  aqueduct, and a pillar of light stood up to the clouds. Rule: where the sky is the picture's colour, the air stays low.

## Next

- The maintainer's eye: how strong the beams are, how thick the mist, the hours; the frame rate on the Mac mini.
- No further land for now: the Peaks' haze stays as it is (the maintainer), and it is not clear what the light would do in
  the Ocean, the Shadow Theatre and the Spaceship. The Garden (its own ticket) brings its light with it.

## Traps (Trees-Main-Dev's guide, 2026-12-30)

- Distance along the ray, not view z; the sky a large number, not 0. Metres from `FarScene.NEAR` and `FAR`.
- Never blend in the shadow's doubling passes: whole texels, nearest.
- The land's haze is there already: take out of it what the air adds, or it turns milky and beige.
- Beams need shade, not more air. The sky's own glow at about a quarter (0.22 for 0.8) mattered as much as the shade.
- The air's light takes its colour from the sky's glow. Tune the factors against our sky, only shapes and ratios carry over:
  scattering 0.62 * HG(0.82) + 0.38 * HG(0.35), a cool sky light in the shade.
- Averaged frames are state: after a cut or a change of land they start anew; a moving light drags a tail.

## Acceptance

- The maintainer likes it in the first land; 60 fps on the Mac mini with it, or it stays off there.

## History

- 2026-12-30: created.
- 2026-12-30: the Dead Woods as a candidate for the first land, with notes on their stems.
- 2026-12-30: built for the Dead Woods. The development machine, 1600 x 900, a bench step each: 15.8 to 15.9 ms a frame
  with it, 16.4 to 16.7 without, the same within the noise.
- 2026-12-30: IN PROGRESS. Built for the Dead Woods, always on; waits for the maintainer's eye and the Mac mini.
- 2026-12-30: the Desert too. The development machine, 1600 x 900, a bench step each: 15.9 to 16.0 ms a frame with it, 16.9
  without, the same within the noise. Seen and left: faint even stripes left of the statue (3 of 255), its staff's shadow finer
  than a slice.
- 2026-12-31: the Ruins too. The development machine, 1600 x 900, a bench step each: 15.6 to 16.4 ms a frame with it, 17.5 to
  18.1 without, the same within the noise.
