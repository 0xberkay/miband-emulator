"""Render the app's metal UI artwork with Blender (Cycles).

    blender -b --python tools/render_ui.py -- OUT_DIR FACES_DIR [part ...]

FACES_DIR holds one PNG per entry of BANDS (screen artwork). Set UI_BANDS=watch6,watch7 to
render only some of them.
Parts: front, hero, studio, mesh, plate, dock. Use tools/pack_ui.py to build faces and to
turn the PNG output into app resources. The band is modelled in centimetres
with local +x facing the viewer, the dock in units of 10 dp.
"""
import math
import os
import struct
import sys

import bmesh
import bpy
import numpy as np
from mathutils import Vector
from mathutils.bvhtree import BVHTree

args = sys.argv[sys.argv.index("--") + 1:]
OUT, FACES = os.path.abspath(args[0]), os.path.abspath(args[1])
PARTS = args[2:] or ["front", "hero", "studio", "mesh", "plate", "dock"]
os.makedirs(OUT, exist_ok=True)

# w, h, corner of the body; w, h, corner of the lit panel; strap width; strap colour; metal
BANDS = {
    "band10": dict(body=(2.25, 4.66, 1.125), panel=(1.80, 4.415, 0.90), strap=1.98,
                   color=(0.014, 0.014, 0.016), metal=(0.80, 0.81, 0.82), rough=0.22),
    "band10pro": dict(body=(3.02, 4.16, 0.74), panel=(2.60, 3.714, 0.371), strap=2.50,
                      color=(0.030, 0.052, 0.110), metal=(0.80, 0.81, 0.82), rough=0.22),
    "band11": dict(body=(2.25, 4.66, 1.125), panel=(1.80, 4.415, 0.90), strap=1.98,
                   color=(0.86, 0.13, 0.008), metal=(0.80, 0.81, 0.82), rough=0.22),
    "band9pro": dict(body=(3.25, 4.33, 0.72), panel=(2.54, 3.63, 0.363), strap=2.35,
                     color=(0.42, 0.43, 0.45), metal=(0.80, 0.81, 0.82), rough=0.22),
    # The watches are drawn at 0.8 scale so that they fit the bands' canvas and strap loop.
    # keys: z position, width and height of the hardware buttons on the right-hand side.
    "watch6": dict(body=(3.24, 3.71, 0.88), panel=(2.70, 3.2125, 0.648), strap=2.05,
                   color=(0.014, 0.014, 0.016), metal=(0.80, 0.81, 0.82), rough=0.22,
                   keys=((0.55, 0.40, 0.62),)),
    "watch7": dict(body=(3.24, 3.71, 0.88), panel=(2.70, 3.2125, 0.648), strap=2.05,
                   color=(0.05, 0.09, 0.20), metal=(0.80, 0.81, 0.82), rough=0.22,
                   keys=((0.55, 0.40, 0.62),)),
    "watchs5": dict(body=(3.64, 3.64, 1.82), panel=(2.94, 2.94, 1.47), strap=1.72,
                    color=(0.10, 0.045, 0.018), metal=(0.80, 0.81, 0.82), rough=0.22,
                    keys=((0.72, 0.40, 0.46), (-0.72, 0.30, 0.62))),
}
if os.environ.get("UI_BANDS"):
    BANDS = {key: BANDS[key] for key in os.environ["UI_BANDS"].split(",")}
FRONT_CM = (3.9, 7.4)
TURN_CM = (5.9, 7.4)
HERO_DEG = -18
LOOP_X = -2.42


def reset(width, height, samples, transparent=True):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.engine = "CYCLES"
    prefs = bpy.context.preferences.addons["cycles"].preferences
    for kind in ("OPTIX", "CUDA", "HIP", "ONEAPI"):
        try:
            prefs.compute_device_type = kind
            prefs.get_devices()
            for device in prefs.devices:
                device.use = device.type == kind
            scene.cycles.device = "GPU"
            break
        except TypeError:
            continue
    scene.cycles.samples = samples
    scene.cycles.use_denoising = True
    scene.render.film_transparent = transparent
    scene.render.resolution_x, scene.render.resolution_y = width, height
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA" if transparent else "RGB"
    scene.view_settings.view_transform = "Standard"
    return scene


