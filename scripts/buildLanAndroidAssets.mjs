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
console.log("Bundled WARVEX LAN server and copied static game assets for Android.");
