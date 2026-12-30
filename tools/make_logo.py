#!/usr/bin/env python3
"""Build the Mi Band Emulator logo in Blender (headless).

The mark is a minimal analog watch face: twelve hour markers arranged in a
ring, two hands set to 10:10 and an orange centre hub on a dark round badge.

Usage:
    blender -b --python tools/make_logo.py -- [--preview] [--no-render]

Outputs (unless --no-render):
    docs/assets/logo.png          1600x1600 round badge, transparent corners
    docs/assets/logo-lockup.png   3200x900  badge + wordmark, transparent
    docs/assets/logo-lockup-dark.png  same lockup with light ink for dark pages
    docs/assets/logo.blend        editable scene
"""
import math
import sys
from pathlib import Path

import bmesh
import bpy
from mathutils import Vector

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "assets"
FONT = ROOT / "app" / "src" / "main" / "res" / "font" / "barlow_semibold.ttf"

ARGS = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
PREVIEW = "--preview" in ARGS
NO_RENDER = "--no-render" in ARGS

# --- palette -----------------------------------------------------------------
BADGE = "#0E1116"     # near-black, slightly blue
INK = "#0E1116"       # wordmark on light backgrounds
WHITE = "#F4F6F9"
ORANGE = "#FF8A2A"
RING = "#2C3440"      # subtle outer track
DOT = "#0B0D11"       # centre pin

# --- geometry constants (badge radius = 5) ------------------------------------
R_BADGE = 5.0
R_RING = 4.30
R_HOUR = 3.15          # centre of the 12 hour capsules
HOUR_LEN = 0.72
HOUR_W = 0.24
HOUR_D = 0.14
HAND_HOUR = (1.80, 0.36, -0.38)   # tip, width, tail
HAND_MIN = (2.58, 0.26, -0.52)
HUB_R = 0.30
PIN_R = 0.11
CLOCK = (10, 10)       # hour, minute -> 10:10


def srgb(hex_color):
    """sRGB hex -> linear RGBA tuple for Blender inputs."""
    h = hex_color.lstrip("#")
    out = []
    for i in (0, 2, 4):
        c = int(h[i:i + 2], 16) / 255.0
        out.append(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4)
    return (*out, 1.0)


