import type { Snapshot } from "./types.ts";

const encoder = new TextEncoder();

export interface SseHubOptions {
  /** Comment heartbeat interval. Keeps proxies and Bun's idle timer from closing quiet streams. */
  heartbeatMs: number;
  /** Extra headers merged into the stream response (e.g. CORS). */
  headers?: Record<string, string>;
}

interface SseClient {
  id: number;
  controller: ReadableStreamDefaultController<Uint8Array>;
  heartbeat: ReturnType<typeof setInterval>;
  close: () => void;
}

export function formatSnapshotEvent(snapshot: Snapshot): string {
  return `event: snapshot\ndata: ${JSON.stringify(snapshot)}\n\n`;
}

/** Tracks open SSE clients and fans out snapshots to all of them. */
export class SseHub {
  private readonly clients = new Map<number, SseClient>();
  private nextId = 0;
  private readonly heartbeatMs: number;
  private readonly headers: Record<string, string>;

  constructor(options: SseHubOptions) {
    this.heartbeatMs = Math.max(10, options.heartbeatMs);
    this.headers = options.headers ?? {};
  }

  get clientCount(): number {
    return this.clients.size;
  }

  connect(req: Request, initialSnapshot: Snapshot): Response {
    let clientId = 0;
    let removeClient: () => void = () => {};

    const stream = new ReadableStream<Uint8Array>({
      start: (controller) => {
        clientId = ++this.nextId;
        let closed = false;

        const remove = () => {
          if (closed) return;
          closed = true;
          clearInterval(heartbeat);
          this.clients.delete(clientId);
          try {
            controller.close();
          } catch {
            // Already closed by the runtime.
          }
        };
        removeClient = remove;

        const enqueue = (chunk: string): boolean => {
          if (closed) return false;
          try {
            controller.enqueue(encoder.encode(chunk));
            return true;
          } catch {
            remove();
            return false;
          }
        };

        const heartbeat = setInterval(() => {
          enqueue(": ping\n\n");
        }, this.heartbeatMs);
        // Do not keep a test process or CLI alive because of a heartbeat timer.
        if (typeof heartbeat === "object" && heartbeat !== null && "unref" in heartbeat) {
          (heartbeat as { unref?: () => void }).unref?.();
        }

        const client: SseClient = {
          id: clientId,
          controller,
          heartbeat,
          close: remove,
        };
        this.clients.set(clientId, client);

        // Initial snapshot immediately after headers so clients can mark themselves LIVE.
        enqueue(formatSnapshotEvent(initialSnapshot));

        req.signal.addEventListener("abort", remove, { once: true });
      },
      cancel: () => {
        removeClient();
      },
    });

    return new Response(stream, {
      status: 200,
      headers: {
        "Content-Type": "text/event-stream; charset=utf-8",
        "Cache-Control": "no-cache, no-transform",
        Connection: "keep-alive",
        "X-Accel-Buffering": "no",
        ...this.headers,
      },
    });
  }

  broadcast(snapshot: Snapshot): void {
    if (this.clients.size === 0) return;
    const payload = formatSnapshotEvent(snapshot);
    for (const client of [...this.clients.values()]) {
      try {
        client.controller.enqueue(encoder.encode(payload));
      } catch {
        client.close();
      }
    }
  }

  closeAll(): void {
    for (const client of [...this.clients.values()]) {
      client.close();
    }
  }
}
