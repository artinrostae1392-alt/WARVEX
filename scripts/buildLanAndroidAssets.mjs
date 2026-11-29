import { spawnSync } from "node:child_process";
import { createRequire } from "node:module";
import path from "node:path";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const esbuild = path.resolve(
  path.dirname(require.resolve("esbuild")),
  "../bin/esbuild",
);
const root = process.cwd();
const androidAssets = path.join(
  root,
  "mobile/android/app/src/main/assets/warvex",
);
const serverOut = path.join(androidAssets, "src/server/Server.mjs");
const staticOut = path.join(androidAssets, "static");
const legacyOut = path.join(androidAssets, "out");

fs.mkdirSync(path.dirname(serverOut), { recursive: true });
const result = spawnSync(
  process.execPath,
  [
    esbuild,
    "src/server/Server.ts",
    "--bundle",
    "--platform=node",
    "--format=esm",
    "--target=node24",
    "--packages=bundle",
    "--alias:resources=./resources",
    "--alias:src=./src",
    `--outfile=${serverOut}`,
  ],
  { cwd: root, stdio: "inherit" },
);
if (result.error) throw result.error;
if (result.status !== 0) process.exit(result.status ?? 1);

fs.rmSync(staticOut, { recursive: true, force: true });
fs.cpSync(path.join(root, "static"), staticOut, { recursive: true });

// Worker.ts serves legacy root assets from out/ before the Vite static tree.
// Mirror those files, but deliberately omit index.html so the LAN bootstrap
// config is always rendered by RenderHtml rather than bypassed by express.static.
fs.rmSync(legacyOut, { recursive: true, force: true });
fs.cpSync(path.join(root, "static"), legacyOut, {
  recursive: true,
  filter: (source) => path.basename(source) !== "index.html",
});
console.log("Bundled WARVEX LAN server and copied static assets for Android.");
