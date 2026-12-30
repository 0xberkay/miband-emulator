<p align="center">
  <img src="docs/assets/hero.png" alt="Smart Band 9 Pro, 10, 10 Pro, 11, REDMI Watch 6, 7 ve Xiaomi Watch S5 için stok kadranları çalıştıran Mi Band Emulator" width="920">
</p>

<h1 align="center">Mi Band Emulator</h1>

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/English-15181B?style=for-the-badge" alt="English"></a>
  <a href="README.zh-CN.md"><img src="https://img.shields.io/badge/%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-15181B?style=for-the-badge" alt="简体中文"></a>
  <a href="README.hi.md"><img src="https://img.shields.io/badge/%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80-15181B?style=for-the-badge" alt="हिन्दी"></a>
  <a href="README.es.md"><img src="https://img.shields.io/badge/Espa%C3%B1ol-15181B?style=for-the-badge" alt="Español"></a>
  <a href="README.pt-BR.md"><img src="https://img.shields.io/badge/Portugu%C3%AAs%20(Brasil)-15181B?style=for-the-badge" alt="Português (Brasil)"></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-15181B?style=for-the-badge" alt="Русский"></a>
  <a href="README.tr.md"><img src="https://img.shields.io/badge/T%C3%BCrk%C3%A7e-FF6900?style=for-the-badge" alt="Türkçe"></a>
</p>

<p align="center">
  <b>Xiaomi Smart Band ve Watch stok firmware'ini Android'de çalıştırın.</b><br>
  Gerçek bir QEMU çekirdeğine sahip bağımsız bir uygulama — fiziksel bileklik, masaüstü veya ağ portu gerekmez.
</p>

<p align="center">
  <img alt="Platform: Android 11+" src="https://img.shields.io/badge/platform-Android%2011%2B-3ddc84?logo=android&logoColor=white">
  <img alt="Models: 8" src="https://img.shields.io/badge/models-8-ff8a2a">
  <img alt="Core: qemu-miwear" src="https://img.shields.io/badge/core-qemu--miwear-4a5568">
  <img alt="Language: Kotlin" src="https://img.shields.io/badge/language-Kotlin-7f52ff?logo=kotlin&logoColor=white">
  <img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue">
</p>

