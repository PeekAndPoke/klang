# KLANG-00489: notstrom the camera remembers what it showed and picks from what it has not shown lately

> **Status (2026-12-15): IN PROGRESS.** Built; the maintainer to look live. The kinds of rounds remember (step 1), the arc behind
> the crowd (step 2), the angles and the song changes (step 3), and the last flight to the mixing desk carries over
> to the next song.

## Why this exists

The maintainer (2026-11-26): "we need to remember which camera angles we have already used, maybe a cooldown there
too... or maybe better sort by how long they have not been used, and pick randomly from the 3-5 that have recently
not been used. Because currently we often have the fly-back to FOH in succession, which is boring."

## What is there today

The camera's rounds draw each choice on its own from the seed (`chooseKind` and `chooseLook` in `LookPlan.kt`): a
round's kind is a circle, an arc, a flight to the mixing desk, the reverse total or looks, each by a fixed share
(about a fifth is a flight), and a look's angle is drawn the same way. Nothing looks at what the rounds before
showed, so the same kind can come several times in a row. The flight before Sirene when she walks at the camera
(`Choreography.retreat`) is a second way to the mixing desk and has its own rest of some seconds, apart from the
rounds: a flight of the round right after one of hers is possible too.

## Decide before implementing

- The maintainer's own proposal: order what can be shown by how long it has not been shown, and draw from the
  three to five that waited longest. To be decided: whether one list holds everything (kinds of rounds and single
  angles), or the kinds have theirs and the angles theirs.
- The flight before Sirene counts as a flight shown, so the round does not fly out right after it.
- The camera's choices are told from the seed and the song alone today, the same whenever they are asked. A
  memory has to keep that: what was shown is worked out from the rounds before, not kept in a variable that a
  second asking would find changed (the looks already carry such a plan from one asking to the next, `LookPlan`).
- In Kokon few have room for an arc (`arcHasRoom`): what cannot be shown must not block the list.

## One more move, noted with it (the maintainer, 2026-11-26)

"We could also have another angle that arcs around the back of the crowd pointing at the stage. Different starting
and end positions each time."

A new kind of round beside the five: the camera goes along an arc behind the audience, looking at the stage, and
where the arc begins and ends is drawn anew each time (from the seed and the round, as every choice is). It gives
the list above one more thing to pick from. To decide then: how high and how far back (the mixing desk's flight
already ends out there), and whether it is flown to or cut to.

## The work

**Step 1, done 2026-11-26: the kinds of rounds remember.**

- `Rounds.drawn(n)` (`LookPlan.kt`): a round's kind is drawn from the three kinds that waited longest since the seed
  last drew them (`KIND_CHOICE`), weighted by the shares each had before (`kindWeight`). So no kind comes twice in
  three rounds; over a long show circle, arc and flight come a fifth each, the reverse total about one in six,
  looks a little over a fifth.
- Decided in the work: one list for the kinds only. The memory goes by what the seed drew, not by what the round
  became (an arc without room is looks), so what cannot be shown does not block the list. Worked out from round 0
  on, a pure function of the seed: a round is the same kind however it is asked.
- The flight before the one who strolls counts as a flight: a round whose flight would leave within a round after
  it is looks (`flownBefore`), and she does not send the camera out within a round after a round's own flight
  (`roundFlewBefore`).

**Step 2, done 2026-11-26: the arc behind the crowd.**

- A sixth kind of round, `RoundKind.Crowd` (`?move=crowd`): 20 bars on the total, then 28 bars slowly along the
  back of the crowd to the round's end, looking at the stage, cut to and cut away from (the maintainer: "Cut to,
  no flight"; first 14 bars, made twice as long the same day).
