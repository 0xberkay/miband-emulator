<p align="center">
  <img src="docs/assets/hero.png" alt="Mi Band Emulator Smart Band 9 Pro, 10, 10 Pro, 11, REDMI Watch 6, 7 और Xiaomi Watch S5 के स्टॉक वॉच फेस चला रहा है" width="920">
</p>

<h1 align="center">Mi Band Emulator</h1>

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/English-15181B?style=for-the-badge" alt="English"></a>
  <a href="README.zh-CN.md"><img src="https://img.shields.io/badge/%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-15181B?style=for-the-badge" alt="简体中文"></a>
  <a href="README.hi.md"><img src="https://img.shields.io/badge/%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80-FF6900?style=for-the-badge" alt="हिन्दी"></a>
  <a href="README.es.md"><img src="https://img.shields.io/badge/Espa%C3%B1ol-15181B?style=for-the-badge" alt="Español"></a>
  <a href="README.pt-BR.md"><img src="https://img.shields.io/badge/Portugu%C3%AAs%20(Brasil)-15181B?style=for-the-badge" alt="Português (Brasil)"></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-15181B?style=for-the-badge" alt="Русский"></a>
  <a href="README.tr.md"><img src="https://img.shields.io/badge/T%C3%BCrk%C3%A7e-15181B?style=for-the-badge" alt="Türkçe"></a>
</p>

<p align="center">
  <b>Android पर Xiaomi Smart Band और Watch का स्टॉक फर्मवेयर चलाएँ।</b><br>
  असली QEMU कोर के साथ एक स्वतंत्र ऐप — न कोई भौतिक बैंड, न डेस्कटॉप, न नेटवर्क पोर्ट।
</p>

<p align="center">
  <img alt="Platform: Android 11+" src="https://img.shields.io/badge/platform-Android%2011%2B-3ddc84?logo=android&logoColor=white">
  <img alt="Models: 8" src="https://img.shields.io/badge/models-8-ff8a2a">
  <img alt="Core: qemu-miwear" src="https://img.shields.io/badge/core-qemu--miwear-4a5568">
  <img alt="Language: Kotlin" src="https://img.shields.io/badge/language-Kotlin-7f52ff?logo=kotlin&logoColor=white">
  <img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue">
</p>

