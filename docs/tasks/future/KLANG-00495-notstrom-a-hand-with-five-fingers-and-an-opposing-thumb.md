# KLANG-00495: notstrom a hand with five fingers and an opposing thumb

> **Status (2026-11-28): IDEA. Research done; step 1 (the bones, `klangviz/.../liveact/band/hand/`) and step 2 (the
> test page, `/dev/hands` in the notstrom app, `/dev/hands/fist` for a preset) built and reviewed. A first try of step
> 3.3 alone, the left hand on a guitar neck (`FrettingHand`, the page `/dev/guitar-hand` playing Der Schmetterling's
> melody guitar without sound), built and reviewed. Step 3.3 in the band: the string players' hands with fingers in
> the show (`StringHands`), the mittens hidden. Then the hands everywhere (`FigureHands`): every figure's, the drummer's
> round the sticks, the marimba player's round two mallets each, the trumpet player's on the valves. Next: the
> maintainer's look; the wrist rolling toward the outer strings (the fingers fall a few millimetres short there).**

## Why this exists

The maintainer (2026-11-27): "I would like to try and work on a real hand-model with 5 fingers / opposing thumb. I
would try this independently of the bodies first. So please do a research first if there is anything we can build
upon or how others do this. Then start working on the 'bones' alone probably... Once we have this model, present it in
a separate 'page' in the notstrom app. Then we need to think how to incorporate this into the planning code for the
guitars and trumpet. The marimba and drums only need a 'fist' to hold sticks and mallets."

## What is there today

