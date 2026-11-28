# Lumora AI — Magic Photo Editor

**Package ID:** `com.flexiblesoftware.lumoraai`  
**Stack:** Kotlin • Jetpack Compose • Material 3 • Clean Architecture + MVVM • Hilt • Room • DataStore • WorkManager • OkHttp • Coil • ML Kit Subject Segmentation • Google Gemini API

## Overview

Lumora AI combines three creative engines in one modular Android studio:

1. **AI Photo Editor** — Multimodal Gemini image editing (`gemini-nano-banana-2.1`, `gemini-3.1-flash-image`, `gemini-3-pro-image`, user-configurable in Settings) with Before/After comparison slider, quota/cost warnings, cancel/retry, and history.
2. **Magic Editor & Object Selection Workspace** — On-device pixel-accurate subject/background segmentation via Google ML Kit Subject Segmentation (`play-services-mlkit-subject-segmentation:16.0.0-beta1`) combined with brush/lasso/invert/feather mask refinement.
3. **Manual Graphic Editor** — Native Android Canvas & Bitmap multi-layer rendering engine with PixelLab-style typography (outline, gradient, shadow, pill background, curved arch text), shapes, stickers, ColorMatrix filters & presets, undo/redo, autosave recovery, and PNG/Transparent PNG/JPEG/WebP export.
4. **Gemini AI Assistant** — Context-aware assistant (`gemini-3.6-flash` / `gemini-3.5-flash-lite`) using a controlled, whitelisted function-calling architecture with argument validation, destructive-action confirmations, and undo support.
5. **In-App Download Manager & GitHub Release Mandatory Update System** — Resumable HTTP downloads, SHA-256 verification, package/version/signing-certificate validation, Android `FileProvider` system installer integration, and non-bypassable mandatory update gating.

## Module Architecture (24 Modules)

- `:app` — Application shell, Hilt setup, 25-screen `NavHost`, Mandatory Update Gate, adaptive vector icon, `FileProvider`.
- `:core`, `:core-designsystem`, `:core-ui`, `:core-database`, `:core-network`, `:core-ai`, `:core-editor`, `:core-download`, `:core-update`.
- `:feature-home`, `:feature-editor`, `:feature-ai-editor`, `:feature-magic-editor`, `:feature-text-editor`, `:feature-layers`, `:feature-background`, `:feature-filters`, `:feature-stickers`, `:feature-projects`, `:feature-ai-assistant`, `:feature-download-manager`, `:feature-settings`, `:feature-about`.

## Getting Started in Android Studio

1. Open the `LumoraAI` root folder in **Android Studio Ladybug / Meerkat (or newer)** with **JDK 17** and **Android SDK 35** installed.
2. Sync Gradle (`File -> Sync Project with Gradle Files`).
3. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. Build a debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
5. Inside the app, open **Settings -> Gemini AI Settings**, paste your personal Google AI Studio API key (stored in `EncryptedSharedPreferences` backed by Android Keystore), and tap **Test API**.

## Configuring GitHub Releases & Mandatory Updates

1. Edit `core-update/src/main/java/com/flexiblesoftware/lumoraai/core/update/UpdateConfig.kt` and replace `YOUR_GITHUB_OWNER` and `YOUR_GITHUB_REPO` with your actual GitHub owner and repository name.
2. Generate a release signing keystore (keep it private, never commit it):
   ```bash
   keytool -genkeypair -v -keystore lumora-release.jks -alias lumora      -keyalg RSA -keysize 4096 -validity 10000
   ```
3. Base64-encode the keystore:
   ```bash
   base64 -w 0 lumora-release.jks > keystore.b64
   ```
4. Add these **GitHub Repository Secrets** (`Settings -> Secrets and variables -> Actions`):
   - `ANDROID_KEYSTORE_BASE64` — Contents of `keystore.b64`
   - `ANDROID_KEYSTORE_PASSWORD` — Keystore password
   - `ANDROID_KEY_ALIAS` — Key alias (e.g. `lumora`)
   - `ANDROID_KEY_PASSWORD` — Key password
5. Publish a release by pushing a semantic tag (`git tag v1.0.1 && git push origin v1.0.1`) or running **Actions -> Signed Android Release & Manifest -> Run workflow**.

## Building Signed APK & AAB Locally

Create a gitignored `keystore.properties` in the project root:
```properties
storeFile=/absolute/path/to/lumora-release.jks
storePassword=YOUR_KEYSTORE_PASSWORD
keyAlias=lumora
keyPassword=YOUR_KEY_PASSWORD
```
Then run:
```bash
./gradlew :app:assembleRelease :app:bundleRelease -PLUMORA_VERSION_NAME=1.0.1 -PLUMORA_VERSION_CODE=2
```

## Security, Privacy & Platform Notes

- **No hardcoded keys or tokens:** Neither Gemini API keys nor GitHub PATs are stored in source code or APKs.
- **No silent self-installation:** On standard non-rooted consumer Android devices, APK updates are verified (SHA-256, package ID, versionCode, signing certificate) and handed to Android's system package installer via `FileProvider` for user confirmation.
- **Emergency Recovery Policy:** See `docs/RELEASE_CONFIGURATION.md` for how to recover safely from an accidentally published mandatory release.
