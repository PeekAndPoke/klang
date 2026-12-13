---
name: liveact-knowhow
description: Use when working on the live act (the 3D concert of the band Notstrom in klangviz/src/*/kotlin/liveact and apps/notstrom), its camera, band, lights, stage, scenery, lands (vistas), fog, scores, or when taking stills of it.
---

## What This Skill Does

Loads the context for the live act: a band of six figures playing a song live on a stage, drawn with three.js r186 from
Kotlin/JS, hosted by `apps/notstrom`. Its knowledge lives in `klangviz/`, so it can move with the live act to a
repository of its own (the maintainer, 2026-12-13).

## Context to Read

**Always read first:** `klangviz/MEMORY.md`: what is true now (state, decisions in force, traps, open threads). Short
by design; the dated record is `klangviz/ref/memory-history.md`.

**Then only what your task needs:**

| Task                                                                       | Read                          |
|----------------------------------------------------------------------------|-------------------------------|
| Finding your way: packages, how a frame flows, the URL switches, the keys  | `klangviz/ref/code-map.md`    |
| The back wall, the lands, the fog, what may show on the back, their cost   | `klangviz/ref/scenery.md`     |
| Looking at a change: stills, cameras, the render rules                     | `klangviz/ref/shots.md`       |
| The camera's rounds and memory                                             | KLANG-00489, `camera/LookPlan.kt` KDoc |
| Making the lands fast                                                      | KLANG-00515                   |

The epic is KLANG-00447; the tickets it names hold each step's story.

## Keeping it

A change that moves something true updates its section of `klangviz/MEMORY.md` in place and adds one History line; a
lesson worth keeping goes under "Lessons and traps". Tools for the live act go in `klangviz/tools/`, not `tmp/`.
