# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later

# Eyes that lie in sockets of a head as figure.py makes it (KLANG-00514): for the figures whose head is not built by
# head.py (which brings its own, see head.EYES; Rune's). The maintainer, 2026-12-18: "getting the eyes of the players
# into their skulls ... The surrounding geometry need to give eyes pair of eyes a distinct shape."
#
# A character describes its left eye in numbers (see SOCKET; the right is its mirror) and names them as its
# [Figure.sockets]. A head of two shells is made one skin first (one_skin()), and the skin round the eyes is made
# fine (_refine()): the socket is cut out of the head's own faces. For each eye the head's own faces go, over the socket and a little beyond its rim, and rings take their
# place, as head.eyes() does it on its own heads: from the socket's rim through its skin (the brow's ridge, the
# hollow, the cheek's plane) down to the lids' edge, an almond on the socket's floor; a short wall back into the head,
# the lid's thickness; and the eye's own surface, rounded like the front of an eyeball, in the eyes' material. The
# socket's surface is the head's own, as it was, pressed in and drawn out: so it follows whatever head it is set in.
# All lengths in metres on a plain head, grown with the head's size and the figure's eye_size.
import bpy, bmesh, heapq, math
from mathutils import Vector
from mathutils.bvhtree import BVHTree
from mathutils.geometry import delaunay_2d_cdt

# An eye and its socket, as a character gives them for the left eye (its own values replace these). Lengths lie in
# the eye's own plane: it faces [turn] degrees outward from straight ahead; across it, toward the temple; up it.
SOCKET = dict(
    # The eye's middle: how far from the face's middle line, and how high (from the head's point).
    at=(0.034, 0.012), turn=10.0,
    # Its outline, an almond: half its length; how far the upper lid's arc rises over the line through the two
    # corners and how far the lower lid's falls below it; how many degrees the outer corner stands higher than the
    # inner one; and how pointed the corners are (0.5: round, an ellipse's ends; 1: a lens's points).
    half=0.020, upper=0.008, lower=0.006, slant=0.0, point=0.75,
    # The socket, a hollow of the face: how deep; its floor, level at that depth, and its rim, where it has run out
    # into the face: each an oval round the eye's middle, by how far it reaches toward the nose, the brow, the temple
    # and the cheek. A rim close over the floor is a steep wall; one far from it, a soft plane.
    socket=0.008, floor=(0.022, 0.009, 0.022, 0.008), rim=(0.028, 0.022, 0.036, 0.024),
    # The brow, a ridge drawn out of the face over the eye: how far it stands out; how high over the eye's middle its
    # crest runs; how thick it is (half, up and down); and how many degrees its crest rises toward the temple (below
    # zero: it falls toward the temple, and rises over the nose). None: no brow but the socket's own edge.
    brow=None,
    # The eye in it: its edge lies this far behind the lids' edge (the lid's thickness), and its middle stands this
    # far before its own edge: the front of an eyeball.
    lid=0.0012, bulge=0.003,
    # The mesh: the head's own faces go to [border] beyond the rim (toward the nose, the brow, the temple, the cheek:
    # the two eyes' must leave the face's middle line standing), and [outer] rings of the socket's own lie on the
    # head's surface there (a coarse head keeps its round by them); so many points round each ring; so many rings
    # through the socket's skin from the rim to the lids' edge, and so many over the eye to its middle.
    # Round the socket the head's own faces are first made fine: no edge longer than [grain].
    border=(0.003, 0.010, 0.010, 0.010), outer=3, around=40, rings=(8, 4), grain=0.004,
)


# Inside a socket the head's own surface is taken as its mean over a round of this radius (see _Eye.on_head).
EVEN = 0.008


def _smooth(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3.0 - 2.0 * x)


def _oval(u, v, radii):
    """Where (u, v) lies in the oval of [radii] (toward the nose, the brow, the temple, the cheek): below 1 inside."""
    nose, brow, temple, cheek = radii
    return math.hypot(u / (temple if u >= 0.0 else nose), v / (brow if v >= 0.0 else cheek))


