#!/usr/bin/env bash
# Cross-build qemu-miwear as a static Android executable (libbandqemu.so)
# for x86_64 and/or aarch64.
#
# usage: tools/build-qemu-android.sh [--arch all|x86_64|aarch64]
#                                    [--qemu-src DIR] [--work DIR] [--jobs N]
#
# On first run this clones qemu-miwear (dp-1700-exp) into build/qemu-miwear,
# applies tools/patches/qemu-miwear-partial-nand.patch (lets NAND images end
# at the last written page; the missing tail reads as erased 0xFF), fetches
# Alpine musl static development packages, libfdt and pixman, and builds.
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
HERE="$ROOT/tools"
QEMU_SRC="$ROOT/build/qemu-miwear"
WORK="$ROOT/build/android-work"
ARCH="all"
JOBS=""
ORIG_PATH="$PATH"

while [[ $# -gt 0 ]]; do
    case "$1" in
        --arch|-a) ARCH=${2:?missing --arch}; shift 2 ;;
        --qemu-src) QEMU_SRC=${2:?missing --qemu-src}; shift 2 ;;
        --work) WORK=${2:?missing --work}; shift 2 ;;
        --jobs|-j) JOBS=${2:?missing --jobs}; shift 2 ;;
        -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
        *) echo "unknown argument: $1" >&2; exit 2 ;;
    esac
done

case "$ARCH" in all) ARCHES=(x86_64 aarch64) ;; x86_64|aarch64) ARCHES=("$ARCH") ;; *) echo "invalid --arch: $ARCH" >&2; exit 2 ;; esac
[[ -n "$JOBS" ]] || JOBS=$(nproc)

if [[ ! -d "$QEMU_SRC" ]]; then
    echo "Cloning qemu-miwear (dp-1700-exp) into $QEMU_SRC ..."
    mkdir -p "$(dirname "$QEMU_SRC")"
    git clone --depth 1 --branch dp-1700-exp https://github.com/AstralSightStudios/qemu-miwear.git "$QEMU_SRC"
fi

mkdir -p "$WORK"
if [[ ! -d "$WORK/qemu-src" ]]; then
    echo "Preparing patched qemu source in $WORK/qemu-src ..."
    rm -rf "$WORK/qemu-src.tmp"
    cp -a --reflink=auto "$QEMU_SRC" "$WORK/qemu-src.tmp"
    rm -rf "$WORK/qemu-src.tmp/.git"
    patch -s -p1 -d "$WORK/qemu-src.tmp" < "$HERE/patches/qemu-miwear-partial-nand.patch"
    patch -s -p1 -d "$WORK/qemu-src.tmp" < "$HERE/patches/qemu-miwear-raw-hci.patch"
    mv "$WORK/qemu-src.tmp" "$WORK/qemu-src"
elif ! grep -q 'hci-chardev' "$WORK/qemu-src/include/hw/misc/bes_btss.h"; then
    echo "Applying raw-HCI patch to existing $WORK/qemu-src ..."
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-raw-hci.patch"
fi

if ! grep -q 'SYSTICK_REFCLK' "$WORK/qemu-src/hw/arm/best1503.c"; then
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-o66-systick.patch"
fi

if ! grep -q 'bes_calendar' "$WORK/qemu-src/hw/misc/bes_pmu.c"; then
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-clock-sensors.patch"
fi

if ! grep -q 'PMU_REG_CALENDAR' "$WORK/qemu-src/hw/misc/bes_ispi.c"; then
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-best1700-rtc.patch"
fi

if ! grep -q 'enters the AP without ever writing MSP_NS' "$WORK/qemu-src/hw/arm/best1700.c"; then
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-best1700-msp-ns.patch"
fi

if ! grep -q 'relies on two properties of its own' "$WORK/qemu-src/hw/misc/bes_btss.c"; then
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-best1700-raw-hci.patch"
fi

if ! grep -q 'A supervision period' "$WORK/qemu-src/hw/misc/bes_pmu.c"; then
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-slow-host-wdt.patch"
fi

if ! grep -q '"power-state"' "$WORK/qemu-src/hw/misc/bes_psram.c"; then
    patch -s -p1 -d "$WORK/qemu-src" < "$HERE/patches/qemu-miwear-best1502p-psram-sleep.patch"
fi

if [[ ! -d "$WORK/x86_64/usr" || ! -d "$WORK/aarch64/usr" ]]; then
    echo "Fetching Alpine musl static packages ..."
    python3 "$HERE/deps.py" "$WORK"
fi
if [[ ! -d "$WORK/dtc" ]]; then
    git clone -q --depth=1 --branch v1.7.2 https://github.com/dgibson/dtc.git "$WORK/dtc"
fi
if [[ ! -d "$WORK/pixman-0.46.4" ]]; then
    curl -fsSL https://www.cairographics.org/releases/pixman-0.46.4.tar.gz | tar -xz -C "$WORK"
fi

NDK="${ANDROID_NDK_HOME:-/opt/android-sdk/ndk/28.2.13676358}"
QEMU="$WORK/qemu-src"

for arch in "${ARCHES[@]}"; do
    sys="$WORK/$arch"
    mkdir -p "$sys/bin" "$sys/build" "$sys/obj"
    export PATH="$sys/bin:$ORIG_PATH"
    cd "$sys/obj"

    cat > "$sys/bin/$arch-musl-gcc" <<EOF
