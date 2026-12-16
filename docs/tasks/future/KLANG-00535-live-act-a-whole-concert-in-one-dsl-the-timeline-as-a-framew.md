# KLANG-00535: Live act: a whole concert in one DSL, the timeline as a framework

> **Status (2026-12-16): IDEA.** A topic of the architecture round (KLANG-00534); nothing is decided.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-16: "KOKON_FILM uses CameraFilm ... i would like to abstract this into a Timeline with a
builder". What they would like to achieve:

1. represent a full concert in one DSL;
2. split the timeline logic out into a reusable framework, "or maybe even the full scenery".

The scenery might work on a generic type (`MortstonScenery`), and a show extends the builder with its own words.

## The maintainer's sketch (2026-12-16)

"This proposal is very high level and also very messy ... As said very rough plan." All names are mockups, open to
change.

```kotlin
scenery<MortstonScenery> {

  val rune = player { body = RUNE }

  repeats(true) // starts over when end is reached

  doFor(duration = 320, clockSpeed = 1.5) { // for example to play 320 cycles of a song and to sync up with the songs speed the clock runs at 1.5 here

    prepareInstruments(SchmetterlingScore)

    walkInBand()

    preformSong(Schmetterling) {
      cameraCue(TOTAL)
      wait(2)
      cameraCue(Portrait(Rune))
    }
  }

  doFor(200, 2.0) {
    // next song
  }

  timeline {
    cameraCue(TOTAL)
    wait(2)

    parallel {
      cameraCue(Portrait(...))
      lights(...)
      scenery(...)
    }
    wait(2)
  }
}
```

Extending the builder per show:

```kotlin
fun SceneryBuilder<MortstonScenery>.player(block: MortstonPlayerBuilder.() -> Unit) {
  MortstonPlayerBuilder().apply(block).build().also {
    this.append(it) // register the built object with the scenery
  }
}
```

## What is there today

- `CameraFilm` (`camera/CameraSheet.kt`): a song's camera cues by bar (`Cue(bar, shot)`), with a length; only Kokon
  has one (`KOKON_FILM` in `scores/Kokon.kt`). Songs without a film get the camera's rounds (`LookPlan`, KLANG-00489),
  picked by the seed, with a memory carried over between songs.
- A score per song (`scores/`): the parts each member plays, the instruments, the camera sheet.
- The lands come and go by `WorldVisits` (`lights/`) and the `SceneryQueue` (`stage/`), the walk-in, the band's
  entrance and the strolls each by their own clocks.
- Everything is a function of the show's time and the seed: any moment can be drawn without playing up to it
  (`?t=62.1`, the stills). That matters for the framework (below).

## Questions for the round

- The clock: cycles or seconds, and how a block's `clockSpeed` meets the song's own tempo (the song plays in the
  engine; the live act reads it).
- Directed and chosen: how a crafted timeline and the seed's choices share one camera (today a film wins, "crafted
  choreographies like in Kokon need to win still", 2026-12-13), and the camera's memory across blocks.
- Seeking: whether a timeline stays a pure function of time (jump anywhere, as the stills need) or keeps state.
  Ties to KLANG-00533 (a head driver with state).
- What is generic and what is Notstrom's: the timeline (sequence, wait, parallel, repeat), the scenery's registry of
  built objects, and where the generic part lives (klangviz, a module of its own, or Ultra's / Kraft's side).
- The DSL rules (`/dsl-design`: immutability, one word per thing) and "complexity is the enemy" (CLAUDE.md): a plain
  builder, no build-time magic.

## History

- 2026-12-16: created from the maintainer's sketch.