class _Eye:
    """One eye ([side]: 1 the left, -1 the right) on a head: its plane, its outlines and its socket's surface."""

    def __init__(self, e, side, head, size, skins):
        self.e, self.size = e, size
        turn = math.radians(e["turn"])
        # out of the face, toward the temple, up
        self.ahead = Vector((side * math.sin(turn), -math.cos(turn), 0.0))
        self.across = Vector((side * math.cos(turn), math.sin(turn), 0.0))
        self.up = Vector((0.0, 0.0, 1.0))
        self.skins = skins
        x, z = head.pos.x + side * e["at"][0] * size, head.pos.z + e["at"][1] * size
        hit = self._cast(Vector((x, head.pos.y - 0.4, z)), Vector((0.0, 1.0, 0.0)))
        if hit is None:
            raise ValueError("No face where an eye should lie: %.3f across, %.3f up" % e["at"])
        self.middle = hit

    def _cast(self, origin, direction):
        best = None
        for tree in self.skins:
            loc, _, _, dist = tree.ray_cast(origin, direction, 1.0)
            if loc is not None and (best is None or dist < best[1]):
                best = (loc, dist)
        return best[0] if best else None

    def plane(self, co):
        """A point of the head in the eye's plane: across, up, and how far before the eye's middle (all in the plain
        head's lengths)."""
        d = co - self.middle
        return d.dot(self.across) / self.size, d.dot(self.up) / self.size, d.dot(self.ahead) / self.size

    def lids(self):
        """The lids' edge: the almond's points, round once, in the eye's plane."""
        e, n = self.e, self.e["around"]
        slant = math.radians(e["slant"])
        out = []
        for i in range(n):
            a = 2.0 * math.pi * i / n
            u = e["half"] * math.cos(a)
            v = (e["upper"] if math.sin(a) >= 0.0 else -e["lower"]) * abs(math.sin(a)) ** (2.0 * e["point"])
            out.append((u * math.cos(slant) - v * math.sin(slant), u * math.sin(slant) + v * math.cos(slant)))
        return out

    def rim_from(self, q):
        """Straight out of the eye's middle through [q]: the point on the socket's rim."""
        k = _oval(q[0], q[1], self.e["rim"])
        return (q[0] / k, q[1] / k)

    def shift(self, u, v):
        """How far the socket's surface stands before the head's own at (u, v): below zero in the hollow, above it on
        the brow; nothing at the rim and beyond."""
        e = self.e
        inner, outer = _oval(u, v, e["floor"]), _oval(u, v, e["rim"])
        if outer >= 1.0:
            return 0.0
        hollow = 1.0 if inner <= 1.0 else 1.0 - _smooth((1.0 - 1.0 / inner) / (1.0 / outer - 1.0 / inner))
        out = -e["socket"] * hollow
        if e["brow"]:
            high, at, thick, rise = e["brow"]
            crest = at + math.tan(math.radians(rise)) * u
            # (it runs out toward the rim, so the socket's edge stays the head's own surface)
            out += high * math.exp(-((v - crest) / thick) ** 2) * _smooth((1.0 - outer) / 0.35)
        return out

    def _depth(self, u, v):
        """How far before the eye's middle the head's surface stands at (u, v), in metres; None where there is none."""
        s = self.size
        origin = self.middle + self.across * (u * s) + self.up * (v * s) + self.ahead * 0.08
        hit = self._cast(origin, -self.ahead)
        return None if hit is None else (hit - self.middle).dot(self.ahead)

    def on_head(self, u, v, lift):
        """
        The point of the socket's surface at (u, v), [lift] before it. Inside the socket the head's own surface is
        taken evened out (the mean over a small round): a step in it, as where a skull's shell ends on the skin,
        would run through the socket as a crack; at the rim it is the head's own, so the two meet.
        """
        s = self.size
        exact = self._depth(u, v)
        if exact is None:
            raise ValueError("An eye's socket is not on the head at (%.3f, %.3f)" % (u, v))
        even = _smooth((1.0 - _oval(u, v, self.e["rim"])) / 0.3)
        depth = exact
        if even > 0.0:
            near = [exact]
            for radius, count in ((EVEN / 2.0, 6), (EVEN, 10)):
                for i in range(count):
                    a = 2.0 * math.pi * i / count
                    d = self._depth(u + radius * math.cos(a), v + radius * math.sin(a))
                    if d is not None:
                        near.append(d)
            depth = exact + (sum(near) / len(near) - exact) * even
        return (self.middle + self.across * (u * s) + self.up * (v * s)
                + self.ahead * (depth + (self.shift(u, v) + lift) * s))


