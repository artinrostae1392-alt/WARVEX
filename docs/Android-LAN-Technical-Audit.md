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

## Follow-up runtime trace (2026-11-29)

This section records the next pass through the actual master/worker request paths. It narrows the offline work from a generic "disable cloud" task to specific call sites.

### What can already work locally

- `Worker.ts` has a development-only join path. When `GAME_ENV=dev`, it skips the `join_verify` / Turnstile API gate.
- `jwt.ts` accepts a `PersistentIdSchema` token as an anonymous persistent ID in development, without fetching JWKS. This makes a local identity scheme possible without issuing cloud JWTs.
- The WebSocket join handler treats `claims === null` as an anonymous player. With `ALLOWED_FLARES` unset, it does not require an account lookup for that player.
- `GameServerDeps` already provides seams for the archive uploader and custom-tribe fetcher. These are useful injection points for a LAN profile that keeps match simulation local.

These are source-level observations, not proof that an offline build currently runs. The client must also mint and send the expected local persistent-ID token, and the create/join flow must be tested end-to-end.

### Confirmed cloud-coupled paths that must be disabled or replaced

1. **Private room creation.** `POST /api/create_game` requires a Bearer token and calls `verifyClientToken`. Development accepts a persistent-ID token; production attempts JWKS-backed JWT verification. A LAN profile should explicitly use local IDs and must not expose this shortcut in public deployments.
2. **Join verification.** In non-development environments, first joins call `/join_verify` for Turnstile and name checks. The development branch skips this call and uses the local `censorPlayer` fallback.
3. **Account enrichment.** When a join has JWT claims, the worker calls `/users/@me`. Anonymous local persistent-ID joins have `claims === null` and bypass this account lookup. LAN mode should keep account-only features unavailable rather than silently inventing account data.
4. **Privilege and cosmetics data.** Worker startup always starts `PrivilegeRefresher`, which polls `cosmetics.json` and `reserved_clan_tags`. The LAN profile needs a local bundled snapshot or a no-network implementation with a clearly defined safe policy.
5. **Ranked matchmaking.** Worker startup schedules `startRankedCheckinLoops`; `RankedCheckin.ts` polls the API matchmaking endpoint. This must not start in LAN mode.
6. **Master registration and map weights.** Master check-in and map-weight polling are conditional on a registered public site/check-in body. The LAN profile must leave public host/site registration unset and should explicitly guard these loops rather than relying only on environment side effects.
7. **Custom bot tribes.** `GameServer` defaults to `fetchCustomTribes`, which POSTs to `/custom_tribes` at prestart. LAN mode should inject an empty local tribe provider.
8. **Game archive.** `GameServer` defaults to `archive`, which POSTs finished records to the API. LAN mode should inject a no-op/local-save archive provider.
9. **Server configuration.** `ServerEnv.jwtIssuer()` resolves to the public API unless the audience is localhost; `jwkPublicKey()` fetches JWKS; `gitCommit()` is mandatory for the client/server version check. The Android profile needs an explicit local issuer policy (or no JWT path), a fixed build commit value, and no accidental network fallback.

### Architecture decision recommended for v1

Prefer a **single-process LAN server mode** over trying to embed Node cluster on Android first:

- Keep the existing `GameManager`, `GameServer`, WebSocket protocol, game simulation, and private-lobby behavior.
- Add a dedicated local entry point that starts one HTTP server and one WebSocket server in-process, rather than `cluster.fork()`.
- Give that local worker a fixed worker index and deterministic local game-ID routing; all game IDs resolve to the one worker.
- Serve the built client from the same local origin and route both HTTP API requests and WebSocket upgrades to the local worker. Do not depend on Vite's development proxy.
- Add a `LAN` environment/profile that is distinct from `DEV`. Reusing `DEV` alone is unsafe because it enables development identity behavior and other development assumptions.
- Inject local implementations for archive, tribes, privilege/cosmetics, and matchmaking; make external API polling impossible in this profile.
- On Android, package the Node ARM64 runtime and server assets inside an APK, then run it from a foreground service. The browser/WebView remains the client, not the host process.
- First connection method: Wi-Fi/hotspot URL + QR code. Bluetooth remains out of v1.

### Explicit unresolved checks

- Full import-graph/native-addon closure has not yet been proven. The source trace above identifies direct cloud call sites but is not a complete Android compatibility audit.
- The single-process mode has not been implemented.
- No Android Node runtime has yet been selected or built for this repository.
- No APK has been produced, installed, or tested on a physical device.
- No two-device LAN match has been completed.

## Revised implementation checklist

- [x] Trace the master/worker entry points and the principal online-only join, matchmaking, privilege, tribe, and archive paths.
- [ ] Add a distinct LAN environment/profile with tests proving that startup and a full private match make zero outbound requests.
- [ ] Refactor server startup so one worker can run in-process without Node cluster or Vite.
- [ ] Add local ID creation and local room creation that are accepted only by the LAN profile.
- [ ] Inject local privilege/cosmetics, tribe, matchmaking, and archive providers.
- [ ] Bundle the static client and map assets; verify same-origin HTTP and WebSocket routing.
- [ ] Build/package an ARM64 Android Node runtime and foreground-service APK.
- [ ] Install on a physical Android phone and verify hosting survives screen-off/background constraints.
- [ ] Verify a second Android device can join and finish a real match over hotspot.
- [ ] Verify a Windows browser can join the same LAN room.
