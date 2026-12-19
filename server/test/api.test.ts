import { afterEach, describe, expect, test } from "bun:test";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { createApp, type AppOptions, type WattsServer } from "../src/app.ts";
import { CounterDb } from "../src/db.ts";
import type { Snapshot } from "../src/types.ts";

const BASE_NOW = Date.parse("2026-12-18T12:00:00.000Z");

interface TestContext {
  app: WattsServer;
  server: ReturnType<typeof Bun.serve>;
  url: string;
  clock: { value: number };
  dir: string;
  stop: () => void;
}

const contexts: TestContext[] = [];

function startServer(
  overrides: Partial<AppOptions> & { startNow?: number } = {},
): TestContext {
  const { startNow = BASE_NOW, ...appOverrides } = overrides;
  const dir = mkdtempSync(join(tmpdir(), "wattsup-test-"));
  const clock = { value: startNow };
  const app = createApp({
    dbPath: join(dir, "test.sqlite"),
    sseHeartbeatMs: 100_000,
    now: () => clock.value,
    ...appOverrides,
  });
  const server = Bun.serve({
    port: 0,
    hostname: "127.0.0.1",
    fetch: app.fetch,
    idleTimeout: 60,
  });
  const context: TestContext = {
    app,
    server,
    url: `http://127.0.0.1:${server.port}`,
    clock,
    dir,
    stop: () => {
      server.stop(true);
      app.close();
      rmSync(dir, { recursive: true, force: true });
    },
  };
  contexts.push(context);
  return context;
}

afterEach(() => {
  while (contexts.length > 0) {
    contexts.pop()?.stop();
  }
});

function contribution(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    deviceId: "11111111-1111-4111-8111-111111111111",
    workoutId: crypto.randomUUID(),
    reps: 20,
    completedAt: "2026-12-18T11:50:00.000Z",
    ...overrides,
  };
}

async function postContribution(
  context: TestContext,
  body: unknown,
  headers: Record<string, string> = {},
): Promise<Response> {
  return fetch(`${context.url}/api/v1/contributions`, {
    method: "POST",
    headers: { "Content-Type": "application/json", ...headers },
    body: typeof body === "string" ? body : JSON.stringify(body),
  });
}

async function getSnapshot(context: TestContext): Promise<Snapshot> {
  const response = await fetch(`${context.url}/api/v1/global`);
  expect(response.status).toBe(200);
  return (await response.json()) as Snapshot;
}

interface SseReader {
  nextEvent: (timeoutMs?: number) => Promise<{ event: string; data: string } | null>;
  close: () => Promise<void>;
}

async function openStream(context: TestContext): Promise<SseReader> {
  const controller = new AbortController();
  const response = await fetch(`${context.url}/api/v1/stream`, {
    headers: { Accept: "text/event-stream" },
    signal: controller.signal,
  });
  if (!response.ok || !response.body) {
    throw new Error(`stream failed with ${response.status}`);
  }
  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = "";
  let closed = false;

  const nextEvent = async (
    timeoutMs = 2500,
  ): Promise<{ event: string; data: string } | null> => {
    const deadline = Date.now() + timeoutMs;
    while (true) {
      const boundary = buffer.indexOf("\n\n");
      if (boundary >= 0) {
        const rawEvent = buffer.slice(0, boundary);
        buffer = buffer.slice(boundary + 2);
        let event = "message";
        const dataLines: string[] = [];
        for (const line of rawEvent.split("\n")) {
          if (line.startsWith("event:")) event = line.slice(6).trim();
          if (line.startsWith("data:")) dataLines.push(line.slice(5).trim());
        }
        // Ignore comment-only heartbeats and keep waiting for a real event.
        if (dataLines.length === 0) continue;
        return { event, data: dataLines.join("\n") };
      }
      const remaining = deadline - Date.now();
      if (remaining <= 0) return null;
      let timer: ReturnType<typeof setTimeout> | undefined;
      const chunk = await Promise.race([
        reader.read(),
        new Promise<"timeout">((resolve) => {
          timer = setTimeout(() => resolve("timeout"), remaining);
        }),
      ]);
      if (timer) clearTimeout(timer);
      if (chunk === "timeout") return null;
      if (chunk.done) return null;
      buffer += decoder.decode(chunk.value, { stream: true });
    }
  };

  const close = async (): Promise<void> => {
    if (closed) return;
    closed = true;
    controller.abort();
    try {
      await reader.cancel();
    } catch {
      // Already aborted.
    }
  };

  return { nextEvent, close };
}

