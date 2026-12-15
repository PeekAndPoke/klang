# KLANG-00526: Live act: space's theatre lights are glowing crystals, not fires

> **Status (2026-12-15): IN PROGRESS.** Built; the maintainer to look live. Blue crystals in the baskets, their light
> on the stone and the water, the pond black glass over the ship's depth, the change eased over 2 s. Reviewed in three
> rounds; the specs mutation-checked.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-15: "On the space ship the lanterns in the audience must not be fires. Open fire on a
spaceship, not a good idea. I think some blue or orange glowing crystals would be nice. This would mean that a vista
can influence the torches. Also the lighting of the theater has to react to the color of the torches. And the mirror
of the flame has to become a mirror of the crystals (which will probably become geometry, not sure)".

Today the fires are fixed in the stone theatre (`theatre/StoneTheatre.kt`): an iron basket on a leg at each of
`TheatreTiers.fires`, a flame drawn as a point (`FLAME_FRAGMENT`), their warm light worked out on the stone
(`firelight`, colour `vec3(0.26, 0.105, 0.028)`), small warm glints in the stone's polish (`vec3(1.0, 0.55, 0.2)`), and a
trembling warm streak under each in the water (`theatre/Water.kt`). No land knows about them.

## Decide before implementing

- The colour: blue (the space ship's own light is a cool blue, `lit` in `vSpaceLand`) or orange, or both, alternating
  round the theatre. The plan builds it as a colour the land gives, so it is one value to change.
- Crystals as geometry (the maintainer's guess): yes. A small cluster of a few long six-sided shards per basket, one
  instanced mesh for all, glowing from within (unlit, brighter at the core, a soft rim); in the basket in place of the
  flame, the iron basket staying (or a plain plinth, to look at).

## The work

1. **A land says what burns in its theatre.** The land's look (`VistaLook`, beside its offers) gets the theatre's
   lights: fire (every land so far) or crystals with a colour (space). Common code, so it is specced on the JVM.
2. **One light, two looks.** The theatre's light colour and its liveliness become uniforms shared by the stone, the
   walls and the water: fire flickers fast and warm as now; crystals glow steady with a slow breath, in their colour.
   `firelight`, the glints and the water's streak read them, so the theatre's lighting follows the crystals.
3. **The crystals.** Instanced shards in the baskets, shown when the land asks for crystals; the flame's points hidden
   then. The water mirrors them as a steady streak in their colour, without the fire's tremble.
4. **The pond becomes a glass floor over a shaft** (the maintainer, 2026-12-15: "the pond around the stage should
   probably not be water on a spaceship", and of four ideas: "Options 1 is nice"): black glass, polished, so it still
   mirrors the band and the crystals; through it the ship's depth, ribs and gantries fading downward, a few small
   lights far below, one blinking slowly now and then, found only on a second look. Drawn by the pond's own shader,
   on the same switch as the crystals.
5. **The change** is eased over two seconds (`TheatreLightsFade`): the flames die down while the crystals grow out of
   the baskets, and the light on the stone and the water turns with them. The fires stand before the fence, in plain
   view, where no fog hides anything (the review of 2026-12-15 caught a first version that cut in one frame). With the
   wall closed the theatre has fire.
6. Stills: space, front and stadium shots, at night and in the day world; a fire land beside it, unchanged.

## Acceptance

- In space, no water: black glass over the ship's depth.
- In space, no flame anywhere: crystals in the baskets, their colour on the stone, the walls and in the water.
- Every other land as before, fires and all.
- The change of lights is never a cut: the flames die down as the crystals grow, over two seconds.
- No cost worth naming: one instanced mesh, a few uniforms.

## History

- 2026-12-15: created.
- 2026-12-15: built: `TheatreLights` and `TheatreLightsFade` (common, specced), `VistaLook.lights`, the crystals and the
  shared light in `StoneTheatre` and `Water`, the glass pond with `shaft()`. Review round 1 caught the change cut in
  one frame in plain view (the fog hides only the land): now eased.
