#!/usr/bin/env node
import os from "node:os";
import { spawn } from "node:child_process";

const interfaces = os.networkInterfaces();
const addresses = [];
for (const [name, entries] of Object.entries(interfaces)) {
  for (const entry of entries ?? []) {
    if (entry.family !== "IPv4" || entry.internal) continue;
    addresses.push({ name, address: entry.address });
  }
}

console.log("\nWARVEX LAN host");
console.log("================");
if (process.env.LAN_HOST) {
  console.log(`Configured LAN_HOST: ${process.env.LAN_HOST}`);
} else if (addresses.length) {
  console.log("Other devices on the same Wi-Fi/hotspot can try:");
  for (const item of addresses) {
    console.log(`  http://${item.address}:9000  (${item.name})`);
  }
} else {
  console.log("No LAN IPv4 address was detected. Connect to Wi-Fi or a hotspot first.");
}
console.log("\nStarting the game server and web client. Keep this terminal open.");
console.log("Do not expose this development server to the public internet.\n");

const npmCli = process.env.npm_execpath;
if (!npmCli) {
  console.error("Run this launcher through npm: npm run lan:host");
  process.exit(1);
}
const child = spawn(process.execPath, [npmCli, "run", "dev:host"], {
  stdio: "inherit",
  env: { ...process.env, SKIP_BROWSER_OPEN: "true" },
});
child.on("error", (error) => {
  console.error("Could not start npm:", error.message);
  process.exitCode = 1;
});
child.on("exit", (code, signal) => {
  if (signal) process.kill(process.pid, signal);
  else process.exitCode = code ?? 1;
});
process.on("SIGINT", () => child.kill("SIGINT"));
process.on("SIGTERM", () => child.kill("SIGTERM"));
