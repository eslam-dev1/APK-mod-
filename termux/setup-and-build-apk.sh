#!/data/data/com.termux/files/usr/bin/bash
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$REPO_ROOT"

echo "=== Ai ApkBuild: Termux Direct APK Builder ==="

echo "[1/5] Installing required Termux packages..."
pkg update -y
pkg install -y openjdk-17 python gradle aapt2 wget unzip git

SDK_DIR="${ANDROID_SDK_ROOT:-$HOME/android-sdk}"
if [ ! -d "$SDK_DIR/platforms/android-36" ] && [ ! -d "$SDK_DIR/platforms/android-36.1" ]; then
  echo "[2/5] Installing Android SDK (platforms;android-36, build-tools;35.0.0) at $SDK_DIR..."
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
  "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK_DIR" "platform-tools" "platforms;android-36" "build-tools;35.0.0"
else
  echo "[2/5] Android SDK already present at $SDK_DIR"
fi

export ANDROID_SDK_ROOT="$SDK_DIR"
export ANDROID_HOME="$SDK_DIR"

echo "[3/5] Preparing debug keystore for local signing..."
if [ ! -f "$REPO_ROOT/debug.keystore" ]; then
  if [ -f "$REPO_ROOT/debug.keystore.base64" ]; then
    base64 -d "$REPO_ROOT/debug.keystore.base64" > "$REPO_ROOT/debug.keystore"
  else
    keytool -genkeypair -v -keystore "$REPO_ROOT/debug.keystore" \
      -storepass android -alias androiddebugkey -keypass android \
      -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=Android Debug,O=Android,C=US"
  fi
fi

AAPT2_BIN="${TERMUX_AAPT2_PATH:-$(command -v aapt2 || true)}"
if [ -z "$AAPT2_BIN" ]; then
  AAPT2_BIN="$(find "$SDK_DIR/build-tools" -name aapt2 -type f 2>/dev/null | sort -V | tail -n 1 || true)"
fi
if [ -z "$AAPT2_BIN" ]; then
  echo "ERROR: ARM64 aapt2 binary not found. Run: pkg install aapt2"
  exit 1
fi
echo "[4/5] Using ARM64 aapt2 override: $AAPT2_BIN"

GRADLE_XMX="${TERMUX_GRADLE_XMX:-1536m}"
GRADLE_WORKERS="${TERMUX_GRADLE_WORKERS:-2}"

if [ -x "$REPO_ROOT/gradlew" ] && [ -f "$REPO_ROOT/gradle/wrapper/gradle-wrapper.jar" ]; then
  GRADLE_CMD=("$REPO_ROOT/gradlew")
elif [ -f "$REPO_ROOT/gradlew" ] && [ -f "$REPO_ROOT/gradle/wrapper/gradle-wrapper.jar" ]; then
  chmod +x "$REPO_ROOT/gradlew"
  GRADLE_CMD=("$REPO_ROOT/gradlew")
else
  GRADLE_CMD=("gradle")
fi

echo "[5/5] Building Debug APK with Termux memory profile (-Xmx$GRADLE_XMX, workers=$GRADLE_WORKERS)..."
"${GRADLE_CMD[@]}" :app:assembleDebug \
  --no-daemon \
  --console=plain \
  --max-workers="$GRADLE_WORKERS" \
  -Dorg.gradle.jvmargs="-Xmx${GRADLE_XMX} -Dfile.encoding=UTF-8" \
  -Pandroid.aapt2FromMavenOverride="$AAPT2_BIN"

APK_OUT="$REPO_ROOT/app/build/outputs/apk/debug/app-debug.apk"
if [ -f "$APK_OUT" ]; then
  echo "=== BUILD SUCCESSFUL ==="
  echo "APK output: $APK_OUT"
  if [ -d "$HOME/storage/downloads" ]; then
    cp -f "$APK_OUT" "$HOME/storage/downloads/ai-apkbuild-debug.apk"
    echo "Copied to Downloads: $HOME/storage/downloads/ai-apkbuild-debug.apk"
  fi
else
  echo "Build completed, inspect outputs under $REPO_ROOT/app/build/outputs/apk/"
fi
