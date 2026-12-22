# KLANG-00514: Live act: every band member a distinct pair of eyes

> **Status (2026-12-18): DONE.** All five members whose head `figure.py` makes have eyes in sockets of the head, each pair its own (`klangviz/figures/sockets.py`). Rune's stay `head.py`'s. Open points at the end.

## Why this exists

The maintainer, 2026-12-12: "We also need to work on getting everyone a distinct pair of eyes. Only Rune has her own
shape right now, as only her eyes sit deeper inside the head and the 'bones' of the head give the eyes their distinct
shape."

Today only Rune's head is built by `klangviz/figures/head.py`, whose eyes lie in sockets of the head's surface (a
floor, a rim, the brow and the cheek's plane made by where the rim runs out). The other five get the shared eyes of
`figure.add_eyes`: a squashed ball half sunk into a shallow dent, told apart only by `eye_size`, `eye_drop` and
`eye_shape` (Sirene wider, Beben lower).

## Decide before implementing

- Each member's character in the eyes, one at a time, tuned by eye with the head viewer and its dials as Rune's was
  (KLANG-00478).
- **Skalpell and Beben are brothers** (the maintainer, 2026-12-12): "Skalpells and Bebens eyes need to be similar.
  They are brothers, and Beben is the younger one, so Skalpell look needs to be a bit more 'grown up'." One family of
  sockets for both; Skalpell's older (for example a heavier brow, a lower lid, deeper set), Beben's younger (rounder,
  more open).
- Whether every member moves to a `head.py` head, or `add_eyes` learns sockets of `head.py`'s kind on the heads as
  they are (Wucht's hood, Klaue's, the long skull Sirene shares with Rune).
- What changes for the shadow eyes (`ShadowEyes` reads the eyes' mesh to throw them) and for eye contact.

## The work

Done 2026-12-18, at the maintainer's screen, in small steps on their word.

- **How:** `add_eyes` did not learn sockets and nobody moved to a `head.py` head. A new file, `sockets.py`, cuts a
  socket out of the head as `figure.py` made it: a character names its left eye in numbers (`EYES`, defaults in
  `sockets.SOCKET`: the almond, the socket's depth, floor and rim, a brow) as its `Figure.sockets`.
- **Two shells made one:** Skalpell and Sirene wore a skull egg that only stood in the skin. `one_skin()` unites the
  two before the eyes are set and binds the skull's points to the head's bone.
- **The skin made fine:** round each eye the head's faces (some centimetres) are halved to 4 mm and relaxed
  (`_refine()`), then the socket's rings are joined to the hole.
- **The shapes as accepted** ("OK we keep the eyes like this now", then "eyes done for now"): Skalpell a level almond
  under a light level brow; Beben the same family, rounder and more open, no brow; Wucht an arched upper lid over a
  nearly flat lower one, no brow; Sirene rounder almonds slanting up 5 degrees, shallow; Klaue ovals, the outer
  corners a little lower. The sockets of Skalpell, Beben and Klaue were made a third shallower after the first look
  in the show: their lower slope caught the stage's light under the eye.
- **Beben's head** is a tenth bigger, the same shape (`head_size` in his frame; the maintainer, 2026-12-18: "a
  slightly bigger head... same shape").

What went wrong on the way, to know next time:

- Dark lines in the faces were the join's triangles facing into the head: which way a face looks was asked of the
  eye's own direction, which runs along the skin on the side of a head. It is asked of the head's middle now.
- A union brings no bones for the second shape's points. In Blender nothing moves, so the heads looked whole; in the
  show the skulls stood still while the heads moved. Look at an exported figure in the show before calling it done.
- The scale of a head's points made it thicker, hardly higher, and moved where the chin is found. A bigger head moves
  its points out from its middle as well (`head_size`).

## Open points

- Skalpell's and Sirene's files change their bytes from one export to the next, though the shapes do not (the two
  whose skull is united with the skin; found by the second review round). Sirene: four texture coordinates on the
  seam, which the union sets a last digit apart from run to run; the show does not read them, and setting them to
  one value in `one_skin` would end it. Skalpell: the same, and his hair's normals, which varied before this work.
- `set_eyes` keeps a `sign` for the way the lids run; they always run one way, so it could go.
- Where the hole's edge steps back, a few small faces of the join lie folded over their neighbours (turned outward,
  so they do not show as dark lines). A fill between the two rings that cannot fold would end it.
- A bright edge under the eye is left on Skalpell from three quarters. The next step, if it bothers in motion: a
  duller finish inside the socket (the show's material), not a shallower socket.
- Sirene's red shadow eyes on the back wall were not looked at with the new eyes.
- Faint lines are left low on some cheeks (accepted, 80/20).

## Acceptance

- Each member's eyes are their own at the distances the live act shows them (the total, the close-ups).
- The brothers read as brothers.

## History

- 2026-12-12: created, with the maintainer's word on the brothers.
- 2026-12-18: done; eyes in sockets for the five, Beben's head a tenth bigger.
- 2026-12-18: DONE.
- 2026-12-22: the faults still seen round the eyes in the show were the bones, not the mesh: the cheeks were partly
  the neck's and lagged behind the sockets on a turned head. `sockets.hold_head` makes the head one piece; the folded
  join faces are solved by `sockets._fill` (2026-12-21).
