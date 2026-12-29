#!/usr/bin/env python3
"""Cuts a flat figure out of a picture in two tones on white: trace.py <picture> <foot row> <head row> <middle column>.

Prints the outlines as the live act's `StatueCut` holds them: each outline one line of `x,y` pairs, in thousandths of
the figure's height (the foot row is 0, the head row 1000; x from the middle column), first the whole figure's (black
and grey), then the lit planes' (grey). What lies below the foot row is left out. Numpy and Pillow only."""
import sys
import numpy as np
from PIL import Image

LEAST = 220  # a patch of fewer pixels is left out
NEAR = 1.6   # how far, in pixels, the straight cuts may run beside the picture's edge


def patches(mask):
    """The connected patches of `mask`, largest first."""
    left, out = mask.copy(), []
    for y, x in zip(*np.nonzero(mask)):
        if not left[y, x]:
            continue
        todo, own = [(y, x)], np.zeros_like(mask)
        left[y, x] = False
        while todo:
            cy, cx = todo.pop()
            own[cy, cx] = True
            for ny, nx in ((cy + 1, cx), (cy - 1, cx), (cy, cx + 1), (cy, cx - 1)):
                if 0 <= ny < mask.shape[0] and 0 <= nx < mask.shape[1] and left[ny, nx]:
                    left[ny, nx] = False
                    todo.append((ny, nx))
        if own.sum() >= LEAST:
            out.append(own)
    return sorted(out, key=lambda p: -p.sum())


def border(patch):
    """The patch's outer border along the pixels' edges, once round."""
    p = np.pad(patch, 1)
    follows = {}
    for y, x in zip(*np.nonzero(p)):
        for (dy, dx), a, b in (((-1, 0), (x, y), (x + 1, y)), ((0, 1), (x + 1, y), (x + 1, y + 1)),
                               ((1, 0), (x + 1, y + 1), (x, y + 1)), ((0, -1), (x, y + 1), (x, y))):
            if not p[y + dy, x + dx]:
                follows.setdefault(a, []).append(b)
    loops = []
    while follows:
        start = next(iter(follows))
        loop, at = [start], follows[start].pop()
        if not follows[start]:
            del follows[start]
        while at != start:
            loop.append(at)
            n = follows[at].pop()
            if not follows[at]:
                del follows[at]
            at = n
        loops.append(loop)
    return np.array(max(loops, key=len), float) - 1


def straight(points, near):
    """Douglas and Peucker's: the fewest of the points in a row whose straight cuts stay `near` the rest."""
    if len(points) < 3:
        return points
    a, b = points[0], points[-1]
    ab = b - a
    n = np.hypot(*ab)
    ap = points - a
    d = np.abs(ab[0] * ap[:, 1] - ab[1] * ap[:, 0]) / n if n > 0 else np.hypot(*ap.T)
    i = int(d.argmax())
    if d[i] <= near:
        return np.array([a, b])
    return np.vstack([straight(points[:i + 1], near)[:-1], straight(points[i:], near)])


def cut(patch):
    loop = border(patch)
    far = int(np.hypot(*(loop - loop[0]).T).argmax())
    return np.vstack([straight(loop[:far + 1], NEAR)[:-1], straight(np.vstack([loop[far:], loop[:1]]), NEAR)[:-1]])


sys.setrecursionlimit(10000)
name, foot, head, middle = sys.argv[1], *map(float, sys.argv[2:5])
tones = np.array(Image.open(name).convert("L"))[:int(foot)]
for title, mask in (("whole", tones < 190), ("lit", (tones >= 64) & (tones < 190))):
    print(f"# {title}")
    for patch in patches(mask):
        line = [(round((x - middle) / (foot - head) * 1000), round((foot - y) / (foot - head) * 1000)) for x, y in cut(patch)]
        print(" ".join(f"{x},{y}" for x, y in line))
