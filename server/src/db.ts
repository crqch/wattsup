import { Database } from "bun:sqlite";
import type { Snapshot, StoredContribution } from "./types.ts";

interface CountsRow {
  total: number | null;
  today: number | null;
  workoutsToday: number | null;
}

interface CachedCounts {
  dayKey: string;
  total: number;
  today: number;
  workoutsToday: number;
}

/** UTC calendar day key, e.g. "2026-12-18". */
export function utcDayKey(ms: number): string {
  return new Date(ms).toISOString().slice(0, 10);
}

/** [startIso, endIso) bounds of the UTC calendar day containing `ms`. */
export function utcDayBounds(ms: number): { startIso: string; endIso: string; dayKey: string } {
  const dayKey = utcDayKey(ms);
  const start = Date.parse(`${dayKey}T00:00:00.000Z`);
  const end = start + 24 * 60 * 60 * 1000;
  return { startIso: new Date(start).toISOString(), endIso: new Date(end).toISOString(), dayKey };
}

/**
 * SQLite-backed store for accepted contributions.
 *
 * The primary key on `workout_id` makes contribution delivery idempotent: a client may retry
 * forever after a dropped response and the totals still move exactly once. Only a salted hash of
 * the install ID is persisted; no IP addresses or client metadata are stored.
 */
export class CounterDb {
  private readonly db: Database;
  private counts: CachedCounts | null = null;

  constructor(path: string) {
    this.db = new Database(path, { create: true });
    this.db.exec("PRAGMA journal_mode = WAL;");
    this.db.exec("PRAGMA synchronous = NORMAL;");
    this.db.exec("PRAGMA busy_timeout = 5000;");
    this.db.exec(`
      CREATE TABLE IF NOT EXISTS contributions (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        workout_id TEXT NOT NULL UNIQUE,
        device_hash TEXT NOT NULL,
        reps INTEGER NOT NULL CHECK (reps > 0),
        completed_at TEXT NOT NULL,
        created_at TEXT NOT NULL
      );
      CREATE INDEX IF NOT EXISTS idx_contributions_completed_at ON contributions (completed_at);
      CREATE INDEX IF NOT EXISTS idx_contributions_device_hash ON contributions (device_hash);
    `);
  }

  findByWorkoutId(workoutId: string): StoredContribution | null {
    const row = this.db
      .query<StoredContribution, [string]>(
        "SELECT workout_id AS workoutId, device_hash AS deviceHash, reps, completed_at AS completedAt FROM contributions WHERE workout_id = ?1",
      )
      .get(workoutId);
    return row ?? null;
  }

  /**
   * Insert a contribution. If the workout ID already exists, leaves the existing row untouched
   * and returns false so callers can answer with an idempotent duplicate response.
   */
  insert(input: {
    workoutId: string;
    deviceHash: string;
    reps: number;
    completedAtMs: number;
    createdAtMs: number;
  }): boolean {
    const result = this.db
      .query(
        `INSERT OR IGNORE INTO contributions (workout_id, device_hash, reps, completed_at, created_at)
         VALUES (?1, ?2, ?3, ?4, ?5)`,
      )
      .run(
        input.workoutId,
        input.deviceHash,
        input.reps,
        new Date(input.completedAtMs).toISOString(),
        new Date(input.createdAtMs).toISOString(),
      );
    if (result.changes > 0) {
      this.counts = null;
      return true;
    }
    return false;
  }

  /** Current aggregate for `nowMs`, recomputed when the UTC day rolls over or data changed. */
  snapshot(nowMs: number): Snapshot {
    const { startIso, endIso, dayKey } = utcDayBounds(nowMs);
    if (!this.counts || this.counts.dayKey !== dayKey) {
      const row = this.db
        .query<CountsRow, [string, string]>(
          `SELECT
             COALESCE(SUM(reps), 0) AS total,
             COALESCE(SUM(CASE WHEN completed_at >= ?1 AND completed_at < ?2 THEN reps ELSE 0 END), 0) AS today,
             COALESCE(SUM(CASE WHEN completed_at >= ?1 AND completed_at < ?2 THEN 1 ELSE 0 END), 0) AS workoutsToday
           FROM contributions`,
        )
        .get(startIso, endIso);
      this.counts = {
        dayKey,
        total: Number(row?.total ?? 0),
        today: Number(row?.today ?? 0),
        workoutsToday: Number(row?.workoutsToday ?? 0),
      };
    }
    return {
      total: this.counts.total,
      today: this.counts.today,
      workoutsToday: this.counts.workoutsToday,
      updatedAt: nowMs,
    };
  }

  /** Total rows in the store. Used by tests and diagnostics only. */
  rowCount(): number {
    const row = this.db.query<{ n: number }, []>("SELECT COUNT(*) AS n FROM contributions").get();
    return Number(row?.n ?? 0);
  }

  close(): void {
    this.db.close();
  }
}
