#!/usr/bin/env python3
"""Build the README images in docs/assets from the app's UI artwork.

Only the Python standard library and Pillow are required.
"""
from collections import deque
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
UI = ROOT / "app/src/main/assets/ui"
OUT = ROOT / "docs/assets"

# (asset name, label, display slot)
MODELS = [
    ("band9pro", "Smart Band 9 Pro"),
    ("band10", "Smart Band 9 / 10"),
    ("band10pro", "Smart Band 10 Pro"),
    ("band11", "Smart Band 11"),
    ("watch6", "REDMI Watch 6"),
    ("watch7", "REDMI Watch 7"),
    ("watchs5", "Xiaomi Watch S5"),
]


def screen_mask(front):
    """Flood fill the black glass area from the centre of the front render."""
    px = front.load()
    w, h = front.size

    def dark(x, y):
        r, g, b, a = px[x, y]
        return a > 200 and r < 28 and g < 28 and b < 28

    seed = None
    for y in (h // 2, h // 2 - 50, h // 2 + 50, h // 3, 2 * h // 3):
        for x in range(w // 2 - 1, w // 2 + 2):
            if dark(x, y):
                seed = (x, y)
                break
        if seed:
            break
    if seed is None:
        return Image.new("L", (w, h), 0)

    seen = {seed}
    queue = deque([seed])
    minx = maxx = seed[0]
    miny = maxy = seed[1]
    while queue:
        x, y = queue.popleft()
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in seen and dark(nx, ny):
                seen.add((nx, ny))
                queue.append((nx, ny))
                minx = min(minx, nx)
                maxx = max(maxx, nx)
                miny = min(miny, ny)
                maxy = max(maxy, ny)

    mask = Image.new("L", (w, h), 0)
    mp = mask.load()
    for x, y in seen:
        mp[x, y] = 255
    return mask, (minx, miny, maxx + 1, maxy + 1)


def with_face(name):
    front = Image.open(UI / f"{name}_front.webp").convert("RGBA")
    face = Image.open(UI / f"{name}_face.webp").convert("RGBA")
    mask, bbox = screen_mask(front)
    box_w = bbox[2] - bbox[0]
    box_h = bbox[3] - bbox[1]
    face = face.resize((box_w, box_h), Image.LANCZOS)
    layer = Image.new("RGBA", front.size, (0, 0, 0, 0))
    layer.paste(face, (bbox[0], bbox[1]))
    layer.putalpha(mask)
    front.alpha_composite(layer)
    return front.crop(front.getbbox())


def radial_glow(size, color, center, radius):
    w, h = size
    glow = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(glow)
    cx, cy = center
    steps = 48
    for i in range(steps, 0, -1):
        t = i / steps
        r = int(radius * t)
        alpha = int(85 * (1 - t) ** 2.2)
        d.ellipse((cx - r, cy - r * 0.62, cx + r, cy + r * 0.62), fill=color + (alpha,))
    return glow.filter(ImageFilter.GaussianBlur(40))


def hero():
    W, H = 1800, 700
    bg = Image.new("RGBA", (W, H), (8, 10, 15, 255))
    # vertical gradient
    grad = Image.new("RGBA", (W, H))
    gp = grad.load()
    for y in range(H):
        t = y / (H - 1)
        base = int(8 + 8 * t)
        for x in range(W):
            gp[x, y] = (base, base + 2, base + 7, 255)
    bg.alpha_composite(grad)
    bg.alpha_composite(radial_glow((W, H), (255, 122, 26), (W // 2, int(H * 0.46)), 760))

    devices = [with_face(name) for name, _ in MODELS]
    gap = 42
    target_h = 480
    # shrink until the whole lineup fits with a margin on both sides
    while True:
        scaled = []
        for im in devices:
            h = target_h
            w = int(im.width * h / im.height)
            scaled.append(im.resize((w, h), Image.LANCZOS))
        total = sum(im.width for im in scaled) + gap * (len(scaled) - 1)
        if total <= W - 140:
            break
        target_h -= 10

    gap = 42
    total_w = sum(im.width for im in scaled) + gap * (len(scaled) - 1)
    x = (W - total_w) // 2
    baseline = int(H * 0.86)

    for im in scaled:
        y = baseline - im.height
        # soft shadow / reflection
        shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow)
        sd.ellipse((x - 10, baseline - 18, x + im.width + 10, baseline + 16),
                   fill=(0, 0, 0, 150))
        shadow = shadow.filter(ImageFilter.GaussianBlur(14))
        bg.alpha_composite(shadow)
        bg.alpha_composite(im, (x, y))
        x += im.width + gap

    # subtle top/bottom vignette
    vignette = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    vp = vignette.load()
    for y in range(H):
        a = int(110 * max(0.0, (y / H - 0.78) / 0.22) ** 1.5)
        for x in range(W):
            vp[x, y] = (0, 0, 0, a)
    bg.alpha_composite(vignette)

    OUT.mkdir(parents=True, exist_ok=True)
    bg.convert("RGB").save(OUT / "hero.png", optimize=True)


SCREENS = [
    ("main", "Band picker"),
    ("devices", "Devices"),
    ("emulator", "Live band"),
    ("gestures", "Gestures"),
    ("sensors", "Sensors"),
]


def rounded(im, radius):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width - 1, im.height - 1), radius, fill=255)
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out


def screens():
    """Compose the real in-app screenshots in docs/assets/screens into a strip."""
    src = OUT / "screens"
    if not any((src / f"{name}.png").exists() for name, _ in SCREENS):
        return

    shot_h = 520
    gap = 30
    margin = 44
    label_h = 44
    shots = []
    for name, label in SCREENS:
        path = src / f"{name}.png"
        if not path.exists():
            continue
        im = Image.open(path).convert("RGB")
        w = int(im.width * shot_h / im.height)
        shots.append((im.resize((w, shot_h), Image.LANCZOS), label))

    W = margin * 2 + sum(im.width for im, _ in shots) + gap * (len(shots) - 1)
    H = margin + shot_h + 22 + label_h + margin
    bg = Image.new("RGBA", (W, H), (8, 10, 15, 255))
    bg.alpha_composite(radial_glow((W, H), (255, 122, 26), (W // 2, int(H * 0.45)), 620))

    try:
        font = ImageFont.truetype(
            "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 21)
    except OSError:
        font = ImageFont.load_default()

    x = margin
    for im, label in shots:
        # soft drop shadow
        shadow = Image.new("RGBA", (im.width + 36, im.height + 36), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).rounded_rectangle((18, 18, im.width + 18, im.height + 18), 24,
                                                 fill=(0, 0, 0, 170))
        shadow = shadow.filter(ImageFilter.GaussianBlur(12))
        bg.alpha_composite(shadow, (x - 18, margin - 12))

        card = rounded(im, 22)
        bg.alpha_composite(card, (x, margin))
        border = ImageDraw.Draw(bg)
        border.rounded_rectangle((x, margin, x + im.width - 1, margin + im.height - 1), 22,
                                 outline=(70, 78, 98, 255), width=2)
        draw = ImageDraw.Draw(bg)
        tw = draw.textlength(label, font=font)
        draw.text((x + (im.width - tw) / 2, margin + shot_h + 20),
                  label, font=font, fill=(230, 234, 243, 255))
        x += im.width + gap

    bg.convert("RGB").save(OUT / "screens.png", optimize=True)


if __name__ == "__main__":
    hero()
    screens()
    print("wrote docs/assets/hero.png and docs/assets/screens.png")
