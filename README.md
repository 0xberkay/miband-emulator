<p align="center">
  <img src="docs/assets/hero.png" alt="Mi Band Emulator running stock faces for Smart Band 9 Pro, 10, 10 Pro, 11, REDMI Watch 6, 7 and Xiaomi Watch S5" width="920">
</p>

<h1 align="center">Mi Band Emulator</h1>

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/English-FF6900?style=for-the-badge" alt="English"></a>
  <a href="README.zh-CN.md"><img src="https://img.shields.io/badge/%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-15181B?style=for-the-badge" alt="简体中文"></a>
  <a href="README.hi.md"><img src="https://img.shields.io/badge/%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80-15181B?style=for-the-badge" alt="हिन्दी"></a>
  <a href="README.es.md"><img src="https://img.shields.io/badge/Espa%C3%B1ol-15181B?style=for-the-badge" alt="Español"></a>
  <a href="README.pt-BR.md"><img src="https://img.shields.io/badge/Portugu%C3%AAs%20(Brasil)-15181B?style=for-the-badge" alt="Português (Brasil)"></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-15181B?style=for-the-badge" alt="Русский"></a>
  <a href="README.tr.md"><img src="https://img.shields.io/badge/T%C3%BCrk%C3%A7e-15181B?style=for-the-badge" alt="Türkçe"></a>
</p>

<p align="center">
  <b>Run stock Xiaomi Smart Band and Watch firmware on Android.</b><br>
  A standalone app with a real QEMU core — no physical band, no desktop, no network port.
</p>

<p align="center">
  <img alt="Platform: Android 11+" src="https://img.shields.io/badge/platform-Android%2011%2B-3ddc84?logo=android&logoColor=white">
  <img alt="Models: 8" src="https://img.shields.io/badge/models-8-ff8a2a">
  <img alt="Core: qemu-miwear" src="https://img.shields.io/badge/core-qemu--miwear-4a5568">
  <img alt="Language: Kotlin" src="https://img.shields.io/badge/language-Kotlin-7f52ff?logo=kotlin&logoColor=white">
  <img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue">
</p>

Mi Band Emulator is a single Android APK that boots **unmodified stock firmware** for
Xiaomi Smart Band **9**, **9 Pro**, **10**, **10 Pro** and **11**, REDMI Watch **6** and
**7**, and Xiaomi Watch **S5**. Pick a model, watch it boot inside a rendered band, and
interact with the real firmware through the screen and touch. The emulation core is
[`qemu-miwear`](https://github.com/AstralSightStudios/qemu-miwear) (BEST1503, BEST1502P
and BEST1700 machines); the display is streamed to the app over QMP pipes.

> **Not affiliated with Xiaomi.** Original firmware files are **not** included in the
> repository or the APK. The app downloads the stock OTA package from a public firmware
> archive the first time a band is started and builds its runtime images on the device.

## Screenshots

<p align="center">
  <img src="docs/assets/screens.png" alt="In-app screenshots: band picker, device list, live band running the ZBD face, gesture controls and sensor controls" width="920">
</p>

<p align="center">
  <a href="docs/assets/screens/main.png">Band picker</a> ·
  <a href="docs/assets/screens/devices.png">Devices</a> ·
  <a href="docs/assets/screens/emulator.png">Live band</a> ·
  <a href="docs/assets/screens/gestures.png">Gestures</a> ·
  <a href="docs/assets/screens/sensors.png">Sensors</a>
</p>

## Promo video

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4">
    <img src="docs/assets/promo/miband-emulator-promo-poster.webp" alt="Play the 33-second Mi Band Emulator promo video" width="920">
  </a>
</p>

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4"><b>▶ Watch the 33-second promo video</b></a>
</p>

## Why Mi Band Emulator

- **Eight models in one app.** Switch models while running; the previous session is closed.
- **Real firmware, no reimplementation.** The stock bootloader, kernel, Vela apps and
  watch faces run as-is inside the emulated SoC.
- **Set up without a desktop.** Firmware is downloaded on first launch (SHA-256 verified)
  and NOR/NAND/eMMC runtime images are generated on the phone. Later launches reuse the
  local pack.
