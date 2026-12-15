# KLANG-00509: Live act scenery: a real theatre, a stone rim in water, a sky, and the screen behind the fence

> **Status (2026-12-15): DONE.** The theatre stands; the screen became the lands (KLANG-00516)
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The live act's stage is liked, but the place around it is not there yet: in the main camera the upper half of the
picture is black in every world, the crowd's lights lie as one uniform carpet ("confetti"), and only the camera from
behind the drummer shows a landscape. The maintainer (2026-12-10) brought two research briefs
(`docs/design/scenery/`, what makes scenery beautiful and what makes it spooky) and asked what would make "the whole
scenery look more beautiful", and which parts could later be broken on purpose for unease. The order is theirs:
"the beauty part is step one. Only when the whole scenery is rounded we can look for where to poke holes into it."

Concept art came first (Gemini's image model painting over stills of the show; the pictures lie in
`tmp/scenery-2026-12-10/`, not in git: `concept/` the theatre, `concept/screen/` the screen, the stills beside them).
The maintainer on the first set (2026-12-10):

- "The theater becoming a real theater with stairs and different sections. The solves the confetti problem."
- "The stone rim is nice especially with the water circle surrounding it."
- "The scenery behind the band could change, maybe over time or per song or whatever. Or the scenery might become
  very 'foggy' so that the ghosts and shadow can be displayed." And: "We could also use the 'screen' behind the stage
  to show all kinds of sceneries ... but am uncertain what style these would have."

On the second set (the screen in four styles): "Wow they are all georgous". No style is chosen.

## What is chosen: the theatre

1. **Stone tiers with stairs and sections.** The crowd's lights sit on curved stone terraces that catch a little
   moonlight, cut by dark radial stairs and a walkway, so the carpet of lights becomes architecture
   (`concept/c-stadium-sea-behind-stage.jpg`, `concept/a-aerial-sea-behind-stage.jpg`).
2. **A stone rim round the marble stage, in a ring of still black water** that mirrors the stage's light and the first
   rows (`concept/f-side-moat-mist.jpg`, `concept/c-stadium-sea-behind-stage.jpg`).
3. **A sky.** A band of afterglow at the horizon that fades into the night and follows the time of day; today the sky
   is a night sky in every world, day included. Not named by the maintainer, but in every picture they liked.
