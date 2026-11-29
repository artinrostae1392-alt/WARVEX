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
console.log("\nBuilding the WARVEX web client for the local host...");

const npmCli = process.env.npm_execpath;
if (!npmCli) {
  console.error("Run this launcher through npm: npm run lan:host");
  process.exit(1);
}

const runNpm = (args, env = process.env) =>
  new Promise((resolve, reject) => {
    const child = spawn(process.execPath, [npmCli, ...args], {
      stdio: "inherit",
      env,
    });
    child.once("error", reject);
    child.once("exit", (code, signal) => {
      if (signal) reject(new Error(`npm ${args.join(" ")} stopped by ${signal}`));
      else if (code !== 0) reject(new Error(`npm ${args.join(" ")} exited with ${code}`));
      else resolve();
    });
  });

try {
  await runNpm(["run", "build-prod"]);
  console.log("\nStarting WARVEX LAN host. Keep this terminal open.");
  console.log("Only devices on your trusted Wi-Fi/hotspot should join.\n");
  const port = process.env.PORT ?? "9000";
  if (process.env.LAN_HOST) {
    console.log(`Join at http://${process.env.LAN_HOST}:${port}`);
  } else if (addresses.length) {
    console.log("Share one of these addresses with other devices:");
    for (const item of addresses) console.log(`  http://${item.address}:${port}  (${item.name})`);
  }
  await runNpm(["run", "start:server"], {
    ...process.env,
    WARVEX_LAN_MODE: "1",
    PORT: port,
  });
} catch (error) {
  console.error("WARVEX LAN host failed:", error instanceof Error ? error.message : error);
  process.exitCode = 1;
}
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
