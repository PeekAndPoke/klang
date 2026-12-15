# KLANG-00500: notstrom a real walking model: feet that stay on the floor, rolling over the ball, one walk API

> **Status (2026-12-15): IN PROGRESS.** The maintainer looked at `/dev/walk` (2026-12-15): "This needs more in depth
> sessions. Too many observations and unsorted thoughts for now." Next: a session with the maintainer, nothing built before.
> Built so far: step 1 (the walk model, `Walker`) and step 4 (the page `/dev/walk`), reviewed in five rounds; the web
> research (webq 20261129T105815-2be1b021507b) verified the timing, the cadence and the hips' high and low points.

## Why this exists

The maintainer (2026-11-29): "Now we would need a 'real' walking model. Can you do a similar research as for the
hands please. Maybe we can achieve that while walking the feet do not sink into the floor and the people also do not
appear flying / floating. Let us see how close we can get. I also think everyone needs shoes. So maybe the shoes can
help in 'cheating' a bit how the feet touch the ground." And: "the 'toe'-part of the shoes might need to bend slightly
so that it looks like 'rolling off the foot'... über den Ballen abrollen", "integrate the 'hip swing' we already have
directly into the model, so that walking is one unified API".

## What is there today

- Three copies of one step: `stepLegs` (`Entrance.kt`, the walk-in), the trumpet player's stroll
  (`TrumpetPlayer.update`), the string players' tumble (`Wander`, `StringPlayer.update`). Each: a phase per foot,
  stance the first 0.6 of it (the foot slides back in a straight line under the figure), swing the last 0.4 (ahead
  again, raised by a sine), the ankle sent there by `Rig.foot`.
- `Rig.reach` places the **ankle** only. The foot bone (`toe`, from the ankle to the ball) is never turned of its own:
  it keeps the shin's angle. A shin leaning forward pushes the toe into the floor, one leaning back lifts it: the sinking.
- The ankle's target is its standing height whatever the foot's pitch; the floor is never asked.
- The stance foot slides at a rate of its own (step length times phase), not at the ground the root has covered: on
  an eased or curved path the foot skates.
- The hips' height is not taken from the legs: where the target is out of reach, `reach` clamps at 0.999 of the leg
  and the foot hangs short of the floor: the floating.
- The hips' motion (`HipMotion`, `Gait`, `WalkKind`) is a separate animation beside the legs, on the same phase.
- Shoes: Sirene only (`figures/foot.py`, "flat_feet", the slipper). The others wear the skin's own tube foot; Rune's
  stands high-arched as on invisible heels.

## Research (2026-11-29, from memory unless marked "verified"; to verify)

Verified (the webq research, quotes on the pages named):
- Stance about 60 %, swing about 40 % of the cycle; the two double supports 20 to 24 % together (Rancho Los Amigos
  terms, Gage 1990 and Perry: ouhsc.edu/bserdac/dthompso/web/gait/terms.htm). Ours: 0.6.
- The heel rises at about 35 % of the cycle (terminal stance), toe off at about 60 %; the knee's most flexion in swing
  about 60 degrees (same page). Ours: `heelOff` 0.55 of the stance, 33 % of the cycle.
- Cadence about 100 to 115 steps a minute; the torso highest about mid stance, lowest at the other foot's initial
  contact, in double support (Wikipedia, "Bipedal gait cycle", citing Whittle, Perry, Winter). Ours: about 107 steps a
  minute at 1.3 m/s (`freeCadence`); the hips from the legs' reach do the rest.
- In pre-swing the ankle plantar-flexes fast, up to about 20 degrees: the third (toe) rocker (Newcastle lecture slides,
  "Normal gait, FRCS revision", 2013).
- Kovar, Schreiner and Gleicher 2002, "Footskate cleanup for motion capture editing": footplants held exactly, the
  root moved so the ankles can reach their targets, a leg stretched a little for what is left. Ours: the plants held by
  construction, the hips lowered for reach (no stretch).
