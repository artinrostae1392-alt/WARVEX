#!/usr/bin/env sh
set -eu

ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$ROOT"

if ! command -v node >/dev/null 2>&1 || ! command -v npm >/dev/null 2>&1; then
  echo "Install Node.js and npm in Termux before starting WARVEX." >&2
  exit 1
fi

node -e 'const [major, minor] = process.versions.node.split(".").map(Number); if (major !== 24 || minor < 15) { console.error("This source currently requires Node.js >=24.15.0 <25. Android/Termux compatibility is not verified."); process.exit(1); }'
if [ ! -d node_modules ]; then
  echo "Dependencies are missing. From the repository root run: npm ci --ignore-scripts" >&2
  exit 1
fi

echo "Starting experimental WARVEX LAN host on Android/Termux..."
echo "Keep Termux open and prevent Android from stopping it during the match."
exec npm run lan:host