def principled(name):
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    tree = material.node_tree
    return material, tree, next(n for n in tree.nodes if n.type == "BSDF_PRINCIPLED")


def solid(name, color, rough, metal=0.0, **extra):
    material, _, p = principled(name)
    p.inputs["Base Color"].default_value = (*color, 1)
    p.inputs["Roughness"].default_value = rough
    p.inputs["Metallic"].default_value = metal
    for key, value in extra.items():
        p.inputs[key.replace("_", " ")].default_value = value
    return material


def brushed(name, color, rough, scale, depth, radial=False, distance=0.01):
    """Metal with fine machining lines along x, or spun around z."""
    material, tree, p = principled(name)
    n, link = tree.nodes, tree.links.new
    p.inputs["Metallic"].default_value = 1
    p.inputs["Anisotropic"].default_value = 0.75
    coords = n.new("ShaderNodeTexCoord")
    if radial:
        length = n.new("ShaderNodeVectorMath")
        length.operation = "LENGTH"
        link(coords.outputs["Object"], length.inputs[0])
        vector = n.new("ShaderNodeCombineXYZ")
        link(length.outputs["Value"], vector.inputs[1])
        source = vector.outputs[0]
        tangent = n.new("ShaderNodeTangent")
        tangent.direction_type, tangent.axis = "RADIAL", "Z"
        link(tangent.outputs[0], p.inputs["Tangent"])
    else:
        source = coords.outputs["Object"]
    mapping = n.new("ShaderNodeMapping")
    mapping.inputs["Scale"].default_value = scale
    link(source, mapping.inputs[0])
    noise = n.new("ShaderNodeTexNoise")
    noise.inputs["Scale"].default_value = 1
    noise.inputs["Detail"].default_value = 5
    link(mapping.outputs[0], noise.inputs["Vector"])
    ramp = n.new("ShaderNodeMapRange")
    ramp.inputs[1].default_value, ramp.inputs[2].default_value = 0.3, 0.7
    ramp.inputs[3].default_value, ramp.inputs[4].default_value = rough - 0.07, rough + 0.07
    link(noise.outputs[0], ramp.inputs[0])
    link(ramp.outputs[0], p.inputs["Roughness"])
    shade = n.new("ShaderNodeMapRange")
    shade.inputs[1].default_value, shade.inputs[2].default_value = 0.3, 0.7
    shade.inputs[3].default_value, shade.inputs[4].default_value = 1 - depth, 1 + depth
    link(noise.outputs[0], shade.inputs[0])
    tone = n.new("ShaderNodeVectorMath")
    tone.operation = "SCALE"
    tone.inputs[0].default_value = color
    link(shade.outputs[0], tone.inputs["Scale"])
    link(tone.outputs[0], p.inputs["Base Color"])
    bump = n.new("ShaderNodeBump")
    bump.inputs["Strength"].default_value = 0.12
    bump.inputs["Distance"].default_value = distance
    link(noise.outputs[0], bump.inputs["Height"])
    link(bump.outputs[0], p.inputs["Normal"])
    return material


def rrect(w, h, r, n):
    r = min(r, w / 2, h / 2)
    points = []
    for cx, cy, quarter in ((w / 2 - r, h / 2 - r, 0), (-w / 2 + r, h / 2 - r, 1),
                            (-w / 2 + r, -h / 2 + r, 2), (w / 2 - r, -h / 2 + r, 3)):
        for i in range(n + 1):
            t = (quarter + i / n) * math.pi / 2
            points.append((cx + r * math.cos(t), cy + r * math.sin(t)))
    return points


def add(name, bm, material, parent=None):
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-5)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh = bpy.data.meshes.new(name)
    bm.to_mesh(mesh)
    bm.free()
    mesh.materials.append(material)
    for face in mesh.polygons:
        face.use_smooth = len(face.vertices) <= 4
    obj = bpy.data.objects.new(name, mesh)
    bpy.context.scene.collection.objects.link(obj)
    obj.parent = parent
    return obj