4. **The sun drawing.** Seen from above, the lit stage with its warm edge is a sun and the pale stairs are its
   rays (the maintainer, 2026-12-11: "the whole stage plus theater now starts to look like a 'sun' drawing... let us
   keep this"). A change to the stairs, the edge or the ground before the stage keeps it.

## What is open: the screen behind the fence

The space behind the mesh, today a haze with the glow behind the drummer, becomes a screen for scenery that changes
per song or over time and fogs over for the ghosts and the shadows. Four styles were painted, all from the main
camera with the fence at its true size (`concept/screen/`):

- `s1-real-sea`: a real place, open air beyond a cliff edge.
- `s2-haze-sea`, `s2-haze-forest`, `s2-haze-abbey`, `s2-haze-peaks`: shadow play in fog, the scenery as soft
  silhouettes in the fog's own light, one colour per place. Klang-Research's recommendation: it is the language the
  ghosts speak already, each place follows a world's colour (cold, ember, day), and it is the cheapest to make.
- `s3-painted-sea`: a colossal painted backdrop in the manner of Romantic landscape painting.
- `s4-layers-sea`: flat silhouette layers with glowing mist between, as the forest and the ruins round the theatre
  are made today.

The maintainer on `s4-layers-sea` (2026-12-10): "treating the backdrop too much as a screen somehow limits the
experience as in this one". So whatever stands behind the fence is a place, not a picture: no frame, no lit box with
dark edges; it runs on into the surroundings left and right of the fence and into the horizon round the audience.

To test in the show before deciding: the low front lamp throws the band's shadows into that space, so with scenery
in it they fall across the scenery.

## Found on the way

- The right fence post stands behind Rune's head, and its shadow falls into hers, so the Medusa hair of her shadow is
  hard to read (the maintainer, 2026-12-10: "the right fence-bar always collides with Runes head and the shadow does
  too, making the medusa hair less recognizable"). The posts stand 3.2 m apart, the two nearest the middle 1.6 m to
  either side (they were moved once already, for Sirene's eyes in her ghost: `Fence.kt`). To fix: where the posts
  stand against every player's place and shadow, from the main camera.

## Later, not part of this ticket

- More of the beauty set: a low mist in the bowl, dust in the lamp beams, wind in the trees, moths at the front lamp,
  a soft optical finish (it needs a post-processing pass, which the show does not have).
- The unease set. The maintainer on the first ladder of ideas (2026-12-10): "does not seem to have that many good
  ideas. Most rely on motion and/or stopping it. I think we need subtler approaches, things you only 'feel' if you
  do not pay close attention." To be thought through anew once the scenery is whole.

## Decide before implementing

- The screen's style (above), and what happens to the glow behind the drummer in each scenery.
- Whether the sea behind the stage is one of the screen's sceneries only, or the place the theatre stands in.

## The work

Each step behind a switch of its own, off until the maintainer has seen stills of it; one step at a time.

1. The tiers, the stairs and the sections; the crowd's lights placed on them.
2. The stone rim and the water ring.
3. The sky and its horizon band, following the worlds.
4. The screen, once its style is chosen.

Asked by the maintainer, 2026-12-11, still to do (after the welcome page's design):

- The abbey floats in the air: give it an anchor in the land (a hill or rubble it grows out of, mist pooled at its
  foot), and more than a single building cut-out (layers, a fuller ruin).
- The lands are too near: space their layers much further into the distance, so that they still read as a landscape
  when the camera flies up (seen from above, the peaks' layers stand like flat screens close behind the fence).
- Not scenery, noted here so it is not lost: when Sirene walks over to Klaue or Skalpell she stands half out of the
  picture at the edge of the view; she leaves the picture fully or stands where she is seen whole.
- Gemini's plan, still open: the saddle in the middle of the rim; one soft glow behind the drummer; second-look details
  per land.

### Boundaries of every scenery (the maintainer, 2026-12-12)

Each design is found within these; each round's shots are checked against them first. The total (`?camera=stadium`,
the wide shot from the top rows) is the shot they are judged in.

1. **Depth.** The total shows a vista that suggests depth, as much as possible, or something without end (the dead
   wood's ranks going fainter until only the fog is left). Layer behind layer, each clearly paler than the one before.
2. **Sky.** In the total the sky is always visible. Nothing that reads as a roof: no canopy, no ridge or rim tall
   enough to close the view.
3. **The edge belongs to the land.** What lies past the plateau is the land's choice: a cliff (the sea, the peaks), or
   flat ground running on (the dead wood, the abbey's field).

One land at a time from here (the maintainer, 2026-12-12): the dead wood first, then the peaks, the sea, the abbey.
Kept for every land with a cliff (the sea, the peaks): the plateau behind the fence is far too deep (the maintainer,
2026-12-12, from the crane: "the cliff is too far away ... needs to be way closer to the fence"); the theatre stands
close to the cliff's edge, so only a thin strip of it shows behind the fence before the drop. Kept for the abbey: a flat field it rests
on.

What broke them in round 2, for the record: the far ridges grew to a wall (16 degrees above the eye), the forest got a
canopy, the plateau's rim stood up to 4 m, and the depth was lost to layers of nearly one tone.

### Rounds (the maintainer, 2026-12-11)

The sceneries are improved in rounds, each of five steps: (1) shoot the current state from several places and in
several directions; (2) detailed ideas and concept art (Gemini's and our own, after the beauty brief); (3) condense
them, so the core of the idea reaches the viewer and is cheap to draw; (4) build the condensed version; (5) start over.

The intention: "they do not need to be very detailed, especially not in the distance. The viewer has to add things
together in their head. This is why we have the one step with getting very detailed concepts, which we will then
distill and prune, so that the essence is kept, but like in a painting the viewer completes the image."

Candidates for round 1, besides the four lands:

- A giant head of a lizard or snake behind the fence, the stage its tongue (the maintainer, 2026-12-11: "the stage
  could also be a 'tongue' and behind the scene we would show a giant head of a lizard or snake"), with two torches
  bigger than the rest at the front as its fangs ("mimicking the K9 teeth").

The shared base of every place (round 1's condensing): three depths (a far band moving with the camera, the sky
and one horizon height; a ground or water disc from the theatre's rim outward; a ring of simple shapes all round),
one mist, and the flat wall behind the fence gone but for the veil the shadows fall on. The empty wedges beside the
stage, between the audience's ends and the fence, belong to the place (the maintainer, 2026-12-11: the concepts
"answer in part what to do with the empty space between audience and back wall / fence"): the ground or water runs
through them unbroken, and one large near shape stands in each (a sea stack, a rock, a giant trunk, a broken wall,
the jaw's corner), framing the stage from the front and hiding the fence's ends from the side. The pilot place: the
peaks (proposed; the maintainer to confirm).

Round 1, the peaks (commit efaf083cf), built and kept so far:

- The theatre stands on a plateau 90 m across from the stage's middle (the floor a disc), its edge a ragged rim of
  rock, a cliff falling into the land's mist. The far floor takes the land's ground colour, so no navy shows past
  the fog's reach (the black areas beside the fence, 2026-12-12).
- The land is drawn on rings (150, 300, 600, 1200 m) worked out per eye ray: through the fence, and on a band round
  the eye behind everything else (`PlaceBand`), so it holds all round from every camera with one shader.
- The fence curves like a giant monitor (radius 60 m; the maintainer, 2026-12-12); its shaders read places along the
  curve. The side planes, Sirene's eyes in her shadow and the haze follow it.
- The haze behind the band is 40 by 14 m, its sheets 4.2 m deep (the maintainer: too thin, too small, the layers
  further apart), ordered by depth with the mesh.
- One crag at each end of the fence (`PlaceShapes`).

Learnings: what made the place read was the land all round and the ground running on unbroken, not detail; a gap
anywhere (the black beside the fence) reads as a mistake before anything else is seen. Keep each new land to rings,
a rim and two near shapes, and shoot from above as well as in front: the crane and stadium views found the gaps.

Round 2, the sea and the forest (concepts in `tmp/scenery-r3/gemini/`), condensed to three things each:

- Sea: open water all round below the cliff, with a flat horizon and the moon's path behind the drummer; one ring of
  tall stacks and low skerries farther out; two tall basalt stacks at the fence's ends. The one small extra: a
  lighthouse far off to the left. Left out: breaking waves, foam.
- Forest: two rings of trunks all round, a wall of mist and the canopy's line beyond; cold fog filling everything
  below the plateau's edge; two giant trunks at the fence's ends. The small extras: shafts of light behind the
  drummer, a pair of eyes low between the trunks on the right. Left out: roots, bark, leaves, undergrowth.

Round 3, the dead wood (one land at a time, the maintainer, 2026-12-12), kept for now ("keep the dead woods vista as
it is"):

- One sky all round for the forest (`PlaceBand`), with the night's moon in it, so the land and the sky round the
  audience no longer meet at a seam ("The two should not meet").
- Behind the audience fourteen close rings of conifers (`vFirs`, 90 m to 1.1 km), each tree at its own place and in
  its own tone, the farthest melting into the sky ("more trees into the distance", "distribute them more naturally");
  paths left open where the stairs that run all the way down leave the theatre.
- The stems behind the fence: feet fading round into the ground, tops fading into the mist; no haze behind the fence
  while a land is open, a land's mist is its own (`GroundFog.yieldTo`).
- The painted ring round the audience: conifers on the ground (the band reaches the floor, no flying trees), symmetric
  by tendency, no bare snags (they read as poles).
- The stands' two ends step down in terraces toward the fence instead of breaking off (`StoneTheatre.flanks`).

Next: a giant gnarled tree in the empty corner by each end of the stands, its roots over the ground there, grown, not
drawn (space colonization, Runions et al. 2007; branch thickness by Leonardo's rule). The maintainer's bar for grown
trees: FloraSynth ("they have amazing results ... keep it in mind for later"); look there once our own try shows where
it falls short. Then the night version of the dead wood (a dark sky, fires far off). Open: a faint dashed vertical line
in the stadium total at its left edge, already in earlier rounds' shots; its source is not found yet. Frame cost not
measured yet.

Round 4, the eyes and the stage (2026-12-13):

- The eyes in the dead wood (`WoodEyes`): the one pair, which the maintainer liked ("It even is behind the trees.
  This is nice"), now moves now and then ("not too often"): a spell of some 40 s (16 to 64), it closes, and opens
  again elsewhere among the dead stems. Now and then a second pair (nearer, 42 m) or a third (farther, 75 m) is there
  as well ("another pair of eyes, or maybe sometimes even multiple"), each hidden by the stems nearer than it. Sirene's
  eyes in her shadow do not wander ("Sirene eyes must not wander they must stay on her shadow").
- The stage a circle round the band (`StageEdge`: 8.75 m round a middle 0.75 m before the stage's), which just
  touches the fence's line behind; it was an oval cut straight at the back, the band in its back third ("this angle
  looks like a toilet seat"). The middle sits forward so Sirene's walk up close to the total camera (to some 8 m)
  keeps 1.1 m from the edge. The dark ground round it is still the oval the first row makes.

Ideas the maintainer is thinking about, not to build yet (2026-12-13): the fence bent the other way, its middle toward
the band and its ends sweeping back, with one more sector of audience on each side, so the stage, the aisles and the
stands read as a shining sun, everything concentric round the circle; and the audience as an oscilloscope, each one
lifted by the music's swell as it reaches them, later the farther they sit (sound at 343 m/s takes some 30 ms to the
first row and 180 ms to the last), a ring running outward through the crowd on each beat.

A land for later, the desert (the maintainer, 2026-12-13): wind from one side; dunes; far away a giant statue, a
cloth round its shoulders that waves in the wind. Thoughts for when it comes: the wind is one direction for all of
it, sand blowing off the dunes' crests in thin veils and the cloth streaming the same way, so the eye reads the wind
before it reads anything else; the dunes as soft ridges behind each other, paler the farther, like the peaks; the
statue only a dark shape in the haze, its cloth the one thing that moves at that distance, slowly, so it reads as
huge. And something that shows the wind blowing sand about (the maintainer, 2026-12-13): streaks of sand low over
the ground racing past, thicker near and thinning with distance, now and then a gust that lifts a brighter veil
across the view; perhaps a few grains drifting through the theatre itself, so the wind reaches the audience too.

A land for later, the palace (the maintainer, 2026-12-13): tall trees planted in an alley, swaying slightly in the
wind, the trees that wave in the wind from the Trees-Main-Dev session's project; the alley points toward a giant
palace far off, a landscape between. Thoughts for when it comes: the alley is what gives the depth, its two rows of
trees running together toward the palace, which sits at their vanishing point behind the band, so the stage, the
alley and the palace lie on one line; the landscape between in a few soft planes in the haze, the palace pale and
large, its windows perhaps lit at night. Before taking the trees over: ask Trees-Main-Dev how they are made and
under which licence their project's code is (Klang is AGPL), and credit them.

Round 5, space and the wood's speed (2026-12-13):

- A land of its own, space (`?vista=space`, `VistaLook.Space`, not in the tour), from the concept art "the void
  cathedral" (`klang-ai/notstrom/concept-art/_spaceship`). The maintainer first: "the idea stands. I do not like the
  architecture of the 'spaceship'"; then: "the architecture is not too bad ... maybe we start from there". Kept from it:
  a nebula of magenta and deep blue in a band behind the stage, rising from left to right; stars; the white dwarf where
  the night's moon stands, so the flight's stop still looks at it; a dome of dark ribs with cool running lights, ending
  in a ring of light short of the top, the crown open (the sky boundary: no roof); a dark deck inside it, a ring of
  lights where the plateau ends. Nothing grows round the audience there. Then the outer space only (the maintainer:
  "leave the interior as is and focus on the outer space instead"): the gas frayed, with bright knots; stars of their
  own colours, a few bright ones; a ringed planet low behind the stage on the left, lit from the side (from the right),
  so half of it lies in its own night; now and then a shooting star, mostly over the stage's side. The fence stays as it
  is in every land ("the fence is somehow an anchor between the scenes"), so no containment field. Left for later: the
  ship's slow roll (the dwarf drifting over a song).
- The dead wood was a frame rate killer on the Mac mini, "from 60fps straight to 10 or so" (the maintainer). Every
  pixel worked through all 22 rings of trees, on the band round the eye and again on the wall; each ring is now
  skipped where it can show nothing. Most stray conifers toward the stage went with it (a 32-bit rounding in the
  hash let about one cell in 500 have a tree where its share is 0; those between some 0.8 and 1.1 radians round
  from behind the stage still stand), and the lowest drooping tier of an old conifer no longer shows below the
  ground. If the wood is still too slow, the next step
  (the maintainer asked, 2026-12-13: "could we make the tree meshes instead?"): instanced meshes for the stems and
  the near conifer rows (some 3000 stems and 3000 to 4000 conifers, a few hundred thousand triangles), their mist,
  faded tops and feet in their material; the depth test hides what stands behind and the eyes behind nearer stems;
  the far rows stay painted. The hard part is the wall: today the land is painted on it so it can open and close.
- The toolbox (`Toolbox`): what the shaders read instead of working it out every frame, made once as the stage is
  built (the maintainer, 2026-12-13: a shared tool box "computed once before the show starts to avoid stutters during
  the show. We can add more precomputed things to the tool box over time"). First in it: the gas of space, drawn once
  into a picture of the whole sky (2048 by 1024, half floats), one look per pixel instead of some 70 steps of noise,
  twice a frame. Its drift is now a slow turn round the band's pole (the band stays, the gas flows along it). To
  judge in the running show: whether the knots show facets where the picture is magnified (then only the knots live).
  The plan for the wood round the stadium (the maintainer asked whether meshes play well with the gradients): the near
  rows as instanced meshes with the same mist and light in their material, the far rows baked into the toolbox as a
  picture all round, the painting behind the fence kept; dead stems first.

For later (the maintainer, 2026-12-13), not built yet:

- The band's shadows and the ghosts behind the fence "must never appear while a vista is still visible"; today they
  sometimes come with the stroboscope while a land shows. So "a 'SceneryManager' or similar that is the central
  authority of what is on and what is off and what can be turned on": one place that holds which of the looks behind
  the fence (wall, land, shadows, ghosts, haze, the fence itself) may be on together, and that the strobe, the time
  of day, the tour and the keys ask before they turn something on, instead of each switching on its own.
- In space the fence fades out: as the camera turns, its fine lit lines look like aliasing. Open: how this fits the
  manager (the fence as one of the things it turns on and off, per land; in every other land the fence stays, "an
  anchor between the scenes").
- Each scenery says what it can do (the maintainer, 2026-12-13: "each scenery also needs to provide what it can do.
  F.e. if it has the opaque wall for the shadows / ghosts available. The space scene would not and therefore we will
  not have ghost / shadows there"). So the manager does not hold a list of exceptions: each land declares what it
  offers (an opaque wall the shadows and the ghosts can fall on, the fence, the haze, the surroundings round the
  audience), and whatever asks for a look (the strobe, the time of day, the tour, a key) gets it only where the land
  shown offers it. During a change of land only what both lands offer stays on (the shadows and the ghosts never while
  a land is still visible). A new land then needs no change anywhere else.
- Built (2026-12-13, the maintainer: "Ok please go ahead"): `SceneryManager` with `VistaLook.offers`
  (`SceneryOffers`: screen, fence, surroundings; space none of them). It decides each frame the land, the wall's
  opening, the fog, and how far the band's shadows and the ghosts (the windows, the ghosts' glow, Sirene's eyes in her
  shadow, the band's shade on the land), the fence and the surroundings may show. The shadows and the ghosts wait for
  the fog to hide the land and never show in space; a land changes only behind thick fog, and during a change only
  what both offer is on; the fence and the surroundings fade (in space the fence is gone). Note: the band's shade on a
  land's mist now goes too while the land is seen (the maintainer's rule); to judge in the running show.
- The eyes in the dead wood dimmer, smaller, a deeper amber, each pair glowing up and sinking back slowly (the
  maintainer: "too bright ... they need to appear a bit more 'hidden' / mysterious").
- The toolbox is made a band a frame while the figures load (the maintainer: it "seems to fully block the ui"), its
  shader compiled first where the browser can do it on its own time; the show starts once it is made.

Shot plans and pictures of each round: `tmp/scenery-r<n>/` (not in the repo). On the show's page `?t=` is not taken
(only the picture test freezes the show) and `opening=night` keeps it dark until the song: shots use `opening=off`, a
fixed `world=`, and a wait after the click.

## Acceptance

- The maintainer has seen each step in the running show and kept it.
- The frame cost of each step is measured against the show before it (KLANG-00493 holds the frame cost idea).

## History

- 2026-12-10: created from the scenery session (the briefs, the stills, two rounds of concept art).
- 2026-12-10: step 1 as a first try, `?theatre=tiers`: stairs and a walkway drawn on the dark terraces, no lights on
  them (`TheatreTiers`, `Crowd`); stills in `tmp/scenery-2026-12-10/tiers/`. Waiting for the maintainer's look.
- 2026-12-11: `?theatre=tiers` grown into a theatre of stone (`StoneTheatre`, `Water`, `SkyLight`): paved ground
  from the first row, an upper tier lifted onto a wall with arched doorways, a broken rim wall with column stumps
  (none before the moon), 21 fires in iron baskets with their light on the stone, a stone rim round the stage with
  a ring of black water mirroring sky and fires, a sky band per world, and the back rows dancing less (randomly).
  Rune's fence post is still open. Stills in `tmp/scenery-2026-12-10/stone/`.
- 2026-12-11: the stage's edge made visible: a warm line of light along the stone rim, its glow on the water (the
  maintainer: the stage "does not 'bind' with the audience" without one).
- 2026-12-11: a first try at the land behind the fence, `?vista=sea|peaks|forest|abbey` (`VistaLook`,
  `_vista_painting.kt`, `Fence`): the surface behind opens from the top down in ragged patches (six seconds) onto a
  land worked out in depth for each pixel, layer by layer, in mist; the band's shadows fall dark into it, the ghosts
  stay. Not yet per song. Still too bright and even at night, waiting for the maintainer's look. Stills in
  `tmp/scenery-2026-12-10/vista/`.
- 2026-12-11: the band lamps' cones wider and softer (0.65 rad, penumbra 0.85) and the mirror floor's tilt for the
  light calmer (80 times the broad ripple's bend, was 200), after the maintainer found the pools "patchy".
- 2026-12-11: no fence posts behind the band any more (the nearest two 13 m out to either side): between the players
  no place stayed clear of Rune's head and the growing ghosts in both songs (the maintainer: "or no bars at all?").
  The stage's rim a low narrow lip (0.12 m, 0.022 of the oval); no fire at the middle aisle's first row (it stood in
  the wide total's picture); the three back lamps 7 m back and 7.4 m up, aimed at the band, brighter, so their pool
  lies round the band and the floor shadows stay as long.
- 2026-12-11: the stage's rim level with the floor (0.03 m, the water at 0.015) with one line of light in its top,
  drawn never thinner than a pixel, so it no longer breaks into dashes at 1x (the maintainer asked to raise the stage
  instead; the stage, its band, lamps and mirror stand at 0, so the ring came down).
- 2026-12-11: the fog before the land (`VistaVeil`): thick while the band's shadows or the ghosts are shown, a pale
  drifting screen that takes the lamps' light and holds what the wall held (the sun, the cold world in the shadows),
  the land only glimmering through; thinning slowly when they go, so the land shows (the maintainer: "The fog can be
  dense when the shadow / ghosts are shown, otherwise it might thin out"). It comes in over 2 s, all the way at a third
  of the lamp's rise, so it stands before the shadows are seen; it thins over 8 s.
- 2026-12-11: the new look has the theatre of stone and the lands behind the fence by default; the lands come in turn
  (`?vista=tour`), the next each time the fog stands thick all the way after the land was seen, the land then hidden
  whole, so it changes unseen (the maintainer: "Please enable the vistas by default. Can we fade between them or swap
  them when the stage backdrop turn opaque?"; "we do no longer need the theater=tiers param").
- 2026-12-11: a shallower theatre (the slope 0.25 to 0.16, its top row some 8 m up instead of 11; Gemini, round two:
  "lower and widen the dish ... a shallow, classical Greek 8 to 9 degrees"), so from the stage the land and the sky
  fill the upper half; the reverse total wider (52 degrees) and looking a little up, and `?view=reverse` to hold it;
  the mixing desk's view further back (56 m), lower (9.4 m) and looking at the stage, the land above it.
- 2026-12-11: the land and its surroundings one picture (the maintainer: "the left and right surrounding do not fit
  with the vista"): where a land is open the shapes beside the stage give way and the land fills the fence's whole
  width, darker toward its ends; the surface behind stands 48 m high, so the land goes on up into its own sky; the
  surrounding round the audience is the land's own (trees for the forest, ruins for the abbey, standing stones for
  the sea and the peaks).
- 2026-12-12: round 3, the dead wood: one sky all round with the moon, fourteen rings of conifers behind the audience,
  soft feet and tops for the stems, no haze while a land is open, the painted ring on the ground, the stands' ends
  stepping down. Shots now in software rendering at the lowest priority (the maintainer's rule of 2026-12-12). Three
  review rounds, the last clean.
- 2026-12-13: round 4: the eyes in the dead wood move now and then and bring company (`WoodEyes`); the stage a circle
  round the band (`StageEdge`).
- 2026-12-13: round 5: space as a land of its own (`?vista=space`); the dead wood skips each ring where it can show
  nothing (abe7eeb7e), after the maintainer saw 10 fps on the Mac mini; tree meshes noted as the next step.
- 2026-12-13: the toolbox, made before the show starts; the gas of space baked into it.
- 2026-12-13: the scenery manager; the wood's eyes dimmer; the toolbox made a band a frame.
- 2026-12-13: a fresh review of the manager: the band's real shadows from the lamps (not only the windows and the
  ghosts) now go with its screen on the opened wall, and the land is wholly hidden by the fog before they show.
- 2026-12-15: closed with the maintainer. The theatre (steps 1 to 3) stands. The screen's style (step 4) was answered by
  the lands: each a far scene of its own behind the fence (KLANG-00515, then KLANG-00516), which also answered
  "the lands are too near" and the floating abbey. Sirene half out of the picture went to KLANG-00523; Gemini's
  plan (the saddle, one soft glow behind the drummer, second-look details) is in KLANG-00501.
- 2026-12-15: DONE. The theatre stands; the screen became the lands (KLANG-00516)
