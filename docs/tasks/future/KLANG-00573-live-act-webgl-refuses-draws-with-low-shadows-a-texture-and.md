# KLANG-00573: Live act: WebGL refuses draws with low shadows, a texture and its sampler do not match

> **Status (2026-12-29): NOT SCHEDULED.** Found in the bench's console; not looked into.
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

While the bench (`?bench=<land>`) measures "low shadows", WebGL logs `GL_INVALID_OPERATION: glDrawElements: Mismatch
between texture format and sampler type`, some hundred times. An older build does the same. A refused draw is not drawn,
so with low shadows something may be missing from the picture, and that column of the bench may not be right.

## The work

- [ ] Find out whether the show itself does it, where the quality steps down to low shadows, or only the bench as it
  switches between the kinds of shadow.
- [ ] Find the material that keeps the old kind of shadow's sampler, and fix it.

## Acceptance

- No such line in the console with low shadows, in the show and in the bench.

## History

- 2026-12-29: created.