Mi Band Emulator एक ही Android APK है जो Xiaomi Smart Band **9**, **9 Pro**, **10**, **10 Pro** और **11**, REDMI Watch **6** और **7**, तथा Xiaomi Watch **S5** के **बिना बदले स्टॉक फर्मवेयर** को बूट करता है। एक मॉडल चुनें, उसे रेंडर किए गए बैंड के अंदर बूट होते देखें और स्क्रीन व टच के ज़रिए असली फर्मवेयर से इंटरैक्ट करें। एमुलेशन कोर [`qemu-miwear`](https://github.com/AstralSightStudios/qemu-miwear) (BEST1503, BEST1502P और BEST1700 मशीनें) है; डिस्प्ले QMP पाइप के ज़रिए ऐप में स्ट्रीम होता है।

> **Xiaomi से संबद्ध नहीं।** मूल फर्मवेयर फ़ाइलें रिपॉज़िटरी या APK में **शामिल नहीं** हैं। पहली बार बैंड शुरू करने पर ऐप सार्वजनिक फर्मवेयर आर्काइव से स्टॉक OTA पैकेज डाउनलोड करता है और डिवाइस पर उसके रनटाइम इमेज बनाता है।

## स्क्रीनशॉट

<p align="center">
  <img src="docs/assets/screens.png" alt="ऐप के स्क्रीनशॉट: बैंड पिकर, डिवाइस सूची, ZBD फेस चलाता लाइव बैंड, जेस्चर नियंत्रण और सेंसर नियंत्रण" width="920">
</p>

<p align="center">
  <a href="docs/assets/screens/main.png">बैंड पिकर</a> ·
  <a href="docs/assets/screens/devices.png">डिवाइस</a> ·
  <a href="docs/assets/screens/emulator.png">लाइव बैंड</a> ·
  <a href="docs/assets/screens/gestures.png">जेस्चर</a> ·
  <a href="docs/assets/screens/sensors.png">सेंसर</a>
</p>

## प्रोमो वीडियो

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4">
    <img src="docs/assets/promo/miband-emulator-promo-poster.webp" alt="33 सेकंड का Mi Band Emulator प्रोमो वीडियो चलाएँ" width="920">
  </a>
</p>

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4"><b>▶ 33 सेकंड का प्रोमो वीडियो देखें</b></a>
</p>

## Mi Band Emulator क्यों

- **एक ऐप में आठ मॉडल।** चलते हुए मॉडल बदलें; पिछला सत्र बंद हो जाता है।
- **असली फर्मवेयर, कोई दोबारा निर्माण नहीं।** स्टॉक बूटलोडर, कर्नेल, Vela ऐप्स और वॉच फेस एमुलेटेड SoC के अंदर जैसे हैं वैसे चलते हैं।
- **डेस्कटॉप के बिना सेटअप।** पहले लॉन्च पर फर्मवेयर डाउनलोड होता है (SHA-256 से सत्यापित) और NOR/NAND/eMMC रनटाइम इमेज फ़ोन पर बनते हैं। बाद के लॉन्च स्थानीय पैक का पुनः उपयोग करते हैं।
- **सीधे वॉच फेस पर बूट।** हर मॉडल ऑफ़लाइन और Bluetooth दोनों मोड में पहले से पेयर होकर आता है, सेटअप विज़ार्ड और पिकर छोड़कर: Band 10, 10 Pro और 11 पर अंतर्निहित ZBD फेस, बाकी मॉडलों पर स्टॉक फेस।
- **टच, जेस्चर और सेंसर।** मल्टी-टच, स्वाइप तीर, साइड की, बैटरी, चार्जर और थर्मिस्टर नियंत्रण ऐप से।
- **कम जगह।** पैच किया गया NAND बैकएंड गुम पेजों को मिटाए हुए `0xFF` के रूप में पढ़ता है, इसलिए एक मॉडल 528 MiB के बजाय ~100–280 MiB लेता है (Watch S5 विरल ~900 MiB eMMC इमेज का उपयोग करता है)।
- **वैकल्पिक Bluetooth पासथ्रू।** root के साथ, एमुलेटेड बैंड फ़ोन के असली Bluetooth कंट्रोलर को चला सकता है और किसी दूसरे फ़ोन या PC से पेयर कर सकता है।

## समर्थित मॉडल

| मॉडल | बोर्ड | स्क्रीन | टच | फर्मवेयर |
| --- | --- | --- | --- | --- |
| Smart Band 9 | `n66` | 192 × 490 | CST92xx | 3.1.35 |
| Smart Band 9 Pro | `n67` | 336 × 480 | CST9217 | 3.1.190 |
| Smart Band 10 | `o66` | 212 × 520 | CST9217 | 3.1.33 |
| Smart Band 10 Pro | `p67` | 336 × 480 | Zinitix | 3.101.043 |
| Smart Band 11 | `q66` | 212 × 520 | CST92xx | 4.100.139 |
| REDMI Watch 6 | `p65` | 432 × 514 | Zinitix + कुंजियाँ | 3.100.043 |
| REDMI Watch 7 | `q65` | 432 × 514 | Hynitron + कुंजियाँ | 4.100.121 |
| Xiaomi Watch S5 | `q63` | 466 × 466, गोल | टच + कुंजियाँ | 4.101.038 |

मुख्य स्क्रीन का **डिवाइस** पैनल अन्य qemu-miwear प्रोफ़ाइल (Watch Q64 और S6 46mm) भी सूचीबद्ध करता है। किसी सार्वजनिक आर्काइव में उनका फर्मवेयर न होने के कारण वे अभी चल नहीं सकते।

## सुविधाएँ

- **रीयल-टाइम 3D बैंड पिकर।** बैंड घुमाने के लिए खींचें, तेज़ी से घुमाने के लिए झटका दें; छोड़ दिया जाए तो धीरे-धीरे घूमता है। चलता बैंड 3D मॉडल पर अपनी लाइव स्क्रीन दिखाता है।
- **काँच के अंदर बूट प्रगति।** रनटाइम इमेज बनने और QEMU शुरू होने के दौरान मौजूदा चरण और बीता समय बैंड की स्क्रीन में दिखता है।
- **स्क्रीन निष्ठा।** स्क्रीन पैनल की कोने की त्रिज्या के साथ बनती है; टच को पैनल निर्देशांक पर मैप किया जाता है।
- **जागते रहें।** ऐप स्क्रीन खुला रहने पर एक छोटा "नज" डिस्प्ले जगाए रखता है; अँधेरे में डबल-टैप उसे जगाता है। `बैकग्राउंड में चलते रहें` एमुलेटर को पृष्ठभूमि में चलने देता है।
- **वॉच फेस आयात।** **वॉच फेस** टैब Smart Band 9, 10, 10 Pro और 11 के लिए `.bin` फेस फ़ाइल स्वीकार करता है। फ़ाइल को नेटिव हेडर लेआउट, मॉडल के फेस संस्करण और स्लॉट आकार के विरुद्ध जाँचा जाता है, फिर उसका हेडर id स्लॉट id में बदला जाता है।
- **APK में कोई फर्मवेयर नहीं।** केवल QEMU कोर और UI आर्टवर्क शामिल हैं।
- **केवल स्थानीय I/O।** QEMU अलग प्रोसेस के रूप में चलता है और QMP केवल पाइप पर बात करता है; Bluetooth पासथ्रू root हेल्पर के लिए स्थानीय Unix सॉकेट का उपयोग करता है। एमुलेटर कोई नेटवर्क पोर्ट नहीं खोलता।

## यह कैसे काम करता है

<p align="center">
  <img src="docs/assets/architecture.svg" alt="आर्किटेक्चर: स्टॉक OTA फर्मवेयर रनटाइम इमेज बनता है, qemu-miwear उन्हें बूट करता है, और Android UI QMP पाइप पर उससे बात करता है" width="920">
</p>

1. किसी मॉडल के पहले स्टार्ट पर ऐप स्टॉक OTA आर्काइव लाता है, उसका SHA-256 सत्यापित करता है और डिवाइस पर रनटाइम इमेज बनाता है।
2. एमुलेटेड डिवाइस पैच किए गए `qemu-miwear` कोर के अंदर बूट होता है — जो स्थिर musl ELF (`libbandqemu.so`) के रूप में पैक और अलग प्रोसेस के रूप में शुरू होता है।
3. ऐप उससे QMP पाइप पर बात करता है: स्क्रीन फ़्रेम बाहर, टच और जेस्चर अंदर।
4. फर्मवेयर अपना UI चलाता है; एमुलेटेड हार्डवेयर के ऊपर कुछ भी नकली नहीं है।

## बिल्ड

आवश्यकताएँ (Linux, JDK 17):

- Android SDK: `platforms;android-37.1`, `build-tools`, `ndk;28.2.13676358`
- `git`, `curl`, `python3`, `clang`, `lld`, `llvm-*`, `bsdtar`, `ninja`, `meson`, `patch`
- `littlefs-python==0.19.0`, `Pillow==12.2.0` और `requests` (venv अनुशंसित)

```bash
python3 -m venv .venv
.venv/bin/pip install littlefs-python==0.19.0 Pillow==12.2.0 requests

# 1) फर्मवेयर आर्काइव डाउनलोड करें और SHA-256 जाँचें (build/firmware/)
.venv/bin/python tools/fetch_firmware.py

# 2) qemu-miwear क्लोन करें, पैच लगाएँ, दोनों ABI के लिए स्थिर क्रॉस-कंपाइल करें
tools/build_qemu_android.sh --arch all
#   -> app/src/main/jniLibs/{arm64-v8a,x86_64}/{libbandqemu.so,libh4relay.so}

# 3) (वैकल्पिक) परीक्षण के लिए स्थानीय संदर्भ रनटाइम पैक बनाएँ
.venv/bin/python tools/package_runtime.py

# 4) APK
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

`tools/build_all.sh` सभी चरण क्रम से चलाता है।

`tools/package_runtime.py` Band 10, 10 Pro और 11 को कवर करता है। Band 9 Pro और घड़ियों के लिए डेस्कटॉप पर पैक बनाने हेतु ऐप के अपने बिल्डर का उपयोग करें:

```bash
BAND_PACKS=/some/dir ./gradlew :app:testDebugUnitTest --tests '*buildsRealPacks*'
```

यदि `ANDROID_NDK_HOME` सेट नहीं है, तो NDK `$ANDROID_HOME/ndk/28.2.13676358` या `/opt/android-sdk/ndk/28.2.13676358` में खोजा जाता है।

> फर्मवेयर और QEMU बाइनरी `.gitignore` द्वारा git से बाहर रखे जाते हैं; रिपॉज़िटरी में केवल ऐप सोर्स, टूल, पैच और दस्तावेज़ जाते हैं।

## डिफ़ॉल्ट वॉच फेस

`tools/zbd_face.py` (`tools/package_runtime.py` द्वारा प्रयुक्त) और डिवाइस पर पैक बिल्डर (`FaceArt.kt` / `FaceRom.kt`) फ़ैक्टरी में चुने गए फेस को ZBD डिज़ाइन से बदलते हैं, साथ ही ROMFS inode और checksum वैध रखते हैं। फर्मवेयर घंटे, मिनट और दिन/महीना नेटिव विजेट से बनाता है; मूल फर्मवेयर आर्काइव अक्षुण्ण रहते हैं।

ऐप में अंतर्निहित ZBD फेस आयात या पुनर्स्थापित करने से बैंड रीस्टार्ट होता है और उसकी रनटाइम इमेज फिर बनती हैं; `pack.version` में पैक स्टैम्प फेस हैश रखता है। आयातित फेस प्रति मॉडल संग्रहीत होता है और अगली बार उस मॉडल का रनटाइम पैक बनाते समय शामिल किया जाता है।

## घड़ी नियंत्रण और समय

घड़ी तैयार होने पर नीचे की बार में **जेस्चर** खोलें और तीरों से बताई दिशा में स्वाइप करें। **टैप**, **डबल टैप** और **दबाकर रखें** स्क्रीन के केंद्र को लक्षित करते हैं; सीधा टच घड़ी पर कहीं भी काम करता रहता है। घड़ी मॉडलों में **होम कुंजी** और **साइड कुंजी** भी हैं — उनकी अँधेरी स्क्रीन डबल टैप से नहीं, होम कुंजी से जागती है।

**सेंसर** वर्तमान सत्र के लिए बैटरी गेज, चार्जर कनेक्शन और GPADC चैनल 5 (mV में थर्मिस्टर वोल्टेज) चलाता है; थर्मिस्टर स्लाइडर केवल उस चैनल से जुड़े मॉडलों पर दिखता है (Band 9, 10, 10 Pro और 11)। बैटरी अनुमान बदलने में फर्मवेयर के कई पोलिंग चक्र लग सकते हैं।

यही नियंत्रण Kotlin में `EmulatorEngine.gesture()`, `sensors()` और `setSensors()` से उपलब्ध हैं। ऐप बनाने से पहले चरण 2 से दोनों QEMU कोर फिर से बनाएँ: PMU पैच कैलेंडर और लाइव सेंसर इनपुट देता है। हर बूट RTC को Android के स्थानीय समय से सेट करता है और बंडल किए गए फर्मवेयर के UTC+8 डिस्प्ले ऑफ़सेट की भरपाई करता है। फ़ोन का टाइमज़ोन बदलने पर बैंड रीस्टार्ट करें।

## Bluetooth पासथ्रू (प्रयोगात्मक, root)

ऐप में **Bluetooth पासथ्रू** चालू करें, फिर बैंड शुरू करें। ऐप root माँगता है, Android Bluetooth अस्थायी रूप से बंद करता है और एक छोटा root हेल्पर (`libh4relay.so`) शुरू करता है जो फ़ोन का HCI ट्रांसपोर्ट — वर्तमान में Samsung `/dev/scsc_h4_0` — खोलता है और उसे स्थानीय Unix सॉकेट के ज़रिए पैच किए गए QEMU कोर को देता है। फिर एमुलेटेड बैंड का फर्मवेयर असली कंट्रोलर कॉन्फ़िगर करता है, विज्ञापन करता है और भौतिक बैंड की तरह GATT कनेक्शन संभालता है।

**आवश्यकताएँ और सीमाएँ:**

- root पहुँच (su/Magisk) आवश्यक है; ऐप मुख्य स्क्रीन और एमुलेटर स्क्रीन में `Bluetooth पासथ्रू` टॉगल दिखाता है।
- पासथ्रू सक्रिय रहने पर फ़ोन का अपना Bluetooth बंद रहता है और एमुलेटर रुकने पर बहाल होता है। चूँकि Android का Bluetooth स्टैक उसी समय कंट्रोलर का उपयोग नहीं कर सकता, केंद्रीय ऐप (Mi Fitness, Band Studio आदि) को **दूसरे** फ़ोन या कंप्यूटर पर चलना चाहिए।
- BES-विशिष्ट HCI इनिशियलाइज़ेशन ऑपकोड का उत्तर QEMU देता है; मानक HCI कमांड क्रमबद्ध होकर असली कंट्रोलर को भेजे जाते हैं। कंट्रोलर/ट्रांसपोर्ट को एक बार में एक ही लंबित HCI कमांड चाहिए।
- वर्तमान में केवल Samsung SCSC ट्रांसपोर्ट `/dev/scsc_h4_0` पहचाना जाता है।
- एमुलेटर रुकने पर कंट्रोलर रीसेट होता है ताकि एमुलेटेड बैंड पृष्ठभूमि में विज्ञापन न करता रहे।
- TCG के तहत फ़ोन हार्डवेयर पर Smart Band 10 (`o66`) का पहला बूट बहुत धीमा हो सकता है (बूट चरण कई मिनट ले सकता है); Band 10 Pro (`p67`) और Band 11 (`q66`) बहुत तेज़ शुरू होते हैं।
- एमुलेटर पहले बूट का पेयरिंग फ़्लो पूरा नहीं कर सकता, इसलिए हर मॉडल एक निश्चित साथी पहचान के साथ पहले से पेयर होकर शुरू होता है और सीधे अपने वॉच फेस पर बूट होता है। Band 9 Pro या घड़ी मॉडलों पर पासथ्रू आज़माया नहीं गया है, और असली कंट्रोलर पर साथी ऐप जोड़ना असत्यापित है।

Bluetooth मोड प्रति मॉडल अलग प्रोफ़ाइल का उपयोग करता है, पर ऑफ़लाइन मोड की तरह पहले से पेयर होकर शुरू होता है: भाषा चयनकर्ता, सेटअप विज़ार्ड या पेयरिंग स्क्रीन नहीं दिखती। पासथ्रू चालू/बंद करने पर बैंड संबंधित प्रोफ़ाइल में रीस्टार्ट होता है। ऑफ़लाइन मोड अपना पहले से कॉन्फ़िगर किया ZBD वॉच फेस और स्टोरेज रखता है।

## परियोजना संरचना

```
app/src/main/java/com/zbd/bandemu/
  BandModel.kt         मॉडल परिभाषाएँ (बोर्ड, स्क्रीन, पहचान, स्टोरेज लेआउट)
  OtaPackage.kt        OTA zip और Band 9 Pro कंटेनर पढ़ता है
  RuntimePack.kt       फर्मवेयर डाउनलोड करता है, NOR और NAND (YAFFS2) इमेज बनाता है
  EmmcImage.kt         Watch S5 eMMC इमेज बनाता है (GPT + ROMFS पार्टीशन)
  EmulatorEngine.kt    QEMU प्रोसेस, QMP, स्क्रीन कैप्चर, टच, स्थिति स्ट्रीम
  BandScreenView.kt    पैनल कोने की त्रिज्या से स्क्रीन बनाता है और टच मैप करता है
  BandRenderer.kt      परावर्तन मैप से 3D बैंड मॉडल को रोशन करता है
  FaceArt.kt/FaceRom.kt  डिवाइस पर वॉच फेस बदलना
  MainActivity.kt      मॉडल पिकर / स्टेटस कार्ड
  EmulatorActivity.kt  लाइव स्क्रीन + टच + पावर
tools/
  fetch_firmware.py    OTA .bin पैकेज डाउनलोड करता है, स्टैम्प जाँचता है
  package_runtime.py   NOR (फ़ैक्टरी पहचान + प्रीबाउंड props) और NAND प्रीफ़िक्स बनाता है
  build_qemu_android.sh स्थिर Android QEMU बिल्ड (x86_64 + aarch64) और root H4 रिले
  h4relay.c            root H4 रिले (/dev/scsc_h4_0 खोलता है, QEMU के लिए Unix सॉकेट ब्रिज)
  make_docs_assets.py  README हीरो इमेज और स्क्रीनशॉट पट्टी बनाता है
  patches/             qemu-miwear पैच (आंशिक NAND, कच्चा HCI, RTC, घड़ी/सेंसर, ...)
  firmware-manifest.json
docs/assets/           README चित्र
```

## इंटरफ़ेस आर्टवर्क

धातु प्लेट, डॉक और बैंड मॉडल Blender से आए हैं। तैयार फ़ाइलें `app/src/main/assets/ui` में कमिट हैं, इसलिए उन्हें बदलने के लिए ही Blender की ज़रूरत है:

```sh
tools/pack_ui.py faces ATLAS_DIR build/ui/faces      # वॉच फेस, Pillow और numpy चाहिए
blender -b --python tools/render_ui.py -- build/ui/render build/ui/faces
tools/pack_ui.py pack build/ui/render build/ui/faces
```

केवल कुछ मॉडल दोबारा बनाने के लिए `pack_ui.py drawn-faces` का उपयोग करें और रेंडर के लिए `UI_BANDS=watch6,watch7` सेट करें; `pack` गुम रेंडर छोड़ देता है। घड़ियाँ 0.8 स्केल पर मॉडल की गई हैं। `BandRenderer.kt` उन्हीं स्टूडियो से रेंडर किए परावर्तन मैप से मॉडलों को रोशन करता है।

README हीरो इमेज ताज़ा करने के लिए:

```sh
.venv/bin/python tools/make_docs_assets.py
```

## श्रेय और एट्रिब्यूशन

- **[qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)** — AstralSight Studios (QEMU 11.1.2 का फ़ोर्क) — एमुलेशन कोर, बोर्ड प्रोफ़ाइल और इमेज लेआउट स्क्रिप्ट, GPL-2.0 के अंतर्गत। यह प्रोजेक्ट `tools/patches/` के अंतर्गत अपने पैच लगाता है।
- **[QEMU](https://www.qemu.org/)** — अपस्ट्रीम एमुलेटर, GPL-2.0 के अंतर्गत।
- **Barlow** — The Barlow Project Authors — इंटरफ़ेस टाइपफ़ेस, SIL Open Font License 1.1 (`licenses/Barlow-OFL.txt`) के अंतर्गत।
- **Xiaomi / Mi Wear फर्मवेयर** — स्टॉक OTA पैकेज उनके संबंधित अधिकार धारकों की संपत्ति हैं और यहाँ न बंडल किए जाते हैं न पुनर्वितरित।
- **बिल्ड-टाइम टूल** — Alpine Linux स्थिर पैकेज (musl libc, glib, pixman), Android NDK / clang / lld, Blender, और Python पैकेज `littlefs-python`, `Pillow`, `numpy`, `requests`। इनमें से कोई भी APK में पुनर्वितरित नहीं होता।

## लाइसेंस

ऐप कोड GPL-3.0-or-later के अंतर्गत लाइसेंस प्राप्त है (`LICENSE` देखें)। पूर्ण तृतीय-पक्ष नोटिस के लिए `NOTICE.md` देखें।

## Google Play Store

**इस ऐप को Google Play Store पर प्रकाशित करने की अनुमति नहीं है।** Google Play Store के ज़रिए इस ऐप, इसके APK या इसके किसी भी बिल्ड को अपलोड, प्रकाशित या वितरित करने की कोई अनुमति नहीं दी गई है।
