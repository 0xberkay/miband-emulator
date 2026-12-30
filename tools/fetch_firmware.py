#!/usr/bin/env python3
"""Download the stock OTA packages used by the runtime pack builder.

The firmware remains the property of its manufacturer and is NOT stored in
this repository; this script only fetches public archive copies into the
git-ignored build/ directory and verifies their SHA-256.
"""
import argparse
import hashlib
import json
import pathlib
import sys
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent


def sha256_of(path: pathlib.Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1 << 20), b""):
            h.update(block)
    return h.hexdigest()


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--model", action="append", help="only these models")
    ap.add_argument("--manifest", default=str(ROOT / "tools" / "firmware-manifest.json"))
    ap.add_argument("--dest", default=str(ROOT / "build" / "firmware"))
    args = ap.parse_args()

    manifest = json.loads(pathlib.Path(args.manifest).read_text())
    dest = pathlib.Path(args.dest)
    dest.mkdir(parents=True, exist_ok=True)
    unknown = set(args.model or []) - set(manifest)
    if unknown:
        sys.exit(f"unknown model: {', '.join(sorted(unknown))} (known: {', '.join(manifest)})")
    for model in args.model or list(manifest):
        meta = manifest[model]
        target = dest / f"{model}.bin"
        want = meta["sha256"].lower()
        if target.exists() and sha256_of(target) == want:
            print(f"{model}: cached {target}")
            continue
        tmp = target.with_suffix(".bin.part")
        print(f"{model}: downloading {meta['version']} ({meta['product']}) ...")
        req = urllib.request.Request(meta["url"], headers={"User-Agent": "miband-emulator-builder"})
        with urllib.request.urlopen(req, timeout=120) as response, tmp.open("wb") as out:
            total = int(response.headers.get("Content-Length") or 0)
            done = 0
            next_pct = 0
            while True:
                block = response.read(1 << 20)
                if not block:
                    break
                out.write(block)
                done += len(block)
                if total and done * 100 // total >= next_pct + 10:
                    next_pct = done * 100 // total // 10 * 10
                    print(f"  {next_pct}% ({done // (1 << 20)} MiB)")
        got = sha256_of(tmp)
        if got != want:
            tmp.unlink(missing_ok=True)
            sys.exit(f"{model}: SHA-256 mismatch (got {got}, want {want})")
        tmp.replace(target)
        print(f"{model}: saved {target} ({target.stat().st_size // (1 << 20)} MiB)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
