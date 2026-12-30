#!/usr/bin/env python3
"""Build the per-model runtime assets consumed by the Android app.

Input:  build/firmware/{o66,p67,q66}.bin  (downloaded by fetch_firmware.py)
Output: app/src/main/assets/band/<model>/
          vela_ap.bin        AP firmware passed to QEMU with -kernel
          nor.img            16 MiB NOR with factory identity + prebound /nv or /mode props
          nand_prefix.img    first NAND pages (prebound /data for o66)
          pack.version       stamp used by the app to reuse/refresh runtime files

All profiles are prebound and boot directly to the watch face.

The layout matches qemu-miwear's emu/mknor.py and emu/mknand.py (GPL-2.0+).
The NAND tail is not stored: the patched core treats bytes past the end of
the image as erased 0xFF and extends the backing file only when the guest
writes there. Firmware images stay out of git (see .gitignore).
"""
import argparse
import hashlib
import io
import json
import pathlib
import struct
import sys
import zipfile

from zbd_face import install_face

ROOT = pathlib.Path(__file__).resolve().parent.parent

PAGE = 2048
OOB = 64
PPB = 64
BLOCKS = 4096
FLASH_SIZE = 0x1000000

# Identity follows app/src/main/java/com/zbd/bandemu/BandModel.kt.
MODELS = {
    "o66": {
        "version": "3.1.33",
        "factory": "raw",
        "nor_offset": 16368 * 512,
        "did": "150300010",
        "psn": "QEMU10BAND000001",
        "mac": "02:00:00:10:00:00",
        "nand": "system",
    },
    "p67": {
        "version": "3.101.043",
        "factory": "littlefs",
        "nor_offset": 32512 * 512,
        "did": "1000000010",
        "psn": "QEMU10P00000001",
        "mac": "02:00:00:10:00:01",
        "nand": "resource",
        "resource": "vela_resource.bin",
        "app_nv_offset": 32256 * 512,   # /dev/mode, mounted /mode
    },
    "q66": {
        "version": "4.100.139",
        "factory": "littlefs",
        "nor_offset": 32256 * 512,
        "did": "1000000011",
        "psn": "QEMU11NFC000001",
        "mac": "02:00:00:11:00:01",
        "nand": "resource",
        "resource": "vela_resource.bin",
        "app_nv_offset": 32512 * 512,   # /dev/nv, mounted /nv
    },
}

PACK_FORMAT = 4
PREBOUND_KEY = "0123456789abcdef0123456789abcdef"
PREBOUND_COMPANION = "C0:FF:EE:00:00:01"
O66_DATA_FIRST_PAGE = 65536


def crc_zero_init(data: bytes) -> int:
    """Reflected CRC-32 (poly 0xEDB88320), init 0, no final XOR."""
    c = 0
    for byte in data:
        c ^= byte
        for _ in range(8):
            c = (c >> 1) ^ 0xEDB88320 if c & 1 else c >> 1
    return c


def prebound_props():
    mac = "".join(reversed(PREBOUND_COMPANION.lower().split(":")))
    return [
        ("persist.setup_wizard", "1"),
        ("persist.miwear_companion_device_type", "0"),
        ("persist.miwear_companion_device_mac", mac),
        ("persist.miwear_token_key", PREBOUND_KEY),
        ("persist.miwear_beacon_key", PREBOUND_KEY),
        ("persist.miwear_ir_key", PREBOUND_KEY),
        ("persist.miwear_user_id", b"1000000001".hex()),
        ("persist.locale", "en_US"),
        ("persist.selected_local", "en_US"),
    ]


def littlefs_files(files, name_max=32, block_size=8192, block_count=16, io_size=512,
                   disk_version=0x00020001):
    try:
        import littlefs
    except ImportError:
        sys.exit("package_runtime.py needs littlefs-python: pip install littlefs-python==0.19.0")
    fs = littlefs.LittleFS(
        block_size=block_size, block_count=block_count, read_size=io_size, prog_size=io_size,
        name_max=name_max, disk_version=disk_version,
    )
    for name, text in files.items():
        with fs.open(name, "w") as f:
            f.write(text)
    return bytes(fs.context.buffer)


def littlefs_image(props):
    text = "".join(f"{k}={v}\n" for k, v in props)
    return littlefs_files(
        {"/factory.prop": text, "/factory.prop.bkup": text}, name_max=32
    )