- **Boots straight to a watch face.** Every model ships pre-paired in both offline and
  Bluetooth modes, skipping the setup wizard and picker: the built-in ZBD face on Band 10,
  10 Pro and 11, the stock face on the other models.
- **Touch, gestures and sensors.** Multi-touch, swipe arrows, side keys, battery, charger
  and thermistor controls from the app.
- **Small footprint.** A patched NAND backend reads missing pages as erased `0xFF`, so a
  model takes ~100–280 MiB instead of 528 MiB (Watch S5 uses a sparse ~900 MiB eMMC image).
- **Optional Bluetooth passthrough.** With root, the emulated band can drive the phone's
  real Bluetooth controller and pair with another phone or PC.

## Supported models

| Model | Board | Screen | Touch | Firmware |
| --- | --- | --- | --- | --- |
| Smart Band 9 | `n66` | 192 × 490 | CST92xx | 3.1.35 |
| Smart Band 9 Pro | `n67` | 336 × 480 | CST9217 | 3.1.190 |
| Smart Band 10 | `o66` | 212 × 520 | CST9217 | 3.1.33 |
| Smart Band 10 Pro | `p67` | 336 × 480 | Zinitix | 3.101.043 |
| Smart Band 11 | `q66` | 212 × 520 | CST92xx | 4.100.139 |
| REDMI Watch 6 | `p65` | 432 × 514 | Zinitix + keys | 3.100.043 |
| REDMI Watch 7 | `q65` | 432 × 514 | Hynitron + keys | 4.100.121 |
| Xiaomi Watch S5 | `q63` | 466 × 466, round | touch + keys | 4.101.038 |

The **Devices** panel on the main screen also lists the other qemu-miwear profiles
(Watch Q64 and S6 46mm). They are not runnable yet because no public archive carries
their firmware.

## Features

- **Real-time 3D band picker.** Drag to turn a band, flick to spin it; left alone it turns
  slowly. A running band shows its live screen on the 3D model.
- **Boot progress in the glass.** The current step and elapsed time appear inside the
  band's screen while the runtime images are built and QEMU starts.
- **Screen fidelity.** The screen is drawn with the panel's corner radius; touch maps to
  panel coordinates.
- **Keep awake.** A small "nudge" keeps the display awake while the app screen is on;
  double-tap wakes it while dark. `Keep running` lets the emulator continue in the
  background.
- **Watch face import.** The **Watch face** tab accepts a `.bin` face file for Smart Band
  9, 10, 10 Pro and 11. The file is checked against the native header layout, the model's
  face version and the slot size, then its header id is rewritten to the slot id.
- **No firmware in the APK.** Only the QEMU core and the UI artwork are bundled.
- **Local-only I/O.** QEMU runs as a separate process and QMP talks only over pipes;
  Bluetooth passthrough uses a local Unix socket to a root helper. No network port is
  opened by the emulator.

## How it works

<p align="center">
  <img src="docs/assets/architecture.svg" alt="Architecture: stock OTA firmware becomes runtime images, qemu-miwear boots them, and the Android UI talks to it over QMP pipes" width="920">
</p>

1. On first start for a model, the app fetches the stock OTA archive, verifies its
   SHA-256, and builds the runtime images on the device.
2. The emulated device boots inside the patched `qemu-miwear` core — packaged as a static
   musl ELF (`libbandqemu.so`) and started as a separate process.
3. The app talks to it over QMP pipes: screen frames out, touch and gestures in.
4. The firmware runs its own UI; nothing above the emulated hardware is mocked.

## Build

Requirements (Linux, JDK 17):

- Android SDK: `platforms;android-37.1`, `build-tools`, `ndk;28.2.13676358`
- `git`, `curl`, `python3`, `clang`, `lld`, `llvm-*`, `bsdtar`, `ninja`, `meson`, `patch`
- `littlefs-python==0.19.0`, `Pillow==12.2.0` and `requests` (a venv is recommended)

