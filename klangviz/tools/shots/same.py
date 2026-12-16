#!/usr/bin/env python3
# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later
"""The north star's own test (KLANG-00542): the same seed and the same second, drawn more than once, compared pixel
by pixel. "The same code and the same seed give everyone the same show."

Draws through the demo host, which takes a frozen time from the address (`?t=`; the notstrom app does not). For each
land and camera it takes three stills of one seed and one second, each from a page opened anew:
  a and b  after the same wait: what differs between them is chance the seed does not hold;
  c        after a longer wait: what differs from a follows the wall clock, or steps frame by frame, and has not
           settled at the show's time.
It prints, per pair, the mean difference (0 to 255) and the share of pixels far off, and writes for each a picture
<out>/<land>-<cam>-ab.png and -ac.png (a, the other, the difference four times brighter).

Usage: same.py <absolute out dir> <land>...
Env:   SEED=7  T=62.1  WAIT=12 (seconds a and b wait; c waits LONG, default three times that)  WORLD=day
       CAMS=front,stadium   EXTRA='&fog=low'
Needs the built demo: ./gradlew :klangviz-demo:jsBrowserDistribution (through console/with-build-lock.sh), and the
recording beside it (klangviz-demo/src/jsMain/resources/recording/README.md). Never build while it runs. It keeps the
render rules itself: the GPU lock (app-shot), the lowest priority, half the cores.
"""
import json
import os
import subprocess
import sys

from PIL import Image, ImageChops, ImageStat

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
WORK = os.path.join(ROOT, "tmp", "liveact-shots")  # the browser profile and the plan; tmp/ is not committed
SERVE = os.path.join(ROOT, ".build-claude", "klangviz-demo", "dist", "js", "productionExecutable")
CAMS = {"front": "view=front", "stadium": "view=stadium", "wide": "cam=0,2.6,19&at=0,2.2,0",
        "reverse": "cam=0,3,-6&at=0,8,85"}
FAR = 40  # a pixel counts as far off from this difference of its brightness on


def compare(one, other, out):
    """The mean difference and the share of pixels far off between two stills; writes them and their difference."""
    a, b = Image.open(one).convert("RGB"), Image.open(other).convert("RGB")
    diff = ImageChops.difference(a, b)
    mean = sum(ImageStat.Stat(diff).mean) / 3
    far = sum(1 for p in diff.convert("L").getdata() if p > FAR) / (a.size[0] * a.size[1])
    w, h = a.size[0] // 2, a.size[1] // 2
    sheet = Image.new("RGB", (w * 3, h))

    for i, im in enumerate([a, b, diff.point(lambda v: min(255, v * 4))]):
        sheet.paste(im.resize((w, h)), (i * w, 0))

    sheet.save(out)

    return mean, far


def main():
    # the render rules: the lowest priority, at most half the cores
    if os.environ.get("SAME_NICED") != "1":
        cores = f"0-{max(1, os.cpu_count() // 2) - 1}"
        os.execvpe("taskset", ["taskset", "-c", cores, "nice", "-n", "19", "ionice", "-c3", sys.executable, *sys.argv],
                   {**os.environ, "SAME_NICED": "1"})

    out, lands = sys.argv[1], sys.argv[2:]
    seed, t = os.environ.get("SEED", "7"), os.environ.get("T", "62.1")
    wait = int(os.environ.get("WAIT", "12"))
    long = int(os.environ.get("LONG", str(wait * 3)))
    world, extra = os.environ.get("WORLD", "day"), os.environ.get("EXTRA", "")
    cams = [c for c in os.environ.get("CAMS", "front,stadium").split(",") if c in CAMS]
    shots, cases = [], []

    for land in lands:
        for cam in cams:
            url = (f"http://127.0.0.1:18742/?seed={seed}&t={t}&nohud&quality=high&look=new&world={world}"
                   f"&vista={land}&{CAMS[cam]}{extra}")
            case = f"{out}/{land}-{cam}"
            cases.append(case)

            for tag, seconds in [("a", wait), ("b", wait), ("c", long)]:
                shots.append({"url": url, "out": f"{case}-{tag}.png", "wait": seconds})

    os.makedirs(WORK, exist_ok=True)
    os.makedirs(out, exist_ok=True)
    plan = os.path.join(WORK, "plan-same.json")

    with open(plan, "w") as f:
        json.dump({"serve": SERVE, "serve_port": 18742, "port": 9341, "profile": os.path.join(WORK, "chrome"),
                   "width": 1600, "height": 900, "scale": 1, "webgl": "gpu", "shots": shots}, f)

    print(f"same: waiting for the GPU, then rendering {len(shots)} stills: please leave the browser alone until done",
          flush=True)
    console = os.path.join(out, "console.log")

    try:
        subprocess.run(["python3", os.path.join(os.path.dirname(__file__), "console.py"), plan],
                       check=True, stdout=subprocess.DEVNULL, env={**os.environ, "CONSOLE": console})
    finally:
        print("same: done, the browser is free again", flush=True)

    print(f"same: seed {seed}, t {t}; a and b waited {wait} s, c {long} s; far off: over {FAR} of 255")
    print(f"{'still':28s} {'a-b mean':>9s} {'a-b far':>8s} {'a-c mean':>9s} {'a-c far':>8s}")

    for case in cases:
        ab = compare(f"{case}-a.png", f"{case}-b.png", f"{case}-ab.png")
        ac = compare(f"{case}-a.png", f"{case}-c.png", f"{case}-ac.png")
        print(f"{os.path.basename(case):28s} {ab[0]:9.3f} {100 * ab[1]:7.2f}% {ac[0]:9.3f} {100 * ac[1]:7.2f}%")


if __name__ == "__main__":
    main()