- David Rosen, GDC 2014, "Animation Bootcamp: An Indie Approach to Procedural Animation": the page names the talk
  only, no foot IK detail.

From memory:

- **Timing** (Perry, Whittle): stance about 60 % of the cycle, swing 40 %, two double-support phases of about 10 %
  each. Events: heel strike 0 %, foot flat about 8 %, heel off about 30 to 40 %, opposite heel strike 50 %, toe off
  about 60 %, mid swing about 75 to 85 %. The stance share falls as the walk gets faster.
- **Cadence and step**: comfortable walking about 100 to 120 steps a minute, step length about 0.4 of stature
  (stride, two steps, about 0.8). Step length grows with speed about as its square root (Grieve; Froude-number
  scaling by leg length). Our trumpet player walks to the beat, so cadence is given and step length follows the speed.
- **The three rockers** (Perry): heel rocker (loading: the foot pivots down about the heel, the ankle plantar-flexes
  some 5 to 10 degrees), ankle rocker (mid stance: the foot flat, the shin passes over the ankle, dorsiflexion to about
  10 degrees), forefoot rocker (terminal stance: the heel rises, the foot pivots about the metatarsal heads, the toes
  bend up to some 30 to 50 degrees at the ball; toe off with the ankle at about 15 to 20 degrees plantar flexion).
  This is "über den Ballen abrollen".
- **Swing**: minimum toe clearance only about 1 to 2 cm, in mid swing; the heel rises up to some 25 to 30 cm behind
  just after toe off, the foot is near level coming in to heel strike, the toes up about 15 to 25 degrees at strike.
- **Hips and body**: the centre of mass rises and falls about 4 to 5 cm a stride, two dips per stride, **highest in mid
  stance** (on one straight leg), **lowest in double support** (the legs apart); lateral sway about 4 cm; pelvic
  rotation about 8 to 10 degrees, pelvic drop on the swing side about 5 degrees; knee about 15 to 20 degrees at loading,
  about 60 degrees in swing. Today's `HipMotion` has a dip on the beat; whether it falls where the legs are apart is to
  check.
- **Techniques from games** (to look up and credit as ideas: David Rosen, "An Indie Approach to Procedural Animation",
  GDC 2014; Kovar, Schreiner and Gleicher, "Footskate cleanup for motion capture editing", SCA 2002):
  1. *foot locking*: in stance a foot has a planted point in the **world**, never in the figure's space, and IK holds
     it there; only swing moves it;
  2. *steps from the way made*: the phase advances by the ground covered over the step length (we have this for the
     walk-in, `strideOf`), and the next landing point is predicted from the velocity, so the stride matches the speed;
  3. *pelvis from reach*: after the feet are planted, lower the hips until both ankles are in reach (a little short of
     straight), never let IK clamp;
  4. *roll about pivots*: the foot is a rigid sole with two pivots (heel, ball), the toes a third segment; the pivot
     in contact is pinned, the ankle follows from it.

## The plan

1. **A walk model alone** (`klangviz/src/commonMain`, plain data, JVM specs), `Walk` or `Gait` grown: it takes the
   figure's measure, its gait (`Gait.hips`, the kind of walk), the root's path (position and heading over time) and
   gives, per frame, a pose: the hips (height, sway, yaw, roll, as `HipMotion` today), each foot (planted point,
   heel and ball pitch, toe bend, in the world), the arms' swing. Foot locking and steps from the way made are its
   core; the hips' height comes from both legs' reach. One API for the walk-in, the strolls and the tumble.
2. **The foot's roll in the rig**: `Rig.foot` gets a pitch (the ankle's own turn), so the sole lies where the model
   says: heel pivot, flat, ball pivot. Already possible without new GLBs.