```bash
python3 -m venv .venv
.venv/bin/pip install littlefs-python==0.19.0 Pillow==12.2.0 requests

# 1) Download firmware archives and verify SHA-256 (build/firmware/)
.venv/bin/python tools/fetch_firmware.py

# 2) Clone qemu-miwear, apply the patches, cross-compile statically for both ABIs
tools/build_qemu_android.sh --arch all
#   -> app/src/main/jniLibs/{arm64-v8a,x86_64}/{libbandqemu.so,libh4relay.so}

# 3) (Optional) Generate local reference runtime packs for testing
.venv/bin/python tools/package_runtime.py

# 4) APK
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

`tools/build_all.sh` runs all of the steps in order.

`tools/package_runtime.py` covers Band 10, 10 Pro and 11. To build packs for the Band 9
Pro and the watches on a desktop, let the app's own builder do it:

```bash
BAND_PACKS=/some/dir ./gradlew :app:testDebugUnitTest --tests '*buildsRealPacks*'
```

If `ANDROID_NDK_HOME` is not set, the NDK is looked up at
`$ANDROID_HOME/ndk/28.2.13676358` or `/opt/android-sdk/ndk/28.2.13676358`.

> Firmware and QEMU binaries are excluded from git via `.gitignore`; only the app
> sources, tools, patches and documentation go into the repository.

## Default watch face

`tools/zbd_face.py` (used by `tools/package_runtime.py`) and the on-device pack builder
(`FaceArt.kt` / `FaceRom.kt`) replace the factory-selected face with the ZBD design while
keeping the ROMFS inode and checksum valid. The firmware renders the hours, minutes and
day/month using native widgets; the original firmware archives remain intact.

Importing or restoring the built-in ZBD face in the app restarts the band and rebuilds
its runtime images; the pack stamp in `pack.version` carries the face hash. The imported
face is stored per model and included the next time that model's runtime pack is built.

## Watch controls and time

Once the watch is ready, open **Gestures** in the bottom bar and use the arrows to swipe
in the indicated direction. **Tap**, **Double tap** and **Hold** target the center of the
display; direct touch still works anywhere on the watch. The watch models also get
**Home key** and **Side key** — their dark screen wakes on the home key, not on a double
tap.

**Sensors** drives the battery gauge, charger connection and GPADC channel 5 (thermistor
voltage in mV) for the current session; the thermistor slider only appears on the models
wired to that channel (Band 9, 10, 10 Pro and 11). Battery estimates can take several
firmware polling cycles to change.

The same controls are available in Kotlin via `EmulatorEngine.gesture()`, `sensors()`
and `setSensors()`. Rebuild both QEMU cores with step 2 before building the app: the PMU
patch supplies the calendar and live sensor input. Each boot seeds the RTC from Android
local time, compensating for the bundled firmware's UTC+8 display offset. Restart the
band after changing phone time zones.

## Bluetooth passthrough (experimental, root)

Turn on **Bluetooth passthrough** in the app, then start a band. The app asks for root,
temporarily turns off Android Bluetooth, and launches a small root helper
(`libh4relay.so`) that opens the phone's HCI transport — currently Samsung
`/dev/scsc_h4_0` — and exposes it to the patched QEMU core through a local Unix socket.
The emulated band's firmware then configures the real controller, advertises, and handles
GATT connections like a physical band.

**Requirements and limitations:**

- Root access (su/Magisk) is required; the app shows a `Bluetooth passthrough` toggle on
  the main screen and inside the emulator screen.
- The phone's own Bluetooth is disabled while passthrough is active and restored when the
  emulator is stopped. Because Android's Bluetooth stack cannot use the controller at the
  same time, the central app (Mi Fitness, Band Studio, etc.) must run on a **different**
  phone or computer.
- BES-specific HCI initialization opcodes are answered by QEMU; standard HCI commands are
  serialized and forwarded to the real controller. The controller/transport needs one
  outstanding HCI command at a time.
- Only the Samsung SCSC transport `/dev/scsc_h4_0` is currently detected.
- The controller is reset when the emulator stops so the emulated band does not keep
  advertising in the background.
- The first boot of Smart Band 10 (`o66`) can be very slow on phone hardware under TCG
  (its boot phase can take several minutes); Band 10 Pro (`p67`) and Band 11 (`q66`) start
  much faster.
- The emulator cannot complete the first-boot pairing flow, so every model starts
  pre-paired with a fixed companion identity and boots straight to its watch face.
  Passthrough has not been tried on the Band 9 Pro or the watch models, and connecting a
  companion app over a real controller is unverified.

Bluetooth mode uses a separate profile per model, but like offline mode it starts already
pre-paired: no language picker, setup wizard or pairing screen is shown. Switching
passthrough on or off restarts the band in the corresponding profile. Offline mode keeps
its own preconfigured ZBD watch face and storage.

## Project layout

```
app/src/main/java/com/zbd/bandemu/
  BandModel.kt         model definitions (board, screen, identity, storage layout)
  OtaPackage.kt        reads OTA zips and the Band 9 Pro container
  RuntimePack.kt       downloads firmware, builds the NOR and NAND (YAFFS2) images
  EmmcImage.kt         builds the Watch S5 eMMC image (GPT + ROMFS partitions)
  EmulatorEngine.kt    QEMU process, QMP, screen capture, touch, state stream
  BandScreenView.kt    draws the screen with the panel corner radius and maps touches
  BandRenderer.kt      lights the 3D band models with reflection maps
  FaceArt.kt/FaceRom.kt  on-device watch face replacement
  MainActivity.kt      model picker / status cards
  EmulatorActivity.kt  live screen + touch + power
