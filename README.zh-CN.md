<p align="center">
  <img src="docs/assets/hero.png" alt="Mi Band Emulator 正在运行 Smart Band 9 Pro、10、10 Pro、11、REDMI Watch 6、7 和 Xiaomi Watch S5 的原厂表盘" width="920">
</p>

<h1 align="center">Mi Band Emulator</h1>

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/English-15181B?style=for-the-badge" alt="English"></a>
  <a href="README.zh-CN.md"><img src="https://img.shields.io/badge/%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-FF6900?style=for-the-badge" alt="简体中文"></a>
  <a href="README.hi.md"><img src="https://img.shields.io/badge/%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80-15181B?style=for-the-badge" alt="हिन्दी"></a>
  <a href="README.es.md"><img src="https://img.shields.io/badge/Espa%C3%B1ol-15181B?style=for-the-badge" alt="Español"></a>
  <a href="README.pt-BR.md"><img src="https://img.shields.io/badge/Portugu%C3%AAs%20(Brasil)-15181B?style=for-the-badge" alt="Português (Brasil)"></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-15181B?style=for-the-badge" alt="Русский"></a>
  <a href="README.tr.md"><img src="https://img.shields.io/badge/T%C3%BCrk%C3%A7e-15181B?style=for-the-badge" alt="Türkçe"></a>
</p>

<p align="center">
  <b>在 Android 上运行小米 Smart Band 和 Watch 的原厂固件。</b><br>
  独立应用，内置真正的 QEMU 核心——无需实体手环、无需电脑、无需网络端口。
</p>

<p align="center">
  <img alt="Platform: Android 11+" src="https://img.shields.io/badge/platform-Android%2011%2B-3ddc84?logo=android&logoColor=white">
  <img alt="Models: 8" src="https://img.shields.io/badge/models-8-ff8a2a">
  <img alt="Core: qemu-miwear" src="https://img.shields.io/badge/core-qemu--miwear-4a5568">
  <img alt="Language: Kotlin" src="https://img.shields.io/badge/language-Kotlin-7f52ff?logo=kotlin&logoColor=white">
  <img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue">
</p>