def one_skin(body, back, soften=0.012, times=8):
    """
    Makes a head of two shells one: [back], the figure's own skull, a mesh not yet joined, is united with [body]'s
    skin, and nothing of it is left. What lay inside the other shell goes, and where the two crossed, the skin runs
    from the one into the other: its points within [soften] metres of that line are relaxed ([times] rounds), most on
    the line, so the two meet in a soft valley. (As two shells that only stood in each other they met in a jagged
    step, the coarser one's faces showing through the other, and a socket cut through both left open edges.)
    """
    skin = {tuple(round(c, 5) for c in v.co) for v in body.data.vertices}
    before = skin | {tuple(round(c, 5) for c in v.co) for v in back.data.vertices}
    head = body.vertex_groups["head"].index
    bpy.ops.object.select_all(action='DESELECT')
    body.select_set(True)
    bpy.context.view_layer.objects.active = body
    union = body.modifiers.new("skull", 'BOOLEAN')
    union.operation, union.solver, union.object = 'UNION', 'EXACT', back
    bpy.ops.object.modifier_apply(modifier=union.name)
    bpy.data.objects.remove(back, do_unlink=True)
    bm = bmesh.new()
    bm.from_mesh(body.data)
    # the union gives its points and faces in an order that changes from run to run: they are put in one that does
    # not (by where they lie), so the same figure is built every time
    def in_order(elements, place):
        rank = {e: i for i, e in enumerate(sorted(elements, key=place))}
        elements.sort(key=lambda e: rank[e])
        elements.index_update()

    in_order(bm.verts, lambda v: (round(v.co.z, 6), round(v.co.y, 6), round(v.co.x, 6)))
    in_order(bm.edges, lambda x: tuple(sorted(v.index for v in x.verts)))
    in_order(bm.faces, lambda f: tuple(sorted(v.index for v in f.verts)))
    seam = [v for v in bm.verts if tuple(round(c, 5) for c in v.co) not in before]
    if not seam:
        raise ValueError("The skull does not meet the skin")
    # what came from the skull, and the line where the two met, is the head's bone's alone: the union gives the
    # skull's points the weights of other points of the body (an ankle's, a hand's) and the line's points none, so
    # each is cleared and bound anew (the heads broke in the show without it, 2026-12-18)
    weights = bm.verts.layers.deform.verify()
    for v in bm.verts:
        if tuple(round(c, 5) for c in v.co) not in skin:
            v[weights].clear()
            v[weights][head] = 1.0
    # how much of the relaxing a point takes: all of it on the line, none [soften] from it
    near = {}
    ahead_of = [(0.0, v.index, v) for v in seam]
    heapq.heapify(ahead_of)
    while ahead_of:
        far, _, v = heapq.heappop(ahead_of)
        if v in near:
            continue
        near[v] = far
        for edge in v.link_edges:
            o = edge.other_vert(v)
            step = far + edge.calc_length()
            if o not in near and step < soften:
                heapq.heappush(ahead_of, (step, o.index, o))
    share = {v: _smooth(1.0 - far / soften) for v, far in near.items()}
    for f in {f for v in near for f in v.link_faces}:
        f.smooth = True
    for _ in range(times):
        moved = {}
        for v, k in share.items():
            around = [o.co for o in sorted((edge.other_vert(v) for edge in v.link_edges), key=lambda o: o.index)]
            moved[v] = v.co.lerp(sum(around, Vector()) / len(around), 0.5 * k)
        for v, co in moved.items():
            v.co = co
    bm.to_mesh(body.data)
    bm.free()
    body.data.update()


