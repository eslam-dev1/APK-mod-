#!/data/data/com.termux/files/usr/bin/bash
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo "[1/3] Checking Termux toolchain (python, openjdk-17, gradle, aapt2)..."
if ! command -v python3 >/dev/null 2>&1 || ! command -v java >/dev/null 2>&1 || ! command -v gradle >/dev/null 2>&1 || ! command -v aapt2 >/dev/null 2>&1; then
  pkg update -y
  pkg install -y python openjdk-17 gradle aapt2 wget unzip
fi

SDK_DIR="${ANDROID_SDK_ROOT:-$HOME/android-sdk}"
if [ ! -d "$SDK_DIR/platforms/android-35" ] || [ ! -d "$SDK_DIR/build-tools" ]; then
  echo "[2/3] Provisioning Android SDK at $SDK_DIR..."
  mkdir -p "$SDK_DIR/cmdline-tools"
  if [ ! -x "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]; then
    TMP_ZIP="${TMPDIR:-/tmp}/cmdline-tools.zip"
    wget -q --show-progress -O "$TMP_ZIP" "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
    unzip -qo "$TMP_ZIP" -d "$SDK_DIR/cmdline-tools"
    rm -rf "$SDK_DIR/cmdline-tools/latest"
    mv "$SDK_DIR/cmdline-tools/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
    rm -f "$TMP_ZIP"
  fi
  export ANDROID_SDK_ROOT="$SDK_DIR"
  export ANDROID_HOME="$SDK_DIR"
  yes | "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK_DIR" --licenses >/dev/null || true
  "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK_DIR" "platform-tools" "platforms;android-35" "build-tools;35.0.0"
else
  echo "[2/3] Android SDK ready at $SDK_DIR"
fi

export ANDROID_SDK_ROOT="$SDK_DIR"
export ANDROID_HOME="$SDK_DIR"
export TERMUX_AAPT2_PATH="$(command -v aapt2 || echo "${PREFIX:-/data/data/com.termux/files/usr}/bin/aapt2")"
export PORT="${PORT:-8080}"

echo "[3/3] Starting Ai ApkBuild Local Server..."
echo "  Build URL:  http://127.0.0.1:${PORT}/build"
echo "  Health URL: http://127.0.0.1:${PORT}/health"
echo "  ARM64 aapt2: $TERMUX_AAPT2_PATH"
exec python3 "$SCRIPT_DIR/server.py"