describe("health, snapshot and static routes", () => {
  test("health responds and global starts at zero", async () => {
    const ctx = startServer();
    const health = await fetch(`${ctx.url}/api/v1/health`);
    expect(health.status).toBe(200);
    expect(health.headers.get("content-type")).toContain("application/json");
    const healthBody = (await health.json()) as { ok: boolean; uptimeSeconds: number };
    expect(healthBody.ok).toBe(true);
    expect(typeof healthBody.uptimeSeconds).toBe("number");

    const snapshot = await getSnapshot(ctx);
    expect(snapshot).toEqual({ total: 0, today: 0, workoutsToday: 0, updatedAt: BASE_NOW });
  });

  test("serves the branded dashboard, favicon and fonts", async () => {
    const ctx = startServer();
    const page = await fetch(`${ctx.url}/`);
    expect(page.status).toBe(200);
    expect(page.headers.get("content-type")).toContain("text/html");
    const html = await page.text();
    expect(html).toContain("global push-ups");
    expect(html).toContain("/api/v1/stream");
    expect(html).toContain("EventSource");

    const favicon = await fetch(`${ctx.url}/favicon.svg`);
    expect(favicon.status).toBe(200);
    expect(favicon.headers.get("content-type")).toContain("image/svg+xml");

    const font = await fetch(`${ctx.url}/fonts/InterTight-900.ttf`);
    expect(font.status).toBe(200);
    expect(font.headers.get("content-type")).toBe("font/ttf");
    expect((await font.arrayBuffer()).byteLength).toBeGreaterThan(100_000);

    const missing = await fetch(`${ctx.url}/fonts/../../etc/passwd`);
    expect(missing.status).toBe(404);
  });

  test("unknown API routes return JSON 404 with CORS and methods are enforced", async () => {
    const ctx = startServer();
    const missing = await fetch(`${ctx.url}/api/v1/nope`);
    expect(missing.status).toBe(404);
    expect(missing.headers.get("access-control-allow-origin")).toBe("*");
    expect(((await missing.json()) as { error: string }).error).toBe("not_found");

    const wrongMethod = await fetch(`${ctx.url}/api/v1/contributions`);
    expect(wrongMethod.status).toBe(405);
    expect(wrongMethod.headers.get("allow")).toContain("POST");

    const options = await fetch(`${ctx.url}/api/v1/contributions`, { method: "OPTIONS" });
    expect(options.status).toBe(204);
    expect(options.headers.get("access-control-allow-methods")).toContain("POST");
    expect(options.headers.get("access-control-allow-headers")).toContain("Content-Type");
  });
});

