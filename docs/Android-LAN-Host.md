# WARVEX Android LAN Host — implementation plan

## Product requirement

WARVEX must be able to host a private match locally from a normal Android APK. Players on Android, Windows, and other supported browsers join through the same Wi-Fi network or a phone hotspot. No Termux, cloud server, or public internet connection should be required for a local match.

## What the current repository actually runs

The game server is a Node.js application. `src/server/Server.ts` starts a clustered master process and worker processes; the master listens on TCP 3000 and workers expose game/WebSocket endpoints on their configured ports. The current LAN development path starts that server alongside Vite and proxies browser requests to it.

The current package also includes native Node dependencies (including `canvas`). A browser-only APK or a WebView wrapper cannot host this backend. Simply embedding the existing web build in an APK would create a client, not an Android host.

## Required Android app architecture

1. **Native Android shell (Kotlin):** owns permissions, lifecycle, network status, host controls, and the foreground service notification.
2. **Embedded server runtime:** package a compatible ARM64 Node runtime and the WARVEX server bundle inside the APK. It must run without Termux or downloading executables at runtime.
3. **Dependency compatibility gate:** verify every runtime dependency on Android ARM64, especially native modules such as `canvas`. Replace or isolate unsupported server-only features before claiming support.
4. **Foreground host service:** keep the local server alive while the match is running, show an ongoing notification, and stop cleanly when the user ends hosting.
5. **Local network transport:** bind only to the phone's private Wi-Fi/hotspot interface; expose the required HTTP and WebSocket routes. Do not silently open the service to the public internet.
6. **Join experience:** show the host's LAN address, a QR code, and a short room/invite code. Joining devices must be on the same local network.
7. **Web client:** serve the actual WARVEX game client from the host app and point its API/WebSocket connections at the local server.
8. **Windows host parity:** keep the existing Windows/Linux LAN host path and make its join URL and room invitation compatible with Android-hosted matches.

## Network behavior

Wi-Fi or a phone hotspot is the supported first transport. Bluetooth is not the primary transport: browser support is inconsistent and the current game uses HTTP/WebSocket networking. The Android app should guide the user to enable a hotspot in Android settings where required; it must not promise that every Android device permits third-party apps to toggle hotspot state directly.

## Release gates

The Android host is not complete until all of these are demonstrated:

- A signed ARM64 APK installs and starts on a real Android device without Termux.
- The packaged server starts and reports healthy locally.
- A second Android device joins over the host phone's hotspot and completes a real match.
- A Windows browser joins the same match.
- The host app remains active with its foreground notification while backgrounded, and stops the server when hosting ends.
- No cloud endpoint is required for the private LAN match.
- The Android build and a two-client LAN test run are recorded in CI or release notes.

## Current status

**Not implemented yet.** This document records the agreed target and the engineering gates. The existing `npm run lan:host` flow remains a development host for desktop Node environments; it is not an Android APK and does not prove Android hosting.
