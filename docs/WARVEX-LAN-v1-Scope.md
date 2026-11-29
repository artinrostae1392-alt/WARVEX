# WARVEX LAN v1 implementation scope

Status: implementation branch opened from the verified Android/LAN technical audit.

## Player identity

- A player chooses a display name before joining a room.
- The chosen name is shown in the lobby and in the match.
- Changing the display name after the match has started is out of scope for v1.
- LAN guests do not need an online account.

## Required v1 behavior

- A phone can host a private match locally.
- Other devices on the same Wi-Fi network or phone hotspot can join.
- First connection method is a local address plus QR/invite code.
- The same browser client and game simulation should be used; do not replace the game with a separate demo.
- Host and guests can create/join private rooms, configure a match, play through to a result, and return to a lobby.
- LAN mode must not require public matchmaking, cloud authentication, Turnstile, online account profile lookups, remote cosmetics refresh, custom-tribe fetches, or remote game archiving.
- Keep online mode behavior unchanged.
- Bluetooth is not part of v1.
- Android hosting requires an APK with an embedded ARM64 Node runtime and a foreground service; a WebView-only wrapper is not a host.

## Implementation progress

- [x] Explicit LAN runtime flag and single-worker entrypoint
- [x] Local static client shell and same-origin game/API/WebSocket routing
- [x] Anonymous persistent-ID joins without account refresh
- [x] Skip cloud server discovery, ranked matchmaking, privilege polling, remote previews, cloud archives, and child-process winner replay in LAN mode
- [x] Desktop launcher builds the web client and starts the local host
- [x] Android app wrapper, JNI Node entrypoint, foreground service, and ARM64 APK workflow scaffolded
- [ ] Successful APK build and physical-device verification
- [ ] QR / room invitation UI
- [ ] Automated no-outbound-network integration tests
- [ ] Physical device-to-device hotspot test

## Completion gates

1. A distinct LAN runtime profile exists and cannot be enabled accidentally in public deployments.
2. The server runs as a single local process without Node cluster or Vite.
3. The local client can create and join rooms using LAN-local identities.
4. Server and client use the same-origin local HTTP and WebSocket endpoints.
5. Automated tests prove the LAN startup and a complete private-room lifecycle do not make outbound network requests.
6. An Android ARM64 APK is built and installs on a physical phone.
7. Two Android devices complete a real match over a phone hotspot.
8. A Windows browser can join the same room on the local network.

## Non-claims

Until the completion gates are verified, this scope document does not claim that LAN mode, the APK, or device-to-device play is already implemented or tested.
