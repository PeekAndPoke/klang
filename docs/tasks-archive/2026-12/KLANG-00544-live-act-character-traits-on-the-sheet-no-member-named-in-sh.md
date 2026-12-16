# KLANG-00544: Live act: character traits on the sheet, no member named in shared code

> **Status (2026-12-16): DONE.** arrangement, seats and sheets; probe identical; blind review clean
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

## The sorting (2026-12-16, before anything moved)

Every place outside `band/members/` and `scores/` whose code names a member (`Player.<Name>`), found by a search of
`klangviz/src/*Main`, with its home:

| Find | What it follows | Home | Why |
|------|-----------------|------|-----|
| `Life.kt`, `PAIRS` | who stands next to whom and who plays with whom | the arrangement (`Arrangement.contacts`) | a relation of two, not anyone's own; its order feeds the seed's choice, so it stays one ordered list |
| `StrollRoute.kt`, `VISIT_BESIDE` | the stage plot of 2026-11-21 and the instruments on it | the arrangement (`Arrangement.visits`) | the spots are set by where the others stand and what they hold |
| `StrollRoute.kt`, `VISIT_ORDER` | the same visits | the arrangement, with the spots | it lists whom the spots name; a plot that brings its own spots brings its own order |
| `StrollRoute.kt`, `VISIT_PAIRS` | the stage plot (whose ways are clear) | the arrangement, with the spots | as above |
| `camera/Arcs.kt`, `ARCS` | where each stands and who is close by | the arrangement (`Arrangement.arcs`) | each arc's reason is a neighbour or the row before |
| `camera/Subject.kt`, `LOOKS` | the instrument: over the kick drum, down on the bars | the instrument: `KIT_LOOKS`, `MARIMBA_LOOKS`, chosen by the cast's seats | they follow whoever sits at the kit or the marimba |
| `LiveAct.kt`, Wucht's eyes kept lit as the band's light comes up | the member (the maintainer named him) | his sheet (`Dress.litEyes`) | his own, whatever he plays or wherever he stands |
| `camera/Subject.kt`, `ORDER` | a choice of the show (the keys 1 to 6, the camera's tries) | stays beside its reader, with its reason | one of the three orders |
| `meet/MeetLayout.kt`, `ORDER` | a choice of the show (round the hexagon) | stays beside its reader, with its reason | one of the three orders |
| `camera/View.kt`, the player the keys 7 and s act on before any key 1 to 6 | a choice of the keys | stays, with its reason | a developer's key, not the show; changing it would change what a key does |

Readers that take the moved facts as parameters: `contactAt` (already did: `eyeContact` now takes `pairs`),
`StrollRoute` (`visits`, through `Stroller`, `TrumpetPlayer` and `StringStroller`), `arcOf` and `arcHasRoom`
(`arcs`), `looksOf` and `looksOn` (the kit's and the marimba's players). The arrangement rides on the stage plot
(`StagePlot.arrangement`, required), so a new plot brings its own; Kokon's plot carries the same one as Der
Schmetterling's, which is what it used until now.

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
- 2026-12-16: done as sorted above, values, orders and hash inputs unchanged (a JVM probe dumped the stroll's
  rounds, visits and places over 60 rounds of seeds 1, 7 and 42, the eye contact's pairs and moments over 900 s, the
  camera's looks and arcs per player, before and after: identical). Where it went otherwise than proposed: the
  arrangement's home is a plain data class in commonMain (`band/Arrangement.kt`, the value
  `SCHMETTERLING_ARRANGEMENT`), carried by the plot (`StagePlot.arrangement`), not a file in jsMain, so the JVM specs
  read the real spots; the visit order moved with the spots rather than staying as one of the orders, since it lists
  whom the spots name (what stays: the camera's `ORDER`, Meet the Band's `ORDER`, and the keys' first player in
  `View`, each with its reason); the eye contact's pairs stay one ordered list in the arrangement, not split onto the
  sheets, as their order feeds the seed's choice; the instrument's looks stay in the camera's file as `KIT_LOOKS` and
  `MARIMBA_LOOKS` (a JVM spec reads them), chosen by the cast's seats through `looksOf(player, kit, marimba)`. Found
  besides the table: Wucht's eyes kept lit in `LiveAct`, now his sheet's `Dress.litEyes`.
- 2026-12-16: blind review clean (every moved table compared at every call site for the three scores: no behaviour
  change). Added after it: `SubjectSpec`, which pins the camera's looks to the seat (two mutants killed). The
  default `StrollRoute(visits = NONE)` stays: no production call can get it. The stills through the app cannot be
  frozen (the app does not take `?t=`), so they compare by eye only; the proof is the probe's identical dump.
- 2026-12-16: DONE. arrangement, seats and sheets; probe identical; blind review clean
