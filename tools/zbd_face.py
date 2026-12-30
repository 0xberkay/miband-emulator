"""Build a native Xiaomi clock face and replace the factory-selected ROMFS file."""
import re
import struct

from PIL import Image, ImageDraw, ImageFont


# Factory selection for the emulated serial numbers, display and preview sizes.
FACES = {
    "o66": (b"120917353508", (212, 520), (134, 328)),
    "p67": (b"120917390547", (336, 480), (336, 480)),
    "q66": (b"120917426545", (212, 520), (212, 520)),
}
MINT = "#54ffbd"
WHITE = "#f3f8ff"


def lettering(text, size, color):
    font = ImageFont.load_default(size=160)
    mask = Image.new("L", (160 * len(text), 220))
    ImageDraw.Draw(mask).text((0, 0), text, font=font, fill=255, stroke_width=5)
    mask = mask.crop(mask.getbbox())
    # Keep a narrow 1 centered in the same cell as the other digits.
    width = size[0] * 2 // 3 if text == "1" else size[0]
    ink = mask.resize((width, size[1]), Image.Resampling.LANCZOS)
    image = Image.new("RGBA", size, "black")
    image.paste(color, ((size[0] - width) // 2, 0), ink)
    return image


def image_block(frames):
    pixels = b"".join(frame.tobytes("raw", "BGRA") for frame in frames)
    return struct.pack("<BB2xHHI", 0, len(frames), *frames[0].size, len(pixels)) + pixels


def build_face(model, version):
    face_id, size, preview_size = FACES[model]
    width, height = size
    preview = Image.new("RGBA", size, "black")
    sections = [[] for _ in range(10)]

    def place(kind, index, x, y):
        sections[0].append(struct.pack("<Ihh8x", kind << 24 | index, x, y))

    def graphic(image, y):
        x = (width - image.width) // 2
        place(2, len(sections[2]), x, y)
        sections[2].append(image_block([image]))
        preview.paste(image, (x, y))

    def digits(w, h, color):
        cells = []
        for digit in "0123456789":
            cell = Image.new("RGBA", (w, h), "black")
            cell.paste(lettering(digit, (w - w // 8, h), color), (w // 16, 0))
            cells.append(cell)
        sections[3].append(image_block(cells))
        return len(sections[3]) - 1, cells

    def number(source, glyphs, x, y, sample):
        index, cells = glyphs
        place(7, len(sections[7]), x, y)
        # Native two-digit number, leading zero, left aligned, type-3 glyph list.
        sections[7].append(struct.pack("<HBB4xI8x", source, 2, 0x15, 3 << 24 | index))
        for digit in sample:
            preview.paste(cells[int(digit)], (x, y))
            x += cells[0].width

    pro = width > 212
    w, h = (104, 116) if pro else (79, 110)
    top = 105 if pro else 126
    graphic(lettering("ZBD", (108, 34), MINT), top - 66)
    number(0x1108, digits(w, h, WHITE), width // 2 - w, top, "10")
    number(0x1110, digits(w, h, MINT), width // 2 - w, top + h + 16, "08")
    date_y = top + 2 * h + 52
    small = digits(21, 28, WHITE)
    number(0x1218, small, width // 2 - 52, date_y, "24")
    graphic(Image.new("RGBA", (6, 6), MINT), date_y + 21)
    number(0x1210, small, width // 2 + 10, date_y, "12")

    # Main header + one style, followed by 16-byte definitions and absolute data offsets.
    face = bytearray(0xA8 + 0x58)
    struct.pack_into("<II", face, 0, 0x1234A55A, version)
    struct.pack_into("<I", face, 0x10, 0x800)
    struct.pack_into("<H", face, 0x1C, 1)
    face[0x28:0x34] = face_id
    face[0x68:0x6B] = b"ZBD"
    offset = len(face) + 16 * sum(map(len, sections))
    for kind, items in enumerate(sections):
        struct.pack_into("<II", face, 0xB0 + kind * 8, len(items), len(face))
        for index, item in enumerate(items):
            face.extend(struct.pack("<I4xII", kind << 24 | index, offset, len(item)))
            offset += len(item)
    for items in sections:
        for item in items:
            face.extend(item)
    for field in (0x20, 0xAC):
        struct.pack_into("<I", face, field, len(face))
    face.extend(image_block([preview.resize(preview_size, Image.Resampling.LANCZOS)]))
    return face


def install_face(rom, model):
    face_id = FACES[model][0]
    # The pinned ROMFS images store each resource.bin after a 32-byte inode.
    header = re.search(rb"\x5a\xa5\x34\x12.{36}" + face_id + b"\0", rom, re.DOTALL)
    if not header:
        raise ValueError(f"{model}: factory face {face_id!r} not found")
    start = header.start()
    inode = start - 32
    if (not rom.startswith(b"-rom1fs-") or inode < 512 or inode % 16
            or rom[inode + 16:start] != b"resource.bin".ljust(16, b"\0")):
        raise ValueError(f"{model}: unexpected factory face inode")
    capacity = struct.unpack_from(">I", rom, inode + 8)[0]
    version = struct.unpack_from("<I", rom, start + 4)[0]
    face = build_face(model, version)
    if len(face) > capacity or start + capacity > len(rom):
        raise ValueError(f"{model}: invalid ROMFS slot size {capacity} for {len(face)} bytes")
    # Keep the next inode in place. ROMFS checksums cover metadata, not file data.
    struct.pack_into(">II", rom, inode + 8, len(face), 0)
    checksum = -sum(struct.unpack_from(">8I", rom, inode)) & 0xffffffff
    struct.pack_into(">I", rom, inode + 12, checksum)
    rom[start:start + capacity] = face.ljust(capacity, b"\0")
