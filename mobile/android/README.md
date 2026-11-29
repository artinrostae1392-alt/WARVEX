# WARVEX Android LAN host

This module is the Android wrapper for the existing WARVEX game and its local
single-process server. It is ARM64-only in the first build.

## Build

The GitHub Actions workflow `.github/workflows/warvex-android.yml`:

1. Builds the existing web client.
2. Bundles the TypeScript server into an ESM entry file and copies the static
   game assets into the Android app assets.
3. Downloads the Node.js Mobile Android **lite** runtime
   `v24.22.1-0` from `fogtape/nodejs-mobile`.
4. Verifies the runtime ZIP against the pinned SHA-256 digest before extracting
   its ARM64 libraries.
5. Builds a debug APK with Gradle and uploads it as a workflow artifact.

The Node.js Mobile runtime is a third-party mobile build, not an official
Android platform build published by the Node.js project. The pinned release is
a prerelease of that mobile project. Revalidate its source, license, checksum,
and device compatibility before any public release.

## Use

- Install the ARM64 debug APK on an Android device (Android 7.0/API 24 or newer).
- Open WARVEX and allow the local host to start.
- Keep the foreground-service notification active while hosting.
- Connect guest devices to the same Wi-Fi network or the phone's hotspot.
- Open the LAN address shown in the host notification on each guest device.
- Use the game's own create/join flow to start or join a match. LAN lobby creation skips online server discovery and uses a local anonymous player ID.
- Share the lobby link from the host. The Android WebView supplies the phone's current LAN address so the copied invite link points to the hotspot/Wi-Fi host rather than loopback.
- Use **Stop host** in the notification to stop the local server.

The Android wrapper currently does not include QR generation or a custom room
code screen. Guests use the local address and the game's normal match link.
The host's Wi-Fi/hotspot address can change when networks change; if it does,
reconnect guests using the new address.

## Current limitations

- Debug APK only; no release signing configuration.
- ARM64 only.
- QR / invite-code UI is not implemented.
- No physical Android device or multi-device hotspot test has been completed.
- Windows browser joining still needs a real LAN test.
- LAN matches are not uploaded to online archives and do not use public
  matchmaking or online account sessions.
