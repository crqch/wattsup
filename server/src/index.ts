import { mkdirSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { createApp } from "./app.ts";
import { DEFAULT_PEPPER } from "./types.ts";

function envInt(name: string, fallback: number): number {
  const raw = process.env[name];
  if (!raw) return fallback;
  const value = Number(raw);
  return Number.isFinite(value) && value > 0 ? Math.floor(value) : fallback;
}

const port = envInt("PORT", 8787);
const hostname = process.env.HOST ?? "0.0.0.0";
const dataDir = resolve(process.env.DATA_DIR ?? "./data");
const dbPath = process.env.DB_PATH ? resolve(process.env.DB_PATH) : resolve(dataDir, "wattsup.sqlite");
if (dbPath !== ":memory:") {
  mkdirSync(dirname(dbPath), { recursive: true });
}

const app = createApp({
  dbPath,
  pepper: process.env.WATTSUP_PEPPER ?? DEFAULT_PEPPER,
  corsOrigin: process.env.CORS_ORIGIN ?? "*",
  rateLimitMax: envInt("RATE_LIMIT_MAX", 60),
  rateLimitWindowMs: envInt("RATE_LIMIT_WINDOW_MS", 5 * 60 * 1000),
  repsLimitMax: envInt("REPS_LIMIT_MAX", 10_000),
  repsLimitWindowMs: envInt("REPS_LIMIT_WINDOW_MS", 60 * 60 * 1000),
  sseHeartbeatMs: envInt("SSE_HEARTBEAT_MS", 20_000),
});

if (!process.env.WATTSUP_PEPPER) {
  console.warn("[wattsup-server] WATTSUP_PEPPER is not set; using the development default.");
}

const server = Bun.serve({
  port,
  hostname,
  fetch: app.fetch,
  // SSE streams send a heartbeat every 20 s by default; keep the idle window comfortably larger.
  idleTimeout: 60,
});

console.log(`watts up global counter listening on http://${hostname}:${server.port}`);
console.log(`dashboard: http://localhost:${server.port}/ · api: http://localhost:${server.port}/api/v1/global`);
console.log(`sqlite: ${dbPath}`);

let shuttingDown = false;
function shutdown(signal: string): void {
  if (shuttingDown) return;
  shuttingDown = true;
  console.log(`\n[wattsup-server] ${signal} received, shutting down…`);
  try {
    server.stop(true);
  } finally {
    app.close();
    process.exit(0);
  }
}

process.on("SIGINT", () => shutdown("SIGINT"));
process.on("SIGTERM", () => shutdown("SIGTERM"));
