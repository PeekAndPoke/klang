#!/usr/bin/env python3
# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later
"""Stills of the live act through app-shot: writes a plan, runs it, and for all eight cameras makes sheet-<land>.jpg;
keeps the browser's console in <out dir>/console.log and names every shader error in it.

Call it through shoot.sh (the render rules). Usage: shots.py <absolute out dir> <land>...; env as shoot.sh says.
"""
import json
import os
import subprocess
import sys

from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
WORK = os.path.join(ROOT, "tmp", "liveact-shots")  # the browser profile and the plan; tmp/ is not committed
SERVE = os.path.join(ROOT, ".build-claude", "apps", "notstrom", "dist", "js", "productionExecutable")
CAMS = [("front", "view=front"), ("wide", "cam=0,2.6,19&at=0,2.2,0"), ("crane", "cam=0,35,60&at=0,5,-30"),
        ("topdown", "cam=0,110,30&at=0,0,-15"), ("left", "cam=0,1.8,0&at=-60,4,-25"), ("right", "cam=0,1.8,0&at=60,4,-25"),
        ("reverse", "cam=0,3,-6&at=0,8,85"), ("stadium", "view=stadium")]


def main():
    out, lands = sys.argv[1], sys.argv[2:]
    cams = CAMS
    only = os.environ.get("CAMS")

    if os.environ.get("CAMQ"):
        cams = [("custom", os.environ["CAMQ"])]
        only = None

    if only:
        cams = [c for c in cams if c[0] in only.split(",")]

    world = os.environ.get("WORLD", "twilight")
    waits = [int(w) for w in os.environ.get("WAITS", "28").split(",")]
    extra = os.environ.get("EXTRA", "")
    start = "[...document.querySelectorAll('button')].find(e => e.textContent.trim() === 'Start the show').click()"
    shots = []

    for land in lands:
        for name, q in cams:
            for w in waits:
                tag = name if len(waits) == 1 else f"{name}-{w}s"
                url = (f"http://127.0.0.1:18741/?notest&quality=high&nohud&seed=7&opening=off&look=new&world={world}"
                       f"&vista={land}&{q}{extra}")
                shots.append({"url": url, "out": f"{out}/{land}-{tag}.png", "wait": 5,
                              "steps": [{"js": start}, {"wait": w}]})

    os.makedirs(WORK, exist_ok=True)
    os.makedirs(out, exist_ok=True)
    webgl = "gpu" if os.environ.get("WEBGL", "gpu") == "gpu" else True
    plan = os.path.join(WORK, "plan.json")

    with open(plan, "w") as f:
        json.dump({"serve": SERVE, "serve_port": 18741, "port": 9341, "profile": os.path.join(WORK, "chrome"),
                   "width": 1600, "height": 900, "scale": 1, "webgl": webgl, "shots": shots}, f)

    # (a person at the machine leaves the browser while a render runs: the machine crashed when both ran, 2026-12-15)
    print(f"shots: waiting for the GPU, then rendering {len(shots)} stills: please leave the browser alone until done",
          flush=True)
    console = os.path.join(out, "console.log")

    # (no earlier run's console taken for this one's)
    if os.path.exists(console):
        os.remove(console)

    try:
        subprocess.run(["nice", "-n", "19", "python3", os.path.join(os.path.dirname(__file__), "console.py"), plan],
                       check=True, stdout=subprocess.DEVNULL, env={**os.environ, "CONSOLE": console})
    finally:
        print("shots: done, the browser is free again", flush=True)

        # (a shader that does not compile draws nothing; say so, with the compiler's own lines, a failed run too)
        if os.path.exists(console):
            with open(console, errors="replace") as f:
                errors = [line.strip() for line in f if "Shader Error" in line or "ERROR: 0:" in line]

            for line in errors[:12]:
                print("shots: console:", line[:300])

            print(f"shots: {len(errors)} shader error lines in {console}")

    for land in lands if len(cams) == len(CAMS) and len(waits) == 1 else []:
        sheet = Image.new("RGB", (1920, 540))

        for i, (name, _) in enumerate(cams):
            im = Image.open(f"{out}/{land}-{name}.png").convert("RGB").resize((480, 270))
            ImageDraw.Draw(im).text((6, 4), name, fill=(255, 255, 0))
            sheet.paste(im, ((i % 4) * 480, (i // 4) * 270))

        sheet.save(f"{out}/sheet-{land}.jpg", quality=88)
        print("sheet", f"{out}/sheet-{land}.jpg")


if __name__ == "__main__":
    main()
