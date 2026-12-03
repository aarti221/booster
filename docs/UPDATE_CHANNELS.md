# PeakRide NEXUS Update Channels

## What is implemented

The Android app includes an Update Center with Stable, Beta and Dev channels. It fetches a JSON manifest over HTTPS, compares `versionCode`, downloads the APK, verifies its SHA-256 digest, and opens Android's package installer. Android always requires user confirmation; this is not a silent installer. The APK must be signed with the same signing certificate as the installed PeakRide app.

## Configure the update host

Host three files at an HTTPS base URL:

- `stable.json`
- `beta.json`
- `dev.json`

Each manifest points to an HTTPS APK URL and contains the exact SHA-256 digest of that APK. Configure the base URL when building the app by adding this to the project's `gradle.properties` (or pass it as a Gradle project property):

```properties
PEAKRIDE_UPDATE_BASE_URL=https://YOUR-HOST.example/peakride/updates
```

The app will request `https://YOUR-HOST.example/peakride/updates/stable.json` (or `beta.json` / `dev.json`). Do not ship a production build with an empty or placeholder URL.

## Manifest format

```json
{
  "channel": "stable",
  "versionCode": 5,
  "versionName": "1.1.6",
  "apkUrl": "https://YOUR-HOST.example/peakride/releases/PeakRide-1.1.6.apk",
  "sha256": "REPLACE_WITH_64_CHARACTER_LOWERCASE_SHA256",
  "changelog": "NEXUS update: fixes and improvements."
}
```

Use the exact channel string `stable`, `beta`, or `dev`. `versionCode` must be greater than the installed app's version code. `sha256` must be the lowercase SHA-256 digest of the exact APK bytes.

## Publish a release

1. Increment `versionCode` and `versionName` in `android-app/build.gradle.kts`.
2. Build a release APK using the same protected signing key used for previous PeakRide releases. Never commit the keystore or passwords.
3. Upload the APK to your HTTPS release host.
4. Calculate its digest: `sha256sum PeakRide-release.apk`.
5. Update the selected channel JSON with the new version, HTTPS APK URL, digest and changelog.
6. Upload/replace that JSON manifest last. The app will see the release the next time users check that channel.

## Security and platform limits

- HTTPS is mandatory for manifest and APK download.
- The APK is rejected if SHA-256 does not match the manifest.
- Android's installer verifies package identity/signature and asks the user to approve installation.
- A mismatched signing key, lower/equal version code, invalid manifest or bad digest prevents a normal update.
- The checksum detects download corruption; it is not a digital signature over the manifest. Protect the hosting account and use a trusted HTTPS host.
- Android does not allow ordinary apps to silently install updates. Silent installation requires managed-device/device-owner or other privileged deployment arrangements and is intentionally not implemented.

## Current configuration

The repository default is intentionally blank. Until `PEAKRIDE_UPDATE_BASE_URL` is configured and a new build is produced, the Update Center will show that the update server is not configured.
