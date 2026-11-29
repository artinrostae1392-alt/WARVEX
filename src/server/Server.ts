import cluster from "cluster";
import * as dotenv from "dotenv";

// Load environment variables before importing modules that snapshot ServerEnv.
dotenv.config();

async function main() {
  if (process.env.WARVEX_LAN_MODE === "1") {
    // LAN mode is a single local worker. It does not start the cloud-facing
    // master, cluster check-ins, or public matchmaking process.
    process.env.GAME_ENV = "dev";
    process.env.TURNSTILE_SITE_KEY ??= "1x00000000000000000000AA";
    process.env.DOMAIN ??= "localhost";
    process.env.GIT_COMMIT ??= "WARVEX-LAN";
    process.env.NUM_WORKERS = "1";
    process.env.INSTANCE_LETTER ??= "a";
    process.env.WORKER_ID = "0";
    console.log("Starting WARVEX local LAN host...");
    const { startWorker } = await import("./Worker");
    await startWorker();
    return;
  }

  const { startMaster } = await import("./Master");
  const { startWorker } = await import("./Worker");
  if (cluster.isPrimary) {
    console.log("Starting master process...");
    await startMaster();
  } else {
    console.log("Starting worker process...");
    await startWorker();
  }
}

main().catch((error) => {
  console.error("Failed to start server:", error);
  process.exit(1);
});
