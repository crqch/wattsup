# WATTS up server API (v1)

Hosted community instance: **https://wattsup.crqch.dev**. Base URL: any watts up server origin,
e.g. `https://counter.example.com`. All endpoints live under `/api/v1`. JSON responses use `Content-Type: application/json; charset=utf-8` and
`Cache-Control: no-store`. CORS is open by default (`Access-Control-Allow-Origin: *`, configurable
with `CORS_ORIGIN`) so the Android client and browser dashboards can call the API directly.

A snapshot is always:

```json
{
  "total": 9727929,
  "today": 12480,
  "workoutsToday": 612,
  "updatedAt": 1766074680000
}
```

- `total`: every opted-in rep ever accepted by this server.
- `today`: reps whose `completedAt` falls on the server's current **UTC** calendar day.
- `workoutsToday`: accepted workouts on that same UTC day.
- `updatedAt`: server clock in epoch milliseconds when this snapshot was produced.

## Endpoints

### `GET /api/v1/health`

```json
{ "ok": true, "uptimeSeconds": 123 }
```

### `GET /api/v1/global`

Returns the current snapshot. No authentication.

```bash
curl -s https://counter.example.com/api/v1/global
```

### `GET /api/v1/stream`

Server-Sent Events stream (`Content-Type: text/event-stream; charset=utf-8`). On connect the server
immediately sends a `snapshot` event, then broadcasts a new one to every connected client whenever a
contribution is accepted. Duplicate acknowledgements do not rebroadcast. A comment heartbeat
(`: ping`) is sent every `SSE_HEARTBEAT_MS` (default 20 s).

```
event: snapshot
data: {"total":9727929,"today":12480,"workoutsToday":612,"updatedAt":1766074680000}

: ping
```

Clients should treat a quiet stream as offline after ~45 s without bytes and reconnect with
exponential backoff; the Android client reconnects from 1 s up to 15 s. `Last-Event-ID` is not
required, because snapshots are self-contained and idempotent.

### `POST /api/v1/contributions`

Idempotently adds one finished workout's reps. Request body must be `application/json`, at most
8,192 bytes.

```json
{
  "deviceId": "7c0d9f1e-5a3b-4d8e-9c4f-2a6b8d0e1f23",
  "workoutId": "b1f4e8a2-3c5d-4e6f-8a7b-9c0d1e2f3a4b",
  "reps": 28,
  "completedAt": "2026-12-18T16:17:00.000Z"
}
```

| Field | Rules |
| --- | --- |
| `deviceId` | UUID string (versions 1-8, RFC 4122 variant). Normalised to lowercase and hashed with the server pepper before storage; the raw value is never stored. |
| `workoutId` | UUID string. Unique idempotency key. Normalised to lowercase. |
| `reps` | Integer 1-2000. |
| `completedAt` | ISO-8601 timestamp with `Z` or a `±hh:mm` offset. Values more than 5 minutes in the future or more than 7 days in the past are clamped to server time. |

Only these four fields are read; any extra fields are ignored by the server, and the Android client
sends exactly these four.

**Responses**

- `201 Created`, accepted:

  ```json
  {
    "accepted": true,
    "duplicate": false,
    "reps": 28,
    "snapshot": { "total": 9727957, "today": 12508, "workoutsToday": 613, "updatedAt": 1766074700000 }
  }
  ```

- `200 OK`, idempotent duplicate: the `workoutId` was already recorded. No totals change, no SSE
  broadcast. `duplicate` is `true`, `reps` is the originally recorded value and `snapshot` is current.

- `400 Bad Request`: `{ "error": "invalid_json" | "invalid_request", "message": "..." }`.
- `413 Payload Too Large`: body exceeds 8,192 bytes.
- `415 Unsupported Media Type`: `Content-Type` is not `application/json`.
- `429 Too Many Requests`: per-install sliding-window limit hit. Includes `Retry-After` seconds and
  `{ "error": "rate_limited", "message": "..." }`. Defaults: 60 accepted contributions per 5 minutes
  and 10,000 accepted reps per hour, per salted install hash. Duplicates and invalid requests do not
  consume limit budget. Limits are in-memory and reset when the server restarts.
