#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK_DIR="${ANDROID_HOME:-$HOME/Android/Sdk}"
CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

echo "==> 1/4 Instalando dependências nativas via apt (JDK 21, curl, unzip)..."
sudo apt-get update
sudo apt-get install -y openjdk-21-jdk curl unzip

if [ -z "${JAVA_HOME:-}" ]; then
  JAVA_BIN="$(command -v java)"
  export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$JAVA_BIN")")")"
fi
echo "    JAVA_HOME=$JAVA_HOME"

echo "==> 2/4 Instalando Android Command-line Tools em $SDK_DIR..."
if [ ! -x "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]; then
  TMP_ZIP="$(mktemp /tmp/cmdline-tools-XXXXXX.zip)"
  trap 'rm -f "$TMP_ZIP"' EXIT
  curl -fL -o "$TMP_ZIP" "$CMDLINE_URL"
  rm -rf "$SDK_DIR/cmdline-tools/latest" "$SDK_DIR/cmdline-tools/cmdline-tools"
  mkdir -p "$SDK_DIR/cmdline-tools"
  unzip -q "$TMP_ZIP" -d "$SDK_DIR/cmdline-tools"
  mv "$SDK_DIR/cmdline-tools/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
export PATH="$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$PATH"

echo "==> 3/4 Aceitando licenças e instalando platform-tools + Android API 37..."
yes | sdkmanager --licenses >/dev/null || true
sdkmanager "platform-tools" "platforms;android-37.0" "build-tools;37.0.0"

echo "==> 4/4 Configurando local.properties..."
echo "sdk.dir=$SDK_DIR" > "$REPO_ROOT/local.properties"

echo
echo "Pronto! Ambiente nativo configurado em $SDK_DIR."
echo "Agora já pode rodar (ou pedir para eu rodar): ./gradlew assembleDebug testDebugUnitTest"
