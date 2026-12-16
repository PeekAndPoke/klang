# KLANG-00544: Live act: character traits on the sheet, no member named in shared code

> **Status (2026-12-16): IN PROGRESS.** A cleanup before the architecture round (KLANG-00534), second of five.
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

Shared code names members of the band. The maintainer, 2026-12-16: "character traits scattered in code. I think we
should clean those up first". The hollow back showed the way that day: it became a trait on the member's sheet
(`Gait.hollow`), read by the shared walk.

A first look shows that most of what names a member is not a trait of the person, though. It is the band's
arrangement: it follows from where they stand and what they play. That matters, because a song can seat the band
anew (`Notstrom.reseat(cast, plot, ...)`), and a table keyed by name does not follow.

Also topic 11 of the architecture round (bucket B): this ticket is the whole of it.

## What is there today

Where shared code names a member (counted 2026-12-16; everything outside `band/members/` and `scores/`):

| Where | What | What it really follows |
|-------|------|------------------------|
| `band/figure/Life.kt`, `PAIRS` | the ten pairs that seek eye contact | who is who in the band (the rhythm section, neighbours, the frontwoman and whom she passes) |
| `trumpet/StrollRoute.kt`, `VISIT_BESIDE` | where the frontwoman stands to visit each of the others | the stage plot of 2026-11-21 and their instruments ("clear of the bass's head") |
| `trumpet/StrollRoute.kt`, `VISIT_ORDER`, `VISIT_PAIRS` | the order of visits, and between whom the way is clear | the stage plot |
| `camera/Subject.kt`, `LOOKS` | the camera's looks at the drummer and the marimba player | the instrument ("over the kick drum", "down on the bars") |
| `camera/Arcs.kt`, `ARCS` | the camera's arc round four of them | where they stand and who is close by |
| `camera/Subject.kt`, `ORDER`; `meet/MeetLayout.kt`, `ORDER` | the order the camera tries them (keys 1 to 6); the order of "Meet the Band" | a choice of the show |

What a member's sheet holds (`band/members/Member.kt`, jsMain): `player`, `dress`, `character` (seed, wildness,
`gait`, `traits`), `bearing`, `skills`, `hand`, `lap`. `Player` (commonMain) is the bare name and key. The tables
above are in commonMain; `Member` is in jsMain, so a table cannot simply move onto the sheet as it is.

The stage plot (`band/StagePlot.kt`) holds the places and entrances; the cast (`band/Cast.kt`) who plays what.

## The aim

Each of these facts lives with what it follows, in one known place, and shared code is handed it instead of naming
members. Values and behaviour stay as they are.

## Proposal (free to overrule)

1. **Sort every find into one of three homes** and write the sorting into this ticket before moving anything:
   - *the member's own* (true whatever they play, wherever they stand): onto the sheet, like `Gait.hollow`. Likely
     little: perhaps whom one seeks eye contact with.
   - *the instrument's*: the camera's looks at one behind a drum kit or a marimba belong to the instrument or its
     seat in the cast, so they follow whoever sits there.
   - *the arrangement's* (follows the stage plot): the visit spots, the visit order and pairs, the camera's arcs.
     One file beside `StagePlot` (for example `Arrangement`), or fields of the plot itself, so a new plot brings its
     own or says it has none.
2. **Types.** Where a home is in jsMain and its readers in commonMain, move the plain data type to commonMain (as
   `Gait` and `Character` are) or hand the value in as a parameter. No new indirection.
3. **Shared code takes them as parameters**: `StrollRoute` gets its visit spots, `contactAt` its pairs, the camera
   its looks and arcs, from whoever builds them (`Notstrom`, the choreography).
4. **The three orders** stay three (they are different choices), each next to its reader, each with a line saying
   why it is that order.
5. **A light guard** (a check for the future, optional): shared code names no `Player.<Name>`. A review rule in
   `klangviz/MEMORY.md` may do; a spec that reads the sources only if it stays tiny.

## Not in scope

- Changing any value, pair, spot, arc or order.
- Making the arrangement follow a plot by itself (deriving visit spots from places): a real feature, for later.
- The body model and who drives the head (KLANG-00536, KLANG-00533).

## Acceptance

- The sorting table is in this ticket, each find with its home.
- Outside the members' sheets, the scores and the arrangement's home, no shared file names a member (the three
  orders excepted, each with its reason).
- `StrollRouteSpec`, `EyeContactSpec`, the camera's specs and `MembersSpec` are green with their expectations
  unchanged: the same seed gives the same show.
- A burst of a stroll with a visit and stills of a portrait and an arc of each member look as before.

## History

- 2026-12-16: created as a topic of the architecture round; the same day written out as a cleanup to do before it.
- 2026-12-16: IN PROGRESS.
