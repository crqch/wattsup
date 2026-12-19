import { createHash } from "node:crypto";
import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { CounterDb } from "./db.ts";
import { RateLimiter } from "./rateLimit.ts";
import { SseHub } from "./sse.ts";
import {
  DEFAULT_PEPPER,
  MAX_BODY_BYTES,
  type Snapshot,
  type StoredContribution,
} from "./types.ts";
import { validateContribution } from "./validation.ts";

export interface AppOptions {
  /** SQLite path, or ":memory:" for tests. */
  dbPath: string;
  /** Salt mixed into install-ID hashes before storage/rate limiting. */
  pepper?: string;
  corsOrigin?: string;
  /** Accepted contribution requests allowed per install inside `countWindowMs`. */
  rateLimitMax?: number;
  rateLimitWindowMs?: number;
  /** Accepted reps allowed per install inside `repsWindowMs`. */
  repsLimitMax?: number;
  repsLimitWindowMs?: number;
  sseHeartbeatMs?: number;
  /** Override dashboard markup (tests). Defaults to src/public/index.html. */
  dashboardHtml?: string;
  publicDir?: string;
  /** Injectable clock for deterministic tests. */
  now?: () => number;
}

export interface WattsServer {
  fetch: (request: Request) => Promise<Response>;
  close: () => void;
  db: CounterDb;
  hub: SseHub;
  limiter: RateLimiter;
  snapshot: () => Snapshot;
}

const DEFAULT_PUBLIC_DIR = fileURLToPath(new URL("./public", import.meta.url));

const FONT_ROUTES: Record<string, string> = {
  "/fonts/InterTight-500.ttf": "InterTight-500.ttf",
  "/fonts/InterTight-700.ttf": "InterTight-700.ttf",
  "/fonts/InterTight-900.ttf": "InterTight-900.ttf",
  "/fonts/JetBrainsMono-500.ttf": "JetBrainsMono-500.ttf",
  "/fonts/JetBrainsMono-700.ttf": "JetBrainsMono-700.ttf",
};

const FAVICON_SVG = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">
  <rect width="64" height="64" rx="16" fill="#0C0D0B"/>
  <path d="M13 24 L20 44 L27 31 L34 44 L42 24" fill="none" stroke="#CEFB40" stroke-width="5.5" stroke-linecap="round" stroke-linejoin="round"/>
  <path d="M49 40 V20 M42 27 L49 20 L56 27" fill="none" stroke="#F9F9F5" stroke-width="5.5" stroke-linecap="round" stroke-linejoin="round"/>