def app_nv_image():
    text = "".join(f"{k}={v}\n" for k, v in prebound_props())
    return littlefs_files(
        {"/app_nv.prop": text, "/app_nv.prop.bkup": text}, name_max=96
    )


def raw_factory_record(meta):
    record = bytearray(b"\xff" * 8192)
    raw = bytearray(b"\xff" * 1292)

    def put(offset, length, value: bytes):
        padded = value + b"\0" * (length - len(value))
        raw[offset:offset + length] = padded

    put(0x8A, 6, bytes.fromhex(meta["mac"].replace(":", "")))
    put(0x92, 9, meta["did"].encode())
    put(0x14F, 24, meta["psn"].encode())
    raw[0:2] = struct.pack("<H", 0x9A55)
    raw[4:8] = struct.pack("<I", crc_zero_init(bytes(raw[12:1291])))
    record[:len(raw)] = raw
    return bytes(record)


def make_nor(meta):
    image = bytearray(b"\xff" * FLASH_SIZE)
    offset = meta["nor_offset"]
    if meta["factory"] == "raw":
        blob = raw_factory_record(meta)
    else:
        props = [
            ("ro.factory.did", meta["did"]),
            ("ro.factory.psn", meta["psn"]),
            ("ro.factory.mac_bt", meta["mac"].upper()),
        ]
        blob = littlefs_image(props)
    image[offset:offset + len(blob)] = blob
    nv_offset = meta.get("app_nv_offset")
    if nv_offset is not None:
        nv = app_nv_image()
        image[nv_offset:nv_offset + len(nv)] = nv
    return bytes(image)


def face_rom(zf, name, model):
    rom = bytearray(zf.read(name))
    install_face(rom, model)
    return io.BytesIO(rom)


def write_resource_nand(zf: zipfile.ZipFile, resource_name: str, out, model):
    with face_rom(zf, resource_name, model) as src:
        pages = 0
        while True:
            chunk = src.read(PAGE)
            if not chunk:
                break
            if len(chunk) < PAGE:
                chunk = chunk.ljust(PAGE, b"\xff")
            out.write(chunk)
            out.write(b"\xff" * OOB)
            pages += 1
    return pages


# ---- YAFFS2 /system for Band 9/10 (same layout as qemu-miwear emu/mknand.py) ----
YAFFS_TAGS = 16
YAFFS_DATA = PAGE - YAFFS_TAGS
YAFFS_FIRST_SEQ = 0x1001
YAFFS_FIRST_OBJ = 257
YAFFS_ROOT = 1
YAFFS_TYPE_FILE = 1
YAFFS_EXTRA_HEADER = 0x80000000
YAFFS_TYPE_SHIFT = 28
YAFFS_FILE_MODE = 0o644
YAFFS_TIME = 946684800


def yaffs_header(parent, name, size):
    h = bytearray(b"\xff" * YAFFS_DATA)
    raw = name.encode()
    if len(raw) > 255:
        sys.exit(f"file name too long: {name}")
    struct.pack_into("<II", h, 0, YAFFS_TYPE_FILE, parent)
    h[10:266] = raw.ljust(256, b"\0")
    struct.pack_into("<6I", h, 268, YAFFS_FILE_MODE, 0, 0, YAFFS_TIME, YAFFS_TIME, YAFFS_TIME)
    struct.pack_into("<II", h, 292, size & 0xFFFFFFFF, 0xFFFFFFFF)
    struct.pack_into("<7I", h, 460, 0, YAFFS_TIME, 0, YAFFS_TIME, 0, YAFFS_TIME, 0)
    struct.pack_into("<I", h, 488, 0)
    struct.pack_into("<I", h, 496, size >> 32)
    struct.pack_into("<II", h, 504, 0, 0)
    return bytes(h)


