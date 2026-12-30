<p align="center">
  <img src="docs/assets/hero.png" alt="Mi Band Emulator ejecutando esferas de fábrica para Smart Band 9 Pro, 10, 10 Pro, 11, REDMI Watch 6, 7 y Xiaomi Watch S5" width="920">
</p>

<h1 align="center">Mi Band Emulator</h1>

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/English-15181B?style=for-the-badge" alt="English"></a>
  <a href="README.zh-CN.md"><img src="https://img.shields.io/badge/%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-15181B?style=for-the-badge" alt="简体中文"></a>
  <a href="README.hi.md"><img src="https://img.shields.io/badge/%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80-15181B?style=for-the-badge" alt="हिन्दी"></a>
  <a href="README.es.md"><img src="https://img.shields.io/badge/Espa%C3%B1ol-FF6900?style=for-the-badge" alt="Español"></a>
  <a href="README.pt-BR.md"><img src="https://img.shields.io/badge/Portugu%C3%AAs%20(Brasil)-15181B?style=for-the-badge" alt="Português (Brasil)"></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-15181B?style=for-the-badge" alt="Русский"></a>
  <a href="README.tr.md"><img src="https://img.shields.io/badge/T%C3%BCrk%C3%A7e-15181B?style=for-the-badge" alt="Türkçe"></a>
</p>

<p align="center">
  <b>Ejecuta firmware de fábrica de Xiaomi Smart Band y Watch en Android.</b><br>
  Una app independiente con un núcleo QEMU real: sin pulsera física, sin ordenador y sin puerto de red.
</p>

<p align="center">
  <img alt="Platform: Android 11+" src="https://img.shields.io/badge/platform-Android%2011%2B-3ddc84?logo=android&logoColor=white">
  <img alt="Models: 8" src="https://img.shields.io/badge/models-8-ff8a2a">
  <img alt="Core: qemu-miwear" src="https://img.shields.io/badge/core-qemu--miwear-4a5568">
  <img alt="Language: Kotlin" src="https://img.shields.io/badge/language-Kotlin-7f52ff?logo=kotlin&logoColor=white">
  <img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue">
</p>

