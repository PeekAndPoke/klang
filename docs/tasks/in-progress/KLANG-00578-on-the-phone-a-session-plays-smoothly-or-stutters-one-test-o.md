# KLANG-00578: On the phone a session plays smoothly or stutters: one test output, and the audio output in the log

> **Status (2026-12-31): IN PROGRESS.** Chrome on Android, Fairphone 6; stop and play does not help
>
> **Part of:** KLANG-00353 (The Motor: correct at the edges)

## Why this exists

The maintainer, 2026-12-30 and 31, on a Fairphone 6 with Chrome on Android: Der Schmetterling "jumps" ahead at random
times, the sound and the cycle counter together. "Even final synthasy prelude is stuttering on the phone at 1% ... It
either works smoothly or it does not." Stop and play does not help. At one moment the effect was "fully gone".

## What is known

From reading our code and Chromium's source; nothing of it is measured on the phone yet.

- **Not the frontend's pointer.** A voice is timed in the backend's own frames from a fixed second 0
  (`VoiceScheduler`), and the counter follows the frames the backend reports (`PlaybackClock`).
- **Not the song, at 1 % load.** An overload can do it too (a simulation of Chromium's buffer: 130 % for half a second
  throws away 0.4 s of music), but not here.
- **Why the counter jumps ahead:** when Chromium's audio buffer runs empty it plays silence and asks the worklet for the
  missing frames on top (`PushPullFIFO::PullAndUpdateEarmarkedFrames`). A full buffer throws away what was not heard yet.
- **What a bad session keeps** over stop and play: the audio output, the worklet and the frontend's clock.
- **A suspect, a guess:** before the real AudioContext, `resolveBestSampleRate` opened and closed another one, twice, and
  waited for neither close. Android may hand out another audio path while the first is still held.

## The work

1. One AudioContext to read the sample rate, not two, closed before the real one opens (`index_js.kt`, `Player.kt`).
2. The log (the Console tab of the bottom panel, so on the phone too) says the output's figures once it has started up: sample rate, base
   latency, device latency, load.
3. The log says when the output stutters, at most every ten seconds: how far it jumped ahead of or fell behind real time,
   the longest gap between two reports, the figures again (`AudioStutterWatch`).

Not done: the worklet holding the song's position when it renders too far ahead (a short gap instead of a jump). It waits
for the figures from the phone.

## Acceptance

- On the phone: several page loads, each played for a minute. Either no session stutters any more, or the log lines of a
  good and a bad session are here, side by side.

## History

- 2026-12-31: created.
- 2026-12-31: the three steps built, two review rounds; tried in headless Chrome on the desktop (one context on Play, both log lines). The phone is next: the acceptance is open.