#!/bin/bash
args=(--target=$arch-linux-musl --sysroot=$sys -fuse-ld=lld -Wno-unused-command-line-argument -Qunused-arguments -fno-stack-protector)
case " \$* " in
  *' -c '*|*' -E '*|*' -S '*) ;;
  *) args+=(-static -nostdlib $sys/usr/lib/crt1.o $sys/usr/lib/crti.o -Wl,-z,max-page-size=16384)
     set -- "\$@" $sys/obj/android.o -Wl,--start-group -lc -lucontext -lucontext_posix -lintl -lpcre2-8 -lgcc -Wl,--end-group $sys/usr/lib/crtn.o ;;
esac
exec /usr/bin/clang "\${args[@]}" "\$@"
EOF
    chmod +x "$sys/bin/$arch-musl-gcc"
    "$arch-musl-gcc" -O2 -c "$HERE/android.c" -o android.o

    cp "$NDK/toolchains/llvm/prebuilt/linux-x86_64/lib/clang/19/lib/linux/libclang_rt.builtins-$arch-android.a" "$sys/usr/lib/libgcc.a"
    cp "$sys/usr/lib/libgcc.a" "$sys/usr/lib/libatomic.a"
    if [[ "$arch" == aarch64 ]]; then
        echo 'int __system_property_get(const char *key, char *value) { value[0]=0; return 0; }' \
            | "$arch-musl-gcc" -x c -c -o prop.o -
        llvm-ar rcs "$sys/usr/lib/libgcc.a" prop.o
    fi
    for tool in ar ranlib nm strip objcopy objdump readelf; do
        ln -sf "$(command -v "llvm-$tool")" "$sys/bin/$arch-musl-$tool"
    done
    cat > "$sys/bin/$arch-musl-pkg-config" <<EOF
#!/bin/sh
export PKG_CONFIG_SYSROOT_DIR=$sys PKG_CONFIG_LIBDIR=$sys/usr/lib/pkgconfig
exec pkg-config --static "\$@"
EOF
    chmod +x "$sys/bin/$arch-musl-pkg-config"

    if [[ ! -f "$sys/usr/lib/libfdt.a" ]]; then
        cd "$sys/obj"
        "$arch-musl-gcc" -O2 -I"$WORK/dtc/libfdt" -c "$WORK"/dtc/libfdt/*.c
        llvm-ar rcs "$sys/usr/lib/libfdt.a" fdt*.o
    fi

    cd "$sys/build"
    if [[ ! -e build.ninja ]]; then
        echo "Configuring qemu-miwear for $arch ..."
        "$QEMU/configure" --cross-prefix="$arch-musl-" --cpu="$arch" --cc="$arch-musl-gcc" --host-cc=gcc \
            --target-list=arm-softmmu --without-default-features --enable-system --enable-tcg --enable-pixman \
            --enable-fdt=system \
            --disable-docs --disable-tools --disable-user --disable-guest-agent --disable-gtk --disable-sdl \
            --disable-opengl --disable-kvm --disable-werror --disable-rust --disable-plugins --disable-pie \
            --disable-vnc --disable-slirp --disable-debug-info --static --disable-stack-protector \
            --extra-ldflags="-lucontext -lucontext_posix" > "$sys/config.log" 2>&1 \
            || { tail -25 "$sys/config.log"; exit 1; }
    fi
    if [[ ! -f "$sys/pix/pixman/libpixman-1.a" ]]; then
        echo "Building static pixman for $arch ..."
        meson setup "$sys/pix" "$WORK/pixman-0.46.4" --cross-file=config-meson.cross \
            -Ddefault_library=static -Dtests=disabled -Ddemos=disabled -Dlibpng=disabled -Dgtk=disabled \
            --buildtype=release >"$sys/pix.log" 2>&1 || { tail -12 "$sys/pix.log"; exit 1; }
        ninja -C "$sys/pix" -j"$JOBS" >"$sys/pixn.log" 2>&1 || { tail -8 "$sys/pixn.log"; exit 1; }
    fi
    cp "$sys/pix/pixman/libpixman-1.a" "$sys/usr/lib/"

    echo "Compiling qemu-miwear for $arch ..."
    ninja -j"$JOBS" qemu-system-arm > "$sys/ninja.log" 2>&1 \
        || { grep -E 'error:|undefined symbol|FAILED:' "$sys/ninja.log" | head -25; exit 1; }
    llvm-strip -o "$sys/libbandqemu.so" qemu-system-arm
    case "$arch" in
        aarch64) abi=arm64-v8a ;;
        x86_64) abi=x86_64 ;;
        *) echo "unsupported architecture: $arch" >&2; exit 2 ;;
    esac
    mkdir -p "$ROOT/app/src/main/jniLibs/$abi"
    cp "$sys/libbandqemu.so" "$ROOT/app/src/main/jniLibs/$abi/libbandqemu.so"
    echo "  -> app/src/main/jniLibs/$abi/libbandqemu.so"

    echo "Compiling Bluetooth relay for $arch ..."
    "$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/$arch-linux-android30-clang" \
        -static -O2 -s -o "$ROOT/app/src/main/jniLibs/$abi/libh4relay.so" "$HERE/h4relay.c"
    echo "  -> app/src/main/jniLibs/$abi/libh4relay.so"
done
