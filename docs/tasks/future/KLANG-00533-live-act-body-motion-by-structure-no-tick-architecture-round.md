# KLANG-00533: Live act: body motion by structure, no tick (architecture round)

> **Status (2026-12-16): NOT SCHEDULED.** Waits for the architecture round with the maintainer.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

Sirene's head sometimes went back from a look in a frame or two, a "tick" (the maintainer, 2026-12-16: "The backward
movement has to always be slower than the movement turning to"). The fix of 2026-12-16 closed the cases found, one
by one, and a review found one more (the visit look). The maintainer wants the trap closed by structure: "think about
how we can avoid the 'tick' of Sirene through structure, so that future movements of the bodies cannot fall into
similar traps".

What the tick showed about the structure as it is:

- Every pose blends its looks afresh each frame, with no memory of the frame before. That keeps every moment
  reproducible, but nothing guards how fast a head turns: each source has to make its own ramps slow enough.
- Several things take a look away, each with its own fall: the look's own timing (`ChanceInSlots`), the trumpet's
  freedom to look, the reach to where the target stands (`lookReach`, the let-go over past moments), and the cut near
  straight behind (`overShoulder`). They multiply, so the result can fall faster than any one of them. Sirene's tick
  was the reach falling in a frame while the timing fell slowly.
- The head's logic lives in several places: the trumpet player, the string player, the eye contact, `Notstrom`'s
  wandering reach for the string players.

## Decide before implementing

Two directions to weigh in the round:

1. **One head driver.** Every source hands it a target and a weight; it alone keeps the rule (back slower than
   toward, a most turning speed). Needs state per figure (the last frame's head), so a jump in time (a seek) must
   reset it.
2. **Stateless, with a contract.** Every source says how fast it may fall, and one shared spec checks every look of
   every member against the rule.

## Open points

- Looks at the camera have no `atWhen` yet: a camera that flies out of sight is let go as fast as it goes (the `Look`
  KDoc names it).
- No spec checks which way the hollow back bends (`walkHips`): the signs were checked by eye in bursts (2026-12-16),
  after a first try bent the wrong way. A rig built from a hand-made bone chain in a jsTest would close it.

## The work

After the round.

## Acceptance

After the round.

## History

- 2026-12-16: created after Sirene's tick, with what the fix of that day showed.