describe("contributions", () => {
  test("accepts a contribution, updates aggregates and is idempotent on retry", async () => {
    const ctx = startServer();
    const workoutId = crypto.randomUUID();
    const body = contribution({ workoutId, reps: 28 });

    const first = await postContribution(ctx, body);
    expect(first.status).toBe(201);
    expect(first.headers.get("access-control-allow-origin")).toBe("*");
    const firstJson = (await first.json()) as {
      accepted: boolean;
      duplicate: boolean;
      reps: number;
      snapshot: Snapshot;
    };
    expect(firstJson).toEqual({
      accepted: true,
      duplicate: false,
      reps: 28,
      snapshot: { total: 28, today: 28, workoutsToday: 1, updatedAt: BASE_NOW },
    });

    // Retrying the same workout (even with different reps in the payload) never double counts.
    const retry = await postContribution(ctx, { ...body, reps: 999 });
    expect(retry.status).toBe(200);
    const retryJson = (await retry.json()) as {
      accepted: boolean;
      duplicate: boolean;
      reps: number;
      snapshot: Snapshot;
    };
    expect(retryJson.duplicate).toBe(true);
    expect(retryJson.reps).toBe(28);
    expect(retryJson.snapshot.total).toBe(28);
    expect(retryJson.snapshot.workoutsToday).toBe(1);

    const second = await postContribution(ctx, contribution({ reps: 12 }));
    expect(second.status).toBe(201);
    const secondJson = (await second.json()) as { snapshot: Snapshot };
    expect(secondJson.snapshot).toMatchObject({ total: 40, today: 40, workoutsToday: 2 });

    const snapshot = await getSnapshot(ctx);
    expect(snapshot).toMatchObject({ total: 40, today: 40, workoutsToday: 2 });
    expect(ctx.app.db.rowCount()).toBe(2);
  });

  test("normalises UUID case for idempotency and stores only a salted install hash", async () => {
    const ctx = startServer({ pepper: "test-pepper" });
    const workoutId = "ABCDEF12-3456-4789-8ABC-DEF123456789";
    const deviceId = "11111111-1111-4111-8111-111111111111";
    const first = await postContribution(ctx, contribution({ workoutId, deviceId }));
    expect(first.status).toBe(201);

    const duplicate = await postContribution(
      ctx,
      contribution({ workoutId: workoutId.toLowerCase(), deviceId }),
    );
    expect(duplicate.status).toBe(200);
    expect(((await duplicate.json()) as { duplicate: boolean }).duplicate).toBe(true);

    const stored = ctx.app.db.findByWorkoutId(workoutId.toLowerCase());
    expect(stored).not.toBeNull();
    expect(stored?.deviceHash).toMatch(/^[0-9a-f]{64}$/);
    expect(stored?.deviceHash).not.toContain(deviceId);
    expect(ctx.app.db.rowCount()).toBe(1);
  });

  test("old workouts count toward the total but not toward today", async () => {
    const ctx = startServer();
    const yesterday = await postContribution(
      ctx,
      contribution({ reps: 30, completedAt: "2026-12-17T18:00:00.000Z" }),
    );
    expect(yesterday.status).toBe(201);
    const today = await postContribution(
      ctx,
      contribution({ reps: 10, completedAt: "2026-12-18T06:00:00.000Z" }),
    );
    expect(today.status).toBe(201);
    const snapshot = await getSnapshot(ctx);
    expect(snapshot).toMatchObject({ total: 40, today: 10, workoutsToday: 1 });
  });

  test("implausible timestamps are clamped to server time", async () => {
    const ctx = startServer();
    const future = await postContribution(
      ctx,
      contribution({ reps: 5, completedAt: "2030-01-01T00:00:00.000Z" }),
    );
    expect(future.status).toBe(201);
    const ancient = await postContribution(
      ctx,
      contribution({ reps: 7, completedAt: "2020-01-01T00:00:00.000Z" }),
    );
    expect(ancient.status).toBe(201);
    const snapshot = await getSnapshot(ctx);
    expect(snapshot).toMatchObject({ total: 12, today: 12, workoutsToday: 2 });
  });

  test("UTC day rollover resets today's counters while preserving the total", async () => {
    const ctx = startServer({ startNow: Date.parse("2026-12-18T23:59:50.000Z") });
    const before = await postContribution(
      ctx,
      contribution({ reps: 9, completedAt: "2026-12-18T23:59:49.000Z" }),
    );
    expect(before.status).toBe(201);
    expect((await getSnapshot(ctx)).today).toBe(9);

    ctx.clock.value = Date.parse("2026-12-19T00:00:05.000Z");
    expect(await getSnapshot(ctx)).toMatchObject({ total: 9, today: 0, workoutsToday: 0 });

    // A delayed workout completed just before midnight lands in the total, not in the new day.
    const delayed = await postContribution(
      ctx,
      contribution({ reps: 4, completedAt: "2026-12-18T23:59:58.000Z" }),
    );
    expect(delayed.status).toBe(201);
    expect((await getSnapshot(ctx)).today).toBe(0);

    const fresh = await postContribution(
      ctx,
      contribution({ reps: 6, completedAt: "2026-12-19T00:00:04.000Z" }),
    );
    expect(fresh.status).toBe(201);
    expect(await getSnapshot(ctx)).toMatchObject({ total: 19, today: 6, workoutsToday: 1 });
  });

  test("validates every field, JSON shape, content type and body size", async () => {
    const ctx = startServer();
    const cases: Array<Record<string, unknown>> = [
      { reps: 10, completedAt: "2026-12-18T11:50:00.000Z" },
      { ...contribution(), deviceId: "not-a-uuid" },
      { ...contribution(), deviceId: 42 },
      { ...contribution(), workoutId: "1234" },
      { ...contribution(), reps: 0 },
      { ...contribution(), reps: 2001 },
      { ...contribution(), reps: 12.5 },
      { ...contribution(), reps: "12" },
      { ...contribution(), completedAt: "2026-12-18 11:50:00" },
      { ...contribution(), completedAt: "2026-12-18T11:50:00.000Z extra" },
      { ...contribution(), completedAt: 1766058600000 },
    ];
    for (const body of cases) {
      const response = await postContribution(ctx, body);
      expect(response.status).toBe(400);
      const json = (await response.json()) as { error: string; message: string };
      expect(json.error).toBe("invalid_request");
      expect(json.message.length).toBeGreaterThan(0);
    }

    for (const raw of ["null", "[]", '"hello"', "{not json"]) {
      const response = await postContribution(ctx, raw);
      expect(response.status).toBe(400);
      const json = (await response.json()) as { error: string };
      expect(["invalid_request", "invalid_json"]).toContain(json.error);
    }

    const wrongType = await fetch(`${ctx.url}/api/v1/contributions`, {
      method: "POST",
      headers: { "Content-Type": "text/plain" },
      body: JSON.stringify(contribution()),
    });
    expect(wrongType.status).toBe(415);

    const oversized = await postContribution(ctx, {
      ...contribution(),
      padding: "x".repeat(10_000),
    });
    expect(oversized.status).toBe(413);
    expect(((await oversized.json()) as { error: string }).error).toBe("payload_too_large");

    expect(ctx.app.db.rowCount()).toBe(0);
  });

  test("uppercase UUIDs and non-v4 UUID variants are accepted", async () => {
    const ctx = startServer();
    const ok = await postContribution(
      ctx,
      contribution({ deviceId: "6BA7B810-9DAD-11D1-80B4-00C04FD430C8" }),
    );
    expect(ok.status).toBe(201);
  });
});

