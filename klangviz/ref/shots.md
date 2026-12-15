# Looking at a change: stills of the live act

Tests prove the logic; a still proves the picture. Take one after every change to what is drawn (a shader patch only
proves it compiles when it is drawn).

## The render rules

From the project's CLAUDE.md (2026-12-12, GPU 2026-12-13), because the maintainer's laptop crashed when a GPU render
ran while heavy 3D pages were open:
- lowest priority on at most half the cores: `taskset -c 0-<nproc/2 - 1> nice -n 19 ionice -c3`;
- on the GPU only one render at a time across the machine, under Mission Control's lock
  (`/opt/dev/peekandpoke/missioncontrol/ops/gpu-lock/with-gpu-lock.sh`); app-shot takes it itself for a `"webgl": "gpu"`
  plan;
- never build while shots run (both read `.build-claude/`).

## The tool

`klangviz/tools/shots/shoot.sh <absolute out dir> <land>...` keeps the rules and drives
`console/tools/app-shot/app_shot.py` through `shots.py`. It needs the built app
(`console/with-build-lock.sh ./gradlew :apps:notstrom:jsBrowserDistribution`), serves it on port 18741, clicks "Start
the show" and waits (`WAITS`, default 28 s; 40 s lets the fog settle).

- The maintainer's pair for a land (2026-12-15): `CAMS=front,stadium`, the band total and the FoH camera; send both for
  each land shown.
- A land is the `vista=` switch: sea, peaks, forest, abbey, desert, space, tour. Any other word leaves the wall closed.
- Cameras (`CAMS=a,b`): front, wide, crane, topdown, left, right, reverse (over the audience), stadium. With all eight
  it also makes `sheet-<land>.jpg`. `CAMQ='cam=x,y,z&at=x,y,z'` is a camera of your own.
- `EXTRA='&front=1'` adds switches (`front=1`: the front lamp on, so the band's shadows fall on the back).
- `WEBGL=soft` renders in software (slow, no GPU lock needed).
- The browser profile and the plan live in `tmp/liveact-shots/` (not committed). Put stills under `tmp/` too.
- The browser's console is kept in `<out dir>/console.log` (`console.py` runs app-shot with Chrome logging), and the
  tool names every shader error in it: no spec compiles the lands' shaders (2026-12-15).
- It says when it starts and ends: nobody uses the browser on the machine meanwhile (it crashed when both ran,
  2026-12-15).

Example: `CAMS=wide,reverse EXTRA='&front=1' WAITS=40 klangviz/tools/shots/shoot.sh $PWD/tmp/shots/a forest`.

## Reading a still

Switches for stills are in `ref/code-map.md` section 1 (`t=` freezes the show, `seed=` picks the performance, `nohud`).
A GPU still takes about a minute. Compare against a still from before the change, same switches and seed.