Mi Band Emulator es un único APK de Android que arranca el **firmware de fábrica sin modificar** de Xiaomi Smart Band **9**, **9 Pro**, **10**, **10 Pro** y **11**, REDMI Watch **6** y **7**, y Xiaomi Watch **S5**. Elige un modelo, mira cómo arranca dentro de una pulsera renderizada e interactúa con el firmware real a través de la pantalla y el táctil. El núcleo de emulación es [`qemu-miwear`](https://github.com/AstralSightStudios/qemu-miwear) (máquinas BEST1503, BEST1502P y BEST1700); la pantalla se transmite a la app mediante tuberías QMP.

> **No afiliado a Xiaomi.** Los archivos de firmware originales **no** están incluidos en el repositorio ni en el APK. La app descarga el paquete OTA de fábrica desde un archivo público de firmware la primera vez que se inicia una pulsera y construye sus imágenes de ejecución en el dispositivo.

## Capturas de pantalla

<p align="center">
  <img src="docs/assets/screens.png" alt="Capturas de la app: selector de pulseras, lista de dispositivos, pulsera en vivo con la esfera ZBD, controles de gestos y controles de sensores" width="920">
</p>

<p align="center">
  <a href="docs/assets/screens/main.png">Selector de pulseras</a> ·
  <a href="docs/assets/screens/devices.png">Dispositivos</a> ·
  <a href="docs/assets/screens/emulator.png">Pulsera en vivo</a> ·
  <a href="docs/assets/screens/gestures.png">Gestos</a> ·
  <a href="docs/assets/screens/sensors.png">Sensores</a>
</p>

## Vídeo promocional

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4">
    <img src="docs/assets/promo/miband-emulator-promo-poster.webp" alt="Reproducir el vídeo promocional de 33 segundos de Mi Band Emulator" width="920">
  </a>
</p>

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4"><b>▶ Ver el vídeo promocional de 33 segundos</b></a>
</p>

## Por qué Mi Band Emulator

- **Ocho modelos en una app.** Cambia de modelo en marcha; la sesión anterior se cierra.
- **Firmware real, sin reimplementaciones.** El gestor de arranque, el kernel, las apps Vela y las esferas de fábrica se ejecutan tal cual dentro del SoC emulado.
- **Configuración sin ordenador.** El firmware se descarga en el primer inicio (verificado con SHA-256) y las imágenes de ejecución NOR/NAND/eMMC se generan en el teléfono. Los inicios posteriores reutilizan el paquete local.
- **Arranca directo en una esfera.** Cada modelo viene preemparejado en modo sin conexión y Bluetooth, saltándose el asistente y el selector: la esfera ZBD integrada en Band 10, 10 Pro y 11, la esfera de fábrica en el resto.
- **Táctil, gestos y sensores.** Multitáctil, flechas de deslizamiento, teclas laterales, batería, cargador y controles de termistor desde la app.
- **Huella reducida.** Un backend NAND parcheado lee las páginas ausentes como `0xFF` borrado, así que un modelo ocupa ~100–280 MiB en vez de 528 MiB (Watch S5 usa una imagen eMMC dispersa de ~900 MiB).
- **Paso de Bluetooth opcional.** Con root, la pulsera emulada puede usar el controlador Bluetooth real del teléfono y emparejarse con otro teléfono o PC.

## Modelos compatibles

| Modelo | Placa | Pantalla | Táctil | Firmware |
| --- | --- | --- | --- | --- |
| Smart Band 9 | `n66` | 192 × 490 | CST92xx | 3.1.35 |
| Smart Band 9 Pro | `n67` | 336 × 480 | CST9217 | 3.1.190 |
| Smart Band 10 | `o66` | 212 × 520 | CST9217 | 3.1.33 |
| Smart Band 10 Pro | `p67` | 336 × 480 | Zinitix | 3.101.043 |
| Smart Band 11 | `q66` | 212 × 520 | CST92xx | 4.100.139 |
| REDMI Watch 6 | `p65` | 432 × 514 | Zinitix + teclas | 3.100.043 |
| REDMI Watch 7 | `q65` | 432 × 514 | Hynitron + teclas | 4.100.121 |
| Xiaomi Watch S5 | `q63` | 466 × 466, redonda | táctil + teclas | 4.101.038 |

El panel **Dispositivos** de la pantalla principal también muestra los demás perfiles de qemu-miwear (Watch Q64 y S6 46mm). Aún no se pueden ejecutar porque ningún archivo público contiene su firmware.

## Funciones

- **Selector de pulseras 3D en tiempo real.** Arrastra para girar una pulsera, desliza para hacerla girar; si la dejas quieta, gira despacio. Una pulsera en marcha muestra su pantalla en vivo sobre el modelo 3D.
- **Progreso de arranque en el cristal.** El paso actual y el tiempo transcurrido aparecen dentro de la pantalla de la pulsera mientras se construyen las imágenes de ejecución y arranca QEMU.
- **Fidelidad de pantalla.** La pantalla se dibuja con el radio de esquina del panel; el táctil se asigna a las coordenadas del panel.
- **Mantener despierta.** Un pequeño "empujón" mantiene la pantalla encendida mientras la app está visible; doble toque la despierta a oscuras. `Seguir en segundo plano` permite que el emulador continúe en segundo plano.
- **Importar esfera.** La pestaña **Esfera** acepta un archivo `.bin` para Smart Band 9, 10, 10 Pro y 11. El archivo se comprueba contra el diseño de cabecera nativo, la versión de esfera del modelo y el tamaño de ranura; después su id de cabecera se reescribe con el id de la ranura.
- **Sin firmware en el APK.** Solo se incluyen el núcleo QEMU y el arte de la interfaz.
- **E/S solo local.** QEMU se ejecuta como proceso aparte y QMP solo habla por tuberías; el paso de Bluetooth usa un socket Unix local a un ayudante root. El emulador no abre ningún puerto de red.

## Cómo funciona

<p align="center">
  <img src="docs/assets/architecture.svg" alt="Arquitectura: el firmware OTA de fábrica se convierte en imágenes de ejecución, qemu-miwear las arranca y la interfaz Android habla con él por tuberías QMP" width="920">
</p>

1. En el primer inicio de un modelo, la app descarga el archivo OTA de fábrica, verifica su SHA-256 y construye las imágenes de ejecución en el dispositivo.
2. El dispositivo emulado arranca dentro del núcleo `qemu-miwear` parcheado, empaquetado como ELF estático musl (`libbandqemu.so`) y lanzado como proceso aparte.
3. La app habla con él por tuberías QMP: salen fotogramas de pantalla, entran toques y gestos.
4. El firmware ejecuta su propia interfaz; nada por encima del hardware emulado está simulado.

## Compilación

Requisitos (Linux, JDK 17):

- Android SDK: `platforms;android-37.1`, `build-tools`, `ndk;28.2.13676358`
- `git`, `curl`, `python3`, `clang`, `lld`, `llvm-*`, `bsdtar`, `ninja`, `meson`, `patch`
- `littlefs-python==0.19.0`, `Pillow==12.2.0` y `requests` (se recomienda un venv)

```bash
python3 -m venv .venv
.venv/bin/pip install littlefs-python==0.19.0 Pillow==12.2.0 requests

# 1) Descargar archivos de firmware y verificar SHA-256 (build/firmware/)
.venv/bin/python tools/fetch_firmware.py

# 2) Clonar qemu-miwear, aplicar los parches y compilar estáticamente para ambas ABI
tools/build_qemu_android.sh --arch all
#   -> app/src/main/jniLibs/{arm64-v8a,x86_64}/{libbandqemu.so,libh4relay.so}

# 3) (Opcional) Generar paquetes de ejecución de referencia locales para pruebas
.venv/bin/python tools/package_runtime.py

# 4) APK
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

`tools/build_all.sh` ejecuta todos los pasos en orden.

`tools/package_runtime.py` cubre Band 10, 10 Pro y 11. Para construir paquetes de Band 9 Pro y los relojes en un ordenador, deja que lo haga el propio constructor de la app:

```bash
BAND_PACKS=/some/dir ./gradlew :app:testDebugUnitTest --tests '*buildsRealPacks*'
```

Si `ANDROID_NDK_HOME` no está definido, el NDK se busca en `$ANDROID_HOME/ndk/28.2.13676358` o `/opt/android-sdk/ndk/28.2.13676358`.

> El firmware y los binarios QEMU quedan excluidos de git mediante `.gitignore`; al repositorio solo van las fuentes de la app, herramientas, parches y documentación.

## Esfera predeterminada

`tools/zbd_face.py` (usado por `tools/package_runtime.py`) y el constructor de paquetes en el dispositivo (`FaceArt.kt` / `FaceRom.kt`) sustituyen la esfera seleccionada de fábrica por el diseño ZBD manteniendo válidos el inodo y la suma de comprobación de ROMFS. El firmware dibuja horas, minutos y día/mes con widgets nativos; los archivos originales de firmware permanecen intactos.

Importar o restaurar la esfera ZBD integrada en la app reinicia la pulsera y reconstruye sus imágenes de ejecución; el sello del paquete en `pack.version` incluye el hash de la esfera. La esfera importada se guarda por modelo y se incluye la próxima vez que se construya el paquete de ejecución de ese modelo.

## Controles del reloj y hora

Cuando el reloj esté listo, abre **Gestos** en la barra inferior y usa las flechas para deslizar en la dirección indicada. **Toque**, **Doble toque** y **Mantener** apuntan al centro de la pantalla; el toque directo sigue funcionando en cualquier punto del reloj. Los modelos de reloj también tienen **Tecla Inicio** y **Tecla lateral**; su pantalla oscura se enciende con la tecla Inicio, no con doble toque.

**Sensores** controla el indicador de batería, la conexión del cargador y el canal 5 de GPADC (voltaje del termistor en mV) para la sesión actual; el deslizador del termistor solo aparece en los modelos cableados a ese canal (Band 9, 10, 10 Pro y 11). Las estimaciones de batería pueden tardar varios ciclos de sondeo del firmware en cambiar.

Los mismos controles están disponibles en Kotlin mediante `EmulatorEngine.gesture()`, `sensors()` y `setSensors()`. Recompila ambos núcleos QEMU con el paso 2 antes de compilar la app: el parche de PMU proporciona el calendario y la entrada de sensores en vivo. Cada arranque inicializa el RTC con la hora local de Android, compensando el desfase de visualización UTC+8 del firmware incluido. Reinicia la pulsera tras cambiar la zona horaria del teléfono.

## Paso de Bluetooth (experimental, root)

Activa **Paso de Bluetooth** en la app y luego inicia una pulsera. La app pide root, apaga temporalmente el Bluetooth de Android y lanza un pequeño ayudante root (`libh4relay.so`) que abre el transporte HCI del teléfono —actualmente Samsung `/dev/scsc_h4_0`— y lo expone al núcleo QEMU parcheado mediante un socket Unix local. El firmware de la pulsera emulada configura entonces el controlador real, anuncia y gestiona conexiones GATT como una pulsera física.

**Requisitos y limitaciones:**

- Se requiere acceso root (su/Magisk); la app muestra un interruptor `Paso de Bluetooth` en la pantalla principal y en la pantalla del emulador.
- El Bluetooth propio del teléfono se desactiva mientras el paso está activo y se restaura al detener el emulador. Como la pila Bluetooth de Android no puede usar el controlador a la vez, la app central (Mi Fitness, Band Studio, etc.) debe ejecutarse en **otro** teléfono u ordenador.
- Los opcodes de inicialización HCI específicos de BES los responde QEMU; los comandos HCI estándar se serializan y reenvían al controlador real. El controlador/transporte necesita un solo comando HCI pendiente a la vez.
- Solo se detecta actualmente el transporte SCSC de Samsung `/dev/scsc_h4_0`.
- El controlador se reinicia al detener el emulador para que la pulsera emulada no siga anunciándose en segundo plano.
- El primer arranque de Smart Band 10 (`o66`) puede ser muy lento en hardware de teléfono con TCG (su fase de arranque puede tardar varios minutos); Band 10 Pro (`p67`) y Band 11 (`q66`) arrancan mucho más rápido.
- El emulador no puede completar el flujo de emparejamiento de primer arranque, así que cada modelo arranca preemparejado con una identidad fija y va directo a su esfera. No se ha probado el paso en Band 9 Pro ni en los modelos de reloj, y conectar una app compañera a través de un controlador real no está verificado.

El modo Bluetooth usa un perfil aparte por modelo, pero igual que el modo sin conexión arranca ya preemparejado: no se muestra selector de idioma, asistente de configuración ni pantalla de emparejamiento. Activar o desactivar el paso reinicia la pulsera en el perfil correspondiente. El modo sin conexión conserva su propia esfera ZBD preconfigurada y su almacenamiento.

## Estructura del proyecto

```
app/src/main/java/com/zbd/bandemu/
  BandModel.kt         definiciones de modelo (placa, pantalla, identidad, diseño de almacenamiento)
  OtaPackage.kt        lee zips OTA y el contenedor de Band 9 Pro
  RuntimePack.kt       descarga firmware, construye las imágenes NOR y NAND (YAFFS2)
  EmmcImage.kt         construye la imagen eMMC de Watch S5 (GPT + particiones ROMFS)
  EmulatorEngine.kt    proceso QEMU, QMP, captura de pantalla, táctil, flujo de estado
  BandScreenView.kt    dibuja la pantalla con el radio del panel y asigna toques
  BandRenderer.kt      ilumina los modelos 3D de pulsera con mapas de reflexión
  FaceArt.kt/FaceRom.kt  sustitución de esfera en el dispositivo
  MainActivity.kt      selector de modelos / tarjetas de estado
  EmulatorActivity.kt  pantalla en vivo + táctil + energía
tools/
  fetch_firmware.py    descarga paquetes OTA .bin y verifica el sello
  package_runtime.py   genera NOR (identidad de fábrica + props previnculadas) y prefijo NAND
  build_qemu_android.sh compilación estática de QEMU Android (x86_64 + aarch64) y relé H4 root
  h4relay.c            relé H4 root (abre /dev/scsc_h4_0, puente socket Unix para QEMU)
  make_docs_assets.py  genera la imagen hero del README y la tira de capturas
  patches/             parches de qemu-miwear (NAND parcial, HCI en bruto, RTC, reloj/sensores, ...)
  firmware-manifest.json
docs/assets/           imágenes del README
```

## Arte de la interfaz

La placa metálica, la base y los modelos de pulsera salen de Blender. Los archivos finales están confirmados en `app/src/main/assets/ui`, así que Blender solo hace falta para cambiarlos:

```sh
tools/pack_ui.py faces ATLAS_DIR build/ui/faces      # esferas, requiere Pillow y numpy
blender -b --python tools/render_ui.py -- build/ui/render build/ui/faces
tools/pack_ui.py pack build/ui/render build/ui/faces
```

Para rehacer solo algunos modelos, usa `pack_ui.py drawn-faces` y define `UI_BANDS=watch6,watch7` para el render; `pack` omite los renders que falten. Los relojes están modelados a escala 0,8. `BandRenderer.kt` ilumina los modelos con mapas de reflexión renderizados desde el mismo estudio.

Para refrescar la imagen hero del README:

```sh
.venv/bin/python tools/make_docs_assets.py
```

## Créditos y atribución

- **[qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)** de AstralSight Studios (fork de QEMU 11.1.2) — el núcleo de emulación, perfiles de placa y scripts de diseño de imágenes, bajo GPL-2.0. Este proyecto aplica sus propios parches en `tools/patches/`.
- **[QEMU](https://www.qemu.org/)** — el emulador original, bajo GPL-2.0.
- **Barlow** de The Barlow Project Authors — tipografía de la interfaz, bajo SIL Open Font License 1.1 (`licenses/Barlow-OFL.txt`).
- **Firmware Xiaomi / Mi Wear** — los paquetes OTA de fábrica son propiedad de sus respectivos titulares y no se incluyen ni redistribuyen aquí.
- **Herramientas de compilación** — paquetes estáticos de Alpine Linux (musl libc, glib, pixman), Android NDK / clang / lld, Blender y los paquetes Python `littlefs-python`, `Pillow`, `numpy`, `requests`. Ninguno se redistribuye en el APK.

## Licencia

El código de la app está licenciado bajo GPL-3.0-or-later (ver `LICENSE`). Consulta `NOTICE.md` para el aviso completo de terceros.

## Google Play Store

**Esta app no está permitida en Google Play Store.** No se concede permiso para subir, publicar o distribuir esta app, su APK ni ninguna compilación suya a través de Google Play Store.