def loft(name, w, h, r, profile, material, place, parent=None, uv=None, n=48):
    """Stack rounded rectangles; profile is [(inset, height)], place maps (u, v, height) to 3D."""
    bm = bmesh.new()
    rings = []
    for inset, height in profile:
        outline = rrect(w - 2 * inset, h - 2 * inset, max(r - inset, 0.02), n)
        rings.append([bm.verts.new(place(u, v, height)) for u, v in outline])
    count = len(rings[0])
    for a, b in zip(rings, rings[1:]):
        for i in range(count):
            bm.faces.new((a[i], a[(i + 1) % count], b[(i + 1) % count], b[i]))
    bm.faces.new(rings[-1])
    bm.faces.new(rings[0][::-1])
    if uv:
        layer = bm.loops.layers.uv.new("UVMap")
        for face in bm.faces:
            for loop in face.loops:
                loop[layer].uv = (loop.vert.co.y / uv[0] + 0.5, loop.vert.co.z / uv[1] + 0.5)
    return add(name, bm, material, parent)


def area(location, target, sx, sy, energy, color=(1, 1, 1)):
    light = bpy.data.lights.new("l", "AREA")
    light.shape, light.size, light.size_y = "RECTANGLE", sx, sy
    light.energy, light.color = energy, color
    obj = bpy.data.objects.new("l", light)
    bpy.context.scene.collection.objects.link(obj)
    obj.location = location
    obj.rotation_euler = (Vector(target) - Vector(location)).to_track_quat("-Z", "Y").to_euler()
    obj.visible_camera = False


def world(low, high, axis=2):
    """Vertical studio gradient so that metal always has something to reflect."""
    w = bpy.data.worlds.new("w")
    bpy.context.scene.world = w
    w.use_nodes = True
    n, link = w.node_tree.nodes, w.node_tree.links.new
    background = next(x for x in n if x.type == "BACKGROUND")
    coords, split, ramp = n.new("ShaderNodeTexCoord"), n.new("ShaderNodeSeparateXYZ"), n.new("ShaderNodeMapRange")
    link(coords.outputs["Generated"], split.inputs[0])
    link(split.outputs[axis], ramp.inputs[0])
    ramp.inputs[1].default_value, ramp.inputs[2].default_value = -0.7, 0.7
    ramp.inputs[3].default_value, ramp.inputs[4].default_value = low, high
    link(ramp.outputs[0], background.inputs[1])
    background.inputs[0].default_value = (0.96, 0.98, 1, 1)


def camera(location, target, width, height, distance=None):
    data = bpy.data.cameras.new("c")
    obj = bpy.data.objects.new("c", data)
    bpy.context.scene.collection.objects.link(obj)
    bpy.context.scene.camera = obj
    obj.location = location
    obj.rotation_euler = (Vector(target) - Vector(location)).to_track_quat("-Z", "Y").to_euler()
    data.sensor_fit = "VERTICAL"
    if distance:
        data.sensor_height = 36
        data.lens = 36 * distance / height
        data.clip_end = 1000
    else:
        data.type = "ORTHO"
        data.ortho_scale = height
    return obj


def render(name):
    bpy.context.scene.render.filepath = f"{OUT}/{name}.png"
    bpy.ops.render.render(write_still=True)


# ---------------------------------------------------------------- the band

def screen_material(face, panel):
    material, tree, p = principled("screen")
    n, link = tree.nodes, tree.links.new
    p.inputs["Base Color"].default_value = (0.002, 0.002, 0.002, 1)
    p.inputs["Roughness"].default_value = 0.05
    p.inputs["Specular IOR Level"].default_value = 0.10
    image = n.new("ShaderNodeTexImage")
    image.image = bpy.data.images.load(face)
    image.extension = "CLIP"
    link(image.outputs[0], p.inputs["Emission Color"])
    p.inputs["Emission Strength"].default_value = 1.0
    return material


