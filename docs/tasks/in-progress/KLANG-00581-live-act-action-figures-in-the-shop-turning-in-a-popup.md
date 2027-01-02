# KLANG-00581: live act: action figures in the shop, turning in a popup

> **Status (2027-01-01): IN PROGRESS.** the maintainer, 2027-01-01
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2027-01-01: "We need "action figures" of the musicians in the shop. And when you click on one you get a popup with
the rotation figure in it." Then: "And the figures need a small switch on the back to turn off and on the eyes."

## The work

- `klangviz/.../liveact/figurine/`: `ActionFigure` (the component), `Figurine` (the band loaded as for the show, without a song; the
  one shown is posed once, held still, and only the table turns), `EyeSwitch` (on the back, found by rays on the posed skin),
  `Turntable` (the pace, the drag, the camera's distance; pure).
- `Notstrom.belongingsOf` and `handsOf`: what in the scene is one member's.
- The shop (`MerchPage`): a grid of the six before the shirts, the popup over the page as the shirts' gallery, the arrows go to the
  next figure, a bar while it loads. The pictures in `shop-pictures/` are stills of the component itself.

A trap met: a ray meets a posed skin only after `updateMatrixWorld`; `updateWorldMatrix` leaves the skin's reverse matrix as it was.

## Acceptance

Each of the six opens, turns, can be dragged, and a tap on the switch puts the eyes out and on. The maintainer has seen it.

## History

- 2027-01-01: created; built, each switch tapped in stills of all six.
- 2027-01-02: the maintainer: "We need to display two of each at the same time, one from the front and one from the back, so that
  switching the eyes on and of is immediately visible to the user." One figure drawn twice a frame, the table turned between. Then they
  asked for the two to spin in opposite directions: so one shows its back whenever the other shows its face.
