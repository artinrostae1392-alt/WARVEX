#!/usr/bin/env sh
set -eu

ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$ROOT"

if ! command -v node >/dev/null 2>&1; then
  echo "Node.js is required. Install the repository-supported Node 24 release first." >&2
  exit 1
fi
if ! command -v npm >/dev/null 2>&1; then
  echo "npm is required." >&2
  exit 1
fi

node -e 'const [major, minor] = process.versions.node.split(".").map(Number); if (major !== 24 || minor < 15) { console.error("WARVEX requires Node.js >=24.15.0 <25.0.0"); process.exit(1); }'
npm --version | awk -F. '{ if ($1 != 12 || ($1 == 12 && $2 < 1)) { print "WARVEX requires npm >=12.1.0 <13.0.0" > "/dev/stderr"; exit 1 } }'

if [ ! -d node_modules ]; then
  echo "Dependencies are missing. Run: npm ci --ignore-scripts" >&2
  exit 1
fi

echo "Starting WARVEX LAN development host..."
echo "After startup, clients on the same Wi-Fi can open http://HOST-LAN-IP:9000"
echo "Keep this terminal open. Do not expose this development server to the public internet."
exec npm run lan:host
