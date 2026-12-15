# KLANG-00518: notstrom: real fretboards on the guitars, and Sirene's and Rune's guitars each their own

> **Status (2026-12-15): IN PROGRESS.** Built; the maintainer to look live. Reviewed (round 1 clean, its points applied), the specs mutation-checked.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-12-15): "Also the guitars that Sirene and Rune play need real fretboards. They should also be
slightly different. So the body shape can stay the same but the details might differ."

## What was there

Sirene and Rune both played E-Guitar B (`Guitar.B`), in Kokon side by side. Its neck was plain wood: no frets, no
marks, no nut. E-Guitar A and C and Bass A (`Ornaments.markers`) had gold dots and fine frets drawn on the neck by a
shader (`markNeck`), but on a board of the neck's own wood, the frets thin enough to vanish at the hand shots'
distance, and the neck ended in the body's pocket, so only some 18 of the 22 frets the shader drew were on it.

## Decided (2026-12-15)

Taken by the worker; the maintainer may revise them.

- **Every instrument has a real fretboard** (the basses too: it is the shared code), not only B: a board darker than
  the neck, frets that read, inlays, a nut.
- **21 frets**, not 22: with 22 the board would run over the guitars' neck pickup. The pickup moves 3 mm toward the
  bridge (0.075 to 0.072) so the board's end clears it.
- **Sirene's guitar stays E-Guitar B; Rune's is the new E-Guitar D**, the same body (`DOUBLE_CUTAWAY`) and head
  (`ROUND_HEAD`), the details their own (below).

## The work

- **The fretboard** (`Fretboard`, `BoardWood`, `Inlay`, `InlayMark` in `StringDesign.kt`; each `StringDesign` has one,
  ebony with gold dots unless given): the board's face of its wood, darker than the neck's back and sides (the neck's
  wood lightened to a dark brown, `BoardWood.NECK`); 21 frets of nickel, placed by equal temperament (fret n at
  `scale * (1 - 2^(-n/12))` from the nut, by the fretting hand's own rule, `Neck.fretAt`), some 2.2 mm wide and lighter
  than before so they read at the hand shots; gold inlays in the cells of frets 3, 5, 7, 9, 12, 15, 17, 19 and 21;
  the board runs on 4 mm past its last fret, over the body (the neck box is lengthened to it). The nut is a small block
  between the board and the head, merged with the hardware (gold on a gold-hardware instrument, dark steel otherwise).
- **The cost**: all drawn by the neck's shader (`markNeck`, now one program per design), the nut merged into the
  hardware: no draw added. The neck's material is each instrument's own and is freed with it (`StringMaterials.neck`;
  the shared `neckWood` and `markedNeck` are gone, and `Notstrom.disposeOwn` no longer lists them).
- **The inlays**: `Inlay.Dots` (a dot, two at the twelfth: A, C, the basses), `Inlay.Blocks` (a block across most of
  the board, shorter as the cells get shorter), `Inlay.Morse(word)` (the marked cells spell the word in Morse code,
  a sign to a cell; a dash lies across the board, three dots long). Drawn as rounded boxes by one GLSL helper
  (`klInlay`) that fades where a mark gets thinner than a pixel, as the band's lines do.
- **E-Guitar B, Sirene's**, the warm one: a rosewood board with gold blocks (the boldest inlays of the band, for the
  frontwoman) and gold hardware (the brass of her trumpet); the body plain black.
- **E-Guitar D, Rune's**, the quiet one: an ebony board whose gold dots and dashes spell R U N E in Morse code (the
  riddle of the band, who sends Morse on the marimba), the twelfth's dot a pair as on any board; dark steel hardware;
  one knob, as a Morse key has one lever. Kokon casts her with it.
- **The fretting hand**: it plays by the same rule (`Neck.fretAt`) and presses at `Neck.stopAt`, 72% of the way from
  the fret before to its own, so every finger lands between two frets, close behind the wire. No change was needed.

Specs (checks for the future): `StringDesignSpec` (every board's frets are `Neck.fretAt`'s and each stop lies between
two; every board runs past its last fret and ends before the neck pickup; every inlay lies within its cell and on the
board; dots and blocks are where they belong; Rune's board spells RUNE, a word of the wrong length or an unknown
letter is refused; Sirene's and Rune's guitars share body, head, scale and pickups and differ in wood, inlay,
hardware and knobs; every board wood is darker than the neck; E-Guitar D's knob, pickups and bridge on its body and
its tuners on its head, by the existing checks), `ScoresSpec` (in every score each strung player has a model of their
own).

## Acceptance

- In stills of Kokon, the hand shots and portraits of Sirene and Rune show a fretboard that reads as real: a dark
  board, frets, gold inlays, a nut; Sirene's blocks on rosewood with gold hardware, Rune's dots and dashes on ebony
  with dark steel; the fingers between the frets.
- Skalpell's and Klaue's guitars and Beben's bass keep their look but for the darker board, the clearer frets and the
  longer neck.
- No more draws per frame than before.

## History

- 2026-12-15: created.
- 2026-12-15: built (the fretboard for every instrument, E-Guitar D for Rune in Kokon); to be built, tested and shot
  by the coordinator.
- 2026-12-15: review round 1 CLEAN (reviewer-opus-high), its MINORs and NITs applied: the neck's start, the bridge
  and the pickup's half length moved into `StringDesign` (`neckFrom`, `nut`, `BRIDGE`, `POCKET`, `PICKUP_HALF`) and
  asserted by the spec; the board's program keyed by its code; one `fwidth` for all the inlays; the knobs comment;
  RUNE's Morse written letter by letter. None skipped.
