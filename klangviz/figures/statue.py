# Copyright (C) 2025-2026 The Klangmotor Authors (see AUTHORS.MD)
# SPDX-License-Identifier: AGPL-3.0-or-later

# Builds the desert's giant statue (KLANG-00519): a figure of its own, not one of the band's (the maintainer,
# 2026-12-17: "start from scratch ... it must not resemble skalpell and the head we had before was fully ok"; "more
# brutal", and it "needs to look like a piece of absolute mastery in stone masonry"). A heavy standing figure, its
# feet apart, a broad chest, thick arms a little off its sides with closed fists, a kilt from the belt to above the
# knees, a plain long head, a staff in its right hand. Each part of the body is the hull round a few balls; the parts
# are melted into one skin and smoothed, so it reads as carved from one block. No skeleton, no materials.
#
#   blender -b --factory-startup -P klangviz/figures/statue.py -- <pictures dir> [export[=<models dir>]] [preview]
#
# export: writes statue.glb, into the show's resources unless another folder is named. It stands 1.8 m tall, its feet
#   on the ground at the middle, facing +z (glTF's axes), its right hand at -x: the desert makes it a giant.
# preview: two pictures of it in plain light, into the pictures dir.
# It prints its measures (MEASURES): how tall it is, for the desert's FIGURE_FILE_HIGH.
import bpy, bmesh, os, sys
from mathutils import Vector

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from figure import material

args = sys.argv[sys.argv.index("--") + 1:]
OUT = args[0]
PREVIEW = "preview" in args
EXPORT = any(a == "export" or a.startswith("export=") for a in args)
MODELS = next((a[len("export="):] for a in args if a.startswith("export=")),
              os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "jsMain", "resources", "liveact", "notstrom"))

if "=" in OUT or OUT in ("export", "preview"):
    sys.exit("The first argument is the folder for the pictures; got '" + OUT + "'")

# The body's parts, each the hull round its balls: (x, y, z, radius) in metres; it faces -y, its left is +x, up is z.
# A part marked BOTH stands on either side (x mirrored); the others lie on the middle.
BOTH = True
PARTS = [
    # the head, plain and a little long, on a thick neck that runs out into the shoulders
    (False, [(0, 0.0, 1.700, 0.100), (0, -0.005, 1.625, 0.092)]),
    (False, [(0, 0.005, 1.600, 0.074), (0, 0.010, 1.490, 0.092)]),
    (BOTH, [(0.0, 0.020, 1.560, 0.060), (0.170, 0.015, 1.465, 0.066)]),
    # the chest: broad and deep, narrowing to the waist
    (False, [(0.135, -0.035, 1.350, 0.140), (-0.135, -0.035, 1.350, 0.140), (0.115, 0.045, 1.380, 0.135), (-0.115, 0.045, 1.380, 0.135),
             (0.070, -0.005, 1.120, 0.096), (-0.070, -0.005, 1.120, 0.096)]),
    (False, [(0.070, -0.005, 1.120, 0.096), (-0.070, -0.005, 1.120, 0.096), (0.080, 0.0, 0.990, 0.104), (-0.080, 0.0, 0.990, 0.104)]),
    # the belt and the kilt under it, wider toward its hem above the knees
    (False, [(0.090, 0.0, 0.985, 0.120), (-0.090, 0.0, 0.985, 0.120), (0.090, 0.0, 0.955, 0.120), (-0.090, 0.0, 0.955, 0.120)]),
    (False, [(0.090, 0.0, 0.950, 0.112), (-0.090, 0.0, 0.950, 0.112), (0.165, -0.040, 0.745, 0.075), (-0.165, -0.040, 0.745, 0.075),
             (0.160, 0.045, 0.745, 0.075), (-0.160, 0.045, 0.745, 0.075)]),
    # the shoulders and the arms, a little off the sides, down to the fists
    (BOTH, [(0.255, 0.005, 1.425, 0.100), (0.215, 0.0, 1.360, 0.090)]),
    # (its left arm hangs)
    (False, [(0.262, 0.005, 1.400, 0.086), (0.318, 0.010, 1.140, 0.066)]),
    (False, [(0.318, 0.010, 1.140, 0.070), (0.335, -0.005, 1.060, 0.072), (0.352, -0.035, 0.900, 0.050)]),
    (False, [(0.356, -0.045, 0.838, 0.062), (0.352, -0.040, 0.800, 0.056)]),
    # (its right arm is bent, the fist before the chest's side, round the staff; the maintainer, 2026-12-17: "the arm
    # holding the staff ... bent, so that the hand is at the height of the chest")
    (False, [(-0.262, 0.005, 1.400, 0.086), (-0.335, 0.030, 1.150, 0.068)]),
    (False, [(-0.335, 0.030, 1.150, 0.072), (-0.330, -0.060, 1.200, 0.070), (-0.315, -0.170, 1.285, 0.052)]),
    (False, [(-0.312, -0.200, 1.300, 0.062), (-0.312, -0.200, 1.262, 0.058)]),
    # the legs, apart, with full calves, and the feet
    (BOTH, [(0.115, 0.0, 0.900, 0.118), (0.158, -0.012, 0.560, 0.082)]),
    (BOTH, [(0.158, -0.012, 0.560, 0.084), (0.172, 0.012, 0.400, 0.088), (0.186, 0.012, 0.125, 0.056)]),
    (BOTH, [(0.186, 0.020, 0.055, 0.054), (0.196, -0.150, 0.042, 0.042), (0.180, -0.070, 0.070, 0.058)]),
]

