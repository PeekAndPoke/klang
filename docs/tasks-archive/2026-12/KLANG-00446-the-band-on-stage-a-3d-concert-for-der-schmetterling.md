# KLANG-00446: The band on stage: a 3d concert for Der Schmetterling

> **Status (2026-12-15): DONE.** The standalone band became the live act; Wucht's arm is KLANG-00524
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-11-15): a demo to close Klang's first year, due about 2026-12-15. A 3d band plays Der
Schmetterling: two guitarists, a bass player, a marimba player, a "Gummieimer" player and a drummer, on a stage with
lights. The musicians know what to play from the song's tags, and the lights follow the music too.

The look (maintainer): caricatures, "dark" and "gloomy", "almost only visible as silhouettes", with glowing eyes that
follow how hard the player plays at the moment.

Later, not in this ticket's first steps: a two-way concert. The user throws things (eggs, tomatoes) at the
musicians, and a player who is hit makes an audible mistake. That needs changes in the song and a way to hand
parameters from outside into a running KlangScript, which does not exist yet.

"It will for sure not be a oneshot, and this is totally fine": the look is found in rounds with the maintainer.

## What is known

- The events are there: `spine.playbacks.nowPlaying`'s `signals` carry `KlangPlaybackSignal.VoicesScheduled`, each
  voice with its start and end time and its `VoiceData` (tags, note, gain). `VoiceRain` reads them this way.
- The song's tags: `lead`, `guitar1`, `guitar2`, `guitar3`, `bass`, `trommel`, `kick`, `snare`, `hats`, `shaker`,
  `countin`. Which tag belongs to which musician is to decide (below).
- three.js is in the app (Kraft's `addons_threejs`, used by `MotorBackground`). Whether the addon brings the glTF
  loader and skinned meshes is not checked yet.
- Blender 5.3 is on the machine (`/snap/bin/blender`) and runs headless as the agents' user: a Python script builds
  a figure, renders pictures (Cycles on the CPU, about 20 seconds for two) and exports glTF. No MCP server is needed.
- A first figure (2026-11-15): a skeleton of points with a thickness each (the Skin modifier), smoothed, and an
  armature made from the same points (22 bones). The mood of the pictures is right; the figure is a plain mannequin,
  no caricature yet. The glTF export left the body out: the modifiers have to be applied before the export.

## Decide before implementing

1. The figures' shapes: one skeleton for all six, each a caricature by its proportions (maintainer's eye, in rounds).
2. Which tags each musician plays (three guitar tags and a lead for two guitarists; `trommel` and the Gummieimer).
3. Where the demo lives in the app: a page of its own, or a visual on the visuals screen.
4. Where the Blender scripts and the exported models live in the repo. Blender is run by hand and its output is
   committed; it never becomes part of the Gradle build.

## The work

The maintainer (2026-11-15): "develop everything in a tmp folder, standalone first before porting it to kotlin". So
steps 1 to 5 are built as a plain page with three.js outside the app, fed by a recording of the song's events, and
ported to Kotlin once the show is right.

1. The figures in Blender, by script: shapes, the armature, the eyes; pictures for the maintainer.
2. The instruments, by script as well.
3. The stage in the app: three.js, the models loaded, the lights, the camera.
4. The motion: each voice sets a target (a stick on a drum, a mallet on a bar, a hand on the neck), the arm follows
   by inverse kinematics; a sway on the beat in between. The eyes glow with how hard the player plays.
5. The lights from the music: kick, snare, the song's parts, the level.
6. Later: the throwing and the audible mistake.
7. Later, asked for by the maintainer (2026-11-16): a camera movement that very slowly zooms out from the total.
8. Later, from the maintainer (2026-11-16): the stroboscope "is still a bit too bright ... hurts the eyes".
9. Later, seen 2026-11-16 (recording and live alike, seed 2897 at 157 s): the frontwoman on a stroll can stand
   right in front of the camera during a close look at another player, and fills the picture. A look should
   avoid her, or she the look.

## Queued: Wucht's strokes on the snare and the toms (the maintainer, 2026-12-13)

"There is a very strange snapping in his whole arm going on... Which makes it look pretty 'broken' and ragdoll-like.
So something in the way the arm with the stick hits down and comes back is off. Maybe the movement of the elbow, not
sure." Queued after the scenery work then in hand (KLANG-00509's round 5, the scenery manager, the toolbox). To look
at first: how the arm reaches the target and comes back from it (the elbow's bend and swing between two strokes,
whether the arm jumps where one target hands over to the next), against slow frames of the drummer in a close shot.

