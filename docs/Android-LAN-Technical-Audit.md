# WARVEX Android Host — technical audit

This document records a source-level audit for the standalone Android LAN host. It is an engineering note, not a claim that an Android host or APK already exists.

## Confirmed from the current source

- The server entry point is `src/server/Server.ts`. It uses Node's `cluster` API and starts a master process or worker process depending on `cluster.isPrimary`.
- `src/server/Master.ts` starts the master HTTP server on TCP port 3000 and forks the configured number of workers with `cluster.fork()`.
- `src/server/Worker.ts` creates an Express HTTP server and a WebSocket server. Worker ports are derived by `ServerEnv.workerPortByIndex(index)`, currently 3001 + index.
- `ServerEnv.numWorkers()` defaults to 2 only in development. The normal dev setup therefore expects the master plus two worker processes.
- The repository's `dev:host` script starts Vite and the development server together. Vite is configured separately to proxy `/lobbies`, `/w0`, `/w1`, and `/api` to the Node processes.
- `scripts/lan-host.mjs` is a desktop Node launcher. It prints detected IPv4 addresses and starts `npm run dev:host`; it is not an Android launcher.
- `src/server/Gatekeeper.ts` explicitly falls back to a no-op when the optional gatekeeper submodule is absent.
- The package manifest lists `canvas` under **devDependencies**, not production `dependencies`. Its presence alone does not prove that the production server requires it at runtime. Its actual runtime reachability must be audited before deciding whether it blocks Android packaging.

## Android-specific blockers to resolve

1. **Node runtime and process model.** The current entry point relies on Node cluster workers. An Android embedding must prove that the chosen ARM64 Node runtime supports the required process/fork behavior, or the server must be refactored to run master and workers in one process without changing game routing semantics.
2. **Native module audit.** Trace every import reachable from `src/server/Server.ts` and its worker/master dependency graphs. Classify native addons separately from dev/build-only packages. Do not bundle a native module until an Android ARM64 build is available.
3. **Local-only configuration.** Define an explicit offline-LAN configuration profile. It must not require public lobby registration, public API check-ins, public authentication, or external map-weight services for private matches. Keep public matchmaking disabled in this profile.
4. **Static client serving.** The Android host must serve the built client and correctly route HTTP and WebSocket traffic to the master and worker endpoints. A WebView-only shell is not a host.
5. **Android lifecycle.** Hosting must run in a foreground service with a visible notification, a stop action, and clean shutdown of every server process/socket.
6. **Network discovery.** First release should use Wi-Fi/hotspot and show a LAN URL plus QR/invite code. Bluetooth is out of scope for the first release.

## Required implementation sequence

- [ ] Trace runtime imports and native dependencies from the server entry point.
- [ ] Define and test a single-process local-server mode (or prove cluster support in the selected Android Node runtime).
- [ ] Add a deterministic local-only configuration that does not call cloud matchmaking/auth services.
- [ ] Package the server and built static client into an ARM64 Android app.
- [ ] Add foreground-service lifecycle, LAN address display, QR code, and stop controls.
- [ ] Add Android CI build and install/start smoke tests.
- [ ] Verify a real match between two Android devices on a hotspot.
- [ ] Verify a Windows browser can join the same match.

## Acceptance rule

Do not label the Android app as a working host until the packaged Node server starts on a physical ARM64 phone and a second device completes a real LAN match with the phone. A successful Gradle build alone is not sufficient.