def _refine(bm, eye, reach, longest, rounds=6):
    """
    The head's skin round an eye made fine before the socket is cut out of it: every edge longer than [longest]
    metres that lies within one and a half times [reach] (an oval, see _oval) is halved, again and again, and the
    faces are made triangles; then the fine skin is relaxed, [rounds] times. (The hole for a
    socket follows the head's faces. Through faces of some centimetres its edge ran far from the socket's rim and
    jagged, and the join to the socket's fine rings was long, thin triangles that folded: creases in the cheek.)
    """
    wide = [1.5 * r for r in reach]

    def near(co):
        u, v, ahead = eye.plane(co)
        return abs(ahead) < 0.06 and _oval(u, v, wide) < 1.0

    bmesh.ops.triangulate(bm, faces=[f for f in bm.faces if len(f.verts) > 3 and any(near(v.co) for v in f.verts)])
    limit = longest * eye.size
    while True:
        long = sorted((x for x in bm.edges if x.calc_length() > limit and any(near(v.co) for v in x.verts)),
                      key=lambda x: (-x.calc_length(), x.index))
        split = False
        for x in long:
            if not x.is_valid or x.calc_length() <= limit:
                continue
            faces = [f for f in x.link_faces if len(f.verts) == 3]
            if len(faces) != len(x.link_faces):
                continue
            # only the longest edge of its faces is halved (a longer one first: else a thin face is cut into
            # thinner ones without end)
            if any(o.calc_length() > x.calc_length() for f in faces for o in f.edges):
                continue
            across = [next(v for v in f.verts if v not in x.verts) for f in faces]
            _, half = bmesh.utils.edge_split(x, x.verts[0], 0.5)
            for o in across:
                f = next(f for f in half.link_faces if o in f.verts)
                bmesh.utils.face_split(f, half, o)
            split = True
        if not split:
            break
        bm.edges.index_update()
    # the fine points lie on the coarse faces still, whose edges would show as creases: the skin is relaxed there,
    # all of it near the socket, none of it where the fine skin ends
    share = {}
    for v in bm.verts:
        u, t, ahead = eye.plane(v.co)
        k = _smooth((1.5 - _oval(u, t, reach)) / 0.4) if abs(ahead) < 0.06 else 0.0
        if k > 0.0 and v.link_edges:
            share[v] = k
    for _ in range(rounds):
        moved = {}
        for v, k in share.items():
            around = [o.co for o in sorted((edge.other_vert(v) for edge in v.link_edges), key=lambda o: o.index)]
            moved[v] = v.co.lerp(sum(around, Vector()) / len(around), 0.5 * k)
        for v, co in moved.items():
            v.co = co


def _ring_of(edges):
    """The points of [edges], which make one closed ring, in the order they run round it."""
    nxt = {}
    for edge in edges:
        a, b = edge.verts
        nxt.setdefault(a, []).append(b)
        nxt.setdefault(b, []).append(a)
    if any(len(n) != 2 for n in nxt.values()):
        raise ValueError("The hole for an eye is not one clean ring")
    # (always from the same point, the same way round: the join that follows starts there)
    first = min(nxt, key=lambda v: v.index)
    ring, before = [first], None
    while True:
        a, b = sorted(nxt[ring[-1]], key=lambda v: v.index)
        step = b if a is before else a
        before = ring[-1]
        if step is first:
            break
        ring.append(step)
    if len(ring) != len(nxt):
        raise ValueError("The hole for an eye is more than one ring")
    return ring


def _zip(a, b, round_of, face):
    """
    Triangles between two rings round an eye, [a] and [b], that run round it the same way: both are gone round by
    the angle each point stands at ([round_of]: a point's angle round the eye's middle, rising the way the rings
    run), the ring whose next point comes first giving the next triangle. (Going on by the shorter side instead ran
    away on a coarse head: one point of its few took every point of the fine ring, a lid over the whole socket.)
    """
    turn = 2.0 * math.pi
    zero = round_of(a[0])
    start = min(range(len(b)), key=lambda j: (round_of(b[j]) - zero) % turn)
    b = b[start:] + b[:start]

    def angles(ring, first):
        # each point's angle from the one before it, by the short way round (a step back is a small step back, also
        # as a ring's first: taken round the long way it stood at the ring's end, and every point after it with it)
        out, raw = [first], [round_of(v) for v in ring]
        for k in range(1, len(ring)):
            out.append(out[-1] + (raw[k] - raw[k - 1] + math.pi) % turn - math.pi)
        # (a jagged ring may step back a little: an angle never falls below the one before it)
        for k in range(1, len(out)):
            out[k] = max(out[k], out[k - 1])
        return out

    at_a, at_b = angles(a, 0.0), angles(b, (round_of(b[0]) - zero) % turn)
    i = j = 0
    while i < len(a) or j < len(b):
        next_a = (at_a[i + 1] if i + 1 < len(a) else turn) if i < len(a) else math.inf
        next_b = (at_b[j + 1] if j + 1 < len(b) else turn) if j < len(b) else math.inf
        if next_a <= next_b:
            face((a[i], a[(i + 1) % len(a)], b[j % len(b)]))
            i += 1
        else:
            face((a[i % len(a)], b[(j + 1) % len(b)], b[j]))
            j += 1