def write_system_nand(zf: zipfile.ZipFile, out):
    if "ota.json" not in zf.namelist():
        sys.exit("firmware package has no ota.json")
    ota = json.loads(zf.read("ota.json"))
    names = [
        sec["location_path"]
        for sec in ota.get("sections", [])
        if sec.get("section_type") == "main_res" and sec.get("location_path") in zf.namelist()
    ]
    if not names:
        sys.exit("ota.json has no main_res files in the package")
    page_index = 0

    def emit(oid, cid, nbytes, data):
        nonlocal page_index
        seq = YAFFS_FIRST_SEQ + page_index // PPB
        out.write(data.ljust(YAFFS_DATA, b"\xff"))
        out.write(struct.pack("<IIII", seq, oid, cid, nbytes))
        out.write(b"\xff" * OOB)
        page_index += 1

    for i, name in enumerate(names):
        oid = YAFFS_FIRST_OBJ + i
        size = zf.getinfo(name).file_size
        emit(oid | (YAFFS_TYPE_FILE << YAFFS_TYPE_SHIFT), YAFFS_EXTRA_HEADER | YAFFS_ROOT,
             size & 0xFFFFFFFF, yaffs_header(YAFFS_ROOT, name, size))
        with (face_rom(zf, name, "o66") if name == "watchface.bin" else zf.open(name)) as src:
            cid = 1
            while True:
                data = src.read(YAFFS_DATA)
                if not data:
                    break
                emit(oid, cid, len(data), data)
                cid += 1
    return page_index, names


# ---- UnQLite hash store (/data/persist.db) + YAFFS2 /data for o66 ----
UNQLITE_PAGE = 4096
PERSIST_DB_SIZE = UNQLITE_PAGE * 3


def unqlite_djb2(data: bytes) -> int:
    h = 5381
    for byte in data:
        h = ((h * 33) + byte) & 0xFFFFFFFF
    return h


def prebound_persist_db():
    db = bytearray(b"\0" * PERSIST_DB_SIZE)
    # Page 0: UnQLite database header.
    page = bytearray(UNQLITE_PAGE)
    page[0:7] = b"unqlite"
    struct.pack_into(">I", page, 7, 0xDB7C2712)
    struct.pack_into(">I", page, 11, 0x277F0004)
    struct.pack_into(">I", page, 15, 512)
    struct.pack_into(">I", page, 19, UNQLITE_PAGE)
    struct.pack_into(">H", page, 23, 4)
    page[25:29] = b"hash"
    db[0:UNQLITE_PAGE] = page
    # Page 1: linear-hash header, bucket 0 -> page 2.
    page = bytearray(UNQLITE_PAGE)
    struct.pack_into(">I", page, 0, 0xFA782DCB)
    struct.pack_into(">I", page, 4, unqlite_djb2(b"chm@symisc"))
    struct.pack_into(">Q", page, 24, 1)   # max_split_bucket
    struct.pack_into(">I", page, 40, 1)   # bucket map records
    struct.pack_into(">QQ", page, 44, 0, 2)
    db[UNQLITE_PAGE:2 * UNQLITE_PAGE] = page
    # Page 2: prebound records (same defaults as a fresh boot plus bind state).
    records = [
        ("persist.bluetooth.log.changed", "0"),
        ("persist.dnd_rule.timer_rule.id", "1"),
        ("persist.dnd_rule.fast_rule.id", "2"),
        ("persist.dnd_rule.sleep_rule.id", "3"),
        ("persist.dnd_rule.snap_rule.id", "4"),
        ("persist.reply_sms", "true"),
        ("persist.replace_widget", "true"),
        ("persist.vibration_disable", "false"),
        ("persist.downkey.pkgname", "com.xiaomi.miwear.sports"),
        ("persist.screen.touch_double_click", "1"),
    ] + prebound_props()
    page = bytearray(UNQLITE_PAGE)
    pos = 12
    head = 0
    for key, value in records:
        kb = key.encode() + b"\0"
        vb = value.encode() + b"\0"
        cell = struct.pack(">IIQHQ", unqlite_djb2(kb), len(kb), len(vb), head, 0)
        cell_off = pos
        page[pos:pos + len(cell)] = cell
        pos += len(cell)
        page[pos:pos + len(kb)] = kb
        pos += len(kb)
        page[pos:pos + len(vb)] = vb
        pos += len(vb)
        head = cell_off
    struct.pack_into(">HH", page, pos, 0, UNQLITE_PAGE - pos)
    struct.pack_into(">HH", page, 0, head, pos)
    db[2 * UNQLITE_PAGE:3 * UNQLITE_PAGE] = page
    return bytes(db)