describe("rate limiting", () => {
  test("limits request frequency per install while allowing retries and other installs", async () => {
    const ctx = startServer({
      rateLimitMax: 2,
      rateLimitWindowMs: 60_000,
      repsLimitMax: 100_000,
    });
    const deviceA = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
    const deviceB = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb";
    const firstBody = contribution({ deviceId: deviceA });
    expect((await postContribution(ctx, firstBody)).status).toBe(201);
    expect((await postContribution(ctx, contribution({ deviceId: deviceA }))).status).toBe(201);

    const limited = await postContribution(ctx, contribution({ deviceId: deviceA }));
    expect(limited.status).toBe(429);
    expect(Number(limited.headers.get("retry-after"))).toBeGreaterThanOrEqual(1);
    expect(((await limited.json()) as { error: string }).error).toBe("rate_limited");

    // Retrying an already accepted workout is idempotent, not a new request against the limit.
    const duplicate = await postContribution(ctx, firstBody);
    expect(duplicate.status).toBe(200);
    expect(((await duplicate.json()) as { duplicate: boolean }).duplicate).toBe(true);

    // A different install is unaffected.
    expect((await postContribution(ctx, contribution({ deviceId: deviceB }))).status).toBe(201);
    expect(ctx.app.db.rowCount()).toBe(3);

    // Once the window slides past the old requests, the first install may contribute again.
    ctx.clock.value += 60_001;
    expect((await postContribution(ctx, contribution({ deviceId: deviceA }))).status).toBe(201);
  });

  test("limits total reps per install per window and reports when capacity returns", async () => {
    const ctx = startServer({
      rateLimitMax: 10,
      rateLimitWindowMs: 60_000,
      repsLimitMax: 100,
      repsLimitWindowMs: 60_000,
    });
    const device = "cccccccc-cccc-4ccc-8ccc-cccccccccccc";
    const sixty = contribution({ deviceId: device, reps: 60 });
    expect((await postContribution(ctx, sixty)).status).toBe(201);

    const over = await postContribution(ctx, contribution({ deviceId: device, reps: 45 }));
    expect(over.status).toBe(429);
    const retryAfter = Number(over.headers.get("retry-after"));
    expect(retryAfter).toBeGreaterThanOrEqual(59);
    expect(retryAfter).toBeLessThanOrEqual(61);

    // A smaller contribution that still fits is accepted.
    expect((await postContribution(ctx, contribution({ deviceId: device, reps: 40 }))).status).toBe(201);
    expect(ctx.app.db.snapshot(ctx.clock.value)).toMatchObject({ total: 100, today: 100 });

    // A single workout larger than the whole hourly budget is rejected until the window empties.
    const huge = await postContribution(ctx, contribution({ deviceId: device, reps: 150 }));
    expect(huge.status).toBe(429);

    ctx.clock.value += 60_001;
    expect((await postContribution(ctx, contribution({ deviceId: device, reps: 100 }))).status).toBe(201);
  });
});

