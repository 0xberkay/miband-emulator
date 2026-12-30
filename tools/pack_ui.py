#!/usr/bin/env python3
"""Prepare inputs for, and pack outputs of, tools/render_ui.py.

    tools/pack_ui.py faces ATLAS_DIR FACES_DIR   # screen artwork for the renders
    tools/pack_ui.py drawn-faces FACES_DIR       # only the faces that need no atlas
    tools/pack_ui.py pack RENDER_DIR FACES_DIR   # renders -> app resources; skips missing ones

ATLAS_DIR is bandstudio-promo/blender/tex (faces.png + faces.json).
"""
import json
import math
import shutil
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
ASSETS = ROOT / "app/src/main/assets/ui"
Image.MAX_IMAGE_PIXELS = None
ENV_PEAK = 4.0  # matches the decode in BandRenderer.kt
FACE_SIZES = {
    "band10": (424, 1040), "band10pro": (672, 960), "band11": (424, 1040), "band9pro": (672, 960),
    "watch6": (864, 1028), "watch7": (864, 1028), "watchs5": (932, 932),
}


def pro_face():
    """A 336 x 480 analogue face, drawn at 4x and reduced."""
    s, w, h = 4, 336 * 4, 480 * 4
    image = Image.new("RGB", (w, h), "black")
    draw = ImageDraw.Draw(image)
    cx, cy = w / 2, h / 2
    for i in range(60):
        a = math.radians(i * 6)
        dx, dy = math.sin(a), -math.cos(a)
        # Ticks run out to the rounded-rectangle edge of the panel.
        reach = min((w / 2 - 16 * s) / max(abs(dx), 1e-6), (h / 2 - 16 * s) / max(abs(dy), 1e-6))
        reach = min(reach, 246 * s)
        hour = i % 5 == 0
        inner = reach - (22 if hour else 10) * s
        draw.line([cx + dx * inner, cy + dy * inner, cx + dx * reach, cy + dy * reach],
                  fill="#f4f6f8" if hour else "#5d6670", width=(5 if hour else 2) * s)
    font = ImageFont.truetype(str(RES / "font/barlow_semibold.ttf"), 54 * s)
    for text, x, y in (("12", cx, 74 * s), ("6", cx, h - 74 * s), ("9", 66 * s, cy), ("3", w - 66 * s, cy)):
        draw.text((x, y), text, font=font, fill="#f4f6f8", anchor="mm")

    def hand(degrees, length, width, color, tail=0):
        a = math.radians(degrees)
        dx, dy = math.sin(a), -math.cos(a)
        p, q = (cx - dx * tail * s, cy - dy * tail * s), (cx + dx * length * s, cy + dy * length * s)
        draw.line([p, q], fill=color, width=width * s)
        for x, y in (p, q):
            r = width * s / 2
            draw.ellipse([x - r, y - r, x + r, y + r], fill=color)

    hand(304, 84, 13, "#f4f6f8")
    hand(48, 134, 9, "#f4f6f8")
    hand(180, 150, 3, "#ff6900", tail=34)
    draw.ellipse([cx - 9 * s, cy - 9 * s, cx + 9 * s, cy + 9 * s], fill="#ff6900")
    return image.resize((672, 960), Image.Resampling.LANCZOS)


def digital_face(w, h, top, bottom, accent, name):
    """Stacked hours and minutes over a date line."""
    s = 2
    image = Image.new("RGB", (w * s, h * s), "black")
    draw = ImageDraw.Draw(image)
    font = str(RES / "font/barlow_semibold.ttf")
    big = ImageFont.truetype(font, round(h * 0.40 * s))
    small = ImageFont.truetype(font, round(h * 0.075 * s))
    for text, y, color in ((top, 0.27, "#f4f6f8"), (bottom, 0.60, accent)):
        draw.text((w * s / 2, h * y * s), text, font=big, fill=color, anchor="mm")
    draw.text((w * s / 2, h * 0.86 * s), name, font=small, fill="#8d969e", anchor="mm")
    return image