</svg>`;

function loadText(path: string, label: string): string {
  if (!existsSync(path)) {
    throw new Error(`WATTS up server: missing ${label} at ${path}`);
  }
  return readFileSync(path, "utf8");
}

function loadOptionalBuffer(path: string): Uint8Array | null {
  if (!existsSync(path)) return null;
  return new Uint8Array(readFileSync(path));
}

function deviceHashFor(pepper: string, deviceId: string): string {
  return createHash("sha256").update(`${pepper}:${deviceId}`).digest("hex");
}

function jsonResponse(
  status: number,
  body: unknown,
  baseHeaders: Record<string, string>,
  extraHeaders: Record<string, string> = {},
): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      ...baseHeaders,
      ...extraHeaders,
    },
  });
}

/**
 * Build the HTTP application. Kept free of `Bun.serve` so tests can bind it to an ephemeral port
 * and the entry point stays a thin wrapper around configuration and signal handling.
 */
export function createApp(options: AppOptions): WattsServer {
  const publicDir = options.publicDir ?? DEFAULT_PUBLIC_DIR;
  const dashboardHtml =
    options.dashboardHtml ?? loadText(join(publicDir, "index.html"), "dashboard markup");
  const now = options.now ?? Date.now;
  const corsOrigin = options.corsOrigin ?? "*";
  const pepper = options.pepper ?? DEFAULT_PEPPER;
  const corsHeaders: Record<string, string> = { "Access-Control-Allow-Origin": corsOrigin };

  const fonts = new Map<string, Uint8Array | null>();
  for (const [route, file] of Object.entries(FONT_ROUTES)) {
    fonts.set(route, loadOptionalBuffer(join(publicDir, "fonts", file)));
  }

  const db = new CounterDb(options.dbPath);
  const limiter = new RateLimiter({
    maxContributions: options.rateLimitMax ?? 60,
    countWindowMs: options.rateLimitWindowMs ?? 5 * 60 * 1000,
    maxReps: options.repsLimitMax ?? 10_000,
    repsWindowMs: options.repsLimitWindowMs ?? 60 * 60 * 1000,
    now,
  });
  const hub = new SseHub({
    heartbeatMs: options.sseHeartbeatMs ?? 20_000,
    headers: corsHeaders,
  });

  const snapshot = (): Snapshot => db.snapshot(now());

  const handleContribution = async (request: Request): Promise<Response> => {
    const contentType = (request.headers.get("content-type") ?? "").toLowerCase();
    if (!contentType.startsWith("application/json")) {
      return jsonResponse(
        415,
        { error: "unsupported_media_type", message: "content-type must be application/json" },
        corsHeaders,
      );
    }

    const declaredLength = Number(request.headers.get("content-length") ?? "0");
    if (Number.isFinite(declaredLength) && declaredLength > MAX_BODY_BYTES) {
      return jsonResponse(
        413,
        { error: "payload_too_large", message: `body must be at most ${MAX_BODY_BYTES} bytes` },
        corsHeaders,
      );
    }

    let text: string;
    try {
      const buffer = await request.arrayBuffer();
      if (buffer.byteLength > MAX_BODY_BYTES) {
        return jsonResponse(
          413,
          { error: "payload_too_large", message: `body must be at most ${MAX_BODY_BYTES} bytes` },
          corsHeaders,
        );
      }
      text = new TextDecoder().decode(buffer);
    } catch {
      return jsonResponse(
        400,
        { error: "invalid_request", message: "request body could not be read" },
        corsHeaders,
      );
    }

    let raw: unknown;
    try {
      raw = JSON.parse(text);
    } catch {
      return jsonResponse(
        400,
        { error: "invalid_json", message: "body must be valid JSON" },
        corsHeaders,
      );
    }

    const nowMs = now();
    const validation = validateContribution(raw, nowMs);
    if (!validation.ok) {
      return jsonResponse(
        400,
        { error: "invalid_request", message: validation.message },
        corsHeaders,
      );
    }
    const contribution = validation.value;

    // Idempotency: a retried workout is acknowledged without touching totals or rate limits.
    const existing: StoredContribution | null = db.findByWorkoutId(contribution.workoutId);
    if (existing) {
      return jsonResponse(
        200,
        {
          accepted: true,
          duplicate: true,
          reps: existing.reps,
          snapshot: snapshot(),
        },
        corsHeaders,
      );
    }

    const deviceHash = deviceHashFor(pepper, contribution.deviceId);
    const decision = limiter.check(deviceHash, contribution.reps);
    if (!decision.allowed) {
      const message =
        decision.reason === "count"
          ? "too many contributions from this install; slow down and try again shortly"
          : "rep limit reached for this install; try again when older reps age out";
      return jsonResponse(
        429,
        { error: "rate_limited", message },
        corsHeaders,
        { "Retry-After": String(decision.retryAfterSeconds) },
      );
    }

    const inserted = db.insert({
      workoutId: contribution.workoutId,
      deviceHash,
      reps: contribution.reps,
      completedAtMs: contribution.completedAtMs,
      createdAtMs: nowMs,
    });

    if (!inserted) {
      // Extremely unlikely race with another request carrying the same workout ID.
      const raced = db.findByWorkoutId(contribution.workoutId);
      return jsonResponse(
        200,
        {
          accepted: true,
          duplicate: true,
          reps: raced?.reps ?? contribution.reps,
          snapshot: snapshot(),
        },
        corsHeaders,
      );
    }

    const next = snapshot();
    hub.broadcast(next);
    return jsonResponse(
      201,
      { accepted: true, duplicate: false, reps: contribution.reps, snapshot: next },
      corsHeaders,
    );
  };

  const fetch = async (request: Request): Promise<Response> => {
    try {
      const url = new URL(request.url);
      const path = url.pathname;
      const method = request.method.toUpperCase();

      if (method === "OPTIONS") {
        return new Response(null, {
          status: 204,
          headers: {
            ...corsHeaders,
            "Access-Control-Allow-Methods": "GET,POST,OPTIONS",
            "Access-Control-Allow-Headers": "Content-Type",
            "Access-Control-Max-Age": "86400",
          },
        });
      }

      if (path.startsWith("/api/")) {
        if (method === "GET" && path === "/api/v1/health") {
          return jsonResponse(
            200,
            { ok: true, uptimeSeconds: Math.floor(process.uptime()) },
            corsHeaders,
          );
        }
        if (method === "GET" && path === "/api/v1/global") {
          return jsonResponse(200, snapshot(), corsHeaders);
        }
        if (method === "GET" && path === "/api/v1/stream") {
          return hub.connect(request, snapshot());
        }
        if (method === "POST" && path === "/api/v1/contributions") {
          return await handleContribution(request);
        }
        const knownPath = ["/api/v1/health", "/api/v1/global", "/api/v1/stream", "/api/v1/contributions"].includes(path);
        if (knownPath) {
          return jsonResponse(
            405,
            { error: "method_not_allowed", message: `${method} is not allowed on ${path}` },
            corsHeaders,
            { Allow: path === "/api/v1/contributions" ? "POST, OPTIONS" : "GET, OPTIONS" },
          );
        }
        return jsonResponse(
          404,
          { error: "not_found", message: `no API route for ${path}` },
          corsHeaders,
        );
      }

      if (method !== "GET" && method !== "HEAD") {
        return new Response("Method Not Allowed", { status: 405, headers: { Allow: "GET, HEAD" } });
      }

      if (path === "/" || path === "/index.html") {
        return new Response(dashboardHtml, {
          status: 200,
          headers: {
            "Content-Type": "text/html; charset=utf-8",
            "Cache-Control": "no-cache",
          },
        });
      }
      if (path === "/favicon.svg" || path === "/favicon.ico") {
        return new Response(FAVICON_SVG, {
          status: 200,
          headers: {
            "Content-Type": "image/svg+xml; charset=utf-8",
            "Cache-Control": "public, max-age=86400",
          },
        });
      }
      const font = fonts.get(path);
      if (font) {
        return new Response(font as unknown as BodyInit, {
          status: 200,
          headers: {
            "Content-Type": "font/ttf",
            "Cache-Control": "public, max-age=604800, immutable",
          },
        });
      }

      return new Response("Not Found", {
        status: 404,
        headers: { "Content-Type": "text/plain; charset=utf-8" },
      });
    } catch (error) {
      console.error("[wattsup-server] unhandled request error", error);
      return jsonResponse(
        500,
        { error: "internal_error", message: "something went wrong" },
        corsHeaders,
      );
    }
  };

  return {
    fetch,
    close: () => {
      hub.closeAll();
      db.close();
    },
    db,
    hub,
    limiter,
    snapshot,
  };
}