def strap_meshes(spec, parent):
    a, b = 3.2, 3.12
    half = spec["body"][1] / 2 - 0.21
    t0 = math.asin(min(half / b, 0.98))
    if "keys" in spec:
        # The short watch cases meet the loop nearer its front; flatten it so the strap stays
        # behind the glass.
        a = (-0.07 - LOOP_X) / math.cos(t0)
    rubber, tree, p = principled("strap")
    p.inputs["Base Color"].default_value = (*spec["color"], 1)
    p.inputs["Roughness"].default_value = 0.48
    noise, bump = tree.nodes.new("ShaderNodeTexNoise"), tree.nodes.new("ShaderNodeBump")
    noise.inputs["Scale"].default_value = 60
    bump.inputs["Strength"].default_value, bump.inputs["Distance"].default_value = 0.05, 0.02
    coords = tree.nodes.new("ShaderNodeTexCoord")
    tree.links.new(coords.outputs["Object"], noise.inputs["Vector"])
    tree.links.new(noise.outputs[0], bump.inputs["Height"])
    tree.links.new(bump.outputs[0], p.inputs["Normal"])

    def smooth(x):
        x = max(0, min(1, x))
        return x * x * (3 - 2 * x)

    def point(s):
        t = t0 + (2 * math.pi - 2 * t0) * s
        normal = Vector((math.cos(t) / a, 0, math.sin(t) / b)).normalized()
        return Vector((LOOP_X + a * math.cos(t), 0, b * math.sin(t))), normal

    bm, rings, section = bmesh.new(), [], rrect(1, 1, 0.42, 8)
    for i in range(221):
        s = i / 220
        position, normal = point(s)
        edge = min(s, 1 - s)
        width = spec["strap"] * (1 - 0.18 * smooth(edge / 0.22))
        thick = 0.34 - 0.14 * smooth(edge / 0.10)
        rings.append([bm.verts.new(position + normal * (v * thick) + Vector((0, u * width, 0))) for u, v in section])
    # Run both ends on behind the case so no cut face shows beside its round corners.
    for index, end in ((0, 0), (len(rings), 1)):
        position, normal = point(end)
        tucked = Vector((position.x - 0.12, 0, position.z * 0.55))
        rings.insert(index, [bm.verts.new(tucked + normal * (v * 0.34) + Vector((0, u * spec["strap"] * 0.72, 0)))
                             for u, v in section])
    count = len(section)
    for r0, r1 in zip(rings, rings[1:]):
        for i in range(count):
            bm.faces.new((r0[i], r0[(i + 1) % count], r1[(i + 1) % count], r1[i]))
    bm.faces.new(rings[0])
    bm.faces.new(rings[-1])
    add("strap", bm, rubber, parent)
    # Adjustment holes, as thin dark discs on the outer face.
    bm = bmesh.new()
    for i in range(10):
        position, normal = point(.86 - .028 * i)
        side = Vector((0, 1, 0))
        up = normal.cross(side)
        ring = [bm.verts.new(position + normal * .104 + side * (.085 * math.cos(j / 9 * math.pi)) +
                             up * (.123 * math.sin(j / 9 * math.pi))) for j in range(18)]
        bm.faces.new(ring if (ring[1].co - ring[0].co).cross(ring[5].co - ring[0].co).dot(normal) > 0
                     else ring[::-1])
    mesh = bpy.data.meshes.new("dark")
    bm.to_mesh(mesh)
    bm.free()
    mesh.materials.append(solid("hole", (.004, .004, .004), .6))
    holes = bpy.data.objects.new("dark", mesh)
    bpy.context.scene.collection.objects.link(holes)
    holes.parent = parent


