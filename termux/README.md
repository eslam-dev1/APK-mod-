# Termux APK Build Setup

This folder prepares **Ai ApkBuild** for building APKs on Android inside **Termux**:

1. **Termux Local Build Server (`server.py` / `start-build-server.sh`)**:
   Compiles exported Compose & WebView projects generated inside the app into signed `.apk` files over `http://127.0.0.1:8080/build`.
2. **Direct Repository Build (`setup-and-build-apk.sh`)**:
   Compiles the `Ai ApkBuild` Android app itself into `app/build/outputs/apk/debug/app-debug.apk` directly inside Termux on `aarch64` / ARM64 devices.

## Mode A: Run the Termux Local Build Server (for the App)

```bash
chmod +x termux/start-build-server.sh
./termux/start-build-server.sh
```

Then in **Ai ApkBuild**:
1. Open **Settings → Build & Storage**.
2. Tap the **Termux Local (127.0.0.1:8080)** chip (or paste `http://127.0.0.1:8080/build`).
3. Tap **Test Connection** to confirm `aapt2` and `ANDROID_SDK_ROOT` are ready.

> Keep Termux running in the background (you can acquire Termux wakelock from the notification shade) while triggering builds inside **Ai ApkBuild**.

### Optional: Signed Release APKs via Termux Server
To build signed release APKs (`build_type=release`), export these environment variables before starting `server.py` (never hardcode secrets in scripts):

```bash
export KEYSTORE_PATH="$HOME/my-upload-key.jks"
export STORE_PASSWORD="..."
export KEY_ALIAS="upload"
export KEY_PASSWORD="..."
./termux/start-build-server.sh
```

The `/health` endpoint reports `"release_signing_ready": true` once all four variables are present and `KEYSTORE_PATH` exists.

## Mode B: Build This App's APK Directly in Termux

```bash
chmod +x termux/setup-and-build-apk.sh
./termux/setup-and-build-apk.sh
```

### Why Termux Needs These Overrides
- **ARM64 `aapt2`**: Google Maven ships `x86_64` `aapt2`, which fails on phone CPUs. The scripts automatically pass `-Pandroid.aapt2FromMavenOverride=$(command -v aapt2)`.
- **Mobile RAM Tuning**: Root `gradle.properties` uses `-Xmx4g`. On phones, the scripts override with `-Dorg.gradle.jvmargs="-Xmx1536m -Dfile.encoding=UTF-8"`, `--max-workers=2`, and `--no-daemon` (configurable via `TERMUX_GRADLE_XMX` and `TERMUX_GRADLE_WORKERS`).
- **Environment-based SDK Path**: Uses `ANDROID_SDK_ROOT` / `ANDROID_HOME` without creating `local.properties`.
