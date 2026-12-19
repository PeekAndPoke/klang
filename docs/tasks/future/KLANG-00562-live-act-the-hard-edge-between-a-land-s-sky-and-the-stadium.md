# KLANG-00562: Live act the hard edge between a land's sky and the stadium's sky

> **Status (2026-12-17): IDEA.** 
>
> **Part of:** KLANG-00534 (Live act: architecture round, the agenda)

## Why this exists

The maintainer, 2026-12-17, with a still of the desert seen from the side: "We still have the issue of the hard edge
between the vistas sky and the stadiums sky. But i think we can only fix this once the restructuring is done ... So
please note this down for later. We need to think about it first how it should work before we start anything ..."

A land's picture stands on the surface behind the fence, 48 m high. Where that surface ends, at its sides and its
top, the land's sky stops in a straight line against the stadium's night sky. Since 2026-12-17 the fence ends at the
theatre's rim, so the edge is farther out, but it is still there. Only the dead wood has no edge: its sky stands all
round, over the night's.

## Decide before implementing

Decided, 2026-12-19 (the maintainer: "Overlay the skies color to avoid the edge at the end of the fence"): a land's
sky colours are laid over the whole night sky while the land is present, fading with its presence (KLANG-00537,
"Decided").

## The work

Nothing is started. First to be thought through, in the architecture round (KLANG-00534, the frame's order
KLANG-00543 and what a land is):

- One sky for the whole picture while a land is open (as the dead wood has it), or a soft passage from the land's sky
  into the stadium's.
- What that means for the theatre's own light, which a land never changes (KLANG-00517).
- Whether the surface behind the fence is still needed as a "screen" once the land is drawn as a panorama.

## Acceptance

- Decided in the architecture round how it should work; no code before that.

## History

- 2026-12-17: created.
- 2026-12-19: decided: the land's sky over the whole night sky.
- 2026-12-19: built (`PlaceBand`: `vSky` and the night's moon wherever the land covers nothing, for every land). The
  night's stars are covered while a land is there. Waits for the maintainer's eye.
