# KLANG-00548: Live act: checks for what only the eye sees today, a small test rig

> **Status (2026-12-16): DONE.** the test rig and the rig's conventions spec; blind review clean
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## How to read this ticket

One of the five cleanups that come before the live act's architecture round (KLANG-00534). They need no architecture
decision and decide none: each only puts what is there in order, so the big changes touch less.

**The proposals below are proposals.** They come from a first look at the code (2026-12-16), not from doing the work.
The agent who does it is free to overrule any of them where the code says otherwise, with a line in this ticket's
History saying what was done instead and why. What is not open: the aim, what is out of scope, and the acceptance.

The rules all five share:

- **Nothing seen on stage changes.** No value, no timing, no look. A change that would alter the show is a find for
  the maintainer, not part of the cleanup.
- Proof: the specs stay green with their expectations unchanged, and stills of the show frozen (`?t=`, a fixed
  `?seed=`) before and after are the same to the eye, two per land (front and stadium; `klangviz/ref/shots.md`),
  under the GPU lock.
- One reviewed commit per step (`/review-loop`); the checkout is shared, so commit by paths and leave alone any file
  that holds someone else's uncommitted change.
- Order: KLANG-00548 (the test rig), KLANG-00544 (traits and arrangement), KLANG-00549 (moves and cycles),
  KLANG-00547 (switches), KLANG-00550 (the vista shader). Each stands alone; the rig first, as the net under the rest.

## Why this exists

Many poses and looks depend on sign conventions and details of the rig that no spec can see today. On 2026-12-16 the
hollow back (`walkHips` in `band/figure/Entrance.kt`) bent the wrong way twice: the comment had the rule of the turn
round x backwards, every spec stayed green, and only an exaggerated burst and a reviewer who read `Rig.turn` found
it. A mutant that flips all three signs there still survives. The cleanups that follow move code about; they need a
net that catches this class of mistake without a browser session and a pair of eyes.

Also the first topic of the architecture round's bucket E (topic 15): this ticket is the whole of it.

## What is there today

- `Rig(root: Object3D)` (`band/figure/Rig.kt`) builds itself from any tree of three.js bones, each named after the
  joint it ends at. At rest it reads `hips`, `head`, `elbowL`/`elbowR`, `wristL`, `handL`, `kneeL`, `toeL`/`toeR`;
  the eyes' material is optional. So a rig does not need a figure's file.
- Every figure shares one skeleton (`klangviz/figures/figure.py`, KLANG-00446); the members' bodies are `.glb` files
  that no spec loads (`MembersSpec` only names them).
- Specs that touch three.js need it loaded: a private `withThree` (a `ThreeCatcher` component in a TestBed, then
  `Three.addon = three`) is copied into six specs: `LacquerSpec`, `StageSpec`, `ThreeHelpersSpec`,
  `InstrumentDrawsSpec`, `StrollerSpec`, `CrowdGazeLookSpec`.
- The conventions live in KDoc and in heads: the figure's x is to its left, y up, z ahead; a positive turn round x
  bends a bone forward (`SIT_BEND`, `SETTLE_SINK`), a negative one back ("chest out" in `TrumpetPlayer`).

## The aim

A small rig that a jsTest builds by hand, with the members' axes and bone names, and a first set of checks on it
that fail when a sign, an axis or a reach is wrong.

## Proposal (free to overrule)

1. **One test helper for three.js.** A jsTest file (for example `_three_test_helpers.kt` beside `ThreeHelpersSpec`)
   with the one `withThree`; the six specs use it. Pure move.
2. **A test rig.** `testRig()`: a bone chain built in code (hips, belly, chest, neck, head; shoulder, elbow, wrist,
   hand each side; hip, knee, ankle, toe each side; whatever the poses name: grep `rig.turn("` and `rig.bone("`),
   with rest lengths near a member's, handed to `Rig(root)`. No mesh, no skin, no eyes.
3. **Parity with the real figures.** The test rig is only worth something if it matches them. Either a spec that
   loads one `.glb` (if Karma can serve the resource) and compares bone names, parents and rest directions, or the
   figure script writes the skeleton's table once (names, parents, rest directions) as a small resource that both
   the test rig and a spec read. Pick whichever is plainer; if neither is cheap, say so and stop at a documented
   hand comparison ("complexity is the enemy").
4. **The first checks** (a `RigConventionsSpec`, a check for the future):
   - a positive turn round x on `hips`, `belly`, `chest` and `head` brings the bone's end forward (+z), a negative
     one back; round y and z likewise, each said in words in the spec's name;
   - `walkHips` with `tip > 0`: a point at the front of the pelvis drops, the hips go back by `seat`, and the head
     stays over the feet within a small tolerance (the maintainer, 2026-12-16: "the upper body needs to be straight
     over where the feet are");
   - `faceTo` never turns the head past `Rig.MOST_YAW`;
   - `reach` puts a hand on a target within the arm's length, and stops at full stretch beyond it.
5. **Mutation check** (`/review-loop`, light tier): flipping the three `X_AXIS` signs in `walkHips` must be killed;
   so must a flipped sign in one arm reach.

## Not in scope

- Checking whole poses of players or songs, visual regression of pictures, any change to `Rig` or to a pose.
- The head's speed back from a look as a general check: that waits for the round (KLANG-00533).

## Acceptance

- The six specs use one `withThree`; no private copy is left.
- A spec builds the test rig without a figure's file, and the parity with the real figures is checked or documented.
- The checks of step 4 exist and are green; the mutants of step 5 are killed.
- `klangviz/MEMORY.md` says under "Lessons and traps" where the rig's conventions are checked.

## History

- 2026-12-16: created as a topic of the architecture round; the same day written out as a cleanup to do before it.
- 2026-12-16: IN PROGRESS.
- 2026-12-16: built. One `withThree` (jsTest `_three_test_helpers.kt`; the specs still set `Three.addon`
  themselves, a pure move); `testRig()` (jsTest `band/figure/_test_rig.kt`), the base figure of figure.py built in
  code, its root placed off the origin and turned; `RigConventionsSpec` with the checks of step 4; the mutants of
  step 5 and four more (the elbow's side and the pole's projection in `Rig.reach`, `Rig.turn` in world axes, a wider
  `MOST_YAW`) killed. Step 3 overruled: no `.glb` loaded in Karma and no table written by figure.py (the one needs
  Karma to serve a resource, the other a Blender rebuild of every figure); the parity was compared by hand instead,
  each member's `.glb` read as JSON against the test rig's table: the same bones and parents in all six (Rune has
  eight bones of hair besides), every rest direction within 15 degrees, the toes within 30. Written in `testRig`'s
  KDoc. The turns round y and z are checked on the chest (the shoulders) and the hips (the hip joints), not on every
  bone.
- 2026-12-16: DONE. the test rig and the rig's conventions spec; blind review clean
