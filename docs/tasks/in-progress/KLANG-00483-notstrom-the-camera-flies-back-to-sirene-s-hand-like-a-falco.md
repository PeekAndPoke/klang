# KLANG-00483: notstrom the camera flies back to Sirene's hand like a falcon

> **Status (2026-12-15): IN PROGRESS.** The flight works (the maintainer); the trumpet case is planned: the camera
> borrows her hand while her part pauses, and lets go when she has to play. Not built yet.

## Why this exists

The maintainer (2026-11-24): "We have the camera move back to FOH when Sirene approaches the camera. Then she could
walk around back to the front position or any position. Extend her left arm and the camera will fly in until it sits
on her hand like a falcon returning to his master."

Today the first half exists: when Sirene comes walking straight at the camera while it is on the total, the camera
takes off backward over the audience, stays at the mixing desk a while and flies back in to the total by itself
(`Choreography.retreat`, `Approaching`, KLANG-00478). The idea is the second half: she calls it back.

## The idea, as said

1. The camera is out at the mixing desk after her approach, as now.
2. She walks back to the front, or to any place on the stage.
3. She extends her left arm.
4. The camera flies in and lands on her hand, like a falcon on its master's glove.

## Decide before implementing

Nothing is designed yet. Questions that come up at first sight, for the maintainer:

- What the picture is once the camera sits on her hand: a close look at her from her own hand, or a look out from
  the hand over the stage or the crowd.
- How it leaves the hand again, and when: she lets it fly, or the next round takes it.
- Whether it happens every time the camera went out before her, or now and then.
- Der Schmetterling only (she strolls there with the trumpet in her right hand), or also where she has a guitar.
- The arm is a move of hers: by the direction of KLANG-00480 it would be a skill on her sheet, and the camera's
  part a move of the choreography that waits for it.

## The work

A first version, 2026-11-29 (the maintainer: "when the camera flies back to the FOH it should only shortly stay and
Sirene calls the falcon back to her hand"). The questions above were not asked again; each got the answer that
seemed nearest, to be changed by eye:

- **When:** every time the camera takes off before her (`Choreography.retreat`), where she has her left hand free:
  in a song where she plays the trumpet. With a guitar the flight is as before.
- **The timeline** (`Falcon`, in bars from the take-off; 28 in all, as long as the flight was before): out to the
  desk in 10, two bars there (it was eight), in to her hand in 8, on her hand for 4, off to the total in 4. She
  begins to hold her arm out half a bar after the camera has arrived at the desk and has it out as it leaves there;
  the arm comes down over a bar and a half as the camera leaves her hand.
- **Her arm** (`TrumpetPlayer.update`'s `calls`): the left arm out to her side and a little ahead at the height of
  her shoulder, the elbow down, the hand partly open. Not a skill on her sheet yet (KLANG-00480): the camera asks
  for it through the band (`Notstrom.falcon`). She goes on strolling as her stroll has her; she does not stop for
  it and does not turn her head to it.
- **The picture on her hand:** the camera sits a little above her hand and a little further out, and looks along
  her arm at her face (lens 42 degrees). It follows the hand softly, since the hand goes with her steps.
- **How it leaves:** it flies from her hand to the total by itself, and waits there for the round as before.

Open: whether she should stand still and look at it while it comes, the picture on the hand, and the hand itself
(a glove's pose, the fingers).

## The trumpet case (the maintainer, 2026-12-15)

The maintainer: the flight works well (the camera flies back, she lifts her left hand, it flies to the hand). It goes
wrong in one case: she begins to play the trumpet while it comes or sits, and it lands on the hand anyway and glitches
into the trumpet. The flight is 28 fixed bars from the take-off and nobody asks whether her part comes in meanwhile.
The maintainer: "i would like to avoid to tight of coupling between the instrument (trumpet) and 'what the falcon
does'".

The plan, agreed (not built yet):

- **The camera borrows her hand, the band lends it.** The camera asks one plain question: is the falconer's left hand
  free from now until then. The band answers from her part's pauses (`PartPause`, as the idle gestures do) and a
  margin her player gives (how long before a phrase its playing needs the hands, as `MarimbaPlayer.idleMargin`
  does). The camera never names the trumpet; another instrument or another falconer needs no change. It is a first
  use of KLANG-00479's step 3 (each player says which channels its playing holds).
- **Not yet flown in:** the falcon hovers at the desk until her hand is free for the landing and a short sit; if that
  does not come within a few bars, it flies home to the total, as the flight did before the falcon.
- **On her hand, and a phrase comes:** she lets it go early; her arm comes down and the camera is off before her
  playing needs the hand (a falconer releasing the bird).
- **Asked every frame, not once at the take-off:** the flight is some 45 seconds, a song played live is known 14
  seconds ahead; that is enough to lower the arm in time.
- The work: a pure function in commonMain with specs (the falcon's state from the bars since the take-off and the
  hand's "free until"), the question on the band, the margin on the trumpet player, stills of the case, a review.

## Acceptance

The falcon never lands on a hand that is busy or about to be: it waits or flies home before, and is let go in time
while it sits. The camera's code names no instrument.

## History

- 2026-11-29: a first version built: `Falcon`, the choreography's flight to her hand, her arm.
- 2026-11-24: created from the maintainer's words.
- 2026-11-29: IN PROGRESS.
- 2026-12-15: the maintainer looked: the flight works; it glitches into the trumpet when she plays meanwhile. The
  plan for that agreed ("The trumpet case"), to be built after the walk through the tickets.
