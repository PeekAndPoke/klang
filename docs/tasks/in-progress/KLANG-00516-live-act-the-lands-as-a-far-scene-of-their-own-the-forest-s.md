# KLANG-00516: Live act: the lands as a far scene of their own, the forest's trees real

> **Status (2026-12-14): IN PROGRESS.** Step 1 (the far scene) done; step 2 (the forest's trees as cards) done
> (8bf12d2c6); the Mac mini's numbers next, then step 3 (the farthest trees in a skybox).
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The baseline (the maintainer, 2026-12-13): **the Mac mini runs everything at 60 fps.** After KLANG-00515's step 5
(one program per land) every land does, except the dead forest: 9 fps facing the fence, 4 in a wide shot, about 7 ms
on the processor and the rest on the card.

A read of the forest's shader (Fable, 2026-12-13) found why: its program holds some 1,900 sin hashes, 22 rings of
trees written out one after the other (the sea some 84, the peaks 60, the abbey 52); on Apple's cards the cost seems
to follow the code in the program more than the way a pixel takes through it. The mirror draws it all a second time.

The maintainer asked why the trees are worked out per pixel at all. The lands began as paintings on the back wall: one
surface, any land, depth by working out where the eye's ray meets each layer. That was cheap for a few hills; the
forest outgrew it. The maintainer (2026-12-13): "I think we need this approach for all vistas, that we first draw them
with another camera that reaches more than a kilometre into the distance."

## Decide before implementing

Decided with the maintainer, 2026-12-13:

- Every land is drawn first, by a camera of its own that reaches beyond a kilometre (the stage's camera ends at 110 m,
  `Stage.FAR`, for the depth's precision at the stage's centimetres).
- The forest's trees become geometry, the far ones too. Their shimmer: where the far trees are nearly the sky's colour
  in the mist they will hardly shimmer (the maintainer); fade them into the mist, cards or nothing beyond.
- The Mac mini at 60 fps is the bar for every step.

## The design

- **The far scene** (`stage/FarScene.kt`, new): a scene and a camera of its own, the camera following the stage's
  (place, turn, lens) to some 3 km. Each frame it is drawn into a picture first, before the stage.
- **The stage uses that picture** as its background (the land all round, today `PlaceBand`'s ball and the night sky)
  and in the wall where it stands open (today `vista(vWorld)` per pixel in `Fence.kt`): the wall reads the picture at
  its pixel and keeps its fog, veil, sun glow and the band's shadows as they are.
- **The mirror** draws the far scene again from its mirrored camera, into a picture of its own, and the stage reads
  that one while the mirror draws.
- The far picture can be drawn smaller than the screen on slow machines (the land is soft and misty; the stage keeps
  its sharpness).
- The lands' light stays live: every colour of a land is linear in four colours (`uSkyHigh`, `uSkyLow`, `uVistaMist`,
  `uSunGlow`; KLANG-00515's "Notes on the order"), so meshes take them as uniforms too.

## The work

1. **The far scene, drawing today's lands.** The land code moves from the wall and the band into one pass of the far
   scene (a ball round its camera running `vLand`), drawn once a frame into the picture; the wall and the background
   read it. Stills before and after alike; each land then costs one pass instead of the wall's, the band's and the
   mirror's.
2. **The forest's trees as geometry** in the far scene: instanced stems (with boughs) and firs, ring by ring as the
   shader places them now, tinted by the land's light and the mist by distance; the shader keeps the sky, the ground
   and the mist. The wood's eyes as small quads.
3. **The farthest trees in a skybox** (the maintainer, 2026-12-13: "Or we combine it with a skybox for the furthest
   trees"): beyond some 300 to 400 m the rings barely move against each other, so they are baked once before the
   show (as the toolbox bakes space's gas) into a cube map round the theatre's middle, as each direction's shares of
   the four light colours and its cover, and lit live by the far scene each frame. The near rings stay geometry; the
   seam lies in the mist. Check in stills: the crane (35 m up, 60 m back) shifts the box's trees by a few degrees.
4. **Every land in one shape** (the maintainer, 2026-12-15: "go ahead with all lands then and try to unify them in
   general shape"; no longer waiting for the Mac mini's numbers). A land is a `FarLand` in the far scene: its pass
   (what has no outline of its own: the sky, the ground plane, the water, the deck; `vLand`) and its things, meshes
   drawn after the pass with a real depth (the far picture gets a depth buffer, the far camera its own depth range,
   2 m to 50 km): cards whose shader draws one silhouette (the wood's trees, the peaks' ridges, the sea's stacks, the
   abbey's ruin), drawn far to near over each other; solid meshes where a thing needs volume and light (the desert's
   statue, KLANG-00519). Each land's code in a file of its own (its constants, its GLSL, its things); `VISTA_GLSL`
   keeps what they share. Land by land, stills before and after each:
   a. the shape: `FarLand`, the far picture's depth, the shared material and vertex; the wood the first `FarLand`;
   b. the peaks: the ground a mesh (no march along the ray), the ridges and hills cards;
   c. the sea: the stacks and the two rocks as cards, the rim a card too, the water in the pass;
   d. the abbey: off the wall into the far scene (the ruin and the hills as cards, the ground in the pass), so it
      shows all round as the others do and the wall's special case goes;
   e. space: its pass only (all of it lies at the sky's distance or is the dome's analytic shape); a `FarLand` with
      no things;
   f. the clean-up: `vista()`'s per-land branches, `ALL_ROUND` (every land is), the docs.
5. **Clean-up**: the forest's ring code goes; `MEMORY.md`, `ref/scenery.md` and the code map follow.
   Done 2026-12-15: the ring code went with step 2 (none is left: `vStem` and `vFirCard` are the cards'), and the
   docs name the rings only as history.

## Notes on step 3 (2026-12-15)

A rough estimate before building it, from `Wood.plan()`'s numbers: a card covers about its width times its height over
its distance squared, so a ring's share of the screen falls about as 1/r for the stems and as height/r for the
conifers. The rings beyond some 350 m (where the box would begin) are then about 6% of the stems' area (facing the
fence, the 9 fps case) and about a third of the conifers' (over the audience). So the box would barely help facing
the fence; it may help the reverse shot. Left until the Mac mini's numbers say where the forest's time goes.

## Open (2026-12-16)

- The maintainer: "the forrest still is an issue. On a macbook pro where everything runs easisy at 120fps the forest
  drops to 60fps". To find where its time goes (the cards' overdraw facing the fence, the shafts) and cut it.

## Acceptance

- On the Mac mini at quality High, 1x: 60 fps facing the fence and over the audience in every land, the forest included.
- Stills of every land: the look kept (the forest's trees in new places is expected).
- No new allocation without its dispose (the far scene's pictures freed with the stage).

## History

- 2026-12-13: created, with the maintainer's decisions above (after KLANG-00515's step 5 and the forest's read).
- 2026-12-13: the farthest trees in a skybox, lit live (the maintainer's idea), as step 3.
- 2026-12-13: step 1 built: `stage/FarScene.kt`, the land worked out once for each picture the stage is drawn into;
  the wall and the band read it. Stills of every land from a build of the commit before and after: the lands pixel for
  pixel alike. The wall's and the band's programs no longer hold the land's code (the forest's 22 rings live in the
  pass alone); a Mac mini measurement is next.
- 2026-12-14: step 2 built: `stage/Wood.kt`, each stem and conifer a card where the painting's rings stood them,
  facing the stage's middle, drawing that one tree (`vStem`, `vFirCard`); the eyes as cards at their distance, the
  shafts a ring segment; one draw, far to near, no depth. The painted rings, `forestRings` and their bounds are gone;
  the far scene's pass draws only the wood's ground. Stills (day, night, the glow world; wide, crane, reverse, left):
  the wood as before, its trees in slightly other places (the hashes now in doubles).
- 2026-12-15: step 5 checked: the painted rings' code is gone (with step 2), the docs follow; nothing left to clean.
- 2026-12-15: step 4 rewritten with the maintainer: every land in one shape now, the desert (KLANG-00519) built on it.
- 2026-12-15: step 4 built: `stage/FarLand.kt` (the shape: `FarLand`, `farMaterial`, `FarRing`), one file per land
  (`Sea`, `Peaks`, `Wood`, `Abbey`, `Desert`); the far picture with a depth of its own (2 m to 50 km). The peaks'
  ground a mesh lifted on the card (no march), the ridges, the sea's stacks, rocks and rim, the abbey's hills and its
  ruin cards; the abbey drawn all round, its floor ending at the surface behind the fence; the wall's special case
  gone. Stills before and after: peaks, sea, forest and space alike. Review round 1: the peaks' ground worked out in
  doubles stood tens of metres off the ridges' (the sin hash in floats is another number), so it is lifted on the
  card now; rings carry their radius and shape to the shader.
- 2026-12-15: the peaks on the maintainer's pictures: single triangular peaks lit as bodies (`vPeakFace`, a light
  from the left behind them), ranges paler to their feet, spurs from either side, straight valley walls; the river
  thin on a flat floor falling 3 m a kilometre, with banks and glints. Every land's ground drawn from above only.
