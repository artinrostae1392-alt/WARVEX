# WARVEX LAN Multiplayer (Development)

This repository already contains a LAN-capable development entry point:

`npm run dev:host`

It starts the Vite client with `VITE_HOST=lan` (Vite binds to the LAN interfaces) and starts the local game server. The Vite proxy forwards the lobby and worker WebSocket/API paths to the local server.

## Windows / Linux host

1. Install the repository's required toolchain: Node.js 24.15+ (but below 25) and npm 12.1+ (but below 13).
2. Clone the repository and install dependencies with `npm ci --ignore-scripts`.
3. Run `npm run lan:host`. It prints detected LAN IPv4 addresses, then starts the existing development client/server stack.
4. Find the host computer's private IPv4 address on the Wi-Fi/hotspot network.
5. On each client device connected to that same network, open `http://HOST-LAN-IP:9000`.

Keep the host process running for the whole match. Allow Node.js through the host computer's private-network firewall if prompted. Do not expose this development server to the public internet.

## Android host status

The same Node server architecture could run on Android only if a compatible Node runtime and every native dependency can be installed. This project includes native dependencies (notably `canvas`); the repository does not currently contain an Android host app or a verified Android/Termux dependency build. Therefore Android hosting is **not yet supported or verified** by this entry point. A browser tab alone cannot act as the listening Node server.

## Important limitations

- This is the upstream development server flow, not a polished in-game "Create LAN room" UI.
- It does not yet provide a QR invite, room code, or automatic host discovery.
- A successful web-client build alone does not prove that LAN multiplayer works; test two devices on the same Wi-Fi and verify that both can join the same lobby.
- This setup is for development/testing. It is not a hardened public production server.

## Android APK host roadmap

The standalone Android host requirements and release gates are tracked in [Android-LAN-Host.md](./Android-LAN-Host.md). The APK and Android hosting implementation are not included in this development entry point yet.
