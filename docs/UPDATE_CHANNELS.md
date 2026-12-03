# PeakRide NEXUS update channels

The Android app includes Settings → Update Center. It reads one JSON manifest over HTTPS:

- `<PEAKRIDE_UPDATE_BASE_URL>/stable.json`
- `<PEAKRIDE_UPDATE_BASE_URL>/beta.json`
- `<PEAKRIDE_UPDATE_BASE_URL>/dev.json`

Set `PEAKRIDE_UPDATE_BASE_URL` in the root `gradle.properties` (or pass it with `-P`) before building. The default is deliberately a non-working placeholder so a build cannot silently query an unowned server.

## Manifest format

```json
{
  "versionCode": 5,
  "versionName": "2.1.0",
  "apkUrl": "https://YOUR-HOST/peakride/releases/PeakRide-2.1.0.apk",
  "sha256": "REPLACE_WITH_64_HEX_SHA256_OF_THE_SIGNED_APK",
  "changelog": "NEXUS 2.1: landscape game center, game launch, verified Shizuku operation status, and update center."
}
```

Publish only a release APK signed with the **same application signing key** as the installed app. Android will reject an update signed with a different certificate. Generate the checksum after signing:

```bash
sha256sum PeakRide-2.1.0.apk
```

Upload the APK and manifest to HTTPS hosting, then verify both URLs from a clean network. The app downloads to its private external-files directory, checks SHA-256, and opens Android's package installer. Android confirmation is required; this app does not silently install updates.

## Current release preparation

- Application ID: `peakride.peakride`
- Version name: `2.1.0`
- Version code: `5`
- Release channel manifests: templates in `docs/update-release/`
- Update base URL: not configured (requires the owner's hosting URL)
- Signing: not configured in this source archive (requires the owner's existing release keystore)

Do not publish a manifest with placeholder values. A release is not live until a signed APK and real SHA-256 are uploaded.