describe("realtime stream", () => {
  test("sends an initial snapshot, then broadcasts each accepted contribution", async () => {
    const ctx = startServer();
    const stream = await openStream(ctx);
    try {
      const initial = await stream.nextEvent();
      expect(initial?.event).toBe("snapshot");
      expect(JSON.parse(initial?.data ?? "{}")).toMatchObject({ total: 0, today: 0 });

      const firstBody = contribution({ reps: 14 });
      const posted = await postContribution(ctx, firstBody);
      expect(posted.status).toBe(201);

      const update = await stream.nextEvent();
      expect(update?.event).toBe("snapshot");
      const snapshot = JSON.parse(update?.data ?? "{}") as Snapshot;
      expect(snapshot).toMatchObject({ total: 14, today: 14, workoutsToday: 1 });

      // A duplicate is acknowledged but is not rebroadcast: the very next event must be the
      // snapshot for the following accepted workout, not a repeated total of 14.
      const duplicate = await postContribution(ctx, firstBody);
      expect(duplicate.status).toBe(200);
      expect(((await duplicate.json()) as { duplicate: boolean }).duplicate).toBe(true);

      const second = await postContribution(ctx, contribution({ reps: 6 }));
      expect(second.status).toBe(201);
      const third = await stream.nextEvent();
      expect(third?.event).toBe("snapshot");
      expect(JSON.parse(third?.data ?? "{}")).toMatchObject({ total: 20, today: 20, workoutsToday: 2 });
    } finally {
      await stream.close();
    }
  });

  test("fans out to multiple clients, exposes SSE headers and drops disconnected clients", async () => {
    const ctx = startServer();
    const [a, b] = await Promise.all([openStream(ctx), openStream(ctx)]);
    try {
      expect((await a.nextEvent())?.event).toBe("snapshot");
      expect((await b.nextEvent())?.event).toBe("snapshot");

      const res = await fetch(`${ctx.url}/api/v1/stream`, {
        headers: { Accept: "text/event-stream" },
      });
      expect(res.headers.get("content-type")).toContain("text/event-stream");
      expect(res.headers.get("cache-control")).toContain("no-cache");
      expect(res.headers.get("access-control-allow-origin")).toBe("*");
      await res.body?.cancel();

      expect((await postContribution(ctx, contribution({ reps: 3 }))).status).toBe(201);
      expect(JSON.parse((await a.nextEvent())?.data ?? "{}").total).toBe(3);
      expect(JSON.parse((await b.nextEvent())?.data ?? "{}").total).toBe(3);
    } finally {
      await a.close();
      await b.close();
    }

    // Allow the server to observe the aborted streams, then confirm broadcast still works.
    await Bun.sleep(30);
    await postContribution(ctx, contribution({ reps: 4 }));
    expect(ctx.app.hub.clientCount).toBeLessThanOrEqual(1);
  });

  test("heartbeat comments keep quiet streams alive", async () => {
    const ctx = startServer({ sseHeartbeatMs: 30 });
    const controller = new AbortController();
    const response = await fetch(`${ctx.url}/api/v1/stream`, {
      headers: { Accept: "text/event-stream" },
      signal: controller.signal,
    });
    const reader = response.body!.getReader();
    const decoder = new TextDecoder();
    let text = "";
    while (!text.includes(": ping")) {
      const chunk = await reader.read();
      if (chunk.done) break;
      text += decoder.decode(chunk.value, { stream: true });
    }
    expect(text).toContain("event: snapshot");
    expect(text).toContain(": ping");
    controller.abort();
    try {
      await reader.cancel();
    } catch {
      // Stream already aborted.
    }
  });
});

describe("persistence", () => {
  test("contributions and duplicate protection survive reopening the SQLite file", () => {
    const dir = mkdtempSync(join(tmpdir(), "wattsup-persist-"));
    try {
      const path = join(dir, "counter.sqlite");
      const workoutId = crypto.randomUUID();
      const first = new CounterDb(path);
      expect(
        first.insert({
          workoutId,
          deviceHash: "hash",
          reps: 17,
          completedAtMs: BASE_NOW,
          createdAtMs: BASE_NOW,
        }),
      ).toBe(true);
      expect(first.insert({
        workoutId,
        deviceHash: "hash",
        reps: 99,
        completedAtMs: BASE_NOW,
        createdAtMs: BASE_NOW,
      })).toBe(false);
      expect(first.snapshot(BASE_NOW)).toMatchObject({ total: 17, today: 17, workoutsToday: 1 });
      first.close();

      const reopened = new CounterDb(path);
      expect(reopened.findByWorkoutId(workoutId)?.reps).toBe(17);
      expect(reopened.snapshot(BASE_NOW)).toMatchObject({ total: 17, today: 17, workoutsToday: 1 });
      expect(reopened.insert({
        workoutId,
        deviceHash: "hash",
        reps: 99,
        completedAtMs: BASE_NOW,
        createdAtMs: BASE_NOW,
      })).toBe(false);
      expect(reopened.snapshot(BASE_NOW).total).toBe(17);
      reopened.close();
    } finally {
      rmSync(dir, { recursive: true, force: true });
    }
  });
});