def _inside(q, outline):
    """Whether the point [q] lies inside the closed [outline] (both in the eye's plane)."""
    inside = False
    for a, b in zip(outline, outline[1:] + outline[:1]):
        if (a[1] > q[1]) != (b[1] > q[1]) and q[0] < a[0] + (q[1] - a[1]) / (b[1] - a[1]) * (b[0] - a[0]):
            inside = not inside
    return inside


def _fill(hole, ring, flat, round_of, face):
    """
    Triangles between the hole's edge and the socket's outermost ring: the two are laid flat in the eye's plane
    ([flat]: a point's place there) and the band between them is filled there, with both rings' edges kept
    (a constrained Delaunay filling). Flat, no triangle can lie over another, so none is folded on the head either,
    and of all fillings this one has the least thin triangles. (Zipped by angle, as before 2026-12-21, a few faces
    lay folded over their neighbours where the hole's edge steps back: creases and sparks in the lacquer from close,
    the maintainer: "missing triangles, not so nice like edges that become obvious when the camera gets close".)
    Where the two rings cannot be laid flat without crossing, they are zipped as before (_zip).
    """
    verts = hole + ring
    flats = [Vector(flat(v)) for v in verts]
    n, m = len(hole), len(ring)
    edges = [(i, (i + 1) % n) for i in range(n)] + [(n + i, n + (i + 1) % m) for i in range(m)]
    made, _, faces, came_from, _, _ = delaunay_2d_cdt(flats, edges, [], 0, 1e-7)
    if len(made) != len(verts) or any(len(c) != 1 for c in came_from):
        print("An eye's socket could not be laid flat and is zipped: its join may fold")
        _zip(hole, ring, round_of, face)
        return
    back = [c[0] for c in came_from]
    outer, inner = [tuple(q) for q in flats[:n]], [tuple(q) for q in flats[n:]]
    for f in sorted(tuple(back[i] for i in f) for f in faces):
        q = sum((flats[i] for i in f), Vector((0.0, 0.0))) / 3.0
        if _inside(q, outer) and not _inside(q, inner):
            face(tuple(verts[i] for i in f))


# Where a head ends and its neck begins to turn, in metres of a plain head: the head is one stiff piece from the chin
# up ([HEAD_FOOT] under the head's point); at the nape it ends higher ([NAPE]: by how much for each metre behind the
# head's point); below that its hold runs out over [THROAT], so the turn is in the throat. And below the eyes it runs
# out to the sides, between [HEAD_WIDE] (from, to) times the head's radius from its middle: the shoulders of a man
# without a neck (the drums) would go round with his head.
HEAD_FOOT = 0.085
NAPE = 0.5
THROAT = 0.050
HEAD_WIDE = (0.95, 1.35)
# The collar, where the bones' shares are evened out: how far under the head's point it reaches (metres of a plain
# head) and how far to the sides (times the head's radius), and how often each point is drawn to its neighbours.
COLLAR = (0.26, 2.6)
EVENED = 30


