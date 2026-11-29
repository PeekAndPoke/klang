# KLANG-00483: notstrom the camera flies back to Sirene's hand like a falcon

> **Status (2026-11-29): IN PROGRESS.** A first version is built at the maintainer's word; it compiles and its timeline is tested, nobody has looked at it yet.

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

## Acceptance

Not planned yet.

## History

- 2026-11-29: a first version built: `Falcon`, the choreography's flight to her hand, her arm.
- 2026-11-24: created from the maintainer's words.
- 2026-11-29: IN PROGRESS.