def round_face(size):
    """An analogue face for the round watch, drawn at 4x and reduced."""
    s = 4
    image = Image.new("RGB", (size * s, size * s), "black")
    draw = ImageDraw.Draw(image)
    c = size * s / 2

    def ray(degrees, start, end, width, color):
        a = math.radians(degrees)
        points = [(c + math.sin(a) * d * c, c - math.cos(a) * d * c) for d in (start, end)]
        draw.line(points, fill=color, width=round(width * s))
        r = width * s / 2
        for x, y in points:
            draw.ellipse([x - r, y - r, x + r, y + r], fill=color)

    for i in range(60):
        if i % 5:
            ray(i * 6, 0.93, 0.95, 2, "#5d6670")
        else:
            ray(i * 6, 0.82, 0.95, 5, "#f4f6f8")
    font = ImageFont.truetype(str(RES / "font/barlow_semibold.ttf"), 58 * s)
    for text, dx, dy in (("12", 0, -1), ("3", 1, 0), ("6", 0, 1), ("9", -1, 0)):
        draw.text((c + dx * c * 0.66, c + dy * c * 0.66), text, font=font, fill="#f4f6f8", anchor="mm")
    ray(304, -0.02, 0.42, 13, "#f4f6f8")
    ray(48, -0.02, 0.68, 9, "#f4f6f8")
    ray(180, -0.16, 0.78, 3, "#ff6900")
    draw.ellipse([c - 11 * s, c - 11 * s, c + 11 * s, c + 11 * s], fill="#ff6900")
    return image.resize((size * 2, size * 2), Image.Resampling.LANCZOS)


def drawn_faces(out):
    """Faces that need no atlas."""
    out.mkdir(parents=True, exist_ok=True)
    pro_face().save(out / "band10pro.png")
    digital_face(336, 480, "10", "08", "#4aa8ff", "WED 30").save(out / "band9pro.png")
    digital_face(432, 514, "10", "08", "#54ffbd", "WED 30").save(out / "watch6.png")
    digital_face(432, 514, "10", "08", "#ff6900", "WED 30").save(out / "watch7.png")
    round_face(466).save(out / "watchs5.png")


def faces(atlas_dir, out):
    out.mkdir(parents=True, exist_ok=True)
    names = json.loads((atlas_dir / "faces.json").read_text())["names"]
    atlas = Image.open(atlas_dir / "faces.png").convert("RGB")
    for band, name in (("band10", "k:Pilot"), ("band11", "k:Block")):
        x, y = names[name] % 20 * 424, names[name] // 20 * 1040
        atlas.crop((x, y, x + 424, y + 1040)).resize((212, 520), Image.Resampling.BOX) \
            .resize((848, 2080), Image.Resampling.LANCZOS).save(out / f"{band}.png")
    drawn_faces(out)


def feather(image, edge=40):
    """Fade the caught shadow out before it reaches the canvas edge."""
    r, g, b, a = image.split()
    w, h = image.size
    fade = Image.new("L", image.size)
    fade.putdata([min(255, 255 * min(x, y, w - 1 - x, h - 1 - y) // edge) for y in range(h) for x in range(w)])
    return Image.merge("RGBA", (r, g, b, ImageChops.multiply(a, fade)))


def pack(renders, faces_dir):
    ASSETS.mkdir(parents=True, exist_ok=True)
    fronts = tuple(f"{name}_front" for name in FACE_SIZES)
    for name in (*fronts, "plate", "dock_body", "dock_key", "dock_power"):
        if not (renders / f"{name}.png").exists():
            continue
        image = Image.open(renders / f"{name}.png")
        if name in ("dock_body", "dock_power"):
            image = feather(image)
        image.save(ASSETS / f"{name}.webp", quality=90, method=6, alpha_quality=95)
    for name, size in FACE_SIZES.items():
        if not (renders / f"{name}.mesh").exists():
            continue
        shutil.copy(renders / f"{name}.mesh", ASSETS)
        Image.open(faces_dir / f"{name}.png").resize(size) \
            .save(ASSETS / f"{name}_face.webp", quality=90, method=6)
    for name in ("diffuse", "rubber", "metal", "glass"):
        if not (renders / f"env_{name}.npy").exists():
            continue
        env = np.sqrt(np.clip(np.load(renders / f"env_{name}.npy") / ENV_PEAK, 0, 1))
        Image.fromarray((env * 255 + .5).astype("uint8")).save(ASSETS / f"env_{name}.webp", lossless=True)
    total = sum(path.stat().st_size for path in ASSETS.iterdir())
    # Launcher icon: the turned band inside the adaptive icon's 66 of 108 dp safe zone.
    if (renders / "band11_hero.png").exists():
        icon = Image.new("RGBA", (432, 432))
        hero = Image.open(renders / "band11_hero.png")
        hero = hero.crop(hero.getbbox())
        hero.thumbnail((290, 290), Image.Resampling.LANCZOS)
        icon.alpha_composite(hero, ((432 - hero.width) // 2, (432 - hero.height) // 2))
        (RES / "drawable-nodpi").mkdir(exist_ok=True)
        icon.save(RES / "drawable-nodpi/ic_launcher_band.webp", quality=92)
    print(f"{total / 1024:.0f} KiB in {ASSETS}")


if __name__ == "__main__":
    if sys.argv[1] == "faces":
        faces(Path(sys.argv[2]), Path(sys.argv[3]))
    elif sys.argv[1] == "drawn-faces":
        drawn_faces(Path(sys.argv[2]))
    else:
        pack(Path(sys.argv[2]), Path(sys.argv[3]))
