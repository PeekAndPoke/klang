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
- A land is the `vista=` switch: ocean, peaks, woods, ruins, desert, garden, shadow, ship, tour (the names: `scenery.md`; the old words still work). Any other word leaves the wall closed.
- Cameras (`CAMS=a,b`): front, wide, crane, topdown, left, right, reverse (over the audience), stadium. With all eight
  it also makes `sheet-<land>.jpg`. `CAMQ='cam=x,y,z&at=x,y,z'` is a camera of your own.
- `EXTRA='&front=1'` adds switches (`front=1`: the front lamp on, so the band's shadows fall on the back).
- `WEBGL=soft` renders in software (slow, no GPU lock needed).
- The browser profile and the plan live in `tmp/liveact-shots/` (not committed). Put stills under `tmp/` too.
- A profile used before may show the build before this one: Chrome keeps the page's script from its cache for a
  while (2026-12-19: a round of stills came out pixel for pixel as before the change). After a rebuild give the plan
  a new, empty profile folder.
- The browser's console is kept in `<out dir>/console.log` (`console.py` runs app-shot with Chrome logging), and the
  tool names every shader error in it: no spec compiles the lands' shaders (2026-12-15).
- It says when it starts and ends: nobody uses the browser on the machine meanwhile (it crashed when both ran,
  2026-12-15).

Example: `CAMS=wide,reverse EXTRA='&front=1' WAITS=40 klangviz/tools/shots/shoot.sh $PWD/tmp/shots/a woods`.

## Motion: a burst of frames

A still cannot show what lives in motion (a snap, a jolt), and in the notstrom app `t=` is not taken from the address
(a stopped show plays no notes, so the band only rests). `klangviz/tools/shots/burst.py` keeps every frame of one
running show for a few seconds, through Chrome's screencast (about 60 a second), with app-shot's own server, Chrome and
GPU lock: `taskset -c 0-<nproc/2 - 1> nice -n 19 ionice -c3 python3 klangviz/tools/shots/burst.py
$PWD/tmp/<dir> 40 3 'seed=7&world=day&vista=ocean&cam=-1.9,1.7,-1.9&at=0.1,1.3,-2.0'` (out dir, seconds after the
start, seconds kept, the query). The frames are `f-<n>-<ms>.jpg`; lay every second or fourth on a contact sheet,
cropped to what moves. Wucht from his right side: the `cam` and `at` above (KLANG-00524).

## The same show: one seed and second, drawn again

`klangviz/tools/shots/same.py <absolute out dir> <land>...` is the north star's own test (KLANG-00542): three stills
of one seed at one frozen second, each from a page opened anew, compared pixel by pixel. a and b wait the same time
(what differs is chance the seed does not hold); c waits longer (what differs from a has not settled at the show's
time). It prints the mean difference and the share of pixels far off, and writes `<land>-<cam>-ab.png` and `-ac.png`
(a, the other, the difference four times brighter). `SEED`, `T`, `WAIT`, `LONG`, `WORLD`, `CAMS`, `EXTRA` in the
environment. It draws through the demo host, which takes `?t=`: build it first
(`console/with-build-lock.sh ./gradlew :klangviz-demo:jsBrowserDistribution`); it needs the recording beside it. It
keeps the render rules itself. With `LEAD=6` it tests a running show: each still plays the last 6 seconds before `T`
in frames of a fixed length (`?lead=6,30`, `Lead.kt`) and stands then; a and b at the first of `RATES` (default
`30,10`) frames to a second of the show, c at the second. Give it waits long enough for the frames to be drawn
(`WAIT=16 LONG=16`; at 120 frames a second about 40 s).

## Reading a still

Switches for stills are in `ref/code-map.md` section 1 (`t=` freezes the show, but not in the notstrom app, `seed=` picks the performance, `nohud`).
A GPU still takes about a minute. Compare against a still from before the change, same switches and seed.
