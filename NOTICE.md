# Notice

Mi Band Emulator is an independent, community-made project. It is not
affiliated with, endorsed by, or sponsored by Xiaomi.

## QEMU / qemu-miwear

The Android emulator core is a static cross-build of
[AstralSightStudios/qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)
(branch `dp-1700-exp`), which is a fork of QEMU 11.1.2. QEMU is licensed under
the GNU General Public License version 2; see `LICENSE` and the upstream
sources for the full terms.

Changes made by this project to qemu-miwear are limited to
`tools/patches/qemu-miwear-partial-nand.patch` (the NAND backing file may end
at the last written page; missing bytes read as erased `0xFF`). The build
script applies that patch and builds the unmodified upstream source. The
complete corresponding source is available from the upstream repository plus
that patch.

Hardware board profiles (`o66`, `p67`, `q66`) and emu image layout scripts in
qemu-miwear are part of that upstream project and are used under its license.
`tools/package_runtime.py` contains a Python reimplementation of the NAND/NOR
image layout described by qemu-miwear's `emu/mknor.py` and `emu/mknand.py`.

## Firmware

Stock firmware packages (Xiaomi Vela / Mi Wear) are the property of their
respective rights holders and are **not** distributed in this repository.
`tools/fetch_firmware.py` only downloads public archive copies into the
git-ignored `build/` directory when the developer asks it to. The resulting
APK/asset pack must not be redistributed without clarifying firmware rights.

## Build-time tools

* Alpine Linux static development packages (musl libc, glib, pixman) and
  littlefs-python are used only at build time.
* Android NDK / clang / lld from the Android SDK are used only at build time.
