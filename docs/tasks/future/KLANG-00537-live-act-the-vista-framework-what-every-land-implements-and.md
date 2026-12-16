# KLANG-00537: Live act: the vista framework, what every land implements and may change

> **Status (2026-12-16): IDEA.** Topic 4 of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "What is the 'framework' in which every 'vista' lives. So what does every vista need to
implement / is able to implement, and what will they not be able to do for now. How can a vista influence the theater
(f.e. torches vs. crystals)".

## What is there today

- `VistaLook` (`stage/VistaLook.kt`), an enum: per land its word in the address, its number in the shader, the
  surrounding round the audience (`Surrounding`: stones, forest, ruins, none) and what burns in the aisles
  (`lights`: fire, or blue crystals for space). A `when` over the enum, not a member of the land.
- Every land in one shape (`stage/FarLand.kt`, KLANG-00516; `klangviz/ref/scenery.md`, "How it is drawn"): the far
  scene's pass draws what has no outline (`vLand`, one program per land, in the shared painting shader), and each
  land's `FarLand` (`Sea.kt`, `Peaks.kt`, `Wood.kt`, `Abbey.kt`, `Desert.kt`) adds cards and solid meshes, listed in
  `FarScene`. Space has no things; its pass draws it whole. A new land touches four places: the enum, the shader, its
  file, the list.
- `SceneryManager` (`stage/Scenery.kt`) is the one authority frame by frame: which land shows, the fog, the wall's
  opening, and what the scenery offers (`SceneryOffers`: `screen`, `fence`, `surroundings`), which the lamps, the
  ghosts and the tour ask.
- A land's things are lit live by the show's light (the sun, the moon, the lamps) but cannot light the theatre or
  the band; they cannot move into the theatre; their sky is the show's.

## Questions for the round

- The contract: what a land must give (its pass, its things, its offers, its surrounding, its look in the theatre),
  and what it may give (its own sky colours, its sound, its weather, its light on the band, its own camera shots).
- One file per land with everything it is (a class or an object implementing the contract) instead of a land spread
  over an enum, a shader and a list.
- What a land cannot do for now (said out loud, so nobody tries): reach into the band, change the song, own the
  camera, cost more than its share of the frame on the Mac mini.
- How it influences the theatre: topic 5 (KLANG-00538) and topic 6 (KLANG-00539).

## History

- 2026-12-16: created from the maintainer's question.