def band(key):
    spec = BANDS[key]
    w, h, r = spec["body"]
    root = bpy.data.objects.new(key, None)
    bpy.context.scene.collection.objects.link(root)
    metal = solid("alu", spec["metal"], spec["rough"], 1.0, Anisotropic=0.4)

    def place(u, v, height):
        return height, u, v

    loft("body", w, h, r,
         [(.42, -.60), (.22, -.585), (.08, -.50), (.015, -.36), (0, -.2), (0, .14), (.012, .22),
          (.045, .29), (.09, .325), (.115, .33), (.13, .31), (.13, .2)], metal, place, root)
    loft("glass", w, h, r, [(.132, .2), (.132, .315), (.142, .345), (.17, .372), (.22, .392), (.30, .402)],
         screen_material(f"{FACES}/{key}.png", spec["panel"]), place, root, uv=spec["panel"][:2])
    black = solid("dark", (.004, .004, .004), .3)
    loft("dark", 1.5, 1.9, .75, [(0, -.59), (0, -.62), (.05, -.64), (.12, -.645)], black, place, root, n=16)
    for z, thick, tall in spec.get("keys", ()):
        # The case edge curves away from the widest point on a round watch.
        edge = w / 2 if r < w / 2 else math.sqrt(max(0, (w / 2) ** 2 - z * z))
        loft("body", thick, tall, min(thick, tall) / 2,
             [(0, -.25), (0, .10), (.02, .14), (.06, .16)], metal,
             lambda u, v, height, z=z, edge=edge: (u - .03, edge + height, z + v), root, n=12)
    strap_meshes(spec, root)
    return root


def studio():
    world(0.12, 0.75)
    target = (0, 0, 0)
    area((10, -22, 14), target, 9, 26, 2600, (1, .98, .95))
    area((8, 24, 4), target, 4, 30, 2200, (.93, .97, 1))
    area((2, 0, 34), target, 20, 12, 1300)
    area((-16, -14, 6), (LOOP_X, 0, 0), 6, 24, 1500)


def band_scene(key, cm, px_high, samples):
    scene = reset(round(px_high * cm[0] / cm[1] / 2) * 2, px_high, samples)
    root = band(key)
    # Pivot on the loop's axis so turning shows the side of the case.
    pivot = bpy.data.objects.new("pivot", None)
    scene.collection.objects.link(pivot)
    pivot.location = root.location = (LOOP_X, 0, 0)
    root.parent = pivot
    root.location = (-LOOP_X, 0, 0)
    studio()
    camera((34.4, 0, 0), (0, 0, 0), *cm, distance=34.0)
    return scene, pivot


def do_front():
    for key in BANDS:
        band_scene(key, FRONT_CM, 1600, 256)
        # The app draws the live framebuffer here, so leave the glass dark.
        glass = next(n for n in bpy.data.materials["screen"].node_tree.nodes if n.type == "BSDF_PRINCIPLED")
        glass.inputs["Emission Strength"].default_value = 0
        render(f"{key}_front")


def do_hero():
    """A turned pose, used for the launcher icon."""
    for key in BANDS:
        _, pivot = band_scene(key, TURN_CM, 1600, 256)
        pivot.rotation_euler = (0, 0, math.radians(HERO_DEG))
        render(f"{key}_hero")


