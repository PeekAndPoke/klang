# KLANG-00569: live act cheaper: the lacquer suits' fine lines

> **Status (2026-12-20): NOT STARTED.** Options noted, nothing measured; the suits stay as they are for now.
>
> **Part of:** KLANG-00551 (live act the picture made cheaper: every way to save, and what is done)


## Why this exists

The fine gold lines of the lacquer suits were made calm on 2026-12-20 (KLANG-00568): the pattern is worked out four
times for a pixel of a body (`Lacquer.INLAY_TAPS`), and each family of lines takes the angle round the body twice
(`Pattern.stripes`, `klStripes`). Its cost was never measured. The maintainer saw the Mac mini at 30 fps once that day
and at 60 fps again soon after, so nothing points at the suits; the maintainer (2026-12-20): "we keep the suites as
they are for now. Note these options as possible optimizations in a ticket for later."

The options below come from reading the shader only. Nothing is measured and nothing is tried.

## The options

1. **The angle once, not twice (no change to the picture).** `klStripes(x, x2, w)` is handed the angle a second time
   (`atan(-p.z, -p.x) + PI`) only to read the pixel's width where the first angle jumps. The second is the first plus
   a full turn where the first is below zero: one comparison, no second `atan`. Beben's diamonds then take 8 `atan` a
   pixel where they take 16, the pinstripes and the spiral 4 where they take 8. A guess: a fifth to a third of the
   lines' cost. `LacquerSpec` pins the present text and has to follow.
2. **One place a pixel for the plain stripes (a small change to the picture).** Tiger, pinstripe, spiral and the hair's
   strands are one family of lines, and `klStripes` already gives their exact mean over the pixel's width; the four
   places add little there. One place: about a quarter of their cost, the lines a touch crisper. The four places are
   needed for the diamonds' crossings, the spots, the claws and the braid. It changes a look the maintainer approved:
   a before and after for them first.
3. **A cheaper gold in the floor's mirror.** If the mirror draws the band with the same shader, the lines are paid for
   twice; the maintainer said of the lands that the cheaper version is enough in the mirror. Not checked whether it
   does. It would take a second material for each figure, the most work of the three.

Ruled out: four places only where the lines are thin on the screen. It would save the most in close shots, but it
needs a branch round the reading of the pixel's width (`fwidth`), which GLSL leaves undefined.

## Order

The first whenever the suits are touched next; the second only when a table from the Mac mini (`?bench`, or a switch
that turns the four places to one) shows the suits matter.

## History

- 2026-12-20: created, the options noted from reading the shader.
