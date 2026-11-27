# KLANG-00496: klangPlayer cancelled while its backend starts leaves the player running

> **Status (2026-11-28): IDEA.** A small gap found in review; a few lines in `klang`, with a spec.

## Why this exists

Found by the reviewer of notstrom's router (commit bd695618e, 2026-11-28). Not new with it: notstrom's timeout path
had the same gap before.

`klangPlayer()` (`klang/src/jsMain/kotlin/index_js.kt`) builds the `KlangPlayer` first, then suspends on
`player.backendReady.await()`. The player's backend runs in the player's own scope, not the caller's. If the caller
is cancelled during that wait, the caller never gets the player, and nothing calls `shutdown()`: once the worklet
answers, its backend and AudioContext run on with nobody holding them.

In notstrom: click Start, then press the browser's back to `/dev/hands` while the start screen still says "Preparing
the sound: starting the engine"; or the making times out (`PLAYER_MS`) and is given up (`NotstromApp.giveUp`, whose
KDoc "where it arrives all the same, its player is shut down" does not hold for a cancelled making). The window is
short; each case leaks one running engine until the page reloads.

## The work

In `klangPlayer()`:

```
try {
    player.backendReady.await()
} catch (e: CancellationException) {
    player.shutdown()
    throw e
}
```

Then check `NotstromApp.giveUp`'s KDoc and the studio's own making of the player for the same pattern.

## Acceptance

- A spec: a `klangPlayer` (or the same pattern with a test backend) cancelled before its backend is ready is shut
  down (its backend job cancelled), mutation-checked.

## History

- 2026-11-28: created.
