#!/usr/bin/env python3
# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later
"""The shop's shirts with the whole back wall on them: a still of the wall (the band's shadows, or its ghosts) printed
on a shirt of the wall's own colour, so the print has no edge (the maintainer, 2026-12-17: "The shirt colors could be
the back wall colors").

Usage: wall_shirts.py <wall still.png> <out dir> <file name's start, e.g. sirene-giant-slate>
Writes <start>-unisex.jpg and <start>-women.jpg (1200 x 1400) and thumbs/<start>-unisex.jpg (480 x 560), as the shop
reads them (apps/notstrom, _merch.kt). The shirts' shapes are taken from the shop's black shirts beside this file's
out dir, which must hold sirene-full-black-unisex.jpg and sirene-full-black-women.jpg.

The stills: the demo host with `shadowsonly&front=1&eyes=shadow&warm=0.2&view=front&cam=0,8.5,13&at=0,8.5,-10` at
1600 x 2000 (klangviz/ref/shots.md). Sirene's place near the lamp, her empty hands and her standing with a guitar came
from switches made for these stills only, which are not in the code (KLANG-00559 says what they did).
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

GROUND = np.array([204.0, 203.0, 199.0])
# the print's box on the shirt: its middle, its top and its width, per cut; and the part of the still it shows
PRINT = {"unisex": (600, 345, 430), "women": (600, 350, 360)}
CROP = (0.14, 0.10, 0.86, 0.985)


def shape(folder, cut):
    """The shirt's shape and its collar, from the shop's black shirt of that cut."""
    lum = np.asarray(Image.open(os.path.join(folder, f"sirene-full-black-{cut}.jpg")).convert("L")).astype(float)
    dark = Image.fromarray(((lum < 120) * 255).astype(np.uint8)).copy()
    # the print on it is light: what the ground cannot reach is the shirt
    ImageDraw.floodfill(dark, (0, 0), 128)
    shirt = np.asarray(dark) != 128
    collar = shirt & (lum > 40) & (lum < 80) & (np.arange(lum.shape[0])[:, None] < 320)

    return shirt, collar


def make(still, folder, start, cut):
    wall = Image.open(still).convert("RGB")
    w, h = wall.size
    wall = wall.crop((int(w * CROP[0]), int(h * CROP[1]), int(w * CROP[2]), int(h * CROP[3])))
    colour = np.median(np.asarray(wall).reshape(-1, 3), axis=0)

    shirt, collar = shape(folder, cut)
    middle, top, wide = PRINT[cut]
    high = int(wide * wall.height / wall.width)
    printed = np.asarray(wall.resize((wide, high), Image.LANCZOS)).astype(float)

    # the print fades into the shirt at its edges
    edge = Image.new("L", (wide, high), 0)
    soft = int(wide * 0.11)
    ImageDraw.Draw(edge).rectangle((soft, soft, wide - soft, high - soft), fill=255)
    fade = np.asarray(edge.filter(ImageFilter.GaussianBlur(soft * 0.55))).astype(float)[..., None] / 255

    out = np.empty(shirt.shape + (3,))
    out[:] = GROUND
    out[shirt] = colour
    out[collar] = colour * 0.72
    left = middle - wide // 2
    box = out[top:top + high, left:left + wide]
    inside = shirt[top:top + high, left:left + wide, None]
    out[top:top + high, left:left + wide] = np.where(inside, box * (1 - fade) + printed * fade, box)

    picture = Image.fromarray(out.clip(0, 255).astype(np.uint8))
    picture.save(os.path.join(folder, f"{start}-{cut}.jpg"), quality=88)

    if cut == "unisex":
        os.makedirs(os.path.join(folder, "thumbs"), exist_ok=True)
        picture.resize((480, 560), Image.LANCZOS).save(os.path.join(folder, "thumbs", f"{start}-{cut}.jpg"), quality=85)


def main():
    still, folder, start = sys.argv[1], sys.argv[2], sys.argv[3]

    for cut in PRINT:
        make(still, folder, start, cut)


if __name__ == "__main__":
    main()