3. **Shoes for everyone, with a toe joint**: `figure.py` gets a bone from the ball to the toes' tip ("toes"), the
   shoe's front skinned to it so it bends at the ball; `foot.py`'s shoe for every figure, each with its own SHOE (the
   maintainer's choice per figure); the six GLBs exported again. The shoe's flat sole is the cheat: one known plane
   that touches the floor, never a skin's tube.
4. **A test page** in the notstrom app (`/dev/walk`, like `/dev/hands`): one figure walking a circle and a straight
   line at a few speeds, a slow-motion switch, the floor's line drawn, the planted points marked; a "show the old walk"
   switch beside.
5. **Into the band**, each its own step and the maintainer's look first: the walk-in, Sirene's strolls, the string
   players' tumble (a tiny walk: the same model at a short step).

## Decide before implementing

- ~~The shoes per figure~~ Decided (the maintainer, 2026-11-29): "Flat shoes for now except for Rune, she can have
  heels ... Caricature style again": flat shoes for everyone, Rune's invisible heels become real heels; the shoes
  drawn as caricatures (a few strong traits, enlarged), like the figures.
- ~~Sirene's steps~~ Decided (the maintainer, 2026-11-29): "Sirene should continue stepping to the beat": the cadence
  stays the beat's (a stride a bar), the step as long as her speed asks.
- Credits (CREDITS.MD and the Credits page) for what lands: Perry's rockers, the gait numbers' sources, Rosen, Kovar
  et al.

## The work

- **The model** (`klangviz/src/commonMain/.../figure/Walker.kt`, `WalkerSpec`): `Walker(body, style).at(course, t)`
  gives a `WalkPose` (the hips as a `HipMotion` with its `lower` from the legs' reach, both feet, the arms' swing).
  A `WalkCourse` says where the root is and the steps' phase at any time; each step's place on the floor is where the
  figure will be as it passes over that foot, so the stride is the way made and nothing slides. On the floor a foot
  rolls about its heel, lies flat, rolls about its tip (a rigid shoe: the ball becomes the tip's place until the toe
  joint comes); in the air it goes from where it left to where it lands, lifted by `lift`, its pitch level early so
  the toes never dip. Every look is a `WalkStyle` field. Steps shorter than `fullStride` roll and lift less: a figure
  that stands takes no steps.
- **The rig** (`jsMain/.../figure/Walking.kt`): `walkBodyOf(rig)` measures heel, tip and sole from the skin points that
  go with the foot's bone (the bone has no tip in the GLBs); `Rig.walk(pose, spot)` places the root, the hips
  (`walkHips`), the legs and turns each foot bone to its yaw and pitch: step 2 of the plan, without new GLBs.
- **The page** `/dev/walk` (`WalkPage`, `WalkBench`, `WalkTrack`, `WalkTrackSpec`): one member round a circle or a
  running track, speed, free steps or to a beat, slow motion, marks on the held point (orange heel, green flat, blue
  ball), every style field on a slider. Stills: `tmp/walk-2026-11-29/`.
- A course is asked about times ahead (a step's place is where the figure will be), so a course that changes takes
  the change from `Walker.safeFrom` on (about 1.5 strides later): nothing shown moves, a foot down least of all. The
  page's speed and cadence changes go that way, and a fresh course steps in place from its start (a stop too), so the
  first change moves nothing either. The hips' reach is measured from where the hips' own sway, turn and tilt put the
  hip joints (`Walker.hipOf`, about the hips' bone, as `walkHips` turns it).
- **Knees and elbows never straight** (the maintainer, 2026-11-29: "when Sirene puts the foot down the knee snaps
  somehow and the leg get fully extended and then snaps back ... no human fully extends the knee to the max"; "imaging a
  cat sneaking up to prey ... a 'sneak' intensity and the default would vary per person"; "The arms have a little bit
  of the same issue"). `WalkStyle.sneak`, 0 a stork (straight legs) to 1 a cat (knees bent 60 degrees), a person 0.2
  (12 degrees): the hips come down so far that no leg reaches its foot straighter (`WalkBody.reachBent`, the knee
  measured in the rig). `WalkStyle.elbows`, 0 straight to 1 a runner's (90 degrees), a person 0.2: the wrist swings on
  an arc the bent arm reaches, the elbow bending a little more forward (`WalkArm.wristAt`). Each member has their own
  in their `Gait` (sneak: Skalpell 0.15 to Wucht 0.35; elbows 0.15 to 0.35); the page starts each member at theirs and
  has both on sliders. Specs: `WalkerSpec` (no leg reaches straighter than its sneak allows, stork, person and cat),
  `WalkArmSpec`.
- **No snaps** (the maintainer, 2026-11-29: the leg behind "snaps" shortly before it lifts, the foot ahead "falls"
  the last centimetres, "like someone with a knee injury who walks with a limp"; "measure how fast each joint moves
  through space"). Measured, every joint's velocity frame to frame: the hips (and all above them) jumped up to 0.47 m/s
  in a frame (1/240 s) where the leg that holds them down changed, the knees 1.46; the feet as they left and touched
  (the lift a sine: full speed down at the touch). Now: the hips' lowering (`Walker.lowerAt`) a cubic B-spline on a
  fixed grid (`HOLD_STEP` 0.065 s) through the most the legs need about each step, never higher than they allow (plus
  `MARGIN`, 0.5 mm, for between the moments asked); the lift a sine squared; the push-off and every ease a
  smootherstep; the elbows' bend even from back to front. The rounding where one leg takes over (`ROUND`) is
  constant: one that came and went with the legs' need was itself the worst jolt. `WalkSmoothSpec`: no joint's speed
  jumps (each stretch seen at 240 and 1920 frames a second: a jump grows with the frame rate, a smooth move does not;
  before, 13 to 15 times), and the hips turn at most 12 m/s² at a plain walk, 20 at a fast one (before 40 and 100),
  still going up and down 1.5 cm or more. The trade: the smoother the hips, the less they bob (0.065 s: about 2.5 cm
  at a plain walk; 0.11 s left them flat), and they sit a little lower about each change.
- Known limits: `lowerAt` needs what the legs need at some 70 moments about each frame; the walker remembers them
  on their grid (about 10 new ones every grid step, 0.065 s), forgetting all for another course or an earlier time
  (to measure before six walk in the band, step 5); the shoe's front does not bend yet (step 3); a change of the style's sliders is a new walk (the feet
  may jump once); the page's cadence is the plain figure's for everyone (`freeCadence(s = 1.0)`); the rig's IK clamps
  at 0.999 of the leg, a fraction of a millimetre short of the rest reach.

## Acceptance

- No foot slides on the floor in stance (a spec: a planted point moves less than a millimetre while planted).
- No sole goes below the floor and none hangs above it in stance (a spec over a cycle, at several speeds).
- The maintainer's look in the show.

## History

- 2026-11-29: created; the diagnosis of today's walk and the plan.
- 2026-11-29: the model and the page `/dev/walk` (the maintainer: "Start in dev/walk already"); five review rounds:
  the hips' reach with their own turn and tilt, a stop that kept a foot in the air, a speed change that moved a foot
  down, toes turned in, the slide specs made real (the touching point of the drawn foot), changes from `safeFrom`.
- 2026-11-29: IN PROGRESS.
- 2026-11-29: knees and elbows never straight: the sneak (stork to cat) and the elbows, each member their own.
- 2026-11-29: no snaps: the hips smoothed over time, the feet lift and touch without a jolt; `WalkSmoothSpec`.
- 2026-11-30: `/dev/walk` walks a straight line by default, the camera going with it (or easing after, or standing
  still), so only the walk's cycle moves (the maintainer: "the additional movement makes it hard to judge").
- 2026-12-15: the maintainer looked: "This needs more in depth sessions. Too many observations and unsorted thoughts for now."