- `405 Method Not Allowed`: wrong method on a known route (includes `Allow` header).
- `404 Not Found`: unknown API route: `{ "error": "not_found", "message": "..." }`.
- `500 Internal Server Error`: `{ "error": "internal_error", "message": "something went wrong" }`.

**Retry semantics for clients:** retry network errors, `401`, `403`, `404`, `429`, `5xx` and
malformed success bodies; keep the queue row and resend the identical payload. Drop the row only on
`400`, `413`, `415` and `422`. Because `workoutId` is unique, a retry after a lost response is safe.

`OPTIONS /api/v1/*` returns `204 No Content` with `Access-Control-Allow-Methods: GET,POST,OPTIONS`,
`Access-Control-Allow-Headers: Content-Type` and `Access-Control-Max-Age: 86400`.

### Static routes

| Route | Purpose |
| --- | --- |
| `GET /` | Live web dashboard (same brand tokens, self-contained HTML/CSS/JS, uses `EventSource`). |
| `GET /favicon.svg` | Brand mark. |
| `GET /fonts/*.ttf` | Bundled Inter Tight and JetBrains Mono files used by the dashboard. |

## Running the server

Requirements: [Bun](https://bun.sh) 1.x. There are no runtime npm dependencies.

```bash
cd server
bun install            # only dev types + TypeScript for `bun run typecheck`
bun start              # http://localhost:8787
bun test               # end-to-end API, SSE, rate-limit and persistence tests
bun run typecheck
```

| Env variable | Default | Notes |
| --- | --- | --- |
| `PORT` | `8787` | HTTP port. |
| `HOST` | `0.0.0.0` | Bind address. |
| `DATA_DIR` | `./data` | Directory created for the SQLite file. |
| `DB_PATH` | `$DATA_DIR/wattsup.sqlite` | Override the database path directly (`:memory:` works for throwaway runs). |
| `WATTSUP_PEPPER` | `wattsup-local-pepper` | Salt for install-ID hashes and rate-limit keys. Set a long random value in production; changing it resets in-memory rate-limit keys and does not affect totals. |
| `CORS_ORIGIN` | `*` | Value for `Access-Control-Allow-Origin`. |
| `RATE_LIMIT_MAX` / `RATE_LIMIT_WINDOW_MS` | `60` / `300000` | Contribution-count limit per install. |
| `REPS_LIMIT_MAX` / `REPS_LIMIT_WINDOW_MS` | `10000` / `3600000` | Rep limit per install. |
| `SSE_HEARTBEAT_MS` | `20000` | Comment heartbeat interval for streams. Bun's idle timeout is set to 60 s. |

### Docker

```bash
docker build -t wattsup-server ./server
docker run -p 8787:8787 -v wattsup-data:/data \
  -e WATTSUP_PEPPER="$(openssl rand -hex 32)" \
  wattsup-server
```

The image runs as the unprivileged `bun` user, stores SQLite in the `/data` volume, and includes a
health check against `/api/v1/health`. Put it behind any TLS-terminating reverse proxy or platform
load balancer.

### Persistence and scaling

SQLite runs in WAL mode. Totals are recomputed from the `contributions` table at startup and whenever
the UTC day rolls over or a row is inserted. One Bun process is the intended deployment for a
community-sized counter; the API contract (idempotent `workoutId`, snapshots, SSE) is designed so a
future Postgres/Redis implementation can sit behind the same clients.

### Smoke test

```bash
curl -s localhost:8787/api/v1/global
curl -s -X POST localhost:8787/api/v1/contributions \
  -H 'Content-Type: application/json' \
  -d '{"deviceId":"11111111-1111-4111-8111-111111111111","workoutId":"22222222-2222-4222-8222-222222222222","reps":28,"completedAt":"2026-12-18T16:17:00Z"}'
curl -N localhost:8787/api/v1/stream
```
