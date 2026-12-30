<p align="center">
  <img src="docs/assets/hero.png" alt="Mi Band Emulator rodando mostradores de fábrica para Smart Band 9 Pro, 10, 10 Pro, 11, REDMI Watch 6, 7 e Xiaomi Watch S5" width="920">
</p>

<h1 align="center">Mi Band Emulator</h1>

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/English-15181B?style=for-the-badge" alt="English"></a>
  <a href="README.zh-CN.md"><img src="https://img.shields.io/badge/%E7%AE%80%E4%BD%93%E4%B8%AD%E6%96%87-15181B?style=for-the-badge" alt="简体中文"></a>
  <a href="README.hi.md"><img src="https://img.shields.io/badge/%E0%A4%B9%E0%A4%BF%E0%A4%A8%E0%A5%8D%E0%A4%A6%E0%A5%80-15181B?style=for-the-badge" alt="हिन्दी"></a>
  <a href="README.es.md"><img src="https://img.shields.io/badge/Espa%C3%B1ol-15181B?style=for-the-badge" alt="Español"></a>
  <a href="README.pt-BR.md"><img src="https://img.shields.io/badge/Portugu%C3%AAs%20(Brasil)-FF6900?style=for-the-badge" alt="Português (Brasil)"></a>
  <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-15181B?style=for-the-badge" alt="Русский"></a>
  <a href="README.tr.md"><img src="https://img.shields.io/badge/T%C3%BCrk%C3%A7e-15181B?style=for-the-badge" alt="Türkçe"></a>
</p>

<p align="center">
  <b>Rode firmware original do Xiaomi Smart Band e Watch no Android.</b><br>
  Um app independente com um núcleo QEMU real — sem pulseira física, sem desktop e sem porta de rede.
</p>

<p align="center">
  <img alt="Platform: Android 11+" src="https://img.shields.io/badge/platform-Android%2011%2B-3ddc84?logo=android&logoColor=white">
  <img alt="Models: 8" src="https://img.shields.io/badge/models-8-ff8a2a">
  <img alt="Core: qemu-miwear" src="https://img.shields.io/badge/core-qemu--miwear-4a5568">
  <img alt="Language: Kotlin" src="https://img.shields.io/badge/language-Kotlin-7f52ff?logo=kotlin&logoColor=white">
  <img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue">
</p>