Mi Band Emulator, Xiaomi Smart Band **9**, **9 Pro**, **10**, **10 Pro** ve **11**, REDMI Watch **6** ve **7** ile Xiaomi Watch **S5** modellerinin **değiştirilmemiş stok firmware'ini** önyükleyen tek bir Android APK'sıdır. Bir model seçin, oluşturulan bileklik içinde açılışını izleyin ve gerçek firmware ile ekran ve dokunmatik üzerinden etkileşime girin. Emülasyon çekirdeği [`qemu-miwear`](https://github.com/AstralSightStudios/qemu-miwear) (BEST1503, BEST1502P ve BEST1700 makineleri) olup ekran QMP boruları üzerinden uygulamaya aktarılır.

> **Xiaomi ile bağlantılı değildir.** Orijinal firmware dosyaları depoya veya APK'ya **dahil değildir**. Uygulama, bir bileklik ilk kez başlatıldığında stok OTA paketini herkese açık firmware arşivinden indirir ve çalışma zamanı görüntülerini cihaz üzerinde oluşturur.

## Ekran görüntüleri

<p align="center">
  <img src="docs/assets/screens.png" alt="Uygulama içi ekran görüntüleri: bileklik seçici, cihaz listesi, ZBD kadranını çalıştıran canlı bileklik, hareket kontrolleri ve sensör kontrolleri" width="920">
</p>

<p align="center">
  <a href="docs/assets/screens/main.png">Bileklik seçici</a> ·
  <a href="docs/assets/screens/devices.png">Cihazlar</a> ·
  <a href="docs/assets/screens/emulator.png">Canlı bileklik</a> ·
  <a href="docs/assets/screens/gestures.png">Hareketler</a> ·
  <a href="docs/assets/screens/sensors.png">Sensörler</a>
</p>

## Tanıtım videosu

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4">
    <img src="docs/assets/promo/miband-emulator-promo-poster.webp" alt="33 saniyelik Mi Band Emulator tanıtım videosunu oynat" width="920">
  </a>
</p>

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4"><b>▶ 33 saniyelik tanıtım videosunu izle</b></a>
</p>

## Neden Mi Band Emulator

- **Tek uygulamada sekiz model.** Çalışırken model değiştirin; önceki oturum kapatılır.
- **Gerçek firmware, yeniden yazım yok.** Stok önyükleyici, çekirdek, Vela uygulamaları ve kadranlar emüle edilen SoC içinde olduğu gibi çalışır.
- **Masaüstü olmadan kurulum.** Firmware ilk başlatmada indirilir (SHA-256 doğrulanır) ve NOR/NAND/eMMC çalışma zamanı görüntüleri telefonda oluşturulur. Sonraki başlatmalar yerel paketi kullanır.
- **Doğrudan kadranla açılır.** Her model hem çevrimdışı hem de Bluetooth modunda önceden eşleştirilmiş olarak gelir; kurulum sihirbazı ve seçici atlanır: Band 10, 10 Pro ve 11'de yerleşik ZBD kadranı, diğer modellerde stok kadran.
- **Dokunmatik, hareketler ve sensörler.** Çoklu dokunma, kaydırma okları, yan tuşlar, pil, şarj cihazı ve termistör kontrolleri uygulamadan yapılabilir.
- **Düşük boyut.** Yamalı NAND arka ucu eksik sayfaları silinmiş `0xFF` olarak okuyduğundan bir model 528 MiB yerine ~100–280 MiB tutar (Watch S5 seyrek ~900 MiB eMMC görüntüsü kullanır).
- **İsteğe bağlı Bluetooth aktarımı.** Root ile emüle edilen bileklik telefonun gerçek Bluetooth denetleyicisini kullanabilir ve başka bir telefon veya PC ile eşleşebilir.

## Desteklenen modeller

| Model | Kart | Ekran | Dokunmatik | Firmware |
| --- | --- | --- | --- | --- |
| Smart Band 9 | `n66` | 192 × 490 | CST92xx | 3.1.35 |
| Smart Band 9 Pro | `n67` | 336 × 480 | CST9217 | 3.1.190 |
| Smart Band 10 | `o66` | 212 × 520 | CST9217 | 3.1.33 |
| Smart Band 10 Pro | `p67` | 336 × 480 | Zinitix | 3.101.043 |
| Smart Band 11 | `q66` | 212 × 520 | CST92xx | 4.100.139 |
| REDMI Watch 6 | `p65` | 432 × 514 | Zinitix + tuşlar | 3.100.043 |
| REDMI Watch 7 | `q65` | 432 × 514 | Hynitron + tuşlar | 4.100.121 |
| Xiaomi Watch S5 | `q63` | 466 × 466, yuvarlak | dokunmatik + tuşlar | 4.101.038 |

Ana ekrandaki **Cihazlar** panosu diğer qemu-miwear profillerini de listeler (Watch Q64 ve S6 46mm). Herkese açık bir arşivde firmware'leri bulunmadığından henüz çalıştırılamazlar.

## Özellikler

- **Gerçek zamanlı 3D bileklik seçici.** Bilekliği döndürmek için sürükleyin, hızlıca döndürmek için savurun; kendi haline bırakılırsa yavaşça döner. Çalışan bileklik canlı ekranını 3D model üzerinde gösterir.
- **Cam içinde açılış ilerlemesi.** Çalışma zamanı görüntüleri oluşturulup QEMU başlarken geçerli adım ve geçen süre bileklik ekranında görünür.
- **Ekran sadakati.** Ekran panelin köşe yarıçapıyla çizilir; dokunmatik panel koordinatlarına eşlenir.
- **Ekranı açık tutma.** Küçük bir "dürtme" uygulama ekranı açıkken ekranı uyanık tutar; karanlıkken çift dokunma ekranı uyandırır. `Arkada çalışmaya devam et` emülatörün arka planda sürmesini sağlar.
- **Kadran içe aktarma.** **Kadran** sekmesi Smart Band 9, 10, 10 Pro ve 11 için `.bin` kadran dosyası kabul eder. Dosya yerel başlık düzenine, modelin kadran sürümüne ve yuva boyutuna göre denetlenir, ardından başlık kimliği yuva kimliğiyle yeniden yazılır.
- **APK içinde firmware yok.** Yalnızca QEMU çekirdeği ve arayüz görselleri paketlenir.
- **Yalnızca yerel G/Ç.** QEMU ayrı bir süreç olarak çalışır ve QMP yalnızca borular üzerinden konuşur; Bluetooth aktarımı root yardımcısına yerel Unix soketi kullanır. Emülatör hiçbir ağ portu açmaz.

## Nasıl çalışır

<p align="center">
  <img src="docs/assets/architecture.svg" alt="Mimari: stok OTA firmware çalışma zamanı görüntülerine dönüşür, qemu-miwear bunları önyükler ve Android arayüzü QMP boruları üzerinden onunla konuşur" width="920">
</p>

1. Bir model için ilk başlatmada uygulama stok OTA arşivini alır, SHA-256 değerini doğrular ve çalışma zamanı görüntülerini cihaz üzerinde oluşturur.
2. Emüle edilen cihaz, statik bir musl ELF (`libbandqemu.so`) olarak paketlenen ve ayrı bir süreç olarak başlatılan yamalı `qemu-miwear` çekirdeği içinde önyüklenir.
3. Uygulama onunla QMP boruları üzerinden konuşur: ekran kareleri dışarı, dokunma ve hareketler içeri.
4. Firmware kendi arayüzünü çalıştırır; emüle edilen donanımın üzerindeki hiçbir şey taklit edilmez.

## Derleme

Gereksinimler (Linux, JDK 17):

- Android SDK: `platforms;android-37.1`, `build-tools`, `ndk;28.2.13676358`
- `git`, `curl`, `python3`, `clang`, `lld`, `llvm-*`, `bsdtar`, `ninja`, `meson`, `patch`
- `littlefs-python==0.19.0`, `Pillow==12.2.0` ve `requests` (venv önerilir)

```bash
python3 -m venv .venv
.venv/bin/pip install littlefs-python==0.19.0 Pillow==12.2.0 requests

# 1) Firmware arşivlerini indir ve SHA-256 doğrula (build/firmware/)
.venv/bin/python tools/fetch_firmware.py

# 2) qemu-miwear'ı klonla, yamaları uygula, her iki ABI için statik derle
tools/build_qemu_android.sh --arch all
#   -> app/src/main/jniLibs/{arm64-v8a,x86_64}/{libbandqemu.so,libh4relay.so}

# 3) (İsteğe bağlı) Test için yerel referans çalışma zamanı paketleri üret
.venv/bin/python tools/package_runtime.py

# 4) APK
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

`tools/build_all.sh` tüm adımları sırayla çalıştırır.

`tools/package_runtime.py` Band 10, 10 Pro ve 11'i kapsar. Band 9 Pro ve saatler için paketleri masaüstünde oluşturmak için uygulamanın kendi oluşturucusunu kullanın:

```bash
BAND_PACKS=/some/dir ./gradlew :app:testDebugUnitTest --tests '*buildsRealPacks*'
```

`ANDROID_NDK_HOME` ayarlanmamışsa NDK `$ANDROID_HOME/ndk/28.2.13676358` veya `/opt/android-sdk/ndk/28.2.13676358` konumunda aranır.

> Firmware ve QEMU ikilileri `.gitignore` ile git dışında tutulur; depoya yalnızca uygulama kaynakları, araçlar, yamalar ve belgeler girer.

## Varsayılan kadran

`tools/zbd_face.py` (`tools/package_runtime.py` tarafından kullanılır) ve cihaz üzerindeki paket oluşturucu (`FaceArt.kt` / `FaceRom.kt`), ROMFS inode ve sağlama toplamını geçerli tutarak fabrikada seçili kadranı ZBD tasarımıyla değiştirir. Firmware saat, dakika ve gün/ayı yerel widget'larla çizer; orijinal firmware arşivleri bozulmadan kalır.

Yerleşik ZBD kadranını uygulamada içe aktarmak veya geri yüklemek bilekliği yeniden başlatır ve çalışma zamanı görüntülerini yeniden oluşturur; `pack.version` içindeki paket damgası kadran hash'ini taşır. İçe aktarılan kadran model başına saklanır ve o modelin çalışma zamanı paketi bir sonraki oluşturuluşunda dahil edilir.

## Saat kontrolleri ve zaman

Saat hazır olduğunda alt çubuktan **Hareketler**'i açın ve oklarla belirtilen yöne kaydırın. **Dokun**, **Çift dokun** ve **Basılı tut** ekranın merkezini hedefler; doğrudan dokunma saat üzerinde her yerde çalışmaya devam eder. Saat modellerinde ayrıca **Ana tuş** ve **Yan tuş** bulunur — karanlık ekranları çift dokunmayla değil ana tuşla uyanır.

**Sensörler** geçerli oturum için pil göstergesini, şarj bağlantısını ve GPADC kanal 5'i (mV cinsinden termistör voltajı) sürer; termistör kaydırıcısı yalnızca bu kanala bağlı modellerde görünür (Band 9, 10, 10 Pro ve 11). Pil tahminlerinin değişmesi birkaç firmware yoklama döngüsü sürebilir.

Aynı kontroller Kotlin'de `EmulatorEngine.gesture()`, `sensors()` ve `setSensors()` ile kullanılabilir. Uygulamayı derlemeden önce 2. adımla iki QEMU çekirdeğini de yeniden derleyin: PMU yaması takvimi ve canlı sensör girişini sağlar. Her açılış RTC'yi Android yerel saatinden başlatır ve paketlenmiş firmware'in UTC+8 görüntüleme kaymasını telafi eder. Telefon saat dilimini değiştirdikten sonra bilekliği yeniden başlatın.

## Bluetooth aktarımı (deneysel, root)

Uygulamada **Bluetooth aktarımı**'nı açın, sonra bir bileklik başlatın. Uygulama root ister, Android Bluetooth'u geçici olarak kapatır ve telefonun HCI taşımasını — şu anda Samsung `/dev/scsc_h4_0` — açıp yamalı QEMU çekirdeğine yerel Unix soketi üzerinden sunan küçük bir root yardımcısı (`libh4relay.so`) başlatır. Emüle edilen bilekliğin firmware'i daha sonra gerçek denetleyiciyi yapılandırır, reklam verir ve GATT bağlantılarını fiziksel bir bileklik gibi yönetir.

**Gereksinimler ve sınırlamalar:**

- Root erişimi (su/Magisk) gerekir; uygulama ana ekranda ve emülatör ekranında bir `Bluetooth aktarımı` anahtarı gösterir.
- Aktarım etkinken telefonun kendi Bluetooth'u kapatılır, emülatör durduğunda geri yüklenir. Android'in Bluetooth yığını denetleyiciyi aynı anda kullanamayacağından merkezi uygulama (Mi Fitness, Band Studio vb.) **farklı** bir telefon veya bilgisayarda çalışmalıdır.
- BES'e özgü HCI başlatma opcode'ları QEMU tarafından yanıtlanır; standart HCI komutları sıraya alınıp gerçek denetleyiciye iletilir. Denetleyici/taşıma aynı anda tek bir bekleyen HCI komutuna ihtiyaç duyar.
- Şu anda yalnızca Samsung SCSC taşıması `/dev/scsc_h4_0` algılanır.
- Emülatör durduğunda denetleyici sıfırlanır; emüle edilen bileklik arka planda reklam vermeye devam etmez.
- Smart Band 10 (`o66`) ilk açılışı telefon donanımında TCG altında çok yavaş olabilir (açılış aşaması birkaç dakika sürebilir); Band 10 Pro (`p67`) ve Band 11 (`q66`) çok daha hızlı başlar.
- Emülatör ilk açılış eşleştirme akışını tamamlayamaz; bu yüzden her model sabit bir eşlikçi kimliğiyle önceden eşleştirilmiş olarak başlar ve doğrudan kadranına açılır. Aktarım Band 9 Pro veya saat modellerinde denenmedi ve gerçek bir denetleyici üzerinden eşlikçi uygulama bağlamak doğrulanmadı.

Bluetooth modu model başına ayrı bir profil kullanır; ancak çevrimdışı mod gibi zaten önceden eşleştirilmiş olarak başlar: dil seçici, kurulum sihirbazı veya eşleştirme ekranı gösterilmez. Aktarımı açıp kapatmak bilekliği ilgili profilde yeniden başlatır. Çevrimdışı mod kendi ön yapılandırılmış ZBD kadranını ve deposunu korur.

## Proje düzeni

```
app/src/main/java/com/zbd/bandemu/
  BandModel.kt         model tanımları (kart, ekran, kimlik, depolama düzeni)
  OtaPackage.kt        OTA zip'lerini ve Band 9 Pro kapsayıcısını okur
  RuntimePack.kt       firmware indirir, NOR ve NAND (YAFFS2) görüntülerini oluşturur
  EmmcImage.kt         Watch S5 eMMC görüntüsünü oluşturur (GPT + ROMFS bölümleri)
  EmulatorEngine.kt    QEMU süreci, QMP, ekran yakalama, dokunma, durum akışı
  BandScreenView.kt    ekranı panel köşe yarıçapıyla çizer ve dokunuşları eşler
  BandRenderer.kt      3D bileklik modellerini yansıma haritalarıyla aydınlatır
  FaceArt.kt/FaceRom.kt  cihaz üzerinde kadran değiştirme
  MainActivity.kt      model seçici / durum kartları
  EmulatorActivity.kt  canlı ekran + dokunma + güç
tools/
  fetch_firmware.py    OTA .bin paketlerini indirir, damgayı doğrular
  package_runtime.py   NOR (fabrika kimliği + önceden bağlı özellikler) ve NAND öneki üretir
  build_qemu_android.sh statik Android QEMU derlemesi (x86_64 + aarch64) ve root H4 aktarımı
  h4relay.c            root H4 aktarımı (/dev/scsc_h4_0 açar, QEMU için Unix soket köprüsü)
  make_docs_assets.py  README hero görselini ve ekran görüntüsü şeridini oluşturur
  patches/             qemu-miwear yamaları (kısmi NAND, ham HCI, RTC, saat/sensörler, ...)
  firmware-manifest.json
docs/assets/           README görselleri
```

## Arayüz görselleri

Metal plaka, yuva ve bileklik modelleri Blender'dan gelir. Tamamlanmış dosyalar `app/src/main/assets/ui` içine commit'lenmiştir; Blender yalnızca bunları değiştirmek için gerekir:

```sh
tools/pack_ui.py faces ATLAS_DIR build/ui/faces      # kadranlar, Pillow ve numpy gerekir
blender -b --python tools/render_ui.py -- build/ui/render build/ui/faces
tools/pack_ui.py pack build/ui/render build/ui/faces
```

Yalnızca bazı modelleri yeniden yapmak için `pack_ui.py drawn-faces` kullanın ve render için `UI_BANDS=watch6,watch7` ayarlayın; `pack` eksik render'ları atlar. Saatler 0.8 ölçekle modellenmiştir. `BandRenderer.kt` modelleri aynı stüdyodan render edilen yansıma haritalarıyla aydınlatır.

README hero görselini yenilemek için:

```sh
.venv/bin/python tools/make_docs_assets.py
```

## Katkılar ve atıflar

- **[qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)** — AstralSight Studios (QEMU 11.1.2 çatalı) — emülasyon çekirdeği, kart profilleri ve görüntü düzeni betikleri, GPL-2.0 altında. Bu proje kendi yamalarını `tools/patches/` altında uygular.
- **[QEMU](https://www.qemu.org/)** — üst kaynak emülatör, GPL-2.0 altında.
- **Barlow** — The Barlow Project Authors — arayüz yazı tipi, SIL Open Font License 1.1 (`licenses/Barlow-OFL.txt`).
- **Xiaomi / Mi Wear firmware** — stok OTA paketleri ilgili hak sahiplerinin mülkiyetindedir; burada paketlenmez veya yeniden dağıtılmaz.
- **Derleme araçları** — Alpine Linux statik paketleri (musl libc, glib, pixman), Android NDK / clang / lld, Blender ve Python paketleri `littlefs-python`, `Pillow`, `numpy`, `requests`. Hiçbiri APK içinde yeniden dağıtılmaz.

## Lisans

Uygulama kodu GPL-3.0-or-later altında lisanslanmıştır (`LICENSE`). Tam üçüncü taraf bildirimi için `NOTICE.md` dosyasına bakın.

## Google Play Store

**Bu uygulamanın Google Play Store'da yayınlanmasına izin verilmez.** Bu uygulamayı, APK'sını veya herhangi bir derlemesini Google Play Store üzerinden yükleme, yayınlama veya dağıtma izni verilmemiştir.