def append_prebound_data(out):
    page_bytes = PAGE + OOB
    target = O66_DATA_FIRST_PAGE * page_bytes
    if out.tell() > target:
        sys.exit(f"o66 system image overlaps /data at page {O66_DATA_FIRST_PAGE}")
    if out.tell() < target:
        remaining = target - out.tell()
        chunk = b"\xff" * (1 << 20)
        while remaining > 0:
            n = min(remaining, len(chunk))
            out.write(chunk[:n])
            remaining -= n
    db = prebound_persist_db()
    obj_id = YAFFS_FIRST_OBJ
    page_index = O66_DATA_FIRST_PAGE
    chunks = [(obj_id | (1 << YAFFS_TYPE_SHIFT), YAFFS_EXTRA_HEADER | YAFFS_ROOT,
               len(db), yaffs_header(YAFFS_ROOT, "persist.db", len(db)))]
    for cid, off in enumerate(range(0, len(db), YAFFS_DATA), start=1):
        chunks.append((obj_id, cid, len(db[off:off + YAFFS_DATA]), db[off:off + YAFFS_DATA]))
    for oid, cid, nbytes, data in chunks:
        seq = YAFFS_FIRST_SEQ + (page_index - O66_DATA_FIRST_PAGE) // PPB
        out.write(data.ljust(YAFFS_DATA, b"\xff"))
        out.write(struct.pack("<IIII", seq, oid, cid, nbytes))
        out.write(b"\xff" * OOB)
        page_index += 1
    return len(chunks)


def sha256_of(path: pathlib.Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--firmware-dir", default=str(ROOT / "build" / "firmware"))
    ap.add_argument("--assets-dir", default=str(ROOT / "app" / "src" / "main" / "assets" / "band"))
    ap.add_argument("--manifest", default=str(ROOT / "tools" / "firmware-manifest.json"))
    ap.add_argument("--model", action="append", choices=list(MODELS), help="only these models")
    ap.add_argument("--no-sha256", action="store_true", help="skip firmware hash verification")
    args = ap.parse_args()

    manifest = json.loads(pathlib.Path(args.manifest).read_text()) if pathlib.Path(args.manifest).exists() else {}
    fw_dir = pathlib.Path(args.firmware_dir)
    assets_dir = pathlib.Path(args.assets_dir)
    for model in args.model or list(MODELS):
        meta = dict(MODELS[model])
        meta.update({k: manifest.get(model, {}).get(k, meta.get(k)) for k in ("version",)})
        zip_path = fw_dir / f"{model}.bin"
        if not zip_path.exists():
            sys.exit(f"missing {zip_path}; run tools/fetch_firmware.py first")
        if not args.no_sha256 and model in manifest:
            got = sha256_of(zip_path)
            want = manifest[model]["sha256"].lower()
            if got != want:
                sys.exit(f"{model}: firmware SHA-256 mismatch (got {got}, want {want})")
        target = assets_dir / model
        target.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(zip_path) as zf:
            names = zf.namelist()
            if "vela_ap.bin" not in names:
                sys.exit(f"{model}: firmware package has no vela_ap.bin")
            with zf.open("vela_ap.bin") as src, (target / "vela_ap.bin").open("wb") as dst:
                while True:
                    block = src.read(1 << 20)
                    if not block:
                        break
                    dst.write(block)
            nor = make_nor(meta)
            (target / "nor.img").write_bytes(nor)
            prefix_path = target / "nand_prefix.img"
            with prefix_path.open("wb") as out:
                if meta["nand"] == "resource":
                    pages = write_resource_nand(zf, meta["resource"], out, model)
                    detail = f"{meta['resource']} -> {pages} pages"
                else:
                    pages, files = write_system_nand(zf, out)
                    data_pages = append_prebound_data(out)
                    detail = (f"YAFFS2 {len(files)} files -> {pages} pages + "
                              f"prebound /data ({data_pages} pages)")
            stamp = f"{model}-{meta['version']}-f{PACK_FORMAT}"
            (target / "pack.version").write_text(stamp + "\n")
            mib = lambda p: p.stat().st_size / (1 << 20)
            print(f"{model}: ap={mib(target / 'vela_ap.bin'):.1f} MiB, "
                  f"nor=16.0 MiB, nand_prefix={mib(prefix_path):.1f} MiB ({detail}), "
                  f"version={stamp}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