O Mi Band Emulator é um único APK para Android que inicializa o **firmware original sem modificações** do Xiaomi Smart Band **9**, **9 Pro**, **10**, **10 Pro** e **11**, REDMI Watch **6** e **7**, e Xiaomi Watch **S5**. Escolha um modelo, veja-o inicializar dentro de uma pulseira renderizada e interaja com o firmware real pela tela e pelo toque. O núcleo de emulação é o [`qemu-miwear`](https://github.com/AstralSightStudios/qemu-miwear) (máquinas BEST1503, BEST1502P e BEST1700); a tela é transmitida ao app por pipes QMP.

> **Sem vínculo com a Xiaomi.** Os arquivos de firmware originais **não** estão incluídos no repositório nem no APK. O app baixa o pacote OTA de fábrica de um arquivo público de firmware na primeira vez que uma pulseira é iniciada e monta as imagens de runtime no dispositivo.

## Capturas de tela

<p align="center">
  <img src="docs/assets/screens.png" alt="Capturas do app: seletor de pulseiras, lista de dispositivos, pulseira ao vivo com o mostrador ZBD, controles de gestos e controles de sensores" width="920">
</p>

<p align="center">
  <a href="docs/assets/screens/main.png">Seletor de pulseiras</a> ·
  <a href="docs/assets/screens/devices.png">Dispositivos</a> ·
  <a href="docs/assets/screens/emulator.png">Pulseira ao vivo</a> ·
  <a href="docs/assets/screens/gestures.png">Gestos</a> ·
  <a href="docs/assets/screens/sensors.png">Sensores</a>
</p>

## Vídeo promocional

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4">
    <img src="docs/assets/promo/miband-emulator-promo-poster.webp" alt="Reproduzir o vídeo promocional de 33 segundos do Mi Band Emulator" width="920">
  </a>
</p>

<p align="center">
  <a href="docs/assets/promo/miband-emulator-promo.mp4"><b>▶ Assistir ao vídeo promocional de 33 segundos</b></a>
</p>

## Por que o Mi Band Emulator

- **Oito modelos em um app.** Troque de modelo em execução; a sessão anterior é encerrada.
- **Firmware real, sem reimplementação.** O bootloader, o kernel, os apps Vela e os mostradores de fábrica rodam como estão dentro do SoC emulado.
- **Configuração sem desktop.** O firmware é baixado na primeira inicialização (verificado com SHA-256) e as imagens de runtime NOR/NAND/eMMC são geradas no celular. As inicializações seguintes reutilizam o pacote local.
- **Inicia direto em um mostrador.** Cada modelo vem pré-pareado nos modos offline e Bluetooth, pulando o assistente e o seletor: o mostrador ZBD integrado no Band 10, 10 Pro e 11, e o mostrador de fábrica nos demais.
- **Toque, gestos e sensores.** Multitoque, setas de deslize, teclas laterais, bateria, carregador e controles de termistor pelo app.
- **Baixo consumo de espaço.** Um backend NAND com patch lê páginas ausentes como `0xFF` apagado, então um modelo ocupa ~100–280 MiB em vez de 528 MiB (o Watch S5 usa uma imagem eMMC esparsa de ~900 MiB).
- **Passthrough Bluetooth opcional.** Com root, a pulseira emulada pode usar o controlador Bluetooth real do celular e parear com outro celular ou PC.

## Modelos compatíveis

| Modelo | Placa | Tela | Toque | Firmware |
| --- | --- | --- | --- | --- |
| Smart Band 9 | `n66` | 192 × 490 | CST92xx | 3.1.35 |
| Smart Band 9 Pro | `n67` | 336 × 480 | CST9217 | 3.1.190 |
| Smart Band 10 | `o66` | 212 × 520 | CST9217 | 3.1.33 |
| Smart Band 10 Pro | `p67` | 336 × 480 | Zinitix | 3.101.043 |
| Smart Band 11 | `q66` | 212 × 520 | CST92xx | 4.100.139 |
| REDMI Watch 6 | `p65` | 432 × 514 | Zinitix + teclas | 3.100.043 |
| REDMI Watch 7 | `q65` | 432 × 514 | Hynitron + teclas | 4.100.121 |
| Xiaomi Watch S5 | `q63` | 466 × 466, redondo | toque + teclas | 4.101.038 |

O painel **Dispositivos** na tela principal também lista os outros perfis do qemu-miwear (Watch Q64 e S6 46mm). Eles ainda não podem ser executados porque nenhum arquivo público contém o firmware deles.

## Recursos

- **Seletor de pulseiras 3D em tempo real.** Arraste para girar uma pulseira, deslize para fazê-la rodar; se deixada quieta, ela gira devagar. Uma pulseira em execução mostra a tela ao vivo no modelo 3D.
- **Progresso de inicialização no vidro.** A etapa atual e o tempo decorrido aparecem dentro da tela da pulseira enquanto as imagens de runtime são montadas e o QEMU inicia.
- **Fidelidade de tela.** A tela é desenhada com o raio de canto do painel; o toque é mapeado para as coordenadas do painel.
- **Manter ligada.** Um pequeno "empurrão" mantém a tela acesa enquanto o app está aberto; toque duplo a acende no escuro. `Continuar rodando` permite que o emulador siga em segundo plano.
- **Importar mostrador.** A aba **Mostrador** aceita um arquivo `.bin` para Smart Band 9, 10, 10 Pro e 11. O arquivo é verificado contra o layout de cabeçalho nativo, a versão de mostrador do modelo e o tamanho do slot; depois o id do cabeçalho é reescrito para o id do slot.
- **Sem firmware no APK.** Apenas o núcleo QEMU e a arte da interface são incluídos.
- **E/S somente local.** O QEMU roda como processo separado e o QMP fala apenas por pipes; o passthrough Bluetooth usa um socket Unix local para um auxiliar root. Nenhuma porta de rede é aberta pelo emulador.

## Como funciona

<p align="center">
  <img src="docs/assets/architecture.svg" alt="Arquitetura: o firmware OTA de fábrica vira imagens de runtime, o qemu-miwear as inicializa e a interface Android fala com ele por pipes QMP" width="920">
</p>

1. Na primeira inicialização de um modelo, o app baixa o arquivo OTA de fábrica, verifica seu SHA-256 e monta as imagens de runtime no dispositivo.
2. O dispositivo emulado inicializa dentro do núcleo `qemu-miwear` com patch — empacotado como ELF estático musl (`libbandqemu.so`) e iniciado como processo separado.
3. O app fala com ele por pipes QMP: quadros de tela saem, toques e gestos entram.
4. O firmware executa sua própria interface; nada acima do hardware emulado é simulado.

## Compilação

Requisitos (Linux, JDK 17):

- Android SDK: `platforms;android-37.1`, `build-tools`, `ndk;28.2.13676358`
- `git`, `curl`, `python3`, `clang`, `lld`, `llvm-*`, `bsdtar`, `ninja`, `meson`, `patch`
- `littlefs-python==0.19.0`, `Pillow==12.2.0` e `requests` (recomenda-se um venv)

```bash
python3 -m venv .venv
.venv/bin/pip install littlefs-python==0.19.0 Pillow==12.2.0 requests

# 1) Baixar arquivos de firmware e verificar SHA-256 (build/firmware/)
.venv/bin/python tools/fetch_firmware.py

# 2) Clonar o qemu-miwear, aplicar os patches, compilar estaticamente para as duas ABIs
tools/build_qemu_android.sh --arch all
#   -> app/src/main/jniLibs/{arm64-v8a,x86_64}/{libbandqemu.so,libh4relay.so}

# 3) (Opcional) Gerar pacotes de runtime de referência locais para testes
.venv/bin/python tools/package_runtime.py

# 4) APK
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
./gradlew :app:assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

`tools/build_all.sh` executa todas as etapas em ordem.

`tools/package_runtime.py` cobre Band 10, 10 Pro e 11. Para montar pacotes do Band 9 Pro e dos relógios em um desktop, deixe o próprio construtor do app fazer isso:

```bash
BAND_PACKS=/some/dir ./gradlew :app:testDebugUnitTest --tests '*buildsRealPacks*'
```

Se `ANDROID_NDK_HOME` não estiver definido, o NDK é procurado em `$ANDROID_HOME/ndk/28.2.13676358` ou `/opt/android-sdk/ndk/28.2.13676358`.

> Firmware e binários QEMU ficam fora do git via `.gitignore`; só as fontes do app, ferramentas, patches e documentação entram no repositório.

## Mostrador padrão

`tools/zbd_face.py` (usado por `tools/package_runtime.py`) e o construtor de pacotes no dispositivo (`FaceArt.kt` / `FaceRom.kt`) substituem o mostrador selecionado de fábrica pelo design ZBD mantendo o inode e o checksum do ROMFS válidos. O firmware desenha horas, minutos e dia/mês com widgets nativos; os arquivos originais de firmware permanecem intactos.

Importar ou restaurar o mostrador ZBD integrado no app reinicia a pulseira e remonta as imagens de runtime; o carimbo do pacote em `pack.version` carrega o hash do mostrador. O mostrador importado fica salvo por modelo e é incluído na próxima vez que o pacote de runtime daquele modelo for montado.

## Controles do relógio e hora

Quando o relógio estiver pronto, abra **Gestos** na barra inferior e use as setas para deslizar na direção indicada. **Toque**, **Toque duplo** e **Segurar** atingem o centro da tela; o toque direto continua funcionando em qualquer ponto do relógio. Os modelos de relógio também têm **Tecla Início** e **Tecla lateral** — a tela escura acende com a tecla Início, não com toque duplo.

**Sensores** controla o indicador de bateria, a conexão do carregador e o canal 5 do GPADC (tensão do termistor em mV) para a sessão atual; o controle do termistor só aparece nos modelos ligados a esse canal (Band 9, 10, 10 Pro e 11). As estimativas de bateria podem levar vários ciclos de consulta do firmware para mudar.

Os mesmos controles estão disponíveis em Kotlin via `EmulatorEngine.gesture()`, `sensors()` e `setSensors()`. Recompile os dois núcleos QEMU com a etapa 2 antes de compilar o app: o patch de PMU fornece o calendário e a entrada de sensores ao vivo. Cada inicialização semeia o RTC com a hora local do Android, compensando o deslocamento de exibição UTC+8 do firmware incluído. Reinicie a pulseira após alterar o fuso horário do celular.

## Passthrough Bluetooth (experimental, root)

Ative **Passthrough Bluetooth** no app e depois inicie uma pulseira. O app pede root, desliga temporariamente o Bluetooth do Android e inicia um pequeno auxiliar root (`libh4relay.so`) que abre o transporte HCI do celular — atualmente Samsung `/dev/scsc_h4_0` — e o expõe ao núcleo QEMU com patch por um socket Unix local. O firmware da pulseira emulada então configura o controlador real, anuncia e gerencia conexões GATT como uma pulseira física.

**Requisitos e limitações:**

- É necessário acesso root (su/Magisk); o app mostra um botão `Passthrough Bluetooth` na tela principal e na tela do emulador.
- O Bluetooth do próprio celular é desligado enquanto o passthrough está ativo e restaurado quando o emulador para. Como a pilha Bluetooth do Android não pode usar o controlador ao mesmo tempo, o app central (Mi Fitness, Band Studio etc.) deve rodar em **outro** celular ou computador.
- Opcodes de inicialização HCI específicos da BES são respondidos pelo QEMU; comandos HCI padrão são serializados e encaminhados ao controlador real. O controlador/transporte precisa de um único comando HCI pendente por vez.
- Apenas o transporte SCSC da Samsung `/dev/scsc_h4_0` é detectado atualmente.
- O controlador é reiniciado quando o emulador para para que a pulseira emulada não continue anunciando em segundo plano.
- A primeira inicialização do Smart Band 10 (`o66`) pode ser muito lenta em hardware de celular sob TCG (sua fase de boot pode levar vários minutos); Band 10 Pro (`p67`) e Band 11 (`q66`) iniciam muito mais rápido.
- O emulador não consegue concluir o fluxo de pareamento da primeira inicialização, então cada modelo inicia pré-pareado com uma identidade fixa e vai direto ao mostrador. O passthrough não foi testado no Band 9 Pro nem nos modelos de relógio, e conectar um app companheiro por um controlador real não foi verificado.

O modo Bluetooth usa um perfil separado por modelo, mas, como o modo offline, inicia já pré-pareado: nenhum seletor de idioma, assistente de configuração ou tela de pareamento é mostrado. Ativar ou desativar o passthrough reinicia a pulseira no perfil correspondente. O modo offline mantém seu próprio mostrador ZBD pré-configurado e armazenamento.

## Estrutura do projeto

```
app/src/main/java/com/zbd/bandemu/
  BandModel.kt         definições de modelo (placa, tela, identidade, layout de armazenamento)
  OtaPackage.kt        lê zips OTA e o contêiner do Band 9 Pro
  RuntimePack.kt       baixa firmware, monta as imagens NOR e NAND (YAFFS2)
  EmmcImage.kt         monta a imagem eMMC do Watch S5 (GPT + partições ROMFS)
  EmulatorEngine.kt    processo QEMU, QMP, captura de tela, toque, fluxo de estado
  BandScreenView.kt    desenha a tela com o raio do painel e mapeia toques
  BandRenderer.kt      ilumina os modelos 3D de pulseira com mapas de reflexão
  FaceArt.kt/FaceRom.kt  substituição de mostrador no dispositivo
  MainActivity.kt      seletor de modelos / cartões de status
  EmulatorActivity.kt  tela ao vivo + toque + energia
tools/
  fetch_firmware.py    baixa pacotes OTA .bin, verifica o carimbo
  package_runtime.py   gera NOR (identidade de fábrica + props pré-vinculadas) e prefixo NAND
  build_qemu_android.sh build estático do QEMU Android (x86_64 + aarch64) e relé H4 root
  h4relay.c            relé H4 root (abre /dev/scsc_h4_0, ponte de socket Unix para o QEMU)
  make_docs_assets.py  monta a imagem hero do README e a tira de capturas
  patches/             patches do qemu-miwear (NAND parcial, HCI bruto, RTC, relógio/sensores, ...)
  firmware-manifest.json
docs/assets/           imagens do README
```

## Arte da interface

A placa metálica, a base e os modelos de pulseira vêm do Blender. Os arquivos finais estão commitados em `app/src/main/assets/ui`, então o Blender só é necessário para alterá-los:

```sh
tools/pack_ui.py faces ATLAS_DIR build/ui/faces      # mostradores, requer Pillow e numpy
blender -b --python tools/render_ui.py -- build/ui/render build/ui/faces
tools/pack_ui.py pack build/ui/render build/ui/faces
```

Para refazer apenas alguns modelos, use `pack_ui.py drawn-faces` e defina `UI_BANDS=watch6,watch7` para o render; `pack` pula renders ausentes. Os relógios são modelados em escala 0,8. O `BandRenderer.kt` ilumina os modelos com mapas de reflexão renderizados do mesmo estúdio.

Para atualizar a imagem hero do README:

```sh
.venv/bin/python tools/make_docs_assets.py
```

## Créditos e atribuição

- **[qemu-miwear](https://github.com/AstralSightStudios/qemu-miwear)** por AstralSight Studios (fork do QEMU 11.1.2) — o núcleo de emulação, perfis de placa e scripts de layout de imagens, licenciado sob GPL-2.0. Este projeto aplica seus próprios patches em `tools/patches/`.
- **[QEMU](https://www.qemu.org/)** — o emulador upstream, licenciado sob GPL-2.0.
- **Barlow** por The Barlow Project Authors — a tipografia da interface, licenciada sob SIL Open Font License 1.1 (`licenses/Barlow-OFL.txt`).
- **Firmware Xiaomi / Mi Wear** — os pacotes OTA de fábrica são propriedade de seus respectivos detentores de direitos e não são incluídos nem redistribuídos aqui.
- **Ferramentas de compilação** — pacotes estáticos do Alpine Linux (musl libc, glib, pixman), Android NDK / clang / lld, Blender e os pacotes Python `littlefs-python`, `Pillow`, `numpy`, `requests`. Nenhum deles é redistribuído no APK.

## Licença

O código do app é licenciado sob GPL-3.0-or-later (veja `LICENSE`). Veja `NOTICE.md` para o aviso completo de terceiros.

## Google Play Store

**Este app não tem permissão para ser publicado na Google Play Store.** Não é concedida permissão para enviar, publicar ou distribuir este app, seu APK ou qualquer build dele pela Google Play Store.
