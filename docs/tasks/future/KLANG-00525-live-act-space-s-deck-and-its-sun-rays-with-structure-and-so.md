# KLANG-00525: Live act: space's deck and its sun rays with structure and some depth

> **Status (2026-12-15): IDEA.** The maintainer, 2026-12-15, while reviewing the show
>
> **Part of:** KLANG-00447 (Live act: a band on a stage, played by the song)

## Why this exists

The maintainer (2026-12-15), watching the show: "the light rays behind the band in the space scene are good, but this
needs some polish too, f.e. maybe some very fine repeating patterns on the lit floor next to the light stripes...
through normal maps maybe ... not sure, to give those surface more structure. Also the light stripes could have a
little geometry too to not appear so flat."

What is there: space's deck and its sun rays are painted in the land's shader (`vSpaceLand` in
`stage/_vista_painting.kt`): a dark deck beyond the plateau (`vFloorBeyond`), a ring of cool lamps at the plateau's
edge, and lit lines out from the stage's middle at each aisle's angle (`SUN_RAY` half width 0.35 m, `SUN_LIGHT`, a
pulse running out along them), flat on the deck.

And (the same day): "In general the interior of the spaceship needs more detail. Nothing that catches the eye
immediately but things that make it more interesting if one pays attention to."

## Decide before implementing

- The interior's quiet details: which (panel seams and rivet rows on the deck, cable runs along the ribs, small
  status lights that blink slowly, vents, a hatch, markings and numbers on the plating), each faint and small enough
  that it shows only to who looks. Gemini's "second-look details per land" (KLANG-00501) is the same wish.

- The deck's structure: a fine repeating pattern (panels, a grating, brushed plates) lit by the rays, as a normal
  read in the shader (no texture needed: a periodic normal from the deck's coordinates), or a small normal map. Fades
  with distance so it never shimmers.
- The rays' depth: a low lit strip of geometry (a raised rail or a sunken channel with lit sides), or the same look
  painted with a bevel's light and shadow. Geometry means a mesh in the land, drawn by the far scene like the other
  lands' things; space is still painted on the wall today (`FarScene` draws no space land).
- Cost: space is the cheapest land now; the Mac mini's numbers (KLANG-00516) come first.

## The work

Not planned yet.

## Acceptance

Seen from the band total and the FoH, the deck beside the rays shows a fine structure that catches their light, the
rays read as lit things with some depth, and nothing shimmers as the camera moves. The interior holds details found
on a second look, none that pulls the eye away from the band.

## History

- 2026-12-15: created.
- 2026-12-15: two things of space done on the way, the maintainer's words while reviewing: "the space scene stays very
  very long ... or it seems as if it never goes away once it is shown": on the tour space never had its fog come
  (no screen for the shadows), and the tour moves on only behind thick fog; now a new wish for the shadows asks for
  the next land there, which comes behind the fog (`VistaOpening.tour`, specs in `VistaSpec` and
  `SceneryManagerSpec`). And "The spaceships 'roof' is still too high": `DOME_HIGH` 0.75 to 0.5.
- 2026-12-15: the maintainer: "I also would somehow prefer Mars of Saturn (which is too clichee i find)": the ringed
  planet low on the left (`vPlanet` in `_vista_painting.kt`) becomes a Mars-like one, rust red, no rings (read as Mars
  instead of a Saturn; to be confirmed with the stills).
