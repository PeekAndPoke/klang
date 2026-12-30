# KLANG-00575: Live act: light in the air of the lands, from gfx-playground's GFX-00064

> **Status (2026-12-30): NOT STARTED.** The maintainer: Klang-Research builds it, guided by Trees-Main-Dev; the first land is to be chosen.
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

## Decide before implementing

- **Which land first.** Trees-Main-Dev advises the Desert (read in our code, not tried): sand, stones, statue and blocks are all
  solid and write depth, the sun stands behind the statue, `vDune` is a height function to bake. In the Peaks the ridges are
  cards without depth. The Dead Woods, where the maintainer wants it, need distances from the tree cards.
- **The Dead Woods are back in** (the maintainer in Trees-Main-Dev's session, relayed 2026-12-30: "Maybe the woods are also a
  good fit"); to be confirmed here. Trees-Main-Dev's reading of `Woods.kt`, not tried:
  - The three old trees and the fallen trunk are solid and can cut beams at once.
  - The ranks' shadow needs no depth: `plan()` knows each stem's place and width, so each goes into the height map as a small disc.
  - The ranks' distance does. Cheapest try: a depth-only draw of the same cards after the colour, discarding where the cover is
    under about 0.5. Measure it, the ranks are the expensive part. Without it far stems look too misty.
  - The painted shafts (`FarDraw.ADD`) go when the real ones are on, or the light is there twice.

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
