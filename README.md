# Mi Band Emulator (Android)

Xiaomi Smart Band **10**, **10 Pro** ve **11** için orijinal firmware'i çalıştıran
bağımsız bir Android emülatör uygulaması. Tek APK içinde model seçici vardır;
emülasyon çekirdeği olarak `qemu-miwear` (BEST1503 / Cortex-M33 makineleri)
kullanılır ve ekran QMP üzerinden uygulamaya aktarılır.

| Model | Board | Ekran | Dokunmatik | Firmware |
| --- | --- | --- | --- | --- |
| Smart Band 10 | `o66` | 212 × 520 | CST9217 | 3.1.33 |
| Smart Band 10 Pro | `p67` | 336 × 480 | Zinitix | 3.101.043 |
| Smart Band 11 | `q66` | 212 × 520 | CST92xx | 4.100.139 |

> Bağımsız bir projedir; Xiaomi ile bağlantılı değildir. Orijinal firmware
> dosyaları telif nedeniyle **depoda yer almaz**. Aşağıdaki araçlar firmware'i
> herkese açık arşivden indirip git-dışı (`build/`) klasörlere koyar.

## Özellikler

- Tek uygulamada üç model; çalışırken model değiştirme (önceki oturum kapatılır).
- Orijinal firmware ekranı, çoklu dokunma ve kaydırma; ekran panelsel köşe yarıçapıyla çizilir.
- Uygulama ekran açıkken ekranın uykuya dalmasını engelleyen küçük "nudge"; karanlıkken çift dokunma ile uyanır.
- Emülatör arka planda çalışmaya devam edebilir (`Arkada bırak`).
- NAND arka bellek dosyası yalnızca yazılan sayfalara kadar tutulur; kalan kısım
  yamalı QEMU çekirdeğinde `0xFF` (silinmiş) olarak okunur. Böylece model başına
  ~100–180 MiB disk kullanılır (528 MiB yerine).
- Çekirdek statik musl ELF olarak paketlenir (`libbandqemu.so`), QEMU ayrı bir
  süreç olarak çalışır; QMP yalnızca borular üzerinden konuşur, ağ portu açılmaz.

## Derleme

Gereksinimler (Linux, JDK 17):

- Android SDK: `platforms;android-37.1`, `build-tools`, `ndk;28.2.13676358`
- `git`, `curl`, `python3`, `clang`, `lld`, `llvm-*`, `bsdtar`, `ninja`, `meson`, `patch`
- `littlefs-python==0.19.0` ve `requests` (venv önerilir)

```bash
python3 -m venv .venv
.venv/bin/pip install littlefs-python==0.19.0 requests

# 1) Firmware arşivlerini indir + SHA-256 doğrula (build/firmware/)
.venv/bin/python tools/fetch_firmware.py

# 2) qemu-miwear kaynağını klonla, yamayı uygula, iki ABI için statik derle
tools/build_qemu_android.sh --arch all
#   -> app/src/main/jniLibs/{arm64-v8a,x86_64}/libbandqemu.so

# 3) NOR/NAND çalışma paketlerini üret (app/src/main/assets/band/)
.venv/bin/python tools/package_runtime.py

# 4) APK
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

`tools/build_all.sh` adımların tümünü sırayla çalıştırır.

`ANDROID_NDK_HOME` ayarlı değilse NDK `$ANDROID_HOME/ndk/28.2.13676358` veya
`/opt/android-sdk/ndk/28.2.13676358` yolunda aranır.

> Firmware ve QEMU ikilileri `.gitignore` ile dışlanmıştır; depoya yalnızca
> uygulama kaynakları, araçlar, yama ve belge gider. Yerel APK büyüklüğü
> firmware görüntüleri nedeniyle ~240 MB civarındadır.

## Mimari

```
app/src/main/java/com/zbd/bandemu/
  BandModel.kt         model tanımları (board, ekran, kimlik)
  EmulatorEngine.kt    QEMU süreci, QMP, ekran yakalama, dokunma, durum akışı
  BandScreenView.kt    ekranı panel yarıçapıyla çizen ve dokunmayı eşleyen view
  MainActivity.kt      model seçici / durum kartları
  EmulatorActivity.kt  canlı ekran + dokunma + açma/kapama
tools/
  fetch_firmware.py    OTA .bin paketlerini indirir, damgayı doğrular
  package_runtime.py   NOR (littlefs veya raw factory record) + NAND önekini üretir
  build_qemu_android.sh statik Android QEMU derlemesi (x86_64 + aarch64)
  patches/qemu-miwear-partial-nand.patch
  firmware-manifest.json
```

Tarayıcı erişim URL'si: `https://github.com/0xberkay/miband-emulator`

## English summary

Standalone Android emulator app for Xiaomi Smart Band 10 (`o66`), 10 Pro
(`p67`) and 11 (`q66`), built on a static cross-compiled `qemu-miwear`
BEST1503 core. Firmware is downloaded from a public archive by
`tools/fetch_firmware.py` and is not part of this repository. See the build
steps above; `tools/build_all.sh` runs them all.

## Lisans

Uygulama kodu GPL-3.0-or-later lisanslıdır (bkz. `LICENSE`). QEMU / qemu-miwear
GPL-2.0, firmware ise ilgili hak sahiplerine aittir; ayrıntılar `NOTICE.md`
dosyasındadır.
