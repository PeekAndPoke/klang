# KLANG-00580: Live act: everything prepared before the show in small pieces, one progress bar, no frozen browser

> **Status (2026-12-31): IN PROGRESS.** everything before the show made in small pieces, with one progress bar
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer, 2026-12-31: "I would prefer to prepare the lands before the show but with a progress bar. Currently on slow
devices the browser freezes", and "Can we also have an overall progress bar for everything that needs to be prepared before
the show, like loading the figures etc..."

Measured on the development machine with the processor slowed six times (the page's long blocks after the click): 4.5 s in the
show's first picture, most of it waiting for some hundred programs; 3.1 s making the stage with all eight lands; 1.0 s
putting the band together.

## Decided

- All lands are made before the show; "a land made when it is next" (KLANG-00537, step 5) is off the table.
- One bar over everything: the sound and the song, the figures, the stage and its lands, the band, the card's programs, each land
  drawn once unseen. It never goes back.
- The app gives up after a minute without any progress while the page is seen, not after a minute in all.

## The work

- `GettingReady` (`commonMain`): the parts with their weights, one share. `Picture.readiness` tells it; it takes the place of
  `Picture.figures`.
- `FarScene` makes a land when it is first asked for, which is in `Fence.warm`, one a frame.
- `Rehearsal`: every program made, a few at a time and each taken in as it is done; then the stage drawn once with each land in a
  corner of 64 by 36 pixels. Asked for all at once, the page stood still for 3.1 s on a second visit: Chrome answers "is it done?"
  without waiting only for the programs asked for last.
- The ground meshes are written straight into typed arrays.

## Acceptance

- No block over about a second with the processor slowed six times, but for the page's own loading. Built: in the app (second visit) the
  longest is 0.8 s, the song's compiling and the band's making; in the demo (first visit) 1.0 s, the band's making. The way to
  the show takes as long as before (13 to 14 s).
- The lands look as before.

## History

- 2026-12-31: created.