def hold_head(w):
    """
    Makes the head of the figure in work ([w]) one stiff piece: from the chin up its skin is the head's bone's alone,
    and under it the bone's share runs out down the throat into what it was. (The skin is made with soft joints, see
    figure.soften_weights(): the neck held up to half of a cheek. The eyes' sockets are the head's bone's alone, so on
    a turned head the sockets went ahead of the cheeks and the face sheared along their edge: folds, sparks and
    suit lines that jump, all of it unseen on a head at rest. 2026-12-22.)
    """
    body, head, hs = w.body, w.head, w.hs
    mesh = body.data
    bone = body.vertex_groups["head"].index
    near, far = (k * head.radius for k in HEAD_WIDE)
    shares, collar = {}, []
    for v in mesh.vertices:
        d = v.co - head.pos
        beside = math.hypot(d.x, d.y)
        if d.z < -COLLAR[0] * hs or d.z < 0.0 and beside > COLLAR[1] * head.radius:
            continue
        above = d.z + HEAD_FOOT * hs - NAPE * max(0.0, d.y)
        below_eyes = _smooth(-d.z / (HEAD_FOOT * hs))
        hold = _smooth(1.0 + above / (THROAT * hs)) * (1.0 - below_eyes * _smooth((beside - near) / (far - near)))
        # the others give up [hold] of what they have, and the head takes it
        total = sum(g.weight for g in v.groups) or 1.0
        own = {g.group: g.weight / total * (1.0 - hold) for g in v.groups}
        own[bone] = own.get(bone, 0.0) + 1.0 - sum(own.values())
        shares[v.index] = own
        if hold < 1.0:
            collar.append(v.index)
    # the throat and the collar: each point's shares drawn to its neighbours', again and again, so they change evenly
    # over the skin (they jumped from point to point where the skin's mesh is knotted, and a turned head tore folds
    # into the drums' collar). What the head holds whole, and the skin beyond, stays
    around = {i: [] for i in collar}
    for e in mesh.edges:
        for i, j in (e.vertices, tuple(e.vertices)[::-1]):
            if i in around:
                around[i].append(j)
    collar = [i for i in collar if around[i] and all(j in shares for j in around[i])]
    for _ in range(EVENED):
        mixed = {}
        for i in collar:
            part = 0.5 / len(around[i])
            own = {g: 0.5 * x for g, x in shares[i].items()}
            for j in around[i]:
                for g, x in shares[j].items():
                    own[g] = own.get(g, 0.0) + part * x
            mixed[i] = own
        shares.update(mixed)
    for i, own in shares.items():
        # (a point is moved by four bones at most)
        best = [(g, x) for g, x in sorted(own.items(), key=lambda s: (-s[1], s[0]))[:4] if x > 0.002]
        total = sum(x for _, x in best)
        for g in [g.group for g in mesh.vertices[i].groups]:
            body.vertex_groups[g].remove([i])
        for g, x in best:
            body.vertex_groups[g].add([i], x / total, 'REPLACE')