# The right fist the staff stands in; the staff: how thick and how tall, and the open ring on its tip (how wide, how
# thick), which the low sun behind the statue shows through; how fine the one skin is (a cell's size), how
# often it is smoothed, and how many triangles the stone keeps.
FIST = (-0.312, -0.205)
STAFF_R = 0.022
STAFF_HIGH = 2.20
RING_R = 0.115
RING_THICK = 0.020
CELL = 0.011
SMOOTHED = 8
TRIANGLES = 16000


def hull(balls):
    """The hull round [balls] as a mesh object."""
    bm = bmesh.new()
    for x, y, z, r in balls:
        made = bmesh.ops.create_uvsphere(bm, u_segments=20, v_segments=12, radius=r)
        bmesh.ops.translate(bm, verts=made["verts"], vec=Vector((x, y, z)))
    found = bmesh.ops.convex_hull(bm, input=bm.verts)
    bmesh.ops.delete(bm, geom=found["geom_interior"] + found["geom_unused"], context='VERTS')
    mesh = bpy.data.meshes.new("part")
    bm.to_mesh(mesh); bm.free()
    part = bpy.data.objects.new("part", mesh)
    bpy.context.scene.collection.objects.link(part)
    return part


def join(objects, name):
    bpy.ops.object.select_all(action='DESELECT')
    for o in objects:
        o.select_set(True)
    bpy.context.view_layer.objects.active = objects[0]
    bpy.ops.object.join()
    objects[0].name = name
    return objects[0]


bpy.ops.wm.read_factory_settings(use_empty=True)
parts = []
for both, balls in PARTS:
    parts.append(hull(balls))
    if both:
        parts.append(hull([(-x, y, z, r) for x, y, z, r in balls]))
body = join(parts, "statue")

# one skin round all the parts, then smoothed: carved from one block
remesh = body.modifiers.new("one skin", 'REMESH')
remesh.mode = 'VOXEL'; remesh.voxel_size = CELL
bpy.ops.object.modifier_apply(modifier=remesh.name)
smooth = body.modifiers.new("smoothed", 'SMOOTH')
smooth.factor = 0.5; smooth.iterations = SMOOTHED
bpy.ops.object.modifier_apply(modifier=smooth.name)

# its feet on the ground
low = min(v.co.z for v in body.data.vertices)
for v in body.data.vertices:
    v.co.z -= low
tall = max(v.co.z for v in body.data.vertices)

decimate = body.modifiers.new("simplify", 'DECIMATE')
decimate.ratio = min(1.0, TRIANGLES / sum(len(p.vertices) - 2 for p in body.data.polygons))
bpy.ops.object.modifier_apply(modifier=decimate.name)

# the staff, standing on the ground through its right fist
bpy.ops.mesh.primitive_cylinder_add(vertices=12, radius=STAFF_R, depth=STAFF_HIGH, location=(FIST[0], FIST[1], STAFF_HIGH / 2))
staff = bpy.context.object
bpy.ops.mesh.primitive_torus_add(
    major_radius=RING_R, minor_radius=RING_THICK, major_segments=28, minor_segments=8,
    location=(FIST[0], FIST[1], STAFF_HIGH + RING_R - RING_THICK), rotation=(1.5708, 0, 0),
)
body = join([body, staff, bpy.context.object], "statue")
bpy.ops.object.shade_smooth()
print("MEASURES tall", round(tall, 3), "triangles", sum(len(p.vertices) - 2 for p in body.data.polygons))

if EXPORT:
    bpy.ops.object.select_all(action='DESELECT')
    body.select_set(True)
    bpy.ops.export_scene.gltf(
        filepath=os.path.join(MODELS, "statue.glb"), use_selection=True, export_materials='NONE', export_skins=False,
        export_animations=False, export_normals=True, export_texcoords=False,
    )

if PREVIEW:
    body.data.materials.append(material("stone", (0.55, 0.47, 0.38), rough=0.8))
    world = bpy.data.worlds.new("Plain"); bpy.context.scene.world = world
    world.use_nodes = True
    world.node_tree.nodes["Background"].inputs["Color"].default_value = (0.25, 0.25, 0.28, 1)
    bpy.ops.object.light_add(type='SUN', location=(-2, -4, 4))
    bpy.context.object.data.energy = 3.0
    bpy.context.object.rotation_euler = (Vector((0, 0, 1.0)) - Vector((-2, -4, 4))).to_track_quat('-Z', 'Y').to_euler()
    s = bpy.context.scene
    s.render.engine = 'CYCLES'; s.cycles.samples = 24; s.cycles.device = 'CPU'; s.cycles.use_denoising = True
    s.render.resolution_x = 500; s.render.resolution_y = 800
    for view, loc in (("front", (0, -5.2, 1.0)), ("three", (3.4, -4.0, 1.2))):
        bpy.ops.object.camera_add(location=loc)
        cam = bpy.context.object
        cam.rotation_euler = (Vector((0, 0, 1.0)) - Vector(loc)).to_track_quat('-Z', 'Y').to_euler()
        cam.data.lens = 60
        s.camera = cam
        s.render.filepath = os.path.join(OUT, "statue-" + view + ".png")
        bpy.ops.render.render(write_still=True)
print("DONE")
