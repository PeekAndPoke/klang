# KLANG-00514: Live act: every band member a distinct pair of eyes

> **Status (2026-12-12): IDEA.** Eyes of their own for every band member, set into sockets of the head (`head.py`)
> as Rune's are. One member at a time.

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

## Acceptance

- Each member's eyes are their own at the distances the live act shows them (the total, the close-ups).
- The brothers read as brothers.

## History

- 2026-12-12: created, with the maintainer's word on the brothers.