def do_studio():
    """Reflection maps of the light rig for the app's real-time band (BandRenderer.kt).

    Octahedral maps, square-root encoded with a peak of ENV_PEAK: "diffuse" is the cosine-weighted
    irradiance, the others are GGX lobes for the strap, the metal and the glass.
    """
    scene = reset(512, 256, 64, transparent=False)
    studio()
    for obj in scene.objects:
        obj.visible_camera = True
    data = bpy.data.cameras.new("pano")
    pano = bpy.data.objects.new("pano", data)
    scene.collection.objects.link(pano)
    scene.camera = pano
    pano.rotation_euler = (math.pi / 2, 0, 0)
    data.type = "PANO"
    owner = data if hasattr(data, "panorama_type") else data.cycles
    owner.panorama_type = "EQUIRECTANGULAR"
    scene.render.image_settings.file_format = "OPEN_EXR"
    scene.render.filepath = f"{OUT}/studio.exr"
    bpy.ops.render.render(write_still=True)
    image = bpy.data.images.load(f"{OUT}/studio.exr")
    image.colorspace_settings.name = "Non-Color"
    env = np.array(image.pixels[:], np.float32).reshape(256, 512, 4)[:, :, :3]

    def directions(h, w):
        lat, lon = np.meshgrid((np.arange(h) + .5) / h * np.pi - np.pi / 2,
                               ((np.arange(w) + .5) / w - .5) * 2 * np.pi, indexing="ij")
        return np.stack([np.sin(lon) * np.cos(lat), np.cos(lon) * np.cos(lat), np.sin(lat)], -1), np.cos(lat)

    for name, size, rough in (("diffuse", 32, None), ("rubber", 64, .48), ("metal", 128, .22), ("glass", 128, .09)):
        step = 1 if rough == .09 else 4 if rough != .22 else 2
        source = env.reshape(256 // step, step, 512 // step, step, 3).mean((1, 3))
        light, solid_angle = directions(*source.shape[:2])
        light, solid_angle, source = light.reshape(-1, 3), solid_angle.reshape(-1), source.reshape(-1, 3)
        v, u = np.meshgrid((np.arange(size) + .5) / size * 2 - 1, (np.arange(size) + .5) / size * 2 - 1, indexing="ij")
        z = 1 - abs(u) - abs(v)
        fold = np.maximum(-z, 0)
        n = np.stack([u - np.sign(u) * fold, v - np.sign(v) * fold, z], -1).reshape(-1, 3)
        n /= np.linalg.norm(n, axis=1, keepdims=True)
        result = []
        for chunk in np.array_split(n.astype(np.float32), max(1, size * size // 512)):
            cosine = np.maximum(chunk @ light.T.astype(np.float32), 0)
            if rough is None:
                weight = cosine
            else:
                a2 = rough ** 4
                nh2 = (1 + cosine) / 2
                weight = cosine * a2 / (nh2 * (a2 - 1) + 1) ** 2
            weight = weight * solid_angle
            result.append(weight @ source / weight.sum(1, keepdims=True))
        np.save(f"{OUT}/env_{name}.npy", np.concatenate(result).reshape(size, size, 3))


def do_mesh():
    """Write each band as MESH: quantised vertices with baked ambient occlusion, plus indices.

    Little endian: int32 vertex count, int32 part count, int32 index count per part (metal,
    rubber, glass, dark); then per vertex int16 x, y, z (cm * 4000) and occlusion * 32767, int8
    normal * 127 and a pad byte; then uint16 indices.
    """
    order = ["body", "strap", "glass", "dark"]
    rays = []
    for i in range(160):
        z = math.sqrt((i + .5) / 160)
        phi, ring = i * 2.399963, math.sqrt(1 - z * z)
        rays.append(Vector((ring * math.cos(phi), ring * math.sin(phi), z)))
    for key in BANDS:
        scene = reset(64, 64, 1)
        band(key)
        objects = [o for o in scene.objects if o.type == "MESH"]
        tree_vertices, tree_faces = [], []
        for o in objects:
            base = len(tree_vertices)
            tree_vertices += [v.co.copy() for v in o.data.vertices]
            tree_faces += [[base + i for i in p.vertices] for p in o.data.polygons]
        tree = BVHTree.FromPolygons(tree_vertices, tree_faces)
        vertices, index, counts, indices = [], {}, [], []
        for part in order:
            start = len(indices)
            for o in objects:
                if o.name.split(".")[0] != part:
                    continue
                mesh = o.data
                mesh.calc_loop_triangles()
                normals = mesh.corner_normals
                for triangle in mesh.loop_triangles:
                    for corner in triangle.loops:
                        co = mesh.vertices[mesh.loops[corner].vertex_index].co
                        no = normals[corner].vector
                        packed = (tuple(round(c * 4000) for c in co), tuple(round(c * 127) for c in no))
                        if packed not in index:
                            rotation = Vector((0, 0, 1)).rotation_difference(no)
                            origin = co + no * .012
                            open_rays = 1.0
                            if part != "glass":
                                hits = sum(tree.ray_cast(origin, rotation @ d, 7)[0] is not None for d in rays)
                                open_rays = 1 - hits / len(rays)
                            index[packed] = len(vertices)
                            vertices.append(struct.pack("<4h4b", *packed[0], round(open_rays * 32767), *packed[1], 0))
                        indices.append(index[packed])
            counts.append(len(indices) - start)
        assert len(vertices) < 65536
        with open(f"{OUT}/{key}.mesh", "wb") as handle:
            handle.write(struct.pack(f"<{2 + len(counts)}i", len(vertices), len(counts), *counts))
            handle.write(b"".join(vertices))
            handle.write(struct.pack(f"<{len(indices)}H", *indices))
        print("MESH", key, len(vertices), counts)


# ---------------------------------------------------------------- the plate behind it

def do_plate():
    reset(1080, 2400, 160, transparent=False)
    metal = brushed("plate", (0.74, 0.75, 0.765), 0.36, (0.35, 26, 1), 0.035, distance=0.004)
    bm = bmesh.new()
    bm.faces.new([bm.verts.new(p) for p in ((-9, -14, 0), (9, -14, 0), (9, 14, 0), (-9, 14, 0))])
    add("plate", bm, metal)
    world(0.55, 0.80, axis=1)
    area((-5, 9, 9), (-1, 4, 0), 9, 7, 120)
    area((7, -12, 10), (2, -6, 0), 7, 6, 60)
    camera((0, 0, 30), (0, 0, 0), 10.8, 24)
    render("plate")


# ---------------------------------------------------------------- the dock

def dock_scene(w, h):
    reset(round(w * 40), round(h * 40), 256)
    world(0.10, 1.0, axis=1)
    area((-6, 10, 9), (0, 0, 0), 16, 4, 900)
    area((8, -9, 7), (0, 0, 0), 12, 2, 260)
    camera((0, 0, 30), (0, 0, 0), w, h)


def flat(u, v, height):
    return u, v, height


def catcher(z=0.0):
    bm = bmesh.new()
    bm.faces.new([bm.verts.new((x, y, z)) for x, y in ((-60, -60), (60, -60), (60, 60), (-60, 60))])
    add("floor", bm, solid("floor", (.7, .7, .7), .8)).is_shadow_catcher = True


def do_dock():
    # Body: the band's own case laid on its side, 160 x 68 dp, stretched in the middle by the app.
    dock_scene(18.4, 9.2)
    catcher()
    w, h = 16.0, 6.8
    loft("rim", w, h, h / 2, [(.10, 0), (0, .25), (0, .75), (.05, .95), (.14, 1.06), (.24, 1.09), (.33, 1.06), (.38, .95), (.38, .5)],
         solid("rim", (.80, .81, .82), .20, 1.0), flat, n=64)
    loft("glass", w, h, h / 2, [(.38, .4), (.38, .80), (.44, .88), (.56, .92), (.75, .93)],
         solid("glass", (.002, .002, .002), .12, Specular_IOR_Level=.10), flat, n=64)
    render("dock_body")

    # Sliding key: 80 x 54 dp of brushed aluminium.
    dock_scene(9.4, 6.8)
    w, h = 8.0, 5.4
    metal = brushed("key", (.82, .83, .845), .30, (.5, 24, 1), .05, distance=0.006)
    loft("key", w, h, h / 2, [(.02, 0), (0, .2), (.03, .36), (.10, .46), (.22, .50), (.40, .51)], metal, flat, n=64)
    render("dock_key")

    # Power key: spun, orange-anodised, with a shallow dish. 68 dp across.
    dock_scene(9.2, 9.2)
    catcher()
    d = 6.8
    loft("ring", d, d, d / 2, [(.10, 0), (0, .25), (0, .75), (.05, .95), (.14, 1.06), (.24, 1.09), (.33, 1.06), (.38, .95), (.38, .5)],
         solid("rim", (.80, .81, .82), .20, 1.0), flat, n=64)
    orange = brushed("power", (1.0, .15, .006), .34, (1, 16, 1), .06, radial=True, distance=0.006)
    glow = next(n for n in orange.node_tree.nodes if n.type == "BSDF_PRINCIPLED")
    glow.inputs["Emission Color"].default_value = (1, .13, 0, 1)
    glow.inputs["Emission Strength"].default_value = .35
    dish = [(.44, .4), (.44, .92), (.50, 1.02), (.60, 1.06), (.72, 1.05)]
    dish += [(.72 + (d / 2 - .74) * i / 12, 1.05 - .16 * math.sin(i / 12 * math.pi / 2)) for i in range(1, 13)]
    loft("power", d, d, d / 2, dish, orange, flat, n=64)
    render("dock_power")


for part in PARTS:
    dict(front=do_front, hero=do_hero, studio=do_studio, mesh=do_mesh, plate=do_plate, dock=do_dock)[part]()