## Acceptance

The maintainer watches Der Schmetterling played by the band and says it is good enough to show.

## History

- 2026-11-15: created. Blender headless proven, a first figure rendered.
- 2026-11-15: the standalone stage (`tmp/band/`, not in git): `blender/figures.py` builds six figures on one
  skeleton (a bone per real joint, named after the joint it ends at; shaping points add no bone) and exports glTF;
  `web/` is a three.js page (`rig.js`: bones by name, the figure's own measures, a two-bone reach; `drummer.js`: stool,
  kit, sticks, hits as events). Maintainer's steers: figures less comic and closer in size; the nod on the beat with
  small variations; the hand in line with the forearm, the stick along the hand; the kit far enough out that the
  elbows hang. Stills by `app-shot` with WebGL; the maintainer watches it live through a local server he starts.
- 2026-11-15: the whole band plays the recorded song in the standalone page. One render writes the audio and the
  events of that very render (a scratch spec, kept as `tmp/band/BandRecordingScratch.kt.txt`, never in the sources;
  the song is seeded by the time of day, so audio and events must come from one run). Who plays what: drums `kick`,
  `snare`, `hats`, `countin`; marimba `lead`; Gummieimer `trommel` (maintainer); bass `bass`; lead guitar `guitar1`;
  rhythm guitar `guitar2` and `guitar3` (my choice, open). Known: the events carry almost no dynamics (the gain of a
  part is nearly constant), so strokes and eyes do not follow how hard a part is played yet.
- 2026-11-16: the maintainer on the standalone show: "this really makes me laugh ... it is good". What was settled on
  the way, all in `tmp/band/web/`: `trommel` is a trumpet (it sounds like a held melody, the bucket drum did not fit;
  between phrases he holds it at his side in one hand); the marimba floats, without legs, and is smaller; the drummer
  sits on a riser, the open hat goes to the crash, a crash is the free left hand's; a played string alone lights up
  (flash, hold at 30 %, fade); the band stands in an arc, the trumpet player in front but left of the bass drum. The
  nod: as strong as the sound's energy over a second and a half (measured once from the audio, `energy.py`), never a
  single loud moment for the head; a character per player (`CHARACTERS` in `main.js`: depth, beats, lateness,
  chance, which body parts take the beat, steady, fits), the trumpet player as frontman the balanced one, the bass
  player steady, the rhythm guitarist headbanging only in rare fits. The recording is 328 cycles now (9 min); the
  song's parts come and go on schedules of their own and the recording is a cut, not an ending.
- 2026-11-16: more settled in the standalone show (still only in `tmp/band/`, not in git). The frontwoman: the
  trumpet player is a woman, a little athletic, level shoulders, a long neck, a long rounded skull after ancient
  Egyptian sculpture (a sea shell hat was tried and is kept in the script, unworn); she holds the trumpet loosely at
  her side between phrases and strolls the front of the stage in rounds, a slow dance-walk in time, back to her place
  with a wait; upright, little nodding. The drummer: both feet on the kick, a second, open hat for `oh`. The marimba
  player: relaxed arms between phrases, into position three cycles ahead, arms before body. The string players: the
  hands go to the played string (pitches shared over the strings by how often they are played), the fretting hand
  stays in one position, guitarists strum from the wrist; the rhythm guitarist looks at the viewer now and then.
  A body pattern per player, seen only in the reflections (`pattern.js`). Eyes set into the faces, a chin for all.
  A walk-in of 15 s before the song: dark stage until the click, the lamps up at once on it, the players in one
  after another, the marimba in place from the start. The camera (`camera.js`): mostly the total, three looks in a
  row about every 80 s, back by a cut or now and then a slow dolly zoom. Lamps with an analog wander, shiver and sag.
- 2026-11-16: the show grew in the prototype, now `prototypes/band` (a new top-level folder for prototypes): a wall
  with an ornament behind the band, light moods for the two main lamps, a low front lamp in several colours, a
  stroboscope on the bass drum's fast runs, fog on the floor, the audience as held-up lights with a stadium shot,
  camera rounds (looks, a way round one player, a flight round the band) and camera keys, one seed for a whole
  performance, eye sockets, a chin for the frontwoman, NOTSTROM on the bass drum, oversampling on a key. The code
  was sorted and reviewed (no change in what it shows, by 18 identical stills).
