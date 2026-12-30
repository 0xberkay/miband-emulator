"""Fetch Alpine static development packages into WORK/{x86_64,aarch64}."""
import concurrent.futures, requests, tarfile, io, subprocess, pathlib, os, sys
os.chdir(sys.argv[1])


def load(pair):
    arch, name = pair
    idx = indices[arch]
    if name not in idx:
        raise KeyError(name)
    p = idx[name]
    fn = f'{name}-{p["V"]}.apk'
    out = pathlib.Path(arch)
    out.mkdir(exist_ok=True)
    path = out / fn
    if path.exists():
        return
    r = requests.get(f'https://dl-cdn.alpinelinux.org/alpine/v3.22/main/{arch}/{fn}', timeout=60)
    r.raise_for_status()
    path.write_bytes(r.content)
    subprocess.run(['bsdtar', '-xf', fn, '--exclude=.*', '--exclude=usr/bin', '--exclude=usr/share'],
                   cwd=out, check=True, stderr=subprocess.PIPE)


indices = {}
for arch in ['x86_64', 'aarch64']:
    b = requests.get(f'https://dl-cdn.alpinelinux.org/alpine/v3.22/main/{arch}/APKINDEX.tar.gz').content
    d = tarfile.open(fileobj=io.BytesIO(b)).extractfile('APKINDEX').read().decode()
    rows = [dict((l[0], l[2:]) for l in x.splitlines() if l) for x in d.split('\n\n') if x.strip()]
    indices[arch] = {r['P']: r for r in rows}
names = 'musl-dev linux-headers glib-dev glib-static libffi-dev pcre2-dev pcre2-static pixman-dev pixman-static dtc-dev zlib-dev zlib-static libucontext-dev gettext-dev gettext-static'.split()
with concurrent.futures.ThreadPoolExecutor(10) as pool:
    for f in concurrent.futures.as_completed([pool.submit(load, (a, n)) for a in indices for n in names]):
        if f.exception():
            raise f.exception()
