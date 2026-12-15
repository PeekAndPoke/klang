# KLANG-00515: Live act: the lands fast, their shapes made once and lit live

> **Status (2026-12-15): DONE.** Superseded by KLANG-00516
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

On the Mac mini the live act ran at nearly 60 fps before the lands behind the fence came (KLANG-00509). With them
(v0.9.4.2-8292c4d4, quality High), the maintainer measured on 2026-12-13:

- facing the fence with the abbey open: 10 fps; at oversampling 0.5x: 25 fps;
- facing the fence with fog, shadows and reflections all off, at 0.5x: still only 30 fps;
- the ghosts on the fence (the land open behind thick fog): 7 fps;
- the reverse shot over the audience (the forest's sky all round): 15 fps.

The maintainer: "We need to get the surfaces fast. Otherwise the fps will drop as soon as the vistas are shown."

## How the lands are drawn today

Every land is painted in a fragment shader, per pixel, per frame, with no meshes and no textures (only space's gas is
baked, KLANG-00509's toolbox):

1. The surface behind the fence (`Fence.kt`, the back mesh): its lit material has `VISTA_GLSL` spliced in; each pixel
   calls `vista()`, which traces rings of sea stacks, ridges, eight rings of stems plus rings of firs, the abbey.
2. The band all round the theatre (`PlaceBand.kt`): a sphere on the far plane running the same land code in every
   direction (and the forest's whole sky).
3. The surroundings round the audience (`_around_painting.kt`, some 1100 lines), painted the same way.

All lands sit in one large program, chosen by a uniform branch. Two costs follow:

- Nothing is saved where the land is hidden: behind the thick fog (exactly when the scenery manager lets the band's
  shadows and the ghosts show) both surfaces work the land out at full price and multiply it by nearly 0.
- The expensive part, working out the shapes (noise silhouettes, ray tests against rings of trees, octaves of
  ridges), is redone for every pixel in every frame, though the ground does not change. A large program can also
  run slower on Apple's GPUs as a whole (the registers are planned for its longest way), which we cannot measure
  here.

## The approach (agreed 2026-12-13)

The maintainer first proposed: "maybe we need geometry for the landscapes instead of pure shader work? Or we
precompute what can be precomputed, since the ground is static this should be possible". A split by distance (far
land as a picture, near land as meshes) does not hold: "the desert and giant statue vista would need a statue 1km
far away or so which should also be lit. So a pure panorama will probably not do it." So the rule goes by what each
thing does, not by how far it is:

- **What is expensive to shape is made once; what changes stays live.** The bake keeps the shape, not the finished
  picture: a *material panorama* round the middle of the stage, for each direction the surface's colour, its normal,
  its distance and how far it covers the sky. The light is worked out live per pixel from it (the sun's direction and
  colour, the time of day, the lamps, the mist by distance, the fog's veil): a lookup, a dot product and a few
  multiplications. So dunes, ridges, the forest's backdrop and the sky stay fully lit (gold at sunset) at the price
  of a texture read.
- **What has to be real is geometry, at any distance:** whatever moves on its own, takes the scene's lights and
  shadows, or needs depth as the camera moves (the cameras move some 20 m at most: the stadium, the crane). The statue
  a kilometre away and its cloth, the forest's near rows (instanced stems and firs), the sea stacks near the theatre,
  the abbey's walls, later the palace and its alley of swaying trees.
- **Small live things stay live, and small:** the glints on the water, the wood's eyes, a meteor, the sand's veils
  and streaks; a cheap term on top of the lookup, a small mesh, or particles.
- **The bake rides on what is there:** the toolbox makes it a band a frame (KLANG-00509), and a land changes only
  behind thick fog (the scenery manager), so the fog is the loading screen. Only the shown land's panorama is held
  (some 40 MB in bytes for a strip from below the horizon to some 40 degrees up, 8192 round), freed at the change.
- The panorama keeps its distance so the real meshes and the baked land hide each other the right way (a depth test
  in the surface's and the band's shaders; no build magic).

## The work

1. **The quick fix:** the land is not worked out where the fog hides it (the surface behind the fence: skip `vista()`
   at a full veil, where its share is already 0; the band round the theatre likewise, keeping where it covers the
   sky). For the ghosts and the band's shadows on the deployed build.
2. **The material panorama for all lands at once,** lit live; the land shaders mostly stay, running in the bake from
   a fixed eye instead of per pixel. Then the maintainer measures on the Mac mini.
3. **Geometry where a land needs it,** land by land: the forest first (the heaviest; the plan for its near rows of
   2026-12-13 in KLANG-00509), then the sea stacks, the abbey, the peaks. Shots from the stadium and the crane for
   the depth.
4. **The surroundings round the audience** the same way (they cost the reverse shots).
5. Optionally, a program for each land (only the shown land's code in it), made in the toolbox before it is needed.

New lands (the desert, the palace, the triumphant ones, KLANG-00509) are built this way from the start.

## Notes on the order (2026-12-13)

Step 5 came before step 2. The measurements say the cost is not only the land's work: facing the fence with the wall
closed (where `vista()` is never run, behind `uOpen > 0.0`) and with the abbey (the cheapest land) it was 10 fps too.
What those share is the wall's back program, which held every land; Apple's cards plan a program's registers for its
longest way. So each land now has its own program (a `VISTA` define, the closed wall none), all compiled ahead before
the show. The maintainer's measurement on the Mac mini decides what comes next.

Notes for step 2, the material panorama, from working it out:
- The lands' light is linear in four colours: the sky high and low, the mist, the sun's glow (every term is a mix or a
  scalar times one of them). So a bake can keep four factors per direction and light them live exactly; only the
  sun's place (its height, `uSunAt`) enters non-linearly, in the halo of `vSky`.
- A panorama from one eye loses the parallax of the near rings: the forest's first stems stand 22 m out, and the
  cameras move some 20 m. Looked up on a cylinder of the ring's radius it is exact for that ring, but rings spread
  from 22 m to the horizon; for an error under about 1 degree at 20 m of camera movement only the rings beyond some
  150 m bake well (in two shells, about 150 to 300 m and beyond). The near rings stay live or become geometry
  (step 3). So step 2 alone saves less than hoped on the forest; step 3 is where its near rows get cheap.

## Acceptance

The maintainer's measurement on the Mac mini at quality High: near 60 fps facing the fence with a land open, in the
ghosts, and over the audience; the lands looking as before (shots before and after from the same cameras).

## History

- 2026-12-13: created from the maintainer's measurements and the agreed approach.
- 2026-12-13: step 1, the quick fix: where the fog hides the land whole (the veil at the scenery's HIDDEN_FROM), the
  wall's back and the wood round the audience skip the land altogether; the same picture (a fresh review: pixel for
  pixel), no work behind the fog.
- 2026-12-13: step 5 brought forward: one program per land (and none for the closed wall), compiled ahead; why in
  "Notes on the order".
- 2026-12-13: the band's windows and ghosts read a silhouette made once a frame (`stage/ShadowSilhouette.kt`): the
  front lamp's shadow on the surface in the lamp's own view (1024 square, one channel), softened for the ghosts only
  while they show; before, each pixel read the lamp's map 5 times for a window and 32 for a ghost. Stills before and
  after alike. Two review rounds, clean. The forest (9 fps on the Mac mini) goes on in KLANG-00516.
- 2026-12-15: closed with the maintainer, superseded: its steps 2 and 3 were taken over by KLANG-00516 (the lands as a
  far scene of their own), which carries on.
- 2026-12-15: DONE. Superseded by KLANG-00516
