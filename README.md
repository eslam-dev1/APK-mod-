# Ai ApkBuild

Android Studio / Jetpack Compose mobile IDE with AI workspace editing, live HTML/React/Compose preview, local GGUF/LiteRT-LM inference, ZIP/GitHub project import, and on-device / Gradle APK generation.

## Building on GitHub Actions

This repository includes `.github/workflows/android-ci.yml`, which automatically runs on pushes and pull requests to `main` or `master` (and via manual **Run workflow** dispatch):

1. Sets up **JDK 21** (Temurin), the Android SDK, and **Gradle 9.3.1**.
2. Restores `debug.keystore` from `debug.keystore.base64` (kept out of `.gitignore` binaries).
3. Runs `./gradlew :app:testDebugUnitTest` and `./gradlew :app:assembleDebug`.
4. Uploads `app-debug-apk` and `unit-test-results` as workflow artifacts.

### Optional GitHub Repository Secrets

Add these in **Settings -> Secrets and variables -> Actions** if you want baked API defaults or signed release APKs from CI:

- `GEMINI_API_KEY`, `GROQ_API_KEY`, `OPENAI_API_KEY`, `OPENROUTER_API_KEY` (injected into `.env` at build time via Secrets Gradle Plugin; `.env` is never committed)
- `KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` (enables the signed `:app:assembleRelease` APK build and `app-release-apk` artifact upload; release key alias is `upload`)

## Building Locally

```bash
# Restore the debug signing keystore on a fresh clone
base64 -d debug.keystore.base64 > debug.keystore

# Run all unit tests
./gradlew :app:testDebugUnitTest

# Build the debug APK
./gradlew :app:assembleDebug
```

## In-App Project APK Build Options

Inside **Ai ApkBuild -> Build APK**:
- **Local / Termux Build Server:** Run `./termux/start-build-server.sh` (optional `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` env vars enable signed release builds; checked via `/health`).
- **GitHub Actions Cloud Build:** Provide a GitHub repository (`owner/repo`), branch, and a session-only Personal Access Token with `repo` + `workflow` scope to push the generated project and download the compiled APK artifact directly inside the app.