- 2026-11-16: ported to Kotlin (cb169d069): the module `klangviz` (package `io.peekandpoke.klang.viz.liveact`), the
  demo app `klangviz-demo` that plays the recording, and the three.js types it needs in `workshop/threejs`. The same
  picture as the prototype: of 18 fixed stills 17 are identical pixel for pixel, one differs in one pixel. Next:
  the music and its events from the engine, live (no ticket yet; see the epic, KLANG-00447).
- 2026-11-16: the audience stands in half a circle around the stage (the maintainer: "as if they are in a giant open air theater - half a big circle"); `CrowdPlaces`, with a spec.
- 2026-11-17: the camera does a little more (the maintainer: "could use more camera cuts and movements. not too much but a little more", and asked for the travel "from the total over the audience back to the FOH" and "the other way around"): a fourth kind of round, the flight to the mixing desk and back (`Flight`, with a spec; `?move=flight`), and two looks in a row in the first half of a round of looks or with an arc.
- 2026-11-17: the reverse total (the maintainer: "a reverse total over the shoulder of the drummer so the crowd can be seen for longer... slight camera movement jitter"): a fifth kind of round holds it twelve bars; `?move=reverse`, key u. The first try, held by hand, was too unsteady (the maintainer: "the camera jitter is too much. Imagine a camera-drone that is almost steady in place"): it hovers now (`hover`, with a spec). A string player no longer turns his head to a camera behind his back (`inSight`), and no dolly back to the total starts from a shot that looks away from it (`looksAway`, with a spec): the key d cuts there, and so does the show's own way back from the drummer's look over his shoulder, which could swing the camera right round before. The show's way back from the frontwoman is a cut too, as she may stroll off meanwhile.
- 2026-11-17: half as many people again in the audience (the maintainer: "say 50% more people in the crowd"): about 12,500 lights.
- 2026-11-17: the audience's lights differ (the maintainer: "slightly different colors and sizes and analog flicker in brightness"): each its own colour, size, brightness and uneven flicker, worked out on the graphics card.
- 2026-11-17: the audience was too jumpy (the maintainer: "too much up and down as if they would jump 2m high"): a light now rises and sinks softly with the beat by 12 cm at most, where it bounced by up to 38 cm.
- 2026-11-17: the string players straighten up now and then (the maintainer: "Currently they are always hunched over"): the back comes up, the chest opens, the head lifts, for 4 to 9 seconds, about every second stretch of 21 (`Straighten`, with a spec; `?straight=1` holds the pose).
- 2026-11-17: the lamps behind change (the maintainer: "sometimes only the two others or only the inner one are active"): a rig holds 14 bars and goes over into the next in 2; three rigs in five are all three lamps, one in five each the outer two and the inner one alone, turned up (`BackRig` in the light plan, with specs). The inner one lights the middle only: the two guitarists at the sides stand in the dark then, and the drummer while only the outer two are on. `?rig=outer`, `inner` or `all` holds one.
- 2026-11-17: the audience's last rows vanished whenever the camera went round the band (the maintainer: "the audience is culled in the far back when the camera rotates"): the camera saw 60 m far and the audience reaches 62 m from the stage. It sees 110 m now (`Stage.FAR`).
- 2026-11-17: the string players' left hand is where a player's would be (the maintainer: "I would like it look realistic on the guitar which string and handposition is used"): each note has its string and fret in the real tuning (E A D G B E, the bass E A D G), the hand holds a position of four frets and leaves it as seldom as the passage allows, open strings are used, a chord's notes each have a string, and a note too low or too high is played octaves nearer (`Tuning.grips`, with a spec). What was played stays as it was held when a live song grows.
- 2026-11-17: the marimba player holds four mallets, two in each hand (the maintainer: "Try four mallets"): a single note with a hand's inner mallet while the outer one rides beside it, notes that sound together shared between the hands (`malletShare`, with a spec).
- 2026-11-17: her weight went from leg to leg too hectically (the maintainer): the body now goes by where the hands play over some five seconds, where it was two, and bends softly into the move (`beyond`, with a spec).
- 2026-11-17: the name on the bass drum went over its ring on the maintainer's MacBook: it was set in whatever font the machine has, with hair space characters between the letters. The letters are now measured and set one by one, so the name is as wide everywhere (`nameSize`, with a spec).
- 2026-11-17: the rhythm guitarist has a bit of a neck and a chin (the maintainer: "instead of the upper body going straight into the head we need a little Kinn when seen from the side"): the neck is longer and slimmer, the throat is set back under the chin, and the chin is broad rather than pointed (`figures.py`; the other five figures come out the same, `check/models.py`).
- 2026-11-17: his face is flat again (the maintainer: "it looks as if the guitarist has his mouth wide open"): the hollow between the head and the chin under it is filled (`flatten_face`), nothing is drawn out for the chin, and the chin is the edge where the throat goes back.
- 2026-11-17: the frontwoman's chin sits lower (the maintainer: "it points a bit too far up ... not bigger, just lower"): it is drawn down more than forward, as large as it was (`draw_chin` with `drop` and `fore`).
- 2026-11-17: the box on the rhythm guitarist's upper body is gone (the maintainer: "this rectangular thing needs to go away"): his belly was a piece of its own set before the trunk, which left a hard edge across the chest and no belly at all. The belly is now the trunk's own, carried forward and full.
- 2026-11-17: the six have names (the maintainer, final that day): Wucht (drums), Beben (bass), Skalpell (lead guitar), Sirene (the frontwoman, Eimer until then), Rune (marimba), Klaue (rhythm guitar). They are the players' names in the code (`Player`), their models' file names and the `?head=` switch; the song's parts keep their names. The script that builds the figures moved from the prototype to `klangviz/figures/` and has a builder for each character (the maintainer: "each character gets its own builder class. Then you do not need to parameterize the functions but can be very specific for each character"): `figure.py` holds the one skeleton and the shared steps, a file per character its measures and its own shaping, `figures.py` builds, exports and takes pictures (`close=<name>`: one character alone in plain light). The split changed no figure (`check/models.py`, all six equal by content under their old names). The prototype page keeps its models as it last had them.
- 2026-11-17: the look along the marimba's bars stood in the rhythm guitarist's guitar (the maintainer: "it is nice but the camera clips into the guitar"). It is taken from before him now, his guitar at the picture's edge, and every look's camera is set some 1.3 m from where the players stand that it does not look at: worked out once for each look from the band's places and carried in the player's own space, so a look is the same at every moment and goes with a player who strolls (`looksOn`, `clearLook`, with specs, one of them over the band's own looks and places). Pushing the camera anew at every frame was tried first and made it jump when someone strolled by (two review rounds): five more looks came within a metre of another player.
- 2026-11-17: Rune's shadow has Medusa's hair (the maintainer: "moving medusa hair, like snakes, but only in the shadow on the backwall"): nine snakes on her head that are not drawn but stand in the lamps' light, so they show in her shadow on the wall behind the stage, and in her shadow on the floor (`MedusaHair` with a spec, `ShadowHair`; `?snakes` draws them, `?nosnakes` leaves them out). Thick, spread to all sides and rooted inside the head, so no gap shows (the maintainer, the same day; shorter ones were tried and the longer were better).
- 2026-11-17: the audience stands closer (the maintainer: "the crowd could be closer"): the first row is 11.5 m from the stage's middle, where it was 16 m; nearer it would stand in the cameras' way (the widest way round the band is 9.7 m out).
- 2026-11-17: each snake's own head has a mind of its own (the maintainer: "when the head of Rune moves it is as if the snakes are pulled along ... each head tries to keep a certain distance from the head and compensates, unless the snake body is fully extended in a straight line, then the head has to follow"): it does not nod or turn with her head but makes for its own place unhurried, and is pulled along only at the end of its body (`pulledHead`, with a spec). The one thing in the show that goes on from the frame before; a still shows each head where it wants to be.
- 2026-11-17: Klaue wears the marks of a claw (the maintainer: "looks like a pyjama with the dots ... maybe scratch marks from a claw"): four scratches side by side, slanting down the body, thin at both ends, one such mark in most of the fields the body is cut into (`ClothPattern.Claws`; a pattern can now have statements before its expression).
- 2026-11-17: the snakes writhe a fifth slower (the maintainer: "a little too fast ... just a little").
- 2026-11-17: the theatre stands under a night sky (the maintainer: "stars in the sky and an occasional shooting star ... a moon ... and some thin clouds passing by the moon ... very lightweight"): 900 stars as small sharp points that twinkle unevenly, a moon low over the audience's back rows with thin clouds drifting past it, and a shooting star about once in a minute and a half (`Sky` with a spec, `NightSky`). It goes with the camera, costs three draws (the clouds are worked out only on the patch of sky round the moon), and `?nosky` leaves it out.
- 2026-11-17: straight before the stage the ground stays open 16 m out, where the lamps' light and the fog reach; at the sides the first row stays 11.5 m off (the maintainer: "we should avoid this overlap ... distance on the very left and right needs to stay the same"). The open ground's edge is an oval.
- 2026-11-17: the sky shows above the theatre's rim only (the maintainer: "the glow of the moon reaches into the stadium ... below there must be no moon halo"): the terraces the audience stands on are there now, unseen in the dark, and hide what lies behind them.
- 2026-11-17: Klaue's belly is a hint smaller (the maintainer: "a little less fat ... not so much waist fat").
- 2026-11-17: the eyes work the other way round (the maintainer: "when a musician is not playing the eyes are almost white, tinted by the individual color. The longer they play the more pure their eye colors get. Full eye color is hard to reach as it also cools down"): each pair is a pale, almost white light while its player rests and takes on its own colour the longer they play, all of it once they are nine tenths warm; they cool to a third in seven seconds (`EyeWarmth`, with a spec; `?warm=1` and `?warm=0` hold them). The eyes' light now goes to the screen as it is, and lower: it was so bright that it was white whatever its colour, and the film's curve turned what was left pale. The colours: Wucht orange, Beben light blue, Skalpell salmon red, Sirene yellow, Rune turquoise, Klaue yellow.
- 2026-11-17: Rune's bust is a little fuller (the maintainer).
- 2026-11-17: the moon's glow still showed in the last rows (the maintainer: "the moon glow reaching too deep into the audience"): between the ground there and the lights held two metres above it. The unseen terraces now reach to the people's shoulders, 1.65 m up: they stand there, dark, and only their lights are above them.
- 2026-11-17: a cleanup round (the maintainer: "check for .asDynamic() for all threejs code and update the type definitions accordingly"; "check if we are culling things that are not visible ... only obvious optimizations"). No untyped three.js call is left in the live act: each became a type in the workshop (`three_geometry.kt`, `three_renderer.kt` and more in the three older files; specs against the real three.js in `ThreeGeometrySpec`), and the twelve untyped uses that remain are the page's own (DOM casts, two browser flags, the helper that frees a tree of unknown nodes). The render review found the wasted work in the lamps' shadow passes, which draw the band again for each lit lamp, and five fixes that are right for any camera went in: the marimba's 37 tubes are one mesh drawn 37 times; of a string instrument only the body, the neck and the head throw a shadow; the eyes throw none and are drawn once; the moon and the shooting star are left out when out of sight; each figure has a fixed sphere it stays within, so a close look at one player no longer draws the others. By the review's count that is about 310 of 769 draws a frame fewer with three lamps lit; not measured on a machine yet. The pictures are the same but for a few hundred points at those shadows and the eyes' edge.
- 2026-11-17: each member has an eye colour of their own (the maintainer: "yellow is not a good color and everyone needs their own distinct one"): Wucht dark orange, Beben sea cyan, Skalpell his red as it was, Sirene blood red, Rune violet, Klaue green. And the eyes are as bright at play as at rest (the maintainer: "the difference in eye-color is too strong ... needs to be bright for everyone"): every eye is as bright as its colour can be on a screen, all the time, and only the hue says how warm its player is. A red or a violet still carries less light than a cyan or a green: that is the screen's.
- 2026-11-17: Klaue's green is lighter (the maintainer: "too green ... need to be brighter"): a pale, bright green.
- 2026-11-17: the eyes the other way round, and subtler (the maintainer: "idle color ... in action almost white"; "the eye colors need to all be subtler ... meaning brighter all of them"): at rest each pair has its own colour as a light tint, and the longer its player plays the whiter it gets, as what glows goes white when it is hot; it cools back to its colour. Wucht's, Skalpell's and Sirene's colours are lighter (the maintainer chose the lightest of three rows): a light orange, a light red, a light blood red.
- 2026-11-17: Klaue dances from one leg to the other (the maintainer: "needs dance a little more from one leg to the other"): `Bearing.step` on his sheet, two beats on each leg, the hips tilting with the weight and the free leg up on its toes. The others' feet stay planted (step 0).
- 2026-12-15: closed with the maintainer. The standalone band of `tmp/band/` became the live act in klangviz (KLANG-00447
  and its tickets). What was left: Wucht's arm snapping is KLANG-00524; the frontwoman in front of a close look
  (item 9) is KLANG-00523; the throwing and the audible mistake (6) went to KLANG-00478's ideas; the slow zoom out
  (7) and the bright stroboscope (8) were not taken further here (the dolly back and the no-stroboscope option
  stand), a ticket of their own when wanted.
- 2026-12-15: DONE. The standalone band became the live act; Wucht's arm is KLANG-00524