def set_eyes(w, p, character):
    """
    Sets the two eyes of [character] (see SOCKET) into the head of the figure in work ([w]; [p]: the figure's
    measures): the head's faces round each go, and the socket's rings and the eye take their place in the body's
    mesh, all of it the head's bone's. The head is one skin by then (a skull of its own: one_skin() first).
    """
    unknown = set(character) - set(SOCKET)
    if unknown:
        raise ValueError("No such part of an eye: " + ", ".join(sorted(unknown)))
    e = dict(SOCKET, **character)
    if e["rim"][0] + e["border"][0] >= e["at"][0]:
        raise ValueError("The eyes' sockets meet in the face's middle: the rim toward the nose has to end before it")
    size = p["eye_size"] * w.hs
    body = w.body
    bm = bmesh.new()
    bm.from_mesh(body.data)
    # the skin round both eyes is made fine first (see _refine)
    reach = [r + b for r, b in zip(e["rim"], e["border"])]
    coarse = [BVHTree.FromBMesh(bm)]
    for side in (1.0, -1.0):
        _refine(bm, _Eye(e, side, w.head, size, coarse), reach, e["grain"])
    # (the new points have their numbers from here on: the hole's ring starts by them, see _ring_of)
    bm.verts.index_update()
    # the head's surface as it is before either eye is set
    skins = [BVHTree.FromBMesh(bm)]
    weights = bm.verts.layers.deform.verify()
    bone = body.vertex_groups["head"].index
    for side in (1.0, -1.0):
        eye = _Eye(e, side, w.head, size, skins)

        def near(co):
            u, v, ahead = eye.plane(co)
            return abs(ahead) < 0.06 and _oval(u, v, reach) < 1.0

        found = {f for v in bm.verts if near(v.co) for f in v.link_faces}
        if not found:
            raise ValueError("No skin where an eye's socket should lie")
        # of those only the one piece of skin the eye lies in: what else stands near (a lock of hair over the brow)
        # stays
        first = min(found, key=lambda f: (f.calc_center_median() - eye.middle).length)
        gone, ahead_of = {first}, [first]
        while ahead_of:
            for x in ahead_of.pop().edges:
                for o in x.link_faces:
                    if o in found and o not in gone:
                        gone.add(o)
                        ahead_of.append(o)
        # the hole's edge is one ring: where it touches itself in a point, that point's faces go as well
        while True:
            edge = {x for f in gone for x in f.edges if any(o not in gone for o in x.link_faces)}
            met = {}
            for x in edge:
                for v in x.verts:
                    met[v] = met.get(v, 0) + 1
            pinched = [v for v, count in met.items() if count > 2]
            if not pinched:
                break
            for v in pinched:
                gone.update(v.link_faces)
        bmesh.ops.delete(bm, geom=list(gone), context='FACES')
        hole = _ring_of([x for x in edge if x.is_valid])
        lids = eye.lids()
        rim = [eye.rim_from(q) for q in lids]

        def turn(points):
            return sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(points, points[1:] + points[:1]))

        if turn([eye.plane(v.co)[:2] for v in hole]) * turn(lids) < 0.0:
            hole.reverse()
        def ring(points, lift):
            made = []
            for u, v in points:
                vert = bm.verts.new(eye.on_head(u, v, lift))
                vert[weights][bone] = 1.0
                made.append(vert)
            return made

        run, join = [], []

        def face(verts, lit=False, joins=False):
            f = bm.faces.new(verts)
            f.smooth = True
            f.material_index = 1 if lit else 0
            (join if joins else run).append(f)
            return f

        def band(a, b, lit=False):
            n = len(a)
            for i in range(n):
                face((a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]), lit)

        skin_rings, eye_rings = e["rings"]
        rings = [ring([(r[0] + (q[0] - r[0]) * k / skin_rings, r[1] + (q[1] - r[1]) * k / skin_rings)
                       for q, r in zip(lids, rim)], 0.0) for k in range(skin_rings + 1)]
        # beyond the rim, rings on the head's own surface, out to nearly where its faces went
        beyond = [ring([(r[0] * (1.0 + part * (_oval(r[0], r[1], e["rim"]) / _oval(r[0], r[1], reach) - 1.0) * 0.8),
                         r[1] * (1.0 + part * (_oval(r[0], r[1], e["rim"]) / _oval(r[0], r[1], reach) - 1.0) * 0.8))
                        for r in rim], 0.0)
                  for part in [k / e["outer"] for k in range(e["outer"], 0, -1)]]
        sign = 1.0 if turn(lids) > 0.0 else -1.0

        def round_of(vert):
            u, v, _ = eye.plane(vert.co)
            return sign * math.atan2(v, u)

        _fill(hole, (beyond + rings)[0], lambda vert: eye.plane(vert.co)[:2], round_of,
              lambda verts: face(verts, joins=True))
        # the join's faces lie in the head's surface and face out of it: away from the head's middle (the eye's own
        # direction does not say it on the side of the head, where it runs along the skin). The filling folds none;
        # only where it had to be zipped (see _fill) may a face lie folded over its neighbour still
        for f in join:
            f.normal_update()
            if f.normal.dot(f.calc_center_median() - w.head.pos) < 0.0:
                f.normal_flip()
        for a, b in zip(beyond + rings[:1], (beyond + rings[:1])[1:]):
            band(a, b)
        for a, b in zip(rings, rings[1:]):
            band(a, b)
        # the lid's thickness, a short wall back into the head, and at its foot the eye
        lit = [ring([(q[0] * (1.0 - k / eye_rings), q[1] * (1.0 - k / eye_rings)) for q in lids],
                    e["bulge"] * (1.0 - (1.0 - k / eye_rings) ** 2) - e["lid"]) for k in range(eye_rings)]
        band(rings[-1], lit[0])
        for a, b in zip(lit, lit[1:]):
            band(a, b, lit=True)
        middle = ring([(0.0, 0.0)], e["bulge"] - e["lid"])[0]
        last = lit[-1]
        fan = [face((last[i], last[(i + 1) % len(last)], middle), lit=True) for i in range(len(last))]
        # the rings' faces all run round the same way (the lid's wall stands square to the face, so it cannot be
        # asked which way it looks): the eye's middle says which, and all of them are turned with it
        fan[0].normal_update()
        if fan[0].normal.dot(eye.ahead) < 0.0:
            for f in run:
                f.normal_flip()
    bm.to_mesh(body.data)
    bm.free()
    body.data.update()