tools/
  fetch_firmware.py    downloads OTA .bin packages, verifies the stamp
  package_runtime.py   generates NOR (factory identity + prebound props) and NAND prefix
  build_qemu_android.sh static Android QEMU build (x86_64 + aarch64) and root H4 relay
  h4relay.c            root H4 relay (opens /dev/scsc_h4_0, Unix-socket bridge for QEMU)
  make_docs_assets.py  builds the README hero image and screenshot strip
  patches/             qemu-miwear patches (partial NAND, raw HCI, RTC, clock/sensors, ...)
  firmware-manifest.json
docs/assets/           README images
```

## Interface artwork

The metal plate, dock and band models come from Blender. The finished files are committed
in `app/src/main/assets/ui`, so Blender is only needed to change them:

```sh
tools/pack_ui.py faces ATLAS_DIR build/ui/faces      # watch faces, needs Pillow and numpy
blender -b --python tools/render_ui.py -- build/ui/render build/ui/faces
tools/pack_ui.py pack build/ui/render build/ui/faces
```

To redo only some models, use `pack_ui.py drawn-faces` and set `UI_BANDS=watch6,watch7`
for the render; `pack` skips renders that are missing. The watches are modelled at 0.8
scale. `BandRenderer.kt` lights the models with reflection maps rendered from the same
studio.

To refresh the README hero image:

```sh
.venv/bin/python tools/make_docs_assets.py
```

## Credits and attribution

- **[qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)** by AstralSight
  Studios (fork of QEMU 11.1.2) — the emulation core, board profiles and image layout
  scripts, licensed under GPL-2.0. This project applies its own patches under
  `tools/patches/`.
- **[QEMU](https://www.qemu.org/)** — the upstream emulator, licensed under GPL-2.0.
- **Barlow** by The Barlow Project Authors — the interface typeface, licensed under the
  SIL Open Font License 1.1 (`licenses/Barlow-OFL.txt`).
- **Xiaomi / Mi Wear firmware** — stock OTA packages are the property of their respective
  rights holders and are neither bundled nor redistributed here.
- **Build-time tools** — Alpine Linux static packages (musl libc, glib, pixman), Android
  NDK / clang / lld, Blender, and the Python packages `littlefs-python`, `Pillow`,
  `numpy`, `requests`. None of them are redistributed in the APK.

## License

The app code is licensed under GPL-3.0-or-later (see `LICENSE`). See `NOTICE.md` for the
full third-party notice.

## Google Play Store

**This app is not permitted to be published on the Google Play Store.** No permission is
granted to upload, publish or distribute this app, its APK or any build of it through the
Google Play Store.