- Where (the maintainer: "bit lower than and closer than the FOH angle and a bit more of the wall behind the stage
  visible (in height)", then "closer a bit"): 33 m from the stage's middle (the mixing desk 46 m; first 38 m), about
  8 m up (11 m), give or take
  0.8 m at either end, looking at the stage's middle 1.4 m up (the desk looks at the ground before the stage), lens
  28° (27°). Each round goes 40° to 80° along the ring, either way, never past 60° to either side of
  straight ahead (`CrowdArc`).
- Weight as the reverse total's; with six kinds a round is drawn from the four that waited longest, so still none
  twice in three rounds. Over a long show: looks about one in five, a circle, an arc and a flight each a little more
  than one in six, the reverse total and the crowd each about one in seven.
- For the maintainer at the screen: near the ring's ends the fence's far end can come into the picture (it is 60 m
  wide); narrower (about 30°) if it looks wrong. And the crowd round and a flight both show the stage from far back:
  they may follow each other (about one round change in seventeen), and a crowd round may follow the flight before
  her; the crowd could count as a flight for those rules.

**Step 3, done 2026-12-13 and 2026-12-15: the angles and the song changes.**

- The single looks of the stage from another angle remember, and the memory goes on from song to song (below).
- Done 2026-12-15: the last take-off for the mixing desk carries over too (`CameraMemory.flew`, on the show's
  clock, worked out by `lastFlight`): a round's flight or the one before her. The next song's rounds give no flight
  within a round after it (`flownBefore`), and she does not send the camera out within a round after it
  (`roundFlewBefore`). A film flies no rounds of its own and passes the song before's take-off on. How
  `Choreography` hands it to those checks is checked by reading (no spec for the three.js side).
- For the maintainer: within a song she sends the camera out at most every 150 s (`RETREAT_REST`); across a song
  change the rule is a round (48 bars), so at a quick song she can fly again about 100 s after her flight in the song
  before. Carrying her last take-off apart from the rounds' would keep the 150 s too, if it shows.
- Earlier, the memory started over at every song change (a new choreography per song, `View.retake`), and every
  song replayed the seed's same order of kinds. Proposed to the maintainer: hand the last kinds and the last flight
  before her over to the next song.
  Decided (the maintainer, 2026-12-13): "I think it should carry over. But 'crafted' choreographies like in Kokon
  need to win still." So the memory goes on from one song to the next (the kinds and the angles the last song
  showed count for the next one, and every song does not replay the same order); where a song's choreography is
  crafted (Kokon's), what it asks for is shown as it asks. Its shots count too (the maintainer, 2026-12-13: "i
  would also count it's shots... same rule everywhere"): its angle cues as angles drawn, its round, reverse and
  crowd cues as their kinds, a round of only looks as Looks.

## Acceptance

Step 1: `LookPlanSpec` (no kind twice in three rounds over 20 seeds and 200 rounds, the weights tell, the same
however asked, the flight before her, the windows' edges, the wrap); klangviz js (592) and jvm (509) green; 10
mutants killed; review CLEAN in round 2 (reviewer-opus-high).

Step 2: `CrowdArcSpec` (on the ring, either way, from many places, as far as it should; lower and closer than the desk and
looking less steeply; over the stage's middle; above the crowd's lights near it, read from the crowd; after the early
looks; along the way, never back) and `LookPlanSpec`; klangviz js and jvm green; 4 mutants killed; review CLEAN in
round 2 (reviewer-opus-high).

The arc twice as long and closer: `CrowdArcSpec` adds both ways reaching the ring's far end from many starting places;
klangviz js green; the starting-places mutant killed; review CLEAN (reviewer-opus-high).

## History

- 2026-11-26: created from the maintainer's words; the arc behind the crowd added the same day.
- 2026-11-26: step 1, the kinds of rounds remember.
- 2026-11-26: step 2, the arc behind the crowd.
- 2026-11-26: the arc twice as long and a little closer (the maintainer: "the arc move could be twice as long or
  even longer and closer a bit"): 40° to 80° in 28 bars (bars 20 to 48), as fast as before, either way along the
  ring, 33 m out.
- 2026-11-26: IN PROGRESS.
- 2026-12-13: the maintainer decided: the memory carries over between songs; crafted choreographies (Kokon) still win.
- 2026-12-13: step 3, the angles remember (drawn from the five that waited longest, in the order shown; a quiet
  passage never cuts from an angle to the same angle) and the memory goes on from song to song; a crafted song passes
  it on unchanged. LookPlanSpec; mutants killed; review CLEAN in round 2 (a fresh reviewer-opus-high, two phases).
- 2026-12-13: a crafted song's shots count like the rounds' (the maintainer: "same rule everywhere"): its angles,
  its moves and its rounds of only looks go into the memory the next song gets. LookPlanSpec; mutants killed;
  review round 1 CLEAN (a fresh reviewer-opus-high), its MINORs applied.
- 2026-12-15: the last flight to the mixing desk carries over to the next song (`CameraMemory.flew`). LookPlanSpec;
  5 mutants killed; review round 1 CLEAN (a fresh reviewer-opus-high), its MINORs and NITs applied.
