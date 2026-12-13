# Sprudel: Event Model

## Event Structure

```kotlin
data class SprudelPatternEvent(
    val part: TimeSpan,   // visible portion (may be clipped)
    val whole: TimeSpan,  // complete original event: always non-nullable
    val data: SprudelVoiceData,
    // stored: decided where the piece is made or cut, carried by copy (KLANG-00508)
    val isOnset: Boolean = whole.isValid && whole.begin == part.begin,
)
```

`queryArc()` returns all events including non-onsets. Playback filters by `isOnset`.

`isOnset` is a stored flag, not recomputed from the spans (KLANG-00508):

- **A time map carries** it with `copy`: a map that moves part and whole together and cuts nothing (a shift, a scale,
  `stretchBy`, a data copy). Rounding there can move part and whole apart by a tick; the onset stays where it was
  decided.
- **A cut keeps it only when it keeps the part's begin** (`withPartCut(part, uncut, whole)`): a bind's clip, a time
  shift's clip, a control's clip (`_appLeft`), degrade, shuffle, tweaks, voicing. A cut never makes a start: the piece
  after the cut is the rest of a note that was struck earlier.
- **The spans decide** (`withSpansDecided(part, whole)`) only where a new whole is made (a slot, `pickRestart`,
  `pickReset`, `pickOut`) and at a reflection (`rev`, `revv`, where the note's end becomes its start). A stretch's
  snap that moves a note's begin has a rule of its own (`withSpansOnGrid`, below).
- **No event has a zero-length part** (the maintainer's choice, 2026-12-11). A zero-length piece sounds nothing, so
  none is passed on, and the code that had to place one (in `clipTo`, `hasOverlap`, `_appLeft`, `rev`, the slots) is
  gone. Where a rounding would leave one, two rules keep the invariant:
  - a compression (a sequence's step, `fast`, `compress`, `fastGap`, a squeeze, tweaks, swing) that rounds a
    non-empty piece holding its note's begin to nothing keeps one tick of it inside the query that asked: the tick
    before its point, or the tick after when its point is the query's begin; the whole's begin moves with it
    (`withOnsetTickKept`). Any other empty piece is dropped. So where a query splits exactly at such a head, the start
    can land one tick before the place a whole-cycle query gives it; no note is lost or added. A swing of 1 or more
    compresses its off-beat half to nothing, and no piece of it keeps a tick; `stretchBy` under 1 keeps one tick of a piece
    that was not empty;
  - a stretch's snap can leave a piece empty on a line: `keptByQuery` keeps one tick from its start when it holds a
    start inside its query, and drops it otherwise (the query after the line holds the rest of that note).
- **A scaling map asks outward and gives back what is its own.** Every map that scales time (`slow`, `fast`,
  `focus`, `compress`, `fastGap`, the binds and squeezes, tweaks, `stretchBy`'s neighbours) maps its query to the
  source with the begin floored and the end ceiled (`stretchedQuery`), so the piece of a note just before a line is
  found; a compression and a stretch ask the same way. Three exceptions: `zoom` and `linger` map their query per
  cycle (`withCycle`) and round to the nearest tick (asking outward there breaks 62 law cases; a window that is not
  empty stays at least one tick wide, so a head a tick before a cycle line is found), and a sequence asks each child
  with its step mapped to the nearest tick (`divBy`), which is exact for whole-cycle queries. What a stretch maps
  back is snapped (the whole, and the part edges that sit on it; a query cut is clamped, never snapped) and passed
  through `keptByQuery`: a piece outside the query is dropped, and a piece that begins before the query loses its
  onset, because mostly the query before it strikes that note. Three places where no query does: a start mapped
  back to within a tick before a cycle line (a stretch's snap can reach farther than its outward ask: 17 steps under
  `slow(17)` and then `early` by a tick, a known limit); a compression under an off-grid shift, which rounds a start
  a few ticks before its inner ask exactly onto its query's begin and has no snap to strike it (KLANG-00513, a known
  limit); and a squeezed note whose outer piece is cut, which
  `_squeezeJoin` decides within its own query instead, keyed by the note's whole and voice data and the first outer
  piece that hands it back (a chord strikes every note; two identical notes from differently cut outer pieces strike
  once). Where the snap moves a note's begin, the piece holding the new begin becomes the start only if it was one
  or begins at or before its query's begin: a cut inside the query is the rest of a note struck before, never a
  second strike.
- **A slot plays the note meant to be at its start.** `struct`, `segment` and `euclid` on a pattern share one code
  (`slotPieces`): each source piece is clipped to the slot (`piecesInSlot`), and a piece shorter than one grid line of
  a note whose whole crosses the slot's edge is dropped (the tick a rounding left of the note before or after; a whole
  note is never dropped). Each piece that begins or ends within a grid line of the slot's edge reaches onto it, unless
  another kept piece ends where it begins (or begins where it ends), so every voice of a stack reaches the edge on its
  own. A slot under two grid lines is only clipped. `euclid`'s hit has the whole step as its whole and the step
  within the query as its part, so a split query does not strike a hit again at its edge.

## Where it lives

The timing helpers live in one flat package, `sprudel/src/commonMain/kotlin/timing/`
(`io.peekandpoke.klang.sprudel.timing`). The `isOnset` field stays on `SprudelPatternEvent`; `GRID`, `snapToGrid`
and `stretchSlack` stay on `CycleTime` in common; generic helpers stay in `pattern/_pattern_query_helpers.kt`.

| Helper | File | Job | Ticket |
|---|---|---|---|
| `withSpansDecided` | `onset_decision.kt` | decides the flag from the spans for a new whole or a reflection | KLANG-00508 |
| `withPartCut` | `onset_decision.kt` | a cut keeps the flag only when it keeps the part's begin | KLANG-00508 |
| `withSqueezedStartsStruck` | `onset_decision.kt` | a squeeze strikes each pressed note once in its query | KLANG-00508 |
| `hasOverlap` | `query_edges.kt` | does a piece meet the query | older |
| `keptByQuery` | `query_edges.kt` | what a map keeps of what it got back for its query | KLANG-00508 |
| `withOnsetTickKept` | `query_edges.kt` | a compression keeps one tick of a start it would round empty | KLANG-00508 |
| `withTickKeptIfCompressed` | `query_edges.kt` | the same, only where the map compresses | KLANG-00508 |
| `withSwungTickKept` | `query_edges.kt` | swing's compressed half; nothing kept at a swing of 1 or more | KLANG-00508 |
| `withEndKeepingTick` | `query_edges.kt` | `stretchBy` keeps one tick of a piece that was not empty | KLANG-00508 |
| `stretchedQuery` | `outward_query.kt` | a scaling map's query, rounded outward | KLANG-00508 |
| `_withQueryStretched` | `outward_query.kt` | asks a source through `stretchedQuery` | KLANG-00508 |
| `_withQueryTime` | `outward_query.kt` | a pure shift's exact query | older |
| `scaleTimeRange` | `outward_query.kt` | `TempoModifierPattern`'s query, rounded outward | older, outward since KLANG-00508 |
| `keptOneTickWide` | `outward_query.kt` | `zoom`'s window stays at least one tick wide | KLANG-00508 |
| `withSpansOnGrid` | `grid_snap.kt` | a stretched event snapped; the onset where its begin moves | KLANG-00506 to KLANG-00508 |
| `_mapEventsOnGrid` | `grid_snap.kt` | maps each event onto the grid and keeps what its query owns | KLANG-00508 |
| `_withHapSpanOnGrid` | `grid_snap.kt` | the same for a map of part and whole | KLANG-00506, KLANG-00507 |
| `mapEventTimeByScale` | `grid_snap.kt` | `TempoModifierPattern`'s map back | older, snapped since KLANG-00507 |
| `mapEventTimeBySpan` | `grid_snap.kt` | `compress`, `focus` and `fastGap`'s map back | older, snapped since KLANG-00507 |
| `slotPieces` | `slots_and_sampling.kt` | what a pattern plays in one slot | KLANG-00508 |
| `piecesInSlot` | `slots_and_sampling.kt` | the pieces of a slot, its edge dust swept | KLANG-00508 |
| `sampleAt` | `slots_and_sampling.kt` | a control read one grid line wide | older |

## Pattern Operation Categories

| Type           | Examples                              | Part rule       | Whole rule               |
|----------------|---------------------------------------|-----------------|--------------------------|
| Event Creation | AtomicPattern, EuclideanPattern       | set to bounds   | same as part             |
| Clipping       | BindPattern, StructurePattern         | clip to bounds  | **preserve**             |
| Scaling        | TempoModifierPattern, HurryPattern    | scale by factor | scale by **same** factor |
| Shifting       | RepeatCyclesPattern, TimeShiftPattern | shift by offset | shift by **same** offset |
| Data Transform | ControlPattern, Gain, Note            | don't touch     | don't touch              |
| Pass-Through   | MapPattern, ChoicePattern             | don't modify    | don't modify             |

## Common Operations

```kotlin
// Create event
SprudelPatternEvent(part = ts, whole = ts, data = data)

// Clip: whole is preserved, part is clipped, the onset kept only if the cut keeps the begin
val clipped = event.part.clipTo(bounds)
if (clipped != null) event.withPartCut(part = clipped)

// Scale: both part and whole by same factor, the onset is carried
event.copy(part = event.part.scale(factor), whole = event.whole.scale(factor))

// Shift: both part and whole by same offset, the onset is carried
event.copy(part = event.part.shift(offset), whole = event.whole.shift(offset))
```