- Every figure has one hand bone per side (`handL`/`handR`, wrist to the hand's tip, about 15 cm on the 1.78 m base):
  a flat mitten, no fingers (`klangviz/figures/figure.py`, the six GLBs). A closed hand with fingers, thumb and
  plectrum sculpted into the mesh was tried and "looked crippled" (the maintainer, 2026-11-16, commit 6d4c101b7).
- `Rig.reach` is an analytic two-bone IK; every instrument places the wrist with it and aims the hand bone
  (`rig.point("hand$side", dir)`): strings at the grip on the neck, the trumpet at the valves and the casing, sticks and
  mallets by `holdStick` (the grip 0.72 of the stick from its tip).
- `Fingering.kt` already plans grips (`Grip(position, stops)`, one finger per fret over `SPAN` 3); which finger plays
  a stop is `fret - position`, never used yet. `Trumpet.FINGERS` gives a press per valve.

## Research (2026-11-27; sources to credit when used)

Marks: verified from a source, or from memory (to check before relying on it).

- **Joint set: WebXR Hand Input, 25 joints** (wrist; thumb metacarpal, proximal, distal, tip; each finger metacarpal,
  proximal, intermediate, distal, tip). The only common set with a metacarpal per finger (the palm's arch and splay)
  and with the thumb's bones named rightly; a superset of MediaPipe's 21 landmarks. Verified in three.js 0.186's
  `XRHandPrimitiveModel.js` (MIT).
- **Proportions** as a share of hand length (wrist crease to the middle fingertip), Buchholz, Armstrong and Goldstein
  1992, Ergonomics 35(3) (from memory, to verify against the paper):

  | | metacarpal | proximal | middle | distal |
  |---|---|---|---|---|
  | thumb | 0.251 | 0.196 | | 0.158 |
  | index | 0.374 | 0.265 | 0.143 | 0.097 |
  | middle | 0.373 | 0.277 | 0.170 | 0.108 |
  | ring | 0.336 | 0.259 | 0.165 | 0.107 |
  | little | 0.295 | 0.206 | 0.117 | 0.093 |

  A hand is about 10.8 % of stature (about 19 cm at 1.78 m; from memory). Surface measures of 63 men
  (hrcak.srce.hr/file/43148, open): palm 105 mm; fingers from the MCP crease: middle 79, index 71, ring 73, little 60,
  thumb 63 mm.
- **Ranges** (degrees; verified): index MCP 80, PIP 104, DIP 68 (review, Saf Health Work 2014, PMC4372184); thumb CMC
  palmar abduction 61, radial abduction 63, MCP flexion 60, IP flexion 88 (Barakat et al., PMC3653006); MCP
  side-to-side about 22 to 32 for the index, wider for the little finger (PMC6436119). The 2nd and 3rd CMC flex about
  11 and 7; the 4th and 5th more (about 10 to 15 and 20 to 30: from memory), which cups the palm in a fist.
- **Joints**: MCP two degrees of freedom; PIP and DIP hinges; the thumb's CMC a saddle (two) with a coupled axial
  rotation of its metacarpal in opposition (about 60 in Santello et al.); thumb MCP and IP hinges; the 4th and 5th
  metacarpals one small flexion each.
- **Coupling**: DIP about 2/3 of PIP (Lin, Wu and Huang 2000, as cited by Neff and Seidel, AMDO 2006); less for a
  pressing fingertip (fretting, valves).
- **Few parameters**: Santello, Flanders and Soechting 1998, "Postural hand synergies for tool use", J Neurosci
  (PMC6793309): two principal components explain about 84 % of grasp postures; the first a gradual closing, the
  second a "hook" (MCP extended, PIP flexed). Our parameters: per finger curl, hook and spread; the thumb's
  opposition and flex; the hand's cup and grip.
- **Reuse**: three.js `CCDIKSolver` and the XR hand models (MIT) as reference; the WebXR generic-hand GLBs (W3C
  licence or MIT, confirm the package's own file before bundling); MakeHuman and MPFB reference only; MANO excluded
  (research only). A small analytic finger solver of our own (DIP coupled to PIP: a two-unknown planar problem) fits
  `commonMain` with specs.
- **On instruments**: guitar fretting, ElKoura and Singh 2003, "Handrix" (dgp.toronto.edu); fingering as a least-cost
  path, Sayegh 1989 (Computer Music Journal 13(3)), the same family as our `Tuning.grips` (whether it is to be credited
  is the maintainer's call); Radisavljevic and Driessen 2004 (ICMC). Trumpet: index, middle and ring on valves 1 to 3,
  thumb under the lead pipe between the 1st and 2nd casings, little finger above the ring (JMU Brass Pedagogy). Sticks,
  matched grip: the fulcrum between the thumb's pad and the index's second joint, the other three wrapped, the butt
  across the palm (Yamaha). Marimba, Stevens grip: the outer mallet between middle and ring finger, ring and little
  wrapped; the inner mallet's end in the palm, pinched by thumb and index.

## The plan

1. **The bones alone** (`klangviz/src/commonMain`, plain data, JVM and JS specs): the 25 joints per side, rest offsets
   from the proportions; a pose of angles per joint within named limits; a shape of few parameters mapped onto it;
   presets (open, relaxed, fist, stick, Stevens mallets, pick, valves); forward kinematics; a fingertip reach per
   finger; mirroring left and right.
2. **A test page in the notstrom app**, its own phase beside "Meet the band": both hands drawn as capsules per bone
   (instanced, few draws), an orbit camera, sliders for the shape, buttons for the presets.
3. **Into the band**, each its own step and the maintainer's look first:
   1. fists for drums and marimba (the hand attached at the wrist; the mitten in `figure.py` shortened to a palm stub
      and the six GLBs exported again);
   2. the trumpet: three fingertips on the valve caps, the thumb under the lead pipe, the left hand round the casing;
   3. guitar and bass: a finger per stop from `Grip`, barres, the thumb behind the neck, the strumming hand's pick;
      then the motion (a finger lifts just before its next note).

## Decide before implementing

- Whether the hands stay capsules on the figures or get a skinned mesh later.
- The rest look of the thumb (its pronation out of the palm) and the hand's length, tuned by eye on the test page.
- Credits (CREDITS.MD and the Credits page) for what lands: the WebXR joint set, the proportions, the ranges, the
  synergies, the DIP coupling, and the instrument sources above.

## History

- 2026-11-28: the left hand on a guitar neck, alone (the maintainer: "simulate the left hand of a guitar player by
  writing the planning code for the hand only and melody guitar voice of Schmetterling. Simple page, only the guitar and
  the hand."). `FrettingHand` (klangviz, strings): one finger per fret of the grip `Tuning.grips` planned, the wrist
  sliding between positions, each finger pressing while its note is held and lifting, hovering and coming down between
  without a jump; the page `/dev/guitar-hand` reads the song without sound (one cycle at a time, as the app reads it) and
  plays the part. Known limit: the wrist keeps its place across the neck, so the little finger stays some 6 to 8 mm short
  of the low E and the middle and ring fingers some 4 to 7 mm short of the high e.
- 2026-11-28: the hands on the string players (the maintainer: "put the hands on the string players? Keep the finger as
  they now are. The mechanical looks is nice, like robot hands."). `StringHands` draws both hands of each string player
  with `HandBodies` at the figure's wrists, after the breath; the mitten's bone is made tiny, so its skin shrinks into the
  wrist (no new GLBs). The fretting hand is `FrettingHand` on the instrument's own neck (the figure's measure taken as
  metres), the arm reaching for its wrist, the elbow half way to where the forearm runs on into the hand. The
  strumming hand holds the pick preset, hangs across the strings, palm to the face, the thumb's tip at the strings. An
  idle skill or another pose (a walk-in with empty hands) lets a hand go relaxed along the figure's own hand bone
  (`heldShare`), eased over a quarter second; the hands are the figure's (the band keeps them from song to song), and
  take a new instrument as it floats in. A figure going from one strung instrument straight to another (none in
  today's scores) would see a one-frame turn of the fingers toward the new grip; to do when a score asks for it. A left-handed
  player's hands are mirrored with the instrument. Limits: the hands throw no shadow; a bass's low positions ask more
  spread than one finger per fret allows, so the fingers fall short there; a figure that goes from strings to the
  trumpet or the marimba gets its mittens back at the change of song (until every figure has hands).
- 2026-11-28: the hands everywhere (the maintainer: "Ok then let's add the hands everywhere"). `StringHands` became
  `FigureHands`, one for every figure, kept for the whole show: the mittens never come back. A hand is held to the
  figure's hand bone in the pose its player has it hold (relaxed where none), eased like the string players' wishes; a
  player that holds something turns that bone so the hand is turned as the thing asks. A stick lies in a curled hand
  along `heldLine` (through the middle of the index's curl, from the little finger's: across the palm on the slant, the
  matched grip), and `gripBasis` turns the hand so that line goes the stick's way, the palm as near a wish as it can;
  `gripStick` then has the arm reach for the wrist where that hand would be, so the stick and its tip stay where the
  stroke has them. The drummer: the Stick preset, also on his walk-in and in his idle skills. The marimba player: the
  Stevens preset, both mallets coming out of the hand ahead from one place under the middle knuckle, the palm down
  their plane. The trumpet player: the right hand's index, middle and ring fingertips each reaching for its valve cap
  (`FingerReach`), pressing as the valves go down, the hand coming onto them from the right and a little below; the
  left hand round the casings; between phrases the right hand round the casings, the trumpet hanging from it, the
  left one open while she raises that arm. The hands' poses and places are first guesses from the screenshots, to
  tune by eye. Limits: the hands throw no shadow; the drummer's and the marimba player's wrists bend further off the
  forearm than a real one (the stick runs across the palm on the slant, the forearm stays in line with it).