def material(name, color, roughness=0.38, specular=0.5):
    mat = bpy.data.materials.new(name)
    mat.use_nodes = True
    bsdf = next(n for n in mat.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    bsdf.inputs["Base Color"].default_value = srgb(color)
    bsdf.inputs["Roughness"].default_value = roughness
    for key in ("Specular IOR Level", "Specular"):
        if key in bsdf.inputs:
            bsdf.inputs[key].default_value = specular
            break
    mat.diffuse_color = srgb(color)
    return mat


def smooth(obj):
    for poly in obj.data.polygons:
        poly.use_smooth = True


def add_bevel(obj, width, segments=4):
    mod = obj.modifiers.new("Bevel", "BEVEL")
    mod.width = width
    mod.segments = segments
    mod.limit_method = "ANGLE"
    mod.angle_limit = math.radians(30)
    return mod


def capsule(name, length, width, depth, mat, bevel=0.05, segments=20):
    """Stadium-shaped 3D bar lying in XY, long axis along local X, centred on z."""
    r = width / 2.0
    half = max((length - width) / 2.0, 0.0)
    pts = []
    for i in range(segments + 1):
        t = -math.pi / 2 + math.pi * i / segments
        pts.append((half + r * math.cos(t), r * math.sin(t)))
    for i in range(segments + 1):
        t = math.pi / 2 + math.pi * i / segments
        pts.append((-half + r * math.cos(t), r * math.sin(t)))
    # drop the duplicated seam points (arc start/end share y=+-r but x differs)
    mesh = bpy.data.meshes.new(name)
    bm = bmesh.new()
    verts = [bm.verts.new((x, y, 0.0)) for x, y in pts]
    bm.faces.new(verts)
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    obj.data.materials.append(mat)
    solid = obj.modifiers.new("Solidify", "SOLIDIFY")
    solid.thickness = depth
    solid.offset = 0.0
    add_bevel(obj, bevel)
    smooth(obj)
    return obj


def disc(name, radius, depth, mat, z, bevel=0.06, segments=128):
    mesh = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_cone(
        bm, cap_ends=True, cap_tris=False, segments=segments,
        radius1=radius, radius2=radius, depth=depth,
    )
    bm.to_mesh(mesh)
    bm.free()
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.collection.objects.link(obj)
    obj.location = (0.0, 0.0, z)
    obj.data.materials.append(mat)
    if bevel:
        add_bevel(obj, bevel)
    smooth(obj)
    return obj


def torus(name, major, minor, mat, z):
    bpy.ops.mesh.primitive_torus_add(
        major_radius=major, minor_radius=minor,
        major_segments=160, minor_segments=24, location=(0, 0, z),
    )
    obj = bpy.context.active_object
    obj.name = name
    obj.data.materials.append(mat)
    smooth(obj)
    return obj


def radial(obj, angle_deg, offset=0.0, z=0.0):
    """Point the object's local +X outward at a clock angle (clockwise from 12)."""
    a = math.radians(angle_deg)
    obj.rotation_euler = (0.0, 0.0, math.pi / 2 - a)
    obj.location = (
        offset * math.sin(a),
        offset * math.cos(a),
        z,
    )


def build_mark():
    """Return the list of mark objects (badge, ring, hours, hands, hub)."""
    m_badge = material("Badge", BADGE, roughness=0.52, specular=0.35)
    m_white = material("White", WHITE, roughness=0.34, specular=0.5)
    m_orange = material("Orange", ORANGE, roughness=0.32, specular=0.5)
    m_ring = material("Track", "#39424F", roughness=0.45, specular=0.4)
    m_dot = material("Pin", DOT, roughness=0.40, specular=0.5)

    objs = []
    badge = disc("Badge", R_BADGE, 0.34, m_badge, z=-0.17, bevel=0.09)
    objs.append(badge)
    objs.append(torus("Track", R_RING, 0.05, m_ring, z=0.0))

    for h in range(12):
        angle = h * 30.0
        bar = capsule(f"Hour{h:02d}", HOUR_LEN, HOUR_W, HOUR_D, m_white,
                      bevel=0.07)
        radial(bar, angle, offset=R_HOUR, z=0.07)
        objs.append(bar)

    hour, minute = CLOCK
    hour_angle = (hour % 12) * 30.0 + minute * 0.5
    minute_angle = minute * 6.0

    tip, width, tail = HAND_HOUR
    h = capsule("HandHour", tip - tail, width, 0.18, m_white, bevel=0.09)
    radial(h, hour_angle, offset=(tip + tail) / 2.0, z=0.09)
    objs.append(h)

    tip, width, tail = HAND_MIN
    m = capsule("HandMinute", tip - tail, width, 0.18, m_orange, bevel=0.09)
    radial(m, minute_angle, offset=(tip + tail) / 2.0, z=0.13)
    objs.append(m)

    objs.append(disc("Hub", HUB_R, 0.28, m_orange, z=0.17, bevel=0.05))
    objs.append(disc("Pin", PIN_R, 0.10, m_dot, z=0.34, bevel=0.03))
    return objs, (hour, minute)


def setup_scene():
    for obj in list(bpy.data.objects):
        bpy.data.objects.remove(obj, do_unlink=True)
    for coll in (bpy.data.meshes, bpy.data.curves, bpy.data.materials,
                 bpy.data.lights, bpy.data.cameras):
        for block in list(coll):
            if block.users == 0:
                coll.remove(block)

    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    scene.cycles.device = "CPU"
    scene.cycles.samples = 48 if PREVIEW else 160
    scene.cycles.use_denoising = True
    scene.cycles.use_adaptive_sampling = True
    scene.render.film_transparent = True
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    scene.render.image_settings.color_depth = "8"
    scene.view_settings.view_transform = "Standard"
    scene.view_settings.look = "None"
    scene.view_settings.exposure = 0.0

    world = bpy.data.worlds.new("LogoWorld")
    world.use_nodes = True
    bg = next(n for n in world.node_tree.nodes if n.type == "BACKGROUND")
    bg.inputs["Color"].default_value = (0.55, 0.62, 0.75, 1.0)
    bg.inputs["Strength"].default_value = 0.30
    scene.world = world
    return scene


def add_area(name, loc, energy, size, color=(1, 1, 1)):
    data = bpy.data.lights.new(name, "AREA")
    data.energy = energy
    data.size = size
    data.color = color
    obj = bpy.data.objects.new(name, data)
    bpy.context.collection.objects.link(obj)
    obj.location = loc
    direction = Vector((0, 0, 0.2)) - Vector(loc)
    obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    return obj


def add_camera(name, center, ortho_scale):
    data = bpy.data.cameras.new(name)
    data.type = "ORTHO"
    data.ortho_scale = ortho_scale
    obj = bpy.data.objects.new(name, data)
    bpy.context.collection.objects.link(obj)
    obj.location = (center[0], center[1], 25.0)
    obj.rotation_euler = (0.0, 0.0, 0.0)
    return obj


def render(scene, camera, path, width, height):
    scene.camera = camera
    scene.render.resolution_x = width
    scene.render.resolution_y = height
    scene.render.resolution_percentage = 100
    scene.render.filepath = str(path)
    bpy.ops.render.render(write_still=True)
    print(f"wrote {path}")


def add_light_rig():
    add_area("Key", (-7, 8, 11), 1150, 9)
    add_area("Fill", (9, -5, 8), 300, 10, color=(0.85, 0.92, 1.0))
    add_area("Rim", (2, 9, 5), 260, 6, color=(1.0, 0.9, 0.8))


def build_wordmark():
    """MI BAND EMULATOR set in Barlow SemiBold, baseline on y=0."""
    font = bpy.data.fonts.load(str(FONT))
    m_dark = material("Ink", INK, roughness=0.5, specular=0.3)
    m_orange = material("Accent", ORANGE, roughness=0.4, specular=0.4)
    size = 3.45
    parts = []
    for text, mat in (("MI BAND", m_dark), ("EMULATOR", m_orange)):
        curve = bpy.data.curves.new(f"Text_{text}", "FONT")
        curve.body = text
        curve.font = font
        curve.size = size
        curve.align_x = "LEFT"
        curve.align_y = "BOTTOM_BASELINE"
        curve.extrude = 0.02
        curve.space_character = 1.06
        curve.bevel_depth = 0.0
        obj = bpy.data.objects.new(f"Word_{text}", curve)
        bpy.context.collection.objects.link(obj)
        obj.data.materials.append(mat)
        parts.append((obj, text))
    return parts, size


def main():
    scene = setup_scene()
    add_light_rig()

    mark, _ = build_mark()
    badge_cam = add_camera("BadgeCam", (0, 0), 10.9)

    if not NO_RENDER:
        out = OUT / ("_preview_logo.png" if PREVIEW else "logo.png")
        render(scene, badge_cam, out, 800 if PREVIEW else 1600,
               800 if PREVIEW else 1600)

    # ---- lockup: badge + wordmark ------------------------------------------
    parts, size = build_wordmark()
    bpy.context.view_layer.update()
    texts = [p for p, _ in parts]
    mi, emu = texts
    gap_words = 0.85
    emu_x = mi.location.x + mi.dimensions.x + gap_words
    emu.location.x = emu_x
    total_text_w = emu_x + emu.dimensions.x

    badge_d = 7.6
    scale = badge_d / (2.0 * R_BADGE + 0.3)   # include bevel margin
    gap = 2.4
    total_w = badge_d + gap + total_text_w
    left = -total_w / 2.0

    # badge centre
    bx = left + badge_d / 2.0
    for obj in mark:
        obj.location.x += bx
        obj.scale = (scale, scale, scale)

    # text starts right of badge, vertically centred on the badge
    tx = left + badge_d + gap
    for t in texts:
        t.location.x += tx
        t.location.y -= size * 0.36   # cap-height / 2 approximation
        t.scale = (1.0, 1.0, 1.0)
    bpy.context.view_layer.update()

    lock_scale = total_w * 1.16
    lock_cam = add_camera("LockupCam", (0, 0), lock_scale)
    if not NO_RENDER:
        out = OUT / ("_preview_locket.png" if PREVIEW else "logo-lockup.png")
        render(scene, lock_cam, out, 1600 if PREVIEW else 3200,
               450 if PREVIEW else 900)
        if not PREVIEW:
            # light-ink variant for dark backgrounds
            ink = bpy.data.materials["Ink"]
            bsdf = next(n for n in ink.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
            bsdf.inputs["Base Color"].default_value = srgb(WHITE)
            render(scene, lock_cam, OUT / "logo-lockup-dark.png", 3200, 900)

    if not NO_RENDER and not PREVIEW:
        OUT.mkdir(parents=True, exist_ok=True)
        bpy.ops.wm.save_as_mainfile(filepath=str(OUT / "logo.blend"))
        print(f"wrote {OUT / 'logo.blend'}")


if __name__ == "__main__":
    main()