Mi Band Emulator 是一款单独的 Android APK，可启动小米 Smart Band **9**、**9 Pro**、**10**、**10 Pro**、**11**，REDMI Watch **6**、**7** 以及 Xiaomi Watch **S5** 的**未经修改的原厂固件**。选择型号，观察它在渲染出的手环中启动，并通过屏幕和触摸与真实固件交互。模拟核心为 [`qemu-miwear`](https://github.com/AstralSightStudios/qemu-miwear)（BEST1503、BEST1502P 和 BEST1700 机型），画面通过 QMP 管道传输到应用。

> **与小米无关。** 原始固件文件**不**包含在仓库或 APK 中。首次启动手环时，应用会从公开固件存档下载原厂 OTA 包，并在设备上生成运行时镜像。

## 截图

<p align="center">
  <img src="docs/assets/screens.png" alt="应用截图：手环选择器、设备列表、运行 ZBD 表盘的实时手环、手势控制和传感器控制" width="920">
</p>

<p align="center">
  <a href="docs/assets/screens/main.png">手环选择器</a> ·
  <a href="docs/assets/screens/devices.png">设备</a> ·
  <a href="docs/assets/screens/emulator.png">实时手环</a> ·
  <a href="docs/assets/screens/gestures.png">手势</a> ·
  <a href="docs/assets/screens/sensors.png">传感器</a>
</p>

## 宣传视频

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4">
    <img src="docs/assets/promo/miband-emulator-promo-poster.webp" alt="播放 33 秒的 Mi Band Emulator 宣传视频" width="920">
  </a>
</p>

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4"><b>▶ 观看 33 秒宣传视频</b></a>
</p>

## 为什么选择 Mi Band Emulator

- **一个应用支持八种型号。** 可在运行中切换型号；之前的会话会关闭。
- **真实固件，无需重写。** 原厂引导程序、内核、Vela 应用和表盘在模拟 SoC 中按原样运行。
- **无需电脑即可完成设置。** 首次启动时下载固件（校验 SHA-256），并在手机上生成 NOR/NAND/eMMC 运行时镜像。之后的启动复用本地包。
- **直接进入表盘。** 每个型号在离线模式和蓝牙模式下都已预配对，跳过设置向导和选择器：Band 10、10 Pro、11 使用内置 ZBD 表盘，其他型号使用原厂表盘。
- **触摸、手势和传感器。** 应用内提供多点触控、滑动箭头、侧键、电量、充电器和热敏电阻控制。
- **占用空间小。** 打过补丁的 NAND 后端将缺失页读取为已擦除的 `0xFF`，因此单个型号仅占约 100–280 MiB，而非 528 MiB（Watch S5 使用约 900 MiB 的稀疏 eMMC 镜像）。
- **可选蓝牙直通。** 拥有 root 权限时，模拟手环可以驱动手机的真实蓝牙控制器，并与另一部手机或电脑配对。

## 支持的型号

| 型号 | 主板 | 屏幕 | 触摸 | 固件 |
| --- | --- | --- | --- | --- |
| Smart Band 9 | `n66` | 192 × 490 | CST92xx | 3.1.35 |
| Smart Band 9 Pro | `n67` | 336 × 480 | CST9217 | 3.1.190 |
| Smart Band 10 | `o66` | 212 × 520 | CST9217 | 3.1.33 |
| Smart Band 10 Pro | `p67` | 336 × 480 | Zinitix | 3.101.043 |
| Smart Band 11 | `q66` | 212 × 520 | CST92xx | 4.100.139 |
| REDMI Watch 6 | `p65` | 432 × 514 | Zinitix + 按键 | 3.100.043 |
| REDMI Watch 7 | `q65` | 432 × 514 | Hynitron + 按键 | 4.100.121 |
| Xiaomi Watch S5 | `q63` | 466 × 466，圆形 | 触摸 + 按键 | 4.101.038 |

主屏上的**设备**面板还会列出其他 qemu-miwear 配置（Watch Q64 和 S6 46mm）。由于公开存档中没有它们的固件，目前尚不可运行。

## 功能

- **实时 3D 手环选择器。** 拖动可转动手环，轻甩可使其旋转；静止时会缓慢转动。运行中的手环会在 3D 模型上显示实时屏幕。
- **玻璃内的启动进度。** 在生成运行时镜像并启动 QEMU 时，当前步骤和已用时间会显示在手环屏幕内。
- **屏幕还原。** 屏幕按照面板圆角半径绘制；触摸映射到面板坐标。
- **保持唤醒。** 应用界面开启时，轻微的“唤醒脉冲”会让屏幕保持点亮；熄屏时双击可唤醒。`后台继续运行` 可让模拟器在后台继续工作。
- **表盘导入。** **表盘**标签页支持为 Smart Band 9、10、10 Pro 和 11 导入 `.bin` 表盘文件。文件会根据原生头部布局、型号的表盘版本和槽位大小进行校验，然后将其头部 id 重写为槽位 id。
- **APK 中不含固件。** 仅打包 QEMU 核心和界面美术资源。
- **仅本地 I/O。** QEMU 作为独立进程运行，QMP 仅通过管道通信；蓝牙直通通过本地 Unix 套接字连接到 root 辅助程序。模拟器不会打开任何网络端口。

## 工作原理

<p align="center">
  <img src="docs/assets/architecture.svg" alt="架构：原厂 OTA 固件转换为运行时镜像，qemu-miwear 启动它们，Android 界面通过 QMP 管道与其通信" width="920">
</p>

1. 首次启动某个型号时，应用会获取原厂 OTA 存档，校验其 SHA-256，并在设备上生成运行时镜像。
2. 模拟设备在打过补丁的 `qemu-miwear` 核心中启动——它被打包为静态 musl ELF（`libbandqemu.so`），并作为独立进程运行。
3. 应用通过 QMP 管道与其通信：屏幕帧输出，触摸和手势输入。
4. 固件运行自己的界面；模拟硬件之上的任何内容都没有被伪造。

## 构建

要求（Linux、JDK 17）：

- Android SDK：`platforms;android-37.1`、`build-tools`、`ndk;28.2.13676358`
- `git`、`curl`、`python3`、`clang`、`lld`、`llvm-*`、`bsdtar`、`ninja`、`meson`、`patch`
- `littlefs-python==0.19.0`、`Pillow==12.2.0` 和 `requests`（建议使用 venv）

```bash
python3 -m venv .venv
.venv/bin/pip install littlefs-python==0.19.0 Pillow==12.2.0 requests

# 1) 下载固件存档并校验 SHA-256（build/firmware/）
.venv/bin/python tools/fetch_firmware.py

# 2) 克隆 qemu-miwear，应用补丁，为两种 ABI 静态交叉编译
tools/build_qemu_android.sh --arch all
#   -> app/src/main/jniLibs/{arm64-v8a,x86_64}/{libbandqemu.so,libh4relay.so}

# 3)（可选）生成本地参考运行时包用于测试
.venv/bin/python tools/package_runtime.py

# 4) APK
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

`tools/build_all.sh` 会按顺序执行所有步骤。

`tools/package_runtime.py` 涵盖 Band 10、10 Pro 和 11。如需在电脑上为 Band 9 Pro 和手表构建包，请使用应用自带的构建器：

```bash
BAND_PACKS=/some/dir ./gradlew :app:testDebugUnitTest --tests '*buildsRealPacks*'
```

如果未设置 `ANDROID_NDK_HOME`，将在 `$ANDROID_HOME/ndk/28.2.13676358` 或 `/opt/android-sdk/ndk/28.2.13676358` 查找 NDK。

> 固件和 QEMU 二进制文件通过 `.gitignore` 排除在 git 之外；仓库中仅包含应用源码、工具、补丁和文档。

## 默认表盘

`tools/zbd_face.py`（由 `tools/package_runtime.py` 使用）和设备端打包器（`FaceArt.kt` / `FaceRom.kt`）会将出厂选定的表盘替换为 ZBD 设计，同时保持 ROMFS inode 和校验和有效。固件使用原生组件绘制时、分以及日/月；原始固件存档保持完整。

在应用中导入或恢复内置 ZBD 表盘会重启手环并重建其运行时镜像；`pack.version` 中的包标记包含表盘哈希。导入的表盘按型号保存，并会在下次构建该型号运行时包时包含。

## 手表控制和时钟

手表就绪后，打开底栏中的**手势**，使用箭头向指定方向滑动。**点击**、**双击**和**长按**作用于屏幕中心；直接触摸仍可在手表任意位置使用。手表型号还提供**主页键**和**侧键**——它们的熄屏通过主页键唤醒，而不是双击。

**传感器**控制当前会话的电池电量、充电器连接和 GPADC 通道 5（热敏电阻电压，单位 mV）；热敏电阻滑块仅出现在连接到该通道的型号上（Band 9、10、10 Pro 和 11）。电池估算可能需要几个固件轮询周期才会变化。

同样的控制也可在 Kotlin 中通过 `EmulatorEngine.gesture()`、`sensors()` 和 `setSensors()` 使用。构建应用前请通过步骤 2 重新构建两个 QEMU 核心：PMU 补丁提供日历和实时传感器输入。每次启动都会用 Android 本地时间初始化 RTC，并补偿随附固件的 UTC+8 显示偏移。更改手机时区后请重启手环。

## 蓝牙直通（实验性，需 root）

在应用中开启**蓝牙直通**，然后启动手环。应用会请求 root，暂时关闭 Android 蓝牙，并启动一个小型 root 辅助程序（`libh4relay.so`），它打开手机的 HCI 传输——目前为三星 `/dev/scsc_h4_0`——并通过本地 Unix 套接字将其提供给打过补丁的 QEMU 核心。随后模拟手环的固件会配置真实控制器、广播并像实体手环一样处理 GATT 连接。

**要求和限制：**

- 需要 root 权限（su/Magisk）；应用在主屏和模拟器屏幕中显示 `蓝牙直通` 开关。
- 直通启用期间会禁用手机自身的蓝牙，停止模拟器时恢复。由于 Android 蓝牙协议栈无法同时使用该控制器，中心应用（Mi Fitness、Band Studio 等）必须在**另一部**手机或电脑上运行。
- BES 专用的 HCI 初始化操作码由 QEMU 应答；标准 HCI 命令会被串行化并转发到真实控制器。控制器/传输一次只支持一个待处理的 HCI 命令。
- 目前仅检测三星 SCSC 传输 `/dev/scsc_h4_0`。
- 停止模拟器时会重置控制器，避免模拟手环在后台继续广播。
- Smart Band 10（`o66`）在 TCG 下的手机上首次启动可能非常慢（启动阶段可能需要数分钟）；Band 10 Pro（`p67`）和 Band 11（`q66`）启动快得多。
- 模拟器无法完成首次启动配对流程，因此每个型号都以固定伴侣身份预配对启动，并直接进入表盘。尚未在 Band 9 Pro 或手表型号上尝试直通，通过真实控制器连接伴侣应用也尚未验证。

蓝牙模式为每个型号使用单独的配置，但与离线模式一样，启动时已经预配对：不会显示语言选择器、设置向导或配对屏幕。开启或关闭直通会在对应配置中重启手环。离线模式保留其自身预配置的 ZBD 表盘和存储。

## 项目结构

```
app/src/main/java/com/zbd/bandemu/
  BandModel.kt         型号定义（主板、屏幕、身份、存储布局）
  OtaPackage.kt        读取 OTA zip 和 Band 9 Pro 容器
  RuntimePack.kt       下载固件，构建 NOR 和 NAND（YAFFS2）镜像
  EmmcImage.kt         构建 Watch S5 eMMC 镜像（GPT + ROMFS 分区）
  EmulatorEngine.kt    QEMU 进程、QMP、屏幕捕获、触摸、状态流
  BandScreenView.kt    按面板圆角绘制屏幕并映射触摸
  BandRenderer.kt      用反射贴图为 3D 手环模型打光
  FaceArt.kt/FaceRom.kt  设备端表盘替换
  MainActivity.kt      型号选择器 / 状态卡片
  EmulatorActivity.kt  实时屏幕 + 触摸 + 电源
tools/
  fetch_firmware.py    下载 OTA .bin 包，校验标记
  package_runtime.py   生成 NOR（出厂身份 + 预绑定属性）和 NAND 前缀
  build_qemu_android.sh 静态 Android QEMU 构建（x86_64 + aarch64）和 root H4 中继
  h4relay.c            root H4 中继（打开 /dev/scsc_h4_0，为 QEMU 提供 Unix 套接字桥）
  make_docs_assets.py  生成 README 主视觉图和截图条
  patches/             qemu-miwear 补丁（部分 NAND、原始 HCI、RTC、时钟/传感器等）
  firmware-manifest.json
docs/assets/           README 图片
```

## 界面美术

金属底板、底座和手环模型来自 Blender。完成的文件已提交在 `app/src/main/assets/ui`，因此仅在修改它们时才需要 Blender：

```sh
tools/pack_ui.py faces ATLAS_DIR build/ui/faces      # 表盘，需要 Pillow 和 numpy
blender -b --python tools/render_ui.py -- build/ui/render build/ui/faces
tools/pack_ui.py pack build/ui/render build/ui/faces
```

如果只需重做部分型号，请使用 `pack_ui.py drawn-faces` 并在渲染时设置 `UI_BANDS=watch6,watch7`；`pack` 会跳过缺失的渲染结果。手表按 0.8 比例建模。`BandRenderer.kt` 使用同一摄影棚渲染的反射贴图为模型打光。

如需刷新 README 主视觉图：

```sh
.venv/bin/python tools/make_docs_assets.py
```

## 致谢与署名

- **[qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)**，由 AstralSight Studios 维护（QEMU 11.1.2 的分支）——模拟核心、主板配置和镜像布局脚本，采用 GPL-2.0 许可。本项目在 `tools/patches/` 下应用自己的补丁。
- **[QEMU](https://www.qemu.org/)** ——上游模拟器，采用 GPL-2.0 许可。
- **Barlow**，作者 The Barlow Project Authors ——界面字体，采用 SIL Open Font License 1.1（`licenses/Barlow-OFL.txt`）。
- **小米 / Mi Wear 固件**——原厂 OTA 包属于各自权利人所有，此处既不打包也不再分发。
- **构建工具**——Alpine Linux 静态包（musl libc、glib、pixman）、Android NDK / clang / lld、Blender，以及 Python 包 `littlefs-python`、`Pillow`、`numpy`、`requests`。它们都不会在 APK 中再分发。

## 许可证

应用代码采用 GPL-3.0-or-later 许可（见 `LICENSE`）。完整的第三方声明见 `NOTICE.md`。

## Google Play Store

**本应用不允许发布到 Google Play Store。** 未授权通过 Google Play Store 上传、发布或分发本应用、其 APK 或其任何构建版本。
