#!/usr/bin/env bash
# One-shot local build: fetch firmware, cross-build QEMU, package runtime
# assets and assemble the debug APK.
set -euo pipefail
ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$ROOT"

PYTHON=${PYTHON:-python3}
if [[ -x "$ROOT/.venv/bin/python" ]]; then
    PYTHON="$ROOT/.venv/bin/python"
fi

arch=${1:-all}
"$PYTHON" tools/fetch_firmware.py
tools/build_qemu_android.sh --arch "$arch"
"$PYTHON" tools/package_runtime.py

export JAVA_HOME=${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk}
./gradlew :app:assembleDebug
echo "APK: $ROOT/app/build/outputs/apk/debug/app-debug.apk"
