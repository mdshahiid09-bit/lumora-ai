# Lumora AI — Release Configuration & Emergency Recovery Policy

## 1. Release Manifest Schema (`update-manifest.json`)

Every GitHub Release published by `.github/workflows/release.yml` attaches `update-manifest.json` alongside `LumoraAI-v<versionName>.apk`, `LumoraAI-v<versionName>.aab`, and `.sha256`:

```json
{
  "versionName": "1.0.1",
  "versionCode": 2,
  "mandatory": false,
  "minimumSupportedVersionCode": 1,
  "releaseNotes": "Bug fixes and performance improvements.",
  "apkAssetName": "LumoraAI-v1.0.1.apk",
  "sha256": "<64-char-lowercase-hex-sha256-generated-by-ci>",
  "publishedAt": "2026-11-29"
}
```

`ManifestValidator` rejects missing fields, non-`.apk` asset names, non-positive `versionCode`, and any `sha256` that is not a valid 64-character hexadecimal string.

## 2. Signing Identity Rule

All public releases MUST be signed with the exact same `ANDROID_KEYSTORE_BASE64` key. `ApkIntegrityValidator` compares the downloaded APK's signing certificate SHA-256 digest against the currently installed app's certificate and rejects mismatched keys before launching Android's package installer.

## 3. Emergency Recovery Policy (Incorrectly Published Mandatory Release)

If a release is mistakenly published with `"mandatory": true` or an overly high `minimumSupportedVersionCode` (or a broken APK):

1. **Immediate Unblock (< 2 minutes):** In GitHub Releases, edit the latest release and either:
   - Replace the `update-manifest.json` asset with `"mandatory": false` and `"minimumSupportedVersionCode": 1`, **or**
   - Publish a hotfix release with a higher `versionCode` and `"mandatory": false`.
2. **Offline Safety:** Because `UpdateCheckManager` strictly distinguishes `MandatoryUpdateRequired` from `TemporaryNetworkFailure` and `ServiceUnavailable`, temporary GitHub outages or rate limits never lock users out of the app.
