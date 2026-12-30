# Notice

Mi Band Emulator is an independent, community-made project. It is not
affiliated with, endorsed by, or sponsored by Xiaomi.

## Google Play Store

This app is **not permitted to be published on the Google Play Store**. No
permission is granted to upload, publish or distribute this app, its APK or
any build of it through the Google Play Store.

## QEMU / qemu-miwear

The Android emulator core is a static cross-build of
[AstralSightStudios/qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)
(branch `dp-1700-exp`), which is a fork of QEMU 11.1.2. QEMU is licensed under
the GNU General Public License version 2; see `LICENSE` and the upstream
sources for the full terms.

Changes made by this project to qemu-miwear are contained in
`tools/patches/`:
* `qemu-miwear-partial-nand.patch` — the NAND backing file may end at the last
  written page; missing bytes read as erased `0xFF`.
* `qemu-miwear-raw-hci.patch` — raw HCI passthrough to a real controller.
* `qemu-miwear-o66-systick.patch` — Band 10 SysTick reference clock fix.
* `qemu-miwear-clock-sensors.patch` — calendar and live sensor (NTC) input.
* `qemu-miwear-best1700-rtc.patch` — Watch S5 (best1700) calendar.
* `qemu-miwear-best1700-msp-ns.patch` — Watch S5 boot panic on slow hosts.
* `qemu-miwear-best1700-raw-hci.patch` — Watch S5 with a real controller.
The build script applies these patches and builds the unmodified upstream
source. The complete corresponding source is available from the upstream
repository plus these patches.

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

These are used only at build time and are not distributed with the app:

* Alpine Linux static development packages (musl libc, glib, pixman).
* Android NDK / clang / lld from the Android SDK.
* Blender, used to author the 3D band, dock and plate artwork.
* Python packages: littlefs-python (BSD-3-Clause), Pillow (MIT-CMU),
  numpy (BSD-3-Clause) and requests (Apache-2.0).

## Barlow

The interface uses the Barlow typeface by The Barlow Project Authors, licensed under the SIL
Open Font License 1.1; see `licenses/Barlow-OFL.txt`.
